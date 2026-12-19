# TagForum 标签论坛

> 一个"分区 + 标签"的论坛类 Web 应用：用户在分区里建楼发帖、给帖子打标签，其他人可按分区浏览，也可通过标签或关键字检索，并在楼内评论、回复（楼中楼）、点赞。

课程项目（约四周），目标是做一个**核心流程完整、能演示也能实际使用**的最小可用版本（MVP）。

## 核心功能（6 项）

1. **账号**：注册、登录、退出；区分普通用户与管理员两种角色。
2. **分区**：首页展示若干分区，点进去是该分区帖子列表，可按最新 / 最热排序。
3. **建楼**：在分区内发帖（标题 + 正文），选择或新建 1～3 个标签；可编辑、删除自己的帖。
4. **标签与检索**：热门标签展示与标签聚合页；支持按关键字（标题 + 正文）、标签、分区检索，结果可排序。
5. **评论**：楼内评论按楼层排列；可回复某条评论（楼中楼）；支持点赞。
6. **管理**：管理员管理分区、删除违规帖 / 评论、禁言用户。

本期明确不做：富媒体、实时通知 / 私信、个性化推荐、举报审核、移动端 App、复杂权限体系。

## 技术栈

| 层 | 选型 |
|---|---|
| 前端 | Vue 3 + TypeScript + Vite |
| 后端 | Spring Boot 3 + MyBatis-Plus |
| 数据库 | MySQL 8 |
| 部署 | Docker Compose（本机或一台服务器均可） |

## 目录结构

```
TagForum/
├─ README.md                 # 本文件
├─ CONTRIBUTING.md           # 开发规范、环境搭建、分支与提交约定
├─ .gitignore
├─ LICENSE                   # MIT
├─ docker-compose.yml        # MySQL + 后端 + 前端 一键启动（模板）
├─ docs/                     # 起步文档（第 1 周冻结）
│  ├─ api-design.md          # REST 接口设计
│  ├─ database-design.md     # 库表设计与种子数据
│  ├─ architecture.md        # 架构与部署说明
│  └─ progress.md            # 四周排期与分工
├─ .github/                  # Issue / PR 模板
├─ backend/                  # Spring Boot 后端（见 backend/README.md 初始化）
└─ frontend/                 # Vue 前端（见 frontend/README.md 初始化）
```

## 快速开始

> **当前进度**：后端模块 ①②③④⑤ 与前端的全部页面**均已合入 `main`**，后端包含 37 个接口测试；
> 已提供 Dockerfile / nginx.conf 与 GitHub Actions CI。
> 建表脚本在 `backend/src/main/resources/db/`。
> 详见 [backend/README.md](backend/README.md)、[frontend/README.md](frontend/README.md) 与 [docs/handoff-a.md](docs/handoff-a.md)。

环境要求：JDK 17+、Node.js 18+、Maven 3.9+、Docker（或本机 MySQL 8）。

### 方式一：Docker 一键起（验收 / 演示推荐）

```bash
docker compose up -d --build
# 前端 http://localhost          （Nginx 托管静态文件 + 反代 /api）
# 后端 http://localhost:8080/api
```

首次构建会拉取镜像并编译前后端，需要几分钟；MySQL 空卷启动时会自动执行 `db/` 下的
`01-schema.sql`、`02-seed.sql`、`03-post-created-index.sql`。

### 方式二：本地开发

```bash
# 1) 起数据库（或用本机 MySQL，见 docker-compose.yml）
#    首次启动会自动执行 db/01-schema.sql + db/02-seed.sql + db/03-post-created-index.sql
docker compose up -d mysql

# 2) 启动后端（详见 backend/README.md）
cd backend
mvn spring-boot:run          # http://localhost:8080/api
#    首次启动自动创建管理员 admin / admin123，演示前请改密码
#    只想验证后端：mvn test（用 H2，不需要 Docker）

# 3) 初始化并启动前端。真实联调时在 frontend/.env.local 中设置 VITE_USE_MOCK=false
cd ../frontend
npm install
npm run dev                  # http://localhost:5173
```

### 验收冒烟（真实环境）

后端跑起来后（MySQL + `mvn spring-boot:run` 或 `java -jar`），可一键执行验收路径
（注册登录 → 发帖打标 → 检索 → 评论回复 → 管理员删违规评论），另覆盖浏览量自增、楼中楼不可点赞、
禁言后不能发言、删帖级联清理：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/acceptance-smoke.ps1
```

默认连 `http://localhost:8080/api`、管理员 `admin/admin123`，可用 `-BaseUrl`、`-AdminUsername`、
`-AdminPassword` 覆盖。脚本会删除自己创建的帖子和评论，但会留下一个 `smoke<时间戳>` 测试账号。

## 文档索引

- 接口设计：[docs/api-design.md](docs/api-design.md)
- 数据库设计：[docs/database-design.md](docs/database-design.md)
- 架构与部署：[docs/architecture.md](docs/architecture.md)
- 排期与分工：[docs/progress.md](docs/progress.md)
- 开发规范：[CONTRIBUTING.md](CONTRIBUTING.md)

## 团队分工

4 人小组，分为两个前后端搭档并行开发，详见 [docs/progress.md](docs/progress.md)。角色以成员 A / B / C / D 表示，正式提交时在"项目小组"处填写姓名学号。

## 验收标准

核心流程完整走通：注册登录 → 选分区发帖并打标签 → 用标签和关键字搜到该帖 → 发表评论并回复 → 管理员删除一条违规评论。

## License

[MIT](LICENSE)
