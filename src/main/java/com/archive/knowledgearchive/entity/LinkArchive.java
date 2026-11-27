package com.archive.knowledgearchive.entity;

import com.archive.knowledgearchive.link.LinkMetadata;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

// 링크 자료의 보관본: 미리보기 정보(사이트 이름·제목·설명·이미지)와 본문 텍스트
// 원문 페이지가 사라지거나 바뀌어도 저장할 때의 내용을 볼 수 있고, 본문으로 검색도 가능
// (자료 테이블과 분리 → 백그라운드에서 갱신해도 자료의 수정 시각이 바뀌지 않음)
@Entity
@Table(name = "link_archives")
public class LinkArchive {

    // 기본키
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 보관 대상 자료 (자료당 하나, 자료가 삭제되면 DB가 함께 삭제)
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Document document;

    // 상태 (PENDING / SUCCESS / FAILED, 이름 그대로 문자열로 저장)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ArchiveStatus status;

    // 리다이렉트를 따라간 최종 주소
    @Column(name = "fetched_url", length = 2048)
    private String fetchedUrl;

    // 사이트 이름
    @Column(name = "site_name", length = 200)
    private String siteName;

    // 페이지 제목
    @Column(name = "page_title", length = 500)
    private String pageTitle;

    // 페이지 설명
    @Column(length = 1000)
    private String description;

    // 대표 이미지 주소
    @Column(name = "image_url", length = 2048)
    private String imageUrl;

    // 본문 텍스트 (최대 10만 자)
    @Column(name = "body_text", columnDefinition = "TEXT")
    private String bodyText;

    // 실패 이유 (사용자에게 보여 줄 문장)
    @Column(name = "error_message", length = 300)
    private String errorMessage;

    // 마지막으로 가져오기를 끝낸 시각
    @Column(name = "fetched_at")
    private LocalDateTime fetchedAt;

    // 처음 만든 시각
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // ===== 깨진 링크 검사 =====
    // 깨진 링크 판정을 위한 연속 실패 횟수 기준 (하루 이틀 일시적인 장애는 무시)
    public static final int BROKEN_THRESHOLD = 2;

    // 깨진 링크인지 (연속 실패가 기준 이상)
    // columnDefinition의 default: 개발 DB(ddl-auto: update)에서 이미 있는 행에 NOT NULL 컬럼을 추가할 수 있게
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean broken;

    // 연속으로 열리지 않은 횟수 (한 번이라도 열리면 0)
    @Column(name = "fail_count", nullable = false, columnDefinition = "integer default 0")
    private int failCount;

    // 마지막으로 링크 상태를 확인한 시각 (null이면 아직 확인 안 함 → 먼저 확인)
    @Column(name = "last_checked_at")
    private LocalDateTime lastCheckedAt;

    // 마지막 확인에서 실패한 이유 (성공하면 null)
    @Column(name = "check_message", length = 300)
    private String checkMessage;

    // JPA용 기본 생성자
    protected LinkArchive() {
    }

    // 새 보관본 (가져오는 중 상태로 시작)
    public LinkArchive(Document document) {
        this.document = document;
        this.status = ArchiveStatus.PENDING;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // 다시 가져오기 시작: 주소가 바뀌었을 수 있으므로 이전 내용과 링크 상태를 모두 비움
    public void markPending() {
        clear();
        this.status = ArchiveStatus.PENDING;
        this.broken = false;
        this.failCount = 0;
        this.lastCheckedAt = null;
        this.checkMessage = null;
    }

    // 링크가 정상적으로 열림 → 깨진 링크 표시 해제
    public void markHealthy(LocalDateTime now) {
        this.broken = false;
        this.failCount = 0;
        this.lastCheckedAt = now;
        this.checkMessage = null;
    }

    // 가져오기 실패 기록
    // - brokenSignal(404·연결 실패 등)이면 연속 실패 +1, 기준 이상이면 깨진 링크
    // - 그 외(로봇 차단·HTML 아님 등)는 링크가 살아 있는 것으로 보고 실패 횟수 초기화
    // - 이미 보관한 내용(SUCCESS)은 지우지 않음 → 원문이 사라져도 보관본으로 볼 수 있게 하는 게 이 기능의 목적
    public void recordFailure(String message, boolean brokenSignal, LocalDateTime now) {
        if (brokenSignal) {
            this.failCount++;
            this.broken = failCount >= BROKEN_THRESHOLD;
        } else {
            this.failCount = 0;
            this.broken = false;
        }
        this.lastCheckedAt = now;
        this.checkMessage = cut(message, 300);
        if (status != ArchiveStatus.SUCCESS) {
            markFailed(message, now);
        }
    }

    // 가져오기 성공
    public void markSuccess(String fetchedUrl, LinkMetadata metadata, LocalDateTime now) {
        this.status = ArchiveStatus.SUCCESS;
        this.fetchedUrl = cut(fetchedUrl, 2048);
        this.siteName = metadata.siteName();
        this.pageTitle = metadata.title();
        this.description = metadata.description();
        this.imageUrl = metadata.imageUrl();
        this.bodyText = metadata.bodyText();
        this.errorMessage = null;
        this.fetchedAt = now;
        // 가져왔다는 건 링크가 살아 있다는 뜻
        markHealthy(now);
    }

    // 가져오기 실패 (보관한 내용이 없을 때만 사용, 외부에서는 recordFailure 사용)
    private void markFailed(String errorMessage, LocalDateTime now) {
        clear();
        this.status = ArchiveStatus.FAILED;
        this.errorMessage = cut(errorMessage, 300);
        this.fetchedAt = now;
    }

    // 가져온 내용 비우기
    private void clear() {
        this.fetchedUrl = null;
        this.siteName = null;
        this.pageTitle = null;
        this.description = null;
        this.imageUrl = null;
        this.bodyText = null;
        this.errorMessage = null;
    }

    // 최대 길이로 자르기
    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    public Long getId() { return id; }
    public Document getDocument() { return document; }
    public ArchiveStatus getStatus() { return status; }
    public String getFetchedUrl() { return fetchedUrl; }
    public String getSiteName() { return siteName; }
    public String getPageTitle() { return pageTitle; }
    public String getDescription() { return description; }
    public String getImageUrl() { return imageUrl; }
    public String getBodyText() { return bodyText; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getFetchedAt() { return fetchedAt; }
    public boolean isBroken() { return broken; }
    public int getFailCount() { return failCount; }
    public LocalDateTime getLastCheckedAt() { return lastCheckedAt; }
    public String getCheckMessage() { return checkMessage; }
}
