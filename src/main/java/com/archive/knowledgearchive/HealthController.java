package com.archive.knowledgearchive;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// 서버 상태 확인(헬스체크) API
// 배포 직후 자동 점검(GitHub Actions)이나 모니터링 도구가 "서버와 DB가 살아 있는지" 확인할 때 호출
// 토큰 없이 호출 가능 (SecurityConfig에서 GET /api/health 공개), DB 이름 같은 내부 정보는 응답에 넣지 않음
@Tag(name = "상태 확인", description = "서버·DB 헬스체크")
@RestController
public class HealthController {

    // 헬스체크 실패 원인을 서버 로그에만 남기기 위한 로거 (응답에는 원인을 노출하지 않음)
    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    // 간단한 SQL을 직접 실행하기 위한 스프링 도구
    private final JdbcTemplate jdbcTemplate;

    // 생성자 주입
    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // GET /api/health
    // DB에 "SELECT 1"을 보내 응답이 오면 200 {"status":"UP"}, 실패하면 503 {"status":"DOWN"}
    @Operation(summary = "헬스체크", description = "서버와 DB 연결 상태를 확인합니다. 정상이면 200, DB 연결 실패면 503을 반환합니다.")
    @SecurityRequirements
    @GetMapping("/api/health")
    public ResponseEntity<Map<String, String>> health() {
        try {
            // 가장 가벼운 쿼리로 DB 연결 확인
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            // 정상 → 200 OK
            return ResponseEntity.ok(Map.of("status", "UP"));
        } catch (Exception e) {
            // DB 연결 실패 원인은 로그에만 기록
            log.warn("헬스체크 실패: DB 연결 불가", e);
            // 503 Service Unavailable: "지금은 서비스할 수 없음" (모니터링 도구가 장애로 인식)
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("status", "DOWN"));
        }
    }
}
