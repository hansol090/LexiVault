package com.archive.knowledgearchive.dto;

import java.util.List;

// 오늘 복습 응답 DTO
// count는 전체 개수, items는 화면에 보여줄 최대 50개
public record TodayReviewResponse(
        // 오늘 복습할 자료 전체 수 (사이드바 배지)
        long count,
        // 복습할 자료 목록 (오래 밀린 순)
        List<ReviewItemResponse> items) {
}
