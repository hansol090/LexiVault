<script setup>
// 비밀번호 찾기: 이메일을 입력하면 재설정 링크가 담긴 메일을 보냄
import { ref } from 'vue'
import { requestPasswordReset } from '../api/auth'

const email = ref('')
// 요청 완료 여부 (완료되면 폼 대신 안내 문구 표시)
const sent = ref(false)
const errorMessage = ref('')
// 서버에 메일 계정이 없을 때(데모 서버) 보여 줄 안내 (오류가 아니라 안내라서 따로 표시)
const disabledMessage = ref('')
const loading = ref(false)

async function handleSubmit() {
    errorMessage.value = ''
    disabledMessage.value = ''
    loading.value = true
    try {
        await requestPasswordReset(email.value.trim())
        sent.value = true
    } catch (error) {
        // 503 MAIL_DISABLED: 메일 발송이 꺼진 서버
        if (error.status === 503) {
            disabledMessage.value = error.message
            return
        }
        errorMessage.value = error.message || '요청에 실패했어요. 잠시 후 다시 시도해 주세요.'
    } finally {
        loading.value = false
    }
}
</script>

<template>
    <main class="auth-page">
        <form class="auth-card" @submit.prevent="handleSubmit">
            <div class="brand-icon">L</div>
            <h1>비밀번호 찾기</h1>
            <p class="subtitle">가입한 이메일로 비밀번호 재설정 링크를 보내 드려요.</p>

            <!-- 보낸 뒤: 가입 여부를 알려 주지 않도록 항상 같은 문구 -->
            <template v-if="sent">
                <p class="notice-message" role="status">
                    <b>{{ email }}</b>(으)로 가입된 계정이 있다면 재설정 메일을 보냈어요.
                    메일의 링크는 30분 동안 한 번만 쓸 수 있어요. 메일이 안 보이면 스팸함도 확인해 주세요.
                </p>
                <button type="button" class="secondary" @click="sent = false">다른 이메일로 다시 보내기</button>
            </template>

            <template v-else>
                <label for="email">이메일</label>
                <input id="email" v-model="email" type="email" autocomplete="email" placeholder="name@example.com"
                    required />

                <p v-if="disabledMessage" class="notice-message" role="status">{{ disabledMessage }}</p>
                <p v-if="errorMessage" class="error-message" role="alert">{{ errorMessage }}</p>

                <button type="submit" :disabled="loading">
                    {{ loading ? '보내는 중...' : '재설정 메일 보내기' }}
                </button>
            </template>

            <p class="bottom-text">
                비밀번호가 생각났나요?
                <RouterLink to="/login">로그인</RouterLink>
            </p>
        </form>
    </main>
</template>

<style scoped>
.auth-page {
    min-height: 100vh;
    display: grid;
    place-items: center;
    padding: 24px;
    background: #f8f8fc;
    font-family: 'Noto Sans KR', sans-serif;
    color: #25243a;
}

.auth-card {
    width: 100%;
    max-width: 400px;
    padding: 36px;
    border: 1px solid #ecebf3;
    border-radius: 16px;
    background: white;
    box-shadow: 0 12px 35px #30205b0b;
}

.brand-icon {
    display: grid;
    place-items: center;
    width: 42px;
    height: 42px;
    border-radius: 13px;
    color: white;
    background: linear-gradient(140deg, #8a72f7, #6550db);
    font-size: 22px;
    font-weight: 700;
}

h1 {
    margin: 18px 0 8px;
    font-size: 25px;
}

.subtitle {
    margin: 0 0 28px;
    color: #89869c;
    font-size: 12px;
}

label {
    display: block;
    margin: 17px 0 8px;
    font-size: 12px;
    font-weight: 600;
}

input {
    width: 100%;
    padding: 12px;
    border: 1px solid #e5e3ef;
    border-radius: 8px;
    outline-color: #7865df;
    font: inherit;
    font-size: 13px;
}

button {
    width: 100%;
    margin-top: 22px;
    padding: 13px;
    border: 0;
    border-radius: 8px;
    color: white;
    background: #7160df;
    font-weight: 600;
    cursor: pointer;
}

button:disabled {
    opacity: .6;
    cursor: wait;
}

.error-message {
    color: #d94343;
    font-size: 12px;
}

/* 회원가입 완료·로그인 만료 안내 박스 */
.notice-message {
    margin: -12px 0 4px;
    padding: 10px 12px;
    border-radius: 8px;
    color: #4b3fb0;
    background: #f1effd;
    font-size: 12px;
}

.bottom-text {
    margin: 22px 0 0;
    text-align: center;
    color: #89869c;
    font-size: 12px;
}

a {
    color: #6d59d7;
    font-weight: 600;
    text-decoration: none;
}

/* 보조 버튼 (다시 보내기) */
button.secondary {
    color: #6d59d7;
    background: #f1effd;
}

.notice-message {
    margin: 12px 0 0;
    line-height: 1.6;
}
</style>
