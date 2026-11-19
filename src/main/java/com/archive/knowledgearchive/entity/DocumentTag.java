package com.archive.knowledgearchive.entity;

import jakarta.persistence.*;

// 문서와 태그를 이어 주는 연결 엔티티 (문서 N : 태그 M 관계를 1:N + N:1 두 개로 풀어서 표현)
// @ManyToMany 대신 직접 만든 이유: 연결 테이블에 컬럼(예: 연결 시각, AI가 붙인 태그인지 여부)을 나중에 추가할 수 있고,
// 어떤 SQL이 실행되는지 예측하기 쉽기 때문
@Entity
@Table(
    name = "document_tags",
    uniqueConstraints = {
        // 같은 문서에 같은 태그가 두 번 붙지 않도록 DB에서도 막음
        @UniqueConstraint(
            name = "uk_document_tags_document_tag",
            columnNames = {"document_id", "tag_id"}
        )
    }
)
public class DocumentTag {

    // 기본키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 연결된 문서
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    private Document document;

    // 연결된 태그
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tag_id", nullable = false)
    private Tag tag;

    // JPA용 기본 생성자 (외부 사용 금지)
    protected DocumentTag() {
    }

    // 문서-태그 연결 생성 (Document.changeTags()에서만 사용하도록 같은 패키지 안에서만 접근 가능)
    DocumentTag(Document document, Tag tag) {
        this.document = document;
        this.tag = tag;
    }

    public Long getId() {
        return id;
    }

    public Document getDocument() {
        return document;
    }

    public Tag getTag() {
        return tag;
    }
}
