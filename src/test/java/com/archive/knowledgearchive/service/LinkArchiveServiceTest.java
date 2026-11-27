package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.ArchiveResponse;
import com.archive.knowledgearchive.dto.DocumentRequest;
import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.dto.DuplicateResponse;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.link.FetchedPage;
import com.archive.knowledgearchive.link.LinkFetchException;
import com.archive.knowledgearchive.link.PageFetcher;
import com.archive.knowledgearchive.repository.LinkArchiveRepository;
import com.archive.knowledgearchive.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.BDDMockito.willThrow;

// 링크 아카이빙 통합 테스트: 실제 인터넷 대신 가짜 PageFetcher가 정해 둔 HTML을 돌려줌
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LinkArchiveServiceTest {

    // 진짜 PageFetcher 대신 들어가는 가짜(Mockito) 객체
    @MockitoBean
    private PageFetcher pageFetcher;

    @Autowired
    private LinkArchiveService linkArchiveService;

    @Autowired
    private DocumentService documentService;

    @Autowired
    private LinkArchiveRepository linkArchiveRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    private User owner;
    private User other;

    @BeforeEach
    void setUp() {
        owner = userRepository.save(new User("owner", "owner@test.com", "encoded-password"));
        other = userRepository.save(new User("other", "other@test.com", "encoded-password"));
    }

    // 링크 자료 하나 만들기
    private DocumentResponse createLink(String url) {
        return documentService.createDocument(owner.getId(), new DocumentRequest("링크", "", url, List.of()));
    }

    // 가짜 PageFetcher가 이 HTML을 돌려주도록 설정
    // willReturn(...).given(mock).fetch(...) 형태: 설정하면서 fetch()를 실제로 호출하지 않음
    // (given(mock.fetch(...)) 형태는 설정 중에 fetch()가 한 번 실행돼서, 앞에서 "예외를 던져라"로 설정해 두었으면 그 예외가 터짐)
    private void givenPage(String url, String html) {
        willReturn(new FetchedPage(url, 200, Jsoup.parse(html, url))).given(pageFetcher).fetch(anyString());
    }

    @Test
    @DisplayName("링크 자료를 저장하면 보관본이 '가져오는 중'으로 만들어지고, 텍스트 자료는 만들어지지 않는다")
    void requestOnCreate() {
        DocumentResponse link = createLink("https://blog.test/post");
        DocumentResponse text = documentService.createDocument(owner.getId(),
                new DocumentRequest("메모", "본문", null, List.of()));

        assertThat(linkArchiveService.getArchive(link.id(), owner.getId()).status()).isEqualTo("PENDING");
        assertThat(linkArchiveService.getArchive(text.id(), owner.getId()).status()).isEqualTo("NONE");
    }

    @Test
    @DisplayName("가져오기에 성공하면 미리보기와 본문이 저장되고, 본문 내용으로 검색된다")
    void archiveSuccessAndSearch() {
        DocumentResponse link = createLink("https://blog.test/post");
        givenPage("https://blog.test/post", """
                <html><head><meta property="og:title" content="트랜잭션 전파 정리">
                <meta property="og:site_name" content="개발 블로그"></head>
                <body><article><p>REQUIRES_NEW는 새 트랜잭션을 연다</p></article></body></html>
                """);

        linkArchiveService.archive(link.id());
        entityManager.flush();
        entityManager.clear();

        ArchiveResponse archive = linkArchiveService.getArchive(link.id(), owner.getId());
        assertThat(archive.status()).isEqualTo("SUCCESS");
        assertThat(archive.title()).isEqualTo("트랜잭션 전파 정리");
        assertThat(archive.siteName()).isEqualTo("개발 블로그");
        // 제목·메모에는 없는 단어인데 보관한 본문에 있어서 검색됨
        assertThat(documentService.getDocuments(owner.getId(), null, null, "requires_new", null, 0, 20).content())
                .extracting(DocumentResponse::id).containsExactly(link.id());
    }

    @Test
    @DisplayName("가져오기에 실패하면 FAILED와 이유가 저장되고, 다시 가져오기로 성공할 수 있다")
    void archiveFailureThenRefetch() {
        DocumentResponse link = createLink("https://blog.test/gone");
        willThrow(new LinkFetchException("페이지가 응답하지 않아요 (HTTP 404).")).given(pageFetcher).fetch(anyString());

        linkArchiveService.archive(link.id());
        ArchiveResponse failed = linkArchiveService.getArchive(link.id(), owner.getId());
        assertThat(failed.status()).isEqualTo("FAILED");
        assertThat(failed.errorMessage()).contains("404");

        givenPage("https://blog.test/gone", "<html><head><title>돌아옴</title></head><body><p>본문</p></body></html>");
        ArchiveResponse refetched = linkArchiveService.refetch(link.id(), owner.getId());
        assertThat(refetched.status()).isEqualTo("SUCCESS");
        assertThat(refetched.title()).isEqualTo("돌아옴");
    }

    @Test
    @DisplayName("주소만 조금 다른 같은 링크는 중복으로 알려 주고, 수정 중인 자기 자신은 제외한다")
    void duplicate() {
        DocumentResponse link = createLink("https://www.blog.test/post/?utm_source=twitter");

        DuplicateResponse dup = linkArchiveService.findDuplicate(owner.getId(), "http://blog.test/post#comments", null);
        assertThat(dup.exists()).isTrue();
        assertThat(dup.documentId()).isEqualTo(link.id());

        assertThat(linkArchiveService.findDuplicate(owner.getId(), "https://blog.test/post", link.id()).exists()).isFalse();
        assertThat(linkArchiveService.findDuplicate(owner.getId(), "https://blog.test/other", null).exists()).isFalse();
        // 다른 사용자의 자료와는 비교하지 않음
        assertThat(linkArchiveService.findDuplicate(other.getId(), "https://blog.test/post", null).exists()).isFalse();
    }

    @Test
    @DisplayName("링크를 지워 텍스트 자료로 바꾸면 보관본도 삭제된다")
    void removeArchiveWhenLinkRemoved() {
        DocumentResponse link = createLink("https://blog.test/post");

        documentService.updateDocument(link.id(), owner.getId(), new DocumentRequest("메모로 변경", "본문", null, null));
        entityManager.flush();
        entityManager.clear();

        assertThat(linkArchiveRepository.findByDocument_Id(link.id())).isEmpty();
    }

    @Test
    @DisplayName("다른 사용자의 보관본은 볼 수도, 다시 가져올 수도 없다 (404), 텍스트 자료는 가져오기 불가 (400)")
    void accessControl() {
        DocumentResponse link = createLink("https://blog.test/post");
        DocumentResponse text = documentService.createDocument(owner.getId(),
                new DocumentRequest("메모", "본문", null, List.of()));

        assertThatThrownBy(() -> linkArchiveService.getArchive(link.id(), other.getId()))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DOCUMENT_NOT_FOUND);
        assertThatThrownBy(() -> linkArchiveService.refetch(link.id(), other.getId()))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DOCUMENT_NOT_FOUND);
        assertThatThrownBy(() -> linkArchiveService.refetch(text.id(), owner.getId()))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_A_LINK);
    }
}
