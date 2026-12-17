# frontend — Vue 3 + TypeScript + Vite

> 成员 B 完成初始化与公共组件，成员 D 完成内容线页面（首页 / 分区 / 发帖 / 检索 / 标签），全部页面已落地。
> 默认启用**内置 Mock**（无需后端即可开发演示）；接真实后端时关掉 Mock，见下方说明。

## 启动

```bash
npm install          # 首次
npm run dev          # http://localhost:5173
npm run build        # vue-tsc 类型检查 + 生产构建（dist/）
npm run preview      # 预览 dist
npm run typecheck    # 只做类型检查
npm test             # Mock 回归测试，覆盖账号规则、评论分页、禁言切换
```

## 目录结构（已落地）

```
frontend/
├─ vite.config.ts         # @ 别名 + /api 代理到 localhost:8080
├─ .env.example           # VITE_USE_MOCK=true 示例
└─ src/
   ├─ main.ts             # 挂载 app + router + pinia，安装 Mock，监听登录态失效
   ├─ App.vue
   ├─ api/                # types / request（axios 封装）/ auth / comment / admin
   │                      # post / section / tag / search：B 建立的最小读接口，D 按需扩展
   ├─ mocks/              # 内置 Mock：axios adapter + localStorage 种子数据
   ├─ stores/user.ts      # token、当前用户、isAdmin / isMuted
   ├─ router/index.ts     # 路由 + 登录/管理员守卫
   ├─ components/         # 公共组件（B 独占维护，D 通过 props 复用）
   ├─ views/
   │  ├─ auth/            # Login / Register / Profile（B）
   │  ├─ admin/           # AdminLayout / Sections / Content / Users（B）
   │  ├─ HomeView / SectionView / EditorView / SearchView / TagView   # 内容线页面（D）
   │  ├─ PostDetailView   # 帖子正文 + 评论区（D 实现页面，内嵌 B 的 CommentSection）
   │  └─ PlaceholderView  # 早期占位页，现已不挂路由（保留文件）
   ├─ styles/             # variables.css（设计变量）+ base.css（通用类）
   └─ utils/              # request 之外的格式化、轻提示
```

## Mock 数据

- 默认开启；数据存在 `localStorage` 的 `tagforum.mock.db.v2`，刷新保留数据。下表适用于新初始化的 Mock 数据，已有浏览器保留原账号设置。
- 关闭：把 `.env.example` 复制为 `.env.local`，写 `VITE_USE_MOCK=false`，真实请求会走 Vite 代理到 `localhost:8080`。
- 测试账号：

| 账号 | 密码 | 角色 |
|---|---|---|
| admin | admin123 | 管理员 |
| alice | alice123 | 普通用户 |
| bob | bob12345 | 普通用户 |
| carol | carol123 | 已禁言（用于验证 40302） |
| dave | dave1234 | 普通用户 |

- Mock 覆盖 `docs/api-design.md` 的全部接口（含 `GET /api/admin/comments`、`GET /api/tags?keyword=`）。
- 注意：上面这些测试账号是 **Mock 内置**的；接真实后端时只有启动自动创建的 `admin / admin123`，其他账号需要自己注册。

## 已交付公共组件（D 直接 import，不要复制样式）

| 组件 | props | 事件 |
|---|---|---|
| `AppNavbar` | 无（读 store） | `logout` 由内部处理 |
| `PostCard` | `post: PostListItem`、`showSection?`、`compact?`、slot `extra` | 点击卡片跳详情，点击标签跳标签页 |
| `AppPager` | `page`、`size`、`total`、`pageSizes?` | `update:page`、`update:size` |
| `TagSelector` | `modelValue: TagDraft[]`、`max?`（默认 3） | `update:modelValue` |
| `CommentSection` | `postId` | `count-change` |
| `CommentList` / `CommentItem` | 见源码（评论区内部使用，可复用） | `reply` / `like` / `delete` |
| `EmptyState` / `LoadingBlock` / `ConfirmDialog` / `AppDialog` / `ToastHost` | 通用 | — |

## 约定（沿用团队规范）

- 接口统一走 `src/api/request.ts` 的 axios 实例：请求拦截注入 `Authorization`，响应拦截按 `code` 统一处理（`40101` 清会话跳登录，`40301/40302/50000` 统一提示）。
- 路由守卫：🔒 需登录，👑 需 `role === 'ADMIN'`。
- 正文渲染不要用未过滤的 `v-html`（当前详情页用纯文本 `pre-wrap`）。
- 颜色 / 字号 / 间距 / 圆角只引用 `src/styles/variables.css`，不写死数值。
- 列表统一用 `AppPager`，空态用 `EmptyState`，加载态用 `LoadingBlock`。

## 契约缺口处理状态（原“待与 A/C 确认”，见 Issue #1，2026-12-14 全部闭环）

1. ✅ `author` 统一为嵌套对象 `{ id, nickname }`（A 已在契约对齐，后端已实现）。
2. ✅ 帖子列表含 `sectionName`（契约已补，后端已返回）。
3. ✅ `GET /api/tags?keyword=` 已补：后端 SearchController + Mock + TagSelector 均已接（空关键词退化为热门）。
4. ✅ `GET /api/admin/comments` 已写入契约并实现。
5. ✅ 楼中楼口径冻结：**楼中楼不支持点赞**（后端对楼中楼 id 返回 40001）；楼中楼随楼层返回、无独立分页；删除一级楼层级联删楼中楼并按实际条数扣 `commentCount`。
6. `commentCount` 和评论区 `total` 都包含楼中楼。`CommentSection` 只使用 `rootTotal` 计算页数，楼中楼随所属楼层加载。
7. 注册用户名限 3～32 位英文字母、数字或下划线。注册和改密时密码长度为 8～32 位，不能全为空白。表单与 Mock 共用 `src/utils/accountRules.ts`。
