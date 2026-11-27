package com.archive.knowledgearchive.link;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

// 중복 확인용 URL 정규화: 같은 페이지를 가리키는 주소를 같은 문자열로 만든다
// 예) https://www.Example.com/post/?utm_source=x&b=2&a=1#top  →  example.com/post?a=1&b=2
// (실제로 접속할 때는 원래 주소를 쓰고, 이 값은 비교에만 사용)
public final class UrlNormalizer {

    // 페이지 내용과 상관없는 추적용 파라미터 (utm_로 시작하는 것도 모두 제거)
    private static final Set<String> TRACKING_PARAMS = Set.of(
            "fbclid", "gclid", "dclid", "msclkid", "yclid", "igshid",
            "mc_cid", "mc_eid", "_hsenc", "_hsmi", "ref_src", "si");

    // 정규화 결과 최대 길이 (DB 컬럼 길이와 같음)
    private static final int MAX_LENGTH = 2048;

    // 객체 생성 금지 (static 함수만 사용)
    private UrlNormalizer() {
    }

    // 정규화: 프로토콜(http/https)·www·기본 포트·끝 슬래시·#조각·추적 파라미터를 없애고, 파라미터는 이름순 정렬
    public static String normalize(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            URI uri = toUri(url.trim());
            // 한글을 그대로 쓴 주소와 %EC%9E%90 처럼 인코딩된 주소를 같게 맞춤 (모두 %XX 형태로)
            uri = new URI(uri.toASCIIString());
            String host = uri.getHost();
            if (host == null) {
                return fallback(url);
            }
            // 호스트는 대소문자 구분이 없으므로 소문자, www.는 같은 사이트로 취급
            host = host.toLowerCase(Locale.ROOT);
            if (host.startsWith("www.")) {
                host = host.substring(4);
            }
            // 기본 포트는 생략 (example.com:443 = example.com)
            int port = uri.getPort();
            String portPart = (port == -1 || port == 80 || port == 443) ? "" : ":" + port;
            // 경로 끝의 / 제거 (/post/ = /post), 경로는 대소문자를 구분하므로 그대로
            String path = uri.getRawPath() == null ? "" : uri.getRawPath().replaceAll("/+$", "");
            // 추적 파라미터 제거 + 이름순 정렬 (?b=2&a=1 = ?a=1&b=2)
            String query = uri.getRawQuery() == null ? "" : Arrays.stream(uri.getRawQuery().split("&"))
                    .filter(param -> !param.isBlank())
                    .filter(param -> !isTracking(param))
                    .sorted()
                    .collect(Collectors.joining("&"));
            String result = host + portPart + path + (query.isEmpty() ? "" : "?" + query);
            return result.length() > MAX_LENGTH ? result.substring(0, MAX_LENGTH) : result;
        } catch (RuntimeException | URISyntaxException e) {
            // 해석할 수 없는 주소는 소문자로만 바꿔 비교
            return fallback(url);
        }
    }

    // 문자열 → URI (한글 등 그대로 붙여 넣은 주소도 인코딩해서 받아 줌)
    public static URI toUri(String url) throws URISyntaxException {
        try {
            return new URI(url);
        } catch (URISyntaxException e) {
            try {
                // 여러 인자 생성자는 허용되지 않는 문자를 %XX로 바꿔 줌
                URL parsed = new URL(url);
                return new URI(parsed.getProtocol(), parsed.getUserInfo(), parsed.getHost(), parsed.getPort(),
                        parsed.getPath(), parsed.getQuery(), parsed.getRef());
            } catch (java.net.MalformedURLException malformed) {
                throw e;
            }
        }
    }

    // 추적 파라미터인지 (이름만 보고 판단, 대소문자 무시)
    private static boolean isTracking(String param) {
        String name = param.split("=", 2)[0].toLowerCase(Locale.ROOT);
        return name.startsWith("utm_") || TRACKING_PARAMS.contains(name);
    }

    // 해석 실패 시 비교용 값
    private static String fallback(String url) {
        String value = url.trim().toLowerCase(Locale.ROOT);
        return value.length() > MAX_LENGTH ? value.substring(0, MAX_LENGTH) : value;
    }
}
