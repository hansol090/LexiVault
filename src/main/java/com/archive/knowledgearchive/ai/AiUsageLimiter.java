package com.archive.knowledgearchive.ai;

import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// 사용자별 하루 AI 호출 횟수 제한
// 회원가입이 열려 있는 공개 사이트라, 한 사람이 무료 API 한도를 다 써 버리는 것을 막기 위함
// 서버 메모리에 저장 → 서버를 재시작하면 초기화, 서버가 여러 대면 각자 셈 (지금은 한 대라 충분)
@Component
public class AiUsageLimiter {

    // 사용자 ID → (날짜, 그날 사용 횟수)
    private final Map<Long, Usage> usages = new ConcurrentHashMap<>();

    // 하루 허용 횟수
    private final int dailyLimit;

    // 한국 시간 기준 "오늘"
    private final Clock clock;

    public AiUsageLimiter(@Value("${ai.daily-limit-per-user:20}") int dailyLimit, Clock clock) {
        this.dailyLimit = dailyLimit;
        this.clock = clock;
    }

    // 한 번 사용 (한도를 넘으면 429)
    // compute: 같은 사용자의 동시 요청이 와도 숫자가 꼬이지 않게 키 단위로 잠그고 계산
    public void consume(Long userId) {
        LocalDate today = LocalDate.now(clock);
        Usage updated = usages.compute(userId, (id, usage) -> {
            if (usage == null || !usage.date().equals(today)) {
                return new Usage(today, 1);
            }
            return new Usage(today, usage.count() + 1);
        });
        if (updated.count() > dailyLimit) {
            throw new CustomException(ErrorCode.AI_RATE_LIMITED);
        }
    }

    // 날짜별 사용 횟수 (불변 값)
    private record Usage(LocalDate date, int count) {
    }
}
