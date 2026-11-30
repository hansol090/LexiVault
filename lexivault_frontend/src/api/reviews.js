// 복습(간격 반복) 관련 API 모음
import { request } from './client'

// 자료의 복습 상태 (예: { active: true, step: 1, maxStep: 5, nextReviewOn: '2026-12-04', due: false })
export function getReview(documentId) {
  return request(`/documents/${documentId}/review`)
}

// 복습 시작 (첫 복습은 내일, 이미 복습 중이면 그대로)
export function startReview(documentId) {
  return request(`/documents/${documentId}/review`, { method: 'PUT' })
}

// 복습 중단 (성공 시 204 → null)
export function stopReview(documentId) {
  return request(`/documents/${documentId}/review`, { method: 'DELETE' })
}

// 복습 결과 기록 (remembered: true = 기억났어요, false = 헷갈려요)
export function submitReviewResult(documentId, remembered) {
  return request(`/documents/${documentId}/review/result`, { method: 'POST', body: { remembered } })
}

// 복습 전체 목록 ({ dueCount, maxStep, items: [{ documentId, title, step, nextReviewOn, overdueDays, due }] })
export function getAllReviews() {
  return request('/reviews')
}

// 오늘 복습할 자료 ({ count, items: [{ documentId, title, sourceUrl, step, nextReviewOn, overdueDays }] })
export function getTodayReviews() {
  return request('/reviews/today')
}
