package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.repository.UserRepository;
import com.archive.knowledgearchive.service.JwtService;
import com.jayway.jsonpath.JsonPath;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// HTTP 요청부터 보안 필터(JWT), 컨트롤러, 서비스, DB, 에러 응답까지 한 번에 검증하는 API 테스트
// MockMvc: 실제 서버를 띄우지 않고 가짜 HTTP 요청을 스프링에 보내 응답을 확인하는 도구
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DocumentApiTest {

    // 스프링 웹 설정 전체 (MockMvc를 만들 때 사용)
    @Autowired
    private WebApplicationContext context;

    // 테스트용 사용자를 바로 저장하기 위한 리포지토리
    @Autowired
    private UserRepository userRepository;

    // 테스트용 사용자의 토큰을 바로 발급하기 위한 서비스
    @Autowired
    private JwtService jwtService;

    // application-test.yml의 JWT 비밀키 (만료된 토큰을 직접 만들 때 사용)
    @Value("${JWT_SECRET}")
    private String jwtSecret;

    // 가짜 HTTP 요청을 보내는 도구
    private MockMvc mockMvc;

    // 자료 주인의 토큰
    private String ownerToken;

    // 다른 사용자의 토큰
    private String otherToken;

    @BeforeEach
    void setUp() {
        // MockMvc 생성 + Spring Security 필터 체인 적용 (JWT 필터와 401 처리까지 실제처럼 동작)
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // 사용자 두 명을 저장하고 각각의 토큰 발급 (로그인 API를 매번 거치지 않도록)
        User owner = userRepository.save(new User("owner", "owner@test.com", "encoded-password"));
        User other = userRepository.save(new User("other", "other@test.com", "encoded-password"));
        ownerToken = jwtService.generateToken(owner.getId(), owner.getEmail());
        otherToken = jwtService.generateToken(other.getId(), other.getEmail());
    }

    // "Bearer 토큰" 형식의 Authorization 헤더 값 만들기
    private String bearer(String token) {
        return "Bearer " + token;
    }

    // 자료를 등록하고 응답 JSON에서 새 자료의 id를 꺼내는 도우미 메서드
    private long createDocumentAs(String token, String json) throws Exception {
        String body = mockMvc.perform(post("/api/documents")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        // 응답 JSON의 id 값 읽기
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    @DisplayName("토큰 없이 보호된 API를 호출하면 401 + UNAUTHORIZED")
    void requestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("만료된 토큰이면 401 + TOKEN_EXPIRED (프론트가 '로그인 만료' 안내를 띄울 수 있게)")
    void requestWithExpiredToken() throws Exception {
        // given: 같은 비밀키로 서명했지만 만료 시각이 이미 지난 토큰
        Date past = new Date(System.currentTimeMillis() - 60_000);
        String expiredToken = Jwts.builder()
                .subject("1")
                .issuedAt(new Date(past.getTime() - 60_000))
                .expiration(past)
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        // when & then
        mockMvc.perform(get("/api/documents").header("Authorization", bearer(expiredToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
    }

    @Test
    @DisplayName("회원가입 후 로그인하면 토큰을 받고, 비밀번호가 틀리면 401 INVALID_CREDENTIALS")
    void signupAndLogin() throws Exception {
        // 회원가입 → 201 + JSON 응답 (이메일은 소문자로 정규화되어 저장)
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "tester", "email": "Tester@Example.com", "password": "password123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("tester@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist());

        // 소문자 이메일로 로그인 → 200 + 토큰 (이메일 대소문자 정규화 확인)
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "tester@example.com", "password": "password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        // 틀린 비밀번호 → 401
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "tester@example.com", "password": "wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    @DisplayName("같은 이메일로 다시 가입하면 409 DUPLICATE_EMAIL")
    void duplicateSignup() throws Exception {
        // setUp에서 이미 owner@test.com 저장됨 → 대문자로 가입 시도
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "dup", "email": "OWNER@test.com", "password": "password123"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
    }

    @Test
    @DisplayName("제목이 비어 있으면 400 + 필드별 메시지(errors.title)")
    void createWithBlankTitle() throws Exception {
        mockMvc.perform(post("/api/documents")
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": " ", "content": "본문"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors.title").exists());
    }

    @Test
    @DisplayName("자료를 등록하면 201과 정리된 태그를 돌려준다")
    void createDocument() throws Exception {
        mockMvc.perform(post("/api/documents")
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "JPA 정리", "content": "본문", "tags": ["#Spring", "spring", "JPA"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.tags.length()").value(2))
                .andExpect(jsonPath("$.tags[0]").value("Spring"))
                .andExpect(jsonPath("$.tags[1]").value("JPA"));
    }

    @Test
    @DisplayName("다른 사용자의 자료를 조회하면 403이 아니라 404 (존재 여부도 숨김)")
    void otherUserGets404() throws Exception {
        // given: owner의 자료
        long id = createDocumentAs(ownerToken, """
                {"title": "내 자료", "content": "본문"}
                """);

        // when & then: other의 토큰으로 조회 → 404
        mockMvc.perform(get("/api/documents/{id}", id).header("Authorization", bearer(otherToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));

        // 주인은 정상 조회
        mockMvc.perform(get("/api/documents/{id}", id).header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("삭제하면 204이고, 그 뒤 조회하면 404")
    void deleteDocument() throws Exception {
        // given
        long id = createDocumentAs(ownerToken, """
                {"title": "지울 자료", "content": "본문"}
                """);

        // when: 삭제 → 204 No Content
        mockMvc.perform(delete("/api/documents/{id}", id).header("Authorization", bearer(ownerToken)))
                .andExpect(status().isNoContent());

        // then: 다시 조회하면 404
        mockMvc.perform(get("/api/documents/{id}", id).header("Authorization", bearer(ownerToken)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("숫자 자리에 문자를 넣으면 500이 아니라 400")
    void invalidPathVariable() throws Exception {
        mockMvc.perform(get("/api/documents/abc").header("Authorization", bearer(ownerToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("목록은 페이지 형식(content, totalElements, hasNext)으로 응답한다")
    void listIsPaged() throws Exception {
        // given: 자료 3개
        for (int i = 1; i <= 3; i++) {
            createDocumentAs(ownerToken, "{\"title\": \"자료" + i + "\", \"content\": \"본문\"}");
        }

        // when & then: 2개씩 첫 페이지
        mockMvc.perform(get("/api/documents").param("size", "2").header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    @DisplayName("헬스체크는 토큰 없이 200 UP (배포 후 자동 점검용)")
    void healthCheckIsPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("PATCH /pin으로 고정하면 pinned=true로 응답하고, 값이 없으면 400")
    void pinDocument() throws Exception {
        long id = createDocumentAs(ownerToken, """
                {"title": "고정할 자료", "content": "본문"}
                """);

        // 고정 → 200 + pinned true
        mockMvc.perform(patch("/api/documents/{id}/pin", id)
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pinned": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinned").value(true));

        // pinned 값 없이 요청 → 400
        mockMvc.perform(patch("/api/documents/{id}/pin", id)
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
