// Markdown 글을 화면에 보여줄 HTML로 바꾸는 도구 모음
// marked: Markdown → HTML 변환 / DOMPurify: 위험한 HTML(스크립트 등)을 제거해 XSS 공격을 막음
import { marked } from 'marked'
import DOMPurify from 'dompurify'

// Markdown 변환 설정
marked.use({
  // GitHub 스타일 문법 사용 (표, 취소선, 체크리스트, 주소 자동 링크)
  gfm: true,
  // 줄바꿈 한 번도 그대로 줄바꿈으로 표시 (예전에 일반 텍스트로 저장한 자료도 모양이 유지되도록)
  breaks: true,
})

// 정화(sanitize)가 끝난 뒤 링크(<a>)마다 실행되는 후처리
DOMPurify.addHook('afterSanitizeAttributes', (node) => {
  if (node.tagName === 'A') {
    // 링크는 새 탭에서 열기 (아카이브 화면을 벗어나지 않도록)
    node.setAttribute('target', '_blank')
    // 새 탭의 페이지가 원래 창(window.opener)을 조작하지 못하게 막고, 이동 출처도 넘기지 않음
    node.setAttribute('rel', 'noopener noreferrer')
  }
})

// Markdown 글 → 안전한 HTML 문자열 (v-html로 화면에 넣을 때 사용)
export function renderMarkdown(text) {
  // 빈 글이면 빈 문자열
  if (!text) {
    return ''
  }
  // 1) Markdown을 HTML로 변환 (사용자가 직접 쓴 <script> 같은 HTML도 그대로 통과됨)
  const html = marked.parse(text, { async: false })
  // 2) 허용된 태그·속성만 남기고 위험한 것(script, onerror 같은 이벤트 속성, javascript: 링크)은 제거
  return DOMPurify.sanitize(html)
}

// Markdown 글 → 기호를 뺀 일반 글자 (대시보드 카드 미리보기용, 예: "# 제목 **굵게**" → "제목 굵게")
export function markdownToPlainText(text) {
  if (!text) {
    return ''
  }
  // 안전한 HTML로 바꾼 뒤 브라우저의 HTML 해석기로 글자만 꺼냄 (화면에 붙이지 않으므로 실행되는 것 없음)
  const doc = new DOMParser().parseFromString(renderMarkdown(text), 'text/html')
  // 줄바꿈·연속 공백을 공백 하나로 정리
  return (doc.body.textContent ?? '').replace(/\s+/g, ' ').trim()
}
