import { createRouter, createWebHistory } from 'vue-router'
// [리뷰:낮음] 첫 화면 외 페이지는 지연 로딩(component: () => import('../views/DocumentDetail.vue'))으로 바꾸면 초기 번들이 작아짐.
import DashboardView from '../views/DashboardView.vue'
import DocumentCreate from '../views/DocumentCreate.vue'
import LoginView from '../views/LoginView.vue'
import SignupView from '../views/SignupView.vue'
import DocumentDetail from '../views/DocumentDetail.vue'
// 오늘 복습 화면 (처음 화면이 아니라 들어갈 때 불러오는 지연 로딩)
const ReviewView = () => import('../views/ReviewView.vue')
// 404 화면 (지연 로딩)
const NotFoundView = () => import('../views/NotFoundView.vue')
// 웹 클리퍼 저장 창(북마클릿이 여는 팝업)과 설치 안내 화면 (지연 로딩)
const ClipView = () => import('../views/ClipView.vue')
const ClipperGuideView = () => import('../views/ClipperGuideView.vue')
// 비밀번호 찾기(메일 요청)·재설정(메일 링크) 화면 (지연 로딩)
const ForgotPasswordView = () => import('../views/ForgotPasswordView.vue')
const ResetPasswordView = () => import('../views/ResetPasswordView.vue')
// 토큰 키 이름, 로그인 정보 삭제 함수, 토큰 재발급 함수
import { TOKEN_KEY, clearAuth, refreshAccessToken } from '../api/client'
// 토큰 만료 확인 함수
import { isTokenExpired, dropClosedSessionLogin } from '../api/auth'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: LoginView,
  },
  {
    path: '/signup',
    name: 'signup',
    component: SignupView,
  },
  {
    path: '/forgot-password',
    name: 'forgot-password',
    component: ForgotPasswordView,
  },
  {
    // 메일 링크로 들어오는 화면 (?token=...)
    path: '/reset-password',
    name: 'reset-password',
    component: ResetPasswordView,
  },
  {
    path: '/',
    name: 'dashboard',
    component: DashboardView,
    meta: { requiresAuth: true },
  },
  {
    path: '/documents/new',
    name: 'document-create',
    component: DocumentCreate,
    meta: { requiresAuth: true },
  },
  {
    path: '/reviews',
    name: 'reviews',
    component: ReviewView,
    meta: { requiresAuth: true },
  },
  {
    path: '/clip',
    name: 'clip',
    component: ClipView,
    meta: { requiresAuth: true },
  },
  {
    path: '/clipper',
    name: 'clipper',
    component: ClipperGuideView,
    meta: { requiresAuth: true },
  },
  {
    path: '/documents/:id',
    name: 'document-detail',
    component: DocumentDetail,
    meta: { requiresAuth: true },
  },
  // 위에 없는 모든 주소 → 404 화면 (로그인 없이도 보임)
  { path: '/:pathMatch(.*)*', name: 'not-found', component: NotFoundView },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// 화면을 이동할 때마다 실행되는 검사 (UX용 확인이며, 실제 인증 검증은 서버가 함)
router.beforeEach(async (to) => {
  // "로그인 상태 유지"를 안 했는데 브라우저를 닫았다 열었으면 로그아웃 상태로
  dropClosedSessionLogin()
  // 저장된 액세스 토큰 꺼내기
  let token = localStorage.getItem(TOKEN_KEY)
  // 로그인 기간(리프레시 토큰)까지 끝났는지 표시
  let expired = false

  // 액세스 토큰(30분)이 만료됐으면 리프레시 토큰 쿠키로 조용히 재발급 시도
  if (token && isTokenExpired(token)) {
    if (await refreshAccessToken()) {
      // 재발급 성공 → 새 토큰으로 계속 진행 (사용자는 로그인이 유지된 것으로 느낌)
      token = localStorage.getItem(TOKEN_KEY)
    } else {
      // 재발급 실패 → 로그인 정보를 지우고 "만료" 안내와 함께 로그인 화면으로
      clearAuth()
      token = null
      expired = true
    }
  }

  // 로그인이 필요한 화면인데 토큰이 없는 경우 → 로그인 화면으로
  if (to.meta.requiresAuth && !token) {
    return {
      name: 'login',
      query: {
        // 로그인 후 돌아올 주소
        redirect: to.fullPath,
        // 만료 때문이면 로그인 화면에서 "로그인이 만료되었습니다" 안내를 띄우기 위한 표시
        ...(expired ? { expired: '1' } : {}),
      },
    }
  }

  // 이미 로그인된 상태(유효한 토큰)에서 로그인·회원가입 화면으로 가면 대시보드로
  if ((to.name === 'login' || to.name === 'signup') && token) {
    return { name: 'dashboard' }
  }
})

export default router
