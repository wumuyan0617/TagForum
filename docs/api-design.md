# TagForum 接口设计（REST API）

> 第 1 周冻结的接口契约，前后端并行开发的依据。路径前缀统一 `/api`。

## 0. 通用约定

**统一响应结构**

```json
{
  "code": 0,
  "message": "ok",
  "data": { }
}
```

**错误码**

| code | 含义 |
|---|---|
| 0 | 成功 |
| 40001 | 参数校验失败 |
| 40101 | 未登录 / token 失效 |
| 40301 | 无权限（非本人或非管理员） |
| 40302 | 账号被封禁或禁言中 |
| 40401 | 资源不存在 |
| 50000 | 服务端内部错误 |

**认证**：登录成功返回 JWT，后续请求头带 `Authorization: Bearer <token>`。标注 🔒 的接口需登录，标注 👑 的需管理员角色。

**分页**：列表接口统一用 `page`（从 1 开始）、`size`（默认 20），返回 `data: { list: [...], total, page, size }`。帖子评论额外返回 `rootTotal`，见第 4 节。

---

## 1. 账号与权限（模块①）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 登录，返回 token + 用户信息 |
| POST | `/api/auth/logout` 🔒 | 退出（前端清 token，后端可记录） |
| GET | `/api/users/me` 🔒 | 当前用户信息 |
| PUT | `/api/users/me` 🔒 | 修改昵称 / 密码 |

**POST /api/auth/register**

用户名为 3～32 位英文字母、数字或下划线，昵称必填且最多 32 位。注册密码和新密码均为 8～32 位，不能全为空白。校验失败返回 `40001`。

`PUT /api/users/me` 修改密码时同时提交 `oldPassword` 和 `newPassword`。仅修改昵称时只需提交 `nickname`。登录和原密码校验兼容已有账号。

```jsonc
// 请求
{ "username": "abc123", "password": "P@ssw0rd", "nickname": "小A" }
// 响应 data
{ "id": 1, "username": "abc123", "nickname": "小A", "role": "USER" }
```

**POST /api/auth/login**

```jsonc
// 请求
{ "username": "abc123", "password": "P@ssw0rd" }
// 响应 data
{ "token": "eyJhbGc...", "user": { "id": 1, "nickname": "小A", "role": "USER" } }
```

---

## 2. 分区与帖子（模块②）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/sections` | 分区列表（首页展示） |
| GET | `/api/sections/{id}/posts` | 分区内帖子列表，`sort=new|hot` |
| POST | `/api/posts` 🔒 | 发帖（携带 1～3 个标签） |
| GET | `/api/posts/{id}` | 帖子详情（浏览量 +1） |
| PUT | `/api/posts/{id}` 🔒 | 编辑自己的帖 |
| DELETE | `/api/posts/{id}` 🔒 | 删除自己的帖 |

**GET /api/sections/{id}/posts?sort=hot&page=1&size=20**

```jsonc
// data.list 元素
{
  "id": 101, "title": "求助：这个配置怎么改",
  "author": { "id": 1, "nickname": "小A" },
  "sectionId": 3, "sectionName": "技术", "tags": [{ "id": 5, "name": "技术" }],
  "commentCount": 12, "viewCount": 340, "createdAt": "2026-07-01T10:00:00"
}
```

**POST /api/posts**

```jsonc
// 请求（tagIds 与 newTags 可混合，解析为标签 ID 并去重后总数为 1~3）
{ "sectionId": 3, "title": "...", "content": "...",
  "tagIds": [5], "newTags": ["新手求助"] }
// 响应 data：列表项的全部字段，加上 content 和 updatedAt
```

编辑接口接受同样的字段，省略的字段保留原值。传入 `tagIds` 或 `newTags` 时，
按本次请求的标签完整替换旧关联，替换后仍须有 1～3 个不同标签。禁言用户可浏览及删除自己的帖子，发帖和编辑返回 `40302`。

---

## 3. 标签与检索（模块③）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/tags/hot` | 返回关联至少一篇帖子的前 10 个标签，按帖数倒序 |
| GET | `/api/tags?keyword=` | 按关键词搜已有标签（发帖打标时的候选，解决 Issue #1 缺口3）：名称模糊匹配，最多 10 个，按帖数倒序；`keyword` 为空时等价于 `/tags/hot`。返回 `[{ id, name, postCount }]` |
| GET | `/api/tags/{id}/posts` | 标签聚合页：含该标签的帖，跨分区 |
| GET | `/api/search` | 统一检索入口 |

**GET /api/search**

| 参数 | 说明 |
|---|---|
| `keyword` | 匹配标题 + 正文（模糊） |
| `tagId` | 按标签过滤（可选） |
| `sectionId` | 按分区过滤（可选） |
| `sort` | `new`（默认）/ `hot`（评论+浏览加权） |
| `page` / `size` | 分页 |

例：`GET /api/search?keyword=配置&tagId=5&sort=new` → 返回标准分页帖子列表。

---

## 4. 评论、楼中楼与点赞（模块④）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/posts/{id}/comments` | 楼层列表（按时间分页），楼中楼随楼层返回 |
| POST | `/api/posts/{id}/comments` 🔒 | 发表评论（一级楼层） |
| POST | `/api/comments/{id}/replies` 🔒 | 回复某条评论 → 楼中楼 |
| DELETE | `/api/comments/{id}` 🔒 | 删除自己的评论 |
| POST | `/api/comments/{id}/like` 🔒 | 点赞 / 取消点赞（toggle） |

**点赞与楼中楼口径（冻结，Issue #1 缺口5）**：`POST /api/comments/{id}/like` 仅支持一级楼层，`id` 为楼中楼时返回 `40001`；楼中楼无独立点赞与分页（随所属楼层一起返回）；删除一级楼层会级联删除其全部楼中楼，`commentCount` 按实际删除条数扣减。

**GET /api/posts/{id}/comments?page=1&size=10**

返回 `{list, total, rootTotal, page, size}`。`list` 为当前页的一级楼层，按 `createdAt`、`id` 升序排列，楼中楼嵌在 `replies` 中。`total` 包含回复，`rootTotal` 只计一级楼层。分页器按 `ceil(rootTotal / size)` 计算页数。

例如一层有 10 条回复且每页 10 层时，`total=11`，`rootTotal=1`，只有一页。请求超出范围的页码时，`list` 为空，两个计数保持不变。

```jsonc
// data.list 元素（一级楼层）
{
  "id": 501, "postId": 101, "content": "顶一下",
  "author": { "id": 2, "nickname": "小B" },
  "likeCount": 3, "liked": false, "createdAt": "2026-07-01T11:00:00",
  "replies": [   // 楼中楼
    { "id": 502, "content": "同意", "replyToNickname": "小B",
      "author": { "id": 3, "nickname": "小C" }, "createdAt": "..." }
  ]
}
```

**POST /api/comments/{id}/replies**

```jsonc
// 请求：{ "content": "同意", "replyToCommentId": 502 }
// 路径 {id} = 在哪条楼层下回复；replyToCommentId 可选，表示楼中楼里具体回复谁
// 不传 replyToCommentId 就回复楼层主
```

---

## 5. 管理入口（模块⑤）👑

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/admin/sections` | 新建分区 |
| PUT | `/api/admin/sections/{id}` | 编辑分区（改名/描述/排序） |
| DELETE | `/api/admin/sections/{id}` | 删除分区（需处理分区下帖子） |
| DELETE | `/api/admin/posts/{id}` | 删除违规帖（任意作者） |
| DELETE | `/api/admin/comments/{id}` | 删除违规评论 |
| GET | `/api/admin/comments` | **评论审核列表**（原设计漏定义，按 B 的管理页需求补） |
| POST | `/api/admin/users/{id}/mute` | 禁言 / 解禁 |
| GET | `/api/admin/users` | 用户列表（含状态），支持关键字搜索 |

**GET /api/admin/comments?keyword=&page=1&size=20**

```jsonc
// data.list 元素
{ "id": 501, "postId": 101, "postTitle": "求助：这个配置怎么改",
  "content": "顶一下", "author": { "id": 2, "nickname": "小B" },
  "createdAt": "2026-07-01T11:00:00" }
```

`keyword` 匹配评论正文；帖子已被删除时 `postTitle` 为 `"（帖子已删除）"`。

**POST /api/admin/users/{id}/mute**

```jsonc
// 请求：{ "muted": true, "hours": 24 }   hours 省略 = 永久禁言
// 响应 data：{ "id": 7, "nickname": "小D", "muted": true, "muteUntil": null }
```

永久禁言和解禁均清空 `muteUntil`，避免沿用上次限时禁言的截止时间。被禁言用户调用发帖 / 评论接口返回 `40302`。

---

## 6. 字段字典（贯穿各接口）

```jsonc
// user        { id, username, nickname, role: "USER"|"ADMIN", muted, muteUntil }
// section     { id, name, description, postCount, sortOrder }
// post        { id, sectionId, authorId, title, content, tags[], viewCount, commentCount, createdAt, updatedAt }
// tag         { id, name, postCount }
// comment     { id, postId, authorId, parentId, replyToCommentId, content, likeCount, createdAt }
```

> 变更约定：字段新增可直接补充；字段删除 / 改名 / 语义变化，须在周会同步并更新本文件。

---

## 7. 契约冻结补充（第 1 周由成员 A 拍板）

以下是原设计里没写、但三个人都会踩到的细节。**已按此实现，改动需周会同步。**

### 7.1 计数类字段的来源

| 字段 | 来源 | 谁维护 |
|---|---|---|
| `post.commentCount` | `t_post.comment_count` 冗余列 | 评论增删时由评论服务同步（+1 / 按实际删除条数扣减，兜底不小于 0） |
| `section.postCount` | 实时 `COUNT(t_post)` | 读接口现算，不冗余列 |
| `tag.postCount` | 实时 `COUNT(t_post_tag)` | 同上 |
| `comment.likeCount` | 实时 `COUNT(t_comment_like)` | 同上 |

为什么只有 `post.commentCount` 冗余："最热"排序是 `comment_count*3 + view_count`，必须在 SQL 里排，
不能每条帖子现算一次；其余计数只在列表/详情页展示，实时 COUNT 足够。

### 7.2 禁言语义（含已登录用户的旧 token）

- 处于禁言 = `status='MUTED'` 且（`mute_until IS NULL` 表示永久，或 `mute_until > NOW()`）；**到期自动视为未禁言**，不写定时任务。
- 禁言用户仍可登录、浏览、看评论；发帖 / 编辑帖子 / 发评论 / 回复返回 `40302`。
- 后端拦截器**每次请求回查数据库**的角色与状态，因此禁言后已登录用户的旧 token 立即不能发言，前端不需要强制刷新。
- 发帖、编辑帖子、发评论和回复使用 `@RequireNotMuted`。

### 7.3 删除语义

| 操作 | 行为 |
|---|---|
| 删除一级楼层（本人或管理员） | 连带删除它的楼中楼与点赞，`comment_count` 按实际删除条数扣减 |
| 删除楼中楼 | 只删这一条 |
| 管理员删帖 | 连带删除该帖全部评论、点赞、`t_post_tag` 关联 |
| 删除分区 | 分区下**还有帖子时拒绝**，返回 `40001`；空分区才允许删 |

### 7.4 鉴权注解约定（后端）

| 注解 | 未满足时返回 | 用在哪 |
|---|---|---|
| `@RequireLogin` | `40101` | 所有标 🔒 的接口 |
| `@RequireAdmin` | `40301` | `/api/admin/**` 整个类 |
| `@RequireNotMuted` | `40302` | 发帖、编辑帖子、发评论、回复 |

### 7.5 管理端补充约定

- `POST /api/admin/users/{id}/mute`：`{muted:true, hours:24}`，`hours` 省略 = 永久；`muted:false` = 解禁。**不能对自己禁言**（返回 `40001`），**也不能禁言其他管理员**（返回 `40301`）。
- `GET /api/admin/users`：`keyword` 同时匹配 `username` 与 `nickname`；`page/size` 同第 0 节约定，`size` 上限 100。
- 管理员账号**不写进 init.sql**：后端启动时自动创建（默认 `admin` / `admin123`，演示前改密码，见 `application.yml` 的 `tagforum.admin`）。

### 7.6 前端要按此渲染的字段细节

- 时间字段统一 ISO-8601 字符串，如 `2026-07-01T10:00:00`（前端直接 `new Date()` 或 dayjs 均可）。
- `author` 对象只有 `{id, nickname}`；用户已注销时 `nickname` 为 `"已注销用户"`。
- `GET /api/posts/{id}/comments` 返回**分页结构** `{list, total, rootTotal, page, size}`：
  `list` 是当前页的一级楼层（楼中楼嵌在 `replies` 里），
  `total` 是**评论总数（含楼中楼）**，用于展示评论数。`rootTotal` 是一级楼层总数，用于分页。
- 用户对象（`me` / 登录 / 注册）返回 `{id, username, nickname, role, muted, muteUntil}`，
  `muted` 表示当前是否真的处于禁言期（到期自动为 false）。
- 点赞接口返回 `{liked, likeCount}`，前端直接用返回值覆盖按钮状态，不要自己 +1。
- 评论列表未登录时 `liked` 恒为 `false`，`likeCount` 仍正确。
