<script setup>
// 스켈레톤 로딩: 내용이 올 자리를 회색 틀로 먼저 보여 줌 ("불러오는 중..." 글자보다 화면이 덜 튐)
defineProps({
  // 줄 수 (마지막 줄은 짧게)
  lines: { type: Number, default: 3 },
  // 맨 위에 제목처럼 굵은 줄을 둘지
  heading: { type: Boolean, default: true },
})
</script>

<template>
  <!-- aria-hidden: 의미 없는 회색 틀이라 스크린리더는 건너뜀 (대신 부모에서 aria-busy로 알림) -->
  <div class="skeleton" aria-hidden="true">
    <span v-if="heading" class="bar heading" />
    <span v-for="n in lines" :key="n" class="bar" :class="{ short: n === lines }" />
  </div>
</template>

<style scoped>
.skeleton {
  display: grid;
  gap: 10px;
}

.bar {
  display: block;
  height: 12px;
  border-radius: 6px;
  /* 밝은 띠가 왼쪽에서 오른쪽으로 지나가는 효과 */
  background: linear-gradient(90deg, #eeecf5 25%, #f7f6fb 50%, #eeecf5 75%);
  background-size: 200% 100%;
  animation: shimmer 1.4s ease-in-out infinite;
}

.heading {
  width: 60%;
  height: 20px;
  margin-bottom: 6px;
}

.short {
  width: 45%;
}

@keyframes shimmer {
  from {
    background-position: 200% 0;
  }

  to {
    background-position: -200% 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .bar {
    animation: none;
  }
}
</style>
