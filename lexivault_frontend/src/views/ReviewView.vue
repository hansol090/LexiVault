<script setup>
// 복습 화면 (/reviews): 위에는 오늘 복습할 자료, 아래에는 예정된 복습 (등록한 복습을 언제든 볼 수 있음)
// - 오늘 할 자료: 기억났어요/헷갈려요 → 카드가 "✓ 복습 완료 · 다음 복습 ○○"으로 바뀜
// - 예정된 자료: 내용 보기만 (단계·날짜는 그대로 → 간격 반복 효과 유지)
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getAllReviews, submitReviewResult, stopReview } from '@/api/reviews'
import { nextReviewText, dueLabel } from '@/utils/reviewDate'
import { goBackOr } from '@/utils/navigation'
import { toast } from '@/composables/useToast'
import { confirmDialog } from '@/composables/useConfirm'
import SkeletonBlock from '@/components/SkeletonBlock.vue'

const router = useRouter()

// 복습 전체 목록 (서버 응답의 items + 화면에서만 쓰는 completed 값)
const items = ref([])
// 마지막 단계 번호 (단계 점 개수)
const maxStep = ref(5)
// 처음 불러오는 중인지
const isLoading = ref(true)
// 요청 중인 자료 ID (그 카드의 버튼만 막음)
const busyId = ref(null)
const errorMessage = ref('')

// 오늘 복습할 자료 (이번에 완료한 것도 화면을 떠나기 전까지는 이 구역에 "복습 완료"로 남음)
const dueItems = computed(() => items.value.filter((item) => item.due))
// 예정된 복습 (다음 복습일 순, 서버가 이미 정렬해서 줌)
const upcomingItems = computed(() => items.value.filter((item) => !item.due))
// 오늘 남은 복습 수 (완료하지 않은 것)
const remainingCount = computed(() => dueItems.value.filter((item) => !item.completed).length)

// 전체 목록 불러오기
async function loadReviews() {
  isLoading.value = true
  errorMessage.value = ''
  try {
    const data = await getAllReviews()
    items.value = data.items.map((item) => ({ ...item, completed: null }))
    maxStep.value = data.maxStep
  } catch (error) {
    errorMessage.value = error.message || '복습 목록을 불러오지 못했습니다.'
  } finally {
    isLoading.value = false
  }
}

// 복습 결과 보내기 → 카드는 그 자리에서 "복습 완료"로 바뀜
async function answer(item, remembered) {
  busyId.value = item.documentId
  try {
    const result = await submitReviewResult(item.documentId, remembered)
    // 완료 정보 기록 (다음 복습일·단계)
    item.completed = { nextReviewOn: result.nextReviewOn }
    item.step = result.step
    toast.success(`✓ 복습 완료! 다음 복습은 ${nextReviewText(result.nextReviewOn)}`)
  } catch (error) {
    toast.error(error.message || '복습 결과를 저장하지 못했습니다.')
  } finally {
    busyId.value = null
  }
}

// 복습 중단 (확인 후 목록에서 빠짐)
async function stop(item) {
  const confirmed = await confirmDialog({
    title: '복습을 중단할까요?',
    message: `"${item.title}"의 복습 단계가 사라져요. 다시 추가하면 처음부터 시작해요.`,
    confirmText: '중단',
    danger: true,
  })
  if (!confirmed) return
  busyId.value = item.documentId
  try {
    await stopReview(item.documentId)
    items.value = items.value.filter((i) => i.documentId !== item.documentId)
    toast.success('복습 목록에서 뺐어요.')
  } catch (error) {
    toast.error(error.message || '복습을 중단하지 못했습니다.')
  } finally {
    busyId.value = null
  }
}

// 자료 내용 보기
function openDocument(id) {
  router.push(`/documents/${id}`)
}

// 대시보드로 돌아가기
function goBack() {
  goBackOr(router, '/')
}

onMounted(loadReviews)
</script>

<template>
  <main class="review-page">
    <header class="page-header">
      <button class="back-button" @click="goBack">← 대시보드</button>
      <h1>복습</h1>
      <p class="sub">제목을 보고 내용을 떠올려 보세요. 기억나면 간격이 1 → 3 → 7 → 14 → 30 → 60일로 늘고, 헷갈리면 내일 다시 나와요.</p>
    </header>

    <!-- 불러오는 중: 카드 모양 스켈레톤 -->
    <div v-if="isLoading" class="review-list" aria-busy="true" aria-label="복습 목록을 불러오는 중">
      <div v-for="n in 3" :key="n" class="review-card">
        <SkeletonBlock :lines="1" />
      </div>
    </div>

    <p v-else-if="errorMessage" class="error-message" role="alert">{{ errorMessage }}</p>

    <!-- 등록한 복습이 하나도 없을 때 -->
    <section v-else-if="!items.length" class="empty">
      <div class="empty-icon">↻</div>
      <h2>복습 목록이 비어 있어요</h2>
      <p>자료 상세 화면에서 "복습 목록에 추가"를 누르면 여기에 나타나요.</p>
      <button class="back-button" @click="goBack">대시보드로</button>
    </section>

    <template v-else>
      <!-- ===== 오늘 복습 ===== -->
      <section class="review-section" aria-labelledby="due-title">
        <h2 id="due-title">
          오늘 복습 <span class="count">{{ dueItems.length }}</span>
          <small v-if="dueItems.length">남은 복습 {{ remainingCount }}개</small>
        </h2>

        <p v-if="!dueItems.length" class="section-empty">오늘 복습할 자료가 없어요. 아래 예정된 복습은 언제든 내용을 볼 수 있어요.</p>
        <p v-else-if="!remainingCount" class="section-done">✓ 오늘 복습을 모두 마쳤어요!</p>

        <ul v-if="dueItems.length" class="review-list">
          <li v-for="item in dueItems" :key="item.documentId" class="review-card" :class="{ completed: item.completed }">
            <div class="card-main">
              <!-- 완료 전: 밀린 날 / 오늘, 완료 후: 복습 완료 -->
              <span v-if="item.completed" class="badge done">✓ 복습 완료</span>
              <span v-else class="badge" :class="{ late: item.overdueDays > 0 }">
                {{ dueLabel(item.nextReviewOn, item.overdueDays) }}
              </span>
              <button type="button" class="title" @click="openDocument(item.documentId)">{{ item.title }}</button>
              <!-- 단계 점: 지나온 단계는 채워서 -->
              <span class="steps" :aria-label="`${maxStep}단계 중 ${item.step}단계`">
                <span v-for="n in maxStep" :key="n" class="step-dot" :class="{ filled: n <= item.step }" />
                <small v-if="item.completed">다음 복습 {{ nextReviewText(item.completed.nextReviewOn) }}</small>
                <small v-else>{{ item.step }} / {{ maxStep }}단계</small>
              </span>
            </div>
            <div class="card-actions">
              <button type="button" class="open" @click="openDocument(item.documentId)">내용 보기</button>
              <template v-if="!item.completed">
                <button type="button" class="good" :disabled="busyId === item.documentId" @click="answer(item, true)">
                  기억났어요
                </button>
                <button type="button" class="again" :disabled="busyId === item.documentId" @click="answer(item, false)">
                  헷갈려요
                </button>
              </template>
              <button type="button" class="stop" :disabled="busyId === item.documentId" @click="stop(item)">중단</button>
            </div>
          </li>
        </ul>
      </section>

      <!-- ===== 예정된 복습 ===== -->
      <section class="review-section" aria-labelledby="upcoming-title">
        <h2 id="upcoming-title">예정된 복습 <span class="count">{{ upcomingItems.length }}</span></h2>
        <p v-if="!upcomingItems.length" class="section-empty">예정된 복습이 없어요.</p>

        <ul v-else class="review-list">
          <li v-for="item in upcomingItems" :key="item.documentId" class="review-card upcoming">
            <div class="card-main">
              <span class="badge upcoming-badge">{{ dueLabel(item.nextReviewOn, item.overdueDays) }}</span>
              <button type="button" class="title" @click="openDocument(item.documentId)">{{ item.title }}</button>
              <span class="steps" :aria-label="`${maxStep}단계 중 ${item.step}단계`">
                <span v-for="n in maxStep" :key="n" class="step-dot" :class="{ filled: n <= item.step }" />
                <small>{{ item.step }} / {{ maxStep }}단계</small>
              </span>
            </div>
            <!-- 예정된 복습은 결과 버튼 없음 (복습일 전에 단계를 올리지 않음) -->
            <div class="card-actions">
              <button type="button" class="open" @click="openDocument(item.documentId)">내용 보기</button>
              <button type="button" class="stop" :disabled="busyId === item.documentId" @click="stop(item)">중단</button>
            </div>
          </li>
        </ul>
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

.sub {
  color: #777286;
  font-size: 14px;
  line-height: 1.6;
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

/* 구역 */
.review-section {
  margin-top: 28px;
}

.review-section h2 {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin: 0 0 12px;
  font-size: 18px;
}

.review-section h2 small {
  margin-left: auto;
  color: #8f8ca3;
  font-size: 12px;
  font-weight: 400;
}

.count {
  padding: 1px 8px;
  border-radius: 10px;
  background: #f0edff;
  color: #6550db;
  font-size: 12px;
}

.section-empty,
.section-done {
  margin: 0 0 12px;
  padding: 12px 14px;
  border-radius: 10px;
  background: #faf9fd;
  color: #777286;
  font-size: 13px;
}

.section-done {
  background: #eaf6ef;
  color: #2f7a52;
}

.review-list {
  display: grid;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 카드 */
.review-card {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
  border: 1px solid #e8e5ef;
  border-radius: 14px;
  background: white;
  box-shadow: 0 5px 20px #2422380a;
}

/* 예정된 복습: 한 단계 조용하게 */
.review-card.upcoming {
  background: #fcfcfe;
  box-shadow: none;
}

/* 완료한 카드: 초록 테두리 */
.review-card.completed {
  border-color: #bfe3cf;
  background: #f7fcf9;
}

.card-main {
  display: grid;
  gap: 6px;
  min-width: 0;
  flex: 1;
}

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

.badge.done {
  background: #dff3e7;
  color: #2f7a52;
}

.badge.upcoming-badge {
  background: #f1f0f5;
  color: #77758c;
}

/* 단계 점 */
.steps {
  display: flex;
  align-items: center;
  gap: 4px;
}

.step-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #e2dff0;
}

.step-dot.filled {
  background: #7256c9;
}

.steps small {
  margin-left: 6px;
  color: #8f8ca3;
  font-size: 12px;
}

.card-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.card-actions button {
  padding: 8px 12px;
  border-radius: 8px;
  font-size: 13px;
  cursor: pointer;
}

.open,
.stop {
  border: 1px solid #dedbe8;
  background: white;
  color: #514b66;
}

.stop {
  color: #a33a2e;
}

.stop:hover:not(:disabled) {
  border-color: #f3b9b4;
  background: #fdecec;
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
  opacity: .6;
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
  background: #f0edff;
  color: #6550db;
  font-size: 22px;
  line-height: 48px;
}

.empty h2 {
  color: #242238;
  font-size: 18px;
}
</style>
