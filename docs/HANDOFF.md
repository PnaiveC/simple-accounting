# 节流记账 · 开发交接

2026-12-15 · 当前 v0.5.0 已实现 · 下一轮 **v0.6.0 多预算**，尚未开发。

## 下个会话从这里开始

1. 先读 [AGENT.md](../AGENT.md)，核对分支、工作树与本地变更。以代码核实当前行为，以[路线图](ROADMAP.md)确认版本范围。
2. 打开 [v0.6.0 实施清单](V0.6.0.md)，先确认旧账、分类限额、跨期回款和预算生命周期。按[设计样例](EXPENSE-BUDGETS.md)补测试，更新实施清单后再开发。
3. 本轮交付多预算归属、两级预留和软约束。场景与结算分别排在 v0.6.1、v0.6.2。收入独立分析后置，账号与后端见[长期边界](PRODUCT.md)。

## 当前能力与验收欠项

- 应用 `cn.prologuez.simpleaccounting`，versionCode 9，安卓本地单账本。月总预算和分类限额独立，非日常标记可筛选，仍扣预算。未设预算不影响记账。
- 回款按到账月冲减净支出，允许净额为负，预算用量最低为零。趋势、分类占比和同期比较看原始消费。收入不抵扣支出。原单有关联时禁止编辑和删除。
- v0.5.0 已通过 JVM、Lint、Debug 构建与 55 项模拟器仪器测试。尚未验证真机覆盖升级、真实账本以及小屏、大字体和深色模式的逐屏操作。详见[验收记录](archive/V0.5.0.md)。
- 旧版全局查账和删除撤销并入 v0.8.1。待收提醒、切月手势等保留为候选。当前无登录、同步或付费能力。

## 可运行链路

| 能力 | 入口与链路 |
| --- | --- |
| 首页月度视图 | `MainActivity` → `HomeScreen` → `HomeViewModel` → `MonthOverview` |
| 新增/编辑 | 底栏加号/行点击 → `EntryFormViewModel` → `RoomEntryFormSaver` 事务 |
| 删除 | 左滑/长按多选 → `MonthListInteraction` → `HomeViewModel.deleteEntries` |
| 预算/觉察 | `HomeViewModel` 合并两月预算和账目 → `BudgetPace` / `BudgetBar` / `CategoryBudgets` / `SpendingInsightRow` |
| 分类/标签 | 表单内管理 → `CategoryCatalog` / `TagRepository` |
| 月/年报表 | 底栏复盘 → `ReportViewModel` → `buildReport` → `ReportScreen` |
| 设置/导出/备份 | 我的 → `SettingsViewModel` + `CsvExporter` / `LedgerBackup` |

## 数据与关键约束

- Room v6 共 6 张表。迁移 `5→6` 新增可空的 `refundOf`、`returnKind` 及原单索引。迁移 `4→5` 新增 `category_budgets` 表。迁移 `3→4` 为 `entries` 增加 `isOneTimeExpense`，旧账目默认未标记。保留 schema 1–6 和完整迁移链。
- 金额用 `Long` 存“分”；账目日期存 `LocalDate.toEpochDay()`；分类和标签删除均为归档。
- 标签为全局标签，账目可多选；标签维度报表允许同一账目重复计入多个标签。
- 首页与报表都由 Room Flow 驱动。首页在跨天和回到前台时更新对比区间。报表筛选条件按交集生效，金额条件为严格大于。

- JSON 写格式 3，读格式 1–3。恢复前校验原单引用、日期、类型与累计金额。CSV 用于分析，不能替代可恢复备份。
- 月预算按本地自然月截至今天计算，排除未来日期。明日起日均可用按剩余天数向下取整到分，超支按零，月末不显示。月底预测按已过天数线性估算，取最近一分。

## 工程索引

[术语](../CONTEXT.md) · [技术经验](EXPERIENCE.md) · [列表交互决策](adr/0001-month-list-interaction-pure-reducer.md) · [仓库分工](adr/0002-two-repositories.md) · [验收与发版](RELEASE-WORKFLOW.md) · [历史归档](archive/README.md)

`HomeScreen` 和 `ReportScreen` 体量较大，报表仍直接依赖 Room 实体。新增计算优先放在可单测的领域逻辑，避免多个页面重复计算。
