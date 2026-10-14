
package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.entity.Document;
import com.archive.knowledgearchive.entity.User;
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
            @RequestBody Document document) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "사용자를 찾을 수 없습니다."));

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
    public ResponseEntity<DocumentResponse> getDocumentById(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal Long userId) {

        return documentService.getDocumentById(id, userId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // 본인의 문서 수정
    @PutMapping("/{id}")
    public ResponseEntity<DocumentResponse> updateDocument(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal Long userId,
            @RequestBody Document document) {

        return documentService
                .updateDocument(id, userId, document)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // 본인의 문서 삭제
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal Long userId) {

        boolean deleted =
                documentService.deleteDocument(id, userId);

        if (!deleted) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.noContent().build();
    }
}
