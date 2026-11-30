package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.ReviewListResponse;
import com.archive.knowledgearchive.dto.ReviewResponse;
import com.archive.knowledgearchive.dto.ReviewResultRequest;
import com.archive.knowledgearchive.dto.TodayReviewResponse;
import com.archive.knowledgearchive.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// 복습 API: 자료별 복습 상태(/api/documents/{id}/review)와 오늘 복습 목록(/api/reviews/today)
@Tag(name = "복습", description = "간격 반복 복습 (1 → 3 → 7 → 14 → 30 → 60일)")
@RestController
public class ReviewController {

    // 복습 로직을 맡은 서비스
    private final ReviewService reviewService;

    // 생성자 주입
    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    // 자료의 복습 상태 조회
    @Operation(summary = "자료 복습 상태", description = "복습 목록에 없으면 active=false를 반환합니다.")
    @GetMapping("/api/documents/{id}/review")
    public ReviewResponse getReview(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return reviewService.getReview(id, userId);
    }

    // 복습 시작 (PUT: 여러 번 보내도 결과가 같음 = 멱등)
    @Operation(summary = "복습 시작", description = "자료를 복습 목록에 넣습니다. 첫 복습은 내일입니다. 이미 복습 중이면 그대로 반환합니다.")
    @PutMapping("/api/documents/{id}/review")
    public ReviewResponse startReview(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return reviewService.startReview(id, userId);
    }

    // 복습 중단
    @Operation(summary = "복습 중단", description = "자료를 복습 목록에서 뺍니다. 성공하면 204를 반환합니다.")
    @DeleteMapping("/api/documents/{id}/review")
    public ResponseEntity<Void> stopReview(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        reviewService.stopReview(id, userId);
        return ResponseEntity.noContent().build();
    }

    // 복습 결과 기록
    @Operation(summary = "복습 결과 기록", description = "remembered=true면 다음 단계, false면 처음(내일)부터. 복습일 전이면 409를 반환합니다.")
    @PostMapping("/api/documents/{id}/review/result")
    public ReviewResponse submitResult(
            @PathVariable("id") Long id,
            @Valid @RequestBody ReviewResultRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return reviewService.submitResult(id, userId, request.remembered());
    }

    // 복습 전체 목록 (복습 화면)
    @Operation(summary = "복습 전체 목록", description = "등록한 복습을 다음 복습일이 가까운 순으로 모두 반환합니다. due=true인 것만 결과를 보낼 수 있습니다.")
    @GetMapping("/api/reviews")
    public ReviewListResponse getAllReviews(
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return reviewService.getAllReviews(userId);
    }

    // 오늘 복습할 자료
    @Operation(summary = "오늘 복습 목록", description = "복습 예정일이 오늘이거나 지난 자료를 오래 밀린 순으로 최대 50개 반환합니다.")
    @GetMapping("/api/reviews/today")
    public TodayReviewResponse getTodayReviews(
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return reviewService.getTodayReviews(userId);
    }
}
