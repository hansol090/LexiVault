package com.archive.knowledgearchive.link;

import com.archive.knowledgearchive.repository.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// 서버 시작 때 한 번: 이 기능 이전에 저장한 링크 자료의 정규화 주소(normalized_url)를 채움
// SQL만으로는 utm 제거·파라미터 정렬 같은 정규화를 똑같이 할 수 없어서 자바 코드(UrlNormalizer)로 처리
// 이미 채워진 자료는 건너뛰므로 여러 번 실행돼도 안전 (멱등)
@Component
public class NormalizedUrlBackfill implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(NormalizedUrlBackfill.class);

    private final DocumentRepository documentRepository;

    public NormalizedUrlBackfill(DocumentRepository documentRepository) {
        this.documentRepository = documentRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Object[]> rows = documentRepository.findLinksWithoutNormalizedUrl();
        for (Object[] row : rows) {
            documentRepository.updateNormalizedUrl((Long) row[0], UrlNormalizer.normalize((String) row[1]));
        }
        if (!rows.isEmpty()) {
            log.info("링크 자료 {}개의 정규화 주소를 채움", rows.size());
        }
    }
}
