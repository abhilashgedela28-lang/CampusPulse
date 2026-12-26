CREATE TABLE departments (
                             id          BIGSERIAL PRIMARY KEY,
                             name        VARCHAR(100) NOT NULL UNIQUE,
                             code        VARCHAR(20)  NOT NULL UNIQUE,
                             created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE TABLE roles (
                       id    BIGSERIAL PRIMARY KEY,
                       name  VARCHAR(30) NOT NULL UNIQUE
);

CREATE TABLE users (
                       id             BIGSERIAL PRIMARY KEY,
                       full_name      VARCHAR(120) NOT NULL,
                       email          VARCHAR(150) NOT NULL UNIQUE,
                       password_hash  VARCHAR(255) NOT NULL,
                       department_id  BIGINT REFERENCES departments(id),
                       enabled        BOOLEAN   NOT NULL DEFAULT TRUE,
                       created_at     TIMESTAMP NOT NULL DEFAULT NOW(),
                       updated_at     TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE user_roles (
                            user_id  BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                            role_id  BIGINT NOT NULL REFERENCES roles(id),
                            PRIMARY KEY (user_id, role_id)
);

CREATE INDEX idx_users_department ON users(department_id);

INSERT INTO roles (name) VALUES
                             ('STUDENT'), ('FACULTY'), ('HOD'), ('WARDEN'), ('ADMIN');