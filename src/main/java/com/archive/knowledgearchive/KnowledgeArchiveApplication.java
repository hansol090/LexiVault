package com.archive.knowledgearchive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
// @Scheduled 작업(만료 토큰 정리 등)을 켜는 설정
@EnableScheduling
public class KnowledgeArchiveApplication {

	public static void main(String[] args) {
		SpringApplication.run(KnowledgeArchiveApplication.class, args);
	}

}
