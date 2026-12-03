# 开发指南（CONTRIBUTING）

欢迎参与 TagForum 开发。请先阅读 [docs/api-design.md](docs/api-design.md) 与 [docs/database-design.md](docs/database-design.md)——**接口与库表在第 1 周冻结后，改动需在例会上同步**。

## 1. 环境要求

- JDK 17+
- Node.js 18+ （推荐 20 LTS）
- Maven 3.9+
- Docker + Docker Compose（起 MySQL；也可用本机 MySQL 8）
- Git

## 2. 本地启动

```bash
git clone <仓库地址>
cd TagForum

# 起数据库
docker compose up -d mysql

# 后端（初始化步骤见 backend/README.md）
cd backend && mvn spring-boot:run

# 前端（另开终端，初始化步骤见 frontend/README.md）
cd frontend && npm install && npm run dev
```

后端默认 `http://localhost:8080/api`，前端默认 `http://localhost:5173`。跨域由后端 CORS 配置或前端 Vite 代理解决（见 architecture.md）。

## 3. 分支策略

| 分支 | 用途 |
|---|---|
| `main` | 稳定可演示版本，只接受来自 `dev` 的合并 |
| `dev` | 集成分支，日常合并到这里 |
| `feat/<模块>-<简述>` | 功能分支，如 `feat/auth-login` |
| `fix/<简述>` | 缺陷修复分支 |

从 `dev` 切功能分支，完成后发 PR 合回 `dev`；每周检查点由组长从 `dev` 合入 `main`。

## 4. 提交规范（Conventional Commits）

```
<type>(<scope>): <subject>

feat(auth): 新增用户注册接口
fix(post): 修复编辑帖子时标签重复的问题
docs(api): 补充分页参数说明
```

常用 type：`feat`、`fix`、`docs`、`style`、`refactor`、`test`、`chore`。scope 用模块名（auth / section / post / tag / search / comment / admin / db / deploy）。

## 5. 开发流程

1. 认领功能模块（见 progress.md 的搭档分工）。
2. **前后端先对齐接口契约**（已在 docs/api-design.md 定义，不足的先补文档再写码）。
3. 后端可先用 Mock 数据，前端可用假数据并行，避免互相等待。
4. 自测：后端跑关键接口，前端点通页面。
5. 发 PR，按模板勾选自测项，至少一人 review 后合并。

## 6. 代码约定（要点）

**后端**：分层 `controller → service → mapper`；统一返回结构见 api-design.md；入参校验用 `@Valid`；敏感操作（编辑/删除/管理）必须做登录与角色校验。

**前端**：`views`（页面）/ `components`（组件）/ `api`（接口封装）/ `stores`（Pinia）/ `router` 分层；接口统一走封装的 axios 实例（自动带 token、统一处理错误码）。

**前端样式统一（B、D 两人写页面，务必遵守）**：

1. 跨页面复用零件（Navbar / PostCard / Pager / TagSelector / CommentItem 等）**只由 B 创建和修改**，D 通过 import + props 使用，不在页面里复制粘贴样式。
2. 颜色 / 字号 / 间距 / 圆角统一定义在 `src/styles/variables.css`，页面写样式只引用变量，不手写死数值。
3. B、D 互审偏样式的 PR，检查是否复用了公共组件与变量；发现"野生样式"要求改掉。

**命名**：数据库表 `t_` 前缀 + 小写下划线；Java 类大驼峰；Vue 组件文件大驼峰；CSS 类名小写短横线。

## 7. 安全与数据

用户信息按最小化保存，密码必须哈希存储（如 BCrypt），**禁止明文入库**、禁止把密钥写进代码或提交到仓库。本地配置放 `.env` / `application-local.yml`，已在 `.gitignore` 中忽略。

## 8. 例会与检查

每周一次线上会同步进度；某周任务未完成时，优先砍非核心细节，保证主流程可用。
