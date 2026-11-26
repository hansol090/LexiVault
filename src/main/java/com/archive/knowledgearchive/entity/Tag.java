package com.archive.knowledgearchive.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Locale;

// 사용자별 태그 (예: "Spring", "JPA")
// 같은 사용자 안에서는 대소문자만 다른 태그를 하나로 취급하기 위해 (user_id, normalized_name)에 유니크 제약을 건다
@Entity
@Table(
    name = "tags",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_tags_user_normalized_name",
            columnNames = {"user_id", "normalized_name"}
        )
    }
)
public class Tag {

    // 태그 최대 길이 (DTO 검증과 DB 컬럼 길이를 함께 맞추기 위한 상수)
    public static final int MAX_NAME_LENGTH = 30;

    // 기본키 (DB가 자동으로 1, 2, 3... 증가)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 화면에 보여줄 태그 이름 (처음 입력한 모양 그대로, 예: "Spring")
    @Column(nullable = false, length = MAX_NAME_LENGTH)
    private String name;

    // 비교·중복 확인용 이름 (소문자로 통일, 예: "spring")
    @Column(name = "normalized_name", nullable = false, length = MAX_NAME_LENGTH)
    private String normalizedName;

    // 태그를 만든 사용자 (태그는 사용자마다 따로 관리)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 태그가 처음 만들어진 시각
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // JPA가 DB 조회 결과로 객체를 만들 때 쓰는 기본 생성자 (외부 사용 금지)
    protected Tag() {
    }

    // 새 태그 생성: 표시용 이름과 비교용 이름을 함께 저장
    public Tag(String name, User user) {
        // 표시용 이름 (앞뒤 공백 제거)
        this.name = name.trim();
        // 비교용 이름 (소문자)
        this.normalizedName = normalize(name);
        // 소유자
        this.user = user;
    }

    // 태그 이름을 비교용 형태로 바꾸는 공통 함수 (공백 제거 + 소문자, 언어 설정과 무관하게 Locale.ROOT 사용)
    public static String normalize(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    // 태그 이름 변경: 표시용 이름과 비교용 이름을 함께 바꿈 (변경 감지로 UPDATE)
    public void rename(String newName) {
        this.name = newName.trim();
        this.normalizedName = normalize(newName);
    }

    // DB에 처음 저장되기 직전에 생성 시각 기록
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getNormalizedName() {
        return normalizedName;
    }

    public User getUser() {
        return user;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
