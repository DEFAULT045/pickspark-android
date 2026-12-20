# PickSpark · AI 绘画提示词工作台（Android 原生版）

[Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench) 的 Android 移植版，使用 **Kotlin + Jetpack Compose** 原生实现：离线词库选词、颜色归组、提示词组装与生成、一键复制、草稿拆标签与 AI 扩写、Civitai 每日一图、Safebooru 标签预览图。纯本机运行，无账号、无云端同步。

当前版本：**v1.1.1**（正式版） · 包名 `com.pickspark.app`

> **版本号说明**：v1.0.0 起版本号重新计数；此前的旧架构 v1.0.0–v1.4.0 与迁移测试版 v1.5.0 / v1.6.x-compose 均为**测试版**，已归档在 [Releases](https://github.com/DEFAULT045/pickspark-android/releases) 并标记为 Pre-release。

<p align="center">
  <img src="https://raw.githubusercontent.com/DEFAULT045/pickspark-android/main/docs/icon-preview.png" width="180" alt="PickSpark 图标" />
</p>

## 🆕 v1.1.1 更新

- **Lora Manager**：顶栏常规页签显示 LoRA 入口，切到「每日」时改回显示 API 配置状态。
- **首次引导与目录直读**：第一次点击 LoRA 入口先弹出引导窗，说明需要选择 LoRA 文件夹并询问使用的软件——**Nightmare** 会申请「所有文件访问权限」后直接读取 `/storage/emulated/0/Download/Nightmare/models/_loras/`；**选择自己的 LoRA 储存位置** 直接打开系统文件夹选择器。只识别 `.safetensors`，名称取后缀前部分，空文件夹显示「没有 LoRA」并可重新选择。
- **卡片与分组**：两列圆角卡片展示预览、左下角名称与右下角大小；搜索框下方提供 全部 / 画风 / 人物 / 场景 / 道具 / 光影 / 其他 分组筛选（带数量）。
- **单击选中与长按管理**：同一时间只响应一张卡片的按压；按住 0.3 秒识别为长按，蓝条由慢到快从下往上填充 0.5 秒；未满 0.3 秒抬起算单击，卡片变绿并显示对勾表示已选中，再点取消，已选 LoRA 展示在「已选」界面。长按菜单提供：选择/更换预览（系统相册或 Civitai 搜索半屏）、分组、选择触发词、删除此 Lora（确认后连同设备中的源文件一起删除）。
- **触发词全屏页**：点击「选择触发词」后卡片从原位置灵动放大至全屏，列表背景虚化，背景采用 Apple Music 流光（Fluid-Background-Lab-YJ 模式 A）持续缓动；中间输入触发词，下方确认保存，再次进入会回显已保存内容（留空即清除）。有触发词的 LoRA 卡片左上角显示小空心圆标记。
- **生成拼接触发词**：生成提示词时，把所有已选且填写了触发词的 LoRA 触发词按选择顺序放到正向提示词最前面，每个触发词为独立标签并用英文逗号分隔；未填写则跳过，负向提示词不受影响，API 润色后也会重新前置。
- **Civitai 与网络**：离线时 Civitai 来源按钮变灰不可点；搜索异常时半屏显示「目前网络无法连接 Civitai」与重试；所选封面保存到应用私有目录缓存，分组与封面本地持久化。
- **角色行同套判定**：词库角色行改为与 LoRA 卡片一致的 0.3 秒单击 / 长按判定与全局按压锁，防止长按松手误触。
- **界面风格与来源**：Lora Manager 沿用应用自定义背景（不覆盖），界面内部不使用虚化与液态玻璃；关于页、README 与第三方声明新增 Fluid-Background-Lab-YJ 仓库引用。

## 🆕 v1.1.0 更新

- **液态玻璃回归（可选）**：仅在底栏 / 顶栏 / 生成 Dock 等小面积启用真玻璃，默认关闭；开启后顶部与底部分界使用渐进模糊而非硬线，安全模式下自动关闭。
- **启动动画**：2 秒原生入场动画播放完成后再加载内容；所有字母落下后 P 字母小跳回弹，其余字母依次微震约 0.3 秒。设置中可关闭启动动画。
- **设置页重构**：按手机设置样式分为外观 / 提示词 / 内容 / 每日 / 关于等分类二级页面，全部页面切换带推入 / 返回转场，开启减弱动态效果时自动降为淡入淡出。
- **角色双击与长按面板**：词库角色行改为双击才加入已选，消除长按松手误触；长按 1 秒行逐渐变蓝、背景虚化、角色卡片上浮，下方列出该角色生成时自动补全的外观标签（带中文翻译），点选即可切换专属标签 / 全局已选，点模糊处回原位。
- **背景自动配色**：根据应用背景自动适配文字与遮罩颜色，保证对比度。
- **关于与来源**：关于页、README 与第三方声明列出全部来源仓库、框架库与测试依赖。

## ✨ 功能

- **Lora Manager**：本地 `.safetensors` 模型管理器，首次使用带软件引导（Nightmare 目录直读或自选文件夹），支持搜索、分组筛选、单击选中（卡片变绿），长按菜单（封面来源、分组、删除含源文件），封面可从系统相册或 Civitai 搜索结果选择并缓存到应用私有目录；触发词可全屏输入（Apple Music 流光背景），生成提示词时自动前置到正向提示词最前。
- **离线词库**：18,296 条中英文标签，按角色 / 外形 / 服装 / 动作 / 道具 / 场景 / 其他分类浏览，支持中文、英文、分类名搜索与 ★ 收藏；角色行单击切换加入已选，按住 0.3 秒识别长按后蓝条加速填充 0.5 秒展开虚化面板，可点选该角色生成时自动补全的外观标签（已有角色框则固定到角色框，未入框则直接加入全局已选）。
- **颜色归组（160 组）**：颜色 + 物品自动归组，提供基础色与扩展色面板，并可为词库中没有的组合动态合成标签（如 `aqua_pantyhose`）；发色 / 瞳色同样通过色板选择。
- **角色作品目录**：3,030 位角色按 356 部作品归类，分游戏 / 动漫 / 虚拟主播 / 原创与其他；支持自定义角色。
- **提示词生成**：已选角色自动补全外观，支持专属标签、全局权重（0.1–2.0）、密度、负向提示词与润色方式，一次生成 MOSS 中文 / WAI / Pony / Animagine / Krea2 共 10 个输出块，逐块或全部复制。
- **分页浏览**：词库、角色目录与结果列表每页固定 20 条，底部提供上一页 / 下一页与总数显示。
- **草稿与画风**：自然语言拆标签、MOSS 草稿、最近 30 条历史，50 张画风预览图一键套用。
- **每日一图**：按设置里勾选的常用模型过滤 Civitai 公开接口，每天固定一张、可换一张；提示词与参数可复制，支持可选的 API 密钥、每日定时本机通知；断网时调暗并禁用。
- **标签预览图**：标签行可展开查看 Safebooru 预览图、换一张、再点收起；按需加载，缓存可开关与清理。
- **界面与动效**：Jetpack Compose 原生界面，苹果风格浅色 / 深色 / 跟随系统；底部五页签（词库 / 已选 / 结果 / 草稿 / 每日），仅通过底栏切换，切页为淡入淡出 + 虚化；可选液态玻璃（底栏 / 顶栏 / 生成 Dock，默认关闭）配顶部与底部渐进模糊分界；设置页为分类二级结构并带推入 / 返回转场；按压反馈、列表交错进场、弹层弹簧动画、2 秒启动入场动画，遵守系统「减弱动态效果」。
- **应用背景**：本地选图（系统照片选择器，无需存储权限），自动压缩到最长边 1440px，可调缩放、位置、模糊与压暗并实时预览。
- **联网与更新**：启动检测联网，离线时禁用每日板块；启动检查 GitHub Releases 更新（可关闭），「关于」中可手动检查、查看异常日志。
- **可选 API**：兼容 OpenAI 的接口，用于结果页 AI 润色与草稿扩写；不填 Key 也能使用全部本地功能。

## 📱 安装

当前 **v1.1.1** 为正式版，可从 [Releases](https://github.com/DEFAULT045/pickspark-android/releases/latest) 下载 `PickSpark-v1.1.1.apk`（约 18 MB）：

- 包名 `com.pickspark.app`（新包名，可与旧版 `com.promptworkbench.app` 并存，数据独立）
- versionName 1.1.1 · versionCode 15 · minSdk 24（Android 7.0+）· targetSdk 35 · 竖屏
- 权限：`INTERNET`、`ACCESS_NETWORK_STATE`、`POST_NOTIFICATIONS`（Android 13+ 每日通知）；选择 Nightmare 时才会引导授予「所有文件访问权限」以读取其 Download 目录，也可改用系统文件夹选择器，无需该权限
- release 构建关闭代码压缩与资源收缩，使用 debug 签名，可直接覆盖安装此前的 `com.pickspark.app` 版本并保留数据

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
- 液态玻璃（共享图层采样、小面积模糊、渐进模糊分界）与物理动效工具参考 [DEFAULT045/olbyine-music](https://github.com/DEFAULT045/olbyine-music)（AGPL-3.0）；其中透镜折射 / 色散 / 高光 AGSL 着色器源自 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（Apache-2.0）。
- 动效曲线与交互规范参考 [emilkowalski/skills](https://github.com/emilkowalski/skills)（MIT）。
- LoRA 触发词全屏页的 Apple Music 流光背景参考 [l-yanjunnn/Fluid-Background-Lab-YJ](https://github.com/l-yanjunnn/Fluid-Background-Lab-YJ) 的模式 A（MIT）。
- 框架与库：[AndroidX / Jetpack Compose](https://github.com/androidx/androidx)（Apache-2.0）、[Kotlin](https://github.com/JetBrains/kotlin)（Apache-2.0）、[kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines)（Apache-2.0）、[kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization)（Apache-2.0）、[Coil](https://github.com/coil-kt/coil)（Apache-2.0）；单元测试使用 [Robolectric](https://github.com/robolectric/robolectric)（MIT）与 [JUnit 4](https://github.com/junit-team/junit4)（EPL-1.0）。
- 本应用以 MIT 许可发布，见 [LICENSE](LICENSE)；第三方组件遵循各自许可，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
- 不含原项目的本地模型生图、Ollama 本地扩写与 WD14 图反推。
