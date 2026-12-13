# Dayform

一个「内核 + 插件」结构的 Android 个人效率软件。四个主页面（任务 / 日历 / 成长 / 记录）+ 一个次级设置页。

- **Application ID**：`com.github.daibiaochen6blip.dayform`
- **当前版本**：1.2.0（界面逻辑重做版）
- **默认分支**：`main`

## 技术栈

| 项目 | 内容 |
| --- | --- |
| 语言 | Kotlin 2.3.0 |
| UI 组件库 | [mochi-compose](https://github.com/feice11/mochi-compose) 0.3.0（`io.github.feice11:mochi-compose`，Apache-2.0） |
| 图标 | [Microsoft Fluent UI System Icons](https://github.com/microsoft/fluentui-system-icons)（MIT），取官方 `android/library` 的 24px 矢量原件 |
| 构建 | Gradle 8.14.3（Wrapper）+ AGP 8.13.2 |
| Compose | Compose BOM 2025.04.01（**不引 material3**，主题全走 Mochi） |
| JDK | 17 |
| SDK | minSdk 24 / targetSdk 36 / compileSdk 36 |
| 数据 | 每插件独立 SQLite 库（`SQLiteOpenHelper`），内核只持句柄 |

## 分层

```
app                     壳应用：创建内核 + 提交插件清单，零业务逻辑
plugins/tasks           任务：分类/优先级/截止时间/重复/提醒
plugins/calendar        日历：月·周视图、时间块、事件、纪念日、D-Day
plugins/growth          成长：日/周/月统计、习惯打卡、番茄钟、目标
plugins/journal         记录：备忘录、标签、搜索、收藏、排序、关联
core:kernel             内核编排：生命周期、导航、设置、外观状态、跨插件日期视图
core:ui                 设计系统：唯一主题 + 统一组件 + Fluent 图标表
core:eventbus           类型安全事件总线（纯 JVM）
core:registry           注册中心领域逻辑（纯 JVM）
core:api                契约层（纯 JVM，不依赖 Android）
```

依赖方向单向，全部指向 `core:api`；内核不出现任何 `plugin.*` 的 import。

## 外观系统（三项都在设置页切换，立即全局生效）

1. **明暗**：跟随系统 / 浅色 / 深色 → `ThemeController.colorSchemeMode`
2. **取色**：默认主题色 / 跟随壁纸（Android 12+ 系统 Monet 从壁纸取主色）/ 自定义颜色（取色器 + 8 个预设）
3. **组件风格**：
   - `麻薯风格` → `MochiMaterials()`，实心卡片 + 投影，最省电
   - `液态玻璃` → `mochiGlassMaterials()`，底栏/顶栏/面板/弹窗/菜单/按钮换成 AGSL 液态玻璃
   - Android 13+ 是完整折射效果，12 是系统模糊，更低版本退为半透明纯色

玻璃的边界按库约定画：**浮层与按钮**变玻璃，**正文卡片、分段控件、胶囊、开关**保持实色（玻璃不能取样包含它自己的内容）。所以所有按钮都从 `DfPrimaryButton` / `DfTonalButton` / `DfTextButton` / `DfIconButton` 走，分别映射到 `MochiButtonStyle.ProminentGlass` / `Glass` / `Text` / `Glass`；主题没开玻璃时库会自己退回 `Filled` / `Tonal` 纯色，组件库里没有 `if (glass)` 分支。切换后全应用一起变，不会有漏切的按钮。

页面内不写任何外观分支：颜色、字形、圆角、材质都从 `MochiTheme` 读，`core:ui` 在根部吸收差异。

## 底栏

- 固定四格，顺序由插件的 `NavigationEntry.order` 声明（10/20/30/40）
- 装配结果是**强校验**：`PRIMARY` 入口数量不等于 4 时不再静默截断，整屏给出可恢复的说明（"重新加载" → `engine.retryBoot()`），不会把第五个页面悄悄丢掉
- **仅图标 / 图标与文字** 可切换（`MochiTabBarDefaults.iconOnlyBehavior()` / `behavior(showLabels = true)`）
- **下滑自动收起** 可开关（`MochiTabScaffold(collapseOnScroll = …)`）
- 支持左右滑动切页、再次点击当前页回到顶部、推入设置页时底栏自动让位
- **每页一条独立导航栈**：四个 tab 各自一个 `MochiNavigator`，切页时各自的编辑页与滚动位置互不影响

设置页是独立次级页面：顶栏齿轮进入，`MochiNavHost` 推入，系统返回或左上角返回退出。设置页只**只读列出**正在运行的页面插件，不再摆一排点不动的开关。

## 内核能力

- **一插件一库**：内核只持有 `DatabaseHandle`，不认识表结构；停用只关句柄、不删数据
- **跨插件引用用 id，不用标题**：`AgendaEntry(source, id, …)`，`key = "source:id"`；标题只在渲染时实时解析。任务改名，记录与日历上的关联跟着变；任务被删，关联显示"已失效"并给清除入口
- **跨插件只读视图**：`AgendaService` 由任务插件与日历插件各自注册 `AgendaProvider`，四个页面都从这里读"某天有什么""这个区间完成率多少"，跨模块零编译期依赖；`revision: StateFlow<Long>` 广播变更
- **一个数字一处算法**：完成率只在 `TaskStat.rate` 定义一次，`agenda.stats(from, to)` 是唯一入口；成长页只管习惯与专注，不再另算任务完成率
- **类型安全事件**：按运行时类型分发，带防循环保护，订阅随插件停用自动取消
- **统一 UI**：唯一 `DayformTheme` + 唯一 `MochiNavHost` + 唯一 `MochiTabScaffold`

## 界面约定

| 场景 | 做法 |
| --- | --- |
| 卡片 | 一律 `dfSection` → `mochiListSection` → `MochiListRow`，不自绘卡片、不在 `LazyColumn` 里一行套一张卡 |
| 编辑 | 整页 `DfFormPage`（`MochiLazyCompactTitleScaffold` + 顶栏保存），**不在底部面板里再弹面板**；`MochiSheet` 只留给取色 |
| 结构化输入 | 分类建表可改名可删、标签建表 + 关联表、关联任务用 `MochiListPickerRow` 选择器，不用"手打标题/空格分隔" |
| 业务规则 | 提醒 7 档提前量、重复 8 档 + 按周几多选、习惯有每周频次、目标有期限与状态 |
| 重复任务 | 完成时**新增下一次的实例**而不是覆盖当前这条，`occurrence_root` 串联，编辑页可回看每一次 |
| 失败文案 | 写"发生了什么 + 数据没丢 + 下一步"，不出现"请查看日志"这类开发者措辞 |

## 数据迁移

四个插件的库都从 `schemaVersion = 1` 升到 `2`，迁移在各自 `SQLiteOpenHelper.onUpgrade` 里完成：

| 插件 | 变更 |
| --- | --- |
| tasks | 新增 `categories` 表；`tasks` 增加 `category_id` / `remind_offset` / `occurrence_root`，删除 `category` 文本列（旧值搬进分类表，`occurrence_root` 补齐为自身） |
| calendar | 新增 `task_source` / `task_id` / `yearly` / `updated_at`；事件与任务改为按 id 关联 |
| growth | 习惯增加 `times_per_week` / `unit` / `note`；目标增加 `due_date` / `status` / `note` |
| journal | 删除 `task_title`，改 `task_source` + `task_id`；标签从空格分隔字符串改为 `tags` + `note_tags`（旧标签按空格/逗号/中文逗号拆开搬迁） |

旧 `task_title` 无法可靠还原成任务 id，迁移时清空该项关联；其余字段全部保留。

## 本地开发

本机（Windows 11 / i3 / 4GB）只做编辑、Git 操作与轻量静态检查，**完整 Android 编译交给云端**：

```bash
git clone https://github.com/daibiaochen6-blip/dayform.git
cd dayform
git status
```

本地不要执行 `./gradlew assembleDebug`。

## 云端构建

工作流：`.github/workflows/android-build.yml`

- 触发：`push`（任意分支）、`pull_request`、手动 `workflow_dispatch`
- 环境：`ubuntu-latest` + JDK 17 + Android SDK 36 / build-tools 36.0.0
- 构建：`./gradlew assembleDebug`（真实 APK 构建，非 lint、非仅编译 Kotlin）
- 产物：Artifact `dayform-debug-apk`；失败时上传 `dayform-build-logs`

### 获取 APK

1. 打开仓库 **Actions** 页签；
2. 选择最近一次成功的 `Android Build`；
3. 页面底部 **Artifacts** 下载 `dayform-debug-apk`；
4. 解压得到 `app-debug.apk`。

## 验证

云端流水线在构建前后各跑一道机器可判定的检查，避免"能编译就算好"：

| 环节 | 内容 |
| --- | --- |
| 单元测试 | `./gradlew :core:api:test`，覆盖 `DayMath` 的基准点、互逆换算、闰年、周/月起点、相对日期文案 |
| 架构约束 1 | `core:api` 必须是纯 JVM，出现 `android`/`androidx` import 即失败 |
| 架构约束 2 | 插件之间不得互相 import，跨插件数据一律走内核 `AgendaService` |
| 架构约束 3 | 四个页面插件都必须声明 `NavGroup.PRIMARY` + `pinned = true`，保证底栏固定四格 |

构建失败时工作流会把 Kotlin / AGP 的报错逐条写成 check-run 注解（`Report compile errors` 步骤），注解可以通过匿名 API 读取，排查不必等下一次构建、也不必下载日志。

## 与初代相比的取舍

1. **移除 KSP 代码生成**：Mochi 0.3.0 需要 Kotlin 2.3 工具链，KSP 版本矩阵与之一同升级风险高；supplier 改为每个插件手写一个 6 行的 `XxxPluginSupplier`，`PluginCatalog` 仍是显式清单，内核与 Plugin API 未变。
2. **不再依赖 material3**：主题与组件全部来自 Mochi，避免两套主题共存。
3. **插件从 2 个扩到 4 个**：原 `plugins/todo`、`plugins/sample` 删除，由 `tasks` / `calendar` / `growth` / `journal` 取代。
4. **数据库仍是 SQLiteOpenHelper**：保留 `PluginDatabaseProvider` / `DatabaseHandle` 抽象，换 Room 时插件侧接口不变。
5. **架构守护改为流水线检查**：不再有 `verifyArchitecture` Gradle 任务（`tooling:plugin-processor` 已移除），分层约束放进 Actions 的 `Architecture constraints` 步骤，见上一节。
6. **1.2.0 重做界面逻辑**：跨插件契约从"任务标题字符串"换成 `source:id`；四个 tab 不再各算一遍"今天"，完成率只留一处；编辑器从底部面板改成整页；分类/标签/关联任务从自由文本换成结构化选择器；提醒、重复、习惯频次、目标状态从写死改为可配；重复任务的完成记录不再被覆盖；失败文案去掉日志措辞；底栏数量不符与设置页的假开关一并清理。

## 新增一个页面插件

1. `settings.gradle.kts` 里 `include(":plugins:xxx")`；
2. 复制 `plugins/journal/build.gradle.kts`；
3. `app/build.gradle.kts` 加 `implementation(project(":plugins:xxx"))`；
4. 写 `@Plugin` 类 + `PluginSupplier`，在 `PluginCatalog` 加一行；
5. 推送，云端构建。

内核代码不需要改动（`order` 决定底栏位置，`pinned = true` 表示不允许在设置里停用）。

## 许可

- 本项目：见仓库设置
- mochi-compose：Apache-2.0
- Fluent UI System Icons：MIT
