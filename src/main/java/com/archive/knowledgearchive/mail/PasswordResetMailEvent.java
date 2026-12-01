package com.archive.knowledgearchive.mail;

// "재설정 메일을 보내라"는 이벤트 (토큰 저장이 커밋된 뒤 메일을 보내기 위해 이벤트로 분리)
// link에는 토큰 원문이 들어 있으므로 로그에 남기지 않음
public record PasswordResetMailEvent(String email, String name, String link) {
}
