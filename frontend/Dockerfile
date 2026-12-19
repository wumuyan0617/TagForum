# syntax=docker/dockerfile:1
# TagForum 前端镜像：Node 构建 → Nginx 静态托管 + /api 反代
# 用法：docker build -t tagforum/frontend ./frontend

# ---------- 构建阶段 ----------
FROM node:20-alpine AS build
WORKDIR /app

# 先装依赖，源码改动时可复用 node_modules 层
COPY package.json package-lock.json ./
RUN npm ci

COPY . .

# 生产镜像默认关闭内置 Mock（走 nginx 反代的真实后端）；
# 本地想用 Mock 可 --build-arg VITE_USE_MOCK=true
ARG VITE_USE_MOCK=false
ENV VITE_USE_MOCK=$VITE_USE_MOCK
RUN npm run build

# ---------- 运行阶段 ----------
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
