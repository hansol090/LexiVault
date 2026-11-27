package com.archive.knowledgearchive.link;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// HTML → 미리보기 정보 파서 단위 테스트
class LinkMetadataParserTest {

    private final LinkMetadataParser parser = new LinkMetadataParser();

    @Test
    @DisplayName("Open Graph 태그가 있으면 그 값을 쓰고, 이미지는 절대 주소로 바꾼다")
    void openGraph() {
        String html = """
                <html><head>
                  <title>탭 제목</title>
                  <meta property="og:title" content="JPA N+1 정리">
                  <meta property="og:description" content="fetch join으로 해결하기">
                  <meta property="og:site_name" content="개발 블로그">
                  <meta property="og:image" content="/images/cover.png">
                </head><body><article><p>첫 문단</p><p>둘째 문단</p></article></body></html>
                """;
        LinkMetadata meta = parser.parse(Jsoup.parse(html, "https://blog.test/post/1"), "https://blog.test/post/1");

        assertThat(meta.title()).isEqualTo("JPA N+1 정리");
        assertThat(meta.description()).isEqualTo("fetch join으로 해결하기");
        assertThat(meta.siteName()).isEqualTo("개발 블로그");
        assertThat(meta.imageUrl()).isEqualTo("https://blog.test/images/cover.png");
        assertThat(meta.bodyText()).isEqualTo("첫 문단\n\n둘째 문단");
    }

    @Test
    @DisplayName("메타 태그가 없으면 <title>과 도메인을 쓰고, 메뉴·스크립트는 본문에서 뺀다")
    void fallbackAndNoise() {
        String html = """
                <html><head><title>그냥 페이지</title></head>
                <body><nav><p>메뉴</p></nav><script>alert(1)</script>
                <main><p>진짜 본문</p></main><footer><p>저작권</p></footer></body></html>
                """;
        LinkMetadata meta = parser.parse(Jsoup.parse(html, "https://www.site.test/a"), "https://www.site.test/a");

        assertThat(meta.title()).isEqualTo("그냥 페이지");
        assertThat(meta.siteName()).isEqualTo("site.test");
        assertThat(meta.imageUrl()).isNull();
        assertThat(meta.bodyText()).isEqualTo("진짜 본문");
    }

    @Test
    @DisplayName("javascript: 같은 이상한 이미지 주소는 버린다")
    void rejectsNonHttpImage() {
        String html = "<html><head><meta property=\"og:image\" content=\"javascript:alert(1)\"></head><body></body></html>";
        LinkMetadata meta = parser.parse(Jsoup.parse(html, "https://site.test/"), "https://site.test/");

        assertThat(meta.imageUrl()).isNull();
    }
}
