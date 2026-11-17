import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// https://vitejs.dev/config/
export default defineConfig({
  // [리뷰:중간] 개발 서버 proxy를 쓰면 프론트에서 '/api/...' 상대경로로 호출할 수 있고 CORS 설정도 필요 없어짐:
  //   server: {
  //     proxy: { '/api': 'http://localhost:8080' },
  //   },
  // [리뷰:낮음] '@' alias 설정 좋음. 다만 views에서 '../api' 와 '@/api' import가 섞여 있으니 하나로 통일 권장.
  plugins: [vue()],
  resolve: {
    alias: {
      // '@'를 src 폴더로 매핑 (Vue 프로젝트에서 흔히 쓰는 설정)
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  }
})