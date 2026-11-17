// [리뷰] 검증 구성 좋음.
package com.archive.knowledgearchive.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignupRequest(

    @NotBlank(message = "이름을 입력해 주세요.")
    @Size(max = 100, message = "이름은 100자 이하여야 합니다.")
    String name,

    @NotBlank(message = "이메일을 입력해 주세요.")
    @Email(message = "올바른 이메일 형식이 아닙니다.")
    @Size(max = 255, message = "이메일은 255자 이하여야 합니다.")
    String email,

    @NotBlank(message = "비밀번호를 입력해 주세요.")
    // [리뷰:참고] max = 72 는 BCrypt가 72바이트까지만 사용하는 점을 고려한 좋은 설정.
    // 단 72'자'와 72'바이트'는 다름(한글 1자 = 3바이트). 영문/숫자/특수문자 조합 규칙(@Pattern)도 고려해 볼 만함.
    @Size(min = 8, max = 72, message = "비밀번호는 8~72자여야 합니다.")
    String password

) {}