package com.archive.knowledgearchive.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

// 리프레시 토큰 (로그인 유지용, 14일 유효)
// 토큰 원문은 저장하지 않고 SHA-256 해시만 저장 → DB가 유출돼도 원문 토큰으로 로그인할 수 없음
@Entity
@Table(
        name = "refresh_tokens",
        uniqueConstraints = @UniqueConstraint(name = "uk_refresh_tokens_token_hash", columnNames = "token_hash"))
public class RefreshToken {

    // 기본키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 토큰 주인 (한 사용자가 여러 기기에서 로그인하면 토큰도 여러 개)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 토큰 원문의 SHA-256 해시 (16진수 64자)
    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    // 만료 시각
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    // 발급 시각
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // "로그인 상태 유지"를 체크하고 로그인했는지 (재발급할 때도 같은 방식으로 쿠키를 내려주기 위해 기억)
    @Column(name = "remember_me", nullable = false, columnDefinition = "boolean default true")
    private boolean rememberMe = true;

    // JPA용 기본 생성자 (외부에서 빈 객체를 만들지 못하게 protected)
    protected RefreshToken() {
    }

    // 새 리프레시 토큰 기록 생성
    public RefreshToken(User user, String tokenHash, LocalDateTime expiresAt, boolean rememberMe) {
        this.user = user;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.rememberMe = rememberMe;
    }

    // 저장 직전에 발급 시각 기록
    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // 기준 시각에 이미 만료됐는지
    public boolean isExpired(LocalDateTime now) {
        return !expiresAt.isAfter(now);
    }

    public User getUser() {
        return user;
    }

    public boolean isRememberMe() {
        return rememberMe;
    }
}
