# simple-accounting 交接文档

> 更新于 2026-12-02。端侧分工见 [项目基线](PROJECT-BASELINE.md#产品定位与端侧分工)，安卓规则与模拟器验收见 [安卓体验与稳定性](ANDROID-STABILIZATION-DRAFT.md)。

## 当前状态

- 构建版本 `versionCode 6 / versionName 0.3.2`，包名 `cn.prologuez.simpleaccounting`。
- 应用已是可运行的本地安卓记账工具：月度账目、快速录入/编辑/删除、预算与觉察、分类、标签、月/年报表、主题和 CSV 导出均已接入入口。
- 0.3.2 增加同期支出比较和一次性支出标记，修复预算超支文案，账目和标签关联在同一事务保存。
- 用户已确认安卓真机验收完成。

## 事实优先级

1. 当前代码与构建配置。
2. [安卓体验与稳定性](ANDROID-STABILIZATION-DRAFT.md)记录本轮设计与验收。
3. [`CONTEXT.md`](../CONTEXT.md)记录项目术语。
4. [项目基线](PROJECT-BASELINE.md)定义已确认的端侧分工，并保留 0.3.1 快照。[`archive/`](archive/)供历史追溯。

## 可运行链路

| 能力 | 入口与链路 |
| --- | --- |
| 首页月度视图 | `MainActivity` → `HomeScreen` → `HomeViewModel` → `MonthOverview` |
| 新增/编辑 | 首页 FAB/行点击 → `EntryFormViewModel` → `RoomEntryFormSaver` 事务 |
| 删除 | 左滑/长按多选 → `MonthListInteraction` → `HomeViewModel.deleteEntries` |
| 预算/觉察 | `HomeViewModel` 合并两月预算和账目 → `BudgetBar` / `SpendingInsightRow` |
| 分类/标签 | 表单内管理 → `CategoryCatalog` / `TagRepository` |
| 月/年报表 | 顶栏报表入口 → `ReportViewModel` → `buildReport` → `ReportScreen` |
| 设置/导出 | 设置抽屉 → `SettingsViewModel` + `CsvExporter` |

## 数据与关键约束

- Room v4 共 5 张表。迁移 `3→4` 为 `entries` 增加 `isOneTimeExpense`，旧账目默认未标记。保留 schema 1–4 和完整迁移链。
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

安卓是主端，网页是辅助端。安卓保留收支总览、预算、觉察和基础分析。当前处于决策讨论阶段。

1. 安卓真机验收已完成。补安卓 CI 的方向已获认可，列为独立维护事项。
2. 恢复安卓维护时，优先评估完整备份与恢复。
3. 启动网页端时，优先验证跨周期复盘、多维筛选或对账等大屏场景。
4. 确认跨端共享账本需求后，再定共享契约、同步策略、仓库边界和联调测试。

## 验证命令

```powershell
.\gradlew.bat testDebugUnitTest --console=plain
.\gradlew.bat connectedDebugAndroidTest --console=plain
.\gradlew.bat assembleDebug --console=plain
```

仪器测试需要 `Medium_Phone_API_36.1` 或可用真机；交付仍应先验证模拟器，再交用户真机确认。

## 文档归档

旧版本任务、v0.2.1 未完成诉求和 v0.3.0 PRD 已移入 [`archive/`](archive/)；其内容保留追溯价值，当前施工依据以本文件、基线文档和当前代码为准。
