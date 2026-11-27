<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createDocument } from '@/api/documents'
// 태그 입력 공통 컴포넌트
import TagInput from '@/components/TagInput.vue'
// Markdown 작성 컴포넌트 (작성/미리보기 탭 + 서식 버튼)
import MarkdownEditor from '@/components/MarkdownEditor.vue'
// 이전 화면(태그 필터 등)을 유지한 채 돌아가는 함수
import { goBackOr } from '@/utils/navigation'
// 이미 저장한 링크인지 확인 + 안내 문구
import { useDuplicateCheck } from '@/composables/useDuplicateCheck'
// 저장 완료 토스트
import { toast } from '@/composables/useToast'
import DuplicateNotice from '@/components/DuplicateNotice.vue'

const router = useRouter()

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
    // 태그 목록 (TagInput 컴포넌트와 v-model로 연결)
    tags: [],
})

// 화면에 보여줄 에러 메시지
const errorMessage = ref('')
// 저장 요청 중인지 여부 (중복 클릭 방지)
const isSaving = ref(false)

// 웹 링크 유형인지 여부 (화면 구성과 검증 규칙을 바꿀 때 사용)
const isLink = computed(() => form.value.type === 'URL')

// 링크 유형일 때만 주소 중복 확인 (텍스트 유형이면 빈 값 → 확인 안 함)
const { duplicate } = useDuplicateCheck(() => (isLink.value ? form.value.sourceUrl : ''))

// 본문 칸 제목: 링크면 "메모 (선택)", 텍스트면 "본문"
const contentLabel = computed(() => (isLink.value ? '메모 (선택)' : '본문'))

// 본문 칸 안내 문구
const contentPlaceholder = computed(() =>
    isLink.value
        ? '이 링크를 저장하는 이유나 기억할 내용을 적어 두세요.'
        : '나중에 다시 참고할 내용을 기록해 보세요.',
)

// 취소하고 대시보드로 돌아가기
function cancel() {
    // 태그로 보던 중이었다면 그 상태 그대로 복귀
    goBackOr(router, '/')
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
            // 태그 이름 목록 (서버에서 중복 정리·기존 태그 재사용)
            tags: form.value.tags,
        }

        // 저장 요청
        await createDocument(payload)
        toast.success(isLink.value ? '자료를 저장했어요. 링크 미리보기를 가져오고 있어요.' : '자료를 저장했어요.')

        // 저장 후에는 전체 목록으로 이동 (태그 필터 화면으로 돌아가면 새 자료가 안 보일 수 있으므로)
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
                    </select>
                </div>

                <!-- 웹 링크 유형일 때만 보이는 주소 입력칸 (DB 최대 길이 2048자) -->
                <div v-if="isLink" class="form-section">
                    <label for="sourceUrl">웹 주소 <span>*</span></label>
                    <input id="sourceUrl" v-model="form.sourceUrl" type="url" maxlength="2048"
                        placeholder="https://example.com/article" />
                    <!-- 이미 저장한 링크면 안내 (저장은 막지 않음) -->
                    <DuplicateNotice v-if="duplicate" :duplicate="duplicate" />
                </div>

                <div class="form-section">
                    <div class="label-row">
                        <!-- 텍스트 메모면 필수(*) 표시, 링크면 선택 -->
                        <label for="content">{{ contentLabel }} <span v-if="!isLink">*</span></label>
                        <span class="character-count">{{ form.content.length }}자</span>
                    </div>
                    <!-- Markdown 작성기: form.content와 양방향 연결 (텍스트·링크 자료 모두 본문은 Markdown 지원) -->
                    <MarkdownEditor v-model="form.content" input-id="content" :rows="9"
                        :placeholder="contentPlaceholder" />
                </div>

                <div class="form-section">
                    <label for="tagInput">태그</label>
                    <!-- 공통 태그 입력 컴포넌트: form.tags 배열과 양방향 연결 -->
                    <TagInput v-model="form.tags" input-id="tagInput" />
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
