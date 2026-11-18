// 앱 전체 공통 스타일 (폰트, 기본 여백 등)을 가장 먼저 불러옴
import './assets/main.css'
import { createApp } from 'vue'
import App from './App.vue'
import router from './router'


createApp(App).use(router).mount('#app')