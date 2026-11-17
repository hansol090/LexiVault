
// [리뷰:중간] 백엔드 주소가 auth.js / documents.js 두 곳에 하드코딩. src/api/client.js 하나를 만들어
//  ① BASE_URL (import.meta.env.VITE_API_BASE_URL, proxy 사용 시 '/api')
//  ② Authorization 헤더 부착
//  ③ 401이면 logout() + 로그인 화면 이동 (= '만료 JWT 처리' 작업)
//  ④ 에러 응답 메시지 파싱
// 을 한 곳에서 처리하는 걸 권장.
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

  // [리뷰:낮음] 지금은 서버가 에러 바디를 거의 주지 않아(SecurityConfig의 /error 코멘트 참고) 'HTTP 401' 같은 문구가
  // 그대로 노출될 수 있음. 백엔드가 JSON 에러를 내려주게 바뀌면 여기서 data.message 를 읽도록 맞출 것.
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

  // [리뷰:참고] localStorage 저장은 XSS가 생기면 토큰이 탈취될 수 있다는 단점이 있음. v-html을 쓰지 않는 지금 구조에선 위험이 낮고
  // 흔한 선택이지만, README에 '왜 이 방식을 택했고 대안(HttpOnly 쿠키)은 무엇인지' 적어두면 좋은 어필 포인트.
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
  // [리뷰:낮음] 저장값이 깨져 있으면 JSON.parse가 예외를 던져 화면이 멈춤. try/catch로 감싸고 실패 시 removeItem 후 null 반환 권장.
  // (이 함수는 현재 어디서도 쓰이지 않음 → 대시보드 프로필 영역에 사용자 이름 표시용으로 활용 가능)
  const user = localStorage.getItem('user')
  return user ? JSON.parse(user) : null
}
