<script setup>
// 링크 자료의 미리보기 카드 + 보관한 본문
// 저장 직후에는 서버가 백그라운드에서 가져오는 중(PENDING)이라 잠시 기다렸다 다시 확인함
import { ref, computed, watch, onBeforeUnmount } from 'vue'
import { getArchive, refetchArchive } from '@/api/documents'

const props = defineProps({
  // 자료 ID
  documentId: { type: [Number, String], required: true },
  // 자료의 링크 주소 (바뀌면 다시 불러옴)
  sourceUrl: { type: String, required: true },
})

// 보관본 (불러오기 전 null)
const archive = ref(null)
// 다시 가져오는 중인지
const isRefetching = ref(false)
// 보관한 본문 펼침 여부
const showBody = ref(false)
// 대표 이미지 로딩 실패 (깨진 이미지면 숨김)
const imageFailed = ref(false)
// PENDING일 때 다시 확인하는 타이머와 횟수
let pollTimer = null
let pollCount = 0

// 미리보기로 보여 줄 게 있는지
const hasPreview = computed(() => archive.value?.status === 'SUCCESS')
// 링크의 도메인 (미리보기가 없을 때 표시)
const domain = computed(() => {
  try {
    return new URL(props.sourceUrl).hostname.replace(/^www\./, '')
  } catch {
    return props.sourceUrl
  }
})

// 보관본 불러오기 (가져오는 중이면 2초 뒤 다시, 최대 10번)
async function load() {
  clearTimeout(pollTimer)
  try {
    archive.value = await getArchive(props.documentId)
  } catch (error) {
    console.error('링크 보관본 조회 오류:', error)
    return
  }
  if (archive.value.status === 'PENDING' && pollCount < 10) {
    pollCount += 1
    pollTimer = setTimeout(load, 2000)
  }
}

// 지금 바로 다시 가져오기
async function refetch() {
  isRefetching.value = true
  try {
    archive.value = await refetchArchive(props.documentId)
    imageFailed.value = false
  } catch (error) {
    archive.value = { ...archive.value, status: 'FAILED', errorMessage: error.message }
  } finally {
    isRefetching.value = false
  }
}

// 가져온 시각 표시
function formatDate(value) {
  return value ? new Date(value).toLocaleString('ko-KR') : ''
}

// 자료나 주소가 바뀌면 처음부터 다시
watch(
  () => [props.documentId, props.sourceUrl],
  () => {
    pollCount = 0
    showBody.value = false
    imageFailed.value = false
    load()
  },
  { immediate: true },
)

onBeforeUnmount(() => clearTimeout(pollTimer))
</script>

<template>
  <section class="link-preview">
    <!-- 깨진 링크 안내: 원문은 열리지 않지만 보관본이 있으면 그걸로 볼 수 있음 -->
    <p v-if="archive?.broken" class="broken-notice" role="status">
      원문 링크가 열리지 않아요 ({{ archive.checkMessage }}).
      <template v-if="archive.bodyText">아래 "보관한 본문 보기"로 저장할 때의 내용을 볼 수 있어요.</template>
    </p>

    <!-- 미리보기 카드 (누르면 원문 새 탭) -->
    <a class="preview-card" :href="sourceUrl" target="_blank" rel="noopener noreferrer">
      <img v-if="hasPreview && archive.imageUrl && !imageFailed" class="preview-image" :src="archive.imageUrl"
        alt="" loading="lazy" referrerpolicy="no-referrer" @error="imageFailed = true" />
      <div class="preview-text">
        <span class="preview-site">{{ (hasPreview && archive.siteName) || domain }}</span>
        <strong>{{ (hasPreview && archive.title) || sourceUrl }}</strong>
        <p v-if="hasPreview && archive.description">{{ archive.description }}</p>
      </div>
    </a>

    <!-- 상태 줄 -->
    <div class="preview-status">
      <span v-if="!archive">불러오는 중...</span>
      <span v-else-if="archive.status === 'PENDING'">페이지를 가져오는 중이에요...</span>
      <span v-else-if="archive.status === 'FAILED'" class="failed">가져오지 못했어요: {{ archive.errorMessage }}</span>
      <span v-else-if="archive.status === 'NONE'">아직 보관본이 없어요.</span>
      <span v-else>
        {{ formatDate(archive.fetchedAt) }}에 보관함
        <!-- 마지막 확인 정보 (깨진 링크가 아닌데 최근 실패가 있으면 이유도) -->
        <template v-if="archive.lastCheckedAt"> · {{ formatDate(archive.lastCheckedAt) }} 확인</template>
        <template v-if="!archive.broken && archive.checkMessage"> ({{ archive.checkMessage }})</template>
      </span>

      <button v-if="archive?.status === 'SUCCESS' && archive.bodyText" type="button" class="link-button"
        @click="showBody = !showBody">
        {{ showBody ? '보관한 본문 접기' : '보관한 본문 보기' }}
      </button>
      <button v-if="archive && archive.status !== 'PENDING'" type="button" class="link-button" :disabled="isRefetching"
        @click="refetch">
        {{ isRefetching ? '가져오는 중...' : archive.status === 'SUCCESS' ? '다시 가져오기' : '지금 가져오기' }}
      </button>
    </div>

    <!-- 보관한 본문 (원문이 사라져도 볼 수 있음, 글자만 보여 주므로 v-html 아님) -->
    <div v-if="showBody" class="archived-body">{{ archive.bodyText }}</div>
  </section>
</template>

<style scoped>
.link-preview {
  margin: 6px 0 18px;
}

.broken-notice {
  margin: 0 0 10px;
  padding: 10px 14px;
  border-radius: 10px;
  background: #fdecec;
  color: #a93226;
  font-size: 13px;
  line-height: 1.6;
}

.preview-card {
  display: flex;
  overflow: hidden;
  border: 1px solid #e8e5ef;
  border-radius: 12px;
  color: inherit;
  text-decoration: none;
  transition: border-color .2s;
}

.preview-card:hover {
  border-color: #c9c0f5;
}

.preview-image {
  flex-shrink: 0;
  width: 180px;
  max-height: 130px;
  object-fit: cover;
  background: #f4f2fa;
}

.preview-text {
  display: grid;
  align-content: center;
  gap: 4px;
  min-width: 0;
  padding: 14px 16px;
}

.preview-site {
  color: #8f8ca3;
  font-size: 12px;
}

.preview-text strong {
  overflow: hidden;
  font-size: 15px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.preview-text p {
  display: -webkit-box;
  margin: 0;
  overflow: hidden;
  color: #66617a;
  font-size: 13px;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.preview-status {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 12px;
  margin-top: 8px;
  color: #8f8ca3;
  font-size: 12px;
}

.preview-status .failed {
  color: #c0533f;
}

.link-button {
  padding: 0;
  border: 0;
  background: none;
  color: #6550db;
  font-size: 12px;
  cursor: pointer;
}

.link-button:disabled {
  opacity: .6;
  cursor: not-allowed;
}

.archived-body {
  max-height: 420px;
  margin-top: 10px;
  padding: 14px 16px;
  overflow-y: auto;
  border-radius: 10px;
  background: #faf9fd;
  color: #4b4760;
  font-size: 14px;
  line-height: 1.8;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

/* 좁은 화면: 이미지를 위로 */
@media (max-width: 560px) {
  .preview-card {
    flex-direction: column;
  }

  .preview-image {
    width: 100%;
    max-height: 180px;
  }
}
</style>
