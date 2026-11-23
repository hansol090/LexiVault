// [리뷰] 컨트롤러는 얇게 두고 서비스에 위임한 구조 좋음.

package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.LoginRequest;
import com.archive.knowledgearchive.dto.LoginResponse;
import com.archive.knowledgearchive.dto.SignupRequest;
import com.archive.knowledgearchive.dto.SignupResponse;
import com.archive.knowledgearchive.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// Swagger UI에서 API를 묶어 보여줄 그룹 이름
@Tag(name = "인증", description = "회원가입·로그인")
@RestController
@RequestMapping("/api/auth")
// 회원가입·로그인은 토큰 없이 호출하므로 문서 전체에 걸린 JWT 인증 표시를 해제
@SecurityRequirements
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    // Swagger UI에 보여줄 API 한 줄 설명
    @Operation(summary = "회원가입", description = "이메일은 대소문자를 구분하지 않으며, 이미 가입된 이메일이면 409를 반환합니다.")
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    // 다른 API와 같이 JSON으로 응답 (예전에는 글자(text/plain)로 응답해 형식이 달랐음)
    public SignupResponse signup(@Valid @RequestBody SignupRequest request) {
        // 가입 처리 후 회원 ID·이름·이메일을 201 Created와 함께 반환
        return userService.signup(request);
    }
    
    @Operation(summary = "로그인", description = "성공하면 1시간 동안 유효한 JWT 토큰을 반환합니다.")
    @PostMapping("/login")
    public LoginResponse login(
            @Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }
}
