# 节流记账（simple-accounting）

一个本地优先的安卓记账工具，用于快速记录日常收支，并通过预算、月度对比和多维报表发现消费结构。

当前开发版本为 [0.5.0](docs/V0.5.0.md)（versionCode 9）。核心数据保存在设备本地，无需登录。

当前交接见 [HANDOFF.md](docs/HANDOFF.md)，预算规则与验收见 [0.4.0 预算管理](docs/V0.4.0.md)，技术经验见 [EXPERIENCE.md](docs/EXPERIENCE.md)。

产品方向和版本安排见[预算管理与消费觉察路线](docs/ROADMAP.md)。

## 核心功能

- 快速记一笔：自绘数字键盘，默认当天和上次使用的分类。
- 账目管理：按月查看、点击编辑、左滑删除、长按多选批量删除。
- 预算与觉察：按月设置总预算和独立分类预算，查看时间进度、明日起日均可用、月底预测与分类支出。当前月对比上月同期。记账时可标记非日常支出，仍计入预算。
- 回款：点开原支出，选择退款、报销或垫付收回，按实际到账日期登记。点回款可查看原单和历史，记错后在到账月左滑删除重记。
- 复盘：筛选 → 支出 → 支出性质，可单看日常或非日常消费。点击趋势图右上角切换参考线，单看收入或支出时显示总额、日均、最大单笔和笔数。
- 分类与标签：按收支类型维护分类；账目支持多标签，删除采用归档。
- 多维统计：月/年总览、趋势图、分类/标签环形图、逐日明细，以及金额、分类、收支类型筛选。
- 数据设置：主题切换、全量 CSV 导出，以及包含账目、分类、标签和两类预算的完整本地备份与恢复。0.5.0 可读格式 1、2、3 的备份，旧版无法读取新备份。

接入前维护见 [维护记录](docs/ANDROID-PRE-INTEGRATION.md)。跨端决策分别见 [共享契约](docs/integration/SHARED-CONTRACT.md)、[同步策略](docs/integration/SYNC-STRATEGY.md)、[仓库边界](docs/adr/0002-two-repositories.md)和[联调测试](docs/integration/INTEGRATION-TESTS.md)。提交与发版步骤见 [Git 提交流程](docs/RELEASE-WORKFLOW.md)。

## 技术栈

- Kotlin 2.3.10
- Jetpack Compose + Material 3
- Room 2.8.5
- DataStore
- 单 Activity、ViewModel + StateFlow、Repository
- Gradle 8.13、AGP 8.13.2、KSP 2.3.10
- minSdk 26，compileSdk / targetSdk 36

## 快速开始

环境要求：

- JDK 21
- Android SDK 36
- 可用模拟器或 Android 真机

```powershell
# JVM 单元测试
.\gradlew.bat testDebugUnitTest --console=plain

# 仪器测试（需要已连接模拟器或真机）
.\gradlew.bat connectedDebugAndroidTest --console=plain

# 构建 debug APK
.\gradlew.bat assembleDebug --console=plain
```

APK 输出位置：`app/build/outputs/apk/debug/app-debug.apk`。

## 项目结构

```text
simple-accounting/
├─ app/
│  ├─ schemas/                  # Room schema（迁移测试依赖）
│  └─ src/
│     ├─ main/java/...          # Android UI、ViewModel、领域逻辑与数据层
│     ├─ test/                  # JVM 单元测试
│     └─ androidTest/           # Room、迁移、Repository、DataStore、CSV 测试
├─ docs/
│  ├─ PROJECT-BASELINE.md       # 0.3.1 基线快照
│  ├─ ANDROID-STABILIZATION-DRAFT.md  # 0.3.2 规则与验收
│  ├─ HANDOFF.md                # 交接与演进说明
│  ├─ EXPERIENCE.md             # 技术经验与验证命令
│  ├─ adr/                      # 架构决策记录
│  └─ archive/                  # 历史版本、PRD 与旧任务归档
├─ gradle/
│  └─ libs.versions.toml        # 依赖版本目录
└─ gradle.properties
```
