package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.entity.PasswordResetToken;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.mail.PasswordResetMailEvent;
import com.archive.knowledgearchive.repository.PasswordResetTokenRepository;
import com.archive.knowledgearchive.repository.RefreshTokenRepository;
import com.archive.knowledgearchive.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 비밀번호 찾기 테스트: 메일 요청(가입 여부 숨김·연타 방지) → 링크로 변경(한 번만, 만료, 모든 기기 로그아웃)
// 메일은 실제로 보내지 않고, 발행된 이벤트에서 링크를 꺼내 확인
@SpringBootTest
@ActiveProfiles("test")
@Transactional
@RecordApplicationEvents
class PasswordResetServiceTest {

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository resetTokenRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // 테스트 중 발행된 이벤트 기록
    @Autowired
    private ApplicationEvents events;

    private User user;

    @BeforeEach
    void setUp() {
        user = userRepository.save(new User("tester", "tester@example.com", passwordEncoder.encode("oldPassword1")));
    }

    @Test
    @DisplayName("가입된 이메일이면 링크가 담긴 메일 이벤트를 발행한다 (대소문자·공백 무시)")
    void requestSendsMail() {
        passwordResetService.requestReset("  Tester@Example.com ");

        List<PasswordResetMailEvent> mails = mails();
        assertThat(mails).hasSize(1);
        assertThat(mails.get(0).email()).isEqualTo("tester@example.com");
        assertThat(mails.get(0).link()).startsWith("http://localhost:5173/reset-password?token=");
        assertThat(resetTokenRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("가입하지 않은 이메일은 오류 없이 조용히 끝난다 (가입 여부를 알 수 없게)")
    void unknownEmailIsSilent() {
        passwordResetService.requestReset("nobody@example.com");

        assertThat(mails()).isEmpty();
        assertThat(resetTokenRepository.count()).isZero();
    }

    @Test
    @DisplayName("1분 안에 다시 요청하면 메일을 또 보내지 않는다")
    void cooldown() {
        passwordResetService.requestReset("tester@example.com");
        passwordResetService.requestReset("tester@example.com");

        assertThat(mails()).hasSize(1);
    }

    @Test
    @DisplayName("링크로 비밀번호를 바꾸면 새 비밀번호로만 로그인되고, 모든 기기의 로그인이 풀린다")
    void confirmChangesPassword() {
        refreshTokenService.issue(user.getId());
        passwordResetService.requestReset("tester@example.com");

        passwordResetService.confirmReset(tokenFromMail(), "newPassword1");

        User changed = userRepository.findById(user.getId()).orElseThrow();
        assertThat(passwordEncoder.matches("newPassword1", changed.getPassword())).isTrue();
        assertThat(passwordEncoder.matches("oldPassword1", changed.getPassword())).isFalse();
        assertThat(refreshTokenRepository.count()).isZero();
        assertThat(resetTokenRepository.count()).isZero();
    }

    @Test
    @DisplayName("같은 링크는 두 번 쓸 수 없다")
    void tokenIsSingleUse() {
        passwordResetService.requestReset("tester@example.com");
        String token = tokenFromMail();
        passwordResetService.confirmReset(token, "newPassword1");

        assertThatThrownBy(() -> passwordResetService.confirmReset(token, "another123"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_RESET_TOKEN);
    }

    @Test
    @DisplayName("30분이 지난 링크나 엉뚱한 값은 거절한다")
    void expiredOrWrongToken() {
        // 31분 전에 만든 토큰을 직접 저장
        String raw = "expired-token-value";
        LocalDateTime created = LocalDateTime.now().minusMinutes(31);
        resetTokenRepository.save(new PasswordResetToken(user, PasswordResetService.hash(raw), created, created.plusMinutes(30)));

        assertThatThrownBy(() -> passwordResetService.confirmReset(raw, "newPassword1"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_RESET_TOKEN);
        assertThatThrownBy(() -> passwordResetService.confirmReset("wrong", "newPassword1"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_RESET_TOKEN);
    }

    // 발행된 메일 이벤트 목록
    private List<PasswordResetMailEvent> mails() {
        return events.stream(PasswordResetMailEvent.class).toList();
    }

    // 마지막 메일 링크에서 토큰 꺼내기
    private String tokenFromMail() {
        List<PasswordResetMailEvent> mails = mails();
        String link = mails.get(mails.size() - 1).link();
        return link.substring(link.indexOf("token=") + "token=".length());
    }
}
