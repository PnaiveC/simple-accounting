# 安卓与网页服务采用两个仓库

安卓是主要使用场所，继续独立发布。网页与后端经常需要同一次修改接口和调用方，因此放在同一仓库，分别构建和部署。现有安卓仓库保留 Git 历史、包名、签名和 Room 迁移。两个仓库通过有版本的接口契约协作。

## 本地位置和职责

| 路径 | 内容与所有权 |
| --- | --- |
| `C:\Users\Prologue\develop\ai-power\simple-accounting\` | 现有安卓仓库。包含 Android 代码、Room schema、迁移、安卓 CI 和发版记录 |
| `C:\Users\Prologue\develop\ai-power\simple-accounting-web\` | 网页启动时创建的独立仓库。`web/` 放网页，`server/` 放 API、同步逻辑和服务端数据库迁移 |
| `simple-accounting-web/contracts/v1/` | 服务端实现启动时建立。保存权威 OpenAPI、请求响应样例和两端共用的合成账本 |
| `simple-accounting-web/tests/integration/` | 服务端、网页和跨端测试编排，运行真实 API 与测试数据库 |
| `simple-accounting/app/src/test/` 和 `app/src/androidTest/` | Android 对固定契约版本的解析、映射、离线、迁移和端侧回归 |

`ai-power` 继续是项目容器。创建网页仓库时，在容器的项目索引登记 `simple-accounting-web/` 并加入忽略规则。两个目录各有自己的 `.git`。安卓以契约发布版本和文件校验值取用契约，两个工作目录可独立检出和构建。

## 文档所有权

接入前，已决策的产品分工保存在安卓的 [项目基线](../PROJECT-BASELINE.md)，共享规则保存在 [共享契约](../integration/SHARED-CONTRACT.md)、[同步策略](../integration/SYNC-STRATEGY.md)和[联调测试](../integration/INTEGRATION-TESTS.md)。本 ADR 保留在安卓仓库，供后续维护者理解拆仓原因。

开始实现服务端时，把共享契约、同步策略和联调方案迁入网页服务仓库的 `docs/integration/`。安卓侧将原文件改成指向该仓库的固定版本链接，并保留安卓专用迁移步骤、兼容版本和验证结果。契约样例只维护一份权威来源。

## 跨仓改动顺序

先在网页服务仓库合入向后兼容的接口变更和测试样例，再在安卓仓库更新依赖版本和适配。上线时先部署兼容的服务端，再部署依赖新接口的网页，最后独立发布 APK。两边的 PR 互相引用，并记录契约版本及联调结果。
