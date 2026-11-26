// 태그 관련 API 모음
import { request } from './client'

// 내 태그 목록 조회 (예: [{ id: 1, name: 'Spring', documentCount: 3 }, ...], 많이 쓴 순)
export function getTags() {
  return request('/tags')
}

// 태그 이름 변경 (같은 이름의 다른 태그가 있으면 그 태그로 합쳐짐 → { id, name, merged: true })
export function renameTag(id, name) {
  return request(`/tags/${id}`, { method: 'PATCH', body: { name } })
}

// 태그 삭제 (자료는 그대로, 태그만 모든 자료에서 떨어짐 / 성공 시 204 → null)
export function deleteTag(id) {
  return request(`/tags/${id}`, { method: 'DELETE' })
}
