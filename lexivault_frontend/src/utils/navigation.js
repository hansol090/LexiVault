// 화면 이동 관련 공통 함수

// "돌아가기" 버튼용: 바로 전 화면이 앱 안의 화면이면 브라우저 뒤로 가기처럼 그 화면으로 돌아감
// (예: /?tag=Spring 에서 상세로 왔다면 태그 필터 상태 그대로 복귀)
// 새 탭에서 바로 열었거나 이전 화면이 로그인 화면이면 기본 주소(fallback)로 이동
export function goBackOr(router, fallback = '/') {
  // Vue Router가 브라우저 기록(history.state)에 저장해 둔 "바로 전 주소"
  const previous = window.history.state?.back

  // 앱 안의 화면이고, 로그인·회원가입 화면이 아니면 뒤로 가기
  if (typeof previous === 'string' && !previous.startsWith('/login') && !previous.startsWith('/signup')) {
    router.back()
    return
  }

  // 그 외에는 기본 주소로 이동
  router.push(fallback)
}
