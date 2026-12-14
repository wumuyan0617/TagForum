-- 测试用建表脚本（H2，MySQL 兼容模式）。
-- 与 01-schema.sql 字段保持一致，只是去掉了 MySQL 专有的 ENGINE/COMMENT/ON UPDATE 语法。
CREATE TABLE IF NOT EXISTS t_user (
    id            BIGINT       AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(32)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    nickname      VARCHAR(32)  NOT NULL,
    role          VARCHAR(10)  NOT NULL DEFAULT 'USER',
    status        VARCHAR(10)  NOT NULL DEFAULT 'NORMAL',
    mute_until    TIMESTAMP    NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS t_section (
    id          BIGINT      AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(32) NOT NULL,
    description VARCHAR(200) NULL,
    sort_order  INT         NOT NULL DEFAULT 0,
    created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_section_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS t_post (
    id            BIGINT       AUTO_INCREMENT PRIMARY KEY,
    section_id    BIGINT       NOT NULL,
    user_id       BIGINT       NOT NULL,
    title         VARCHAR(100) NOT NULL,
    content       VARCHAR(65535) NOT NULL,
    view_count    INT          NOT NULL DEFAULT 0,
    comment_count INT          NOT NULL DEFAULT 0,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_section_created ON t_post (section_id, created_at);
CREATE INDEX IF NOT EXISTS idx_post_created ON t_post (created_at);
CREATE INDEX IF NOT EXISTS idx_user ON t_post (user_id);

CREATE TABLE IF NOT EXISTS t_tag (
    id         BIGINT      AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(20) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_tag_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS t_post_tag (
    post_id BIGINT NOT NULL,
    tag_id  BIGINT NOT NULL,
    PRIMARY KEY (post_id, tag_id)
);

CREATE TABLE IF NOT EXISTS t_comment (
    id                  BIGINT        AUTO_INCREMENT PRIMARY KEY,
    post_id             BIGINT        NOT NULL,
    user_id             BIGINT        NOT NULL,
    parent_id           BIGINT        NULL,
    reply_to_comment_id BIGINT        NULL,
    content             VARCHAR(1000) NOT NULL,
    created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_post_created ON t_comment (post_id, created_at);
CREATE INDEX IF NOT EXISTS idx_parent ON t_comment (parent_id);

CREATE TABLE IF NOT EXISTS t_comment_like (
    comment_id BIGINT    NOT NULL,
    user_id    BIGINT    NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (comment_id, user_id)
);
