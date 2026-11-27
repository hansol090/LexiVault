<template>
  <!--
    [리뷰:참고] 지금은 페이지마다 레이아웃이 따로라 RouterView만으로 충분.
    상세/등록 화면에도 사이드바를 보여주려면 AppLayout 컴포넌트로 감싸는 구조를 고려.
  -->
  <RouterView />
  <!-- 앱 전체 공통: 토스트 알림, 확인 모달 (어느 화면에서든 toast.success(), confirmDialog()로 사용) -->
  <ToastHost />
  <ConfirmDialog />
</template>

<script setup>
// 화면 아래 토스트 알림 영역
import ToastHost from '@/components/ToastHost.vue'
// 확인 모달 (브라우저 기본 confirm 대신)
import ConfirmDialog from '@/components/ConfirmDialog.vue'
</script>
