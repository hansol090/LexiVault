// 회원가입·로그인·로그아웃 등 인증 관련 API와 로그인 상태 관리
import { request, clearAuth, TOKEN_KEY, USER_KEY } from './client'

// 회원가입
export async function signup({ name, email, password }) {
  // 회원가입은 토큰이 없어도 되는 요청이라 auth: false
  return request('/auth/signup', {
    method: 'POST',
    body: { name, email, password },
    auth: false,
  })
}

// 로그인
export async function login({ email, password }) {
  // 로그인도 토큰 없이 보내는 요청 (401이면 "비밀번호 틀림"이므로 자동 로그아웃 처리를 하지 않음)
  const data = await request('/auth/login', {
    method: 'POST',
    body: { email, password },
    auth: false,
  })

  // 백엔드 LoginResponse의 token 필드가 없으면 비정상 응답으로 처리
  if (!data?.token) {
    throw new Error('로그인 응답에 토큰이 없습니다.')
  }

  // [리뷰:참고] localStorage 저장은 XSS가 생기면 토큰이 탈취될 수 있다는 단점이 있음. v-html을 쓰지 않는 지금 구조에선 위험이 낮고
  // 흔한 선택이지만, README에 '왜 이 방식을 택했고 대안(HttpOnly 쿠키)은 무엇인지' 적어두면 좋은 어필 포인트.
  // 토큰 저장 (이후 API 요청마다 client.js가 꺼내서 헤더에 붙임)
  localStorage.setItem(TOKEN_KEY, data.token)
  // 화면에 보여줄 사용자 정보 저장
  localStorage.setItem(
    USER_KEY,
    JSON.stringify({
      userId: data.userId,
      name: data.name,
      email: data.email,
    }),
  )

  return data
}

// 로그아웃: 저장된 토큰과 사용자 정보 삭제
export function logout() {
  clearAuth()
}

// 저장된 사용자 정보 꺼내기
export function getCurrentUser() {
  // localStorage에서 사용자 정보 글자 읽기
  const user = localStorage.getItem(USER_KEY)

  // 저장된 값이 없으면 null
  if (!user) {
    return null
  }

  try {
    // JSON 글자를 객체로 변환
    return JSON.parse(user)
  } catch {
    // 값이 깨져 있으면 지우고 null 반환 (화면이 멈추지 않도록)
    localStorage.removeItem(USER_KEY)
    return null
  }
}

// 토큰이 만료되었는지 확인 (서명 검증은 서버가 하고, 여기서는 화면 이동을 위한 확인만 함)
export function isTokenExpired(token) {
  try {
    // JWT는 "헤더.내용.서명" 구조라 가운데(내용) 부분만 꺼냄
    const payload = token.split('.')[1]
    // base64url 형식을 일반 base64로 바꾼 뒤 해독해서 JSON 객체로 변환
    const decoded = JSON.parse(atob(payload.replace(/-/g, '+').replace(/_/g, '/')))
    // exp(만료 시각, 초 단위)를 밀리초로 바꿔 현재 시각과 비교
    return decoded.exp * 1000 <= Date.now()
  } catch {
    // 형식이 잘못된 토큰은 만료된 것으로 취급
    return true
  }
}
