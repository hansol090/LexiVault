// AI 요약·태그 추천 API
import { request } from './client'

// 저장된 요약 조회 (AI를 부르지 않음) → { enabled, summary, suggestedTags, stale, generatedAt, model }
export function getAiSummary(documentId) {
  return request(`/documents/${documentId}/ai-summary`)
}

// 요약 새로 만들기 (Gemini 호출, 수 초 걸림)
export function generateAiSummary(documentId) {
  return request(`/documents/${documentId}/ai-summary`, { method: 'POST' })
}
