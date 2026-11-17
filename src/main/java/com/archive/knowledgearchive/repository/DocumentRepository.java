
package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentRepository
        extends JpaRepository<Document, Long> {

    // [리뷰:중간] 정렬 조건이 없어 순서가 보장되지 않음. 대시보드가 '최근 자료'를 보여주므로
    // findAllByUser_IdOrderByCreatedAtDesc(Long userId) 권장. 자료가 많아지면 Pageable 받아서 Page<Document>로 페이징.
    // 특정 사용자의 문서 전체 조회
    List<Document> findAllByUser_Id(Long userId);

    // 특정 사용자의 문서 한 건 조회
    Optional<Document> findByIdAndUser_Id(
            Long id, Long userId);

    // [리뷰:참고] 파생 delete 쿼리는 내부적으로 SELECT 후 엔티티 단위로 DELETE함(그래서 @Transactional 필요 → 서비스에 있어서 OK).
    // 특정 사용자의 문서 삭제
    long deleteByIdAndUser_Id(Long id, Long userId);
}
