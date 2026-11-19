package com.archive.knowledgearchive.dto;

// 태그 목록 응답 DTO (예: {"id": 1, "name": "Spring", "documentCount": 3})
public record TagResponse(
        // 태그 ID
        Long id,
        // 화면에 보여줄 태그 이름
        String name,
        // 이 태그가 붙은 내 문서 수 (JPQL의 count() 결과가 Long이라 Long 타입)
        Long documentCount) {
}
