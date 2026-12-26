-- V4__lost_found_workflow.sql
-- Adds claim/return/close workflow fields and status history audit trail
-- for lost_found_items.

ALTER TABLE lost_found_items
    ADD COLUMN IF NOT EXISTS location_text VARCHAR(160),
    ADD COLUMN IF NOT EXISTS image_url     TEXT,
    ADD COLUMN IF NOT EXISTS claimed_by    BIGINT REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS claimed_at    TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS claim_note    VARCHAR(300),
    ADD COLUMN IF NOT EXISTS returned_at   TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS closed_at     TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_lost_found_claimed_by
    ON lost_found_items(claimed_by, updated_at DESC)
    WHERE claimed_by IS NOT NULL;

CREATE TABLE IF NOT EXISTS lost_found_status_history (
    id          BIGSERIAL PRIMARY KEY,
    item_id     BIGINT       NOT NULL REFERENCES lost_found_items(id) ON DELETE CASCADE,
    from_status VARCHAR(20)  CHECK (from_status IS NULL OR from_status IN ('OPEN', 'CLAIMED', 'RETURNED', 'CLOSED')),
    to_status   VARCHAR(20)  NOT NULL CHECK (to_status IN ('OPEN', 'CLAIMED', 'RETURNED', 'CLOSED')),
    changed_by  BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    note        VARCHAR(300),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_lf_history_item
    ON lost_found_status_history(item_id, created_at DESC);

