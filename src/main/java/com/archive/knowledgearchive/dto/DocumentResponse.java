package com.archive.knowledgearchive.dto;

import com.archive.knowledgearchive.entity.Document;
import com.archive.knowledgearchive.entity.Tag;

import java.time.LocalDateTime;
import java.util.List;

// 문서 응답 DTO (엔티티를 그대로 내보내지 않고 필요한 값만 골라 담음)
// record: 생성자·getter·equals를 자동으로 만들어 주는 Java 17 문법 (예전 클래스 버전보다 50줄가량 짧음)
public record DocumentResponse(
        // 문서 ID
        Long id,
        // 제목
        String title,
        // 본문
        String content,
        // 출처 URL (없으면 null)
        String sourceUrl,
        // 즐겨찾기(상단 고정) 여부
        boolean pinned,
        // 고정한 시각 (고정 안 했으면 null)
        LocalDateTime pinnedAt,
        // 태그 이름 목록 (붙인 순서대로, 예: ["Spring", "JPA"])
        List<String> tags,
        // 등록 시각
        LocalDateTime createdAt,
        // 최종 수정 시각
        LocalDateTime updatedAt,
        // 깨진 링크인지 (링크 검사에서 연속으로 열리지 않음)
        boolean brokenLink) {

    // 엔티티 → 응답 DTO 변환 (깨진 링크 정보 없이: 등록·수정·고정 응답)
    public static DocumentResponse from(Document document) {
        return from(document, false);
    }

    // 엔티티 → 응답 DTO 변환 (목록·상세에서 깨진 링크 여부를 함께)
    public static DocumentResponse from(Document document, boolean brokenLink) {
        return new DocumentResponse(
                document.getId(),
                document.getTitle(),
                document.getContent(),
                document.getSourceUrl(),
                document.isPinned(),
                document.getPinnedAt(),
                // 연결된 태그 엔티티에서 화면용 이름만 꺼냄
                document.getTags().stream()
                        .map(Tag::getName)
                        .toList(),
                document.getCreatedAt(),
                document.getUpdatedAt(),
                brokenLink);
    }
}
