package com.archive.knowledgearchive.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

// 자료의 AI 요약과 추천 태그 (자료당 하나, 다시 만들면 덮어씀)
// 저장해 두는 이유: 상세 화면을 열 때마다 AI를 부르면 느리고 무료 한도가 금방 닳음
@Entity
@Table(name = "ai_summaries")
public class AiSummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 요약한 자료 (자료가 삭제되면 함께 삭제)
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Document document;

    // 요약
    @Column(nullable = false, length = 1000)
    private String summary;

    // 추천 태그 (줄바꿈으로 이어 붙여 저장, 태그에는 줄바꿈이 없음)
    @Column(name = "suggested_tags", length = 300)
    private String suggestedTags;

    // 요약할 때의 자료 내용 지문(SHA-256) → 지금 내용과 다르면 "자료가 바뀐 뒤의 요약이 아님" 표시
    // 수정 시각으로 비교하지 않는 이유: 태그만 추가해도 수정 시각이 바뀌지만 요약 내용과는 상관없음
    @Column(name = "source_hash", nullable = false, length = 64)
    private String sourceHash;

    // 사용한 모델
    @Column(nullable = false, length = 100)
    private String model;

    // 만든 시각
    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    protected AiSummary() {
    }

    public AiSummary(Document document) {
        this.document = document;
    }

    // 새 결과로 덮어쓰기
    public void update(String summary, List<String> tags, String sourceHash, String model, LocalDateTime now) {
        this.summary = summary;
        this.suggestedTags = String.join("\n", tags);
        this.sourceHash = sourceHash;
        this.model = model;
        this.generatedAt = now;
    }

    // 추천 태그 목록
    public List<String> getSuggestedTagList() {
        if (suggestedTags == null || suggestedTags.isBlank()) {
            return List.of();
        }
        return Arrays.stream(suggestedTags.split("\n")).filter(tag -> !tag.isBlank()).toList();
    }

    public String getSummary() { return summary; }
    public String getSourceHash() { return sourceHash; }
    public String getModel() { return model; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
}
