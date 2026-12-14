# 成员 A 交接说明（给 B / C / D）

> 状态：模块 ①④⑤ 的后端、`common` 公共层、7 张表的 DDL 与实体/Mapper 已完成，当前 `main` 上 29 个接口测试全部通过（A 22 + C 7）。
> **已与 `origin/dev` 上 B 推的前端逐字段核对并对齐**（评论列表分页结构、用户 `muted/muteUntil`、
> `replyToCommentId`、新增 `GET /api/admin/comments`），B 不需要改前端代码。
> 本文说明**你要用什么、怎么用、别动什么**。契约类内容以
> [api-design.md](api-design.md) 第 7 节为准。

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
│  ├─ service/                AuthService / CommentService / AdminService
│  └─ controller/             AuthController / UserController
│                             CommentController / AdminController
├─ src/main/resources/
│  ├─ application.yml
│  └─ db/01-schema.sql        建表（A 维护）
│     db/02-seed.sql          种子数据（C 维护，A 先给了初版）
└─ src/test/                  H2 接口测试，mvn test 直接跑，不需要 Docker
```

**接口前缀**：`server.servlet.context-path: /api`，Controller 里不要再写 `/api`。

**统一响应**：所有接口返回 `{code, message, data}`，HTTP 状态码恒为 200，前端只判断 `code`。

### 0.1 边界：A 只做 ①④⑤，没碰 ②③

**模块 ②（分区/发帖）和 ③（标签/检索）一行业务代码都没写**，`controller/`、`service/` 里也没有任何
`SectionService`、`PostService`、`TagService`、`SearchService`。这两个模块完整归 C。

但有 4 样东西名义上属于 C，A 为了"自己的代码能编译、能跑测试"先建了最小版本，**归属仍是 C，可自由改/替换**：

| 文件 | A 为什么先建 | 归属与建议 |
|---|---|---|
| `backend/pom.xml`、`application.yml`、`BackendApplication`、`config/` | A 的 Controller 没有可编译工程就无法验证 | **C 接管**：加依赖、改数据源、调整分层都随意 |
| `entity/`、`mapper/`（7 张表） | 由 A 负责的 DDL 直接派生，避免 C 重写时字段对不上 | **共享底座**：C 直接用，不要另建一套 |
| `db/02-seed.sql` | docker 初始化需要占位，只放了 3 个分区 + 3 个标签示例 | **C 维护**：可整份替换 |
| `docker-compose.yml` 的 db 挂载 | 单文件 `init.sql` 拆成 `01-schema` + `02-seed` | C 确认即可，只改了一行 |

另外两处容易被误认为"抢了 ②"的地方，实际都属于 ⑤：

- `AdminService` 里的**删帖**和**分区增删改**是模块⑤的管理能力（[api-design.md](api-design.md) 第 5 节）。
- `CommentService` 只对 `t_post.comment_count` 做 +1/-N（决策 D1），不碰帖子的其它字段。

C 待写的类（目前**目录里一个文件都没有**）：
`SectionController/Service`、`PostController/Service`、`TagController/Service`、`SearchController/Service`
（及其 `dto/`）。

---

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
| `PUT /api/posts/{id}`、`DELETE /api/posts/{id}` | `@RequireLogin` + `@RequireNotMuted` |
| `GET /api/sections`、`GET /api/sections/{id}/posts`、`GET /api/posts/{id}`、`GET /api/tags/**`、`GET /api/search` | 不需要（游客可看） |

### 1.3 "最热"排序直接用冗余列（已按 D1 拍板）

`t_post.comment_count` 已建好，由评论服务实时维护（发评论 +1、删评论按条数扣减）。
你的排序 SQL 直接写：

```sql
ORDER BY (comment_count * 3 + view_count) DESC, id DESC
```

不要再写 `(SELECT COUNT(*) FROM t_comment ...)` 子查询。

### 1.4 其它约定

- 分页参数统一 `page`（从 1 开始）、`size`（默认 20），返回 `PageVO`。
- `section.postCount` / `tag.postCount` **不冗余**，用 `COUNT` 现算（数据量小，够用）。
- 用 `LambdaQueryWrapper` 而不是手写字符串条件，避免拼接错误。
- 表结构改动必须先找 A：那是所有人的上游。

### 1.5 数据库脚本的挂载方式变了（需要你确认）

原来 `docker-compose.yml` 只挂一个 `db/init.sql`，现在拆成两个文件（A 的表结构 + C 的种子数据），
所以改成挂**目录**：

```yaml
volumes:
  - ./backend/src/main/resources/db:/docker-entrypoint-initdb.d:ro
```

MySQL 容器会按文件名顺序执行 `01-schema.sql`、`02-seed.sql`。
`02-seed.sql` 归你，往里补分区/标签/演示帖都行，**不要动 01**。

---

## 2. 给 B（前端搭档）

### 2.1 登录态怎么接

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

`GET /api/posts/{id}/comments?page=1&size=10` 返回**分页结构** `{list, total, page, size}`
（与你的 `PageResult` 一致）：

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
  "total": 2, "page": 1, "size": 10
}
```

要点：

- `total` 是**评论总数（含楼中楼）**，你拿它显示"评论 N 条"和 `count-change` 是对的；
  分页按一级楼层切分（楼中楼跟着所属楼层走，不单独翻页）。
- **楼中楼是嵌套的**，不需要二次请求，前端按 `replies` 缩进渲染即可。
- 回复：`POST /api/comments/{floorId}/replies`，body `{content, replyToCommentId?}` ——
  你现在的写法（路径传 floorId、楼中楼二次回复时传 `replyToCommentId`）**完全正确**，
  后端已按此实现：`parentId` 始终落到一级楼层，`replyToCommentId` 决定"回复 @谁"。
- 点赞：`POST /api/comments/{id}/like` 是 **toggle**，返回 `{liked, likeCount}`，
  **直接用返回值覆盖按钮状态**，不要自己 +1（否则连点两下会错）。
- 删除自己的楼层会连带删除它的楼中楼（后端已处理），删完重新拉列表最稳。
- `replyToNickname` 为空 = 直接回复楼层主。

### 2.4 管理页要用的接口

| 页面动作 | 接口 |
|---|---|
| 加载用户列表 | `GET /api/admin/users?keyword=&page=1&size=20` |
| 加载待审核评论列表 | `GET /api/admin/comments?keyword=&page=1&size=20`（**已按你的 `AdminCommentRow` 补齐**） |
| 禁言 / 解禁 | `POST /api/admin/users/{id}/mute`，body `{muted:true, hours:24}` 或 `{muted:false}` |
| 新建分区 | `POST /api/admin/sections`，body `{name, description, sortOrder}` |
| 改分区 | `PUT /api/admin/sections/{id}` |
| 删分区 | `DELETE /api/admin/sections/{id}` — **有帖子时会返回 40001**，弹窗要提示"先处理分区下的帖子" |
| 删违规帖 | `DELETE /api/admin/posts/{id}`（连带删评论） |
| 删违规评论 | `DELETE /api/admin/comments/{id}` |

### 2.5 字段细节

- 时间统一 `2026-07-01T10:00:00`，直接 `new Date(str)`。
- `author` 只有 `{id, nickname}`；用户注销后 `nickname` 显示为"已注销用户"。
- 分页返回 `{list, total, page, size}`。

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
| `AdminFlowTest` | 非管理员拦截、分区增删改、分区有帖子拒删、禁言后旧 token 失效、解禁、删他人评论、删帖级联、用户列表搜索、不能禁言自己 |

这些用例可以直接作为你的**接口测试基线**，把断言里的字段名抄进 Postman 集合。

### 3.2 演示环境的两个关键点

1. **管理员账号不是 init.sql 里写死的**：后端启动时自动创建（`admin` / `admin123`，
   见 `application.yml` 的 `tagforum.admin`）。演示前改密码，或把 `init-enabled` 设为 false。
2. **DB 初始化脚本变成目录挂载**（见 1.5），`docker compose up -d mysql` 会自动执行
   `01-schema.sql` + `02-seed.sql`。

### 3.3 冒烟清单（演示前 10 分钟过一遍）

```
1. docker compose up -d mysql
2. cd backend && mvn spring-boot:run
3. POST /api/auth/login {admin, admin123} → 拿到 token
4. POST /api/auth/register 一个普通用户 → 登录
5. 普通用户 POST /api/posts/1/comments → 成功
6. GET /api/posts/1/comments → 能看到楼层
7. admin DELETE /api/admin/comments/{id} → 成功（验收链最后一步）
```

---

## 4. 契约变更流程（重要）

1. 先改 [api-design.md](api-design.md)，再改代码 —— 顺序反了就会三个人对着三份实现调。
2. 改字段名/删字段/改语义：必须在周会说一声，并同步 B 的 TS 类型。
3. 只新增字段：可以直接加，但要在文档里补一行。

## 5. 已知未做（明确留给后续）

| 项 | 归属 | 说明 |
|---|---|---|
| 帖子 / 分区 / 标签 / 检索接口 | C | 表、实体、Mapper 已就绪 |
| 浏览量 +1 | C | `t_post.view_count` 已在库里，A 未写自增逻辑 |
| 关键字检索索引 | C | 01-schema.sql 里只留了说明，方案由 C 定 |
| 前端所有页面 | B / D | 后端接口已可用 |
| Dockerfile / nginx.conf / CI | D（部署）、C（容器） | 仓库里还没有，第 4 周要补 |
