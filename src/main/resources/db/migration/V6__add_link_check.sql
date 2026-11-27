-- V6: 깨진 링크 검사 상태 (매일 새벽 링크를 확인해 연속 2번 열리지 않으면 깨진 링크로 표시)

-- 깨진 링크인지
ALTER TABLE link_archives ADD COLUMN broken BOOLEAN NOT NULL DEFAULT FALSE;
-- 연속으로 열리지 않은 횟수
ALTER TABLE link_archives ADD COLUMN fail_count INTEGER NOT NULL DEFAULT 0;
-- 마지막으로 확인한 시각 (NULL = 아직 확인 안 함 → 먼저 확인)
ALTER TABLE link_archives ADD COLUMN last_checked_at TIMESTAMP(6);
-- 마지막 확인 실패 이유
ALTER TABLE link_archives ADD COLUMN check_message VARCHAR(300);

-- 검사 순서(오래 확인 안 한 것부터) 조회용 인덱스
CREATE INDEX idx_link_archives_last_checked ON link_archives (last_checked_at NULLS FIRST, id);
