# frontend — Vue 3 + TypeScript + Vite

> 起步骨架占位。代码在第 1 周由成员 B 初始化。

## 初始化方式

```bash
cd frontend
npm create vite@latest . -- --template vue-ts
npm install
npm install vue-router@4 pinia axios
npm install -D unplugin-auto-import   # 可选：自动导入
npm run dev                            # http://localhost:5173
```

## 计划目录结构

```
frontend/
├─ vite.config.ts     # 配 server.proxy: /api -> localhost:8080
├─ index.html
├─ Dockerfile         # 构建后由 Nginx 托管
├─ nginx.conf         # 反代 /api 到 backend
└─ src/
   ├─ main.ts         # 挂载 app + router + pinia
   ├─ App.vue
   ├─ api/            # auth.ts / section.ts / post.ts / tag.ts / search.ts / comment.ts / admin.ts
   ├─ stores/         # user.ts（token、当前用户）
   ├─ router/         # index.ts + 登录/角色守卫
   ├─ views/          # 页面：Home/Section/PostDetail/Editor/Search/Tag/Login/Admin
   ├─ components/     # 公共零件（只由 B 增改，页面用 import + props 复用）：PostCard/CommentList/CommentItem/TagSelector/Pager/Navbar
   ├─ styles/         # variables.css：颜色/字号/间距/圆角全局变量，页面样式只引用变量
   └─ utils/          # request.ts（axios 实例，自动带 token、统一错误提示）
```

## 约定

- 接口统一走 `utils/request.ts` 封装的 axios：请求拦截注入 `Authorization`，响应拦截按 `code` 抛错并提示。
- 路由守卫：🔒 接口页面需登录，👑 管理页需 `role === 'ADMIN'`。
- 列表页统一分页组件；正文渲染注意 XSS（不直接 `v-html` 未过滤内容）。
- 响应式布局，保证手机上能浏览 / 发帖 / 评论（验收要求）。

## 启动

```bash
npm install
npm run dev
```

接口契约见 [../docs/api-design.md](../docs/api-design.md)——后端未就绪前可用 Mock/假数据并行开发。
