# 安卓接入前维护

2026-12-02 · v0.3.3（versionCode 7，Room v4）

- 记账表单的金额、日期、备注、分类、标签和一次性标记随 Android 保存状态恢复。取消表单时清除草稿。新增账目限已发生日期，旧版未来账目保留在列表并标注「未发生」，到期前从预算、觉察和报表中排除。
- 删除账目、设置和清除预算、沿用上月预算都有失败反馈。首页写入串行处理。分类初始化、新增与归档在 Room 事务中完成，保护同名检查和至少一个可用分类的规则。
- 设置页的 JSON 备份包含账目、分类、标签、关联和预算。用户通过系统文件选择器指定位置。恢复前显式确认替换本机账本，校验文件后以事务恢复。主题等应用偏好保留在本机。格式 v1 最大 32 MiB，文件为明文，应保存在用户选择的可信位置。
- 自动备份规则排除 Android 系统云备份中的应用数据。Android 12 及以上允许系统设备间迁移数据库和 DataStore 文件。旧 Android 支持用户选择的 JSON 备份与恢复。
- Android CI 对 PR 和 `master` 推送执行单元测试、Lint、Debug 构建。发版前单独执行模拟器仪器测试，见 [提交流程](RELEASE-WORKFLOW.md)。

Android 备份规则参见[官方说明](https://developer.android.com/identity/data/autobackup)。CI 使用 GitHub 官方的 [checkout](https://github.com/actions/checkout) 和 [setup-java](https://github.com/actions/setup-java)。

## 验收

- 本地通过 JVM 单元测试、Lint、Debug 构建和模拟器安装。Android 16 模拟器的 51 项仪器测试通过，覆盖 Room v1 到 v4 完整升级、分类并发、备份复原、无效备份拒绝和数据库写入失败回滚。
- 模拟器通过后台进程回收验收。未提交的 ¥42.50、备注和一次性标记在重新进入应用后保留，保存得到一笔账目。通过系统文件选择器导出、删除验收账目、确认恢复，再核对恢复后的金额和备注。验收文件和账目均已清理。
- GitHub 托管 CI 由首次 PR 验证。真机换机和 0.3.3 覆盖安装属于发版验收。
