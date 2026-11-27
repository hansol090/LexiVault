// 웹 클리퍼 관련 함수 모음

// 선택한 글은 주소(쿼리)에 실어 보내므로 길이를 제한 (주소가 너무 길면 브라우저·서버가 거절할 수 있음)
export const MAX_SELECTION = 1500

// 북마클릿 코드 만들기: 북마크바에서 누르면 지금 페이지의 제목·주소·선택한 글을 들고 저장 창(/clip)을 엶
// origin을 인자로 받아서 개발(localhost:5173)과 배포(http://3.24.223.58) 어디서든 그 주소로 연결됨
export function buildBookmarklet(origin) {
  const code = `(function(){
var s=String(window.getSelection()).slice(0,${MAX_SELECTION});
var u='${origin}/clip?url='+encodeURIComponent(location.href)+'&title='+encodeURIComponent(document.title)+'&text='+encodeURIComponent(s);
var w=window.open(u,'lexivault-clip','width=560,height=760');
if(!w){location.href=u;}
})();`
  // 줄바꿈·들여쓰기를 없애 한 줄짜리 javascript: 주소로 만듦
  return 'javascript:' + code.replace(/\n/g, '')
}

// 선택한 글을 Markdown 인용문으로 (각 줄 앞에 '> ')
export function toQuote(text) {
  return text
    .trim()
    .split(/\r?\n/)
    .map((line) => `> ${line}`)
    .join('\n')
}
