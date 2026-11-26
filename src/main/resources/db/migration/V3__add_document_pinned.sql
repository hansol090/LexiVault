-- V3: 자료 즐겨찾기(상단 고정) — 고정한 "시각"을 저장
-- NULL이면 고정 안 함, 값이 있으면 그 시각에 고정함 → 고정한 순서대로 정렬할 수 있음
ALTER TABLE documents ADD COLUMN pinned_at TIMESTAMP(6);

-- 목록 정렬이 "고정한 순서(먼저 고정한 것부터, 고정 안 한 자료는 뒤) → 최신순"으로 바뀌어서
-- V1의 인덱스를 같은 순서의 인덱스로 교체
DROP INDEX idx_documents_user_created;
CREATE INDEX idx_documents_user_pinned_created
    ON documents (user_id, pinned_at ASC NULLS LAST, created_at DESC, id DESC);
