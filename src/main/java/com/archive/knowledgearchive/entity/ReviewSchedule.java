package com.archive.knowledgearchive.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.time.LocalDateTime;

// 자료 한 개의 복습 일정 (간격 반복: 기억할수록 복습 간격이 1 → 3 → 7 → 14 → 30 → 60일로 늘어남)
// 자료(documents) 테이블과 분리한 이유: 복습 상태는 자료 내용과 바뀌는 시점이 다르고,
// 자료 행을 건드리지 않아야 자료의 "최종 수정 시각"이 복습 때문에 바뀌지 않음
@Entity
@Table(name = "review_schedules")
public class ReviewSchedule {

    // 단계별 다음 복습까지의 날 수 (0단계 = 처음 등록 또는 헷갈림 → 1일 뒤)
    public static final int[] INTERVAL_DAYS = {1, 3, 7, 14, 30, 60};

    // 마지막 단계 번호 (5단계부터는 계속 60일 간격)
    public static final int MAX_STEP = INTERVAL_DAYS.length - 1;

    // 기본키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 복습할 자료 (자료 하나에 일정 하나 → unique)
    // @OnDelete: 자료가 삭제되면 DB가 이 행도 함께 삭제 (ON DELETE CASCADE)
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Document document;

    // 일정 주인 (오늘 복습 목록을 사용자별로 빠르게 찾기 위해 직접 보관)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    // 현재 단계 (연속으로 기억한 횟수, 0 ~ MAX_STEP)
    @Column(name = "review_step", nullable = false)
    private int step;

    // 다음 복습 날짜 (이 날짜 이하면 "오늘 복습할 자료")
    @Column(name = "next_review_on", nullable = false)
    private LocalDate nextReviewOn;

    // 마지막으로 복습한 시각 (아직 한 번도 안 했으면 null)
    @Column(name = "last_reviewed_at")
    private LocalDateTime lastReviewedAt;

    // 복습 목록에 추가한 시각
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // JPA용 기본 생성자 (외부 사용 금지)
    protected ReviewSchedule() {
    }

    // 복습 시작: 0단계, 내일 첫 복습
    public ReviewSchedule(Document document, User user, LocalDate today) {
        this.document = document;
        this.user = user;
        this.step = 0;
        this.nextReviewOn = today.plusDays(INTERVAL_DAYS[0]);
    }

    // 저장 직전에 등록 시각 기록
    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // 오늘 복습할 차례인지 (예정일이 오늘이거나 이미 지남)
    public boolean isDue(LocalDate today) {
        return !nextReviewOn.isAfter(today);
    }

    // 기억났어요: 한 단계 올리고 그 단계 간격만큼 뒤로 (마지막 단계면 그대로 60일)
    public void remembered(LocalDate today, LocalDateTime now) {
        this.step = Math.min(step + 1, MAX_STEP);
        this.nextReviewOn = today.plusDays(INTERVAL_DAYS[step]);
        this.lastReviewedAt = now;
    }

    // 헷갈려요: 0단계로 돌아가 내일 다시
    public void forgot(LocalDate today, LocalDateTime now) {
        this.step = 0;
        this.nextReviewOn = today.plusDays(INTERVAL_DAYS[0]);
        this.lastReviewedAt = now;
    }

    public Long getId() {
        return id;
    }

    public Document getDocument() {
        return document;
    }

    public int getStep() {
        return step;
    }

    public LocalDate getNextReviewOn() {
        return nextReviewOn;
    }

    public LocalDateTime getLastReviewedAt() {
        return lastReviewedAt;
    }
}
