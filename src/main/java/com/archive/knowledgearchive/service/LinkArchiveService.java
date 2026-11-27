package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.ArchiveResponse;
import com.archive.knowledgearchive.dto.DuplicateResponse;
import com.archive.knowledgearchive.entity.Document;
import com.archive.knowledgearchive.entity.LinkArchive;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.link.FetchedPage;
import com.archive.knowledgearchive.link.LinkArchiveRequestedEvent;
import com.archive.knowledgearchive.link.LinkFetchException;
import com.archive.knowledgearchive.link.LinkMetadata;
import com.archive.knowledgearchive.link.LinkMetadataParser;
import com.archive.knowledgearchive.link.PageFetcher;
import com.archive.knowledgearchive.link.UrlNormalizer;
import com.archive.knowledgearchive.repository.DocumentRepository;
import com.archive.knowledgearchive.repository.LinkArchiveRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;

// 링크 아카이빙: 보관 요청, 실제 가져오기, 보관본 조회, 중복 링크 확인
@Service
public class LinkArchiveService {

    private static final Logger log = LoggerFactory.getLogger(LinkArchiveService.class);

    private final LinkArchiveRepository linkArchiveRepository;
    private final DocumentRepository documentRepository;
    // 웹 페이지 가져오기 (SSRF 검사 포함)
    private final PageFetcher pageFetcher;
    // HTML → 미리보기 정보
    private final LinkMetadataParser parser;
    // 커밋 후 비동기 처리를 위한 이벤트 발행기
    private final ApplicationEventPublisher eventPublisher;
    // 짧은 트랜잭션을 코드로 여닫기 위한 도구 (네트워크 요청 동안에는 트랜잭션을 열어 두지 않기 위해)
    private final TransactionTemplate transactionTemplate;
    // 가져온 시각 기록용 시계
    private final Clock clock;

    public LinkArchiveService(LinkArchiveRepository linkArchiveRepository,
                              DocumentRepository documentRepository,
                              PageFetcher pageFetcher,
                              LinkMetadataParser parser,
                              ApplicationEventPublisher eventPublisher,
                              PlatformTransactionManager transactionManager,
                              Clock clock) {
        this.linkArchiveRepository = linkArchiveRepository;
        this.documentRepository = documentRepository;
        this.pageFetcher = pageFetcher;
        this.parser = parser;
        this.eventPublisher = eventPublisher;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    // 보관 요청 (자료 저장·수정 트랜잭션 안에서 호출)
    // 보관본을 PENDING으로 만들고 이벤트만 발행 → 실제 가져오기는 커밋된 뒤 다른 스레드에서 (LinkArchiveListener)
    @Transactional
    public void requestArchive(Document document) {
        LinkArchive archive = linkArchiveRepository.findByDocument_Id(document.getId())
                .orElseGet(() -> linkArchiveRepository.save(new LinkArchive(document)));
        archive.markPending();
        eventPublisher.publishEvent(new LinkArchiveRequestedEvent(document.getId()));
    }

    // 보관본 삭제 (링크를 지워 텍스트 자료가 됐을 때)
    @Transactional
    public void removeArchive(Long documentId) {
        linkArchiveRepository.deleteByDocument_Id(documentId);
    }

    // 실제 가져오기: ① 짧은 트랜잭션으로 주소 읽기 → ② 트랜잭션 없이 네트워크 요청 → ③ 짧은 트랜잭션으로 결과 저장
    // 네트워크는 최대 10초 이상 걸릴 수 있어서, 그동안 DB 커넥션을 붙잡고 있지 않도록 나눔
    public void archive(Long documentId) {
        // ① 지금 자료의 주소
        String url = transactionTemplate.execute(status -> documentRepository.findById(documentId)
                .map(Document::getSourceUrl)
                .orElse(null));
        if (url == null) {
            return;
        }

        // ② 가져오기 (실패 이유는 사용자용 문장으로)
        FetchResult result = fetch(url);

        // ③ 저장: 그 사이 자료가 삭제됐거나 주소가 바뀌었으면 이 결과는 버림 (새 주소의 가져오기가 따로 돌고 있음)
        transactionTemplate.executeWithoutResult(status -> {
            Document document = documentRepository.findById(documentId).orElse(null);
            if (document == null || !url.equals(document.getSourceUrl())) {
                return;
            }
            LinkArchive archive = linkArchiveRepository.findByDocument_Id(documentId)
                    .orElseGet(() -> linkArchiveRepository.save(new LinkArchive(document)));
            LocalDateTime now = LocalDateTime.now(clock);
            if (result.metadata() != null) {
                archive.markSuccess(result.finalUrl(), result.metadata(), now);
            } else {
                archive.markFailed(result.errorMessage(), now);
            }
        });
    }

    // 보관본 조회 (내 자료만)
    @Transactional(readOnly = true)
    public ArchiveResponse getArchive(Long documentId, Long userId) {
        findMyDocument(documentId, userId);
        return linkArchiveRepository.findByDocument_Id(documentId)
                .map(ArchiveResponse::from)
                .orElseGet(ArchiveResponse::none);
    }

    // 지금 바로 다시 가져오기 (실패했거나 예전 자료라 보관본이 없을 때, 요청 스레드에서 실행)
    public ArchiveResponse refetch(Long documentId, Long userId) {
        Document document = findMyDocument(documentId, userId);
        if (document.getSourceUrl() == null) {
            throw new CustomException(ErrorCode.NOT_A_LINK);
        }
        archive(documentId);
        return getArchive(documentId, userId);
    }

    // 이미 저장한 링크인지 확인 (정규화한 주소로 비교, excludeId: 수정 중인 자기 자신은 제외)
    @Transactional(readOnly = true)
    public DuplicateResponse findDuplicate(Long userId, String url, Long excludeId) {
        String normalized = UrlNormalizer.normalize(url);
        if (normalized == null) {
            return DuplicateResponse.none();
        }
        return documentRepository.findFirstByUser_IdAndNormalizedUrlOrderByIdAsc(userId, normalized)
                .filter(document -> !document.getId().equals(excludeId))
                .map(document -> new DuplicateResponse(true, document.getId(), document.getTitle()))
                .orElseGet(DuplicateResponse::none);
    }

    // 가져오기 + 파싱 (예외를 결과 객체로 바꿔 돌려줌)
    private FetchResult fetch(String url) {
        try {
            FetchedPage page = pageFetcher.fetch(url);
            LinkMetadata metadata = parser.parse(page.html(), page.finalUrl());
            return new FetchResult(page.finalUrl(), metadata, null);
        } catch (LinkFetchException e) {
            return new FetchResult(null, null, e.getMessage());
        } catch (RuntimeException e) {
            // 예상 못 한 오류는 로그에 남기고 사용자에게는 일반 문장
            log.warn("링크 가져오기 중 예상하지 못한 오류: {}", url, e);
            return new FetchResult(null, null, "페이지를 가져오지 못했어요.");
        }
    }

    // 내 자료 찾기 (없거나 남의 자료면 404)
    private Document findMyDocument(Long documentId, Long userId) {
        return documentRepository.findByIdAndUser_Id(documentId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.DOCUMENT_NOT_FOUND));
    }

    // 가져오기 결과 (성공이면 metadata, 실패면 errorMessage)
    private record FetchResult(String finalUrl, LinkMetadata metadata, String errorMessage) {
    }
}
