// [리뷰] 컨트롤러는 얇게 두고 서비스에 위임한 구조 좋음.

package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.LoginRequest;
import com.archive.knowledgearchive.dto.LoginResponse;
import com.archive.knowledgearchive.dto.SignupRequest;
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
    // [리뷰:중간] String 반환이라 Content-Type이 text/plain. 다른 API는 JSON이므로 통일 권장.
    // 예) return Map.of("message", "회원가입이 완료되었습니다.");  또는 SignupResponse(id, email) record
    // 바꾸면 프론트 api/auth.js 의 signup()도 response.json()으로 맞출 것.
    public String signup(@Valid @RequestBody SignupRequest request) {
        userService.signup(request);
        return "회원가입이 완료되었습니다.";
    }
    
    @Operation(summary = "로그인", description = "성공하면 1시간 동안 유효한 JWT 토큰을 반환합니다.")
    @PostMapping("/login")
    public LoginResponse login(
            @Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }
}
