# 网盘系统（wangpan）

基于 Spring Boot 3 + Vue 3 的团队网盘系统（多租户）。当前完成 **M1（认证与多租户基础）**、**M2（文件核心）** 与 **M3（搜索 / 回收站 / 分享 / 管理后台）**。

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

## 已实现功能（M2）

- 目录管理：新建/重命名/移动（防循环校验）、面包屑导航
- 文件列表：分页、目录置顶、类型/大小/时间展示
- 上传三梯度：≤50MB multipart 直传；MD5 秒传（复用物理文件）；>50MB 分片上传（单片 5MB、前端并发 3、失败重试、Redis 进度断点续传）
- 下载：流式输出、中文文件名 RFC 5987 编码
- 配额：租户容量原子扣减（不足拒绝上传）
- 软删除：文件/文件夹级联移入回收站（回收站页面 M3 交付）
- 安全：可执行文件黑名单、租户越权校验、存储路径防穿越

## 已实现功能（M3）

- 回收站：列表、级联恢复、彻底删除、清空；秒传引用文件保留；租户配额随删除释放
- 自动清理：每天凌晨 3 点清理过期内容，保留天数可在 `application.yml` 调整
- 文件搜索：按文件名关键词搜索，支持图片/视频/音频/文档/压缩包/其他筛选，可跳转原目录
- 文件分享：1/7/30 天或永久链接，可选提取码；我的分享可复制、取消
- 访客下载：`/s/:code` 公开页 + `/api/public/**` 免登录接口，取消或过期后立即失效
- 管理后台：用户列表、启用/禁用，租户列表、容量调整；侧栏入口仅管理员可见

### 开发期管理员

开发环境还没有管理后台创建管理员的入口，可临时执行：

```sql
UPDATE sys_user SET is_admin = 1 WHERE username = '520';
```

修改后重新登录即可看到“管理后台”。

## 后续里程碑

- M4：体验打磨与在线预览
- M5：AI 智能问答（OpenAI 兼容 API，SSE 流式）

详见 `docs/requirements-alignment.md`。

