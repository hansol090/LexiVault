
package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentRepository
        extends JpaRepository<Document, Long> {

    // 특정 사용자의 문서 전체 조회
    List<Document> findAllByUser_Id(Long userId);

    // 특정 사용자의 문서 한 건 조회
    Optional<Document> findByIdAndUser_Id(
            Long id, Long userId);

    // 특정 사용자의 문서 삭제
    long deleteByIdAndUser_Id(Long id, Long userId);
}
