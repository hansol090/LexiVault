// [리뷰:낮음] 다른 컨트롤러는 controller 패키지에 있는데 이 클래스만 루트 패키지에 있음. controller 패키지로 옮겨 구조 통일 권장.

package com.archive.knowledgearchive;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of(
            "status", "UP",
            "service", "knowledge-archive"
        );
    }

    // [리뷰:중간] SecurityConfig에서 /api/health/** 를 permitAll 하지 않아 지금은 토큰이 있어야만 호출됨.
    // 배포 후 헬스체크(로드밸런서·모니터링)에 쓰려면 /api/health 는 공개하고, DB 이름이 노출되는 /api/health/db 는 인증 유지 권장.
    // 또 DB가 죽으면 queryForObject가 예외를 던져 500이 되므로 try-catch로 status: DOWN 을 반환해야 헬스체크 의미가 살아남.
    // (대안: spring-boot-starter-actuator 의 /actuator/health 사용)
    @GetMapping("/api/health/db")
    public Map<String, String> databaseHealth() {
        String databaseName = jdbcTemplate.queryForObject(
            "SELECT current_database()",
            String.class
        );

        return Map.of(
            "status", "UP",
            "database", databaseName
        );
    }
}
