package com.archive.knowledgearchive.file;

import com.archive.knowledgearchive.service.FileService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 사용하지 않는 이미지 정리: 매일 새벽 5시(한국 시간)
// (4시 토큰 정리, 4시 30분 링크 검사와 겹치지 않게)
@Component
public class FileCleanupScheduler {

    private final FileService fileService;

    // 켜기/끄기 (테스트에서는 끔)
    private final boolean enabled;

    public FileCleanupScheduler(FileService fileService,
                                @Value("${file.cleanup-enabled:true}") boolean enabled) {
        this.fileService = fileService;
        this.enabled = enabled;
    }

    @Scheduled(cron = "0 0 5 * * *", zone = "${app.time-zone:Asia/Seoul}")
    public void cleanUp() {
        if (enabled) {
            fileService.cleanUpUnreferenced(200);
        }
    }
}
