package com.archive.knowledgearchive.dto;

import java.util.List;

// 복습 전체 목록 응답 DTO (복습 화면용)
// 예: {"dueCount": 2, "maxStep": 5, "items": [{"documentId": 3, "due": true, ...}, {"documentId": 7, "due": false, ...}]}
public record ReviewListResponse(
        // 오늘 복습할 차례인 자료 수
        long dueCount,
        // 마지막 단계 번호 (화면의 단계 점 개수)
        int maxStep,
        // 등록한 복습 전체, 다음 복습일이 가까운 순 (오늘 할 것이 자연스럽게 앞에 옴)
        List<ReviewItemResponse> items) {
}
