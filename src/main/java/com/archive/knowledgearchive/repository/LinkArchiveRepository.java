package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.LinkArchive;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

// 링크 보관본 조회·저장
public interface LinkArchiveRepository extends JpaRepository<LinkArchive, Long> {

    // 자료의 보관본
    Optional<LinkArchive> findByDocument_Id(Long documentId);

    // 자료의 보관본 삭제 (링크 자료를 텍스트 자료로 바꿨을 때)
    long deleteByDocument_Id(Long documentId);

    // 링크 검사 순서: 한 번도 확인 안 한 것(null) → 오래전에 확인한 것 (하루에 정해진 개수씩 돌아가며 확인)
    @Query("select a.document.id from LinkArchive a order by a.lastCheckedAt asc nulls first, a.id asc")
    List<Long> findDocumentIdsToCheck(Pageable pageable);

    // 주어진 자료 중 깨진 링크인 것의 ID (목록 한 페이지분을 쿼리 한 번으로 확인)
    @Query("select a.document.id from LinkArchive a where a.broken = true and a.document.id in :documentIds")
    List<Long> findBrokenDocumentIds(@Param("documentIds") Collection<Long> documentIds);
}
