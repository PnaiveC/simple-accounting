# 节流记账 · 开发交接

2026-12-20 · 当前开发版 v0.7.1（versionCode 14），消费归因与月年成本明细已实现，待真机与真实账本验收。

## 下个会话从这里开始

1. 先读 [AGENT.md](../AGENT.md)，核对分支、工作树与本地变更。详见 [v0.6.0 验收](V0.6.0.md)。
2. 在隔离设备复测覆盖升级、备份恢复和小屏、大字体、深色模式。未操作真实账本。
3. 按[场景与结算](EXPENSE-BUDGETS.md)验收两阶段，保留升级与结算结果。
4. 按 [v0.7.0 试用清单](V0.7.0.md) 检查折叠、分类限额、主题和键盘体验，再按 [v0.7.1 清单](V0.7.1.md) 核对消费差额与月年构成。下一步按[路线图](ROADMAP.md)优先试算与预留，收入增强为低优先级。

## 当前能力与验收欠项

- 应用 cn.prologuez.simpleaccounting，安卓本地单账本。月度生活费、年度预算和起止日期专项可并存。分类限额只算生活费。消费性质与归属独立。
- 回款随原单归属。生活费按到账月回补，专项和年度即使结束也回补原预算。原单有关联时禁止编辑和删除。
- 实际消费、净额与生活费用量分开计算。复盘按直接归属过滤，含下级的汇总在预算页查看。
- [v0.7.1 验证](V0.7.1.md)使用 Android 16 隔离模拟器与合成账目。试用包位于仓库内 `dist/simple-accounting-v0.7.1-0184e4f-debug.apk`。升级前请先备份 JSON。
- v0.7.0 JVM、Lint、Debug 构建与 Android 16 模拟器 59 项仪器测试通过。360 × 640 dp 合成账本升级和截图见 [验证记录](V0.7.0.md)。真机与真实数据待验收。

## 可运行链路

| 能力 | 入口与链路 |
| --- | --- |
| 首页月度视图 | `MainActivity` → `HomeScreen` → `HomeViewModel` → `MonthOverview` |
| 新增/编辑 | 底栏加号/行点击 → `EntryFormViewModel` → `RoomEntryFormSaver` 事务 |
| 删除 | 左滑/长按多选 → `MonthListInteraction` → `HomeViewModel.deleteEntries` |
| 预算/觉察 | `HomeViewModel` 合并两月预算和账目 → `BudgetPace` / `BudgetBar` / `CategoryBudgets` / `SpendingInsightRow` |
| 年度与专项 | `EntryDao` → `PlanSection` / `PlanPicker` / `PlanWarning`，金额与层级见 `Plan.kt` |
| 场景和结算 | 年度与专项 → 专项卡 → Scenes / 月复盘；预算页 → 结余池与结算 → Settlements → EntryDao 事务复核。改账后在原周期提示重新结算，确认前保留上次池余额。 |
| 分类/标签 | 表单内管理 → `CategoryCatalog` / `TagRepository` |
| 月/年报表 | 底栏复盘 → `ReportViewModel` → `buildReport` → `ReportScreen` |
| 设置/导出/备份 | 我的 → `SettingsViewModel` + `CsvExporter` / `LedgerBackup` |

## 数据与关键约束

- Room v9 共 9 张表。迁移 8→9 增加 settlements，按来源和周期取最后一笔确认，旧快照只供追溯。迁移 7→8 增加 scenes，按月保存原值、建议与确认额，规则见[场景设计](EXPENSE-BUDGETS.md)。迁移 `6→7` 增加 plans 和 entries.planId（0 生活费，−1 不纳入，正数指向计划）。迁移 `5→6` 新增可空的 `refundOf`、`returnKind` 及原单索引。迁移 `4→5` 新增 `category_budgets` 表。迁移 `3→4` 为 `entries` 增加 `isOneTimeExpense`，旧账目默认未标记。保留 schema 1–9 和完整迁移链。
- 金额用 `Long` 存“分”；账目日期存 `LocalDate.toEpochDay()`；分类和标签删除均为归档。
- 标签为全局标签，账目可多选；标签维度报表允许同一账目重复计入多个标签。
- 首页与报表都由 Room Flow 驱动。首页在跨天和回到前台时更新对比区间。报表筛选条件按交集生效，金额条件为严格大于。

- JSON 写格式 6，读格式 1–6。校验预算层级、日期范围、归属和回款一致性。恢复前校验原单引用、日期、类型与累计金额。CSV 用于分析，不能替代可恢复备份。
- 月预算按本地自然月截至今天计算，排除未来日期。明日起日均可用按剩余天数向下取整到分，超支按零，月末不显示。月底预测按已过天数线性估算，取最近一分。

## 工程索引

[术语](../CONTEXT.md) · [技术经验](EXPERIENCE.md) · [列表交互决策](adr/0001-month-list-interaction-pure-reducer.md) · [仓库分工](adr/0002-two-repositories.md) · [验收与发版](RELEASE-WORKFLOW.md) · [历史归档](archive/README.md)

账本列表和设置已独立为 LedgerEntries、SettingsPanel。ReportScreen 组装总览和日报、趋势、分布、筛选、分类明细与消费构成。领域计算集中在 MonthTotals、SpendingInsight、MonthlyComparison 和 CostBreakdown。ReportViewModel 仍负责将 Room 实体转为领域数据。
