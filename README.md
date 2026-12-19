# 提示词工作台 · 安卓版 v1.0.0（历史存档）

> 本分支 / 标签保存的是 **v1.0.0 初始发布版本** 的源码快照（2026-12-19），仅作版本存档。
> 最新版本请查看 [`main`](https://github.com/DEFAULT045/prompt-workbench-android) 分支与 [ Releases ](https://github.com/DEFAULT045/prompt-workbench-android/releases)。

这是 [Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench) 的首个 Android 移植版本：Capacitor 7 + 原生 JS，Riso 印刷杂志风界面，竖屏，纯离线词库 + 可选 OpenAI 兼容 API。

## v1.0.0 包含的功能

- 离线词库浏览、分类与搜索（中文 / English）、★ 收藏、NSFW 显示开关
- 50 张画风预览图（点击切换全局画风标签）
- 已选角色外观自动补全、专属标签、全局权重、密度 / 负向 / 润色方式
- 五套提示词与负向规则（MOSS 中文 / WAI / Pony / Animagine / Krea2），逐块或全部复制
- 草稿：自然语言拆标签、MOSS 草稿、最近 30 条历史
- API 接入（DeepSeek / OpenAI 兼容）用于结果 AI 润色与草稿 AI 扩写；右上角设置按钮打开「设置与 API」

## 与后续 v1.1.0 的差异

v1.1.0 新增：角色作品目录（按游戏 / 动漫 / 虚拟主播 / 原创与其他归类 356 部作品）、发色 / 瞳色折叠颜色分组、右上角常规设置（自定义应用背景图与显示范围 / 模糊 / 压暗）。v1.0.0 中角色仍是普通标签列表，颜色标签逐条显示，右上角齿轮即 API 设置。

## 安装与构建

v1.0.0 的 APK 见 [v1.0.0 Release](https://github.com/DEFAULT045/prompt-workbench-android/releases/tag/v1.0.0)。该附件由本源码快照重新构建（versionCode 1 / versionName 1.0，debug 签名，arm64-v8a 声明，仅 `INTERNET` 权限）。

```bash
npm install
npm test
npm run build
npx cap sync android
cd android
JAVA_HOME=/path/to/jdk21 ANDROID_HOME=/path/to/android-sdk ./gradlew assembleDebug
```

## 许可

[MIT](LICENSE) · 基于 [Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench)（Copyright (c) 2026 studio2 contributors）
