# 第三方组件与来源说明

PickSpark（`DEFAULT045/pickspark-android`）以 MIT 许可发布。以下项目被用作词库 / 规则来源、交互与视觉参考，或作为构建依赖；各组件的版权与许可归其各自作者所有。

## 来源与致谢

- [Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench) — MIT。离线词库、画风图与提示词规则层的来源；规则层逐函数移植并与原版输出逐字对拍一致。
- [DEFAULT045/olbyine-music](https://github.com/DEFAULT045/olbyine-music) — AGPL-3.0。液态玻璃（共享 GraphicsLayer 采样、小面积模糊、渐进模糊分带 `gradualBlur`）、物理动效工具与弹层嵌套滚动保护参考其 `Backdrop.kt` 与动效实现；仅借鉴思路与少量兼容实现，未包含其音频 / 歌词等功能。
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) — Apache-2.0。透镜折射、色散与高光 AGSL 着色器来源（经 olbyine-music 移植路径引入）。
- [emilkowalski/skills](https://github.com/emilkowalski/skills) — MIT。动效曲线、时长与交互设计规范参考。
- [l-yanjunnn/Fluid-Background-Lab-YJ](https://github.com/l-yanjunnn/Fluid-Background-Lab-YJ) — MIT。触发词全屏页的 Apple Music 流光背景参考其模式 A（封面多层旋转、模糊与提饱和的持续缓动用色）。

## 框架与开源库

- [AndroidX / Jetpack Compose](https://github.com/androidx/androidx) — Apache-2.0。界面、状态管理、生命周期与 Activity Compose。
- [Kotlin](https://github.com/JetBrains/kotlin) — Apache-2.0。语言与编译器。
- [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) — Apache-2.0。
- [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) — Apache-2.0。
- [Coil](https://github.com/coil-kt/coil) — Apache-2.0。标签预览图等图片加载与缓存。

## 测试与构建

- [Robolectric](https://github.com/robolectric/robolectric) — MIT。本地单元测试运行环境。
- [JUnit 4](https://github.com/junit-team/junit4) — EPL-1.0。单元测试框架。
- [Gradle](https://github.com/gradle/gradle) — Apache-2.0。构建工具。

## 数据与在线服务

- LoRA 封面搜索使用 Civitai 公开接口；标签预览图来自 Safebooru；版本更新检查使用 GitHub Releases。相关内容与商标归各服务方所有。
- 应用图标与启动图为原创生成；词库与画风图版权归原项目及各权利人所有。
