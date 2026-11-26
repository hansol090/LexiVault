package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.LoginRequest;
import com.archive.knowledgearchive.dto.LoginResponse;
import com.archive.knowledgearchive.dto.SignupRequest;
import com.archive.knowledgearchive.dto.SignupResponse;
import com.archive.knowledgearchive.service.RefreshTokenService;
import com.archive.knowledgearchive.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

// Swagger UI에서 API를 묶어 보여줄 그룹 이름
@Tag(name = "인증", description = "회원가입·로그인·토큰 재발급·로그아웃")
@RestController
@RequestMapping("/api/auth")
// 인증 API는 토큰 없이 호출하므로 문서 전체에 걸린 JWT 인증 표시를 해제
@SecurityRequirements
public class AuthController {

    // 리프레시 토큰을 담는 쿠키 이름
    public static final String REFRESH_COOKIE = "refreshToken";

    // 쿠키를 보낼 경로: 인증 API에만 붙어 가게 해서 다른 요청에는 노출되지 않음
    private static final String REFRESH_COOKIE_PATH = "/api/auth";

    private final UserService userService;
    private final RefreshTokenService refreshTokenService;

    // 쿠키 유효 기간(일) = 리프레시 토큰 유효 기간
    private final long refreshExpirationDays;

    // 쿠키 Secure 속성 (HTTPS에서만 전송) — 지금 서버는 HTTP라 false, HTTPS 적용 후 true로
    private final boolean cookieSecure;

    public AuthController(
            UserService userService,
            RefreshTokenService refreshTokenService,
            @Value("${jwt.refresh-expiration-days}") long refreshExpirationDays,
            @Value("${auth.cookie-secure}") boolean cookieSecure) {
        this.userService = userService;
        this.refreshTokenService = refreshTokenService;
        this.refreshExpirationDays = refreshExpirationDays;
        this.cookieSecure = cookieSecure;
    }

    // Swagger UI에 보여줄 API 한 줄 설명
    @Operation(summary = "회원가입", description = "이메일은 대소문자를 구분하지 않으며, 이미 가입된 이메일이면 409를 반환합니다.")
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    // 다른 API와 같이 JSON으로 응답
    public SignupResponse signup(@Valid @RequestBody SignupRequest request) {
        // 가입 처리 후 회원 ID·이름·이메일을 201 Created와 함께 반환
        return userService.signup(request);
    }

    @Operation(summary = "로그인", description = "응답 본문으로 30분짜리 액세스 토큰을, HttpOnly 쿠키로 14일짜리 리프레시 토큰을 줍니다.")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        // 이메일·비밀번호 확인 후 액세스 토큰 발급
        LoginResponse response = userService.login(request);
        // 로그인 유지용 리프레시 토큰 발급
        String refreshToken = refreshTokenService.issue(response.userId());
        // 본문에는 액세스 토큰, Set-Cookie 헤더에는 리프레시 토큰
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(refreshToken).toString())
                .body(response);
    }

    @Operation(summary = "액세스 토큰 재발급", description = "리프레시 토큰 쿠키로 새 액세스 토큰을 받습니다. 쓴 리프레시 토큰은 폐기되고 새 쿠키가 발급됩니다.")
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
            // 브라우저가 자동으로 보내는 리프레시 토큰 쿠키 (없으면 null → 401)
            @Parameter(hidden = true) @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        // 검증 + 폐기 + 새 토큰 발급
        RefreshTokenService.RotationResult result = refreshTokenService.rotate(refreshToken);
        // 새 액세스 토큰은 본문으로, 새 리프레시 토큰은 쿠키로
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken()).toString())
                .body(result.response());
    }

    @Operation(summary = "로그아웃", description = "리프레시 토큰을 서버에서 폐기하고 쿠키를 지웁니다.")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Parameter(hidden = true) @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        // DB에서 토큰 삭제
        refreshTokenService.revoke(refreshToken);
        // 유효 기간 0인 같은 이름의 쿠키를 보내 브라우저에서도 삭제
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, buildCookie("", Duration.ZERO).toString())
                .build();
    }

    // 리프레시 토큰 쿠키 생성
    private ResponseCookie refreshCookie(String value) {
        return buildCookie(value, Duration.ofDays(refreshExpirationDays));
    }

    // 쿠키 공통 설정
    private ResponseCookie buildCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                // JavaScript에서 읽을 수 없음 → XSS 공격이 생겨도 리프레시 토큰은 빼 갈 수 없음
                .httpOnly(true)
                // HTTPS에서만 전송할지 (설정값)
                .secure(cookieSecure)
                // 다른 사이트에서 시작된 요청에는 쿠키를 보내지 않음 → CSRF 방어
                .sameSite("Strict")
                // /api/auth 아래 요청에만 쿠키 전송
                .path(REFRESH_COOKIE_PATH)
                // 쿠키 유효 기간
                .maxAge(maxAge)
                .build();
    }
}
