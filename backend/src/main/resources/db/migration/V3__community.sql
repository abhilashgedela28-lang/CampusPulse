-- V3__community_platform.sql

-- ------------------------------------------------------------
-- 1. Collapse roles to USER and ADMIN
-- ------------------------------------------------------------

ALTER TABLE users
DROP CONSTRAINT IF EXISTS users_role_check;

-- Add the role column, or convert an old PostgreSQL enum column to varchar.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'users'
          AND column_name = 'role'
    ) THEN
ALTER TABLE users ADD COLUMN role VARCHAR(20);
ELSE
ALTER TABLE users ALTER COLUMN role DROP DEFAULT;
ALTER TABLE users ALTER COLUMN role TYPE VARCHAR(20) USING role::text;
END IF;
END $$;

-- Preserve an existing admin before converting everyone else to USER.
DO $$
BEGIN
    IF to_regclass('user_roles') IS NOT NULL
       AND to_regclass('roles') IS NOT NULL THEN
        EXECUTE $sql$
UPDATE users u
SET role = 'ADMIN'
WHERE EXISTS (
    SELECT 1
    FROM user_roles ur
             JOIN roles r ON r.id = ur.role_id
    WHERE ur.user_id = u.id
      AND UPPER(r.name) IN ('ADMIN', 'ROLE_ADMIN')
)
    $sql$;
END IF;
END $$;

UPDATE users
SET role = 'USER'
WHERE role IS NULL
   OR role <> 'ADMIN';

-- Only one admin is allowed: keep the oldest, demote any others.
UPDATE users
SET role = 'USER'
WHERE role = 'ADMIN'
  AND id <> (SELECT MIN(id) FROM users WHERE role = 'ADMIN');

ALTER TABLE users
    ALTER COLUMN role SET DEFAULT 'USER';

ALTER TABLE users
    ALTER COLUMN role SET NOT NULL;

ALTER TABLE users
    ADD CONSTRAINT users_role_check
        CHECK (role IN ('USER', 'ADMIN'));

CREATE UNIQUE INDEX uq_single_admin
    ON users (role)
    WHERE role = 'ADMIN';

-- email_verified is for limiting cash requests to verified accounts.
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS avatar_url TEXT;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS email_verified BOOLEAN NOT NULL DEFAULT FALSE;

DROP TABLE IF EXISTS user_roles;
DROP TABLE IF EXISTS roles;


-- ------------------------------------------------------------
-- 2. Admin settings
-- ------------------------------------------------------------

CREATE TABLE app_settings (
                              setting_key   VARCHAR(80) PRIMARY KEY,
                              setting_value JSONB       NOT NULL,
                              updated_by    BIGINT      REFERENCES users(id) ON DELETE SET NULL,
                              updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO app_settings (setting_key, setting_value)
VALUES ('cash_request_max_amount', '500');


-- ------------------------------------------------------------
-- 3. Media metadata (image files are stored outside the database)
-- ------------------------------------------------------------

CREATE TABLE media_objects (
                               id            BIGSERIAL PRIMARY KEY,
                               owner_id      BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                               storage_key   TEXT         NOT NULL UNIQUE,
                               original_name VARCHAR(255),
                               content_type  VARCHAR(100) NOT NULL,
                               size_bytes    BIGINT       NOT NULL CHECK (size_bytes > 0),
                               width_px      INTEGER      CHECK (width_px > 0),
                               height_px     INTEGER      CHECK (height_px > 0),
                               created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_media_objects_owner
    ON media_objects(owner_id, created_at DESC);


-- ------------------------------------------------------------
-- 4. Campus places
-- ------------------------------------------------------------

CREATE TABLE campus_places (
                               id          BIGSERIAL PRIMARY KEY,
                               name        VARCHAR(120) NOT NULL,
                               category    VARCHAR(20)  NOT NULL
                                   CHECK (category IN ('CANTEEN', 'CAFE', 'WIFI_SPOT',
                                                       'RELAX_SPOT', 'LIBRARY', 'OTHER')),
                               building    VARCHAR(80),
                               floor       VARCHAR(20),
                               description TEXT,
                               latitude    NUMERIC(9, 6) CHECK (latitude BETWEEN -90 AND 90),
                               longitude   NUMERIC(9, 6) CHECK (longitude BETWEEN -180 AND 180),
                               radius_m    INTEGER       NOT NULL DEFAULT 30 CHECK (radius_m > 0),
                               wifi_ssid   VARCHAR(80),
                               capacity    INTEGER       CHECK (capacity > 0),
                               is_active   BOOLEAN       NOT NULL DEFAULT TRUE,
                               created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_places_category
    ON campus_places(category)
    WHERE is_active;


-- ------------------------------------------------------------
-- 5. Posts, photos, comments, likes
-- ------------------------------------------------------------

CREATE TABLE posts (
                       id          BIGSERIAL PRIMARY KEY,
                       author_id   BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                       place_id    BIGINT      REFERENCES campus_places(id) ON DELETE SET NULL,
                       kind        VARCHAR(20) NOT NULL DEFAULT 'GENERAL'
                           CHECK (kind IN ('GENERAL', 'WIFI_SPOT', 'RELAX_SPOT')),
                       body        TEXT        NOT NULL,
                       wifi_rating SMALLINT    CHECK (wifi_rating BETWEEN 1 AND 5),
                       is_deleted  BOOLEAN     NOT NULL DEFAULT FALSE,
                       created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
                       updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
                       CONSTRAINT chk_wifi_rating_kind
                           CHECK (wifi_rating IS NULL OR kind = 'WIFI_SPOT')
);

CREATE INDEX idx_posts_feed
    ON posts(created_at DESC)
    WHERE NOT is_deleted;

CREATE INDEX idx_posts_place
    ON posts(place_id, created_at DESC)
    WHERE NOT is_deleted;

CREATE INDEX idx_posts_author
    ON posts(author_id, created_at DESC)
    WHERE NOT is_deleted;

CREATE TABLE post_photos (
                             id         BIGSERIAL PRIMARY KEY,
                             post_id    BIGINT      NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
                             media_id   BIGINT      NOT NULL REFERENCES media_objects(id) ON DELETE CASCADE,
                             caption    VARCHAR(200),
                             sort_order SMALLINT    NOT NULL DEFAULT 0,
                             created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_post_photos_post
    ON post_photos(post_id, sort_order);

CREATE INDEX idx_post_photos_media
    ON post_photos(media_id);

CREATE TABLE post_comments (
                               id         BIGSERIAL PRIMARY KEY,
                               post_id    BIGINT      NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
                               author_id  BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                               body       TEXT        NOT NULL,
                               is_deleted BOOLEAN     NOT NULL DEFAULT FALSE,
                               created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_post_comments_post
    ON post_comments(post_id, created_at)
    WHERE NOT is_deleted;

CREATE TABLE post_likes (
                            post_id    BIGINT      NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
                            user_id    BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                            created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
                            PRIMARY KEY (post_id, user_id)
);


-- ------------------------------------------------------------
-- 6. Lost and found
-- ------------------------------------------------------------

CREATE TABLE lost_found_items (
                                  id          BIGSERIAL PRIMARY KEY,
                                  reporter_id BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                  place_id    BIGINT       REFERENCES campus_places(id) ON DELETE SET NULL,
                                  item_type   VARCHAR(10)  NOT NULL CHECK (item_type IN ('LOST', 'FOUND')),
                                  title       VARCHAR(120) NOT NULL,
                                  description TEXT,
                                  occurred_at TIMESTAMPTZ,
                                  status      VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                                      CHECK (status IN ('OPEN', 'CLAIMED', 'RETURNED', 'CLOSED')),
                                  created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
                                  updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_lost_found_status
    ON lost_found_items(status, created_at DESC);

CREATE INDEX idx_lost_found_reporter
    ON lost_found_items(reporter_id, created_at DESC);

CREATE TABLE lost_found_photos (
                                   id         BIGSERIAL PRIMARY KEY,
                                   item_id    BIGINT      NOT NULL REFERENCES lost_found_items(id) ON DELETE CASCADE,
                                   media_id   BIGINT      NOT NULL REFERENCES media_objects(id) ON DELETE CASCADE,
                                   sort_order SMALLINT    NOT NULL DEFAULT 0,
                                   created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_lost_found_photos_item
    ON lost_found_photos(item_id, sort_order);

CREATE INDEX idx_lost_found_photos_media
    ON lost_found_photos(media_id);


-- ------------------------------------------------------------
-- 7. Cash requests (maximum amount is enforced in the service)
-- ------------------------------------------------------------

CREATE TABLE cash_requests (
                               id           BIGSERIAL PRIMARY KEY,
                               requester_id BIGINT        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                               amount       NUMERIC(10,2) NOT NULL CHECK (amount > 0),
                               purpose      VARCHAR(240)  NOT NULL,
                               status       VARCHAR(20)   NOT NULL DEFAULT 'OPEN'
                                   CHECK (status IN ('OPEN', 'ACCEPTED', 'COMPLETED', 'CANCELLED')),
                               accepted_by  BIGINT        REFERENCES users(id) ON DELETE SET NULL,
                               accepted_at  TIMESTAMPTZ,
                               expires_at   TIMESTAMPTZ   NOT NULL DEFAULT (now() + INTERVAL '24 hours'),
                               created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
                               CONSTRAINT chk_cash_acceptor
                                   CHECK (accepted_by <> requester_id),
                               CONSTRAINT chk_cash_expiry
                                   CHECK (expires_at > created_at)
);

CREATE INDEX idx_cash_requests_open
    ON cash_requests(created_at DESC)
    WHERE status = 'OPEN';

CREATE INDEX idx_cash_requests_requester
    ON cash_requests(requester_id, created_at DESC);

CREATE INDEX idx_cash_requests_acceptor
    ON cash_requests(accepted_by, created_at DESC)
    WHERE accepted_by IS NOT NULL;


-- ------------------------------------------------------------
-- 8. Live crowd count (current place only, no movement history)
-- ------------------------------------------------------------

CREATE TABLE place_presence (
                                user_id      BIGINT      PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
                                place_id     BIGINT      NOT NULL REFERENCES campus_places(id) ON DELETE CASCADE,
                                last_seen_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_place_presence_live
    ON place_presence(place_id, last_seen_at);

CREATE VIEW live_place_occupancy AS
SELECT
    p.id              AS place_id,
    p.name            AS place_name,
    p.category,
    p.capacity,
    COUNT(pp.user_id) AS people_present
FROM campus_places p
         LEFT JOIN place_presence pp
                   ON pp.place_id = p.id
                       AND pp.last_seen_at > now() - INTERVAL '15 minutes'
        WHERE p.is_active
        GROUP BY p.id;


-- ------------------------------------------------------------
-- 9. Reports of bad content
-- ------------------------------------------------------------

CREATE TABLE reports (
                         id          BIGSERIAL PRIMARY KEY,
                         reporter_id BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                         target_type VARCHAR(20)  NOT NULL
                             CHECK (target_type IN ('POST', 'COMMENT', 'LOST_FOUND', 'CASH_REQUEST')),
                         target_id   BIGINT       NOT NULL,
                         reason      VARCHAR(240) NOT NULL,
                         status      VARCHAR(20)  NOT NULL DEFAULT 'OPEN'
                             CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED')),
                         created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
                         UNIQUE (reporter_id, target_type, target_id)
);

CREATE INDEX idx_reports_open
    ON reports(created_at)
    WHERE status = 'OPEN';