package com.archive.knowledgearchive.dto;

import com.archive.knowledgearchive.entity.ReviewSchedule;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// 오늘 복습 목록의 자료 한 줄
// 예: {"documentId": 3, "title": "JPA N+1", "sourceUrl": null, "step": 1, "nextReviewOn": "2026-11-26", "overdueDays": 1}
public record ReviewItemResponse(
        // 자료 ID (누르면 상세 화면으로)
        Long documentId,
        // 자료 제목
        String title,
        // 링크 자료면 URL
        String sourceUrl,
        // 현재 단계
        int step,
        // 원래 복습 예정일
        LocalDate nextReviewOn,
        // 예정일에서 며칠 밀렸는지 (오늘이면 0, 아직 남았으면 음수: -3 = 3일 뒤)
        long overdueDays,
        // 오늘 복습할 차례인지 (false면 화면에서 "내용 보기"만 가능)
        boolean due) {

    // 엔티티 → 응답 (document는 join fetch로 이미 불러와 있음)
    public static ReviewItemResponse from(ReviewSchedule schedule, LocalDate today) {
        return new ReviewItemResponse(
                schedule.getDocument().getId(),
                schedule.getDocument().getTitle(),
                schedule.getDocument().getSourceUrl(),
                schedule.getStep(),
                schedule.getNextReviewOn(),
                ChronoUnit.DAYS.between(schedule.getNextReviewOn(), today),
                schedule.isDue(today));
    }
}
