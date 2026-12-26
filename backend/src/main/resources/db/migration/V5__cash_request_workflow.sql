-- V5__cash_request_workflow.sql
-- Adds direction (UPI_TO_CASH / CASH_TO_UPI), meetup/image/note/timestamp fields,
-- and a status history audit table for cash_requests.

ALTER TABLE cash_requests
    ADD COLUMN IF NOT EXISTS direction       VARCHAR(20)  NOT NULL DEFAULT 'UPI_TO_CASH',
    ADD COLUMN IF NOT EXISTS meetup_location VARCHAR(160),
    ADD COLUMN IF NOT EXISTS image_url       TEXT,
    ADD COLUMN IF NOT EXISTS accept_note     VARCHAR(300),
    ADD COLUMN IF NOT EXISTS completed_at    TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS cancelled_at    TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now();

ALTER TABLE cash_requests
    DROP CONSTRAINT IF EXISTS chk_cash_direction;

ALTER TABLE cash_requests
    ADD CONSTRAINT chk_cash_direction
        CHECK (direction IN ('UPI_TO_CASH', 'CASH_TO_UPI'));

CREATE INDEX IF NOT EXISTS idx_cash_requests_direction_status
    ON cash_requests(direction, status, created_at DESC);

CREATE TABLE IF NOT EXISTS cash_request_status_history (
    id          BIGSERIAL PRIMARY KEY,
    request_id  BIGINT       NOT NULL REFERENCES cash_requests(id) ON DELETE CASCADE,
    from_status VARCHAR(20)  CHECK (from_status IS NULL OR from_status IN ('OPEN', 'ACCEPTED', 'COMPLETED', 'CANCELLED')),
    to_status   VARCHAR(20)  NOT NULL CHECK (to_status IN ('OPEN', 'ACCEPTED', 'COMPLETED', 'CANCELLED')),
    changed_by  BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    note        VARCHAR(300),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_cash_history_request
    ON cash_request_status_history(request_id, created_at DESC);

