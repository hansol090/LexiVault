<script setup>
// [리뷰] 클라이언트 검증(제목/본문/URL 형식)과 저장 중 버튼 비활성화가 잘 되어 있음.
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createDocument } from '@/api/documents'

const router = useRouter()

// 태그 저장 기능 사용 여부: 백엔드 태그 기능이 완성되면 true로 바꿔 입력을 열어 줌
// (지금 입력을 받으면 저장되지 않고 사라지기 때문에 막아 둠)
const TAGS_ENABLED = false

// [리뷰:낮음] 이 파일만 들여쓰기가 4칸(다른 파일은 2칸). .prettierrc가 있으니 npm run format 으로 통일 권장.
// 입력 폼 값
const form = ref({
    // 자료 제목
    title: '',
    // 자료 유형: TEXT(텍스트 메모) 또는 URL(웹 링크)
    type: 'TEXT',
    // 웹 링크 주소 (URL 유형일 때만 사용)
    sourceUrl: '',
    // 본문 (텍스트 메모는 필수, 웹 링크는 메모로 선택 입력)
    content: '',
    // 태그 목록 (태그 기능 완성 전까지는 저장되지 않음)
    tags: [],
})

// 태그 입력칸에 쓰고 있는 글자
const tagInput = ref('')
// 화면에 보여줄 에러 메시지
const errorMessage = ref('')
// 저장 요청 중인지 여부 (중복 클릭 방지)
const isSaving = ref(false)

// 웹 링크 유형인지 여부 (화면 구성과 검증 규칙을 바꿀 때 사용)
const isLink = computed(() => form.value.type === 'URL')

// 본문 칸 제목: 링크면 "메모 (선택)", 텍스트면 "본문"
const contentLabel = computed(() => (isLink.value ? '메모 (선택)' : '본문'))

// 본문 칸 안내 문구
const contentPlaceholder = computed(() =>
    isLink.value
        ? '이 링크를 저장하는 이유나 기억할 내용을 적어 두세요.'
        : '나중에 다시 참고할 내용을 기록해 보세요.',
)

// 태그 추가 (Enter 키 또는 추가 버튼)
function addTag(event) {
    // 한글 입력 중(조합 중) Enter는 무시 → 마지막 글자가 남거나 태그가 두 번 들어가는 문제 방지
    if (event?.isComposing) return

    // 앞뒤 공백과 맨 앞 # 제거
    const tag = tagInput.value.trim().replace(/^#/, '')

    // 빈 값이면 추가하지 않음
    if (!tag) return

    // 같은 태그가 없을 때만 추가
    if (!form.value.tags.includes(tag)) {
        form.value.tags.push(tag)
    }

    // 입력칸 비우기
    tagInput.value = ''
}

// 태그 삭제
function removeTag(tag) {
    form.value.tags = form.value.tags.filter((item) => item !== tag)
}

// 취소하고 대시보드로 돌아가기
function cancel() {
    router.push('/')
}

// 저장 버튼을 눌렀을 때
async function submitForm() {
    errorMessage.value = ''

    // 앞뒤 공백을 제거한 입력값
    const title = form.value.title.trim()
    const sourceUrl = form.value.sourceUrl.trim()
    const content = form.value.content.trim()

    // 제목은 항상 필수
    if (!title) {
        errorMessage.value = '자료 제목을 입력해 주세요.'
        return
    }

    // 웹 링크 유형: 주소는 필수이고 http(s)://로 시작해야 함
    if (isLink.value) {
        if (!sourceUrl) {
            errorMessage.value = '웹 주소를 입력해 주세요.'
            return
        }
        if (!/^https?:\/\/.+/i.test(sourceUrl)) {
            errorMessage.value = 'http:// 또는 https://로 시작하는 주소를 입력해 주세요.'
            return
        }
    }

    // 텍스트 메모 유형: 본문이 필수
    if (!isLink.value && !content) {
        errorMessage.value = '본문을 입력해 주세요.'
        return
    }

    isSaving.value = true

    try {
        // 서버로 보낼 데이터 (링크 유형이면 주소 + 메모를 함께 저장)
        const payload = {
            title,
            content: content || null,
            sourceUrl: isLink.value ? sourceUrl : null,
        }

        // 저장 요청
        await createDocument(payload)

        // 저장 후 대시보드로 이동
        router.push('/')
    } catch (error) {
        console.error('문서 등록 오류:', error)

        // 서버가 보낸 메시지(예: "제목은 200자 이하여야 합니다.")를 그대로 보여주고, 없으면 기본 문구 사용
        errorMessage.value =
            error.message || '자료 저장에 실패했습니다. 잠시 후 다시 시도해 주세요.'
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
                    <select id="type" v-model="form.type">
                        <option value="TEXT">텍스트 메모</option>
                        <option value="URL">웹 링크</option>
                        <!-- 아직 저장 형식이 구분되지 않아 선택할 수 없게 막아 둔 옵션 -->
                        <option value="MARKDOWN" disabled>Markdown (준비 중)</option>
                    </select>
                </div>

                <!-- 웹 링크 유형일 때만 보이는 주소 입력칸 (DB 최대 길이 2048자) -->
                <div v-if="isLink" class="form-section">
                    <label for="sourceUrl">웹 주소 <span>*</span></label>
                    <input id="sourceUrl" v-model="form.sourceUrl" type="url" maxlength="2048"
                        placeholder="https://example.com/article" />
                </div>

                <div class="form-section">
                    <div class="label-row">
                        <!-- 텍스트 메모면 필수(*) 표시, 링크면 선택 -->
                        <label for="content">{{ contentLabel }} <span v-if="!isLink">*</span></label>
                        <span class="character-count">{{ form.content.length }}자</span>
                    </div>
                    <textarea id="content" v-model="form.content" rows="9" :placeholder="contentPlaceholder"></textarea>
                </div>

                <div class="form-section">
                    <label for="tagInput">
                        태그
                        <!-- 기능 준비 중 표시 -->
                        <em v-if="!TAGS_ENABLED" class="soon-badge">준비 중</em>
                    </label>
                    <div class="tag-input-row">
                        <!-- 태그 기능이 꺼져 있으면 입력과 버튼을 비활성화 -->
                        <input id="tagInput" v-model="tagInput" type="text" placeholder="태그 입력 후 Enter"
                            :disabled="!TAGS_ENABLED" @keydown.enter.prevent="addTag" />
                        <button type="button" class="add-tag-button" :disabled="!TAGS_ENABLED" @click="addTag">
                            추가
                        </button>
                    </div>
                    <div v-if="form.tags.length" class="tag-list">
                        <button v-for="tag in form.tags" :key="tag" type="button" class="tag-chip"
                            :aria-label="`${tag} 태그 삭제`" @click="removeTag(tag)">
                            #{{ tag }} <span>×</span>
                        </button>
                    </div>
                    <!-- 기능 상태에 따라 안내 문구 변경 -->
                    <p class="field-hint">
                        {{ TAGS_ENABLED ? '예: Spring Boot, 개발, 아이디어' : '태그 저장 기능은 곧 추가될 예정이에요.' }}
                    </p>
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

/* "준비 중" 작은 배지 */
.soon-badge {
    margin-left: 6px;
    padding: 2px 7px;
    border-radius: 10px;
    background: #f1effd;
    color: #8a7fd0;
    font-size: 10px;
    font-style: normal;
    font-weight: 500;
}

/* 비활성화된 입력칸·버튼은 흐리게 표시하고 클릭 불가 커서 */
.tag-input-row input:disabled,
.add-tag-button:disabled {
    opacity: 0.55;
    cursor: not-allowed;
}
</style>
