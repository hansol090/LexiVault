package com.archive.knowledgearchive.entity;

import com.archive.knowledgearchive.link.UrlNormalizer;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "documents")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "source_url", length = 2048)
    private String sourceUrl;

    // 중복 확인용으로 정규화한 주소 (예: https://www.a.com/x/?utm_source=y → a.com/x)
    // sourceUrl이 바뀔 때 항상 같이 바뀌도록 생성자와 update()에서만 설정
    @Column(name = "normalized_url", length = 2048)
    private String normalizedUrl;

    // 즐겨찾기(상단 고정)한 시각: null이면 고정 안 함
    // true/false 대신 시각을 저장해서, 고정한 자료끼리는 "누른 순서대로" 정렬할 수 있음
    @Column(name = "pinned_at")
    private LocalDateTime pinnedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // 작성자: 모든 문서는 반드시 작성자가 있어야 하므로 DB 컬럼도 NOT NULL
    // (ddl-auto: update는 기존 컬럼 제약을 바꾸지 않아, 이미 만들어진 테이블은 ALTER TABLE로 직접 변경)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // 이 문서에 붙은 태그 연결 목록 (주인은 DocumentTag.document, 이쪽은 조회용 반대편)
    // cascade ALL: 문서를 저장·삭제하면 연결도 함께 저장·삭제
    // orphanRemoval: 목록에서 빠진 연결은 DB에서도 삭제
    // @OrderBy: DB에서 불러올 때도 붙인 순서(id 오름차순)대로 정렬
    @OneToMany(mappedBy = "document", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<DocumentTag> documentTags = new ArrayList<>();

    // JPA가 DB에서 조회한 데이터로 객체를 만들 때 사용하는 기본 생성자 (외부에서는 사용 불가)
    protected Document() {
    }

    // 새 문서를 만드는 생성자: 작성자(user)까지 함께 받아 "작성자 없는 문서"가 만들어지지 않게 함
    public Document(String title, String content, String sourceUrl, User user) {
        // 제목 저장
        this.title = title;
        // 본문 저장
        this.content = content;
        // 출처 URL 저장
        this.sourceUrl = sourceUrl;
        // 비교용 주소 (URL이 없으면 null)
        this.normalizedUrl = UrlNormalizer.normalize(sourceUrl);
        // 작성자 저장
        this.user = user;
    }

    // DB에 처음 저장(INSERT)되기 직전에 자동 실행: 생성·수정 시각을 현재 시각으로 기록
    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    // DB에 수정(UPDATE)되기 직전(flush 시점)에 자동 실행: 수정 시각을 현재 시각으로 갱신
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // 문서 내용 수정: setter 3개 대신 "수정"이라는 의미가 드러나는 메서드 하나로 묶음
    public void update(String title, String content, String sourceUrl) {
        // 제목 변경
        this.title = title;
        // 본문 변경
        this.content = content;
        // 출처 URL 변경
        this.sourceUrl = sourceUrl;
        // 비교용 주소도 함께 변경
        this.normalizedUrl = UrlNormalizer.normalize(sourceUrl);
    }

    // 문서의 태그를 새 목록으로 교체 (등록·수정 때 사용)
    // 전부 지우고 다시 넣지 않고 "빠진 것만 삭제, 새것만 추가"하는 이유:
    // Hibernate는 flush 때 INSERT를 DELETE보다 먼저 실행하므로, 같은 태그를 지웠다 다시 넣으면
    // (document_id, tag_id) 유니크 제약에 걸릴 수 있기 때문
    public void changeTags(List<Tag> tags) {
        // 새 목록에 없는 기존 연결은 제거 (orphanRemoval로 DB에서도 삭제됨)
        documentTags.removeIf(documentTag -> !tags.contains(documentTag.getTag()));

        // 새 목록 중 아직 연결되지 않은 태그만 추가 (cascade로 DB에도 저장됨)
        for (Tag tag : tags) {
            boolean alreadyLinked = documentTags.stream()
                    .anyMatch(documentTag -> documentTag.getTag() == tag);
            if (!alreadyLinked) {
                documentTags.add(new DocumentTag(this, tag));
            }
        }
    }

    // 이 문서에 붙은 태그 목록 (연결 엔티티에서 태그만 꺼내서 반환)
    public List<Tag> getTags() {
        return documentTags.stream()
                .map(DocumentTag::getTag)
                .toList();
    }

    public Long getId() {
        return id;
    }

    // 중복 확인용 주소
    public String getNormalizedUrl() {
        return normalizedUrl;
    }

    // 고정 여부 (고정한 시각이 있으면 고정된 것)
    public boolean isPinned() {
        return pinnedAt != null;
    }

    public LocalDateTime getPinnedAt() {
        return pinnedAt;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public User getUser() {
        return user;
    }
}
