# 提示词工作台 · 安卓版（Prompt Workbench Android）

[Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench) 的 Android 移植版：把 AI 绘画用的提示词选词、组装、生成、复制流程搬到手机上，**纯离线词库 + 可选的 OpenAI 兼容 API 润色/扩写**，界面按 Riso 印刷杂志风全部重新设计，竖屏使用。

> 个人自用移植：去掉了原项目的本地模型生图、Ollama 本地扩写与 WD14 图反推；单词生成、格式化、NSFW 判定等规则层由 Python 逐函数移植为 JS，并与原版输出逐字段对拍一致。

<p align="center">
  <img src="docs/screenshots/library.png" width="23%" alt="词库浏览" />
  <img src="docs/screenshots/series-directory.png" width="23%" alt="角色作品目录" />
  <img src="docs/screenshots/color-picker.png" width="23%" alt="颜色分组选择" />
  <img src="docs/screenshots/settings.png" width="23%" alt="外观设置" />
</p>

## ✨ 功能

- **离线词库**：18,250 条中文/英文标签，分类浏览（角色 / 外形 / 服装 / 动作 / 道具 / 场景 / 其他）、中文/英文/作品名搜索、★ 收藏、NSFW 显示开关。
- **角色作品目录**：3,000+ 位角色按 356 部作品归类，按 **游戏 / 动漫 / 虚拟主播 / 原创与其他** 分节展示；每部作品卡片显示角色数与代表角色，点入后是该作品的角色列表，可返回目录或在作品内搜索。自定义角色按填写的「作品」字段归入。
- **颜色分组折叠选择**：发色（109 种）与瞳色（11 种）收进可展开的颜色分组，点开显示色块网格，**点一下选中、再点一下取消**，已选颜色计入全局标签；搜索颜色名时自动展开并过滤。
- **提示词生成**：已选角色自动补全外观（发色/瞳色/服装），支持专属标签与全局标签权重（0.1–2.0）、选择密度、负向与润色方式，一键生成 10 个输出块：MOSS 中文 / WAI / Pony / Animagine / Krea2 及各自负向，逐块复制或复制全部。
- **草稿**：自然语言拆成标签、MOSS 草稿生成、最近 30 条历史。
- **画风库**：50 张画风预览图，点击即切换全局画风标签。
- **应用外观**：右上角齿轮打开常规设置——自定义背景图（本地选图，自动压缩为最长边 1440px 的 JPEG 仅存本机）、显示范围（缩放 100%–260%、水平/垂直位置）、模糊 0–30px、压暗 0–85%，实时预览并持久化。
- **可选的 API 接入**：顶栏状态丸（未配置 / 已配置 / 已连接 / 异常）进入，DeepSeek 或任意 OpenAI 兼容接口，用于结果页 AI 润色与草稿 AI 扩写；不填 Key 也能使用全部本地功能。

| 作品角色列表 | 颜色分组折叠 | 背景效果 |
| --- | --- | --- |
| ![](docs/screenshots/series-detail.png) | ![](docs/screenshots/color-groups.png) | ![](docs/screenshots/background.png) |

## 📱 安装

从 [Releases](https://github.com/DEFAULT045/prompt-workbench-android/releases) 下载 `prompt-workbench-v1.1.0-arm64-debug.apk`（约 11 MB）：

- 包名 `com.promptworkbench.app`，versionName 1.1.0，minSdk 23（Android 6.0+），targetSdk 35，竖屏锁定
- 仅申请 `INTERNET` 权限（调用 API 用），无存储 / 定位 / 相机权限
- 纯 Java + 系统 WebView，无原生 `.so`，64 位手机原生运行
- debug 签名，覆盖安装旧版可保留数据
- 历史版本：[v1.0.0](https://github.com/DEFAULT045/prompt-workbench-android/releases/tag/v1.0.0)（初始版本：无作品目录、颜色分组与背景设置，右上角为「设置与 API」；源码见 `v1.0.0` 标签）

## 🛠️ 从源码构建

需要 Node.js ≥ 22、JDK 21、Android SDK（platform 35 与 build-tools 35.0.0）。

```bash
npm install
npm test                 # 规则层对拍：ALL MATCH / FUZZ ALL MATCH
npm run build            # 打包 Web 资源到 dist/
npx cap sync android     # 同步到 Android 工程
cd android
JAVA_HOME=/path/to/jdk21 ANDROID_HOME=/path/to/android-sdk ./gradlew assembleDebug
# 产物：android/app/build/outputs/apk/debug/app-debug.apk
```

开发时可直接 `npm run dev` 在浏览器中预览（数据与脚本均为纯静态资源）。

## 📁 目录结构

```
├─ index.html              页面骨架
├─ src/
│  ├─ main.js              界面逻辑（词库/作品目录/颜色分组/已选/草稿/结果/设置）
│  ├─ core.js              提示词规则层（自原版 Python 逐函数移植）
│  ├─ platform.js          Capacitor 存储 / 剪贴板 / API 请求封装
│  └─ styles.css           Riso 印刷风样式
├─ public/
│  ├─ data/tags_cn.json    离线词库（18,250 条）
│  ├─ data/series_map.json 角色 → 作品归属表与作品类型
│  ├─ data/chars_*.json    角色外观与补充角色
│  └─ styles/              画风预览图
├─ tests/                  规则层对拍用例与脚本
├─ docs/screenshots/       界面截图
└─ android/                Capacitor Android 工程
```

## 📚 数据来源与致谢

- 原项目：[Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench)（MIT，Copyright (c) 2026 studio2 contributors）——词库、画风图与规则层的来源。
- 角色作品归属：基于 [StoryAura/Danbooru-Dataset-csv](https://huggingface.co/datasets/StoryAura/Danbooru-Dataset-csv) 的 `danbooru_character_tags.csv`（MIT）与 [YuChenLiao/dsh-comfyui-workbench](https://github.com/YuChenLiao/dsh-comfyui-workbench) 的 `copyrights.jsonl`（MIT）离线整理、合并纠偏后生成 `series_map.json`，不包含 Danbooru 站点的图片内容。
- 标签与角色版权名称来自 Danbooru 社区公开数据，版权归各原作与权利人所有。

## ⚠️ 免责声明

- 本项目仅供个人学习、研究与自用，与原项目作者及上述数据提供方无隶属关系。
- 词库包含 Danbooru 标签及 NSFW 标记，NSFW 内容默认隐藏；如启用相关显示/生成功能，请自行确认所在地法律法规与使用场景，仅限成年人个人使用。
- API Key 与背景图只保存在本机（Android Preferences / localStorage），不会上传到任何第三方（仅在调用你配置的 API 时发送提示词文本）。

## 📄 许可

[MIT](LICENSE)
