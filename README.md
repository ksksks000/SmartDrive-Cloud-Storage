# 网盘系统（wangpan）

基于 Spring Boot 3 + Vue 3 的团队网盘系统（多租户）。当前完成 **M1 里程碑**：项目骨架、数据库建表、注册/登录/JWT 认证、多租户基础。

## 技术栈

- 后端：Spring Boot 3.3 / Java 21 / MyBatis-Plus / MySQL 8 / Redis / JJWT / Spring Security
- 前端：Vue 3 / Vite / TypeScript / Pinia / Vue Router / Element Plus / Axios

## 目录结构

```
├── backend/          # 后端（Maven 工程）
│   ├── db/schema.sql # 建表脚本
│   └── src/main/...
├── frontend/         # 前端（Vite 工程）
├── docs/             # 需求文档
├── docker-compose.yml
└── README.md
```

## 启动步骤

### 1. 启动 MySQL 与 Redis

```bash
docker compose up -d mysql redis
```

首次启动会自动执行 `backend/db/schema.sql` 建库建表。也可以手动执行该脚本。

### 2. 启动后端（端口 8080）

```bash
cd backend
mvn spring-boot:run
```

数据库/Redis 连接信息在 `backend/src/main/resources/application.yml` 中修改。

### 3. 启动前端（端口 5173）

```bash
cd frontend
npm install
npm run dev
```

开发模式下 `/api` 已代理到 `http://localhost:8080`，浏览器访问 http://localhost:5173。

## 已实现功能（M1）

- 注册：自动创建个人租户并授予 OWNER 角色，密码 BCrypt 加密
- 登录：JWT Access Token（30 分钟）+ Refresh Token（7 天，存 Redis）
- 自动刷新：前端 axios 拦截器在 401 时自动用 Refresh Token 换新 Access Token
- 登出：吊销 Redis 中的 Refresh Token
- `/api/user/me`：返回用户与租户信息（含配额）

## 后续里程碑

- M2：上传/下载/秒传/分片、目录管理、文件列表
- M3：搜索、回收站、分享、配额、管理员后台
- M4：体验打磨与在线预览
- M5：AI 智能问答（OpenAI 兼容 API，SSE 流式）

详见 `docs/requirements-alignment.md`。

