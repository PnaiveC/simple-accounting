# EXPERIENCE.md（simple-accounting）

> 交接文档。新会话先读 [`../plan.md`](../plan.md)、最新的 [`v0.3.0-tasks.md`](v0.3.0-tasks.md) 与本文件。
> 旧版本细节已归档到 [`archive/`](archive/)，非必要不读。
> 最近更新：2026-10-30（v0.3.0：冷启动直进主页、标签、多维统计报表与筛选）

## 1. 现状

- 目录 `simple-accounting`，**独立 git 仓库**，位于容器目录 `ai-power` 下
- v0.1.0 已完成（tag `v1-mvp`）：记账主闭环 + 主题 + CSV 导出
- v0.1.2 已完成（tag `v0.1.2`）：预算栏 + 觉察视图
- v0.1.3 已提交、等真机确认：界面细节完善，`versionCode 3` / `versionName 0.1.3`；实施记录见 [`v0.1.3-tasks.md`](v0.1.3-tasks.md)
- v0.2.0 代码已完成、等验收：架构收口（不加功能），`versionCode 4` / `versionName 0.2.0`；实施记录见 [`v0.2.0-tasks.md`](v0.2.0-tasks.md)
  - 月度列表交互收成 `ui/MonthListInteraction.kt`（纯 reducer）；三个仓库接口化 + 内存 adapter，ViewModel 测试搬上 JVM
  - 月度总览收成 `ui/MonthOverview.kt`；分类规则收成 `domain/Category.kt` + `data/repository/CategoryCatalog.kt`
- v0.3.0 代码已完成、等验收：标签 + 多维统计报表 + 三类筛选 + 冷启动直进主页，`versionCode 5` / `versionName 0.3.0`；实施记录见 [`v0.3.0-tasks.md`](v0.3.0-tasks.md)
- 测试：`testDebugUnitTest` 通过；`connectedDebugAndroidTest` 44 例通过（Room / DAO / 迁移 / DataStore）
- 交付 APK：`app/build/outputs/apk/debug/app-debug.apk`（需要版本名时自行改名）
- 技术栈：Kotlin + Jetpack Compose + Room + DataStore，Material 3
- minSdk 26 / compileSdk 与 targetSdk 36 / JDK 21（Zulu）；包名 `cn.prologuez.simpleaccounting`

## 2. 不可动摇的约定

| 项 | 结论 |
| --- | --- |
| 金额 | `Long` 存「分」，禁用 `Float`/`Double`；解析与格式化在 `domain/Money` |
| 日期 | `occurredOn` 存 `LocalDate.toEpochDay()`，不用时间戳（时区会把账算到前一天） |
| 月份 | `YearMonth`，显示与存储统一 `2026-09` |
| 分类 | 删除＝归档（`isArchived`），历史账目、编辑页、CSV 仍显示原名 |
| 颜色 | 不作唯一信息载体，收支必须带 `+`/`−` 符号 |
| 预算阈值 | 剩余 >25% 正常；≤25% 橙字 + 黄条；超支深橙 + ⚠️（2026-09-19 起，取代原来的 30%/10%） |
| 列表呈现 | 干净背景 + 细横线，同一天只写一次日期（今天 / 昨天 / 09-17），行首是代码画的分类图标 |
| 金额 | 靠右统一 20dp，等宽数字（`tabularFigures()`）；金额大小、颜色都弱化过，别再加亮色 |
| `plan.md` | 需求主文档，**未经用户同意不得修改** |
| 验收 | 模拟器验证 → 出 APK → 用户真机确认 → 才提交 git |
| 提交 | 一次提交只做一件事，提交信息写清改动与原因 |

## 3. 数据模型

| 表 | 关键字段 |
| --- | --- |
| `entries` | id、amountCents（Long，分，恒正）、type（0 支出 / 1 收入）、categoryId、note、occurredOn（epochDay）、createdAt、updatedAt；索引 `occurredOn` |
| `categories` | id、name、type、sortOrder、isArchived；种子：吃饭/娱乐/交通/生活/其它 |
| `budgets`（v0.1.2 起） | `yearMonth`（String，主键，`2026-09`）、amountCents；不存记录或 0 都表示未设置 |
| `tags`（v0.3.0 起） | id、name（唯一）、isArchived；删除采用归档 |
| `entry_tags`（v0.3.0 起） | entryId + tagId 联合主键，账目与标签多对多；删账目级联，标签归档不删关系 |
| DataStore | `themeMode`（SYSTEM 默认 / LIGHT / DARK）、`lastUsedCategoryId.0` 与 `.1`（按收支类型记住上次分类） |

数据库当前 v3（`MIGRATION_1_2` 建 `budgets`，`MIGRATION_2_3` 建标签与关联，不重建旧表）。`app/schemas/1.json`、`2.json` 是迁移测试输入，`3.json` 是当前版本，**都不要删**；`app/schemas` 已挂进 androidTest assets。

## 4. 环境与命令

- adb 不在 PATH：`%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`；AVD `Medium_Phone_API_36.1`（WHPX 可用）
- **先跑 JVM 测试**：`.\gradlew.bat testDebugUnitTest --console=plain`（秒级；domain 规则、`ui/` 的纯逻辑与三个 ViewModel 都在这里）
- 要数据库真链路时再上模拟器：`.\gradlew.bat connectedDebugAndroidTest --console=plain`
- 打包：`.\gradlew.bat assembleDebug --console=plain`；装到模拟器：`adb install -r app\build\outputs\apk\debug\app-debug.apk`
- 依赖走阿里云镜像；`androidx.room:room-testing` 本机缓存已有 2.8.5，迁移测试可直接用（另需 `kotlinx-serialization` 1.8.1，见「踩过的坑」）
- `.git` 写入需沙箱外权限；首次构建需联网

## 5. 踩过的坑（先看，能省一轮返工）

| 坑 | 处理 |
| --- | --- |
| androidTest 方法名带空格 | D8 直接拒绝编译，一律用无空格的反引号名 |
| 同一 DataStore 文件多个委托 | 会崩「multiple DataStores active」；共享 `AccountingPreferences.kt` 的 internal 顶层属性 |
| 自绘顶栏 / 底部控件不避让系统栏 | 顶栏 `statusBarsPadding()`；底部新控件（预算栏）`navigationBarsPadding()` |
| 表单 ViewModel 复用导致「一闪而过」 | 打开前显式调 `open()` 重置状态，别指望新建 ViewModel |
| 金额回填带尾零后键盘按不动 | 用 `Money.formatCentsForInput()` 去掉无用尾零 |
| 大字体挤坏布局 | 间距随 `fontScale` 缩放（只放大、封顶 1.35）；分类标签用 `FlowRow`；三档字体只在最终验收跑一次 |
| 断言依赖「默认值」 | 别靠记忆，查种子常量（默认分类是「其它」，不是「吃饭」） |
| 布局/手势问题读代码看不出来 | 必须模拟器实跑再交付；左滑宽度、标签裁切都是截图才发现的 |
| 环形图两个 pointerInput 抢手势 | 点击和旋转放同一个 `awaitEachGesture`，横向拖动累计阈值后消费；实机 swip 验证 |
| Room 迁移测试报「找不到 schema」 | `app/schemas` 必须加进 androidTest 的 assets（`sourceSets.getByName("androidTest").assets.srcDir(...)`） |
| 迁移测试抛 `AbstractMethodError: GeneratedSerializer.typeParametersSerializers` | Room 2.8.5 的迁移库以 kotlinx-serialization 1.8.1 编译，androidx 传递依赖压到 1.7.3 会加载失败；用版本约束统一到 1.8.1（AGP consistent resolution 会让 androidTest 跟随主工程版本） |
| 大字号下两端文字贴在一起 | `Modifier.weight(1f)` 只能分开，长文本仍会顶到邻居；中间补固定间隙 + 左侧 `TextOverflow.Ellipsis` |
| 模拟器截图是黑/花屏 | `adb exec-out screencap -p > x.png` 在 PowerShell 下会把二进制弄坏；用 `adb shell screencap -p /sdcard/s.png` 再 `adb pull` |
| `adb shell input` 坐标总对不上 | 别照缩放后的截图估；`uiautomator dump` 拿真实 bounds（Compose 节点可点，能直接读到坐标） |
| JVM 单测里 ViewModel 起不来 | `viewModelScope` 用 `Dispatchers.Main.immediate`，JVM 上抛 `MissingMainCoroutineDispatcher`；测 ViewModel 的类加 `MainDispatcherRule`（内部 `Dispatchers.setMain(Dispatchers.Unconfined)`）。`kotlinx-coroutines-test` 的版本要跟解析出来的 coroutines 对齐（当前 1.9.0） |
| SharedFlow 事件在测试里收不到 | `MutableSharedFlow`（无 replay）在订阅之前发出的值会丢；测试要先同步订阅：`launch(start = CoroutineStart.UNDISPATCHED) { vm.finished.collect { … } }`，再触发保存 |
| 一个 fake 同时实现多个仓库编译不过 | `EntryRepository` 与 `CategoryRepository` 都有 `getAll()`，JVM 签名冲突；`testing/InMemoryLedger` 拆成三个类共享一份 `LedgerState` |

## 6. 省 token 的协作约定（实测有效）

- **一个任务一个会话**，结束就提交并开新会话；交接靠 `plan.md` + `v0.1.3-tasks.md` + 本文件
- **默认不截图**：把模拟器装好最新版、留好数据让用户自己看，回复写「怎么点能看到什么」
- 必须截图时只截相关区域并缩到一半，一轮 ≤2 张，同一张不重复看
- **一条命令跑完全链路**（编译 → 测试 → 安装 → 验证），别拆成多次调用；先 `testDebugUnitTest`（秒级）过一遍，再上模拟器
- 只跑受影响的测试类：`.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=<全类名>"`
- Gradle 固定 `--console=plain` 且只留结论行；`uiautomator dump` 只取需要的节点
- 演示数据用常驻的幂等 `DemoDataSeeder`（androidTest），不要每轮临时加删测试文件
- 量级参考：一个任务约 200–400 万输入 token、5–10 分钟；明显超出就先收窄范围

## 7. 文档地图

| 文档 | 用途 |
| --- | --- |
| [`../CONTEXT.md`](../CONTEXT.md) | 术语表：账目 / 分类 / 预算 / 觉察 / 月度列表 / 选择态 / 左滑展开 / 待确认删除 |
| [`../plan.md`](../plan.md) | 需求主文档：功能范围与样式结论 |
| [`v0.2.0-tasks.md`](v0.2.0-tasks.md) | v0.2.0 架构收口的决策与实施记录（S1–S5） |
| [`v0.2.1-tasks.md`](v0.2.1-tasks.md) | 待办：顶部手势（左滑上月 / 右滑下月 / 下拉月份选择 + 开关）、预算栏超支文案 |
| [`adr/`](adr/) | 已记录的取舍（0001：月度列表交互用纯 Kotlin reducer） |
| [`v0.1.3-tasks.md`](v0.1.3-tasks.md) | 当前任务拆分、已确认决策、验收与风险 |
| [`archive/v0.1.2-tasks.md`](archive/v0.1.2-tasks.md) | v0.1.2 任务与实施记录（预算栏 + 觉察视图） |
| [`archive/v0.1.0-requirements.md`](archive/v0.1.0-requirements.md) | v0.1.0 技术方案：金额方案、数据模型、测试与交付细节 |
| [`archive/v0.1.0-tasks.md`](archive/v0.1.0-tasks.md) | v0.1.0 逐任务实施记录、里程碑、仓库拆分过程 |
| [`../README.md`](../README.md) | 对外简介与文档入口 |
