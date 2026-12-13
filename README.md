# Dayform

Dayform 的 Android 客户端。

> **当前状态：仓库初始化阶段。**
> 本仓库目前只包含云端构建配置，尚未提交应用源码。内核、组件库与技术栈将在源码导入后依据实际内容补全，不做任何推测性描述。

- **Application ID**：`com.github.daibiaochen6blip.dayform`
- **默认分支**：`main`
- **构建方式**：本地编辑 + GitHub Actions 云端编译（本机不执行完整 Android 构建）

## 技术栈

以仓库内实际代码为准，导入后在此补全：

| 项目 | 内容 |
| --- | --- |
| 语言 | 待源码确认 |
| UI 框架 | 待源码确认 |
| 构建系统 | Gradle Wrapper（版本以 `gradle/wrapper/gradle-wrapper.properties` 为准） |
| AGP / Kotlin | 待源码确认 |
| minSdk / targetSdk / compileSdk | 待源码确认 |

## 内核来源

待源码确认。项目为**已有内核 + 组件库**的接管项目，内核与组件库均保持原样，不做替换或迁移。

## 组件库来源

待源码确认。

## 本地开发

本机配置较低（Windows 11 / i3 / 4GB RAM），因此本地**只做编辑与轻量检查**：

```bash
git clone https://github.com/daibiaochen6-blip/dayform.git
cd dayform

# 轻量验证（不触发完整编译）
git status
```

本地不要执行 `./gradlew assembleDebug`，完整编译全部交给云端。

## 云端构建（GitHub Actions）

工作流文件：`.github/workflows/android-build.yml`

- 触发条件：`push`（任意分支）、`pull_request`、手动 `workflow_dispatch`
- 运行环境：`ubuntu-latest`
- 流程：JDK 17 → Android SDK → Gradle Wrapper 校验 → `./gradlew assembleDebug` → 上传 APK
- 构建产物名：`dayform-debug-apk`

### 获取 APK

1. 打开仓库 **Actions** 页签。
2. 选择最近一次成功的 `Android Build` 运行。
3. 在页面底部 **Artifacts** 区域下载 `dayform-debug-apk`。
4. 解压得到 `app-debug.apk`，安装到设备。

> Artifact 保留 30 天。构建失败时会上传 `dayform-build-logs` 便于排查。

### 手动触发

Actions → Android Build → **Run workflow** → 选择分支 → Run。

## 目录结构

```
.github/workflows/android-build.yml   # 云端 APK 构建
README.md
```

## 相关约定

- 不伪造 `gradlew`、`gradlew.bat` 或 Gradle Wrapper JAR。
- 不删除依赖、不通过关闭核心功能让构建通过。
- 不擅自调整 SDK 版本或 `applicationId`。
- 不修改与云端构建无关的业务代码。
