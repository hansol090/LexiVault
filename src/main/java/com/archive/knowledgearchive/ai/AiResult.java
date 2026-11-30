package com.archive.knowledgearchive.ai;

import java.util.List;

// AI가 만든 결과 (검증·정리를 거친 값)
public record AiResult(
        // 요약 (최대 600자)
        String summary,
        // 추천 태그 (최대 5개, 각 20자 이하, '#' 없음)
        List<String> tags) {
}
