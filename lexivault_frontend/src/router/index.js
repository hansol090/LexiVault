import { createRouter, createWebHistory } from 'vue-router'
// [리뷰:낮음] 첫 화면 외 페이지는 지연 로딩(component: () => import('../views/DocumentDetail.vue'))으로 바꾸면 초기 번들이 작아짐.
import DashboardView from '../views/DashboardView.vue'
import DocumentCreate from '../views/DocumentCreate.vue'
import LoginView from '../views/LoginView.vue'
import SignupView from '../views/SignupView.vue'
import DocumentDetail from '../views/DocumentDetail.vue'
// 토큰 키 이름과 로그인 정보 삭제 함수
import { TOKEN_KEY, clearAuth } from '../api/client'
// 토큰 만료 확인 함수
import { isTokenExpired } from '../api/auth'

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
    path: '/documents/:id',
    name: 'document-detail',
    component: DocumentDetail,
    meta: { requiresAuth: true },
  },
  // 위에 없는 주소로 들어오면 대시보드로 보냄 (빈 화면 방지)
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// 화면을 이동할 때마다 실행되는 검사 (UX용 확인이며, 실제 인증 검증은 서버가 함)
router.beforeEach((to) => {
  // 저장된 토큰 꺼내기
  const token = localStorage.getItem(TOKEN_KEY)
  // 토큰이 있지만 만료되었는지 확인
  const expired = token ? isTokenExpired(token) : false

  // 만료된 토큰은 미리 지워서 "로그인된 것처럼 보이는" 상태를 없앰
  if (expired) {
    clearAuth()
  }

  // 로그인이 필요한 화면인데 토큰이 없거나 만료된 경우 → 로그인 화면으로
  if (to.meta.requiresAuth && (!token || expired)) {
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
  if ((to.name === 'login' || to.name === 'signup') && token && !expired) {
    return { name: 'dashboard' }
  }
})

export default router
