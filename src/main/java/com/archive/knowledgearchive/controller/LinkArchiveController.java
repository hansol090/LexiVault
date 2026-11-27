package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.ArchiveResponse;
import com.archive.knowledgearchive.dto.DuplicateResponse;
import com.archive.knowledgearchive.service.LinkArchiveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 링크 아카이빙 API: 보관본 조회·다시 가져오기, 중복 링크 확인
@Tag(name = "링크 보관", description = "링크 미리보기·본문 보관, 중복 링크 확인")
@RestController
public class LinkArchiveController {

    private final LinkArchiveService linkArchiveService;

    public LinkArchiveController(LinkArchiveService linkArchiveService) {
        this.linkArchiveService = linkArchiveService;
    }

    // 보관본 조회
    @Operation(summary = "링크 보관본", description = "status: NONE / PENDING(가져오는 중) / SUCCESS / FAILED")
    @GetMapping("/api/documents/{id}/archive")
    public ArchiveResponse getArchive(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return linkArchiveService.getArchive(id, userId);
    }

    // 다시 가져오기
    @Operation(summary = "링크 다시 가져오기", description = "지금 바로 페이지를 가져와 보관본을 갱신합니다. 텍스트 자료면 400.")
    @PostMapping("/api/documents/{id}/archive")
    public ArchiveResponse refetch(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return linkArchiveService.refetch(id, userId);
    }

    // 중복 링크 확인 (저장 전에 화면에서 호출)
    @Operation(summary = "이미 저장한 링크인지 확인", description = "www·http/https·끝 슬래시·utm 파라미터 차이는 같은 링크로 봅니다.")
    @GetMapping("/api/documents/duplicate")
    public DuplicateResponse findDuplicate(
            @RequestParam("url") String url,
            @RequestParam(value = "excludeId", required = false) Long excludeId,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return linkArchiveService.findDuplicate(userId, url, excludeId);
    }
}
