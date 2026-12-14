-- =====================================================================
-- TagForum 建表脚本（成员 A 维护：schema 是所有模块的上游，改动需周会同步）
-- 执行顺序：01-schema.sql（本文件）→ 02-seed.sql（成员 C 维护种子数据）
-- 字符集 utf8mb4，表名 t_ 前缀，主键统一 BIGINT AUTO_INCREMENT
-- =====================================================================

-- 用户
CREATE TABLE IF NOT EXISTS t_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    username      VARCHAR(32)  NOT NULL COMMENT '登录名',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希，禁止明文',
    nickname      VARCHAR(32)  NOT NULL COMMENT '昵称',
    role          VARCHAR(10)  NOT NULL DEFAULT 'USER' COMMENT 'USER / ADMIN',
    status        VARCHAR(10)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL / MUTED',
    mute_until    DATETIME     NULL COMMENT '禁言截止时间；NULL 且 MUTED 表示永久',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='用户';

-- 分区
CREATE TABLE IF NOT EXISTS t_section (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    name        VARCHAR(32) NOT NULL COMMENT '分区名，如 技术/游戏/生活',
    description VARCHAR(200) NULL COMMENT '简介',
    sort_order  INT         NOT NULL DEFAULT 0 COMMENT '首页展示顺序',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_section_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='分区';

-- 帖子（楼）
CREATE TABLE IF NOT EXISTS t_post (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    section_id    BIGINT       NOT NULL COMMENT '所属分区',
    user_id       BIGINT       NOT NULL COMMENT '作者',
    title         VARCHAR(100) NOT NULL,
    content       TEXT         NOT NULL,
    view_count    INT          NOT NULL DEFAULT 0,
    -- 设计决策 D1：冗余评论数，由评论服务增删时维护，供"最热"排序直接用
    comment_count INT          NOT NULL DEFAULT 0,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_section_created (section_id, created_at),
    KEY idx_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='帖子';

-- 标签
CREATE TABLE IF NOT EXISTS t_tag (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    name       VARCHAR(20) NOT NULL,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tag_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='标签';

-- 帖子-标签关联
CREATE TABLE IF NOT EXISTS t_post_tag (
    post_id BIGINT NOT NULL,
    tag_id  BIGINT NOT NULL,
    PRIMARY KEY (post_id, tag_id),
    KEY idx_tag (tag_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='帖子标签关联';

-- 评论（一级楼层 + 楼中楼）
CREATE TABLE IF NOT EXISTS t_comment (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    post_id             BIGINT        NOT NULL,
    user_id             BIGINT        NOT NULL COMMENT '作者',
    parent_id           BIGINT        NULL COMMENT 'NULL=一级楼层；非 NULL=楼中楼，指向一级楼层 id',
    reply_to_comment_id BIGINT        NULL COMMENT '楼中楼里被回复的评论 id，仅展示用',
    content             VARCHAR(1000) NOT NULL,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_post_created (post_id, created_at),
    KEY idx_parent (parent_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='评论';

-- 评论点赞（联合主键天然去重，取消点赞即删行）
CREATE TABLE IF NOT EXISTS t_comment_like (
    comment_id BIGINT   NOT NULL,
    user_id    BIGINT   NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (comment_id, user_id),
    KEY idx_like_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='评论点赞';

-- 说明：关键字检索索引（FULLTEXT + ngram 或 LIKE）由成员 C 在确定检索方案后追加，
-- 避免此处提前定死实现方式。参考 docs/database-design.md 的"全文检索"一节。
