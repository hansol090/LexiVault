package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.DocumentRequest;
import com.archive.knowledgearchive.dto.ReviewListResponse;
import com.archive.knowledgearchive.dto.ReviewResponse;
import com.archive.knowledgearchive.dto.TodayReviewResponse;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.ReviewScheduleRepository;
import com.archive.knowledgearchive.repository.UserRepository;
import com.archive.knowledgearchive.support.MutableClock;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 복습(간격 반복) 테스트: 시계를 직접 넘겨 가며 "며칠 뒤"를 확인
@SpringBootTest
@ActiveProfiles("test")
@Transactional
@Import(ReviewServiceTest.ClockConfig.class)
class ReviewServiceTest {

    // 실제 시계 대신 날짜를 넘길 수 있는 시계를 우선(@Primary) 사용
    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            // 2026-12-01 10:00 (한국 시간)에서 시작
            return new MutableClock(Instant.parse("2026-12-01T01:00:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private DocumentService documentService;

    @Autowired
    private ReviewScheduleRepository reviewScheduleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MutableClock clock;

    @Autowired
    private EntityManager entityManager;

    private User owner;
    private User other;

    // 테스트마다 시작 날짜를 기억 (시계 빈은 테스트끼리 공유되므로 절대 날짜 대신 상대 날짜로 비교)
    private LocalDate start;

    @BeforeEach
    void setUp() {
        owner = userRepository.save(new User("owner", "owner@test.com", "encoded-password"));
        other = userRepository.save(new User("other", "other@test.com", "encoded-password"));
        start = LocalDate.now(clock);
    }

    // 자료 하나 만들고 id 반환
    private Long createDoc(String title) {
        return documentService.createDocument(owner.getId(), new DocumentRequest(title, "본문", null, List.of())).id();
    }

    @Test
    @DisplayName("복습을 시작하면 0단계, 내일이 첫 복습이고 다시 눌러도 일정이 초기화되지 않는다")
    void startReview() {
        Long doc = createDoc("JPA N+1");

        ReviewResponse first = reviewService.startReview(doc, owner.getId());
        ReviewResponse again = reviewService.startReview(doc, owner.getId());

        assertThat(first.active()).isTrue();
        assertThat(first.step()).isZero();
        assertThat(first.nextReviewOn()).isEqualTo(start.plusDays(1));
        assertThat(first.due()).isFalse();
        assertThat(again.nextReviewOn()).isEqualTo(first.nextReviewOn());
        assertThat(reviewScheduleRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("복습일 전에는 결과를 보낼 수 없다 (409)")
    void cannotReviewBeforeDue() {
        Long doc = createDoc("자료");
        reviewService.startReview(doc, owner.getId());

        assertThatThrownBy(() -> reviewService.submitResult(doc, owner.getId(), true))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REVIEW_NOT_DUE);
    }

    @Test
    @DisplayName("기억났어요를 누를수록 간격이 1 → 3 → 7 → 14 → 30 → 60일로 늘고, 마지막 단계에서는 60일로 유지된다")
    void rememberedIncreasesInterval() {
        Long doc = createDoc("자료");
        reviewService.startReview(doc, owner.getId());

        // 첫 복습일(내일)로 이동
        clock.plusDays(1);
        int[] expected = {3, 7, 14, 30, 60, 60};
        for (int i = 0; i < expected.length; i++) {
            LocalDate today = LocalDate.now(clock);
            ReviewResponse result = reviewService.submitResult(doc, owner.getId(), true);
            assertThat(result.step()).isEqualTo(Math.min(i + 1, 5));
            assertThat(result.nextReviewOn()).isEqualTo(today.plusDays(expected[i]));
            // 다음 복습일로 이동
            clock.plusDays(expected[i]);
        }
    }

    @Test
    @DisplayName("헷갈려요를 누르면 0단계로 돌아가 내일 다시 복습한다")
    void forgotResets() {
        Long doc = createDoc("자료");
        reviewService.startReview(doc, owner.getId());
        clock.plusDays(1);
        reviewService.submitResult(doc, owner.getId(), true);   // 1단계, 3일 뒤
        clock.plusDays(3);

        ReviewResponse result = reviewService.submitResult(doc, owner.getId(), false);

        assertThat(result.step()).isZero();
        assertThat(result.nextReviewOn()).isEqualTo(LocalDate.now(clock).plusDays(1));
    }

    @Test
    @DisplayName("오늘 복습 목록에는 예정일이 오늘이거나 지난 자료만, 오래 밀린 순으로 나온다")
    void todayReviews() {
        Long older = createDoc("먼저 등록");
        reviewService.startReview(older, owner.getId());
        clock.plusDays(1);
        Long newer = createDoc("나중 등록");
        reviewService.startReview(newer, owner.getId());
        Long notYet = createDoc("아직");

        // 하루 더 지남: older는 1일 밀림, newer는 오늘, notYet은 복습 목록에 없음
        clock.plusDays(1);
        TodayReviewResponse today = reviewService.getTodayReviews(owner.getId());

        assertThat(today.count()).isEqualTo(2);
        assertThat(today.items()).extracting("title").containsExactly("먼저 등록", "나중 등록");
        assertThat(today.items()).extracting("overdueDays").containsExactly(1L, 0L);
        // 다른 사용자에게는 보이지 않음
        assertThat(reviewService.getTodayReviews(other.getId()).count()).isZero();
        assertThat(notYet).isNotNull();
    }

    @Test
    @DisplayName("다른 사용자의 자료는 복습에 넣거나 결과를 보낼 수 없다 (404)")
    void otherUserCannotReview() {
        Long doc = createDoc("자료");
        reviewService.startReview(doc, owner.getId());
        clock.plusDays(1);

        assertThatThrownBy(() -> reviewService.startReview(doc, other.getId()))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DOCUMENT_NOT_FOUND);
        assertThatThrownBy(() -> reviewService.submitResult(doc, other.getId(), true))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("복습을 중단하거나 자료를 삭제하면 복습 일정도 사라진다")
    void stopAndDeleteRemoveSchedule() {
        Long stopped = createDoc("중단할 자료");
        Long deleted = createDoc("삭제할 자료");
        reviewService.startReview(stopped, owner.getId());
        reviewService.startReview(deleted, owner.getId());
        entityManager.flush();
        entityManager.clear();

        reviewService.stopReview(stopped, owner.getId());
        documentService.deleteDocument(deleted, owner.getId());
        entityManager.flush();
        entityManager.clear();

        assertThat(reviewService.getReview(stopped, owner.getId()).active()).isFalse();
        assertThat(reviewScheduleRepository.count()).isZero();
    }

    @Test
    @DisplayName("복습 전체 목록에는 오늘 할 것과 예정된 것이 모두 다음 복습일 순으로 나오고, 남의 복습은 없다")
    void allReviews() {
        Long older = createDoc("오늘 할 자료");
        reviewService.startReview(older, owner.getId());
        clock.plusDays(1);
        // 하루 지난 뒤 등록 → 내일이 첫 복습 (아직 예정)
        Long newer = createDoc("예정된 자료");
        reviewService.startReview(newer, owner.getId());

        ReviewListResponse all = reviewService.getAllReviews(owner.getId());

        assertThat(all.dueCount()).isEqualTo(1);
        assertThat(all.maxStep()).isEqualTo(5);
        assertThat(all.items()).extracting("title").containsExactly("오늘 할 자료", "예정된 자료");
        assertThat(all.items()).extracting("due").containsExactly(true, false);
        // 예정된 자료는 하루 남음 → overdueDays = -1
        assertThat(all.items().get(1).overdueDays()).isEqualTo(-1L);
        assertThat(reviewService.getAllReviews(other.getId()).items()).isEmpty();
    }
}
