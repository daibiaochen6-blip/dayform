# Dayform

一个「内核 + 插件」结构的 Android 个人效率软件。

内核（Productivity Engine）负责主题、导航、设置、事件、权限、数据句柄与生命周期编排；
业务功能以插件形式接入，插件之间互不依赖，新增插件不需要改动内核源码。

- **Application ID**：`com.github.daibiaochen6blip.dayform`
- **当前版本**：1.0.0（初代）
- **默认分支**：`main`

## 分层

```
app                       壳应用：只创建内核 + 提交插件清单，零业务逻辑
plugins/todo   待办        业务插件：依赖 core:api + core:ui
plugins/sample 示例        业务插件：演示事件通信与设置项
core:kernel               内核编排：生命周期、导航、设置、数据句柄、门面
core:ui                   Core UI 组件与唯一主题
core:eventbus             类型安全事件总线（纯 JVM）
core:registry             注册中心领域逻辑（纯 JVM）
core:api                  契约层（纯 JVM，不依赖 Android）
tooling:plugin-processor  KSP 编译期插件发现
```

依赖方向单向，全部指向 `core:api`：

- `core:api` 是纯 JVM 模块，可离线编译与测试；
- 插件只依赖 `core:api` 与 `core:ui`，禁止互相依赖；
- 内核不出现任何 `plugin.*` 的 import。

## 技术栈

| 项目 | 内容 |
| --- | --- |
| 语言 | Kotlin 2.0.21 |
| UI | Jetpack Compose + Material 3（Compose BOM 2024.10.01） |
| 构建 | Gradle 8.10.2（Wrapper）+ AGP 8.7.3 |
| 编译期处理 | KSP 2.0.21-1.0.28 |
| JDK | 17 |
| SDK | minSdk 24 / targetSdk 35 / compileSdk 35 |
| 数据 | 每插件独立 SQLite 库（`SQLiteOpenHelper`），由内核统一开关句柄 |

## 内核能力

- **编译期注册**：每个插件用 KSP 生成 `PluginSupplier`，运行时不反射扫描、不联网。
- **一插件一库**：内核只持有 `DatabaseHandle` 抽象句柄，不认识任何表结构；一个插件的迁移失败不影响其他插件。
- **停用不删数据**：停用只撤销导航/设置/事件订阅并关闭句柄，数据库文件保留；重新启用后数据完整恢复。
- **类型安全事件**：按运行时类型分发，带防循环保护，订阅随插件停用自动取消。
- **统一 UI**：唯一 `DayformTheme`、唯一 `Scaffold`、唯一导航容器，插件只提交页面描述。

## 初代实现的取舍（与完整设计文档的差异）

为了先跑通一条真实可用的链路，初代做了以下简化，后续可平滑升级：

1. **未引入 build-logic 约定插件**：各模块直接声明 Android 配置，减少首次构建失败面。
2. **数据库用 SQLiteOpenHelper 而非 Room**：保留 `PluginDatabaseProvider` / `DatabaseHandle` 抽象，换成 Room 时插件侧接口不变。
3. **插件清单在 app 内显式列出**：KSP 已生成 supplier，但 AGP 会拒绝多个 AAR 里重复的 `META-INF/services` 文件，因此不走 ServiceLoader，改为类型安全的显式清单。
4. **内置插件只有 todo 与 sample**：calendar / memo / reminder / dday 等留待后续按同一规范新增。
5. **暂未实现 `verifyArchitecture` 等架构守护任务**。

## 本地开发

本机只做编辑、Git 操作与轻量验证，**完整 Android 编译交给云端**：

```bash
git clone https://github.com/daibiaochen6-blip/dayform.git
cd dayform
git status
```

本地不要执行 `./gradlew assembleDebug`。

## 云端构建

工作流：`.github/workflows/android-build.yml`

- 触发：`push`（任意分支）、`pull_request`、手动 `workflow_dispatch`
- 环境：`ubuntu-latest` + JDK 17 + Android SDK 35
- 构建：`./gradlew assembleDebug`（真实 APK 构建，非 lint、非仅编译 Kotlin）
- 产物：Artifact `dayform-debug-apk`

### 获取 APK

1. 打开仓库 **Actions** 页签；
2. 选择最近一次成功的 `Android Build`；
3. 页面底部 **Artifacts** 下载 `dayform-debug-apk`；
4. 解压得到 `app-debug.apk` 安装到设备。

失败时会额外上传 `dayform-build-logs`。

## 新增一个插件

1. `settings.gradle.kts` 里 `include(":plugins:xxx")`；
2. 复制 `plugins/sample/build.gradle.kts`；
3. `app/build.gradle.kts` 加 `implementation(project(":plugins:xxx"))`；
4. 写 `@Plugin` 类，并在 `PluginCatalog` 加一行；
5. 推送，云端构建。

内核代码不需要任何改动。
