
package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.entity.Document;
import com.archive.knowledgearchive.repository.DocumentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class DocumentService {

    private final DocumentRepository documentRepository;

    public DocumentService(DocumentRepository documentRepository) {
        this.documentRepository = documentRepository;
    }

    // 문서 등록
    @Transactional
    public DocumentResponse createDocument(Document document) {
        Document savedDocument = documentRepository.save(document);
        return DocumentResponse.from(savedDocument);
    }

    // 사용자별 문서 목록 조회
    public List<DocumentResponse> getAllDocuments(Long userId) {
        return documentRepository.findAllByUser_Id(userId)
                .stream()
                .map(DocumentResponse::from)
                .toList();
    }

    // 문서 상세 조회
    public Optional<DocumentResponse> getDocumentById(
            Long id, Long userId) {

        return documentRepository.findByIdAndUser_Id(id, userId)
                .map(DocumentResponse::from);
    }

    // 문서 수정
    @Transactional
    public Optional<DocumentResponse> updateDocument(
            Long id, Long userId, Document request) {

        return documentRepository
                .findByIdAndUser_Id(id, userId)
                .map(document -> {
                    document.setTitle(request.getTitle());
                    document.setContent(request.getContent());
                    document.setSourceUrl(request.getSourceUrl());

                    Document updatedDocument =
                            documentRepository.save(document);

                    return DocumentResponse.from(updatedDocument);
                });
    }

    // 문서 삭제
    @Transactional
    public boolean deleteDocument(Long id, Long userId) {
        return documentRepository
                .deleteByIdAndUser_Id(id, userId) > 0;
    }
}
