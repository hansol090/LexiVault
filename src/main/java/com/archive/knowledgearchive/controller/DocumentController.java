// [리뷰] 소유권 검증을 'id + userId' 조회로 처리하고, 타인 문서를 403이 아닌 404로 응답해
// 존재 여부까지 숨긴 점이 아주 좋음. 응답 DTO 도입도 잘 되어 있음.

package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.DocumentRequest;
import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.dto.PageResponse;
import com.archive.knowledgearchive.dto.PinRequest;
import com.archive.knowledgearchive.service.DocumentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

// Swagger UI에서 API를 묶어 보여줄 그룹 이름
@Tag(name = "자료", description = "자료 등록·조회·검색·수정·삭제 (본인 자료만 접근 가능)")
@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    // 컨트롤러는 HTTP 요청·응답만 담당하고, 실제 로직은 모두 서비스에 맡김 (리포지토리 직접 의존 제거)
    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    // 문서 등록
    @Operation(summary = "자료 등록", description = "tags를 함께 보내면 없는 태그는 새로 만들고 있는 태그는 재사용합니다.")
    @PostMapping
    public ResponseEntity<DocumentResponse> createDocument(
            // 토큰에서 꺼낸 로그인 사용자 ID (요청 바디가 아닌 토큰 기준이라 작성자를 위조할 수 없음)
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
            // 요청 바디를 DocumentRequest로 받고, @Valid로 제목·URL 규칙 검사 (실패 시 400)
            @Valid @RequestBody DocumentRequest request) {

        // 서비스에서 작성자 지정 + 저장
        DocumentResponse savedDocument =
                documentService.createDocument(userId, request);

        // 새로 만들어졌다는 뜻의 201 Created로 응답
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(savedDocument);
    }

    // 로그인한 사용자의 문서 목록을 페이지 단위로 조회
    // 예) GET /api/documents                      → 전체 첫 페이지(20개)
    //     GET /api/documents?tag=Spring           → Spring 태그 문서만
    //     GET /api/documents?type=LINK            → 링크 자료만
    //     GET /api/documents?q=트랜잭션&page=1     → 검색 결과의 두 번째 페이지
    @Operation(summary = "자료 목록 조회·검색 (페이징)", description = "최신순으로 한 페이지씩 반환합니다. tag·type·q를 함께 쓰면 모든 조건을 만족하는 자료만 반환합니다.")
    @GetMapping
    public PageResponse<DocumentResponse> getDocuments(
            // @Parameter(hidden = true): 토큰에서 꺼내는 값이라 Swagger 입력칸에 보이지 않게 숨김
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
            // 주소의 ?tag= 값 (없어도 되는 선택 값)
            @Parameter(description = "태그 이름 (대소문자 무시, 예: Spring)")
            @RequestParam(value = "tag", required = false) String tag,
            // 주소의 ?q= 검색어 (없어도 되는 선택 값)
            @Parameter(description = "검색어 (제목·본문·URL·태그 이름에서 검색)")
            @RequestParam(value = "q", required = false) String q,
            // 주소의 ?type= 값: TEXT(본문 자료) 또는 LINK(링크 자료), 없으면 전체
            @Parameter(description = "자료 유형: TEXT 또는 LINK")
            @RequestParam(value = "type", required = false) String type,
            // 주소의 ?sort= 값 (없으면 최신순)
            @Parameter(description = "정렬: latest(최신순, 기본) / oldest(오래된 순) / title(제목순) / updated(최근 수정순). 고정한 자료는 항상 먼저")
            @RequestParam(value = "sort", defaultValue = "latest") String sort,
            // 주소의 ?page= 값 (0부터 시작, 없으면 첫 페이지)
            @Parameter(description = "페이지 번호 (0부터 시작)")
            @RequestParam(value = "page", defaultValue = "0") int page,
            // 주소의 ?size= 값 (한 페이지 개수, 없으면 20, 최대 50)
            @Parameter(description = "한 페이지 개수 (최대 50)")
            @RequestParam(value = "size", defaultValue = "20") int size) {

        return documentService.getDocuments(userId, tag, type, q, sort, page, size);
    }

    // 본인의 문서 상세 조회
    @Operation(summary = "자료 상세 조회", description = "없거나 다른 사용자의 자료면 404를 반환합니다.")
    @GetMapping("/{id}")
    public DocumentResponse getDocumentById(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {

        // 문서가 없으면 서비스에서 404 예외가 발생해 GlobalExceptionHandler가 응답을 만듦
        return documentService.getDocumentById(id, userId);
    }

    // 본인의 문서 수정
    @Operation(summary = "자료 수정", description = "tags를 생략하면 기존 태그를 유지하고, 빈 배열([])이면 태그를 모두 제거합니다.")
    @PutMapping("/{id}")
    public DocumentResponse updateDocument(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId,
            // 등록과 같은 DTO와 검증 규칙 사용
            @Valid @RequestBody DocumentRequest request) {

        // 수정된 문서를 200 OK로 응답 (없으면 서비스에서 404 예외)
        return documentService.updateDocument(id, userId, request);
    }

    // 즐겨찾기(상단 고정) 켜기·끄기
    @Operation(summary = "자료 고정/해제", description = "{\"pinned\": true}면 목록 맨 위에 고정합니다. 최종 수정 시각은 바뀌지 않습니다.")
    @PatchMapping("/{id}/pin")
    public DocumentResponse changePinned(
            @PathVariable("id") Long id,
            @Valid @RequestBody PinRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return documentService.changePinned(id, userId, request.pinned());
    }

    // 본인의 문서 삭제
    @Operation(summary = "자료 삭제", description = "성공하면 본문 없이 204를 반환합니다.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable("id") Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {

        // 삭제 실행 (없거나 남의 문서면 서비스에서 404 예외)
        documentService.deleteDocument(id, userId);

        // 삭제 성공 시 본문 없이 204 No Content 응답
        return ResponseEntity.noContent().build();
    }
}
