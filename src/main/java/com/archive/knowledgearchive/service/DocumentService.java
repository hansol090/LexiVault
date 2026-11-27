// [리뷰] 클래스 레벨 readOnly + 쓰기 메서드만 @Transactional 오버라이드한 구성 좋음.

package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.DocumentRequest;
import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.dto.PageResponse;
import com.archive.knowledgearchive.entity.Document;
import com.archive.knowledgearchive.entity.Tag;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.DocumentRepository;
import com.archive.knowledgearchive.repository.TagRepository;
import com.archive.knowledgearchive.repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DocumentService {

    private final DocumentRepository documentRepository;

    // 문서 작성자를 찾기 위한 리포지토리 (컨트롤러에서 이곳으로 옮겨 옴)
    private final UserRepository userRepository;

    // 태그를 찾고 새로 만들기 위한 리포지토리
    private final TagRepository tagRepository;

    // 링크 자료의 미리보기·본문 보관 요청
    private final LinkArchiveService linkArchiveService;

    // 스프링이 리포지토리들을 자동으로 넣어 주는 생성자 주입
    public DocumentService(
            DocumentRepository documentRepository,
            UserRepository userRepository,
            TagRepository tagRepository,
            LinkArchiveService linkArchiveService) {
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
        this.tagRepository = tagRepository;
        this.linkArchiveService = linkArchiveService;
    }

    // 문서 등록
    @Transactional
    public DocumentResponse createDocument(Long userId, DocumentRequest request) {
        // 토큰 속 사용자 ID로 작성자를 찾고, 없으면 404(USER_NOT_FOUND) 에러
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        // 요청 값으로 새 문서 엔티티 생성 (제목 앞뒤 공백은 제거, 작성자는 로그인한 사용자로 고정)
        Document document = new Document(
                request.title().trim(),
                request.content(),
                request.sourceUrl(),
                user);

        // 요청에 태그가 있으면 태그 엔티티로 바꿔서 문서에 연결 (저장할 때 연결도 함께 저장됨)
        if (request.tags() != null) {
            document.changeTags(resolveTags(user, request.tags()));
        }

        // DB에 저장하고, 저장된 결과를 응답 DTO로 변환해 반환
        Document savedDocument = documentRepository.save(document);

        // 링크 자료면 미리보기·본문 보관 요청 (커밋 후 백그라운드에서 가져옴)
        if (savedDocument.getSourceUrl() != null) {
            linkArchiveService.requestArchive(savedDocument);
        }
        return DocumentResponse.from(savedDocument);
    }

    // 검색어 최대 길이 (너무 긴 검색어로 DB에 부담을 주지 않도록)
    private static final int MAX_KEYWORD_LENGTH = 100;

    // 한 페이지 최대 크기 (size=100000 같은 요청으로 전체를 한 번에 가져가지 못하게)
    private static final int MAX_PAGE_SIZE = 50;

    // 사용자별 문서 목록을 한 페이지씩 조회 (최신순)
    // tag: 그 태그가 붙은 문서만 / type: TEXT(본문 자료) 또는 LINK(링크 자료)만 / q: 검색어가 포함된 문서만
    // sort: latest(최신순, 기본) / oldest(오래된 순) / title(제목순) / updated(최근 수정순)
    // page: 0부터 시작하는 페이지 번호, size: 한 페이지 개수
    public PageResponse<DocumentResponse> getDocuments(
            Long userId, String tag, String type, String q, String sort, int page, int size) {
        // 태그 조건: 비교용 이름(맨 앞 # 제거 + 소문자)으로 바꾸고, 없으면 ''
        String normalizedTag = (tag == null || tag.isBlank())
                ? ""
                : Tag.normalize(tag.trim().replaceFirst("^#", ""));

        // 검색어: 앞뒤 공백 제거 + 소문자, 너무 길면 앞부분만 사용, 없으면 ''
        String keyword = (q == null) ? "" : q.trim().toLowerCase(Locale.ROOT);
        if (keyword.length() > MAX_KEYWORD_LENGTH) {
            keyword = keyword.substring(0, MAX_KEYWORD_LENGTH);
        }

        // LIKE 패턴: 검색어 속 특수문자(\, %, _)를 일반 글자로 바꾸고 앞뒤에 % (= 어디에든 포함)
        String pattern = "%" + escapeLike(keyword) + "%";

        // 유형 조건: TEXT·LINK·BROKEN(깨진 링크)만 인정하고 그 외(없음·잘못된 값)는 '' (= 유형 조건 없음)
        String normalizedType = (type == null) ? "" : type.trim().toUpperCase(Locale.ROOT);
        if (!List.of("TEXT", "LINK", "BROKEN").contains(normalizedType)) {
            normalizedType = "";
        }

        // 페이지 번호는 0 이상, 크기는 1~50 사이로 보정 (잘못된 값이 와도 에러 대신 가까운 값 사용)
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        // 조건 + 페이지 정보로 조회 (이번 페이지 데이터 + 전체 개수)
        Page<Document> result = documentRepository.search(
                userId, normalizedTag, normalizedType, keyword, pattern,
                PageRequest.of(safePage, safeSize, toSort(sort)));

        // 이번 페이지 자료 중 깨진 링크 ID (자료마다 따로 묻지 않고 IN 쿼리 한 번)
        Set<Long> brokenIds = linkArchiveService.findBrokenDocumentIds(
                result.getContent().stream().map(Document::getId).toList());

        // 응답 DTO로 변환 (각 문서의 태그는 batch fetch로 한 번에 조회됨)
        return PageResponse.from(result, document -> DocumentResponse.from(document, brokenIds.contains(document.getId())));
    }

    // 문서 상세 조회
    public DocumentResponse getDocumentById(Long id, Long userId) {
        // 내 문서를 찾아 응답 DTO로 변환 (없거나 남의 문서면 findMyDocument에서 404)
        Document document = findMyDocument(id, userId);
        // 깨진 링크인지도 함께
        boolean broken = !linkArchiveService.findBrokenDocumentIds(List.of(document.getId())).isEmpty();
        return DocumentResponse.from(document, broken);
    }

    // 문서 수정
    // 즐겨찾기(상단 고정) 변경 — 내용 수정이 아니므로 updatedAt은 바뀌지 않음
    @Transactional
    public DocumentResponse changePinned(Long id, Long userId, boolean pinned) {
        // 내 문서인지 확인 (없거나 남의 문서면 404)
        Document document = findMyDocument(id, userId);

        // 이미 원하는 상태면 그대로 반환 (이미 고정된 자료를 다시 눌러도 고정 순서가 바뀌지 않게)
        if (document.isPinned() == pinned) {
            return DocumentResponse.from(document);
        }

        // 고정이면 지금 시각을 기록(= 고정한 순서의 맨 뒤), 해제면 비움
        if (pinned) {
            documentRepository.pin(id, userId, LocalDateTime.now());
        } else {
            documentRepository.unpin(id, userId);
        }

        // 바뀐 값을 DB에서 다시 읽어 응답
        return DocumentResponse.from(findMyDocument(id, userId));
    }

    // 정렬 이름 → 스프링 Sort 객체
    // 항상 "고정한 자료를 고정한 순서대로" 먼저 (pinnedAt 오름차순, null인 고정 안 한 자료는 뒤로)
    // 마지막엔 id로 순서를 고정해 페이지 사이 중복·누락을 막음
    private Sort toSort(String sort) {
        String key = (sort == null) ? "" : sort.trim().toLowerCase(Locale.ROOT);
        Sort order = switch (key) {
            // 오래된 순
            case "oldest" -> Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));
            // 제목 가나다순
            case "title" -> Sort.by(Sort.Direction.ASC, "title").and(Sort.by(Sort.Direction.DESC, "id"));
            // 최근 수정순
            case "updated" -> Sort.by(Sort.Direction.DESC, "updatedAt").and(Sort.by(Sort.Direction.DESC, "id"));
            // 기본: 최신 등록순 (알 수 없는 값도 여기로)
            default -> Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"));
        };
        // pinnedAt 오름차순: 먼저 고정한 자료가 앞 (PostgreSQL은 오름차순에서 null을 맨 뒤에 둠)
        return Sort.by(Sort.Direction.ASC, "pinnedAt").and(order);
    }

    @Transactional
    public DocumentResponse updateDocument(Long id, Long userId, DocumentRequest request) {
        // 수정할 내 문서 찾기 (없거나 남의 문서면 404)
        Document document = findMyDocument(id, userId);
        // 수정 전 주소 (링크가 바뀌었는지 비교용)
        String previousUrl = document.getSourceUrl();

        // 엔티티의 update 메서드로 값 변경 (영속 상태라 save() 없이도 커밋 때 UPDATE가 실행됨 = 변경 감지)
        document.update(
                request.title().trim(),
                request.content(),
                request.sourceUrl());

        // 요청에 tags 필드가 있을 때만 태그 교체 (null이면 기존 태그 유지, []면 모두 제거)
        if (request.tags() != null) {
            document.changeTags(resolveTags(document.getUser(), request.tags()));
        }

        // 변경 내용을 지금 바로 DB에 반영 → 이때 @PreUpdate가 실행되어 updatedAt이 새 시각으로 바뀜
        // (flush 없이 DTO를 만들면 응답에 '수정 전 시각'이 담기던 문제를 해결)
        documentRepository.flush();

        // 링크가 바뀌었으면: 지웠으면 보관본 삭제, 새 주소면 다시 가져오기 요청
        if (!Objects.equals(previousUrl, document.getSourceUrl())) {
            if (document.getSourceUrl() == null) {
                linkArchiveService.removeArchive(document.getId());
            } else {
                linkArchiveService.requestArchive(document);
            }
        }

        // 수정 시각까지 반영된 문서를 응답 DTO로 변환해 반환
        return DocumentResponse.from(document);
    }

    // 문서 삭제
    @Transactional
    public void deleteDocument(Long id, Long userId) {
        // 내 문서만 삭제하고, 지워진 개수를 받음
        long deletedCount = documentRepository.deleteByIdAndUser_Id(id, userId);

        // 하나도 지워지지 않았으면 없거나 남의 문서이므로 404
        if (deletedCount == 0) {
            throw new CustomException(ErrorCode.DOCUMENT_NOT_FOUND);
        }
    }

    // 문서 ID + 로그인 사용자 ID로 내 문서를 찾는 공통 메서드 (조회·수정에서 함께 사용)
    private Document findMyDocument(Long id, Long userId) {
        // 두 조건이 모두 맞는 문서만 조회하고, 없으면 404(DOCUMENT_NOT_FOUND) 에러
        return documentRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.DOCUMENT_NOT_FOUND));
    }

    // 태그 이름 목록을 실제 Tag 엔티티 목록으로 바꾸는 메서드 (있는 태그는 재사용, 없는 태그는 새로 생성)
    private List<Tag> resolveTags(User user, List<String> tagNames) {
        // 비교용 이름 → 화면용 이름 (입력 순서 유지, 대소문자만 다른 중복은 처음 것만 남김)
        Map<String, String> requested = new LinkedHashMap<>();
        for (String raw : tagNames) {
            // 앞뒤 공백과 맨 앞 # 제거 (예: " #Spring " → "Spring")
            String name = raw.trim().replaceFirst("^#", "").trim();
            // 정리하고 나니 비어 있으면 건너뜀 (예: "#" 하나만 입력한 경우)
            if (name.isEmpty()) {
                continue;
            }
            // 같은 태그(대소문자 무시)가 이미 있으면 처음 입력한 모양을 유지
            requested.putIfAbsent(Tag.normalize(name), name);
        }

        // 남은 태그가 없으면 빈 목록
        if (requested.isEmpty()) {
            return List.of();
        }

        // 이미 있는 내 태그를 쿼리 한 번(IN 조건)으로 조회해서, 비교용 이름으로 찾을 수 있게 맵으로 변환
        Map<String, Tag> existing = tagRepository
                .findAllByUser_IdAndNormalizedNameIn(user.getId(), requested.keySet())
                .stream()
                .collect(Collectors.toMap(Tag::getNormalizedName, Function.identity()));

        // 요청 순서대로 결과 목록 만들기
        List<Tag> result = new ArrayList<>();
        requested.forEach((normalizedName, name) -> {
            // 이미 있는 태그면 그대로 재사용 (표시 이름도 기존 것 유지)
            Tag tag = existing.get(normalizedName);
            // 없으면 새 태그를 만들어 저장
            if (tag == null) {
                tag = tagRepository.save(new Tag(name, user));
            }
            result.add(tag);
        });
        return result;
    }

    // LIKE 검색용 특수문자 처리: 사용자가 입력한 %, _ 가 "아무 글자"라는 뜻으로 동작하지 않게 앞에 \ 를 붙임
    // 예) "100%" → "100\%" (100% 라는 글자 그대로 검색)
    private String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
