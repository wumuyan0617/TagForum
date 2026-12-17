# C 的开工清单（模块 ②③）

> 本文保留开发初期的任务拆解。模块 ②③ 已实现，当前状态见 [后端说明](../backend/README.md)。

> 写给 C：你负责 ② 分区与发帖、③ 标签与检索，共 **9 个接口**。
> 后端骨架、7 张表的实体与 Mapper、公共层已经由 A 建好（在 `feat/backend-a-core` 分支），
> 你**不需要**再搭工程、也不用再写实体/Mapper，直接写 Controller / Service / DTO 即可。
>
> 契约以 [api-design.md](api-design.md) 为准，字段以 B 的 `frontend/src/api/types.ts` 为准。

---

## 0. 一句话

> 你的 9 个接口里，**只有 `POST /posts` 会写库且要事务**，其余 8 个都是查询。
> 先把 `GET /sections` 跑通（最薄的一层，验证脚手架），再往难的推。

---

## 1. 已经就绪的地基（直接用，别重写）

| 能力 | 位置 | 怎么用 |
|---|---|---|
| 统一响应 | `common/ApiResponse` | `return ApiResponse.ok(data);` |
| 业务异常 | `common/BizException` | `throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");` |
| 错误码 | `common/ErrorCode` | 只能用已有的：0 / 40001 / 40101 / 40301 / 40302 / 40401 / 50000 |
| 当前登录用户 | `common/CurrentUser` | `Long uid = CurrentUser.requireId();`（未登录直接抛 40101） |
| 鉴权注解 | `common/annotation/*` | 见第 4 节 |
| 7 张表实体 | `entity/` | `User Section Post Tag PostTag Comment CommentLike` |
| 7 张表 Mapper | `mapper/` | 直接注入 `PostMapper` 等 |
| 分页结构 | `dto/PageVO` | `PageVO.of(list, total, page, size)` |
| 分区结构 | `dto/SectionVO` | `SectionVO.of(section, postCount)`，字段和 B 的 `SectionInfo` 一致 |
| 建表脚本 | `resources/db/01-schema.sql` | 字段、索引都已就位，**不要改** |
| 种子数据 | `resources/db/02-seed.sql` | 你维护，可整份替换 |
| 测试基类 | `src/test/.../ApiTestSupport` | 有 `newUser/newPost/login/json/body`，写用例直接继承 |

`Post` 实体已有 `commentCount`（冗余列，评论增删时由 A 的评论服务维护），
**"最热"排序直接用它，不要写 COUNT 子查询**。

---

## 2. 你要实现的 9 个接口（勾选表）

顺序按"从薄到厚"排的，建议就按这个顺序做。

### ② 分区与发帖（第 2 周）

| # | 接口 | 要点 | 完成 |
|---|---|---|---|
| 1 | `GET /api/sections` | **返回数组 `SectionInfo[]`，不是分页结构**；`postCount` 实时 `COUNT`，按 `sort_order` 升序 | ☐ |
| 2 | `GET /api/sections/{id}/posts?sort=new\|hot&page=&size=` | 分页返回 `PageResult<PostListItem>`；`new` 按 `created_at` 倒序；`hot` 按 `comment_count*3+view_count` 倒序 | ☐ |
| 3 | `POST /api/posts` 🔒 | **唯一写接口**：`@RequireLogin` + `@RequireNotMuted` + `@Transactional`；标签 1~3 个校验；返回 `PostDetail` | ☐ |
| 4 | `GET /api/posts/{id}` | 返回 `PostDetail`；`view_count` 自增 1 | ☐ |
| 5 | `PUT /api/posts/{id}` 🔒 | 仅作者本人可改（否则 40301）；可重设标签 | ☐ |
| 6 | `DELETE /api/posts/{id}` 🔒 | 仅作者本人；级联删评论/点赞/标签关联 | ☐ |

### ③ 标签与检索（第 3 周）

| # | 接口 | 要点 | 完成 |
|---|---|---|---|
| 7 | `GET /api/tags/hot` | **返回数组 `TagBrief[]`，不是分页**；按帖数倒序，默认取 10 个 | ☐ |
| 8 | `GET /api/tags/{id}/posts?sort=&page=&size=` | 标签聚合页，跨分区；返回 `PageResult<PostListItem>` | ☐ |
| 9 | `GET /api/search?keyword=&tagId=&sectionId=&sort=&page=&size=` | 三个条件任意组合；`keyword` 模糊匹配**标题+正文** | ☐ |

> 接口 1 和 7 特别容易写错：B 的 `frontend/src/api/section.ts` 收的是
> `api.get<SectionInfo[]>('/sections')`，`tag.ts` 收的是 `api.get<TagBrief[]>('/tags/hot')`。
> **这两个返回裸数组，不要套 `PageVO`。**

---

## 3. 字段契约（名字不能改，B 已经按这个写好了）

### PostListItem（列表页用）

```jsonc
{ "id": 101, "title": "求助：这个配置怎么改",
  "author": { "id": 1, "nickname": "小A" },
  "sectionId": 3,
  "sectionName": "技术",              // 可选，但标签页/检索页跨分区时强烈建议带上
  "tags": [{ "id": 5, "name": "技术" }],
  "commentCount": 12, "viewCount": 340,
  "createdAt": "2026-07-01T10:00:00" }
```

### PostDetail（详情页用）

= `PostListItem` 的全部字段 + `content` + `updatedAt`。

### 其它

| 类型 | 字段 |
|---|---|
| `SectionInfo` | `id, name, description, postCount, sortOrder`（就是现成的 `SectionVO`） |
| `TagBrief` | `id, name, postCount?` |
| `CreatePostPayload` | `sectionId, title, content, tagIds?, newTags?` |
| `PostQuery` | `sort?: 'new'\|'hot', page?, size?` |
| `SearchQuery` | `keyword?, tagId?, sectionId?, sort?, page?, size?` |
| `PageResult<T>` | `list, total, page, size`（就是现成的 `PageVO`） |

时间一律 ISO-8601 字符串（`LocalDateTime` 直接返回即可，Spring 默认就这个格式）。

---

## 4. 六条硬约定

1. **Controller 只返回 `ApiResponse.ok(...)`**，不要自己拼 `{code, message}`。
2. **写接口必须加两个注解**：

   ```java
   @PostMapping("/posts")
   @RequireLogin
   @RequireNotMuted   // ← 漏了它，管理员禁言就形同虚设，验收会当场翻车
   public ApiResponse<PostDetailVO> create(@Valid @RequestBody CreatePostReq req) { ... }
   ```

3. **当前用户只从 `CurrentUser` 取**，不要自己解析 `Authorization` 头。
4. **分页统一 `page`（从 1 开始）、`size`（默认 20，上限 100）**，返回 `PageVO`。
5. **"最热"用 `comment_count` 列**，不要子查询。
6. **不要改 `t_user / t_comment` 相关的表和代码**；要加字段先找 A（会影响 B 的 TS 类型）。

---

## 5. 三个最容易踩的坑

### 5.1 发帖的标签校验（接口 3）

```text
总数 = tagIds 去重数 + newTags 去重数，必须 1 ~ 3，否则 40001
newTags：trim、去空、长度 ≤ 20（表定义 VARCHAR(20)）
newTags 里已存在的标签 → 复用已有 id，不要重复 insert（t_tag.name 有唯一索引，会直接报错）
顺序：先插 t_post 拿到 id → 再插 t_post_tag → 整体 @Transactional
```

### 5.2 删帖的级联（接口 6）

`AdminService.deletePost` 里已经有一套级联顺序可以照抄（A 写的，属于管理端，别改它）：

```text
t_comment_like（按该帖评论 id） → t_comment（post_id） → t_post_tag（post_id） → t_post
```

你只需要在它前面补一条 **"仅作者本人"** 的校验，其余步骤一致。

### 5.3 动态检索（接口 9，最难的一个）

```java
LambdaQueryWrapper<Post> w = Wrappers.lambdaQuery();
if (sectionId != null) w.eq(Post::getSectionId, sectionId);
if (keyword != null && !keyword.isBlank()) {
    String kw = keyword.trim();
    w.and(q -> q.like(Post::getTitle, kw).or().like(Post::getContent, kw));
}
if (tagId != null) {
    // 先用 t_post_tag 查出 postId 列表，再 in；或子查询，二选一，别写成笛卡尔积
}
w.orderByDesc(...);   // new: created_at；hot: 用 .last("ORDER BY (comment_count*3+view_count) DESC, id DESC")
```

- `.last()` 只放**常量 SQL**，绝不能拼用户输入。
- **列表里的作者和标签要批量查**：先分页拿 `postId`，再 `selectBatchIds` 一次取作者、一次取标签，
  不要 for 循环里查（20 条帖子 = 40 次查询，联调时会明显卡）。

---

## 6. 自测清单（发 PR 前逐条过）

```bash
# 1) 不需要 Docker，直接跑
cd backend && mvn test          # 运行后端全部回归用例

# 2) 起真实服务（需要 MySQL）
docker compose up -d mysql
mvn spring-boot:run             # http://localhost:8080/api
```

手工验这几条：

| 场景 | 期望 |
|---|---|
| `GET /api/sections` | `code=0`，`data` 是**数组**，每项有 `postCount` |
| 发帖不选标签 | `40001` |
| 发帖选 4 个标签 | `40001` |
| 发帖选 2 个标签（1 旧 1 新） | `code=0`，返回里 `tags` 有两个 |
| 别人删我的帖 | `40301` |
| 被禁言用户发帖 | `40302`（用管理员禁言普通测试账号） |
| `GET /api/posts/{id}` 连续两次 | `viewCount` 每次 +1 |
| `sort=hot` | 评论多的帖子排前面 |
| `GET /api/search?keyword=配置` | 标题或正文含"配置"的帖子都能搜到 |

---

## 7. 建议节奏

| 时间 | 做什么 |
|---|---|
| 第 2 周前半 | 接口 1、2、4（只读，半天能出三个） |
| 第 2 周后半 | 接口 3、5、6（写 + 事务 + 权限） |
| 第 3 周前半 | 接口 7、8（标签聚合） |
| 第 3 周后半 | 接口 9（检索）+ 索引核对 + 和 D 联调 |

写测试时直接继承 `ApiTestSupport`，里面已经有 `newUser / newSection / newPost / login / json / body`，
不用再配 H2、不用连 Docker。

---

## 8. 卡住了找谁

| 问题 | 找谁 |
|---|---|
| 缺错误码、表要加字段/索引 | A（`ErrorCode` 和 DDL 都在 A 手里） |
| 返回字段和前端对不上 | 先看 `frontend/src/api/types.ts`，再找 B |
| 页面调不通 | D（页面在他手上） |
| 卡超过半天 | 群里直接说，别一个人硬扛 |
