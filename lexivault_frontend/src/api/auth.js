// 회원가입·로그인·로그아웃 등 인증 관련 API와 로그인 상태 관리
import { request, clearAuth, saveAuth, USER_KEY, SESSION_ONLY_KEY, SESSION_ALIVE_COOKIE } from './client'

// 회원가입
export async function signup({ name, email, password }) {
  // 회원가입은 토큰이 없어도 되는 요청이라 auth: false
  return request('/auth/signup', {
    method: 'POST',
    body: { name, email, password },
    auth: false,
  })
}

// 로그인 (rememberMe: "로그인 상태 유지" 체크 여부)
export async function login({ email, password, rememberMe = true }) {
  // 로그인도 토큰 없이 보내는 요청 (401이면 "비밀번호 틀림"이므로 자동 로그아웃 처리를 하지 않음)
  const data = await request('/auth/login', {
    method: 'POST',
    body: { email, password, rememberMe },
    auth: false,
  })

  // 백엔드 LoginResponse의 token 필드가 없으면 비정상 응답으로 처리
  if (!data?.token) {
    throw new Error('로그인 응답에 토큰이 없습니다.')
  }

  // 액세스 토큰(30분)과 사용자 정보 저장 / 리프레시 토큰(14일)은 서버가 HttpOnly 쿠키로 따로 줌
  // 액세스 토큰은 수명이 짧아 탈취돼도 피해가 30분으로 제한되고, 리프레시 토큰은 JavaScript가 읽을 수 없음
  saveAuth(data)

  // 유지 안 함: 브라우저를 닫으면 리프레시 쿠키가 사라지므로, localStorage에 남은 액세스 토큰도 다음에 열 때 지우기 위한 표시
  if (rememberMe) {
    localStorage.removeItem(SESSION_ONLY_KEY)
  } else {
    localStorage.setItem(SESSION_ONLY_KEY, '1')
    // 유효 기간을 안 주면 브라우저를 닫을 때 사라지는 세션 쿠키 (값은 표시일 뿐 비밀이 아님)
    document.cookie = `${SESSION_ALIVE_COOKIE}=1; path=/; SameSite=Lax`
  }

  return data
}

// "로그인 상태 유지"를 안 하고 로그인했는데 브라우저를 닫았다 연 경우 → 남아 있는 로그인 정보 삭제
// (세션 쿠키는 브라우저를 닫으면 사라지므로, 표시가 없으면 새로 연 브라우저)
export function dropClosedSessionLogin() {
  const alive = document.cookie.split('; ').some((c) => c.startsWith(`${SESSION_ALIVE_COOKIE}=`))
  if (localStorage.getItem(SESSION_ONLY_KEY) && !alive) {
    clearAuth()
  }
}

// 비밀번호 재설정 메일 요청 (가입 여부와 관계없이 항상 성공으로 응답됨)
export function requestPasswordReset(email) {
  return request('/auth/password-reset/request', { method: 'POST', body: { email }, auth: false })
}

// 메일 링크의 토큰으로 새 비밀번호 설정
export function confirmPasswordReset({ token, newPassword }) {
  return request('/auth/password-reset/confirm', { method: 'POST', body: { token, newPassword }, auth: false })
}

// 로그아웃: 화면의 로그인 정보를 바로 지우고, 서버에도 리프레시 토큰 폐기를 요청
export function logout() {
  // 먼저 지워야 이어서 로그인 화면으로 이동할 때 "아직 로그인 상태"로 보이지 않음
  clearAuth()
  // 서버에서 리프레시 토큰 삭제 + 쿠키 삭제 (실패해도 화면 로그아웃은 이미 끝났으므로 무시)
  return request('/auth/logout', { method: 'POST', auth: false }).catch(() => {})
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
