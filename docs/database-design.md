# TagForum 数据库设计（MySQL 8）

库名 `tagforum`，字符集 `utf8mb4`，表名 `t_` 前缀。主键统一 `id BIGINT AUTO_INCREMENT`。

## 表关系总览

```
t_user ──1:N──► t_post ──N:1──► t_section
                  │
                  ├──1:N──► t_comment ──(parent_id 自关联：楼中楼)
                  │            └──1:N──► t_comment_like
                  └──N:M──► t_tag  (via t_post_tag)
```

- 一个分区有多个帖子；一个帖子属于一个分区。
- 一个帖子有多个楼层（评论）；楼中楼用评论自关联表示。
- 一个帖子 1～3 个标签；一个标签可属于多个帖子（跨分区聚合）。

## 表结构

### t_user（用户）

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK | |
| username | VARCHAR(32) UNIQUE | 登录名 |
| password_hash | VARCHAR(100) | BCrypt 哈希，禁止明文 |
| nickname | VARCHAR(32) | 昵称 |
| role | VARCHAR(10) | `USER` / `ADMIN` |
| status | VARCHAR(10) | `NORMAL` / `MUTED`（禁言） |
| mute_until | DATETIME NULL | 禁言截止时间，NULL = 永久（仅配合 MUTED） |
| created_at | DATETIME | |

索引：`uk_username(username)`。

### t_section（分区）

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK | |
| name | VARCHAR(32) UNIQUE | 分区名（如 游戏/技术/生活） |
| description | VARCHAR(200) | 简介 |
| sort_order | INT | 首页展示顺序 |
| created_at | DATETIME | |

### t_post（帖子 / 楼）

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK | |
| section_id | BIGINT | FK → t_section |
| user_id | BIGINT | FK → t_user（作者） |
| title | VARCHAR(100) | |
| content | TEXT | 正文 |
| view_count | INT | 浏览量，默认 0 |
| comment_count | INT | **评论数冗余列**，默认 0；评论增删时由评论服务维护，供"最热"排序直接用 |
| created_at / updated_at | DATETIME | |

索引包括 `idx_section_created(section_id, created_at)`（分区最新列表）、`idx_post_created(created_at)`（全站最新列表）和 `idx_user(user_id)`。最新列表先按 `created_at DESC, id DESC` 分页查 ID，再批量补齐展示字段。关键字仍用 `LIKE` 匹配标题和正文的子串。

> `comment_count` 是第 1 周冻结时补的列（对应 api-design.md 7.1）：原设计漏了它，
> 而"最热"排序要用 `comment_count*3 + view_count`，不冗余就得在列表 SQL 里做 COUNT 子查询。

### t_tag（标签）

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK | |
| name | VARCHAR(20) UNIQUE | |
| created_at | DATETIME | |

### t_post_tag（帖子-标签 关联表）

| 字段 | 类型 | 说明 |
|---|---|---|
| post_id | BIGINT | |
| tag_id | BIGINT | |

主键：`(post_id, tag_id)`；索引 `idx_tag(tag_id)`（标签聚合页反查帖子）。

### t_comment（评论 / 楼层 / 楼中楼）

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT PK | |
| post_id | BIGINT | FK → t_post |
| user_id | BIGINT | 作者 |
| parent_id | BIGINT NULL | NULL = 一级楼层；非 NULL = 楼中楼，指向所属一级楼层 |
| reply_to_comment_id | BIGINT NULL | 楼中楼内二次回复时，被回复的那条评论（仅展示用） |
| content | VARCHAR(1000) | |
| created_at | DATETIME | |

索引：`idx_post_created(post_id, created_at)`、`idx_parent(parent_id)`。

### t_comment_like（点赞）

| 字段 | 类型 | 说明 |
|---|---|---|
| comment_id | BIGINT | |
| user_id | BIGINT | |
| created_at | DATETIME | |

主键 `(comment_id, user_id)` 天然去重；取消点赞即删行。点赞数可实时 `COUNT`，量大时在 t_comment 冗余 `like_count` 列。

## 种子数据（init.sql 建议内容）

```sql
-- 3 个示例分区
INSERT INTO t_section (name, description, sort_order) VALUES
  ('技术', '编程、软硬件与技术话题', 1),
  ('游戏', '游戏讨论与攻略', 2),
  ('生活', '日常与兴趣分享', 3);

-- 1 个管理员账号（密码哈希上线前必须重置，username=admin）
-- INSERT INTO t_user (username, password_hash, nickname, role) VALUES (...);

-- 若干热门标签
INSERT INTO t_tag (name) VALUES ('新手求助'), ('经验分享'), ('资源推荐');
```

## 设计说明（够用原则）

- 不建物理外键约束也可（MyBatis 层保证一致性），但字段和索引要齐。
- "最热"排序：MVP 用 `comment_count*3 + view_count` 加权即可，不引入复杂热度算法。
- 全文检索：万级帖子 `LIKE '%kw%'` 配合分页可接受；不够再上 FULLTEXT 索引。
