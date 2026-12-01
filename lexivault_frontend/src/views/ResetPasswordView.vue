<script setup>
// 새 비밀번호 설정: 메일 링크(/reset-password?token=...)로 들어오는 화면
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { confirmPasswordReset } from '../api/auth'

const route = useRoute()
const router = useRouter()

// 주소의 토큰 (없으면 잘못 들어온 것)
const token = computed(() => (typeof route.query.token === 'string' ? route.query.token : ''))
const newPassword = ref('')
const confirmPassword = ref('')
const errorMessage = ref('')
const loading = ref(false)

async function handleSubmit() {
    errorMessage.value = ''
    // 서버에 보내기 전에 화면에서 먼저 확인 (회원가입과 같은 규칙)
    if (newPassword.value.length < 8 || newPassword.value.length > 72) {
        errorMessage.value = '비밀번호는 8~72자여야 해요.'
        return
    }
    if (newPassword.value !== confirmPassword.value) {
        errorMessage.value = '두 비밀번호가 서로 달라요.'
        return
    }
    loading.value = true
    try {
        await confirmPasswordReset({ token: token.value, newPassword: newPassword.value })
        // 완료 → 로그인 화면에서 안내 문구 표시
        await router.replace({ name: 'login', query: { reset: 'done' } })
    } catch (error) {
        errorMessage.value = error.message || '비밀번호를 바꾸지 못했어요.'
    } finally {
        loading.value = false
    }
}
</script>

<template>
    <main class="auth-page">
        <form class="auth-card" @submit.prevent="handleSubmit">
            <div class="brand-icon">L</div>
            <h1>새 비밀번호 설정</h1>
            <p class="subtitle">바꾸고 나면 로그인된 모든 기기에서 로그아웃돼요.</p>

            <!-- 토큰 없이 들어온 경우 -->
            <template v-if="!token">
                <p class="error-message" role="alert">재설정 링크가 올바르지 않아요. 메일의 링크를 다시 눌러 주세요.</p>
                <RouterLink to="/forgot-password">재설정 메일 다시 받기</RouterLink>
            </template>

            <template v-else>
                <label for="new-password">새 비밀번호</label>
                <input id="new-password" v-model="newPassword" type="password" autocomplete="new-password"
                    placeholder="8자 이상" required />

                <label for="confirm-password">새 비밀번호 확인</label>
                <input id="confirm-password" v-model="confirmPassword" type="password" autocomplete="new-password"
                    placeholder="한 번 더 입력" required />

                <p v-if="errorMessage" class="error-message" role="alert">
                    {{ errorMessage }}
                    <!-- 만료·사용된 링크면 다시 받는 길 안내 -->
                    <RouterLink v-if="errorMessage.includes('재설정 링크')" to="/forgot-password">다시 요청하기</RouterLink>
                </p>

                <button type="submit" :disabled="loading">
                    {{ loading ? '바꾸는 중...' : '비밀번호 바꾸기' }}
                </button>
            </template>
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
</style>
