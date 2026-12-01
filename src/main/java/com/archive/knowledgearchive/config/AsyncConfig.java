package com.archive.knowledgearchive.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

// 비동기(@Async) 작업 설정: 링크 가져오기를 요청 스레드가 아닌 별도 스레드에서 실행
@Configuration
@EnableAsync
public class AsyncConfig {

    private static final Logger log = LoggerFactory.getLogger(AsyncConfig.class);

    // 링크 가져오기 전용 스레드 풀 (작은 서버라 동시에 최대 4개, 대기 50개)
    @Bean(name = "linkArchiveExecutor")
    public Executor linkArchiveExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("link-archive-");
        // 대기열까지 꽉 차면 버리고 로그만 남김 (보관본은 PENDING으로 남아 "다시 가져오기"로 재시도 가능)
        // 기본값(예외 던지기)이면 이미 커밋된 자료 저장 요청이 500 에러로 보일 수 있음
        executor.setRejectedExecutionHandler((task, pool) ->
                log.warn("링크 가져오기 대기열이 가득 차서 작업을 건너뜀"));
        // 서버를 끌 때 진행 중인 작업이 끝나길 최대 10초 기다림
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }

    // 메일 발송 전용 스레드 풀 (SMTP는 1~2초 걸려 요청 스레드에서 보내면 응답이 늦어짐)
    @Bean(name = "mailExecutor")
    public Executor mailExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("mail-");
        // 대기열이 가득 차면 버리고 로그만 (사용자는 잠시 뒤 다시 요청 가능)
        executor.setRejectedExecutionHandler((task, pool) ->
                log.warn("메일 대기열이 가득 차서 발송을 건너뜀"));
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }
}
