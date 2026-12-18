# HowToCook TV

离线菜谱 Android TV 应用：把 HowToCook（Anduin2017/HowToCook，Unlicense）的 374 道菜谱做成遥控器可用的 10-foot 界面。
数据、封面全部随 APK 打包，**离线可用**；联网只用于可选的「菜单数据包更新检查」（启动后台检查 + 设置页手动检查，失败静默、离线跳过）。

- 包名 / applicationId：`com.yexingyu.howtocook.tv`
- 版本：`0.3.1`（versionCode 13；v0.3.0 已发布 → **0.3.1 搜索页整改**：删除键盘行尾热门词 chips（键盘区只含按键，热门搜索只在未输入时于上半屏显示一次）、键盘改「阶梯对称式」居中置底（QWERTYUIOP 10 / ASDFGHJKL 9 / ZXCVBNM 7 每行以屏幕中心线为轴居中，功能行居中；几何抽成 `logic/QwertyKeyboard.kt` 的 `QwertyLayout` 纯函数）；0.3.0 已有：W2 内容清洗、分段编号、来源与许可 + `attribution.json` 546 张、估算标注、`AssetGuardrailTest` 护栏、App 自更新「检查应用更新」（update.json → 镜像优先 4 段并行 → 校验 → FileProvider 安装）、封面成品图替换 41 道（origin=web-fix，unknown (web) 63，内置包 `packVersion 4`））
- minSdk 26 / targetSdk 35 / compileSdk 37，Kotlin 17 toolchain
- 视觉方向：**深色暖调**（深炭底 `#17120F` + 灶火橙 `#FF7A2F` 点缀）
- 依赖：leanback 1.2.0、recyclerview 1.4.0、core-ktx 1.13.1、activity-ktx 1.9.3、
  lifecycle-runtime-ktx 2.8.7、coroutines-android 1.9.0、kotlinx-serialization-json 1.7.3、
  glide 4.16.0、junit 4.13.2（全部已在本地 Gradle 缓存中，可离线构建）

## 当前状态（阶段 2b：首版全部功能页面）

| 页面 | Activity | 功能 |
|---|---|---|
| 首页（推荐） | `MainActivity` | 左图标栏（**唯一全局导航**：推荐/分类/收藏/最近/搜索 + 底部设置）+ 顶部品牌 / 搜索入口 /「离线 · 374 道」（不再重复左栏 Tab）；Hero =「今晚吃什么」（深底 pill、菜名、元信息、简介、主 CTA「▶ 开始做饭」、次 CTA「换一道」、16:9 封面/占位）；行 1「继续做饭」（最近观看 + 步骤 x/y + 百分比 + 封底进度条）、行 2「收藏」、行 3「省时菜 · 15 分钟内」；底部提示条右端显示「HowToCook TV · 离线」 |
| 分类 | `CatalogActivity` | 左分类栏（全部 374 + 10 类及计数；全局导航统一在首页左栏，不再有「其他」组）+ 顶部搜索入口；筛选 chip（全部 / 30 分钟内 / 难度 ≤2 / 15 分钟内 / 新手友好）；**4 列连续纵向滚动网格**（RecyclerView + GridLayoutManager，一直往下出新品：焦点到已加载的最后一行自动追加下一批 24 项，到底为止，没有整页切换 / 页码）；页脚「共 N 道」；从详情返回按 uid 恢复焦点；切换分类 / 筛选后回到顶部 |
| 详情 | `DetailActivity` | Hero 封面（960×540 大图或占位）+ 菜名 + 元信息 + 「▶ 开始做饭」+「收藏/已收藏」；两栏：左 320dp（原料/工具/计算原文）、右 512dp（分段操作步骤 + 附加内容），均可 D-pad 滚动 |
| 做饭模式 | `CookActivity` | 备料页勾选 → 一屏一步大字（时间/火候橙色高亮，长步骤降字号可滚动）→ 完成页；计时器（开始/暂停/重置/+1 分钟，多计时并行，到点只提示不跳步）；屏幕常亮；每步进度本地持久化；Back / 退出需确认 |
| 收藏 / 最近 | `CollectionActivity` | **4 列连续纵向滚动网格**（与分类页一致的分批追加，无分页）；最近显示步骤进度/百分比/相对时间；长按 OK 收藏或取消；清空需确认；空态引导；返回按 uid 恢复焦点 |
| 搜索 | `SearchActivity` | **26 键 QWERTY 字母键盘**（下半屏「阶梯对称式」居中置底：QWERTYUIOP(10) / ASDFGHJKL(9) / ZXCVBNM(7) 每行以屏幕中心线为轴水平居中 + 功能行 [空格][删除][清空] 居中，**键盘区只含按键**）+ 上半屏（返回 + 大字输入显示 + 命中数 + 候选行 + 结果列表 / 热门搜索）；输入自动识别**首字母 / 全拼 / 精确**（`hsr` → 红烧肉系列、`hongshaorou` / `红烧肉` 精确排最前、`hongshao` 全拼前缀、`mala` / `Mojito` 英文）；结果行右侧小标「精确 / 首字母 / 全拼 / 菜名 / 别名 / 原料 / 厨具 / 标签」（副标题 = 统一 `约 X 分钟 · 难度 ★★`）；结果连续纵向滚动；热门搜索只在未输入时于上半屏显示一次；无结果空态；无原料推荐区块 |
| 设置 | `SettingsActivity` | 5 分组：**应用信息**（版本 / 菜谱 / 离线使用）、**数据包**（当前数据包 / 内容 + 有外部包时 [回滚到内置数据包]）、**更新**（上次检查时间 + 结果 / 失败原因 + spinner + [检查菜单更新]（进行中禁用，失败变「重试」））、**存储**（收藏·最近计数 + 清空最近观看 / 清空收藏，确认）、**关于与许可**；无开发术语，初始焦点在「检查菜单更新」 |

## 遥控器按键表

> 遥控器只需要 **上下左右 + OK + BACK**：上下左右移动、OK 确认、长按 OK 收藏 / 取消收藏、Back 返回。
> 0.2.2 起所有列表都是连续浏览，不需要任何额外换页键。

| 页面 | 按键 | 行为 |
|---|---|---|
| 全局 | `上下左右` | 在可聚焦控件 / 卡片之间移动（卡片焦点 = 放大 1.05 + 描边 + 光晕） |
| 全局 | `OK` | 确认 / 打开 / 主操作 |
| 全局 | `长按 OK` | 收藏 / 取消收藏（首页行卡片、分类/收藏/最近/搜索的结果卡） |
| 全局 | `BACK` | 返回上一页（做饭模式为确认退出；完成页/首页回首页/退出） |
| 首页 | `左右` | 在当前横滚行内切换卡片；到 Hero 按钮处可切「开始做饭 / 换一道」 |
| 首页 | `上下` | Hero ↔ 各行卡片 ↔ 底部行 |
| 分类 | `上下左右` | 在筛选 chip、左分类栏、4 列连续网格之间移动；**网格内方向键由网格自己接管（0.2.4）**：↑↓ 逐行（目标行先在视口外时只滚 1 行再聚焦），←→ 只在行内（行尾 → 原地停住，不跳到右上搜索 chip）；第一行 ↑ 到当前选中的筛选 chip，chip 上 ←→ 切换、OK 应用并回顶部、↓ 回网格 |
| 分类 | 网格 `下`（到已加载的最后一行继续 `下`） | 自动追加下一批并滚入新行（一直往下出新品，到底后原地停住——不再跳到左栏侧栏，没有页码 / 整页切换） |
| 分类 | 网格最左列 `左` | 回到左分类栏；回网格（侧栏按 →）时按离开前那张卡恢复，不再回退 1–3 行 |
| 详情 | `上下` | 左栏 / 右栏内滚动（到边界时焦点移出该栏） |
| 详情 | `左右` | 开始做饭 ↔ 收藏；左栏 ↔ 右栏 |
| 详情 | `OK` | 开始做饭 / 收藏 / 返回 |
| 做饭 | 步骤区 `左 / 右` | 上一步 / 下一步（最后一步「右」进完成页） |
| 做饭 | 步骤区 `OK` | 下一步 |
| 做饭 | 步骤区 `上 / 下` | 长步骤滚动；短步骤切到计时器 / 上一步下一步按钮 |
| 做饭 | 计时器 chip `OK` | 选中该计时器；再按一次开始 / 暂停 |
| 做饭 | `开始计时` 按钮 `OK` | 当前计时器开始 / 暂停（到点后再按 = 重新开始） |
| 做饭 | `重置` / `+1 分钟` | 当前计时器归零 / 加 1 分钟（计时中同步延长） |
| 做饭 | 底部 `上一步 / 下一步 · 摘要` | 切换步骤（按钮上显示相邻步骤摘要） |
| 做饭 | `BACK` 或顶部「退出做饭」 | 确认弹层（默认焦点「继续做饭」；选「退出」回详情，进度保留在首页「继续做饭」） |
| 做饭完成页 | `方向键 + OK` | 返回首页 / 再做一个（首页换一道）/ 收藏这道菜 |
| 搜索 | `方向键`（键盘区） | 26 键键盘内移动（↑↓ 逐行按列对齐，第三行 Z/X/C → 空格、V/B/N → 删除、M → 清空；←→ 行内移动，行首 / 行尾原地停住）；**最上行 ↑ → 上方结果 / 热门词**；功能行 ↓ 原地停住 |
| 搜索 | `方向键`（上半屏） | 结果列表 ↑↓ 逐条（连续滚动）、最上行 ↑ → 输入区、最后一行 ↓ → 回键盘；热门词 chips 方向键切换、第一行 ↑ → 输入区、最后一行 ↓ → 回键盘 |
| 搜索 | `OK`（键盘） | 输入字母（大写）/ 空格（分隔多词，不产生开头或连续空格）/ 删除 / 清空；`OK`（输入显示条）→ 回键盘继续输入 |
| 搜索 | `OK`（热门词 / 结果） | 热门词直接搜索；结果打开菜谱详情（长按 OK 收藏 / 取消收藏） |
| 搜索 | `BACK` | 焦点在结果 / 热门区 → **回键盘聚焦**；焦点在键盘（或顶栏）→ 退出搜索页返回上一级 |
| 收藏 / 最近 | `上下左右` | 4 列连续网格内移动（同样接管 ↑↓←→：行尾 / 首行 ↑ 原地停住）；`下` 到底自动追加下一批；最左列 `左` 回顶部「返回 / 清空」按钮，回网格按离开前那张卡恢复；没有未加载条目时提示条不再显示「▼ 到底继续加载」 |
| 收藏 / 最近 | 顶部 `清空` `OK` | 确认弹层（默认焦点「取消」） |

## 搜索怎么用（26 键键盘 + 首字母 / 全拼 / 精确）

> 0.2.7 起首页顶部入口与分类页右上入口文案为「**搜索菜名 / 首字母**」；搜索页不再有食材推荐区块，
> 旧的数字键盘输入已整体移除。

- **布局（固定上下两区）**：下半屏 = 26 键 QWERTY 键盘（`QWERTYUIOP` / `ASDFGHJKL` / `ZXCVBNM` + 功能行
  `[空格]` `[删除]` `[清空]`），**阶梯对称式居中置底**：字母三行每行以屏幕中心线为轴水平居中（第 2 行相对第 1 行缩进 35.5、第 3 行再向内 71 设计 dp），功能行居中，整块键盘居中于屏幕底部；
  键盘区**只含按键**（v0.3.1 起删除行尾热门词 chips）。上半屏 = 返回 + 大字输入显示（带光标 `▏`）+ 命中数 + 候选行 + 结果列表 / 热门搜索（热门搜索只在未输入时显示一次）。
  键盘不覆盖上方结果，结果区在键盘上方独立纵向滚动。
- **输入**：字母键输入大写字母（大小写不敏感）；空格分隔多个词（AND 求交，如 `hong shao rou` → 4 道红烧肉）；
  删除逐个删字符；清空清空输入；点在输入框上按 OK 回键盘；热门词 chip 直接填入（含中文，之后按字母键会先清空再输入）。
- **自动识别（无需切换模式）**：
  - 首字母：`hsr` → 简易 / 南派 / 徽派 / 湖南家常红烧肉（4 道，小标「首字母」）；`bstd` → 拔丝土豆；`scjd` → 西红柿炒鸡蛋；
  - 精确（排最前，小标「精确」）：完整菜名 `红烧肉` / `拔丝土豆`、完整全拼 `hongshaorou` / `basitudou`、
    菜名整词结尾（`红烧肉`、`炒鸡蛋`）、全拼整词结尾（`hongshaorou`、`jidan`）；整词结尾要求查询 ≥3 字符；
  - 全拼（小标「全拼」）：前缀 `hongshao`（11 道红烧 *）/ `mala`（麻辣香锅）/ `mapo`（麻婆豆腐）；中段 `hongshao` 也能命中 简易红烧肉 等；
  - 英文菜名：`Mojito` / `mojito` → Mojito莫吉托（小标「菜名」）；`Mojito莫吉托` → 精确；
  - 菜名 / 别名 / 食材 / 厨具 / 标签 / 正文兜底仍可命中（食材只作为搜索结果来源，不再有食材推荐入口）。
- **结果小标**：结果行菜名右侧小胶囊（暖白字 + 深底细描边）=「精确 / 首字母 / 全拼 / 菜名 / 别名 / 食材 / 厨具 / 标签」；
  副标题 = 分类 · 约 N 分钟。
- **焦点 / BACK**：键盘最上行 ↑ → 上方结果 / 热门词（记住上次聚焦项）；结果最上行 ↑ → 输入区；
  结果最后一行 / 热门词最后一行 ↓ → 回键盘；**BACK**：结果 / 热门区 → 回键盘聚焦；键盘上 → 退出搜索页。
- **单测**：`SearchLogicTest` 12 条（键盘布局 A–Z + 空格/删除/清空 29 键、方向键目标与边界、输入缓冲、BACK 区域策略、
  `hsr` / `hongshaorou` / `红烧肉` / `hongshao` / `mala` / `Mojito` / `bstd` 命中与排序、命中方式小标、多词 AND、
  v0.3.1 键盘阶梯对称居中几何（10/9/7 + 功能行、每行中心 = 屏宽/2）与「无 tailChip 残留 / 热门搜索只在上半屏」）。

## 菜单数据包更新（0.2.5 起，0.2.6 增强）

> 只提供「以后可以定期加菜」的能力：**不加新菜、不改当前 374 道菜单与封面**；新增的 2 道测试菜只在
> `app/src/test/resources/pack-fixture/` 单测夹具里，不进 assets、不进 APK、不进正式数据包。

### 1. 远端清单 `pack-manifest.json`

放在 GitHub Release 的**固定 tag `menu-packs`**（`releases/download/menu-packs/pack-manifest.json`；
0.2.7 起不用 `releases/latest`，避免被以后的 App APK Release 抢占）：

```json
{
  "schemaVersion": 1,
  "packId": "menu-pack-cn",
  "packVersion": 3,
  "generatedAt": "2026-12-18T09:32:47+08:00",
  "minAppVersionCode": 1,
  "recipeCount": 374,
  "sources": [
    { "sourceId": "howtocook", "displayName": "HowToCook（程序员做饭指南）",
      "url": "https://github.com/Anduin2017/HowToCook", "author": "HowToCook contributors",
      "license": "Unlicense", "licenseName": "The Unlicense", "licenseUrl": "https://unlicense.org/",
      "recipeCount": 374 }
  ],
  "packUrl": "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/menu-pack.zip",
  "sha256": "9fbcf9539b1603b376112753ab8c7b0251285fb016293a56e25acac4dde663b5",
  "size": 29579993
}
```

- 与调研草案 `pack-manifest.draft.json` 兼容但精简：`schemaVersion` 固定 1、`packVersion` 为递增整数（与包内
  `menu-pack.json` 的 `packVersion` 同口径）、`minAppVersionCode` 为最低 App versionCode；草案里的
  `packName` / `channel` / `generator` / `artifacts` / `compatibility` / `rollback` 等额外字段会被忽略。
- **0.2.6 起整数容错**：外层清单与内层 `menu-pack.json` 里的整数字段（`packVersion` / `schemaVersion` /
  `minAppVersionCode` / `recipeCount` / `minAppVersion` 等）写成数字字符串（如 `"3"`、`" 12 "`）也按 Int 接受；
  非整数文本（`"3.5"` / `"0.0.0-test+1"` / `"abc"` / `true`）仍拒绝（外层「清单解析失败」，内层「menu-pack.json 解析失败」）。
- 检查地址常量（0.2.7 起）：
  `PackUpdateConfig.DEFAULT_MANIFEST_URL = https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json`
  （`PackUpdateConfig.RELEASE_TAG_BASE_URL` 为同目录前缀；构建时 `-Phowtocook.packManifestUrl=https://...` 覆盖
  `BuildConfig.PACK_MANIFEST_URL`，运行期也可改 `PackUpdateConfig.manifestUrl`；**官方构建不得带该属性**）。
- **镜像兜底**（`PackMirrors`，只对 `https://github.com/` 地址派生，镜像地址 = 镜像前缀 + 原地址）：
  候选顺序 = 原地址 → `https://gh-proxy.com/<原URL>` → `https://ghproxy.net/<原URL>` → `https://ghfast.top/<原URL>`。
  2026-12-18 本机（PC）实测 `menu-packs/pack-manifest.json`：github.com 直连 8s 超时；**gh-proxy.com 200（≈1.2s）**；
  **ghproxy.net 200（≈4.3s）**；ghfast.top 域名解析失败（留末尾兜底）。数据包 zip 下载同样先试 manifest 的 `packUrl`，
  失败再逐一到镜像。
- **404 文案**：清单 HTTP 404（Release 尚未发布数据包）→ 设置页 / Toast / 日志统一为「**尚未发布菜单数据包（HTTP 404）**」；
  超时 →「网络请求失败（请求超时）」；明文 / DNS / 连接 / TLS 各自归类；`Log.w(HowToCookPack)` 写 URL + 异常链。
- 更新条件：`schemaVersion == 1 && packVersion > 当前活动包 packVersion && minAppVersionCode <= versionCode`；
  其他情况分别视为 schema 不支持 / 已是最新 / 服务器清单更旧 / 需要更新 App / 字段非法，都不提示。

### 2. 数据包 zip 结构

```text
pack-v3.zip
├── menu-pack.json            # 包内清单（schemaVersion / packId / packVersion / minAppVersion / recipeCount / sources / files / coversRoot）
├── data/recipes.json         # 菜谱（RecipesFile 模型）
├── data/search-index.json    # 搜索索引（SearchIndexFile 模型）
├── data/placeholder.json     # 占位配色（PlaceholderFile 模型）
├── data/tips.json            # 可选（缺省时 tips 为空列表）
├── covers/*.webp             # 卡片封面（480×270）
├── covers/full/*.webp        # 详情大图（960×540）
└── ATTRIBUTION.md            # 来源与许可署名
```

安装时会把 zip 根目录的 `menu-pack.json` 归一写入 `data/menu-pack.json`（`MenuPackRepository` 读这个路径）。

### 3. App 端行为

1. **后台检查（不阻塞进入）**：首页加载完成后再起后台协程，用 `HttpURLConnection` 拉远端清单
   （连接 6s / 读取 12s 超时；主地址 + 所有镜像**合计预算 25s**，超预算即停止尝试剩余线路），失败静默
   （但会 `Log.w` 记每次尝试的 URL / 异常链，tag `HowToCookPack`）；`SharedPreferences`（`howtocook_prefs`）记
   `menu_pack.last_check_at`，**24 小时节流**（手动「检查菜单更新」不受节流限制）；离线（`ConnectivityManager`
   无 INTERNET 能力）直接跳过不报错、不写 last_check_at。权限：`INTERNET` + `ACCESS_NETWORK_STATE`（除此之外不联网）。
   **明文 HTTP**：release 只允许 HTTPS（targetSdk 35 默认策略，`http://` 会被系统拦截）；**debug 构建**
   通过 `app/src/debug/AndroidManifest.xml` 的 `android:usesCleartextTraffic="true"` 放开明文，便于本机 / 内网
   HTTP 联调（`-Phowtocook.packManifestUrl=http://<内网IP>:<端口>/pack-manifest.json`）。
   网络失败原因：404 →「尚未发布菜单数据包（HTTP 404）」；超时 →「请求超时」；明文拦截 / DNS / 连接 / TLS / 其它 HTTP 码
   各自归类（如「网络请求失败（明文 HTTP 被拦截）」「网络请求失败（请求超时）」「网络请求失败（HTTP 500）」
   「下载失败（请求超时）」），写入日志并显示在设置页状态行 / Toast。
2. **非模态提示**：发现新版 → 首页 Hero 上方出现提示条 `发现新菜单数据包 vX（当前 vY）` + 副行
   `共 N 道菜谱 · S 个来源 · 体积` + `[更新]` `[稍后]`；不阻塞首页显示与操作，初始焦点仍在「▶ 开始做饭」；
   「稍后」记 `menu_pack.dismissed_pack_version`（同版本不再提示）。
3. **下载校验切换回滚**：确认后下载 zip 到 `cacheDir/pack-updates/` → 校验 `size` 与 `sha256`（不符即失败）→
   安全解压（防 zip-slip：拒绝绝对路径 / 盘符 / `..` / 越界路径，限制条目数与总字节数）到
   `filesDir/packs/.tmp-*` → 校验 `menu-pack.json`（schemaVersion / packId / packVersion / minAppVersion）、
   `recipeCount` 与实际条数一致、`recipes.json` / `search-index.json` / `placeholder.json` 可解析 →
   移入 `filesDir/packs/<packId>-v<packVersion>/` → 写 `menu_pack.active_pack_id` 并进程内重载仓库 →
   清理旧外部包（保留内置包）。
4. **失败处理**：任一步失败都删半成品、保留原活动包、toast 简短原因（网络类带具体原因，如「下载失败（明文 HTTP 被拦截）」），
   提示条变为 `更新失败：…（可重试）`；完整异常链（如 `UnknownServiceException: CLEARTEXT ...`）与已尝试线路写
   `Log.w`（tag `HowToCookPack`）；所有线路都失败时返回主地址的原因（如「尚未发布菜单数据包（HTTP 404）」
   「网络请求失败（请求超时）」）。
5. **回滚**：设置页 `[回滚到内置包]`（有外部包时显示）→ 确认 → 清 `active_pack_id` + 删全部外部包目录 + 重载仓库；
   外部包损坏（缺文件 / JSON 损坏 / 清单非法）时 `MenuPackRepository.loadActiveRepository` 自动回落内置包，
   `HowToCookApplication` 清 `active_pack_id` 并删除损坏的外部包目录。
6. **设置页**：新增「当前数据包」（packId / 版本 / 内置·外部 / 来源数 / 条数）、「数据包更新」状态行、
   `[检查菜单更新]`（忽略节流立即查一次，提示结果；发现新版弹 `[更新] [稍后]` 确认框）、`[回滚到内置包]`。

### 4. 如何测试 / 使用 / 回滚

- **离线单测**（不联网，0.2.5 新增 33 条 + 0.2.6 新增 9 条 + 0.2.7 更新链路新增 7 条）：`PackUpdateRulesTest`（清单解析 / 拒绝 / 版本比较 /
  24h 节流 / sha256 / 字符串数字 packVersion 容错 / 固定 tag 地址常量）、`PackMirrorsTest`（镜像 URL 派生 / 候选顺序 / 非 GitHub 不派生）、
  `PackNetworkTest`（明文拦截 / 超时 / HTTP 码 / DNS / 连接 / TLS 归类、404 判定与日志摘要、超时常量）、
  `PackZipTest`（解压夹具 + zip-slip 防护）、`PackInstallerTest`（安装 / size·sha 不符 / 条数不符 / JSON 损坏 /
  缺清单 / packId·版本·minApp 不符 / zip-slip / 字符串数字 packVersion）、`PackUpdateFlowTest`（节流、安装切换读外部包、
  稍后、失败保留原包、网络失败具体原因 + 日志、**404 文案、镜像顺序与回退、25s 预算与超时收缩、packUrl 镜像下载与全失败**、
  旧包清理、回滚内置、外部包损坏自动回落）。
  夹具：`app/src/test/resources/pack-fixture/`（+ 生成脚本 `verify/m-pack/make_fixture.py`）。
- **上机手测数据包更新**：官方构建默认查固定 tag `menu-packs`（主地址 + 3 个镜像）；
  本地 / 内网联调用 `-Phowtocook.packManifestUrl=https://.../pack-manifest.json`（或 `http://<内网IP>:<端口>/pack-manifest.json` +
  `:app:assembleDebug`，debug 已放开明文）；**测完务必再用不带该属性的 `:app:assembleDebug`（或 `:app:clean` 后）重建一次，
  保证 `BuildConfig.java` 回到官方 URL**（`verify/2b-026/README-test-apk.md` 标注 `HttpTest.apk` 仅测试用、勿装盒 / 勿分发）；
  启动 App 看首页提示条 → `[更新]` → 观察 `filesDir/packs/<packId>-v<ver>/` 与设置页「当前数据包」变为外部目录；
  `adb shell run-as com.yexingyu.howtocook.tv cat shared_prefs/howtocook_prefs.xml` 可看到
  `menu_pack.active_pack_id` / `menu_pack.last_check_at` / `menu_pack.dismissed_pack_version`；
  `adb logcat -s HowToCookPack` 可看到检查 / 下载失败的具体网络原因、已试线路与安装切换日志。
- **回滚**：设置页 `[回滚到内置包]`；或 `adb shell pm clear com.yexingyu.howtocook.tv`（会清收藏/最近，慎用）。
- **发布侧（参考）**：导出数据包 JSON + 封面 → 打 zip（含 `menu-pack.json`、`data/*.json`、`covers/**`、
  `ATTRIBUTION.md`）→ 算 `sha256` 与 `size` → 写 `pack-manifest.json`（`packVersion` 严格高于内置包 2，
  `packUrl` 指向同一固定 tag）→ 上传到 tag **`menu-packs`** 的 Release（`pack-manifest.json` + `menu-pack.zip`）。

## 0.2.6 小修复包（更新链路体验 + 0.2.4 复验 3 项）

1. **明文 HTTP（debug-only）+ 网络失败原因可诊断**：`app/src/debug/AndroidManifest.xml` 给 debug 构建加
   `android:usesCleartextTraffic="true"`（release 无此配置，仍只走 HTTPS；已核对 debug / release 合并后 manifest）；
   `PackNetworkErrors` 把异常归类成短原因（明文 HTTP 被拦截 / 请求超时 / HTTP 状态码 / 域名解析失败 / 无法连接服务器 /
   HTTPS 握手失败 / 其它），`PackUpdateCoordinator` 通过 `log` 回调把完整异常链写 `Log.w`（tag `HowToCookPack`），
   并把短原因带进提示文案：「检查失败：网络请求失败（明文 HTTP 被拦截）」「下载失败（请求超时）」。
2. **`packVersion` 字符串数字容错**：`FlexibleIntSerializer` 用于外层 `pack-manifest.json` 与内层 `menu-pack.json` 的整数字段，
   `"3"` / `" 12 "` 按 Int 接受；`"3.5"` / `"0.0.0-test+1"` / `"abc"` / `true` 等非法写法仍拒绝（工具链 O 会统一为 Int，此处仅容错）。
3. **「稍后」可关**：首页提示条 `[稍后]` 关闭提示并记 `menu_pack.dismissed_pack_version`（同版本不再提示，重启后仍生效）；
   设置页更新弹层已有 `稍后` / BACK，不变。
4. **markdown 链接 / 图片清洗（不改原始数据）**：`StepHighlighter.cleanLinks` 把 `[文字](链接)` 渲染为「文字」
   （如备料清单的 `[温泉蛋](../../breakfast/温泉蛋/温泉蛋.md)` → `温泉蛋`）；`![说明](路径)` 说明已在前文
   （`泡发好的海参![海参](./海参.jpeg)`）或为空时去掉，否则用「说明」（`![虎皮青椒](./虎皮青椒.jpg)` → `虎皮青椒`）。
   备料页（`CookActivity.collectPrepItems`）、详情原料 / 工具 / 计算 / 附加内容（`DetailActivity` → `stripMarkdown`）、
   步骤与做饭模式（`StepSpans` → `StepHighlighter.spans`，先清洗链接再做强调 / 关键词切段）全部生效；
   全量 374 道数据 140 段含 `](` 的文本清洗后 0 残留（单测固化）。
5. **首页「换一道」滚回顶部**：`MainActivity.scrollHeroToTop()` 在「换一道」与完成页「再做一个」后把首页 `ScrollView`
   滚回 `(0, 0)`，新菜名 / 封面完整可见（焦点仍在「换一道」）。
6. **首页底部 ↓ 不跳左栏**：最后一行「省时菜」的卡片（`rowCard` / `guideCard`）消费边界 `KEYCODE_DPAD_DOWN`，
   到底后焦点原地停住，不再落到左栏「设置」（与 0.2.4 分类 / 收藏 / 最近网格的边界处理一致）。

## 0.2.7 搜索页改版（26 键 QWERTY 键盘 + 首字母 / 全拼 / 精确搜索，去食材推荐区块）

1. **26 键 QWERTY 键盘**：`logic/QwertyKeyboard.kt` 纯布局（`QWERTYUIOP` / `ASDFGHJKL` / `ZXCVBNM` + 功能行
   `[空格]` `[删除]` `[清空]`，A–Z 各一次共 29 键）+ 方向键目标纯函数；旧的数字键盘逻辑文件删除、
   数字键与旧键位文案 / 布局全部移除（`app/src/main/java`、`res`、`test` 对旧键盘关键词 grep = 0 命中；
   数据文件 `search-index.json` 原样保留未改，模型不再读旧字段）。
2. **固定上下两区（不遮挡、布局稳定）**：下半屏 = 键盘（4 行 × 46 设计 dp，行宽 864 设计 dp 内容宽横向铺满，
   1920×1080 下约从 y≈626px 到 y≈1024px）；上半屏 weight=1 = 顶栏（返回 + 大字输入显示 17 设计 sp + 命中数）+
   候选行 + 结果列表（连续纵向滚动）/ 热门搜索。
3. **空位利用**（**v0.3.1 已删除，见「0.3.1 搜索页整改」**）：键盘每行行尾空位放热门搜索词 chips（12 个热门词按 2 / 3 / 4 / 3 铺进 4 行行尾：`西红柿炒鸡蛋`、
   `可乐鸡翅`、`宫保鸡丁`、`麻婆豆腐`、`蛋炒饭`、`清蒸鲈鱼`、`酸辣土豆丝`、`扬州炒饭`、`糖拌西红柿`、`红烧肉`、
   `西红柿鸡蛋汤`、`可乐桶`）；无输入时上半屏同时展示「热门搜索」chips 与用法提示。
4. **去掉食材推荐区块**：`SearchActivity` 不再有食材推荐区块与相关文案；首页顶部搜索入口与分类页右上搜索 chip
   文案统一改为「**搜索菜名 / 首字母**」（不再提「食材」）；数据层食材匹配仍保留（结果小标可写「食材」）。
5. **搜索自动识别（无需切模式）**：`RecipeRepository.search` 重写打分——
   - 精确 `MatchField.EXACT`（排最前）：完整菜名（`拔丝土豆`）、完整全拼（`basitudou`）、菜名整词结尾（`红烧肉`）、
     全拼整词结尾（`hongshaorou`）；整词结尾要求查询 ≥3 字符（`EXACT_SUFFIX_MIN`）；
   - 首字母：`hsr` → 简易 / 南派 / 徽派 / 湖南家常红烧肉 4 道（全等 > 前缀 > 整词结尾 > 中段）；`bstd` → 拔丝土豆；
   - 全拼：前缀 `hongshao`（11 道红烧 *）/ `mala` / `mapo`，中段 `hongshao` 也能命中简易红烧肉；
   - 英文：`Mojito` / `mojito` → Mojito莫吉托（菜名）、`Mojito莫吉托` → 精确；
   - 结果行菜名右侧小标 =「精确 / 首字母 / 全拼 / 菜名 / 别名 / 食材 / 厨具 / 标签 / 内容」（暖白字 + 深底细描边，无橙色填充）；
   - 多词用空格分隔（AND 求交，如 `hong shao rou` → 4 道红烧肉）。
   - 搜索打分里旧的数字键盘映射字段与对应 `MatchField` 项全部删除（`search-index.json` 数据原样保留、模型不再读取）。
6. **焦点 / BACK**：键盘内 ↑↓ 逐行按列对齐（第三行 Z/X/C→空格、V/B/N→删除、M→清空）、←→ 行内、行尾 → 进该行
   热门词 chips；**最上行 ↑ → 上方结果 / 热门词**（记住上次聚焦项）；结果最上行 ↑ → 输入区（`OK` 回键盘）；
   结果最后一行 / 热门词最后一行 ↓ → 回键盘；**BACK**：焦点在结果 / 热门区 → 回键盘聚焦；焦点在键盘 → 退出搜索页
   （`SearchBackPolicy` 纯函数，单测覆盖）。焦点态 = 唯一 ring 外环 + 放大，暖白字，无橙底。
7. **单测**：`SearchLogicTest` 6 → **10 条**（键盘 29 键集合 / 方向键目标与行边界 / 输入缓冲空格与删除规则 / BACK 策略 /
   首字母 `hsr`·`bstd`·`scjd` / 精确 `hongshaorou`·`红烧肉`·`拔丝土豆`·`basitudou`·`xihongshichaojidan` /
   全拼 `hongshao`·`mala`·`mapo` / 英文 `Mojito` / 多词 AND 大小写 / 命中方式小标）；`RecipeRepositoryTest` 同步更新
   `searchMatchesInitialsPinyinExactAndAliases` 与 `pinyin` 字段断言；总计 **120 条**全绿。

## 0.2.7 补充：检查更新 404 / 超时修复（固定 tag `menu-packs` + 镜像兜底 + 友好文案）

1. **官方固定 tag 地址**：`PACK_MANIFEST_URL` 默认 = `https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json`
   （不再用 `releases/latest`——会被以后的 App APK Release 抢占；`PackUpdateConfig.RELEASE_TAG_BASE_URL` 为同目录前缀）；
   `-Phowtocook.packManifestUrl=...` 覆盖能力保留（测试 / 内网联调）。已发布 tag `menu-packs` 资产：`pack-manifest.json`
   （1,579 B，packVersion 3 / packId `menu-pack-cn` / recipeCount 374 / sha256 `9fbcf953…63b5`）与 `menu-pack.zip`（29,579,993 B）。
2. **镜像兜底（`PackMirrors`）**：只对 `https://github.com/` 地址派生（镜像地址 = 镜像前缀 + 原地址）；
   候选顺序 = 原地址 → `https://gh-proxy.com/<原URL>` → `https://ghproxy.net/<原URL>` → `https://ghfast.top/<原URL>`
   （2026-12-18 本机 PC 实测：github 直连 8s 超时；**gh-proxy.com 200 ≈1.2s**；**ghproxy.net 200 ≈4.3s**；ghfast.top DNS 失败留末尾）；
   清单检查逐条尝试、任一成功即用；数据包 zip 下载同样按 manifest 的 `packUrl` → 镜像逐条尝试（先成功者胜出）；
   非 GitHub 地址（测试 / 内网）只试原地址。
3. **预算与超时**：清单连接 6s / 读取 12s、下载连接 6s / 读取 15s；一次检查总预算 **25s**（每次尝试的超时按剩余预算收缩，
   剩余 < 500ms 不再开始新线路）；后台不卡 UI；手动「检查菜单更新」不受 24h 节流限制。
4. **友好文案**：HTTP 404 →「**尚未发布菜单数据包（HTTP 404）**」（设置页数据包更新状态行 / Toast / 最终日志一致）；
   超时 →「网络请求失败（请求超时）」；明文拦截 / DNS / 连接 / TLS / 其它 HTTP 码沿用归类；每次线路失败写
   `Log.w(HowToCookPack)`（URL + 异常链），最终失败写汇总（原因、主地址、已试线路数）。
5. **官方 BuildConfig 清理**：被测试构建污染的生成物已清（`:app:clean` 后重建并逐个核对）：debug 与 release 的
   `BuildConfig.java` 均为 `PACK_MANIFEST_URL = ".../releases/download/menu-packs/pack-manifest.json"`、无任何内网 IP；
   `verify/2b-026/README-test-apk.md` 标注 `HttpTest.apk` **仅测试用**（内置 `http://10.192.30.117:8765`，勿装盒 / 勿分发），
   02-apks 只放官方包；构造测试包：`:app:assembleDebug -Phowtocook.packManifestUrl=http://<内网IP>:<端口>/pack-manifest.json`
   （测完务必再不带该属性重建一次）。
6. **单测**：`PackMirrorsTest` 4 条（派生 / 候选顺序 / 非 GitHub 不派生 / isMirrorUrl）+ `PackUpdateFlowTest` 12 → **15 条**
   （镜像顺序与 404 文案 / 25s 预算与超时收缩 / packUrl 镜像回退与全失败）+ `PackUpdateRulesTest` 固定 tag 常量断言 +
   `PackNetworkTest` 404 判定与超时常量；0.2.7 总计 **127 条**全绿。

## 0.2.8 GenTV GHCP 面板（media_grid 9 卡）+ `howtocooktv://` 深链

> 依据：`panel-spec.md`（v2 映射：今晚吃什么 lead）、IA §1.3 路由表、GenTV `home-content-development.zh-CN.md`（GHCP 1）。
> 只做协议校验（replyTo / what=1 / protocolMajor=1 / component=本包 MainActivity），**不做 UID 校验**
> （源码 grep `sendingUid` / `getPackagesForUid` / 裸宿主包名 = 0 命中，单测固化）。

1. **内容 Service `HowToCookHomeContentService`**（manifest：`MainActivity` 上 meta-data `com.gentv.tv.home.PROTOCOL_MAJOR=1`
   与 `com.gentv.tv.home.CONTENT_SERVICE=com.yexingyu.howtocook.tv.HowToCookHomeContentService`；同包 exported service
   带 `com.gentv.tv.home.BIND_CONTENT`）：`what=1` REQUEST → 校验 `what` / `protocolMajor=1` / `component=com.yexingyu.howtocook.tv/.MainActivity` /
   `replyTo` 存在（任一不符拒绝并记日志）→ 后台 HandlerThread 线程构建快照 → `what=2` SNAPSHOT（`arg1` 原样回传 token，
   `Bundle.snapshot` = JSON 字符串 ≤ 65,536 B）；旧宿主 REQUEST 未带 `mediaGrid=true` 时回落 `media_row`（前 6 项、无 group / showCaption）；
   每次请求实时构建（收藏 / 最近 / 进度变化后下次请求即反映）。
2. **media_grid 9 卡（v2 映射 1/2/3/3；`panel-spec` + 0.2.8 口径更新）**：
   - 1 主卡 lead = **今晚吃什么**（`howtocooktv://tonight`）：当天种子菜（与今日推荐不同一条种子）真实封面 + 菜名 + `今晚吃什么 · ★★★ · 960 大卡`；
   - 2 叠卡 = **今日推荐**（与首页 Hero 同 `yyyyMMdd` 种子；`howtocooktv://daily`；`showCaption:true`）；
   - 3 叠卡 = **继续做饭**（有进度 → `麻婆豆腐 · 步骤 12/13 · 92%`；无 → `还没有在做的菜`；`howtocooktv://continue`；`showCaption:true`）；
   - 4–6 列表（`group:"分类"`）= **荤菜 / 素菜 / 汤与粥**（真实计数 `111 道菜 / 65 道菜 / 24 道菜`；`howtocooktv://category/meat_dish|vegetable_dish|soup`）；
   - 7–9 列表（`group:"快捷入口"`）= **全部菜谱**（`共 374 道 · 全部分类`；`howtocooktv://catalog`）、**我的收藏**（`已收藏 N 道` / `还没有收藏`；`howtocooktv://favorites`）、
     **最近观看**（`最近看过 N 道` / `还没有记录`；`howtocooktv://recent`）——**不再有「按食材找菜」卡，快照里不出现 `mode=ingredient` /「按食材」**；
   - 9 项永远齐全（无数据用静态兜底卡）；`snapshotId=howtocooktv-grid-<yyyyMMdd>`、`title=今天吃什么`、`privacy=personal`、`ttlSeconds=60`；
     紧凑 JSON 字节数 `require ≤ 65,536`（实测 9 卡约 3.2 KB 级）；文本按 UTF-16 长度 80/160/24 截断并去掉控制字符 / 双向控制字符；
     图片 URI 只接受 `content://` / `android.resource://`（无 query / fragment、≤ 1024 字符）。
3. **封面 `content://` Provider `PanelCoverProvider`**（manifest：`authorities="${applicationId}.covers"`、`exported="true"`、只读）：
   URI = `content://com.yexingyu.howtocook.tv.covers/cover/<card|full>/<URL 编码后的封面文件名>`（文件名由 `PanelCoverUris` 生成）；
   按文件名在当前活动数据包 `covers/`（card 480×270）或 `covers/full/`（full 960×540）里精确匹配（必须出现在目录列表，天然防穿越），
   以管道流式返回（现有封面 6–110 KB，全部 ≤ 2 MiB）。
4. **`howtocooktv://` 深链（`MainActivity` 声明 VIEW/DEFAULT/BROWSABLE + scheme `howtocooktv`；`onCreate` 冷启动 + `onNewIntent` 热启动；
   同时接受面板点击的 `com.gentv.tv.home.ACTION_ID` extra）**：
   | 路由 | 落点 |
   |---|---|
   | `howtocooktv://home` | 首页（兜底） |
   | `howtocooktv://daily` | 今日推荐：聚焦首页 Hero 当日菜 + 进入该菜详情（Back 回首页；与 Hero 同 `yyyyMMdd` 种子） |
   | `howtocooktv://tonight` | 今晚吃什么：换一道并聚焦 Hero（toast 菜名） |
   | `howtocooktv://continue` | 继续做饭：有进度 → 直接恢复做饭模式当前步；无 → 留在首页并 toast 兜底 |
   | `howtocooktv://catalog` | 分类页「全部菜谱」视图 |
   | `howtocooktv://category/{meat_dish\|vegetable_dish\|soup\|…}`（别名 `?c=`/`?category=`） | 分类页选中该分类；非法 / 缺失 key → 分类页「全部」 |
   | `howtocooktv://recipe?id={urlencodedId}` / `cook?id=…&portion=2` | 详情 / 做饭模式；id 不存在 / 缺失 → 留首页不崩溃 |
   | `howtocooktv://search?q={kw}` | 搜索页预填关键词并搜索（`mode=favorites\|recent` 作别名落收藏 / 最近；旧 `mode=ingredient` 仅解析层兼容，界面无入口） |
   | `howtocooktv://favorites` / `recent` / `settings` | 收藏 / 最近观看 / 设置 |
   | 未知路由（`tips`、错误 scheme、空串、缺 id…） | 回首页不崩溃（`DeepLinkRoute.Unknown`） |
   解析在 `logic/DeepLinks.kt`（纯 Kotlin，URL 解码中文、去 fragment、大小写 scheme 容忍）；`CatalogActivity.intent(context, categoryKey)`、
   `SearchActivity.intent(context, query)` 新增入口；其余复用既有 `DetailActivity` / `CookActivity` / `CollectionActivity` intent。
5. **单测（新增 16 条）**：`DeepLinksTest` 6 条（全部 IA 路由 + `catalog` + 别名 + URL 编码中文 + 未知 / 坏参数兜底 + actionId 常量 +
   `yyyyMMdd` 时区边界 + 今日推荐种子确定性）；`PanelProtocolTest` 4 条（what / protocolMajor / component / replyTo 校验，
   拒绝各类非法；常量对照 GHCP 1；**源码 + manifest 无 UID / 宿主包名身份检查**；Manifest 声明核对）；
   `PanelSnapshotTest` 6 条（9 卡 v2 + 全部字段 / 两组 group 不同 / ≤ 65,536 B / ttl 60 / 图片 content:// 合法 / 不含按食材入口 /
   无数据兜底 9 卡 / 旧宿主 media_row 6 项 / 截断与清洗 / 封面 URI 编码 / 文件名安全）。
6. **触发方式**：ADB 深链 `adb shell am start -a android.intent.action.VIEW -d "howtocooktv://daily" com.yexingyu.howtocook.tv`
   （同理 `tonight` / `continue` / `catalog` / `category/meat_dish` / `favorites` / `recent` / `search?q=hsr`）；
   宿主面板：安装 0.2.8 后在 GenTV「桌面内容」允许 HowToCook TV → 放到第一行 → 图标获焦约 200ms 后宿主绑定 Service 并请求快照；
   `adb logcat -s HowToCookPanel` 可看 `snapshot sent template=media_grid bytes=…` / `rejected …`（只记协议字段，不记快照内容）。

## 0.2.9 W4 UI 整改（P0/P1/P2，26 条按 ui-audit-v030 实施）

> 依据 `audit/ui-audit-v030.md`（P0 2 / P1 12 / P2 12）+ `specs/release-plan-v030.md` §3-WP3。
> 只改 UI / 文案 / 布局 / 设置页 / 搜索页小项；**不改 374 菜单与封面（0.2.9 与 0.2.8 APK 的 753 个 assets 逐字节相同）**、
> 不改 StepHighlighter / CookingSteps（留给 W2）、未 git、未操作盒子（主盒截图复验 W4-14 待协调者安排）。

1. **P0 导航去重（W4-01 / W4-03 / W4-04）**：`MainActivity` 顶栏删除「推荐 / 分类 / 收藏 / 最近」4 个重复 Tab（并删除 `recommendTab` 字段），
   顶栏只留 品牌（HowToCook TV）+ 搜索入口（`topSearchChip`，唯一可聚焦项）+「离线 · N 道」；左栏为唯一全局导航（推荐 / 分类 / 收藏 / 最近 / 搜索 + 底部设置）；
   焦点链重接：Hero / 换一道 ↑ → 顶部搜索入口，更新提示条 [更新]/[稍后] ↑ → 顶部搜索入口，topSearchChip ↓ → 开始做饭、← → 左栏推荐，提示条隐藏后 `restoreHeroFocusUp()` 复位。
   分类侧栏删除「其他」组（最近观看 / 收藏 / 设置）与计数刷新（W4-05），只保留「分类」组（全部 + 10 类计数）。
2. **P0 内部设计标签清零（W4-02）**：7 个页面 10 处 `rightText` 全部换成功能状态——首页「HowToCook TV · 离线」、分类「分类 · 离线」、
   收藏 / 最近「我的收藏 · 离线」/「最近观看 · 离线」、详情「菜谱详情 · 离线」、做饭「做饭模式 · 离线」、搜索「搜索 · 离线」、设置「设置 · 离线」；
   注释里的 6 处（Main / Catalog / Cook KDoc、UiScale KDoc、并删除未使用的 `dimens.xml` 注释）一并清除；
   `app/src/main`（java + res）对 `方向 ?[ABC]|1920[×xX]1080` grep = **0 命中**（`UiComplianceTest` 固化）。
3. **P1 安全区（W4-11 / W4-12 / W4-13）**：`TvActivity` 新增常量 `SAFE_TOP_DP = 27`（54px）、`SAFE_SIDE_DP = 48`（96px）、
   `HINT_BAR_HEIGHT_DP = 28`、`CONTENT_BOTTOM_MARGIN_DP = 38`（提示条 28 + 10 安全余量 = 76px，内容底 1004px，距提示条顶 1024px 留 20px）；7 屏统一：
   - 顶 27 设计 dp：首页（顶栏留白 27 + 栏高 31 = 58，`setPadding(0, dp(TOPBAR_PADDING_TOP_DP), 0, 0)`）、分类 / 收藏 / 详情 / 做饭 / 搜索 / 设置 `setDesignPadding(..., SAFE_TOP_DP, ...)`；
   - 首页：主区右内边距 28 → 48 设计 dp（96px）；左栏宽 48 → 84 设计 dp、内缩 36 设计 dp（可聚焦项左缘 ≈ 82px ≥ 72px 线），左栏后内容左边界 108 设计 dp（216px）；
   - 分类：侧栏宽 130 → 157、内缩 36 设计 dp（分类项左缘 72px），主区左 20 → 12、右 48；标题行 26 → 24、chip 行与网格 top 6 → 4（回收 6 设计 dp 抵消顶栏增加）；
   - 做饭：左右 46 → 48 设计 dp；详情两栏列底 8 → 12 设计 dp；连续网格 paddingBottom 6 → 10 设计 dp；首页内容底部滚动余量 12 → 16 设计 dp。
4. **P1 设置页重写（W4-09 / W4-10）**：分组「应用信息 / 数据包 / 更新 / 存储 / 关于与许可」（ScrollView 承载，按钮焦点自动滚入视口）；
   去开发术语（不出现构建号 / 包名 / 内部标识 / 原子写入等；版本显示 `HowToCook TV v0.2.9`）；
   「更新」分组：上次检查时间（`menu_pack.last_check_at`，无则「尚未检查」）+ 最近结果 / 失败原因（「尚未发布菜单数据包（HTTP 404）」「网络请求失败（请求超时）」等直接取 `summaryText`）+
   `ProgressBar` 转圈 + 检查 / 下载 / 回滚进行中禁用按钮（alpha 0.45，`try/finally` 复位）+ 失败后按钮变「重试」；手动检查走 `checkManually`（不受 24h 节流）；
   初始焦点 = 检查菜单更新，返回 ↓ → 检查更新，↓ → 回滚（有外部包时）→ 清空最近 → 清空收藏，清空两键左右互通；去掉底部「返回首页」，仅顶部 `‹ 返回`；
   `onResume` 刷新存储计数与更新状态；保留回滚到内置包、清空最近观看 / 清空收藏（确认弹层）。
5. **P1 搜索页收尾（W4-15 / W4-16 / W4-17 / W4-07）**：新增纯函数 `SearchBackPolicy.zoneFor(hasFocus, inKeyboard, inContentOrInput)`，
   输入条归「结果区」（BACK 先回键盘），返回按钮 / 无焦点 → 退出（结果 → 键盘 → 上一级）；结果小标 `INGREDIENT` 由「食材」改为「原料」，
   做饭备料页标题「准备食材」→「备料清单」；结果行副标题统一 `RecipeFilters.cardSubtitle`（`约 X 分钟 · 难度 ★★`，次文字色）；
   （历史）行尾热门词 chip `maxWidth = 96 设计 dp` + 单行省略，↑↓ 按列索引对齐上 / 下行（`coerceAtMost(lastIndex)`，无目标原地停住）——**v0.3.1 已整体删除键盘行尾 chips**；候选行在无命中时留空（不与结果区空态重复）。
6. **P1/P2 卡片信息与空态/文案（W4-08 / W4-18 / W4-19 / W4-20 / W4-21 / W4-26）**：卡片副信息「无时长省略时长、保留难度、不写时长未知」规则写进 `RecipeFilters` / `RecipeMeta` KDoc 并由 `RecipeFiltersTest` 全量 374 道固化；
   卡片副标题改用次文字色 `on_surface_variant`；首页空行 moreText 留空、「省时菜」`共 N 道 ›`、「省时菜 0 道」给引导卡、「数据包为空」给 `bindEmptyHero()`（按钮禁用 + 「暂无菜谱」提示）；
   详情缺失菜谱文案「找不到这道菜谱 · 按 BACK 返回」；收藏 / 最近空列表时「清空」不可聚焦；做饭无计时提示改为「按 OK 或「下一步」继续」。
7. **P2 资源清理（W4-22）**：删除未使用的 `res/values/dimens.xml`、`res/values/integers.xml` 与空的 `res/layout`、`res/xml` 目录；
   `strings.xml` 移除未使用的 `main_brand` / `main_tagline` / `main_status_loaded`（保留 app_name / loading / failed）；代码 0 处 `R.dimen.` / `R.integer.`。
8. **未做 / 待定**：**W4-14 主盒截图复验**（按约定本轮不操作盒子，留协调者 / W5）；**W4-23** 控件高度 22–25 设计 dp 仍低于 44 Android dp
   （P2，改动会牵动多处焦点放大与布局，本轮保持并记录）；**W4-24** 内容 / 资源项（W2 下一棒）；**W4-25** Hero kicker「今晚吃什么」与面板 `daily` 的口径由协调者定（未改）；
   `howtocooktv://search?mode=ingredient` 仅解析层兼容（UI 无入口）。
9. **单测 / 构建**：新增 `UiComplianceTest` **10 条**（无设计标签、顶栏无重复 Tab / 焦点链、分类侧栏无重复全局导航、安全区常量与 7 屏使用、设置页 5 分组 + spinner / 禁用 / 上次检查 / 重试 / 去术语文案、
   搜索页语义与无食材 / T9 入口、空态文案与卡片色、资源清理、rightText 均为功能状态、0.2.8 面板 / 深链回归 + 0.2.9/vc11）；
   `RecipeFiltersTest` 3 → **4 条**（无时长规则全量 374 道）；`SearchLogicTest` 10 条（BACK 区域新增 6 条断言 + 「原料」小标）；总计 **154 条**全绿；
   离线 `assembleDebug` + `testDebugUnitTest` 通过（主代码既有 4 条警告不变、新增 0）；APK 归档 `HowToCookTV_v0.2.9-debug.apk`（35,753,111 B，SHA-256 `88ebed19…e38e`）。

## 0.3.0 合入 W2 清洗 / 护栏 / 许可（v0.3.0，vc12）

> 依据：`tools/content-clean/`（W2 第 1 波产物：`apply_notes.md`、`out/recipes.cleaned.json`、`out/segment-display-rules.md`、
> `license-audit.md`、`estimate-audit.md`、`guardrail_scan.py`）+ `specs/release-plan-v030.md`（WP4.2–WP4.5）。
> 合入脚本：`verify/v030-merge/merge_w2.py`（幂等，可重跑）；备份：`verify/w2-backup/`；报告：`verify/v030-merge/`。
> 未 git、未操作盒子；**测试菜 / 测试夹具不进正式资产**（`AssetGuardrailTest` + `guardrail_scan.py` 双护栏）。

1. **清洗数据合入**：先核对 `out/recipes.cleaned.json` 与当前 assets schema 完全一致（recipe 键集合相同、374 条 id/slug/name 顺序一致、`cover` / `coverStatus` / `categories` / `source` 逐字节一致），按路径 A 整体替换后追加载荷：
   - `assets/data/recipes.json`：3,060,410 B（sha256 `7b650fe7…c611`）——清洗文本（374 道 / 218 篇改动 / 658 处 patch；步骤 3548 不变；附加内容 **318 有 + 56 无 → 314 有 + 60 无**；66 篇分段；段标题去行首序号）+ WP4.4 来源/许可字段 + 重建 `searchText`；
   - `assets/data/search-index.json`：3 条变更（2 条 `tools` 随清洗同步 + `generatedAt`；`ingredientFacets` 重算一致）——173,296 B；
   - `assets/data/menu-pack.json`：**`packVersion 2 → 3`**（`packId` 仍 `builtin-v1`、`recipeCount 374`、`generatedAt` 更新）；
   - `assets/data/attribution.json`（新增）：546 张封面图逐图署名（主封面 374 + 附加 172；`recipeUid/recipeId/recipeName/file/role/origin/author/license/licenseUrl/sourcePageUrl`）+ 许可统计。
2. **分段编号展示（WP4.2）**：`CookingSteps.CookStep` 新增 `sectionNumber`（仅多阶段且有标题时 = `sectionIndex + 1`）、`sectionTotal`、`sectionPosition`；新增纯函数 `StepCopy`（`stepTag` / `sectionHeading` / `sectionLine` / `resumeToast` / `sectionProgress`）：
   - 做饭模式顶栏：有阶段 `阶段 2 · 第 11 步 / 共 14 步`，无阶段 `第 11 步 / 共 14 步`；阶段标题放独立第二行（次级色小字，无标题隐藏不留空行）；
   - 详情页阶段标题行：多阶段 `阶段 2 · 烧煮过程`，单阶段（6 篇）只显示标题（不写「阶段 1」）；步骤编号仍 `${index + 1}.` 全局连续、段内不重启；
   - 恢复进度 toast：`已恢复上次进度：第 11 / 14 步 · 阶段 2`（无阶段不带后缀）；段内进度 `本段 i/m` 仅作次要文案；
   - 单测：`CookingStepsTest` 7 → **9 条**（5 个真实例子：日式肥牛丼饭 / 地三鲜 / 虎皮肘子单步阶段 / 戚风蛋糕 7 阶段 / 广式萝卜牛腩单阶段不写「阶段 1」；全量 374 道 tag 正则 `^阶段 \d+ · 第 \d+ 步 / 共 \d+ 步$` / `^第 \d+ 步 / 共 \d+ 步$`、编号 1..N 唯一、段标题无行首序号；多阶段 60 / 单阶段 6 / 无阶段 308）。
3. **来源与许可（WP4.4）**：
   - 374 条菜谱补齐：`sourceId="howtocook"`、`sourceUrl=https://github.com/Anduin2017/HowToCook/blob/d9766cbe…/<sourcePath>`、`sourceAuthor="HowToCook contributors"`、`license="Unlicense"`、`licenseName="The Unlicense（公有领域）"`、`licenseUrl="https://unlicense.org/"`、`sourceCommit`、`sourceRepo`、`sourceOrigin="repo"`（`Recipe` 新增 `sourceCommit/sourceRepo/sourceOrigin` 可选字段 + `mainCoverImage`）；25 张 `unknown (web)` 主封面 `author` 标注「网页来源未署名」（不编造作者/许可链接，`licenseUrl` 保持空，`sourcePageUrl` 保留可追溯）；
   - 详情页右栏底部新增「来源与许可」区块：菜谱来源 / 原文链接 / 封面署名（Unlicense → `HowToCook contributors · Unlicense`；CC BY / CC BY-SA → `© 作者 · 许可（同许可共享）`；unknown (web) → `网络检索图片 · 许可未标注（仅作菜品示意图）`）/ 估算声明 / 逐图署名清单路径；
   - 设置页「关于与许可」改为动态数据：菜谱内容 / **封面许可统计（主封面 374；封面成品图替换 41 道后：Unlicense 148 · CC BY-SA 88 · CC BY 48 · CC0 23 · 公有领域 4 · 网页来源未标注 63）** / 网页图说明（63 张）/ 逐图署名（546 张，`assets/data/attribution.json`）/ 估算声明 / 免责说明 / 更新说明；
   - 纯逻辑 `logic/LicenseSummary.kt`（`stats` / `summaryLine` / `coverLine` / `detailLines` / `aboutRows` / `hostOf`）+ `LicenseSummaryTest` 5 条（分组映射 / 统计快照 / 四类署名文案 / 关于页行 / 合成样本）。
4. **估算标注（WP4.5，与 W4 规则保持一致）**：`RecipeMeta` 统一文案——时长 `约 30 分钟` / `约 1 小时` / `约 1 小时 30 分钟`（估算值带「约」）；卡路里 `约 252 大卡（估算）`；**时长缺失（75/374 道）：卡片副信息省略时长只留难度（W4-08 保持），Hero / 详情 / 做饭顶栏明示「时长未知」**（`estimate-audit.md` §3 口径）；详情页与关于页均带估算声明（「卡路里与制作时长为估算值，仅供参考，不构成营养或健康建议」）；GHCP 面板 9 卡卡路里同步为 `约 N 大卡（估算）`。`RecipeMetaTest` 4 → **5 条**、`RecipeFiltersTest` 4 条（≥60 分钟按小时）、`PanelSnapshotTest` 文案同步。
5. **测试菜护栏**：新增 `data/AssetGuardrailTest` **3 条**（扫描 `app/src/main/assets`：374 条 / 374 has-cover / 占位 0 / 卡片封面 374 / full 374 / 全 WebP / `testkitchen|Adonis|Golden Sunrise|测试菜|sample:true` 0 命中 / uid·slug·name·id 唯一 / 无夹具混入 `pack-fixture`·`menu-pack.zip` / 内置包 `builtin-v1` v3 374 / search-index 374 对应 / `attribution.json` 546 张许可齐全）；并实际运行 W2 工具：`guardrail_scan.py --target app/src/main/assets` → **PASS (16/16)**（`verify/v030-merge/guardrail-assets.txt`）；`clean_content.py assert` 对 W2 原始 cleaned 对清洗前备份 → **31/31 通过**（`assert-cleaned-vs-backup.txt`）；合入后 assets 与 cleaned 的差异仅为 WP4.4 字段 / `searchText` 重建 / unknown (web) 作者标注，故 W2 的 D7（结构 drift）在 merged 上不适用（记录 `assert-after-merge.txt`）。
6. **构建与归档**：`versionCode=12` / `versionName="0.3.0"`；离线 `:app:testDebugUnitTest`（**167 条全绿**）、`:app:assembleDebug`、`:app:assembleRelease` 全过；release `BuildConfig.java` = `VERSION_CODE=12` / `0.3.0` / 固定 tag `menu-packs` URL；release manifest **无 `usesCleartextTraffic`**，`howtocooktv` scheme / GHCP meta-data / `BIND_CONTENT` service / `PanelCoverProvider` 保留；签名 `07d651df…62fc7`；covers 748 文件（374 卡片 + 374 大图）与 0.2.9 逐字节相同，data 下 6 个 JSON；release dex 无 `10.192.` / `releases/latest` / 测试菜关键字，含 `HowToCookTV/0.3.0` 与 `menu-packs/pack-manifest.json`。
7. **未做 / 留给下一棒**：未改 `export/scripts/export.py`（源头修复建议见 `out/export-py-notes.md`；本轮用工程侧合入脚本 + 护栏）；外部 `menu-pack.zip` 与 `pack-manifest.json`（目前 v3 为未清洗数据）需 W1/W2 重打并重算 sha256/size；`image-audit.md` 的换图清单未动；源数据瑕疵（4 篇空 `summary`、13 对重复步骤正文、纯图片附加内容丢弃后的引导句）保留；主盒截图 / 真机复验待协调者安排。
8. **P0 修复（v0.3.0 重建，versionCode 仍 12）**：W5 冒烟发现 GHCP 快照被宿主拒收（`invalidSnapshot` → 面板空白），根因是 `PanelSnapshotBuilder` 的 `Json { encodeDefaults = false }` 把默认值 `1` 的 `protocolMajor` 省略；宿主 `HomeContentModel.parse` 用 `org.json` 的 `get()` 读 `protocolMajor` 等必读字段，缺 key 即 `JSONException`。修复：`encodeDefaults = true`（保持 `explicitNulls = false`）+ `REQUIRED_ROOT_KEYS` / `REQUIRED_ITEM_KEYS` 常量 + 发送前 `hostContractViolations(text)` 原始文本自检（`build()` 里 `require` 零违规）；`PanelSnapshotTest` 新增 `rawJsonTextExplicitlyContainsAllHostRequiredKeys`（断言原始文本以 `{"protocolMajor":1,` 开头、逐项含 `snapshotId/template/title/privacy/ttlSeconds/items/id/title/activity/actionId`、必需 key 集合 ⊆ JSON key 集合、反例删键被自检拒绝）；
   顺手把 `CookingSteps.summary`（上一步 / 下一步预览）、首页 Hero 简介、详情页简介都过 `StepHighlighter.stripMarkdown` 兜底旧外部数据包（W5 见到的 continue 页 `[米饭](…)` 在 0.3.0 清洗数据下已不存在，再补一层保险）；证据 `verify/v030-smoke/repro-protocolMajor-fixed.txt`；单测 167 → **168 条全绿**；重建后 `02-apks` 两份 APK 已覆盖（见上），374 菜单 / 748 封面文件 / attribution.json（sha `f35ea086…`）/ recipes.json（sha `7b650fe7…`）均未动、测试菜 0。

## 0.3.0 App 自更新「检查应用更新」（WP1.8–10，同名重建，vc12）

> 依据 `release-plan-v030.md` §1.7 / WP1 8–10。与菜单数据包更新（固定 tag `menu-packs` 的 `pack-manifest.json`）完全分离；
> 日志 tag `HowToCookAppUpdate`（菜单数据包仍是 `HowToCookPack`）；未 git、未操作盒子。
> 清单地址：`https://github.com/yexingyu0319/howtocook-tv/releases/latest/download/update.json`（`/releases/latest` 必须指向 v0.3.0 Release，
> `menu-packs` Release 需 `make_latest=false`）；构建可用 `-Phowtocook.updateManifestUrl=...` 覆盖 `BuildConfig.APP_UPDATE_MANIFEST_URL`（仅测试包）。

1. **清单六字段严格校验**（`data/AppUpdate.kt` `AppUpdateRules`）：`schemaVersion=1`（整数）/ `versionCode`（正整数）/ `versionName`（1–32 位 `A-Za-z0-9._+-`）/ `apkUrl`（必须 `https://github.com/yexingyu0319/howtocook-tv/releases/download/<tag>/<file>.apk`，无 query/fragment/`..`）/ `size`（整数，5–150 MB 真值字节）/ `sha256`（64 位小写 hex）；任何不合法 → `Failed("应用更新清单无效：<字段具体原因>")`；`versionCode > 当前` → `Available`，否则 `UpToDate`（「已是最新（当前 v0.3.0）」）；额外未知字段忽略。
2. **镜像候选**（`AppUpdateMirrors`，与 `PackMirrors` 同组：`gh-proxy.com` → `ghproxy.net` → `ghfast.top`，前缀式）：清单 = 原地址 → 三条镜像（`AppUpdateCoordinator`，超时 6s/12s、总预算 25s、预算内按剩余时间收缩超时；404 → 「尚未发布应用更新清单（HTTP 404）」；超时 / DNS / 连接 / TLS → 「网络请求失败（…）」；每次线路失败与最终汇总写日志）；APK = **镜像优先**（三条镜像 → 原地址兜底），**同一时刻只用一条线路**（不做多镜像混合并发），失败或低速即换下一条线路**从头重下**。
3. **4 段并行下载**（`data/AppUpdateDownloader.kt` + `AppUpdateDownloadPlan/Policy`）：≥4 MB 的安装包按 HTTP `Range` 切 4 段（连续无重叠，每段独立 `.partN` 文件后按序合并，`<4 MB` 单段直下）；JDK `HttpURLConnection`（不新增依赖）；进度回调 `(已下字节 / 总字节 / 速度 KB/s)` 约 200ms 节流；**低速看门狗**每 250ms 判定「<120 KB/s 持续 6 秒」（距终点 512 KB 内不误切）→ 断开连接抛 `LOW_SPEED` 换镜像；线路回 HTTP 200（不支持 Range）→ `RANGE_UNSUPPORTED` 换镜像；可取消（`AppUpdateDownloadSession.cancel()` 立即断开连接 → `CancellationException`，不换线路、不留半成品）。
4. **安装前校验**（`AppUpdateVerifyRules` + `data/AppUpdateVerifier.kt`）：大小 == 清单 `size`、文件 SHA-256 == 清单 `sha256`、`PackageManager.getPackageArchiveInfo` 与当前已安装应用比对：包名一致、安装包 versionCode == 清单且 > 当前、`minSdk ≤ 设备 SDK`、签名证书 SHA-256 必须包含团队 key `07d651df…62fc7` 且与当前应用签名一致；失败给明确中文原因（如「安装包校验失败（SHA-256 不一致）」「安装包签名证书不受信任（需 07d651df…62fc7）」）。
5. **安装跳转**（`data/AppUpdateInstaller.kt`）：`FileProvider`（`androidx.core.content.FileProvider`，authority `${applicationId}.fileprovider` = `com.yexingyu.howtocook.tv.fileprovider`，`res/xml/app_update_paths.xml` 仅暴露 `cache/app-updates/`）→ 未授权「安装未知应用」时跳 `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES`（返回 NeedPermission，设置页提示授权后重试）→ 已授权 `ACTION_VIEW` + MIME `application/vnd.android.package-archive` + `FLAG_GRANT_READ_URI_PERMISSION`（无 Activity 时退回 `ACTION_INSTALL_PACKAGE`）；Manifest 新增 `REQUEST_INSTALL_PACKAGES`。
6. **设置页「更新」组新增应用自更新区**（保留 W4 5 分组与焦点顺序）：`应用版本` 行 `v0.3.0 (12)`、`应用更新` 状态行（未检查 / 正在检查应用更新… / 已是最新（当前 v0.3.0）/ 发现新版本 vX.Y.Z（当前 0.3.0）/ 失败原因 / 正在下载 43% · 1234 KB/s / 正在校验安装包… / 已校验并调起系统安装器）、`[检查应用更新]`（loading spinner + 进行中禁用 + 失败变「重试」）、下载中显示 `[取消下载]` 并自动聚焦；确认弹窗 `[更新] [稍后]`；与「检查菜单更新」各用独立 busy 状态与文案；初始焦点仍是「检查菜单更新」，焦点链：返回 ↓ → 检查菜单更新 ↓ → 检查应用更新（↔ 取消下载）↓ → 回滚（如有）→ 清空最近 → 清空收藏。
7. **单测**：新增 `data/AppUpdateTest` **17 条**（清单六字段合法/逐项非法原因、同/旧版本 UpToDate、apkUrl 12 种越界、sha/size 边界、镜像派生与顺序（清单原地址优先 / APK 镜像优先 / 非 GitHub 只原地址 / 线路名）、4 段区间连续无重叠/阈值/`Range` 头、低速判定（6 秒窗、120 KB/s 边界、512 KB 终段保护）、速度/百分比/下一线路、检查协调器镜像回退与 404 文案与超时/DNS 映射与非法清单不重试、25s 预算超时收缩、下载协调器低速/失败换镜像与全失败与取消不换线路、校验规则 9 种失败映射、Manifest/FileProvider/provider_paths/build.gradle/品牌词 0 命中/设置页双入口区分）；总计 **185 条全绿**（168 + 17）。
8. **重建归档**（versionCode 12 / 0.3.0 不变；后续又合入封面成品图替换并再次重建，**最终 APK 字节/sha256 见下一节**）：`testDebugUnitTest` 185 条、`assembleDebug`、`assembleRelease` 全过（主代码仅既有 4 条警告）。
   - `HowToCookTV_v0.3.0-release.apk`：**34,268,876 B**，SHA-256 `bac7afe1e2a028cf651502baed5da36c687b3054d4af50cb6214c354b8adc105`（vc12/0.3.0、签名 `07d651df…62fc7`、无 `usesCleartextTraffic`、权限含 `REQUEST_INSTALL_PACKAGES`、`FileProvider` authority `com.yexingyu.howtocook.tv.fileprovider` + `grantUriPermissions=true` + `xml/app_update_paths`（release 资源优化重命名为 `res/Tm.xml`，内容为 `cache-path app_updates → app-updates/`）；dex 含 `releases/latest/download/update.json`、`HowToCookAppUpdate`、`app_update_paths`、`.fileprovider`，无 `releases/latest/download/pack-manifest`、无 `10.192.`、无 `kuaishou/快手/Lantern/dongpiandi`、无 `testkitchen`）；
   - `HowToCookTV_v0.3.0-debug.apk`：**36,150,132 B**，SHA-256 `cecb4585f19edfc415e0f15eab4332e35270af83fcdb4445a2aa410ba29259f6`（vc12/0.3.0、debug cleartext 保留、`res/xml/app_update_paths.xml` 原路径存在）。
   - 数据未动（自更新重建时；封面替换后最终值见下一节）：`recipes.json` sha `7b650fe7…`、`attribution.json` `f35ea086…`、`menu-pack.json` `206d53d7…`（v3/374）、`search-index.json` `053bf86c…`、covers 748 文件与 0.2.9 逐字节相同、debug/release 的 754 个 app assets 完全一致、测试菜 0。
9. **未验证 / 待发布**：App 内自更新「旧版 → 下载 → 安装 → 重开 versionName=0.3.0」需 W5 主盒实测（本轮不操作盒子）；`update.json` 与 Release 上传由 W1 完成（`size/sha256` 必须与最终 release APK 真值一致）；未授权安装未知来源的系统授权页跳转、低速换镜像的真实镜像行为、镜像下载 4 段并行实际速度待主盒确认。

## 0.3.0 封面成品图替换合入（41 道，最终重建，vc12）

> 依据 `collab/run_ac674e8d8ebd/images-v030-fix/cover-fix-manifest.json`（41 条 replaced / keep 0 / missing 0）与 `report.md`；
> 合入脚本 `verify/v030-coverfix/merge_covers.py`（幂等；备份 `verify/v030-coverfix/backup/`；摘要 `cover-merge-summary.json`）。
> 不 git、不操作盒子。

1. **覆盖 82 个封面文件**：41 张 480×270（`out/covers/*.webp`）与 41 张 960×540（`out/covers/full/*.webp`）按 manifest 名单覆盖到 `assets/covers/<cover.file 文件名>` 与 `covers/full/<cover.fullFile 文件名>`（文件名与 recipes 当前 `cover.file/fullFile` 一致）；其余 **333 道（666 文件）逐字节未动**；共 374 + 374 = 748 文件（合并前后哈希快照对比：变化恰为 41 卡 + 41 大图 = 82，无增删；每张字节数 = manifest `bytes480/bytes960`）。
2. **`recipes.json`（41 条主封面）**：`cover.images[0]` → `origin:"web-fix"`、`sourceStatus:"bundled"`、`sourcePageUrl`=manifest.sourcePageUrl、`directImageUrl`=manifest.imageUrl、`author:"网页来源未署名"`、`license:"unknown (web)"`、`licenseUrl:null`、`downloadedAt:"2026-12-18"`、`width:480,height:270`、`bytes`=manifest.bytes480、`alt`=菜名；`cover.sourcePath` 改为替换原图（manifest.rawFile）；`cover.file/fullFile` 不变；**旧多图附加条目保留**（`cover.images[1..]` 仍为原仓库 Unlicense 参考图，不入包，仅作署名清单记录——因此 `images` 总数仍 546：main 374 + extra 172）；`coverStatus` 仍 `has-cover`；菜名 / slug / uid / 其余 30 余字段不变，不增删菜。合并后 `recipes.json` = 3,058,569 B，sha256 `8bd150aeecc908e7bb6e13cc4c01a470eec113e72d6868073de993a5670870b5`。
3. **`attribution.json`**：41 条主封面条目的 `origin/author/license/licenseUrl/sourcePageUrl` 改为新来源，并新增 `site`（来源域名）与 `note`（许可说明：网页公开图片、来源页未标注明确许可、仅作菜品示意图）；重算 `counts`（`total 546 / main 374 / extra 172`；主封面 `Unlicense 148 · unknown (web) 63 · CC BY-SA 88 · CC BY 48 · CC0 23 · 公有领域 4`）；`generatedAt` 与 `note` 更新。合并后 281,814 B，sha256 `32c564df521cdd77b36b196b81184a9f950cd55b4c9eec9927557d34da71c64a`。
4. **许可统计变化**（`LicenseSummary` 动态计算，设置页「关于与许可」自动随数据变化）：
   - 主封面：Unlicense 180 → **148**、CC BY 50 → **48**、CC0 27 → **23**、unknown (web) 25 → **63**（CC BY-SA 88 / 公有领域 4 不变；41 道原许可分布：Unlicense 32、CC0 4、CC BY 4.0 1、CC BY 2.0 1、unknown (web) 3）；
   - 全部图片（546）：Unlicense 352 → **320**、unknown (web) 25 → **63**；44 行汇总 = 「主封面 374 张：Unlicense 148 · CC BY-SA 88 · CC BY 48 · CC0 23 · 公有领域 4 · 网页来源未标注 63」，网页图说明「63 张主封面来自网页检索…」。
5. **内置包**：`assets/data/menu-pack.json` `packVersion 3 → 4`（`packId` 仍 `builtin-v1`、`recipeCount 374`、`generatedAt` 更新）；`search-index.json` / `tips.json` / `placeholder.json` 未动。
6. **测试**（185 → **186 条全绿**）：`LicenseSummaryTest` 统计与文案断言改 148/88/48/23/4/63（含 summaryLine 与 aboutRows）；`RecipeRepositoryTest` 新增 `coverFix41MainCoversUseNewWebFixSourceAndFiles`（41 道名单逐条核对 web-fix 来源 / author / license / downloadedAt / bytes==实际卡片文件大小 / alt / sourcePath，其余 333 道 origin 不变、images 总数 546、unknown (web) 63）+ `builtinMenuPackVersionIs4With374Recipes` + 统计快照数字；`AssetGuardrailTest`（374 条 / 374 has-cover / 748 文件 / 无测试菜 / 无非 WebP）+ attribution 546 / main 374 / extra 172 / unknown 63 / Unlicense 320 / web-fix 41（均带 site+note）；`MenuPackRepositoryTest` 内置 v4、外部更高 v5、同版本 v4 不覆盖；`PackUpdateFlowTest` 回滚内置 v4。
7. **最终构建与归档**（`versionCode=12` / `versionName="0.3.0"`）：`:app:testDebugUnitTest` 186 条全绿、`:app:assembleDebug`、`:app:assembleRelease` 全过。
   - **`HowToCookTV_v0.3.0-release.apk`：34,790,457 B，SHA-256 `aa536be726efa8bfd810646757b12cc1023a9abedec08f4f512084ed756557c7`**（vc12/0.3.0；签名 `07d651df…62fc7`；release manifest 无 `usesCleartextTraffic`；权限 INTERNET / ACCESS_NETWORK_STATE / REQUEST_INSTALL_PACKAGES；FileProvider `com.yexingyu.howtocook.tv.fileprovider` + `grantUriPermissions=true` + `xml/app_update_paths` 保留；BuildConfig：`PACK_MANIFEST_URL=…/releases/download/menu-packs/pack-manifest.json`、`APP_UPDATE_MANIFEST_URL=…/releases/latest/download/update.json`；dex 无 `10.192.` / `releases/latest/download/pack-manifest` / `kuaishou` / `dongpiandi` / `Lantern` / `testkitchen`）；
   - **`HowToCookTV_v0.3.0-debug.apk`：36,911,153 B，SHA-256 `001f34b2bc47076837b8b63275bd237380262127c4474d2bb408bb8c717cf33f`**（vc12/0.3.0；debug cleartext 保留）；
   - APK 内 assets：754 个（debug 与 release 逐字节相同）；covers 748（374 + 374），与上一版 0.3.0 相比变化恰 82 文件、无增删；`recipes.json` `8bd150ae…`、`attribution.json` `32c564df…`、`menu-pack.json`（v4）`d2823b01…`、`search-index.json` `053bf86c…`、`tips.json` `674e8d9a…`、`placeholder.json` `eec55bc3…`；测试菜关键字 0 命中。
8. **发布注意**：`update.json` 的 `size`/`sha256` 必须用最终 release APK 真值（`34,790,457` / `aa536be7…57c7`）；41 道替换封面许可均为 `unknown (web)`（网页公开图片、来源未标注许可，仅作菜品示意图，sourcePageUrl/imageUrl/site/note 已记录；如需可商用素材需另行替换）。

## 0.3.1 搜索页整改（删键盘行尾热门词 chips + 键盘「阶梯对称式」居中置底，vc13）

> 操作者反馈（v0.3.0 已发布 → 升版 v0.3.1 / versionCode 13，只改搜索页 UI 与相关测试、升版号 / UA；不改数据 / 封面 / 其他功能）。
> 取代 0.2.7 的「键盘行尾空位放热门词 chips」与 W4 的「行尾热门词 chip 限宽 96 + 按列对齐」两项旧设计。未 git、未操作盒子。

1. **彻底删除键盘行尾热门词 chips**：删除 `SearchActivity` 的 `tailChipRows` 字段、`buildTailChip()`、`tailCounts` / `hotCursor` / `chipsHolder` 行尾 chip 构建逻辑、行尾 chip 的方向键接管（←/↑/↓ 到 chip、行尾 → 进 chip）与相关注释；`QwertyKeyboard.rightTarget` 行尾返回 null（原地停住）；`SearchActivity` 剩余旧键盘尺寸常量移除（统一用 `QwertyLayout`）。
   - **键盘区只含按键**（26 字母 + 空格 / 删除 / 清空 = 29 键）；`main` 源码 grep `tailChip|TailChip|buildTailChip|tailCounts|chipsHolder|hotCursor|行尾热门词|行尾 chip` = **0 命中**；release dex 中 `tailChip` / `buildTailChip` 0 命中（`QwertyLayout` 3 命中）。
   - **热门搜索只在未输入时于上半屏显示一次**：无输入 → `buildSuggestions()` 的「热门搜索」标题 + 12 词 chips + 用法提示；无命中空态 → 结果区「没有找到 + 试试」+ 12 词 chips（两分支互斥，同一时刻只出现一处）；键盘区不再出现任何热门词。
2. **键盘「阶梯对称式」居中置底**：
   - `logic/QwertyKeyboard.kt` 新增 `object QwertyLayout`（纯函数）：键宽 66 / 键距 5 / 键高 46 / 行距 5 / 空格 210 / 删除清空 105（与旧版一致）；行宽 = Σ键宽 + (n−1)×键距 → 705 / 634 / 492 / 430；**行左缩进 = (最宽行宽 − 本行宽) / 2**，字母行等价 `(maxRowKeys − rowKeys)/2 × (keyW + gap)` = **0 / 35.5 / 106.5**（第 2 行缩进半键、第 3 行再向内 1 键），功能行居中缩进 **137.5**；整块键盘左缘 `(960 − 705)/2 = 127.5`；`rowCenterOnScreenDp(r)` 四行均为 **480 = 屏宽/2**；`keyCenterOnScreenDp(r, c)` 给出每键中心（第 1 行 Q 160.5 … P 799.5，第 2 行 A 196，第 3 行 Z 267）。
   - `SearchActivity`：`keyboardPanel` 改为 `gravity = Gravity.CENTER_HORIZONTAL` + `setDesignPadding(4, 6, 4, 4)`（上下留 6/4 设计 dp、左右行自身居中留 ≥ 79.5 设计 dp）；每行 `WRAP_CONTENT` × `dp(QwertyLayout.KEY_HEIGHT_DP)`、键宽 `dp(QwertyLayout.keyWidthDp(key, rowIndex))`、键距 `dp(QwertyLayout.KEY_GAP_DP)`、行距 `dp(QwertyLayout.ROW_GAP_DP)`；结果区 `weight=1` 撑满上方 → 键盘块贴底（页面底部内容边距 38 设计 dp 之上）水平居中。
   - **焦点环 / 放大余量**：最宽行 705 ≤ 内容区 864（960 − 2×48 安全边距），键盘左缘距屏幕边 127.5 设计 dp（≥ 焦点环外扩 2–3dp + 1.05× 放大 1.65dp + 余量）；`keyboardPanel` 与各行 `clipChildren=false` / `clipToPadding=false`，首行 / 末行 / 最左 / 最右均不被容器或屏幕裁切。
   - **焦点链路不变**：键盘内 ↑↓ 仍按 `QwertyKeyboard.upTarget/downTarget` 逐行按列对齐（Z/X/C→空格、V/B/N→删除、M→清空）；最上行 ↑ → 上方结果 / 热门区；结果区 / 热门 ↓ → 回键盘；BACK 语义不变（结果 / 热门 / 输入条 → 回键盘 → 退出）；删除 / 清空 / 空格仍可用。
3. **单测**（186 → **188 条全绿**）：
   - `SearchLogicTest` 10 → **12 条**：新增 `qwertyKeyboardRowsAreCenteredSymmetricStaircase`（行键数 10/9/7/3、键宽/键距/键高/行距/功能键宽、行宽 705/634/492/430、缩进 0/35.5/106.5/137.5 且等于阶梯公式、四行中心均 = 480、字母行首末键中心关于 960 对称、Q/A/Z 中心 160.5/196/267、功能行左缘 265 右缘 695、最宽行 ≤ 内容区且两侧余量 ≥ 8 设计 dp）；新增 `keyboardHasNoTailChipsAndHotKeywordsOnlyInUpperHalf`（`SearchActivity` / `QwertyKeyboard` / `SearchQueries` 对 `tailChip/TailChip/tailCounts/chipsHolder/hotCursor/行尾热门词/行尾空位/行尾 chip` 0 命中；`buildKeyboard` 内无 `hotKeywords` / `Widgets.chip`；行宽 WRAP_CONTENT + 容器 `Gravity.CENTER_HORIZONTAL` + `QwertyLayout` 引用；上半屏恰两处热门词渲染、热门搜索标题仅 1 次、键盘构建与结果行之后不引用 `hotKeywords`）；原键盘布局 / 方向键 / 输入缓冲 / BACK / 搜索命中排序测试保持全绿。
   - `UiComplianceTest`：搜索页断言改为「无 tailChip / TailChip / tailCounts / chipsHolder + 容器水平居中 + QwertyLayout」（原「行尾热门词限宽 96 / 按列对齐」断言删除）；版本断言 13 / 0.3.1。
   - `PackNetworkTest`：UA `HowToCookTV/0.3.1`。合计 **188 条全绿**（0 failures / 0 errors）。
4. **构建与归档**（`versionCode=13` / `versionName="0.3.1"`）：离线 `:app:testDebugUnitTest` 188 条、`:app:assembleDebug`、`:app:assembleRelease` 全过（主代码仅既有 4 条警告）。
   - **`HowToCookTV_v0.3.1-release.apk`**：**34,790,336 B**，SHA-256 `eaf5b1b58156898ab904a374313537d667ff45f3faa45f64366d560c0102749e`（vc13 / 0.3.1；签名 `07d651df…62fc7`；无 `usesCleartextTraffic`；权限 INTERNET / ACCESS_NETWORK_STATE / REQUEST_INSTALL_PACKAGES；FileProvider `com.yexingyu.howtocook.tv.fileprovider` 保留；BuildConfig `PACK_MANIFEST_URL=…/releases/download/menu-packs/pack-manifest.json`、`APP_UPDATE_MANIFEST_URL=…/releases/latest/download/update.json`；dex：`HowToCookTV/0.3.1` 1、双 URL 各 1、无 `releases/latest/download/pack-manifest`、无 `10.192.`、无 `kuaishou/dongpiandi/Lantern/testkitchen`、无 `tailChip`/`buildTailChip`、`QwertyLayout` 3）；
   - **`HowToCookTV_v0.3.1-debug.apk`**：**36,234,101 B**，SHA-256 `0b00f7c79033e51861fe1d11950467c6183e5a5c41545b4151366b397701701c`（vc13 / 0.3.1；debug cleartext 保留）。
   - 数据未动：与 v0.3.0 release 包相比 **754 个 app assets 逐字节相同**（recipes `8bd150ae…` / attribution `32c564df…` / menu-pack `d2823b01…` v4 / search-index `053bf86c…` / tips `674e8d9a…` / placeholder `eec55bc3…`；covers 748 = 374 + 374）；debug / release assets 一致；测试菜 0；`02-apks` 的 v0.3.0 归档未动（`aa536be7…57c7` / `001f34b2…cf33f`）；不改 `update.json` 与 Release（由协调者发布）。

## 目录结构

```text
.
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── gradlew / gradlew.bat / gradle/wrapper/        # Gradle 8.13 wrapper
├── .gitignore                                     # *.jks、keystore.properties、local.properties、build/、.gradle/、.kotlin/
├── README.md / PROGRESS.md
├── build-logs/                                    # 构建与单测日志（不提交）
├── seed/                                          # 只读素材（上游导出物与 IA 文档，不参与构建、不修改）
└── app/
    ├── build.gradle.kts                           # 应用模块：SDK/版本(0.2.9/11)/签名/依赖/数据包检查地址覆盖
    ├── proguard-rules.pro
    └── src/
        ├── debug/
        │   └── AndroidManifest.xml                # 仅 debug：usesCleartextTraffic=true（内网 HTTP 联调；release 不含）
        ├── main/
        │   ├── AndroidManifest.xml                # 7 个 Activity、TV banner、LEANBACK_LAUNCHER、landscape、无触摸屏；INTERNET + ACCESS_NETWORK_STATE + REQUEST_INSTALL_PACKAGES；GHCP meta-data / BIND_CONTENT service / howtocooktv VIEW filter / PanelCoverProvider / FileProvider(fileprovider)
        │   ├── assets/
        │   │   ├── data/{recipes,search-index,menu-pack,placeholder,tips,attribution}.json   # recipes v0.3.0 清洗 + 来源/许可 + 41 道 web-fix 封面；menu-pack v4；attribution 546 张逐图署名（web-fix 41 带 site/note）
        │   │   ├── covers/*.webp                  # 374 张卡片封面 480×270（0.2.3 起全量；0.3.0 替换其中 41 张成品图，其余 333 张未动）
        │   │   └── covers/full/*.webp             # 374 张详情大图 960×540（0.2.3 起全量）
        │   ├── java/com/yexingyu/howtocook/tv/
        │   │   ├── HowToCookApplication.kt        # 进程级 RecipeRepository + UserStore + PackStore/更新协调器单例（数据包切换/回滚重载）
        │   │   ├── PackUpdateClient.kt            # 数据包更新的 Android 侧入口（IO 线程、结果文本、体积格式）
        │   │   ├── AppUpdateClient.kt             # App 自更新 Android 侧入口（检查 update.json / 下载 / 校验 / 安装跳转；summaryText / versionLabel / formatUpdateSize）
        │   │   ├── HowToCookHomeContentService.kt # GHCP 1 内容 Service（Messenger：what=1 → what=2；只做协议校验，不查 UID）
        │   │   ├── HomePanelSnapshotBuilder.kt    # 当前数据包 + 本地状态 → 9 卡输入（今日推荐同种子 / 今晚 / 继续 / 分类 / 快捷）
        │   │   ├── PanelCoverProvider.kt          # 面板封面只读 content:// Provider（authority com.yexingyu.howtocook.tv.covers）
        │   │   ├── MainActivity.kt                # 首页（左栏唯一导航 + 顶部品牌/搜索入口/离线状态 + Hero + 行 + 提示条 + howtocooktv:// 深链 / ACTION_ID 路由）
        │   │   ├── CatalogActivity.kt             # 分类页（侧栏「分类」组 + 筛选 chip + 4 列连续纵向滚动网格）
        │   │   ├── DetailActivity.kt              # 详情页（两栏；`阶段 S · 标题` 步骤 + 附加内容 + 来源与许可）
        │   │   ├── CookActivity.kt                # 做饭模式（备料 / `阶段 S · 第 N 步 / 共 T 步` + 阶段第二行 / 计时器 / 完成）
        │   │   ├── CollectionActivity.kt          # 收藏页 / 最近观看页（mode=favorites|recent，连续滚动网格）
        │   │   ├── SearchActivity.kt              # 搜索页（下半屏阶梯对称居中 26 键 QWERTY 键盘（只含按键）；上半屏输入 / 候选 / 结果 / 热门搜索）
        │   │   ├── SettingsActivity.kt            # 设置页（5 分组：应用信息 / 数据包 / 更新 / 存储 / 关于与许可（许可统计 + 逐图署名 + 估算/免责声明）；loading + 上次检查 + 重试）
        │   │   ├── data/
        │   │   │   ├── HowToCookModels.kt         # JSON 模型（recipes/tips/search-index/placeholder）
        │   │   │   ├── AssetSource.kt / AndroidAssetSource.kt
        │   │   │   ├── RecipeRepository.kt        # 加载 / 查询 / 搜索 / 随机（tips 缺失时为空列表）
        │   │   │   ├── PlaceholderPalette.kt      # 占位配色、首字规则
        │   │   │   ├── UserState.kt               # 本地状态模型（收藏 / 最近 / 进度 / 设置，键为 uid）
        │   │   │   ├── UserStore.kt               # 本地状态读写 + 原子文件后端 + 旧 recipeId 迁移
        │   │   │   ├── SourceIds.kt / SourceMerge.kt   # 多源 sourceId 与 uid = sourceId:id；合并/去重预留
        │   │   │   ├── MenuPack.kt / MenuPackRepository.kt  # 数据包（内置 assets + 外部包；validatePack / loadActiveRepository 回落）
        │   │   │   ├── FlexibleIntSerializer.kt   # 容错 Int 反序列化（"3" → 3；非整数仍拒绝）
        │   │   │   ├── PackUpdate.kt              # 远端清单模型 + 判定规则 + 固定 tag 地址常量 + 镜像（PackMirrors）+ 24h 节流 + SHA-256
        │   │   │   ├── PackStore.kt               # active_pack_id / last_check_at / dismissed 版本（SharedPreferences / 内存）
        │   │   │   ├── PackZip.kt                 # 安全解压（防 zip-slip、条目数/体积上限）
        │   │   │   ├── PackInstaller.kt           # size + sha256 校验、清单/条数/JSON 校验、原子安装
        │   │   │   ├── PackUpdateCoordinator.kt   # 检查 / 安装 / 切换 / 清理旧包 / 回退（纯 JVM；镜像候选 + 25s 预算 + 日志回调 + 具体原因）
        │   │   │   ├── PackNetwork.kt             # HttpURLConnection 取清单 / 下载 zip（6s/12s、6s/15s 超时）+ PackNetworkErrors 失败归类 / 404 判定
        │   │   │   ├── AppUpdate.kt               # 自更新纯逻辑：清单六字段校验 / 镜像候选 / 4 段 Range 规划 / 低速策略 / 校验规则 / 检查与下载协调器
        │   │   │   ├── AppUpdateDownloader.kt     # 4 段并行 Range 下载器（HttpURLConnection、进度+速度、低速看门狗、取消）
        │   │   │   ├── AppUpdateVerifier.kt       # 安装前校验（size / sha256 / 包名 / versionCode / minSdk / 签名 07d651df…62fc7）
        │   │   │   ├── AppUpdateInstaller.kt      # FileProvider → ACTION_VIEW / ACTION_INSTALL_PACKAGE + 未知来源授权跳转
        │   │   │   └── CoverAssets.kt             # 封面等相对路径按数据包根解析成 URI
        │   │   ├── logic/                         # 纯 Kotlin 业务逻辑（JVM 单测直跑）
        │   │   │   ├── DeepLinks.kt               # howtocooktv:// 深链解析（全部 IA 路由 + catalog + 别名）+ actionId 常量 + yyyyMMdd 日期种子
        │   │   │   ├── PanelProtocol.kt           # GHCP 1 协议常量 + 请求校验（what / protocolMajor / component / replyTo；不查 UID）
        │   │   │   ├── PanelSnapshot.kt           # GHCP 快照模型 + 9 卡构建（v2 + 全部菜谱；media_row 回落；≤65536 B）+ 封面 URI 规则
        │   │   │   ├── QwertyKeyboard.kt          # 26 键 QWERTY 布局（A–Z + 空格/删除/清空 29 键）+ 方向键目标纯函数 + QwertyLayout 阶梯对称居中几何
        │   │   │   ├── SearchInput.kt             # 搜索输入缓冲（字母大写 / 空格规则 / 删除 / 清空 / 热门词 set）
        │   │   │   ├── SearchQueries.kt           # 多词 AND + 命中方式小标（精确/首字母/全拼/菜名/别名/原料…）+ BACK 区域策略 / zoneFor
        │   │   │   ├── CookingSteps.kt            # 步骤展平（sectionNumber/sectionTotal/sectionPosition）+ StepCopy 步骤编号/阶段文案 + 计时器抽取/格式化
        │   │   │   ├── LicenseSummary.kt          # 封面许可统计（主封面 374 / 全部 546）+ 详情「来源与许可」/ 设置「关于与许可」文案
        │   │   │   ├── StepHighlighter.kt         # 时间/火候关键词切段 + markdown 链接/图片/强调清洗
        │   │   │   ├── RecipeFilters.kt           # 筛选 chip + 卡片副信息
        │   │   │   ├── BatchWindow.kt             # 连续浏览分批窗口（首屏 24 项，最后一行预取 +24，到底停）
        │   │   │   ├── GridNavigation.kt          # 4 列网格方向键目标（↑↓ 整行、←→ 行内、边界返回 NONE）
        │   │   │   ├── TonightPicker.kt           # 今日确定性挑选 + 换一道
        │   │   │   └── RecipeMeta.kt              # 元信息（约 X 分钟 / 约 N 大卡（估算）/ 时长未知）/ 相对时间 / 用时格式
        │   │   └── ui/
        │   │       ├── UiScale.kt / Ui.kt / Shapes.kt   # 设计基准 960×540dp 换算与视图工厂
        │   │       ├── Widgets.kt                 # 主/次药丸按钮、chip、状态 pill、侧栏项
        │   │       ├── FocusableCardView.kt       # 焦点 ring + 缩放（FocusableRowView）
        │   │       ├── RecipeCoverView.kt         # Glide 封面 / 占位切换 + 进度条
        │   │       ├── RecipeCardView.kt          # 菜谱卡片
        │   │       ├── ContinuousRecipeGrid.kt    # 4 列连续纵向滚动网格（分批追加 + uid 焦点记忆 + 方向键接管 + 离开/回到网格按记忆恢复）
        │   │       ├── FocusableScrollView.kt     # 可聚焦滚动容器（▲▼ 滚动，到边界交还焦点）
        │   │       ├── HintBarView.kt             # 底部提示条
        │   │       ├── TvConfirmDialog.kt         # 确认弹层
        │   │       ├── TvActivity.kt              # Activity 基类（UiScale/仓库/提示条 + 安全区常量：顶部 27 / 左右 48 / 提示条 28 / 内容底边距 38 设计 dp）
        │   │       ├── PlaceholderCoverView.kt / PlaceholderIconArt.kt
        │   └── res/
        │       ├── drawable/ic_*.xml              # 17 个矢量图标（导航、播放、刷新、心形、计时器…）
        │       ├── drawable/{ic_launcher_background,ic_launcher_foreground}.xml
        │       ├── drawable-xhdpi/tv_banner.png   # 640×360（320×180dp @ xhdpi）
        │       ├── mipmap-anydpi-v26/ic_launcher.xml
        │       └── values/{colors,strings,styles,themes}.xml   # dimens.xml / integers.xml 已删除（未使用，W4-22）
        │       └── values-v31/themes.xml          # Android 12+ Splash 深炭底（windowSplashScreenBackground）
        │       └── xml/app_update_paths.xml       # FileProvider 路径（仅 cache/app-updates/，App 自更新安装包共享）
        └── test/
            ├── resources/pack-fixture/            # 单测夹具：2 道测试菜 zip（pack-v3.zip）+ pack-manifest*.json + 解包后的 JSON/封面
            └── java/com/yexingyu/howtocook/tv/
                ├── data/RecipeRepositoryTest.kt       # 23 条（含全量封面 + 补图硬规则 + W2 清洗事实/来源许可字段 + 基线只允许文本与许可字段差异 + 封面成品图替换 41 道核对）
                ├── data/AssetGuardrailTest.kt         # 3 条（测试菜护栏：374 条 / 374 has-cover / 占位 0 / 封面 374+374 / 关键字 0 命中 / 内置包 v4 / attribution.json 546（unknown 63 / Unlicense 320 / web-fix 41））
                ├── data/AppUpdateTest.kt              # 17 条（清单六字段校验 / 镜像顺序 / 4 段规划 / 低速换镜像 / 检查与下载协调器 / 校验规则 / Manifest+FileProvider+品牌护栏）
                ├── data/PlaceholderPaletteTest.kt     # 3 条
                ├── data/UserStoreTest.kt              # 10 条（含旧 recipeId → uid 迁移）
                ├── data/MenuPackRepositoryTest.kt     # 4 条（sourceId/uid 规则、内置包 374、外部包优先级）
                ├── data/PackFixture.kt                # 夹具访问器（非测试类）
                ├── data/PackUpdateRulesTest.kt        # 11 条（manifest 解析/拒绝/版本比较/节流/sha256/固定 tag 地址常量/字符串数字 packVersion）
                ├── data/PackMirrorsTest.kt            # 4 条（镜像 URL 派生 / 候选顺序 / 非 GitHub 不派生 / isMirrorUrl）
                ├── data/PackNetworkTest.kt            # 3 条（明文拦截 / 超时 / HTTP 码 / DNS / 连接 / TLS 归类、404 判定、超时常量与 UA）
                ├── data/PackZipTest.kt                # 4 条（夹具解压 / zip-slip 防护 / 损坏 zip）
                ├── data/PackInstallerTest.kt          # 10 条（安装 / size·sha 不符 / 条数不符 / JSON 损坏 / 缺清单 / 字段不符 / zip-slip / 字符串数字 packVersion）
                ├── data/PackUpdateFlowTest.kt         # 15 条（节流、安装切换读外部包、稍后、失败保留原包、网络失败具体原因+日志、404 文案、镜像顺序与回退、25s 预算与超时收缩、packUrl 镜像下载与全失败、旧包清理、回滚、损坏回落）
                ├── ui/UiComplianceTest.kt             # 10 条（W4 护栏：无设计标签 / 顶栏无重复 Tab / 侧栏无重复导航 / 安全区常量与 7 屏 / 设置页 5 分组 + loading + 重试 / 搜索页语义 / 空态文案 / 资源清理 / rightText 功能化 / 0.2.8 回归）
                └── logic/{BatchWindowTest,GridNavigationTest,SearchLogicTest,CookingStepsTest,StepHighlighterTest,
                           RecipeFiltersTest,TonightPickerTest,RecipeMetaTest,DeepLinksTest,PanelProtocolTest,PanelSnapshotTest,
                           LicenseSummaryTest}.kt
                                                                # 4+4+12+9+7+4+4+5+6+4+7+5 条
                                                                # CookingStepsTest：展平 / 分段编号 StepCopy / 374 道 tag 正则 / 计时器
                                                                # LicenseSummaryTest：许可分组映射 / 统计快照 / 署名文案 / 关于页行 / 合成样本
                                                                # SearchLogicTest：键盘布局 / 方向键边界 / 输入缓冲 / BACK 策略（含 zoneFor）/ 首字母·全拼·精确命中与排序 / 「原料」小标
                                                                #   + v0.3.1 阶梯对称居中几何（10/9/7+功能行、每行中心=480）/ 无 tailChip 残留 / 热门搜索只在上半屏
                                                                # RecipeFiltersTest：筛选计数 / 谓词 / 卡片副信息 + 无时长规则全量 374 道固化
                                                                # DeepLinksTest：全部深链路由 + catalog + 别名 + 编码 + 兜底 + 日期种子
                                                                # PanelProtocolTest：协议校验 + 无 UID / 宿主包名检查 + Manifest 声明
                                                                # PanelSnapshotTest：9 卡 v2 / 全部菜谱 / 两组 group / ≤65536 B / ttl 60 / media_row / 兜底 / 清洗 / 封面 URI
                                                                #   + 原始 JSON 文本必含 protocolMajor:1 等宿主必需 key（encodeDefaults=true，P0 修复回归）
```

## 构建与测试

环境：`JAVA_HOME` 指向 JDK 17，`ANDROID_HOME` 指向 Android SDK（platforms 含 android-37）。

```bat
set JAVA_HOME=C:\Android\jdk17\jdk-17.0.21.1+2
set ANDROID_HOME=C:\Android\sdk

:: 调试包（离线、禁增量、进程内编译）
gradlew.bat --no-daemon --console=plain --offline -Pkotlin.incremental=false ^
  -Pkotlin.compiler.execution.strategy=in-process :app:assembleDebug > build-logs\assembleDebug.log 2>&1

:: 单测（当前 188 条）
gradlew.bat --no-daemon --console=plain --offline -Pkotlin.incremental=false ^
  -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest > build-logs\testDebugUnitTest.log 2>&1
```

> 日志重定向建议用 `cmd /c "... > log 2>&1"`：PowerShell 的 `*>` 写 UTF-16LE 且会按控制台宽度折行，读编译错误时会断行。

产物：`app/build/outputs/apk/debug/app-debug.apk`、`app/build/outputs/apk/release/app-release.apk`。
本轮归档（**v0.3.1 搜索页整改**：删键盘行尾热门词 + 阶梯对称居中）：`02-apks/HowToCookTV_v0.3.1-release.apk`（versionCode 13 / 0.3.1，**34,790,336 B**，SHA-256 `eaf5b1b58156898ab904a374313537d667ff45f3faa45f64366d560c0102749e`）与 `HowToCookTV_v0.3.1-debug.apk`（**36,234,101 B**，SHA-256 `0b00f7c79033e51861fe1d11950467c6183e5a5c41545b4151366b397701701c`）；v0.3.0（`HowToCookTV_v0.3.0-release.apk`，34,790,457 B，SHA-256 `aa536be7…57c7`；W2 清洗 + 分段编号 + 来源许可 + 估算标注 + GHCP 快照 P0 + App 自更新 + 封面成品图替换 41 道；`HowToCookTV_v0.3.0-debug.apk` 36,911,153 B / `001f34b2…cf33f`）；v0.2.9（`HowToCookTV_v0.2.9-debug.apk`，35,753,111 B，SHA-256 `88ebed19…e38e`；W4 UI 整改）、v0.2.8（35,755,080 B，SHA-256 `5fd95830…a2a73`；GHCP 面板 + 深链）、v0.2.7（**35,579,189 B**，SHA-256 `eec94492…53da4`）、v0.2.6（35,569,303 B，`0c9e91fe…1fecab`）、v0.2.5（35,562,944 B，`be59acd2…c306f`）、v0.2.4（35,681,736 B，`56e0e1a2…5ab92`）与 v0.2.3 / v0.2.2 / v0.2.1 / v0.2.0 保留作对照。

## 签名

debug 与 release 共用同一个 `signingConfig`（`signingConfigs.create("shared")`），
证书指纹与团队统一 key 一致（SHA-256 `07d651df…62fc7`）。

签名材料**不进仓库**（`.gitignore` 已排除 `*.jks`、`keystore.properties`、`local.properties`）。
`app/build.gradle.kts` 按以下顺序找配置，`storeFile` 相对 properties 所在目录解析：

1. 环境变量 `HOWTOCOOKTV_KEYSTORE_PROPERTIES`（指向 keystore.properties 的绝对路径）
2. `local.properties` 里的 `releaseSigningProperties=<绝对路径>`
3. 工程根目录的 `keystore.properties`（本机自用，不入库）
4. 本机固定的团队签名目录（`02-keys/keystore.properties`，相对仓库上级目录）

## 数据与本地存储

- 菜谱数据源为 `seed/export-out/` 的原导出（**0.3.0 起**在此基础上合入 W2 内容清洗：Markdown 残留归零、附加内容 314 有 + 60 无、段标题去序号，并补齐来源/许可字段——合入由 `verify/v030-merge/merge_w2.py` 幂等完成；随后按 `images-v030-fix/cover-fix-manifest.json` 替换 **41 道封面成品图**——合入由 `verify/v030-coverfix/merge_covers.py` 幂等完成）；0.2.3 起补入 197 道菜的本地封面（v1+v2 补充图 162 张 + 网页图 32 张 + 仓库候选图 3 张），`recipes.json` 374 条 / 10 分类 / **374 有封面 + 0 占位**（`coverStatus` 全为 `has-cover`），`assets/covers/` 374 张 480×270 + `covers/full/` 374 张 960×540（封面替换后其中 41 道（82 文件）为新成品图，见 `verify/v030-coverfix/`）；`covers/extra/`（172 张）不入包；`assets/data/menu-pack.json` 为内置数据包清单（`builtin-v1` / **packVersion 4** / howtocook / 374）；`assets/data/attribution.json`（546 张逐图署名，41 条主封面 origin=`web-fix` 带 `site`/`note`）。
  - 封面来源与许可写在每条 `cover.images[]`（`origin` = `repo` / `supplement-v1` / `supplement-v2` / `web-search` / `repo-candidate` / **`web-fix`**；`license` = 各自 CC 许可 / Unlicense / `unknown (web)`；63 张网页图（原 25 + 成品图替换 41）`author` 统一为「网页来源未署名」，`licenseUrl` 保持空）；许可统计见 `LicenseSummary`（主封面：Unlicense 148 / CC BY-SA 88 / CC BY 48 / CC0 23 / 公有领域 4 / unknown (web) 63）。
  - **补图 / 清洗硬规则**：补图只改 `cover` / `coverStatus`；W2 清洗只改展示文本（summary / calculation / additional / ingredients 文本 / ingredientsRaw / tools 文本 / steps 文本、段标题、chars）与 `searchText`，并新增来源/许可字段——与 `seed/export-out/recipes.json` 逐条对比其余字段不变，单测 `w2CleaningOnlyChangesTextAndLicenseFieldsVsExportBaseline` / `w3CleanedDataFactsSourceLicenseCompleteAndNoMarkdownResidue` / `AssetGuardrailTest` 固化。
- **多源 + 菜单数据包预留**（详见 `PROGRESS.md` §9）：
  - 菜谱/搜索条目带 `sourceId`（默认 `howtocook`）、`sourceUrl`/`sourceAuthor`/`license`/`licenseName`/`licenseUrl`（缺字段取默认值），全局键 `uid = sourceId + ":" + id`；
  - `MenuPackRepository` 读内置 assets 数据包（`MenuPack` manifest：`schemaVersion` / `packId` / `packVersion` / `generatedAt` / `minAppVersion` / `sources[]` / `recipeCount` / `sha256`），外部数据包放 `filesDir/packs/<packId>-v<packVersion>/`（同 packId 版本更高才覆盖内置包）并通过 `menu_pack.active_pack_id` 选定活动包；**0.2.5 起**接入完整的检查 / 下载校验 / 切换 / 回滚链路（见上节「菜单数据包更新」）；
  - 封面等相对路径按数据包根解析（内置包 `file:///android_asset/...`，外部包 `file://<filesDir>/packs/...`）。
- 本地用户状态：`filesDir/howtocook-user-state.json`（`UserStore` + `AtomicFileBackend`：写 `.tmp` 后 rename 原子替换）。内容：
  - `favorites[]`（`uid` + 时间，最近收藏在前）
  - `recents[]`（最多 30 条：`uid`、viewedAt、stepIndex、stepTotal、percent）
  - `settings`（`keepScreenOn`，默认 true）
  - 键用 `uid`（`sourceId:id`）；旧版只带 `recipeId` 的状态文件读取时自动迁移成 `howtocook:<recipeId>`。
  - 写入时机：详情打开、每步做饭进度、收藏切换、清空、完成页清除进度。
- 进程内全部内存查询，无数据库；菜谱数据完全离线，唯一联网 = 可选的菜单数据包更新检查（失败静默、离线跳过）。
- 菜单数据包本地状态（`howtocook_prefs`）：`menu_pack.active_pack_id`（活动外部包 packId）、`menu_pack.last_check_at`（上次检查时间，24h 节流）、`menu_pack.dismissed_pack_version`（「稍后」的包版本）。

## 设计基线

token、安全边距、字号、焦点态取自 `seed/ia-docs/tv-design-rules.md` 与 `seed/recommendations.md` §0：

| 角色 | 资源 | 值 |
|---|---|---|
| 背景 | `@color/bg` | `#17120F` |
| 卡片 | `@color/surface` | `#241C17` |
| 卡片聚焦 / 选中 | `@color/surface_focus` | `#33261E` |
| 强调（灶火橙） | `@color/primary` | `#FF7A2F` |
| 焦点描边 | `@color/ring` | `#FFB37A` |
| 主文字 | `@color/on_surface` | `#FFF3E6` |
| 次文字 | `@color/on_surface_variant` | `#C9B6A4` |
| 描边 | `@color/outline` | `#3B2D24` |
| 强调底上文字 | `@color/on_primary` | `#1A120C` |

- 尺寸基准：**960×540 设计 dp**（= 1920×1080px @ xhdpi，效果图基准画布），`ui/UiScale` 按屏宽/高比例换算（`factor = min(w/960, h/540)`）。
  - 主盒 DBOX5C（1920×1080 @ 240dpi → 1280×720dp）→ factor = 1.3333：安全边距 48 设计 dp → 96px（5%）；效果图 62px 标题 → 41sp；86px 步骤字 → 57sp；长步骤（>120 字）42sp；小字号下限 12sp。
  - 其他密度（xhdpi 960×540dp、mdpi 640×360dp）自动按比例缩放，不写死 px。
- 焦点与橙色用法规范（0.2.2 起，详见 `PROGRESS.md`「焦点与橙色用法规范」「文字颜色全白 #FFF3E6；橙色仅焦点环」）：
  - **文字**：普通文本统一暖白 `#FFF3E6`（标题 / 按钮 / chip / Tab / 步骤 / 计时数字 / 卡片菜名与副标题 / 侧栏项等），**不用橙色或琥珀色文字**；仅少量次要说明保留灰暖色（`#C9B6A4` / `#9A8979`）；
  - **未聚焦**：所有按钮 / chip / Tab / 侧栏项一律深色底（`#2A1F18` / `#1D1814` / 透明）+ 细描边 + 暖白字，**不用橙色填充底**；
  - **聚焦**：唯一且明确的标记 = 橙色 ring 外环（`#FFB37A`，2dp，仅此一处使用橙色）+ `surface_focus` 亮底 + 轻微放大（1.03–1.05）；同一屏任何时刻只有一个焦点环；每页进入即有唯一初始焦点；
  - **选中**（筛选 chip / Tab / 侧栏项）：暖白粗体 + 低调深色底（`#2E231C`）+ 细线（`#6B5645`）/ 左侧 2dp 暖白细线，**无外环**；选中且聚焦时仍是完整焦点外环 + 放大；
  - **非交互标签 / 装饰**（Hero「今晚吃什么」kicker、状态 pill、品牌标）：深色底 + 细线 + 暖白文字 / 暖白小图标，不做橙色块；
  - 橙色（`#FF7A2F` / `#FFB37A`）只保留给焦点环 / 外描边 / 焦点外发光；进度条、勾选方块、侧栏细线均为暖白。
- 启动：`windowBackground=@color/bg`，`values-v31` 追加 `windowSplashScreenBackground=@color/bg`，避免冷启动白闪。

## 已知限制（首版）

- 步骤内嵌图片（9 处指向未入包的 `covers/extra/`）在详情页 / 做饭模式不显示。
- 厨房技巧（`tips.json` 19 篇）随包但不做页面。
- 不做份数换算、不恢复进程被杀后的计时中状态、计时提示无声音（Toast + 屏内横幅）。
- 无多语言；App 自更新不在本项目范围（联网只用于菜单数据包更新检查）。
- 明文 HTTP 只在 **debug** 构建放开（内网联调用）；正式 release 只走 HTTPS。上机联网验证与 GHCP 面板 / 深链真机验证仍留给主盒复验（本轮不操作盒子）。
- 步骤内嵌图片 / 附加内容里的本地图片 markdown（`![说明](./x.jpg)`）不做图片渲染，按文字清洗（显示「说明」或去掉）。
- 搜索页只有字母键盘（A–Z + 空格/删除/清空），不能直接输入中文；中文菜名用热门词 chip 或拼音首字母 / 全拼搜索。
- GHCP 面板只做 9 卡 `media_grid`（旧宿主回落 `media_row` 6 卡）；面板块图的最终渲染（焦点环颜色、`showCaption` 渐变、图标 / 缩略图观感）由宿主控制，需上机核对。
- 0.2.9 W4 整改未上机验证（按约定本轮不操作盒子）：安全区 / 顶栏 / 分类侧栏 / 设置页 ScrollView 焦点滚动 / 搜索页尾词对齐需主盒截图复验（W4-14 留协调者 / W5）；控件高度 22–25 设计 dp 仍低于 44 Android dp（W4-23 保持未改）；Hero kicker「今晚吃什么」与面板 `daily` 口径待协调者定（W4-25）。
- 0.3.0：外部 `menu-pack.zip` / `pack-manifest.json` 仍是旧（未清洗）数据，需 W1/W2 重打并重算 sha256/size；未改导出层 `export.py`（源头修复见 `out/export-py-notes.md`）；`image-audit.md` 换图未做；4 篇空 `summary`、13 对重复步骤等源数据瑕疵保留；真机 / 主盒复验待协调者安排。
- 0.3.0 自更新：`update.json` 与 `v0.3.0` Release（APK + update.json 同 Release、`/releases/latest` 指向 v0.3.0、`menu-packs` Release 设 `make_latest=false`）由 W1 发布；**`update.json` 的 size/sha256 必须用最终 release APK（34,790,457 B / `aa536be7…57c7`）真值**；App 内「检查应用更新 → 下载 → 安装 → 重开 0.3.0」与「安装未知应用」授权页待 W5 主盒实测；低速换镜像 / 4 段并行实际速度待主盒确认。
- 0.3.0 封面：41 道成品图替换封面许可均为 `unknown (web)`（来源网页公开图片、未标注明确许可，仅作菜品示意图；sourcePageUrl/imageUrl/site/note 已记录，逐图见 `attribution.json`）；如需可商用素材需另行替换；主封面许可统计随之为 Unlicense 148 / CC BY-SA 88 / CC BY 48 / CC0 23 / 公有领域 4 / 网页来源未标注 63。
- 0.3.1 搜索页：键盘「阶梯对称式」居中置底（含功能行）与删行尾热门词已通过纯函数几何 + 源码护栏单测验证，但**未上机**（按约定不操作盒子）：首行/末行/最左/最右焦点环与 1.05× 放大实际观感、上下两区比例待主盒复验；`update.json` 与 Release 由协调者发布（v0.3.1 的 size/sha256 用 `02-apks\HowToCookTV_v0.3.1-release.apk` 真值）。
- 详见 `PROGRESS.md`「v0.3.0 合入 W2 清洗/护栏/许可」「0.2.9 W4 UI 整改」「0.2.8 GHCP 面板 + 深链」「0.2.7 搜索页改版」「0.2.7 补充：检查更新 404/超时修复」「0.2.6 小修复包」与「0.2.5 菜单数据包更新链路」。

## 0.4.0-dev（四模块开发包）· 搜索页「结果与键盘重合」修复

> 只改 UI 侧：`SearchActivity.kt` + `ui/UiComplianceTest.kt` + `app/build.gradle.kts` 版本号（versionCode **14** / versionName **0.4.0-dev**）+ 文档；不动 `data/`、`logic/` 与 GenTV 面板 / 深链文件。不做 QA / gatekeeper / 双盒，debug APK 交操作者手测。

- **根因**：`FocusableScrollView` 全局默认 `clipChildren=false`（详情 / 做饭页需要它让焦点放大不被裁），搜索页 `resultsScroll` 又 `clipToPadding=false` → 结果超过一屏时画到自身 bounds 之外压到键盘上；顶部「候选：……」摘要行还与结果列表重复。
- **修法**：`resultsScroll` **仅本页** `clipChildren = true` + `clipToPadding = true`（全局默认不改），底部内边距 `RESULT_BOTTOM_GAP_DP = 14` 设计 dp → 最后一条结果停在键盘上方；键盘改「停靠区」= 通栏不透明底 `bg_sunken` + 顶部 1 设计 dp `outline` 细分隔线 + `keyboardPanel`（只含按键）；纵向三段 = 顶栏固定 → 结果 / 热门区 `weight=1` → 键盘停靠区 `wrap_content`；删除顶部候选摘要行，右上角保留「命中 N 道」，结果行仍标「首字母 / 全拼 / 精确」等。
- **保留 0.3.1**：热门搜索只在未输入时上半屏出现一次、键盘无 tail chips、26 键 10/9/7 阶梯居中置底、功能行居中、无 T9 / 无常用食材、焦点链路（键盘↑→结果 / 热门、结果↓→键盘、BACK 结果→键盘→退出）与删除 / 清空 / 空格不变。
- **单测 / 构建**：离线 `:app:testDebugUnitTest` **215 条全绿**、`:app:assembleDebug` 通过（新增护栏 `UiComplianceTest.searchResultAreaClipIsolatedFromKeyboard`）。
- **交付 APK**：`02-apks/HowToCookTV_v0.4.0-dev-debug.apk`，**36,320,435 B**，SHA-256 `6341da6794f24d3b888f5aa40a2ecc4a1af267dca0f977c7a9bb82f7c3bc26a9`（vc14 / 0.4.0-dev；v0.3.x 归档未动）。

## 0.4.0-dev（B1）· 首页按 01-home 落地

> UI 侧独占：`MainActivity.kt`、新 `TipActivity.kt`、`ui/**`（`HomeContent` / `TipFormatter` / `HomeTableDialog` / `TvSurfaces` / `TvProgressBar` / `RecipeCoverView` 可选圆角）、`res/values/colors.xml`、`AndroidManifest.xml`、`CatalogActivity` 入口参数（初始筛选）；不动 `data/`、`logic/` 与 GenTV 面板 / 深链，不改 374 菜单 / 封面，不 git、不操作盒子。

- **先重打含逻辑层的 dev 包（步骤 0）**：离线单测 222 全绿 + `assembleDebug` 通过，覆盖归档 36,467,099 B / SHA-256 `57570e13faedfdf790569d36c9762a9bfd6a49eb2e4238ebb08f480f1be137c0`（含 Worker A 的 tonightMenu / TableComboPicker / TipOfDay / AIR_FRYER / CookSpeech / PanelLeadPicker）；随后被 B1 的包覆盖。
- **顶栏（固定）**：`HowToCook TV` + `HH:mm · 早饭/午饭/晚饭/夜宵时间` + 搜索入口「搜索菜名 / 首字母」+ `● 离线 · 374 道`。
- **左侧栏**：推荐（active，1.5 设计 dp 暖橙指示条）/ 分类 / 收藏 / 最近 / 搜索 + 底部设置（沿用图标 + 标签样式）。
- **第一行**：Hero「今晚吃什么」（`TonightPicker` + `RecipeMeta.metaLine` + 2 行简介 + `▶ 开始做饭` / `换一道` + 199×142 成品图）＋「一桌菜」卡（`TableComboPicker.pick(excludeUid=当前 Hero, previous=上次)`，3 张封面 + 菜名 + `荤 · 40 分钟` + `换一桌`）；`store.tonightMenuUids()` 非空 → 标题 `今晚菜单 · 我选的菜`、最多 3 道 + `还有 N 道` + `清空`（确认弹窗）；每道菜进详情。
- **第二行**：「继续做饭」最近 3 条进度卡（封面 + `步骤 x / y · p%` + 细进度条，点击恢复做饭；无进度整行隐藏）＋「今日小技巧」卡（`TipOfDay.pickToday`：`今日小技巧 · N 分钟` + 标题 / 摘要 2 行 + `查看技巧 ›` → 新 `TipActivity`：返回 + 标题 + `TipFormatter` 清洗后正文可滚、字号 ≥24px、只读、无上下篇）。
- **第三行「按场景找」6 场景**：30 分钟内 → Catalog `WITHIN_30`；新手友好 → `BEGINNER`；空气炸锅 → `AIR_FRYER`（分类页第 6 chip 自动出现，不挤爆）；早餐 → 分类 `breakfast`；汤与粥 → 分类 `soup`；一桌菜 → `HomeTableDialog` 弹层（当前搭配 / 今晚菜单 + 换一桌 / 清空 / 关闭，复用 `TableComboPicker`，不新增频道）。
- **视觉 token（方案 §1）**：`bg #14100D` / `surface #1F1813` / `surface_focus #30231B` / 文字 `#FFF3E6`·`#C9B6A4`·`#9A8979` / 焦点环 `#FFB37A`（1.5 设计 dp = 3px）/ 任何未聚焦按钮不橙底；`ui/TvSurfaces` 卡片玻璃渐变 + 轻暖光；每屏唯一焦点环，无内部设计标签。
- **焦点链**：顶栏搜索 ↔ Hero → 一桌菜（换一桌/清空 + 3 道菜）→ 继续做饭 → 今日小技巧 → 场景卡；每行最左 ← 回左栏对应项；末行 ↓ 停住；`wireFocus()` 每次渲染后重接；返回首页按 tag 恢复焦点。
- **单测 / 构建**：新增 `HomeContentTest` 10 条 + `UiComplianceTest.homeFollowsV040Design`；离线 `:app:testDebugUnitTest --rerun` **233 条全绿**、`:app:assembleDebug` 通过。
- **交付 APK**：`02-apks/HowToCookTV_v0.4.0-dev-debug.apk`（覆盖步骤 0 包），**36,671,188 B**，SHA-256 `285894bd5406bd6860af10145d88ec0e8a0f1bf63028f8ec890c57daeb93d30e`（vc14 / 0.4.0-dev；Manifest 注册 `TipActivity`）。
- **后续**：详情页（加入今晚菜单 / 来源与许可 / 小技巧）与做饭模式（TTS / 计时环）留 B2 / B3；首页不显示收藏 / 省时菜行（按 01-home）。
