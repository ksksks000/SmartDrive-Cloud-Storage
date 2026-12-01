# M3 设计文档：回收站 / 搜索 / 分享 / 管理后台基础

## 1. 回收站（梯度 1）

### 1.1 数据模型（沿用 M2）

`file.status=2` 回收站、`deleted_at` 删除时间、`original_parent_id` 原父目录，均已存在，无 schema 变更。彻底删除 v1 直接物理删除记录行。

### 1.2 核心逻辑

**列表**：`tenant_id=? AND status=2` 按 `deleted_at DESC` 分页；原目录名通过 `original_parent_id` 反查，父目录自身已删除或不存在时返回 `originalParentName=null`（前端显示"—"）。

**恢复**：

```
1. 收集目标项与其 status=2 子孙（级联恢复，简化决策）
2. 目标父目录 = original_parent_id 归属校验通过且 status=1 ? 原目录 : 根目录(0)
3. 逐项 status→1、deleted_at/original_parent_id 置空、uniqueName 处理目标位置重名
```

事务包裹；重名走 M2 `uniqueName`（同级追加序号）。

**彻底删除（手动/清空/定时共用）**：

```
1. 级联收集 status=2 子孙 ids
2. 文件记录：引用计数(tenant_id+storage_path 且 id!=自身 且 status IN(1,2))=0 时删物理文件；>0（秒传复用）仅删记录
3. 释放配额：SET capacity_used = GREATEST(capacity_used - size, 0)，按文件 size 合计一次
4. 物理删除 file 行（deleteBatchIds）
```

事务包裹；物理文件删除在事务外执行（失败仅告警，孤儿文件由定时任务兜底）。

**自动清理**：`@EnableScheduling` + `@Scheduled(cron="0 0 3 * * ?")` 每天凌晨 3 点；`wangpan.recycle.retention-days=30` 配置项控制保留期；查询 `status=2 AND deleted_at < now - retention` 逐项走彻底删除逻辑。

### 1.3 接口

```
GET    /api/files/recycle?keyword=&page=&size=   列表(倒序分页)
POST   /api/files/recycle/{id}/restore           恢复 → data:{restoredCount, targetParentId}
DELETE /api/files/recycle/{id}                   彻底删除单个
DELETE /api/files/recycle/clear                  清空 → data:{removedCount}
```

## 2. 文件搜索（梯度 2）

`GET /api/files/search?keyword=&type=&page=&size=`

- 条件：`tenant_id=? AND status=1 AND type=2`，`name LIKE '%kw%'`（`%`、`_`、`\` 转义后传入），keyword 长度 1~64。
- 类型映射（后端枚举，按扩展名）：image=jpg/jpeg/png/gif/webp/svg/bmp；video=mp4/mov/avi/mkv/webm；audio=mp3/wav/flac/m4a/ogg；doc=doc/docx/xls/xlsx/ppt/pptx/pdf/txt/md/csv；archive=zip/rar/7z/tar/gz；other=其余。
- 返回字段与文件列表一致 + `parentId`（跳转所在目录用）。

## 3. 分享（梯度 3）

### 3.1 数据模型（schema 已有 share 表，无变更）

`share_code` 32 位 hex（UUID）；`extract_code` 可空；`expire_at` 可空=永久；`status` 1 有效/2 取消。

### 3.2 有效性判定（访客侧统一）

`status=1 AND (expire_at IS NULL OR expire_at > now) AND file.status=1 AND file.tenant_id=share.tenant_id`

### 3.3 接口

```
POST   /api/shares {fileId, expireDays(1|7|30|0=永久), extractCode?}   生成 → data:{shareCode, shareUrl, extractCode}
GET    /api/shares                                                    我的分享列表(含实时状态标注)
DELETE /api/shares/{id}                                               取消(status=2)

GET    /api/public/shares/{code}                                      访客查看(名称/大小/类型/需提取码)
GET    /api/public/shares/{code}/download?extractCode=                访客下载(校验提取码)
```

- SecurityConfig 放行 `/api/public/**`；share 表随 M1 schema 已建好。
- 生成时校验：文件归属当前租户、`type=2`、`status=1`；`share_url = {origin}/s/{code}` 由前端拼接展示。

## 4. 管理后台基础（梯度 4）

```
GET    /api/admin/users?keyword=&page=&size=         用户列表(不含 password_hash)
PUT    /api/admin/users/{id}/status {status}         启用/禁用(禁止禁用自己)
GET    /api/admin/tenants?page=&size=                租户列表(owner 用户名 join)
PUT    /api/admin/tenants/{id}/quota {capacityTotal} 调整容量(capacity_total >= capacity_used)
```

- 鉴权：新增 `AdminGuard.requireAdmin()`（读 `TenantContext.CurrentUser.admin`），四个接口统一前置校验；失败 `40301`。
- 禁用用户后：其已有 access token 在有效期内仍可用（JWT 无状态，v1 接受，注明）。

## 5. 前端设计

| 页面 | 内容 |
|------|------|
| RecycleView（替换占位） | 表格：名称/类型/大小/原目录/删除时间/剩余天数/操作（恢复、彻底删除）；工具栏：清空回收站（二次确认）、刷新 |
| FileListView 增强 | 工具栏加搜索框（回车触发）；操作列加"分享"按钮 → 弹窗（有效期/提取码）→ 成功后展示链接+复制；搜索模式复用列表表格展示结果，含"前往所在目录" |
| ShareView（替换占位） | 我的分享表格：文件名/链接/提取码/创建时间/状态/操作（复制、取消）；状态由后端实时计算 |
| AdminView（新增，仅 admin 可见） | el-tabs：用户管理（搜索/启停）、租户管理（列表/配额编辑弹窗）；侧栏入口按 `userStore.userInfo.admin` 条件渲染 |

`frontend/src/api/` 新增 `recycle.ts`、`share.ts`、`admin.ts`，搜索并入 `files.ts`。

## 6. 兼容与回归

- M1/M2 全部接口不改动行为；`FileListView` 的 `watch([dirId, page])` 逻辑保留，搜索为独立查询模式。
- 每步提交前后端 `mvn -q -DskipTests compile`、前端 `npm run build` 通过；回收站梯度加接口冒烟（软删 → 列表 → 恢复 → 重名 → 彻底删 → 配额释放 → 定时清理）。
