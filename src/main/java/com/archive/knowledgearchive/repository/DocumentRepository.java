
package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentRepository
        extends JpaRepository<Document, Long> {

    // 특정 사용자의 문서 전체를 최신순(등록 시각 내림차순)으로 조회
    // (각 문서의 태그는 지연 로딩되지만 default_batch_fetch_size 설정으로 IN 조건 한 번에 함께 조회됨)
    List<Document> findAllByUser_IdOrderByCreatedAtDesc(Long userId);

    // 특정 사용자의 문서 한 건 조회
    Optional<Document> findByIdAndUser_Id(
            Long id, Long userId);

    // [리뷰:참고] 파생 delete 쿼리는 내부적으로 SELECT 후 엔티티 단위로 DELETE함(그래서 @Transactional 필요 → 서비스에 있어서 OK).
    // 특정 사용자의 문서 삭제
    long deleteByIdAndUser_Id(Long id, Long userId);
}
