# PickSpark · AI 绘画提示词工作台（Android）

> 自 v1.4.0 起，应用名由「提示词工作台（Prompt Workbench Android）」更名为 **PickSpark**，包名仍为 `com.promptworkbench.app`，可直接覆盖安装旧版。

[Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench) 的 Android 移植版：把 AI 绘画用的提示词选词、组装、生成、复制流程搬到手机上，**纯离线词库 + 可选的 OpenAI 兼容 API 润色/扩写 + Civitai 每日一图 + 标签预览图**。界面默认使用类 iOS 的「苹果风格」，可在设置中切换为「液态玻璃」主题，并支持浅色 / 深色 / 跟随系统，竖屏使用。

> 个人自用移植：去掉了原项目的本地模型生图、Ollama 本地扩写与 WD14 图反推；单词生成、格式化、NSFW 判定等规则层由 Python 逐函数移植为 JS，并与原版输出逐字段对拍一致。

<p align="center">
  <img src="docs/screenshots/library.png" width="23%" alt="词库浏览（PickSpark 苹果风格浅色）" />
  <img src="docs/screenshots/daily.png" width="23%" alt="每日一图" />
  <img src="docs/screenshots/theme-liquid-dark.png" width="23%" alt="液态玻璃深色" />
  <img src="docs/screenshots/pref.png" width="23%" alt="首次启动选择模型" />
</p>

## ✨ 功能

- **离线词库**：18,296 条中文/英文标签，分类浏览（角色 / 外形 / 服装 / 动作 / 道具 / 场景 / 其他）、中文/英文/分类名搜索、★ 收藏。
- **颜色归组（160 组）**：词库中「颜色修饰词 + 物品」的标签按去掉颜色后的对象归为一组（如 black / red / blue · pantyhose →「连裤袜」），普通列表只显示组名与配色数，点击后弹出**单选**选色面板：
  - 12 个基础色 + 该物品在词库中已有的扩展色（酒红、藏青、香槟金等）；
  - 词库没有的「颜色 + 物品」组合会**动态合成**出可用标签（如青色连裤袜 → `aqua_pantyhose`、灰色水手服 → `grey_serafuku`、红色T恤 → `red_t-shirt`），生成时自动补全中文名与分类；
  - 再次点选已选颜色即取消；没有基础颜色的虚拟组（水手服、旗袍、睡裙、护士服、头饰…）同样可用；
  - 未被归组的普通服装 / 道具标签（如 T恤、湿透的衬衫）点击后也可选色或直接使用「原标签」；
  - 动作、表情、角色、画质、花纹类标签不参与归组。
- **发色 / 瞳色**：不设独立入口。点击发型（如 `short_hair`）弹出 109 色发色板，点击非颜色类眼睛（如 `tsurime` 吊眼）弹出 30 色瞳色板——先选样式再选颜色，输出同时包含样式与颜色（`short_hair, blue_hair`、`tsurime, blue_eyes`），且发色 / 瞳色全局单选；「不加发色 / 不加瞳色」只保留样式。
- **首次启动偏好**：第一次打开会弹出模型多选（MOSS / WAI / Pony / Animagine / Krea2），结果页只显示所选模型的提示词；之后可在设置里随时修改（至少保留一个）。
- **双主题 + 深色**：设置中切换「苹果风格 / 液态玻璃」（CSS 近似的半透明磨砂、光斑与高光描边），显示模式支持跟随系统 / 浅色 / 深色。
- **结果呈现可调**：设置里可开关「显示负向提示词」、「复制全部」范围（仅所选模型 / 全部 5 套）。
- **NSFW 分离**：词库的「显示 NSFW 标签」在设置里，开启前会弹出确认；生成用的「NSFW 模式」仍在已选页的生成设置中，两者相互独立。
- **角色作品目录**：3,000+ 位角色按 356 部作品归类，按 **游戏 / 动漫 / 虚拟主播 / 原创与其他** 分节展示；每部作品卡片显示角色数与代表角色，点入后是该作品的角色列表，可返回目录或在作品内搜索。自定义角色按填写的「作品」字段归入。
- **提示词生成**：已选角色自动补全外观（发色/瞳色/服装），支持专属标签与全局标签权重（0.1–2.0）、选择密度、负向与润色方式，一键生成 10 个输出块：MOSS 中文 / WAI / Pony / Animagine / Krea2 及各自负向，逐块复制或复制全部。
- **草稿**：自然语言拆成标签、MOSS 草稿生成、最近 30 条历史。
- **画风库**：50 张画风预览图，点击即切换全局画风标签。
- **每日一图（v1.3.0）**：底部新增「每日」页签，从 Civitai 公开接口按**设置里勾选的常用模型**筛选（MOSS → `MOSS Image`、WAI → `Illustrious / NoobAI`、Pony → `Pony`、Animagine → `Anima`、Krea2 → `Krea 2 / Krea 2 Turbo`），每天按日期固定一张、可点「换一张」在当前候选池切换，提示词与参数标在图片正下方并可一键复制；图片缓存到本机，断网时展示上次缓存。设置里可填 Civitai API 密钥（可选，放宽到 Soft 级并提高限额）、开关每日定时本机通知并设置推送时间。
- **标签预览图（v1.3.0）**：每个标签行（含颜色组行）右侧有预览按钮，点击后该行向下展开一张 Safebooru 图片，后面的标签自动下移；再点一次收起。展开区可「换一张」并在最多 24 张候选中切换，显示来源与序号。图片按需联网加载，保存在本机 IndexedDB（最多 120 张 / 300 个标签候选，超出自动淘汰），设置里可开关缓存、查看缓存体积并一键清理。
- **联网检查与离线降级（v1.4.0）**：启动时主动探测外网是否可达；未联网时底部「每日」页签调暗并带「离线」标记、点击不进入，联网后自动恢复；浏览每日板块时断网会自动退回词库并提示。
- **启动检查更新（v1.4.0）**：每次启动查询 GitHub Releases（设置里可关闭）；发现新版本时在词库页顶部显示提示条，可查看更新说明并跳转下载，同一版本可忽略。设置 → 关于里也可手动检查更新。
- **关于（v1.4.0）**：设置里新增「关于 PickSpark」入口，展示应用图标、介绍、GitHub 仓库地址（可复制）、版本发布页、原项目与版本信息。
- **页面过渡与滚动联动（v1.3.0）**：页签按方向滑入、作品目录进出、弹层进出、结果交错淡入、空状态淡入；顶栏固定顶端，下滑隐藏、上滑重现；搜索区随之上移并在顶端吸顶；顶栏 / 搜索区 / 底栏仅在下方有内容经过时启用毛玻璃模糊。遵守 `prefers-reduced-motion`，低端机自动降级。
- **应用背景**（设置内）：自定义背景图（本地选图，自动压缩为最长边 1440px 的 JPEG 仅存本机）、显示范围（缩放 100%–260%、水平/垂直位置）、模糊 0–30px、压暗 0–85%，实时预览并持久化。
- **可选的 API 接入**：顶栏状态丸（未配置 / 已配置 / 已连接 / 异常）进入，DeepSeek 或任意 OpenAI 兼容接口，用于结果页 AI 润色与草稿 AI 扩写；不填 Key 也能使用全部本地功能。

| 每日一图 | 关于 PickSpark | 更新提示 | 断网时的每日页签 |
| --- | --- | --- | --- |
| ![](docs/screenshots/daily.png) | ![](docs/screenshots/about.png) | ![](docs/screenshots/update-banner.png) | ![](docs/screenshots/offline-tab.png) |

| 颜色组选色 | 发色色板 | 结果页 | 苹果风格深色 |
| --- | --- | --- | --- |
| ![](docs/screenshots/dress-picker.png) | ![](docs/screenshots/color-picker.png) | ![](docs/screenshots/results.png) | ![](docs/screenshots/theme-apple-dark.png) |

| 作品角色目录 | 角色列表 | 设置（含背景图） | 液态玻璃浅色 |
| --- | --- | --- | --- |
| ![](docs/screenshots/series-directory.png) | ![](docs/screenshots/series-detail.png) | ![](docs/screenshots/settings.png) | ![](docs/screenshots/theme-liquid-light.png) |

## 📱 安装

从 [Releases](https://github.com/DEFAULT045/pickspark-android/releases) 下载 `PickSpark-v1.4.0-arm64-debug.apk`（约 10 MB）：

- 包名 `com.promptworkbench.app`，versionName 1.4.0（versionCode 5），minSdk 23（Android 6.0+），targetSdk 35，竖屏锁定
- 权限：`INTERNET`（API / 每日一图 / 预览图 / 更新检查）；本地通知插件合并的通知权限（Android 13+ 运行时授权）与 `SCHEDULE_EXACT_ALARM`（每日推送定时）；无存储 / 定位 / 相机权限
- 纯 Java + 系统 WebView，无原生 `.so`，64 位手机原生运行
- debug 签名，覆盖安装旧版可保留数据（应用名变为 PickSpark）
- 历史版本：[v1.2.0](https://github.com/DEFAULT045/pickspark-android/releases/tag/v1.2.0)、[v1.1.0](https://github.com/DEFAULT045/pickspark-android/releases/tag/v1.1.0)、[v1.0.0](https://github.com/DEFAULT045/pickspark-android/releases/tag/v1.0.0)

### v1.4.0 更新要点

- 应用更名 **PickSpark**，图标 / 启动图 / 关于页同步更新
- 启动自动探测联网：断网时「每日」板块调暗禁用并显示「离线」，联网后自动恢复
- 启动检查 GitHub 更新（设置可开关）：新版本顶部提示条 + 更新说明弹层；关于页可手动检查
- 设置新增「关于 PickSpark」：应用介绍、仓库地址与复制、发布页、版本信息
- 合并 v1.3.0 内容：Civitai 每日一图、Safebooru 标签预览图、页面过渡动画与顶栏 / 搜索栏 / 底栏毛玻璃联动

### v1.3.0 更新要点

- 底部新增「每日」页签：按常用模型筛选的 Civitai 每日一图、换一张、图下提示词与参数、本机缓存、每日定时通知、可选 API 密钥
- 标签行按需展开 Safebooru 预览图：换一张、收起、IndexedDB 缓存、缓存开关与清理
- 页签 / 目录 / 弹层 / 结果进出动画；顶栏下滑隐藏、上滑重现；搜索区吸顶；顶栏 / 搜索区 / 底栏按滚动位置启用毛玻璃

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
│  ├─ main.js              界面逻辑（词库/作品目录/颜色归组/已选/草稿/结果/每日/设置/更新/关于）
│  ├─ core.js              提示词规则层（自原版 Python 逐函数移植，未改动）
│  ├─ platform.js          Capacitor 存储 / 剪贴板 / HTTP / 通知 / 联网探测封装
│  ├─ daily.js             Civitai 每日一图：接口、模型过滤、日期选图、复制文案
│  ├─ preview.js           Safebooru 标签预览图：搜索、IndexedDB 缓存与淘汰
│  └─ styles.css           苹果风格 / 液态玻璃双主题样式（浅色 + 深色 tokens）
├─ public/
│  ├─ data/tags_cn.json    离线词库（18,296 条）
│  ├─ data/color_groups.json  颜色归组数据（160 组 / 1,757 变体 / 12 基础色板）
│  ├─ data/series_map.json 角色 → 作品归属表与作品类型
│  ├─ data/chars_*.json    角色外观与补充角色
│  └─ styles/              画风预览图
├─ tests/                  规则层对拍用例与脚本
├─ docs/screenshots/       界面截图
└─ android/                Capacitor Android 工程
```

## 📚 数据来源与致谢

- 原项目：[Overstar66/prompt-workbench](https://github.com/Overstar66/prompt-workbench)（MIT，Copyright (c) 2026 studio2 contributors）——词库、画风图与规则层的来源。
- 颜色归组：由 `tags_cn.json` 中带颜色修饰词的标签离线统计、合并、纠偏生成 `color_groups.json`，不引入外部数据。
- 角色作品归属：基于 [StoryAura/Danbooru-Dataset-csv](https://huggingface.co/datasets/StoryAura/Danbooru-Dataset-csv) 的 `danbooru_character_tags.csv`（MIT）与 [YuChenLiao/dsh-comfyui-workbench](https://github.com/YuChenLiao/dsh-comfyui-workbench) 的 `copyrights.jsonl`（MIT）离线整理、合并纠偏后生成 `series_map.json`，不包含 Danbooru 站点的图片内容。
- 每日一图：来自 [Civitai](https://civitai.com) 公开接口（标题、作者、提示词与参数归原作者所有），按所选模型过滤，仅在本机缓存展示；API 密钥只保存在本机。
- 标签预览图：来自 [Safebooru](https://safebooru.org) 全年龄插画站，仅在点击预览时按需请求并缓存缩略图，仅在本机展示。
- 应用图标与启动图（纸色底 + 朱红圆印「词」）为原创代码绘制；词库与角色版权名称来自 Danbooru 社区公开数据，版权归各原作与权利人所有。

## ⚠️ 免责声明

- 本项目仅供个人学习、研究与自用，与原项目作者及上述数据提供方无隶属关系。
- 词库包含 Danbooru 标签及 NSFW 标记，NSFW 内容默认隐藏；如启用相关显示/生成功能，请自行确认所在地法律法规与使用场景，仅限成年人个人使用。
- 每日一图与标签预览图来自第三方公开站点，内容版权归原作者所有；仅在本机按需拉取，不二次分发。
- API Key、Civitai 密钥与背景图只保存在本机（Android Preferences / localStorage），不会上传到任何第三方（仅在调用你配置的 API 时发送提示词文本；更新检查仅请求 GitHub Releases 公开接口）。

## 📄 许可

[MIT](LICENSE)
