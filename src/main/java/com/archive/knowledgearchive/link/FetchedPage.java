package com.archive.knowledgearchive.link;

// 가져온 웹 페이지 (리다이렉트를 따라간 최종 주소 + 파싱한 HTML)
public record FetchedPage(
        // 최종 주소 (리다이렉트 후)
        String finalUrl,
        // HTTP 상태 코드
        int statusCode,
        // Jsoup으로 파싱한 HTML 문서 (엔티티 Document와 이름이 같아 전체 이름으로 표기)
        org.jsoup.nodes.Document html) {
}
