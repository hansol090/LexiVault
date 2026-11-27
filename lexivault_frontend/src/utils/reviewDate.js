// 복습 날짜 표시용 함수 모음

// 'YYYY-MM-DD' 문자열을 로컬 날짜로 (new Date('2026-12-01')은 UTC로 해석돼 하루 밀릴 수 있어 직접 나눔)
function parseDate(value) {
  const [y, m, d] = value.split('-').map(Number)
  return new Date(y, m - 1, d)
}

// 예: '12월 4일 (목)'
export function formatReviewDate(value) {
  return parseDate(value).toLocaleDateString('ko-KR', { month: 'long', day: 'numeric', weekday: 'short' })
}

// 오늘 기준 며칠 뒤인지 (예: '내일', '3일 뒤', '오늘')
export function daysFromToday(value) {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const diff = Math.round((parseDate(value) - today) / 86400000)
  if (diff <= 0) return '오늘'
  if (diff === 1) return '내일'
  return `${diff}일 뒤`
}

// 단계별 간격 (서버 ReviewSchedule.INTERVAL_DAYS와 같은 값, 화면 안내용)
export const REVIEW_INTERVALS = [1, 3, 7, 14, 30, 60]
