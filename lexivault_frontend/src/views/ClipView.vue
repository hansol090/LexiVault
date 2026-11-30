<script setup>
// 웹 클리퍼 저장 창 (/clip?url=...&title=...&text=...)
// 북마클릿이 작은 팝업 창으로 열고, 미리 채워진 내용에 태그만 붙여 바로 저장
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createDocument, saveClientPreview } from '@/api/documents'
import TagInput from '@/components/TagInput.vue'
import { toQuote } from '@/utils/clipper'
// 이미 저장한 링크인지 확인 + 안내 문구
import { useDuplicateCheck } from '@/composables/useDuplicateCheck'
import DuplicateNotice from '@/components/DuplicateNotice.vue'

const route = useRoute()
const router = useRouter()

// 쿼리 값을 문자열로 꺼내기 (없거나 배열이면 빈 문자열)
function queryText(key) {
  return typeof route.query[key] === 'string' ? route.query[key] : ''
}

// 입력 폼 (처음 열릴 때 쿼리 값으로 채움)
const form = ref({ title: '', sourceUrl: '', content: '', tags: [] })
// 저장 중인지
const isSaving = ref(false)
// 에러 메시지
const errorMessage = ref('')
// 저장 완료된 자료 ID (있으면 완료 화면)
const savedId = ref(null)
// 완료 화면 제목 (새로 저장 / 기존 자료에 미리보기만 채움)
const doneTitle = ref('저장했어요')
// 북마클릿이 페이지에서 읽어 온 미리보기 정보 (og 태그)
const preview = ref({ title: '', description: '', imageUrl: '', siteName: '' })
// 미리보기 정보가 하나라도 있는지
const hasPreview = () => Object.values(preview.value).some((value) => value)
// 이 창이 북마클릿의 팝업인지 (팝업이면 "창 닫기"가 동작함)
const isPopup = window.opener != null

// 클리핑하려는 페이지를 이미 저장했는지
const { duplicate } = useDuplicateCheck(() => form.value.sourceUrl)

// 쿼리 값으로 폼 채우기
onMounted(() => {
  const url = queryText('url')
  const title = queryText('title').trim()
  const text = queryText('text')
  form.value.sourceUrl = url
  // 제목이 없는 페이지면 주소를 제목으로 (서버 제한 200자)
  form.value.title = (title || url).slice(0, 200)
  // 선택한 글이 있으면 인용문으로 본문에
  form.value.content = text.trim() ? toQuote(text) + '\n\n' : ''
  // 페이지의 og 태그 (예전 버전 북마클릿이면 비어 있음)
  preview.value = {
    title: queryText('ogTitle'),
    description: queryText('ogDesc'),
    imageUrl: queryText('ogImage'),
    siteName: queryText('ogSite'),
  }
})

// 미리보기 정보를 서버에 보내기 (실패해도 자료 저장은 이미 끝났으므로 조용히 넘어감)
async function sendPreview(documentId) {
  if (!hasPreview()) return
  try {
    await saveClientPreview(documentId, preview.value)
  } catch (error) {
    console.error('미리보기 저장 오류:', error)
  }
}

// 완료 화면으로 (팝업이면 잠시 뒤 자동으로 닫힘)
function finish(documentId, title) {
  savedId.value = documentId
  doneTitle.value = title
  if (isPopup) {
    setTimeout(() => window.close(), 1500)
  }
}

// 이미 저장한 링크면: 새로 만들지 않고 그 자료에 미리보기만 채움 (서버가 못 가져온 자료를 살릴 때)
async function fillExistingPreview() {
  isSaving.value = true
  try {
    await saveClientPreview(duplicate.value.documentId, preview.value)
    finish(duplicate.value.documentId, '미리보기를 채웠어요')
  } catch (error) {
    errorMessage.value = error.message || '미리보기를 저장하지 못했습니다.'
  } finally {
    isSaving.value = false
  }
}

// 저장
async function save() {
  errorMessage.value = ''
  const title = form.value.title.trim()
  const sourceUrl = form.value.sourceUrl.trim()

  if (!title) {
    errorMessage.value = '제목을 입력해 주세요.'
    return
  }
  // chrome://, file:// 같은 주소는 저장할 수 없음 (서버도 http(s)만 허용)
  if (!/^https?:\/\/.+/i.test(sourceUrl)) {
    errorMessage.value = 'http:// 또는 https:// 페이지만 저장할 수 있어요.'
    return
  }

  isSaving.value = true
  try {
    const saved = await createDocument({
      title,
      sourceUrl,
      content: form.value.content.trim(),
      tags: form.value.tags,
    })
    // 브라우저에서 읽은 미리보기도 함께 (서버가 사이트에서 직접 가져오면 그쪽이 우선)
    await sendPreview(saved.id)
    finish(saved.id, '저장했어요')
  } catch (error) {
    errorMessage.value = error.message || '저장하지 못했습니다.'
  } finally {
    isSaving.value = false
  }
}

// 창 닫기 (팝업이 아니면 이전 페이지로)
function close() {
  if (isPopup) {
    window.close()
  } else {
    history.back()
  }
}

// 저장한 자료 열기 (팝업이면 원래 LexiVault 창이 아니라 이 창에서 열림)
function openSaved() {
  router.push(`/documents/${savedId.value}`)
}
</script>

<template>
  <main class="clip-page">
    <header class="clip-header">
      <span class="brand-icon">L</span>
      <strong>LexiVault에 저장</strong>
    </header>

    <!-- 저장 완료 -->
    <section v-if="savedId" class="done">
      <div class="done-icon">✓</div>
      <h1>{{ doneTitle }}</h1>
      <p v-if="isPopup">이 창은 곧 닫혀요.</p>
      <div class="actions">
        <button type="button" class="secondary" @click="openSaved">저장한 자료 보기</button>
        <button type="button" class="primary" @click="close">{{ isPopup ? '창 닫기' : '돌아가기' }}</button>
      </div>
    </section>

    <!-- 저장 폼 -->
    <form v-else class="clip-form" @submit.prevent="save">
      <p v-if="errorMessage" class="error" role="alert">{{ errorMessage }}</p>

      <label for="clip-title">제목</label>
      <input id="clip-title" v-model="form.title" maxlength="200" />

      <label for="clip-url">URL</label>
      <input id="clip-url" v-model="form.sourceUrl" type="url" maxlength="2048" />
      <DuplicateNotice v-if="duplicate" :duplicate="duplicate" />
      <!-- 이미 저장한 링크 + 페이지에서 읽은 미리보기가 있으면: 새로 저장하지 않고 미리보기만 채우기 -->
      <button v-if="duplicate && hasPreview()" type="button" class="fill-button" :disabled="isSaving"
        @click="fillExistingPreview">
        새로 저장하지 않고, 그 자료에 미리보기만 채우기
      </button>

      <label for="clip-content">메모 <small>(선택한 글은 인용으로 들어가요)</small></label>
      <textarea id="clip-content" v-model="form.content" rows="8" placeholder="이 페이지를 저장하는 이유를 적어 두세요."></textarea>

      <label for="clip-tags">태그</label>
      <TagInput v-model="form.tags" input-id="clip-tags" />

      <div class="actions">
        <button type="button" class="secondary" @click="close">취소</button>
        <button type="submit" class="primary" :disabled="isSaving">{{ isSaving ? '저장 중...' : '저장' }}</button>
      </div>
    </form>
  </main>
</template>

<style scoped>
/* 팝업(가로 560px)에 맞춘 좁은 화면 */
.clip-page {
  max-width: 520px;
  margin: 0 auto;
  padding: 20px 18px 28px;
  color: #242238;
}

.clip-header {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 18px;
  font-size: 15px;
}

.brand-icon {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: #7865df;
  color: white;
  font-weight: 800;
}

.clip-form label {
  display: block;
  margin: 14px 0 6px;
  font-size: 13px;
  font-weight: 600;
}

.clip-form small {
  color: #8f8ca3;
  font-weight: 400;
}

.clip-form input,
.clip-form textarea {
  width: 100%;
  box-sizing: border-box;
  padding: 10px 12px;
  border: 1px solid #dedbe8;
  border-radius: 8px;
  font: inherit;
  font-size: 14px;
}

.clip-form textarea {
  resize: vertical;
  line-height: 1.6;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 20px;
}

.primary,
.secondary {
  padding: 10px 18px;
  border-radius: 8px;
  font-size: 14px;
  cursor: pointer;
}

.primary {
  border: 0;
  background: #7256c9;
  color: white;
}

.secondary {
  border: 1px solid #dedbe8;
  background: white;
  color: #514b66;
}

.primary:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.fill-button {
  margin-top: 8px;
  padding: 8px 12px;
  border: 1px solid #f1d58a;
  border-radius: 8px;
  background: #fffaf0;
  color: #8a5a00;
  font-size: 13px;
  cursor: pointer;
}

.error {
  margin: 0 0 6px;
  color: #d12f45;
  font-size: 13px;
}

/* 저장 완료 화면 */
.done {
  padding: 40px 0;
  text-align: center;
}

.done-icon {
  width: 52px;
  height: 52px;
  margin: 0 auto 12px;
  border-radius: 50%;
  background: #eaf6ef;
  color: #3f9d6b;
  font-size: 24px;
  line-height: 52px;
}

.done h1 {
  font-size: 20px;
}

.done p {
  color: #777286;
  font-size: 13px;
}

.done .actions {
  justify-content: center;
}
</style>
