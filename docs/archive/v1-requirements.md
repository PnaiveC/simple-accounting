# v1 需求细化与技术方案（已归档）

> **归档文档（2026-09-18）**：v1 已完成，本文只供查阅历史；当前任务看 [`../v1.1-tasks.md`](../v1.1-tasks.md)，环境与约定看 [`../EXPERIENCE.md`](../EXPERIENCE.md)。
> 配套文档：需求主文档 [`../../plan.md`](../../plan.md)、任务拆分 [`v1-tasks.md`](v1-tasks.md)
> 版本：v1 已完成（T0–T9）
> 本文承载「开发细节」，`plan.md` 只保留需求结论。

## 1. v1 功能范围与验收标准

| 编号 | 功能 | 验收标准 |
| --- | --- | --- |
| F1 | 月度账目列表 | 打开即是当月列表，最新在最上；按「账目日期倒序 + 录入顺序倒序」排列；空态给出引导文案；顶部显示当月收入与支出合计 |
| F2 | 记一笔 | 进入即聚焦金额并弹出数字键盘；日期默认今天；分类默认「其它」，重复记同一分类时记住上次选择；从打开到保存 ≤ 3 次点击；保存后回列表且合计立即更新 |
| F3 | 编辑 / 删除 | 点击列表项进入编辑，可改金额/分类/描述/日期；删除需二次确认；编辑与删除后列表与合计同步更新 |
| F4 | 月份切换 | 顶部显示 `2026-09` 格式；可切换年份与月份；列表、合计随所选月份联动；在历史月份记账时日期默认落在该月同日，并提供「今天」快捷入口 |
| F5 | 主题切换 | 深色 / 浅色 / 随系统，默认随系统；重启应用后保持上次选择 |
| F6 | 本地持久化 + CSV 导出 | 应用重启、进程被杀后账目不丢；可导出为 CSV 文件（含日期、类型、分类、描述、金额）供备份 |

不在 v1：预算栏、规划栏、周预算分配、觉察式对比、搜索、多账本、图表。

## 2. 技术栈

| 项 | 选型 | 说明 |
| --- | --- | --- |
| 应用名 | 节流记账 | 用户指定（`app_name`）；桌面上显示的名称 |
| 语言 | Kotlin | Android 官方首选语言 |
| UI | Jetpack Compose + Material 3 | 声明式 UI，主题与深色模式支持好 |
| 导航 | Compose Navigation（单 Activity） | 页面少，避免多 Activity 复杂度 |
| 状态管理 | ViewModel + StateFlow，单向数据流 | UI 只消费状态、只发事件，便于测试 |
| 数据库 | Room（SQLite） | 编译期校验 SQL，自带 Flow 查询与迁移能力 |
| 偏好设置 | DataStore（Preferences） | 存主题选择等键值配置 |
| 时间 | `java.time`（`LocalDate` / `YearMonth`） | minSdk 26 起原生可用，无需 desugaring |
| 构建 | Gradle（Kotlin DSL）+ AGP | 版本以首次构建验证为准 |
| minSdk | 26（Android 8.0） | 原生支持 `java.time`；覆盖率足够 |
| compileSdk / targetSdk | 36 | 本机已安装 `android-36` 平台 |
| JDK | 21（Zulu，本机已装） | 与 AGP 兼容 |
| 依赖镜像 | 阿里云 Maven 镜像 | 国内网络，参考 `novel-reading` 的镜像经验 |

依赖注入：v1 用手工装配（`AppContainer`），不引入 Hilt；规模变大后再评估。

## 3. 工程结构（规划）

```
simple-accounting/
├─ plan.md                     需求主文档
├─ README.md
├─ docs/
│  ├─ v1-requirements.md       本文件
│  └─ v1-tasks.md              任务拆分
├─ .gitignore
├─ settings.gradle.kts
├─ build.gradle.kts
├─ gradle/libs.versions.toml   依赖版本集中管理
└─ app/
   ├─ build.gradle.kts
   └─ src/
      ├─ main/java/<包名>/
      │  ├─ MainActivity.kt
      │  ├─ SimpleAccountingApp.kt  Application，持有 AppContainer
      │  ├─ di/                手工依赖装配（AppContainer）
      │  ├─ ui/                Compose 界面 + 每屏的 ViewModel / UiState
      │  ├─ ui/theme/          颜色与主题 token
      │  ├─ data/              Room 实体、DAO、数据库、Repository、映射
      │  └─ domain/            纯逻辑：金额解析/格式化、月合计、月份区间
      ├─ test/                 JVM 单元测试（核心逻辑）
      └─ androidTest/          模拟器上的 DAO 与 UI 测试
```

包名：`cn.prologuez.simpleaccounting`（已确认）。

核心逻辑（金额、合计、月份归属、阈值判定）必须放在 `domain/`，不依赖 Android API，这样才能用最快的 JVM 单测覆盖。

### 首页数据流（T3 已落地）

```
Room EntryDao(Flow) ─┐
                     ├─> HomeViewModel.uiState ──> HomeScreen ──> HomeContent（无状态）
CategoryDao(Flow) ───┘        (StateFlow)          (取依赖)        (只吃 HomeUiState)
```

- 取数：`EntryRepository.observeMonth(月)` 与 `CategoryRepository.observeAll()` 用 `combine` 合成，任一侧变化都会自动重算，界面不做手动刷新。
- 映射：`EntryEntity.toRecord()` 把存储细节（epochDay、类型编码）还原成 `domain/EntryRecord`；`buildHomeUiState()` 再算出列表行与月度合计。两者都是纯函数，用 JVM 单测覆盖。
- 状态：`HomeUiState` 含 `month / totals / rows / isLoading`；`isLoading` 只在首次读取时为真，避免先闪一下「本月还没有账目」。
- 界面：`HomeScreen` 负责取 `AppContainer` 并订阅状态，`HomeContent` 是无状态纯渲染函数，`@Preview` 与以后的截图测试直接喂 `HomeUiState` 即可。
- 排序在 SQL 与纯函数里各写一次（`occurredOn DESC, createdAt DESC, id DESC`），避免界面顺序依赖 SQL 之外的隐含约定。

## 4. 数据模型

### entries（账目）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | Long，主键自增 | |
| amountCents | Long | 金额，恒为正数，单位见第 5 节；符号由 type 决定 |
| type | Int（0=支出，1=收入） | |
| categoryId | Long，外键 → categories.id | 不允许为空，默认「其它」 |
| note | String | 描述，可为空 |
| occurredOn | Long | 账目日期，存 `LocalDate.toEpochDay()` |
| createdAt | Long | 录入时间（epoch millis） |
| updatedAt | Long | 最后修改时间 |

索引：`occurredOn`（按月查询用）。

按月查询：`WHERE occurredOn BETWEEN :monthStart AND :monthEnd`，由 `YearMonth.atDay(1)` / `atEndOfMonth()` 换算。

**日期不用时间戳而用 epochDay 的原因**：时间戳带时区，深夜或跨时区时会把记录算到前一天、进而算错月份；epochDay 是纯本地日期，语义明确。

### categories（分类）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | Long，主键自增 | |
| name | String | 吃饭 / 娱乐 / 交通 / 生活 / 其它 |
| type | Int | 0=支出，1=收入 |
| sortOrder | Int | 展示顺序 |
| isArchived | Boolean | 用户删除分类时归档而非物理删除，历史账目仍保留原分类名 |

初始化种子数据：吃饭、娱乐、交通、生活、其它（支出）；收入分类 v1 先用「其它」，待用户后续补充。

分类支持用户自行添加与删除。新增时按当前收支类型追加到列表末尾；删除时采用归档，已归档分类不再出现在新账目的选择列表里，但历史列表、编辑页与 CSV 导出仍能显示原名称。每种收支类型至少保留一个分类。

### budgets（v1.1 才启用）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| yearMonth | String，主键 | `2026-09` |
| amountCents | Long | 当月总预算 |

### DataStore 键

| 键 | 说明 |
| --- | --- |
| themeMode | `SYSTEM`（默认）/ `LIGHT` / `DARK`，T7 使用 |
| lastUsedCategoryId.0 / lastUsedCategoryId.1 | `Long`，用于「记住上次分类」，按收支类型各存一份（0=支出，1=收入）；T4 已实现，落在 DataStore `simple-accounting-preferences` |

## 5. 金额表示（**已确认：方案 A**）

用户诉求：金额精确到分，即小数点后两位。**最终确定采用方案 A：`Long`，单位「分」。**

需要先澄清一点：**「以分为单位的整数存储」与「精确到两位小数」并不冲突**。存储层放 `12345`，显示层永远渲染为 `123.45`；整数分恰恰是「精确到分」的最直接表示，它不是「只能记到元」。

为什么不用 `Float` / `Double`（Kotlin 与 JS 同为 IEEE 754 浮点，实测结果）：

```
0.1 + 0.2        = 0.30000000000000004
累加 10 次 0.1    = 0.9999999999999999
累加 100 笔 8.7   = 870.0000000000015   （应为 870）
0.1 + 0.2 == 0.3 → false
```

记账应用要反复做累加、比较、按比例计算，浮点误差会直接表现为「合计对不上、差一分钱」这类最难排查的问题。金额字段的选型必须在写第一行代码前定下来。

| 方案 | 做法 | 优点 | 代价 | 结论 |
| --- | --- | --- | --- | --- |
| A | `Long`，单位「分」 | 完全精确；整数比较与求和；数据库原生类型，无转换损耗 | 输入需解析、显示需除以 100（一个格式化函数即可覆盖） | **采用** |
| B | `BigDecimal(scale = 2)` | 语义直观，天然表达小数与舍入策略 | Room 需自定义 TypeConverter（或以 TEXT 存储）；比较与索引需保证 scale 一致；代码量与运行开销略高 | 不采用 |

两方案都能满足「精确到分」。**禁止**用 `Float` / `Double` 存金额。

实现约定（方案 A）：

- 数据库与领域层：`Long`，单位「分」，恒为非负；收支方向由 `type` 决定
- 输入解析：字符串 → 分（如 `"12.3"` → `1230`），拒绝多于两位小数、非数字、负数、0
- 显示格式化：分 → 字符串，固定两位小数（`12345` → `"123.45"`），千分位可选
- 上述解析与格式化放在 `domain/` 中作为纯函数，用 JVM 单测覆盖边界

## 6. 交互细节

- **记一笔的输入顺序**：金额 → 分类 → （可选）描述/日期。金额输入即校验（非数字、负数、超过两位小数、金额为 0 的处理规则需明确）。
- **自绘数字键盘**（T4 落地）：键盘固定在表单底部，不弹系统输入法。理由是系统输入法的高度、弹收时机在不同机型/输入法上都不一样，记账是高频动作，金额输入必须随时可用。规则：整数最多 9 位、小数最多 2 位、不允许前导 0、金额为 0 不能保存。
- **编辑时回填金额要去掉尾零**：`1250` 分回填成 `"12.5"` 而不是 `"12.50"`，否则用户想改金额时会先被「已满两位小数」挡住。见 `Money.formatCentsForInput()`。
- **编辑页显示时间**：编辑已有账目时展示「添加时间」与「最后更新」，格式为 `yyyy-MM-dd HH:mm`，便于复盘与确认改动。
- **描述输入**：记一笔 / 编辑时描述框初始两行，输入超过一行后自动增高并换行，完整显示输入内容；首页列表最多显示两行，超出部分用省略号。
- **分类管理**：表单的分类区提供「管理」入口，可按当前收支类型新增或删除分类；删除前二次确认。
- **列表排序**：`occurredOn DESC, createdAt DESC`，同一天内后录入的排在上面。
- **编辑入口（按用户反馈调整）**：
  - 左滑单元格：行内容左移，右侧露出「编辑」（黄 `editAction`）/「删除」（红 `deleteAction`）
    （2026-09-12 调整：编辑不再单独放入口——点单元格本身就是编辑，左滑只保留「删除」，删除块收窄到 56dp 并加圆角、上下留白）
  - 长按单元格：进入多选态，行右侧出现选择圆圈（内容向左让位），底部预留区临时换成「已选 N 项 / 取消 / 删除」操作条，可多选后批量删除
  - 编辑页只负责改金额/分类/描述/日期，不放删除入口
- **删除**：左滑的「删除」或底部操作条的「删除」都先弹二次确认；弹窗标题「确定删除吗？」，主体内容居中，「取消」与「删除」分居左右两侧。撤销提示（Snackbar）作为 v1.1 优化。
- **手势**：多选态下不再响应左滑，避免两种手势互相干扰；左滑展开后点行内其它位置先收回，再点才进入编辑。
- **右滑打开设置**：在首页记录区域右滑可打开左侧设置抽屉；记录行自身的左滑删除不受影响。
- **加载态**：Android 12+ 的系统启动页用「勤开源，俭节流 / Increase income,decrease expenses.」静态品牌图替代默认应用图标；首帧后进入原生 XML 启动页并保持至少 1.4 秒错位浮动动画，再交给 Compose 首页。首页切月读取时复用同一文字动画。
- **月份选择器（T6 落地）**：顶部月份同时是入口（显示为 `2026-09 ▾`）；弹窗里年份用左右箭头切换、月份用 12 格网格选择，当前月份高亮，非当月时底部多一个「回到本月」；不引入日期轮盘组件。切月时先发「读取中」状态，标题立即变新月，避免标题滞后。
- **历史月份记账的日期归属（T6 落地）**：`defaultEntryDate(month, today)` 纯函数——看当月用今天，看历史月份用该月同一天，该月没有这一天就退到月末（3/31 看 2 月 → 2/28，闰年 → 2/29）。表单的日期行在日期不是今天时多一个「今天」快捷按钮。
- **设置与主题（T7 落地）**：左上角齿轮打开/关闭左侧设置抽屉；主题提供「随系统 / 浅色 / 深色」三态，默认随系统，选择写入 DataStore 的 `themeMode`，重启后仍生效。
- **CSV 导出（T8 落地）**：设置抽屉的「导出 CSV」导出**全部账目**，字段为日期、类型、分类、描述、金额；支出金额用 ASCII 负号，文本字段按 CSV 规则转义，文件带 UTF-8 BOM。导出到应用 cache 后通过 FileProvider + `ACTION_SEND` 打开系统分享面板，可直接打开、另存或分享；不申请存储权限。
- **配色**：收入红、支出绿（保留用户偏好），但每条记录必须同时带 `+` / `−` 前缀或图标；预算阈值必须同时带进度条或百分比文字。
- **顶部避让**：顶部栏必须用 `statusBarsPadding()` 避让系统状态栏，标题栏不得与状态栏重叠（T2 已修复）。
- **底部预留区**（T4 落地）：首页底部固定预留 96dp，用虚线框占位显示「预算栏 · 规划栏（v1.1）」，右侧让开 FAB 的位置。目的是 v1.1 加预算栏时不必重排整页。
- **字体放大不能坏布局**（T4 落地）：系统字体放大到 1.3 时，分类标签用 `FlowRow` 换行而不是被裁掉；表单字段区可滚动，键盘做成停靠面板。交付截图必须覆盖小（0.85）/ 正常（1.0）/ 大（1.3）三档。

## 7. 主题与设计 token

- Material 3，深色/浅色两套 `ColorScheme`，随系统开关由系统 `isSystemInDarkTheme()` 驱动。
- 颜色、间距、圆角、字号全部定义在 `ui/theme/` 中，界面里**不硬编码颜色值**。这一步必须在第一个界面写出来时就落地，否则后面加深色主题等于返工一遍 UI。
- **间距要随系统字体缩放**：文字用 sp 会跟着 `fontScale` 放大，而间距、控件高度写的是 dp、默认不变，结果字体一大就拥挤。`ui/theme/Spacing.kt` 用 `spacingScaleForFontScale()` 把比例放进 `LocalAppSpacing`，各处用 `Dp.scaled()` 取间距；只放大不缩小、封顶 1.35。语义色补了 `deleteAction`（红）。
- 后续若支持动态取色（Android 12+）不会与现有结构冲突。

## 8. 无障碍与可用性

- 颜色不得作为唯一信息载体（收支区分、预算阈值均需冗余编码）。
- 文本与背景对比度 ≥ 4.5:1，深色与浅色主题都要验证。
- 可点击控件触控区域 ≥ 48dp。
- 金额、分类、按钮补充 `contentDescription`。

## 9. 测试策略

| 层次 | 工具 | 覆盖内容 |
| --- | --- | --- |
| JVM 单元测试 | JUnit | 金额解析与格式化（`12.3` → `1230`、超过两位小数的处理、非法输入）、月合计、预算阈值边界（30%、10%）、月份归属规则、分类默认值 |
| 数据层测试 | Room in-memory + Robolectric（必要时跑模拟器 instrumented） | 增删改查、按月查询、排序、分类外键与归档 |
| UI 冒烟测试 | Compose UI Test（模拟器） | 记一笔 → 列表出现 → 合计更新 → 编辑 → 删除 |
| 人工验收 | 模拟器 + 真机 APK | 由用户在模拟器截图/录屏上初步确认，再用 APK 在真机确认 |

每次改动至少跑 `./gradlew test`；涉及数据库或界面时加跑 `./gradlew connectedDebugAndroidTest`（需要模拟器在运行）。

实测结论：

- T2 的 DAO/仓库测试直接用 `Room.inMemoryDatabaseBuilder` 跑在模拟器上（`connectedDebugAndroidTest`），不依赖 Robolectric，无需额外下载。
- 依赖版本（本机实测可解析）：AGP 8.13.2、Kotlin 2.3.10、KSP 2.3.10（与 Kotlin 版本对齐）、Room 2.8.5、Compose BOM 2026.03.00。
- 镜像注意：`androidx.room:room-testing:2.8.5` 在阿里云 Google 镜像上缺失，当前测试不需要它，故未引入；将来写数据库迁移测试时需要补上（必要时把 `google()` 仓库排到镜像前面临时解决）。
- T4 的 `androidx.datastore:datastore-preferences:1.1.1` 在阿里云镜像上可以解析，无需换源。
- **instrumented 测试的方法名不能带空格**：D8 在 DEX < 040 下拒绝 SimpleName 含空格（`金额必须大于 0` 会让 `dexBuilderDebugAndroidTest` 直接失败）。JVM 单测无此限制。androidTest 里一律用无空格的中文反引号命名。
- T7/T8 新增覆盖：`ThemeModeTest`（三态解析）、`EntryCsvTest`（表头、排序、金额符号、转义、缺分类兜底）、`ThemeModeStoreTest`（DataStore 写入与重启读取）、`CsvExporterTest`（BOM、文件名、FileProvider URI 与分享 Intent）、`SettingsViewModelTest`（真实 Room 数据生成 CSV）。

## 10. 构建、签名与交付

- 开发构建：`./gradlew assembleDebug`，产物 `app/build/outputs/apk/debug/app-debug.apk`。
- v1 交付副本：`app/build/outputs/apk/debug/simple-accounting-v1-0.1.0-debug.apk`（`versionName 0.1.0`，debug 签名）。
- 真机交付：debug 签名 APK 可直接安装（手机需允许「安装未知来源应用」），交付方式二选一——`adb install -r app-debug.apk`，或把 APK 文件传给用户手动安装。
- 正式签名：后续需要时使用本地自签名 keystore，密钥文件不入库（`.gitignore` 已排除 `*.jks` / `*.keystore`）。
- 首次构建需要联网下载 Gradle 与 AGP 依赖，建议先配好国内 Maven 镜像；网络访问需要用户确认（参考 `novel-reading` 踩过的下载失败坑）。

## 11. 风险与待定项

| 项目 | 说明 | 处理方式 |
| --- | --- | --- |
| 模拟器可用性 | 本机已有 AVD `Medium_Phone_API_36.1`，但尚未验证硬件加速是否可用 | 任务 T0 先验证，跑不起来则改用真机调试 |
| 首次依赖下载 | 需要联网拉取 Gradle/AGP/Compose 依赖 | 配置国内镜像；下载失败时向用户申请网络访问 |
| 金额方案 A/B | 影响数据层与全部金额代码 | **已确认方案 A（`Long` 存分）** |
| 包名 | `cn.prologuez.simpleaccounting` | 已确认 |
| 独立仓库拆分 | `ai-power` 根仓库曾同时跟踪 `novel-reading` 与根目录文档 | 已按方案二执行，见 `v1-tasks.md` 的 G1 |
| 无 CI | 目前只在本地跑测试 | 后续可考虑接入 GitHub Actions |
