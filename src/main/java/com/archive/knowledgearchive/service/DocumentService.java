
package com.archive.knowledgearchive.service;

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
    public Document createDocument(Document document) {
        return documentRepository.save(document);
    }

    // 전체 문서 조회
    public List<Document> getAllDocuments(Long userId) {
        return documentRepository.findAllByUser_Id(userId);
    }

    // 문서 상세 조회
    public Optional<Document> getDocumentById(
            Long id, Long userId) {

        return documentRepository.findByIdAndUser_Id(id, userId);
    }
    
    // 문서 수정
    @Transactional
    public Optional<Document> updateDocument(
            Long id, Long userId, Document request) {

        return documentRepository
                .findByIdAndUser_Id(id, userId)
                .map(document -> {
                    document.setTitle(request.getTitle());
                    document.setContent(request.getContent());
                    document.setSourceUrl(request.getSourceUrl());

                    return documentRepository.save(document);
                });
    }

    // 문서 삭제
    @Transactional
    public boolean deleteDocument(Long id, Long userId) {
        return documentRepository
                .deleteByIdAndUser_Id(id, userId) > 0;
    }
    
}
