import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      // '@'를 src 폴더로 매핑 (Vue 프로젝트에서 흔히 쓰는 설정)
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    // 개발 서버(5173)로 온 /api 요청을 백엔드(8080)로 넘겨줌
    // → 브라우저 입장에서 화면과 API가 같은 주소가 되어 CORS가 필요 없고, 리프레시 토큰 쿠키도 그대로 오감
    // (운영에서는 Nginx가 같은 역할을 함)
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
