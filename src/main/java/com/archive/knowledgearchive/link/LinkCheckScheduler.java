package com.archive.knowledgearchive.link;

import com.archive.knowledgearchive.service.LinkArchiveService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 깨진 링크 검사: 매일 새벽(한국 시간 4시 30분) 저장된 링크를 조금씩 확인
// - 한 번에 다 확인하지 않고 오래 확인 안 한 순서로 batch-size개씩 → 링크가 많아도 서버·상대 사이트에 부담이 적음
// - 4시 정각의 만료 토큰 정리와 겹치지 않게 30분
@Component
public class LinkCheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(LinkCheckScheduler.class);

    private final LinkArchiveService linkArchiveService;

    // 검사 켜기/끄기 (테스트에서는 끔)
    private final boolean enabled;

    // 한 번에 확인할 링크 수
    private final int batchSize;

    public LinkCheckScheduler(LinkArchiveService linkArchiveService,
                              @Value("${link-check.enabled:true}") boolean enabled,
                              @Value("${link-check.batch-size:100}") int batchSize) {
        this.linkArchiveService = linkArchiveService;
        this.enabled = enabled;
        this.batchSize = batchSize;
    }

    // zone: 서버(UTC)가 아니라 한국 시간 기준으로 실행
    @Scheduled(cron = "${link-check.cron:0 30 4 * * *}", zone = "${app.time-zone:Asia/Seoul}")
    public void checkLinks() {
        if (!enabled) {
            return;
        }
        long start = System.currentTimeMillis();
        int checked = linkArchiveService.checkLinks(batchSize);
        log.info("링크 검사 완료: {}개, {}ms", checked, System.currentTimeMillis() - start);
    }
}
