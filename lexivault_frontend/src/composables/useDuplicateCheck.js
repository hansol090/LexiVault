// 링크 주소 입력칸을 지켜보다가, 이미 저장한 링크면 알려 주는 컴포저블 (여러 화면에서 재사용)
import { ref, watch, onBeforeUnmount } from 'vue'
import { checkDuplicate } from '@/api/documents'

// urlSource: 주소를 돌려주는 함수 (예: () => form.value.sourceUrl)
// excludeId: 수정 화면이면 자기 자신 ID 또는 ID를 돌려주는 함수 (자기 자신은 중복이 아님)
export function useDuplicateCheck(urlSource, excludeId = null) {
  // 중복 결과 ({ documentId, title } 또는 null)
  const duplicate = ref(null)
  // 입력이 멈출 때까지 기다리는 타이머 (디바운스)
  let timer = null
  // 마지막 요청 번호 (느린 이전 응답이 최신 결과를 덮어쓰지 않게)
  let seq = 0

  watch(
    urlSource,
    (value) => {
      clearTimeout(timer)
      const url = (value || '').trim()
      // http(s) 주소가 아니면 확인하지 않음
      if (!/^https?:\/\/.+\..+/i.test(url)) {
        duplicate.value = null
        return
      }
      // 입력이 0.4초 멈추면 서버에 확인
      timer = setTimeout(async () => {
        const mySeq = ++seq
        try {
          const id = typeof excludeId === 'function' ? excludeId() : excludeId
          const result = await checkDuplicate(url, id)
          if (mySeq === seq) {
            duplicate.value = result.exists ? { documentId: result.documentId, title: result.title } : null
          }
        } catch {
          // 확인 실패는 저장을 막을 이유가 아니므로 조용히 무시
          if (mySeq === seq) duplicate.value = null
        }
      }, 400)
    },
    { immediate: true },
  )

  // 화면을 떠나면 타이머 정리
  onBeforeUnmount(() => clearTimeout(timer))

  return { duplicate }
}
