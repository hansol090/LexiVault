package com.archive.knowledgearchive.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 비밀번호 재설정 메일 발송 (Gmail SMTP)
// - 토큰 저장이 커밋된 뒤에만 보냄 (저장이 실패했는데 링크만 나가는 일 방지)
// - 별도 스레드에서 보냄: SMTP는 1~2초 걸리므로 응답을 늦추지 않고, 가입 여부에 따라 응답 시간이 달라지는 것도 막음
@Component
public class PasswordResetMailer {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetMailer.class);

    // 메일 발송기 (spring.mail 설정이 있을 때만 만들어지므로 없을 수도 있음)
    private final ObjectProvider<JavaMailSender> mailSender;

    // 보내는 사람 = Gmail 계정 (비어 있으면 메일 기능 꺼짐)
    private final String from;

    // 메일 설정 없이 개발할 때 링크를 로그로 대신 볼지 (dev에서만 true, 운영에서는 링크가 로그에 남으면 안 됨)
    private final boolean logLink;

    public PasswordResetMailer(ObjectProvider<JavaMailSender> mailSender,
                               @Value("${spring.mail.username:}") String from,
                               @Value("${app.mail.log-link:false}") boolean logLink) {
        this.mailSender = mailSender;
        this.from = from;
        this.logLink = logLink;
    }

    @Async("mailExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(PasswordResetMailEvent event) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (from.isBlank() || sender == null) {
            if (logLink) {
                log.info("[개발용] 메일 설정이 없어 재설정 링크를 로그로 출력: {}", event.link());
            } else {
                log.warn("메일 설정(MAIL_USERNAME)이 없어 비밀번호 재설정 메일을 보내지 않음");
            }
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("LexiVault <" + from + ">");
        message.setTo(event.email());
        message.setSubject("[LexiVault] 비밀번호 재설정 안내");
        message.setText("""
                %s님, 안녕하세요.

                아래 링크에서 새 비밀번호를 설정해 주세요. 링크는 30분 동안 한 번만 쓸 수 있어요.

                %s

                직접 요청하지 않으셨다면 이 메일은 무시하셔도 돼요. 비밀번호는 바뀌지 않아요.
                """.formatted(event.name(), event.link()));
        try {
            sender.send(message);
        } catch (MailException e) {
            // 사용자에게는 이미 "메일을 보냈어요"라고 응답했으므로 로그만 남김 (주소는 남기지 않음)
            log.warn("비밀번호 재설정 메일 발송 실패: {}", e.getMessage());
        }
    }
}
