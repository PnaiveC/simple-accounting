# simple-accounting 交接文档

> 更新：2026-11-20。新会话先读本文件与 [`PROJECT-BASELINE.md`](PROJECT-BASELINE.md)，再按需查代码；历史细节只看 [`archive/`](archive/)。

## 当前状态

- 独立 Git 仓库，分支 `master`；当前提交 `897392d`，相对 `origin/master` 领先 1 个提交。
- 构建版本 `versionCode 5 / versionName 0.3.1`；包名 `cn.prologuez.simpleaccounting`。
- 应用已是可运行的本地安卓记账工具：月度账目、快速录入/编辑/删除、预算与觉察、分类、标签、月/年报表、主题和 CSV 导出均已接入入口。
- 本轮只做代码与文档盘点，未改生产代码。`testDebugUnitTest` 通过；未本轮运行仪器测试或真机验收。
- 工作区原有用户改动：`README.md`、未跟踪的 `AGENT.md`；不得擅自覆盖或混入无关提交。

## 事实优先级

1. 当前代码与构建配置。
2. [`PROJECT-BASELINE.md`](PROJECT-BASELINE.md)：本次可核实基线。
3. [`../CONTEXT.md`](../CONTEXT.md)：术语。
4. [`../plan.md`](../plan.md)：产品动机与既有规则仍可参考，但版本和部分规划已过期；未经用户同意不得修改。
5. [`archive/`](archive/)：历史记录，只用于追溯，不作为当前事实。

## 可运行链路

| 能力 | 入口与链路 |
| --- | --- |
| 首页月度视图 | `MainActivity` → `HomeScreen` → `HomeViewModel` → `MonthOverview` |
| 新增/编辑 | 首页 FAB/行点击 → `EntryFormViewModel` → `EntryRepository` + `TagRepository` |
| 删除 | 左滑/长按多选 → `MonthListInteraction` → `HomeViewModel.deleteEntries` |
| 预算/觉察 | `HomeViewModel` 合并两月预算和账目 → `BudgetBar` / `SpendingInsightRow` |
| 分类/标签 | 表单内管理 → `CategoryCatalog` / `TagRepository` |
| 月/年报表 | 顶栏报表入口 → `ReportViewModel` → `buildReport` → `ReportScreen` |
| 设置/导出 | 设置抽屉 → `SettingsViewModel` + `CsvExporter` |

## 数据与关键约束

- Room v3，5 张表：`entries`、`categories`、`budgets`、`tags`、`entry_tags`；迁移 `1→2→3`，schema 1/2/3 必须保留。
- 金额用 `Long` 存“分”；账目日期存 `LocalDate.toEpochDay()`；分类和标签删除均为归档。
- 标签为全局标签，账目可多选；标签维度报表允许同一账目重复计入多个标签。
- 首页与报表都由 Room Flow 驱动，无手工刷新；报表筛选条件按交集生效，金额条件为严格大于。

## 已知缺口与风险

- v0.2.1 的顶部切月手势、手势开关、超支文案未实现；周预算、规划栏、删除撤销、搜索、多账本也未实现。
- 网页端、后端、AI、登录、云同步、导入、账户/币种/稳定业务 ID/同步版本/tombstone 均未体现。
- `ReportScreen` 与 `HomeScreen` 体量过大；报表 ViewModel 直接依赖 Room 实体，数据层接口仍泄漏持久化类型。
- 新增/修改账目后写标签关联不在同一事务；标签写入失败时可能出现“账目已保存但 UI 报失败”的半成品。
- 当前无 Compose UI 测试；12 个仪器测试集中在 DAO、迁移、Repository、DataStore、CSV 和数据库链路。
- 无用或测试专用路径包括 `EntryRepository.getMonth()`、单条 `delete(entryId)`、`CategoryRepository.observeAll()/categoriesOf()/defaultCategoryOf()`、未归档标签 Flow及多个 `count()`；清理前先确认测试依赖。
- `activity_splash.xml`、`splash_slogan.png` 未被引用；实际仍使用系统启动背景，没有人造延时。

## 面向后续演进的建议顺序

1. 先把 v0.3.1 真机闭环确认并打版本基线，清理文档状态。
2. 定义双端共享的账单/分类/标签/预算契约，补稳定 ID、时间戳、软删除和幂等写入。
3. 安卓收敛为“快速录入 + 本地待同步队列 + 轻量摘要”，复杂筛选、图表与优化分析优先迁往网页。
4. 后端先做同步与查询，再叠加 AI 能力；在没有数据契约前不要直接耦合报表 UI。
5. 为两端补 CI、接口测试、端到端测试和数据库迁移回归。

## 验证命令

```powershell
.\gradlew.bat testDebugUnitTest --console=plain
.\gradlew.bat connectedDebugAndroidTest --console=plain
.\gradlew.bat assembleDebug --console=plain
```

仪器测试需要 `Medium_Phone_API_36.1` 或可用真机；交付仍应先验证模拟器，再交用户真机确认。

## 文档归档

旧版本任务、v0.2.1 未完成诉求和 v0.3.0 PRD 已移入 [`archive/`](archive/)；其内容保留追溯价值，当前施工依据以本文件、基线文档和当前代码为准。
