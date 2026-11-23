// [리뷰] 시크릿 길이(32바이트 이상) 검증까지 넣은 점 아주 좋음.

package com.archive.knowledgearchive.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    // 토큰 서명·검증에 쓰는 비밀키
    private final SecretKey secretKey;

    // 토큰 유효 시간 (밀리초)
    private final long expirationMillis;

    // application.yml의 jwt.secret(환경변수 JWT_SECRET), jwt.expiration-ms(기본 1시간) 값을 주입받음
    // (설정이 yml 한 곳에 모여 있어 필요한 값이 한눈에 보이고, 만료 시간도 코드 수정 없이 바꿀 수 있음)
    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration-ms}") long expirationMillis) {
        // 만료 시간 저장
        this.expirationMillis = expirationMillis;

        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);

        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(
                    "JWT_SECRET은 UTF-8 기준 32바이트 이상이어야 합니다.");
        }

        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(Long userId, String email) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + expirationMillis);

        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", email)
                .issuedAt(now)
                .expiration(expiration)
                .signWith(secretKey)
                .compact();
    }
    
    // [리뷰:참고] 리프레시 토큰이 없어 1시간 뒤 무조건 재로그인. 지금 범위에선 충분하고, 다음 단계로 Refresh Token(HttpOnly 쿠키) 재발급 구조를 고려해볼 만함.
    public Long extractUserId(String token) {
        String subject = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();

        return Long.valueOf(subject);
    }
}
