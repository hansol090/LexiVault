
// [리뷰:중간] auth.js와 BASE_URL·헤더·에러 처리가 중복됨. 공통 client로 묶는 걸 권장 (auth.js 코멘트 참고).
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

  // [리뷰:중간] 401(토큰 만료/위조)도 일반 에러로만 처리됨. 401이면 logout() 후
  // router.push({ name: 'login', query: { redirect: 현재경로 } }) 로 보내는 처리를 공통 client에 넣으면 모든 API에 한 번에 적용됨.
  if (!response.ok) {
    throw new Error(`문서 등록 실패: HTTP ${response.status}`)
  }

  return await response.json()
}

// 문서 목록 조회
// [리뷰:낮음] 자료가 많아지면 getDocuments({ page, size, q }) 형태로 서버 페이징·검색으로 확장 고려(지금 검색은 대시보드에서 클라이언트 필터링).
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

