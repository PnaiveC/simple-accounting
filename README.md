# simple-accounting

安卓手机记账工具：记录日常收支，看清钱花在哪里，警惕财富在不知不觉中流失。

> 状态：**仅完成规划，尚未开始编码**

## 文档

| 文档 | 内容 |
| --- | --- |
| [plan.md](plan.md) | 需求主文档（定位、布局、功能范围、开发纪律） |
| [docs/v1-requirements.md](docs/v1-requirements.md) | v1 需求细化与技术方案（数据模型、金额表示、测试策略） |
| [docs/v1-tasks.md](docs/v1-tasks.md) | v1 任务拆分、里程碑、待确认事项 |

## 技术栈（已确定）

应用名「节流记账」，Kotlin + Jetpack Compose（原生 Android），Room 本地存储，Material 3 主题。

## 开发与验收流程

1. 在本机编码
2. 在 Android 模拟器（AVD `Medium_Phone_API_36.1`）运行验证，截图/录屏给用户查看
3. 导出 APK 供用户在真机安装检验
4. 用户确认后提交 git（一次提交只做一件事）

## 本机环境（已具备）

JDK 21（Zulu）、Android SDK（`android-36`、build-tools 36.1.0、platform-tools、emulator）、AVD `Medium_Phone_API_36.1`。

首次构建需联网下载 Gradle 与 AGP 依赖，建议使用国内 Maven 镜像。

## v1 范围

查看历史账目、记一笔、编辑/删除、切换月份、主题切换（深色/浅色/随系统）、本地持久化 + CSV 导出。

预算栏、规划栏、周预算分配、觉察式对比不在 v1。
