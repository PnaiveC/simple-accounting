# EXPERIENCE.md（simple-accounting）

> 交接文档。新会话只读三份：[`../plan.md`](../plan.md)、[`v1.1-tasks.md`](v1.1-tasks.md)、本文件。
> v1 的历史细节已归档到 [`archive/`](archive/)，非必要不读。
> 最近更新：2026-09-18（v1.1 规划确认，文档瘦身）

## 1. 现状

- 目录 `simple-accounting`，**独立 git 仓库**，位于容器目录 `ai-power` 下
- v1 已完成：debug APK 0.1.0（`app/build/outputs/apk/debug/`）
- v1.1 已规划、未开工：预算栏 + 觉察视图，交付 tag `v0.1.2`；拆分见 [`v1.1-tasks.md`](v1.1-tasks.md)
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
| `plan.md` | 需求主文档，**未经用户同意不得修改** |
| 验收 | 模拟器验证 → 出 APK → 用户真机确认 → 才提交 git |
| 提交 | 一次提交只做一件事，提交信息写清改动与原因 |

## 3. 数据模型

| 表 | 关键字段 |
| --- | --- |
| `entries` | id、amountCents（Long，分，恒正）、type（0 支出 / 1 收入）、categoryId、note、occurredOn（epochDay）、createdAt、updatedAt；索引 `occurredOn` |
| `categories` | id、name、type、sortOrder、isArchived；种子：吃饭/娱乐/交通/生活/其它 |
| `budgets`（v1.1 才建） | `yearMonth`（String，主键，`2026-09`）、amountCents |
| DataStore | `themeMode`（SYSTEM 默认 / LIGHT / DARK）、`lastUsedCategoryId.0` 与 `.1`（按收支类型记住上次分类） |

数据库当前 v1；加 `budgets` 时升 v2 并写迁移，导出 `app/schemas/2.json`。`app/schemas/1.json` 是 v1 迁移测试的输入，**不要删**。

## 4. 环境与命令

- adb 不在 PATH：`%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`；AVD `Medium_Phone_API_36.1`（WHPX 可用）
- `.\gradlew.bat test`、`.\gradlew.bat connectedDebugAndroidTest`、`.\gradlew.bat assembleDebug --console=plain`
- 依赖走阿里云镜像；`androidx.room:room-testing` 在该镜像上缺失（v1.1 迁移测试要用，必要时把 `google()` 排到镜像前）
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

## 6. 省 token 的协作约定（实测有效）

- **一个任务一个会话**，结束就提交并开新会话；交接靠 `plan.md` + `v1.1-tasks.md` + 本文件
- **默认不截图**：把模拟器装好最新版、留好数据让用户自己看，回复写「怎么点能看到什么」
- 必须截图时只截相关区域并缩到一半，一轮 ≤2 张，同一张不重复看
- **一条命令跑完全链路**（编译 → 测试 → 安装 → 验证），别拆成多次调用
- 只跑受影响的测试类：`.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=<全类名>"`
- Gradle 固定 `--console=plain` 且只留结论行；`uiautomator dump` 只取需要的节点
- 演示数据用常驻的幂等 `DemoDataSeeder`（androidTest），不要每轮临时加删测试文件
- 量级参考：一个任务约 200–400 万输入 token、5–10 分钟；明显超出就先收窄范围

## 7. 文档地图

| 文档 | 用途 |
| --- | --- |
| [`../plan.md`](../plan.md) | 需求主文档：功能范围与样式结论 |
| [`v1.1-tasks.md`](v1.1-tasks.md) | 当前任务拆分、已确认决策、验收与风险 |
| [`archive/v1-requirements.md`](archive/v1-requirements.md) | v1 技术方案：金额方案、数据模型、测试与交付细节 |
| [`archive/v1-tasks.md`](archive/v1-tasks.md) | v1 逐任务实施记录、里程碑、仓库拆分过程 |
| [`../README.md`](../README.md) | 对外简介与文档入口 |
