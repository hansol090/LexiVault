// 웹 클리퍼 관련 함수 모음

// 선택한 글은 주소(쿼리)에 실어 보내므로 길이를 제한 (주소가 너무 길면 브라우저·서버가 거절할 수 있음)
export const MAX_SELECTION = 1500

// 북마클릿 코드 만들기: 북마크바에서 누르면 지금 페이지에서 실행되어 아래 정보를 들고 저장 창(/clip)을 엶
// - 제목·주소·선택한 글
// - 미리보기 정보(og:title·og:description·og:image·og:site_name): 브라우저가 이미 연 페이지에서 직접 읽음
//   → 사이트가 서버의 자동 가져오기를 막아도(403) 미리보기를 만들 수 있음 (사이트에 따로 요청하지 않음)
// origin을 인자로 받아서 개발(localhost:5173)과 배포(http://3.24.223.58) 어디서든 그 주소로 연결됨
export function buildBookmarklet(origin) {
  const code = `(function(){
function m(k,n){var e=document.querySelector('meta[property="'+k+'"],meta[name="'+k+'"]');return e&&e.content?e.content.trim().slice(0,n):'';}
var img=m('og:image',500);try{if(img){img=new URL(img,location.href).href;}}catch(x){img='';}
var p=new URLSearchParams({url:location.href,title:document.title,text:String(window.getSelection()).slice(0,${MAX_SELECTION}),ogTitle:m('og:title',300),ogDesc:m('og:description',300)||m('description',300),ogImage:img,ogSite:m('og:site_name',100)});
var u='${origin}/clip?'+p.toString();
var w=window.open(u,'lexivault-clip','width=560,height=760');
if(!w){location.href=u;}
})();`
  // 줄바꿈을 없애 한 줄짜리 javascript: 주소로 만듦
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
