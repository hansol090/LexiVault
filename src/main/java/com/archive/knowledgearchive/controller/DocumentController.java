
package com.archive.knowledgearchive.controller;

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
    public ResponseEntity<Document> createDocument(
            @AuthenticationPrincipal Long userId,
            @RequestBody Document document) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        // 요청 본문에 포함된 user 정보는 신뢰하지 않고,
        // JWT로 확인한 로그인 사용자로 작성자를 지정
        document.setUser(user);

        Document savedDocument =
                documentService.createDocument(document);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(savedDocument);
    }

    // 로그인한 사용자의 문서 전체 조회
    @GetMapping
    public List<Document> getAllDocuments(
            @AuthenticationPrincipal Long userId) {
        return documentService.getAllDocuments(userId);
    }

    // 본인의 문서 상세 조회
    @GetMapping("/{id}")
    public ResponseEntity<Document> getDocumentById(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal Long userId) {

        return documentService.getDocumentById(id, userId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // 본인의 문서 수정
    @PutMapping("/{id}")
    public ResponseEntity<Document> updateDocument(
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
