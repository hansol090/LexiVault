<script setup>
// 태그 여러 개를 입력·삭제하는 공통 입력 컴포넌트 (새 자료 추가 화면, 상세 수정 화면에서 함께 사용)
// 사용 예: <TagInput v-model="form.tags" input-id="tagInput" />
import { ref } from 'vue'

// 부모 화면과 양방향으로 연결되는 태그 배열 (부모의 v-model 값과 자동으로 동기화됨)
const tags = defineModel({ type: Array, default: () => [] })

// 부모에서 받을 설정값
defineProps({
  // 부모의 <label for="..."> 와 연결할 입력칸 id
  inputId: { type: String, default: 'tagInput' },
})

// 서버 검증 규칙(DocumentRequest)과 같은 제한값
const MAX_TAGS = 10
const MAX_LENGTH = 30

// 입력칸에 쓰고 있는 글자
const draft = ref('')
// 제한에 걸렸을 때 보여줄 안내 문구
const warning = ref('')

// 태그 추가 (Enter 키 또는 추가 버튼)
function addTag(event) {
  // 한글 입력 중(조합 중) Enter는 무시 → 마지막 글자가 남거나 태그가 두 번 들어가는 문제 방지
  if (event?.isComposing) return

  // 앞뒤 공백과 맨 앞 # 제거 (예: " #Spring " → "Spring")
  const tag = draft.value.trim().replace(/^#/, '').trim()

  // 비어 있으면 추가하지 않음
  if (!tag) return

  // 개수 제한 확인
  if (tags.value.length >= MAX_TAGS) {
    warning.value = `태그는 최대 ${MAX_TAGS}개까지 붙일 수 있어요.`
    return
  }

  // 대소문자만 다른 같은 태그는 추가하지 않음 (서버와 같은 기준: Spring = spring)
  const alreadyAdded = tags.value.some((item) => item.toLowerCase() === tag.toLowerCase())

  // 새 태그면 배열 끝에 추가 (새 배열을 대입해야 부모에게 변경이 전달됨)
  if (!alreadyAdded) {
    tags.value = [...tags.value, tag]
  }

  // 입력칸과 안내 문구 비우기
  draft.value = ''
  warning.value = ''
}

// 태그 칩을 눌러 삭제
function removeTag(tag) {
  tags.value = tags.value.filter((item) => item !== tag)
  warning.value = ''
}

// 입력칸이 비어 있을 때 Backspace를 누르면 마지막 태그 삭제 (흔히 쓰는 태그 입력 동작)
function removeLastTag() {
  if (!draft.value && tags.value.length) {
    tags.value = tags.value.slice(0, -1)
  }
}
</script>

<template>
  <div class="tag-input">
    <div class="tag-input-row">
      <!-- 태그 입력칸: Enter로 추가, 빈 칸에서 Backspace로 마지막 태그 삭제 -->
      <input
        :id="inputId"
        v-model="draft"
        type="text"
        :maxlength="MAX_LENGTH"
        placeholder="태그 입력 후 Enter"
        @keydown.enter.prevent="addTag"
        @keydown.backspace="removeLastTag"
      />
      <!-- type="button": 폼 제출 버튼으로 동작하지 않도록 -->
      <button type="button" class="add-tag-button" @click="addTag">추가</button>
    </div>

    <!-- 추가된 태그 목록 (칩을 누르면 삭제) -->
    <div v-if="tags.length" class="tag-list">
      <button
        v-for="tag in tags"
        :key="tag"
        type="button"
        class="tag-chip"
        :aria-label="`${tag} 태그 삭제`"
        @click="removeTag(tag)"
      >
        #{{ tag }} <span>×</span>
      </button>
    </div>

    <!-- 안내 문구: 제한에 걸리면 경고, 아니면 현재 개수 -->
    <p class="tag-hint" :class="{ warning }">
      {{ warning || `${tags.length} / ${MAX_TAGS}개 · 태그 칩을 누르면 삭제돼요` }}
    </p>
  </div>
</template>

<style scoped>
/* 입력칸과 추가 버튼을 가로로 배치 */
.tag-input-row {
  display: flex;
  gap: 8px;
}

/* 태그 입력칸 (새 자료 추가 화면의 입력칸과 같은 모양) */
.tag-input-row input {
  flex: 1;
  min-width: 0;
  padding: 12px 13px;
  border: 1px solid #e7e5ef;
  border-radius: 8px;
  outline: none;
  background: #fff;
  color: #35324b;
  font-size: 12px;
  transition: border-color 0.2s;
}

/* 입력칸에 포커스가 가면 보라색 테두리 */
.tag-input-row input:focus {
  border-color: #8877e8;
  box-shadow: 0 0 0 3px #8877e814;
}

/* 추가 버튼 */
.add-tag-button {
  padding: 0 17px;
  border: 1px solid #e3defe;
  border-radius: 8px;
  background: #f8f6ff;
  color: #6d59d7;
  font-size: 12px;
}

/* 태그 칩들을 줄바꿈 가능한 가로 목록으로 */
.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  margin-top: 12px;
}

/* 태그 칩 하나 */
.tag-chip {
  padding: 6px 9px;
  border: 1px solid #e6e1ff;
  border-radius: 20px;
  background: #f5f2ff;
  color: #6d59d7;
  font-size: 11px;
}

/* 칩 안의 × 표시 */
.tag-chip span {
  margin-left: 5px;
  color: #9b8ce7;
}

/* 개수·안내 문구 */
.tag-hint {
  margin: 8px 0 0;
  color: #9996aa;
  font-size: 10px;
}

/* 제한에 걸렸을 때는 빨간색 */
.tag-hint.warning {
  color: #c94d60;
}
</style>
