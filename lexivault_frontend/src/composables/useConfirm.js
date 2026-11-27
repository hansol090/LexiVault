// 확인 모달: 브라우저 기본 confirm() 대신 디자인에 맞춘 확인 창
// 사용법: if (!(await confirmDialog({ title: '삭제할까요?', danger: true }))) return
// confirm()처럼 쓰되, 화면을 멈추지 않고 Promise로 답(true/false)을 돌려줌
import { reactive } from 'vue'

// 모달 상태 (App.vue의 ConfirmDialog 하나가 이 값을 그림)
const state = reactive({
  open: false,
  title: '',
  message: '',
  confirmText: '확인',
  cancelText: '취소',
  // 위험한 동작(삭제 등)이면 확인 버튼을 빨간색으로
  danger: false,
})

// 사용자의 답을 기다리는 Promise의 resolve 함수
let resolver = null

// 확인 창 열기 → 사용자가 고르면 true(확인) / false(취소·Esc·바깥 클릭)
export function confirmDialog(options) {
  // 이미 열린 창이 있으면 취소로 닫고 새로 엶
  if (resolver) resolver(false)
  Object.assign(state, { message: '', confirmText: '확인', cancelText: '취소', danger: false }, options, { open: true })
  return new Promise((resolve) => {
    resolver = resolve
  })
}

// 답하고 닫기 (ConfirmDialog에서 호출)
export function answerConfirm(result) {
  state.open = false
  if (resolver) {
    resolver(result)
    resolver = null
  }
}

// ConfirmDialog가 읽는 상태
export const confirmState = state
