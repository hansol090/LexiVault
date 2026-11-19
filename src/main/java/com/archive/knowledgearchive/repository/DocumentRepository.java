
package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DocumentRepository
        extends JpaRepository<Document, Long> {

    // 특정 사용자의 문서 전체를 최신순(등록 시각 내림차순)으로 조회
    // (각 문서의 태그는 지연 로딩되지만 default_batch_fetch_size 설정으로 IN 조건 한 번에 함께 조회됨)
    List<Document> findAllByUser_IdOrderByCreatedAtDesc(Long userId);

    // 특정 태그가 붙은 내 문서만 최신순으로 조회
    // exists 서브쿼리를 쓴 이유: 조인으로 걸면 조건에 맞는 연결 행만큼 문서가 중복될 수 있어서,
    // "이 문서에 해당 태그가 하나라도 있는가"만 확인함
    @Query("""
            select d from Document d
            where d.user.id = :userId
              and exists (
                  select 1 from DocumentTag dt
                  where dt.document = d
                    and dt.tag.normalizedName = :normalizedTag
              )
            order by d.createdAt desc
            """)
    List<Document> findAllByUserIdAndTag(
            @Param("userId") Long userId,
            @Param("normalizedTag") String normalizedTag);

    // 특정 사용자의 문서 한 건 조회
    Optional<Document> findByIdAndUser_Id(
            Long id, Long userId);

    // [리뷰:참고] 파생 delete 쿼리는 내부적으로 SELECT 후 엔티티 단위로 DELETE함(그래서 @Transactional 필요 → 서비스에 있어서 OK).
    // 특정 사용자의 문서 삭제
    long deleteByIdAndUser_Id(Long id, Long userId);
}
