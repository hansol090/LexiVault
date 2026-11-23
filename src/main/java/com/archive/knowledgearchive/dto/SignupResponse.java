package com.archive.knowledgearchive.dto;

// 회원가입 성공 응답 DTO (다른 API처럼 JSON으로 응답하기 위해 사용, 비밀번호는 담지 않음)
// 예) {"id": 3, "name": "홍길동", "email": "test@example.com"}
public record SignupResponse(
        // 새로 만들어진 회원 ID
        Long id,
        // 이름
        String name,
        // 정규화(소문자)된 이메일
        String email) {
}
