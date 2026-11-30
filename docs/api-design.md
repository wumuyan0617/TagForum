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

**分页**：列表接口统一用 `page`（从 1 开始）、`size`（默认 20），返回 `data: { list: [...], total, page, size }`。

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
  "sectionId": 3, "tags": [{ "id": 5, "name": "技术" }],
  "commentCount": 12, "viewCount": 340, "createdAt": "2026-07-01T10:00:00"
}
```

**POST /api/posts**

```jsonc
// 请求（tagIds 与 newTags 二选一或混合，总数 1~3）
{ "sectionId": 3, "title": "...", "content": "...",
  "tagIds": [5], "newTags": ["新手求助"] }
// 响应 data：完整 post 对象
```

---

## 3. 标签与检索（模块③）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/tags/hot` | 热门标签 Top N（按帖数） |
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
| GET | `/api/posts/{id}/comments` | 楼层列表（按时间），楼中楼随楼层返回 |
| POST | `/api/posts/{id}/comments` 🔒 | 发表评论（一级楼层） |
| POST | `/api/comments/{id}/replies` 🔒 | 回复某条评论 → 楼中楼 |
| DELETE | `/api/comments/{id}` 🔒 | 删除自己的评论 |
| POST | `/api/comments/{id}/like` 🔒 | 点赞 / 取消点赞（toggle） |

**GET /api/posts/{id}/comments**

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

---

## 5. 管理入口（模块⑤）👑

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/admin/sections` | 新建分区 |
| PUT | `/api/admin/sections/{id}` | 编辑分区（改名/描述/排序） |
| DELETE | `/api/admin/sections/{id}` | 删除分区（需处理分区下帖子） |
| DELETE | `/api/admin/posts/{id}` | 删除违规帖（任意作者） |
| DELETE | `/api/admin/comments/{id}` | 删除违规评论 |
| POST | `/api/admin/users/{id}/mute` | 禁言 / 解禁 |
| GET | `/api/admin/users` | 用户列表（含状态），支持关键字搜索 |

**POST /api/admin/users/{id}/mute**

```jsonc
// 请求：{ "muted": true, "hours": 24 }   hours 省略 = 永久禁言
// 响应 data：{ "id": 7, "nickname": "小D", "muted": true, "muteUntil": null }
```

被禁言用户调用发帖 / 评论接口返回 `40302`。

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
