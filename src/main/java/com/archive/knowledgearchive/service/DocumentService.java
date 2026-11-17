// [리뷰] 클래스 레벨 readOnly + 쓰기 메서드만 @Transactional 오버라이드한 구성 좋음.

package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.DocumentRequest;
import com.archive.knowledgearchive.dto.DocumentResponse;
import com.archive.knowledgearchive.entity.Document;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.DocumentRepository;
import com.archive.knowledgearchive.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class DocumentService {

    private final DocumentRepository documentRepository;

    // 문서 작성자를 찾기 위한 리포지토리 (컨트롤러에서 이곳으로 옮겨 옴)
    private final UserRepository userRepository;

    // 스프링이 두 리포지토리를 자동으로 넣어 주는 생성자 주입
    public DocumentService(
            DocumentRepository documentRepository,
            UserRepository userRepository) {
        this.documentRepository = documentRepository;
        this.userRepository = userRepository;
    }

    // 문서 등록
    @Transactional
    public DocumentResponse createDocument(Long userId, DocumentRequest request) {
        // 토큰 속 사용자 ID로 작성자를 찾고, 없으면 404(USER_NOT_FOUND) 에러
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        // 요청 값으로 새 문서 엔티티 생성 (제목 앞뒤 공백은 제거, 작성자는 로그인한 사용자로 고정)
        Document document = new Document(
                request.title().trim(),
                request.content(),
                request.sourceUrl(),
                user);

        // DB에 저장하고, 저장된 결과를 응답 DTO로 변환해 반환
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
    public DocumentResponse updateDocument(Long id, Long userId, DocumentRequest request) {
        // 수정할 내 문서 찾기 (없거나 남의 문서면 404)
        Document document = findMyDocument(id, userId);

        // 엔티티의 update 메서드로 값 변경 (영속 상태라 save() 없이도 커밋 때 UPDATE가 실행됨 = 변경 감지)
        document.update(
                request.title().trim(),
                request.content(),
                request.sourceUrl());

        // 변경 내용을 지금 바로 DB에 반영 → 이때 @PreUpdate가 실행되어 updatedAt이 새 시각으로 바뀜
        // (flush 없이 DTO를 만들면 응답에 '수정 전 시각'이 담기던 문제를 해결)
        documentRepository.flush();

        // 수정 시각까지 반영된 문서를 응답 DTO로 변환해 반환
        return DocumentResponse.from(document);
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
