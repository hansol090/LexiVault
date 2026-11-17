package com.archive.knowledgearchive;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// [리뷰:중간] contextLoads는 실제 PostgreSQL과 JWT_SECRET 환경변수가 있어야 통과함.
// 테스트용 설정(application-test.yml + H2 또는 Testcontainers)을 분리하고,
// DocumentService 소유권 검증(타인 문서 조회/수정/삭제 시 실패) 테스트를 추가하면 좋음.
@SpringBootTest
class KnowledgeArchiveApplicationTests {

	@Test
	void contextLoads() {
	}

}
