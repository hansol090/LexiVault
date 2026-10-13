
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
