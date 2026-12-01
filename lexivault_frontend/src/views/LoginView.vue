<script setup>
// [리뷰] redirect 쿼리를 '/'로 시작할 때만 허용한 처리 좋음(외부 URL로 보내는 오픈 리다이렉트 방지).
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login } from '../api/auth'

// 현재 주소 정보 (쿼리 값을 읽기 위해 사용)
const route = useRoute()
// 화면 이동에 사용
const router = useRouter()
const email = ref('')
const password = ref('')
// "로그인 상태 유지" (공용 PC에서는 끄도록 기본값은 꺼짐)
const rememberMe = ref(false)
const errorMessage = ref('')
const loading = ref(false)

// 다른 화면에서 넘어온 이유에 따라 로그인 폼 위에 보여줄 안내 문구
const noticeMessage = computed(() => {
    // 토큰 만료로 튕겨 온 경우 (client.js나 라우터 가드가 expired=1을 붙여 보냄)
    if (route.query.expired === '1') {
        return '로그인이 만료되었습니다. 다시 로그인해 주세요.'
    }
    // 비밀번호 재설정 직후 넘어온 경우 (ResetPasswordView가 reset=done을 붙여 보냄)
    if (route.query.reset === 'done') {
        return '비밀번호를 바꿨어요. 새 비밀번호로 로그인해 주세요.'
    }
    // 회원가입 직후 넘어온 경우 (SignupView가 registered=true를 붙여 보냄)
    if (route.query.registered === 'true') {
        return '회원가입이 완료되었습니다. 로그인해 주세요.'
    }
    // 그 외에는 안내 없음
    return ''
})

async function handleLogin() {
    errorMessage.value = ''
    loading.value = true

    try {
        await login({
            email: email.value.trim(),
            password: password.value,
            rememberMe: rememberMe.value,
        })

        const redirect = route.query.redirect

        await router.push(
            // 앱 내부 경로('/'로 시작, '//'는 제외)일 때만 그 주소로, 아니면 대시보드로 이동 (외부 사이트로 보내는 공격 방지)
            typeof redirect === 'string' && redirect.startsWith('/') && !redirect.startsWith('//')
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
        <form class="auth-card" @submit.prevent="handleLogin">
            <div class="brand-icon">L</div>
            <h1>LexiVault</h1>
            <p class="subtitle">나만의 지식 라이브러리에 로그인하세요.</p>

            <!-- 회원가입 완료·로그인 만료 안내 (해당할 때만 표시) -->
            <p v-if="noticeMessage" class="notice-message" role="status">
                {{ noticeMessage }}
            </p>

            <label for="email">이메일</label>
            <input id="email" v-model="email" type="email" autocomplete="email" placeholder="name@example.com"
                required />

            <label for="password">비밀번호</label>
            <input id="password" v-model="password" type="password" autocomplete="current-password"
                placeholder="비밀번호를 입력하세요" required />

            <!-- 로그인 상태 유지 + 비밀번호 찾기 -->
            <div class="login-options">
                <label class="remember">
                    <input v-model="rememberMe" type="checkbox" />
                    로그인 상태 유지
                </label>
                <RouterLink to="/forgot-password" class="forgot-link">비밀번호를 잊으셨나요?</RouterLink>
            </div>
            <p v-if="rememberMe" class="remember-hint">14일 동안 로그인이 유지돼요. 공용 PC에서는 체크하지 마세요.</p>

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

/* 회원가입 완료·로그인 만료 안내 박스 */
.notice-message {
    margin: -12px 0 4px;
    padding: 10px 12px;
    border-radius: 8px;
    color: #4b3fb0;
    background: #f1effd;
    font-size: 12px;
}

/* 로그인 상태 유지 체크박스와 비밀번호 찾기 링크를 한 줄에 */
.login-options {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-top: 14px;
}

.remember {
    display: flex;
    align-items: center;
    gap: 6px;
    margin: 0;
    color: #5f5c75;
    font-weight: 500;
    cursor: pointer;
}

.remember input {
    width: auto;
    margin: 0;
    accent-color: #7160df;
}

.forgot-link {
    font-size: 12px;
    font-weight: 500;
}

.remember-hint {
    margin: 6px 0 0;
    color: #a09db3;
    font-size: 11px;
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
