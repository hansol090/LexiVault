// 문서(자료) 관련 API 모음
// 주소·토큰·에러 처리는 모두 client.js의 request()가 맡고, 이 파일은 "어떤 요청을 보낼지"만 정의한다
import { request } from './client'

// 문서 등록 (성공 시 201 + 저장된 문서)
export function createDocument(document) {
  return request('/documents', { method: 'POST', body: document })
}

// 문서 목록을 한 페이지씩 조회
// tag: 그 태그가 붙은 문서만, q: 검색어가 포함된 문서만, type: 'TEXT' 또는 'LINK'
// sort: 'latest'(기본) | 'oldest' | 'title' | 'updated', page: 0부터 시작, size: 한 페이지 개수
// 예) getDocuments({ tag: 'Spring', page: 1 }) → GET /api/documents?tag=Spring&page=1&size=20
// 응답: { content: [...], page, size, totalElements, totalPages, hasNext }
export function getDocuments({ tag, q, type, sort, page = 0, size = 20 } = {}) {
  // 주소 뒤에 붙일 ?key=value 를 만드는 브라우저 기본 도구 (한글·특수문자를 자동으로 인코딩)
  const params = new URLSearchParams()

  // 태그 조건이 있을 때만 추가
  if (tag) {
    params.set('tag', tag)
  }

  // 검색어가 있을 때만 추가
  if (q) {
    params.set('q', q)
  }

  // 자료 유형이 있을 때만 추가 (전체면 생략)
  if (type) {
    params.set('type', type)
  }

  // 정렬이 기본(최신순)이 아닐 때만 추가
  if (sort && sort !== 'latest') {
    params.set('sort', sort)
  }

  // 페이지 번호와 크기는 항상 보냄
  params.set('page', String(page))
  params.set('size', String(size))

  // 조건이 있으면 "?tag=..."를 붙이고, 없으면 그냥 /documents
  const query = params.toString()
  return request(query ? `/documents?${query}` : '/documents')
}

// 문서 상세 조회 (없거나 남의 문서면 서버가 404 + "자료를 찾을 수 없습니다." 반환)
export function getDocument(id) {
  return request(`/documents/${id}`)
}

// 문서 수정
export function updateDocument(id, document) {
  return request(`/documents/${id}`, { method: 'PUT', body: document })
}

// 즐겨찾기(상단 고정) 켜기·끄기 → 바뀐 문서 반환 (최종 수정 시각은 바뀌지 않음)
export function setPinned(id, pinned) {
  return request(`/documents/${id}/pin`, { method: 'PATCH', body: { pinned } })
}

// 문서 삭제 (성공 시 204, 본문 없음)
export function deleteDocument(id) {
  return request(`/documents/${id}`, { method: 'DELETE' })
}

// 링크 보관본 조회 ({ status: 'NONE'|'PENDING'|'SUCCESS'|'FAILED', siteName, title, description, imageUrl, bodyText, ... })
export function getArchive(id) {
  return request(`/documents/${id}/archive`)
}

// 링크 다시 가져오기 (서버가 지금 바로 페이지를 가져와 보관본 갱신)
export function refetchArchive(id) {
  return request(`/documents/${id}/archive`, { method: 'POST' })
}

// 이미 저장한 링크인지 확인 ({ exists, documentId, title }), excludeId: 수정 중인 자기 자신 제외
export function checkDuplicate(url, excludeId) {
  const params = new URLSearchParams({ url })
  if (excludeId) params.set('excludeId', excludeId)
  return request(`/documents/duplicate?${params}`)
}

// 웹 클리퍼가 브라우저에서 읽은 미리보기 저장 ({ title, description, imageUrl, siteName })
// 서버가 사이트에서 직접 가져오지 못할 때(403 등) 대신 쓰임, 서버가 이미 가져왔으면 바뀌지 않음
export function saveClientPreview(id, preview) {
  return request(`/documents/${id}/archive/preview`, { method: 'PUT', body: preview })
}
