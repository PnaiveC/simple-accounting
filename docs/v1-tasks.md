# v1 任务拆分

> 配套文档：[`../plan.md`](../plan.md)、[`v1-requirements.md`](v1-requirements.md)
> 状态：T0–T2 已提交；T3 已完成待验收；T4 起未开工
> 纪律：一次只做一个任务；每个任务完成→自测通过→用户验收→提交 git（一次提交只做一件事）

## 里程碑

| 里程碑 | 内容 | 包含任务 |
| --- | --- | --- |
| M1 | 工程骨架能在模拟器上跑起来 | T0 – T2 |
| M2 | 记账主闭环可手动验证（能记、能看、能改） | T3 – T7 |
| M3 | 通过用户真机验收并产出交付 APK | T8 – T9 |

## 任务表

| 编号 | 任务 | 依赖 | 完成标准 | 状态 |
| --- | --- | --- | --- | --- |
| T0 | 环境验证 | — | 启动 AVD `Medium_Phone_API_36.1`，`adb devices` 能看到设备；确认 Gradle 首次构建可下载依赖（镜像已配） | 已完成 |
| T1 | 工程脚手架 | T0 | Gradle（Kotlin DSL）+ Compose + Material 3 骨架；包名确定；主题 token 文件就位；模拟器上能显示占位首页 | 已完成并提交 |
| T2 | 数据层 | T1 | Room 实体/DAO/数据库 + 分类种子数据 + Repository；JVM 与 DAO 测试通过 | 已提交 |
| T3 | 月度账目列表页 | T2 | 列表按日期倒序渲染、空态、当月收入/支出合计；数据来自数据库 | 已完成，待用户验收 |
| T4 | 记一笔 | T3 | 金额键盘优先、默认今天、默认「其它」、记住上次分类、≤3 次点击完成；保存后列表与合计刷新 | 未开始 |
| T5 | 编辑与删除 | T4 | 点击列表项可改金额/分类/描述/日期；删除二次确认；改完列表与合计同步 | 未开始 |
| T6 | 月份切换 | T4 | 顶部 `2026-09` 选择器；切换后列表与合计联动；历史月份记账的日期归属正确 | 未开始 |
| T7 | 设置与主题 | T1 | 齿轮入口 + 侧边设置面板；深/浅/随系统三态；重启后保持 | 未开始 |
| T8 | CSV 导出 | T5 | 导出文件包含日期、类型、分类、描述、金额；导出后能打开/分享该文件 | 未开始 |
| T9 | 交付验收 | T6, T7, T8 | 模拟器截图/录屏交用户确认；`assembleDebug` 产出 APK 交用户真机安装检验 | 未开始 |

## 实施记录

### T0（2026-09-11）

- 模拟器 `Medium_Phone_API_36.1` 启动成功，`adb devices` 可见 `emulator-5554`，`sys.boot_completed=1`，WHPX 硬件加速可用
- 首次构建：缓存缺失的 6 个传递依赖 AAR 由阿里云镜像下载成功，`assembleDebug` 通过
- 复用本机已缓存版本：AGP 8.13.2、Kotlin 2.3.10、Compose BOM 2026.03.00、aapt2 8.13.2

### T1（2026-09-11）

- 骨架：`settings.gradle.kts`、版本目录、Compose + Material 3、主题 token（语义色不硬编码）、占位首页、`domain/Money`
- 用户反馈并已修正：月份居中、收支分两行、顶部加分隔线、新增「状态栏避让」要求
- 应用名确定为「节流记账」；两个入口暂时只有「开发中」提示（正式功能在 T4 / T7）
- 测试：`MoneyTest` 10 项通过；模拟器截图验证

### T2（2026-09-11）

- 数据层：`EntryEntity` / `CategoryEntity`、`EntryDao` / `CategoryDao`、`SimpleAccountingDatabase`（v1，导出 schema）、默认分类种子、`EntryRepository` / `CategoryRepository`、`AppContainer` 手工装配
- 领域层：`EntryType`、`MonthTotals`（月合计）、`YearMonthRange`（按月查询区间，用 epochDay 规避时区问题）
- 修复：顶栏用 `statusBarsPadding()` 避让系统状态栏，不再与状态栏重叠
- 测试：JVM 单测 19 项通过；模拟器 instrumented 测试 7 项通过（DAO 增删改查/按月查询/排序/Flow 推送、分类种子与默认分类）
- 提交：`2dfdab9`（数据层）、`3f575db`（顶栏避让）

### T3（2026-09-11）

- 领域层：新增 `EntryRecord`（仓库与界面之间的账目模型）；`Mappers` 增加 `EntryEntity.toRecord()` / `List.toRecords()`
- 状态层：新增 `ui/HomeUiState.kt`（`EntryRow`、`HomeUiState`、`buildHomeUiState()` 与金额/日期格式化）与 `ui/HomeViewModel.kt`（Room Flow + 分类 Flow 合成 StateFlow，首次读取时写入默认分类）
- 界面：`HomeScreen` 拆成「有状态入口 + 无状态 `HomeContent`」；列表按日期倒序渲染真实数据，空态文案随数据切换，顶部合计来自数据库；合计与列表之间加分隔线
- 测试：JVM 单测 26 项通过（新增 `HomeUiStateTest` 6 项、`MappersTest` 补 1 项）；模拟器 instrumented 测试 10 项通过（新增 `HomeMonthDataTest` 3 项：空库空态、新增后列表与合计刷新、跨月不串数据）
- 过程中发现：写集成用例时把「默认分类」误当成「吃饭」，实际默认是「其它」，被 instrumented 测试当场抓出并修正
- 模拟器截图：`build/screenshots/t3-list.png`（有数据）、`build/screenshots/t3-empty.png`（空态）

后续版本（不在 v1）：预算栏（v1.1）、觉察式对比（v1.1）、周预算分配（V2）、规划栏（V2）、收支总览图表（V2）。

## 提交策略

- 每个任务一次提交，提交信息说明「改了什么 + 为什么」。
- 提交前跑 `./gradlew test`（涉及数据库/UI 时加跑模拟器测试），确认全绿。
- 工作区中属于用户的未提交改动不得混入提交。
- 涉及 git 写操作时需要沙箱外权限（参考 `novel-reading` 经验）。

## 开工前需确认事项（已全部确认）

| 事项 | 结论 |
| --- | --- |
| 金额表示 | 方案 A：`Long` 存分（见 `v1-requirements.md` 第 5 节） |
| 应用包名 | `cn.prologuez.simpleaccounting` |
| v1 范围 | 包含 T5（编辑/删除）与 T8（CSV 导出），即六项功能 |
| 仓库独立方式 | 方案二：`git subtree split` 拆出历史 |

## G1：独立仓库拆分（已按方案二执行）

原状：`ai-power` 根目录本身是一个 git 仓库，同时跟踪 `novel-reading/`、`AGENTS.md`、`EXPERIENCE.md`；新建的 `simple-accounting/` 也在这个仓库的工作区内。

候选方案：

| 方案 | 做法 | 结果 |
| --- | --- | --- |
| 方案一 | 各子项目单独 `git init`，根仓库用 `.gitignore` 忽略子项目 | 未采用：`novel-reading` 的历史会留在根仓库 |
| 方案二 | `git subtree split -P novel-reading` 拆出历史，各子项目独立建仓；根仓库只保留容器级文档 | **已采用** |
| 方案三 | 维持单一仓库 | 未采用：与「各项目独立仓库」的目标不符 |

执行结果（2026-09-11）：

- `novel-reading/` 成为独立仓库，历史由 `git subtree split` 保留（项目内的提交历史完整）
- `simple-accounting/` 成为独立仓库，以本目录内容作为初始提交
- `ai-power/` 根仓库不再跟踪任何子项目，只保留容器级文档（`AGENTS.md`、`README.md`、`.gitignore`）
- 根目录的 `EXPERIENCE.md` 移入 `novel-reading/docs/EXPERIENCE.md`
