package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.ArchiveResponse;
import com.archive.knowledgearchive.dto.ClientPreviewRequest;
import com.archive.knowledgearchive.dto.DuplicateResponse;
import com.archive.knowledgearchive.entity.ArchiveStatus;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// 링크 아카이빙: 보관 요청, 실제 가져오기, 보관본 조회, 중복 링크 확인, 깨진 링크 검사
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

    // 실제 가져오기 (저장 직후·"다시 가져오기"): 성공하면 보관 내용을 새로 덮어씀
    public void archive(Long documentId) {
        process(documentId, true);
    }

    // 링크 상태 확인 (매일 새벽 검사): 링크가 살아 있는지만 갱신하고, 이미 보관한 내용은 덮어쓰지 않음
    // (보관본 = 저장할 때의 모습. 아직 보관본이 없는 자료만 이번에 채움)
    public void check(Long documentId) {
        process(documentId, false);
    }

    // 링크 검사 한 번 실행: 보관본이 없는 예전 링크 자료에 보관본을 만들고, 오래 확인 안 한 순서로 batchSize개 확인
    // 반환: 확인한 자료 수
    public int checkLinks(int batchSize) {
        // 보관본이 없는 링크 자료(링크 아카이빙 이전에 저장) → 빈 보관본 생성 (이벤트 없이, 아래에서 바로 확인)
        transactionTemplate.executeWithoutResult(status ->
                documentRepository.findLinksWithoutArchive(PageRequest.of(0, batchSize))
                        .forEach(document -> linkArchiveRepository.save(new LinkArchive(document))));
        // 확인할 자료 ID
        List<Long> documentIds = transactionTemplate.execute(status ->
                linkArchiveRepository.findDocumentIdsToCheck(PageRequest.of(0, batchSize)));
        if (documentIds == null) {
            return 0;
        }
        // 하나씩 확인 (한 링크의 실패가 나머지 확인을 멈추지 않도록 예외는 기록만)
        for (Long documentId : documentIds) {
            try {
                check(documentId);
            } catch (RuntimeException e) {
                log.warn("링크 확인 중 오류 (자료 {})", documentId, e);
            }
        }
        return documentIds.size();
    }

    // 주어진 자료 중 깨진 링크인 자료 ID (목록·상세 화면 표시용)
    @Transactional(readOnly = true)
    public Set<Long> findBrokenDocumentIds(Collection<Long> documentIds) {
        if (documentIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(linkArchiveRepository.findBrokenDocumentIds(documentIds));
    }

    // 공통 처리: ① 짧은 트랜잭션으로 주소 읽기 → ② 트랜잭션 없이 네트워크 요청 → ③ 짧은 트랜잭션으로 결과 저장
    // 네트워크는 최대 10초 이상 걸릴 수 있어서, 그동안 DB 커넥션을 붙잡고 있지 않도록 나눔
    // overwrite: 성공했을 때 이미 보관한 내용도 새로 덮어쓸지
    private void process(Long documentId, boolean overwrite) {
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
            if (result.metadata() == null) {
                // 실패: 깨진 링크 신호면 연속 실패 +1 (보관한 내용은 지우지 않음)
                archive.recordFailure(result.errorMessage(), result.brokenSignal(), now);
            } else if (overwrite || archive.getStatus() != ArchiveStatus.SUCCESS) {
                // 성공 + (덮어쓰기 또는 아직 보관본 없음): 내용 저장
                archive.markSuccess(result.finalUrl(), result.metadata(), now);
            } else {
                // 성공 + 이미 보관함: 살아 있다는 것만 기록
                archive.markHealthy(now);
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

    // 웹 클리퍼가 브라우저에서 읽어 보낸 미리보기 저장
    // 서버가 직접 가져오기에 성공한 보관본이 있으면 그쪽을 우선하고 이 값은 쓰지 않음
    // (사이트에 따로 요청하는 게 아니라, 사용자가 이미 브라우저로 보고 있는 페이지의 정보를 받는 것)
    @Transactional
    public ArchiveResponse applyClientPreview(Long documentId, Long userId, ClientPreviewRequest request) {
        Document document = findMyDocument(documentId, userId);
        if (document.getSourceUrl() == null) {
            throw new CustomException(ErrorCode.NOT_A_LINK);
        }
        LinkArchive archive = linkArchiveRepository.findByDocument_Id(documentId)
                .orElseGet(() -> linkArchiveRepository.save(new LinkArchive(document)));
        // 이미 서버가 가져온 보관본(본문 포함)이 있으면 그대로
        if (archive.getStatus() == ArchiveStatus.SUCCESS) {
            return ArchiveResponse.from(archive);
        }
        String title = blankToNull(request.title());
        String imageUrl = safeImageUrl(request.imageUrl());
        // 쓸 만한 정보가 하나도 없으면 저장하지 않음
        if (title == null && imageUrl == null && blankToNull(request.description()) == null) {
            return ArchiveResponse.from(archive);
        }
        // 본문은 없음 (브라우저에서 받은 건 미리보기 정보뿐)
        LinkMetadata metadata = new LinkMetadata(
                blankToNull(request.siteName()), title, blankToNull(request.description()), imageUrl, null);
        archive.markSuccess(document.getSourceUrl(), metadata, LocalDateTime.now(clock));
        return ArchiveResponse.from(archive);
    }

    // 사용자가 보낸 이미지 주소는 http(s)만 허용 (javascript:, data: 등 차단)
    private static String safeImageUrl(String url) {
        String value = blankToNull(url);
        if (value == null) {
            return null;
        }
        String lower = value.toLowerCase(java.util.Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://") ? value : null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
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
            return new FetchResult(page.finalUrl(), metadata, null, false);
        } catch (LinkFetchException e) {
            return new FetchResult(null, null, e.getMessage(), e.isBrokenSignal());
        } catch (RuntimeException e) {
            // 예상 못 한 오류는 로그에 남기고 사용자에게는 일반 문장 (링크 문제인지 알 수 없으므로 깨진 링크 신호 아님)
            log.warn("링크 가져오기 중 예상하지 못한 오류: {}", url, e);
            return new FetchResult(null, null, "페이지를 가져오지 못했어요.", false);
        }
    }

    // 내 자료 찾기 (없거나 남의 자료면 404)
    private Document findMyDocument(Long documentId, Long userId) {
        return documentRepository.findByIdAndUser_Id(documentId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.DOCUMENT_NOT_FOUND));
    }

    // 가져오기 결과 (성공이면 metadata, 실패면 errorMessage + 깨진 링크 신호 여부)
    private record FetchResult(String finalUrl, LinkMetadata metadata, String errorMessage, boolean brokenSignal) {
    }
}
