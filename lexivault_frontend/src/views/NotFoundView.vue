<script setup>
// 404 화면: 없는 주소, 또는 없거나 남의 자료에 들어왔을 때
import { useRouter } from 'vue-router'

defineProps({
  // 화면에 보여 줄 설명 (자료 상세에서 쓸 때 바꿔 넣음)
  message: { type: String, default: '주소가 바뀌었거나 삭제된 페이지일 수 있어요.' },
})

const router = useRouter()
</script>

<template>
  <section class="not-found">
    <p class="code">404</p>
    <h1>페이지를 찾을 수 없어요</h1>
    <p class="message">{{ message }}</p>
    <div class="actions">
      <button type="button" class="secondary" @click="router.back()">이전 화면</button>
      <button type="button" class="primary" @click="router.push('/')">대시보드로</button>
    </div>
  </section>
</template>

<style scoped>
.not-found {
  display: grid;
  justify-items: center;
  align-content: center;
  min-height: 70vh;
  padding: 40px 24px;
  color: #242238;
  text-align: center;
}

.code {
  margin: 0;
  color: #d9d3f5;
  font-size: 72px;
  font-weight: 800;
  line-height: 1;
}

h1 {
  margin: 14px 0 8px;
  font-size: 22px;
}

.message {
  margin: 0;
  color: #777286;
  font-size: 14px;
}

.actions {
  display: flex;
  gap: 8px;
  margin-top: 24px;
}

.actions button {
  height: 40px;
  padding: 0 18px;
  border-radius: 9px;
  font-size: 14px;
  font-weight: 600;
}

.primary {
  border: 0;
  background: #7256c9;
  color: white;
}

.secondary {
  border: 1px solid #e1deeb;
  background: white;
  color: #514b66;
}
</style>
