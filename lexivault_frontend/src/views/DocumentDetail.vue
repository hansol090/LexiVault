<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDocument, updateDocument, deleteDocument, setPinned } from '../api/documents'
// 태그 입력 공통 컴포넌트
import TagInput from '@/components/TagInput.vue'
// Markdown 작성기(수정 모드)와 Markdown 표시(보기 모드)
import MarkdownEditor from '@/components/MarkdownEditor.vue'
import MarkdownView from '@/components/MarkdownView.vue'
// 복습 패널 (복습 시작·중단, 오늘이면 기억났어요/헷갈려요)
import ReviewPanel from '@/components/ReviewPanel.vue'
// 링크 미리보기·보관한 본문
import LinkPreview from '@/components/LinkPreview.vue'
// 수정 중 주소 중복 확인
import { useDuplicateCheck } from '@/composables/useDuplicateCheck'
import DuplicateNotice from '@/components/DuplicateNotice.vue'
// 이전 화면(태그 필터 등)을 유지한 채 돌아가는 함수
import { goBackOr } from '@/utils/navigation'

const route = useRoute()
const router = useRouter()

// 화면에 보여줄 문서 데이터 (브라우저 전역 객체 document와 헷갈리지 않도록 doc이라는 이름 사용)
const doc = ref(null)
// 문서를 불러오는 중인지 여부
const isLoading = ref(true)
// 수정 모드인지 여부
const isEditing = ref(false)
// 화면에 보여줄 에러 메시지
const errorMessage = ref('')
// 수정 저장 요청 중인지 여부 (중복 클릭 방지)
const isSaving = ref(false)
// 삭제 요청 중인지 여부 (중복 클릭 방지)
const isDeleting = ref(false)

// 수정 폼 입력값
const editForm = ref({
    title: '',
    content: '',
    sourceUrl: '',
    // 태그 이름 목록
    tags: [],
})

// 수정 중인 주소가 다른 자료와 겹치는지 (수정 모드일 때만, 자기 자신은 서버에서 제외)
const { duplicate } = useDuplicateCheck(
    () => (isEditing.value ? editForm.value.sourceUrl : ''),
    () => route.params.id,
)

// 수정 폼을 현재 문서 값으로 채우는 함수 (불러올 때·취소할 때 공통 사용)
function resetEditForm() {
    editForm.value = {
        title: doc.value?.title || '',
        content: doc.value?.content || '',
        sourceUrl: doc.value?.sourceUrl || '',
        // 원본 배열을 직접 바꾸지 않도록 복사본 사용 (취소하면 원래 태그로 돌아가야 하므로)
        tags: [...(doc.value?.tags || [])],
    }
}

// 주소의 id로 문서 불러오기
async function loadDocument() {
    isLoading.value = true
    errorMessage.value = ''
    // 다른 문서로 이동했을 때 수정 모드가 남지 않도록 해제
    isEditing.value = false

    try {
        // 서버에서 문서 조회 (없거나 남의 문서면 "자료를 찾을 수 없습니다." 에러)
        doc.value = await getDocument(route.params.id)
        // 수정 폼도 같은 값으로 채움
        resetEditForm()
    } catch (error) {
        doc.value = null
        errorMessage.value = error.message || '자료를 불러오지 못했습니다.'
    } finally {
        isLoading.value = false
    }
}

// 수정 모드로 전환
function startEditing() {
    isEditing.value = true
}

// 수정 취소: 입력값을 원래대로 되돌리고 보기 모드로
function cancelEditing() {
    resetEditForm()
    isEditing.value = false
    errorMessage.value = ''
}

// 수정 저장
async function saveDocument() {
    errorMessage.value = ''

    // 앞뒤 공백을 제거한 입력값
    const title = editForm.value.title.trim()
    const sourceUrl = editForm.value.sourceUrl.trim()

    // 제목은 필수
    if (!title) {
        errorMessage.value = '제목을 입력해 주세요.'
        return
    }

    // URL을 입력했다면 http(s)://로 시작해야 함 (비워 두면 텍스트 자료로 저장)
    if (sourceUrl && !/^https?:\/\/.+/i.test(sourceUrl)) {
        errorMessage.value = 'http:// 또는 https://로 시작하는 주소를 입력해 주세요.'
        return
    }

    isSaving.value = true

    try {
        // 수정 요청 후, 서버가 돌려준 최신 문서(수정 시각 포함)로 화면 갱신
        doc.value = await updateDocument(route.params.id, {
            title,
            content: editForm.value.content,
            sourceUrl: sourceUrl || null,
            // 수정한 태그 목록 (빈 배열이면 태그 모두 제거)
            tags: editForm.value.tags,
        })

        // 보기 모드로 전환
        isEditing.value = false
    } catch (error) {
        errorMessage.value = error.message || '자료 수정에 실패했습니다.'
    } finally {
        isSaving.value = false
    }
}

// 즐겨찾기(상단 고정) 켜기·끄기 — 응답으로 받은 문서로 화면 갱신 (수정 시각은 그대로)
async function togglePin() {
    errorMessage.value = ''
    try {
        doc.value = await setPinned(doc.value.id, !doc.value.pinned)
    } catch (error) {
        errorMessage.value = error.message || '즐겨찾기를 바꾸지 못했습니다.'
    }
}

// 문서 삭제
async function removeDocument() {
    // 실수로 지우지 않도록 한 번 더 확인
    const confirmed = window.confirm('이 자료를 삭제할까요?')

    if (!confirmed) return

    errorMessage.value = ''
    isDeleting.value = true

    try {
        // 삭제 후 이전 화면(태그 필터 상태 포함)으로 돌아감 → 목록을 다시 불러오므로 삭제된 자료는 사라져 있음
        await deleteDocument(route.params.id)
        goBack()
    } catch (error) {
        errorMessage.value = error.message || '자료 삭제에 실패했습니다.'
    } finally {
        isDeleting.value = false
    }
}

// 대시보드로 돌아가기: 태그로 보던 중이었다면 그 상태 그대로 복귀
function goBack() {
    goBackOr(router, '/')
}

// 날짜를 한국식 표기로 바꾸는 함수 (예: 2026. 11. 18. 오후 2:30:00)
function formatDate(value) {
    return new Date(value).toLocaleString('ko-KR')
}

// 주소의 id가 바뀔 때마다(처음 들어올 때 포함) 문서를 다시 불러옴
// (다른 화면으로 떠날 때 id가 잠깐 비는 경우는 무시)
watch(
    () => route.params.id,
    (id) => {
        if (id) loadDocument()
    },
    { immediate: true },
)
</script>

<template>
    <main class="detail-page">
        <header class="page-header">
            <button class="back-button" @click="goBack">
                ← 대시보드
            </button>
            <h1>자료 상세 보기</h1>
        </header>

        <p v-if="isLoading" class="message">자료를 불러오는 중...</p>

        <section v-else-if="doc" class="detail-card">
            <!-- 에러 메시지 (role="alert": 스크린리더가 바로 읽어 줌) -->
            <p v-if="errorMessage" class="error-message" role="alert">
                {{ errorMessage }}
            </p>

            <!-- 수정 모드: form으로 감싸서 Enter 저장과 입력 검증이 함께 동작 -->
            <form v-if="isEditing" @submit.prevent="saveDocument">
                <label for="title">제목</label>
                <input id="title" v-model="editForm.title" maxlength="200" />

                <label for="sourceUrl">URL</label>
                <input id="sourceUrl" v-model="editForm.sourceUrl" type="url" maxlength="2048"
                    placeholder="https://... (비워 두면 텍스트 자료)" />
                <!-- 다른 자료에 이미 같은 링크가 있으면 안내 (자기 자신은 제외) -->
                <DuplicateNotice v-if="duplicate" :duplicate="duplicate" />

                <label for="content">본문</label>
                <!-- Markdown 작성기 (작성/미리보기 탭) -->
                <MarkdownEditor v-model="editForm.content" input-id="content" :rows="12" />

                <label for="tags">태그</label>
                <!-- 공통 태그 입력 컴포넌트: editForm.tags 배열과 양방향 연결 -->
                <TagInput v-model="editForm.tags" input-id="tags" />

                <div class="actions">
                    <!-- submit 버튼: form의 saveDocument 실행 -->
                    <button type="submit" class="primary-button" :disabled="isSaving">
                        {{ isSaving ? '저장 중...' : '수정 저장' }}
                    </button>
                    <!-- type="button": 폼 제출 없이 취소만 실행 -->
                    <button type="button" class="secondary-button" @click="cancelEditing">
                        취소
                    </button>
                </div>
            </form>

            <template v-else>
                <span class="document-type">
                    {{ doc.sourceUrl ? '링크 자료' : '텍스트 자료' }}
                </span>

                <h2>{{ doc.title || '제목 없는 자료' }}</h2>

                <!-- 태그 칩 목록 (태그가 있을 때만) -->
                <div v-if="doc.tags?.length" class="tag-list">
                    <span v-for="tag in doc.tags" :key="tag" class="tag-chip">#{{ tag }}</span>
                </div>

                <!-- 링크 자료: 미리보기 카드 + 보관한 본문 (원문 주소는 카드를 누르면 열림) -->
                <LinkPreview v-if="doc.sourceUrl" :document-id="doc.id" :source-url="doc.sourceUrl" />

                <!-- 본문을 Markdown 서식으로 표시 (DOMPurify로 정화한 HTML) -->
                <MarkdownView class="document-content" :source="doc.content" />

                <!-- 등록일, 그리고 수정된 적이 있으면 최종 수정일도 함께 표시 -->
                <p v-if="doc.createdAt" class="date">
                    등록일: {{ formatDate(doc.createdAt) }}
                    <template v-if="doc.updatedAt && doc.updatedAt !== doc.createdAt">
                        · 최종 수정: {{ formatDate(doc.updatedAt) }}
                    </template>
                </p>

                <!-- 간격 반복 복습 -->
                <ReviewPanel :document-id="doc.id" />

                <div class="actions">
                    <button class="primary-button" @click="startEditing">
                        수정
                    </button>
                    <!-- 즐겨찾기: 고정한 자료는 대시보드 맨 위에 보임 -->
                    <button class="pin-toggle" :class="{ active: doc.pinned }" @click="togglePin">
                        {{ doc.pinned ? '★ 고정됨' : '☆ 맨 위에 고정' }}
                    </button>
                    <!-- 삭제 중에는 버튼을 막아 중복 요청 방지 -->
                    <button class="delete-button" :disabled="isDeleting" @click="removeDocument">
                        {{ isDeleting ? '삭제 중...' : '삭제' }}
                    </button>
                </div>
            </template>
        </section>

        <section v-else class="detail-card">
            <p class="message">{{ errorMessage || '자료를 찾을 수 없습니다.' }}</p>
            <button class="primary-button" @click="goBack">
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

/* 즐겨찾기 버튼 (테두리형) */
.pin-toggle {
    padding: 11px 18px;
    border: 1px solid #e6dfc9;
    border-radius: 8px;
    background: white;
    color: #8a7a52;
    cursor: pointer;
}

.pin-toggle.active {
    border-color: #f2a541;
    background: #fff7e8;
    color: #b7791f;
}

button:disabled {
    opacity: 0.6;
    cursor: not-allowed;
}

.error-message {
    color: #d12f45;
    margin-bottom: 16px;
}

/* 보기 모드의 태그 칩 목록 */
.tag-list {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin: 4px 0 14px;
}

/* 태그 칩 하나 (보기 전용이라 클릭 동작 없음) */
.tag-chip {
    padding: 5px 9px;
    border-radius: 20px;
    background: #f5f2ff;
    color: #6d59d7;
    font-size: 11px;
}
</style>
