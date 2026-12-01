package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

// 비밀번호 재설정 토큰 조회·삭제
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    // 해시로 토큰 찾기 (재설정 화면에서 링크 확인)
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    // 최근에 이미 요청했는지 (기준 시각 이후 발급된 토큰이 있는지) → 메일 연타 방지
    boolean existsByUser_IdAndCreatedAtAfter(Long userId, LocalDateTime after);

    // 해시로 삭제 후 삭제 개수 반환 (동시에 두 번 쓰면 한쪽만 1을 받음 → 한 번만 사용)
    @Modifying
    @Query("delete from PasswordResetToken t where t.tokenHash = :tokenHash")
    int deleteByTokenHash(@Param("tokenHash") String tokenHash);

    // 사용자의 토큰 전부 삭제 (새 링크를 보내면 이전 링크는 무효, 비밀번호를 바꾸면 남은 링크도 무효)
    @Modifying
    @Query("delete from PasswordResetToken t where t.user.id = :userId")
    int deleteByUserId(@Param("userId") Long userId);

    // 만료된 토큰 정리 (매일 새벽)
    @Modifying
    @Query("delete from PasswordResetToken t where t.expiresAt < :now")
    int deleteExpired(@Param("now") LocalDateTime now);
}
