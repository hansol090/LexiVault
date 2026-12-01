package com.archive.knowledgearchive.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 새 비밀번호 설정 ({"token": 메일 링크의 값, "newPassword": "..."})
public record PasswordResetConfirmRequest(
        @NotBlank(message = "재설정 링크가 올바르지 않습니다.")
        @Size(max = 100, message = "재설정 링크가 올바르지 않습니다.")
        String token,

        // 회원가입과 같은 규칙 (BCrypt가 72바이트까지만 쓰므로 최대 72자)
        @NotBlank(message = "새 비밀번호를 입력해 주세요.")
        @Size(min = 8, max = 72, message = "비밀번호는 8~72자여야 합니다.")
        String newPassword) {
}
