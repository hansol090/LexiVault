// 모든 API 요청이 거쳐 가는 공통 HTTP 클라이언트
// 서버 주소, 토큰 헤더, 에러 메시지 해석, 401(로그인 필요·만료) 처리를 이 파일 한 곳에서 관리한다

// 백엔드 API 기본 주소: 같은 주소의 /api
// 개발: Vite 프록시가 8080으로 전달 / 운영: Nginx가 백엔드 컨테이너로 전달 (VITE_API_BASE_URL로 바꿀 수 있음)
const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api'

// localStorage에 토큰을 저장할 때 쓰는 키 이름
export const TOKEN_KEY = 'accessToken'

// localStorage에 사용자 정보를 저장할 때 쓰는 키 이름
export const USER_KEY = 'user'

// 서버 에러를 담는 전용 에러 객체 (화면에서 상태 코드·에러 코드로 상황을 구분할 수 있게 함)
export class ApiError extends Error {
  constructor(message, status, code) {
    // 화면에 보여줄 메시지
    super(message)
    // 에러 종류 이름
    this.name = 'ApiError'
    // HTTP 상태 코드 (예: 404)
    this.status = status
    // 서버가 보낸 에러 코드 (예: DOCUMENT_NOT_FOUND)
    this.code = code
  }
}

// 저장된 로그인 정보(토큰 + 사용자 정보)를 모두 지우는 함수
// "로그인 상태 유지"를 안 했을 때의 표시
// - localStorage의 SESSION_ONLY_KEY: 유지 안 함으로 로그인했다는 기록 (브라우저를 닫아도 남음)
// - 세션 쿠키 SESSION_ALIVE_COOKIE: 브라우저를 닫으면 사라지고, 새 탭·클리퍼 창과도 공유됨
//   (sessionStorage는 탭마다 따로라서 새 탭에서 로그아웃돼 버리므로 쿠키를 씀)
export const SESSION_ONLY_KEY = 'sessionOnlyLogin'
export const SESSION_ALIVE_COOKIE = 'lvSessionAlive'

export function clearAuth() {
  // 토큰 삭제
  localStorage.removeItem(TOKEN_KEY)
  // 사용자 정보 삭제
  localStorage.removeItem(USER_KEY)
  // 로그인 유지 표시 삭제
  localStorage.removeItem(SESSION_ONLY_KEY)
  document.cookie = `${SESSION_ALIVE_COOKIE}=; path=/; max-age=0; SameSite=Lax`
}

// 로그인·재발급 응답(LoginResponse)을 저장하는 함수: 액세스 토큰과 화면에 보여줄 사용자 정보
// (리프레시 토큰은 HttpOnly 쿠키라 JavaScript가 다루지 않고 브라우저가 알아서 보관·전송함)
export function saveAuth(data) {
  // 액세스 토큰 저장 (API 요청마다 Authorization 헤더에 붙임)
  localStorage.setItem(TOKEN_KEY, data.token)
  // 사용자 정보 저장
  localStorage.setItem(
    USER_KEY,
    JSON.stringify({ userId: data.userId, name: data.name, email: data.email }),
  )
}

// 진행 중인 재발급 요청 (동시에 여러 API가 401을 받아도 재발급은 한 번만 보내기 위해 공유)
let refreshPromise = null

// 리프레시 토큰 쿠키로 새 액세스 토큰을 받아 저장하는 함수 → 성공하면 true, 실패하면 false
export function refreshAccessToken() {
  // 이미 재발급 중이면 그 결과를 같이 기다림 (같은 리프레시 토큰을 두 번 쓰면 회전 때문에 두 번째가 실패하므로)
  if (!refreshPromise) {
    refreshPromise = (async () => {
      try {
        // 쿠키는 같은 주소라 브라우저가 자동으로 붙여 보냄 (본문·헤더에 토큰을 넣지 않음)
        const response = await fetch(`${API_BASE_URL}/auth/refresh`, { method: 'POST' })
        // 401 등 실패 → 다시 로그인해야 함
        if (!response.ok) {
          return false
        }
        // 새 액세스 토큰과 사용자 정보 저장
        saveAuth(await response.json())
        return true
      } catch {
        // 네트워크 오류도 실패로 처리
        return false
      } finally {
        // 끝나면 다음 재발급을 위해 비워 둠
        refreshPromise = null
      }
    })()
  }
  return refreshPromise
}

// 서버 에러 응답(JSON)에서 화면용 메시지와 에러 코드를 꺼내는 함수
async function parseError(response, fallbackMessage) {
  // 응답 본문을 글자 그대로 읽기
  const text = await response.text()

  try {
    // 본문을 JSON으로 해석 (서버 형식: { status, code, message, errors })
    const data = JSON.parse(text)
    // 필드별 검증 메시지가 있으면 첫 번째 것을, 없으면 대표 메시지를 사용
    const message = Object.values(data.errors ?? {})[0] ?? data.message ?? fallbackMessage
    // 메시지와 에러 코드를 함께 반환
    return { message, code: data.code }
  } catch {
    // JSON이 아니면 본문 글자(없으면 기본 메시지)만 반환
    return { message: text || fallbackMessage, code: undefined }
  }
}

// 401을 받았을 때: 저장된 토큰을 지우고 로그인 화면으로 이동
async function handleUnauthorized(code) {
  // 만료되었거나 잘못된 토큰이므로 로그인 정보 삭제
  clearAuth()

  // router를 파일 맨 위에서 import하면 router → 화면 → api → client → router 순환 참조가 생겨서, 필요할 때만 불러옴
  const { default: router } = await import('@/router')
  // 지금 보고 있는 화면 정보
  const current = router.currentRoute.value

  // 이미 로그인 화면이면 다시 이동하지 않음
  if (current.name === 'login') {
    return
  }

  // 로그인 후 원래 화면으로 돌아오도록 redirect를 넘기고, 만료였다면 expired 표시도 함께 넘김
  await router.push({
    name: 'login',
    query: {
      redirect: current.fullPath,
      ...(code === 'TOKEN_EXPIRED' ? { expired: '1' } : {}),
    },
  })
}

// 공통 요청 함수: 모든 API 호출은 이 함수를 사용
// path: '/documents' 처럼 기본 주소 뒤에 붙는 경로
// method: HTTP 방식 (기본 GET), body: 보낼 데이터, auth: 토큰을 붙일지 여부 (기본 true)
// retry: 401일 때 토큰 재발급 후 한 번 다시 시도할지 (재시도한 요청은 false로 호출해 무한 반복 방지)
export async function request(path, { method = 'GET', body, auth = true, retry = true } = {}) {
  // 요청 헤더를 담을 객체
  const headers = {}

  // 파일 업로드(FormData)인지: 이때는 Content-Type을 브라우저가 경계값(boundary)과 함께 직접 정하게 비워 둠
  const isFormData = body instanceof FormData

  // 보낼 데이터가 있으면 JSON 형식이라고 알림 (FormData는 제외)
  if (body !== undefined && !isFormData) {
    headers['Content-Type'] = 'application/json'
  }

  // 인증이 필요한 요청이면 저장된 토큰을 Authorization 헤더에 붙임
  if (auth) {
    const token = localStorage.getItem(TOKEN_KEY)
    if (token) {
      headers.Authorization = `Bearer ${token}`
    }
  }

  // 서버 응답을 담을 변수
  let response

  try {
    // 실제 HTTP 요청 보내기 (데이터는 JSON 글자로 변환)
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers,
      body: isFormData ? body : body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch {
    // 서버가 꺼져 있거나 네트워크가 끊긴 경우 (영어 오류 대신 한글 안내)
    throw new ApiError('서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.', 0, 'NETWORK_ERROR')
  }

  // 실패 응답(4xx, 5xx) 처리
  if (!response.ok) {
    // 서버가 보낸 메시지와 에러 코드 꺼내기
    const { message, code } = await parseError(response, `요청에 실패했습니다. (HTTP ${response.status})`)

    // 토큰이 필요한 요청에서 401이면 (액세스 토큰 만료 등)
    // (로그인 요청 자체의 401은 "비밀번호 틀림"이라 auth: false로 호출해 여기서 제외됨)
    if (response.status === 401 && auth) {
      // 리프레시 토큰으로 새 액세스 토큰을 받는 데 성공하면, 사용자 모르게 원래 요청을 한 번 다시 보냄
      if (retry && (await refreshAccessToken())) {
        return request(path, { method, body, auth, retry: false })
      }
      // 재발급도 실패 → 로그인 기간이 끝난 것이므로 "만료" 안내와 함께 로그인 화면으로
      await handleUnauthorized('TOKEN_EXPIRED')
    }

    // 화면에서 처리할 수 있도록 에러 던지기
    throw new ApiError(message, response.status, code)
  }

  // 204 No Content(삭제 성공 등)는 본문이 없으므로 null 반환
  if (response.status === 204) {
    return null
  }

  // 응답 형식 확인 (JSON인지 일반 글자인지)
  const contentType = response.headers.get('Content-Type') ?? ''

  // JSON이면 객체로, 아니면 글자 그대로 반환
  return contentType.includes('application/json') ? response.json() : response.text()
}
