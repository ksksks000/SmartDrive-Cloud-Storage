# 网盘系统需求对齐文档

> 状态：定稿 v1.0（2026-12-01 与需求方对齐后更新）
> 目标：基于 Spring Boot 3 的团队网盘系统（多租户），前端使用 Vue 3，预留 AI 智能问答能力。

## 1. 项目概述

做一个 Web 端团队网盘系统（多租户）：团队成员在各自的租户空间内上传、下载文件，管理多级目录，搜索文件，生成分享链接，误删文件可从回收站恢复；平台管理员可管理用户与租户配额。整体面向小规模团队（非海量用户），权限模型以"租户 + 角色"为核心。后续在此基础上叠加 AI 智能问答：通过前端对话界面与 AI 多轮交互，问答内容可围绕"网盘里的文件"展开（例如总结文档、检索内容），而不是普通的独立聊天机器人。

## 2. 功能需求

### 2.1 用户认证

- 注册：用户名/邮箱 + 密码，密码加密存储（BCrypt），注册时做基本格式校验与用户名唯一性校验。
- 登录：校验凭证，签发 JWT（短效 Access Token + 长效 Refresh Token），Redis 存储会话/Refresh Token。
- 登出：吊销当前会话。
- 个人信息：查看/修改昵称、头像（可选）、密码修改。
- 权限模型：多租户设计。一个租户代表一个团队空间，文件归属于租户；用户通过租户成员关系（OWNER/ADMIN/MEMBER）获得访问权限。详见 2.8。

### 2.2 文件上传下载

- 上传：
  - 支持拖拽上传、多文件上传、上传进度条、失败重试。
  - 小文件走普通 multipart 上传；大文件（如 >100MB）走分片上传 + 断点续传（前端切片、记录已传分片、合并校验 MD5）。
  - 秒传：按文件 MD5 判断服务端是否已有相同文件，存在则直接建记录。
- 下载：
  - 单文件下载、文件夹打包下载（ZIP）。
  - 下载采用流式输出/临时签名 URL，避免内存堆积。
- 存储策略：文件本体与数据库记录分离；v1 支持本地磁盘存储，抽象 StorageService 接口，后续可平滑切到 MinIO/OSS/S3。
- 限制：单文件大小上限、总容量配额（如默认 10GB/用户）、允许的文件类型黑名单（如可执行文件）。

### 2.3 目录管理

- 多级目录树，新建、重命名、移动、删除文件夹。
- 文件/文件夹的移动（跨目录拖拽）、复制（可选，二期）。
- 面包屑导航 + 树形侧边栏。
- 文件列表：表格/卡片两种视图切换，显示名称、大小、类型、修改时间、状态。
- 排序与分页。

### 2.4 文件搜索

- 按文件名模糊搜索（MySQL LIKE 或前缀索引起步，量大后可换 Elasticsearch）。
- 按类型筛选（文档/图片/视频/音频/压缩包/其他）。
- 按时间范围、大小范围筛选（可选增强）。
- 搜索结果高亮匹配关键词，支持从结果直接下载/分享。

### 2.5 文件分享

- 生成分享链接：可设置有效期（1/7/30 天、永久）和提取码（可选）。
- 访客通过链接预览文件基本信息，输入提取码后下载。
- 我的分享列表：查看、复制链接、取消分享。
- 被取消/过期/删除源文件后的分享自动失效。
- 二期可选：分享到其他用户账号、目录级分享。

### 2.6 回收站

- 删除文件/文件夹进入回收站（软删除，记录删除时间与原路径）。
- 回收站支持：恢复到原位置（或手动选择位置）、彻底删除、清空回收站。
- 保留策略：默认保留 30 天后自动清理（定时任务），可配置。
- 容量占用：回收站内文件仍计入用户配额（配额紧张时提示）。

### 2.7 AI 智能问答（预留，二期）

- 前端独立"AI 助手"页面/侧边抽屉，支持多轮对话（保存上下文、会话列表）。
- 后端封装 AI 适配层（OpenAI 兼容接口 / 自建模型均可），流式输出（SSE）。
- 能力设想（按优先级）：
  1. 网盘文件问答：让 AI 检索用户文件（如"我的 XX 文档里说了什么"），基于文档内容回答，需要 RAG（向量库 + 文档解析 + 检索）。
  2. 文件管理助手：自然语言操作，如"把上周上传的 PDF 移到整理文件夹"。
  3. 通用问答兜底。
- v1 架构预留：AI 模块做成独立 module/独立服务均可，通过内部 API 对接；文件解析与向量化的基础设施先不实现，但表结构和接口边界先留好。

### 2.8 多租户与权限

- 租户：一个租户等于一个团队空间，拥有独立的文件树、回收站、分享列表与容量配额。
- 角色：
  - OWNER：租户创建者，可解散租户、管理成员与角色；
  - ADMIN：可邀请/移除成员、变更成员角色；
  - MEMBER：可上传下载文件、在自己有权限的目录内进行操作。
- 邀请机制：租户管理员生成邀请码/邀请链接，用户注册后凭邀请加入租户。
- 权限粒度：v1 以租户级角色为主；目录级 ACL（把特定文件夹授权给特定成员）列为二期增强。

### 2.9 管理员后台

- 平台级管理员（超级管理员）：
  - 用户管理：查看、启用/禁用账号、重置密码；
  - 租户管理：查看租户列表、调整租户容量配额、禁用租户；
  - 用量统计：注册数、租户数、存储用量、上传下载次数；
  - 操作日志查询。
- 租户级管理员（OWNER/ADMIN）：管理本租户成员与角色、查看本租户用量。
- 操作日志：记录上传/下载/删除/分享/成员变更等关键操作（谁、对什么、何时），写入 `operation_log` 表供后台查询。

## 3. 非功能需求

- 安全：JWT + HTTPS；文件下载签名 URL 防盗链；SQL 注入/XSS/CSRF 防护；上传文件类型与大小校验；敏感操作（删除、彻底删除、修改密码）二次确认。
- 性能：文件列表接口 < 300ms；大文件上传不受单机内存限制；分片并发上传。
- 可靠性：上传失败重试、事务保证"文件记录+物理文件"一致性（先传后建记录，孤儿文件定时清理）。
- 可观测：接口日志、慢查询日志、上传/下载统计。
- 兼容：Chrome/Edge 最新版即可，暂不做 IE。

## 4. 技术选型（草案）

| 层 | 技术 | 说明 |
|---|---|---|
| 后端框架 | Spring Boot 3.x + Java 17 | 主框架 |
| ORM | MyBatis-Plus | 国内生态成熟、上手快 |
| 数据库 | MySQL 8.x | 元数据 |
| 缓存 | Redis | Token 会话、验证码、热点数据 |
| 存储 | 本地磁盘 | StorageService 抽象，二期可平滑切换 MinIO/OSS |
| 认证 | Spring Security + JWT | 无状态 + Refresh Token |
| 定时任务 | Spring Task / XXL-Job（二期） | 回收站清理、孤儿文件清理 |
| 前端框架 | Vue 3 + Vite + TypeScript | 组合式 API |
| 状态管理 | Pinia | |
| UI 组件库 | Element Plus | |
| HTTP | Axios | 拦截器统一处理 token/错误 |
| 文件上传 | 原生 fetch 分片 + Web Worker（可选） | 大文件切片、断点续传 |
| 构建/部署 | Maven + Docker Compose | 前后端分离部署 |
| AI 接入 | OpenAI 兼容云端 API | 后端适配层隔离具体厂商，SSE 流式输出 |

## 5. 数据模型草案（核心表）

- `user`：id, username, email, password_hash, nickname, avatar, status, is_admin（平台管理员）, created_at
- `tenant`：id, name, owner_user_id, capacity_used, capacity_total, status, created_at
- `tenant_member`：id, tenant_id, user_id, role（OWNER/ADMIN/MEMBER）, joined_at
- `file`（文件与目录统一表，type 区分 FILE/DIRECTORY）：
  - id, tenant_id, uploader_id, parent_id, name, type, size, storage_path（物理文件 key）, md5, mime_type, status（NORMAL/RECYCLED/DELETED）, deleted_at, original_parent_id, created_at, updated_at
  - 说明：目录也是一行记录，parent_id 构成树；软删除靠 status + deleted_at。
- `file_chunk`：id, file_md5, chunk_index, storage_path, size（分片临时表/或用 Redis 管理进行中状态）
- `share`：id, tenant_id, sharer_id, file_id, share_code, expire_at, extract_code, status（ACTIVE/CANCELLED/EXPIRED）, created_at
- `operation_log`：id, tenant_id, user_id, action, target_type, target_id, detail, created_at
- `user_session`：id, user_id, refresh_token, device, expire_at（Redis 为主，表做备份，可选）
- AI 预留：`ai_conversation`（会话）、`ai_message`（消息，含 role/content/引用的文件 id）

## 6. 接口规划草案（REST）

```
POST   /api/auth/register
POST   /api/auth/login
POST   /api/auth/refresh
POST   /api/auth/logout
GET    /api/user/me

GET    /api/files?parentId=&keyword=&type=&page=&size=      # 列表 + 搜索合一
POST   /api/files/mkdir
POST   /api/files/upload/init                              # 秒传判断/分片初始化
POST   /api/files/upload/chunk
POST   /api/files/upload/merge
GET    /api/files/{id}/download
GET    /api/files/{id}/download-zip                        # 文件夹打包
POST   /api/files/move
POST   /api/files/rename
DELETE /api/files/{id}                                     # 进回收站

GET    /api/recycle
POST   /api/recycle/{id}/restore
DELETE /api/recycle/{id}                                   # 彻底删除
DELETE /api/recycle/clear

POST   /api/shares
GET    /api/shares
DELETE /api/shares/{id}
GET    /api/public/shares/{code}                           # 访客访问
GET    /api/public/shares/{code}/download

GET    /api/tenants/current                                # 当前租户信息与配额
GET    /api/tenants/current/members
POST   /api/tenants/current/invitations                    # 生成邀请码/邀请链接
DELETE /api/tenants/current/members/{userId}
PUT    /api/tenants/current/members/{userId}/role

GET    /api/admin/users                                    # 平台管理员后台
PUT    /api/admin/users/{id}/status
GET    /api/admin/tenants
PUT    /api/admin/tenants/{id}/quota
GET    /api/admin/stats
GET    /api/admin/operation-logs
```

## 7. 迭代计划（草案）

- **M1（地基）**：项目骨架（前后端）、数据库建表、用户注册/登录/JWT、多租户基础（租户/成员/角色/邀请）、统一异常与返回格式。
- **M2（核心）**：上传（普通+分片+秒传）、下载、目录管理、文件列表。
- **M3（完善）**：搜索、回收站、分享、配额、管理员后台基础。
- **M4（体验）**：前端 UI 打磨（拖拽、进度条、预览图片/视频/PDF）、打包下载。
- **M5（AI）**：AI 对话框架（会话、多轮、流式输出），再逐步接文件问答（RAG）。

## 8. 已确认决策（2026-12-01）

1. 使用对象：多人团队（小规模），采用多租户权限模型（租户 + OWNER/ADMIN/MEMBER 角色）。
2. 存储：v1 使用本地磁盘，抽象 StorageService 接口，二期可切换 MinIO/OSS。
3. ORM：MyBatis-Plus。
4. UI 组件库：Element Plus。
5. AI 接入：OpenAI 兼容云端 API，后端做适配层，SSE 流式输出。
6. 管理员后台：纳入一期，管理用户与租户配额。
7. 回收站保留天数：默认 30 天，可配置。
8. 文件预览：一期支持图片/视频/音频/文本，Office/PDF 在线预览放二期。

## 9. 遗留待定项

1. 目录级 ACL（按文件夹授权给特定成员）：暂列二期。
2. 租户默认配额：需求方提出"比如 10MB，后台可调"——10MB 小于常见单张照片，疑似笔误（或为 10GB），已记为默认 10MB 但待最终确认；无论取值多少，后台均可调整。

