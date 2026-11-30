<script setup>
// 자료 상세의 AI 요약 패널: 요약 만들기, 추천 태그 추가, 내용이 바뀌면 "다시 만들기" 안내
import { ref, computed, watch } from 'vue'
import { getAiSummary, generateAiSummary } from '@/api/ai'
import SkeletonBlock from '@/components/SkeletonBlock.vue'

const props = defineProps({
  // 자료 ID
  documentId: { type: [Number, String], required: true },
  // 자료에 이미 붙은 태그 (추천 목록에서 빼기 위해)
  attachedTags: { type: Array, default: () => [] },
  // 자료가 수정될 때마다 바뀌는 값 (바뀌면 "오래된 요약"인지 다시 확인)
  version: { type: String, default: '' },
})

// 추천 태그 칩을 누르면 부모(상세 화면)에게 알림 → 부모가 자료에 태그 추가
const emit = defineEmits(['add-tag'])

// 서버에서 받은 요약 상태 (불러오기 전 null)
const data = ref(null)
// 요약 만드는 중
const isGenerating = ref(false)
// 에러 메시지 (한도 초과 등)
const errorMessage = ref('')

// 추천 태그 중 아직 안 붙은 것 (방금 추가한 태그가 바로 사라지게 화면에서도 한 번 더 거름)
const suggestions = computed(() => {
  const attached = new Set(props.attachedTags.map((tag) => tag.toLowerCase()))
  return (data.value?.suggestedTags || []).filter((tag) => !attached.has(tag.toLowerCase()))
})

// 저장된 요약 불러오기
async function load() {
  errorMessage.value = ''
  try {
    data.value = await getAiSummary(props.documentId)
  } catch (error) {
    // 요약을 못 불러와도 자료는 보여야 하므로 패널만 숨김
    data.value = null
    console.error('AI 요약 조회 오류:', error)
  }
}

// 요약 만들기 / 다시 만들기
async function generate() {
  isGenerating.value = true
  errorMessage.value = ''
  try {
    data.value = await generateAiSummary(props.documentId)
  } catch (error) {
    errorMessage.value = error.message || 'AI 요약을 만들지 못했어요.'
  } finally {
    isGenerating.value = false
  }
}

// 추천 태그 추가 (실제 저장은 부모가 하고, 저장되면 attachedTags가 바뀌어 칩이 사라짐)
function addTag(tag) {
  emit('add-tag', tag)
}

// 만든 시각 표시
function formatDate(value) {
  return value ? new Date(value).toLocaleString('ko-KR') : ''
}

// 자료가 바뀌거나(다른 자료로 이동·수정) 처음 열릴 때 불러옴
watch(() => [props.documentId, props.version], load, { immediate: true })
</script>

<template>
  <!-- 서버에 AI가 설정되지 않았으면(enabled=false) 패널 자체를 숨김 -->
  <section v-if="data?.enabled" class="ai-panel" :aria-busy="isGenerating">
    <header class="ai-header">
      <strong><span class="ai-mark" aria-hidden="true">✦</span> AI 요약</strong>
      <button v-if="data.summary" type="button" class="link-button" :disabled="isGenerating" @click="generate">
        {{ isGenerating ? '만드는 중...' : '다시 만들기' }}
      </button>
    </header>

    <!-- 만드는 중: 스켈레톤 -->
    <SkeletonBlock v-if="isGenerating" :heading="false" :lines="3" />

    <!-- 요약이 있을 때 -->
    <template v-else-if="data.summary">
      <!-- 요약을 만든 뒤 제목·본문·링크가 바뀌었으면 안내 -->
      <p v-if="data.stale" class="stale-notice">자료 내용이 바뀌었어요. "다시 만들기"로 새로 요약할 수 있어요.</p>
      <!-- 글자로만 보여 줌 (AI가 만든 글을 HTML로 넣지 않음) -->
      <p class="summary">{{ data.summary }}</p>

      <div v-if="suggestions.length" class="suggestions">
        <span class="suggestions-label">추천 태그</span>
        <button v-for="tag in suggestions" :key="tag" type="button" class="suggestion-chip"
          :aria-label="`${tag} 태그 추가`" @click="addTag(tag)">
          + #{{ tag }}
        </button>
      </div>

      <small class="meta">{{ formatDate(data.generatedAt) }} · {{ data.model }}</small>
    </template>

    <!-- 아직 없을 때 -->
    <div v-else class="empty">
      <p>제목·메모·보관한 링크 본문을 읽고 세 문장 요약과 태그를 추천해 드려요.</p>
      <button type="button" class="generate-button" @click="generate">✦ AI로 요약하고 태그 추천받기</button>
      <small class="meta">Google Gemini 무료 등급을 써요. 보낸 내용이 Google 서비스 개선에 쓰일 수 있어요.</small>
    </div>

    <p v-if="errorMessage" class="error" role="alert">{{ errorMessage }}</p>
  </section>
</template>

<style scoped>
.ai-panel {
  display: grid;
  gap: 10px;
  margin: 20px 0;
  padding: 16px 18px;
  border: 1px solid #e3ddfa;
  border-radius: 12px;
  background: linear-gradient(180deg, #faf8ff 0%, #ffffff 100%);
}

.ai-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 14px;
}

.ai-mark {
  color: #7865df;
}

.summary {
  margin: 0;
  color: #3b3752;
  font-size: 14px;
  line-height: 1.8;
  white-space: pre-line;
}

.stale-notice {
  margin: 0;
  padding: 8px 12px;
  border-radius: 8px;
  background: #fff6e5;
  color: #9a6510;
  font-size: 12px;
}

.suggestions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.suggestions-label {
  margin-right: 2px;
  color: #8f8ca3;
  font-size: 12px;
}

/* 추천 태그 칩: 점선 테두리 = "아직 안 붙은 제안" */
.suggestion-chip {
  padding: 4px 10px;
  border: 1px dashed #c9c0f5;
  border-radius: 20px;
  background: white;
  color: #6550db;
  font-size: 12px;
  cursor: pointer;
}

.suggestion-chip:hover:not(:disabled) {
  border-style: solid;
  background: #f0edff;
}

.empty {
  display: grid;
  justify-items: start;
  gap: 8px;
}

.empty p {
  margin: 0;
  color: #66617a;
  font-size: 13px;
}

.generate-button {
  height: 36px;
  padding: 0 14px;
  border: 0;
  border-radius: 8px;
  background: #7256c9;
  color: white;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.generate-button:hover {
  background: #6347bb;
}

.link-button {
  padding: 0;
  border: 0;
  background: none;
  color: #6550db;
  font-size: 12px;
  cursor: pointer;
}

.meta {
  color: #a19db3;
  font-size: 11px;
}

.error {
  margin: 0;
  color: #d12f45;
  font-size: 13px;
}

button:disabled {
  opacity: .6;
  cursor: not-allowed;
}
</style>
