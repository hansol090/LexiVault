package com.archive.knowledgearchive.link;

import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 웹 페이지 가져오기 (SSRF 검사 + 시간·크기 제한 + 리다이렉트 직접 처리)
@Component
public class PageFetcher {

    // 리다이렉트는 최대 3번까지 따라감
    private static final int MAX_REDIRECTS = 3;

    // 요청에 붙일 User-Agent: 일반 크롬과 같은 형식 + 우리 서비스 이름 (링크 미리보기 서비스들이 흔히 쓰는 방식)
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 LexiVaultBot/1.0";

    // 최대 2MB만 읽음 (거대한 파일로 서버 메모리를 채우는 것 방지)
    private static final int MAX_BYTES = 2_000_000;

    // 연결 제한 시간 / 응답 제한 시간
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    // Content-Type 헤더에서 charset 값 꺼내기 (예: text/html; charset=EUC-KR)
    private static final Pattern CHARSET = Pattern.compile("charset=\"?([\\w-]+)", Pattern.CASE_INSENSITIVE);

    // 내부망 주소 검사기
    private final SsrfGuard ssrfGuard;

    // HTTP 클라이언트: 리다이렉트를 자동으로 따라가지 않음 → 매번 SsrfGuard로 검사하고 직접 따라감
    private final HttpClient httpClient;

    public PageFetcher(SsrfGuard ssrfGuard) {
        this.ssrfGuard = ssrfGuard;
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
    }

    // 주소의 HTML을 가져와 파싱 (실패하면 사용자용 메시지가 담긴 LinkFetchException)
    public FetchedPage fetch(String url) {
        URI uri;
        try {
            uri = UrlNormalizer.toUri(url.trim());
        } catch (URISyntaxException e) {
            throw new LinkFetchException("올바른 주소가 아니에요.");
        }

        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            // 요청 보내기 전에 매번 내부망 검사 (리다이렉트로 바뀐 주소도 포함)
            ssrfGuard.check(uri);
            HttpResponse<InputStream> response = send(uri);
            int status = response.statusCode();

            // 3xx: Location 헤더의 주소로 이동 (상대 주소면 현재 주소 기준으로 계산)
            if (status >= 300 && status < 400) {
                closeQuietly(response.body());
                String location = response.headers().firstValue("Location")
                        .orElseThrow(() -> new LinkFetchException("이동할 주소가 없는 리다이렉트예요."));
                try {
                    uri = uri.resolve(location);
                } catch (IllegalArgumentException e) {
                    throw new LinkFetchException("리다이렉트 주소가 올바르지 않아요.");
                }
                continue;
            }

            try (InputStream body = response.body()) {
                if (status >= 400) {
                    LinkFetchException.Reason reason = reasonOf(status);
                    // 401·403·429는 페이지가 없는 게 아니라 사이트가 자동 접근을 막은 것 → 대안(웹 클리퍼)을 안내
                    String message = reason == LinkFetchException.Reason.RESTRICTED
                            ? "이 사이트는 자동 가져오기를 막고 있어요 (HTTP " + status + "). 그 페이지에서 웹 클리퍼를 누르면 미리보기를 채울 수 있어요."
                            : "페이지가 응답하지 않아요 (HTTP " + status + ").";
                    throw new LinkFetchException(message, reason);
                }
                // HTML만 처리 (PDF·이미지·동영상은 미리보기를 만들지 않음)
                String contentType = response.headers().firstValue("Content-Type").orElse("");
                if (!isHtml(contentType)) {
                    throw new LinkFetchException("HTML 페이지가 아니라서 미리보기를 만들 수 없어요.",
                            LinkFetchException.Reason.NOT_HTML);
                }
                // 최대 2MB까지만 읽기
                byte[] bytes = body.readNBytes(MAX_BYTES);
                // charset을 모르면 null → Jsoup이 <meta charset>을 보고 판단 (한국 사이트의 EUC-KR 대응)
                org.jsoup.nodes.Document html = Jsoup.parse(
                        new ByteArrayInputStream(bytes), charsetOf(contentType), uri.toString());
                return new FetchedPage(uri.toString(), status, html);
            } catch (IOException e) {
                throw new LinkFetchException("페이지 내용을 읽지 못했어요.", LinkFetchException.Reason.UNREACHABLE);
            }
        }
        throw new LinkFetchException("리다이렉트가 너무 많아요.", LinkFetchException.Reason.UNREACHABLE);
    }

    // HTTP GET 요청 (네트워크 오류를 사용자용 메시지로 변환)
    private HttpResponse<InputStream> send(URI uri) {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(REQUEST_TIMEOUT)
                // 브라우저 형식의 User-Agent (끝에 LexiVaultBot으로 출처는 밝힘)
                // "compatible; ~Bot" 형식만 보내면 티스토리 등 일부 사이트가 로봇으로 보고 403으로 막음
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "ko,en;q=0.8")
                .GET()
                .build();
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (HttpTimeoutException e) {
            throw new LinkFetchException("사이트 응답이 너무 느려요.", LinkFetchException.Reason.UNREACHABLE);
        } catch (IOException e) {
            throw new LinkFetchException("사이트에 연결하지 못했어요.", LinkFetchException.Reason.UNREACHABLE);
        } catch (InterruptedException e) {
            // 스레드 중단 신호를 지우지 않고 되살려 둠
            Thread.currentThread().interrupt();
            throw new LinkFetchException("가져오기가 중단됐어요.");
        }
    }

    // HTTP 오류 코드 → 실패 종류
    // 404·410(없음), 5xx(서버 오류)는 깨진 링크 신호 / 401·403·429 등은 로봇을 막은 것일 수 있어 살아 있는 것으로 봄
    static LinkFetchException.Reason reasonOf(int status) {
        if (status == 404 || status == 410 || status >= 500) {
            return LinkFetchException.Reason.UNREACHABLE;
        }
        return LinkFetchException.Reason.RESTRICTED;
    }

    // HTML 응답인지
    private static boolean isHtml(String contentType) {
        String value = contentType.toLowerCase(Locale.ROOT);
        return value.contains("text/html") || value.contains("application/xhtml+xml");
    }

    // Content-Type에서 charset 꺼내기 (없으면 null)
    private static String charsetOf(String contentType) {
        Matcher matcher = CHARSET.matcher(contentType);
        return matcher.find() ? matcher.group(1) : null;
    }

    // 읽지 않을 응답 본문 닫기 (연결 반납)
    private static void closeQuietly(InputStream body) {
        try {
            body.close();
        } catch (IOException ignored) {
            // 닫기 실패는 무시
        }
    }
}
