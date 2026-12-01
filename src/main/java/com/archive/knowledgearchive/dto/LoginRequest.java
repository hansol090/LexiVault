// [리뷰] 검증 어노테이션과 메시지 구성 좋음. 특이사항 없음.

package com.archive.knowledgearchive.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(

    @NotBlank(message = "이메일을 입력해 주세요.")
    @Email(message = "올바른 이메일 형식이 아닙니다.")
    String email,

    @NotBlank(message = "비밀번호를 입력해 주세요.")
    String password,

    // "로그인 상태 유지" 체크 여부 (보내지 않으면 유지로 간주 → 예전 프론트와도 호환)
    Boolean rememberMe
) {
    // 로그인 유지 여부 (null이면 true)
    public boolean remember() {
        return rememberMe == null || rememberMe;
    }
}
