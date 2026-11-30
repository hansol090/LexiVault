package com.archive.knowledgearchive.dto;

import java.time.LocalDateTime;
import java.util.List;

// AI 요약 응답 DTO
// 예: {"enabled": true, "summary": "...", "suggestedTags": ["JPA"], "stale": false, "generatedAt": "...", "model": "gemini-3.5-flash-lite"}
public record AiSummaryResponse(
        // AI 기능을 쓸 수 있는지 (서버에 API 키가 없으면 false → 화면에서 패널 숨김)
        boolean enabled,
        // 요약 (아직 안 만들었으면 null)
        String summary,
        // 추천 태그 중 아직 자료에 붙지 않은 것
        List<String> suggestedTags,
        // 요약을 만든 뒤 자료 내용(제목·본문·URL)이 바뀌었는지
        boolean stale,
        // 만든 시각
        LocalDateTime generatedAt,
        // 사용한 모델
        String model) {

    // 요약이 아직 없을 때
    public static AiSummaryResponse empty(boolean enabled) {
        return new AiSummaryResponse(enabled, null, List.of(), false, null, null);
    }
}
