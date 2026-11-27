package com.archive.knowledgearchive.dto;

import jakarta.validation.constraints.NotNull;

// 복습 결과 요청 DTO (예: {"remembered": true})
public record ReviewResultRequest(
        // 기억났으면 true(다음 단계), 헷갈렸으면 false(처음부터)
        @NotNull(message = "복습 결과를 보내 주세요.")
        Boolean remembered) {
}
