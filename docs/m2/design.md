# M2 设计文档：文件核心

## 1. 存储层设计

### 1.1 接口抽象

```java
public interface StorageService {
    String store(InputStream in, String relativePath);   // 落盘, 返回相对路径
    InputStream open(String relativePath);                // 打开读取流
    void delete(String relativePath);                     // 删除物理文件
    boolean exists(String relativePath);
}
```

- `LocalStorageService`：写入配置目录 `wangpan.upload.base-dir`（默认 `./data/files`），v1 唯一实现；二期可加 `MinioStorageService` 无缝替换。
- 路径规则：`{tenantId}/{yyyyMM}/{uuid32}.{ext}`。ext 从原始文件名后缀提取并做白名单字符校验（只允许字母数字），不含用户输入的文件名。
- 路径安全：所有 open/delete 前对 relativePath 做规范化校验，禁止包含 `..`、绝对路径、反斜杠。

### 1.2 一致性约定

```
直传:   校验 → 落盘 → 开事务[扣配额+建记录] → 失败则回删物理文件
分片:   init → 逐片落盘 → merge(校验) → 开事务[扣配额+建记录] → 失败回删物理文件
秒传:   md5 命中 → 开事务[扣配额+建记录]（新记录复用已有 storage_path）
软删除: 仅更新 status，不碰物理文件（秒传导致物理文件可能被多条记录引用）
```

孤儿物理文件（落盘后事务失败回删失败、进程崩溃等）由 M3 定时对账清理。

## 2. 数据与进度

### 2.1 file 表（沿用 M1 schema，不新增迁移）

type=1 目录 / 2 文件；status=1 正常 / 2 回收站；size 为字节数；md5 32 位小写 hex。

### 2.2 分片进度（Redis）

```
key:   wangpan:upload:{uploadId}            (TTL 24h, 每次 chunk 触碰续期)
hash:  fileName / size / totalChunks / md5 / tenantId / uploaderId / parentDirId / chunkSize
set:   wangpan:upload:{uploadId}:done       (已传分片 index)
```

- init 创建 hash；chunk 完成写入 done 集合并落盘单片临时文件 `tmp/{uploadId}/{index}`；
- merge 校验 done 数量 == totalChunks、按序合并、校验总大小与 MD5；
- 合并产物移入正式路径（rename/移动操作），删除临时目录与 Redis key。

## 3. 接口契约

统一返回 `{code, message, data}`，`0` 成功。错误码：`40001` 参数错误、`40301` 无权访问、`40901` 重名/冲突、`41301` 超过单文件上限、`41302` 配额不足、`41501` 文件类型被禁止。

```
GET    /api/files?parentId=&page=&size=          列表(目录前+文件名升序,分页)
GET    /api/files/breadcrumb?dirId=              面包屑路径
POST   /api/files/mkdir        {parentId,name}
POST   /api/files/rename       {id,name}
POST   /api/files/move         {id,targetParentId}
DELETE /api/files/{id}                           软删除(级联子孙)

POST   /api/files/upload/init  {parentDirId,fileName,size,md5}
         → data:{uploadId|null, instant:boolean, fileId, chunkSize, uploadedChunks[]}
         秒传命中: instant=true 且已建记录返回 fileId
POST   /api/files/upload/chunk?uploadId=&index=   (multipart 单片)
POST   /api/files/upload/merge {uploadId}
         → data:{fileId}

GET    /api/files/{id}/download                   流式下载
```

所有接口从 TenantContext 取租户，所有 id/parentId 均校验 `tenant_id` 归属。

## 4. 关键时序

### 4.1 分片上传

```
前端                     后端
 │ 计算 MD5/size          │
 │── init ──────────────▶│ 校验配额/类型 → 建 Redis 任务 → 返回 uploadedChunks
 │◀─ uploadId, 已传列表 ──│
 │ 并发3 逐片 POST chunk ▶│ 落盘单片, 记入 done
 │ 全部完成 → merge ────▶│ 校验→合并→移正式路径→事务[扣配额+建记录]
 │◀─ fileId ─────────────│
```

### 4.2 断点续传恢复

页面刷新/重开浏览器后，前端用同一 (md5,size) 再次 init：后端发现进行中任务（按 tenantId+md5+size 查 Redis 或临时目录）→ 返回 uploadId 与 uploadedChunks，前端跳过已传分片继续。

## 5. 前端设计

### 5.1 页面

- `HomeView` 内容区替换为文件列表页：面包屑 + 工具栏（新建文件夹/上传/刷新）+ 表格（名称/大小/类型/修改时间/操作列）+ 分页器。
- 操作列：重命名、移动（目录树弹窗选择目标）、删除（确认弹窗）。
- 目录双击进入，面包屑点击跳转。

### 5.2 上传组件

- 顶栏"上传文件"按钮 + 整页拖拽接收区；多文件排队。
- 每个任务：按 50MB 阈值选择直传或分片；分片任务并发 3、单片失败重试 2 次。
- 右下角上传面板：任务列表 + 进度条（直传按 axios onUploadProgress；分片按完成分片数/总片数）。
- 状态：排队/上传中/秒传成功/已完成/失败(可重试)。

### 5.3 API 封装

`frontend/src/api/files.ts`：列表/面包屑/目录操作/软删除/下载(getBlob)；上传走独立模块 `upload.ts`（ FileReader 切片 + 并发池）。

## 6. 兼容与回归

- M1 认证与 `/me` 不受影响；每次提交前后端 `mvn -q -DskipTests compile`、前端 `npm run build` 必须通过。

