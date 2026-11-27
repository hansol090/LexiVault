package com.archive.knowledgearchive.link;

import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;

// SSRF(서버 측 요청 위조) 방어: 서버가 사용자가 준 주소로 요청을 보내기 전에, 그 주소가 내부망이 아닌지 검사
// 막지 않으면 "http://169.254.169.254/..."(AWS 메타데이터), "http://db:5432"(도커 내부 DB),
// "http://localhost:8080/actuator" 같은 주소를 자료로 저장해서 서버 안쪽을 들여다볼 수 있음
@Component
public class SsrfGuard {

    // 호스트 이름 → IP 변환 방법 (테스트에서 가짜 DNS로 바꿔 끼우기 위해 인터페이스로 분리)
    @FunctionalInterface
    public interface HostResolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    // 실제 사용할 변환기
    private final HostResolver resolver;

    // 스프링이 쓰는 기본 생성자: 시스템 DNS 사용
    public SsrfGuard() {
        this(InetAddress::getAllByName);
    }

    // 테스트용 생성자: 원하는 변환기 주입
    public SsrfGuard(HostResolver resolver) {
        this.resolver = resolver;
    }

    // 주소 검사 (문제가 있으면 LinkFetchException)
    // 리다이렉트를 따라갈 때마다 새 주소로 다시 호출해야 함 (외부 주소 → 내부 주소로 튕기는 우회 방지)
    public void check(URI uri) {
        // 1) http, https만
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new LinkFetchException("http(s) 주소만 가져올 수 있어요.");
        }
        // 2) 호스트가 있어야 함
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new LinkFetchException("주소에 사이트 이름이 없어요.");
        }
        // 3) user:pass@host 형태 거부 (http://google.com@127.0.0.1 같은 눈속임 방지)
        if (uri.getRawUserInfo() != null) {
            throw new LinkFetchException("아이디·비밀번호가 들어간 주소는 가져오지 않아요.");
        }
        // 4) 기본 포트만 (내부 서비스 포트 탐색 방지)
        int port = uri.getPort();
        if (port != -1 && port != 80 && port != 443) {
            throw new LinkFetchException("기본 포트(80, 443) 주소만 가져올 수 있어요.");
        }
        // 5) 호스트가 가리키는 모든 IP가 공인 IP여야 함 (하나라도 내부망이면 거부)
        InetAddress[] addresses;
        try {
            addresses = resolver.resolve(host);
        } catch (UnknownHostException e) {
            // 도메인이 사라진 경우도 여기 → 깨진 링크 신호
            throw new LinkFetchException("사이트 주소를 찾을 수 없어요.", LinkFetchException.Reason.UNREACHABLE);
        }
        for (InetAddress address : addresses) {
            if (isBlocked(address)) {
                throw new LinkFetchException("내부 네트워크 주소는 가져올 수 없어요.");
            }
        }
    }

    // 접속하면 안 되는 IP인지
    public static boolean isBlocked(InetAddress address) {
        // 0.0.0.0, 127.x(내 서버), 169.254.x(클라우드 메타데이터), 10.x·172.16~31.x·192.168.x(사설망), 멀티캐스트
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        if (address instanceof Inet4Address) {
            int first = bytes[0] & 0xff;
            int second = bytes[1] & 0xff;
            return first == 0                                     // 0.0.0.0/8 (현재 네트워크)
                    || (first == 100 && second >= 64 && second <= 127) // 100.64.0.0/10 (통신사 내부망)
                    || (first == 192 && second == 0 && (bytes[2] & 0xff) == 0) // 192.0.0.0/24 (특수 용도)
                    || (first == 198 && (second == 18 || second == 19))       // 198.18.0.0/15 (테스트용)
                    || first >= 240;                              // 240.0.0.0/4 예약 + 255.255.255.255
        }
        // IPv6 사설망 fc00::/7 (IPv4가 들어 있는 ::ffff:a.b.c.d 주소는 자바가 IPv4로 바꿔 위에서 검사됨)
        return (bytes[0] & 0xfe) == 0xfc;
    }
}
