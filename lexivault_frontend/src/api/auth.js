
const API_BASE_URL = 'http://localhost:8080/api/auth'

// 회원가입
export async function signup({ name, email, password }) {
  const response = await fetch(`${API_BASE_URL}/signup`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ name, email, password }),
  })

  const message = await response.text()

  if (!response.ok) {
    throw new Error(message || `회원가입 실패: HTTP ${response.status}`)
  }

  return message
}

// 로그인
export async function login({ email, password }) {
  const response = await fetch(`${API_BASE_URL}/login`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ email, password }),
  })

  if (!response.ok) {
    const message = await response.text()
    throw new Error(message || `로그인 실패: HTTP ${response.status}`)
  }

  const data = await response.json()

  // 백엔드 LoginResponse의 token 필드 사용
  if (!data.token) {
    throw new Error('로그인 응답에 토큰이 없습니다.')
  }

  localStorage.setItem('accessToken', data.token)
  localStorage.setItem(
    'user',
    JSON.stringify({
      userId: data.userId,
      name: data.name,
      email: data.email,
    }),
  )

  return data
}

// 로그아웃
export function logout() {
  localStorage.removeItem('accessToken')
  localStorage.removeItem('user')
}

// 저장된 사용자 정보
export function getCurrentUser() {
  const user = localStorage.getItem('user')
  return user ? JSON.parse(user) : null
}
