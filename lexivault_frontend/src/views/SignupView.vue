
<script setup>
// [리뷰] 서버와 같은 비밀번호 길이 규칙(8~72자)을 클라이언트에서도 검사한 점 좋음.
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { signup } from '../api/auth'

const router = useRouter()
const name = ref('')
const email = ref('')
const password = ref('')
const errorMessage = ref('')
// [리뷰:낮음] 성공 직후 바로 /login으로 이동해서 successMessage는 거의 보이지 않음.
// 이 상태와 템플릿의 success-message를 제거하고, LoginView에서 registered 쿼리로 안내하는 방식으로 정리 권장.
const successMessage = ref('')
const loading = ref(false)

async function handleSignup() {
  errorMessage.value = ''
  successMessage.value = ''

  // [리뷰:낮음] 이름이 공백만('   ')이면 required는 통과하지만 trim 후 빈 값이 되어 서버 @NotBlank에서 실패함.
  // if (!name.value.trim()) 검사도 추가 권장.
  if (password.value.length < 8 || password.value.length > 72) {
    errorMessage.value = '비밀번호는 8~72자로 입력해 주세요.'
    return
  }

  loading.value = true

  try {
    const message = await signup({
      name: name.value.trim(),
      email: email.value.trim(),
      password: password.value,
    })

    successMessage.value = message || '회원가입이 완료되었습니다.'

    // 회원가입 성공 후 로그인 화면으로 이동
    await router.push({
      path: '/login',
      query: { registered: 'true' },
    })
  } catch (error) {
    errorMessage.value = error.message || '회원가입에 실패했습니다.'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="auth-page">
    <form class="auth-card" @submit.prevent="handleSignup">
      <div class="brand-icon">L</div>
      <h1>계정 만들기</h1>
      <p class="subtitle">LexiVault에서 나만의 지식 공간을 시작하세요.</p>

      <label for="name">이름</label>
      <input
        id="name"
        v-model="name"
        type="text"
        maxlength="100"
        autocomplete="name"
        placeholder="이름을 입력하세요"
        required
      />

      <label for="email">이메일</label>
      <input
        id="email"
        v-model="email"
        type="email"
        maxlength="255"
        autocomplete="email"
        placeholder="name@example.com"
        required
      />

      <label for="password">비밀번호</label>
      <input
        id="password"
        v-model="password"
        type="password"
        minlength="8"
        maxlength="72"
        autocomplete="new-password"
        placeholder="8~72자 비밀번호"
        required
      />

      <p v-if="errorMessage" class="error-message" role="alert">
        {{ errorMessage }}
      </p>

      <p v-if="successMessage" class="success-message">
        {{ successMessage }}
      </p>

      <button type="submit" :disabled="loading">
        {{ loading ? '가입 중...' : '회원가입' }}
      </button>

      <p class="bottom-text">
        이미 계정이 있으신가요?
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
h1 { margin: 18px 0 8px; font-size: 25px; }
.subtitle { margin: 0 0 24px; color: #89869c; font-size: 12px; }
label { display: block; margin: 16px 0 8px; font-size: 12px; font-weight: 600; }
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
button:disabled { opacity: .6; cursor: wait; }
.error-message, .success-message { font-size: 12px; }
.error-message { color: #d94343; }
.success-message { color: #21875d; }
.bottom-text { margin: 22px 0 0; text-align: center; color: #89869c; font-size: 12px; }
a { color: #6d59d7; font-weight: 600; text-decoration: none; }
</style>
