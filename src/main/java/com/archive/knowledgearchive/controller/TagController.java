package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.TagRenameRequest;
import com.archive.knowledgearchive.dto.TagRenameResponse;
import com.archive.knowledgearchive.dto.TagResponse;
import com.archive.knowledgearchive.service.TagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 태그 API (/api/tags)
// Swagger UI에서 API를 묶어 보여줄 그룹 이름
@Tag(name = "태그", description = "내 태그 목록·이름 변경·합치기·삭제")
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

    // 태그 이름 변경 (이미 있는 다른 태그 이름이면 그 태그로 합쳐짐)
    @Operation(summary = "태그 이름 변경·합치기", description = "같은 이름(대소문자 무시)의 다른 태그가 있으면 그 태그로 합치고 merged=true를 반환합니다. 자료의 수정 시각은 바뀌지 않습니다.")
    @PatchMapping("/{id}")
    public TagRenameResponse renameTag(
            @PathVariable("id") Long id,
            @Valid @RequestBody TagRenameRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return tagService.renameTag(userId, id, request.name());
    }

    // 태그 삭제 (자료는 지우지 않고 태그만 떨어짐)
    @Operation(summary = "태그 삭제", description = "자료는 그대로 두고 이 태그만 모든 자료에서 제거합니다. 성공하면 204를 반환합니다.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTag(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        tagService.deleteTag(userId, id);
        return ResponseEntity.noContent().build();
    }
}
