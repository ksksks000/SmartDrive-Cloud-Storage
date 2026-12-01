# M2 执行文档：分步任务清单

> 规则：每步 = 一个可验证的小提交。开工前查 `git status`；完成后跑最小验证（后端 `mvn -q -DskipTests compile` / 前端 `npm run build`）再提交。

| # | 任务 | 内容 | 验证 | 提交信息 |
|---|------|------|------|----------|
| T1 | 存储层 | StorageService 接口 + LocalStorageService 实现 + 路径安全校验 + 配置项 | mvn compile | feat: 本地文件存储层 |
| T2 | 目录与列表 | File 实体/Mapper；mkdir/rename/move/list/breadcrumb 接口；越权与防循环校验 | mvn compile + 接口冒烟 | feat: 目录管理与文件列表接口 |
| T3 | 直传+秒传 | 直传接口(≤50MB)、黑名单校验、配额校验与扣减、秒传命中复用物理文件 | mvn compile + 冒烟 | feat: 文件直传与秒传 |
| T4 | 分片上传 | init/chunk/merge 三接口 + Redis 进度 + 断点续传恢复 + 合并校验 | mvn compile + 冒烟 | feat: 大文件分片上传与断点续传 |
| T5 | 下载 | 流式下载接口 + RFC5987 中文文件名 + 归属校验 | mvn compile + 冒烟 | feat: 文件流式下载 |
| T6 | 软删除 | 级联软删除(文件夹子孙置回收站状态) | mvn compile + 冒烟 | feat: 文件软删除到回收站 |
| T7 | 前端列表页 | 面包屑/表格/分页/新建/重命名/移动/删除 + api 封装 | npm run build | feat: 前端文件列表页 |
| T8 | 前端上传 | 上传队列组件(直传/切片并发3/秒传/断点续传) + 进度面板 + 拖拽 | npm run build + 联调 | feat: 前端上传能力 |
| T9 | 前端下载与联调 | 下载触发、端到端冒烟(建目录→上传→列表→下载→删除) | 端到端冒烟 | feat: 前端下载与端到端联调 |
| T10 | 文档收尾 | README 更新 M2 功能与验证方式 | — | docs: 更新 README 的 M2 说明 |

## 冒烟脚本（每步后端验证用）

```powershell
# 登录拿 token 后（M1 已验证），示例：
# 1. mkdir → 2. init/chunk/merge 上传 → 3. 列表确认 → 4. download 对比字节 → 5. DELETE 后列表不再出现
```

## 风险与预案

- 分片临时文件与 Redis 进度不同步（Redis 丢失/过期）→ init 时同时核对临时目录已落盘分片，Redis 作为缓存而非唯一真相。
- 并发 merge 同一 uploadId → Redis setnx 锁 + 状态幂等。
- 大事务超时 → merge 的合并 IO 放事务外，事务只包"扣配额+建记录"。

