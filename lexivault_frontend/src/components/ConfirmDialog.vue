<script setup>
// 확인 모달 (App.vue에 한 번만 둠, confirmDialog()로 엶)
import { ref, watch, nextTick } from 'vue'
import { confirmState, answerConfirm } from '@/composables/useConfirm'

// 취소·확인 버튼 (포커스 이동용)
const cancelButton = ref(null)
const confirmButton = ref(null)
// 모달을 열기 전에 포커스가 있던 요소 (닫을 때 돌려줌 → 키보드 사용자가 위치를 잃지 않게)
let previousFocus = null

watch(
  () => confirmState.open,
  async (open) => {
    if (open) {
      previousFocus = document.activeElement
      await nextTick()
      // 위험한 동작은 실수로 Enter를 눌러도 지워지지 않게 "취소"에 먼저 포커스
      ;(confirmState.danger ? cancelButton.value : confirmButton.value)?.focus()
    } else if (previousFocus) {
      previousFocus.focus?.()
      previousFocus = null
    }
  },
)

// 키보드: Esc = 취소, Tab은 두 버튼 안에서만 돌게(포커스 가두기)
function onKeydown(event) {
  if (event.key === 'Escape') {
    event.preventDefault()
    answerConfirm(false)
  } else if (event.key === 'Tab') {
    event.preventDefault()
    const next = document.activeElement === cancelButton.value ? confirmButton.value : cancelButton.value
    next?.focus()
  }
}
</script>

<template>
  <Transition name="dialog">
    <!-- 바깥(어두운 배경)을 누르면 취소 -->
    <div v-if="confirmState.open" class="dialog-backdrop" @click.self="answerConfirm(false)" @keydown="onKeydown">
      <!-- role="alertdialog": 사용자의 응답이 필요한 창이라고 스크린리더에 알림 -->
      <div class="dialog" role="alertdialog" aria-modal="true" aria-labelledby="confirm-title"
        :aria-describedby="confirmState.message ? 'confirm-message' : undefined">
        <h2 id="confirm-title">{{ confirmState.title }}</h2>
        <p v-if="confirmState.message" id="confirm-message">{{ confirmState.message }}</p>
        <div class="dialog-actions">
          <button ref="cancelButton" type="button" class="cancel" @click="answerConfirm(false)">
            {{ confirmState.cancelText }}
          </button>
          <button ref="confirmButton" type="button" class="confirm" :class="{ danger: confirmState.danger }"
            @click="answerConfirm(true)">
            {{ confirmState.confirmText }}
          </button>
        </div>
      </div>
    </div>
  </Transition>
</template>

<style scoped>
.dialog-backdrop {
  position: fixed;
  inset: 0;
  z-index: 900;
  display: grid;
  place-items: center;
  padding: 20px;
  background: #1c1b2c66;
}

.dialog {
  width: min(400px, 100%);
  padding: 24px;
  border-radius: 16px;
  background: white;
  box-shadow: 0 20px 50px #1c1b2c40;
}

.dialog h2 {
  margin: 0 0 8px;
  color: #242238;
  font-size: 18px;
}

.dialog p {
  margin: 0;
  color: #66617a;
  font-size: 14px;
  line-height: 1.6;
  /* 메시지 속 \n 줄바꿈을 그대로 보여 줌 */
  white-space: pre-line;
}

.dialog-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 22px;
}

.dialog-actions button {
  min-width: 76px;
  height: 38px;
  padding: 0 16px;
  border-radius: 9px;
  font-size: 14px;
  font-weight: 600;
}

.cancel {
  border: 1px solid #e1deeb;
  background: white;
  color: #514b66;
}

.cancel:hover {
  background: #f6f5fa;
}

.confirm {
  border: 0;
  background: #7256c9;
  color: white;
}

.confirm:hover {
  background: #6347bb;
}

.confirm.danger {
  background: #d64545;
}

.confirm.danger:hover {
  background: #c23a3a;
}

.dialog-actions button:focus-visible {
  outline: 3px solid #7865df55;
  outline-offset: 2px;
}

/* 열릴 때 살짝 커지며 나타남 */
.dialog-enter-active,
.dialog-leave-active {
  transition: opacity .15s ease;
}

.dialog-enter-active .dialog {
  transition: transform .15s ease;
}

.dialog-enter-from,
.dialog-leave-to {
  opacity: 0;
}

.dialog-enter-from .dialog {
  transform: scale(.96);
}

@media (prefers-reduced-motion: reduce) {
  .dialog-enter-active,
  .dialog-leave-active,
  .dialog-enter-active .dialog {
    transition: none;
  }
}
</style>
