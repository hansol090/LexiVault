<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDocument, updateDocument, deleteDocument } from '../api/documents'

const route = useRoute()
const router = useRouter()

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
