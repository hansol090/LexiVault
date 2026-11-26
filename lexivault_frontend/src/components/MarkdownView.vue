<script setup>
// Markdown 본문을 서식이 적용된 화면으로 보여주는 컴포넌트
import { computed } from 'vue'
import { renderMarkdown } from '@/utils/markdown'

const props = defineProps({
  // 보여줄 Markdown 글
  source: { type: String, default: '' },
  // 글이 비었을 때 보여줄 문구
  emptyText: { type: String, default: '본문이 없습니다.' },
})

// 정화(sanitize)까지 끝난 HTML (글이 바뀔 때만 다시 계산)
const html = computed(() => renderMarkdown(props.source))
</script>

<template>
  <!-- v-html은 XSS 위험이 있어 DOMPurify로 정화한 HTML만 넣음 -->
  <div v-if="html" class="markdown-body" v-html="html"></div>
  <p v-else class="markdown-empty">{{ emptyText }}</p>
</template>

<style scoped>
/* 본문 기본 글자 */
.markdown-body {
  color: #35324b;
  font-size: 15px;
  line-height: 1.8;
  word-break: break-word;
}

/* v-html로 들어온 요소는 scoped 스타일이 바로 적용되지 않아 :deep()으로 지정 */
.markdown-body :deep(h1),
.markdown-body :deep(h2),
.markdown-body :deep(h3) {
  margin: 1.4em 0 0.6em;
  color: #24213a;
  line-height: 1.4;
}

.markdown-body :deep(h1) { font-size: 1.5em; }
.markdown-body :deep(h2) { font-size: 1.3em; }
.markdown-body :deep(h3) { font-size: 1.12em; }

/* 첫 요소 위 여백 제거 */
.markdown-body > :deep(:first-child) {
  margin-top: 0;
}

.markdown-body :deep(p),
.markdown-body :deep(ul),
.markdown-body :deep(ol),
.markdown-body :deep(blockquote),
.markdown-body :deep(pre),
.markdown-body :deep(table) {
  margin: 0 0 1em;
}

.markdown-body :deep(ul),
.markdown-body :deep(ol) {
  padding-left: 1.4em;
}

/* 링크 */
.markdown-body :deep(a) {
  color: #6c5ce7;
  text-decoration: underline;
  text-underline-offset: 2px;
}

/* 인용문 */
.markdown-body :deep(blockquote) {
  padding: 4px 14px;
  border-left: 3px solid #c9c1f5;
  background: #f8f7fd;
  color: #5f5b73;
}

/* 한 줄 코드 */
.markdown-body :deep(code) {
  padding: 2px 6px;
  border-radius: 4px;
  background: #f1eff9;
  font-family: Consolas, 'D2Coding', monospace;
  font-size: 0.9em;
}

/* 코드 블록 */
.markdown-body :deep(pre) {
  padding: 14px 16px;
  border-radius: 8px;
  background: #24213a;
  color: #ece9fb;
  overflow-x: auto;
}

.markdown-body :deep(pre code) {
  padding: 0;
  background: none;
  color: inherit;
}

/* 표 */
.markdown-body :deep(table) {
  border-collapse: collapse;
  width: 100%;
}

.markdown-body :deep(th),
.markdown-body :deep(td) {
  padding: 6px 10px;
  border: 1px solid #e7e5ef;
  text-align: left;
}

.markdown-body :deep(th) {
  background: #f8f7fd;
}

/* 이미지는 화면 너비를 넘지 않게 */
.markdown-body :deep(img) {
  max-width: 100%;
  border-radius: 6px;
}

/* 구분선 */
.markdown-body :deep(hr) {
  margin: 1.5em 0;
  border: 0;
  border-top: 1px solid #e7e5ef;
}

/* 빈 본문 안내 */
.markdown-empty {
  color: #9a96ad;
}
</style>
