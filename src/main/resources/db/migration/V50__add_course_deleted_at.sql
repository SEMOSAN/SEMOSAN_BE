-- 관리자가 지운 코스는 숨김 처리한다. NULL 이면 노출 중, 값이 있으면 숨긴 시각.
-- 숨긴 코스도 기존 등산 기록·리뷰·게시글이 FK 로 참조하므로 row 는 남겨 둔다.
ALTER TABLE courses ADD COLUMN IF NOT EXISTS deleted_at timestamp(6);
