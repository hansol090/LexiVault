
const API_BASE_URL = 'http://localhost:8080/api/documents'

function getAuthHeaders() {
  const token = localStorage.getItem('accessToken')

  if (!token) {
    throw new Error('로그인이 필요합니다.')
  }

  return {
    Authorization: `Bearer ${token}`,
  }
}

// 문서 등록
export async function createDocument(document) {
  const response = await fetch(API_BASE_URL, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...getAuthHeaders(),
    },
    body: JSON.stringify(document),
  })

  if (!response.ok) {
    throw new Error(`문서 등록 실패: HTTP ${response.status}`)
  }

  return await response.json()
}

// 문서 목록 조회
export async function getDocuments() {
  const response = await fetch(API_BASE_URL, {
    method: 'GET',
    headers: getAuthHeaders(),
  })

  if (!response.ok) {
    throw new Error(`문서 조회 실패: HTTP ${response.status}`)
  }

  return await response.json()
}

// 문서 상세 조회
export async function getDocument(id) {
  const response = await fetch(`${API_BASE_URL}/${id}`, {
    method: 'GET',
    headers: getAuthHeaders(),
  })

  if (!response.ok) {
    if (response.status === 404) {
      throw new Error('자료를 찾을 수 없습니다.')
    }
    throw new Error(`문서 상세 조회 실패: HTTP ${response.status}`)
  }

  return await response.json()
}

// 문서 수정
export async function updateDocument(id, document) {
  const response = await fetch(`${API_BASE_URL}/${id}`, {
    method: 'PUT',
    headers: {
      'Content-Type': 'application/json',
      ...getAuthHeaders(),
    },
    body: JSON.stringify(document),
  })

  if (!response.ok) {
    if (response.status === 404) {
      throw new Error('자료를 찾을 수 없습니다.')
    }
    throw new Error(`문서 수정 실패: HTTP ${response.status}`)
  }

  return await response.json()
}

// 문서 삭제
export async function deleteDocument(id) {
  const response = await fetch(`${API_BASE_URL}/${id}`, {
    method: 'DELETE',
    headers: getAuthHeaders(),
  })

  if (!response.ok) {
    if (response.status === 404) {
      throw new Error('자료를 찾을 수 없습니다.')
    }
    throw new Error(`문서 삭제 실패: HTTP ${response.status}`)
  }
}

