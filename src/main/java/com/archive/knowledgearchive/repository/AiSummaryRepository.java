package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.AiSummary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// AI 요약 조회·저장
public interface AiSummaryRepository extends JpaRepository<AiSummary, Long> {

    // 자료의 AI 요약
    Optional<AiSummary> findByDocument_Id(Long documentId);
}
