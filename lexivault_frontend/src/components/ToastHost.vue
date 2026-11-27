<script setup>
// 토스트 표시 영역 (App.vue에 한 번만 둠)
import { toastState, dismissToast } from '@/composables/useToast'

// 종류별 아이콘
const ICONS = { success: '✓', info: 'i', error: '!' }
</script>

<template>
  <!-- aria-live: 스크린리더가 새 토스트를 읽어 줌 (polite = 하던 말을 끝낸 뒤) -->
  <div class="toast-host" aria-live="polite">
    <TransitionGroup name="toast">
      <div v-for="item in toastState.items" :key="item.id" class="toast" :class="item.type"
        :role="item.type === 'error' ? 'alert' : 'status'">
        <span class="toast-icon" aria-hidden="true">{{ ICONS[item.type] }}</span>
        <span class="toast-message">{{ item.message }}</span>
        <button type="button" class="toast-close" aria-label="알림 닫기" @click="dismissToast(item.id)">×</button>
      </div>
    </TransitionGroup>
  </div>
</template>

<style scoped>
/* 화면 아래 가운데 고정 */
.toast-host {
  position: fixed;
  left: 50%;
  bottom: 28px;
  z-index: 1000;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  transform: translateX(-50%);
  pointer-events: none;
}

.toast {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 240px;
  max-width: min(440px, calc(100vw - 32px));
  padding: 11px 12px 11px 14px;
  border-radius: 12px;
  background: #25243a;
  color: white;
  font-size: 14px;
  box-shadow: 0 10px 30px #25243a40;
  pointer-events: auto;
}

.toast-icon {
  display: grid;
  flex-shrink: 0;
  place-items: center;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  font-size: 12px;
  font-weight: 800;
}

.success .toast-icon {
  background: #3f9d6b;
}

.info .toast-icon {
  background: #7865df;
}

.error .toast-icon {
  background: #d64545;
}

.toast-message {
  flex: 1;
  line-height: 1.5;
}

.toast-close {
  flex-shrink: 0;
  width: 24px;
  height: 24px;
  padding: 0;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #b8b5c9;
  font-size: 16px;
}

.toast-close:hover {
  background: #ffffff1a;
  color: white;
}

/* 나타날 때 아래에서 올라오고, 사라질 때 흐려짐 */
.toast-enter-active,
.toast-leave-active {
  transition: opacity .2s ease, transform .2s ease;
}

.toast-enter-from {
  opacity: 0;
  transform: translateY(12px);
}

.toast-leave-to {
  opacity: 0;
}

/* 움직임 줄이기 설정을 켠 사용자에게는 애니메이션 없이 */
@media (prefers-reduced-motion: reduce) {
  .toast-enter-active,
  .toast-leave-active {
    transition: none;
  }
}
</style>
