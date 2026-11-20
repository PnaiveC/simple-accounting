# EXPERIENCE.md（simple-accounting）

> 2026-11-20 v0.2.0。当前状态与施工顺序见 [`HANDOFF.md`](HANDOFF.md)，可核实基线见 [`PROJECT-BASELINE.md`](PROJECT-BASELINE.md)。

## 技术底座

- Kotlin 2.3.10、Jetpack Compose、Room 2.8.5、DataStore、Material 3；Gradle 8.13、AGP 8.13.2、KSP 2.3.10、JDK 17 目标字节码。
- minSdk 26、compile/targetSdk 36；`versionCode 5 / versionName 0.3.1`。
- 手工依赖装配，无 Hilt、无网络层、无后端。生产 Kotlin 58 个文件、约 6962 行。

## 不应破坏的约定

- 金额：`Long` 存分，禁止浮点；解析/格式化集中到 `domain/Money.kt`。
- 日期：账目日记 `occurredOn = LocalDate.toEpochDay()`；月份统一 `YearMonth` / `yyyy-MM`。
- 分类、标签删除均为归档；历史账目必须可显示原名，CSV 需含归档分类名。
- 颜色不是唯一语义；收支同时显示正负号。预算阈值保持“颜色 + 进度/文字”双编码。
- Room schema 1/2/3 是迁移测试资产，不得删；升级必须提供迁移，不能清库。

## 已验证的实现经验

- `MonthOverview` 是首页月度状态唯一计算入口；`MonthListInteraction` 是列表交互纯 reducer。继续把业务规则放纯 Kotlin，便于 JVM 测试。
- Repository 接口 + 内存 adapter 让 ViewModel 测试脱离模拟器；数据库、迁移、DataStore、CSV 仍放 `androidTest`。
- 表单 ViewModel 会随 Activity 存活，打开前必须 `open()` 重置；完成事件用 `SharedFlow`，不要放进 state。
- 自绘键盘保持录入稳定；金额回填用 `formatCentsForInput()`，避免尾零挡住输入。
- Room Flow 驱动首页与报表，新增/删除后无需手工刷新。
- 多标签报表按标签重复累计，分类报表每笔只计一次；这是有意的统计口径。

## 常见坑

- Android instrumented 测试方法名不要含空格，避免 D8 拒绝。
- DataStore 同一文件必须共享同一委托，否则报多个 DataStore 同时活跃。
- 顶栏用 `statusBarsPadding()`，底部用 `navigationBarsPadding()`。
- 迁移测试需把 `app/schemas` 加进 androidTest assets；Room 2.8.5 迁移测试需统一 `kotlinx-serialization` 到 1.8.1。
- JVM 测 ViewModel 要安装测试 Main dispatcher；`kotlinx-coroutines-test` 1.9.0 与当前解析版本对齐。
- 无 replay 的 `SharedFlow` 测试必须先订阅再触发事件。
- 手势、环形图、字体缩放三类问题以模拟器/真机行为为准，不以静态阅读代替验收。

## 验证

```powershell
.\gradlew.bat testDebugUnitTest --console=plain
.\gradlew.bat assembleDebug --console=plain
.\gradlew.bat connectedDebugAndroidTest --console=plain
```

当前源码定义 21 个 JVM 测试类、135 个 `@Test`；12 个仪器测试类、44 个 `@Test`。本轮 JVM 测试已通过，仪器测试需模拟器或真机。

## 协作

- 一次只处理一个明确范围；改代码必补相关测试。
- 修改后先跑 JVM 测试，涉及 Room/DataStore/Android API 再跑仪器测试。
- 历史版本说明只查 [`archive/`](archive/)；不要把旧“待验收/未提交”状态当作当前事实。
- 保持工作区干净，不覆盖用户已有改动，不把密钥、本地配置或构建产物入库。
