package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// 로그인 실패 횟수 제한: 같은 이메일로 비밀번호를 연달아 틀리면 잠시 로그인을 막음
// - 비밀번호를 계속 바꿔 넣어 보는 공격(무차별 대입)을 늦추기 위함
// - 가입하지 않은 이메일도 똑같이 세고 막음 → 잠금 여부로 가입 여부를 알 수 없음
// - 서버 메모리에 저장 → 재시작하면 초기화, 서버가 한 대라 충분 (여러 대면 Redis 같은 공용 저장소 필요)
@Component
public class LoginAttemptLimiter {

    // 이메일(정규화된 값) → 연속 실패 기록
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    // 잠그기 전까지 허용하는 연속 실패 횟수 (기본 5회)
    private final int maxFailures;

    // 잠금 시간이자, 실패 기록을 기억하는 시간 (기본 15분)
    private final Duration lockDuration;

    // 현재 시각 (테스트에서 시간을 넘길 수 있게 주입)
    private final Clock clock;

    public LoginAttemptLimiter(
            @Value("${auth.login.max-failures:5}") int maxFailures,
            @Value("${auth.login.lock-minutes:15}") long lockMinutes,
            Clock clock) {
        this.maxFailures = maxFailures;
        this.lockDuration = Duration.ofMinutes(lockMinutes);
        this.clock = clock;
    }

    // 로그인 시도 전에 확인: 잠겨 있으면 429
    // 비밀번호 검사보다 먼저 막으므로, 잠금 중에는 맞는 비밀번호를 넣어도 맞았는지 알 수 없음
    public void checkAllowed(String email) {
        Attempt attempt = attempts.get(email);
        if (attempt != null && attempt.failures() >= maxFailures && !isExpired(attempt, clock.instant())) {
            throw new CustomException(ErrorCode.LOGIN_LOCKED);
        }
    }

    // 실패 기록: 마지막 실패에서 lockDuration이 지났으면 1부터 다시 셈 (며칠에 걸친 실수로 잠기지 않게)
    // compute: 같은 이메일로 동시에 요청이 와도 숫자가 꼬이지 않게 키 단위로 잠그고 계산
    public void recordFailure(String email) {
        Instant now = clock.instant();
        attempts.compute(email, (key, attempt) -> {
            int failures = (attempt == null || isExpired(attempt, now)) ? 1 : attempt.failures() + 1;
            return new Attempt(failures, now);
        });
    }

    // 로그인 성공: 그동안의 실패 기록 삭제
    public void recordSuccess(String email) {
        attempts.remove(email);
    }

    // 오래된 기록 정리 (1시간마다): 없는 이메일로 계속 시도해도 메모리가 계속 쌓이지 않게
    @Scheduled(fixedRate = 60 * 60 * 1000)
    public void cleanup() {
        Instant now = clock.instant();
        attempts.values().removeIf(attempt -> isExpired(attempt, now));
    }

    // 마지막 실패에서 잠금 시간이 지났는지 (지났으면 잠금도 풀리고 횟수도 초기화)
    private boolean isExpired(Attempt attempt, Instant now) {
        return !now.isBefore(attempt.lastFailureAt().plus(lockDuration));
    }

    // 연속 실패 횟수와 마지막 실패 시각 (불변 값)
    private record Attempt(int failures, Instant lastFailureAt) {
    }
}
