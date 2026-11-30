<script setup>
// Markdown 작성 컴포넌트: 작성/미리보기 탭 + 자주 쓰는 서식 버튼
// 부모에서 <MarkdownEditor v-model="form.content" /> 처럼 사용
import { nextTick, ref } from 'vue'
import MarkdownView from './MarkdownView.vue'
import { uploadImage } from '@/api/files'
import { toast } from '@/composables/useToast'

// 부모의 본문 값과 양방향 연결
const content = defineModel({ type: String, default: '' })

defineProps({
  // label의 for와 연결할 textarea id
  inputId: { type: String, default: 'content' },
  // 입력칸 안내 문구
  placeholder: { type: String, default: '' },
  // 입력칸 높이(줄 수)
  rows: { type: Number, default: 10 },
})

// 지금 탭: 'write'(작성) 또는 'preview'(미리보기)
const mode = ref('write')

// textarea 요소 (커서 위치를 읽고 바꾸기 위해 사용)
const textarea = ref(null)

// 서식 버튼 목록: 선택한 글자 앞뒤에 붙일 기호 (선택한 글자가 없으면 예시 글자를 넣음)
const tools = [
  { label: '제목', title: '제목 (## )', before: '## ', after: '', sample: '제목', line: true },
  { label: 'B', title: '굵게 (**글자**)', before: '**', after: '**', sample: '굵은 글자' },
  { label: '목록', title: '목록 (- )', before: '- ', after: '', sample: '항목', line: true },
  { label: '</>', title: '코드 (`코드`)', before: '`', after: '`', sample: 'code' },
  { label: '링크', title: '링크 ([글자](주소))', before: '[', after: '](https://)', sample: '링크 글자' },
]

// 숨겨 둔 파일 선택 input ("이미지" 버튼을 누르면 이걸 대신 클릭)
const fileInput = ref(null)

// 끌어다 놓는 중인지 (입력칸 테두리 강조용)
const dragging = ref(false)

// 서버와 같은 한도 (미리 막아서 5MB 넘는 파일을 보내느라 기다리지 않게)
const MAX_IMAGE_SIZE = 5 * 1024 * 1024
const IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/gif', 'image/webp']

// 업로드마다 다른 번호 (자리 표시 글자를 서로 구분하기 위해)
let uploadSeq = 0

// 붙여넣기: 클립보드에 이미지(캡처 등)가 있으면 업로드, 글자만 있으면 원래대로 붙여넣기
function onPaste(event) {
  const files = [...(event.clipboardData?.files ?? [])].filter((f) => f.type.startsWith('image/'))
  if (files.length === 0) return
  // 이미지일 때만 기본 동작(파일 이름 글자 붙여넣기 등)을 막음
  event.preventDefault()
  files.forEach(insertImage)
}

// 끌어다 놓기: 놓은 파일 중 이미지만 업로드
function onDrop(event) {
  dragging.value = false
  const files = [...(event.dataTransfer?.files ?? [])].filter((f) => f.type.startsWith('image/'))
  if (files.length === 0) return
  event.preventDefault()
  files.forEach(insertImage)
}

// 끌어다 놓는 중 (파일일 때만 강조, 브라우저가 파일을 새 탭으로 여는 기본 동작을 막음)
function onDragOver(event) {
  if (![...(event.dataTransfer?.types ?? [])].includes('Files')) return
  event.preventDefault()
  dragging.value = true
}

// "이미지" 버튼으로 고른 파일 업로드
function onFileChosen(event) {
  ;[...event.target.files].forEach(insertImage)
  // 같은 파일을 다시 골라도 change가 일어나도록 비움
  event.target.value = ''
}

// 이미지 한 장: 커서 위치에 "업로드 중" 자리 표시 → 업로드 → 실제 주소로 바꿈 (실패하면 자리 표시 삭제)
async function insertImage(file) {
  if (!IMAGE_TYPES.includes(file.type)) {
    toast.error('PNG, JPG, GIF, WebP 이미지만 올릴 수 있어요.')
    return
  }
  if (file.size > MAX_IMAGE_SIZE) {
    toast.error('이미지는 5MB까지 올릴 수 있어요.')
    return
  }

  // 자리 표시 글자 (번호가 있어 여러 장을 동시에 올려도 각각 정확히 바꿀 수 있음)
  const placeholder = `![업로드 중… ${++uploadSeq}]()`
  insertAtCursor(placeholder)

  try {
    const { url } = await uploadImage(file)
    // 대체 글자: 원래 이름에서 확장자 제외 (붙여넣은 캡처는 image.png → "image")
    const alt = (file.name || '이미지').replace(/\.[^.]+$/, '').replace(/[[\]]/g, '')
    // 업로드하는 동안 사용자가 계속 입력했을 수 있으므로, 위치가 아니라 자리 표시 글자를 찾아 바꿈
    content.value = (content.value ?? '').replace(placeholder, `![${alt}](${url})`)
  } catch (error) {
    content.value = (content.value ?? '').replace(placeholder, '')
    toast.error(error.message)
  }
}

// 커서 위치에 글자 넣기 (이미지는 앞뒤 줄을 띄워 한 줄을 차지하게)
async function insertAtCursor(text) {
  const el = textarea.value
  const value = content.value ?? ''
  const start = el ? el.selectionStart : value.length
  const end = el ? el.selectionEnd : value.length
  // 앞 글자가 줄바꿈이 아니면 줄을 바꾸고 넣음
  const before = start > 0 && value[start - 1] !== '\n' ? '\n' : ''
  const inserted = `${before}${text}\n`
  content.value = value.slice(0, start) + inserted + value.slice(end)

  // 커서를 넣은 글자 뒤로 옮겨 바로 이어서 쓸 수 있게
  await nextTick()
  if (el) {
    el.focus()
    el.setSelectionRange(start + inserted.length, start + inserted.length)
  }
}

// 서식 버튼을 눌렀을 때: 선택한 글자를 서식 기호로 감쌈
async function applyTool(tool) {
  const el = textarea.value
  if (!el) return

  const value = content.value ?? ''
  // 선택 영역 시작·끝 위치
  let start = el.selectionStart
  const end = el.selectionEnd

  // 제목·목록처럼 줄 앞에 붙는 서식은 선택 위치가 줄 중간이어도 그 줄의 맨 앞에 붙임
  if (tool.line) {
    start = value.lastIndexOf('\n', start - 1) + 1
  }

  // 감쌀 글자 (선택한 게 없으면 예시 글자)
  const selected = value.slice(start, end) || tool.sample
  // 새 본문 = 앞부분 + 기호 + 글자 + 기호 + 뒷부분
  content.value = value.slice(0, start) + tool.before + selected + tool.after + value.slice(end)

  // 화면이 갱신된 뒤 감싼 글자를 다시 선택 상태로 만들어 바로 이어서 입력할 수 있게 함
  await nextTick()
  el.focus()
  el.setSelectionRange(start + tool.before.length, start + tool.before.length + selected.length)
}
</script>

<template>
  <div class="markdown-editor">
    <div class="editor-toolbar">
      <!-- 작성 / 미리보기 탭 -->
      <div class="tabs" role="tablist">
        <button type="button" role="tab" :aria-selected="mode === 'write'" :class="{ active: mode === 'write' }"
          @click="mode = 'write'">작성</button>
        <button type="button" role="tab" :aria-selected="mode === 'preview'" :class="{ active: mode === 'preview' }"
          @click="mode = 'preview'">미리보기</button>
      </div>

      <!-- 서식 버튼 (작성 탭에서만) -->
      <div v-if="mode === 'write'" class="tools">
        <button v-for="tool in tools" :key="tool.label" type="button" class="tool-button" :title="tool.title"
          @click="applyTool(tool)">{{ tool.label }}</button>
        <!-- 이미지 버튼: 숨겨 둔 파일 선택 창을 엶 (붙여넣기·끌어다 놓기도 가능) -->
        <button type="button" class="tool-button" title="이미지 (캡처를 붙여넣거나 끌어다 놓아도 돼요)"
          @click="fileInput?.click()">이미지</button>
        <input ref="fileInput" type="file" accept="image/png,image/jpeg,image/gif,image/webp" multiple hidden
          @change="onFileChosen" />
      </div>
    </div>

    <!-- 작성 탭: 입력칸 -->
    <textarea v-show="mode === 'write'" :id="inputId" ref="textarea" v-model="content" :rows="rows"
      :placeholder="placeholder" :class="{ dragging }" @paste="onPaste" @drop="onDrop" @dragover="onDragOver"
      @dragleave="dragging = false"></textarea>

    <!-- 미리보기 탭: 저장했을 때와 같은 모양 -->
    <div v-if="mode === 'preview'" class="preview">
      <MarkdownView :source="content" empty-text="미리 볼 내용이 없습니다." />
    </div>

    <p class="markdown-hint">
      Markdown을 지원해요: <code># 제목</code> <code>**굵게**</code> <code>- 목록</code>
      <code>`코드`</code> <code>[링크](주소)</code> <code>```코드 블록```</code>
      · 캡처한 이미지는 <kbd>Ctrl</kbd>+<kbd>V</kbd>로 바로 붙여넣기
    </p>
  </div>
</template>

<style scoped>
.markdown-editor {
  border: 1px solid #e7e5ef;
  border-radius: 8px;
  background: #fff;
  overflow: hidden;
}

/* 탭과 서식 버튼 줄 */
.editor-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 6px 8px;
  border-bottom: 1px solid #efedf5;
  background: #faf9fd;
}

.tabs,
.tools {
  display: flex;
  gap: 4px;
}

.tabs button,
.tool-button {
  padding: 5px 10px;
  border: 1px solid transparent;
  border-radius: 6px;
  background: transparent;
  color: #6c6880;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}

/* 선택된 탭 */
.tabs button.active {
  border-color: #e2ddfa;
  background: #fff;
  color: #5b4bd6;
  font-weight: 600;
}

.tool-button {
  min-width: 34px;
  font-weight: 600;
}

.tabs button:hover,
.tool-button:hover {
  background: #f1eefc;
}

/* 입력칸: 바깥 테두리를 컴포넌트가 가지므로 자체 테두리는 없앰 */
textarea {
  display: block;
  width: 100%;
  min-height: 200px;
  padding: 12px 13px;
  border: 0;
  outline: none;
  resize: vertical;
  color: #35324b;
  font: inherit;
  line-height: 1.8;
  box-sizing: border-box;
}

.preview {
  min-height: 200px;
  padding: 14px 16px;
}

/* 문법 안내 */
.markdown-hint {
  margin: 0;
  padding: 7px 12px;
  border-top: 1px solid #efedf5;
  color: #9a96ad;
  font-size: 12px;
}

/* 이미지를 끌어다 놓는 중: 입력칸을 강조 */
textarea.dragging {
  background: #f6f3ff;
  outline: 2px dashed #8b7cf6;
  outline-offset: -6px;
}
.markdown-hint kbd {
  padding: 0 4px;
  border: 1px solid #dcd8e8;
  border-radius: 3px;
  background: #fff;
  font: inherit;
  font-size: 11px;
}
.markdown-hint code {
  margin-right: 4px;
  padding: 1px 5px;
  border-radius: 4px;
  background: #f1eff9;
  font-size: 11.5px;
}
</style>
