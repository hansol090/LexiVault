package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.LoginResponse;
import com.archive.knowledgearchive.entity.RefreshToken;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.RefreshTokenRepository;
import com.archive.knowledgearchive.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

// 리프레시 토큰 발급·회전·폐기를 담당하는 서비스
// - 발급: 로그인할 때 무작위 토큰을 만들어 해시만 DB에 저장
// - 회전: 토큰을 쓰면 즉시 폐기하고 새 토큰을 발급 (한 번 쓴 토큰은 다시 못 씀)
// - 폐기: 로그아웃할 때 DB에서 삭제 → 서버 쪽에서도 확실히 로그아웃
@Service
@Transactional
public class RefreshTokenService {

    // 만료 토큰 정리 결과를 남기는 로거
    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    // 추측할 수 없는 난수를 만드는 생성기 (일반 Random보다 보안용으로 안전)
    private static final SecureRandom RANDOM = new SecureRandom();

    // 토큰 원문 길이 (32바이트 = 256비트)
    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final JwtService jwtService;

    // 리프레시 토큰 유효 기간(일), application.yml의 jwt.refresh-expiration-days
    private final long refreshExpirationDays;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            UserRepository userRepository,
            JwtService jwtService,
            @Value("${jwt.refresh-expiration-days}") long refreshExpirationDays) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.refreshExpirationDays = refreshExpirationDays;
    }

    // "로그인 상태 유지"를 안 했을 때 서버 쪽 유효 기간 (쿠키는 브라우저를 닫으면 사라지지만, 창을 계속 열어 둬도 하루면 만료)
    private static final long SESSION_ONLY_DAYS = 1;

    // 회전 결과: 새 액세스 토큰이 담긴 로그인 응답 + 쿠키로 내려줄 새 리프레시 토큰 원문 + 로그인 유지 여부
    public record RotationResult(LoginResponse response, String refreshToken, boolean rememberMe) {
    }

    // 로그인 유지로 발급 (기존 호출용)
    public String issue(Long userId) {
        return issue(userId, true);
    }

    // 로그인 성공 시 새 리프레시 토큰 발급 → 원문을 반환 (원문은 쿠키로만 전달하고 DB에는 해시만 저장)
    // rememberMe: 체크하면 14일, 안 하면 하루
    public String issue(Long userId, boolean rememberMe) {
        // 사용자 엔티티 참조 (실제 조회 없이 외래키만 필요하므로 프록시 사용)
        User user = userRepository.getReferenceById(userId);
        // 무작위 토큰 원문 생성
        String rawToken = generateRawToken();
        // 해시와 만료 시각만 저장
        long days = rememberMe ? refreshExpirationDays : SESSION_ONLY_DAYS;
        refreshTokenRepository.save(new RefreshToken(user, hash(rawToken), LocalDateTime.now().plusDays(days), rememberMe));
        return rawToken;
    }

    // 리프레시 토큰으로 새 액세스 토큰 발급 + 리프레시 토큰 교체(회전)
    public RotationResult rotate(String rawToken) {
        // 쿠키가 없으면 다시 로그인 필요
        if (rawToken == null || rawToken.isBlank()) {
            throw new CustomException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        String tokenHash = hash(rawToken);

        // 저장된 토큰 찾기 (없으면 이미 쓰였거나 로그아웃된 토큰)
        RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_REFRESH_TOKEN));

        // 쓰자마자 삭제 (삭제 건수가 0이면 동시에 들어온 다른 요청이 먼저 썼다는 뜻 → 거절)
        if (refreshTokenRepository.deleteByTokenHash(tokenHash) == 0) {
            throw new CustomException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 만료된 토큰이면 거절 (위에서 이미 삭제됨)
        if (stored.isExpired(LocalDateTime.now())) {
            throw new CustomException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 토큰 주인으로 새 액세스 토큰 발급
        User user = stored.getUser();
        String accessToken = jwtService.generateToken(user.getId(), user.getEmail());

        // 새 리프레시 토큰 발급 (처음 로그인할 때 고른 "로그인 상태 유지" 그대로)
        String newRefreshToken = issue(user.getId(), stored.isRememberMe());

        // 로그인 응답과 같은 모양으로 반환 (프론트가 사용자 정보도 갱신할 수 있게)
        LoginResponse response = new LoginResponse(user.getId(), user.getName(), user.getEmail(), accessToken);
        return new RotationResult(response, newRefreshToken, stored.isRememberMe());
    }

    // 로그아웃: 해당 리프레시 토큰 삭제 (없거나 이미 지워졌어도 에러 없이 끝냄)
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokenRepository.deleteByTokenHash(hash(rawToken));
    }

    // 매일 새벽 4시에 만료된 토큰 기록 정리 (DB에 쓸모없는 행이 쌓이지 않도록)
    @Scheduled(cron = "0 0 4 * * *")
    public void deleteExpiredTokens() {
        int deleted = refreshTokenRepository.deleteExpired(LocalDateTime.now());
        log.info("만료된 리프레시 토큰 {}개 정리", deleted);
    }

    // 추측할 수 없는 무작위 토큰 원문 생성 (URL·쿠키에 안전한 base64url 글자)
    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // 토큰 원문 → SHA-256 해시(16진수 64자)
    // 비밀번호와 달리 토큰은 이미 충분히 긴 무작위 값이라 BCrypt 같은 느린 해시가 필요 없음
    private String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // SHA-256은 모든 Java에 기본으로 있으므로 실제로는 일어나지 않음
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
        }
    }
}
