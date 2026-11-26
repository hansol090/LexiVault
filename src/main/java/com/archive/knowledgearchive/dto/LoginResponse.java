package com.archive.knowledgearchive.dto;

// 로그인·토큰 재발급 응답 (액세스 토큰과 화면에 보여줄 사용자 정보, 리프레시 토큰은 쿠키로 따로 전달)
public record LoginResponse(
    Long userId,
    String name,
    String email,
    String token
) {}
