// [리뷰] 소유권 검증을 'id + userId' 조회로 처리하고, 타인 문서를 403이 아닌 404로 응답해
// 존재 여부까지 숨긴 점이 아주 좋음. 응답 DTO 도입도 잘 되어 있음. 남은 큰 숙제는 '요청 DTO'.

package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.entity.Document;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.UserRepository;
import com.archive.knowledgearchive.service.DocumentService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentService documentService;
    // [리뷰:중간] 컨트롤러가 Repository를 직접 의존함. '사용자 조회 + 작성자 지정'은 비즈니스 로직이므로
    // DocumentService.createDocument(userId, request) 안으로 옮기면 컨트롤러는 DocumentService만 의존하게 됨.
    private final UserRepository userRepository;

    public DocumentController(
            DocumentService documentService,
            UserRepository userRepository) {
        this.documentService = documentService;
        this.userRepository = userRepository;
    }

    // 문서 등록
    @PostMapping
    public ResponseEntity<DocumentResponse> createDocument(
            @AuthenticationPrincipal Long userId,
            // [리뷰:높음] 요청 바디로 엔티티(Document)를 직접 받고 있음.
            //  ① JSON 필드가 엔티티 setter로 바로 들어감(지금은 user를 덮어써서 괜찮지만 필드가 늘수록 위험)
            //  ② @Valid 검증이 없어 title이 비면 DB NOT NULL 제약에서 실패함 (지금은 전역 예외 처리로 409 응답)
            // → 아래 같은 요청 DTO + @Valid 사용 권장:
            //   public record DocumentRequest(
            //       @NotBlank @Size(max = 200) String title,
            //       String content,
            //       @Size(max = 2048) String sourceUrl) {}
            //   ... @Valid @RequestBody DocumentRequest request
            @RequestBody Document document) {

        // 토큰 속 사용자 ID로 회원을 찾고, 없으면 404(USER_NOT_FOUND) 에러
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        // 로그인한 사용자를 작성자로 지정
        document.setUser(user);

        DocumentResponse savedDocument =
                documentService.createDocument(document);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(savedDocument);
    }

    // 로그인한 사용자의 문서 전체 조회
    @GetMapping
    public List<DocumentResponse> getAllDocuments(
            @AuthenticationPrincipal Long userId) {

        return documentService.getAllDocuments(userId);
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
            // [리뷰:높음] 수정도 등록과 동일하게 DocumentRequest + @Valid 로 교체 권장.
            @RequestBody Document document) {

        // 수정된 문서를 200 OK로 응답 (없으면 서비스에서 404 예외)
        return documentService.updateDocument(id, userId, document);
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
