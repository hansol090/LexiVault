<script setup>
// [리뷰] 클라이언트 검증(제목/본문/URL 형식)과 저장 중 버튼 비활성화가 잘 되어 있음.
// 가장 큰 이슈는 화면에 있는 입력값 일부(유형 Markdown, 태그)가 실제로는 저장되지 않는다는 점.
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createDocument } from '@/api/documents'

const router = useRouter()

// [리뷰:낮음] 이 파일만 들여쓰기가 4칸(다른 파일은 2칸). .prettierrc가 있으니 npm run format 으로 통일 권장.
const form = ref({
    title: '',
    type: 'TEXT',
    content: '',
    // [리뷰:높음] 태그를 입력받지만 payload에 포함되지 않고 백엔드에도 tags 필드가 없음 → 사용자는 저장된 줄 알지만 사라짐.
    // 백엔드(Tag 엔티티 + 다대다)가 준비될 때까지 태그 입력 영역을 숨기거나 '준비 중'으로 표시 권장.
    tags: [],
})

const tagInput = ref('')
const errorMessage = ref('')
const isSaving = ref(false)
const contentLabel = computed(() =>
    form.value.type === 'URL' ? '웹 주소' : '본문',
)
const contentPlaceholder = computed(() =>
    form.value.type === 'URL'
        ? 'https://example.com/article'
        : '나중에 다시 참고할 내용을 기록해 보세요.',
)

// [리뷰:중간] 한글 입력 중 Enter를 누르면 IME 조합이 끝나기 전에 keydown이 발생해
// 마지막 글자가 남거나 태그가 두 번 들어가는 문제가 흔함. 조합 중에는 무시하도록 처리 권장:
//   function addTag(event) {
//     if (event?.isComposing) return
//     ...
function addTag() {
    const tag = tagInput.value.trim().replace(/^#/, '')

    if (!tag) return

    if (!form.value.tags.includes(tag)) {
        form.value.tags.push(tag)
    }

    tagInput.value = ''
}

function removeTag(tag) {
    form.value.tags = form.value.tags.filter((item) => item !== tag)
}

function cancel() {
    router.push('/')
}


async function submitForm() {
    errorMessage.value = ''

    if (!form.value.title.trim()) {
        errorMessage.value = '자료 제목을 입력해 주세요.'
        return
    }

    if (!form.value.content.trim()) {
        errorMessage.value =
            form.value.type === 'URL'
                ? '웹 주소를 입력해 주세요.'
                : '본문을 입력해 주세요.'
        return
    }

    const content = form.value.content.trim()

    if (
        form.value.type === 'URL' &&
        !/^https?:\/\/.+/i.test(content)
    ) {
        errorMessage.value =
            'http:// 또는 https://로 시작하는 주소를 입력해 주세요.'
        return
    }

    isSaving.value = true

    try {
        // [리뷰:중간] 유형이 'MARKDOWN'이어도 일반 텍스트로 저장되고, 다시 불러올 때 유형 정보가 없음.
        // 백엔드에 type 컬럼(enum)을 추가하거나, 지원 전까지 Markdown 옵션을 빼는 걸 권장.
        // 또 URL 유형이면 메모(content)를 함께 남길 수 없는데, '링크 + 메모'를 같이 저장하는 경우가 많으니
        // URL 입력칸을 본문과 별도로 두는 구조도 고려 (상세 화면 수정 폼은 이미 그렇게 되어 있음).
        const payload = {
            title: form.value.title.trim(),
            content:
                form.value.type === 'URL'
                    ? null
                    : content,
            sourceUrl:
                form.value.type === 'URL'
                    ? content
                    : null,
        }

        await createDocument(payload)

        router.push('/')
        // [리뷰:낮음] error.message를 버리고 고정 문구만 보여줌. 서버가 검증 메시지를 내려주게 되면 그 메시지를 보여주는 편이 원인 파악에 좋음.
    } catch (error) {
        console.error('문서 등록 오류:', error)

        errorMessage.value =
            '자료 저장에 실패했습니다. 로그인 상태와 서버 연결을 확인해 주세요.'
    } finally {
        isSaving.value = false
    }
}

</script>

<template>
    <main class="create-page">
        <header class="page-header">
            <button class="back-button" @click="cancel">← 돌아가기</button>
            <div class="breadcrumb">내 자료 <span>/</span> 새 자료 추가</div>
        </header>

        <section class="create-content">
            <div class="eyebrow">BUILD YOUR KNOWLEDGE LIBRARY</div>
            <h1>새 자료 추가</h1>
            <p class="subtitle">
                기억하고 싶은 정보와 아이디어를 나만의 아카이브에 정리하세요.
            </p>

            <form class="document-form" @submit.prevent="submitForm">
                <div class="form-section">
                    <label for="title">자료 제목 <span>*</span></label>
                    <input id="title" v-model="form.title" type="text" maxlength="200"
                        placeholder="예: Spring Boot 트랜잭션 정리" />
                    <p class="field-hint">자료를 쉽게 찾을 수 있는 제목을 입력하세요.</p>
                </div>

                <div class="form-section">
                    <label for="type">자료 유형 <span>*</span></label>
                    <!-- [리뷰:낮음] Markdown 옵션은 아직 저장 시 구분되지 않음 (위 script 코멘트 참고) -->
                    <select id="type" v-model="form.type">
                        <option value="TEXT">텍스트 메모</option>
                        <option value="URL">웹 링크</option>
                        <option value="MARKDOWN">Markdown</option>
                    </select>
                </div>

                <div class="form-section">
                    <div class="label-row">
                        <label for="content">{{ contentLabel }} <span>*</span></label>
                        <!-- [리뷰:참고] URL 유형일 때 sourceUrl은 DB에서 2048자 제한. 유형별로 maxlength를 다르게 주면 서버 에러를 미리 막을 수 있음. -->
                        <span class="character-count">{{ form.content.length }}자</span>
                    </div>
                    <textarea id="content" v-model="form.content" rows="9" :placeholder="contentPlaceholder"></textarea>
                </div>

                <div class="form-section">
                    <label for="tagInput">태그</label>
                    <div class="tag-input-row">
                        <input id="tagInput" v-model="tagInput" type="text" placeholder="태그 입력 후 Enter"
                            @keydown.enter.prevent="addTag" />
                        <button type="button" class="add-tag-button" @click="addTag">
                            추가
                        </button>
                    </div>
                    <div v-if="form.tags.length" class="tag-list">
                        <button v-for="tag in form.tags" :key="tag" type="button" class="tag-chip"
                            :aria-label="`${tag} 태그 삭제`" @click="removeTag(tag)">
                            #{{ tag }} <span>×</span>
                        </button>
                    </div>
                    <p class="field-hint">예: Spring Boot, 개발, 아이디어</p>
                </div>

                <p v-if="errorMessage" class="error-message" role="alert">
                    {{ errorMessage }}
                </p>

                <div class="form-actions">
                    <button type="button" class="cancel-button" @click="cancel">
                        취소
                    </button>
                    <button type="submit" class="submit-button" :disabled="isSaving">
                        {{ isSaving ? '저장 중...' : '자료 저장하기' }}
                        <span>→</span>
                    </button>
                </div>
            </form>
        </section>
    </main>
</template>

<style scoped>
.create-page {
    min-height: 100vh;
    background: #f8f8fc;
    color: #25243a;
    font-family: 'DM Sans', 'Noto Sans KR', sans-serif;
}

.page-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    min-height: 70px;
    padding: 0 7%;
    background: #fff;
    border-bottom: 1px solid #ececf3;
}

.back-button {
    border: 0;
    background: transparent;
    color: #7160df;
    cursor: pointer;
    font-size: 12px;
}

.breadcrumb {
    color: #8c899f;
    font-size: 12px;
}

.breadcrumb span {
    padding: 0 9px;
    color: #c5c2d3;
}

.create-content {
    width: min(100% - 36px, 760px);
    margin: 0 auto;
    padding: 45px 0 65px;
}

.eyebrow {
    margin-bottom: 12px;
    color: #8a78e5;
    font-size: 10px;
    font-weight: 700;
    letter-spacing: 1.4px;
}

h1 {
    margin: 0;
    font-size: 30px;
    letter-spacing: -1px;
}

.subtitle {
    margin: 12px 0 28px;
    color: #8d8aa1;
    font-size: 12px;
    line-height: 1.8;
}

.document-form {
    padding: 30px;
    border: 1px solid #ecebf3;
    border-radius: 14px;
    background: #fff;
    box-shadow: 0 8px 30px #30265c06;
}

.form-section {
    margin-bottom: 25px;
}

.form-section label {
    display: block;
    margin-bottom: 10px;
    font-size: 12px;
    font-weight: 700;
}

.form-section label span {
    color: #e36f81;
}

.form-section input,
.form-section select,
.form-section textarea {
    width: 100%;
    padding: 12px 13px;
    border: 1px solid #e7e5ef;
    border-radius: 8px;
    outline: none;
    background: #fff;
    color: #35324b;
    font: inherit;
    font-size: 12px;
    transition: border-color 0.2s;
}

.form-section input:focus,
.form-section select:focus,
.form-section textarea:focus {
    border-color: #8877e8;
    box-shadow: 0 0 0 3px #8877e814;
}

.form-section textarea {
    min-height: 190px;
    resize: vertical;
    line-height: 1.8;
}

.form-section input::placeholder,
.form-section textarea::placeholder {
    color: #aaa7b9;
}

.field-hint {
    margin: 8px 0 0;
    color: #9996aa;
    font-size: 10px;
}

.label-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
}

.label-row label {
    margin-bottom: 10px;
}

.character-count {
    margin-bottom: 10px;
    color: #aaa7b9;
    font-size: 10px;
}

.tag-input-row {
    display: flex;
    gap: 8px;
}

.tag-input-row input {
    flex: 1;
    min-width: 0;
}

.add-tag-button {
    padding: 0 17px;
    border: 1px solid #e3defe;
    border-radius: 8px;
    background: #f8f6ff;
    color: #6d59d7;
    cursor: pointer;
    font-size: 12px;
}

.tag-list {
    display: flex;
    flex-wrap: wrap;
    gap: 7px;
    margin-top: 12px;
}

.tag-chip {
    padding: 6px 9px;
    border: 1px solid #e6e1ff;
    border-radius: 20px;
    background: #f5f2ff;
    color: #6d59d7;
    cursor: pointer;
    font-size: 11px;
}

.tag-chip span {
    margin-left: 5px;
    color: #9b8ce7;
}

.error-message {
    padding: 11px 13px;
    border-radius: 8px;
    background: #fff0f1;
    color: #c94d60;
    font-size: 12px;
}

.form-actions {
    display: flex;
    justify-content: flex-end;
    gap: 10px;
    padding-top: 22px;
    border-top: 1px solid #f0eff5;
}

.cancel-button,
.submit-button {
    padding: 12px 17px;
    border-radius: 8px;
    cursor: pointer;
    font-size: 12px;
    font-weight: 600;
}

.cancel-button {
    border: 1px solid #e7e5ef;
    background: #fff;
    color: #77758c;
}

.submit-button {
    border: 0;
    background: #7160df;
    color: #fff;
}

.submit-button span {
    margin-left: 7px;
}

@media (max-width: 540px) {
    .page-header {
        padding: 0 18px;
    }

    .create-content {
        padding-top: 30px;
    }

    .document-form {
        padding: 20px 16px;
    }

    h1 {
        font-size: 25px;
    }
}
</style>
