package com.archive.knowledgearchive;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// 스프링 설정 전체가 에러 없이 올라오는지 확인하는 기본 테스트
// @ActiveProfiles("test"): 실제 PostgreSQL·환경변수 대신 H2와 테스트용 JWT 키(application-test.yml)를 사용
@SpringBootTest
@ActiveProfiles("test")
class KnowledgeArchiveApplicationTests {

	// 서버 설정(빈 생성, DB 연결, 보안 설정)이 모두 성공하면 통과
	@Test
	void contextLoads() {
	}

}
