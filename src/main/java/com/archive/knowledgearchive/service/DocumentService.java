// [리뷰] 클래스 레벨 readOnly + 쓰기 메서드만 @Transactional 오버라이드한 구성 좋음.

package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.entity.Document;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.DocumentRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class DocumentService {

    private final DocumentRepository documentRepository;

    public DocumentService(DocumentRepository documentRepository) {
        this.documentRepository = documentRepository;
    }

    // 문서 등록
    @Transactional
    // [리뷰:중간] 컨트롤러의 사용자 조회 로직을 여기로 옮기고 시그니처를
    // createDocument(Long userId, DocumentRequest request) 로 바꾸는 걸 권장. new Document(...) 생성도 서비스 안에서.
    public DocumentResponse createDocument(Document document) {
        Document savedDocument = documentRepository.save(document);
        return DocumentResponse.from(savedDocument);
    }

    // 사용자별 문서 목록 조회
    // [리뷰:낮음] 리포지토리를 OrderByCreatedAtDesc 로 바꾸면 여기도 함께 변경.
    public List<DocumentResponse> getAllDocuments(Long userId) {
        return documentRepository.findAllByUser_Id(userId)
                .stream()
                .map(DocumentResponse::from)
                .toList();
    }

    // 문서 상세 조회
    public DocumentResponse getDocumentById(Long id, Long userId) {
        // 내 문서를 찾아 응답 DTO로 변환 (없거나 남의 문서면 findMyDocument에서 404)
        return DocumentResponse.from(findMyDocument(id, userId));
    }

    // 문서 수정
    @Transactional
    public DocumentResponse updateDocument(
            Long id, Long userId, Document request) {

        // 수정할 내 문서 찾기 (없거나 남의 문서면 404)
        Document document = findMyDocument(id, userId);

        document.setTitle(request.getTitle());
        document.setContent(request.getContent());
        document.setSourceUrl(request.getSourceUrl());

        // [리뷰:높음]
        //  ① 조회해 온 엔티티는 영속 상태라 save()가 필요 없음(변경 감지로 커밋 시 UPDATE 실행)
        //  ② 더 중요한 문제: @PreUpdate는 flush 때 실행되는데 DTO는 그 전에 만들어지므로
        //     응답의 updatedAt이 '수정 전 시간'으로 내려감. 상세 화면에 최종 수정일을 띄우면 틀린 값이 보임.
        // 해결: documentRepository.saveAndFlush(document) 로 바꾸거나,
        //       엔티티 update() 메서드 안에서 updatedAt = LocalDateTime.now() 를 직접 갱신.
        Document updatedDocument =
                documentRepository.save(document);

        return DocumentResponse.from(updatedDocument);
    }

    // 문서 삭제
    @Transactional
    public void deleteDocument(Long id, Long userId) {
        // 내 문서만 삭제하고, 지워진 개수를 받음
        long deletedCount = documentRepository.deleteByIdAndUser_Id(id, userId);

        // 하나도 지워지지 않았으면 없거나 남의 문서이므로 404
        if (deletedCount == 0) {
            throw new CustomException(ErrorCode.DOCUMENT_NOT_FOUND);
        }
    }

    // 문서 ID + 로그인 사용자 ID로 내 문서를 찾는 공통 메서드 (조회·수정에서 함께 사용)
    private Document findMyDocument(Long id, Long userId) {
        // 두 조건이 모두 맞는 문서만 조회하고, 없으면 404(DOCUMENT_NOT_FOUND) 에러
        return documentRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.DOCUMENT_NOT_FOUND));
    }
}
