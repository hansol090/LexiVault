package com.archive.knowledgearchive.link;

// 페이지에서 뽑아낸 미리보기 정보
public record LinkMetadata(
        // 사이트 이름 (og:site_name, 없으면 도메인)
        String siteName,
        // 페이지 제목 (og:title → <title>)
        String title,
        // 설명 (og:description → meta description)
        String description,
        // 대표 이미지 주소 (og:image, 절대 주소)
        String imageUrl,
        // 본문 텍스트 (검색·보관용)
        String bodyText) {
}
