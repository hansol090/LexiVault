<script setup>
// [리뷰] 목록 조회 / 로딩 / 에러 / 빈 상태 분기가 잘 나뉘어 있음.
import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDocuments, setPinned } from '../api/documents'
import { getTags, renameTag, deleteTag } from '../api/tags'
import { getTodayReviews } from '../api/reviews'
// 토스트 알림, 확인 모달, 스켈레톤
import { toast } from '@/composables/useToast'
import { confirmDialog } from '@/composables/useConfirm'
import SkeletonBlock from '@/components/SkeletonBlock.vue'
import { logout, getCurrentUser } from '../api/auth'
// Markdown 본문을 카드 미리보기용 일반 글자로 바꾸는 함수
import { markdownToPlainText } from '@/utils/markdown'

const route = useRoute()
const router = useRouter()

// 로그인할 때 저장해 둔 사용자 정보 (이름·이메일), 없으면 null
const currentUser = getCurrentUser()

// 사이드바에 보여줄 이름 (정보가 없으면 기본 문구)
const displayName = currentUser?.name || 'My Workspace'

// 아바타 동그라미에 넣을 이름 첫 글자 (없으면 L)
const userInitial = displayName.charAt(0).toUpperCase() || 'L'

function openCreatePage() {
  router.push('/documents/new')
}

// 주소의 ?q= 값 (서버에 보낼 검색어, 새로고침·뒤로 가기에도 유지)
const searchKeyword = computed(() => (typeof route.query.q === 'string' ? route.query.q : ''))
// 검색창에 입력 중인 글자 (처음에는 주소의 검색어로 채움)
const searchInput = ref(searchKeyword.value)
// 입력이 멈출 때까지 기다리기 위한 타이머 (디바운스)
let searchTimer = null

// 지금 선택된 자료 유형: 주소의 ?type= 값(TEXT·LINK·BROKEN), 없으면 전체(ALL)
const selectedType = computed(() =>
  ['TEXT', 'LINK', 'BROKEN'].includes(route.query.type) ? route.query.type : 'ALL',
)
// 지금까지 불러온 자료 목록 ("더 보기"를 누르면 뒤에 이어 붙음)
const documents = ref([])
const isLoading = ref(false)
const errorMessage = ref('')

// 한 번에 불러올 자료 개수
const PAGE_SIZE = 20
// 마지막으로 불러온 페이지 번호 (0부터)
const currentPage = ref(0)
// 조건에 맞는 전체 자료 수 (서버가 알려 줌)
const totalElements = ref(0)
// 다음 페이지가 있는지 ("더 보기" 버튼 표시 여부)
const hasNext = ref(false)
// "더 보기" 요청 중인지 (버튼 중복 클릭 방지)
const isLoadingMore = ref(false)
// 요청 번호: 필터를 빠르게 바꿀 때 늦게 도착한 이전 요청의 결과가 화면을 덮어쓰지 않도록 최신 요청만 반영
let requestSeq = 0

// 사이드바에 보여줄 내 태그 목록 (이름 + 자료 수)
const tags = ref([])

// 지금 선택된 태그: 주소의 ?tag= 값에서 읽음 (새로고침·뒤로 가기에도 그대로 유지되도록 URL을 기준으로 삼음)
const selectedTag = computed(() => (typeof route.query.tag === 'string' ? route.query.tag : ''))

// 화면 제목: 태그를 골랐으면 "#Spring 태그 자료", 아니면 기본 제목
const pageTitle = computed(() =>
  selectedTag.value ? `#${selectedTag.value} 태그 자료` : '나의 지식 라이브러리',
)

// 지금 정렬: 주소의 ?sort= 값, 없거나 모르는 값이면 최신순
const SORT_OPTIONS = [
  { label: '최신순', value: 'latest' },
  { label: '오래된 순', value: 'oldest' },
  { label: '제목순', value: 'title' },
  { label: '최근 수정순', value: 'updated' },
]
const selectedSort = computed(() =>
  SORT_OPTIONS.some((option) => option.value === route.query.sort) ? route.query.sort : 'latest',
)

const documentTypes = [
  { label: '전체 자료', value: 'ALL' },
  { label: '텍스트 자료', value: 'TEXT' },
  { label: '링크 자료', value: 'LINK' },
  // 매일 새벽 검사에서 연속으로 열리지 않은 링크
  { label: '깨진 링크', value: 'BROKEN' },
]

// 지금 화면에 불러온 문서 기준 통계
const stats = computed(() => [
  {
    // 조건(태그·검색·유형)이 있으면 "조건에 맞는 자료", 아니면 "전체 자료" — 개수는 서버가 알려 준 전체 수
    label: isFiltered.value ? '조건에 맞는 자료' : '전체 자료',
    value: totalElements.value,
    icon: '▤',
    color: 'purple',
  },
  {
    // 고정 0이던 즐겨찾기 대신, 실제로 쓰고 있는 태그 수
    label: '사용 중인 태그',
    value: tags.value.length,
    icon: '#',
    color: 'yellow',
  },
  {
    // 페이징 이후에는 화면에 일부만 있어서 "링크 수"를 정확히 셀 수 없으므로, 지금 화면에 불러온 개수를 표시
    label: '화면에 불러온 자료',
    value: documents.value.length,
    icon: '↗',
    color: 'blue',
  },
])

// 지금 조건(태그·검색어·유형)으로 page번째 페이지를 서버에서 가져오는 함수
function fetchPage(page) {
  return getDocuments({
    tag: selectedTag.value,
    q: searchKeyword.value,
    // 전체(ALL)면 유형 조건을 보내지 않음
    type: selectedType.value === 'ALL' ? undefined : selectedType.value,
    sort: selectedSort.value,
    page,
    size: PAGE_SIZE,
  })
}

// 서버 응답(페이지)의 정보를 화면 상태에 반영
function applyPageInfo(data) {
  currentPage.value = data.page
  totalElements.value = data.totalElements
  hasNext.value = data.hasNext
}

// 조건이 바뀌었을 때: 목록을 비우고 첫 페이지부터 다시 불러옴
async function loadDocuments() {
  // 이번 요청 번호 (이후 더 새로운 요청이 시작되면 이 결과는 버림)
  const seq = ++requestSeq
  isLoading.value = true
  errorMessage.value = ''

  try {
    // 첫 페이지 조회
    const data = await fetchPage(0)

    // 그 사이에 다른 조건으로 새 요청이 시작됐다면 이 결과는 무시
    if (seq !== requestSeq) return

    if (!Array.isArray(data?.content)) {
      throw new Error('문서 목록 응답 형식이 올바르지 않습니다.')
    }

    // 목록을 첫 페이지 내용으로 교체하고 페이지 정보 저장
    documents.value = data.content
    applyPageInfo(data)
  } catch (error) {
    if (seq !== requestSeq) return
    // 401(만료·로그인 필요)은 client.js가 로그인 화면으로 보내 주고, 그 외 에러만 화면에 표시
    errorMessage.value =
      error.message || '문서 목록을 불러오지 못했습니다.'
  } finally {
    // 최신 요청일 때만 로딩 표시를 끔
    if (seq === requestSeq) isLoading.value = false
  }
}

// "더 보기" 버튼: 다음 페이지를 불러와 기존 목록 뒤에 이어 붙임
async function loadMore() {
  // 이미 요청 중이거나 다음 페이지가 없으면 무시
  if (isLoadingMore.value || !hasNext.value) return

  const seq = requestSeq
  isLoadingMore.value = true

  try {
    const data = await fetchPage(currentPage.value + 1)

    // 기다리는 동안 조건이 바뀌었으면(새 목록을 불러왔으면) 이 결과는 버림
    if (seq !== requestSeq) return

    // 그 사이 새 자료가 등록되어 한 칸씩 밀리면 같은 자료가 다시 올 수 있으므로, 이미 있는 id는 빼고 붙임
    const existingIds = new Set(documents.value.map((doc) => doc.id))
    documents.value = [...documents.value, ...data.content.filter((doc) => !existingIds.has(doc.id))]
    applyPageInfo(data)
  } catch (error) {
    // 더 보기 실패는 목록을 지우지 않고 안내만 띄움
    errorMessage.value = error.message || '자료를 더 불러오지 못했습니다.'
  } finally {
    isLoadingMore.value = false
  }
}

// 오늘 복습할 자료 수 (사이드바 배지, 0이면 배지 숨김)
const reviewCount = ref(0)

// 오늘 복습 개수 불러오기 (실패해도 대시보드는 그대로 보이게 조용히 넘어감)
async function loadReviewCount() {
  try {
    reviewCount.value = (await getTodayReviews()).count
  } catch (error) {
    console.error('복습 개수 조회 오류:', error)
  }
}

// 오늘 복습 화면으로
function openReviews() {
  router.push('/reviews')
}

// 사이드바용 내 태그 목록 조회 (실패해도 문서 목록은 보여야 하므로 에러를 화면에 띄우지 않음)
async function loadTags() {
  try {
    tags.value = await getTags()
  } catch (error) {
    console.error('태그 목록 조회 오류:', error)
    tags.value = []
  }
}

// ===== 태그 관리 (이름 변경·합치기·삭제) =====
// 입력칸이 화면에 나타나면 바로 커서를 넣는 디렉티브 (v-focus, autofocus는 처음 로드 때만 동작)
const vFocus = { mounted: (el) => el.focus() }
// 관리 모드 여부 (켜면 태그 옆에 수정·삭제 버튼이 보이고, 눌러도 필터가 걸리지 않음)
const isManagingTags = ref(false)
// 지금 이름을 고치고 있는 태그 ID (없으면 null)
const editingTagId = ref(null)
// 이름 입력칸에 들어 있는 글자
const editingTagName = ref('')
// 저장·삭제 요청 중인지 (중복 클릭 방지)
const isTagBusy = ref(false)

// 관리 모드 켜기/끄기 (끌 때 편집 중이던 것도 취소)
function toggleTagManage() {
  isManagingTags.value = !isManagingTags.value
  cancelTagEdit()
}

// 이름 수정 시작: 입력칸에 지금 이름을 채움
function startTagEdit(tag) {
  editingTagId.value = tag.id
  editingTagName.value = tag.name
}

// 이름 수정 취소 (Esc)
function cancelTagEdit() {
  editingTagId.value = null
  editingTagName.value = ''
}

// 태그 변경 뒤 공통 처리: 사이드바 태그 목록 + 자료 목록(카드의 태그 표시)을 새로 불러옴
// 선택 중이던 태그가 바뀌었으면 주소의 ?tag= 를 바꾸고, 그러면 watch가 자료 목록을 다시 불러옴
async function afterTagChange(oldName, newName) {
  await loadTags()
  if (selectedTag.value === oldName) {
    router.replace({ name: 'dashboard', query: { ...route.query, tag: newName || undefined } })
  } else {
    loadDocuments()
  }
}

// 이름 저장 (Enter 또는 저장 버튼)
async function saveTagEdit(tag) {
  // 앞의 '#'과 공백 제거 (서버와 같은 규칙)
  const name = editingTagName.value.trim().replace(/^#/, '').trim()
  // 비었거나 그대로면 저장하지 않고 닫기
  if (!name || name === tag.name) {
    cancelTagEdit()
    return
  }
  // 대소문자 무시하고 같은 이름의 "다른" 태그가 있으면 합쳐진다는 걸 먼저 확인
  const target = tags.value.find((t) => t.id !== tag.id && t.name.toLowerCase() === name.toLowerCase())
  if (target && !(await confirmDialog({
    title: '태그를 합칠까요?',
    message: `#${target.name} 태그가 이미 있어요.\n#${tag.name} 태그가 붙은 자료를 모두 #${target.name}(으)로 옮기고 #${tag.name}은 사라져요.`,
    confirmText: '합치기',
  }))) {
    return
  }
  isTagBusy.value = true
  try {
    const result = await renameTag(tag.id, name)
    cancelTagEdit()
    toast.success(result.merged ? `#${result.name} 태그로 합쳤어요.` : `#${result.name}(으)로 이름을 바꿨어요.`)
    await afterTagChange(tag.name, result.name)
  } catch (error) {
    toast.error(error.message || '태그 이름을 바꾸지 못했습니다.')
  } finally {
    isTagBusy.value = false
  }
}

// 태그 삭제 (자료는 그대로 남음)
async function removeTag(tag) {
  if (!(await confirmDialog({
    title: `#${tag.name} 태그를 삭제할까요?`,
    message: `자료 ${tag.documentCount}개에서 이 태그만 떨어지고, 자료는 지워지지 않아요.`,
    confirmText: '삭제',
    danger: true,
  }))) {
    return
  }
  isTagBusy.value = true
  try {
    await deleteTag(tag.id)
    await afterTagChange(tag.name, null)
    toast.success(`#${tag.name} 태그를 삭제했어요.`)
  } catch (error) {
    toast.error(error.message || '태그를 삭제하지 못했습니다.')
  } finally {
    isTagBusy.value = false
  }
}

// 태그 선택: 주소의 ?tag= 만 바꾸고 검색어(?q=)는 유지 → 아래 watch가 목록을 다시 불러옴
function selectTag(name) {
  router.push({ name: 'dashboard', query: { ...route.query, tag: name } })
}

// 태그 선택만 해제 (검색어는 유지) — "× 해제" 칩
function clearTag() {
  router.push({ name: 'dashboard', query: { ...route.query, tag: undefined } })
}

// 태그·검색어 모두 해제하고 전체 자료 보기 — 사이드바 "전체 자료"
function showAll() {
  router.push({ name: 'dashboard' })
}

// 자료 유형 선택: 주소의 ?type= 만 바꿈 (전체면 제거) → 아래 watch가 목록을 다시 불러옴
function selectType(value) {
  router.push({ name: 'dashboard', query: { ...route.query, type: value === 'ALL' ? undefined : value } })
}

// 정렬 선택: 주소의 ?sort= 만 바꿈 (최신순이면 제거) → watch가 목록을 다시 불러옴
// replace: 정렬 변경은 뒤로 가기 기록을 남기지 않음
function selectSort(event) {
  const value = event.target.value
  router.replace({ name: 'dashboard', query: { ...route.query, sort: value === 'latest' ? undefined : value } })
}

// 카드의 별 버튼: 즐겨찾기 켜기·끄기
async function togglePin(doc) {
  try {
    // 서버에 반영하고, 고정 순서가 바뀌므로 목록을 첫 페이지부터 다시 불러옴
    await setPinned(doc.id, !doc.pinned)
    await loadDocuments()
    toast.success(doc.pinned ? '고정을 해제했어요.' : '맨 위에 고정했어요.')
  } catch (error) {
    // 목록 전체를 에러 화면으로 바꾸지 않고 토스트로만 알림
    toast.error(error.message || '즐겨찾기를 바꾸지 못했습니다.')
  }
}

// 필터(검색어·유형) 때문에 비어 보이는 건지, 정말 자료가 하나도 없는 건지 구분
const isFiltered = computed(() =>
  Boolean(searchKeyword.value || selectedType.value !== 'ALL' || selectedTag.value),
)

// 로그아웃
function handleLogout() {
  logout()
  router.replace('/login')
}

// 문서 상세보기
function openDocument(id) {
  router.push(`/documents/${id}`)
}

// 검색창 입력 → 입력이 0.3초 멈추면 주소의 ?q= 를 바꿈 (디바운스: 글자마다 서버에 요청하지 않도록)
watch(searchInput, (value) => {
  // 이전 타이머 취소 (계속 입력 중이면 요청을 미룸)
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    const q = value.trim()
    // 주소의 검색어와 같으면 아무것도 하지 않음
    if (q === searchKeyword.value) return
    // replace: 글자마다 뒤로 가기 기록이 쌓이지 않도록 현재 기록을 교체 (빈 검색어면 ?q 제거)
    router.replace({ name: 'dashboard', query: { ...route.query, q: q || undefined } })
  }, 300)
})

// 뒤로 가기 등으로 주소의 검색어가 바뀌면 검색창 글자도 맞춰 줌
watch(searchKeyword, (value) => {
  if (value !== searchInput.value.trim()) {
    searchInput.value = value
  }
})

// 주소의 ?tag= / ?q= / ?type= 가 바뀌면(태그 클릭, 검색, 유형 선택, 뒤로 가기 등) 첫 페이지부터 다시 불러옴
watch([selectedTag, searchKeyword, selectedType, selectedSort], () => {
  loadDocuments()
})

// 화면을 떠날 때 남아 있는 검색 타이머 정리
onBeforeUnmount(() => {
  clearTimeout(searchTimer)
})

// 화면이 처음 열릴 때 문서 목록과 태그 목록을 함께 불러옴
onMounted(() => {
  loadDocuments()
  loadTags()
  loadReviewCount()
})
</script>


<template>
  <div class="app-shell">
    <aside class="sidebar">
      <!-- 로고: 누르면 필터 없는 대시보드로 -->
      <RouterLink class="brand" to="/">
        <span class="brand-icon">L</span>
        <span>Lexi<span class="brand-light">Vault</span></span>
      </RouterLink>

      <div class="workspace-label">WORKSPACE</div>

      <nav class="navigation">
        <!-- 전체 자료: 태그 선택이 없을 때 활성화 -->
        <button class="nav-item" :class="{ active: !selectedTag && !searchKeyword }" @click="showAll">
          <span class="nav-icon">▦</span>
          <span>전체 자료</span>
        </button>
        <!-- 복습: 오늘 복습할 자료가 있으면 개수 배지 (화면에서는 예정된 복습도 볼 수 있음) -->
        <button class="nav-item" @click="openReviews">
          <span class="nav-icon">↻</span>
          <span class="nav-label">복습</span>
          <span v-if="reviewCount" class="nav-count review-count">{{ reviewCount }}</span>
        </button>
        <!-- 웹 클리퍼 설치 안내 -->
        <button class="nav-item" @click="router.push('/clipper')">
          <span class="nav-icon">✂</span>
          <span class="nav-label">웹 클리퍼</span>
        </button>
      </nav>

      <!-- TAGS 라벨 + 관리 모드 전환 버튼 (태그가 있을 때만) -->
      <div class="workspace-label tag-label">
        <span>TAGS</span>
        <button v-if="tags.length" type="button" class="tag-manage-toggle" @click="toggleTagManage">
          {{ isManagingTags ? '완료' : '관리' }}
        </button>
      </div>

      <!-- 내 태그 목록: 누르면 그 태그 자료만 보기 (많이 쓴 태그 순) -->
      <nav class="navigation tag-navigation" aria-label="태그 목록">
        <template v-for="tag in tags" :key="tag.id">
          <!-- 관리 모드: 이름 수정 입력칸 (Enter 저장, Esc 취소) -->
          <form v-if="isManagingTags && editingTagId === tag.id" class="tag-edit-row" @submit.prevent="saveTagEdit(tag)">
            <input v-model="editingTagName" class="tag-edit-input" maxlength="31" aria-label="새 태그 이름" v-focus
              :disabled="isTagBusy" @keydown.esc="cancelTagEdit" />
            <button type="submit" class="tag-action" :disabled="isTagBusy" title="저장">✓</button>
            <button type="button" class="tag-action" :disabled="isTagBusy" title="취소" @click="cancelTagEdit">✕</button>
          </form>

          <!-- 관리 모드: 이름 + 수정·삭제 버튼 -->
          <div v-else-if="isManagingTags" class="nav-item tag-manage-row">
            <span class="nav-icon">#</span>
            <span class="nav-label">{{ tag.name }}</span>
            <button type="button" class="tag-action" :disabled="isTagBusy" :aria-label="`${tag.name} 이름 변경`"
              @click="startTagEdit(tag)">✎</button>
            <button type="button" class="tag-action danger" :disabled="isTagBusy" :aria-label="`${tag.name} 삭제`"
              @click="removeTag(tag)">🗑</button>
          </div>

          <!-- 보통 모드: 누르면 그 태그로 필터 -->
          <button v-else class="nav-item" :class="{ active: selectedTag === tag.name }" @click="selectTag(tag.name)">
            <span class="nav-icon">#</span>
            <span class="nav-label">{{ tag.name }}</span>
            <!-- 이 태그가 붙은 자료 수 -->
            <span class="nav-count">{{ tag.documentCount }}</span>
          </button>
        </template>
        <!-- 태그가 하나도 없을 때 안내 -->
        <p v-if="!tags.length" class="tag-empty">자료에 태그를 붙이면 여기에 모여요.</p>
      </nav>

      <div class="sidebar-bottom">
        <div class="storage-card">
          <div class="storage-icon">✦</div>
          <strong>나만의 지식 공간</strong>
          <p>흩어진 정보를 한곳에 모으고 체계적으로 관리하세요.</p>
        </div>
        <!-- 로그인한 사용자 정보 + 로그아웃 (데스크톱용, 모바일에서는 상단바 버튼 사용) -->
        <div class="profile">
          <!-- 이름 첫 글자를 넣은 아바타 -->
          <div class="avatar">{{ userInitial }}</div>
          <div class="profile-info">
            <!-- 사용자 이름 -->
            <strong>{{ displayName }}</strong>
            <!-- 사용자 이메일 (없으면 기본 문구) -->
            <span>{{ currentUser?.email || '개인 지식 아카이브' }}</span>
            <button class="logout-button" @click="handleLogout">
              로그아웃
            </button>
          </div>
        </div>
      </div>
    </aside>

    <main class="main-content">
      <header class="topbar">
        <!-- 현재 위치: 전체 자료 또는 선택한 태그 -->
        <div class="breadcrumb">Workspace <span>/</span> {{ selectedTag ? `#${selectedTag}` : '전체 자료' }}
        </div>
        <div class="topbar-right">
          <span class="status-dot"></span>
          <span class="status-text">내 아카이브</span>
          <!-- 상단바 아바타도 사용자 이름 첫 글자로 -->
          <div class="avatar small">{{ userInitial }}</div>
          <!-- 모바일 전용 로그아웃 버튼 (화면이 좁으면 사이드바 하단이 숨겨지기 때문) -->
          <button class="logout-button topbar-logout" @click="handleLogout">
            로그아웃
          </button>
        </div>
      </header>

      <section class="content">
        <div class="welcome-row">
          <div>
            <div class="eyebrow">YOUR PERSONAL KNOWLEDGE SPACE</div>
            <h1>{{ pageTitle }}</h1>
            <p class="subtitle">필요한 지식을 모으고, 정리하고, 언제든 다시 찾아보세요.</p>
          </div>
          <button class="primary-button" @click="openCreatePage">
            <span>＋</span> 새 자료 추가
          </button>
        </div>

        <div class="search-box">
          <span class="search-icon">⌕</span>
          <!-- 입력이 멈추면 서버 검색 (제목·본문·URL·태그) -->
          <input v-model="searchInput" placeholder="제목, 본문, 태그로 검색해 보세요..." aria-label="자료 검색" />
          <!-- 검색어가 있을 때만 지우기 버튼 표시 -->
          <button v-if="searchInput" type="button" class="search-clear" aria-label="검색어 지우기"
            @click="searchInput = ''">×</button>
        </div>

        <!-- 태그를 선택했을 때만 보이는 "필터 해제" 칩 -->
        <div v-if="selectedTag" class="active-filter">
          <span>#{{ selectedTag }} 태그로 보는 중</span>
          <button type="button" aria-label="태그 필터 해제" @click="clearTag">× 해제</button>
        </div>

        <div class="list-controls">
          <div class="type-filters">
            <button v-for="item in documentTypes" :key="item.value" :class="{ active: selectedType === item.value }"
              @click="selectType(item.value)">
              {{ item.label }}
            </button>
          </div>

          <!-- 정렬 선택 (고정한 자료는 항상 맨 위) -->
          <label class="sort-select">
            <span class="sr-only">정렬</span>
            <select :value="selectedSort" @change="selectSort">
              <option v-for="option in SORT_OPTIONS" :key="option.value" :value="option.value">
                {{ option.label }}
              </option>
            </select>
          </label>
        </div>

        <section class="stats-grid">
          <article v-for="stat in stats" :key="stat.label" class="stat-card">
            <div class="stat-top">
              <span class="stat-label">{{ stat.label }}</span>
              <span class="stat-icon" :class="stat.color">{{ stat.icon }}</span>
            </div>
            <div class="stat-value">{{ stat.value }}</div>
            <!-- 값이 0일 때만 안내 문구 표시 -->
            <div v-if="stat.value === 0" class="stat-foot">자료를 추가하면 여기에 표시됩니다.</div>
          </article>
        </section>

        <section class="library-section">
          <div class="section-heading">
            <div>
              <h2>{{ searchKeyword ? `'${searchKeyword}' 검색 결과` : '최근 자료' }}</h2>
              <p>저장한 지식을 한눈에 확인하세요.</p>
            </div>
            <!-- 태그로 보는 중일 때만 "전체 자료로" 버튼 표시 -->
            <button v-if="selectedTag" class="text-button" @click="clearTag">
              전체 자료 <span>→</span>
            </button>
          </div>


          <!-- 문서 조회 중: 카드 모양 스켈레톤 6개 (aria-busy: 스크린리더에 로딩 중임을 알림) -->
          <div v-if="isLoading" class="document-grid" aria-busy="true" aria-label="자료를 불러오는 중">
            <div v-for="n in 6" :key="n" class="document-card skeleton-card">
              <SkeletonBlock :lines="3" />
            </div>
          </div>

          <!-- 문서 조회 오류 -->
          <div v-else-if="errorMessage" class="empty-state">
            <h3>자료를 불러오지 못했어요.</h3>
            <p>{{ errorMessage }}</p>
            <button class="secondary-button" @click="loadDocuments">
              다시 시도하기
            </button>
          </div>

          <!-- 문서가 없거나 필터 결과가 없는 경우 (isFiltered로 두 상황의 문구를 구분) -->
          <div v-else-if="documents.length === 0" class="empty-state">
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
              {{ isFiltered ? '조건에 맞는 자료가 없어요' : '아직 저장한 자료가 없어요' }}
            </h3>

            <p>
              {{
                isFiltered
                  ? '검색어나 필터를 바꿔 보세요.'
                  : '좋은 아이디어와 유용한 정보를 이곳에 모아보세요.'
              }}
            </p>

            <!-- 정말 자료가 하나도 없을 때만 "첫 번째 자료 추가" 버튼 -->
            <button v-if="!isFiltered" class="secondary-button" @click="openCreatePage">
              ＋ 첫 번째 자료 추가하기
            </button>
          </div>

          <!-- 실제 DB 문서 목록 -->
          <template v-else>
          <div class="document-grid">
            <!-- tabindex + Enter: 마우스 없이 키보드(Tab → Enter)로도 상세 화면에 들어갈 수 있게 함 -->
            <article v-for="doc in documents" :key="doc.id" class="document-card" :class="{ pinned: doc.pinned }"
              tabindex="0" @click="openDocument(doc.id)" @keydown.enter="openDocument(doc.id)">
              <div class="card-top">
                <span class="document-type">
                  {{ doc.sourceUrl ? '링크 자료' : '텍스트 자료' }}
                  <!-- 깨진 링크 표시 (원문이 열리지 않음, 보관본은 상세 화면에서) -->
                  <span v-if="doc.brokenLink" class="broken-badge" title="원문 링크가 열리지 않아요">깨진 링크</span>
                </span>
                <!-- 즐겨찾기 별 (.stop: 카드 클릭으로 상세 화면이 열리지 않게 / .enter.stop: 키보드 Enter도 동일) -->
                <button type="button" class="pin-button" :class="{ active: doc.pinned }"
                  :aria-label="doc.pinned ? '고정 해제' : '맨 위에 고정'" :title="doc.pinned ? '고정 해제' : '맨 위에 고정'"
                  @click.stop="togglePin(doc)" @keydown.enter.stop>
                  {{ doc.pinned ? '★' : '☆' }}
                </button>
              </div>

              <h3>{{ doc.title || '제목 없는 자료' }}</h3>

              <!-- 본문 미리보기: Markdown 기호(#, ** 등)를 뺀 글자만 -->
              <p>{{ markdownToPlainText(doc.content) || doc.sourceUrl || '저장된 자료입니다.' }}</p>

              <!-- 태그는 3개까지만 보여주고 나머지는 +개수로 표시 (카드가 너무 길어지지 않도록) -->
              <div v-if="doc.tags?.length" class="card-tags">
                <!-- 카드 태그를 누르면 그 태그로 필터 (.stop: 카드 클릭으로 상세 화면이 열리지 않게 막음) -->
                <button v-for="tag in doc.tags.slice(0, 3)" :key="tag" type="button" class="card-tag"
                  @click.stop="selectTag(tag)">#{{ tag }}</button>
                <span v-if="doc.tags.length > 3" class="card-tag more">+{{ doc.tags.length - 3 }}</span>
              </div>

              <small v-if="doc.createdAt" class="document-date">
                {{ new Date(doc.createdAt).toLocaleDateString('ko-KR') }}
              </small>
            </article>
          </div>

          <!-- 다음 페이지가 있으면 "더 보기" 버튼 (불러온 개수 / 전체 개수 표시) -->
          <div v-if="hasNext" class="load-more">
            <button type="button" class="secondary-button" :disabled="isLoadingMore" @click="loadMore">
              {{ isLoadingMore ? '불러오는 중...' : `더 보기 (${documents.length} / ${totalElements})` }}
            </button>
          </div>
          </template>

        </section>

        <footer class="page-footer">
          <span>LexiVault</span>
          <span>나의 지식을 위한 작은 공간 ✦</span>
        </footer>
      </section>
    </main>
  </div>
</template>

<style scoped>
/* 대시보드 화면 전용 스타일 (scoped: 이 컴포넌트 안의 요소에만 적용되어 다른 화면에 영향을 주지 않음)
   폰트, body 여백 같은 앱 전체 공통 스타일은 src/assets/main.css 로 옮김 */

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

/* TAGS 라벨: 위 메뉴와 간격 */
.tag-label {
  margin-top: 26px;
}

/* 태그 목록: 태그가 많아지면 사이드바 안에서만 스크롤 */
.tag-navigation {
  max-height: 280px;
  overflow-y: auto;
}

/* 태그 이름이 길면 말줄임 처리 */
.nav-label {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 태그별 자료 수 배지 */
.nav-count {
  padding: 1px 7px;
  border-radius: 10px;
  background: #f1f0f5;
  color: #8f8ca3;
  font-size: 10px;
  font-weight: 600;
}

/* TAGS 라벨: 오른쪽에 관리 버튼 */
.tag-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-right: 6px;
}

/* 관리/완료 전환 버튼 */
.tag-manage-toggle {
  padding: 2px 8px;
  border: 1px solid #e4e1f2;
  border-radius: 6px;
  background: #fff;
  color: #7865df;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0;
}

.tag-manage-toggle:hover {
  background: #f0edff;
}

/* 관리 모드의 태그 줄 (눌러도 필터가 걸리지 않으므로 hover 강조 없음) */
.tag-manage-row {
  gap: 8px;
  padding: 8px 8px 8px 13px;
  cursor: default;
}

.tag-manage-row:hover {
  background: transparent;
  color: #77758c;
}

/* 수정·삭제·저장·취소 작은 버튼 */
.tag-action {
  flex-shrink: 0;
  width: 24px;
  height: 24px;
  padding: 0;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #8f8ca3;
  font-size: 12px;
}

.tag-action:hover:not(:disabled) {
  background: #f0edff;
  color: #6550db;
}

.tag-action.danger:hover:not(:disabled) {
  background: #fdecec;
  color: #d64545;
}

.tag-action:disabled {
  opacity: .4;
  cursor: not-allowed;
}

/* 이름 수정 줄 */
.tag-edit-row {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px 6px;
}

/* 이름 입력칸 */
.tag-edit-input {
  flex: 1;
  min-width: 0;
  padding: 7px 9px;
  border: 1px solid #c9c0f5;
  border-radius: 7px;
  font-size: 12px;
  outline: none;
}

.tag-edit-input:focus {
  border-color: #7865df;
  box-shadow: 0 0 0 3px #7865df22;
}

/* 오늘 복습 배지: 할 일이 있다는 걸 눈에 띄게 */
.review-count {
  background: #7865df;
  color: white;
}

/* 태그가 없을 때 안내 문구 */
.tag-empty {
  margin: 0;
  padding: 0 13px;
  color: #aaa7b9;
  font-size: 11px;
}

/* 선택한 태그 표시 + 해제 버튼 */
.active-filter {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
  padding: 7px 8px 7px 13px;
  border-radius: 20px;
  background: #f0edff;
  color: #6550db;
  font-size: 12px;
  font-weight: 600;
}

/* 검색어 지우기(×) 버튼 */
.search-clear {
  width: 24px;
  height: 24px;
  border: 0;
  border-radius: 50%;
  background: #f1f0f5;
  color: #8f8ca3;
  font-size: 14px;
  line-height: 1;
}

/* 검색어 지우기 버튼에 마우스를 올렸을 때 */
.search-clear:hover {
  background: #e7e1ff;
  color: #6550db;
}

/* 필터 해제 버튼 */
.active-filter button {
  padding: 3px 9px;
  border: 0;
  border-radius: 12px;
  background: #fff;
  color: #6550db;
  font-size: 11px;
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

/* 이름·이메일·로그아웃 버튼을 담는 영역 (긴 이메일이 넘치지 않도록 남은 폭만 사용) */
.profile-info {
  flex: 1;
  min-width: 0;
}

/* 긴 이메일은 한 줄로 자르고 말줄임표(...) 표시 */
.profile-info span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 로그아웃 버튼: 원래 모바일 미디어쿼리 안에만 있어서 데스크톱에서는 기본 버튼 모양으로 보였음 → 공통 스타일로 이동 */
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

/* 로그아웃 버튼에 마우스를 올렸을 때 */
.logout-button:hover {
  background: #f3efff;
  color: #6c4de6;
}

/* 상단바용 로그아웃 버튼: 기본은 숨기고, 모바일(700px 이하)에서만 보이게 함 */
.topbar-logout {
  display: none;
  width: auto;
  margin-top: 0;
  padding: 6px 12px;
  font-size: 12px;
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

/* "더 보기" 버튼 영역 (목록 아래 가운데) */
.load-more {
  display: flex;
  justify-content: center;
  margin-top: 22px;
}

/* 요청 중에는 흐리게 */
.load-more .secondary-button:disabled {
  opacity: 0.6;
  cursor: default;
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
  /* 클릭 가능한 카드라는 표시 */
  cursor: pointer;
  /* 마우스를 올렸을 때 부드럽게 움직이도록 */
  transition: transform 0.2s, box-shadow 0.2s;
}

/* 키보드로 카드에 포커스가 오면 테두리로 표시 */
.document-card:focus-visible {
  outline: 2px solid #8877e8;
  outline-offset: 2px;
}

/* 카드 태그에 마우스를 올리면 진하게 */
.card-tag:hover {
  background: #e7e1ff;
}

/* 카드에 마우스를 올리면 살짝 떠오르는 효과 */
.document-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 20px #24223812;
}

.document-type {
  color: #7864e0;
  font-size: 10px;
}

.document-card h3 {
  font-size: 13px;
}

/* 카드 본문 미리보기: 길면 3줄까지만 보여주고 말줄임표(...) 처리 (카드 높이가 끝없이 늘어나는 것 방지) */
.document-card p {
  display: -webkit-box;
  -webkit-line-clamp: 3;
  line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
  color: #89869c;
  font-size: 11px;
  line-height: 1.7;
}

/* 카드 안의 태그 칩 목록 */
.card-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 10px;
}

/* 카드 태그 칩 하나 (버튼이라 기본 테두리 제거) */
.card-tag {
  padding: 3px 7px;
  border: 0;
  border-radius: 10px;
  background: #f5f2ff;
  color: #6d59d7;
  font-size: 10px;
}

/* "+2" 처럼 남은 개수를 표시하는 칩 */
.card-tag.more {
  background: #f1f0f5;
  color: #8f8ca3;
}

/* 카드 하단 등록 날짜: 원래 모바일 미디어쿼리 안에만 있었음 → 공통 스타일로 이동 */
.document-date {
  display: block;
  margin-top: 12px;
  color: #aaa7b9;
  font-size: 10px;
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

  /* 모바일에서는 태그 목록도 가로로 넘겨 보기 */
  .tag-navigation {
    max-height: none;
    margin-top: 8px;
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

  /* 모바일에서는 사이드바 하단(로그아웃 포함)이 숨겨지므로 상단바 로그아웃 버튼을 보여줌 */
  .topbar-logout {
    display: inline-block;
  }
}

/* 자료 유형 필터 */
/* 유형 필터와 정렬을 한 줄에 (좁은 화면에서는 줄바꿈) */
.list-controls {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin: 16px 0;
}

.type-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

/* 정렬 선택 상자 */
.sort-select select {
  padding: 8px 12px;
  border: 1px solid #dedbe8;
  border-radius: 20px;
  background: white;
  color: #514b66;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}

/* 화면에는 안 보이지만 스크린리더는 읽는 라벨 */
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}

/* 카드 윗줄: 유형 표시 + 별 버튼 */
.card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

/* 즐겨찾기 별 버튼 */
.pin-button {
  padding: 0 2px;
  border: none;
  background: none;
  color: #c9c5d8;
  font-size: 17px;
  line-height: 1;
  cursor: pointer;
}

.pin-button:hover,
.pin-button.active {
  color: #f2a541;
}

/* 고정한 카드는 테두리 색으로 구분 */
/* 깨진 링크 표시 */
.broken-badge {
  margin-left: 6px;
  padding: 1px 7px;
  border-radius: 10px;
  background: #fdecec;
  color: #c0392b;
  font-size: 10px;
  font-weight: 700;
}

/* 스켈레톤 카드: 눌러도 반응 없게 */
.skeleton-card {
  cursor: default;
  pointer-events: none;
}

.document-card.pinned {
  border-color: #f5d9a8;
  background: #fffdf8;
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
