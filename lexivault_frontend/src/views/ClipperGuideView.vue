<script setup>
// 웹 클리퍼 설치 안내 (/clipper): 북마크바로 끌어다 놓을 버튼을 보여 줌
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { buildBookmarklet } from '@/utils/clipper'
import { goBackOr } from '@/utils/navigation'
// 안내 토스트
import { toast } from '@/composables/useToast'

const router = useRouter()

// 지금 접속한 주소 기준의 북마클릿 (개발이면 localhost, 배포면 서버 주소)
const bookmarklet = computed(() => buildBookmarklet(window.location.origin))

// 끌어다 놓아야 하는 링크라서, 실수로 그냥 누르면 안내만 띄움
function preventClick(event) {
  event.preventDefault()
  toast.info('이 버튼은 누르는 게 아니라 북마크바로 끌어다 놓는 거예요.')
}

// 대시보드로 돌아가기
function goBack() {
  goBackOr(router, '/')
}
</script>

<template>
  <main class="guide-page">
    <header>
      <button class="back-button" @click="goBack">← 대시보드</button>
      <h1>웹 클리퍼</h1>
      <p class="sub">보고 있는 웹 페이지를 버튼 한 번으로 LexiVault에 저장해요.</p>
    </header>

    <section class="card">
      <h2>1. 버튼을 북마크바로 끌어다 놓기</h2>
      <p>북마크바가 안 보이면 <kbd>Ctrl</kbd> + <kbd>Shift</kbd> + <kbd>B</kbd>(Mac은 <kbd>⌘</kbd> + <kbd>Shift</kbd> + <kbd>B</kbd>)로 켜세요.</p>
      <!-- href가 javascript: 코드인 링크 = 북마클릿 (북마크에 저장되면 누를 때 그 페이지에서 실행됨) -->
      <a class="bookmarklet" :href="bookmarklet" draggable="true" @click="preventClick">＋ LexiVault에 저장</a>
    </section>

    <section class="card">
      <h2>2. 저장하고 싶은 페이지에서 누르기</h2>
      <ul>
        <li>작은 창이 열리고 제목과 주소가 미리 채워져 있어요.</li>
        <li>페이지에서 글을 드래그해 선택한 뒤 누르면, 그 글이 메모에 인용으로 들어가요(최대 1,500자).</li>
        <li>태그를 붙이고 저장하면 창이 자동으로 닫혀요. 로그인이 풀려 있으면 로그인 후 저장 창으로 돌아와요.</li>
      </ul>
    </section>

    <section class="card muted">
      <h2>알아 두기</h2>
      <ul>
        <li>http(s) 페이지만 저장돼요. 브라우저 설정 화면(chrome://)이나 내 컴퓨터 파일은 안 돼요.</li>
        <li>일부 사이트는 보안 정책 때문에 북마클릿이 동작하지 않을 수 있어요.</li>
        <li>팝업이 차단되면 지금 탭에서 저장 화면이 열려요.</li>
        <li>서버가 직접 가져오지 못하는 사이트(예: 티스토리)도, 클리퍼로 저장하면 브라우저가 읽은 제목·설명·대표 이미지로 미리보기를 만들어요.</li>
        <li>클리퍼가 업데이트되면 북마크바의 버튼을 지우고 위 버튼을 다시 끌어다 놓아 주세요.</li>
      </ul>
    </section>
  </main>
</template>

<style scoped>
.guide-page {
  max-width: 760px;
  margin: 0 auto;
  padding: 40px 24px;
  color: #242238;
}

h1 {
  margin: 18px 0 6px;
  font-size: 28px;
}

.sub {
  color: #777286;
  font-size: 14px;
}

.back-button {
  border: 1px solid #dedbe8;
  background: white;
  color: #514b66;
  padding: 10px 14px;
  border-radius: 8px;
  cursor: pointer;
}

.card {
  margin-top: 16px;
  padding: 22px 24px;
  border: 1px solid #e8e5ef;
  border-radius: 14px;
  background: white;
}

.card h2 {
  margin: 0 0 10px;
  font-size: 16px;
}

.card p,
.card li {
  color: #5d5873;
  font-size: 14px;
  line-height: 1.7;
}

.card ul {
  margin: 0;
  padding-left: 18px;
}

.muted {
  background: #faf9fd;
}

/* 끌어다 놓을 버튼 */
.bookmarklet {
  display: inline-block;
  margin-top: 8px;
  padding: 12px 20px;
  border-radius: 10px;
  background: #7865df;
  color: white;
  font-weight: 700;
  text-decoration: none;
  cursor: grab;
  box-shadow: 0 5px 12px #7862e63a;
}

kbd {
  padding: 1px 6px;
  border: 1px solid #dedbe8;
  border-radius: 4px;
  background: #f7f6fb;
  font-size: 12px;
}
</style>
