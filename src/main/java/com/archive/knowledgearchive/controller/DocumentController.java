// [리뷰] 소유권 검증을 'id + userId' 조회로 처리하고, 타인 문서를 403이 아닌 404로 응답해
// 존재 여부까지 숨긴 점이 아주 좋음. 응답 DTO 도입도 잘 되어 있음.

package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.DocumentRequest;
import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.service.DocumentService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    // 컨트롤러는 HTTP 요청·응답만 담당하고, 실제 로직은 모두 서비스에 맡김 (리포지토리 직접 의존 제거)
    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    // 문서 등록
    @PostMapping
    public ResponseEntity<DocumentResponse> createDocument(
            // 토큰에서 꺼낸 로그인 사용자 ID (요청 바디가 아닌 토큰 기준이라 작성자를 위조할 수 없음)
            @AuthenticationPrincipal Long userId,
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

    // 로그인한 사용자의 문서 목록 조회
    // 예) GET /api/documents                → 전체
    //     GET /api/documents?tag=Spring     → Spring 태그 문서만
    //     GET /api/documents?q=트랜잭션      → 검색어가 포함된 문서만
    //     GET /api/documents?tag=Spring&q=트랜잭션 → 두 조건 모두
    @GetMapping
    public List<DocumentResponse> getAllDocuments(
            @AuthenticationPrincipal Long userId,
            // 주소의 ?tag= 값 (없어도 되는 선택 값)
            @RequestParam(value = "tag", required = false) String tag,
            // 주소의 ?q= 검색어 (없어도 되는 선택 값)
            @RequestParam(value = "q", required = false) String q) {

        return documentService.getAllDocuments(userId, tag, q);
    }

    // 본인의 문서 상세 조회
    @GetMapping("/{id}")
    public DocumentResponse getDocumentById(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal Long userId) {

        // 문서가 없으면 서비스에서 404 예외가 발생해 GlobalExceptionHandler가 응답을 만듦
        return documentService.getDocumentById(id, userId);
    }

    // 본인의 문서 수정
    @PutMapping("/{id}")
    public DocumentResponse updateDocument(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal Long userId,
            // 등록과 같은 DTO와 검증 규칙 사용
            @Valid @RequestBody DocumentRequest request) {

        // 수정된 문서를 200 OK로 응답 (없으면 서비스에서 404 예외)
        return documentService.updateDocument(id, userId, request);
    }

    // 본인의 문서 삭제
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal Long userId) {

        // 삭제 실행 (없거나 남의 문서면 서비스에서 404 예외)
        documentService.deleteDocument(id, userId);

        // 삭제 성공 시 본문 없이 204 No Content 응답
        return ResponseEntity.noContent().build();
    }
}
