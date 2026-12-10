package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 로그인 실패 횟수 제한 단위 테스트: 스프링 없이 시계만 바꿔 가며 확인
class LoginAttemptLimiterTest {

    // 테스트용 이메일
    private static final String EMAIL = "tester@example.com";

    // 시간을 넘길 수 있는 시계
    private MutableClock clock;

    // 5회 실패 시 15분 잠금
    private LoginAttemptLimiter limiter;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-10T06:00:00Z"), ZoneId.of("Asia/Seoul"));
        limiter = new LoginAttemptLimiter(5, 15, clock);
    }

    // n번 실패 기록하는 도우미
    private void fail(int times) {
        for (int i = 0; i < times; i++) {
            limiter.recordFailure(EMAIL);
        }
    }

    @Test
    @DisplayName("4번까지 틀려도 막지 않는다")
    void allowsUnderLimit() {
        fail(4);
        assertThatCode(() -> limiter.checkAllowed(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("5번 연속 틀리면 429(LOGIN_LOCKED)로 막는다")
    void locksAtLimit() {
        fail(5);
        assertThatThrownBy(() -> limiter.checkAllowed(EMAIL))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.LOGIN_LOCKED);
    }

    @Test
    @DisplayName("잠금은 15분 뒤에 풀리고, 그 뒤 실패는 1부터 다시 센다")
    void unlocksAfterLockTime() {
        fail(5);
        clock.plusMinutes(15);
        assertThatCode(() -> limiter.checkAllowed(EMAIL)).doesNotThrowAnyException();

        // 풀린 뒤 한 번 더 틀려도 바로 잠기지 않음 (1회째로 셈)
        fail(1);
        assertThatCode(() -> limiter.checkAllowed(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("로그인에 성공하면 실패 횟수가 초기화된다")
    void successResetsCount() {
        fail(4);
        limiter.recordSuccess(EMAIL);
        fail(4);
        assertThatCode(() -> limiter.checkAllowed(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("다른 이메일의 실패는 서로 영향을 주지 않는다")
    void countsPerEmail() {
        fail(5);
        assertThatCode(() -> limiter.checkAllowed("other@example.com")).doesNotThrowAnyException();
    }
}
