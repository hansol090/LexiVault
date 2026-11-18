// 문서(자료) 관련 API 모음
// 주소·토큰·에러 처리는 모두 client.js의 request()가 맡고, 이 파일은 "어떤 요청을 보낼지"만 정의한다
import { request } from './client'

// 문서 등록 (성공 시 201 + 저장된 문서)
export function createDocument(document) {
  return request('/documents', { method: 'POST', body: document })
}

// 문서 목록 조회
// [리뷰:낮음] 자료가 많아지면 getDocuments({ page, size, q }) 형태로 서버 페이징·검색으로 확장 고려(지금 검색은 대시보드에서 클라이언트 필터링).
export function getDocuments() {
  return request('/documents')
}

// 문서 상세 조회 (없거나 남의 문서면 서버가 404 + "자료를 찾을 수 없습니다." 반환)
export function getDocument(id) {
  return request(`/documents/${id}`)
}

// 문서 수정
export function updateDocument(id, document) {
  return request(`/documents/${id}`, { method: 'PUT', body: document })
}

// 문서 삭제 (성공 시 204, 본문 없음)
export function deleteDocument(id) {
  return request(`/documents/${id}`, { method: 'DELETE' })
}
