// [리뷰:낮음] 엔티티 대신 응답 DTO를 내보내는 구조 좋음(LAZY user 직렬화 문제도 피함).
// Java 17이니 다른 DTO처럼 record로 바꾸면 생성자/getter가 아래 몇 줄로 줄어듦:
//   public record DocumentResponse(Long id, String title, String content, String sourceUrl,
//                                  LocalDateTime createdAt, LocalDateTime updatedAt) {
//       public static DocumentResponse from(Document d) {
//           return new DocumentResponse(d.getId(), d.getTitle(), d.getContent(),
//                   d.getSourceUrl(), d.getCreatedAt(), d.getUpdatedAt());
//       }
//   }
// 추가로 type("TEXT"/"LINK") 필드를 내려주면 프론트 3곳에 흩어진 유형 판별 로직을 없앨 수 있음.

package com.archive.knowledgearchive.dto;

import java.time.LocalDateTime;

import com.archive.knowledgearchive.entity.Document;

public class DocumentResponse {

    private Long id;
    private String title;
    private String content;
    private String sourceUrl;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public DocumentResponse() {
    }

    public DocumentResponse(
            Long id,
            String title,
            String content,
            String sourceUrl,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.sourceUrl = sourceUrl;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static DocumentResponse from(Document document) {
        return new DocumentResponse(
                document.getId(),
                document.getTitle(),
                document.getContent(),
                document.getSourceUrl(),
                document.getCreatedAt(),
                document.getUpdatedAt()
        );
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
}
