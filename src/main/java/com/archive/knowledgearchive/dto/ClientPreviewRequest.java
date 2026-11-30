package com.archive.knowledgearchive.dto;

import jakarta.validation.constraints.Size;

// 웹 클리퍼가 브라우저에서 읽어 보낸 미리보기 정보 (사이트가 서버의 자동 가져오기를 막을 때 대신 사용)
// 사용자가 보내는 값이므로 서버에서 길이·주소 형식을 다시 검사함 (모두 선택 항목)
public record ClientPreviewRequest(
        // og:title (없으면 페이지 제목)
        @Size(max = 500) String title,
        // og:description
        @Size(max = 1000) String description,
        // og:image (http/https만 저장)
        @Size(max = 2048) String imageUrl,
        // og:site_name
        @Size(max = 200) String siteName) {
}
