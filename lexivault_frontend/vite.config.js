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
  }
})