// [리뷰:중간] DashboardView.vue에 들어 있는 전역 스타일(:root, body, 폰트 @import)을
// src/assets/main.css 로 분리하고 여기서 import './assets/main.css' 하는 걸 권장 (DashboardView <style> 코멘트 참고).
import { createApp } from 'vue'
import App from './App.vue'
import router from './router'


createApp(App).use(router).mount('#app')