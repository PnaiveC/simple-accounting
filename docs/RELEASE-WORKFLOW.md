# 安卓验证与发版检查

在 `simple-accounting` 独立仓库执行。改动前核对分支和本地修改，提交前检查暂存文件、差异和空白错误。签名材料、本机配置、真实账本和备份留在仓库外。

## 验证

CI 使用 JDK 21、Android SDK 36 和 Build Tools 35.0.0。见 [Android CI](../.github/workflows/android-ci.yml)。PR 和推送至 master 时执行第一行。第二行需要已连接的模拟器或测试设备，单独执行。

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug --console=plain
.\gradlew.bat connectedDebugAndroidTest --console=plain
```

仅改文档时核对相对链接、图片、版本与金额示例。提交前运行 `git diff --cached --check`、`git diff --cached --stat` 并审阅内容。

## 候选版本

- [ ] 核对应用 ID、签名连续性、版本名与递增的 versionCode。记录构建提交和验证设备。
- [ ] 在隔离设备上覆盖安装历史版本，核对账目、关联、归档分类、标签、预算及设置。使用不含隐私的样例复测异常恢复和回滚。
- [ ] 真实账本先另存可恢复副本，再在隔离环境演练升级与恢复。逐项核对总额和明细，保留原件。确认旧版能否读取新备份，注明回退限制。
- [ ] 走完离线记账、编辑、删除、月末切换、退款、预算和复盘。检查浅深色、小屏、大字体、后台恢复和错误反馈。
- [ ] 分开记录自动化、模拟器操作、真机验收、真实数据验证和尚未完成的项目。v1.0 另需通过[发布验收](ROADMAP.md)。
- [ ] 更新 README、交接和路线图，已结束的版本文档移入[归档](archive/README.md)，修正引用与图片路径，未完成事项带到下一轮。
- [ ] 发布时复核最终签名包、升级说明、已知限制与备份指引，确认发布提交与版本标签一致。
