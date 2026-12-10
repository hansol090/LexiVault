-- V10: 서버가 UTC로 돌던 동안 LocalDateTime.now()로 저장된 시각을 한국 시간(+9시간)으로 보정
-- (이번 버전부터 JVM 기본 시간대를 Asia/Seoul로 맞춰서, 앞으로 저장되는 값은 처음부터 한국 시간)
-- Clock 빈(한국 시간)으로 저장하던 컬럼(AI 요약 생성 시각, 링크 가져온 시각, 복습 시각, 업로드 시각, 재설정 토큰)은 이미 맞아서 건드리지 않음

-- 자료: 등록일 · 수정일 · 고정 시각
UPDATE documents SET created_at = created_at + INTERVAL '9 hours',
                     updated_at = updated_at + INTERVAL '9 hours',
                     pinned_at  = pinned_at  + INTERVAL '9 hours';

-- 회원 · 태그 · 복습 일정 · 링크 보관본: 만든 시각
UPDATE users            SET created_at = created_at + INTERVAL '9 hours';
UPDATE tags             SET created_at = created_at + INTERVAL '9 hours';
UPDATE review_schedules SET created_at = created_at + INTERVAL '9 hours';
UPDATE link_archives    SET created_at = created_at + INTERVAL '9 hours';

-- 리프레시 토큰: 발급 · 만료 시각 (만료 판정도 이제 한국 시간 기준이라 함께 옮겨야 로그인이 9시간 일찍 풀리지 않음)
UPDATE refresh_tokens   SET created_at = created_at + INTERVAL '9 hours',
                            expires_at = expires_at + INTERVAL '9 hours';
