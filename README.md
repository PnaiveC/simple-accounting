# 节流记账（simple-accounting）

一个本地优先的安卓记账工具，用于快速记录日常收支，并通过预算、月度对比和多维报表发现消费结构。

当前版本：`0.3.1`（versionCode 5）。核心数据保存在设备本地，无需登录。

项目现状见 [PROJECT-BASELINE.md](docs/PROJECT-BASELINE.md)，交接说明见 [HANDOFF.md](docs/HANDOFF.md)，技术经验见 [EXPERIENCE.md](docs/EXPERIENCE.md)。

## 核心功能

- 快速记一笔：自绘数字键盘，默认当天和上次使用的分类。
- 账目管理：按月查看、点击编辑、左滑删除、长按多选批量删除。
- 预算与觉察：设置当月预算，查看余量、超支状态、月度变化和日均支出。
- 分类与标签：按收支类型维护分类；账目支持多标签，删除采用归档。
- 多维统计：月/年总览、趋势图、分类/标签环形图、逐日明细，以及金额、分类、收支类型筛选。
- 数据设置：深色/浅色/跟随系统主题，全部账目导出为 CSV 并调用系统分享。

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
│  ├─ PROJECT-BASELINE.md       # 当前事实底稿
│  ├─ HANDOFF.md                # 交接与演进说明
│  ├─ EXPERIENCE.md             # 技术经验与验证命令
│  ├─ adr/                      # 架构决策记录
│  └─ archive/                  # 历史版本、PRD 与旧任务归档
├─ gradle/
│  └─ libs.versions.toml        # 依赖版本目录
├─ plan.md                      # 早期需求文档（版本状态已过期）
└─ gradle.properties
```
