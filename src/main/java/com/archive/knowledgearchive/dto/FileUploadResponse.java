package com.archive.knowledgearchive.dto;

// 이미지 업로드 결과 (예: {"url": "/api/files/3f9a...png", "originalName": "캡처.png", "size": 52341})
public record FileUploadResponse(
        // 본문에 넣을 주소 (같은 사이트 기준 상대 주소)
        String url,
        // 원래 파일 이름 (Markdown 대체 글자로 사용)
        String originalName,
        // 바이트 크기
        long size) {
}
