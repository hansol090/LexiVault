package com.archive.knowledgearchive.link;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// SSRF 방어 단위 테스트 (가짜 DNS를 넣어 인터넷 없이 실행)
class SsrfGuardTest {

    // 호스트 이름별로 정해 둔 IP를 돌려주는 가짜 DNS
    private final SsrfGuard guard = new SsrfGuard(host -> switch (host) {
        case "public.test" -> new InetAddress[]{InetAddress.getByName("93.184.216.34")};
        case "internal.test" -> new InetAddress[]{InetAddress.getByName("10.0.0.5")};
        // 공인 IP와 내부 IP를 함께 돌려주는 호스트 (하나라도 내부면 거부해야 함)
        case "mixed.test" -> new InetAddress[]{
                InetAddress.getByName("93.184.216.34"), InetAddress.getByName("127.0.0.1")};
        default -> InetAddress.getAllByName(host);
    });

    @ParameterizedTest
    @DisplayName("내부망·특수 주소는 거부한다")
    @ValueSource(strings = {
            "http://127.0.0.1/",                         // 내 서버
            "http://localhost/",                         // 내 서버 (이름)
            "http://169.254.169.254/latest/meta-data/",  // AWS 메타데이터
            "http://10.0.0.1/", "http://172.17.0.2/", "http://192.168.0.1/", // 사설망 (도커 포함)
            "http://100.64.0.1/",                        // 통신사 내부망
            "http://0.0.0.0/",
            "http://[::1]/",                             // IPv6 내 서버
            "http://[fd00::1]/",                         // IPv6 사설망
            "http://[::ffff:127.0.0.1]/",                // IPv4를 담은 IPv6
            "http://internal.test/",                     // DNS가 내부 IP를 돌려줌
            "http://mixed.test/"                         // IP 중 하나가 내부
    })
    void blocksInternal(String url) {
        assertThatThrownBy(() -> guard.check(URI.create(url)))
                .isInstanceOf(LinkFetchException.class)
                .hasMessageContaining("내부 네트워크");
    }

    @Test
    @DisplayName("http(s)가 아닌 주소, 기본이 아닌 포트, 아이디가 들어간 주소는 거부한다")
    void blocksSchemePortUserInfo() {
        assertThatThrownBy(() -> guard.check(URI.create("file:///etc/passwd"))).isInstanceOf(LinkFetchException.class);
        assertThatThrownBy(() -> guard.check(URI.create("ftp://public.test/"))).isInstanceOf(LinkFetchException.class);
        assertThatThrownBy(() -> guard.check(URI.create("http://public.test:5432/"))).isInstanceOf(LinkFetchException.class);
        assertThatThrownBy(() -> guard.check(URI.create("http://user@public.test/"))).isInstanceOf(LinkFetchException.class);
    }

    @Test
    @DisplayName("공인 IP로 연결되는 http(s) 주소는 허용한다")
    void allowsPublic() {
        assertThatCode(() -> guard.check(URI.create("https://public.test/post?a=1"))).doesNotThrowAnyException();
        assertThatCode(() -> guard.check(URI.create("http://public.test:80/"))).doesNotThrowAnyException();
    }
}
