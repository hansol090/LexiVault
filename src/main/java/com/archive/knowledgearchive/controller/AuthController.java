// [리뷰] 컨트롤러는 얇게 두고 서비스에 위임한 구조 좋음.

package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.LoginRequest;
import com.archive.knowledgearchive.dto.LoginResponse;
import com.archive.knowledgearchive.dto.SignupRequest;
import com.archive.knowledgearchive.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    // [리뷰:중간] String 반환이라 Content-Type이 text/plain. 다른 API는 JSON이므로 통일 권장.
    // 예) return Map.of("message", "회원가입이 완료되었습니다.");  또는 SignupResponse(id, email) record
    // 바꾸면 프론트 api/auth.js 의 signup()도 response.json()으로 맞출 것.
    public String signup(@Valid @RequestBody SignupRequest request) {
        userService.signup(request);
        return "회원가입이 완료되었습니다.";
    }
    
    @PostMapping("/login")
    public LoginResponse login(
            @Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }
}
