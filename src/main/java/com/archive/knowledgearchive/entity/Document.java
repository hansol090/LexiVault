// [리뷰] 생성/수정 시간을 @PrePersist/@PreUpdate로 관리하는 방식 좋음.

package com.archive.knowledgearchive.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
// [리뷰:낮음] 위에서 jakarta.persistence.* 를 이미 import했으므로 아래 3줄은 중복. 삭제 가능.
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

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

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
    
    // [리뷰:중간] 모든 문서는 작성자가 있어야 하므로 @JoinColumn(name = "user_id", nullable = false) 권장.
    // ddl-auto: update는 기존 컬럼 제약을 바꾸지 않으니 기존 테이블은 직접 변경 필요:
    //   ALTER TABLE documents ALTER COLUMN user_id SET NOT NULL;  (user_id가 비어 있는 행이 있으면 먼저 정리)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    protected Document() {
    }

    public Document(String title, String content, String sourceUrl) {
        this.title = title;
        this.content = content;
        this.sourceUrl = sourceUrl;
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    // [리뷰:중간] @PreUpdate는 flush 시점에 호출됨. DocumentService.updateDocument가 flush 전에 DTO를 만들기 때문에
    // 수정 API 응답의 updatedAt이 '수정 전 값'으로 내려감 (DocumentService 코멘트 참고).
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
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
    
    // [리뷰:낮음] setter를 열어두면 어디서든 값이 바뀔 수 있음. 수정은 의미 있는 메서드 하나로 묶는 걸 권장:
    //   public void update(String title, String content, String sourceUrl) { ... }
    // (엔티티를 @RequestBody로 받을 수 있는 것도 이 setter들 때문)
    public void setTitle(String title) {
        this.title = title;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }
    
    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
