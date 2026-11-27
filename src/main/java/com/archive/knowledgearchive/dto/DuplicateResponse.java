package com.archive.knowledgearchive.dto;

// 중복 링크 확인 응답 (예: {"exists": true, "documentId": 12, "title": "JPA N+1 정리"})
public record DuplicateResponse(
        // 이미 저장한 링크인지
        boolean exists,
        // 이미 저장된 자료 ID (없으면 null)
        Long documentId,
        // 이미 저장된 자료 제목 (없으면 null)
        String title) {

    // 중복 없음
    public static DuplicateResponse none() {
        return new DuplicateResponse(false, null, null);
    }
}
