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

    private final SecretKey secretKey;
    // [리뷰:낮음] 만료 시간 하드코딩. @Value("${jwt.expiration-ms:3600000}") 처럼 설정으로 빼면 짧은 만료로 테스트하기도 쉬워짐.
    private final long expirationMillis = 1000L * 60 * 60; // 1시간

    // [리뷰:낮음] 환경변수명을 직접 참조하기보다 application.yml의 jwt.secret: ${JWT_SECRET} 를 거쳐 @Value("${jwt.secret}") 로 읽으면 설정이 한 곳에 모임.
    public JwtService(@Value("${JWT_SECRET}") String secret) {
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
