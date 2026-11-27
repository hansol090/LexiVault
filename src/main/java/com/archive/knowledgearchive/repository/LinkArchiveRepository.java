package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.LinkArchive;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// 링크 보관본 조회·저장
public interface LinkArchiveRepository extends JpaRepository<LinkArchive, Long> {

    // 자료의 보관본
    Optional<LinkArchive> findByDocument_Id(Long documentId);

    // 자료의 보관본 삭제 (링크 자료를 텍스트 자료로 바꿨을 때)
    long deleteByDocument_Id(Long documentId);
}
