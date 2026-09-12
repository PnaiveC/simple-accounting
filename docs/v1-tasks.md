# v1 任务拆分

> 配套文档：[`../plan.md`](../plan.md)、[`v1-requirements.md`](v1-requirements.md)
> 状态：T0–T8 已完成并合并提交；T9 已产出 debug APK，待真机使用检验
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
| T3 | 月度账目列表页 | T2 | 列表按日期倒序渲染、空态、当月收入/支出合计；数据来自数据库 | 已提交 |
| T4+T5 | 记一笔 + 编辑/删除（合并交付） | T3 | 金额键盘优先、默认今天、默认「其它」、记住上次分类、≤3 次点击完成；点击列表项可改金额/分类/描述/日期；删除二次确认；保存/编辑/删除后列表与合计同步 | 已完成并提交 |
| T6 | 月份切换 | T4 | 顶部 `2026-09` 选择器；切换后列表与合计联动；历史月份记账的日期归属正确 | 已完成并提交 |
| T7 | 设置与主题 | T1 | 齿轮入口 + 侧边设置面板；深/浅/随系统三态；重启后保持 | 已完成并提交 |
| T8 | CSV 导出 | T5 | 导出文件包含日期、类型、分类、描述、金额；导出后能打开/分享该文件 | 已完成并提交 |
| T9 | 交付验收 | T6, T7, T8 | 模拟器截图/录屏交用户确认；`assembleDebug` 产出 APK 交用户真机安装检验 | APK 已产出，待真机使用反馈 |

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

### T4+T5（2026-09-11，按用户要求合并交付）

- 表单状态：新增 `ui/EntryFormUiState.kt`（`KeypadKey`、`AmountInput` 按键规则、`EntryFormUiState` 校验与 `canSave`）与 `ui/EntryFormViewModel.kt`（新增/编辑共用一套加载、保存、删除逻辑）
- 表单界面：新增 `ui/EntryFormScreen.kt`（`EntryFormScreen` 有状态入口 + `EntryFormContent` 无状态内容）；支出/收入切换、`¥` 大号金额、分类标签、描述、日期（Material3 DatePicker）、编辑态的删除按钮 + 二次确认对话框
- 金额输入：自绘数字键盘固定在表单底部（`1-9 . 0 ⌫`），不依赖系统输入法；整数最多 9 位、小数最多 2 位、不允许前导 0
- 记住上次分类：新增 `data/repository/LastUsedCategoryStore.kt`（DataStore，按收支类型各存一份），保存时写入、下次新建时优先选中；`Money.formatCentsForInput()` 回填时去掉无用尾零，否则编辑已有金额后无法继续按键
- 首页：列表项可点击进入编辑；`HomeScreen` 用 `rememberSaveable` 的 id 区分「关闭 / 新建 / 编辑」三态，编辑态用 `BackHandler` 返回列表
- 底部预留区：`ReservedBottomArea()` 固定 96dp + 虚线占位，右侧让开 FAB，为 v1.1 的预算栏与规划栏占位（plan.md【补充】）
- 字体适配修复（由三档截图暴露）：分类标签由横向滚动改为 `FlowRow` 换行，避免大号字体下「其它」被右边缘裁掉；键盘加分隔线与底色做成停靠面板，字体放大时字段区可滚动且视觉上能看出内容是被面板挡住
- 测试：JVM 单测 40 项通过（新增 `AmountInputTest` 6 项、`EntryFormUiStateTest` 6 项、`MoneyTest` 补 2 项）；模拟器 instrumented 测试 18 项通过（新增 `EntryRepositoryTest` 6 项、`LastUsedCategoryStoreTest` 2 项）
- 界面验证：模拟器真实点击跑通「记一笔 → 保存 → 列表与合计刷新」（支出 140.40 → 152.90）与「点列表项 → 改分类 → 保存 → 列表更新」；删除弹二次确认
- 截图：`build/screenshots/t4-{small,normal,large}-{home,new,edit}.png` 共 9 张，另加 `t4-normal-delete-confirm.png`、`t4-normal-after-save.png`、`t4-normal-after-edit.png`

### T5 交互调整（2026-09-11，按用户反馈）

用户反馈三点，均已实现：

1. **间距随字体缩放**：文字用 sp 会跟着系统字体放大，间距写的是 dp 默认不变，字体一大就拥挤。新增 `ui/theme/Spacing.kt` 的 `spacingScaleForFontScale()` 与 `Dp.scaled()`，首页与表单的间距、控件高度都按同一比例放大（只放大不缩小，封顶 1.35）。
2. **编辑 / 删除移到列表上，不挤在编辑页**：
   - 左滑单元格：行内容左移，右侧露出「编辑」（黄）/「删除」（红）
   - 长按单元格：进入多选态，行右侧出现选择圆圈，底部预留区位置换成「已选 N 项 / 取消 / 删除」操作条，支持批量删除
   - 编辑页去掉删除入口，只负责改金额/分类/描述/日期
   - 二次确认弹窗改成标题「确定删除吗？」、主体居中、「取消」/「删除」分居左右
3. **plan.md 只放功能与样式规划**：把上一轮误写进 plan.md 的开发流程记录（T4+T5 合并、截图字体要求）移出，改记在 docs 里；plan.md 只新增功能与样式相关的【补充】。

附带修复与补充：

- 修复真实 bug：表单 ViewModel 跟着 Activity 存活，保存后再次点「＋」会复用上一次的 `isFinished` 与输入，表单一闪而过。改为 `EntryFormViewModel.open(entryId)` 每次打开重置状态，并加 `EntryFormViewModelTest` 回归用例。
- 左滑偏移量按「按钮总宽」计算，否则只能露出最后一个按钮（截图验证时发现）。
- 批量删除：DAO 增 `deleteByIds`，Repository 增 `delete(List<Long>)`。
- 测试：JVM 单测 45 项、模拟器 instrumented 测试 24 项全部通过。

### T6（2026-09-12）

- **月份选择器**：顶部月份变成可点入口（`2026-09 ▾`），点开弹窗内用「年份左右箭头 + 12 个月网格」选择；当前月份高亮，非当月时底部多一个「回到本月」；不引入日期轮盘组件
- **联动**：切换月份后列表与合计跟着变；切月时先发出「读取中」状态，标题立即变新月，避免标题滞后于数据
- **历史月份记账的日期归属**：`defaultEntryDate(month, today)` 纯函数——看当月用今天，看历史月份用该月同一天（该月没有这一天就退到月末，例如 3/31 看 2 月→2/28，闰年→2/29）；表单里的日期行在日期不是今天时多一个「今天」快捷按钮
- **按用户反馈的两处调整**：左滑不再放「编辑」（点击单元格即可编辑，重复入口），只保留「删除」；删除块从 72dp 收窄到 56dp 并上下留出余地、加圆角，不再是一整块大红
- 文案：空态提示带上月份，如「2026-08 还没有账目」
- 测试：JVM 单测 47 项、模拟器 instrumented 测试 29 项全部通过（新增 `HomeViewModelTest` 3 项覆盖月份切换与跨月不串；`HomeUiStateTest` 补 2 项默认日期规则；`EntryFormViewModelTest` 补 2 项历史月份默认日期与「今天」）
- 界面验证：模拟器真实操作——切到 2026-08 只显示 8 月账目（合计 12.80），在该月记一笔 5.00 后落在 08-12，合计变 17.80

### T7 + T8（2026-09-12，按用户要求合并推进）

- 按用户要求 T7、T8 合并推进，并与 v1 收口改动合并为一次提交（2026-09-12）
- **主题（T7）**：新增 `ThemeMode` 三态与 `resolveDarkTheme()` 纯函数；`DataStoreThemeModeStore` 复用 T4 的偏好文件，`MainActivity` 收集主题流后驱动 `SimpleAccountingTheme`；齿轮打开/关闭左侧设置抽屉
- **设置面板**：`SettingsViewModel` + `ModalNavigationDrawer`；主题提供「随系统 / 浅色 / 深色」，默认随系统；数据区提供「导出 CSV」入口
- **CSV（T8）**：`EntryCsv` 纯函数生成「日期、类型、分类、描述、金额」，金额用 ASCII 正负号，文本字段按 CSV 规则转义；导出全部账目（分类名含已归档分类），写文件时带 UTF-8 BOM
- **打开 / 分享**：`CsvExporter` 写 `cache/exports/simple-accounting-时间戳.csv`，通过 FileProvider + `ACTION_SEND` 打开系统「打开或分享 CSV」面板；Manifest 增加 provider，无需存储权限
- 测试：JVM 单测 54 项、模拟器 instrumented 测试 34 项全部通过（新增 `ThemeModeTest` 3 项、`EntryCsvTest` 4 项、`ThemeModeStoreTest` 2 项、`CsvExporterTest` 2 项、`SettingsViewModelTest` 1 项）
- 界面验证：模拟器真实操作——设置抽屉可开合；选深色后偏好文件写入 `DARK`，force-stop 重启后深色仍选中；用收入 5000.00、支出 12.34 两笔演示数据导出 CSV，文件含 2 行日期/类型/分类/描述/金额

### T9（2026-09-12，v1 收口）

- 用户决定 v1 先到此为止，产出 debug APK 供真机使用几天
- `.\gradlew.bat test assembleDebug` 通过；产物为 `app/build/outputs/apk/debug/app-debug.apk`（`versionName 0.1.0`，debug 签名）
- 便于下载的副本：`app/build/outputs/apk/debug/simple-accounting-v1-0.1.0-debug.apk`
- 真机安装：允许「安装未知来源应用」后直接安装，或执行 `adb install -r <apk 路径>`
- 待用户真机使用反馈后，再决定是否进入 v1.1 或补正式签名

### 测试节奏调整（2026-09-12，用户要求）

- 系统字体三档（小 0.85 / 正常 1.0 / 大 1.3）的界面检查**不再每个任务都跑**，统一放到最终验收（T9）一次做完；日常只跑单元测试 + 模拟器 instrumented 测试，并核对重要界面。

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
