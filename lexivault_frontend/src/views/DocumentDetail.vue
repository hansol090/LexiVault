<script setup>
// [리뷰] 상세/수정/삭제를 한 화면에서 처리하고, 수정 취소 시 원래 값으로 되돌리는 처리까지 잘 되어 있음.
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDocument, updateDocument, deleteDocument } from '../api/documents'

const route = useRoute()
const router = useRouter()

// [리뷰:중간] 변수명 document가 브라우저 전역 객체 window.document를 가림.
// 지금은 문제 없지만 나중에 document.title, document.querySelector 등을 쓰려 할 때 헷갈리는 버그가 생기기 쉬움.
// doc 또는 documentData로 이름 변경 권장.
const document = ref(null)
const isLoading = ref(true)
const isEditing = ref(false)
const errorMessage = ref('')
const isSaving = ref(false)

const editForm = ref({
    title: '',
    content: '',
    sourceUrl: '',
})

async function loadDocument() {
    isLoading.value = true
    errorMessage.value = ''

    try {
        // [리뷰:낮음] 같은 컴포넌트에서 /documents/1 → /documents/2 로 이동하면 onMounted가 다시 안 불려 이전 데이터가 남음.
        // watch(() => route.params.id, loadDocument) 로 대응 가능.
        // 또 editForm 초기화 코드가 여기와 cancelEditing()에 중복 → resetEditForm() 함수로 추출 권장.
        document.value = await getDocument(route.params.id)

        editForm.value = {
            title: document.value.title || '',
            content: document.value.content || '',
            sourceUrl: document.value.sourceUrl || '',
        }
    } catch (error) {
        errorMessage.value = error.message || '자료를 불러오지 못했습니다.'
    } finally {
        isLoading.value = false
    }
}

function startEditing() {
    isEditing.value = true
}

function cancelEditing() {
    editForm.value = {
        title: document.value.title || '',
        content: document.value.content || '',
        sourceUrl: document.value.sourceUrl || '',
    }
    isEditing.value = false
    errorMessage.value = ''
}

async function saveDocument() {
    if (!editForm.value.title.trim()) {
        errorMessage.value = '제목을 입력해 주세요.'
        return
    }

    isSaving.value = true
    errorMessage.value = ''

    // [리뷰:중간] sourceUrl 형식 검증이 없음. input type="url"은 <form> submit일 때만 브라우저 검증이 동작하는데,
    // 여기는 버튼 @click이라 'abc' 같은 값도 그대로 저장됨. 등록 화면처럼 /^https?:\/\/.+/i 검사를 추가하거나
    // 수정 영역을 <form @submit.prevent="saveDocument"> 로 감싸는 걸 권장.
    try {
        document.value = await updateDocument(
            route.params.id,
            {
                title: editForm.value.title.trim(),
                content: editForm.value.content,
                sourceUrl: editForm.value.sourceUrl.trim() || null,
            },
        )

        isEditing.value = false
    } catch (error) {
        errorMessage.value = error.message || '자료 수정에 실패했습니다.'
    } finally {
        isSaving.value = false
    }
}

async function removeDocument() {
    // [리뷰:참고] confirm은 지금 단계에 적합. 삭제 요청 중 중복 클릭 방지(isDeleting 상태)를 추가하면 더 안전함.
    const confirmed = window.confirm('이 자료를 삭제할까요?')

    if (!confirmed) return

    errorMessage.value = ''

    try {
        await deleteDocument(route.params.id)
        router.replace('/')
    } catch (error) {
        errorMessage.value = error.message || '자료 삭제에 실패했습니다.'
    }
}

onMounted(loadDocument)
</script>

<template>
    <main class="detail-page">
        <header class="page-header">
            <button class="back-button" @click="router.push('/')">
                ← 대시보드
            </button>
            <h1>자료 상세 보기</h1>
        </header>

        <p v-if="isLoading" class="message">자료를 불러오는 중...</p>

        <section v-else-if="document" class="detail-card">
            <!-- [리뷰:낮음] role="alert"를 추가하면 스크린리더가 에러를 바로 읽어줌 (Login/Signup 화면과 통일). -->
            <p v-if="errorMessage" class="error-message">
                {{ errorMessage }}
            </p>

            <template v-if="isEditing">
                <label for="title">제목</label>
                <input id="title" v-model="editForm.title" maxlength="200" />

                <label for="sourceUrl">URL</label>
                <input id="sourceUrl" v-model="editForm.sourceUrl" type="url" placeholder="https://..." />

                <label for="content">본문</label>
                <textarea id="content" v-model="editForm.content" rows="12" />

                <div class="actions">
                    <button class="primary-button" :disabled="isSaving" @click="saveDocument">
                        {{ isSaving ? '저장 중...' : '수정 저장' }}
                    </button>
                    <button class="secondary-button" @click="cancelEditing">
                        취소
                    </button>
                </div>
            </template>

            <template v-else>
                <span class="document-type">
                    {{ document.sourceUrl ? '링크 자료' : '텍스트 자료' }}
                </span>

                <h2>{{ document.title || '제목 없는 자료' }}</h2>

                <p v-if="document.sourceUrl" class="source-url">
                    <a :href="document.sourceUrl" target="_blank" rel="noopener noreferrer">
                        {{ document.sourceUrl }}
                    </a>
                </p>

                <p class="document-content">
                    {{ document.content || '본문이 없습니다.' }}
                </p>

                <!--
                  [리뷰:낮음] 수정 기능이 있으니 최종 수정일(updatedAt)도 함께 보여주면 좋음.
                  단, 현재 백엔드 수정 응답의 updatedAt이 수정 전 값으로 내려오는 문제가 있음 (DocumentService 코멘트 참고).
                -->
                <p class="date" v-if="document.createdAt">
                    등록일: {{ new Date(document.createdAt).toLocaleString('ko-KR') }}
                </p>

                <div class="actions">
                    <button class="primary-button" @click="startEditing">
                        수정
                    </button>
                    <button class="delete-button" @click="removeDocument">
                        삭제
                    </button>
                </div>
            </template>
        </section>

        <section v-else class="detail-card">
            <p class="message">{{ errorMessage || '자료를 찾을 수 없습니다.' }}</p>
            <button class="primary-button" @click="router.push('/')">
                대시보드로 돌아가기
            </button>
        </section>
    </main>
</template>

<style scoped>
.detail-page {
    max-width: 900px;
    margin: 0 auto;
    padding: 40px 24px;
    color: #242238;
}

.page-header {
    margin-bottom: 24px;
}

.page-header h1 {
    margin-top: 18px;
    font-size: 28px;
}

.back-button,
.secondary-button {
    border: 1px solid #dedbe8;
    background: white;
    color: #514b66;
    padding: 10px 14px;
    border-radius: 8px;
    cursor: pointer;
}

.detail-card {
    padding: 28px;
    border: 1px solid #e8e5ef;
    border-radius: 16px;
    background: white;
    box-shadow: 0 5px 20px #2422380a;
}

.detail-card label {
    display: block;
    margin: 18px 0 8px;
    font-weight: 600;
}

.detail-card input,
.detail-card textarea {
    width: 100%;
    box-sizing: border-box;
    padding: 12px;
    border: 1px solid #dedbe8;
    border-radius: 8px;
    font: inherit;
}

.document-type {
    color: #7256c9;
    font-size: 13px;
    font-weight: 600;
}

.detail-card h2 {
    margin: 14px 0;
    overflow-wrap: anywhere;
}

.document-content {
    white-space: pre-wrap;
    overflow-wrap: anywhere;
    line-height: 1.8;
    margin: 24px 0;
}

.source-url {
    overflow-wrap: anywhere;
}

.date,
.message {
    color: #777286;
    font-size: 14px;
}

.actions {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    margin-top: 24px;
}

.primary-button,
.delete-button {
    border: none;
    padding: 11px 18px;
    border-radius: 8px;
    color: white;
    cursor: pointer;
}

.primary-button {
    background: #7256c9;
}

.delete-button {
    background: #d94c5c;
}

button:disabled {
    opacity: 0.6;
    cursor: not-allowed;
}

.error-message {
    color: #d12f45;
    margin-bottom: 16px;
}
</style>
