package com.archive.knowledgearchive.link;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// URL 정규화 단위 테스트 (스프링 없이 바로 실행)
class UrlNormalizerTest {

    @Test
    @DisplayName("프로토콜·www·대소문자·끝 슬래시·#조각·추적 파라미터가 달라도 같은 값이 된다")
    void sameLinkSameKey() {
        String expected = "example.com/post?a=1&b=2";
        assertThat(UrlNormalizer.normalize("https://www.Example.com/post/?b=2&a=1&utm_source=x#top")).isEqualTo(expected);
        assertThat(UrlNormalizer.normalize("http://example.com/post?a=1&fbclid=abc&b=2")).isEqualTo(expected);
        assertThat(UrlNormalizer.normalize("https://example.com:443/post?a=1&b=2")).isEqualTo(expected);
    }

    @Test
    @DisplayName("경로 대소문자, 의미 있는 파라미터, 기본이 아닌 포트는 구분한다")
    void differentLinksDifferentKeys() {
        assertThat(UrlNormalizer.normalize("https://example.com/Post"))
                .isNotEqualTo(UrlNormalizer.normalize("https://example.com/post"));
        assertThat(UrlNormalizer.normalize("https://example.com/watch?v=1"))
                .isNotEqualTo(UrlNormalizer.normalize("https://example.com/watch?v=2"));
        assertThat(UrlNormalizer.normalize("http://example.com:8080/")).isEqualTo("example.com:8080");
    }

    @Test
    @DisplayName("한글이 그대로 들어간 주소도 처리하고, 빈 값은 null")
    void koreanAndBlank() {
        assertThat(UrlNormalizer.normalize("https://ko.wikipedia.org/wiki/자바")).startsWith("ko.wikipedia.org/wiki/");
        assertThat(UrlNormalizer.normalize("  ")).isNull();
        assertThat(UrlNormalizer.normalize(null)).isNull();
    }
}
