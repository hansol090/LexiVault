package com.archive.knowledgearchive.entity;

// 링크 보관 상태
public enum ArchiveStatus {
    // 가져오는 중 (저장 직후 백그라운드에서 처리)
    PENDING,
    // 가져오기 성공
    SUCCESS,
    // 가져오기 실패 (error_message에 이유)
    FAILED
}
