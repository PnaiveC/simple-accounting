# EXPERIENCE.md（simple-accounting）

> 本文档供后续参与 **simple-accounting** 项目的 agent 参考，沉淀规划阶段的决策、踩过的坑与交接要点。
> 最近更新：2026-09-12（T0–T8 已完成并合并提交，T9 debug APK 已产出待真机检验）

## 1. 项目现状速览

- 项目目录：`simple-accounting`（**独立 git 仓库**，放在容器目录 `ai-power` 下）
- 状态：v1 开发完成并合并提交；T9 已产出 debug APK（0.1.0），等待真机使用反馈
- 目标：安卓手机记账工具，记录日常收支并帮助用户警惕财富的不知不觉流失
- 技术栈：Kotlin + Jetpack Compose + Room + DataStore，Material 3
- 构建参数：minSdk 26、compileSdk / targetSdk 36、JDK 21（Zulu）
- 包名：`cn.prologuez.simpleaccounting`
- 金额方案：方案 A —— `Long`，单位「分」
- 文档：
  - [`../plan.md`](../plan.md) 需求主文档（**未经用户同意不得修改**）
  - [`v1-requirements.md`](v1-requirements.md) 需求细化与技术方案
  - [`v1-tasks.md`](v1-tasks.md) 任务拆分与里程碑

接手前请按 `plan.md` → `v1-requirements.md` → `v1-tasks.md` 的顺序阅读。

## 2. 已确认的关键决策

| 决策 | 结论 | 说明 |
| --- | --- | --- |
| 平台 | 原生 Android | 用户明确选择方案二（Kotlin + Jetpack Compose），在 Vue/Capacitor 与 .NET MAUI 之间选定 |
| 金额存储 | `Long` 存分 | 精确到分（两位小数）与整数分不冲突；禁用 `Float` / `Double` |
| 包名 | `cn.prologuez.simpleaccounting` | 用户指定 |
| v1 范围 | 六项 | 月度列表+收支合计、记一笔、编辑/删除、月份切换、主题三态、本地持久化+CSV 导出 |
| 验收流程 | 模拟器 → APK → 真机 | 先在本机 AVD 验证，再导出 APK 交用户真机检验，通过后才提交 |
| 仓库布局 | 容器目录 + 各项目独立仓库 | 方案二（`git subtree split`），2026-09-11 执行 |

不在 v1：预算栏（v1.1）、觉察式对比（v1.1）、周预算分配（V2）、规划栏（V2）、收支总览图表（V2）。

## 3. 规划阶段复盘

1. **先探测工具链，再定技术方案。** 本次先做了只读探测（Android SDK / AVD / JDK / 有无 Flutter 与 MAUI 工作负载），确认本机具备原生 Android 开发条件后才确定方案。`novel-reading` 当初"没有 Rust 只能改用 C# 壳"的教训在这里被提前规避。
2. **概念分歧要用证据澄清，不要照字面执行。** 用户最初认为"整数分存储"不妥、应"保留两位小数"，实际是概念误解：整数分正是"精确到分"的表示。通过实测浮点误差（`0.1+0.2=0.30000000000000004`、累加 10 次 0.1 得 `0.9999999999999999`）说明问题后再给方案选项，用户随即确认方案 A。处理同类分歧时：先给可复现证据，再给选项，最后请用户拍板。
3. **"容器目录被当成单一仓库"是本次要修的结构问题。** 根目录既放跨项目文档又放项目代码，导致新项目继承旧项目的历史与平台约定。已按方案二拆分：容器仓库只跟踪 `AGENTS.md` / `README.md` / `.gitignore`，两个子项目各自独立。**新增探索项目时，第一天就建立"容器目录 / 项目独立仓库"的边界。**
4. **文档分层是本次最有效的纪律。** 需求主文档 `plan.md` 只保留需求结论，技术细节全部下沉到 `docs/`。好处：需求文档不被技术细节淹没；agent 有明确的"哪些内容写到哪里"的规则；用户文档的修改权限边界清晰（`plan.md` 未经同意不得改）。
5. **范围裁剪以"最小可用"为准，而不是"最少功能"。** 编辑/删除与 CSV 导出被判定为"基础可用性"而非增强功能：前者对应"记错一定要能改"，后者对应"卸载/换机不能丢账"。判断标准是"缺了它工具还能用吗"，而不是"实现起来麻烦吗"。

## 4. 环境与工具链注意事项（本机实测）

| 项目 | 现状 | 注意 |
| --- | --- | --- |
| JDK | Zulu 21（`JAVA_HOME` 已设置） | 与 AGP 兼容 |
| Android SDK | `%LOCALAPPDATA%\Android\Sdk`，含 `platforms/android-36`、`build-tools/36.1.0`、`platform-tools`、`emulator`、`system-images/android-36.1/google_apis_playstore/x86_64` | 未设置 `ANDROID_HOME` / `ANDROID_SDK_ROOT`，首次构建可能需要 `local.properties` 指定 `sdk.dir` |
| adb | 在 SDK 目录内，**不在 PATH** | 用绝对路径 `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe` |
| AVD | `Medium_Phone_API_36.1` | 硬件加速尚未验证，T0 第一件事就是启动它 |
| Gradle | 用户目录 `.gradle` 已存在 | 首次构建仍需联网拉依赖，建议配置阿里云 Maven 镜像 |
| 其它工具链 | 无 Flutter；.NET 10 已装但**无 MAUI 工作负载** | 若将来考虑 MAUI 需额外下载数 GB |

沙箱与权限注意：

- `.git` 目录只读：**git 写操作需在沙箱外（escalated）执行**。
- `git subtree` 是 shell 脚本，在沙箱内会因 `sh.exe` 无法创建管道而失败，同样需要沙箱外执行。
- 首次构建需要网络访问，按约定先向用户说明并获得确认。

## 5. 交接时的开局清单

1. `cd simple-accounting`，执行 `git log --oneline -10` 了解当前进度
2. 依次阅读 `plan.md`、`docs/v1-requirements.md`、`docs/v1-tasks.md`
3. 进度以 `docs/v1-tasks.md` 的「实施记录」为准：已完成的任务那里有提交号，下一个未完成任务从任务表里找；不要跳过模拟器验证直接写界面
4. 遵守纪律：一次只做一个任务、每步带测试、经用户验收后再提交、`plan.md` 未经同意不得修改
5. 每次交付都要给出可观察证据（模拟器截图/录屏、测试输出），不要只说"已完成"

## 6. 开发阶段记录

| 阶段 | 内容 | 验证方式 |
| --- | --- | --- |
| T0 环境验证 | 模拟器启动（WHPX 可用）、首次构建经阿里云镜像拉依赖 | `adb devices`、`assembleDebug` 成功 |
| T1 工程骨架 | Compose + Material 3 骨架、主题 token、占位首页、`domain/Money` | `MoneyTest` 10 项 + 模拟器截图 |
| T2 数据层 | Room 实体/DAO/数据库/schema、分类种子、两个 Repository、`AppContainer`、状态栏避让修复 | JVM 单测 19 项 + 模拟器 instrumented 测试 7 项 |
| T3 月度列表 | 首页接真实数据：`EntryRecord`、`buildHomeUiState()` 纯函数、`HomeViewModel`（Room + 分类 Flow 合成）、有状态/无状态界面拆分 | JVM 单测 26 项 + 模拟器 instrumented 测试 10 项 + 有数据/空态两张截图 |
| T4+T5 记一笔/编辑删除 | 表单状态与按键规则（`AmountInput`）、`EntryFormViewModel`、`EntryFormScreen`（自绘键盘 + DatePicker + 删除二次确认）、DataStore 记住上次分类、首页底部预留区 | JVM 单测 40 项 + 模拟器 instrumented 测试 18 项 + 真实点击跑通新增/编辑 + 三档字体共 9 张截图 |
| T5 交互调整 | 间距随字体缩放、编辑/删除改为列表左滑与长按多选、删除确认弹窗改版、修表单复用 bug | JVM 单测 45 项 + 模拟器 instrumented 测试 24 项 + 左滑/多选/弹窗截图 + 三档字体首页截图 |
| T6 月份切换 | 月份选择器（年份箭头 + 12 月网格）、切月联动、历史月份记账的默认日期与「今天」快捷、左滑只保留删除 | JVM 单测 47 项 + 模拟器 instrumented 测试 29 项 + 切月/历史月记账截图 |
| T7+T8 设置主题与 CSV 导出 | 齿轮侧边设置面板、主题三态持久化、导出全部账目 CSV 并可打开/分享 | JVM 单测 54 项 + 模拟器 instrumented 测试 34 项 + 模拟器 ADB 验证抽屉/重启持久化/导出内容 |
| T9 v1 交付 | debug APK（0.1.0）产出与真机安装说明 | `assembleDebug` 成功 + `app/build/outputs/apk/debug/simple-accounting-v1-0.1.0-debug.apk` |

### 新踩到的坑（T2）

| 问题 | 现象 | 处理 |
| --- | --- | --- |
| 镜像缺包 | `androidx.room:room-testing:2.8.5` 在阿里云 Google 镜像上取不到 AAR，Gradle 不会自动回退到 `google()` | 当前测试用不上它，直接移除；将来做迁移测试再补，必要时把 `google()` 排到镜像前 |
| KSP 版本必须与 Kotlin 对齐 | KSP 有新旧两套版本号（`2.2.21-2.0.5` 与 `2.3.10`） | 本机 Kotlin 为 2.3.10，选 KSP 2.3.10 |
| 顶栏与状态栏重叠 | 自绘顶栏不会自动处理系统栏 inset，齿轮/月份被状态栏压住 | 顶栏容器加 `Modifier.statusBarsPadding()` |
| 自绘顶栏标题不居中 | Material 3 `TopAppBar` 的标题只在剩余空间内居中，会被左侧图标挤偏 | 改为自绘 `Box`：标题 `align(Center)`、齿轮 `align(CenterStart)` |

### 新踩到的坑（T3）

| 问题 | 现象 | 处理 |
| --- | --- | --- |
| 想当然的默认分类 | 集成用例里按「支出默认分类是第一个（吃饭）」来断言，实际默认是兜底名「其它」 | instrumented 测试当场失败并暴露假设错误；用例改为显式按名字查分类。**凡是「默认值」都别靠记忆，直接查种子数据或默认值常量。** |
| 纯函数与 SQL 各排一次序 | DAO 已按 `occurredOn DESC, createdAt DESC` 排序，但界面状态若依赖它，换查询或加缓存就会错序 | `buildHomeUiState()` 自己再排一次（日期倒序 + id 倒序），顺序成为纯函数的不变式，可单测 |
| 首次读取会闪空态 | StateFlow 初值没有数据，直接按「空列表」渲染会先闪一下「还没有账目」 | `HomeUiState.isLoading` 区分「还没读到」与「确实为空」，前者留白 |
| 模拟器没有 sqlite3 | 想用 `adb shell sqlite3` 直接塞演示数据，镜像里没有该二进制（`run-as` 也没有） | 临时写一个 instrumented 测试走真实 Repository 写库，跑完即删；截图证据见 `build/screenshots/` |

### 新踩到的坑（T4+T5）

| 问题 | 现象 | 处理 |
| --- | --- | --- |
| androidTest 方法名不能带空格 | 用例名 `金额必须大于 0` 让 `dexBuilderDebugAndroidTest` 报 `Space characters in SimpleName ... not allowed prior to DEX version 040` | androidTest 里一律用无空格的反引号名；JVM 单测没这个限制 |
| 大号字体把分类标签挤出屏幕 | 字体 1.3 时「其它」被右边缘裁掉，横向滚动又没有可见提示，看起来像布局坏了 | 横向滚动改 `FlowRow` 换行。**这类问题只有真机/模拟器换字体跑一遍才看得见，靠读代码发现不了。** |
| 键盘与滚动区互相"咬边" | 编辑页字体放大后，底部的删除按钮在键盘上方被整齐切断 | 键盘加分隔线 + 底色做成"停靠面板"，让被挡住的字段读起来是"可滚动"而不是"被截断"；并压缩键盘行高与字段间距 |
| 编辑时金额回填 `32.00` 后按键无反应 | 输入规则限制"小数最多两位"，回填带尾零的文本会立刻占满小数位 | 新增 `Money.formatCentsForInput()`，回填成 `32` / `32.5` / `32.05`，并加单测 |
| 截图要在三档字体下分别拍 | 只拍默认字体时，上面两个问题都发现不了 | 用 `adb shell settings put system font_scale {0.85,1.0,1.3}` + `am force-stop` 重启后截屏。（2026-09-12 修订：三档字体只在最终验收做一次，见第 7 节） |
| 自绘键盘 vs 系统输入法 | 系统输入法高度与弹收时机随输入法和机型变化，「进入即聚焦金额」在多设备上不可控 | 金额输入用自绘数字键盘（`1-9 . 0 ⌫`），固定在表单底部，不依赖 IME |

### 新踩到的坑（T5 交互调整）

| 问题 | 现象 | 处理 |
| --- | --- | --- |
| ViewModel 复用导致表单一闪而过 | 保存一笔后再点「＋」，表单刚出现就自己关掉了 | ViewModel 跟着 Activity 存活，`viewModel(key=...)` 换了 id 仍是同一实例：上一次的 `isFinished=true` 与输入值都被继承。**凡是「打开即重置」的表单都要有显式 `open()` 重置入口**，不能指望新建 ViewModel。已加 instrumented 回归用例。 |
| 左滑只露出一个按钮 | 想露出「编辑」「删除」两个按钮，实际只出现最后一个 | 偏移量按「单个按钮宽度」算成了 `-actionWidth`，应按**两个按钮的总宽**算。截图才发现，纯读代码很难注意到。 |
| dp 间距不随字体缩放 | 系统字体调到 1.3 后，行与行、区块与区块明显拥挤 | 文字是 sp（跟着 `fontScale` 走），间距是 dp（不变）。把间距也按 `fontScale` 缩放并封顶 1.35；小号字体不缩小，避免本来就空的地方更空。 |
| 用例依赖跨测试的持久状态 | 断言「默认分类是其它」偶发失败，实际读到上一次写进 DataStore 的「娱乐」 | `LastUsedCategoryStore` 是持久化的、测试之间共享。断言要避开持久状态，或先把它置成已知值。 |
| uiautomator 驱动界面录数据很脆 | `uiautomator dump` 偶发 `null root node`，脚本继续跑就会点空 | 每次 dump 加重试与内容校验；更省事的做法仍是写一次性 instrumented 脚本直接写库。 |

### 经验补充（T6）

- **字体三档不用每个任务都跑**（用户明确要求）：间距/字号类改动已经稳定，逐任务跑三档截图很费时间；统一留到最终验收（T9）一次做完。日常跑单元测试 + 模拟器测试 + 重要界面截图即可。
- **月份切换要有「先改标题」**：`flatMapLatest` 换月到数据回来之间有一小段空档，若直接沿用旧状态，标题会滞后于用户操作。用 `onStart { emit(loading(month)) }` 先把新月份和「读取中」发出去。
- **跨月记账的默认日期不能直接用今天**：看 2026-08 时记一笔，日期必须是 8 月的某一天，否则记完看不到。用纯函数 `defaultEntryDate()` 处理，并顺手解决「3 月 31 日看 2 月」这类越界。

### 经验补充（T7+T8）

- **同一 DataStore 文件只能有一个 `preferencesDataStore` 委托**：主题与「上次分类」都写 `simple-accounting-preferences`，把委托抽到 `AccountingPreferences.kt` 的 `internal` 顶层属性共享，避免“multiple DataStores active for the same file”崩溃。
- **导出文件放 cache + FileProvider 分享**：无需申请存储权限；写文件时加 UTF-8 BOM，Windows Excel 打开中文不乱码。`ACTION_SEND` + `text/csv` 打开系统分享面板，文件管理器/网盘/邮件都能读取。
- **androidTest 方法名不能带空格（再次命中）**：`BOM`、`Intent` 这种拉丁词两边也别留空格，否则 `dexBuilderDebugAndroidTest` 会被 D8 拒绝。

## 7. 省时间与省 token 的协作约定（2026-09-12 实测）

### 实测数据

来源：本项目第一个会话的 rollout 日志（12.2 MB），解析脚本直接读 `%USERPROFILE%\.codex\sessions\<年>\<月>\<日>\rollout-*.jsonl`。

| 指标 | 数值 |
| --- | --- |
| 模型请求次数 | 347（≈ 每次工具调用一次请求） |
| 累计输入 token | 6230 万（其中 99.5% 命中缓存） |
| 累计输出 token | 37 万 |
| 上下文增长 | 1.7 万 → **34.7 万** token |
| 截图 | 33 张（日志中约 7 MB，占全部内容 60% 以上） |
| 活跃耗时 | 约 146 分钟 |

按日志字节拆分：工具返回 7.4 MB、代码补丁 1.5 MB、agent 回复 30 KB、用户消息不到 1 KB。

### 三条结论

1. **时间 ≈ token 量**：活跃耗时 ÷ 输入 token 稳定在「每分钟约 50 万 token」，各轮都吻合。省 token 就是省时间。
2. **成本 ≈ 请求数 × 上下文大小**：每次模型请求都会重发整个上下文。同一个任务，上下文 2 万时 8 次请求 1 分钟完成；上下文 31 万时 60 次请求要 44 分钟、1860 万 token。
3. **消耗来自工具输出与代码补丁，不是对话**。用户消息和 agent 回复加起来不到日志的 0.5%。

### 约定

1. **一个任务一个会话**：完成一个任务并提交后开新会话，交接靠 `plan.md` + `docs/v1-tasks.md` + 本文件。不要在一个会话里连做多个任务——越往后每句话越贵。
2. **默认不截图**：需要人工检验时，把模拟器打开、装好最新版、留好数据，让用户自己看；回复里写「怎么点能看到什么」，而不是贴截图。
3. **必须截图时**：只截相关区域或缩到一半（1080×2400 → 540×1200），一轮最多 2 张；同一张图不重复查看。
4. **字体三档只在最终验收（T9）检查一次**，不逐任务跑。
5. **一条命令跑完全链路**（改 → 编译 → 测试 → 安装 → 验证），不要拆成 4–6 次调用；每次调用都是一次全上下文请求。
6. **只跑受影响的测试类**：
   `.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=<类的全名>"`
   全套测试只在提交前或改动面大时跑。
7. **工具输出要截断**：`uiautomator dump` 只提取需要的节点，不要把整份 XML 送进上下文；Gradle 固定 `--console=plain` 并只留结论行。
8. **演示数据固定成一个常驻开发脚本**（幂等的 `DemoDataSeeder` androidTest，或一个 Gradle 任务），不要每轮增删临时测试文件——本会话加删了 4 次，每次都触发一次完整的测试 APK 构建。
9. **一次把要求说全**；大改动前先确认范围（T4/T5 合并就是省下一轮返工的例子）。

### 量级参考

按以上约定，一个任务（例如 T7 设置与主题）应落在「**200–400 万输入 token、5–10 分钟活跃耗时**」这个量级。明显超出就说明上下文或请求数没控住，先收窄范围再继续。
