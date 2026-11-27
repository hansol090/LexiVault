package com.archive.knowledgearchive.dto;

import com.archive.knowledgearchive.entity.LinkArchive;

import java.time.LocalDateTime;

// 링크 보관본 응답 DTO
// status: NONE(보관본 없음) / PENDING(가져오는 중) / SUCCESS / FAILED
public record ArchiveResponse(
        String status,
        // 최종 주소 (리다이렉트 후)
        String fetchedUrl,
        // 사이트 이름
        String siteName,
        // 페이지 제목
        String title,
        // 설명
        String description,
        // 대표 이미지
        String imageUrl,
        // 보관한 본문 텍스트
        String bodyText,
        // 실패 이유
        String errorMessage,
        // 가져온 시각
        LocalDateTime fetchedAt,
        // 깨진 링크인지 (연속 2번 열리지 않음)
        boolean broken,
        // 마지막으로 링크 상태를 확인한 시각
        LocalDateTime lastCheckedAt,
        // 마지막 확인 실패 이유
        String checkMessage) {

    // 보관본이 없는 자료 (텍스트 자료, 또는 이 기능 전에 저장한 링크)
    public static ArchiveResponse none() {
        return new ArchiveResponse("NONE", null, null, null, null, null, null, null, null, false, null, null);
    }

    // 엔티티 → 응답
    public static ArchiveResponse from(LinkArchive archive) {
        return new ArchiveResponse(
                archive.getStatus().name(),
                archive.getFetchedUrl(),
                archive.getSiteName(),
                archive.getPageTitle(),
                archive.getDescription(),
                archive.getImageUrl(),
                archive.getBodyText(),
                archive.getErrorMessage(),
                archive.getFetchedAt(),
                archive.isBroken(),
                archive.getLastCheckedAt(),
                archive.getCheckMessage());
    }
}
