# AGENTS.md — AI 开发协作规范

本项目由 AI 助手与开发者协作开发。AI 必须严格遵守以下规则。

## 项目信息

- 技术栈：Java 21 + Spring Boot 3 + MyBatis-Plus（后端）；Vue 3 + Vite + TypeScript + Element Plus（前端）
- 主分支：`main`
- 测试命令：后端 `mvn -DskipTests compile`；前端 `npm run build`（暂无自动化测试，以上为最小可运行验证）
- 远程仓库：https://github.com/ksksks000/SmartDrive-Cloud-Storage.git
- 自动 push：**禁止**。除非用户明确说"可以 push"，否则只做本地 commit。

## 铁律

1. `main` 分支必须始终保持可运行（可编译、可启动）。
2. 每次任务开始前，先检查 `git status` 和当前分支；工作区有未提交改动时，先说明改动内容并询问用户提交、暂存还是丢弃，不得直接覆盖。
3. 每完成一个可运行的功能或修复，立即 `git commit`，不留跨功能的大杂烩改动。
4. 每次改动后必须运行测试或最小验证，通过后才能提交；失败先修复，无法修复则丢弃或回退，不得谎报通过。
5. 小步改动，禁止一次性大重构；每次只做一个明确的小功能或小修复。
6. 不提交密钥、token、数据库密码、`.env` 等敏感信息；不提交模型权重、数据集、日志、缓存等大文件。
7. 提交信息使用前缀：`feat:` / `fix:` / `test:` / `docs:` / `chore:`；每个 commit 只包含一个逻辑变更，不混入无关文件。
8. 有不确定性的改动先建分支（`feat/xxx`、`fix/xxx`、`exp/xxx`）；实验失败时删除分支或回退，不得合入 `main`。
9. 遇到测试失败、合并冲突、工作区脏、无法回退等情况，立即停下说明原因和可选方案，不得擅自继续大改。

## 最小验证命令

```bash
# 后端（在 backend/ 目录）
mvn -q -DskipTests compile

# 前端（在 frontend/ 目录）
npm run build
```

