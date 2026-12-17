# 成员 A 交接说明（给 B / C / D）

> 五个模块的后端和前端页面均已实现。当前工作区有 36 个后端接口测试，其中账号 9 个、评论 10 个、管理 10 个、内容 7 个。
> 接口字段与业务规则见 [API 设计](api-design.md)，分工见 [项目排期](progress.md)。

## 0. 一分钟了解现状

```
backend/
├─ pom.xml                    Spring Boot 3.3.0 + MyBatis-Plus 3.5.7 + JWT + H2(测试)
├─ src/main/java/com/tagforum/backend/
│  ├─ BackendApplication.java @MapperScan
│  ├─ common/                 ApiResponse / ErrorCode / BizException / JwtUtil
│  │                          CurrentUser / LoginInterceptor / 3 个鉴权注解
│  ├─ config/                 PasswordConfig / MybatisPlusConfig / WebMvcConfig
│  │                          AdminAccountInitializer
│  ├─ entity/  mapper/        7 张表的实体与 Mapper（**共享底座，别另建**）
│  ├─ dto/                    VOs 与请求体
│  ├─ service/                AuthService / CommentService / AdminService / PostService / PostQueryService
│  └─ controller/             AuthController / UserController
│                             CommentController / AdminController / SectionController / PostController / SearchController
├─ src/main/resources/
│  ├─ application.yml
│  └─ db/01-schema.sql        建表（A 维护）
│     db/02-seed.sql          种子数据（C 维护）
│     db/03-post-created-index.sql   最新帖子索引
└─ src/test/                  H2 接口测试，mvn test 直接跑，不需要 Docker
```

**接口前缀**：`server.servlet.context-path: /api`，Controller 里不要再写 `/api`。

**统一响应**：所有接口返回 `{code, message, data}`，HTTP 状态码恒为 200，前端只判断 `code`。

### 0.1 模块边界

| 成员 | 当前实现 |
|---|---|
| A | 账号、评论与管理服务，公共层、表结构、接口约定 |
| B | 账号页、评论组件、后台管理、前端公共组件与 Mock |
| C | `SectionController`、`PostController`、`SearchController`、`PostService`、`PostQueryService`，负责分区、帖子、标签和检索 |
| D | 首页、分区、帖子详情与编辑、标签和检索页面，负责联调与交付 |

`PostService` 与管理端共用 `AdminService.deletePost` 清理关联数据。`CommentService` 同步维护 `t_post.comment_count`，包括一级楼层和楼中楼。帖子详情查询已实现浏览量递增。

## 1. 给 C（后端搭档）

### 1.1 可以直接用的地基

| 你需要的 | 在哪 | 怎么用 |
|---|---|---|
| 统一返回 | `common/ApiResponse` | Controller 直接 `return ApiResponse.ok(data);` |
| 业务异常 | `common/BizException` | `throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");` |
| 错误码 | `common/ErrorCode` | 只用枚举里已有的，别自己编数字 |
| 当前登录用户 | `common/CurrentUser` | `Long uid = CurrentUser.requireId();`（未登录抛 40101） |
| 鉴权注解 | `common/annotation/*` | 见 1.2 |
| JWT | `common/JwtUtil` | 发帖不需要你签 token，登录接口已由 A 实现 |
| 实体/Mapper | `entity/` `mapper/` | 7 张表**全部建好**，直接注入 `PostMapper` 等，不要重复建 |
| 分页返回 | `dto/PageVO` | `PageVO.of(list, total, page, size)` |
| 分区 VO | `dto/SectionVO` | 含 `postCount`，首页直接复用 |

### 1.2 你的接口必须加注解（否则鉴权不生效）

```java
@PostMapping("/posts")
@RequireLogin        // 未登录 40101
@RequireNotMuted     // 禁言中 40302 ← 漏加这个，禁言功能就是摆设
public ApiResponse<PostVO> create(@Valid @RequestBody CreatePostReq req) { ... }
```

| 你的接口 | 需要的注解 |
|---|---|
| `POST /api/posts` | `@RequireLogin` + `@RequireNotMuted` |
| `PUT /api/posts/{id}` | `@RequireLogin` + `@RequireNotMuted` |
| `DELETE /api/posts/{id}` | `@RequireLogin` |
| `GET /api/sections`、`GET /api/sections/{id}/posts`、`GET /api/posts/{id}`、`GET /api/tags/**`、`GET /api/search` | 不需要（游客可看） |

### 1.3 "最热"排序直接用冗余列（已按 D1 拍板）

`t_post.comment_count` 已建好，由评论服务实时维护（发评论 +1、删评论按条数扣减）。
你的排序 SQL 直接写：

```sql
ORDER BY (comment_count * 3 + view_count) DESC, created_at DESC, id DESC
```

不要再写 `(SELECT COUNT(*) FROM t_comment ...)` 子查询。

### 1.4 其它约定

- 分页参数统一 `page`（从 1 开始）、`size`（默认 20），返回 `PageVO`。
- `section.postCount` / `tag.postCount` **不冗余**，用 `COUNT` 现算（数据量小，够用）。
- 用 `LambdaQueryWrapper` 而不是手写字符串条件，避免拼接错误。
- 表结构改动必须先找 A：那是所有人的上游。

### 1.5 数据库初始化

Compose 挂载 `backend/src/main/resources/db/` 目录。首次初始化时依次执行 `01-schema.sql`、`02-seed.sql`、`03-post-created-index.sql`。已有数据库的索引检查方法见 [后端说明](../backend/README.md)。

---

## 2. 给 B（前端搭档）

### 2.1 账号与登录态

注册用户名仅允许 3～32 位英文字母、数字和下划线。注册密码和修改后的新密码为 8～32 位，不能全为空白。既有账号可继续用原密码登录。

`POST /api/auth/login` 返回：

```jsonc
{ "code": 0, "data": { "token": "eyJ...", "user": { "id": 1, "username": "abc", "nickname": "小A", "role": "USER" } } }
```

- token 存 localStorage，之后每个请求带 `Authorization: Bearer <token>`。
- `role === "ADMIN"` 才显示管理入口。
- 退出登录：清 token + 调 `POST /api/auth/logout`（后端无需清理，接口保留给前端统一封装）。

### 2.2 错误码怎么处理（axios 拦截器）

| code | 前端动作 |
|---|---|
| `0` | 正常 |
| `40001` | 直接显示 `message`（后端文案已经是中文，如"用户名已被占用"） |
| `40101` | 清 token → 跳登录页（`redirect` 带当前路由） |
| `40301` | 提示"无权限操作"（非管理员点进管理页） |
| `40302` | 提示"账号已被禁言"（禁言用户点发帖/评论） |
| `40401` | 提示"内容不存在"或跳 404 |
| `50000` | toast"服务开小差了" |

### 2.3 评论组件（`CommentList.vue`）要吃的数据

`GET /api/posts/{id}/comments?page=1&size=10` 使用 `CommentPage`，在通用分页字段上增加 `rootTotal`。

```jsonc
{
  "list": [{
    "id": 501, "postId": 101, "content": "顶一下",
    "author": { "id": 2, "nickname": "小B" },
    "likeCount": 3, "liked": false, "createdAt": "2026-07-01T11:00:00",
    "replies": [
      { "id": 502, "postId": 101, "content": "同意",
        "author": { "id": 3, "nickname": "小C" },
        "replyToNickname": "小B", "createdAt": "2026-07-01T11:05:00" }
    ]
  }],
  "total": 2, "rootTotal": 1, "page": 1, "size": 10
}
```

要点：

- `total` 统计全部评论，用于评论数展示和 `count-change`。分页器只接收一级楼层总数 `rootTotal`。
- 后端先在数据库分页查询一级楼层，再批量读取本页回复和作者，按楼层聚合点赞数及当前用户点赞状态。
- **楼中楼是嵌套的**，不需要二次请求，前端按 `replies` 缩进渲染即可。
- 回复：`POST /api/comments/{floorId}/replies`，body `{content, replyToCommentId?}` ——
  你现在的写法（路径传 floorId、楼中楼二次回复时传 `replyToCommentId`）**完全正确**，
  后端已按此实现：`parentId` 始终落到一级楼层，`replyToCommentId` 决定"回复 @谁"。
- 点赞：`POST /api/comments/{id}/like` 是 **toggle**，返回 `{liked, likeCount}`，
  **直接用返回值覆盖按钮状态**，不要自己 +1（否则连点两下会错）。
- 删除自己的楼层会连带删除它的楼中楼（后端已处理），删完重新拉列表最稳。
- 直接回复楼层时，`replyToNickname` 为楼层作者昵称。回复目标已删除时可能为空。

### 2.4 管理页要用的接口

| 页面动作 | 接口 |
|---|---|
| 加载用户列表 | `GET /api/admin/users?keyword=&page=1&size=20` |
| 加载待审核评论列表 | `GET /api/admin/comments?keyword=&page=1&size=20`（**已按你的 `AdminCommentRow` 补齐**） |
| 禁言 / 解禁 | `POST /api/admin/users/{id}/mute`，body `{muted:true, hours:24}` 限时禁言，`{muted:true}` 永久禁言，`{muted:false}` 解禁。后两种操作清空截止时间。 |
| 新建分区 | `POST /api/admin/sections`，body `{name, description, sortOrder}` |
| 改分区 | `PUT /api/admin/sections/{id}` |
| 删分区 | `DELETE /api/admin/sections/{id}` — **有帖子时会返回 40001**，弹窗要提示"先处理分区下的帖子" |
| 删违规帖 | `DELETE /api/admin/posts/{id}`（连带删评论） |
| 删违规评论 | `DELETE /api/admin/comments/{id}` |

### 2.5 字段细节

- 时间统一 `2026-07-01T10:00:00`，直接 `new Date(str)`。
- `author` 只有 `{id, nickname}`；用户注销后 `nickname` 显示为"已注销用户"。
- 通用分页返回 `{list, total, page, size}`，评论区额外返回 `rootTotal`。

---

## 3. 给 D（测试 / 交付）

### 3.1 怎么跑测试（不需要 Docker、不需要 MySQL）

```bash
cd backend
mvn test
```

测试用 H2 内存库（`MODE=MySQL`）+ MockMvc，覆盖：

| 测试类 | 覆盖内容 |
|---|---|
| `AuthFlowTest` | 注册/登录/取 me/改昵称/改密码、重复用户名、密码错误、未登录、参数校验 |
| `CommentFlowTest` | 发评论、回复楼中楼、列表结构、点赞 toggle、游客视角、级联删除、越权删除、评论计数 |
| `AdminFlowTest` | 非管理员拦截、分区增删改、分区有帖子拒删、限时转永久禁言、解禁清空截止时间、删他人评论、删帖级联、用户列表搜索、不能禁言自己 |
| `ContentFlowTest` | 发帖与标签、检索、排序、浏览量、删帖清理 |

这些用例可以直接作为你的**接口测试基线**，把断言里的字段名抄进 Postman 集合。

### 3.2 演示环境的两个关键点

1. **管理员账号不是 init.sql 里写死的**：后端启动时自动创建（`admin` / `admin123`，
   见 `application.yml` 的 `tagforum.admin`）。演示前改密码，或把 `init-enabled` 设为 false。
2. **DB 初始化脚本变成目录挂载**（见 1.5），`docker compose up -d mysql` 会自动执行
   `01-schema.sql`、`02-seed.sql` 和 `03-post-created-index.sql`。

### 3.3 冒烟清单（演示前 10 分钟过一遍）

```
1. docker compose up -d mysql
2. cd backend && mvn spring-boot:run
3. POST /api/auth/login {admin, admin123} → 拿到 token
4. POST /api/auth/register 一个普通用户 → 登录
5. 创建带标签的帖子，通过搜索找到帖子并发布评论和回复
6. GET /api/posts/{id}/comments → 核对 total、rootTotal 和 replies
7. admin DELETE /api/admin/comments/{id} → 成功（验收链最后一步）
```

---

## 4. 契约变更流程（重要）

1. 先改 [api-design.md](api-design.md)，再改代码 —— 顺序反了就会三个人对着三份实现调。
2. 改字段名/删字段/改语义：必须在周会说一声，并同步 B 的 TS 类型。
3. 只新增字段：可以直接加，但要在文档里补一行。

## 5. 交付前核对

- 在 `frontend/.env.local` 中设置 `VITE_USE_MOCK=false`，使用真实后端和 MySQL 完成演示流程。
- 用一层十条回复核对页数，切换限时、永久禁言和解禁后重新加载用户列表，核对截止时间。
- 当前检索采用 `LIKE` 和分页。万级数据响应时间与移动端体验仍需在演示环境验证。
- 前后端 Dockerfile、Nginx 配置与 CI 仍待补充。现有 Compose 可单独启动 MySQL。
