package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.DocumentRequest;
import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.dto.PageResponse;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.TagRepository;
import com.archive.knowledgearchive.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// DocumentService의 규칙(소유권, 태그 정리, 검색)을 실제 DB(H2)와 함께 검증하는 테스트
// @SpringBootTest: 서버 전체 설정을 띄워서 실제 서비스·리포지토리 빈을 그대로 사용
// @ActiveProfiles("test"): application-test.yml(H2 DB, 테스트용 JWT 키)을 사용
// @Transactional: 테스트 하나가 끝날 때마다 DB 변경을 롤백 → 테스트끼리 데이터가 섞이지 않음
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DocumentServiceTest {

    // 테스트 대상 서비스
    @Autowired
    private DocumentService documentService;

    // 테스트용 사용자를 미리 저장하기 위한 리포지토리
    @Autowired
    private UserRepository userRepository;

    // 태그가 몇 개 만들어졌는지 확인하기 위한 리포지토리
    @Autowired
    private TagRepository tagRepository;

    // 변경 내용을 DB에 반영(flush)하고 캐시를 비워(clear) "DB에서 다시 읽은 결과"를 확인할 때 사용
    @Autowired
    private EntityManager entityManager;

    // 자료 주인
    private User owner;

    // 다른 사용자 (남의 자료에 접근하는 상황 재현용)
    private User other;

    // 각 테스트 직전에 사용자 두 명을 저장
    @BeforeEach
    void setUp() {
        // 비밀번호는 서비스 테스트에서 쓰지 않으므로 아무 문자열
        owner = userRepository.save(new User("owner", "owner@test.com", "encoded-password"));
        other = userRepository.save(new User("other", "other@test.com", "encoded-password"));
    }

    // 요청 DTO를 짧게 만들기 위한 도우미 메서드
    private DocumentRequest request(String title, String content, String sourceUrl, List<String> tags) {
        return new DocumentRequest(title, content, sourceUrl, tags);
    }

    // owner의 자료 목록 첫 페이지(20개)에서 내용만 꺼내는 도우미 메서드 (태그·검색 테스트용)
    private List<DocumentResponse> list(String tag, String q) {
        return documentService.getDocuments(owner.getId(), tag, null, q, null, 0, 20).content();
    }

    // 영속성 컨텍스트를 DB에 반영하고 비워서, 이후 조회가 실제 DB 데이터를 읽게 만드는 메서드
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("등록할 때 #과 공백을 지우고, 대소문자만 다른 태그는 하나로 합친다")
    void createNormalizesTags() {
        // given: 같은 태그를 모양만 다르게 입력
        DocumentRequest req = request("JPA 정리", "본문", null, List.of("Spring", "spring", " #JPA "));

        // when: 자료 등록
        DocumentResponse response = documentService.createDocument(owner.getId(), req);

        // then: 처음 입력한 모양으로 2개만 남고, 태그 테이블에도 2개만 생성
        assertThat(response.tags()).containsExactly("Spring", "JPA");
        assertThat(tagRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("이미 있는 태그는 새로 만들지 않고 재사용한다")
    void createReusesExistingTags() {
        // given: Spring 태그가 붙은 자료가 이미 있음
        documentService.createDocument(owner.getId(), request("첫 자료", "본문", null, List.of("Spring")));

        // when: 대문자 SPRING과 새 태그 Vue로 두 번째 자료 등록
        DocumentResponse second = documentService.createDocument(
                owner.getId(), request("둘째 자료", "본문", null, List.of("SPRING", "Vue")));

        // then: Spring은 기존 태그(표시 이름도 기존 것)를 쓰고, 전체 태그는 Spring·Vue 2개
        assertThat(second.tags()).containsExactly("Spring", "Vue");
        assertThat(tagRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("다른 사용자의 자료는 조회·수정·삭제 모두 404(DOCUMENT_NOT_FOUND)")
    void otherUserCannotAccessDocument() {
        // given: owner가 자료 등록
        Long documentId = documentService.createDocument(
                owner.getId(), request("내 자료", "본문", null, null)).id();
        DocumentRequest update = request("바꾼 제목", "본문", null, null);

        // when & then: other가 조회하면 404 에러
        assertThatThrownBy(() -> documentService.getDocumentById(documentId, other.getId()))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DOCUMENT_NOT_FOUND);

        // other가 수정해도 404 에러
        assertThatThrownBy(() -> documentService.updateDocument(documentId, other.getId(), update))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DOCUMENT_NOT_FOUND);

        // other가 삭제해도 404 에러
        assertThatThrownBy(() -> documentService.deleteDocument(documentId, other.getId()))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DOCUMENT_NOT_FOUND);

        // 주인에게는 원래 제목 그대로 남아 있음 (수정·삭제가 실제로 일어나지 않았는지 확인)
        assertThat(documentService.getDocumentById(documentId, owner.getId()).title()).isEqualTo("내 자료");
    }

    @Test
    @DisplayName("수정 요청에 tags가 없으면(null) 기존 태그를 유지한다")
    void updateKeepsTagsWhenNull() {
        // given: 태그 2개가 붙은 자료
        Long id = documentService.createDocument(
                owner.getId(), request("제목", "본문", null, List.of("Spring", "JPA"))).id();

        // when: tags 없이 제목만 수정
        documentService.updateDocument(id, owner.getId(), request("새 제목", "본문", null, null));
        flushAndClear();

        // then: DB에서 다시 읽어도 태그는 그대로
        DocumentResponse reloaded = documentService.getDocumentById(id, owner.getId());
        assertThat(reloaded.title()).isEqualTo("새 제목");
        assertThat(reloaded.tags()).containsExactly("Spring", "JPA");
    }

    @Test
    @DisplayName("수정 요청의 tags가 빈 배열이면 태그를 모두 제거한다")
    void updateClearsTagsWhenEmpty() {
        // given: 태그가 붙은 자료
        Long id = documentService.createDocument(
                owner.getId(), request("제목", "본문", null, List.of("Spring"))).id();

        // when: 빈 배열로 수정
        documentService.updateDocument(id, owner.getId(), request("제목", "본문", null, List.of()));
        flushAndClear();

        // then: 태그 없음
        assertThat(documentService.getDocumentById(id, owner.getId()).tags()).isEmpty();
    }

    @Test
    @DisplayName("태그를 바꾸면 유지되는 태그는 그대로 두고 빠진 것만 지우고 새것만 추가한다")
    void updateAppliesOnlyTagDifferences() {
        // given: [Spring, JPA] 태그 자료
        Long id = documentService.createDocument(
                owner.getId(), request("제목", "본문", null, List.of("Spring", "JPA"))).id();
        flushAndClear();

        // when: [Spring, Vue]로 수정 (Spring 유지, JPA 제거, Vue 추가)
        // 전부 지우고 다시 넣는 방식이었다면 (문서, Spring) 유니크 제약에 걸릴 수 있는 상황
        documentService.updateDocument(id, owner.getId(), request("제목", "본문", null, List.of("Spring", "Vue")));
        flushAndClear();

        // then: 에러 없이 Spring, Vue 순서로 저장됨
        assertThat(documentService.getDocumentById(id, owner.getId()).tags()).containsExactly("Spring", "Vue");
    }

    @Test
    @DisplayName("태그로 거르면 그 태그가 붙은 '내' 자료만 나온다 (# 과 대소문자 무시)")
    void filterByTag() {
        // given: 내 자료 2개(Spring, Vue) + 다른 사용자의 Spring 자료 1개
        documentService.createDocument(owner.getId(), request("A", "본문", null, List.of("Spring")));
        documentService.createDocument(owner.getId(), request("B", "본문", null, List.of("Vue")));
        documentService.createDocument(other.getId(), request("C", "본문", null, List.of("Spring")));

        // when: "#spring"으로 필터
        List<DocumentResponse> result = list("#spring", null);

        // then: 내 Spring 자료 A만
        assertThat(result).extracting(DocumentResponse::title).containsExactly("A");
    }

    @Test
    @DisplayName("검색어는 제목·본문·URL·태그 이름에서 대소문자 구분 없이 찾는다")
    void searchByKeyword() {
        // given: 검색어가 서로 다른 위치에 들어 있는 자료 4개
        documentService.createDocument(owner.getId(), request("JPA 정리", "본문", null, null));
        documentService.createDocument(owner.getId(), request("메모", "트랜잭션 공부", null, null));
        documentService.createDocument(owner.getId(), request("링크", null, "https://Spring.io/guides", null));
        documentService.createDocument(owner.getId(), request("배포", "본문", null, List.of("Docker")));

        // when & then: 각 검색어가 해당 자료만 찾는지 확인
        assertThat(list(null, "jpa"))
                .extracting(DocumentResponse::title).containsExactly("JPA 정리");
        assertThat(list(null, "트랜잭션"))
                .extracting(DocumentResponse::title).containsExactly("메모");
        assertThat(list(null, "SPRING.IO"))
                .extracting(DocumentResponse::title).containsExactly("링크");
        assertThat(list(null, "docker"))
                .extracting(DocumentResponse::title).containsExactly("배포");
    }

    @Test
    @DisplayName("검색어의 %는 와일드카드가 아니라 글자 그대로 검색한다 (LIKE 이스케이프)")
    void searchEscapesLikeWildcards() {
        // given: "100%"가 들어간 자료와, 이스케이프가 없으면 함께 걸리는 "1000"이 들어간 자료
        documentService.createDocument(owner.getId(), request("100% 이해하기", "본문", null, null));
        documentService.createDocument(owner.getId(), request("1000번 연습", "본문", null, null));

        // when: "100%" 검색 (이스케이프가 없으면 패턴이 %100%% → "100으로 시작하는 모든 것")
        List<DocumentResponse> result = list(null, "100%");

        // then: 진짜 "100%"가 들어간 자료만
        assertThat(result).extracting(DocumentResponse::title).containsExactly("100% 이해하기");
    }

    @Test
    @DisplayName("유형 필터: LINK는 출처 URL이 있는 자료만, TEXT는 없는 자료만")
    void filterByType() {
        // given: 텍스트 자료 1개, 링크 자료 1개
        documentService.createDocument(owner.getId(), request("메모", "본문", null, null));
        documentService.createDocument(owner.getId(), request("링크", null, "https://spring.io", null));

        // when & then: 소문자로 보내도 인식
        assertThat(documentService.getDocuments(owner.getId(), null, "link", null, null, 0, 20).content())
                .extracting(DocumentResponse::title).containsExactly("링크");
        assertThat(documentService.getDocuments(owner.getId(), null, "TEXT", null, null, 0, 20).content())
                .extracting(DocumentResponse::title).containsExactly("메모");
        // 잘못된 유형은 조건 없음으로 처리 → 전체
        assertThat(documentService.getDocuments(owner.getId(), null, "VIDEO", null, null, 0, 20).content()).hasSize(2);
    }

    @Test
    @DisplayName("페이징: 5개를 2개씩 나누면 3페이지이고, 마지막 페이지에서는 다음 페이지가 없다")
    void paging() {
        // given: 자료 5개
        for (int i = 1; i <= 5; i++) {
            documentService.createDocument(owner.getId(), request("자료" + i, "본문", null, null));
        }

        // when: 2개씩 첫 페이지와 마지막(세 번째) 페이지 조회
        PageResponse<DocumentResponse> first = documentService.getDocuments(owner.getId(), null, null, null, null, 0, 2);
        PageResponse<DocumentResponse> last = documentService.getDocuments(owner.getId(), null, null, null, null, 2, 2);

        // then: 첫 페이지는 2개 + 다음 있음, 마지막 페이지는 1개 + 다음 없음, 전체 개수·페이지 수 정확
        assertThat(first.content()).hasSize(2);
        assertThat(first.totalElements()).isEqualTo(5);
        assertThat(first.totalPages()).isEqualTo(3);
        assertThat(first.hasNext()).isTrue();
        assertThat(last.content()).hasSize(1);
        assertThat(last.hasNext()).isFalse();

        // 첫 페이지와 마지막 페이지에 같은 자료가 겹치지 않음 (정렬 기준에 id를 넣어 순서가 고정됨)
        assertThat(first.content()).extracting(DocumentResponse::id)
                .doesNotContainAnyElementsOf(last.content().stream().map(DocumentResponse::id).toList());
    }

    @Test
    @DisplayName("페이지 크기가 너무 크거나 0 이하면 1~50 사이로 보정한다")
    void pageSizeIsClamped() {
        // when: size 1000, size 0으로 요청
        PageResponse<DocumentResponse> tooBig = documentService.getDocuments(owner.getId(), null, null, null, null, 0, 1000);
        PageResponse<DocumentResponse> zero = documentService.getDocuments(owner.getId(), null, null, null, null, -1, 0);

        // then: 최대 50, 최소 1, 음수 페이지는 0
        assertThat(tooBig.size()).isEqualTo(50);
        assertThat(zero.size()).isEqualTo(1);
        assertThat(zero.page()).isZero();
    }

    @Test
    @DisplayName("고정한 자료는 정렬과 상관없이 맨 위, 나머지는 최신순·오래된 순·제목순으로 정렬")
    void pinnedFirstAndSortOptions() {
        // given: 다 → 가 → 나 순서로 등록하고 "나"를 고정
        documentService.createDocument(owner.getId(), request("다 자료", "본문", null, null));
        documentService.createDocument(owner.getId(), request("가 자료", "본문", null, null));
        Long pinnedId = documentService.createDocument(owner.getId(), request("나 자료", "본문", null, null)).id();
        documentService.changePinned(pinnedId, owner.getId(), true);

        // when & then: 최신순 → 고정(나), 그다음 최근 등록(가), 가장 먼저 등록(다)
        assertThat(documentService.getDocuments(owner.getId(), null, null, null, "latest", 0, 20).content())
                .extracting(DocumentResponse::title).containsExactly("나 자료", "가 자료", "다 자료");
        // 오래된 순 → 고정(나), 다, 가
        assertThat(documentService.getDocuments(owner.getId(), null, null, null, "oldest", 0, 20).content())
                .extracting(DocumentResponse::title).containsExactly("나 자료", "다 자료", "가 자료");
        // 제목순 → 고정(나), 가, 다
        assertThat(documentService.getDocuments(owner.getId(), null, null, null, "title", 0, 20).content())
                .extracting(DocumentResponse::title).containsExactly("나 자료", "가 자료", "다 자료");
    }

    @Test
    @DisplayName("고정한 자료끼리는 먼저 누른 순서대로 앞에 오고, 이미 고정된 자료를 다시 눌러도 순서가 바뀌지 않는다")
    void pinnedInPinOrder() throws InterruptedException {
        // given: A, B, C 등록
        Long a = documentService.createDocument(owner.getId(), request("A", "본문", null, null)).id();
        documentService.createDocument(owner.getId(), request("B", "본문", null, null));
        Long c = documentService.createDocument(owner.getId(), request("C", "본문", null, null)).id();

        // when: C를 먼저, 그다음 A를 고정 (고정 시각이 확실히 다르도록 잠깐 기다림)
        documentService.changePinned(c, owner.getId(), true);
        Thread.sleep(10);
        documentService.changePinned(a, owner.getId(), true);
        // 이미 고정된 C를 다시 고정해도 순서는 그대로여야 함
        Thread.sleep(10);
        documentService.changePinned(c, owner.getId(), true);

        // then: 먼저 고정한 C → A → 고정 안 한 B
        assertThat(documentService.getDocuments(owner.getId(), null, null, null, "latest", 0, 20).content())
                .extracting(DocumentResponse::title).containsExactly("C", "A", "B");

        // C를 해제하면: A → 그다음 최신순(C, B)
        documentService.changePinned(c, owner.getId(), false);
        assertThat(documentService.getDocuments(owner.getId(), null, null, null, "latest", 0, 20).content())
                .extracting(DocumentResponse::title).containsExactly("A", "C", "B");
    }

    @Test
    @DisplayName("즐겨찾기를 바꿔도 최종 수정 시각(updatedAt)은 그대로")
    void pinDoesNotChangeUpdatedAt() {
        // given
        Long id = documentService.createDocument(owner.getId(), request("제목", "본문", null, null)).id();
        flushAndClear();
        DocumentResponse before = documentService.getDocumentById(id, owner.getId());

        // when: 고정
        documentService.changePinned(id, owner.getId(), true);
        flushAndClear();

        // then: 고정은 됐고 수정 시각은 같음
        DocumentResponse after = documentService.getDocumentById(id, owner.getId());
        assertThat(after.pinned()).isTrue();
        assertThat(after.updatedAt()).isEqualTo(before.updatedAt());
    }

    @Test
    @DisplayName("다른 사용자의 자료는 고정할 수 없다 (404)")
    void otherUserCannotPin() {
        Long id = documentService.createDocument(owner.getId(), request("내 자료", "본문", null, null)).id();

        assertThatThrownBy(() -> documentService.changePinned(id, other.getId(), true))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DOCUMENT_NOT_FOUND);
    }
}
