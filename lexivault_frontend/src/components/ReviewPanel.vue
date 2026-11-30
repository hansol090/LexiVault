<script setup>
// 자료 상세 화면의 복습 패널: 복습 시작·중단, 오늘이면 "기억났어요/헷갈려요" 버튼
import { ref, watch } from 'vue'
import { getReview, startReview, stopReview, submitReviewResult } from '@/api/reviews'
import { formatReviewDate, daysFromToday, nextReviewText, REVIEW_INTERVALS } from '@/utils/reviewDate'
// 확인 모달, 토스트 알림
import { confirmDialog } from '@/composables/useConfirm'
import { toast } from '@/composables/useToast'

// 어떤 자료의 복습 패널인지
const props = defineProps({
  documentId: { type: [Number, String], required: true },
})

// 서버에서 받은 복습 상태 (불러오기 전에는 null)
const review = ref(null)
// 요청 중인지 (중복 클릭 방지)
const isBusy = ref(false)
// 패널 안의 에러 메시지
const errorMessage = ref('')
// 결과를 보낸 직후 보여줄 안내 (예: '다음 복습은 12월 4일 (금)이에요.')
const notice = ref('')

// 복습 상태 불러오기 (실패해도 자료 내용은 보여야 하므로 패널만 숨김)
async function loadReview() {
  notice.value = ''
  try {
    review.value = await getReview(props.documentId)
  } catch (error) {
    review.value = null
    console.error('복습 상태 조회 오류:', error)
  }
}

// 버튼 동작 공통 처리: busy 표시, 에러 메시지, 응답으로 상태 갱신
async function run(action, fallbackMessage) {
  isBusy.value = true
  errorMessage.value = ''
  try {
    return await action()
  } catch (error) {
    errorMessage.value = error.message || fallbackMessage
    return null
  } finally {
    isBusy.value = false
  }
}

// 복습 목록에 넣기
async function start() {
  const result = await run(() => startReview(props.documentId), '복습을 시작하지 못했습니다.')
  if (result) {
    review.value = result
    toast.success('복습 목록에 추가했어요. 첫 복습은 내일이에요.')
  }
}

// 복습 목록에서 빼기
async function stop() {
  const confirmed = await confirmDialog({
    title: '복습을 중단할까요?',
    message: '지금까지 올라간 단계가 사라져요. 다시 추가하면 처음부터 시작해요.',
    confirmText: '중단',
    danger: true,
  })
  if (!confirmed) return
  const done = await run(async () => {
    await stopReview(props.documentId)
    return true
  }, '복습을 중단하지 못했습니다.')
  if (done) {
    review.value = { ...review.value, active: false }
    toast.success('복습 목록에서 뺐어요.')
  }
}

// 오늘 복습 결과 보내기
async function answer(remembered) {
  const result = await run(() => submitReviewResult(props.documentId, remembered), '복습 결과를 저장하지 못했습니다.')
  if (result) {
    review.value = result
    // 기억났어요·헷갈려요 모두 "복습 완료" + 다음 복습일 (복습 화면과 같은 문구)
    notice.value = `✓ 복습 완료! 다음 복습은 ${nextReviewText(result.nextReviewOn)}`
    toast.success(notice.value)
  }
}

// 자료가 바뀌면(다른 자료로 이동) 다시 불러옴
watch(() => props.documentId, loadReview, { immediate: true })
</script>

<template>
  <section v-if="review" class="review-panel" :class="{ due: review.active && review.due }">
    <!-- 복습 목록에 없을 때 -->
    <template v-if="!review.active">
      <div class="review-text">
        <strong>복습</strong>
        <span>복습 목록에 넣으면 1 → 3 → 7 → 14 → 30 → 60일 간격으로 다시 보여 드려요.</span>
      </div>
      <button type="button" class="review-start" :disabled="isBusy" @click="start">＋ 복습 목록에 추가</button>
    </template>

    <!-- 복습 중 -->
    <template v-else>
      <div class="review-text">
        <strong v-if="review.due">오늘 복습할 차례예요</strong>
        <strong v-else>다음 복습: {{ formatReviewDate(review.nextReviewOn) }} · {{ daysFromToday(review.nextReviewOn) }}</strong>
        <!-- 단계 점: 지나온 단계는 채워서 표시 -->
        <span class="review-steps" :aria-label="`${review.maxStep}단계 중 ${review.step}단계`">
          <span v-for="n in review.maxStep" :key="n" class="step-dot" :class="{ filled: n <= review.step }" />
          <small>{{ review.step }} / {{ review.maxStep }}단계 · 지금 간격 {{ REVIEW_INTERVALS[review.step] }}일</small>
        </span>
      </div>

      <div class="review-actions">
        <template v-if="review.due">
          <button type="button" class="answer good" :disabled="isBusy" @click="answer(true)">기억났어요</button>
          <button type="button" class="answer again" :disabled="isBusy" @click="answer(false)">헷갈려요</button>
        </template>
        <button type="button" class="review-stop" :disabled="isBusy" @click="stop">복습 중단</button>
      </div>
    </template>

    <p v-if="notice" class="review-notice" role="status">{{ notice }}</p>
    <p v-if="errorMessage" class="review-error" role="alert">{{ errorMessage }}</p>
  </section>
</template>

<style scoped>
/* 패널 전체 */
.review-panel {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px 18px;
  margin-top: 24px;
  padding: 16px 18px;
  border: 1px solid #e8e5ef;
  border-radius: 12px;
  background: #faf9fd;
}

/* 오늘 복습할 차례면 강조 */
.review-panel.due {
  border-color: #b9a9f3;
  background: #f4f0ff;
}

.review-text {
  display: grid;
  gap: 6px;
  font-size: 14px;
}

.review-text span,
.review-text small {
  color: #777286;
  font-size: 12px;
}

/* 단계 점 */
.review-steps {
  display: flex;
  align-items: center;
  gap: 5px;
}

.step-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: #e2dff0;
}

.step-dot.filled {
  background: #7256c9;
}

.review-steps small {
  margin-left: 6px;
}

.review-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

/* 버튼 공통 */
.review-panel button {
  padding: 9px 14px;
  border-radius: 8px;
  font-size: 13px;
  cursor: pointer;
}

.review-start {
  border: 1px solid #c9c0f5;
  background: white;
  color: #6550db;
}

.answer {
  border: 0;
  color: white;
}

.answer.good {
  background: #3f9d6b;
}

.answer.again {
  background: #e0913a;
}

.review-stop {
  border: 1px solid #dedbe8;
  background: white;
  color: #8f8ca3;
}

.review-panel button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 안내·에러 문구는 패널 전체 너비로 */
.review-notice,
.review-error {
  flex-basis: 100%;
  margin: 0;
  font-size: 13px;
}

.review-notice {
  color: #3f9d6b;
}

.review-error {
  color: #d12f45;
}
</style>
