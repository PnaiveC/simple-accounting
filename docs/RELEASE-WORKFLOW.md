# 安卓维护提交与发版

本轮改动提交到现有安卓仓库 `simple-accounting`。网页启动后按[仓库边界](adr/0002-two-repositories.md)创建平级仓库并分别提交。容器索引届时在容器仓库单独提交。

## 本轮提交

在安卓仓库执行。每次提交前用 `git diff --cached --check` 和 `git diff --cached --stat` 核对暂存内容。

```powershell
Set-Location C:/Users/Prologue/develop/ai-power/simple-accounting
git status --short --branch
git switch -c codex/android-pre-integration

git add -- app
git diff --cached --check
git diff --cached --stat
git commit -m "fix(android): 完善本地账本可靠性与备份恢复"

git add -- .github/workflows/android-ci.yml
git diff --cached --check
git diff --cached --stat
git commit -m "ci(android): 校验单元测试、Lint 和调试构建"

git add -- README.md CONTEXT.md docs/HANDOFF.md docs/ANDROID-PRE-INTEGRATION.md docs/RELEASE-WORKFLOW.md docs/adr/0002-two-repositories.md docs/integration
git diff --cached --check
git diff --cached --stat
git commit -m "docs: 定义双仓协作和跨端接入契约"

git push -u origin codex/android-pre-integration
```

推送后创建指向 `master` 的 PR，并等待 Android CI。发布前运行模拟器仪器测试，并用旧版安装检查覆盖升级、备份恢复与日常录入。发布 APK 保持现有应用 ID 和签名连续性。通过验收后在合入的目标提交上创建并推送 `v0.3.3` 标签。签名材料、个人账本和本机环境配置留在仓库之外。

## 后续跨仓提交

网页启动时创建 `simple-accounting-web`，先提交权威契约和共享样例，再提交后端、网页与联调实现。安卓侧另起分支更新契约版本和适配，两个 PR 互相引用并记录兼容版本。两个仓库各自发版。
