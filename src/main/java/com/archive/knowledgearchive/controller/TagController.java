package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.TagResponse;
import com.archive.knowledgearchive.service.TagService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 태그 API (/api/tags)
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
    @GetMapping
    public List<TagResponse> getMyTags(@AuthenticationPrincipal Long userId) {
        // 토큰 속 사용자 ID로 본인 태그만 조회
        return tagService.getMyTags(userId);
    }
}
