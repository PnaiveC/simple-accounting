# simple-accounting 交接文档

> 更新于 2026-12-12。端侧分工见 [项目基线](PROJECT-BASELINE.md#产品定位与端侧分工)，当前迭代见 [0.5.0 账务准确性](V0.5.0.md)。

## 当前状态

- 0.5.0 新增原支出关联回款，入口见 [本轮说明](V0.5.0.md)。Room 6 和备份格式 3 已加入回款关联和回款种类。原消费分析和到账净额分别统计。

- 复盘已支持支出性质筛选、单向总览和可切换参考线，详见 [复盘体验修订](V0.4.0.md)。原一次性标记沿用，数据库及备份格式不变。当前非日常支出仍扣预算，后续多预算归属见[路线图](ROADMAP.md)。

- [路线图](ROADMAP.md)记录「预算管理 + 消费觉察」的优先级与版本边界。界面调整独立于预算计算。底栏切换账本、预算、复盘、我的，加号打开记账，标签在表单弹窗选择。
- 构建版本 `versionCode 9 / versionName 0.5.0`，包名 `cn.prologuez.simpleaccounting`。
- 应用已是可运行的本地安卓记账工具：月度账目、快速录入/编辑/删除、预算与觉察、分类、标签、月/年报表、主题和 CSV 导出均已接入入口。
- 0.3.2 增加同期支出比较和一次性支出标记，修复预算超支文案，账目和标签关联在同一事务保存。
- 用户已确认 0.3.2 真机验收完成。0.3.3 的变更和验证见 [接入前维护记录](ANDROID-PRE-INTEGRATION.md)。
- [0.4.0](V0.4.0.md) 加入分类预算、日均可用、时间进度和月底预测。分类预算与总预算互不修改，备份格式升级到 2，支持恢复格式 1。

## 事实优先级

1. 当前代码与构建配置。
2. [账务准确性](V0.5.0.md)记录本轮设计与验收。
3. [`CONTEXT.md`](../CONTEXT.md)记录项目术语。
4. [项目基线](PROJECT-BASELINE.md)定义已确认的端侧分工，并保留 0.3.1 快照。[`archive/`](archive/)供历史追溯。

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

## 已知缺口与风险

- 历史候选包括顶部切月手势、周预算、规划栏、删除撤销、搜索和多账本。
- 网页端、后端、AI、登录、云同步、导入、账户/币种/稳定业务 ID/同步版本/tombstone 均未体现。
- `ReportScreen` 与 `HomeScreen` 体量过大；报表 ViewModel 直接依赖 Room 实体，数据层接口仍泄漏持久化类型。
- 自动化仪器测试覆盖 DAO、迁移、Repository、DataStore、CSV 和数据库链路。界面操作验收见本轮文档。
- 无用或测试专用路径包括 `EntryRepository.getMonth()`、单条 `delete(entryId)`、`CategoryRepository.observeAll()/categoriesOf()/defaultCategoryOf()`、未归档标签 Flow及多个 `count()`；清理前先确认测试依赖。
- `activity_splash.xml`、`splash_slogan.png` 未被引用；实际仍使用系统启动背景，没有人造延时。

## 面向后续演进的建议顺序

安卓是主端，网页是辅助端。本地备份恢复和安卓 CI 已纳入 0.3.3。跨端实施从 [README 文档索引](../README.md)进入。

## 验证命令

```powershell
.\gradlew.bat testDebugUnitTest lintDebug --console=plain
.\gradlew.bat connectedDebugAndroidTest --console=plain
.\gradlew.bat assembleDebug --console=plain
```

仪器测试需要 `Medium_Phone_API_36.1` 或可用真机；交付仍应先验证模拟器，再交用户真机确认。

## 文档归档

旧版本任务、v0.2.1 未完成诉求和 v0.3.0 PRD 已移入 [`archive/`](archive/)；其内容保留追溯价值，当前施工依据以本文件、基线文档和当前代码为准。
