package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    // 해시로 토큰 기록 찾기
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // 해시로 토큰 기록 삭제 후 삭제된 개수 반환 (회전·로그아웃용)
    // 같은 토큰으로 동시에 두 번 요청하면 한쪽만 1을 받아서, 한 토큰이 두 번 쓰이는 것을 막을 수 있음
    @Modifying
    @Query("delete from RefreshToken r where r.tokenHash = :tokenHash")
    int deleteByTokenHash(@Param("tokenHash") String tokenHash);

    // 사용자의 토큰 전부 삭제 (비밀번호를 재설정하면 모든 기기에서 로그아웃)
    @Modifying
    @Query("delete from RefreshToken r where r.user.id = :userId")
    int deleteByUserId(@Param("userId") Long userId);

    // 만료된 토큰 기록을 한 번에 삭제 (매일 정리 작업용)
    @Modifying
    @Query("delete from RefreshToken r where r.expiresAt < :now")
    int deleteExpired(@Param("now") LocalDateTime now);
}
