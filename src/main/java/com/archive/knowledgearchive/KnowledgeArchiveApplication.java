package com.archive.knowledgearchive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.ZoneId;
import java.util.TimeZone;

@SpringBootApplication
// @Scheduled 작업(만료 토큰 정리 등)을 켜는 설정
@EnableScheduling
public class KnowledgeArchiveApplication {

	public static void main(String[] args) {
		// 서버(도커 컨테이너)는 UTC로 돌기 때문에, 그대로 두면 LocalDateTime.now()로 저장한 등록일·수정일이 한국 시간보다 9시간 이르게 찍힘
		// → 스프링이 뜨기 전에 JVM 기본 시간대를 app.time-zone(APP_TIME_ZONE, 기본 Asia/Seoul)과 같게 맞춰 모든 시각을 한 기준으로 통일
		String zone = System.getenv().getOrDefault("APP_TIME_ZONE", "Asia/Seoul");
		// 시간대 이름이 잘못됐으면 ZoneId.of에서 바로 예외가 나서 서버가 잘못된 시간대로 뜨지 않음
		TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(zone)));
		SpringApplication.run(KnowledgeArchiveApplication.class, args);
	}

}
