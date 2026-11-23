package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.TagResponse;
import com.archive.knowledgearchive.service.TagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 태그 API (/api/tags)
// Swagger UI에서 API를 묶어 보여줄 그룹 이름
@Tag(name = "태그", description = "내 태그 목록")
@RestController
@RequestMapping("/api/tags")
public class TagController {

    // 태그 로직을 맡은 서비스
    private final TagService tagService;

    // 생성자 주입
    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    // 내 태그 목록 조회 (예: [{"id":1,"name":"Spring","documentCount":3}, ...])
    @Operation(summary = "내 태그 목록", description = "자료에 붙어 있는 태그만, 많이 쓴 순서로 반환합니다.")
    @GetMapping
    public List<TagResponse> getMyTags(@Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        // 토큰 속 사용자 ID로 본인 태그만 조회
        return tagService.getMyTags(userId);
    }
}
