package com.archive.knowledgearchive.link;

// "이 자료의 링크를 가져와 보관해 주세요" 이벤트 (자료 저장 트랜잭션이 커밋된 뒤 처리)
public record LinkArchiveRequestedEvent(Long documentId) {
}
