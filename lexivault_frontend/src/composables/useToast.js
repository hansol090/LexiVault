// 토스트 알림: "저장했어요" 같은 짧은 안내를 화면 아래에 잠깐 띄웠다가 자동으로 지움
// 상태를 모듈 안에 하나만 두어서(싱글턴) 어느 화면에서 toast.success()를 불러도 App.vue의 ToastHost 한 곳에 표시됨
import { reactive } from 'vue'

// 지금 떠 있는 토스트 목록
const state = reactive({ items: [] })
// 토스트마다 붙이는 번호 (목록 key·삭제용)
let nextId = 1

// 토스트 띄우기 (duration ms 뒤 자동으로 사라짐)
function show(message, type, duration) {
  const id = nextId++
  state.items.push({ id, message, type })
  // 너무 많이 쌓이지 않게 최근 3개만 유지
  if (state.items.length > 3) state.items.shift()
  setTimeout(() => dismiss(id), duration)
}

// 토스트 지우기 (자동 또는 닫기 버튼)
export function dismissToast(id) {
  dismiss(id)
}

function dismiss(id) {
  const index = state.items.findIndex((item) => item.id === id)
  if (index >= 0) state.items.splice(index, 1)
}

// 화면에서 쓰는 함수 (에러는 읽을 시간이 더 필요해서 길게)
export const toast = {
  success: (message) => show(message, 'success', 2500),
  info: (message) => show(message, 'info', 3000),
  error: (message) => show(message, 'error', 4500),
}

// ToastHost가 목록을 읽기 위한 상태
export const toastState = state
