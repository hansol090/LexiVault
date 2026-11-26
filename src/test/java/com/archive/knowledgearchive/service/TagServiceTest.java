package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.DocumentRequest;
import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.dto.TagRenameResponse;
import com.archive.knowledgearchive.dto.TagResponse;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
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

// 태그 이름 변경·합치기·삭제 테스트 (실제 DB(H2)와 함께, 테스트마다 롤백)
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TagServiceTest {

    @Autowired
    private TagService tagService;

    // 태그가 붙은 자료를 만들고 결과를 확인하기 위한 서비스
    @Autowired
    private DocumentService documentService;

    @Autowired
    private UserRepository userRepository;

    // DB 반영 후 1차 캐시를 비워 "DB에서 다시 읽은 결과"를 확인하기 위해 사용
    @Autowired
    private EntityManager entityManager;

    private User owner;
    private User other;

    @BeforeEach
    void setUp() {
        owner = userRepository.save(new User("owner", "owner@test.com", "encoded-password"));
        other = userRepository.save(new User("other", "other@test.com", "encoded-password"));
    }

    // 태그가 붙은 자료를 하나 만들고 id 반환
    private Long createDoc(String title, List<String> tags) {
        return documentService.createDocument(owner.getId(), new DocumentRequest(title, "본문", null, tags)).id();
    }

    // 이름으로 내 태그 id 찾기
    private Long tagId(String name) {
        return tagService.getMyTags(owner.getId()).stream()
                .filter(tag -> tag.name().equals(name))
                .findFirst().orElseThrow().id();
    }

    // DB 반영 + 1차 캐시 비우기
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    // 자료의 태그 이름 목록 (DB에서 다시 읽음)
    private List<String> tagsOf(Long documentId) {
        return documentService.getDocumentById(documentId, owner.getId()).tags();
    }

    @Test
    @DisplayName("겹치지 않는 이름으로 바꾸면 이름만 바뀌고, 그 태그가 붙은 자료에도 새 이름이 보인다")
    void renameSimple() {
        Long doc = createDoc("자료", List.of("Spring"));
        flushAndClear();

        TagRenameResponse result = tagService.renameTag(owner.getId(), tagId("Spring"), "#Spring Boot");
        flushAndClear();

        // '#'이 떼어지고 이름만 변경
        assertThat(result.merged()).isFalse();
        assertThat(result.name()).isEqualTo("Spring Boot");
        assertThat(tagsOf(doc)).containsExactly("Spring Boot");
    }

    @Test
    @DisplayName("대소문자만 바꾸는 것도 가능하다 (자기 자신과 겹치는 건 합치기가 아님)")
    void renameCaseOnly() {
        createDoc("자료", List.of("spring"));
        flushAndClear();

        TagRenameResponse result = tagService.renameTag(owner.getId(), tagId("spring"), "Spring");

        assertThat(result.merged()).isFalse();
        assertThat(result.name()).isEqualTo("Spring");
    }

    @Test
    @DisplayName("이미 있는 다른 태그 이름으로 바꾸면 합쳐지고, 두 태그가 다 붙은 자료에는 하나만 남는다")
    void renameMergesIntoExistingTag() {
        // given: A는 [JPA], B는 [JPA, Hibernate], C는 [Hibernate]
        Long a = createDoc("A", List.of("JPA"));
        Long b = createDoc("B", List.of("JPA", "Hibernate"));
        Long c = createDoc("C", List.of("Hibernate"));
        flushAndClear();

        // when: Hibernate → "jpa" (대소문자 무시로 JPA와 같은 이름)
        TagRenameResponse result = tagService.renameTag(owner.getId(), tagId("Hibernate"), "jpa");
        flushAndClear();

        // then: 기존 JPA 태그(표시 이름 그대로)로 합쳐짐
        assertThat(result.merged()).isTrue();
        assertThat(result.name()).isEqualTo("JPA");
        assertThat(tagsOf(a)).containsExactly("JPA");
        assertThat(tagsOf(b)).containsExactly("JPA");   // 중복 없이 하나만
        assertThat(tagsOf(c)).containsExactly("JPA");
        // 태그는 JPA 하나만 남고 자료 3개에 붙어 있음
        List<TagResponse> tags = tagService.getMyTags(owner.getId());
        assertThat(tags).extracting(TagResponse::name).containsExactly("JPA");
        assertThat(tags.get(0).documentCount()).isEqualTo(3L);
    }

    @Test
    @DisplayName("태그를 삭제하면 자료는 남고 그 태그만 떨어지며, 자료의 수정 시각은 그대로")
    void deleteTagKeepsDocuments() {
        Long doc = createDoc("자료", List.of("Spring", "JPA"));
        flushAndClear();
        DocumentResponse before = documentService.getDocumentById(doc, owner.getId());

        tagService.deleteTag(owner.getId(), tagId("Spring"));
        flushAndClear();

        DocumentResponse after = documentService.getDocumentById(doc, owner.getId());
        assertThat(after.tags()).containsExactly("JPA");
        assertThat(after.updatedAt()).isEqualTo(before.updatedAt());
        assertThat(tagService.getMyTags(owner.getId())).extracting(TagResponse::name).containsExactly("JPA");
    }

    @Test
    @DisplayName("다른 사용자의 태그는 바꾸거나 지울 수 없다 (404)")
    void otherUserCannotManageTag() {
        createDoc("자료", List.of("Spring"));
        flushAndClear();
        Long id = tagId("Spring");

        assertThatThrownBy(() -> tagService.renameTag(other.getId(), id, "Hacked"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.TAG_NOT_FOUND);
        assertThatThrownBy(() -> tagService.deleteTag(other.getId(), id))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.TAG_NOT_FOUND);
    }
}
