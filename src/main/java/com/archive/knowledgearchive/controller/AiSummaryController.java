package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.AiSummaryResponse;
import com.archive.knowledgearchive.service.AiSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

// AI 요약·태그 추천 API
@Tag(name = "AI", description = "Gemini로 자료 요약·태그 추천")
@RestController
public class AiSummaryController {

    private final AiSummaryService aiSummaryService;

    public AiSummaryController(AiSummaryService aiSummaryService) {
        this.aiSummaryService = aiSummaryService;
    }

    // 저장된 요약 조회 (AI를 부르지 않음)
    @Operation(summary = "AI 요약 조회", description = "enabled=false면 서버에 AI가 설정되지 않은 것. summary가 null이면 아직 만들지 않은 것.")
    @GetMapping("/api/documents/{id}/ai-summary")
    public AiSummaryResponse getSummary(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return aiSummaryService.getSummary(id, userId);
    }

    // 요약 만들기 (Gemini 호출, 사용자당 하루 횟수 제한)
    @Operation(summary = "AI 요약 만들기", description = "Gemini로 요약과 태그를 만들어 저장합니다. 하루 한도 초과·무료 한도 초과는 429, AI 미설정·연결 실패는 503.")
    @PostMapping("/api/documents/{id}/ai-summary")
    public AiSummaryResponse generate(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return aiSummaryService.generate(id, userId);
    }
}
