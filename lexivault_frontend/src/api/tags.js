// 태그 관련 API 모음
import { request } from './client'

// 내 태그 목록 조회 (예: [{ id: 1, name: 'Spring', documentCount: 3 }, ...], 많이 쓴 순)
export function getTags() {
  return request('/tags')
}
