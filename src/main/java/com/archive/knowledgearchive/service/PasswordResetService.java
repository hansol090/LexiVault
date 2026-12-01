package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.entity.PasswordResetToken;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.mail.PasswordResetMailEvent;
import com.archive.knowledgearchive.repository.PasswordResetTokenRepository;
import com.archive.knowledgearchive.repository.RefreshTokenRepository;
import com.archive.knowledgearchive.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

// 비밀번호 찾기: 재설정 메일 요청 → 링크의 토큰으로 새 비밀번호 설정
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    // 링크 유효 시간 30분
    static final long EXPIRES_MINUTES = 30;

    // 같은 계정으로 다시 요청할 수 있는 간격 (메일 폭탄 방지)
    static final long COOLDOWN_SECONDS = 60;

    // 추측할 수 없는 난수 생성기
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    // 메일 링크의 앞부분 (예: http://3.24.223.58 → http://3.24.223.58/reset-password?token=...)
    private final String frontendUrl;

    // 메일을 실제로 보낼 수 있는지 (메일 계정이 설정됐거나, 개발용으로 링크를 로그에 찍는 경우)
    private final boolean mailEnabled;

    public PasswordResetService(UserRepository userRepository,
                                PasswordResetTokenRepository resetTokenRepository,
                                RefreshTokenRepository refreshTokenRepository,
                                PasswordEncoder passwordEncoder,
                                ApplicationEventPublisher eventPublisher,
                                Clock clock,
                                @Value("${app.frontend-url}") String frontendUrl,
                                @Value("${spring.mail.username:}") String mailUsername,
                                @Value("${app.mail.log-link:false}") boolean logLink) {
        this.userRepository = userRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        // 끝의 / 제거 (http://a.com/ + /reset-password → //가 되지 않게)
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
        this.mailEnabled = !mailUsername.isBlank() || logLink;
    }

    // 재설정 메일 요청
    // 가입하지 않은 이메일이어도 똑같이 성공으로 끝냄 → "이 이메일이 가입돼 있는지"를 알아낼 수 없게 (계정 열거 방지)
    @Transactional
    public void requestReset(String email) {
        // 메일을 보낼 수 없는 서버면 "보냈어요"라고 거짓 안내하지 않고 알림
        // (가입 여부와 관계없이 모두에게 같은 응답이라 계정 정보는 드러나지 않음)
        if (!mailEnabled) {
            throw new CustomException(ErrorCode.MAIL_DISABLED);
        }
        Optional<User> found = userRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT));
        if (found.isEmpty()) {
            return;
        }
        User user = found.get();
        LocalDateTime now = LocalDateTime.now(clock);

        // 1분 안에 다시 요청하면 조용히 무시 (응답은 같게)
        if (resetTokenRepository.existsByUser_IdAndCreatedAtAfter(user.getId(), now.minusSeconds(COOLDOWN_SECONDS))) {
            return;
        }

        // 새 링크를 보내면 이전 링크는 무효
        resetTokenRepository.deleteByUserId(user.getId());
        String rawToken = generateRawToken();
        resetTokenRepository.save(new PasswordResetToken(user, hash(rawToken), now, now.plusMinutes(EXPIRES_MINUTES)));

        // 커밋 후 별도 스레드에서 메일 발송 (PasswordResetMailer)
        String link = frontendUrl + "/reset-password?token=" + rawToken;
        eventPublisher.publishEvent(new PasswordResetMailEvent(user.getEmail(), user.getName(), link));
    }

    // 새 비밀번호 설정: 토큰 확인 → 한 번 쓰면 삭제 → 비밀번호 변경 → 모든 기기 로그아웃
    @Transactional
    public void confirmReset(String rawToken, String newPassword) {
        String tokenHash = hash(rawToken);
        PasswordResetToken token = resetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_RESET_TOKEN));
        // 삭제 개수가 0이면 동시에 들어온 다른 요청이 먼저 썼다는 뜻 → 한 링크로 두 번 바꾸지 못하게
        if (resetTokenRepository.deleteByTokenHash(tokenHash) == 0) {
            throw new CustomException(ErrorCode.INVALID_RESET_TOKEN);
        }
        if (token.isExpired(LocalDateTime.now(clock))) {
            throw new CustomException(ErrorCode.INVALID_RESET_TOKEN);
        }

        User user = token.getUser();
        user.changePassword(passwordEncoder.encode(newPassword));
        // 남은 재설정 링크도 무효
        resetTokenRepository.deleteByUserId(user.getId());
        // 이미 로그인된 기기(누군가 비밀번호를 알고 로그인했을 수도 있음)도 전부 로그아웃
        refreshTokenRepository.deleteByUserId(user.getId());
    }

    // 매일 새벽 4시 10분에 만료된 재설정 토큰 정리
    @Scheduled(cron = "0 10 4 * * *", zone = "${app.time-zone:Asia/Seoul}")
    @Transactional
    public void deleteExpiredTokens() {
        int deleted = resetTokenRepository.deleteExpired(LocalDateTime.now(clock));
        if (deleted > 0) {
            log.info("만료된 비밀번호 재설정 토큰 {}개 정리", deleted);
        }
    }

    // 무작위 토큰 원문 (32바이트, URL에 안전한 글자)
    private static String generateRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // 토큰 원문 → SHA-256 해시 (테스트에서도 쓰도록 패키지 공개)
    static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
        }
    }
}
