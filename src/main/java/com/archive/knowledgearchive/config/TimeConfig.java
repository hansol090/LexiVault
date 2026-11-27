package com.archive.knowledgearchive.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

// "오늘"을 정하는 시계(Clock)를 한곳에서 만들어 주는 설정
// - 서버(EC2, 도커)는 UTC로 돌아가므로 LocalDate.now()를 그냥 쓰면 한국 시간 오전 9시 전에는 "어제"가 됨
// - Clock을 빈으로 주입받으면 테스트에서 날짜를 마음대로 넘길 수 있음
@Configuration
public class TimeConfig {

    // 사용자 기준 시간대 시계 (기본 Asia/Seoul, 환경 변수 APP_TIME_ZONE으로 변경 가능)
    @Bean
    public Clock clock(@Value("${app.time-zone:Asia/Seoul}") String timeZone) {
        return Clock.system(ZoneId.of(timeZone));
    }
}
