package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.ReviewItemResponse;
import com.archive.knowledgearchive.dto.ReviewListResponse;
import com.archive.knowledgearchive.dto.ReviewResponse;
import com.archive.knowledgearchive.dto.TodayReviewResponse;
import com.archive.knowledgearchive.entity.Document;
import com.archive.knowledgearchive.entity.ReviewSchedule;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.DocumentRepository;
import com.archive.knowledgearchive.repository.ReviewScheduleRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// 복습(간격 반복) 비즈니스 로직: 복습 시작·중단, 결과 기록, 오늘 복습 목록
@Service
@Transactional(readOnly = true)
public class ReviewService {

    // 오늘 복습 목록에 한 번에 보여줄 최대 개수
    private static final int TODAY_LIMIT = 50;

    // 복습 일정 저장소
    private final ReviewScheduleRepository reviewScheduleRepository;

    // 내 자료인지 확인하기 위한 저장소
    private final DocumentRepository documentRepository;

    // "오늘"을 정하는 시계 (한국 시간 기준, 테스트에서는 원하는 날짜로 바꿔 끼움)
    private final Clock clock;

    // 생성자 주입
    public ReviewService(ReviewScheduleRepository reviewScheduleRepository,
                         DocumentRepository documentRepository,
                         Clock clock) {
        this.reviewScheduleRepository = reviewScheduleRepository;
        this.documentRepository = documentRepository;
        this.clock = clock;
    }

    // 자료 한 개의 복습 상태 (복습 목록에 없으면 active=false)
    public ReviewResponse getReview(Long documentId, Long userId) {
        // 내 자료인지 먼저 확인 (없거나 남의 자료면 404)
        findMyDocument(documentId, userId);
        return reviewScheduleRepository.findByDocument_IdAndUser_Id(documentId, userId)
                .map(schedule -> ReviewResponse.from(schedule, today()))
                .orElseGet(ReviewResponse::inactive);
    }

    // 복습 시작 (이미 복습 중이면 그대로 반환 → 여러 번 눌러도 일정이 초기화되지 않음)
    @Transactional
    public ReviewResponse startReview(Long documentId, Long userId) {
        Document document = findMyDocument(documentId, userId);
        ReviewSchedule schedule = reviewScheduleRepository.findByDocument_IdAndUser_Id(documentId, userId)
                .orElseGet(() -> reviewScheduleRepository.save(
                        new ReviewSchedule(document, document.getUser(), today())));
        return ReviewResponse.from(schedule, today());
    }

    // 복습 중단 (복습 목록에서 빼기, 원래 없었어도 성공으로 처리)
    @Transactional
    public void stopReview(Long documentId, Long userId) {
        findMyDocument(documentId, userId);
        reviewScheduleRepository.findByDocument_IdAndUser_Id(documentId, userId)
                .ifPresent(reviewScheduleRepository::delete);
    }

    // 복습 결과 기록: 기억났으면 다음 단계, 헷갈렸으면 처음부터
    @Transactional
    public ReviewResponse submitResult(Long documentId, Long userId, boolean remembered) {
        // 복습 목록에 없는 자료(또는 남의 자료)면 404
        ReviewSchedule schedule = reviewScheduleRepository.findByDocument_IdAndUser_Id(documentId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.REVIEW_NOT_FOUND));

        LocalDate today = today();
        // 아직 복습할 날이 아니면 409 (미리 눌러 단계를 올리는 것 방지)
        if (!schedule.isDue(today)) {
            throw new CustomException(ErrorCode.REVIEW_NOT_DUE);
        }

        // 결과에 따라 단계·다음 날짜 변경 (변경 감지로 UPDATE, 자료 테이블은 건드리지 않음)
        LocalDateTime now = LocalDateTime.now(clock);
        if (remembered) {
            schedule.remembered(today, now);
        } else {
            schedule.forgot(today, now);
        }
        return ReviewResponse.from(schedule, today);
    }

    // 오늘 복습할 자료 목록 + 전체 개수
    public TodayReviewResponse getTodayReviews(Long userId) {
        LocalDate today = today();
        List<ReviewItemResponse> items = reviewScheduleRepository
                .findDue(userId, today, PageRequest.of(0, TODAY_LIMIT))
                .stream()
                .map(schedule -> ReviewItemResponse.from(schedule, today))
                .toList();
        long count = reviewScheduleRepository.countByUser_IdAndNextReviewOnLessThanEqual(userId, today);
        return new TodayReviewResponse(count, items);
    }

    // 복습 전체 목록 (복습 화면): 오늘 할 것과 예정된 것을 모두, 다음 복습일 순
    public ReviewListResponse getAllReviews(Long userId) {
        LocalDate today = today();
        List<ReviewItemResponse> items = reviewScheduleRepository.findAllWithDocument(userId).stream()
                .map(schedule -> ReviewItemResponse.from(schedule, today))
                .toList();
        long dueCount = items.stream().filter(ReviewItemResponse::due).count();
        return new ReviewListResponse(dueCount, ReviewSchedule.MAX_STEP, items);
    }

    // 사용자 시간대(한국) 기준 오늘 날짜
    private LocalDate today() {
        return LocalDate.now(clock);
    }

    // 내 자료 찾기 (없거나 남의 자료면 404)
    private Document findMyDocument(Long documentId, Long userId) {
        return documentRepository.findByIdAndUser_Id(documentId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.DOCUMENT_NOT_FOUND));
    }
}
