package com.archive.knowledgearchive.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

// 테스트용 시계: 원하는 만큼 날짜를 앞으로 넘길 수 있음 ("3일 뒤"를 기다리지 않고 바로 확인)
public class MutableClock extends Clock {

    // 지금 시계가 가리키는 순간
    private Instant instant;

    // 시간대 (실제 설정과 같은 Asia/Seoul)
    private final ZoneId zone;

    public MutableClock(Instant start, ZoneId zone) {
        this.instant = start;
        this.zone = zone;
    }

    // 시간을 n분 뒤로 넘김 (로그인 잠금이 풀리는지 확인할 때 사용)
    public void plusMinutes(long minutes) {
        instant = instant.plus(Duration.ofMinutes(minutes));
    }

    // 날짜를 n일 뒤로 넘김
    public void plusDays(long days) {
        instant = instant.plus(Duration.ofDays(days));
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new MutableClock(instant, zone);
    }

    @Override
    public Instant instant() {
        return instant;
    }
}
