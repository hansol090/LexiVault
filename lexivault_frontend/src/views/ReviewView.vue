<script setup>
// 오늘 복습 화면 (/reviews): 복습할 자료를 차례로 보고 "기억났어요/헷갈려요"를 고름
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getTodayReviews, submitReviewResult } from '@/api/reviews'
import { formatReviewDate } from '@/utils/reviewDate'
import { goBackOr } from '@/utils/navigation'

const router = useRouter()

// 오늘 복습할 자료 목록
const items = ref([])
// 서버가 알려 준 전체 개수 (목록은 최대 50개)
const totalCount = ref(0)
// 이번에 끝낸 개수
const doneCount = ref(0)
// 처음 불러오는 중인지
const isLoading = ref(true)
// 결과를 보내는 중인 자료 ID (그 카드의 버튼만 막음)
const busyId = ref(null)
const errorMessage = ref('')
// 방금 끝낸 자료 안내 (예: 'JPA N+1 → 다음 복습 12월 4일 (목)')
const lastNotice = ref('')

// 남은 개수 (전체 - 이번에 끝낸 것)
const remaining = computed(() => Math.max(totalCount.value - doneCount.value, 0))

// 오늘 복습 목록 불러오기
async function loadToday() {
  isLoading.value = true
  errorMessage.value = ''
  try {
    const data = await getTodayReviews()
    items.value = data.items
    totalCount.value = data.count
  } catch (error) {
    errorMessage.value = error.message || '복습 목록을 불러오지 못했습니다.'
  } finally {
    isLoading.value = false
  }
}

// 결과 보내기: 성공하면 카드를 목록에서 빼고 다음 복습일을 안내
async function answer(item, remembered) {
  busyId.value = item.documentId
  errorMessage.value = ''
  try {
    const result = await submitReviewResult(item.documentId, remembered)
    items.value = items.value.filter((i) => i.documentId !== item.documentId)
    doneCount.value += 1
    lastNotice.value = `${item.title} → 다음 복습 ${formatReviewDate(result.nextReviewOn)}`
    // 화면 목록을 다 끝냈는데 아직 남은 게 있으면(50개 초과) 다음 묶음을 불러옴
    if (!items.value.length && remaining.value > 0) {
      doneCount.value = 0
      await loadToday()
    }
  } catch (error) {
    errorMessage.value = error.message || '복습 결과를 저장하지 못했습니다.'
  } finally {
    busyId.value = null
  }
}

// 자료 내용 보기 (상세 화면에서도 결과를 고를 수 있음)
function openDocument(id) {
  router.push(`/documents/${id}`)
}

// 대시보드로 돌아가기
function goBack() {
  goBackOr(router, '/')
}

// 밀린 날 표시 (0이면 오늘)
function overdueLabel(days) {
  return days > 0 ? `${days}일 밀림` : '오늘'
}

onMounted(loadToday)
</script>

<template>
  <main class="review-page">
    <header class="page-header">
      <button class="back-button" @click="goBack">← 대시보드</button>
      <h1>오늘 복습</h1>
      <p class="sub">
        제목을 보고 내용을 떠올려 보세요. 기억나면 간격이 늘어나고, 헷갈리면 내일 다시 나와요.
      </p>
    </header>

    <p v-if="isLoading" class="message">복습 목록을 불러오는 중...</p>

    <template v-else>
      <p v-if="errorMessage" class="error-message" role="alert">{{ errorMessage }}</p>
      <p v-if="lastNotice" class="notice" role="status">✓ {{ lastNotice }}</p>

      <!-- 진행 상황 -->
      <p v-if="items.length" class="progress">남은 복습 {{ remaining }}개 · 오늘 끝낸 복습 {{ doneCount }}개</p>

      <!-- 복습할 자료 카드 -->
      <ul v-if="items.length" class="review-list">
        <li v-for="item in items" :key="item.documentId" class="review-card">
          <div class="card-main">
            <span class="badge" :class="{ late: item.overdueDays > 0 }">{{ overdueLabel(item.overdueDays) }}</span>
            <button type="button" class="title" @click="openDocument(item.documentId)">
              {{ item.title }}
            </button>
            <small>{{ item.step }}단계 · {{ item.sourceUrl ? '링크 자료' : '텍스트 자료' }}</small>
          </div>
          <div class="card-actions">
            <button type="button" class="open" @click="openDocument(item.documentId)">내용 보기</button>
            <button type="button" class="good" :disabled="busyId === item.documentId" @click="answer(item, true)">
              기억났어요
            </button>
            <button type="button" class="again" :disabled="busyId === item.documentId" @click="answer(item, false)">
              헷갈려요
            </button>
          </div>
        </li>
      </ul>

      <!-- 다 끝났거나 처음부터 없을 때 -->
      <section v-else-if="!errorMessage" class="empty">
        <div class="empty-icon">✓</div>
        <h2>{{ doneCount ? '오늘 복습을 모두 마쳤어요!' : '오늘 복습할 자료가 없어요' }}</h2>
        <p>자료 상세 화면에서 "복습 목록에 추가"를 누르면 여기에 나타나요.</p>
        <button class="back-button" @click="goBack">대시보드로</button>
      </section>
    </template>
  </main>
</template>

<style scoped>
.review-page {
  max-width: 900px;
  margin: 0 auto;
  padding: 40px 24px;
  color: #242238;
}

.page-header h1 {
  margin: 18px 0 6px;
  font-size: 28px;
}

.sub,
.message,
.progress {
  color: #777286;
  font-size: 14px;
}

.back-button {
  border: 1px solid #dedbe8;
  background: white;
  color: #514b66;
  padding: 10px 14px;
  border-radius: 8px;
  cursor: pointer;
}

.error-message {
  color: #d12f45;
}

.notice {
  padding: 10px 14px;
  border-radius: 8px;
  background: #eaf6ef;
  color: #2f7a52;
  font-size: 13px;
}

.review-list {
  display: grid;
  gap: 12px;
  margin: 16px 0 0;
  padding: 0;
  list-style: none;
}

/* 복습 카드 */
.review-card {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 20px;
  border: 1px solid #e8e5ef;
  border-radius: 14px;
  background: white;
  box-shadow: 0 5px 20px #2422380a;
}

.card-main {
  display: grid;
  gap: 6px;
  min-width: 0;
  flex: 1;
}

.card-main small {
  color: #8f8ca3;
  font-size: 12px;
}

/* 제목: 누르면 상세 화면 */
.title {
  padding: 0;
  border: 0;
  background: none;
  color: #242238;
  font-size: 16px;
  font-weight: 700;
  text-align: left;
  overflow-wrap: anywhere;
  cursor: pointer;
}

.title:hover {
  color: #6550db;
}

/* 오늘 / N일 밀림 */
.badge {
  justify-self: start;
  padding: 2px 8px;
  border-radius: 10px;
  background: #f0edff;
  color: #6550db;
  font-size: 11px;
  font-weight: 700;
}

.badge.late {
  background: #fff1e3;
  color: #c06d16;
}

.card-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.card-actions button {
  padding: 9px 13px;
  border-radius: 8px;
  font-size: 13px;
  cursor: pointer;
}

.open {
  border: 1px solid #dedbe8;
  background: white;
  color: #514b66;
}

.good,
.again {
  border: 0;
  color: white;
}

.good {
  background: #3f9d6b;
}

.again {
  background: #e0913a;
}

.card-actions button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 빈 화면 */
.empty {
  margin-top: 30px;
  padding: 40px 20px;
  border: 1px dashed #dedbe8;
  border-radius: 16px;
  text-align: center;
  color: #777286;
}

.empty-icon {
  width: 48px;
  height: 48px;
  margin: 0 auto 10px;
  border-radius: 50%;
  background: #eaf6ef;
  color: #3f9d6b;
  font-size: 22px;
  line-height: 48px;
}

.empty h2 {
  color: #242238;
  font-size: 18px;
}
</style>
