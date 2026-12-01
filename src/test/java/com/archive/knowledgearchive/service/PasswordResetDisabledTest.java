package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 메일 계정이 없는 서버(데모 서버)에서는 "보냈어요"라고 거짓 안내하지 않고 503으로 알리는지
@SpringBootTest(properties = {"app.mail.log-link=false", "spring.mail.username="})
@ActiveProfiles("test")
class PasswordResetDisabledTest {

    @Autowired
    private PasswordResetService passwordResetService;

    @Test
    @DisplayName("메일 설정이 없으면 가입 여부와 관계없이 MAIL_DISABLED")
    void mailDisabled() {
        assertThatThrownBy(() -> passwordResetService.requestReset("anyone@example.com"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MAIL_DISABLED);
    }
}
