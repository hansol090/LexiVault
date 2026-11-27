<script setup>
// "이미 저장한 링크예요" 안내 (저장을 막지는 않고 알려만 줌)
defineProps({
  // { documentId, title }
  duplicate: { type: Object, required: true },
})
</script>

<template>
  <p class="duplicate-notice" role="status">
    이미 저장한 링크예요:
    <!-- 새 탭으로 열어 지금 작성 중인 내용이 사라지지 않게 -->
    <a :href="`/documents/${duplicate.documentId}`" target="_blank" rel="noopener">{{ duplicate.title }}</a>
  </p>
</template>

<style scoped>
.duplicate-notice {
  margin: 8px 0 0;
  padding: 8px 12px;
  border-radius: 8px;
  background: #fff6e5;
  color: #9a6510;
  font-size: 13px;
}

.duplicate-notice a {
  color: #9a6510;
  font-weight: 700;
}
</style>
