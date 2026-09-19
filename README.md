# simple-accounting

安卓手机记账工具：记录日常收支，看清钱花在哪里，警惕财富在不知不觉中流失。

> 状态：**v1.1 细节完善中（debug APK 0.1.3）：预算栏、日期分组列表、分类图标、月份快捷切换，等用户真机确认**

## 文档

| 文档 | 内容 |
| --- | --- |
| [plan.md](plan.md) | 需求主文档（定位、布局、功能范围、开发纪律） |
| [docs/v1.1-tasks.md](docs/v1.1-tasks.md) | v1.1 任务拆分、已确认决策与实施记录（预算栏 + 觉察视图 + 2026-09-19 细节完善） |
| [docs/EXPERIENCE.md](docs/EXPERIENCE.md) | 交接文档：环境、踩过的坑、省 token 协作约定（新会话必读） |
| [docs/archive/](docs/archive/) | v1 历史归档（技术方案、任务与实施记录），非必要不读 |

## 技术栈（已确定）

应用名「节流记账」，Kotlin + Jetpack Compose（原生 Android），Room 本地存储，Material 3 主题。

## 开发与验收流程

1. 在本机编码
2. 在 Android 模拟器（AVD `Medium_Phone_API_36.1`）安装最新版并保留演示数据，用户直接点开查看；必须截图时再截相关区域
3. 导出 APK 供用户在真机安装检验
4. 用户确认后提交 git（一次提交只做一件事）

## 本机环境（已具备）

JDK 21（Zulu）、Android SDK（`android-36`、build-tools 36.1.0、platform-tools、emulator）、AVD `Medium_Phone_API_36.1`。

首次构建需联网下载 Gradle 与 AGP 依赖，建议使用国内 Maven 镜像。

## v1 范围

查看历史账目、记一笔、编辑/删除、切换月份、主题切换（深色/浅色/随系统）、本地持久化 + CSV 导出。

预算栏、规划栏、周预算分配、觉察式对比不在 v1；其中预算栏与觉察视图排入 v1.1。

## v1.1 范围（已完成 + 细节完善中）

当月总预算与余量提醒（阈值配色 + 进度条 + 百分比文字）、预算编辑（修改 / 清除 / 沿用上月）、觉察视图（本月支出 vs 上月、日均支出，可展开明细）。周预算、规划栏、删除撤销仍不做。

2026-09-19 按修订后的 plan.md 完善细节：预算阈值改成 25% 单档（橙字 + 黄条 + 超支 ⚠️）、账目列表按日期分组并加分类图标与细横线分隔、金额等宽对齐、顶部月份改成胶囊 + 上下月箭头。

## 交付 APK

debug 签名 APK：`app/build/outputs/apk/debug/simple-accounting-v1.1-0.1.3-debug.apk`（旧版可从 tag `v0.1.2` / `v1-mvp` 构建）。真机安装时需允许「安装未知来源应用」，也可以执行 `adb install -r <apk 路径>`。
