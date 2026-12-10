package com.archive.knowledgearchive.controller;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 로그인 유지(리프레시 토큰) 흐름 테스트: 발급 → 재발급(회전) → 재사용 거절 → 로그아웃 후 거절
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthApiTest {

    // 리프레시 토큰 쿠키 이름
    private static final String COOKIE = AuthController.REFRESH_COOKIE;

    @Autowired
    private WebApplicationContext context;

    // 가짜 HTTP 요청 도구
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() throws Exception {
        // Spring Security 필터까지 적용한 MockMvc
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        // 테스트용 회원가입 (로그인 테스트에 실제 BCrypt 비밀번호가 필요해서 API로 가입)
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "tester", "email": "tester@example.com", "password": "password123"}
                                """))
                .andExpect(status().isCreated());
    }

    // 로그인해서 응답에 담긴 리프레시 토큰 쿠키 값을 꺼내는 도우미 메서드
    private String loginAndGetRefreshToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "tester@example.com", "password": "password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getCookie(COOKIE).getValue();
    }

    @Test
    @DisplayName("비밀번호를 5번 연속 틀리면 맞는 비밀번호도 429로 막는다")
    void loginLockedAfterRepeatedFailures() throws Exception {
        // 다른 테스트와 잠금 기록이 섞이지 않도록 이 테스트 전용 계정으로 가입
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "locked", "email": "locked@example.com", "password": "password123"}
                                """))
                .andExpect(status().isCreated());

        // 틀린 비밀번호 5번 → 모두 401
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email": "locked@example.com", "password": "wrong-password"}
                                    """))
                    .andExpect(status().isUnauthorized());
        }

        // 6번째는 맞는 비밀번호여도 429 (대문자로 바꿔 넣어도 같은 이메일로 취급)
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "LOCKED@example.com", "password": "password123"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_LOCKED"));
    }

    @Test
    @DisplayName("로그인 상태 유지를 체크하지 않으면 유효 기간 없는 세션 쿠키(브라우저를 닫으면 삭제)를 준다")
    void loginWithoutRememberMeIssuesSessionCookie() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "tester@example.com", "password": "password123", "rememberMe": false}
                                """))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(COOKIE))
                // Max-Age가 없으면 MockMvc는 -1로 표시
                .andExpect(cookie().maxAge(COOKIE, -1));
    }

    @Test
    @DisplayName("로그인 상태 유지를 체크하면 14일짜리 쿠키를 준다")
    void loginWithRememberMeIssuesPersistentCookie() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "tester@example.com", "password": "password123", "rememberMe": true}
                                """))
                .andExpect(status().isOk())
                .andExpect(cookie().maxAge(COOKIE, 14 * 24 * 60 * 60));
    }

    @Test
    @DisplayName("비밀번호 재설정 요청은 가입 여부와 관계없이 204 (토큰 없이 호출 가능)")
    void passwordResetRequestAlways204() throws Exception {
        for (String email : new String[] {"tester@example.com", "nobody@example.com"}) {
            mockMvc.perform(post("/api/auth/password-reset/request")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\": \"" + email + "\"}"))
                    .andExpect(status().isNoContent());
        }
    }

    @Test
    @DisplayName("로그인하면 본문에 액세스 토큰, HttpOnly·SameSite=Strict 쿠키에 리프레시 토큰을 준다")
    void loginIssuesRefreshCookie() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "tester@example.com", "password": "password123"}
                                """))
                .andExpect(status().isOk())
                // 본문: 액세스 토큰
                .andExpect(jsonPath("$.token").isNotEmpty())
                // 쿠키: 리프레시 토큰 (JavaScript가 못 읽고, 다른 사이트 요청엔 안 붙고, /api/auth에만 전송)
                .andExpect(cookie().exists(COOKIE))
                .andExpect(cookie().httpOnly(COOKIE, true))
                .andExpect(cookie().sameSite(COOKIE, "Strict"))
                .andExpect(cookie().path(COOKIE, "/api/auth"));
    }

    @Test
    @DisplayName("리프레시 토큰으로 새 액세스 토큰을 받고, 쓴 리프레시 토큰은 새것으로 바뀐다(회전)")
    void refreshRotatesToken() throws Exception {
        // given: 로그인해서 받은 리프레시 토큰
        String oldToken = loginAndGetRefreshToken();

        // when: 그 쿠키로 재발급 요청
        MvcResult result = mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, oldToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.email").value("tester@example.com"))
                .andReturn();

        // then: 새 리프레시 토큰 쿠키가 왔고, 이전 값과 다름
        String newToken = result.getResponse().getCookie(COOKIE).getValue();
        assertThat(newToken).isNotBlank().isNotEqualTo(oldToken);
    }

    @Test
    @DisplayName("이미 한 번 쓴 리프레시 토큰을 다시 쓰면 401 (탈취된 토큰 재사용 차단)")
    void reusedRefreshTokenIsRejected() throws Exception {
        // given: 한 번 사용한 토큰
        String oldToken = loginAndGetRefreshToken();
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, oldToken)))
                .andExpect(status().isOk());

        // when & then: 같은 토큰으로 다시 요청하면 거절
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, oldToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    @DisplayName("로그아웃하면 쿠키를 지우고, 그 리프레시 토큰은 더 이상 쓸 수 없다")
    void logoutRevokesToken() throws Exception {
        // given
        String token = loginAndGetRefreshToken();

        // when: 로그아웃 → 204 + 유효 기간 0인 쿠키(삭제)
        mockMvc.perform(post("/api/auth/logout").cookie(new Cookie(COOKIE, token)))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(COOKIE, 0));

        // then: 그 토큰으로 재발급 불가
        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie(COOKIE, token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("쿠키 없이 재발급을 요청하면 401")
    void refreshWithoutCookie() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }
}
