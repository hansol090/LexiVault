<script setup>
// [리뷰] redirect 쿼리를 '/'로 시작할 때만 허용한 처리 좋음(외부 URL로 보내는 오픈 리다이렉트 방지).
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '../api/auth'
// [리뷰:낮음] vue-router import가 두 줄로 나뉨. import { useRoute, useRouter } from 'vue-router' 한 줄로 합치기.
import { useRoute } from 'vue-router'

const route = useRoute()

const router = useRouter()
const email = ref('')
const password = ref('')
const errorMessage = ref('')
const loading = ref(false)

async function handleLogin() {
    errorMessage.value = ''
    loading.value = true

    try {
        await login({
            email: email.value.trim(),
            password: password.value,
        })

        const redirect = route.query.redirect

        await router.push(
            // [리뷰:낮음] '//'로 시작하는 값도 통과함. vue-router가 앱 내부 경로로 처리해서 실제 위험은 낮지만 !redirect.startsWith('//') 조건을 추가하면 더 확실함.
            typeof redirect === 'string' && redirect.startsWith('/')
                ? redirect
                : '/',
        )
    } catch (error) {
        errorMessage.value = error.message || '로그인에 실패했습니다.'
    } finally {
        loading.value = false
    }
}
</script>

<template>
    <main class="auth-page">
        <!--
          [리뷰:중간] 회원가입 후 /login?registered=true 로 이동하지만 이 화면에서 안내가 없음.
          route.query.registered === 'true' 일 때 '회원가입이 완료되었습니다. 로그인해 주세요.' 문구를 보여주면 흐름이 자연스러움.
          (SignupView의 successMessage는 곧바로 페이지를 이동해서 사실상 보이지 않음)
        -->
        <form class="auth-card" @submit.prevent="handleLogin">
            <div class="brand-icon">L</div>
            <h1>LexiVault</h1>
            <p class="subtitle">나만의 지식 라이브러리에 로그인하세요.</p>

            <label for="email">이메일</label>
            <input id="email" v-model="email" type="email" autocomplete="email" placeholder="name@example.com"
                required />

            <label for="password">비밀번호</label>
            <input id="password" v-model="password" type="password" autocomplete="current-password"
                placeholder="비밀번호를 입력하세요" required />

            <p v-if="errorMessage" class="error-message" role="alert">
                {{ errorMessage }}
            </p>

            <button type="submit" :disabled="loading">
                {{ loading ? '로그인 중...' : '로그인' }}
            </button>

            <p class="bottom-text">
                아직 계정이 없으신가요?
                <RouterLink to="/signup">회원가입</RouterLink>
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
