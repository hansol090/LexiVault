package com.archive.knowledgearchive.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

// 비밀번호 재설정 토큰 (메일 링크에 들어가는 일회용 값, 30분 유효)
// 리프레시 토큰과 같이 원문은 저장하지 않고 해시만 저장 → DB가 유출돼도 링크를 만들 수 없음
@Entity
@Table(
        name = "password_reset_tokens",
        uniqueConstraints = @UniqueConstraint(name = "uk_password_reset_tokens_hash", columnNames = "token_hash"))
public class PasswordResetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 토큰 주인 (회원이 삭제되면 함께 삭제)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    // 토큰 원문의 SHA-256 해시
    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    // 만료 시각
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    // 발급 시각 (연달아 요청하는 것을 막는 기준)
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected PasswordResetToken() {
    }

    // 시각을 직접 받음: 서비스가 주입받은 시계(Clock)로 정해서 테스트에서 시간을 조절할 수 있게
    public PasswordResetToken(User user, String tokenHash, LocalDateTime createdAt, LocalDateTime expiresAt) {
        this.user = user;
        this.tokenHash = tokenHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    // 기준 시각에 이미 만료됐는지
    public boolean isExpired(LocalDateTime now) {
        return !expiresAt.isAfter(now);
    }

    public User getUser() {
        return user;
    }
}
