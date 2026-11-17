// [리뷰:낮음] 토큰 만료 시각(expiresAt)도 함께 내려주면 프론트가 만료 시점에 맞춰 로그아웃/안내를 할 수 있음.

package com.archive.knowledgearchive.dto;

public record LoginResponse(
    Long userId,
    String name,
    String email,
    String token
) {}
