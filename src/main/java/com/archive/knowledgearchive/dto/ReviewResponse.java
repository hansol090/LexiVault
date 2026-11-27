package com.archive.knowledgearchive.dto;

import com.archive.knowledgearchive.entity.ReviewSchedule;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 자료 한 개의 복습 상태 응답 DTO
// 예: {"active": true, "step": 2, "maxStep": 5, "nextReviewOn": "2026-12-04", "due": false, "lastReviewedAt": "..."}
public record ReviewResponse(
        // 복습 목록에 들어 있는지 (false면 나머지 값은 null)
        boolean active,
        // 현재 단계 (0 ~ maxStep)
        Integer step,
        // 마지막 단계 번호
        int maxStep,
        // 다음 복습 날짜
        LocalDate nextReviewOn,
        // 오늘 복습할 차례인지
        boolean due,
        // 마지막 복습 시각
        LocalDateTime lastReviewedAt) {

    // 복습 목록에 없는 자료
    public static ReviewResponse inactive() {
        return new ReviewResponse(false, null, ReviewSchedule.MAX_STEP, null, false, null);
    }

    // 엔티티 → 응답 (오늘 날짜로 복습 차례 여부 계산)
    public static ReviewResponse from(ReviewSchedule schedule, LocalDate today) {
        return new ReviewResponse(
                true,
                schedule.getStep(),
                ReviewSchedule.MAX_STEP,
                schedule.getNextReviewOn(),
                schedule.isDue(today),
                schedule.getLastReviewedAt());
    }
}
