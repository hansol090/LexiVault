package com.archive.knowledgearchive.dto;

import jakarta.validation.constraints.NotNull;

// 즐겨찾기(상단 고정) 변경 요청 DTO
// 예) {"pinned": true} → 고정, {"pinned": false} → 해제
public record PinRequest(
        // 고정 여부 (빠지면 400)
        @NotNull(message = "pinned 값이 필요합니다.") Boolean pinned) {
}
