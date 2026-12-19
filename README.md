# PickSpark · AI 绘画提示词工作台（Android 原生版）

[Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench) 的 Android 移植版，使用 **Kotlin + Jetpack Compose** 原生实现：离线词库选词、颜色归组、提示词组装与生成、一键复制、草稿拆标签与 AI 扩写、Civitai 每日一图、Safebooru 标签预览图。纯本机运行，无账号、无云端同步。

当前版本：**v1.0.0 正式版** · 包名 `com.pickspark.app`

> **版本号说明**：从本版本起重新计数，作为首个正式版 **1.0.0**。此前的所有版本（旧架构 v1.0.0–v1.4.0，以及迁移测试版 v1.5.0 / v1.6.x-compose）均为**测试版**，已归档在 [Releases](https://github.com/DEFAULT045/pickspark-android/releases) 并标记为 Pre-release。

<p align="center">
  <img src="https://raw.githubusercontent.com/DEFAULT045/pickspark-android/main/docs/icon-preview.png" width="180" alt="PickSpark 图标" />
</p>

## ✨ 功能

- **离线词库**：18,296 条中英文标签，按角色 / 外形 / 服装 / 动作 / 道具 / 场景 / 其他分类浏览，支持中文、英文、分类名搜索与 ★ 收藏。
- **颜色归组（160 组）**：颜色 + 物品自动归组，提供基础色与扩展色面板，并可为词库中没有的组合动态合成标签（如 `aqua_pantyhose`）；发色 / 瞳色同样通过色板选择。
- **角色作品目录**：3,030 位角色按 356 部作品归类，分游戏 / 动漫 / 虚拟主播 / 原创与其他；支持自定义角色。
- **提示词生成**：已选角色自动补全外观，支持专属标签、全局权重（0.1–2.0）、密度、负向提示词与润色方式，一次生成 MOSS 中文 / WAI / Pony / Animagine / Krea2 共 10 个输出块，逐块或全部复制。
- **分页浏览**：词库、角色目录与结果列表每页固定 20 条，底部提供上一页 / 下一页与总数显示。
- **草稿与画风**：自然语言拆标签、MOSS 草稿、最近 30 条历史，50 张画风预览图一键套用。
- **每日一图**：按设置里勾选的常用模型过滤 Civitai 公开接口，每天固定一张、可换一张；提示词与参数可复制，支持可选的 API 密钥、每日定时本机通知；断网时调暗并禁用。
- **标签预览图**：标签行可展开查看 Safebooru 预览图、换一张、再点收起；按需加载，缓存可开关与清理。
- **界面与动效**：Jetpack Compose 原生界面，苹果风格浅色 / 深色 / 跟随系统；底部五页签（词库 / 已选 / 结果 / 草稿 / 每日），仅通过底栏切换，切页为淡入淡出 + 虚化；按压反馈、列表交错进场、弹层弹簧动画，遵守系统「减弱动态效果」。
- **应用背景**：本地选图（系统照片选择器，无需存储权限），自动压缩到最长边 1440px，可调缩放、位置、模糊与压暗并实时预览。
- **联网与更新**：启动检测联网，离线时禁用每日板块；启动检查 GitHub Releases 更新（可关闭），「关于」中可手动检查、查看异常日志。
- **可选 API**：兼容 OpenAI 的接口，用于结果页 AI 润色与草稿扩写；不填 Key 也能使用全部本地功能。

## 📱 安装

从 [Releases](https://github.com/DEFAULT045/pickspark-android/releases/latest) 下载 `PickSpark-v1.0.0-安卓.apk`（约 18 MB）：

- 包名 `com.pickspark.app`（新包名，可与旧版 `com.promptworkbench.app` 并存，数据独立）
- versionName 1.0.0 · versionCode 5 · minSdk 24（Android 7.0+）· targetSdk 35 · 竖屏
- 权限：`INTERNET`、`ACCESS_NETWORK_STATE`、`POST_NOTIFICATIONS`（Android 13+ 每日通知）；无存储 / 定位 / 相机权限
- release 构建关闭代码压缩与资源收缩，使用 debug 签名，可直接覆盖安装此前的 `com.pickspark.app` 测试版

## 🛠 构建

需要 JDK 21 与 Android SDK（compileSdk 35）：

```bash
export JAVA_HOME=/path/to/jdk21
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleRelease --no-daemon
```

产物位于 `app/build/outputs/apk/release/app-release.apk`。单元测试（Robolectric，无需模拟器）：

```bash
./gradlew testDebugUnitTest --no-daemon
```

## 📄 许可与来源

- 词库、画风图与规则层来自 [Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench)（MIT）；规则层逐函数移植并与其输出逐字对拍一致。
- 本移植版同样以 MIT 许可发布，见 [LICENSE](LICENSE)。
- 不含原项目的本地模型生图、Ollama 本地扩写与 WD14 图反推。
