
import { createRouter, createWebHistory } from 'vue-router'
// [리뷰:낮음] 첫 화면 외 페이지는 지연 로딩(component: () => import('../views/DocumentDetail.vue'))으로 바꾸면 초기 번들이 작아짐.
import DashboardView from '../views/DashboardView.vue'
import DocumentCreate from '../views/DocumentCreate.vue'
import LoginView from '../views/LoginView.vue'
import SignupView from '../views/SignupView.vue'
import DocumentDetail from '../views/DocumentDetail.vue'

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
  // [리뷰:낮음] 없는 경로 처리용 catch-all 라우트 추가 권장:
  //   { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  // [리뷰:중간] 토큰 '존재'만 보고 '만료'는 확인하지 않음. 만료 토큰이 남아 있으면 대시보드에 들어간 뒤 API 401로 에러 화면이 보임.
  // JWT payload의 exp를 디코딩해(base64url이라 '-'→'+', '_'→'/' 치환 후 atob) 만료면 logout() 후 로그인으로 보내는 처리 권장.
  // (서명 검증은 서버 몫이고 여기선 UX용 체크)
  const token = localStorage.getItem('accessToken')

  if (to.meta.requiresAuth && !token) {
    return {
      name: 'login',
      query: { redirect: to.fullPath },
    }
  }

  if ((to.name === 'login' || to.name === 'signup') && token) {
    return { name: 'dashboard' }
  }
})

export default router
