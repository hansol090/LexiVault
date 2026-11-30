package com.archive.knowledgearchive.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

// 업로드한 이미지 파일의 정보 (파일 자체는 FileStorage에, 여기에는 누가·언제·무엇을 올렸는지)
@Entity
@Table(name = "stored_files")
public class StoredFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 저장 이름 = 주소에 쓰이는 값 (무작위 UUID + 확장자, 예: 3f9a1c...e2.png → 추측 불가)
    @Column(name = "file_key", nullable = false, unique = true, length = 64)
    private String fileKey;

    // 올린 사람 (사용자가 삭제되면 함께 삭제)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    // 사용자가 올린 원래 파일 이름 (화면 표시용, 저장 경로에는 쓰지 않음)
    @Column(name = "original_name", length = 255)
    private String originalName;

    // 파일 앞부분으로 판별한 종류 (image/png 등)
    @Column(name = "content_type", nullable = false, length = 50)
    private String contentType;

    // 바이트 크기
    @Column(nullable = false)
    private long size;

    // 올린 시각 (정리 작업이 "하루 지난 것"만 지우는 기준)
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected StoredFile() {
    }

    // 생성 시각을 직접 받음: 서비스가 주입받은 시계(Clock)로 정해서 테스트에서 시간을 조절할 수 있게
    public StoredFile(String fileKey, User user, String originalName, String contentType, long size,
                      LocalDateTime createdAt) {
        this.fileKey = fileKey;
        this.user = user;
        this.originalName = originalName;
        this.contentType = contentType;
        this.size = size;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getFileKey() { return fileKey; }
    public String getOriginalName() { return originalName; }
    public String getContentType() { return contentType; }
    public long getSize() { return size; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
