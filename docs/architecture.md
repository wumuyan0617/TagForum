# TagForum 架构与部署说明

## 总体架构（前后端分离）

```
浏览器（PC / 手机）
      │  HTTP
      ▼
┌──────────────┐   REST /api    ┌──────────────────┐   SQL   ┌─────────┐
│   frontend    │ ────────────► │     backend       │ ──────► │  MySQL  │
│ Vue3+TS+Vite  │ ◄──────────── │  Spring Boot 3    │ ◄────── │   8     │
│ SPA / Nginx   │   JSON        │  + MyBatis-Plus   │         └─────────┘
└──────────────┘               └──────────────────┘
```

## 后端分层（Spring Boot 3 + MyBatis-Plus）

```
controller/   接收请求、参数校验（@Valid）、组装统一响应
service/      业务逻辑（发帖打标、楼中楼组装、检索、权限判断）
mapper/       MyBatis-Plus BaseMapper + 少量自定义 SQL（列表排序、聚合）
entity/       与表对应的实体（t_user → User ...）
dto/          请求/响应对象（RegisterReq、PostListItemVO ...）
common/       统一响应体 ApiResponse、错误码、全局异常处理、JWT 工具、拦截器
config/       CORS、MyBatis-Plus、安全拦截器注册
```

**认证流程**：登录 → 签发 JWT（含 userId、role）→ 前端存 localStorage 并随请求头携带 → 后端拦截器解析并注入当前用户 → 管理/本人操作在 service 层校验角色与所有权。

**统一响应 / 异常**：所有接口返回 `{code, message, data}`；全局异常处理器把校验失败、未登录、业务异常映射为对应错误码（见 api-design.md）。

## 前端结构（Vue 3 + TypeScript + Vite）

```
src/
├─ api/          # 按模块封装接口调用（auth.ts / post.ts / search.ts ...）
├─ stores/       # Pinia：user store（token、当前用户）
├─ router/       # 路由 + 登录/角色守卫
├─ views/        # 页面：Home(分区)、Section、PostDetail、Login、Search、Admin...
├─ components/   # 复用组件：PostCard、CommentList、TagSelector、Pager ...
└─ utils/        # axios 实例（自动带 token、错误码提示）
```

**页面清单（对应原型）**：首页（分区 + 热门标签）→ 分区帖子列表 → 帖子详情（楼层 + 楼中楼 + 点赞）→ 发帖页 → 标签聚合页 → 检索结果页 → 登录/注册 → 管理后台（分区管理、内容管理、用户禁言）。

## 跨域与代理

开发环境：Vite `server.proxy` 把 `/api` 代理到 `http://localhost:8080`；或后端配置 CORS 允许前端源。生产环境：Nginx 反代 `/api` 到后端服务。

## 部署

### 本机演示
```bash
docker compose up -d mysql      # 只起数据库
cd backend && mvn spring-boot:run
cd frontend && npm run dev
```

### 服务器 / 容器一键起
```bash
docker compose up -d --build    # mysql + backend + frontend
```
前端构建产物由 Nginx 容器托管（`frontend/nginx.conf`：SPA 路由回退 + `/api` 反代到 `backend:8080`），
后端用 Maven 镜像多阶段构建成可执行 jar、运行在 `eclipse-temurin:17-jre`，MySQL 数据挂载卷持久化。
前端镜像构建时默认 `VITE_USE_MOCK=false`，走真实后端。

## 非功能要点（对齐验收）

- **性能**：列表 / 详情页目标 ~1s。关键在分页 + 索引（见 database-design.md），避免一次拉全表。
- **移动端**：不做 App，但布局响应式，手机上能浏览、发帖、评论（验收要求基本可用）。
- **安全**：密码哈希、SQL 参数化（MyBatis 默认）、XSS 转义（Vue 默认插值 + 正文渲染时过滤）、角色与所有权校验。

## 范围红线

凡不在任务说明书 2.1 六项功能内的需求（富媒体、推荐、私信、举报流程等）一律记入 backlog，本期不实现。
