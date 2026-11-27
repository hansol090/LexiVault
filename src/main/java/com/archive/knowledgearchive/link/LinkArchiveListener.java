package com.archive.knowledgearchive.link;

import com.archive.knowledgearchive.service.LinkArchiveService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 보관 요청 이벤트 처리: 자료 저장이 "커밋된 뒤" 별도 스레드에서 링크를 가져옴
// - AFTER_COMMIT: 저장이 롤백되면 가져오지 않음, 커밋 전에 다른 스레드가 읽으면 자료가 안 보이는 문제도 없음
// - @Async: 자료 저장 응답이 링크 가져오기(최대 수 초)를 기다리지 않음
@Component
public class LinkArchiveListener {

    private final LinkArchiveService linkArchiveService;

    // 자동 가져오기 여부 (테스트에서는 꺼서 실제 인터넷에 요청하지 않음)
    private final boolean autoFetch;

    public LinkArchiveListener(LinkArchiveService linkArchiveService,
                               @Value("${link-archive.auto-fetch:true}") boolean autoFetch) {
        this.linkArchiveService = linkArchiveService;
        this.autoFetch = autoFetch;
    }

    @Async("linkArchiveExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onArchiveRequested(LinkArchiveRequestedEvent event) {
        if (autoFetch) {
            linkArchiveService.archive(event.documentId());
        }
    }
}
