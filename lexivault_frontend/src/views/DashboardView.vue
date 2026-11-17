<script setup>
// [리뷰] 목록 조회 / 로딩 / 에러 / 빈 상태 분기가 잘 나뉘어 있음. 주요 이슈:
//  ① <style>에 scoped가 없어 전역 스타일이 다른 화면으로 새어 나감
//  ② 로그아웃 버튼·날짜 스타일이 모바일 미디어쿼리 안에만 있어 데스크톱에서 스타일이 안 먹음
//  ③ 사이드바 메뉴(내 자료/즐겨찾기/태그)가 실제로는 화면을 바꾸지 않음
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getDocuments } from '../api/documents'
import { logout } from '../api/auth'

const router = useRouter()

function openCreatePage() {
  router.push('/documents/new')
}

const searchQuery = ref('')
const selectedType = ref('ALL')
// [리뷰:중간] activeMenu는 제목/브레드크럼만 바꾸고 목록은 그대로임(즐겨찾기·태그 관리를 눌러도 같은 화면).
// 기능 준비 전이라면 메뉴를 비활성화('준비 중' 표시)하거나, /favorites /tags 라우트로 분리해 URL과 화면을 일치시키는 걸 권장.
const activeMenu = ref('dashboard')
const documents = ref([])
const isLoading = ref(false)
const errorMessage = ref('')

const documentTypes = [
  { label: '전체 자료', value: 'ALL' },
  { label: '텍스트 자료', value: 'TEXT' },
  { label: '링크 자료', value: 'LINK' },
]

const menuItems = [
  { id: 'dashboard', label: '대시보드', icon: '▦' },
  { id: 'documents', label: '내 자료', icon: '▤' },
  { id: 'favorites', label: '즐겨찾기', icon: '☆' },
  { id: 'tags', label: '태그 관리', icon: '#' },
]

// 실제 조회한 문서 데이터를 기준으로 통계 계산
const stats = computed(() => [
  {
    label: '전체 자료',
    value: documents.value.length,
    icon: '▤',
    color: 'purple',
  },
  // [리뷰:낮음] 즐겨찾기 수가 0으로 고정. 백엔드 기능이 생기기 전까지는 카드를 숨기거나 '준비 중'으로 표시하는 게 자연스러움.
  {
    label: '즐겨찾기',
    value: 0,
    icon: '☆',
    color: 'yellow',
  },
  {
    label: '저장한 링크',
    value: documents.value.filter((doc) => doc.sourceUrl).length,
    icon: '↗',
    color: 'blue',
  },
])

// 백엔드에서 로그인한 사용자의 문서 목록 조회
async function loadDocuments() {
  isLoading.value = true
  errorMessage.value = ''

  try {
    const data = await getDocuments()

    if (!Array.isArray(data)) {
      throw new Error('문서 목록 응답 형식이 올바르지 않습니다.')
    }

    documents.value = data
    // [리뷰:중간] 토큰 만료(401)로 실패해도 '다시 시도하기'만 보여줘서 사용자가 빠져나올 방법이 없음.
    // 401이면 logout() 후 로그인 화면으로 보내야 함(공통 API client에서 처리 권장).
  } catch (error) {
    errorMessage.value =
      error.message || '문서 목록을 불러오지 못했습니다.'
  } finally {
    isLoading.value = false
  }
}

// [리뷰:낮음] 주석은 '제목 검색'이지만 실제로는 제목+본문+URL을 검색함. 주석과 input placeholder('자료 제목을 검색해 보세요')를 함께 맞출 것.
// 제목 검색
const filteredDocuments = computed(() => {
  const query = searchQuery.value.trim().toLowerCase()

  return documents.value.filter((doc) => {
    const title = (doc.title || '').toLowerCase()
    const content = (doc.content || '').toLowerCase()
    const sourceUrl = (doc.sourceUrl || '').toLowerCase()

    const matchesSearch =
      !query ||
      title.includes(query) ||
      content.includes(query) ||
      sourceUrl.includes(query)

    // [리뷰:낮음] 자료 유형 판별(sourceUrl 유무)이 여기, 아래 템플릿, DocumentDetail 세 곳에 반복됨.
    // getDocumentType(doc) 유틸로 빼거나 백엔드 DocumentResponse에 type 필드를 추가하면 한 곳에서 관리 가능.
    const type = doc.sourceUrl ? 'LINK' : 'TEXT'
    const matchesType =
      selectedType.value === 'ALL' ||
      type === selectedType.value

    return matchesSearch && matchesType
  })
})


// 로그아웃
function handleLogout() {
  logout()
  router.replace('/login')
}

// 문서 상세보기
function openDocument(id) {
  router.push(`/documents/${id}`)
}

onMounted(() => {
  loadDocuments()
})
</script>


<template>
  <div class="app-shell">
    <aside class="sidebar">
      <!-- [리뷰:낮음] href="#" + @click.prevent 대신 <RouterLink to="/"> 사용 권장. -->
      <a class="brand" href="#" @click.prevent="activeMenu = 'dashboard'">
        <span class="brand-icon">L</span>
        <span>Lexi<span class="brand-light">Vault</span></span>
      </a>

      <div class="workspace-label">WORKSPACE</div>

      <nav class="navigation">
        <button v-for="item in menuItems" :key="item.id" class="nav-item" :class="{ active: activeMenu === item.id }"
          @click="activeMenu = item.id">
          <span class="nav-icon">{{ item.icon }}</span>
          <span>{{ item.label }}</span>
        </button>
      </nav>

      <div class="sidebar-bottom">
        <div class="storage-card">
          <div class="storage-icon">✦</div>
          <strong>나만의 지식 공간</strong>
          <p>흩어진 정보를 한곳에 모으고 체계적으로 관리하세요.</p>
        </div>
        <!--
          [리뷰:낮음] 'My Workspace'가 하드코딩. auth.js의 getCurrentUser()로 로그인한 사용자 이름/이메일을 보여주면 완성도가 올라감
          (아바타 'L'도 이름 첫 글자로).
        -->
        <div class="profile">
          <div class="avatar">L</div>
          <div>
            <strong>My Workspace</strong>
            <span>개인 지식 아카이브</span>
            <button class="logout-button" @click="handleLogout">
              로그아웃
            </button>
          </div>
        </div>
      </div>
    </aside>

    <main class="main-content">
      <header class="topbar">
        <!--
          [리뷰:낮음] menuItems.find(...)가 템플릿 두 곳(브레드크럼, h1)에서 반복됨.
          const activeMenuLabel = computed(() => menuItems.find((i) => i.id === activeMenu.value)?.label) 로 빼면 깔끔함.
        -->
        <div class="breadcrumb">Workspace <span>/</span> {{menuItems.find(item => item.id === activeMenu)?.label}}
        </div>
        <div class="topbar-right">
          <span class="status-dot"></span>
          <span class="status-text">내 아카이브</span>
          <div class="avatar small">L</div>
        </div>
      </header>

      <section class="content">
        <div class="welcome-row">
          <div>
            <div class="eyebrow">YOUR PERSONAL KNOWLEDGE SPACE</div>
            <h1>{{activeMenu === 'dashboard' ? '나의 지식 라이브러리' : menuItems.find(item => item.id === activeMenu)?.label}}
            </h1>
            <p class="subtitle">필요한 지식을 모으고, 정리하고, 언제든 다시 찾아보세요.</p>
          </div>
          <button class="primary-button" @click="openCreatePage">
            <span>＋</span> 새 자료 추가
          </button>
        </div>

        <div class="search-box">
          <span class="search-icon">⌕</span>
          <input v-model="searchQuery" placeholder="자료 제목을 검색해 보세요..." aria-label="자료 검색" />
          <!-- [리뷰:낮음] 입력 즉시 필터링되므로 '검색' kbd는 동작 없는 장식. 단축키(예: '/' 누르면 포커스)를 연결하거나 제거 권장. -->
          <kbd>검색</kbd>
        </div>

        <div class="type-filters">
          <button v-for="item in documentTypes" :key="item.value" :class="{ active: selectedType === item.value }"
            @click="selectedType = item.value">
            {{ item.label }}
          </button>
        </div>

        <section class="stats-grid">
          <article v-for="stat in stats" :key="stat.label" class="stat-card">
            <div class="stat-top">
              <span class="stat-label">{{ stat.label }}</span>
              <span class="stat-icon" :class="stat.color">{{ stat.icon }}</span>
            </div>
            <div class="stat-value">{{ stat.value }}</div>
            <!-- [리뷰:낮음] 모든 카드에 같은 안내 문구가 고정됨. 값이 0일 때만 보이도록 v-if 처리하거나 카드별 문구로 바꾸는 걸 권장. -->
            <div class="stat-foot">자료를 추가하면 여기에 표시됩니다.</div>
          </article>
        </section>

        <section class="library-section">
          <div class="section-heading">
            <div>
              <h2>{{ searchQuery ? '검색 결과' : '최근 자료' }}</h2>
              <p>저장한 지식을 한눈에 확인하세요.</p>
            </div>
            <!-- [리뷰:낮음] '전체 자료' 버튼도 activeMenu만 바꿔서 화면 변화가 없음(위 activeMenu 코멘트와 같은 문제). -->
            <button class="text-button" @click="activeMenu = 'documents'">
              전체 자료 <span>→</span>
            </button>
          </div>


          <!-- 문서 조회 중 -->
          <div v-if="isLoading" class="empty-state">
            <h3>자료를 불러오는 중이에요.</h3>
            <p>잠시만 기다려 주세요.</p>
          </div>

          <!-- 문서 조회 오류 -->
          <div v-else-if="errorMessage" class="empty-state">
            <h3>자료를 불러오지 못했어요.</h3>
            <p>{{ errorMessage }}</p>
            <button class="secondary-button" @click="loadDocuments">
              다시 시도하기
            </button>
          </div>

          <!-- 문서가 없거나 검색 결과가 없는 경우 -->
          <!--
            [리뷰:낮음] 유형 필터(텍스트/링크)로 결과가 0건일 때도 '아직 저장한 자료가 없어요'와 '첫 번째 자료 추가하기'가 보임.
            documents.length === 0 (진짜 비어 있음)과 filteredDocuments.length === 0 (필터 결과 없음)을 나눠서 문구를 다르게 주는 걸 권장.
          -->
          <div v-else-if="filteredDocuments.length === 0" class="empty-state">
            <div class="empty-illustration">
              <div class="paper paper-back"></div>
              <div class="paper paper-front">
                <span>✦</span>
                <i></i><i></i><i></i>
              </div>
              <div class="empty-sparkle sparkle-one">✧</div>
              <div class="empty-sparkle sparkle-two">✦</div>
            </div>

            <h3>
              {{ searchQuery ? '검색 결과가 없어요' : '아직 저장한 자료가 없어요' }}
            </h3>

            <p>
              {{
                searchQuery
                  ? '다른 키워드로 검색해 보세요.'
                  : '좋은 아이디어와 유용한 정보를 이곳에 모아보세요.'
              }}
            </p>

            <button class="secondary-button" @click="openCreatePage">
              ＋ 첫 번째 자료 추가하기
            </button>
          </div>

          <!-- 실제 DB 문서 목록 -->
          <div v-else class="document-grid">
            <!--
              [리뷰:중간] article에 @click만 있어서 키보드(Tab/Enter)로는 상세에 들어갈 수 없음(접근성).
              <RouterLink :to="`/documents/${doc.id}`" class="document-card"> 로 바꾸면 키보드 이동, 새 탭 열기까지 해결됨.
            -->
            <article v-for="doc in filteredDocuments" :key="doc.id" class="document-card" @click="openDocument(doc.id)">
              <span class="document-type">
                {{ doc.sourceUrl ? '링크 자료' : '텍스트 자료' }}
              </span>

              <h3>{{ doc.title || '제목 없는 자료' }}</h3>

              <p>{{ doc.content || doc.sourceUrl || '저장된 자료입니다.' }}</p>

              <small v-if="doc.createdAt" class="document-date">
                {{ new Date(doc.createdAt).toLocaleDateString('ko-KR') }}
              </small>
            </article>
          </div>

        </section>

        <footer class="page-footer">
          <span>LexiVault</span>
          <span>나의 지식을 위한 작은 공간 ✦</span>
        </footer>
      </section>
    </main>
  </div>
</template>

<style>
/*
 * [리뷰:높음] <style>에 scoped가 없어서 :root, *, body, h1, button, kbd 등 아래 모든 규칙이 앱 전체에 적용됨.
 * 게다가 이 컴포넌트가 '한 번 로드된 뒤'부터 적용되므로, 로그인 화면에서 새로고침했을 때와
 * 대시보드를 거쳐 왔을 때 다른 화면의 h1/버튼 모양이 달라질 수 있음.
 * → 전역 규칙(:root, *, body, button/input, 폰트 @import)은 src/assets/main.css로 옮겨 main.js에서 import하고,
 *   이 블록은 <style scoped>로 변경 권장.
 */
@import url('https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600;700&family=Noto+Sans+KR:wght@400;500;600;700&display=swap');

:root {
  font-family: 'DM Sans', 'Noto Sans KR', sans-serif;
  color: #25243a;
  background: #f8f8fc;
  font-synthesis: none;
  text-rendering: optimizeLegibility;
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
  font-optical-sizing: auto;
  font-size: 14px;
}

* {
  box-sizing: border-box;
}

body {
  margin: 0;
  min-width: 320px;
  min-height: 100vh;
}

button,
input {
  font: inherit;
}

button {
  cursor: pointer;
}

.app-shell {
  min-height: 100vh;
}

.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  width: 248px;
  padding: 28px 18px 18px;
  background: #fff;
  border-right: 1px solid #ececf3;
  display: flex;
  flex-direction: column;
  z-index: 2;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0 0 48px 5px;
  color: #27243d;
  text-decoration: none;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: -1px;
}

.brand-icon {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 12px;
  color: white;
  background: linear-gradient(140deg, #8a72f7, #6550db);
  box-shadow: 0 5px 12px #7862e63a;
}

.brand-light {
  color: #7865df;
}

.workspace-label {
  padding-left: 12px;
  margin-bottom: 12px;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 1.5px;
  color: #a4a2b7;
}

.navigation {
  display: grid;
  gap: 6px;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 13px;
  width: 100%;
  padding: 12px 13px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: #77758c;
  text-align: left;
  font-size: 13px;
  transition: background .2s, color .2s;
}

.nav-item:hover {
  background: #f7f5ff;
  color: #6550db;
}

.nav-item.active {
  color: #6550db;
  background: #f0edff;
  font-weight: 700;
}

.nav-icon {
  width: 20px;
  text-align: center;
  font-size: 18px;
}

.sidebar-bottom {
  margin-top: auto;
}

.storage-card {
  padding: 17px 14px;
  margin-bottom: 20px;
  border: 1px solid #ece8ff;
  border-radius: 12px;
  background: linear-gradient(145deg, #f8f6ff, #fff);
}

.storage-icon {
  margin-bottom: 12px;
  color: #7865df;
  font-size: 20px;
}

.storage-card strong {
  font-size: 12px;
}

.storage-card p {
  margin: 7px 0 0;
  color: #89869e;
  font-size: 11px;
  line-height: 1.8;
}

.profile {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 15px 4px 0;
  border-top: 1px solid #f0eff5;
}

.avatar {
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: #ebe7ff;
  color: #6954d8;
  font-weight: 700;
}

.avatar.small {
  width: 31px;
  height: 31px;
  font-size: 12px;
}

.profile strong,
.profile span {
  display: block;
}

.profile strong {
  font-size: 11px;
}

.profile span {
  margin-top: 4px;
  color: #9693a8;
  font-size: 10px;
}

.main-content {
  margin-left: 248px;
  min-height: 100vh;
}

.topbar {
  height: 76px;
  padding: 0 48px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #ececf3;
}

.breadcrumb {
  color: #8c899f;
  font-size: 12px;
}

.breadcrumb span {
  padding: 0 10px;
  color: #c5c2d3;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 9px;
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #61c79a;
}

.status-text {
  margin-right: 10px;
  color: #77758c;
  font-size: 11px;
}

.content {
  max-width: 1180px;
  padding: 46px 48px 24px;
  margin: 0 auto;
}

.welcome-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
}

.eyebrow {
  margin-bottom: 12px;
  color: #8a78e5;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 1.5px;
}

h1 {
  margin: 0;
  font-size: clamp(24px, 2.3vw, 32px);
  letter-spacing: -1.2px;
}

.subtitle {
  margin: 12px 0 0;
  color: #8d8aa1;
  font-size: 12px;
}

.primary-button {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex: 0 0 auto;
  padding: 12px 17px;
  border: 0;
  border-radius: 9px;
  color: white;
  background: #7160df;
  box-shadow: 0 5px 12px #7862e62b;
  font-size: 12px;
  font-weight: 600;
}

.primary-button:hover {
  background: #5f4ccc;
}

.primary-button span {
  font-size: 17px;
}

.search-box {
  display: flex;
  align-items: center;
  gap: 12px;
  height: 48px;
  margin-top: 32px;
  padding: 0 14px;
  border: 1px solid #e9e7f1;
  border-radius: 10px;
  background: #fff;
}

.search-icon {
  color: #918ca8;
  font-size: 25px;
}

.search-box input {
  flex: 1;
  width: 0;
  border: 0;
  outline: 0;
  color: #35324b;
  background: transparent;
  font-size: 12px;
}

.search-box input::placeholder {
  color: #aaa7b9;
}

kbd {
  padding: 4px 7px;
  border: 1px solid #eceaf2;
  border-radius: 5px;
  color: #9995ab;
  font-family: inherit;
  font-size: 10px;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 17px;
  margin-top: 22px;
}

.stat-card {
  padding: 20px;
  border: 1px solid #ecebf3;
  border-radius: 12px;
  background: #fff;
}

.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.stat-label {
  color: #89869c;
  font-size: 11px;
}

.stat-icon {
  display: grid;
  place-items: center;
  width: 33px;
  height: 33px;
  border-radius: 9px;
  font-size: 18px;
}

.stat-icon.purple {
  color: #7864e0;
  background: #f0edff;
}

.stat-icon.yellow {
  color: #d5a03e;
  background: #fff6df;
}

.stat-icon.blue {
  color: #5599dd;
  background: #eaf5ff;
}

.stat-value {
  margin-top: 17px;
  font-size: 28px;
  font-weight: 700;
  letter-spacing: -1px;
}

.stat-foot {
  margin-top: 9px;
  color: #aaa7b9;
  font-size: 10px;
}

.library-section {
  margin-top: 42px;
}

.section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 15px;
}

.section-heading h2 {
  margin: 0;
  font-size: 17px;
  letter-spacing: -.5px;
}

.section-heading p {
  margin: 7px 0 0;
  color: #9793a8;
  font-size: 11px;
}

.text-button {
  border: 0;
  background: transparent;
  color: #7663db;
  font-size: 11px;
}

.text-button span {
  margin-left: 5px;
  font-size: 15px;
}

.empty-state {
  display: flex;
  align-items: center;
  flex-direction: column;
  margin-top: 20px;
  padding: 44px 20px 40px;
  border: 1px dashed #e1deed;
  border-radius: 12px;
  background: #fff;
  text-align: center;
}

.empty-illustration {
  position: relative;
  width: 100px;
  height: 90px;
  margin-bottom: 13px;
}

.paper {
  position: absolute;
  width: 52px;
  height: 66px;
  border: 1px solid #ded8ff;
  border-radius: 8px;
  background: #f2efff;
}

.paper-back {
  top: 8px;
  left: 17px;
  transform: rotate(-12deg);
}

.paper-front {
  top: 13px;
  left: 34px;
  padding: 9px 8px;
  background: #fff;
  box-shadow: 0 5px 14px #4d398515;
  transform: rotate(7deg);
}

.paper-front span {
  display: block;
  margin-bottom: 7px;
  color: #8a76e9;
  font-size: 14px;
}

.paper-front i {
  display: block;
  height: 3px;
  margin-top: 5px;
  border-radius: 4px;
  background: #e9e5fa;
}

.paper-front i:nth-of-type(2) {
  width: 75%;
}

.paper-front i:nth-of-type(3) {
  width: 55%;
}

.empty-sparkle {
  position: absolute;
  color: #a391fa;
}

.sparkle-one {
  top: 0;
  right: 2px;
  font-size: 19px;
}

.sparkle-two {
  bottom: 5px;
  left: 6px;
  font-size: 13px;
}

.empty-state h3 {
  margin: 0;
  font-size: 14px;
}

.empty-state p {
  margin: 10px 0 20px;
  color: #9a97ab;
  font-size: 11px;
}

.secondary-button {
  padding: 10px 14px;
  border: 1px solid #e3defe;
  border-radius: 8px;
  color: #6d59d7;
  background: #f8f6ff;
  font-size: 11px;
  font-weight: 600;
}

.secondary-button:hover {
  background: #f0ecff;
}

.document-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 15px;
  margin-top: 20px;
}

.document-card {
  padding: 18px;
  border: 1px solid #ecebf3;
  border-radius: 10px;
  background: white;
}

.document-type {
  color: #7864e0;
  font-size: 10px;
}

.document-card h3 {
  font-size: 13px;
}

/* [리뷰:낮음] 본문이 길면 카드 높이가 계속 늘어남. 3줄 말줄임 권장: display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; */
.document-card p {
  color: #89869c;
  font-size: 11px;
  line-height: 1.7;
}

.page-footer {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-top: 35px;
  padding: 20px 0;
  border-top: 1px solid #eae8f1;
  color: #aaa7b9;
  font-size: 10px;
}

@media (max-width: 1000px) {
  .sidebar {
    width: 205px;
  }

  .main-content {
    margin-left: 205px;
  }

  .topbar {
    padding: 0 28px;
  }

  .content {
    padding: 36px 28px 20px;
  }

  .stats-grid {
    gap: 10px;
  }

  .stat-card {
    padding: 15px;
  }
}

@media (max-width: 700px) {
  .sidebar {
    position: static;
    width: 100%;
    padding: 15px;
    border-right: 0;
    border-bottom: 1px solid #ececf3;
  }

  .brand {
    margin: 0 0 15px;
  }

  .workspace-label,
  .sidebar-bottom {
    display: none;
  }

  .navigation {
    display: flex;
    overflow-x: auto;
  }

  .nav-item {
    width: auto;
    flex: 0 0 auto;
    padding: 10px;
  }

  .main-content {
    margin-left: 0;
  }

  .topbar {
    height: 55px;
    padding: 0 18px;
  }

  .content {
    padding: 28px 17px 18px;
  }

  .welcome-row {
    align-items: flex-start;
    flex-direction: column;
  }

  .primary-button {
    align-self: flex-start;
  }

  .stats-grid {
    grid-template-columns: 1fr;
  }

  .stat-card {
    padding: 16px;
  }

  .document-grid {
    grid-template-columns: 1fr;
  }

  .library-section {
    margin-top: 30px;
  }

  /*
   * [리뷰:높음] .document-date 와 .logout-button(+ :hover) 스타일이 @media (max-width: 700px) 안에 들어가 있음.
   * 그래서 데스크톱에서는 로그아웃 버튼이 브라우저 기본 버튼 모양으로, 날짜도 스타일 없이 보임.
   * 이 규칙들을 미디어쿼리 밖으로 옮길 것.
   * 또 모바일에서는 .sidebar-bottom 이 display: none 이라 로그아웃 버튼 자체가 사라짐 → 모바일용 로그아웃 위치(예: topbar)도 필요.
   */
  .document-date {
    display: block;
    margin-top: 12px;
    color: #aaa7b9;
    font-size: 10px;
  }

  .logout-button {
    width: 100%;
    margin-top: 12px;
    padding: 10px 14px;
    border: 1px solid #e5e1ef;
    border-radius: 10px;
    background: transparent;
    color: #6b647b;
    font-size: 13px;
    cursor: pointer;
    transition: background 0.2s, color 0.2s;
  }

  .logout-button:hover {
    background: #f3efff;
    color: #6c4de6;
  }
}

/* [리뷰:낮음] .document-card 규칙이 위쪽과 여기 두 곳에 나뉘어 있음. 하나로 합치면 관리가 쉬움. */
.document-card {
  cursor: pointer;
  transition: transform 0.2s, box-shadow 0.2s;
}

.document-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 20px #24223812;
}

/* 자료 유형 필터 */
.type-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 16px 0;
}

.type-filters button {
  padding: 8px 14px;
  border: 1px solid #dedbe8;
  border-radius: 20px;
  background: white;
  color: #514b66;
  cursor: pointer;
}

.type-filters button.active {
  background: #7256c9;
  border-color: #7256c9;
  color: white;
}
</style>
