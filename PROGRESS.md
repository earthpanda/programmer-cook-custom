# PROGRESS · HowToCook TV

## 阶段 2a（工程骨架 + 数据层 + 主题基线 + 最小可启动主界面）—— 完成

日期：本轮交付。工程目录尚无 `.git`（未 init、未 commit、未建远端）。

### 1. 完成项

| 项 | 结果 |
|---|---|
| Gradle 工程 | `settings.gradle.kts` / `build.gradle.kts` / `gradle.properties` / `gradlew` + `gradle/wrapper`（Gradle 8.13，wrapper 自参考工程复制）/ `app/` |
| 命名与 SDK | namespace = applicationId = `com.yexingyu.howtocook.tv`；minSdk 26 / targetSdk 35 / compileSdk 37；versionCode 1 / versionName `0.1.0`；`kotlin { jvmToolchain(17) }` |
| 显示名 | `HowToCook TV`（debug 与 release 同名，`strings.xml` 单一来源） |
| 签名 | `signingConfigs.create("shared")`，debug 与 release 共用；`keystore.properties` 按 环境变量 → local.properties → 工程根 → 本机固定目录 顺序查找，`storeFile` 相对 properties 目录解析；keystore 不入工程目录 |
| `.gitignore` | `*.jks`、`keystore.properties`、`local.properties`、`build/`、`.gradle/`、`.kotlin/`、`build-logs/` |
| assets | `app/src/main/assets/data/`：recipes / tips / search-index / placeholder 四个 JSON；`assets/covers/` 177 张卡片 WebP；`assets/covers/full/` 177 张大图 WebP；共 15,566,575 B |
| 数据模型 | `HowToCookModels.kt`：`RecipesFile` / `Recipe` / `CoverInfo` / `Steps(Sections+Flat)` / `SearchIndexFile` / `TipsFile` / `PlaceholderFile` 等，全部字段带默认值 + `ignoreUnknownKeys` |
| 仓库 | `RecipeRepository`：全部 / 按 id / 按 asciiId / 按分类 / 按食材 / 搜索 / 分类计数 / 封面状态计数 / 随机「今晚吃什么」/ 占位配色；`AssetSource` 抽象让 Android assets 与 JVM 目录共用同一套逻辑 |
| 单测 | 20 条（`RecipeRepositoryTest` 17 + `PlaceholderPaletteTest` 3），全绿 |
| 主题基线 | `colors`（深色暖调 token + 语义色）/ `dimens`（安全边距、网格、详情两栏、焦点、间距）/ `integers`（网格列行数、焦点缩放）/ `styles`（15 级字阶）/ `themes`（`Theme.HowToCookTv`） |
| 占位封面 | `PlaceholderCoverView` + `PlaceholderIconArt`：分类渐变 + 45° 斜纹 + 10 类线稿图标 + 首字水印（26%）+ 底部 4px 色条 + 右上角标（字号下限 12sp） |
| 最小主界面 | `MainActivity`（LAUNCHER + LEANBACK_LAUNCHER、landscape、TV banner）：深炭底 + `HowToCook TV` + 后台加载后显示「已加载 374 道菜谱」 |
| 图标 / banner | 自适应图标（矢量前景：碗 + 蒸汽）；`drawable-xhdpi/tv_banner.png` 640×360（= 320×180dp @ xhdpi） |
| 构建 | `:app:assembleDebug` 通过（日志 `build-logs/assembleDebug.log`）；额外验证 `:app:assembleRelease` 通过（`build-logs/assembleRelease.log`） |
| 单测运行 | `:app:testDebugUnitTest` 通过（`build-logs/testDebugUnitTest.log`） |
| APK 归档 | `02-apks/HowToCookTV_v0.1.0-debug.apk`，18,656,937 B，SHA-256 `978766f511e4efadfea27119cfb63bc67bb01333aa323bf881e2a65a2c56ae94` |

### 2. 构建与单测关键日志行

`assembleDebug.log`：

```
> Task :app:compileDebugKotlin
> Task :app:packageDebug
> Task :app:assembleDebug
BUILD SUCCESSFUL in 39s
39 actionable tasks: 9 executed, 30 up-to-date
```

`testDebugUnitTest.log`：

```
> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 25s
28 actionable tasks: 2 executed, 26 up-to-date
```

单测结果（`app/build/test-results/testDebugUnitTest/*.xml`）：

```
com.yexingyu.howtocook.tv.data.RecipeRepositoryTest   tests=17 failures=0 errors=0 skipped=0
com.yexingyu.howtocook.tv.data.PlaceholderPaletteTest tests=3  failures=0 errors=0 skipped=0
```

`assembleRelease.log`（额外验证，产物 `app/build/outputs/apk/release/app-release.apk` 17,357,267 B，未归档）：

```
BUILD SUCCESSFUL in 1m 7s
51 actionable tasks: 51 executed
```

构建命令（环境变量 `JAVA_HOME` 指 JDK 17、`ANDROID_HOME` 指 SDK）：

```
gradlew.bat --no-daemon --console=plain --offline -Pkotlin.incremental=false ^
  -Pkotlin.compiler.execution.strategy=in-process :app:assembleDebug
gradlew.bat --no-daemon --console=plain --offline -Pkotlin.incremental=false ^
  -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest
```

构建后核对：`Get-Process java` 无残留进程（`--no-daemon` 的单次守护进程已退出）。

### 3. APK 事实核对（aapt2 / apksigner / zip 列表）

- `package: name='com.yexingyu.howtocook.tv' versionCode='1' versionName='0.1.0' compileSdkVersion='37'`
- `application-label:'HowToCook TV'`；`launchable-activity` 与 `leanback-launchable-activity` 均为 `com.yexingyu.howtocook.tv.MainActivity`
- banner：`res/drawable-xhdpi-v4/tv_banner.png`；图标：`res/mipmap-anydpi-v26/ic_launcher.xml`
- `uses-feature-not-required: android.hardware.touchscreen / android.software.leanback`；`uses-feature: android.hardware.screen.landscape`
- 签名：`apksigner verify --print-certs` → `certificate SHA-256 digest: 07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7`（与团队统一 key 一致）
- APK 条目：`assets/data/` 4 个 JSON、`assets/covers/` 177 张 WebP、`assets/covers/full/` 177 张 WebP、`extra` 0 张
- 中文资产文件名在 zip 内以 UTF-8 原始字节存储（354 个封面路径全部可按 `cover.file` / `cover.fullFile` 直接解析）

### 4. 关键决策

1. **包名 / 版本**：`com.yexingyu.howtocook.tv`，`0.1.0`(1)，与操作者给定一致；release 与 debug 同为 `HowToCook TV`。
2. **compileSdk 37**：构建**通过**，未下调。AGP 8.13.2 会给出「已测试到 36.1」的提示性警告（非错误），日志已保留；后续如需消警可在 `gradle.properties` 加 `android.suppressUnsupportedCompileSdk=37.0`。
3. **依赖**：全部取自本地 Gradle 缓存（`modules-2` 已核对），**没有引入需要联网下载的新依赖**；未加 okhttp / webkit / zxing / 播放 SDK 等本项目用不到的库。
4. **签名回退顺序**：`HOWTOCOOKTV_KEYSTORE_PROPERTIES` 环境变量 → `local.properties` 的 `releaseSigningProperties` → 工程根 `keystore.properties` → 本机固定目录 `02-keys/keystore.properties`。本机用 `local.properties`（不入库），所以源码里没有本机绝对路径被硬编码（仅第 4 级回退写在 `app/build.gradle.kts` 里，若日后要公开仓库建议删掉该回退）。
5. **assets 路径**：JSON 放 `assets/data/`，封面放 `assets/covers/`（含 `full/` 子目录），使 `recipes.json` 里的 `cover.file`（`covers/xxx-480.webp`）与 `cover.fullFile`（`covers/full/xxx-960.webp`）**原样可直接解析**，不改 JSON、不改文件名。
6. **`covers/extra/` 不随包**：172 张 WebP，2,991,362 B（约 2.85 MiB）。理由：首版只展示卡片封面与详情大图，`extra` 仅在 `cover.images[1..]` / 步骤图里被引用，阶段 2b 如要用「步骤图」需要再决定是否入包。当前 `steps[].images[].file` 有 9 处指向 `covers/extra/`，**这些步骤图在 APK 内暂时不可解析**（已知缺口，见 §6）。入包素材合计 15,566,575 B（卡片 3,447,982 + 大图 8,979,704 + JSON 3,138,889）。
7. **测试口径**：单测不依赖 Robolectric/真机 —— 用 `DirectoryAssetSource` 直接读 `app/src/main/assets`（与打包进 APK 的是同一份文件），既验证解析又验证文件存在性。
8. **数据层抽象**：`AssetSource` 接口 + `AndroidAssetSource` / `DirectoryAssetSource`，让「374 条加载、封面路径、分段步骤、搜索」都能在 JVM 单测里跑。
9. **占位配色取值**：用 `placeholder.json` 的 **paletteA**（`gradient` 两色 + `accent` + `tint` + `icon.slug`），与效果图定稿一致；`fallback` 用文件里的「未知」配色，文件缺失时回退到内置的 `DEFAULT_FALLBACK`。
10. **主题父类**：用平台 `@android:style/Theme.Material.NoActionBar`，不依赖 appcompat 主题（appcompat 只是 leanback 的传递依赖，不直接用）。
11. **构建失败复盘**（已修）：`HowToCookModels.kt` 的 KDoc 里写了 `assets/data/*.json`，`/` 紧跟 `*` 触发 Kotlin 的**嵌套块注释**，导致 `Unclosed comment`；`0xFF000000` 在 Kotlin 里是 Long，`or` Int 报类型不符。两处均已改。

### 5. 单测覆盖清单

`RecipeRepositoryTest`：

- 374 条全部加载，id 唯一，10 分类 / 374 搜索条目 / 19 篇 tips 一致
- `coverStatus` 计数：177 `has-cover` + 197 `placeholder`（合计 374）
- 177 条 `cover.file` / `cover.fullFile` 非空、格式为 `covers/**-480.webp` / `covers/full/**-960.webp`，且在 assets 中**确实存在**；`covers/` 与 `covers/full/` 各 177 张、且与数据引用集合完全相等（无多余文件）
- 197 条 placeholder 菜谱无 `cover.file`，`cover.placeholder.style = category-glyph`，首字为单字符
- `steps.flat` 每条菜谱可访问：`index` 连续、`sectionIndex` / `rawIndexInSection` / `sectionTitle` 与 `steps.sections` 逐条对应；**带分段标题的菜谱 = 66 篇**；`地三鲜` 3 段 21 步分段索引逐一核对
- 计时器数据：拔丝土豆第 2 步 `300s / 420s`（做饭模式计时器数据源）
- 搜索「红烧」：菜名命中 11 条且排在前面；搜索「鸡蛋」：菜名命中 15 条 + 食材命中补充，前 15 条均为菜名命中；`recipesByIngredient("鸡蛋") == 79`
- 首字母 `bstd` → 拔丝土豆；拼音前缀 `hongshao` 命中 7 条；T9 `2783` 命中；别名「酸梅汤」命中「酸梅汤（半成品加工）」
- 空串 / 空白 / 不存在关键词返回空
- 分类计数与声明值一致、合计 374（荤菜 111 / 素菜 65 / 主食 59 / 水产 28 / 早餐 25 / 汤 24 / 饮料 23 / 甜品 19 / 酱料 10 / 半成品 10）
- 分类过滤、按 id / asciiId 查询、未知 id 返回 null
- 随机「今晚吃什么」50 次均落在真实菜谱内且 `excludeId` 生效
- `placeholder.json` 10 分类齐全、渐变两色、配色解析正确、未知分类走 fallback
- 首字规则 4 个样例（西红柿炒鸡蛋→西、B52轰炸机→B、Mojito莫吉托→M、酸梅汤（半成品加工）→酸）与导出值一致
- 搜索索引 374 条与菜谱 id 集合相等；`ingredientFacets` 159 条；`hotKeywords` 12 条且 id 均可解析
- tips 19 篇可读（含 table 块），本轮不展示

`PlaceholderPaletteTest`：色值解析（6 位 / 8 位 / 3 位 / 非法 / 默认值）、首字规则、分类配色与 fallback 解析。

### 6. 已知缺口 / 注意事项

1. **步骤图指向 `covers/extra/`**：`steps[].images[].file` 有 9 处引用 `covers/extra/*.webp`，该目录按本轮决定未入包；阶段 2b 做步骤图时需补包或改为占位。`cover.images[1..]` 同样指向 `extra`（详情页多图功能一并受影响）。
2. **未真机验证**：本轮只做到「离线构建 + 单测通过 + APK 清单/签名核对」，**没有装到盒子上跑过**（没有做 `adb install`、截图、`uiautomator dump`、logcat 检查）。上机验收放到阶段 2b 或操作者指定的时间。同因：`PlaceholderCoverView` 可通过编译、配色与首字规则有单测，但**绘制效果尚未在真机/截图上验证**；主界面也未把它挂到布局里（本轮不要求）。
3. **跳过静态检查**：离线构建下未跑 lint / ktlint（`assembleDebug` 不触发 `lint`），`screenOrientation="landscape"` 等 lint 提示未处理。
4. **release 未做混淆**：`isMinifyEnabled = false` + `isShrinkResources = false`（与团队规则一致），`proguard-rules.pro` 只预留 serialization 规则。
5. **APK 体积**：18,656,937 B，其中 assets 15,566,575 B（占大头的是 177 张详情大图 8,979,704 B）。若后续要瘦身，可考虑 `full/` 只在详情页加载时用 480 图兜底或二次压缩。
6. **`placeholder.json` / `tips.json` 的 `surface-focus`、`outline` 等色值与 tv-design-rules §F 的旧提案（`#121110` 系列）不同**：操作者定稿为 recommendations §0.2 的 `#17120F` 系列，本轮 colors.xml 采用定稿值，旧提案仅作参考保留在 seed 里。
7. **上游数据里的中文标签**：`recipes.json` / `search-index.json` 的 `tags` 里有表示「快、简单」的二字标签（拼音 kuai-shou，共 30 余条菜谱带该标签），属上游**数据**而非项目命名；做命名 grep 时需排除 `app/src/main/assets`。
8. **workspace 沙箱**：本机 sandbox 对工作区目录授权失败（`SetNamedSecurityInfoW failed (Win32 5)`），本轮所有命令以 escalated（danger-full-access）执行；与工程本身无关。

### 7. 下一阶段（2b）待办

1. 首页（方向 A 行式）：左侧图标栏（96px 收起态）+ 顶部 Tab（推荐 / 分类 / 收藏 / 最近）+ 「今晚吃什么」Hero（大卡 + 开始做饭 / 换一道 + 1/8 分页）+ 两行横滚（继续做饭·最近看过 / 收藏）；每行 5 卡。
2. 分类页：左侧 11 项分类（带计数）+ 5×3 网格；焦点 scale 1.05 + 3dp `ring` 描边 + 8dp 光晕；`PlaceholderCoverView` 接入 `RecyclerView` 的 item 卡（有图走 Glide 加载 `cover.file`，无图走占位）。
3. 菜谱详情页：左 320dp / gap 32dp / 右 512dp 两栏；元信息（时间 / 难度 / 热量）、食材清单、步骤列表、主 CTA「开始做饭」。
4. 做饭模式：32sp 大字分步（>120 字降 28sp）、内嵌计时器（`steps[].timers[]` 已有 seconds/secondsMax/action）、`FLAG_KEEP_SCREEN_ON`、离开确认与进度保存、最多 5 个并行计时。
5. 搜索页：全屏 + 输入法/内置 T9 + 拼音首字母候选 + 热门/最近 chips（数据层 `search()` 已可直接接；`hotKeywords` / `ingredientFacets` / `t9Map` 已可读）。
6. 收藏 + 最近观看：本地持久化（SharedPreferences / 文件），首页两行与左侧栏入口；焦点记忆与恢复。
7. 上机验证：`adb install`、截图、`uiautomator dump`、logcat 无 FATAL，记录进 `03-test/HowToCookTV-TEST.md`。
8. 建 GitHub 仓库（操作者已确认「后再建」）：首次提交前删掉 `app/build.gradle.kts` 里的本机固定路径回退，改用环境变量/local.properties。

---

## 阶段 2b（首版全部功能页面：首页 / 分类 / 详情 / 做饭模式 / 收藏·最近 / 搜索 / 设置）—— 完成

日期：本轮交付。版本 `versionCode=2` / `versionName=0.2.0`。工程目录仍无 `.git`（未 commit、未 push）。

### 1. 完成项

| 项 | 结果 |
|---|---|
| 首页（推荐） | 左 48dp 图标栏（推荐/分类/收藏/最近/搜索 + 底部设置）+ 顶部品牌 `HowToCook TV` + Tab（推荐/分类/收藏/最近）+ 搜索入口 + 「离线 · 374 道菜谱」；Hero =「今晚吃什么」大卡（橙底 pill + 菜名 + 元信息 + 简介 1 行 + 主 CTA「▶ 开始做饭」→ 直接进做饭模式 + 次 CTA「换一道」不重复当前 + 右侧 16:9 封面/占位）；行 1「继续做饭」（最近观看 + 步骤 x/y + 百分比 + 封底进度条，空时引导卡）；行 2「收藏」（空时「去分类逛逛」引导卡）；行 3「省时菜 · 15 分钟内」；进入时初始焦点落在 Hero 主 CTA |
| 分类页 | 左分类栏（全部 374 + 10 类及计数 + 最近观看/收藏/设置）+ 顶部筛选 chip（全部 / 30 分钟内 / 难度 ≤2 / 15 分钟内 / 新手友好）+ 4 列 × 3 行 = 12 卡/页网格 + 页脚「共 N 道 · 第 x / M 页」；D-pad 到网格左右边缘翻页（保持所在行）、L1/R1 翻页；返回详情后恢复页码与焦点（`onSaveInstanceState` + 焦点索引）|
| 详情页 | Hero 封面（`cover.fullFile` 960×540 或占位）+ 菜名 + 元信息（难度★ · 大卡 · 约 X 分钟 · 分类）+ 简介 + 主按钮「▶ 开始做饭」+「收藏/已收藏」；两栏：左 320dp（必备原料（保留 `###` 分组）/ 工具 / 计算原文），右 512dp（操作步骤按 `steps.flat` 连续编号 + `###` 阶段小标题，附加内容）；两栏为可聚焦 `FocusableScrollView`，D-pad 上下滚动，焦点可到开始做饭/收藏，显式 nextFocus 链路 |
| 做饭模式 | 顶部「退出做饭」（Back/退出都走确认弹层）+ 菜名 + 分类·N 步·约 X 分钟·大卡 + 「● 屏幕常亮」pill + 离线 + 运行中计时器汇总；进度段条 +「步骤 x / y」；备料页（原料/工具/用量清单，OK 勾选）；一屏一步（43 设计 sp ≈ 57sp 大字，>120 字降到 30 设计 sp 并可在滚动容器内滚动；时间/火候关键词橙色高亮）；◀▶ 或 OK 翻步，底部「上一步/下一步」按钮带相邻步骤摘要；计时器面板（来自 `steps[].flat[].timers`，大数字 + 多计时器 chip + 开始/暂停 + 重置 + 1 分钟；结束 Toast + 屏内横幅，**不自动翻页、不自动跳步**；跨步骤并行计时）；进入即 `FLAG_KEEP_SCREEN_ON`，退出清除；每步进度写本地，退出/重进恢复；完成页（用时/步数/返回首页/再做一个/收藏这道菜）|
| 收藏 + 最近 | 本地状态 `UserState`（收藏 / 最近观看 / 做饭进度 / 设置）序列化成一个 JSON，`AtomicFileBackend` 先写 `.tmp` 再 rename 原子替换（`filesDir/howtocook-user-state.json`）；最近观看含时间、步骤进度、百分比（上限 30 条，按时间倒序去重）；收藏来自详情页按钮 + 任意菜谱卡长按 OK，两者同源即时同步；收藏页 / 最近页可清空（确认弹层）；空态引导 |
| 搜索页 | T9 九宫格 3 列 × 4 行（1 无字母 / 2 ABC / 3 DEF / 4 GHI / 5 JKL / 6 MNO / 7 PQRS / 8 TUV / 9 WXYZ / 0 空格 / 删除 / 清空）+ 顶部输入显示串与「命中 N 道」+ 候选行；实时刷新结果（菜名、别名、拼音首字母 / 全拼 / T9、食材、标签）；未输入时热门搜索（12 词）+ 常用食材（top 20）chips；无结果显示空状态 + 建议；结果行 OK 进详情、长按 OK 收藏；九宫格与结果之间 D-pad 切换 |
| 设置页（最小） | 版本号（v0.2.0 / versionCode 2）、应用信息、离线菜谱条数（374 / 10 类 / 177 有封面 / 197 占位）、数据来源、运行期零网络（无 INTERNET 权限）、本地数据条数、清空最近/收藏（确认）、返回首页；无登录/更新 |
| 全局 | 每屏底部提示条（键帽 + 说明 + 屏名）；Back 语义统一（做饭 = 确认退出；完成页/根页 = 回首页；其他返回上级）；每屏显式初始焦点；焦点态 = 缩放 1.05 + 3px ring 描边（#FFB37A）+ 8px 外发光（#FF7A2F 20%）+ 选中态橙条/橙底；无触摸依赖；安全边距左右 48 设计 dp（实机 96px = 5%）/ 上下 27 设计 dp |
| 尺寸换算 | `ui/UiScale`：以 960×540dp（1920×1080px @ xhdpi）为设计基准，`factor = min(w/960dp, h/540dp)`。主盒 1280×720dp → factor 1.3333：48 设计 dp → 64dp → 96px；效果图 62px 标题 → 41sp；86px 步骤字 → 57sp；全部 dp/sp 按比例缩放，不写死 px |
| 启动 Splash | `values-v31/themes.xml` 追加 `windowSplashScreenBackground` / `windowSplashScreenIconBackgroundColor` = `@color/bg`（深炭 #17120F），`windowSplashScreenAnimatedIcon` = 应用图标；API ≤30 沿用 `windowBackground=@color/bg`，消除冷启动白闪 |
| 主题 / 图标 | 新增 17 个矢量图标（导航 5 + 设置/火焰/播放/刷新/左右箭头/心形 实心·空心/星/退格/关闭/对勾/计时器）；主题与既有颜色 token 未变 |
| 命名清理 | `app/src/main/java`、`res`、`test`、README/PROGRESS、build.gradle 全文 grep 无禁用的品牌词（含子串；首页行标题用「省时菜」）；`assets` 里的上游数据标签未改动 |

### 2. 新增 / 修改文件

新增（main）：

- `data/UserState.kt`、`data/UserStore.kt`（收藏 / 最近 / 进度 / 设置 + `StorageBackend` / `MemoryStorageBackend` / `AtomicFileBackend`）
- `logic/T9.kt`（T9 映射 + 键位表）、`logic/SearchQueries.kt`（多词 AND / 命中标签）、`logic/CookingSteps.kt`（步骤展平 + `CookingTimers`）、`logic/StepHighlighter.kt`（时间/火候切段）、`logic/RecipeFilters.kt`（筛选 chip + 卡片副信息）、`logic/TonightPicker.kt`（今日确定性 + 换一道）、`logic/RecipeMeta.kt`（文案工具）
- 多源 / 菜单数据包预留（操作者补充要求，见 §9）：`data/SourceIds.kt`（默认源 + uid 规则）、`data/SourceMerge.kt`（多源合并/去重/按源筛选预留）、`data/MenuPack.kt`（`MenuPackManifest` / `MenuPackSource` / `MenuPackFiles` / `MenuPack` / `PackLocation`）、`data/MenuPackRepository.kt`（内置包 + `filesDir/packs/<packId>/` 外部包 + 活动包选择 + `PrefixedAssetSource`）、`data/CoverAssets.kt`（封面 URI 按数据包根解析）、`app/src/main/assets/data/menu-pack.json`（内置包 manifest：`builtin-v1` / packVersion 1 / howtocook / 374）
- `ui/UiScale.kt`、`ui/Ui.kt`（dp/sp/TextView 工厂/焦点缩放）、`ui/Shapes.kt`（背景/选择器/ColorStateList 工厂）、`ui/Widgets.kt`（主/次药丸按钮、chip、状态 pill、`SidebarItemView`）、`ui/FocusableCardView.kt`（焦点 ring + 缩放，`FocusableRowView`）、`ui/RecipeCoverView.kt`（Glide 封面 / 占位切换 + 进度条）、`ui/RecipeCardView.kt`、`ui/HintBarView.kt`、`ui/FocusableScrollView.kt`、`ui/TvActivity.kt`、`ui/TvConfirmDialog.kt`、`ui/PagedRecipeGrid.kt`（4×3 分页网格 + 翻页 + 焦点记忆）
- `CatalogActivity.kt`、`DetailActivity.kt`、`CookActivity.kt`、`CollectionActivity.kt`、`SearchActivity.kt`、`SettingsActivity.kt`
- `res/drawable/ic_*.xml` 17 个、`res/values-v31/themes.xml`

修改：

- `MainActivity.kt`（重写为完整首页）、`HowToCookApplication.kt`（新增 `userStore` 单例）
- `data/RecipeRepository.kt`（搜索新增拼音首字母中段命中 `initials.contains`（+280）与 `initialsT9.contains`（+260），使 `hsr` 命中「简易/南派/湖南家常/徽派红烧肉」；新增 `recipesByIds`）
- `app/build.gradle.kts`（versionCode 2 / versionName 0.2.0）、`AndroidManifest.xml`（注册 6 个新 Activity，均 landscape、非 exported；MainActivity `launchMode=singleTop`）
- `PROGRESS.md`、`README.md`

删除：`app/src/main/res/layout/activity_main.xml`（2a 遗留，2b 改为纯代码构建视图，不再用 ViewBinding 布局）。

新增（test）：`data/UserStoreTest.kt`(10，含旧 `recipeId`→`uid` 迁移 1 条)、`data/MenuPackRepositoryTest.kt`(4，多源字段/uid/pack 仓储/外部包优先级/包默认源归一)、`logic/SearchLogicTest.kt`(6)、`logic/CookingStepsTest.kt`(6)、`logic/StepHighlighterTest.kt`(4)、`logic/RecipeFiltersTest.kt`(3)、`logic/TonightPickerTest.kt`(4)、`logic/RecipeMetaTest.kt`(4)。（连同既有 `PlaceholderPaletteTest` 3 + `RecipeRepositoryTest` 17，共 61 条）

补充改动（多源 + 数据包预留，第二轮）：`data/AssetSource.kt`（接口新增 `uri(path)`；`DirectoryAssetSource.uri` = `file://<abs>`；`AssetPaths` 指向 `MenuPackFiles`）、`data/AndroidAssetSource.kt`（可选 assets 前缀 + `uri` = `file:///android_asset/<rel>`）、`data/HowToCookModels.kt`（`RecipesFile.sourceId`；`Recipe` 新增 `sourceId/sourceUrl/sourceAuthor/license/licenseName/licenseUrl` 与派生 `uid`、`effective*` 元数据；`SearchEntry.sourceId/uid`）、`data/RecipeRepository.kt`（构造参数 `files: MenuPackFiles` + `defaultSourceId`；`recipeByUid/recipesByUids/recipesBySource/sourceIds/packFileUri/coverUri`；`loadCatalog` 按包归一 sourceId）、`data/UserState.kt` + `data/UserStore.kt`（收藏/最近/进度改用 `uid` 键，旧 `recipeId` 条目读取时自动迁移）、`ui/RecipeCoverView.kt`（Glide 改走 `CoverAssets.uriFor`）、`HowToCookApplication.kt`（`menuPacks` / `activePack` / `rememberActivePackId` / `CoverAssets.install`）、6 个 Activity 的 `store.*` 调用改传 `recipe.uid`、`SettingsActivity` 增加「数据包」信息行。

### 3. 构建与单测关键日志行

`assembleDebug.log`：

```
> Task :app:packageDebug
> Task :app:assembleDebug
BUILD SUCCESSFUL in 24s
39 actionable tasks: 5 executed, 34 up-to-date
```

`testDebugUnitTest.log`：

```
> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 30s
28 actionable tasks: 2 executed, 26 up-to-date
```

单测结果（`app/build/test-results/testDebugUnitTest/*.xml`，共 **61** 条，0 失败）：

```
com.yexingyu.howtocook.tv.data.MenuPackRepositoryTest    tests=4  failures=0
com.yexingyu.howtocook.tv.data.PlaceholderPaletteTest    tests=3  failures=0
com.yexingyu.howtocook.tv.data.RecipeRepositoryTest      tests=17 failures=0
com.yexingyu.howtocook.tv.data.UserStoreTest             tests=10 failures=0
com.yexingyu.howtocook.tv.logic.CookingStepsTest         tests=6  failures=0
com.yexingyu.howtocook.tv.logic.RecipeFiltersTest        tests=3  failures=0
com.yexingyu.howtocook.tv.logic.RecipeMetaTest           tests=4  failures=0
com.yexingyu.howtocook.tv.logic.SearchLogicTest          tests=6  failures=0
com.yexingyu.howtocook.tv.logic.StepHighlighterTest      tests=4  failures=0
com.yexingyu.howtocook.tv.logic.TonightPickerTest        tests=4  failures=0
```

构建命令（同上阶段，cmd 重定向写字节日志比 PowerShell `*>` 干净，后者是 UTF-16 且会在 ~180 列处折行）：

```
set JAVA_HOME=C:\Android\jdk17\jdk-17.0.21.1+2
set ANDROID_HOME=C:\Android\sdk
gradlew.bat --no-daemon --console=plain --offline -Pkotlin.incremental=false ^
  -Pkotlin.compiler.execution.strategy=in-process :app:assembleDebug > build-logs\assembleDebug.log 2>&1
gradlew.bat --no-daemon --console=plain --offline -Pkotlin.incremental=false ^
  -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest > build-logs\testDebugUnitTest.log 2>&1
```

### 4. APK 事实核对与归档

- 归档：`02-apks/HowToCookTV_v0.2.0-debug.apk`
- 字节数：**18,982,257 B**（2a 为 18,656,937 B；第一次 2b 包 18,922,669 B；本轮补多源/数据包预留后重打并覆盖归档，版本仍 0.2.0 / versionCode 2）
- SHA-256：`831ac5cfd16716c0295a745645117ed7a22abce316f6f91952d65adf7ca83fd6`
- APK 内 `assets/data/` 现在 5 个 JSON：recipes / search-index / placeholder / tips + `menu-pack.json`（964 B）
- `aapt2 dump badging`：`package: name='com.yexingyu.howtocook.tv' versionCode='2' versionName='0.2.0'`，`minSdkVersion 26` / `targetSdkVersion 35` / `compileSdkVersion 37`，`application-label:'HowToCook TV'`，`launchable-activity` 与 `leanback-launchable-activity` 均为 `MainActivity`，banner `res/drawable-xhdpi-v4/tv_banner.png`
- 清单：7 个 Activity（Main / Catalog / Detail / Cook / Collection / Search / Settings）
- 权限：无 INTERNET（仅 androidx 自动加的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）
- 签名：`apksigner verify --print-certs` → V3.0 Signer 证书 SHA-256 `07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7`（与 2a / 团队统一 key 一致）
- 合并后的 `values-v31/values-v31.xml` 已核对：`windowSplashScreenBackground` / `windowSplashScreenIconBackgroundColor` = `@color/bg`
- 资源：`drawable/ic_logo_flame`、`drawable/ic_nav_grid` 等 17 个矢量图标进包

### 5. 2b 关键决策

1. **首页 Hero =「今晚吃什么」**（操作者定稿）：覆盖 IA 文档里「继续做饭优先」的写法——「继续做饭」以行 1 出现，Hero 只做今晚吃什么（主 CTA 开始做饭 / 次 CTA 换一道）。
2. **组件化 UI（纯代码构建）**：本阶段页面多、尺寸需按屏宽比例缩放，改为 Kotlin 代码构视图 + `UiScale` 集中换算，删除 `activity_main.xml`（`viewBinding` 配置保留，后续要用可再用）。所有尺寸/字号都用设计 dp / 设计 sp 经 `UiScale` 换算，实机 1280×720dp（factor 1.3333）下：安全边距 48dp→96px、Hero 标题 41sp、做饭步骤 57sp / 长步骤 42sp，与效果图比例一致；xhdpi 960×540dp 下 factor=1 回落到设计基线。
3. **字号下限**：所有 `TextView` 工厂默认 `minSp = 12sp`（tv-design-rules #7/#45），效果图里 7–9 设计 sp 的小字（图标栏标签、角标、键帽）在实机会被夹到 12sp，保证 10-foot 可读。
4. **焦点态**：卡片 = `FocusableCardView` 自绘 3px ring（#FFB37A）+ 8px 半透明外发光（#FF7A2F 20%）+ scale 1.05 + translationZ 抬升；按钮 / chip / 侧栏项 = 状态列表 drawable 换描边 + scale 1.03–1.06；选中态 = 橙底深字 / 左侧 2dp 橙条（不只靠颜色区分）。
5. **滚动容器不抢焦点**：含可聚焦子项的滚动容器（首页 ScrollView / 横滚行 / 搜索结果 / 备料清单）设为不可聚焦，D-pad 只在按钮与卡片之间移动，容器负责把焦点子项滚进可视区；详情两栏与做饭步骤区没有可聚焦子项，则用 `FocusableScrollView` 自身接焦点（▲▼ 滚 35 设计 dp，到边界返回 false 把焦点交还系统，不设焦点陷阱）。
6. **分页网格**：分类页 / 收藏页 / 最近页共用 `PagedRecipeGrid`（4×3 = 12 卡/页）；左右到边缘翻页保持所在行，L1/R1 在 Activity `dispatchKeyEvent` 里统一处理；焦点索引存在 `focusedIndex`，从详情返回或重建后恢复。
7. **T9 搜索**：数字串直接走 `RecipeRepository.search` 的 T9 分支（`t9` 全拼 / `initialsT9` 首字母前缀）；另外补了拼音首字母「中段命中」与 `initialsT9` 中段命中，`hsr` 可命中「简易/南派/湖南家常/徽派红烧肉」（菜名带前缀），`474` 命中「徽派红烧肉」，`2783` 命中「拔丝土豆」；搜索为多词空格 AND（0 键输入空格）；热门词 / 食材 chip 直接命中关键词（中文子串）。
8. **计时器**：`ActiveTimer` 以 `SystemClock.elapsedRealtime()` 单调时钟计；跨步骤、多计时器并行（实测单步最多 4 个计时器、56 步有多个计时器、307 道菜带计时器）；结束只 Toast + 8 秒屏内横幅，**不自动翻页/不跳步**；计时数据源是 2a 已解析的 `steps[].flat[].timers`。
9. **进度与「继续做饭」**：`UserStore.updateProgress(uid, stepIndex, stepTotal)` 每步写盘（0 基下标、percent = (stepIndex+1)*100/total，整数；键为全局 `uid = sourceId:id`，见 §9）；做完/退出保留进度（退出走确认弹层），完成页调用 `clearProgress`（条目仍在最近观看里，但不再进「继续做饭」）；「继续做饭」行来自 `inProgressRecents()`。
10. **本地存储**：`UserState` 整体一个 JSON（收藏 / 最近 / 设置），`AtomicFileBackend`：写 `howtocook-user-state.json.tmp` → `renameTo` 覆盖（Windows 上退化为先删再改名）；解析失败回退空状态不崩（有单测）。`encodeDefaults=false` 下缺省字段不写盘，读回按默认值补齐。**键一律用全局 `uid = sourceId:id`**（见 §9），旧版只带 `recipeId` 的状态文件在读取时自动迁移成 `howtocook:<recipeId>`，下次落盘不再写旧字段。
11. **Hero 初始挑选**：首次进入按 `yyyyMMdd` 做确定性挑选（`Random(dateKey*31+17)`），同一天同一道菜；「换一道」= `TonightPicker.next(currentId)`，排除当前 + 最近 8 道；「再做一个」（完成页）经 `EXTRA_SHUFFLE` 让首页 `onNewIntent` 换一道。
12. **退出确认与清空确认**：`TvConfirmDialog` = 透明窗口 + 自绘面板（取消/确定，默认焦点在「取消」防误触，Back = 取消）；用于做饭退出、清空最近、清空收藏（收藏页 / 最近页 / 设置页）。
13. **启动 Splash**：补 `values-v31` 主题（API 31+），主盒 API 30 走既有 `windowBackground=@color/bg`。

### 6. 已知问题 / 未完成 / 风险项

1. **未上机验证（本阶段按约定不操作盒子）**：全部页面只在本地完成「离线构建 + 61 条 JVM 单测 + APK 清单/签名/资源核对」，**没有做 adb install、截图、uiautomator dump、logcat 检查**。视觉布局（尤其 1280×720dp 下的行高/留白/字号观感、焦点放大是否被裁切、Glide 加载 `file:///android_asset/...` 中文文件名是否正常）需主盒实测确认。
2. **Glide 加载 assets 中文文件名**：`RecipeCoverView` 用 `Glide.with(this).load("file:///android_asset/$path")`（177 张卡片 + 详情/hero 大图，路径含中文）。Glide 4.16 走 `AssetUriLoader`，理论上支持；单测无法覆盖，需主盒看 177 条有封面菜谱的卡片与详情大图是否都显示。若个别设备异常，兜底方案：改为 `BitmapFactory.decodeStream(assets.open(path))` + 本地 LruCache。
3. **步骤内嵌图片未渲染**：9 处 `steps[].images[].file` 指向 `covers/extra/`（2a 未入包），本阶段详情页与做饭模式都不显示步骤图；如后续要做步骤图，需把 `covers/extra/` 入包（172 张 ≈ 2.85 MiB）或改为占位。
4. **「今日推荐」与 GHCP 面板 deep link 未做**：IA §1.3 的面板 9 卡与 `howtocooktv://` 路由不在 2b 范围（操作者首版功能清单未列）；Hero 的确定性挑选逻辑（`TonightPicker.pickForDate`）已备好，后续接 deep link 可直接复用。
5. **「换一道」在全部 374 道里挑**：未限制「有封面且难度 ≤3」（IA 的 ③ 口径），因为操作者要求「随机（确定性+可换）今晚吃什么」；如要过滤，改 `TonightPicker.pickForDate/next` 的候选池即可。
6. **分类 chip「下饭」「一锅出」未做**：数据里没有可直接派生的标签（`tags` 只有 凉拌/微波炉/炒/炖/…/烤箱/蒸锅/高压锅），本阶段筛选 chip 为 全部 / 30 分钟内 / 难度 ≤2 / 15 分钟内 / 新手友好。
7. **份数换算未做**：备料页按 `calculation.rawLines` 原文展示（操作者未要求，IA 列为 P1）。
8. **计时器不跨进程保活**：切到别的 App 再回来计时器仍在（同一进程内 Handler 继续跑），但进程被杀后只恢复步骤进度、不恢复计时中状态（`endAtElapsed` 未落盘）；计时提示无声音（只 Toast + 屏内横幅）。
9. **「再做一个」走 `MainActivity` `singleTop`**：完成页「再做一个」用 `CLEAR_TOP|SINGLE_TOP` 回到首页并 `onNewIntent` 触发换一道；若系统把 MainActivity 销毁重建则退化为按日期挑选（仍可用）。
10. **焦点细节待上机打磨**：卡片 scale 1.05 在网格列距 12dp / 行距 8dp 下靠 `clipChildren=false` 溢出展示；最外列卡片放大后可能贴到屏幕安全边距（分类页网格宽 4×170+3×12=716 设计 dp，右侧余量 46 设计 dp，溢出 8.5 设计 dp，仍在安全区内）；混合了「第一步」焦点落点（详情页开始做饭、做饭模式步骤区、搜索页键 2、设置页返回首页）需按遥控器实感微调。
11. **搜索页 `1` 键**：按 design「1 无字母」只弹 Toast 不改变输入；`0` 空格在多词时按 AND 求交；不支持中文手写/软键盘（TV 无 IME 需求）。
12. **lint 未跑**：离线构建不触发 lint（与 2a 一致）；`compileDebugKotlin` 只有 4 条无害警告（`CookActivity.kt:697 No cast needed`、`DetailActivity.kt:163/168 Elvis 恒为左值`、`RecipeCoverView.kt:88 @JvmOverloads` 无默认参）。
13. **workspace 沙箱**：本机 sandbox 对工作区目录授权仍失败（`SetNamedSecurityInfoW failed (Win32 5)`），所有命令以 escalated 执行；与工程无关。
14. **PowerShell 日志坑**：`*.log` 用 PowerShell `*>` 是 UTF-16LE，且会在约 180 列处折行，读错误信息会断行；建议用 `cmd /c "... > log 2>&1"`。

### 7. 待上机验证清单（主盒 DBOX5C：1920×1080 @ 240dpi，Android 11 / API 30，arm64-v8a）

1. `adb install -r 02-apks\HowToCookTV_v0.2.0-debug.apk`，冷启动无白闪、`TotalTime` 记录（2a ≈ 1.15–1.2s，关注 2.8MB `recipes.json` 解析在 IO 线程，首屏先出「正在加载菜谱…」）。
2. 首页：初始焦点在「▶ 开始做饭」；「换一道」不重复当前；177 条有封面菜谱卡片/hero 是否正常出图（重点看 Glide + 中文文件名）；继续做饭 / 收藏空态引导卡可聚焦、文案完整；四行内容在 1280×720dp 下不被裁切。
3. 分类：左栏 11 项 + 3 个其他项全可见、焦点可上下；筛选 chip 5 个；网格 12 卡/页；边缘翻页与 L1/R1；进详情再返回页码与焦点恢复；「共 N 道 · 第 x / M 页」正确（全部 374 → 32 页）。
4. 详情：长菜谱（如 地三鲜 21 步、商芝肉 198 字步骤）右栏可 ▲▼ 滚动，左栏可滚动；焦点链 开始做饭 ↔ 收藏 ↔ 两栏；收藏按钮文字/颜色切换；返回后首页收藏行即时更新。
5. 做饭模式：备料页清单勾选与滚动；步骤区 ▲▼ 滚动长步骤、◀▶ 翻步、OK 翻步；计时器开始/暂停/重置/+1 分钟，计时结束只提示不跳步；多计时器（红烧茄子第 9 步 3 个）；跨步骤计时继续；`FLAG_KEEP_SCREEN_ON` 生效（屏幕不灭）且退出后恢复；Back 弹确认层，取消回到当前步骤，确定退出后首页「继续做饭」显示步骤进度；杀进程重进能恢复步骤；完成页统计与「再做一个/返回首页」。
6. 收藏 / 最近：详情页收藏、卡片长按 OK 收藏/取消、收藏页与首页收藏行同步；最近页步骤进度与「看过 · N 分钟前」；清空（确认）后空态与计数归零。
7. 搜索：九宫格 `474` → 徽派红烧肉、`2783` → 拔丝土豆、`477`（hsr）→ 红烧肉系列（徽派/南派/湖南家常/简易）；热门词「西红柿炒鸡蛋」、食材「鸡蛋」（按食材 79 道，结果列表上限 60）；无结果空态；九宫格 ↔ 结果 D-pad 切换；结果进详情返回。
8. 设置：版本 v0.2.0（2）、374/10 类/177/197 数据条数、清空两项确认可用。
9. 全局：每屏底部提示条文案；焦点描边/光晕是否在电视上够明显；过扫描安全区（左右 96px）无内容被切；logcat 无 FATAL。

### 8. 下一阶段建议

1. 主盒实测后按截图微调字号 / 行高 / 卡片尺寸（改 `UiScale` 或各页面设计常量即可）。
2. 步骤图：`covers/extra/` 入包或改占位（详情页 + 做饭模式）。
3. GHCP 面板 9 卡 deep link 路由表（复用 `TonightPicker` / `RecipeRepository`）。
4. 建 GitHub 仓库前：删 `app/build.gradle.kts` 的本机固定路径回退（沿用 2a 待办）。

---

## 阶段 2b 补充：多源与数据包（MenuPack）预留设计

> 来自操作者的补充要求（数据源可扩展 + 独立菜单数据包热更新）；本轮**只预留接口与字段**，
> 不实现下载 / 校验 / 切换 UI，不引入任何需要联网的新依赖，不影响 2b 验收。

### 9.1 已有字段 / 接口

**数据模型（`data/HowToCookModels.kt`）**

| 位置 | 字段 | 默认值 | 说明 |
|---|---|---|---|
| `RecipesFile` | `sourceId` | `"howtocook"` | 文件级默认来源（JSON 缺字段向后兼容） |
| `Recipe` | `sourceId` | `"howtocook"`（`SourceIds.DEFAULT`） | 每条菜谱的来源 |
| `Recipe` | `sourceUrl` / `sourceAuthor` / `license` / `licenseName` / `licenseUrl` | `""` | JSON 缺字段取默认空串，不报错；`effectiveSourceUrl` / `effectiveSourceAuthor` / `effectiveLicense` / `effectiveLicenseName` / `effectiveLicenseUrl` 在默认源缺字段时补 HowToCook 的元数据（来源：Anduin2017/HowToCook，Unlicense） |
| `Recipe` | 派生 `uid` | — | `sourceId + ":" + id`，如 `howtocook:vegetable_dish/拔丝土豆/拔丝土豆` |
| `SearchEntry` | `sourceId` / 派生 `uid` | `"howtocook"` | 与 `Recipe.uid` 同规则 |
| `CoverImage`（既有） | `author` / `license` / `licenseUrl` / `sourcePageUrl` | — | 2a 已有，逐图许可信息 |

**来源与 uid（`data/SourceIds.kt`、`data/SourceMerge.kt`）**

- `SourceIds`：`DEFAULT = "howtocook"`、默认源名称/URL/作者/许可常量、`uidOf(sourceId, id)`、`parseUid(uid)`、`sourceIdOf(uid)`。
- `SourceMerge`：`merge(vararg lists)`、`dedupe(recipes)`（按 `uid`）、`bySource(recipes, sourceId)`（null/空 = 全部）、`sourceIds(recipes)` —— 为将来「分类 / 搜索支持 全部 / HowToCook / 新源 筛选」与多包合并准备，本轮不接 UI。
- `RecipeRepository`：`recipeByUid(uid)`、`recipesByUids(uids)`、`recipesBySource(sourceId?)`、`sourceIds()`；构造参数新增 `files: MenuPackFiles`（数据包内相对路径，默认 `data/` 下四个 JSON）与 `defaultSourceId: String`（包级默认源，加载时把缺 `sourceId` 的菜谱/搜索条目归一成该来源）；`loadCatalog` 来源优先级 = 菜谱自身 `sourceId`（非默认时）→ `recipes.json` 的 `sourceId` → 构造参数 `defaultSourceId` → `howtocook`。

**用户数据键（`data/UserState.kt`、`data/UserStore.kt`）**

- 收藏 `FavoriteEntry.uid`、最近观看/做饭进度 `RecentEntry.uid` 一律存 `uid = sourceId:id`（不是裸 `id`）。
- 旧状态文件（只带 `recipeId`）读取时自动迁移为 `howtocook:<recipeId>` 并丢弃旧字段；下次落盘只写 `uid`（有单测 `legacyRecipeIdEntriesMigrateToUidKeys`）。
- 所有 6 个 Activity 的 `store.*` 调用改传 `recipe.uid` / `repo.recipeByUid(entry.uid)` / `repo.recipesByUids(...)`。

**菜单数据包（`data/MenuPack.kt`、`data/MenuPackRepository.kt`）**

- `MenuPackManifest`（`assets/data/menu-pack.json` 或外部包 `<packRoot>/data/menu-pack.json`）：
  `schemaVersion`、`packId`、`packVersion`（兼容旧字段 `version`）、`generatedAt`、`minAppVersion`（最低 App versionCode，0 = 不限）、`name`、`description`、`recipeCount`、`sha256`（预留校验值）、`sources[]`（`sourceId` / `name` / `url` / `author` / `license` / `licenseName` / `licenseUrl` / `recipeCount`）、`files`（recipes / searchIndex / placeholder / tips 相对路径）、`coversRoot`。
- 内置 manifest：`assets/data/menu-pack.json` → `packId = builtin-v1`、`packVersion = 1`、`sourceId = howtocook`、`recipeCount = 374`、`generatedAt = 2026-12-17T15:52:13+08:00`、`sources = [howtocook]`。
- `MenuPack`：`manifest` + `location`（`BUILTIN_ASSETS` / `EXTERNAL_DIR`）+ `rootDir`（外部包目录 `filesDir/packs/<packId>/`）+ `assetPrefix`（预留给 assets 内多包）；派生 `packId` / `packVersion` / `isBuiltin` / `displayName` / `primarySourceId` / `primarySource` / `recipeCount`。
- `MenuPackRepository(builtinAssets, externalRoot = filesDir/packs, requestedActivePackId = { prefs 读取 })`：
  - `builtinPack`：读内置 manifest（缺失时回退 `builtin-v1` 兜底）；
  - `externalPacks()`：扫描 `externalRoot/<dir>/data/menu-pack.json`（目录/清单不存在返回空，**不做下载**）；
  - `availablePacks()`：外部包 + 内置包，按 packId、version 降序；
  - `activePacks()`：每个 packId 取 `packVersion` 最高者，**同版本内置包优先**（外置包必须 version 严格更高才覆盖内置包）；
  - `activePack()`：优先 `requestedActivePackId()` 命中生效包，否则内置包所属 packId 的生效包，再否则内置包；
  - `sourceFor(pack)`：外部包 → `DirectoryAssetSource(rootDir)`；内置包 → `PrefixedAssetSource(builtinAssets, assetPrefix)`；
  - `openRepository(pack = activePack())`：用该包的 `files` 与 `primarySourceId` 打开 `RecipeRepository`。
- `AssetSource` 接口新增 `uri(path)`：`AndroidAssetSource` → `file:///android_asset/<rel>`（可带前缀），`DirectoryAssetSource` → `file://<abs>`；`RecipeRepository.coverUri(recipe, full)` 与 `packFileUri(rel)` 让封面/资源相对路径按数据包根解析。
- `CoverAssets`：进程级 URI 解析入口，`HowToCookApplication.onCreate` 安装为 `{ r, full -> repository.coverUri(r, full) }`；`RecipeCoverView` 的 Glide 加载改走它（内置包仍是 `file:///android_asset/covers/...`，外部包自动切到 `file://<filesDir>/packs/.../covers/...`）。
- 活动包切换入口：`HowToCookApplication.rememberActivePackId(packId?)` 写 SharedPreferences `howtocook_prefs` 的 `menu_pack.active_pack_id`，`MenuPackRepository.requestedActivePackId` 读取；传 `null` 恢复默认。设置页增加一行「数据包」只读展示（`builtin-v1 · v1 · 内置 assets · 来源 howtocook`）。

### 9.2 当前行为（2b）

1. 应用启动：`menuPacks` 读 `assets/data/menu-pack.json` → `activePack()` 当前必为内置包 `builtin-v1`；`repository` 以 `menuPacks.sourceFor(pack)` + `pack.manifest.files` + `primarySourceId = howtocook` 构造，仍是 374 条、177 有封面 + 197 占位，搜索/分类/首页行为不变。
2. 全部菜谱 `sourceId = howtocook`、`uid = howtocook:<id>`；收藏/最近/进度存 uid；旧版 `recipeId` 状态自动迁移。
3. 封面与步骤图：`cover.file` / `cover.fullFile` 等仍是相对路径，由数据包根解析成 URI。
4. 没有外部包目录时 `externalPacks()` 为空，不产生任何 IO；没有任何网络请求、没有新增权限/依赖。
5. 单测 61 条全绿（新增 `MenuPackRepositoryTest` 4 条 + `UserStoreTest` 迁移 1 条；`UserStoreTest` 原 9 条改用 uid 键后仍全过）。

### 9.3 将来接入 GitHub Actions 数据包时的 TODO（本轮未做）

1. **发布侧（GitHub Actions）**：每周巡检上游（Anduin2017/HowToCook）→ 复用 `seed/export.py` 导出 → 打成 `howtocook-pack-<packVersion>.zip`（含 `data/menu-pack.json` + `data/*.json` + `covers/`），`menu-pack.json` 写 `packVersion`、`generatedAt`、`recipeCount`、`sources[]`、`minAppVersion`、`sha256`（zip 的 SHA-256）；上传到 GitHub Release（资产 + manifest）。
2. **后台检查（不阻塞进入）**：App 启动后后台请求 Release manifest（仅此一步需要确认联网权限/网络可用性；失败静默）→ 比较 `packVersion` 与当前 `activePack().packVersion`、`minAppVersion <= BuildConfig.VERSION_CODE` → 有新版给一次「发现新菜单数据包」提示（用户确认后才切换）。
3. **下载与校验**：下载 zip 到 `filesDir/packs/.tmp/` → 校验 `sha256`（与 manifest 一致）+ `schemaVersion` + `packId`/`packVersion` + `recipeCount`（可选空跑 `MenuPackRepository.openRepository` 解析校验）→ 通过后**原子解压**到 `filesDir/packs/<packId>/`（解压到临时目录再 rename）；任何异常删除半成品、不动现有包。
4. **切换**：`rememberActivePackId(newPackId)` 后重建 `RecipeRepository`（或重启 Activity / 进程）；切换前记住旧 `activePackId` 以支持回滚；数据包切换后清空内存缓存（当前无跨包缓存，仅 Glide 内存缓存可按包清）。
5. **回滚**：保留上一版数据包目录（至少一个）；启动时若活动包解析失败（manifest 缺失/JSON 损坏/374 条校验不过）自动回退到内置包并把 `active_pack_id` 置空，记录日志。
6. **多源合并（决定 1/2/3/8 的后续）**：`activePacks()` 已按 packId 去重；多包共存时用 `SourceMerge.merge(dedupe by uid)` 合并菜谱，分类/搜索加「全部 / HowToCook / 新源」筛选（`RecipeRepository.recipesBySource` / `SourceMerge.bySource` 已备好），详情页加来源小标（`effectiveSourceUrl` / `effectiveLicense`）。
7. **清单/权限**：确认联网下载所需的 `INTERNET` 权限仅在真正实现后台检查时再加（当前 APK 无网络权限，保持离线优先）；下载失败/无网络不影响离线内置包使用。
8. **测试**：补 `MenuPackRepository` 外部包加载真实数据、sha256 校验失败/半包回滚、`minAppVersion` 拦截、回滚后 `activePack()` 回内置等 JVM 单测（本轮已覆盖外部包优先级与按包根解析 URI 的骨架行为）。

---

## 阶段 2b · 主盒复验修复（v0.2.1 / versionCode 3）—— 完成，待主盒复验

依据：`verify/2b-mainbox/result.md`（主盒 DBOX5C v0.2.0：6 屏通过，**详情页两栏主体塌陷 P0**，另有一批 P1/P2）。
本轮只改代码 + 重建，**不操作盒子**。

### 1. 修复清单（逐条对应验证报告编号）

| 编号 | 级别 | 问题 | 改动文件 | 做法 |
|---|---|---|---|---|
| ① 详情页两栏塌陷 | P0 | `DetailActivity` 两栏高度被压成 1px（`ui-detail.xml` 右栏 bounds 高 1） | `DetailActivity.kt` | 根因：`root.addView(content, frameParams(bottom = 28f))` 默认 `height=WRAP_CONTENT`，而 `columns` 是 `height=0 + weight=1` → 在 WRAP_CONTENT 的垂直 LinearLayout 里分不到剩余高度。改为 `frameParams(height = MATCH_PARENT, bottom = 28f)`；两栏 `FocusableScrollView` 各拿到约 358 设计 dp（716px）高度并可滚动。**同类顺查**：`MainActivity` body、`CatalogActivity` body、`CollectionActivity` main、`SearchActivity` main、`CookActivity` main、`SettingsActivity` main 的 `frameParams(bottom = 28f)` 全部补 `height = MATCH_PARENT`（其中 Collection 空态 weight=1、Search 结果区 weight=1、Cook 内容区 weight=1 都因此真正撑满剩余高度） |
| ② 首页第 3 行被压 / 空态引导卡过大 | P1（H1/H2/U2） | 首屏只装 Hero+2 行，「省时菜」标题被提示条压住；空态引导卡 162×126 设计 dp | `MainActivity.kt` | 空态引导卡高度 126→**96 设计 dp**（文案缩为 2 行内：「还没有在做的菜 · 按 OK 开始做饭」「还没有收藏 · 按 OK 去分类逛逛」）；行 section 上边距 6→4、header 下边距 5→3、横滚行内边距 (6,6,6,2)→(4,4,4,0)、底部滚动余量 14→12 设计 dp。首屏现在完整露出 Hero + 2 行 + 第 3 行标题与卡片上半（可滚动） |
| ③ 卡片文字裁切 | P1（U1） | 分类/收藏/首页卡片：副标题底部贴到卡片边界并被焦点 ring 压住（菜名/副标题文字区高度只按 `includeFontPadding=false` 的行高，没有余量） | `ui/RecipeCardView.kt`、`ui/PagedRecipeGrid.kt`、`SearchActivity.kt` | `RecipeCardView` 菜名/副标题改为**固定文字区高度 + 垂直居中**：菜名区 20 设计 dp、副标题区 16 设计 dp、卡片底部再留 2 设计 dp（焦点 ring 不再压到副标题），菜名与封面间距 4→3 设计 dp；网格行距 `ROW_GAP` 8→6 设计 dp（3 行仍完整放得下：网格底部 ≈984px < 提示条 1024px）。搜索结果行同样处理：行高 40→44 设计 dp，菜名 18 / 副标题 15 设计 dp 固定文字区 |
| ④ Hero 简介截断 | P1（H3） | 简介单行 `…` 截断 | `MainActivity.kt` | 去掉「简介：」前缀，`maxLines` 1→**2**（ellipsize END）；Hero 高度 132→**148 设计 dp**，左栏仍放得下（kicker/title/meta/2 行简介/按钮总高约 266px < 296px） |
| ⑤ 搜索结果区高度 | P1（U3） | 结果列表只到屏幕中部，7 条时第 7 条被截半 | `SearchActivity.kt` | `main` 改 `MATCH_PARENT` 后 `body(weight=1)` 真正撑满：结果滚动区高度 ≈906px，7 条（含 44 设计 dp 行高）全部可见；九宫格列仍贴顶 |
| ⑥ 步骤正文 markdown 星号 | P2（C3） | `微波至*不透明且容易散开*时` 原样显示星号 | `logic/StepHighlighter.kt`、`ui/StepSpans.kt`（新）、`CookActivity.kt`、`DetailActivity.kt`、`CookActivity.collectPrepItems` | `StepSpan` 增加 `emphasis`；`StepHighlighter` 先按 `**x**` / `*x*` 切强调段（星号两侧紧贴非空白才算强调，`份数 * 5`、`1cm * 1cm` 这类乘法 `*` 原样保留），段内再跑关键词正则；新增 `stripMarkdown()`；`ui/StepSpans` 把强调渲染为**加粗 + 橙色**、关键词橙色；做饭步骤正文与详情步骤正文都用它（详情左栏原料/工具/计算/附加与备料清单也做去星号纯文本处理）。全量数据：311 步有强调标记被去掉，23 处乘法星号保留 |
| ⑦ 计时详情行截断 | P2（C4） | `建议计时 · 03:30 – 05:00 …` 单行被截 | `logic/CookingSteps.kt`、`CookActivity.kt` | `CookingTimers.detail()` 区间文案精简为 `建议 03:30–05:00`（单值仍 `建议计时 · 来自步骤`）；`timerDetail` `maxLines` 1→**2** + 行距 1.15，运行中追加的 `· 计时中` 也不再被截 |
| ⑧ 焦点路径 | P2（C1/C2/H4） | C1 步骤区 DOWN 落到 `+1 分钟`；C2 弹层关闭后焦点回顶部「退出做饭」；H4 内容区 LEFT 落到左栏最底部「设置」 | `CookActivity.kt`、`ui/TvConfirmDialog.kt`、`MainActivity.kt` | C1：步骤页生成 view id，`renderStep → wireStepFocus()` 把 `stepScroll.nextFocusDownId` 设为 `开始计时/暂停计时`（本步无计时器时落到翻页按钮：上一步可用则上一步，否则下一步），计时主按钮/翻页按钮 `nextFocusUpId` 回步骤区；C2：`TvConfirmDialog` 构造时记录 `(context as Activity).currentFocus`，`setOnDismissListener` 后把焦点还给触发控件（取消/确定/BACK 都还原，已销毁则跳过）；H4：首页左栏项与 Tab 生成 id：Hero 按钮 `nextFocusLeftId=推荐`、`nextFocusUpId=推荐 Tab`、推荐 Tab `nextFocusDownId=开始做饭`、左栏「推荐」`nextFocusRightId=开始做饭`；行卡片/引导卡按所在行设 `nextFocusLeftId`：继续做饭→最近、收藏→收藏、省时菜→分类（不再落到最底部「设置」） |
| ⑨ 长步骤排版 | P2（C5） | 步骤 5 行时计时面板与翻页按钮被压到下半区 | `logic/CookingSteps.kt`、`CookActivity.kt` | `CookStep.fontSizeDesignSp` 新增三档：≤44 字 43 设计 sp、45–120 字 **36 设计 sp**、>120 字 28 设计 sp；行距 1.15→1.08；配合 ① 的 `contentHost` 撑满（约 902px），底部翻页按钮现在稳定贴在提示条上方，步骤 4（约 58 字，5 行→3 行）视觉重心回正 |

### 2. 构建与单测关键日志行（0.2.1）

```
> Task :app:assembleDebug
BUILD SUCCESSFUL in 18s
39 actionable tasks: 4 executed, 35 up-to-date

> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 31s
28 actionable tasks: 5 executed, 23 up-to-date
```

单测 **63 条** 全绿（在 61 条基础上新增 2 条）：

```
MenuPackRepositoryTest   tests=4   failures=0
PlaceholderPaletteTest   tests=3   failures=0
RecipeRepositoryTest     tests=17  failures=0
UserStoreTest            tests=10  failures=0
CookingStepsTest         tests=7   failures=0   ← +1（stepFontTiersByLength：43/36/28 三档）
RecipeFiltersTest        tests=3   failures=0
RecipeMetaTest           tests=4   failures=0
SearchLogicTest          tests=6   failures=0
StepHighlighterTest      tests=5   failures=0   ← +1（markdownEmphasisIsStrippedAndMarked）
TonightPickerTest        tests=4   failures=0
```

（原有 `spansAlwaysRebuildOriginalTextAcrossAllRecipes` 改为断言「拼接 == `stripMarkdown(原文)`」并同时统计含强调的步骤 >250。）

### 3. APK 归档（0.2.1 / versionCode 3）

- 归档：`02-apks/HowToCookTV_v0.2.1-debug.apk`
- 字节数：**18,859,468 B**
- SHA-256：`d6a63b7a98b5f2c261c77010cff3eada388ad4669cee6c6109b0e098b1e10466`
- `aapt2 dump badging`：`versionCode='3' versionName='0.2.1'`，`application-label:'HowToCook TV'`，minSdk 26 / targetSdk 35
- 签名：V3.0 Signer 证书 SHA-256 `07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7`（与团队统一 key 一致）
- 对照：v0.2.0 包（18,982,257 B，sha256 `831ac5cf…3fd6`）保留为 `HowToCookTV_v0.2.0-debug.apk`

### 4. 不改但已记录

1. **工具区两条重复「密封袋」**（微波葱姜黑鳕鱼备料页）：属上游 HowToCook 数据重复项，不是 App 问题；本阶段不改 `assets/data` 与 `seed/`。
2. **长按 OK 收藏**：`adb shell input keyevent --longpress 23` 模拟不可靠（被当成单击直接进详情），需真遥控器复验。
3. **单独「最近观看」页、清空收藏/清空最近弹层、L1/R1 翻页**：本轮未在盒子复验，协调者另行安排。
4. **未操作盒子**：本轮仍只做本地「离线构建 + 63 条单测 + APK 清单/签名核对」，无真机截图；复验要点见下。

### 5. 主盒复验要点（v0.2.1）

1. 安装：`adb install -r 02-apks\HowToCookTV_v0.2.1-debug.apk`，`dumpsys package` 版本应为 `versionCode=3 / versionName=0.2.1`，冷启动无白闪。
2. **详情页（P0 重点）**：从首页任一卡片进详情：封面/菜名/元信息/简介/`▶ 开始做饭`/`收藏` 下方应出现左 320 设计 dp（原料/工具/计算）与右 512 设计 dp（操作步骤/附加内容）两栏，两栏高度撑满（`uiautomator` 里左右 ScrollView bounds 高度应约 716px 而不是 1）；`▲▼` 可在左/右栏内滚动（选 地三鲜 21 步、商芝肉长步骤验证）；焦点不落到不可见控件；步骤正文无 `*`/`**` 星号（如 菠菜炒鸡蛋、微波葱姜黑鳕鱼）。
3. **首页**：首屏 Hero（简介 2 行、无「简介：」前缀）+「继续做饭」「收藏」两张紧凑空态引导卡（96 设计 dp 高）+「省时菜 · 15 分钟内」标题完整露出、卡片上半可见且可滚动；初始焦点仍在 `▶ 开始做饭`；按 LEFT 回左栏「推荐」而不是「设置」；行卡 LEFT 回到左栏对应项（最近/收藏/分类）；Hero 按 UP 到「推荐」Tab。
4. **分类/收藏卡**：菜名与副标题完整不被裁，副标题下沿与焦点 ring 之间有明显空隙（对比 `crop-catalog-card.png` / `crop-collection-card.png`）；4×3 网格仍完整（3 行底 ≈ y984 < 提示条 y1024）。
5. **搜索**：输入 477 → 命中 7 条，结果区撑满到提示条上方，7 条全部可见无需滚动；行内菜名/副标题不裁切。
6. **做饭模式**：步骤 4（微波葱姜黑鳕鱼，含 `*不透明且容易散开*`）星号消失并加粗橙色；步骤区按 DOWN 焦点落到 `开始计时/暂停计时`（不再落到 `+1 分钟`）；计时详情行 `建议 03:30–05:00`（或运行中 `… · 计时中`）2 行内完整；长步骤（商芝肉）28sp 可滚动；BACK 弹确认层选「继续做饭」后焦点回到弹出前的控件（步骤区/按钮），不是顶部「退出做饭」；底部翻页按钮贴近提示条。
7. **弹层焦点**：收藏页/设置页的「清空」确认层关闭后焦点回到「清空」按钮；退出做饭弹层选「继续做饭」焦点回步骤区。
8. 设置页版本显示 `v0.2.1（versionCode 3）`；其余屏回归（首页换一道、分类分页、收藏/最近统计、屏幕常亮、进度恢复）应保持不变。

---

## 阶段 2b · 连续浏览改版（v0.2.2 / versionCode 4）—— 完成，待主盒复验

操作者新要求：遥控器只有 **上下左右 + OK + Back**（没有 L1/R1 或独立翻页键）。把整页切换交互
（到左右边缘整页切换 / L1/R1 / 页脚「第 x / y 页」）换成「一直往下出新品」的**连续纵向滚动**。
本轮只改浏览交互，**不改数据层**、不新增依赖（RecyclerView / GridLayoutManager 2a 已在依赖里）。

### 1. 改了什么

| 项 | 文件 | 做法 |
|---|---|---|
| 分批加载纯函数 | 新增 `logic/BatchWindow.kt` | 纯 Kotlin 可测的分批窗口：`initial(total, 24)` 首屏 24 项（6 行 × 4 列）；`shouldLoadMore(focusedIndex, columns=4, prefetchRows=1)` 焦点进入已加载的最后一行时返回 true；`next()` 每次 +24 直到 `total`；`ensure(required)` 按批向上取整覆盖恢复焦点所需的项（不超 total）；到底 `hasMore=false` 不再追加 |
| 连续纵向滚动网格 | 新增 `ui/ContinuousRecipeGrid.kt`（替换并删除 `ui/PagedRecipeGrid.kt`） | `RecyclerView + GridLayoutManager(4)`，`itemAnimator=null`、RV 本身不可聚焦（焦点落卡片）、`clipChildren/clipToPadding=false`；卡片仍用 `RecipeCardView`（170 设计 dp，行距 8 设计 dp 给焦点放大留余量）。首屏 `BatchWindow.initial` 24 项；卡片的 `onFocusChanged` 记 `focusedUid` 并调用 `loadMoreIfNeeded(position)` → `window.next()` → `notifyItemRangeInserted(old, +24)`（若在 layout 计算中则 post 兜底），因此按 ↓ 到已加载最后一行时下一批已经就位、焦点自然进入新行；到底后 `shouldLoadMore=false` 不再追加、无任何页码/边界。`focusByUid(uid)` / `focusIndex(i)`：先 `window.ensure(i+1)` 把窗口补到该项，再 `attemptFocus` 重试（`findViewByPosition` → 没有就 `scrollToPositionWithOffset(target, 0)`，最多 8 次）保证首次进入 / 深层恢复都能把焦点落到目标卡；`submit(items, resetScroll)`：`resetScroll=true`（切分类/筛选/清空）清掉 uid 记忆并 `scrollToPosition(0)` 回顶 |
| 分类页 | `CatalogActivity.kt` | 网格容器由受 `WRAP_CONTENT` 影响的旧网格换成撑满剩余高度的 `RecyclerView`（`weight=1`，放在 `FrameLayout` 里，空态文案居中显示）；**删除** `dispatchKeyEvent` 的 `KEYCODE_BUTTON_L1/R1`、`KEYCODE_MEDIA_PREVIOUS/NEXT` 处理与 `handlePageKey`；**删除** page/pageCount 状态与「第 x / M 页」，chips 行右侧改 `countText = 「共 N 道」`；`refresh(resetScroll)`：切分类 / 切筛选 `resetScroll=true` 回顶部并 `focusIndex(0)`；焦点记忆改为 `grid.focusedUid`（保存到 `onSaveInstanceState` 的 `catalog_focus_uid`），`onResume` 焦点丢失时按 uid 恢复（找不到回第 0 项，空结果聚焦筛选 chip）；提示条去掉 L1/R1，改为「方向键 浏览 / 选择 · OK 查看详情 · 长按 OK 收藏 / 取消 · ▼ 到底继续加载 · BACK 返回」，右侧「方向 B · 图谱目录 · 连续滚动」 |
| 收藏 / 最近页 | `CollectionActivity.kt` | 同改连续滚动网格（撑满高度、`weight=1`）；**删除** `dispatchKeyEvent` 的翻页键处理、删除页码 `pageText`（顶部已是「共 N 道 · …」/「共 N 条 · …」）；`onResume` 重新提交数据后**无条件按 uid 恢复焦点**（`grid.focusedUid` 在 `submit(resetScroll=false)` 时保留；RV 重新绑定可能清焦点，所以不能只看 `currentFocus==null`），重建时用 `collection_focus_uid`；空列表仍走原空态引导；长按取消收藏 / 清空后回顶或空态 |
| 搜索页 | `SearchActivity.kt` | 保持不变：结果列表本来就是 `FocusableScrollView` 连续纵向滚动（无分页），与连续浏览一致 |
| 首页 / 做饭模式 | `MainActivity.kt` / `CookActivity.kt` | 首页横滚行不变；做饭模式步骤区左右键切步保留（不依赖翻页键）。`CookActivity` 只改文案：把「翻页按钮 / 不自动翻页」改成「上一步下一步按钮 / 不自动切换步骤 / 请手动按下一步」，逻辑不变 |
| 版本 | `app/build.gradle.kts` | `versionCode 3→4`、`versionName 0.2.1→0.2.2` |
| 文档 | `README.md` | 按键表整节重写为「上下左右移动、OK 确认、长按 OK 收藏 / 取消收藏、Back 返回」，删除 L1/R1 与翻页说明；页面表 / 目录结构（`PagedRecipeGrid` → `ContinuousRecipeGrid`、`BatchWindow.kt`）/ 单测条数（67）同步更新 |

### 2. grep 复检（代码与提示文案里没有翻页键）

```
# PowerShell，大小写敏感 + 词边界（避免把路径里的 L19 / 测试数据里的 r1 当成 R1）
$files = (app/src/main/java/**/*.kt) + (app/src/main/res/**/*.xml) + (app/src/test/java/**/*.kt)
Select-String -Path $files -CaseSensitive -Pattern \
  '翻页|\bL1\b|\bR1\b|BUTTON_L1|BUTTON_R1|MEDIA_PREVIOUS|MEDIA_NEXT|HANDLE_PAGE_UP|HANDLE_PAGE_DOWN|PAGE_UP|PAGE_DOWN|PagedRecipeGrid|第 .* / .* 页|pageCount|handlePageKey'
→ app grep hits: 0（代码、注释、提示条、strings/主题、单测均无）

Select-String -Path README.md -CaseSensitive -Pattern (同上)
→ README grep hits: 0（按键表 / 页面表 / 目录结构均无 L1 / R1 / 翻页 / 第 x / y 页）
```
（`PROGRESS.md` 里 0.2.0–0.2.1 的历史小节与本节的变更说明仍会出现 L1/R1 字样，属变更历史；0.2.2 起应用内、提示条与 README 按键表均已移除。）

### 3. 构建与单测关键日志（0.2.2）

```
> Task :app:assembleDebug
BUILD SUCCESSFUL in 17s
39 actionable tasks: 4 executed, 35 up-to-date

> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 30s（首次跑全量；之后无改动为 UP-TO-DATE）
28 actionable tasks: 5 executed, 23 up-to-date
```

单测 **67 条** 全绿（63 + 新增 `BatchWindowTest` 4 条）：

```
MenuPackRepositoryTest   tests=4   failures=0
PlaceholderPaletteTest   tests=3   failures=0
RecipeRepositoryTest     tests=17  failures=0
UserStoreTest            tests=10  failures=0
BatchWindowTest          tests=4   failures=0   ← 新增（首屏 24 / 最后一行预取 / 追加到底停 / ensure 向上取整）
CookingStepsTest         tests=7   failures=0
RecipeFiltersTest        tests=3   failures=0
RecipeMetaTest           tests=4   failures=0
SearchLogicTest          tests=6   failures=0
StepHighlighterTest      tests=5   failures=0
TonightPickerTest        tests=4   failures=0
```

### 4. APK 归档（0.2.2 / versionCode 4）

- 归档：`02-apks/HowToCookTV_v0.2.2-debug.apk`
- 字节数：**18,958,251 B**（并入「焦点与橙色用法规范 + 0.2.1 复验 3 项小修 + 文字全白 / 橙色仅焦点环」后重打覆盖；中间版本 18,961,346 B / `c9205123…475`，首版连续滚动包 18,862,728 B / `b9b45ea4…f01`）
- SHA-256：`821dfb859ece76265940d3018837eda5b3c391ccb94067fee4a0b93fcced6778`
- `aapt2 dump badging`：`versionCode='4' versionName='0.2.2'`；签名 V3.0 证书 SHA-256 `07d651df…62fc7`（同团队 key）
- v0.2.1（18,859,468 B）与 v0.2.0（18,982,257 B）包保留作对照

### 5. 未处理 / 说明

1. **未上机**：按约定本轮不操作盒子；RecyclerView 连续滚动的实际手感需主盒复验。
2. **焦点恢复的边界**：按 uid 恢复依赖 `grid.focusedUid`（从详情返回同一 Activity 实例）；进程被杀后靠 `onSaveInstanceState` 的 `catalog_focus_uid` / `collection_focus_uid` + `BatchWindow.ensure` 把窗口补到该项再 `scrollToPositionWithOffset`。
3. **搜索页保持原样**：`SearchActivity` 结果列表用 `FocusableScrollView` 连续滚动（无分页），本轮未改其代码。
4. **首页横滚行不变**（左右键在行内移动）；做饭模式步骤区左右键切步保留（方向键，不依赖额外按键）。
5. **`verify/2b-reverify/`**：由另一位（主盒 0.2.1 复验）worker 写入，本轮未触碰。

### 6. 主盒复验要点（0.2.2）

1. 安装 `02-apks\HowToCookTV_v0.2.2-debug.apk`，`dumpsys package` 应为 `versionCode=4 / versionName=0.2.2`；设置页版本同步。
2. **分类页连续滚动**：默认「全部」→ 首屏应有 24 项（6 行 × 4 列，第 6 行部分可见）；按 ↓ 逐行下移，到第 6 行继续 ↓ 时自动滚入第 7 行及后续（追加到 48 项），持续到底（第 374 道）后停住、不越界、不出现页码 / 整页切换；按 ↑ 能正常往回走。
3. **左右只做行内移动**：在网格第 2/3/4 列按 ← 只到同行左侧卡片；最左列按 ← 回左分类栏（不换页）。
4. **无翻页键提示**：分类 / 收藏 / 最近页底部提示条不再出现 L1/R1 / 上一页下一页字样（只有 方向键 / OK / 长按 OK / ▼ 到底继续加载 / BACK）。
5. **分类 / 筛选切换回顶部**：切到「早餐」或任一筛选 chip → 列表回到第 1 项且焦点在第 1 张卡；「共 N 道」数字随筛选变化（全部 374）。
6. **右侧页脚**：chips 行右侧只显示「共 N 道」（无「第 x / y 页」）。
7. **收藏 / 最近页**：与分类页同一交互（连续滚动 + 分批追加）；`共 N 道` / `共 N 条` 正常；从详情返回时焦点回到上次那张卡（按 uid），必要时自动滚动到该卡所在行。
8. **搜索**：结果列表仍连续滚动（不分页）；**首页**：横滚行左右移动不变；**做饭模式**：步骤区 ←/→ 切步不变。
9. 回归 0.2.1 修复项：详情两栏、卡片不裁切、首页第 3 行、步骤 markdown、焦点链、计时器、屏幕常亮、进度恢复。

---

## 0.2.2 补充：焦点与橙色用法规范 + 0.2.1 复验 3 个小缺陷

依据：协调者转来的操作者反馈（「不少按键/标签默认就是橙色背景，看起来像已选中，分不清焦点在哪」）与
0.2.1 主盒复验的 3 个非阻塞项。只改视觉 / 焦点样式与 3 处小布局，不改数据层与连续滚动方案；版本仍 `0.2.2 / vc4`。

### 1. 焦点与橙色用法规范（6 条落实情况）

| 规则 | 落实 | 改动位置 |
|---|---|---|
| ① 未聚焦不要橙色填充底 | 所有可聚焦控件未聚焦一律深色底 + 细描边，可保留橙色文字/小图标：`primaryPill`（开始做饭/换一道/开始计时/暂停计时/重新开始/开始烹饪/确认/下一步等）改为 `#2A1F18` 深底 + `outline` 细描边 + 橙色文字（按下/聚焦才换 `surface_focus` + ring）；`chip` 默认 `#1D1814` + outline；`ghostPill` 保持深色透明底 + outline；搜索九宫格键本就深色底 | `ui/Widgets.kt` |
| ② 焦点态唯一且明确 | 聚焦 = `surface_focus` 亮底 + ring 外环 2 设计 dp（`#FFB37A`，用 `Shapes.layer` 叠在填充之上）+ 轻微放大 1.05（`pillBase` 1.06→1.05，chip 1.06→1.05，sidebar 1.03）；卡片继续用 `FocusableCardView`（ring 1.5dp + 8dp 光晕 + scale 1.05）。Android 焦点天然唯一，同一屏只有一个元素带焦点环；每页进入的唯一初始焦点保持（首页→开始做饭；分类→首卡/筛选 chip；详情→开始做饭；做饭→步骤区/开始烹饪；搜索→键 2；收藏/最近→首卡/空态按钮；设置→返回首页） | `ui/Widgets.kt`、各 Activity 既有初始焦点不变 |
| ③ 选中态与焦点态分开 | `chip`（筛选 chip / 顶部 Tab / 搜索入口 / 计时器 chip）选中（`isSelected`）= `#2A211B` 低调深底 + `#5A4334` 细线 + **橙色文字**，无外环、不放大；选中且聚焦 = `surface_focus` + ring 2dp + 放大 + 橙字（外环一眼可分）；侧栏项选中 = `#2A211B` + 细线 + 橙色文字 + 左侧 2dp 橙细线，聚焦 = `surface_focus` + ring 2dp | `ui/Widgets.kt`（`chip`、`SidebarItemView`） |
| ④ 非交互标签 / 装饰降级 | Hero「今晚吃什么」kicker 改深色底 `#2A1F18` + ring 细线 + 橙色文字；`statusPill`（● 屏幕常亮 / 离线）统一深色底 `#1F1814` + 细描边，激活只靠橙色文字/小圆点（去掉 `0x24FF7A2F` 橙底）；首页左栏 / 分类侧栏品牌标改深色底 + ring 细描边 + 橙色火焰图标（去掉整块橙底） | `MainActivity.kt`、`CatalogActivity.kt`、`ui/Widgets.kt` |
| ⑤ 全局 grep 清理 | 代码里 `R.color.primary` 作为背景填充只剩小面积点缀：做饭进度段「当前步」、卡片底部进度条、备料清单已勾选小方块（8 设计 dp，对勾语义）、侧栏 2dp 橙细线；`STATE_SELECTED` 橙底 selector 已全部替换为低调深色（`chip` / `SidebarItemView`）；`res` 中仅主题 `colorAccent/colorControlActivated` 保留 token（平台属性，不作控件背景）。保留深色暖调 token（bg `#17120F` / surface `#241C17` / primary `#FF7A2F` / on_surface `#FFF3E6` / on_surface_variant `#C9B6A4` / ring `#FFB37A`） | `ui/Widgets.kt`、`MainActivity.kt`、`CatalogActivity.kt` 等；grep 见 §3 |
| ⑥ 版本 / 交付 | 版本仍 `versionCode=4 / versionName=0.2.2`；67 单测全绿；重建并覆盖归档 `HowToCookTV_v0.2.2-debug.apk` | `app/build.gradle.kts` 未动版本号 |

### 2. 0.2.1 主盒复验 3 个小缺陷

| # | 问题 | 改动 | 做法 |
|---|---|---|---|
| 1 | 首页滚动后内容与顶部栏文字重叠（`02b-home-row3.png` 顶部） | `MainActivity.kt`、`ui/ContinuousRecipeGrid.kt` | 首页滚动 `ScrollView` 改 `clipChildren=true` / `clipToPadding=true`（内容裁剪在顶部栏下方）；顶部栏 `buildTopBar` 加不透明 `@color/bg` 底；顺带把连续网格 `RecyclerView` 设为 `clipChildren=true`，卡片滚动时不会画到 chips / 标题上（网格顶部 4 设计 dp padding 留给焦点放大） |
| 2 | 卡片副标题底边与卡片下边框齐平（余量 0） | `ui/RecipeCardView.kt` | 卡片底部内边距 2→**4 设计 dp（8px）**，副标题文字区高度 16→**17 设计 dp（34px，垂直居中）**；卡片高 273→279px（网格行距 8 设计 dp，连续滚动不受影响） |
| 3 | 做饭步骤页中部约 400px 留白（短步骤内容集中上半区） | `CookActivity.kt` | 步骤滚动容器 `isFillViewport=true`，步骤文本放进 `gravity=CENTER_VERTICAL` 的垂直容器：短步骤在步骤区垂直居中，长步骤仍可滚动；底部计时面板 / 上一步下一步按钮保持贴底 |

### 3. 构建、单测与 grep

```
> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 32s
28 actionable tasks: 4 executed, 24 up-to-date

> Task :app:assembleDebug
BUILD SUCCESSFUL in 19s
39 actionable tasks: 3 executed, 36 up-to-date
```

单测 **67 条** 全绿（与上节相同集合，未增减：MenuPack 4 / PlaceholderPalette 3 / RecipeRepository 17 / UserStore 10 / BatchWindow 4 / CookingSteps 7 / RecipeFilters 3 / RecipeMeta 4 / SearchLogic 6 / StepHighlighter 5 / TonightPicker 4）。

橙色背景 grep 复检（`app/src/main/java/**/*.kt`）：

```
Pattern: roundRect(color(R.color.primary | STATE_SELECTED to <橙底> | 0x24FF7A2F | on_primary
→ 仅剩：CookActivity 已勾选小方块（8 设计 dp）、SidebarItemView 左侧 2dp 橙细线、
        CookActivity 进度段当前步、RecipeCoverView 进度条（均为允许的小面积点缀）
→ chip / sidebar 的 STATE_SELECTED 填充已改为深色（#2A211B；#5A4334 细线）
→ res XML：只有 themes.xml / values-v31 的 colorAccent / colorControlActivated 仍指向 @color/primary（平台属性）
```

APK：`02-apks/HowToCookTV_v0.2.2-debug.apk`，**18,958,251 B**，SHA-256
`821dfb859ece76265940d3018837eda5b3c391ccb94067fee4a0b93fcced6778`（versionCode 4 / 0.2.2，签名 `07d651df…62fc7`；含后续「文字全白」调整，见下一节）。

### 4. 复验要点（焦点 / 橙色 / 3 小修）

1. **任意屏同一时刻只有一个明显焦点环**（ring 2–3dp + 放大 + `surface_focus` 亮底）；其余按钮 / chip / 标签既无焦点环，也无橙色填充底。
2. **首页**：Hero kicker「今晚吃什么」是深色 pill + 橙字（不是橙块）；「▶ 开始做饭 / 换一道」未聚焦 = 深色底 + 橙字/细描边，只有当前焦点的那个带 ring；顶部 Tab 选中「推荐」= 深底橙字（无环），焦点移到它上面才出现 ring + 放大；品牌标深色 + 橙火焰；向下滚到第 3 行时内容不再盖住顶部「HowToCook TV / 推荐 分类 收藏 最近」。
3. **分类**：筛选 chip 选中「全部」= 深底橙字 + 细线（无环）；焦点在 chip 上时才带 ring + 放大；左栏选中项 = 左侧 2dp 橙细线 + 橙字（无环），聚焦项才有 ring；卡片菜名/副标题完整，副标题与卡片下边框/焦点 ring 之间约 8px 余量。
4. **收藏 / 最近 / 搜索**：同上；搜索九宫格键未聚焦深色、聚焦 ring；结果行高亮唯一。
5. **做饭**：开始烹饪 / 开始计时 / 暂停 / 重置 / +1 分钟 / 上一步 / 下一步 / 退出做饭，只有当前焦点那一个有 ring；● 屏幕常亮 / 离线 pill 深色底 + 橙字/灰字；短步骤在步骤区垂直居中，中部不再大片空白；长步骤（商芝肉）仍可滚动。
6. **详情 / 设置**：开始做饭 / 收藏、清空最近 / 清空收藏 / 返回首页 未聚焦均深色底，聚焦唯一 ring；确认弹层「取消 / 清空」初始焦点在「取消」带 ring。
7. **未验证项**（与 0.2.2 主盒复验一起做）：长按 OK 收藏、单独最近观看页、清空弹层、连续滚动追加与按 uid 恢复焦点。

---

## 0.2.2 补充：文字颜色全白 #FFF3E6；橙色仅焦点环 / 外描边

操作者追加要求：「字体也改为白色，橙色太容易混淆了」。与焦点规范一起并入 0.2.2（versionCode 4 不变，同名覆盖归档）。

### 1. 改了什么

| 范围 | 改动 |
|---|---|
| 全局文字 | 普通文本统一暖白 **#FFF3E6（`@color/on_surface`）**：标题、按钮文字、chip/Tab 文字、步骤编号 / 分段标题 / 正文、原料分组标题、提示条、标签、品牌字（`HowToCook` + `TV`）、Hero 标题 / kicker / 元信息、计时大数字与计时汇总、卡片菜名 / 副标题、侧栏项名称、搜索结果标题 / 副标题、设置信息行、弹层标题、`开饭啦！` 等全部改 `on_surface`；`primaryPill` / `ghostPill` / `chip` 的 textColor 直接固定为 `on_surface`（不再有状态色切换） |
| 保留的灰暖次要色 | 仅「少量次要说明」保留 `on_surface_variant`（#C9B6A4）/ `text_tertiary`（#9A8979）：加载中、面包屑、Hero 简介、详情简介、详情计算正文/次要行、计时详情行、列表「更多/计数」、提示条右侧屏名、搜索候选行 / 占位提示、输入法键盘提示、设置/弹层的说明文字、备料提示与已勾选文案、空态副文案等 |
| 去除的橙色 / 琥珀文字 | `DetailActivity` 分组标题 / 步骤分段标题 / 步骤编号 / 步骤关键词 + markdown 强调（`StepSpans` 改 `on_surface` + `keywordBold=true`）；`CookActivity` 步骤标签 / 备料分组标题 / 计时大数字（初始 amber、运行 primary、到点 semantic_warn 全部统一 `on_surface`）/ 计时汇总 / 计时结束横幅 / `开饭啦！` / 步骤关键词与强调（暖白加粗）；`MainActivity` 品牌 `TV` / Hero kicker / rail 激活图标与文字；`DetailActivity` 收藏按钮文字；`statusPill` 激活文字（原 ring → `on_surface`）；`SidebarItemView` 选中/计数（原 primary → `on_surface`）；`Widgets.chip` 选中文字（原 primary → `on_surface`） |
| 选中态 | `chip` / Tab 选中 = 暖白粗体 + 低调深色底 `#2E231C` + 细线 `#6B5645`（无外环、不放大）；`SidebarItemView` 选中 = 暖白文字 + `#2E231C` 底 + 细线 + 左侧 **2dp 暖白细线**；「选中+聚焦」= `surface_focus` 亮底 + ring 2dp 外环 + 1.05 放大（暖白字）；按钮保持未聚焦深底 + 细描边 + 暖白字（无橙色填充） |
| 橙色收拢到焦点信号 | 橙色 / 琥珀色**只保留在焦点环 / 外描边 / 焦点外发光**：`FocusableCardView` 的 ring（`R.color.ring` #FFB37A）+ 外发光（`0x33FF7A2F`，20% 橙）；`ui/Widgets.kt`（primaryPill / ghostPill / chip / SidebarItemView 的聚焦与按下描边）、`MainActivity.railItem`、`SearchActivity.keyView`、`DetailActivity.styleColumn` 的聚焦描边均为 `R.color.ring`。其余橙色点缀全部降级：卡片底部进度条与做饭步骤进度条「当前步」→ **暖白 `on_surface`**（已完成段 → 暗暖灰 `#5A4C40`）；备料已勾选小方块 → 暖白；侧栏选中细线 → 暖白；品牌火焰图标 → 暖白；品牌标 / Hero kicker 描边 → `outline`；计时结束横幅描边 → `outline` |
| 未动 | `colors.xml` 深色暖调 token 保留（bg #17120F / surface #241C17 / primary #FF7A2F / on_surface #FFF3E6 / on_surface_variant #C9B6A4 / ring #FFB37A 等）；`themes.xml` 与 `values-v31/themes.xml` 的 `android:colorAccent` / `android:colorControlActivated` 仍指向 `@color/primary`（平台主题属性，用于系统滚动边缘光 / 选择手柄等，**不是**文字色或控件背景填充）；`PlaceholderCoverView` 的占位封面沿用 `placeholder.json` 分类色（封面插画，不是 UI 文字/按钮） |

### 2. grep 自查结果（app/src）

```
A) Kotlin 中 R.color.(primary|amber|semantic_warn|on_primary) 引用 → 0 hits
B) Kotlin 中 R.color.ring 引用 → 8 处，全部是焦点环 / 聚焦外描边（非文字、非填充）：
   DetailActivity.kt:242（聚焦栏描边）、MainActivity.kt:252（railItem 聚焦描边）、
   SearchActivity.kt:208（九宫格键聚焦描边）、FocusableCardView.kt:23（卡片焦点 ring）、
   Widgets.kt:25/46/67/148（primaryPill / ghostPill / chip / sidebarItem 聚焦描边）
C) 所有 setTextColor / setColorFilter → 仅 on_surface / on_surface_variant / text_tertiary（无橙 / 琥珀）
D) Kotlin 橙系十六进制字面量 → 仅 FocusableCardView.kt:27 焦点外发光 0x33FF7A2F（+ 注释里的 #FFB37A/#FF7A2F 说明）
E) res XML 橙系引用 → 仅 themes.xml / values-v31/themes.xml 的 colorAccent / colorControlActivated 4 行（平台属性）
F) Widgets.kt STATE_SELECTED 填充 → #2E231C（chip）/ #2E231C（sidebar），描边 #6B5645；无橙色 selected 底
```
结论：app/src 下橙系文字色 **0 命中**；未聚焦控件橙色填充 **0 命中**；橙色只出现在焦点环 / 外描边 / 焦点外发光。

### 3. 构建 / 单测 / APK

```
> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 18s（67 条全绿，与上节同一集合）

> Task :app:assembleDebug
BUILD SUCCESSFUL in 18s
39 actionable tasks: 3 executed, 36 up-to-date
```

- 归档（同名覆盖）：`02-apks/HowToCookTV_v0.2.2-debug.apk`
- 字节数：**18,958,251 B**；SHA-256：`821dfb859ece76265940d3018837eda5b3c391ccb94067fee4a0b93fcced6778`
- `aapt2 dump badging`：`versionCode='4' versionName='0.2.2'`；签名 V3.0 证书 `07d651df…62fc7`

### 4. 复验要点（文字颜色）

1. 任意屏正文 / 标题 / 按钮 / chip / Tab / 步骤编号 / 计时数字 / 卡片菜名与副标题 / 侧栏项均为暖白 `#FFF3E6`；不再出现橙色或琥珀色文字。
2. 橙色只出现在「当前焦点」那一个控件的外环（及卡片焦点外发光）；未聚焦控件一律深底 + 细描边 + 暖白字，无橙底、无橙字。
3. 筛选 chip / 顶部 Tab 选中项 = 暖白粗体 + 略亮的深色底 + 细线（无外环）；焦点移到它上面才出现完整 ring + 放大（选中且聚焦仍可一眼区分）。
4. 左栏选中项 = 暖白文字 + 深色底 + 左侧 2dp 暖白细线；聚焦项有 ring。
5. 做饭：步骤进度条当前段与卡片进度条为暖白；备料勾选方块暖白；计时大数字为暖白，「到点 / 计时中」靠文案与按钮表达。
6. 同一屏只有一个明显焦点环（与上节「焦点与橙色用法规范」复验一致）。

---

## 0.2.3 全量封面接入（374/374 has-cover、placeholder = 0）

操作者硬验收：**全部菜品都要有本地封面**。本轮把在上游仓库里没有自带图的 197 道菜全部接入本地封面（0.2.2 时 177 有封面 / 197 占位），并把版本推进到 `0.2.3 / versionCode 5`。未 git commit、未操作盒子、未改 `dishes/` 与 `tips/`、未改已有 177 张封面文件（按 mtime 核对：`covers/` 仅新增 197 张、`covers/full/` 仅新增 197 张）。

### 1. 接入数量

| 来源 | 道数 | 说明 |
|---|---:|---|
| `supplement-v1` | 149 | `images-manifest-v2.json` 中 `v1-commons` 候选（Commons 检索图）选 1 张/道 |
| `supplement-v2` | 13 | 同上，`v2-extra`（Openverse/Flickr）候选 |
| `web-search` | 32 | 22 道来自 `research/images-web`（task I 网页图）+ 10 道本轮网页/CC 重找替换 |
| `repo-candidate` | 3 | 上游仓库 `dishes/` 自带图（73 土豆炖排骨、86 葱油桂鱼、64 青椒土豆炒肉，Unlicense） |
| 合计 | **197** | 加上原有 177 张 = **374/374 has-cover，placeholder 0** |

- 产出文件：`app/src/main/assets/covers/<slug>-480.webp` 197 张 + `app/src/main/assets/covers/full/<slug>-960.webp` 197 张（共 394 个新文件，命名用 `recipes.json` 的 slug，如 `vegetable_dish__炒茄子-480.webp`）；已有 177 张未动。
- 规格：16:9 居中裁剪（个别按需调锚点/缩放，见 §3）→ 480×270 卡片 WebP（quality 80 起逐级下调，目标 ≤ 28KB 兜底 ≤ 30KB）+ 960×540 详情 WebP（quality 82 起下调，目标 ≤ 110KB）。
  - 新 197 张卡片：均值 **19,544 B**（≈19.1KB，与既有 177 张均值 19.5KB 持平），最大 29,368 B，最小 6,362 B；合计 3,850,078 B。
  - 新 197 张详情：均值 64,213 B，最大 109,750 B；合计 12,650,040 B。
- 全量入库后 `assets/covers/` 374 张（7,298,060 B）+ `assets/covers/full/` 374 张（21,629,744 B）。

### 2. 选图与目视核对方法

1. **候选池**（只读输入）：197 道占位菜的候选共 **317 张**——173 道来自 `images-manifest-v2.json`（286 张候选：113 道 2 张、60 道 1 张）+ 24 道来自 `research/images-web/covers-web-manifest.json`（24 张，含 22 道 v2 missing 与 2 道仓库候选）+ 4 道菜的 `cover.candidateFiles` 仓库候选（7 张）。工作清单：`verify/j-covers/work/worklist.json`。
2. **首轮筛查（contact sheet）**：Pillow 拼 4×6 格（每格 400×225 = 16:9 裁剪预览 + 菜名/候选号/尺寸/许可标签），共 14 张（`verify/j-covers/sheets/sheet_01..14.jpg`），逐张读完 317 张候选。
3. **疑点放大核对**：对拿不准的 26 个候选再拼 3×4 大图（`verify/j-covers/zoom/zoom_01..03.jpg`，非裁剪全图）复核；对疑似水印的 7 张做四角放大检查（`zoom/watermark_check.jpg`）。
4. **网页重找**：对不匹配 / 质量差的 10 道，先用 Openverse（许可白名单 `cc0,by,by-sa,pdm`，走本机代理 `127.0.0.1:12450`）+ Wikimedia Commons API 检索并拼核对表（`verify/j-covers/websearch/sheets/search__*.jpg`、`zoom/shortlist.jpg`），CC 源找不到合适图的再用 Bing/Baidu 图片检索（`websearch/cn*/…/sheet*.jpg`）选普通家常横图，许可一律如实标注 `unknown (web)` 并记录来源页 URL。
5. **成品再核对**：用 197 张最终 480×270 WebP 再拼 9 张成品核对表（`verify/j-covers/final_sheets/final_01..09.jpg`）逐张看一遍，确认裁剪、无水印、能一眼认出本菜；对 2 道裁剪不理想的（带把肘子、皮蛋瘦肉粥）再换图/换候选并重建后复查。

### 3. 目视核对结果：换掉 / 调整 12 道，其余 185 道按候选池选优

**A. 网页/CC 重找替换（10 道，原候选对不上或不合格）**

| # | 菜名 | 原候选问题 | 新图 | 许可 |
|---|---|---|---|---|
| 024 | 清蒸南瓜 | 杂菜拼盘（含牛油果/青菜），不是蒸南瓜 | Commons `File:Danhobak-jjim.jpg`（蒸南瓜块配豆） | CC BY 4.0 |
| 046 | 红烧鸡翅 | 自助餐托盘里的炸鸡翅，构图乱 | Flickr「亨利市长做的 西洋红烧鸡翅～」 | CC BY-SA 2.0 |
| 127 | 豆角焖面 | 一碗汤面（无豆角、无焖面形态） | 百度百家号家常豆角焖面成品（1280×800） | unknown (web) |
| 133 | 利提巧卡 | 只有 chokha 茄子泥 / 一堆发灰的 litti 球 | Commons「Litti chokha」陶碗成品 | CC BY-SA 4.0 |
| 136 | 麻油拌面 | 单纯一盘光面条 | Flickr「Sesame Oil Noodles 麻油麵線」 | CC BY 2.0 |
| 141 | 酸辣蕨根粉 | 两张都是未开封的干粉包装袋 | Flickr「Cold Fern Root Noodles (jue gen fen)」 | CC BY 2.0 |
| 170 | 皮蛋瘦肉粥 | 粥面糊状、看不到皮蛋/瘦肉 | 新浪家常皮蛋瘦肉粥成品（1080×719） | unknown (web) |
| 175 | 紫菜蛋花汤 | 一桌三碗（米饭/豆腐/汤），汤只是配景 | 新浪「家常紫菜蛋花汤」单碗成品 | unknown (web) |
| 176 | 冬瓜茶 | 手举带品牌 logo 的纸杯 / 瓶装饮料 | Commons「Winter melon punch」无品牌杯装 | CC0 |
| 177 | 可乐桶 | Jack Daniel's 罐装预调酒广告图 | Flickr 两杯威士忌可乐 | CC BY 2.0 |

**B. 候选内换图（2 道）**：040 带把肘子（A 图左侧是另一盘薯角 → 换 B 图整只肘子木托板）；073 土豆炖排骨（v1 候选像咖喱炖 → 改用仓库 `dishes/meat_dish/土豆炖排骨/排骨1.jpg`，Unlicense）。

**C. 裁剪去水印（2 道，不换源）**：003 炒土豆和胡萝卜蒸菜（右下角「快传号/把我看饿」→ 左对齐 70% 裁剪）；189 蒜香酱油（底部「知乎 @甜心爱吃小笼包」→ 0.83 倍顶部对齐裁剪）。

**D. 裁剪锚点微调（4 道）**：111 吐司果酱（cy=0.04 保留吐司边）、136 麻油拌面（cy=0.22 保留挑面主体）、195 红柚蛋糕（cy=0.36 对准蛋糕切片）、046 红烧鸡翅（cy=0.40 对准整盘）。

### 4. 许可标注统计

**新增 197 张（写入各自 `cover.images[0].license`）**

| 许可 | 张数 |
|---|---:|
| CC BY-SA 4.0 | 53 |
| CC BY-SA 2.0 | 26 |
| CC BY-SA 3.0 | 8 |
| CC BY-SA 2.5 | 1 |
| CC BY 2.0 | 31 |
| CC BY 4.0 | 12 |
| CC BY 3.0 | 6 |
| CC BY 2.5 | 1 |
| CC0 | 27 |
| Public domain | 4 |
| Unlicense | 3 |
| unknown (web) | 25 |
| **合计** | **197** |

汇总：CC BY-SA 88、CC BY 50、CC0 27、Public domain 4、Unlicense 3、`unknown (web)` 25（网页公开图片、来源页未标注许可；`licenseNote`/`note` 已注明仅作菜品示意图，转载/商用需自行核实；来源页 URL 写在 `sourcePageUrl`）。
全量 374 张封面（各菜首图）：Unlicense 180、CC BY-SA 88、CC BY 50、CC0 27、Public domain 4、`unknown (web)` 25。

### 5. 数据文件更新

- `app/src/main/assets/data/recipes.json`：197 条 `coverStatus` `placeholder` → `has-cover`；`cover.file = "covers/<slug>-480.webp"`、`cover.fullFile = "covers/full/<slug>-960.webp"`、`cover.width/height = 480/270`、`cover.placeholder = null`；`cover.sourcePath` 写相对补充路径（`research/images/raw/<菜>/NN.jpg`、`research/images-extra/raw/<菜>/NN.jpg`、`research/images-web/raw/<菜>/01.jpg`、`dishes/...` 或 null）；`cover.images[]` 每条写入 `file / origin / sourcePath / sourcePageUrl / directImageUrl / author / license / licenseUrl / downloadedAt / sourceStatus="bundled" / width=480 / height=270 / bytes / alt`；`candidateFiles` 原样保留（4 道菜的仓库候选清单未删）。`generatedAt` 更新。
- `app/src/main/assets/data/search-index.json`：197 条 `hasCover` false → true（374 条全 true），与 recipes 保持一致。
- `app/src/main/assets/data/menu-pack.json`：`packVersion` **1 → 2**、`generatedAt` 更新；`packId` 仍 `builtin-v1`、`recipeCount` 仍 374、`minAppVersion` 仍 1、`sources[0].recipeCount` 仍 374、`sha256` 按 `MenuPack.kt` 注释「预留：外部数据包 zip/清单的 sha256 校验值（内置包为空）」保持空串（代码当前不对内置包做 sha256 校验，见 `MenuPackRepository.readManifest`）。**packVersion 语义**：外部包（`filesDir/packs/<packId>/`）只有 packVersion 严格高于内置包才覆盖，同版本优先内置包；内置数据内容变动后升到 2，让按 0.2.2 数据生成的外部包（packVersion ≤2）不会盖掉新内置包，外部包需 ≥3 才能覆盖。
- 占位代码路径保留：`placeholder.json`、`PlaceholderCoverView`、`PlaceholderPalette`、`Recipe.placeholderGlyph`、`RecipeRepository.placeholderRecipes()` 等均未删除（目前返回空集，兼容未来数据）。

### 6. 单测更新（67 → 70 条，全绿）

- `RecipeRepositoryTest`：
  - `coverStatusCountsAre177HasCoverAnd197Placeholder` → `coverStatusCountsAre374HasCoverAnd0Placeholder`（374 has-cover / 0 placeholder / 374 有封面 + 0 占位配方）；
  - `coverAndFullCoverPathsResolveInsideAssets`：`covers` 与 `covers/full` 各 374 张，374 条菜谱的 `cover.file` / `cover.fullFile` 都存在于 assets，placeholder 计数 0；
  - **新增** `allRecipesAreHasCoverWithBundledCoverAndFullFiles`：所有 recipes `coverStatus == has-cover`、`cover.placeholder == null`、`cover.file/fullFile` 既有 assets、`cover.images[0].file == cover.file` 且 `sourceStatus == bundled`、许可非空；`covers` / `covers/full` 各 374 张；
  - `placeholderGlyphMatchesExportRule` 保留（对空 placeholderRecipes 仍成立，注释已说明）。
- `MenuPackRepositoryTest`：内置包 `packVersion` 1 → 2；全量封面后 `coverUri` 断言改为「374 条全部 hasCover 且 full 封面 URI 可解析」；外部包优先测试改为 外部 packVersion 3 覆盖 / 同版本 2 不覆盖（语义不变）。
- 补图硬规则（协调者转达操作者要求：**只补封面字段，不新增 / 不改名 / 不覆盖原条目**）新增 2 条断言（`RecipeRepositoryTest`）：
  - `recipesStayExactly374WithUniqueIdSlugNameUidAndAllHasCover`：recipes 恰好 374 条，id / slug / 菜名 / uid 各 374 唯一，`uid == howtocook:<id>`，`coverStatus` 全为 `has-cover`，search-index 374 条 id 集合一致且 `hasCover` 全 true；
  - `nonCoverFieldsAndOriginalCoversMatchExportBaseline`：与上游导出基线 `seed/export-out/recipes.json` 逐条对比——顺序与 id 不变，除 `cover` / `coverStatus` 外所有字段逐条相等（`base == now.copy(cover = base.cover, coverStatus = base.coverStatus)`），原 177 条 has-cover 的 `cover` 原样保留（基线文件不存在时自动跳过）。
- 其余 67 条保持原样通过。执行结果（`build-logs/testDebugUnitTest.log`）：**70 条，0 failures / 0 errors / 0 skipped**（RecipeRepository 20、MenuPack 4、PlaceholderPalette 3、UserStore 10、BatchWindow 4、CookingSteps 7、RecipeFilters 3、RecipeMeta 4、SearchLogic 6、StepHighlighter 5、TonightPicker 4）。

### 7. 构建与归档

```
> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 1m 17s
28 actionable tasks: 12 executed, 16 up-to-date

> Task :app:assembleDebug
BUILD SUCCESSFUL in 22s
39 actionable tasks: 6 executed, 33 up-to-date
```

- 归档：`02-apks/HowToCookTV_v0.2.3-debug.apk`
  - 字节：**35,619,124 B**；SHA-256：`f6424075d088f8d6a2792f8cdf6a2943c8a4b9e1d96e6755fe491b75ea06634e`（按硬规则复核后重建的同名归档，覆盖此前 35,505,548 B / `4ca48dc0…` 版本）
  - `aapt2 dump badging`：`versionCode='5' versionName='0.2.3'`；签名与 0.2.2 同一证书（V3 SHA-256 `07d651df…62fc7`）
  - 包内校验：`assets/covers/*.webp` 374 张、`assets/covers/full/*.webp` 374 张、`assets/data/recipes.json` 374 条 `has-cover`（引用文件 0 缺失）、`menu-pack.json` packVersion 2。

### 7b. 硬规则核对：只动封面字段（0 新增、0 改名、0 覆盖）

按协调者转达的操作者硬规则（`msg_8f3396b520f9`）复核当前 `app/src/main/assets/data/` 与原导出基线 `seed/export-out/`：

| 项 | 结果 |
|---|---|
| `recipes.json` 条数 / 顺序 | 374 条，与基线 id 顺序完全一致（无新增、无删除、无改名） |
| `recipes.json` 字段差异 | 逐条 diff：**仅** 197 条的 `cover` 与 `coverStatus` 变化，其余字段 0 差异；原 177 条 has-cover 的 `cover` 逐字节不变 |
| `recipes.json` 文档级字段 | 为严格「原有其他字段保持不变」，`generatedAt` 已还原为基线值 `2026-12-17T15:52:13+08:00`（此前一度改写过，已复原）；与基线唯一差异 = 197 条封面字段 |
| `search-index.json` | 条目差异**仅** 197 条 `hasCover: false → true`（封面派生字段）；`generatedAt` 同样还原为基线值；其余字段 0 差异 |
| `menu-pack.json` | 非菜谱条目；按任务 J 升 `packVersion 1 → 2`（`packId` / `recipeCount` / `sources` 不变，`sha256` 仍为空串） |
| 唯一性 | id 374、slug 374、菜名 374、uid（`howtocook:<id>`）374，全部唯一无重复 |
| 封面文件 | 已有 177 张（480+960）未改动；新增 197×2 个文件 |
| 回归保护 | 上述两条单测把规则固化：以后任何补图改动若动了非封面字段、增删条目或改动原 177 张封面，单测直接失败 |

### 8. files 清单摘要

| 路径 | 内容 |
|---|---|
| `app/src/main/assets/covers/<slug>-480.webp` | 新增 197 张（总计 374），480×270 WebP |
| `app/src/main/assets/covers/full/<slug>-960.webp` | 新增 197 张（总计 374），960×540 WebP |
| `app/src/main/assets/data/{recipes,search-index,menu-pack}.json` | 197 条封面字段 / 374 条 hasCover / packVersion 2 |
| `verify/j-covers/covers-supplement-manifest.json` | 197 条新增封面的来源 / 许可 / 字节清单（可追溯） |
| `verify/j-covers/sheets/sheet_01..14.jpg` | 317 张候选的首轮接触表（4×6，带菜名与许可） |
| `verify/j-covers/zoom/*.jpg` | 疑点放大核对（候选对比、水印四角、裁剪方案、成品复查） |
| `verify/j-covers/websearch/**` | 网页重找候选池、缩略图、核对表与原图（`sheets/`、`zoom/`、`cn/`、`cn2/`、`full/`） |
| `verify/j-covers/final_sheets/final_01..09.jpg` | 197 张成品 480 WebP 的最终核对表 |
| `verify/j-covers/work/*.py` | 工作清单 / 拼表 / 检索 / 选图构建 / 数据写回 / 校验脚本 |

### 9. 主盒复验要点（0.2.3）

1. 安装 `02-apks\HowToCookTV_v0.2.3-debug.apk`，`dumpsys package` 应为 `versionCode=5 / versionName=0.2.3`；设置页「离线菜谱」行显示 `374 道 · 10 个分类 · 有封面 374 道 · 占位封面 0 道`。
2. 首页 / 分类页 / 收藏 / 最近 / 搜索 / 详情 / 做饭：任意菜谱都显示真实封面图片（不再出现分类渐变 + 首字的占位块），480×270 卡片与 960×540 详情大图加载正常、无绿框/花屏。
3. 抽查换图项（应能一眼对上菜名）：清蒸南瓜、红烧鸡翅、豆角焖面、利提巧卡、麻油拌面、酸辣蕨根粉、皮蛋瘦肉粥、紫菜蛋花汤、冬瓜茶、可乐桶、带把肘子、土豆炖排骨、炒土豆和胡萝卜蒸菜（已去水印）、蒜香酱油（已去水印）。
4. 数据包外置（可选）：`filesDir/packs/builtin-v1/` 放 packVersion ≤2 的旧包不会覆盖内置包（内置包已升到 2）；packVersion ≥3 才覆盖。
5. 已知限制不变：步骤内嵌图片（9 处指向未入包 `covers/extra/`）仍不显示；`tips` 仍不做页面。

---

## 0.2.4 主盒 0.2.2 复验缺陷修复（滚动焦点 + 顶部栏 + 筛选 chip 可达 + 小项）

依据：`verify/2b-022/result.md`（主盒 0.2.2 复验结论「部分通过」：B1 ↓ 每 4–5 行跳侧栏、B2 列 4 → 跳搜索 chip、C1 首页顶栏仍被覆盖、chip 不可达等）。0.2.3 已归档（全量封面 374/374），故按规则升版为 **`versionCode=6` / `versionName="0.2.4"`**，归档 `HowToCookTV_v0.2.4-debug.apk`。未操作盒子、未 git commit、**未动数据 / 封面**（`app/src/main/assets/**` 0 改动，`recipes.json` 与 0.2.3 逐字节一致）。

### 1. 逐项对照表（复验缺陷 1–6 + 顺带确认 7）

| # | 复验问题 | 改法 | 文件 · 关键代码点 |
|---|---|---|---|
| 1【高】 | 分类 / 收藏 / 最近网格按 ↓ 每 4–5 行跳到左栏侧栏；跳后按 → 回网格回退 1–3 行 | 方向键由网格自己接管：卡片 `setOnKeyListener` 拦截 `DPAD_UP/DOWN/LEFT/RIGHT`，目标位置用纯函数 `GridNavigation` 计算（↑↓ = `current ± 4` 行；↓ 到最后一行 / ↑ 到第一行返回 `NONE`）。目标卡片已 attach → `focusCard()`（`requestFocus` + `requestRectangleOnScreen` 最小滚动）；目标行在视口外 → 先 `ensureLoaded(target+1)` 追加窗口，再用 `scrollToPositionWithOffset` 把目标行滚到视口底/顶（只滚 1 行），`postFocusWhenAttached` 等布局完成后聚焦。到底 ↓ 消费事件原地停住，**不再交给系统 focus search 去选左栏** | `ui/ContinuousRecipeGrid.kt`：`handleCardKey`、`moveFocusTo`、`postFocusWhenAttached`、`focusCard`、`attemptFocus`、`submit/focusIndex/focusByUid`；`logic/GridNavigation.kt`：`verticalTarget` |
| 2【中高】 | 筛选 chip 在列表非空时不可达（网格第一行 ↑ 6 次不动），筛选实际用不了 | 网格第一行按 ↑ → `grid.onUpFromFirstRow` → `focusSelectedChip()` 聚焦当前选中的筛选 chip；第一行卡片 `nextFocusUpId` 也指向它（`grid.upFocusTargetId`，按键拦截之外的兜底）。chip 行按键：`↓` 回网格（`focusGridFromChips()` 按 `grid.focusedUid` 恢复，无记忆回第 0 项）；最左 chip `←` → 侧栏当前选中分类（侧栏项已分配 view id）；最右 chip `→` 原地停住；右上「搜索」chip `↓` 也回网格。chip 聚焦有 ring + 1.05 放大（`Widgets.chip`），OK 切换筛选 → `refresh(resetScroll=true)` → `focusFirstCardOrChip()` 回顶部第 1 张卡 | `CatalogActivity.kt`：`buildContent`（chip `setOnKeyListener`、`grid.onUpFromFirstRow`、`grid.upFocusTargetId`）、`focusSelectedChip`、`focusGridFromChips`、`buildSidebar`（侧栏项 id） |
| 3【中】 | 首页滚到第 3 行时「继续做饭 2 道 ›」压在顶部栏「HowToCook TV / 推荐」上（仅靠 `ScrollView.clipChildren` 在真机未生效） | 主区由 `LinearLayout(VERTICAL)` 改为 **`FrameLayout`**：`ScrollView` 只占顶栏下方区域（`topMargin = 40 设计 dp` = 9dp 顶部留白 + 31dp 栏高），**顶栏在 `ScrollView` 之后加入 FrameLayout**（后绘制 → 覆盖在上层）且背景为不透明 `@color/bg`（`Shapes.roundRect(bg, 0f)`）+ 内部 `paddingTop 9dp`，主区 `clipChildren=true`。不再依赖 `ScrollView.clipChildren`。`wireFocus()` 移到 `buildTopBar()` 之后（保持顶部「推荐」Tab ↔ Hero 焦点链） | `MainActivity.kt`：`buildContent`（`TOPBAR_HEIGHT_DP=40` / `TOPBAR_PADDING_TOP_DP=9`）、`buildTopBar`、`wireFocus` |
| 4【低】 | 列 4 按 → 跳到右上「搜索 菜名 / 食材」chip；跳侧栏后按 → 回网格回退 1–3 行 | `GridNavigation.horizontalTarget`：行尾 → 返回 `NONE` → `handleCardKey` 消费事件原地停住（不再跨区）；行首 ← 返回 `NONE` → `onLeftEdge` 回调（分类页未设置 → 返回 false → 保持系统默认回侧栏）。`ContinuousRecipeGrid` 注册 `ViewTreeObserver.OnGlobalFocusChangeListener`：焦点离开网格时记住 `lastFocusedIndex`（`pendingRestoreIndex`），焦点从外部回到网格且落点不同 → `post { restoreFocus(...) }` 按原卡索引恢复（未 attach 时 `moveFocusTo` 滚动过去）；程序化 `focusIndex` / `focusByUid` / `submit(resetScroll=true)` 清掉记忆，避免干扰切分类 / 切筛选 / 从详情返回 | `ui/ContinuousRecipeGrid.kt`：`horizontalTarget` 调用、`onLeftEdge`、`globalFocusListener`、`restoreFocus`、`isInsideGrid`；`logic/GridNavigation.kt`：`horizontalTarget` |
| 5【低】 | 详情页「工具」渲染两次（118/374 道菜谱 `ingredients[]` 含 `type=="tool"` 组且又有 `tools[]`） | UI 层去重：`buildLeftColumn` 跳过 `type == "tool"` 的 ingredients 分组；工具只由「工具」段渲染一次（有工具组时用分组 items，否则用 `recipe.tools`，两组内容已核对 118/118 完全一致）。**数据未改** | `DetailActivity.kt`：`buildLeftColumn`（`recipe.ingredients.filter { it.type != "tool" }` / `toolGroupItems`） |
| 6【低】 | 收藏 / 最近页无更多数据时仍显示「▼ 到底继续加载」 | 提示条动态化：`ContinuousRecipeGrid.onWindowChanged`（`submit` / 追加窗口时触发）→ `CollectionActivity.updateHintBar()` / `CatalogActivity.updateHintBar()` 仅在 `grid.hasMore`（还有未加载条目）时加「▼ 到底继续加载」；到底后 / 条目 ≤24 时该提示消失。分类页同样实时反映 | `ui/ContinuousRecipeGrid.kt`：`hasMore`、`onWindowChanged`；`CollectionActivity.kt` / `CatalogActivity.kt`：`updateHintBar` |
| 7【顺带确认】 | 确认当前包已是「文字统一暖白 #FFF3E6、橙色仅焦点环 / 描边」（0.2.2 主盒报告里「换一道未聚焦=橙字」是**白字版之前的旧 0.2.2 包**观感） | 确认：白字版在 0.2.2 末尾（同名重打包）完成，**0.2.3 与 0.2.4 都建立在白字版之后**。`Widgets.primaryPill/ghostPill/chip`、`SidebarItemView` 文字色全部 `on_surface`；`app/src/main/java` 下 `R.color.primary` 引用 **0 处**（grep）；橙色只出现在 focus ring（`#FFB37A`）/ 焦点描边 / 焦点外发光。主盒复验要点已包含「按钮 / 文字是暖白不是橙字」 | `ui/Widgets.kt`、`ui/FocusableCardView.kt`、`ui/Ui.kt`（`installFocusScale`） |

### 2. 单测（74 条全绿）

- 新增 `logic/GridNavigationTest.kt` **4 条**（把「下一行 / 下一列目标位置」抽成纯函数后单测）：
  - `verticalTargetMovesWholeRow`（374 条：0→4、3→7、4→0… 连续 20 次 ↓ 始终同列）；
  - `verticalTargetReturnsNoneAtTopAndBottom`（首行 ↑ / 末行 ↓ / 末行不足 4 项越界 / 空列表 / 非法参数均 `NONE`）；
  - `horizontalTargetStaysInsideRow`（行内左移右移、行尾 → = `NONE`、行首 ← = `NONE`、374%4=2 的末行边界）；
  - `columnOfWorks`。
- 执行结果（`build-logs/testDebugUnitTest.log`）：**74 条，0 failures / 0 errors / 0 skipped**（MenuPack 4、PlaceholderPalette 3、RecipeRepository 20、UserStore 10、BatchWindow 4、**GridNavigation 4**、RecipeFilters 3、RecipeMeta 4、SearchLogic 6、StepHighlighter 5、CookingSteps 7、TonightPicker 4）。原有 70 条全部保持通过。

### 3. 构建与归档

```
> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 47s
28 actionable tasks: 4 executed, 24 up-to-date

> Task :app:assembleDebug
BUILD SUCCESSFUL in 16s
39 actionable tasks: 3 executed, 36 up-to-date
```

- 归档：`02-apks/HowToCookTV_v0.2.4-debug.apk`
  - 字节：**35,681,736 B**；SHA-256：`56e0e1a253ec6dcc35104ce4abbac97c6e712fd62d76ec61e1f0a1ffbf15ab92`
  - `aapt2 dump badging`：`versionCode='6' versionName='0.2.4'`；签名与 0.2.2 / 0.2.3 同一证书（V3 SHA-256 `07d651df…62fc7`）
  - 包内资产与 0.2.3 一致：1448 条目 / 753 个 assets（`covers` 374 + `covers/full` 374 + data 等），数据与封面未变。

### 4. 主盒复验要点（0.2.4）

1. 安装 `HowToCookTV_v0.2.4-debug.apk`，`dumpsys package` 应为 `versionCode=6 / versionName=0.2.4`；设置页仍显示 `374 道 · 10 个分类 · 有封面 374 道 · 占位封面 0 道`。
2. **分类页连续 ↓（缺陷 1）**：在「全部」从第 1 张卡一路按 ↓ 直到第 374 道（芋泥雪媚娘 / 炸鲜奶），全程焦点都留在网格卡片、**不跳左栏**（重点看每 4–5 行与每批 24 项追加的接缝处）；到底后再按 ↓ 焦点停在最后一行不动（无页码、无崩溃）。↑ 逐行返回第一行，第一行再按 ↑ 到筛选 chip。
3. **筛选 chip 可达（缺陷 2）**：网格任意位置按 ↑ 回第一行后再按 ↑ → 焦点到当前选中的筛选 chip（外环 + 放大）；←→ 切换 chip；OK 应用（列表回顶部、`共 N 道` 更新、焦点回第 1 张卡）；↓ 回网格（回到之前那张卡）；chip 行最左再按 ← 到左栏当前选中分类；侧栏按 → 回网格。
4. **行内左右（缺陷 4）**：第 4 列按 → 焦点原地不动（不跳右上「搜索 菜名 / 食材」）；第 1 列按 ← 到左栏；从左栏按 → 回网格时焦点回到**离开前那张卡**（不再回退 1–3 行）。
5. **首页顶栏（缺陷 3）**：向下滚到第 2 / 第 3 行时，顶栏「HowToCook TV / 推荐 / 分类 / 收藏 / 最近 / 搜索 / 离线 · 374 道菜谱」始终保持完整不被「继续做饭 N 道 ›」等行标题压住（对照旧证据 `verify/2b-022/09-home-row3.png`）。
6. **详情页工具去重（缺陷 5）**：打开「芋泥雪媚娘」「葱煎豆腐」等 118 道命中菜谱之一，左栏「工具」只出现一次；其它原料 / 计算分段不变。
7. **提示条（缺陷 6）**：收藏页（1 条）/ 最近页（<24 条）底部不显示「▼ 到底继续加载」；分类「全部」在还有未加载批次时显示，滚到底后消失。
8. **文字颜色（顺带确认 7）**：按钮 / 标题 / 卡片文字均为暖白 `#FFF3E6`，橙色只出现在当前焦点那一个控件的外环（「换一道」未聚焦 = 深底 + 细描边 + 暖白字，不是橙字）。
9. **回归**：从详情返回按 uid 回原卡与滚动位置、切分类 / 切筛选回顶部、长按 OK 收藏、做饭计时走秒 / 常亮 / 退出确认、首页「换一道」与「开始做饭」、搜索页。

---

## 0.2.5 菜单数据包更新链路（把 MenuPackRepository 的 TODO 做成可用）

> 操作者明确：只做「以后可以定期加菜」的能力 —— **不加新菜、不改当前 374 道菜单与封面**。
> 本轮未 git commit、未操作盒子；`app/src/main/assets/**` 未改动（`recipes.json` 374 条 / `menu-pack.json` packVersion 2 /
> 封面 374+374 与 0.2.4 一致，APK 内 753 个 assets 逐项核对不变）。
> 版本 **`versionCode=7` / `versionName="0.2.5"`**。

### 1. 目标与交付对照

| # | 任务要求 | 交付 |
|---|---|---|
| 1 | 数据包 manifest 与约定（兼容 `pack-manifest.draft.json`，可精简）+ 检查地址常量 + zip 内容 | 远端清单模型 `RemotePackManifest`（`PackUpdate.kt`）：`schemaVersion=1` / `packId` / `packVersion`（整数）/ `generatedAt` / `minAppVersionCode` / `recipeCount` / `sources[].{sourceId,displayName,license,licenseName,licenseUrl,url,author,recipeCount}` / `packUrl` / `sha256` / `size`；草案里的 `packName`/`channel`/`generator`/`artifacts`/`compatibility`/`rollback` 等未知字段忽略。地址常量 `PackUpdateConfig.DEFAULT_MANIFEST_URL = https://github.com/yexingyu0319/howtocook-tv/releases/latest/download/pack-manifest.json`（未联网验证），构建期可用 `-Phowtocook.packManifestUrl=...` 覆盖 `BuildConfig.PACK_MANIFEST_URL`，运行期可改 `PackUpdateConfig.manifestUrl`。zip 结构：`menu-pack.json`（根，安装时归一写入 `data/menu-pack.json`）、`data/recipes.json`、`data/search-index.json`、`data/placeholder.json`、`data/tips.json`（可选）、`covers/*.webp`、`covers/full/*.webp`、`ATTRIBUTION.md`（README 已写清） |
| 2 | 后台检查（不阻塞进入）：HttpURLConnection、权限、条件、超时 5–8s、失败静默、24h 节流、离线跳过 | `PackNetwork`（JDK `HttpURLConnection`，清单连接 5s / 读取 8s，下载连接 5s / 读取 15s，跟随重定向，无新增依赖）；`AndroidManifest.xml` 新增 `INTERNET` + `ACCESS_NETWORK_STATE`；`PackUpdateCoordinator.checkForUpdate`：离线（`ConnectivityManager` 无 INTERNET 能力）→ `Offline` 不发请求不记时间；`PackUpdateSchedule.shouldCheck` 24h 节流（`SharedPreferences howtocook_prefs` → `menu_pack.last_check_at`）；条件 `schemaVersion==1 && packVersion > 活动包 packVersion && minAppVersionCode <= versionCode`（`PackManifestRules.decide`）；异常一律转成结果对象，后台静默。触发点：`MainActivity.loadData` 首页 UI 建好后再起协程 |
| 3 | 提示与用户确认：非模态、`发现新菜单数据包 vX（当前 vY）` [更新] [稍后]、不阻塞首页、「稍后」记版本 | 首页 Hero 上方提示条（`MainActivity.refreshUpdateBanner`）：标题 `发现新菜单数据包 vX（当前 vY）`，副行 `共 N 道菜谱 · S 个来源 · 体积`，`[更新]` `[稍后]`；初始焦点仍在「▶ 开始做饭」，提示条未聚焦不影响首页；「稍后」写 `menu_pack.dismissed_pack_version`（同版本不再提示）；焦点链 Hero ↑ → 更新 ↔ 稍后 → 顶部「推荐」Tab（隐藏时恢复 Hero ↑ → Tab） |
| 4 | 下载校验切换回滚 | `PackUpdateCoordinator.install` → 下载 zip 到 `cacheDir/pack-updates/` → `PackInstaller`：校验 `size` 与 `sha256`（不符失败）→ `PackZip.unzip` 防 zip-slip（拒绝对路径 / 盘符 / `..` / canonical 越界，条目数 ≤20000、总字节 ≤512MiB）到 `filesDir/packs/.tmp-*` → 校验 `menu-pack.json`（schemaVersion / packId / packVersion / minAppVersion）、`recipeCount` 与实际条数一致、`recipes.json` / `search-index.json` / `placeholder.json` 可解析 → 移入 `filesDir/packs/<packId>-v<packVersion>/` → 写 `menu_pack.active_pack_id` → `HowToCookApplication.reloadActivePack()` 进程内重载（`MenuPackRepository.reload` + 重新解析）→ 清理旧外部包（保留内置包）→ 删缓存 zip。任一步失败：删半成品、保留原活动包、返回简短原因（横幅 `更新失败：…（可重试）` / 设置页状态行 + toast，可重试）。设置页：当前数据包（packId · 版本 · 内置/外部 · 来源数 · 条数）、数据包更新状态行、`[检查菜单更新]`（force，忽略节流立即查，toast + 状态行；有新版弹 `[更新] [稍后]` 确认框）、`[回滚到内置包]`（有外部包时显示，确认后清 `active_pack_id` + 删全部外部包 + 重载）。`MenuPackRepository.loadActiveRepository`：外部包结构不合法或解析失败自动回落内置包（`ActivePackLoad.fellBackToBuiltin` / `fallbackReason` / `attemptedPack`），Application 回落时清 `active_pack_id` 并删损坏的外部包目录 |
| 5 | 单测（本地 fixture，不联网） | 新增 **33 条**（74 → **107 条**）：`PackUpdateRulesTest` 9（夹具 manifest 解析且 sha256/size 与 zip 一致、草案多余字段兼容、schema/版本/minAppVersion/字段非法拒绝、版本比较、24h 节流、sha256 已知向量、地址常量与覆盖）、`PackZipTest` 4（夹具解压、6 种 zip-slip 条目拒绝且不写出目标外、损坏 zip、目录/嵌套正常解压）、`PackInstallerTest` 9（安装 + 归一 `data/menu-pack.json`、size 不符、sha 不符、recipeCount 不符（远端/包内两种）、recipes.json 损坏、缺清单、packId/版本/minApp 不符、zip-slip 不留半成品、非 zip）、`PackUpdateFlowTest` 11（24h 节流 + force + 离线跳过 + 失败静默并记节流、schema/minApp 拒绝、安装切换 → 外部包读到 2 道测试菜 + 封面 URI 按外部包根解析 + 缓存/旧包清理、稍后记版本、失败保留原活动包可重试（sha/size/下载失败）、旧包清理、新包加载失败回退切换、回滚内置 374、缺文件损坏回落、recipes.json 损坏回落）。夹具：`app/src/test/resources/pack-fixture/`（`pack-v3.zip` 4,332 B / sha256 `2a50e1c3…ee2a`，含 2 道测试菜「测试菜一 / 测试菜二」+ pack-manifest.json + 3 份坏清单 + 解包后 JSON/封面；生成脚本 `verify/m-pack/make_fixture.py`） |
| 6 | 不得改变 | `assets/data/recipes.json` 374 条与封面、`assets/data/menu-pack.json`（仍 `builtin-v1` / packVersion 2 / 374）、既有 74 条单测（全部保持通过）、UI 视觉规范（暖白字 + 橙色仅焦点环；提示条/设置页按钮复用 `Widgets.primaryPill/ghostPill` 深底细描边，无橙色填充底） |
| 7 | 版本与交付 | `versionCode 7` / `versionName "0.2.5"`；离线 `testDebugUnitTest`（107 条全绿）+ `assembleDebug` 通过，日志 `build-logs/testDebugUnitTest.log` / `build-logs/assembleDebug.log`；APK 归档 `02-apks/HowToCookTV_v0.2.5-debug.apk`，**35,562,944 B**，SHA-256 `be59acd2ebbc583a5ed713a35678799b2b5e23b6bb44331ad9d5c030ac2c306f`；`PROGRESS.md` / `README.md` 已更新 |

### 2. 新增 / 修改文件

新增（main）：

- `data/PackUpdate.kt`：`RemotePackManifest` / `RemotePackSource` / `UpdateDecision` / `PackManifestRules`（parse / validate / isNewer / decide / describe）/ `PackUpdateConfig`（默认地址常量 + 可覆盖）/ `PackUpdateSchedule`（24h 节流）/ `PackDigest`（SHA-256）
- `data/PackStore.kt`：`PackKeyValueStore`（`MemoryPackKeyValueStore` / `SharedPrefsPackKeyValueStore`）+ `PackStore`（`active_pack_id` / `last_check_at` / `dismissed_pack_version`）
- `data/PackZip.kt`：`PackZip.unzip` 安全解压（zip-slip / 绝对路径 / 盘符 / 条目数 / 总量上限）
- `data/PackInstaller.kt`：`ExpectedPack` / `PackInstallResult` / `PackInstaller.install`（size + sha256 → 安全解压 → 清单 / 条数 / JSON 校验 → 归一 `data/menu-pack.json` → 原子移入 `packs/<packId>-v<ver>/`）
- `data/PackUpdateCoordinator.kt`：`PackCheckOutcome` / `PackInstallOutcome` / `PackUpdateCoordinator`（check / install / dismiss / cleanupOtherPacks，不依赖 Android）
- `data/PackNetwork.kt`：`PackNetwork.fetchText` / `download`（HttpURLConnection，5s/8s 超时、User-Agent `HowToCookTV/0.2.5`）
- `PackUpdateClient.kt`：Android 侧入口（IO 线程、结果对象、`summaryText` / `formatPackSize`）

修改（main）：

- `data/MenuPackRepository.kt`：`builtinPack` 改 `var` + `reload()`；外部包扫描跳过隐藏目录（`.tmp-*`）；新增 `validatePack(pack, appVersionCode)`、`loadActiveRepository(appVersionCode)`（外部包不可用 / 解析失败自动回落内置包，返回 `ActivePackLoad`）
- `data/RecipeRepository.kt`：`tips` 缺失时按空列表（数据包 zip 不强制 `data/tips.json`；内置包仍读 19 篇）
- `HowToCookApplication.kt`：新增 `packStore` / `packsRoot` / `updateCoordinator` / `packUpdateClient`；`repository` / `activePack` 由「lazy 固定」改为「按活动包解析 + 可重载」（首次访问仍在各页 `withContext(IO) { repo.preload() }` 里触发）；回落时清 `active_pack_id` 并删损坏外部包；新增 `reloadActivePack()` / `rollbackToBuiltinPack()`
- `MainActivity.kt`：新增首页顶部非模态更新提示条（`bannerHost` / `refreshUpdateBanner` / `startUpdate` / `restoreHeroFocusUp`）；`loadData` 完成后 `launchUpdateCheck()`（后台检查）；`onResume` 发现活动数据包变化时 `recreate()`（设置页更新 / 回滚后首页用新包重建）
- `SettingsActivity.kt`：新增「当前数据包」（packId · 版本 · 内置/外部 · 来源数 · 条数）、「数据包更新」状态行（上次检查时间 / 待更新版本）、`[检查菜单更新]`（手动 force 检查 + 结果 + 发现新版确认框）、`[回滚到内置包]`（有外部包时显示，确认后回滚 + 重建）；「运行期网络」文案更新；焦点上下链路
- `AndroidManifest.xml`：新增 `INTERNET` + `ACCESS_NETWORK_STATE`
- `app/build.gradle.kts`：`versionCode = 7` / `versionName = "0.2.5"`；`buildConfigField("String", "PACK_MANIFEST_URL", ...)`（`-Phowtocook.packManifestUrl=` 可覆盖）

新增（test）：`data/PackFixture.kt`（夹具访问器）、`data/PackUpdateRulesTest.kt`、`data/PackZipTest.kt`、`data/PackInstallerTest.kt`、`data/PackUpdateFlowTest.kt`；`app/src/test/resources/pack-fixture/`（zip 夹具 + 清单 + 坏清单 + 解包文件）；`verify/m-pack/make_fixture.py`。

### 3. 构建与单测关键日志

`testDebugUnitTest.log`：

```
> Task :app:compileDebugUnitTestKotlin
> Task :app:testDebugUnitTest

BUILD SUCCESSFUL in 32s
28 actionable tasks: 2 executed, 26 up-to-date
```

`assembleDebug.log`：

```
> Task :app:packageDebug
> Task :app:assembleDebug

BUILD SUCCESSFUL in 22s
39 actionable tasks: 5 executed, 34 up-to-date
```

单测结果（`app/build/test-results/testDebugUnitTest/*.xml`，**107 条，0 failures / 0 errors / 0 skipped**）：

```
data.MenuPackRepositoryTest   tests=4   failures=0
data.PackInstallerTest        tests=9   failures=0   ← 新增
data.PackUpdateFlowTest       tests=11  failures=0   ← 新增
data.PackUpdateRulesTest      tests=9   failures=0   ← 新增
data.PackZipTest              tests=4   failures=0   ← 新增
data.PlaceholderPaletteTest   tests=3   failures=0
data.RecipeRepositoryTest     tests=20  failures=0
data.UserStoreTest            tests=10  failures=0
logic.BatchWindowTest         tests=4   failures=0
logic.CookingStepsTest        tests=7   failures=0
logic.GridNavigationTest      tests=4   failures=0
logic.RecipeFiltersTest       tests=3   failures=0
logic.RecipeMetaTest          tests=4   failures=0
logic.SearchLogicTest         tests=6   failures=0
logic.StepHighlighterTest     tests=5   failures=0
logic.TonightPickerTest       tests=4   failures=0
```

编译警告：主代码新增 0（既有 4 条 warning 不变：CookActivity 1 / DetailActivity 2 / RecipeCoverView 1）；单测 0。

### 4. APK 事实核对（0.2.5 / versionCode 7）

- 归档：`02-apks/HowToCookTV_v0.2.5-debug.apk`
- 字节：**35,562,944 B**；SHA-256：`be59acd2ebbc583a5ed713a35678799b2b5e23b6bb44331ad9d5c030ac2c306f`
- `aapt2 dump badging`：`package: name='com.yexingyu.howtocook.tv' versionCode='7' versionName='0.2.5'`，`application-label:'HowToCook TV'`
- 权限：`INTERNET`、`ACCESS_NETWORK_STATE`（+ androidx 的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）
- 签名：V3 证书 SHA-256 `07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7`（与 0.1.0–0.2.4 同一把团队 key）
- 包内资产：753 个 assets = `covers/` 374 + `covers/full/` 374 + `data/` 5（`recipes.json` 374 条、`menu-pack.json` `builtin-v1` / packVersion 2 / 374、search-index / placeholder / tips）；**未包含**任何测试夹具 / 测试菜 / `pack-manifest` 文件
- 数据包切换后：外部包放 `filesDir/packs/<packId>-v<packVersion>/`，zip 里根 `menu-pack.json` 安装时同步写入 `data/menu-pack.json`

### 5. 怎么测 / 怎么用 / 怎么回滚

**离线单测**（无网络）：

```
gradlew.bat --no-daemon --console=plain --offline -Pkotlin.incremental=false ^
  -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest
```

- 夹具：`app/src/test/resources/pack-fixture/pack-v3.zip`（2 道测试菜「测试菜一 / 测试菜二」，sourceId `testkitchen`，packId `test-pack`，packVersion 3，4,332 B，sha256 `2a50e1c3714644a0efa2446266c2854a03e5da57a37b4589cc84eabf95c4ee2a`）；清单 `pack-manifest.json`（`size` / `sha256` 与 zip 一致）+ `pack-manifest-bad-schema.json`（schemaVersion 2）+ `pack-manifest-requires-newer-app.json`（minAppVersionCode 99）+ `pack-manifest-older.json`（packVersion 2）。重建夹具：`python verify/m-pack/make_fixture.py`。
- 覆盖：清单解析 / 拒绝（schema、版本、minAppVersion、字段非法）、版本比较、24h 节流（含 force / 离线 / 失败静默）、sha256 计算与不符拒绝、zip 解压 + zip-slip 防护、安装 → active 切换 → `MenuPackRepository` 读到外部包（2 道测试菜、封面 URI 指向 `packs/test-pack-v3/covers/...`）→ 回滚内置 → 374 道、外部包损坏自动回落（缺文件 / recipes.json 损坏）、旧包清理、新包加载失败回退、稍后记版本。

**上机手测（等仓库建好 / 或自建 HTTPS 地址；本轮未联网验证）**：

1. 发布侧：把数据包目录打成 `pack-v3.zip`（结构见 README「数据包 zip 结构」），算 `sha256` 和 `size`，写 `pack-manifest.json`（`packVersion` 必须严格大于内置包 2，`minAppVersionCode ≤ 7`），两者传到 `releases/latest/download/pack-manifest.json` 与 `packUrl` 指向的位置（GitHub Release 或任意 HTTPS 静态地址）。
2. 临时指向自建地址构建：`gradlew.bat ... :app:assembleDebug -Phowtocook.packManifestUrl=https://<host>/pack-manifest.json`（默认仍是 GitHub release 常量）。
3. 首次启动（有网）：首页加载完成后后台请求一次（24h 节流，`menu_pack.last_check_at` 写入）；发现新版时首页 Hero 上方出现 `发现新菜单数据包 v3（当前 v2）` + `[更新]` `[稍后]`，首页仍可正常操作、初始焦点在「▶ 开始做饭」。
4. 点 `[更新]`：横幅变「正在下载并校验…」→ 成功后 toast 并自动重建首页（顶部状态变 `离线 · N 道菜谱`）；`adb shell run-as com.yexingyu.howtocook.tv ls -R files/packs` 应看到 `packs/<packId>-v<ver>/`（含 `menu-pack.json`、`data/menu-pack.json`、`data/recipes.json`、`covers/...`），`cache/pack-updates/` 无残留 zip；设置页「当前数据包」显示外部目录、来源数、条数。
5. 点 `[稍后]`：提示条消失、焦点回 Hero；再启动同版本不再提示（`menu_pack.dismissed_pack_version`）。
6. 失败路径：把 `sha256` 改错 / `size` 改错 / zip 截断 → 提示 `更新失败：…（可重试）`，原活动包不变（设置页「当前数据包」仍为原包），可再按 `[重试]` 或从设置页重试。
7. 设置页 `[检查菜单更新]`：立即查（忽略节流），toast + 「数据包更新」状态行显示结果（已是最新 / 发现新菜单数据包 vX / 需要更新 App / 清单格式不支持 / 网络不可用 / 检查失败）；发现新版可直接在弹层里 `[更新]`。
8. `[回滚到内置包]`（有外部包时出现）：确认后 toast + 页面重建，`files/packs` 清空、`active_pack_id` 清除、设置页回到 `builtin-v1 · v2 · 内置 assets · 1 个来源 · 374 道`；首页/分类仍是 374 道。
9. 损坏自动回落：把 `files/packs/<packId>-v<ver>/data/recipes.json` 改坏（或删掉）→ 重启 App：不崩、自动回落内置 374 道，`logcat -s HowToCookPack` 有 `外部数据包不可用，已自动回退内置包：…`，`active_pack_id` 被清、损坏目录被删。
10. 离线：断开网络启动 → 不请求、不报错、不写 `last_check_at`，首页照常；设置页手动检查提示「网络不可用，已跳过检查」。
11. 回归：374 道菜单 / 封面 / 搜索 / 收藏 / 做饭 / 0.2.4 修复项不受影响；首次安装（无外部包）时设置页不显示 `[回滚到内置包]`。

**怎么回滚**：

- App 内：设置 → `[回滚到内置包]` → 确认（清 `menu_pack.active_pack_id`、删全部 `filesDir/packs/**`、清 `dismissed` 记录、重载仓库）。
- 外部包损坏时自动回滚：`MenuPackRepository.loadActiveRepository` 回落内置包，`HowToCookApplication` 清 `active_pack_id` 并删损坏目录。
- 保留内置包永远可用：内置包在 APK assets 里，任何切换/清理都不触碰。
- 收藏 / 最近观看 / 做饭进度按 `uid`（`sourceId:id`）存储，回滚不删除；外部包里的独有菜谱在回滚后不可见（数据仍在本地状态里，不丢）。

### 6. 已知限制 / 未做

1. **未上机验证**：按约定本轮不操作盒子，联网检查 / 下载 / 切换只做了离线单测与构建核对；真机复验见上面第 5 节清单。
2. **仓库尚未创建**：默认检查地址 `https://github.com/yexingyu0319/howtocook-tv/releases/latest/download/pack-manifest.json` 只是常量（未联网验证）；正式发布前可用 `-Phowtocook.packManifestUrl=` 或改常量。
3. **cleartext HTTP**：targetSdk 35 默认禁止明文 HTTP，检查地址与 `packUrl` 需为 `https://`（`PackManifestRules.validate` 也允许 `http://` 写法，但系统网络策略会拦明文；本地测试请用 HTTPS 隧道或临时网络配置）。
4. **下载无断点续传 / 无进度百分比**：横幅只显示「正在下载并校验…」；zip 校验仅在内存流式读取（sha256 分块读），大包耗时取决于网络。
5. **校验范围**：安装校验 `menu-pack.json` + `recipes.json` / `search-index.json` / `placeholder.json` 可解析 + `recipeCount` 一致；**不逐张校验封面文件存在性**（外部包缺封面时由 `cover.file` 路径解析失败 → 走占位/空图，与内置包同一套渲染逻辑）。
6. **只保留一个外部包**：切换成功后清理其它外部包目录（含上一版外部包），回滚目标只有内置包（按任务要求）；如需「回滚到上一版外部包」可再扩展（草案 `rollback.keepPrevious` 未启用）。
7. **后台检查与手动检查共享 `pendingUpdate`**：进程被杀后 `pendingUpdate` 丢失，下次启动仍需重新检查（24h 节流后）；安装包文件保留在 `filesDir/packs/`，`active_pack_id` 持久化，重启后直接生效。
8. **`dismissed` 只记单个包版本**：用户推迟 v3 后服务器发 v4，会再次提示（符合预期）；`rollback` 会清掉该记录。
9. **依赖未变**：仍是 leanback / recyclerview / core-ktx / activity-ktx / lifecycle / coroutines / serialization / glide；网络只用 JDK `HttpURLConnection`，未引入 okhttp 等。

---

## 0.2.6 小修复包（更新链路体验 + 0.2.4 复验 3 个非阻塞项）

> 依据：`verify/2b-025/result.md`（0.2.5 主盒验证：明文 HTTP 被系统策略拦截、内层 `packVersion` 字符串素材装不上、
> 设置页弹层无「取消」建议）与 `verify/2b-024/result.md` §6（备料清单 markdown 链接原文、首页「换一道」没滚回 Hero、
> 首页底部 ↓ 落左栏「设置」）。**不改 374 菜单与封面数据**、未 git commit、未操作盒子、未联网验证 GitHub 地址。
> 版本 **`versionCode=8` / `versionName="0.2.6"`**。

### 1. 逐项对照

| # | 要求 | 交付 |
|---|---|---|
| 1a | 明文 HTTP 被系统拦截 → 正式只走 HTTPS，加 debug-only cleartext 便于本机/内网测试 | 新增 `app/src/debug/AndroidManifest.xml`：`<application android:usesCleartextTraffic="true" />`（只作用于 debug 变体）。核对合并后 manifest：`merged_manifest/debug/.../AndroidManifest.xml` 含 `usesCleartextTraffic="true"`；`merged_manifest/release/.../AndroidManifest.xml` **不含**（release 仍只允许 HTTPS）。`PackNetwork` 的 `USER_AGENT` 升 `HowToCookTV/0.2.6`。用法：`:app:assembleDebug -Phowtocook.packManifestUrl=http://<内网IP>:<端口>/pack-manifest.json`（`PackManifestRules.validate` 本就允许 `http://` / `https://` 写法） |
| 1b | 网络失败原因写日志（Log.w）+ 提示文案更具体 | `data/PackNetwork.kt`：新增 `PackNetworkErrorKind`（`CLEARTEXT_BLOCKED` / `TIMEOUT` / `HTTP_STATUS` / `DNS` / `CONNECT` / `TLS` / `IO` / `OTHER`）、`PackNetworkException(kind, httpCode, shortReason)`、`PackNetworkErrors`（`shortReason` / `isCleartextBlocked` / `chain` / `wrap`：识别 `java.net.UnknownServiceException` 及消息里的 `CLEARTEXT`、`SocketTimeoutException`、`HTTP 非 2xx`、`UnknownHostException`、`ConnectException`、`SSLException`）；`fetchText` / `download` 失败统一抛 `PackNetworkException`。`PackUpdateCoordinator` 新增 `log: (String) -> Unit` 回调（Application 接 `Log.w("HowToCookPack", …)`），失败写入完整异常链（如 `UnknownServiceException: CLEARTEXT communication to 10.192.30.117 not permitted …`）、清单解析失败写内容前 160 字、安装失败写 reason、切换成功写一行；提示文案变具体：`检查失败：网络请求失败（明文 HTTP 被拦截）` / `网络请求失败（请求超时）` / `网络请求失败（HTTP 404）` / `网络请求失败（域名解析失败）` / `下载失败（明文 HTTP 被拦截）` 等 |
| 1c | `packVersion` 字符串数字也能接受为 Int；不合法仍拒绝 | 新增 `data/FlexibleIntSerializer.kt`（`JsonTransformingSerializer<Int>`）：`"3"` / `" 12 "` → `3` / `12`；`"3.5"` / `"0.0.0-test+1"` / `"abc"` / `""` / `true` / `3.5` / 数组一律 `SerializationException`（外层 →「清单解析失败」；内层 →「menu-pack.json 解析失败」）。加在 `RemotePackManifest`（`schemaVersion` / `packVersion` / `minAppVersionCode` / `recipeCount`）、`RemotePackSource.recipeCount`、`MenuPackManifest`（`schemaVersion` / `packVersion` / `version` / `minAppVersion` / `recipeCount`）、`MenuPackSource.recipeCount`。`"null"` 因 `coerceInputValues` 落回默认 0 时由 `PackManifestRules.validate`（`packVersion <= 0`）拒绝为 `INVALID` |
| 1d | 更新提示里的「稍后」可关；设置页弹层已有稍后/BACK 可不改 | 首页提示条 `[稍后]` 已实现「关掉提示 + 记 `menu_pack.dismissed_pack_version`（同版本不再提示、重启仍生效）+ 焦点回 Hero 主按钮」，本轮核对代码路径并保留（设置页弹层 `稍后` / BACK 未改，按任务要求） |
| 2a | 备料清单 / 详情 / 步骤里的 markdown 链接原文清洗（不改原始数据） | `logic/StepHighlighter.kt`：新增 `cleanLinks(text)` + `LINK_OR_IMAGE_REGEX`（支持文字内一层嵌套 `[...]`，如 `[菜 [作者]](url)`）；`[文字](链接)` → `文字`（`[温泉蛋](../../breakfast/温泉蛋/温泉蛋.md)` → `温泉蛋`）；`![说明](路径)` → 说明已在前文（`泡发好的海参![海参](./海参.jpeg)`、`鲜面条（扯面尤佳）![扯面](./chemian.png)`）或为空时去掉，否则用说明（`![虎皮青椒](./虎皮青椒.jpg)` → `虎皮青椒`、`![上汤娃娃菜](./上汤娃娃菜.png)` → `上汤娃娃菜`）。`spans()` 先 `cleanLinks` 再做强调 / 关键词切段（`StepSpans` 路径生效）；`stripMarkdown()` = `cleanLinks` + 去强调星号（`CookActivity.collectPrepItems`、`DetailActivity` 原料 / 工具 / 计算 / 附加内容全部走它）。原始 `recipes.json` 未改。全量核对：374 道里 140 段含 `](` 的文本清洗后 0 残留（单测固化） |
| 2b | 首页「换一道」后未滚回 Hero 顶部 | `MainActivity`：新增 `homeScroll` 字段 + `scrollHeroToTop()`（`post { scrollTo(0, 0) }`）；`bindHero` 的「换一道」点击后、以及 `onNewIntent(EXTRA_SHUFFLE)`（完成页「再做一个」）后调用，Hero 菜名 / 封面完整可见，焦点仍在「换一道」 |
| 2c | 首页内容滚到底再按 ↓ 落左栏「设置」 | `MainActivity`：新增 `consumeBottomEdgeDown(card)`（卡片 `setOnKeyListener` 消费 `KEYCODE_DPAD_DOWN` 的 DOWN / UP 事件）；最后一行「省时菜」的 `rowCard` 与 `guideCard` 挂上，到底后焦点原地停住，不再落到左栏底部「设置」（与 0.2.4 分类 / 收藏 / 最近网格的边界 ↓ 处理一致）；其它方向键与 OK / 长按 OK 不受影响 |
| 3 | 回归 / 构建 / 版本 / 归档 / 文档 | 单测 **116 条**（107 + 9）全绿；离线 `assembleDebug` 通过；`versionCode=8` / `versionName="0.2.6"`；APK 归档见 §4；`PROGRESS.md` / `README.md` 同步 |

### 2. 新增 / 修改文件

新增（main）：`app/src/debug/AndroidManifest.xml`（debug-only `usesCleartextTraffic=true`）、`data/FlexibleIntSerializer.kt`、`data/PackNetwork.kt`（重写：错误分类 + 包装异常）。

修改（main）：

- `data/PackUpdateCoordinator.kt`：构造参数新增 `log: (String) -> Unit = {}`；检查失败 → `网络请求失败（短原因）` + 日志（URL + 异常链）；清单解析失败日志（含前 160 字）；下载失败 → `下载失败（短原因）` + 日志；安装失败 / 切换成功日志
- `data/PackUpdate.kt`、`data/MenuPack.kt`：整数字段加 `@Serializable(with = FlexibleIntSerializer::class)`
- `HowToCookApplication.kt`：`updateCoordinator` 传 `log = { Log.w(TAG, it) }`
- `logic/StepHighlighter.kt`：`cleanLinks` + `spans` / `stripMarkdown` 先清洗链接与图片（KDoc 同步）
- `MainActivity.kt`：`homeScroll` + `scrollHeroToTop()`（换一道 / 再做一个后滚回顶部）；`consumeBottomEdgeDown` 挂到最后一行卡片（底部 ↓ 不跳左栏）
- `app/build.gradle.kts`：`versionCode 8` / `versionName "0.2.6"`

新增（test）：`data/PackNetworkTest.kt`（3 条）。修改（test）：`PackUpdateRulesTest`（9 → 11：字符串数字 packVersion 外层 + 内层）、`PackInstallerTest`（9 → 10：zip 内层 `"3"` 可装 / `"0.0.0-test+1"` 拒绝）、`PackUpdateFlowTest`（11 → 12：网络失败具体原因 + 日志）、`StepHighlighterTest`（5 → 7：链接 / 图片清洗 + 全量 140 段 0 残留 / 温泉蛋 / 葱烧海参）。

### 3. 构建与单测关键日志

`testDebugUnitTest.log`：

```
> Task :app:compileDebugUnitTestKotlin
> Task :app:testDebugUnitTest

BUILD SUCCESSFUL in 1m 6s
28 actionable tasks: 5 executed, 23 up-to-date
```

`assembleDebug.log`：

```
> Task :app:packageDebug
> Task :app:assembleDebug

BUILD SUCCESSFUL in 20s
39 actionable tasks: 4 executed, 35 up-to-date
```

单测结果（`app/build/test-results/testDebugUnitTest/*.xml`，**116 条，0 failures / 0 errors / 0 skipped**）：

```
data.MenuPackRepositoryTest   tests=4   failures=0
data.PackInstallerTest        tests=10  failures=0   ← +1（字符串数字 packVersion）
data.PackNetworkTest          tests=3   failures=0   ← 新增（失败归类 / 日志摘要 / 超时常量）
data.PackUpdateFlowTest       tests=12  failures=0   ← +1（网络失败具体原因 + log 回调）
data.PackUpdateRulesTest      tests=11  failures=0   ← +2（外层 / 内层字符串数字 packVersion）
data.PackZipTest              tests=4   failures=0
data.PlaceholderPaletteTest   tests=3   failures=0
data.RecipeRepositoryTest     tests=20  failures=0
data.UserStoreTest            tests=10  failures=0
logic.BatchWindowTest         tests=4   failures=0
logic.CookingStepsTest        tests=7   failures=0
logic.GridNavigationTest      tests=4   failures=0
logic.RecipeFiltersTest       tests=3   failures=0
logic.RecipeMetaTest          tests=4   failures=0
logic.SearchLogicTest         tests=6   failures=0
logic.StepHighlighterTest     tests=7   failures=0   ← +2（markdown 链接 / 图片清洗）
logic.TonightPickerTest       tests=4   failures=0
```

编译警告：主代码既有 4 条不变（CookActivity 1 / DetailActivity 2 / RecipeCoverView 1），本轮新增 0；单测 0。

### 4. APK 事实核对（0.2.6 / versionCode 8）

- 归档：`02-apks/HowToCookTV_v0.2.6-debug.apk`
- 字节：**35,569,303 B**；SHA-256：`0c9e91fe25fc4b9848890b7821bad3d2aaf31a9d75cd7eb2a10558d9f51fecab`
- `aapt2 dump badging`：`package: name='com.yexingyu.howtocook.tv' versionCode='8' versionName='0.2.6'`，`application-label:'HowToCook TV'`
- `aapt2 dump xmltree AndroidManifest.xml`：`android:usesCleartextTraffic=true`（debug 变体）；release 合并 manifest（`processReleaseManifest`，versionCode 8）**无** `usesCleartextTraffic`
- 权限：`INTERNET`、`ACCESS_NETWORK_STATE`（+ androidx 的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）
- 签名：V3 证书 SHA-256 `07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7`（同团队 key）
- 包内资产：753 个 assets（`covers/` 374 + `covers/full/` 374 + `data/` 5）；`recipes.json` 374 条、`menu-pack.json` `builtin-v1` / v2 / 374；无测试夹具 / 测试菜 / `pack-manifest` 泄漏（与 0.2.5 一致，数据未改）

### 5. 主盒复验要点（0.2.6）

1. 安装 `02-apks\HowToCookTV_v0.2.6-debug.apk`（`versionCode=8 / 0.2.6`，覆盖安装保留收藏 / 最近）；设置页版本同步，数据包仍 `builtin-v1 · v2 · 374 道`。
2. **内网 HTTP 联调（debug 已放开明文）**：用 `-Phowtocook.packManifestUrl=http://<内网IP>:<端口>/pack-manifest.json` 构建（或直接用本包 + 对应 URL 的测试构建），`http://` 清单现在应能取到并出首页提示条 / 设置页检查结果；不再出现「网络请求失败（明文 HTTP 被拦截）」。
3. **失败原因可诊断**：无网/服务关闭/404/明文（用 release 或改 https 到错端口）→ 设置页「检查菜单更新」提示应为 `检查失败：网络请求失败（请求超时 / HTTP 404 / 无法连接服务器 / 明文 HTTP 被拦截）` 之一；`adb logcat -s HowToCookPack` 有对应 `W/HowToCookPack: 检查菜单数据包失败（<url>）：…` 行（含异常类名与 `CLEARTEXT` 等原文）。
4. **字符串数字 packVersion**：把内层 `menu-pack.json` 写成 `"packVersion": "3"`（外层 `packVersion` 仍整数 3）重新打包 → 更新应安装成功（此前会「menu-pack.json 解析失败」/版本不符）；写 `"0.0.0-test+1"` 仍失败并提示解析失败 / 清单解析失败。
5. **「稍后」可关**：首页提示条按 `[稍后]` → 提示条消失、焦点回「▶ 开始做饭」；冷启动后同版本不再提示；设置页手动检查仍能发现新版。
6. **备料清单清理**：日式肥牛丼饭 备料页原 `[温泉蛋](../../breakfast/温泉蛋/温泉蛋.md)` 显示为 `温泉蛋`；葱烧海参 `泡发好的海参![海参](./海参.jpeg)` → `泡发好的海参`；虎皮青椒等附加内容 `![虎皮青椒](./虎皮青椒.jpg)` → `虎皮青椒`；南派红烧肉 / 上汤娃娃菜 / 蒜蓉空心菜 / 虎皮肘子等步骤不再出现 `](` 或 `![`（详情 + 做饭模式两侧都看）。
7. **首页换一道滚回顶部**：先把首页滚到底部（焦点在「省时菜」行），按 ↑ 回到 Hero 的「换一道」并 OK → 首页滚回顶部，Hero 新菜名 / 封面 / 按钮全部可见（此前菜名在视口外）。
8. **首页底部 ↓ 不跳左栏**：焦点在「省时菜」最后一行卡片，连续按 ↓（含到底后继续按 5 次）→ 焦点停在原卡不动，不再落到左栏「设置」；← 仍可回左栏（原行为）；↑ 正常返回上一行。
9. **回归**：0.2.5 更新链路（提示条 / 更新 / 回滚 / 损坏回落 / 设置页）+ 0.2.4 修复项（分类连续 ↓ / chip 可达 / 顶栏固定 / 工具去重 / 到底提示）+ 374 道菜单 / 封面 / 搜索 / 收藏 / 做饭 / 计时 / 退出确认；logcat 无 FATAL / ANR。

### 6. 已知限制 / 未做

1. **未上机验证**：按约定本轮不操作盒子；明文 / 网络失败日志 / 换一道滚动 / 底部 ↓ / markdown 清洗均只做了离线单测 + 构建与清单核对。
2. **明文仅 debug**：release 构建不含 `usesCleartextTraffic`，正式清单与 `packUrl` 必须 `https://`；`http://` 地址在 release 下会提示「网络请求失败（明文 HTTP 被拦截）」并写日志。
3. **设置页更新弹层未加「取消」**：按任务要求保持 `稍后` / BACK（两者都记 dismissed）；首页提示条 `[稍后]` 同样记 dismissed。
4. **图片 markdown 不做图片渲染**：`![说明](路径)` 只降级成文字（或在前文已有该说明时去掉），不加载本地图片（上游图片也没随包）。
5. **依赖未变**：无新依赖；网络仍只用 JDK `HttpURLConnection`。

---

## 0.2.7 搜索页改版（26 键 QWERTY 键盘 + 首字母 / 全拼 / 精确搜索，去常用食材）

> 依据：操作者反馈「搜索太难用，改成 26 键键盘；常用食材去掉；支持首字母搜索，也支持精确搜索」
> + 协调者补充的搜索页布局（键盘放下半屏横向铺宽、上半屏结果 / 热门、空位放热门词 chips、不遮挡、
> 焦点在键盘 ↔ 结果之间顺畅移动、BACK 在结果区回键盘 / 键盘上退出搜索页）。
> **不改 374 菜单与封面数据**（0.2.7 APK 与 0.2.6 APK 的 753 个 assets 逐字节相同，`recipes.json` /
> `search-index.json` / `menu-pack.json` sha256 全等）、未 git commit、未操作盒子、未联网验证 GitHub 地址。
> 版本 **`versionCode=9` / `versionName="0.2.7"`**。

### 1. 逐项对照

| # | 要求 | 交付 |
|---|---|---|
| 1 | SearchActivity 改 26 键 QWERTY 字母键盘（A–Z 标准布局 + 功能行 `[空格][删除][清空]`，D-pad 全可操作、位置记忆合理）；删除所有旧数字键盘输入相关逻辑与文案 | 新增 `logic/QwertyKeyboard.kt`（`QWERTYUIOP` 10 键 / `ASDFGHJKL` 9 键 / `ZXCVBNM` 7 键 / 功能行 `空格`·`删除`·`清空` 3 键 = 29 键，初始焦点 Q；纯函数 `positionOf` / `upTarget` / `downTarget` / `leftTarget` / `rightTarget` / `functionForColumn`）；新增 `logic/SearchInput.kt`（字母大写追加、热门词含中文时按字母先清空、空格不产生开头 / 连续、删除、清空、set）；删除 `logic/T9.kt`；`SearchActivity` 全部改用 `QwertyKeyboard` + `SearchInput`。焦点位置记忆：键盘 View 不重建 → 输入后焦点留在当前键；离开键盘时记 `lastKeyView`（BACK / 结果区 ↓ / 输入显示 OK 回键盘都回到它）；离开结果区时记 `lastResultView`（键盘最上行 ↑ 回到上次那条结果）。grep 复检见 §2 |
| 2 | 去掉「常用食材」区块及相关文案；保留热门搜索；入口文案不再提「食材」 | `SearchActivity` 删除常用食材标题 / chip 流 / 文案；无输入时上半屏只有「热门搜索」chips + 用法提示；`MainActivity` 顶部入口与 `CatalogActivity` 右上 chip 文案 `搜索 菜名 / 食材` → **`搜索菜名 / 首字母`**；提示条 `搜索 · 26 键键盘 · 1920×1080`；数据层 `recipesByIngredient` / 食材匹配字段保留（结果小标可写「食材」，但 UI 不再有入口） |
| 3 | 搜索逻辑自动识别：首字母（`hsr` → 红烧肉）、精确（完整拼音 `hongshaorou` / 完整菜名 `红烧肉` 排最前）、全拼前缀（`hongshao`）；结果标注命中方式「首字母 / 全拼 / 精确」（食材可写「食材」） | `RecipeRepository.search` 重写打分（`MatchField.T9` → `MatchField.EXACT`）：① 精确 = 完整菜名 1000 / 完整全拼 960 / 菜名整词结尾 900 / 全拼整词结尾 860（整词结尾要求查询长度 ≥ `EXACT_SUFFIX_MIN = 3`）；② 菜名 720 / 520；③ 别名 460 / 430；④ 食材 300 / 240；⑤ 厨具 180、标签 140；⑥ 首字母 全等 460 / 前缀 380 / 整词结尾 340 / 中段 260；⑦ 全拼 前缀 340 / 中段 240（已精确命中全拼不重复计分）；⑧ 正文兜底 60。`SearchQueries.matchLabel` 小标：精确 / 菜名 / 别名 / 首字母 / 全拼 / 食材 / 厨具 / 标签 / 内容；`SearchActivity` 结果行菜名右侧小胶囊显示小标（暖白字 + `#2A1F18` 深底 + 描边，非交互标签无橙色填充），副标题 = 分类 · 约 N 分钟 |
| 4 | 布局：重排容纳 26 键（键盘区 + 结果区 / 候选行 + 输入条）；焦点键盘 ↔ 结果、结果连续滚动、空格/删除/清空可用；视觉规范 | 见 §「布局与焦点」（协调者补充要求一并落实）：**垂直 LinearLayout 固定上下两区**——上半屏 `weight=1`（顶栏：返回 + 17 设计 sp 大字输入显示 + 命中数；候选行；结果 `FocusableScrollView` 连续纵向滚动 / 热门搜索），下半屏键盘面板 4 行 × 46 设计 dp（行宽 = 864 设计 dp 内容宽：字母键 66 + 间距 5，行 1 = 10×66+9×5 = 705；功能行 空格 210 + 删除 105 + 清空 105 + 间距 = 430）；每行行尾空位放热门词 chips（4 行分别 2 / 3 / 4 / 3 = 12 个热门词全部铺上）；1920×1080 下键盘约从 y≈626px 起到 y≈1024px（提示条上方），不遮挡上方结果；键 / chip / 输入显示 / 结果行焦点态 = 唯一 ring 外环 + 放大（键 1.05、chip 1.05、输入显示 1.01、结果行 1.01），暖白字，无橙底 |
| 5 | 焦点路径与 BACK 语义（协调者补充） | 键盘内：`↑↓` 由 `QwertyKeyboard.upTarget/downTarget` 纯函数决定（↑↓ 同列对齐；功能行 ↑ 回第三行同列；第三行 ↓ 按列落到 空格 / 删除 / 清空；功能行 ↓ 原地停住）；`←→` 行内移动，行首 ← 原地停住，行尾 → 进该行行尾热门词 chip（无 chip 则原地停住）；**键盘最上行 ↑ → 上方结果 / 热门词**（记 `lastResultView`，否则第一条；都没有则聚焦输入显示）；**结果最上行 ↑ → 输入区**（`OK` 回键盘，`↓` / `→` 回第一条结果，`↑` / `←` 到返回按钮）；**结果最后一行 ↓ → 回键盘**（回到 `lastKeyView`，默认 Q）；结果行 ←→ 原地停住（不跨区）；上半屏热门词 chip：第一行 ↑ → 输入区、最后一行 ↓ → 回键盘、行首 ← / 行尾 → 原地停住；行尾热门词 chip：← 回该行末键、→ 下一个 chip 或原地、↑↓ 相邻行 chip（第一行 ↑ → 上方结果）；**BACK**（`OnBackPressedCallback` + 纯函数 `SearchBackPolicy.onBack(zoneOf(currentFocus))`）：焦点在结果 / 热门区（`resultsScroll` 子树）→ `FOCUS_KEYBOARD`（回键盘聚焦）；焦点在键盘区 / 其它 → `EXIT_SEARCH`（`finish()` 返回上一级） |
| 6 | 单测（SearchLogicTest 等）；保持原 116 条全绿（旧断言同步更新） | `SearchLogicTest` 6 → **10 条**（重写）：`qwertyKeyboardHasAllLettersAndFunctionKeys`（4 行 10/9/7/3、A–Z 26 字母各一次、空格/删除/清空、共 29 键、初始 Q、无数字键）、`qwertyKeyboardDirectionTargetsCoverAllEdges`（位置 / ↑ / ↓ / 左 / 右 / 功能行列映射全部边界）、`searchInputBufferEditsLikeKeyboard`、`searchBackPolicyFocusZones`、`initialsSearchHitsHongShaoRouSeries`（`hsr` 4 道 / `bstd` / `yxrs` / `scjd` / 大小写）、`exactFullPinyinAndFullNameRankFirst`（`hongshaorou` / `红烧肉` / `拔丝土豆` / `basitudou` / `xihongshichaojidan` / `红烧鱼` > `红烧鱼头`）、`fullPinyinPrefixAndEnglishQueries`（`hongshao` 11 道 / `mala` / `mapo` / `Mojito` / `mojito` / `Mojito莫吉托`）、`searchCoversNameAndIngredientWithoutDigitsShortcut`（`红烧` 11 nameHits、`鸡蛋` 食材、纯数字只走正文兜底）、`searchQueriesHandlesMultiTokenCaseAndEmpty`（`hong shao rou` → 4 道、中文多词、空串）、`matchLabelReflectsMatchedField`（精确 / 首字母 / 全拼 / 菜名 / 食材 + 全部结果小标都在约定集合）。`RecipeRepositoryTest`：`searchMatchesInitialsPinyinT9AndAliases` → `searchMatchesInitialsPinyinExactAndAliases`（补 `hongshaorou` / `红烧肉` / `basitudou` 精确断言，数字查询只走正文兜底），`searchIndexCovers...` 的旧数字映射断言改为「全拼字段齐全」；`PackUpdateRulesTest` 注释去「数字串」字样；`PackNetworkTest` UA 升 `HowToCookTV/0.2.7`。**总计 120 条全绿**（116 + SearchLogicTest +4） |
| 7 | 版本与交付 | `versionCode=9` / `versionName="0.2.7"`；离线 `testDebugUnitTest`（120 条全绿）+ `assembleDebug` 通过；APK 归档 `HowToCookTV_v0.2.7-debug.apk`（见 §4）；`PROGRESS.md` / `README.md` 已更新 |

### 2. grep 复检（应用代码 / 资源 / 单测）

```
作用域：app/src/main/java + app/src/main/res + app/src/debug + app/src/test/java（*.kt / *.xml）
Pattern（大小写敏感）：T9|九宫格|数字串|常用食材|0 空格|1 无字母|2=ABC|3=DEF|4=GHI|5=JKL|6=MNO|7=PQRS|8=TUV|9=WXYZ|ABC)|搜索 菜名|菜名 / 食材|食材命中
→ 0 命中
```

- 数据文件 `app/src/main/assets/data/search-index.json` 保持原样（仍含 `t9` / `initialsT9` / `t9Map` 等旧键，374 条；
  `HowToCookModels.kt` 已移除 `SearchFields.t9/initialsT9`、`SearchIndexFile.t9Map`、`SearchEntry.t9/initialsT9`，
  `HowToCookJson` 忽略未知字段，数据字节与 0.2.6 完全一致）。
- 应用内搜索入口文案：`MainActivity.kt` / `CatalogActivity.kt` 均为 `搜索菜名 / 首字母`；搜索页提示条 `搜索 · 26 键键盘 · 1920×1080`。
- `PROGRESS.md` 的 0.2.0–0.2.6 历史小节里仍有旧键盘 / 旧搜索的描述，属变更历史；0.2.7 起应用内、提示条、
  单测与 README 当前说明均已改为 26 键键盘 / 首字母·全拼·精确。

### 3. 新增 / 修改文件

新增（main）：`logic/QwertyKeyboard.kt`、`logic/SearchInput.kt`。

删除（main）：`logic/T9.kt`。

修改（main）：

- `SearchActivity.kt`（重写）：下半屏 26 键键盘 + 行尾热门词 chips、上半屏输入显示 / 候选 / 结果 / 热门搜索、
  焦点链与 BACK 语义、结果行命中方式小标；删除常用食材与全部旧数字键盘逻辑
- `logic/SearchQueries.kt`（重写）：多词按空白 AND（`Regex("\\s+")` 拆词）、小标 `matchLabel`（精确 / 菜名 / 别名 /
  首字母 / 全拼 / 食材 / 厨具 / 标签 / 内容）、`SearchFocusZone` / `SearchBackAction` / `SearchBackPolicy`
- `data/RecipeRepository.kt`：`MatchField` `T9` → `EXACT`；`search` 重写打分（精确 / 菜名 / 别名 / 食材 / 厨具 / 标签 /
  首字母 / 全拼 / 正文兜底）；新增 `EXACT_SUFFIX_MIN = 3`；KDoc 更新
- `data/HowToCookModels.kt`：移除旧数字键盘字段（`SearchFields.t9/initialsT9`、`SearchIndexFile.t9Map`、
  `SearchEntry.t9/initialsT9`），补 `pinyin` / `initials` KDoc
- `MainActivity.kt` / `CatalogActivity.kt`：搜索入口文案 → `搜索菜名 / 首字母`
- `data/PackNetwork.kt`：`USER_AGENT` → `HowToCookTV/0.2.7`
- `app/build.gradle.kts`：`versionCode 9` / `versionName "0.2.7"`

新增 / 修改（test）：`logic/SearchLogicTest.kt`（重写，6 → 10 条）、`data/RecipeRepositoryTest.kt`
（搜索断言更新 + `pinyin` 完整性断言）、`data/PackUpdateRulesTest.kt`（注释去「数字串」）、`data/PackNetworkTest.kt`（UA 0.2.7）。

辅助脚本（只读原型，不进 APK）：`verify/r-search/proto.py`、`verify/r-search/proto_check.py`（在数据上预演新打分，
确认 `hsr` / `hongshaorou` / `hongshao` / `红烧肉` / `mala` / `Mojito` / `鸡蛋` / `红烧` 的排序与命中数）。

### 4. 构建与单测 / APK

`testDebugUnitTest.log`：

```
> Task :app:compileDebugUnitTestKotlin
> Task :app:testDebugUnitTest

BUILD SUCCESSFUL in 1m 32s
28 actionable tasks: 12 executed, 16 up-to-date
```

`assembleDebug.log`：

```
> Task :app:packageDebug
> Task :app:assembleDebug

BUILD SUCCESSFUL in 20s
39 actionable tasks: 4 executed, 35 up-to-date
```

单测结果（`app/build/test-results/testDebugUnitTest/*.xml`，**120 条，0 failures / 0 errors / 0 skipped**）：

```
data.MenuPackRepositoryTest   tests=4   failures=0
data.PackInstallerTest        tests=10  failures=0
data.PackNetworkTest          tests=3   failures=0
data.PackUpdateFlowTest       tests=12  failures=0
data.PackUpdateRulesTest      tests=11  failures=0
data.PackZipTest              tests=4   failures=0
data.PlaceholderPaletteTest   tests=3   failures=0
data.RecipeRepositoryTest     tests=20  failures=0
data.UserStoreTest            tests=10  failures=0
logic.BatchWindowTest         tests=4   failures=0
logic.CookingStepsTest        tests=7   failures=0
logic.GridNavigationTest      tests=4   failures=0
logic.RecipeFiltersTest       tests=3   failures=0
logic.RecipeMetaTest          tests=4   failures=0
logic.SearchLogicTest         tests=10  failures=0   ← 重写 6 → 10（键盘布局 / 导航 / 输入 / BACK / 首字母·全拼·精确）
logic.StepHighlighterTest     tests=7   failures=0
logic.TonightPickerTest       tests=4   failures=0
```

编译警告：主代码既有 4 条不变（CookActivity 1 / DetailActivity 2 / RecipeCoverView 1），本轮新增 0；单测 0。

APK 事实核对：

- 归档：`02-apks/HowToCookTV_v0.2.7-debug.apk`
- 字节：**35,575,597 B**；SHA-256：`c040de48d6ca704b8c0a17bff54785f35869e7c5e9dd814eae2048f7eb0ad223`
  （注：0.2.7 随后并入「检查更新 404/超时修复 + 固定 tag + 镜像兜底」，同名重打包覆盖为 **35,579,189 B** /
  SHA-256 `eec944925b47e6d66b3b65d7fd953318634ba9294b5a17cbbba9f291c6353da4`，见下一节）
- `aapt2 dump badging`：`package: name='com.yexingyu.howtocook.tv' versionCode='9' versionName='0.2.7'`，`application-label:'HowToCook TV'`
- 权限：`INTERNET`、`ACCESS_NETWORK_STATE`（+ androidx 的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）
- 签名：V3 证书 SHA-256 `07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7`（同团队 key）
- 数据未动：与 `HowToCookTV_v0.2.6-debug.apk` 对比，**753 个 assets 逐字节相同**（`covers/` 374 + `covers/full/` 374 +
  `data/` 5；`recipes.json` 374 条 / `menu-pack.json` `builtin-v1`·v2·374 / `search-index.json` 374 条原样）；
  无测试夹具 / 测试菜 / `pack-manifest` 泄漏

### 5. 主盒复验要点（0.2.7）

1. 安装 `02-apks\HowToCookTV_v0.2.7-debug.apk`（`versionCode=9 / 0.2.7`，覆盖安装保留收藏 / 最近）；其余页面回归正常；设置页版本同步。
2. **入口文案**：首页顶部搜索 chip、分类页右上搜索 chip 均为「搜索菜名 / 首字母」（不再出现「食材」字样）。
3. **搜索页布局（1920×1080）**：下半屏为 4 行键盘（QWERTYUIOP / ASDFGHJKL / ZXCVBNM / 空格·删除·清空），从 y≈626px 起、
   横向铺满内容宽；每行行尾有热门词 chips（2/3/4/3 个，共 12 个：西红柿炒鸡蛋、可乐鸡翅、宫保鸡丁、麻婆豆腐、蛋炒饭、
   清蒸鲈鱼、酸辣土豆丝、扬州炒饭、糖拌西红柿、红烧肉、西红柿鸡蛋汤、可乐桶）——重点看 chips 是否完整不截断、不重叠；
   上半屏 = 返回 + 输入显示（空时灰字提示，输入后大字 + `▏`）+ 命中数 + 候选行 + 结果列表 / 热门搜索；键盘不盖住上方结果。
4. **空态**：进入搜索页初始焦点在 `Q` 键；未输入时上半屏显示「热门搜索」12 个 chips + 用法提示（无「常用食材」）。
5. **输入**：`Q W E ...` 正常输入大写；`空格` 分隔多词（开头 / 连续不产生多余空格）；`删除` 逐字删；`清空` 清空并回到热门搜索；
   点输入显示条 OK 回键盘；热门词 chip 点 OK 直接搜索（中文词）。
6. **搜索验证**：
   - `hsr` → 命中 4 道（简易 / 南派 / 徽派 / 湖南家常红烧肉），小标「首字母」；`bstd` → 拔丝土豆；
   - `hongshaorou` → 这 4 道排最前，小标「精确」；`红烧肉`（用热门词 chip「红烧肉」）→ 同样 4 道小标「精确」；
   - `hongshao` → 11 道红烧 *，小标「全拼」（红烧鱼等前缀在前，简易红烧肉等中段在后）；
   - `mala` → 麻辣香锅 / 麻辣减脂荞麦面；`Mojito`（大写 M + 小写键都输入大写，大小写不敏感）→ Mojito莫吉托，小标「菜名」；
   - `拔丝土豆` 需用全拼 / 首字母（键盘不能输中文），`basitudou` → 拔丝土豆 小标「精确」；
   - `hong shao rou`（空格分隔）→ 4 道红烧肉。
7. **结果列表**：行内菜名 + 命中方式小胶囊（精确 / 首字母 / 全拼 / 菜名 / 别名 / 食材 / 厨具 / 标签）+ 分类 · 约 N 分钟；
   连续 ↓ 滚动到末尾；`OK` 进详情、`长按 OK` 收藏；从详情返回仍在原处。
8. **焦点路径**：键盘最上行（如 Q/P）按 ↑ → 上方第一条结果 / 热门词；结果最上行 ↑ → 输入显示条（焦点环）；
   输入显示条 OK → 回键盘（回到上次那个键）；结果最后一行 ↓ → 回键盘；热门词最后一行 ↓ → 回键盘；
   键盘行尾 → 进该行行尾热门词 chip；第三行 Z/X/C ↓ → 空格、V/B/N ↓ → 删除、M ↓ → 清空；功能行 ↑ 回第三行；功能行 ↓ 原地停住。
9. **BACK 语义**：焦点在结果 / 热门词区按 BACK → 焦点回到键盘（不退出）；在键盘上按 BACK → 退出搜索页回上一页；
   在顶栏返回按钮按 OK → 退出搜索页。
10. **视觉**：暖白字；同一时刻只有 1 个橙色焦点环（键 / chip / 输入显示 / 结果行）；无橙底按钮或色块；焦点放大不被裁切
    （行尾热门词 chip 放大后不切边）；键盘区与结果区不重叠；logcat 无 FATAL / ANR。
11. **回归**：首页 / 分类 / 详情 / 做饭 / 收藏 / 最近 / 设置 / 数据包更新（0.2.6 修复项）/ 374 菜单与封面不受影响。

### 6. 已知限制 / 未做

1. **未上机验证**：按约定本轮不操作盒子；26 键键盘布局、行尾热门词 chips 实际宽度 / 是否被裁、焦点手感、BACK 行为
   均只做了离线单测 + 构建核对，待主盒按 §5 复验。
2. **不能直接输入中文**：26 键只有 A–Z + 空格 / 删除 / 清空；中文菜名通过热门词 chip 或拼音首字母 / 全拼搜索
   （与操作者要求一致；如需中文输入法需另做）。
3. **精确「整词结尾」阈值**：查询长度 ≥ 3 才做结尾精确（`红烧肉` / `hongshaorou` / `炒鸡蛋` 等命中；两字查询 `yu`、`鸡蛋`
   不做结尾精确，避免过宽）；`jidan`（5 字符）作为全拼整词结尾会精确命中「炒鸡蛋」类菜名（设计如此）。
4. **数据层旧字段**：`search-index.json` 里旧的数字映射字段仍在数据文件里（不改数据），代码已不读取；
   `recipesByIngredient` 保留给数据层 / 单测，搜索页不展示食材入口。
5. **行尾热门词 chips 数量固定 2/3/4/3**：若数据包的热门词少于 12 个，行尾空位会留空（不报错）；多于 12 个只铺前 12 个
   （上半屏「热门搜索」仍展示全部热门词）。
6. **依赖未变**：无新增依赖；搜索为纯内存计算（374 条 < 1ms 级），每次按键重建结果列表（最多 60 行）。

---

## 0.2.7 补充：检查更新 404 / 超时修复（固定 tag `menu-packs` + 镜像兜底 + 友好文案 + BuildConfig 清理）

> 依据协调者消息：0.2.5/0.2.6 主盒「检查菜单更新」常报超时 / 404（原因：默认 URL 指向不存在的仓库/Release；
> 测试构建把 `BuildConfig.PACK_MANIFEST_URL` 污染成内网 HTTP；GitHub 直连在盒子超时且无兜底）；随后操作者已建仓并发布
> tag `menu-packs`（资产 `pack-manifest.json` 1,579 B / packVersion 3 / packId `menu-pack-cn` / recipeCount 374 /
> sha256 `9fbcf953…63b5`；`menu-pack.zip` 29,579,993 B），并确认数据包用**固定 tag**（不用 `releases/latest`）。
> 本补充与 0.2.7 搜索改版同包（仍 `versionCode=9` / `0.2.7`）；未 git commit、未操作盒子。

### 1. 逐项对照

| # | 要求 | 交付 |
|---|---|---|
| 1 | 官方构建 URL 干净 + 清理被污染生成物 + 测试包标注 | `app/build.gradle.kts` 缺省 `howtocook.packManifestUrl` = `https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json`（`PackUpdateConfig.DEFAULT_MANIFEST_URL` 同值，新增 `RELEASE_TAG_BASE_URL`）；`:app:clean` 后重新生成，核对 debug 与 release 的 `app/build/generated/source/buildConfig/{debug,release}/com/yexingyu/howtocook/tv/BuildConfig.java` 均 `PACK_MANIFEST_URL = "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json"`、**dex 内 `10.192.` 0 命中**；新增 `verify/2b-026/README-test-apk.md` 标注 `HttpTest.apk` 仅测试用（内置 http://10.192.30.117:8765，勿装盒 / 勿分发）；02-apks 内只有官方包 |
| 2 | 友好错误文案 | `PackUpdateConfig.NOT_PUBLISHED_MESSAGE = "尚未发布菜单数据包（HTTP 404）"`：清单 HTTP 404 → `PackCheckOutcome.Failed` 的 reason 即这句（设置页数据包更新状态行、Toast、最终日志都是它）；超时 →「网络请求失败（请求超时）」；明文 / DNS / 连接 / TLS / 其它 HTTP 码沿用 `PackNetworkErrors.shortReason`；`summaryText` 对 Failed 不再加「检查失败：」前缀（直接显示完整短句）；`Log.w(HowToCookPack)` 记录每次线路失败（URL + 异常链）与最终汇总（原因、主地址、已试线路数），不记录快照 / 用户数据 |
| 3 | 备用源 / 镜像兜底 | `PackMirrors`（`PackMirror(name, prefix)` + `mirrorUrl` / `candidates` / `isMirrorUrl`）：只对 `https://github.com/` 地址派生「镜像前缀 + 原地址」，候选 = 原地址 → `https://gh-proxy.com/<原URL>` → `https://ghproxy.net/<原URL>` → `https://ghfast.top/<原URL>`（非 GitHub 地址只试原地址）。**2026-12-18 本机 PC 实测** `menu-packs/pack-manifest.json`：github.com 直连 8s 超时；gh-proxy.com **200（≈1.2s，内容正确）**；ghproxy.net **200（≈4.3s）**；ghfast.top 域名解析失败（排末尾兜底）；`menu-pack.zip` 经 gh-proxy HEAD 200（29,579,993 B）。`PackUpdateCoordinator.checkForUpdate` 逐条尝试、任一成功即解析；`install` 下载同样按 `packUrl` → 镜像逐条尝试（先成功者胜出），全失败返回主地址原因；超时放宽为清单 6s 连接 / 12s 读取、下载 6s / 15s，**一次检查总预算 25s**（每次尝试的 connect/read 超时按剩余预算收缩，剩余 < 500ms 不再开新线路）；后台协程执行不卡 UI；手动「检查菜单更新」force 不受 24h 节流限制 |
| 4 | 单测 | `PackMirrorsTest` 4 条（`mirrorUrl` 派生与拒绝 / 候选顺序 / 非 GitHub 与空串 / `isMirrorUrl`）；`PackUpdateFlowTest` 12 → **15 条**：`manifestMirrorFallbackTriesOfficialThenMirrorsAnd404IsFriendly`（主地址 404 → gh-proxy 成功、尝试顺序、全部 404 → 「尚未发布菜单数据包（HTTP 404）」且 4 条线路都写日志）、`checkBudgetStopsAfterDeadlineAndClampsTimeouts`（25s 预算下 3 次尝试 + 超时收缩 6000/12000 → 6000/12000 → 5000/5000 → 跳过第 4 条）、`packDownloadFallsBackToMirrorsAndAllFailureIsReported`（packUrl 镜像回退 + 全失败文案与 4 条尝试）；`PackUpdateRulesTest` 固定 tag 地址 / 404 文案常量断言；`PackNetworkTest` UA 0.2.7 + 超时常量 6/12/6/15 + `isNotFound` 判定；`PackUpdateFlowTest.networkFailures…` 补 HTTP 404 → 精确文案、HTTP 500 仍「网络请求失败（HTTP 500）」。0.2.7 共 **127 条**全绿 |

### 2. 文件改动

- `data/PackUpdate.kt`：`PackUpdateConfig.DEFAULT_MANIFEST_URL` → 固定 tag `menu-packs`；新增 `RELEASE_TAG_BASE_URL`、`NOT_PUBLISHED_MESSAGE`、`PackMirror` / `PackMirrors`
- `data/PackNetwork.kt`：超时 6s/12s（下载 6s/15s）、UA `HowToCookTV/0.2.7`、新增 `PackNetworkErrors.isNotFound`
- `data/PackUpdateCoordinator.kt`：`fetchManifest` 签名改为 `(String, Int, Int) -> String`；新增 `mirrors` / `checkBudgetMs`（默认 25s）；候选地址循环 + 预算 + 日志；404 文案；下载镜像回退
- `PackUpdateClient.kt`：`summaryText` 的 Failed 直接返回 reason
- `HowToCookApplication.kt`：`fetchManifest` 透传超时参数
- `app/build.gradle.kts`：默认 `packManifestUrl` → 固定 tag `menu-packs`
- 测试：`PackMirrorsTest.kt`（新）、`PackUpdateFlowTest.kt`、`PackUpdateRulesTest.kt`、`PackNetworkTest.kt`
- `verify/2b-026/README-test-apk.md`（新：HttpTest.apk 仅测试用）

### 3. 构建 / 单测 / APK（0.2.7 重打包）

- 主代码编译 0 新增警告（既有 4 条不变）；`testDebugUnitTest` **127 条全绿**（`build-logs/testDebugUnitTest.log`）；`assembleDebug` 通过
- 同名覆盖归档：`02-apks/HowToCookTV_v0.2.7-debug.apk`
  - 字节：**35,579,189 B**；SHA-256：`eec944925b47e6d66b3b65d7fd953318634ba9294b5a17cbbba9f291c6353da4`
  - `aapt2 dump badging`：`versionCode='9' versionName='0.2.7'`；签名 `07d651df…62fc7`
  - dex 核对：`menu-packs/pack-manifest.json` 命中、`releases/latest/download/pack-manifest` 0、`gh-proxy.com` / `ghproxy.net` / `ghfast.top` 各命中、`10.192.` 0 命中
  - assets 753 个与 0.2.6 逐字节相同（374 菜单 / 封面未动）

---

## 0.2.8 GenTV GHCP 面板（media_grid 9 卡）+ `howtocooktv://` 深链

> 依据：协调者消息（任务 S：GHCP 1 content service + `howtocooktv://` 深链，v2 映射「今晚吃什么 lead」；随后口径更新：
> 快捷第 1 项由「按食材找菜」改为「全部菜谱」→ `howtocooktv://catalog`，0.3.0 不再暴露按食材入口；本包仍 0.2.8/vc10，
> 不顺手改 UI 布局以免与 W4 冲突）。参考：`panel-spec.md`、IA §1.3、GenTV `home-content-development.zh-CN.md`、
> KuaishouTV `KuaishouHomeContentService` / `HomeCoverProvider`（只参考结构）。
> **不改 374 菜单与封面数据**（0.2.8 APK 与 0.2.7 APK 的 753 个 assets 逐字节相同）、未 git commit、未操作盒子。
> 版本 **`versionCode=10` / `versionName="0.2.8"`**。

### 1. 逐项对照

| # | 要求 | 交付 |
|---|---|---|
| 1 | GHCP content service（Manifest 声明；REQUEST → 协议校验 → SNAPSHOT；**不做 UID 校验**） | `HowToCookHomeContentService`（`HandlerThread` 后台线程 + `Messenger`）：Manifest 在 `MainActivity` 上加 `com.gentv.tv.home.PROTOCOL_MAJOR=1`、`com.gentv.tv.home.CONTENT_SERVICE=com.yexingyu.howtocook.tv.HowToCookHomeContentService`；同包 exported `<service>` 带 `com.gentv.tv.home.BIND_CONTENT`。`what != 1` / `protocolMajor != 1` / `component != com.yexingyu.howtocook.tv/.MainActivity` / 无 `replyTo` → 拒绝并记 `Log.i("HowToCookPanel", "rejected …")`（只记协议字段）；通过 → 构建快照 → `Message.obtain(null, 2)`（`arg1` 原样回传 token，`Bundle.snapshot` = JSON）→ `Log.i("HowToCookPanel", "snapshot sent template=… bytes=…")`。`PanelProtocol`（`logic/PanelProtocol.kt`）只做 `what / protocolMajor / componentMatches / hasReplyTo` 校验；**全量 grep 断言**：`app/src/main/java` 下 `sendingUid` / `getPackagesForUid` / 裸 `"com.gentv.tv"` = 0 命中（单测 `sourceAndManifestDoNotCheckCallerUidOrHostPackage` 固化）；快照构建异常 → 静态兜底快照（仍合法） |
| 2 | media_grid 9 卡（v2 映射 1/2/3/3；两组 group 不同；9 项永远齐全；≤65,536 B；ttl 60；图片 content:// ≤2 MiB） | `logic/PanelSnapshot.kt`（`PanelSnapshot` / `PanelItem` / `PanelInputs` + `PanelSnapshotBuilder`）+ `HomePanelSnapshotBuilder`（实时读 `app.repository` + `app.userStore`）：① 主卡 **今晚吃什么**（当天种子菜，排除今日推荐，`howtocooktv://tonight`；副标题 `今晚吃什么 · ★★★ · 960 大卡`）；② 叠卡 **今日推荐**（`TonightPicker.pickForDate(dateKey)` 与首页 Hero 同 `yyyyMMdd` 种子；`howtocooktv://daily`；`showCaption:true`）；③ 叠卡 **继续做饭**（`store.inProgressRecents().firstOrNull()` → `菜名 · 步骤 x/y · 92%`；无 → `还没有在做的菜`；`howtocooktv://continue`；`showCaption:true`）；④–⑥ 列表 `group:"分类"` **荤菜 / 素菜 / 汤与粥**（真实计数 111 / 65 / 24 → `N 道菜`；`howtocooktv://category/meat_dish|vegetable_dish|soup`）；⑦–⑨ 列表 `group:"快捷入口"` **全部菜谱**（`共 374 道 · 全部分类`；`howtocooktv://catalog`）、**我的收藏**（`已收藏 N 道` / `还没有收藏`；`howtocooktv://favorites`）、**最近观看**（`最近看过 N 道` / `还没有记录`；`howtocooktv://recent`）——快照内不出现 `mode=ingredient` /「按食材」；`snapshotId=howtocooktv-grid-<yyyyMMdd>`、`title=今天吃什么`、`privacy=personal`、`ttlSeconds=60`；字段长度按 GHCP 限制裁剪（80/160/24/80/80/1024/240，去 ISO 控制符与双向控制符）；紧凑 JSON `require ≤ 65,536` 字节；旧宿主未带 `mediaGrid` → 回落 `media_row`（前 6 项、无 group / showCaption）；图片仅接受 `content://` / `android.resource://`（无 query/fragment） |
| 3 | 图片 content:// 且宿主可读、≤ 2 MiB | `PanelCoverProvider`（`ContentProvider`，`authorities="${applicationId}.covers"` = `com.yexingyu.howtocook.tv.covers`，`exported="true"` 只读）：URI = `content://com.yexingyu.howtocook.tv.covers/cover/<card|full>/<URL 编码后的封面文件名>`（`logic/PanelCoverUris` 生成；文件名 = 现有 480×270 / 960×540 WebP）；Provider 在**当前活动数据包** `covers/` 或 `covers/full/` 目录列表里按名精确匹配（`PanelCoverUris.isSafeFileName` 拒 `..` / 路径分隔符 / 非 `.webp`），`openFile` 以管道流式返回，`getType = image/webp`，写操作抛 `UnsupportedOperationException`；现有 374 张封面 6–110 KB（≤ 2 MiB） |
| 4 | `howtocooktv://` 深链与冷启动路由 | Manifest：`MainActivity` 增加 VIEW/DEFAULT/BROWSABLE intent-filter（scheme `howtocooktv`），`launchMode=singleTop` 保持；`MainActivity` 的 `onCreate`（冷启动）+ `onNewIntent`（热启动，`setIntent` 后处理）统一 `resolveIncomingRoute`（优先 `com.gentv.tv.home.ACTION_ID` extra，其次 `intent.data`）→ `DeepLinks.parse` → `applyRoute`；数据未加载完成时先存 `pendingRoute`，`loadData` 成功后 `consumePendingRoute()`。路由：`home`（首页）、`daily`（`picker.pickForDate(todayKey())` 绑定 Hero + 进该菜详情，Back 回首页）、`tonight`（`picker.next` 换一道绑定 Hero + toast）、`continue`（有进度 → `CookActivity.intent(resume=true)`；无 → 留首页 toast）、`catalog`（`CatalogActivity.intent(null)` 全部菜谱）、`category/{key}`（key 存在才选中，非法 / 缺失 → 分类页「全部」；别名 `?c=`/`?category=`）、`recipe?id=` / `cook?id=&portion=`（id 不存在 → 留首页）、`search?q=`（`SearchActivity.intent(query)` 预填并搜索；`mode=favorites|recent` 别名落收藏 / 最近；旧 `mode=ingredient` 仅解析层兼容）、`favorites` / `recent` / `settings`；未知 / 坏参数（`tips`、错误 scheme、空串、缺 id…）→ `DeepLinkRoute.Unknown` → 回首页不崩溃。`CatalogActivity` 新增 `intent(context, categoryKey)` + `EXTRA_CATEGORY`（加载后校验）；`SearchActivity` 新增 `intent(context, query)` + `EXTRA_QUERY` |
| 5 | 单测 | 新增 **16 条**：`DeepLinksTest` 6（全部 IA 路由 + `catalog` + 分类别名 + URL 编码中文 id / 分类 + 未知与坏参数 + actionId 常量 + `yyyyMMdd` 时区边界 + 今日推荐种子同日期确定性 + 一周内 ≥2 道不同）、`PanelProtocolTest` 4（有效请求 / what·protocolMajor·component·replyTo 拒绝 / 常量对照 / **源码 + manifest 无 UID / 宿主包名身份检查** + Manifest 声明）、`PanelSnapshotTest` 6（9 卡 v2 全套字段与顺序 / 两组 group 不同 / ≤65,536 B / ttl 60 / 图片 URI 合法 / 快照不含按食材入口 / 兜底 9 卡 / media_row 6 项 / 截断与清洗 / 封面 URI 编码 / 文件名安全）。总计 **143 条**全绿（127 + 16） |
| 6 | 版本与交付 | `versionCode=10` / `versionName="0.2.8"`；离线 `testDebugUnitTest`（143 条）+ `assembleDebug` 通过；APK 归档 `HowToCookTV_v0.2.8-debug.apk`；`PROGRESS.md` / `README.md` 同步；374 菜单 / 封面未动；**未改任何 UI 布局**（只加路由 / 服务 / Provider） |

### 2. 新增 / 修改文件

新增（main）：`HowToCookHomeContentService.kt`、`HomePanelSnapshotBuilder.kt`、`PanelCoverProvider.kt`、`logic/DeepLinks.kt`、`logic/PanelProtocol.kt`、`logic/PanelSnapshot.kt`。

修改（main）：

- `MainActivity.kt`：`pendingRoute` + `resolveIncomingRoute` / `consumePendingRoute` / `applyRoute`（深链 + `ACTION_ID`）；`todayKey()` 改用 `DeepLinks.dateKey`；`onNewIntent` 处理路由
- `CatalogActivity.kt`：`EXTRA_CATEGORY` + `intent(context, categoryKey)`；加载后按请求分类选中（校验存在性，否则「全部」）
- `SearchActivity.kt`：`EXTRA_QUERY` + `intent(context, query)`；预填关键词并直接搜索（焦点放首条结果，无结果回键盘）
- `AndroidManifest.xml`：MainActivity 加 VIEW/BROWSABLE `howtocooktv` filter + GHCP meta-data；新增 `<service .HowToCookHomeContentService exported>`（BIND_CONTENT）与 `<provider .PanelCoverProvider authorities="${applicationId}.covers" exported>`；
- `data/PackNetwork.kt`：UA → `HowToCookTV/0.2.8`
- `app/build.gradle.kts`：`versionCode 10` / `versionName "0.2.8"`

新增 / 修改（test）：`logic/DeepLinksTest.kt`（6）、`logic/PanelProtocolTest.kt`（4）、`logic/PanelSnapshotTest.kt`（6）、`data/PackNetworkTest.kt`（UA 断言）。

### 3. 构建与单测

`testDebugUnitTest.log`：

```
> Task :app:compileDebugKotlin
> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 1m 16s
45 actionable tasks: 3 executed, 42 up-to-date
```

`assembleDebug.log`（含前面 0.2.7 重打包步骤）：`BUILD SUCCESSFUL`；`generateReleaseBuildConfig` 后核对 debug / release `BuildConfig.java` 均
`VERSION_CODE = 10` / `VERSION_NAME = "0.2.8"` / `PACK_MANIFEST_URL = "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json"`。

单测结果（`app/build/test-results/testDebugUnitTest/*.xml`，**143 条，0 failures / 0 errors / 0 skipped**）：

```
data.MenuPackRepositoryTest   tests=4
data.PackInstallerTest        tests=10
data.PackMirrorsTest          tests=4
data.PackNetworkTest          tests=3
data.PackUpdateFlowTest       tests=15
data.PackUpdateRulesTest      tests=11
data.PackZipTest              tests=4
data.PlaceholderPaletteTest   tests=3
data.RecipeRepositoryTest     tests=20
data.UserStoreTest            tests=10
logic.BatchWindowTest         tests=4
logic.CookingStepsTest        tests=7
logic.DeepLinksTest           tests=6
logic.GridNavigationTest      tests=4
logic.PanelProtocolTest       tests=4
logic.PanelSnapshotTest       tests=6
logic.RecipeFiltersTest       tests=3
logic.RecipeMetaTest          tests=4
logic.SearchLogicTest         tests=10
logic.StepHighlighterTest     tests=7
logic.TonightPickerTest       tests=4
```

编译警告：主代码既有 4 条不变（CookActivity 1 / DetailActivity 2 / RecipeCoverView 1），本轮新增 0；单测 0。

### 4. APK 事实核对（0.2.8 / versionCode 10）

- 归档：`02-apks/HowToCookTV_v0.2.8-debug.apk`
- 字节：**35,755,080 B**；SHA-256：`5fd95830a393929fb54a0cc12eb965c1c89460e653757b14f9abfea4e20a2a73`
- `aapt2 dump badging`：`versionCode='10' versionName='0.2.8'`；`application-label:'HowToCook TV'`
- `aapt2 dump xmltree AndroidManifest.xml`：`usesCleartextTraffic=true`（debug-only）；`scheme="howtocooktv"`；`meta-data com.gentv.tv.home.PROTOCOL_MAJOR` / `CONTENT_SERVICE=com.yexingyu.howtocook.tv.HowToCookHomeContentService`；`service …HowToCookHomeContentService`（action `com.gentv.tv.home.BIND_CONTENT`）；`provider …PanelCoverProvider authorities=com.yexingyu.howtocook.tv.covers`
- 权限：`INTERNET`、`ACCESS_NETWORK_STATE`（+ androidx `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）
- 签名：V3 证书 SHA-256 `07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7`（同团队 key）
- 数据未动：与 0.2.7 APK 对比 **753 个 assets 逐字节相同**（374 菜单 / 374 封面 ×2 尺寸 / search-index / menu-pack / tips）
- dex 核对：`howtocooktv://catalog` 命中、`howtocooktv://tonight` 命中、`HowToCookHomeContentService` 命中、`mode=ingredient` **0 命中**、`10.192.` 0 命中、`menu-packs/pack-manifest.json` 命中

### 5. 如何触发 / 验证要点（0.2.8 主盒 / 双盒）

1. 安装 `02-apks\HowToCookTV_v0.2.8-debug.apk`（vc10）；`dumpsys package com.yexingyu.howtocook.tv` 可见 `versionCode=10`、`Service`（exported，`com.gentv.tv.home.BIND_CONTENT`）、`ContentProvider`（`com.yexingyu.howtocook.tv.covers`）、`MainActivity` 的 `howtocooktv` scheme filter 与 GHCP meta-data。
2. **深链（ADB）**：`adb shell am start -a android.intent.action.VIEW -d "howtocooktv://daily" com.yexingyu.howtocook.tv`
   → 首页 Hero = 今日菜 + 直接进该菜详情（Back 回首页）；`tonight` → 首页 Hero 换一道 + toast「今晚吃什么：…」；
   `continue`（有进度时）→ 直接恢复做饭模式当前步（无进度 → 留首页 toast「还没有在做的菜 · 先在首页挑一道」）；
   `catalog` → 分类页「全部菜谱」；`category/meat_dish` → 分类页选中荤菜；`category/xxx` → 分类页「全部」；
   `favorites` / `recent` / `settings` → 对应页面；`search?q=hsr` → 搜索页预填 `hsr` 并出红烧肉结果；
   未知 `howtocooktv://tips` → 留首页不崩。
3. **热启动**：App 已在首页时再发深链（`MainActivity singleTop` → `onNewIntent`）同样生效。
4. **面板（GenTV 宿主）**：安装后在 GenTV「桌面内容 / Gen扩展」允许 HowToCook TV → 放到第一行 → 图标获焦约 200ms：
   宿主绑定 Service 并请求快照 → 应显示 9 卡（1 主卡今晚吃什么 + 2 叠卡今日推荐/继续做饭 + 分类（荤菜 111 / 素菜 65 / 汤与粥 24）+
   快捷入口（全部菜谱 / 我的收藏 / 最近观看））；`adb logcat -s HowToCookPanel` 应见 `snapshot sent template=media_grid bytes=…`；
   点击各卡应走对应深链落点（9 卡 actionId 全部覆盖）；收藏 / 最近变化后再获焦，快照计数应更新。
   （无面板的机器可用 `adb shell am startservice`/自写测试宿主或直接看 logcat 验证拒绝分支：错误 component / what=2 / protocolMajor=0 / 无 replyTo → `rejected …`）
5. **旧宿主**：若 REQUEST 未带 `mediaGrid=true` → 返回 `media_row`（6 项，无 group / showCaption）。
6. **回滚 / 数据**：374 道菜单、374 张卡片封面 + 374 张大图与 0.2.7 完全一致；搜索 / 做饭 / 收藏 / 最近 / 数据包更新（0.2.7 固定 tag + 镜像）回归正常；
   `logcat` 无 FATAL / ANR。

### 6. 已知限制 / 未做

1. **未上机验证**：按约定本轮不操作盒子；GHCP 面板渲染（宿主焦点环颜色、`showCaption` 渐变、缩略图解码）、深链冷 / 热启动落点、
   Provider 跨进程读取（宿主读取 `content://com.yexingyu.howtocook.tv.covers/...`）均只做了离线单测 + 构建 / 清单 / dex 核对。
2. **图片为通用菜品封面**：9 卡都用现有 480×270 / 960×540 封面（分类用代表菜：宫保鸡丁 / 酸辣土豆丝 / 紫菜蛋花汤；全部菜谱用拔丝土豆；
   收藏 / 最近取各自第一条，空则用兜底封面）；未做设计稿里 4:5 主卡裁切 / 压暗烘焙（宿主会自己裁切 / 加暗化）。
3. **`media_grid` 列表行用宿主原生底色**（未用 `imageAsBackground` 铺暖玻璃行底，避免会话图片预算 / 解码耗时风险）；宿主焦点环为宿主固定白色（设计稿橙环需宿主主题支持）。
4. **不做 UID 校验**：按任务硬规则只做协议校验（what / protocolMajor / component / replyTo），不校验宿主 UID / 包名；因此任何应用伪造协议请求都能读到面板快照（内容仅公开菜谱 + 本机收藏 / 最近计数，无账号 / 敏感数据；`privacy: personal` 仅作分类标记）。
5. **默认宫格（`DEFAULT_GRID` 元数据）未做**：宿主无响应 / 快照过期时不会显示静态默认宫格（服务端每次请求实时构建静态兜底快照，正常不会无响应）。
6. **INVALIDATE（what=3）未用**：`ttlSeconds=60` 到期宿主会重新请求；本应用无注销 / 撤权场景。
7. **`howtocooktv://search?mode=ingredient`**：仅解析层兼容（落搜索页），面板 / 首页 / 搜索页均不再有按食材入口（0.3.0 口径）；
   中文关键词深链（`?q=红烧肉`）URL 编码后可用，但搜索页键盘仍无中文输入。
8. **面板口径更新未涉及 W4**：按协调者要求未改任何 UI 布局（顶栏去重 / 去内部设计标签 / 设置页重写留给后续合入 v0.3.0）。

---

## 0.2.9 W4 UI 整改（顶栏去重 / 清除内部设计标签 / 安全区 / 设置页重写 / 搜索页收尾，26 条对照）

> 依据：`audit/ui-audit-v030.md`（P0 2 / P1 12 / P2 12，证据快照 2026-12-18 09:53 vc10）+ `specs/release-plan-v030.md` §3-WP3。
> 仅改工程 UI / 文案 / 布局 / 设置页 / 搜索页小项；**不改 374 菜单与封面数据**（0.2.9 与 0.2.8 APK 的 753 个 assets 逐字节相同）、
> 不改 StepHighlighter / CookingSteps（W2 下一棒）、未 git、未操作盒子。版本 **`versionCode=11` / `versionName="0.2.9"`**。

### 1. 26 条整改项逐条对照

| ID | 优先级 | 整改项 | 结果 | 落地 |
|---|:---:|---|---|---|
| W4-01 | P0 | 删除顶栏重复「推荐/分类/收藏/最近」Tab（含 `recommendTab`） | **已做** | `MainActivity.buildTopBar` 删除 tabs / `tabSpecs`，顶栏只留 品牌（HowToCook TV）+ 搜索入口 +「离线 · N 道」；字段 `recommendTab` → `topSearchChip`；左栏 6 项保持唯一全局导航 |
| W4-02 | P0 | 替换 / 清空 10 处 `rightText`（+6 处注释） | **已做** | 7 文件 10 处：首页 `HowToCook TV · 离线`、分类 `分类 · 离线`、收藏 / 最近 `我的收藏 · 离线` / `最近观看 · 离线`、详情 `菜谱详情 · 离线`、做饭 `做饭模式 · 离线`、搜索 `搜索 · 离线`、设置 `设置 · 离线`；注释 6 处（Main / Catalog / Cook KDoc、UiScale KDoc、dimens.xml 注释随文件删除）；`app/src/main`（java + res）`方向 ?[ABC]\|1920[×xX]1080` grep **0 命中**（`UiComplianceTest.noInternalDesignLabelsAnywhereInMain`） |
| W4-03 | P1 | 删除 Tab 后重接焦点链 | **已做** | `wireFocus`：Hero / 换一道 ↑ → `topSearchChip`，`topSearchChip` ↓ → `heroStartBtn` / ← → 左栏推荐；`refreshUpdateBanner`：update / later ↑ → `topSearchChip`；`restoreHeroFocusUp` 复位 Hero / 换一道 ↑ → `topSearchChip` |
| W4-04 | P1 | 顶栏搜索 chip 加 id + nextFocus；状态文案改「离线 · N 道」 | **已做** | `search.id = generateViewId()` + `topSearchChip`；`status = "离线 · ${repo.recipeCount} 道"` |
| W4-05 | P1 | 分类侧栏去「其他」组（最近观看 / 收藏 / 设置） | **已做** | 删除 `sectionLabel("其他")` 与 3 个 `sidebarItem`、`recentItem` / `favItem` 字段、`updateSidebarCounts()` 及其 4 处调用；只留「分类」组（全部 + 10 类计数） |
| W4-06 | P1 | 7 屏底部安全余量 | **已做** | `TvActivity.CONTENT_BOTTOM_MARGIN_DP = 38`（提示条 28 + 10 余量 = 76px，内容底 1004px，距提示条顶 1024px 留 20px）；7 屏 `frameParams(bottom = TvActivity.CONTENT_BOTTOM_MARGIN_DP)`；首页内容底 spacer 12 → 16；`ContinuousRecipeGrid` paddingBottom 6 → 10；详情两栏列底 8 → 12 |
| W4-07 | P1 | 搜索行副标题统一 `RecipeFilters.cardSubtitle` | **已做** | `SearchActivity.resultRow` sub = `RecipeFilters.cardSubtitle(hit.recipe)`（次文字色 `on_surface_variant`） |
| W4-08 | P1 | 无时长省略规则文档化 + 测试 | **已做** | `RecipeFilters.cardSubtitle` / `RecipeMeta.metaLine` / `detailMetaLine` KDoc 写明「无预计时间省略时长、保留难度、不写时长未知」+ 进度 / 最近看过优先级；`RecipeFiltersTest.cardSubtitleNoDurationRuleIsUniformAcrossAllRecipes` 全量 374 道固化 |
| W4-09 | P1 | 设置页分组重写 + 去开发术语 + 检查更新 loading / 禁用 / 上次检查 / 失败原因 / 重试 | **已做** | `SettingsActivity` 全量重写：5 分组（应用信息 / 数据包 / 更新 / 存储 / 关于与许可）、`ScrollView` 承载、`ProgressBar` spinner、`busyStatus` / `busyButtonLabel`、`checkMenuUpdate()`（`checkManually` + `try/finally`）、`updateStatusSummary`（`summaryText` 直接给「尚未发布菜单数据包（HTTP 404）」/「网络请求失败（请求超时）」等）、失败按钮变「重试」、`renderUpdateUi()` 每次刷新上次检查时间（`packStore.lastCheckAt`）；不出现 versionCode / 包名 / 内部标识 / 原子写入 等术语 |
| W4-10 | P1 | 设置页焦点顺序 / 初始焦点 / 去掉底部返回首页 / try-finally / onResume 刷新 | **已做** | 初始焦点 `checkUpdateBtn`；`backBtn ↓ → checkUpdateBtn`；`checkUpdateBtn ↓ → rollback（有外部包）→ clearRecent → clearFavorites`；清空两键左右互通；删除底部「返回首页」；检查 / 下载 / 回滚均 `try/finally` 复位 busy；`onResume → updateTexts()`（存储计数 + 更新状态） |
| W4-11 | P1 | 7/7 屏顶部安全区 27 设计 dp（+ 分类页回收空间） | **已做** | `TvActivity.SAFE_TOP_DP = 27f`；首页 `TOPBAR_PADDING_TOP_DP = TvActivity.SAFE_TOP_DP`、`TOPBAR_HEIGHT_DP = TOPBAR_PADDING_TOP_DP + 31f`（58）；分类 / 收藏 / 详情 / 做饭 / 搜索 / 设置 `setDesignPadding(..., SAFE_TOP_DP, ...)`；分类标题行 26 → 24、chipsRow top 6 → 4、gridHost top 6 → 4（回收 6 设计 dp） |
| W4-12 | P1 | 首页右 48 / 左栏内缩；分类侧栏内缩 / 主区左 12 | **已做** | 首页主区 `setDesignPadding(24f, 0f, SAFE_SIDE_DP, 0f)`（右 28 → 48 设计 dp = 96px）；左栏 `dp(84f)` + `setDesignPadding(36f, 11f, 0f, 9f)`（项左缘 ≈ 82px ≥ 72px 线）；分类侧栏 `dp(157f)` + `setDesignPadding(36f, 11f, 9f, 9f)`（分类项左缘 72px），主区 `setDesignPadding(12f, SAFE_TOP_DP, SAFE_SIDE_DP, 0f)` |
| W4-13 | P1 | 做饭左右 46 → 48；详情两栏底部余量 | **已做** | `CookActivity` `setDesignPadding(SAFE_SIDE_DP, SAFE_TOP_DP, SAFE_SIDE_DP, 0f)`；详情左 / 右栏 `setDesignPadding(2f, 0f, 4f, 12f)`（8 → 12） |
| W4-14 | P1 | 主盒截图复验（7 屏） | **未做（待复验）** | 按约定本轮不操作盒子；W3 已合入（0.2.8），0.2.9 官方包在 `02-apks/HowToCookTV_v0.2.9-debug.apk`，7 屏截图 + ui-*.xml 由协调者 / W5 在 0.3.0 发布前一并复验 |
| W4-15 | P1 | 搜索页 BACK：输入条归「结果区」→ 先回键盘 | **已做** | `SearchBackPolicy.zoneFor(hasFocus, inKeyboard, inContentOrInput)` 纯函数；`SearchActivity.zoneOf` 改为调用它（`resultsScroll` 或 `inputDisplay` → RESULT_OR_HOT；返回按钮 / 无焦点 → OTHER）；`SearchLogicTest.searchBackPolicyFocusZones` 新增 6 条断言 |
| W4-16 | P1 | 小标「食材」→「原料」；备料页标题 | **已做** | `SearchQueries.matchLabel` INGREDIENT → `原料`（KDoc 同步）；`CookActivity`「准备食材」→「备料清单」；`SearchLogicTest.matchLabelReflectsMatchedField` 断言集合改「原料」；`app/src/main` 对 `常用食材\|按食材\|搜索.*食材\|T9\|九宫格` grep **0 命中**（`UiComplianceTest.searchPageNoLegacyInputsAndNoIngredientEntry`） |
| W4-17 | P1 | 行尾热门词 chip 限宽 + ↑↓ 按列对齐 | **已做** | `buildTailChip`：`maxLines = 1`、`maxWidth = dp(96f)`、`ellipsize = END`；↑ 上一行 / ↓ 下一行取 `getOrNull(indexInRow.coerceAtMost(lastIndex))`（无目标原地停住，不再总跳 `.firstOrNull()`） |
| W4-18 | P2 | `RecipeCardView` 副标题改次文字色 | **已做** | `subView` 颜色 `on_surface` → `on_surface_variant` |
| W4-19 | P2 | 首页空行 moreText / 省时菜「共 N 道 ›」 | **已做** | 继续做饭 / 收藏 空态 moreText → `""`；省时菜 `约 N 道 ›` → `共 N 道 ›` |
| W4-20 | P2 | 空态 / 兜底文案 | **已做** | 首页省时菜 0 道 → `guideCard("暂无 15 分钟内的菜 · 可在分类页按时间筛选")`；数据包空 → `bindEmptyHero()`（「暂无菜谱」+ 按钮禁用不可聚焦 + 摘要提示）；详情缺失 →「找不到这道菜谱 · 按 BACK 返回」 |
| W4-21 | P2 | 收藏 / 最近空列表「清空」不可聚焦 | **已做** | `CollectionActivity.refresh`：`clearBtn.isEnabled / isFocusable = hasItems`、`isFocusableInTouchMode = false`、alpha 0.4 |
| W4-22 | P2 | 删未使用资源 | **已做** | 删除 `res/values/dimens.xml`、`res/values/integers.xml`、空目录 `res/layout`、`res/xml`；`strings.xml` 删 `main_brand` / `main_tagline` / `main_status_loaded`（保留 app_name / loading / failed）；代码 0 处 `R.dimen.` / `R.integer.` |
| W4-23 | P2 | 控件高度 22–25 设计 dp < 44 Android dp | **未做（记录）** | 属 P2 且改动会牵动 7 屏按钮高度 / 焦点放大 / 纵向空间（主盒焦点环与底部余量同时变化），本轮保持并在 README / PROGRESS 记录，留后续统一评估 |
| W4-24 | P2 | 内容 / 资源项（W2） | **不在本棒** | 占位 0 道 / 374 封面 / 24 张网页图等由 W2 下一棒按 update-24 处理；本轮 assets 753 个与 0.2.8 逐字节相同 |
| W4-25 | P2 | 跨包口径（Hero kicker「今晚吃什么」vs `daily`） | **未改（待协调者定）** | 0.2.8 面板 `daily` 已与 Hero 同种子（W3 已落）；kicker 文案改动属产品口径，留协调者决定；`search?mode=ingredient` 仅解析层兼容、UI 无入口 |
| W4-26 | P2 | 文案打磨 | **已做** | 搜索无命中时候选行留空（不再与结果区「没有找到 + 试试」两行重复）；做饭无计时提示「按 ▶ 继续下一步」→「按 OK 或「下一步」继续」；详情缺失文案（同 W4-20） |

### 2. 修改 / 新增文件

main：`ui/TvActivity.kt`（4 个安全区常量 + `addHintBar` 用常量）、`ui/UiScale.kt`（KDoc 去画布尺寸字面量）、`ui/ContinuousRecipeGrid.kt`（paddingBottom 10）、`ui/RecipeCardView.kt`（副标题次文字色）、
`MainActivity.kt`（去顶栏 Tab / 焦点链 / 安全区 / `bindEmptyHero` / 空行 moreText / 省时菜空态 / `todayKey` 不变）、`CatalogActivity.kt`（侧栏去「其他」组 / 安全区 / 回收间距 / rightText）、
`CollectionActivity.kt`（安全区 / rightText / clearBtn 聚焦）、`DetailActivity.kt`（安全区 / 列底余量 / 缺失文案 / rightText）、`CookActivity.kt`（安全区 48 / `HINT_RIGHT` / 「备料清单」/ 无计时文案）、
`SearchActivity.kt`（安全区 / rightText / 副标题统一 / `zoneOf` 纯函数 / 尾词限宽与列对齐 / 候选行去重）、`SettingsActivity.kt`（整页重写）、`logic/SearchQueries.kt`（`原料` 小标 + `zoneFor`）、
`logic/RecipeFilters.kt` + `logic/RecipeMeta.kt`（无时长规则 KDoc）、`data/RecipeRepository.kt` + `logic/DeepLinks.kt` + `logic/PanelSnapshot.kt` + `HomePanelSnapshotBuilder.kt`（注释去「按食材」字面量）、
`data/PackNetwork.kt`（UA `HowToCookTV/0.2.9`）、`app/build.gradle.kts`（11 / 0.2.9）、`res/values/strings.xml`（删 3 条未使用），删除 `res/values/dimens.xml`、`res/values/integers.xml`、空 `res/layout`、`res/xml`。

test：新增 `ui/UiComplianceTest.kt`（**10 条**）；`logic/RecipeFiltersTest.kt` 3 → **4 条**；`logic/SearchLogicTest.kt`（BACK 区域 +6 断言、「原料」小标与集合）；`data/PackNetworkTest.kt`（UA 0.2.9）。

### 3. 构建 / 单测 / APK

- 主代码既有 4 条警告不变（CookActivity 1 / DetailActivity 2 / RecipeCoverView 1），本轮新增 **0**；单测 0 警告
- `testDebugUnitTest`：**154 条全绿**（127 + 16[DeepLinks 6 + PanelProtocol 4 + PanelSnapshot 6] + UiCompliance 10 + RecipeFilters +1 = 154；143 + 11）
- `assembleDebug`：`BUILD SUCCESSFUL in 1m 17s`；`:app:generateReleaseBuildConfig` 后 debug / release `BuildConfig.java` 均 `VERSION_CODE = 11` / `VERSION_NAME = "0.2.9"` / 官方固定 tag `menu-packs` URL
- 归档：`02-apks/HowToCookTV_v0.2.9-debug.apk`
  - 字节：**35,753,111 B**；SHA-256：`88ebed1982b2d5f781baca8ed93296f95bfdb23f39c9bc12eebc2f7fcc72e38e`
  - `aapt2 dump badging`：`versionCode='11' versionName='0.2.9'`；签名 `07d651df…62fc7`
  - 清单核对：`usesCleartextTraffic=true`（debug-only）、`scheme="howtocooktv"`、GHCP meta-data / `BIND_CONTENT` service、`authorities=com.yexingyu.howtocook.tv.covers` 均保留
  - 数据未动：与 0.2.8 APK 的 **753 个 assets 逐字节相同**（374 菜单 / 374 卡片封面 + 374 大图 / search-index / menu-pack / tips）
  - dex：`HowToCookTV/0.2.9` 命中、`howtocooktv://catalog` 命中、`com.gentv.tv.home.BIND_CONTENT` 命中、`10.192.` 0 命中、`menu-packs/pack-manifest.json` 命中

### 4. 复验建议（主盒 / 双盒，留给协调者 / W5）

1. 7 屏截图 + ui-*.xml：顶部安全区（首页顶栏文字、分类 / 收藏 / 详情 / 做饭 / 搜索 / 设置首行距顶 ≥ 54px）、左右安全区（首页左栏焦点环、分类侧栏焦点环、首页 Hero 右缘）、底部（列表滚到底最后一行与提示条留 ≥ 20px，提示条右端无「方向 / 1920×1080」）；
2. 首页顶栏只剩 品牌 + 搜索入口 +「离线 · 374 道」，↑ 从 Hero 落到搜索 chip 且 ← 到左栏推荐；
3. 设置页：初始焦点在「检查菜单更新」→ OK 出现转圈且按钮变「正在检查…」并禁用 → 返回（有网 / 无网各一次看到结果或失败原因）→ 失败按钮变「重试」；↓ 走 回滚（有外部包）/ 清空最近 / 清空收藏；`logcat -s HowToCookPack` 有对应日志；
4. 搜索页：输入条上按 BACK 回键盘（不退出），键盘再 BACK 返回上一级；结果小标无「食材」（有「原料」）；行尾热门词最长 96 设计 dp 省略、↑↓ 按列对齐；
5. 分类页侧栏只剩「分类」组（全部 + 10 类），无最近 / 收藏 / 设置项；
6. 回归：374 道菜单 / 封面、搜索 26 键、数据包更新（固定 tag + 镜像）、GHCP 面板 9 卡与 9 个深链落点、收藏 / 最近 / 做饭模式进度。

---

## v0.3.0 合入 W2 清洗 / 护栏 / 许可（versionCode 12）

> 输入：`collab/run_ac674e8d8ebd/tools/content-clean/`（W2 第 1 波产物：`apply_notes.md`、`out/recipes.cleaned.json`、
> `out/cleaning-patches.json`、`out/assertions.json`、`out/segment-display-rules.md`、`out/export-py-notes.md`、
> `license-audit.md`、`estimate-audit.md`、`guardrail_scan.py`）+ `specs/release-plan-v030.md`（WP4.2–WP4.5）。
> **未 git commit / push；未操作盒子；不改 `seed/`；测试菜 / 测试夹具不进正式资产。**

### 1. 数据合入（WP4.1）

- **schema 先核对**：`out/recipes.cleaned.json` 与当前 `assets/data/recipes.json` 键集合完全相同（30 个 recipe 键）、
  374 条 `id/slug/name` 顺序一致、`cover` / `coverStatus` / `categories` / `source` / `schemaVersion` / `generatedAt` 逐字节一致 → 按 `apply_notes.md` 路径 A 整体替换，
  再追加载荷；合入脚本 `verify/v030-merge/merge_w2.py`（幂等，可重跑；首次执行前把原文件备份到 `verify/w2-backup/`）。
- **`assets/data/recipes.json`**：3,060,410 B，sha256 `7b650fe7822a1ee56f0ef2cb5c9d815ddc364e8ce1796cfd88337741a9cdc611`
  - 清洗文本：374 道 / 218 篇改动 / 658 处 patch；**步骤总数 3548 不变**；**附加内容 318 有 + 56 无 → 314 有 + 60 无**（4 篇纯图片附加内容被丢弃）；
    66 篇分段（段标题去行首序号）；展示文本 + `searchText` 残留检查 0（无 `**` / 反引号 / `](` / `![` / 围栏 / ASCII `*`；仅 `[可选]` 等允许例外与 `×`/`＊`）；
  - WP4.4 字段（374/374）：`sourceId="howtocook"`、`sourceUrl=https://github.com/Anduin2017/HowToCook/blob/d9766cbec47531dd500a3b4585a2d89115606c2e/<sourcePath>`、
    `sourceAuthor="HowToCook contributors"`、`license="Unlicense"`、`licenseName="The Unlicense（公有领域）"`、`licenseUrl="https://unlicense.org/"`、
    `sourceCommit="d9766cbec47531dd500a3b4585a2d89115606c2e"`、`sourceRepo="Anduin2017/HowToCook"`、`sourceOrigin="repo"`；
  - 25 张 `unknown (web)` 主封面 `author` 统一「网页来源未署名」（不编造作者 / 许可链接，`licenseUrl` 保持空，`sourcePageUrl` 保留可追溯）；
  - `searchText` 按 export.py 原口径用清洗后字段重建（2 篇 tools 清洗生效；旧 4 篇 `searchText` 的 Markdown 残留清零）。
- **`assets/data/search-index.json`**：173,296 B，sha256 `053bf86ce25d8e6173899cdd4f4f8327af6cb340079df9c31bbab7bf8aa18b10`——
  2 条 `tools` 随清洗同步 + `generatedAt`；`ingredientFacets` 按 entries 重算一致（`facetsSame: true`）；entries 374 条不变。
- **`assets/data/menu-pack.json`**：`packVersion 2 → 3`（`packId` 仍 `builtin-v1`、`recipeCount 374`、`generatedAt` 更新）——964 B。
- **`assets/data/attribution.json`（新增）**：278,930 B —— 546 张封面图逐图署名（主封面 374 + 附加 172）：`recipeUid/recipeId/recipeName/file/role/origin/author/license/licenseUrl/sourcePageUrl`
  + `counts`（total 546 / main 374 / extra 172 / byLicense：Unlicense 352、CC BY-SA 4.0 53、CC BY 2.0 31、CC0 27、CC BY-SA 2.0 26、unknown (web) 25、CC BY 4.0 12、CC BY-SA 3.0 8、CC BY 3.0 6、Public domain 4、CC BY 2.5 1、CC BY-SA 2.5 1）。

### 2. 分段编号展示（WP4.2）

- `logic/CookingSteps.kt`：`CookStep` 新增 `sectionNumber`（= `sectionIndex + 1`，仅多阶段且有标题时非空）/ `sectionTotal` / `sectionPosition`；新增 `object StepCopy`
  （`stepTag` / `sectionHeading` / `sectionLine` / `resumeToast` / `sectionProgress`）实现 `out/segment-display-rules.md` R-1…R-10。
- `CookActivity`：步骤页顶栏 = `StepCopy.stepTag`（有阶段 `阶段 2 · 第 11 步 / 共 14 步`，无阶段 `第 11 步 / 共 14 步`）；新增第二行 `stepSectionTag` 显示清洗后的纯标题（无标题 GONE，不留空行）；
  恢复进度 toast 用 `StepCopy.resumeToast`（`第 11 / 14 步 · 阶段 2`）；段内不重启、全局编号仍 1..N。
- `DetailActivity`：右栏阶段标题行 `阶段 2 · 烧煮过程`（多阶段）/ 仅 `开始制作`（单阶段 6 篇，不写「阶段 1」）；步骤行 `${index + 1}.` 仍为全局编号。
- `logic/StepHighlighter.kt` 未改（保留旧外部包 Markdown 渲染兜底）；单测 `StepHighlighterTest` 更新为「数据纯文本（0 链接 / 0 强调）+ 合成样本验证兜底」。

### 3. 来源与许可（WP4.4）

- `data/HowToCookModels.kt`：`Recipe` 新增 `sourceCommit` / `sourceRepo` / `sourceOrigin`（可选默认值）+ `mainCoverImage`。
- `logic/LicenseSummary.kt`（新）：`categoryOf` / `stats`（主封面口径：Unlicense 180 · CC BY-SA 88 · CC BY 50 · CC0 27 · 公有领域 4 · unknown (web) 25 · 其它 0；全部图片 546）/ `summaryLine` / `coverLine` / `detailLines` / `aboutRows` / `hostOf`。
- `DetailActivity`：右栏底部新增「来源与许可」区块（原样文本不过 stripMarkdown）：`菜谱来源：HowToCook（Anduin2017/HowToCook）· The Unlicense（公有领域）` /
  `原文：<blob URL>` / `封面来源：…`（Unlicense → `HowToCook contributors · Unlicense · 来源页 github.com`；CC BY(-SA) → `© 作者 · 许可（同许可共享）`；
  unknown (web) → `网络检索图片 · 许可未标注（仅作菜品示意图）`）/ `营养与时长：卡路里与制作时长为估算值，仅供参考，不构成营养或健康建议` / `逐图署名清单：assets/data/attribution.json`。
- `SettingsActivity`「关于与许可」改动态数据（`LicenseSummary.aboutRows`）：菜谱内容 / 封面许可统计 / 网页图说明（25 张，来源页可追溯）/ 逐图署名（546 张，attribution.json）/ 估算声明 / 免责说明 / 更新说明。

### 4. 估算标注（WP4.5）

- `logic/RecipeMeta.kt`：`durationText`（`约 30 分钟` / `约 1 小时` / `约 1 小时 30 分钟` / 缺失或 ≤0 → `时长未知`）、`caloriesText`（`约 252 大卡（估算）`）、
  `metaLine`（Hero：`约 30 分钟 · 难度 ★★★ · 约 1158 大卡（估算）`）、`detailMetaLine`（`难度 ★★★ · 约 1158 大卡（估算） · 约 30 分钟 · 素菜`）、`ESTIMATE_NOTE`。
- `logic/RecipeFilters.kt`：卡片副信息沿用 `RecipeMeta.durationText`（≥60 分钟按小时）；**规则与 W4 一致并写入文档**：卡片副信息无时长时省略时长只留难度；
  Hero / 详情 / 做饭顶栏无时长明示「时长未知」（`estimate-audit.md` §3）；卡路里一律 `约 N 大卡（估算）`。
- `CookActivity.updateHeader` 与 `logic/PanelSnapshot.kt`（GHCP 9 卡副标题 `今晚吃什么 · ★★★ · 约 960 大卡（估算）`）同步；详情页 / 关于页带估算声明。

### 5. 测试菜护栏

- 工程内 `app/src/test/java/com/yexingyu/howtocook/tv/data/AssetGuardrailTest.kt`（**3 条**）：扫描 `app/src/main/assets` —— 374 条 / 374 has-cover / 占位 0 /
  卡片封面 374 + full 374 全 WebP / `testkitchen|Adonis|Golden Sunrise|测试菜|sample:true` 0 命中（data 下 6 个 JSON 文本 + 封面文件名）/
  uid·slug·name·id 唯一 / 无 `pack-fixture`·`menu-pack.zip` 混入 / 内置包 `builtin-v1` v3 374 / search-index 374 一一对应 / attribution.json 546 张（main 374 + extra 172，license & author 全非空，unknown (web) 25 且 author=网页来源未署名）。
- `RecipeRepositoryTest`：新增 `w2CleaningOnlyChangesTextAndLicenseFieldsVsExportBaseline`（与 `seed/export-out` 基线对比：只允许清洗文本 + 来源/许可字段变化，封面 / 结构 / timers / images / 编号等不变）、
  `w3CleanedDataFactsSourceLicenseCompleteAndNoMarkdownResidue`（374 / 3548 / 314+60 / 66；残留 0；chars 按码点重算；段标题无序号；来源字段 374；许可统计快照）、`builtinMenuPackVersionIs3With374Recipes`；
  `RecipeRepositoryTest` 20 → **22 条**。
- W2 工具实跑（报告在 `verify/v030-merge/`）：
  - `guardrail_scan.py --target app/src/main/assets` → **PASS (16/16)**，exit 0（`guardrail-assets.txt`）；
  - `clean_content.py assert --cleaned <out/recipes.cleaned.json> --recipes <verify/w2-backup/recipes.json>` → **31/31 通过**，exit 0（`assert-cleaned-vs-backup.txt`）；
  - 同一 assert 对 **合入后 assets**（含 WP4.4 字段 / `searchText` 重建 / unknown (web) 作者标注）→ 仅 D7（结构/派生字段 drift）失败、exit 1，属预期（`assert-after-merge.txt`；差异即上述三类有意变更）。

### 6. 测试 / 构建 / APK

- `versionCode=12` / `versionName="0.3.0"`；`PackNetwork.USER_AGENT = "HowToCookTV/0.3.0"`。
- 测试（`app/build/test-results/testDebugUnitTest/`）：**167 条全绿，0 failures / 0 errors**（154 + `AssetGuardrailTest` 3 + `LicenseSummaryTest` 5 + `CookingStepsTest` +2 + `RecipeRepositoryTest` +2 + `RecipeMetaTest` +1）；
  主代码既有 4 条警告不变、新增 0；单测 0 警告。
- 构建：`:app:testDebugUnitTest` + `:app:assembleDebug` + `:app:assembleRelease` 全部 `BUILD SUCCESSFUL`（离线 / no-daemon / in-process；`build-logs/testDebugUnitTest.log`、`build-logs/assembleRelease.log`）。
- 归档（`02-apks/`）：
  - **`HowToCookTV_v0.3.0-release.apk`**：34,232,959 B，SHA-256 `8ff84bf4eab4ef3a47a140801a1d2bc90ade44324f9a822b9b96167b6f0826f1`（vc12 / 0.3.0；签名 `07d651df…62fc7`；release manifest 无 `usesCleartextTraffic`，`howtocooktv` scheme / GHCP meta-data / `BIND_CONTENT` service / `PanelCoverProvider` 保留；dex 含 `HowToCookTV/0.3.0`、`menu-packs/pack-manifest.json`、`attribution.json`，无 `10.192.` / `releases/latest` / 测试菜关键字）；
  - **`HowToCookTV_v0.3.0-debug.apk`**：35,659,448 B，SHA-256 `d7e11d8dfb80472b7d4549d17e8cf8e2dce02bd43184ab83e87660cebb484964`（vc12 / 0.3.0；debug cleartext 保留）。
- BuildConfig（debug & release `app/build/generated/source/buildConfig/*/…/BuildConfig.java`）：`VERSION_CODE = 12`、`VERSION_NAME = "0.3.0"`、
  `PACK_MANIFEST_URL = "https://github.com/yexingyu0319/howtocook-tv/releases/download/menu-packs/pack-manifest.json"`（固定 tag，无内网 IP）。
- assets 核对：app assets 754 个 = 0.2.9 的 753 + `data/attribution.json`（release 另有 AGP 生成 `assets/dexopt/baseline.prof(m)` 2 个，非 app 资产）；
  covers 748 文件（374 卡片 + 374 大图）与 0.2.9 **逐字节相同**；debug 与 release 的 754 个 app assets 逐字节相同；APK 内 assets 文本不含测试菜关键字。

### 7. 未解决 / 留给下一棒

1. **未改 `export/scripts/export.py`**（`out/export-py-notes.md` 的源头修复建议留给后续；本轮以工程侧幂等脚本 `verify/v030-merge/merge_w2.py` + 护栏落地）。
2. **外部数据包未重打**：`tools/menu-sync` 的 `menu-pack.zip` / `pack-manifest.json`（当前发布在 tag `menu-packs` 的 v3）仍是未清洗数据，需要 W1/W2 同步清洗后数据重打（`packVersion` 递增、重算 sha256 / size）。
3. **图片质量清单**（`image-audit.md`：crop-heavy 21 / low-bytes 8 / low-detail 7 / small-source 3）未换图。
4. **源数据瑕疵保留**：4 篇空 `summary`（白灼菜心 / 茄子炖土豆 / 徽派红烧肉 / 煎饺）、13 对重复步骤正文、纯图片附加内容丢弃后残留的引导句（戚风蛋糕「一些参考图片」）。
5. **真机 / 主盒复验未做**（按约定不操作盒子）：分段顶栏两行布局、详情「来源与许可」长文滚动、设置页「关于与许可」6 行 + ScrollView、估算文案显示宽度待主盒确认。

---

## v0.3.0 P0 修复：GHCP 快照显式输出 `protocolMajor`（重建 v0.3.0，versionCode 仍 12）

> 来源：W5 0.2.9 主盒冒烟（`verify/v030-smoke/result.md`）——宿主绑定 Service、App 回发快照 `HowToCookPanel: snapshot sent template=media_grid bytes=3251`，
> 但宿主不渲染面板（区域空白）。根因在 App 侧：`PanelSnapshotBuilder` 的 `Json { encodeDefaults = false }` 把等于默认值的 `protocolMajor=1`
> **省略**（复现件 `verify/v030-smoke/repro-protocolMajor-omitted.txt`），宿主 `HomeContentModel.parse` 第一步 `integer(root,"protocolMajor",1,1)`
> 用 `org.json.get()` → `JSONException` → `invalidSnapshot` → 静默停止。旧单测只断言 decode 后的默认值，没断言原始 JSON 文本，故未抓到。

### 1. 宿主字段契约（逐项核对 `14_Elaine-Lynn_GenTV/launcher/app/src/main/java/com/gentv/tv/HomeContentModel.java`）

| 位置 | 宿主读取 | 要求 | 本 App 快照 |
|---|---|---|---|
| root | `protocolMajor`（`integer(root,"protocolMajor",1,1)`，`get()` 必填） | JSON 整数 1 | **修复后显式输出 `"protocolMajor":1`**（之前被省略 → P0） |
| root | `snapshotId`（text, 必填, 1..80） | 非空字符串 | ✓ `howtocooktv-grid-<yyyyMMdd>`（26 字符） |
| root | `template`（text, 必填） | `media_grid` / `media_row` 等枚举 | ✓ `media_grid`（旧宿主回落 `media_row`） |
| root | `title`（text, 必填, ≤80） | 非空 | ✓ `今天吃什么` |
| root | `privacy`（text, 必填） | `public` / `personal` | ✓ `personal`（无默认值，一直输出） |
| root | `ttlSeconds`（`integer(root,"ttlSeconds",1,300)`，`get()` 必填） | 1..300 | ✓ `60`（无默认值，一直输出） |
| root | `items`（`opt("items") instanceof JSONArray`） | 数组，≤9（media_grid）/ ≤6（media_row） | ✓ 9 / 6 项 |
| item | `id`（text 必填 ≤80，且唯一） | 非空唯一 | ✓ 9 个唯一 id |
| item | `title`（text 必填 ≤80） | 非空 | ✓ |
| item | `activity`（text 可缺 ≤240）；`actionId`（text 可缺 ≤80） | `actionId` 非空时 `activity` 必填 | ✓ 每项都有 `activity` |
| item | `image`（可选；`content://` 或 `android.resource://`，≤1024） | 非空时协议合法 | ✓ PanelCoverProvider `content://` |
| 其它 | `subtitle` / `background` / `icon` / `group` / `showCaption` / `progress` / `imageAsBackground` | 可选（缺省即默认） | ✓ 按需输出；可空字段不写 `null` |

### 2. 代码修复

- `logic/PanelSnapshot.kt`：
  - `json = Json { encodeDefaults = true; explicitNulls = false; ignoreUnknownKeys = true }` —— 显式编码默认值（`protocolMajor` 等），可空字段保持省略（不落 `null`）；
  - 新增 `REQUIRED_ROOT_KEYS = [protocolMajor, snapshotId, template, title, privacy, ttlSeconds, items]`、`REQUIRED_ITEM_KEYS = [id, title]`；
  - 新增 `hostContractViolations(text)`：对**原始 JSON 文本**按宿主契约逐项自检（缺 key / protocolMajor 非整数 1 / ttl 越界 / template / privacy / items 数量 / id 唯一 / actionId 缺 activity / image 协议），`build()` 编码后 `require(violations.isEmpty())`——以后若再有人改序列化配置缺字段，构建即失败，不再静默发坏快照（服务回落 `buildFallback` 同样走该自检）。
- 顺手核对 W5 另一小项（continue 页「上一步预览」原始 markdown `[米饭](.…`）：
  - v0.3.0 内置数据已由 W2 清洗（`StepHighlighterTest` / `RecipeRepositoryTest` 断言 3548 步 0 链接 / 0 强调），实际渲染点全部走清洗后文本或 `stripMarkdown`：
    `CookingSteps.summary`（上一步 / 下一步预览）**新增** `StepHighlighter.stripMarkdown` 兜底旧外部数据包；`MainActivity` Hero 简介、`DetailActivity` 简介同样加 `stripMarkdown`；
    做饭步骤正文 / 详情步骤走 `StepSpans.build`（→ `StepHighlighter.spans`，已去 ** 与链接）；备料清单 / 原料 / 工具 / 计算 / 附加内容 / 搜索副标题 / 卡片副标题均为清洗数据或数字派生，无原始 markdown 泄漏面。

### 3. 单测（原始 JSON 文本断言，167 → 168 条全绿）

- `PanelSnapshotTest` 6 → **7 条**：新增 `rawJsonTextExplicitlyContainsAllHostRequiredKeys`：
  - 直接断言**序列化字符串**（不是 decode 后对象）以 `{"protocolMajor":1,` 开头、`protocolMajor` 不是字符串 / null；
  - 原始文本逐项包含 `"protocolMajor":1`、`"snapshotId":"howtocooktv-grid-20261218"`、`"template":"media_grid"`、`"title":"今天吃什么"`、`"privacy":"personal"`、`"ttlSeconds":60`、`"items":[`、`"id":"tonight"`、`"activity":"com.yexingyu.howtocook.tv/.MainActivity"`、`"actionId":"howtocooktv://tonight"`、`"showCaption":true`、`"group":"分类"`、`"group":"快捷入口"`；
  - 「必需 key 集合 ⊆ 实际 JSON key 集合」：用 `Json.parseToJsonElement` 取 `root.keys` 与每个 item 的 `keys` 比对（不经 `PanelSnapshot` 反序列化，避免默认值补全掩盖缺字段）；
  - `hostContractViolations(text)` 为空；`media_row` 回落与静态兜底快照同样以 `{"protocolMajor":1,` 开头；
  - 反例：把 `"protocolMajor":1,` 从文本删掉（复现旧行为）→ 自检必报违规；删掉 `activity` 但保留 `actionId` → 自检必报违规。
  - 同测试把真实原始 JSON 打到 JUnit system-out，抽取脱敏后存 `verify/v030-smoke/repro-protocolMajor-fixed.txt`（2913 B，`startsWith_protocolMajor_1=True`、`hostContractViolations=[]`）。
- `CookingStepsTest.summaryTruncatesToMaxChars` 增补摘要 `stripMarkdown` 断言（`[米饭](../../staple/米饭/米饭.md) 一碗` → `米饭 一碗`、`**米饭** 一碗`、链接 + 强调组合）。

### 4. 重建与归档（versionCode 12 / 0.3.0 不变）

- `:app:testDebugUnitTest` → **168 条全绿**（0 failures / 0 errors）；`:app:assembleDebug` + `:app:assembleRelease` → `BUILD SUCCESSFUL`（离线 / no-daemon / in-process；主代码既有 4 条警告不变）。
- 覆盖归档（`02-apks/`）：
  - **`HowToCookTV_v0.3.0-release.apk`**：34,234,303 B，SHA-256 `72b86e3b6e57b426b0d8f552e6fd6792e106688614a5a65c55591813f7a01877`（vc12 / 0.3.0；签名 `07d651df…62fc7`；apksigner verify 通过；release manifest 无 `usesCleartextTraffic`；dex 含 `HowToCookTV/0.3.0`、`hostContractViolations`、`protocolMajor`，无 `10.192.` / `releases/latest` / 测试菜）；
  - **`HowToCookTV_v0.3.0-debug.apk`**：35,796,365 B，SHA-256 `84551fe3b67600bfdc24bbed254eba15f0885ffe6aadd468d0f838c5b5a3a33d`（vc12 / 0.3.0；debug cleartext 保留；zip CRC 校验通过；相较上一版 debug 包 +137 KB 来自 dex 重新打包的 zip 对齐 / padding，代码实际增量 dex 未压缩 +6.4 KB）。
- 未动核对：`recipes.json` sha256 `7b650fe7…c611`、`attribution.json` `f35ea086…`、`menu-pack.json` `206d53d7…`、`search-index.json` `053bf86c…` 与上一版 0.3.0 一致；
  covers 748 文件与 0.2.9 逐字节相同；debug / release 的 754 个 app assets 完全一致；APK assets 内测试菜关键字 0 命中。
- 未解决：真机 / 主盒面板复验待 W5（修复后焦点落到图标应变 9 卡面板）；其余同 v0.3.0 一节（外部 menu-pack.zip 未重打、export.py 未改、换图未做、源数据瑕疵）。未 git、未操作盒子。

---

## v0.3.0 封面成品图替换合入（41 道，最终重建，versionCode 仍 12）

> 输入：`collab/run_ac674e8d8ebd/images-v030-fix/cover-fix-manifest.json`（41 条 replaced / keep 0 / missing 0）+ `out/covers/*.webp` 41 张 480×270 + `out/covers/full/*.webp` 41 张 960×540；`report.md`（来源站点与许可）。
> 合入脚本：`verify/v030-coverfix/merge_covers.py`（幂等可重跑；原文件与旧封面备份 `verify/v030-coverfix/backup/`；摘要 `cover-merge-summary.json`）。**未 git、未操作盒子、未动其余 333 道封面。**

### 1. 封面文件（82 个覆盖，748 总数不变）

- 按 manifest 把 41 张 480×270 覆盖到 `assets/covers/<cover.file 文件名>`、41 张 960×540 覆盖到 `covers/full/<cover.fullFile 文件名>`（文件名与 recipes 当前 `cover.file/fullFile` 一致；每张字节数 = manifest `bytes480/bytes960`）。
- 合并前后 748 个 WebP 逐文件哈希对比：**变化恰为 82 个（41 卡 + 41 大图），无增删**；其余 333 道（666 文件）逐字节未动；`covers/` 374 + `covers/full/` 374 = 748。

### 2. 41 道清单（manifest index / 菜名 / slug）

| # | 菜名 | slug | 原判定 | 来源站点 |
|---:|---|---|---|---|
| 13 | 蚝油三鲜菇 | vegetable_dish__蚝油三鲜菇__蚝油三鲜菇 | RAW | mbd.baidu.com |
| 15 | 红烧冬瓜 | vegetable_dish__红烧冬瓜__红烧冬瓜 | UNCERTAIN | www.bilibili.com |
| 36 | 凉拌木耳 | vegetable_dish__凉拌木耳__凉拌木耳 | RAW | www.bilibili.com |
| 47 | 手撕包菜 | vegetable_dish__手撕包菜__手撕包菜 | RAW | www.douguo.com |
| 52 | 蒜蓉炒芹菜 | vegetable_dish__蒜蓉炒芹菜__蒜蓉炒芹菜 | RAW | baike.baidu.com |
| 85 | 桂林十八酿 | meat_dish__桂林十八酿__桂林十八酿 | WRONG | news.guilinlife.com |
| 97 | 徽派红烧肉 | meat_dish__徽派红烧肉__徽派红烧肉 | RAW | mwx.douguo.com |
| 98 | 回锅肉 | meat_dish__回锅肉__回锅肉 | RAW | www.bilibili.com |
| 101 | 煎烤羊排 | meat_dish__煎烤羊排__煎烤羊排 | UNCERTAIN | www.douguo.com |
| 106 | 茭白炒肉 | meat_dish__茭白炒肉__茭白炒肉 | RAW | baijiahao.baidu.com |
| 112 | 空气炸锅脆皮现腌炸鸡 | meat_dish__空气炸锅脆皮现腌炸鸡__空气炸锅脆皮现腌炸鸡 | UNCERTAIN | www.baicaio.com |
| 118 | 荔枝肉 | meat_dish__荔枝肉__荔枝肉 | RAW | weibo.com |
| 125 | 梅菜扣肉 | meat_dish__梅菜扣肉__梅菜扣肉 | RAW | mbd.baidu.com |
| 130 | 黔式腊肠娃娃菜 | meat_dish__黔式腊肠娃娃菜__黔式腊肠娃娃菜 | RAW | www.xiachufang.com |
| 142 | 台式卤肉饭 | meat_dish__台式卤肉饭__台式卤肉饭 | RAW | www.360kuai.com |
| 144 | 糖醋排骨 | meat_dish__糖醋排骨__糖醋排骨 | UNCERTAIN | jiankang.pai-hang-bang.cn |
| 179 | 蛏抱蛋 | aquatic__蛏抱蛋__蛏抱蛋 | RAW | www.xiachufang.com |
| 184 | 红烧鱼 | aquatic__红烧鱼 | UNCERTAIN | k.sina.com.cn |
| 192 | 清蒸鲈鱼 | aquatic__清蒸鲈鱼__清蒸鲈鱼 | RAW | pic.360.com |
| 193 | 清蒸生蚝 | aquatic__清蒸生蚝 | UNCERTAIN | www.xiachufang.com |
| 196 | 蒜蓉虾 | aquatic__蒜蓉虾__蒜蓉虾 | UNCERTAIN | mwx.douguo.com |
| 198 | 糖醋鲤鱼 | aquatic__糖醋鲤鱼__糖醋鲤鱼 | RAW | baijiahao.baidu.com |
| 200 | 香煎翘嘴鱼 | aquatic__香煎翘嘴鱼__香煎翘嘴鱼 | UNCERTAIN | ditu.so.com |
| 215 | 手抓饼 | breakfast__手抓饼 | RAW | item.m.jd.com |
| 217 | 苏格兰蛋 | breakfast__苏格兰蛋__苏格兰蛋 | UNCERTAIN | weibo.com |
| 250 | 可乐炒饭 | staple__可乐炒饭 | UNCERTAIN | www.xiachufang.com |
| 263 | 披萨饼皮 | staple__披萨饼皮__披萨饼皮 | UNCERTAIN | baijiahao.baidu.com |
| 268 | 陕西油泼面 | staple__陕西油泼面__陕西油泼面 | RAW | mbd.baidu.com |
| 275 | 西红柿鸡蛋挂面 | staple__西红柿鸡蛋挂面__西红柿鸡蛋挂面 | RAW | k.sina.com.cn |
| 278 | 扬州炒饭 | staple__扬州炒饭__扬州炒饭 | WRONG | dy.163.com |
| 298 | 炸薯条 | semi-finished__炸薯条__炸薯条 | — | 见 manifest |
| 303 | 勾芡香菇汤 | soup__勾芡香菇汤__勾芡香菇汤 | — | 见 manifest |
| 336 | 奇异果菠菜特调 | drink__奇异果菠菜特调__奇异果菠菜特调 | — | 见 manifest |
| 340 | 泰国手标红茶 | drink__泰国手标红茶__泰国手标红茶 | — | 见 manifest |
| 346 | 草莓酱 | condiment__草莓酱__草莓酱 | — | 见 manifest |
| 347 | 葱油 | condiment__葱油 | — | 见 manifest |
| 353 | 油酥 | condiment__油酥 | — | 见 manifest |
| 365 | 玛格丽特饼干 | dessert__玛格丽特饼干__玛格丽特饼干 | — | 见 manifest |
| 366 | 魔芋蛋糕 | dessert__魔芋蛋糕__魔芋蛋糕 | — | 见 manifest |
| 367 | 戚风蛋糕 | dessert__戚风蛋糕__戚风蛋糕 | — | 见 manifest |
| 373 | 芋泥雪媚娘 | dessert__芋泥雪媚娘__芋泥雪媚娘 | — | 见 manifest |

（完整 41 条含 `index/dish/slug/site/prevVerdict` 快照见 `verify/v030-coverfix/cover-merge-summary.json`；来源站点分布：xiachufang 系 11、baidu 系 9、bilibili 3、douguo 系 5、weibo 2、sina 2 等 20 个站点。）

### 3. 数据改动

- **`recipes.json`**（3,058,569 B，sha256 `8bd150aeecc908e7bb6e13cc4c01a470eec113e72d6868073de993a5670870b5`）——41 条只改封面相关：
  - `cover.images[0]`：`file` 不变；`origin:"web-fix"`、`sourceStatus:"bundled"`、`sourcePageUrl`=manifest.sourcePageUrl、`directImageUrl`=manifest.imageUrl、`author:"网页来源未署名"`、`license:"unknown (web)"`、`licenseUrl:null`、`downloadedAt:"2026-12-18"`、`width:480,height:270`、`bytes`=manifest.bytes480、`alt`=菜名；
  - `cover.sourcePath` 改为替换原图（manifest `rawFile`，如 `raw/vegetable_dish__蚝油三鲜菇__蚝油三鲜菇/01.jpg`）；`cover.file/fullFile/width/height` 不变；
  - **旧多图附加条目保留**（`cover.images[1..]` 仍为原仓库 Unlicense 参考图，`covers/extra/` 本就不入包，仅用于署名清单）→ `cover.images` 总数仍 546（main 374 + extra 172）；
  - `coverStatus` 仍 `has-cover`；菜名 / slug / uid / 其余字段不变；不增删菜。
- **`attribution.json`**（281,814 B，sha256 `32c564df521cdd77b36b196b81184a9f950cd55b4c9eec9927557d34da71c64a`）：41 条主封面条目 `origin=web-fix`、`author=网页来源未署名`、`license=unknown (web)`、`licenseUrl=null`、`sourcePageUrl`=新来源页，并新增 `site`（来源域名）与 `note`（许可说明：网页公开图片，来源页面未标注明确许可，仅记录来源页与原图直链，仅作菜品示意图）；`counts` 重算：
  - 主封面：Unlicense **148**（原 180）· CC BY-SA 88 · CC BY **48**（原 50）· CC0 **23**（原 27）· 公有领域 4 · **unknown (web) 63**（原 25）；
  - 全部图片（546）：Unlicense **320**（原 352）· unknown (web) **63**；total 546 / main 374 / extra 172 不变（41 道原许可分布：Unlicense 32、CC0 4、CC BY 4.0 1、CC BY 2.0 1、unknown (web) 3）。
- **`menu-pack.json`**：`packVersion 3 → 4`（964 B，sha256 `d2823b01200f6daa6599a986b0076fe37f6d09d005ae38a891d82eb214c8096e`；`packId` 仍 `builtin-v1`、`recipeCount 374`）；`search-index.json`（`053bf86c…`）/ `tips.json`（`674e8d9a…`）/ `placeholder.json`（`eec55bc3…`）未动。
- `LicenseSummary`（设置「关于与许可」动态统计）随数据变化：summaryLine 变为「主封面 374 张：Unlicense 148 · CC BY-SA 88 · CC BY 48 · CC0 23 · 公有领域 4 · 网页来源未标注 63」，网页图说明 63 张——无需改代码。

### 4. 测试（185 → 186 条全绿）

- `LicenseSummaryTest`：统计 148/88/48/23/4/63、summaryLine 与 aboutRows 数字同步更新；
- `RecipeRepositoryTest`（22 → **23 条**）：新增 `coverFix41MainCoversUseNewWebFixSourceAndFiles`（41 道名单 + web-fix/author/license/downloadedAt/alt/bytes==实际卡片封面大小/sourcePath/coverStatus；其余 333 道 origin 不变；images 总数 546；unknown (web) 63）；`w3…` 统计快照数字更新；`builtinMenuPackVersionIs4With374Recipes`（v4）；
- `AssetGuardrailTest`：attribution 546 / main 374 / extra 172 / unknown (web) **63** / Unlicense **320** / web-fix 41（均带 site+note）；recipes unknown (web) 计数 63；内置包 v4；374 / 374 has-cover / 748 文件 / 无测试菜保持；
- `MenuPackRepositoryTest`：内置 v4、外部更高 v5、同版本 v4 不覆盖；`PackUpdateFlowTest`：回滚内置 v4；
- 合计 **186 条全绿**（0 failures / 0 errors）；主代码未改、既有 4 条警告不变。

### 5. 最终构建与归档（versionCode 12 / 0.3.0）

- `:app:testDebugUnitTest`（186）+ `:app:assembleDebug` + `:app:assembleRelease` 全过（离线 / no-daemon / in-process）。
- **`HowToCookTV_v0.3.0-release.apk`**：**34,790,457 B**，SHA-256 `aa536be726efa8bfd810646757b12cc1023a9abedec08f4f512084ed756557c7`
  - vc12 / 0.3.0；签名 `07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7`；release manifest 无 `usesCleartextTraffic`；权限 INTERNET / ACCESS_NETWORK_STATE / REQUEST_INSTALL_PACKAGES；
    FileProvider `com.yexingyu.howtocook.tv.fileprovider`（`grantUriPermissions=true` + `FILE_PROVIDER_PATHS`）保留；BuildConfig `PACK_MANIFEST_URL=…/releases/download/menu-packs/pack-manifest.json`、`APP_UPDATE_MANIFEST_URL=…/releases/latest/download/update.json`；
    dex：`HowToCookTV/0.3.0` 1、`releases/latest/download/update.json` 1、`releases/download/menu-packs/pack-manifest.json` 1、`releases/latest/download/pack-manifest` 0、`HowToCookAppUpdate` 1、`10.192.` 0、`kuaishou/Kuaishou/dongpiandi/Lantern/testkitchen` 0。
- **`HowToCookTV_v0.3.0-debug.apk`**：**36,911,153 B**，SHA-256 `001f34b2bc47076837b8b63275bd237380262127c4474d2bb408bb8c717cf33f`（vc12/0.3.0；debug cleartext 保留）。
- APK 内 assets 754（debug 与 release 逐字节相同）：covers 748（374 + 374；与上一版 0.3.0 相比变化恰 82 文件、无增删）；`recipes.json` `8bd150ae…`、`attribution.json` `32c564df…`、`menu-pack.json`（v4）`d2823b01…`、`search-index.json` `053bf86c…`、`tips.json` `674e8d9a…`、`placeholder.json` `eec55bc3…`；测试菜关键字 0 命中。

### 6. 未解决 / 发布注意

1. **`update.json` 必须用最终 release APK 真值**：`size=34790457`、`sha256=aa536be726efa8bfd810646757b12cc1023a9abedec08f4f512084ed756557c7`（v0.3.0 Release 与 `menu-packs` Release 的 `make_latest=false` 规则不变）。
2. 41 张替换封面许可均为 `unknown (web)`（来源网页公开图片、未标注明确许可，仅作菜品示意图；`sourcePageUrl`/`directImageUrl`/`site`/`note` 已记录）；如需可商用素材需另行替换。
3. 未 git（推送由协调者）；未操作盒子；真机封面显示 / 自更新 / 面板复验待 W5。

---

## v0.3.1 搜索页整改：删键盘行尾热门词 chips + 键盘「阶梯对称式」居中置底（versionCode 13）

> 操作者新反馈（v0.3.0 已发布 → 升版 v0.3.1 / versionCode 13；只改搜索页 UI 与相关测试 + 升版号 / UA；不改数据 / 封面 / 其他功能）。
> 取代 0.2.7「键盘行尾空位放热门词 chips」与 W4「行尾热门词 chip 限宽 96 + 按列对齐」两项旧设计。未 git、未操作盒子。
> 基线：v0.3.0（vc12，main `8482009`）；新增归档 `02-apks\HowToCookTV_v0.3.1-*.apk`，v0.3.0 归档未动。

### 1. 删除键盘行尾热门词 chips（键盘区只含按键）

- `SearchActivity.kt` 删除：字段 `tailChipRows`、`buildTailChip(keyword, rowIndex, indexInRow)`、`buildKeyboard()` 内 `hotKeywords` / `tailCounts`（2/3/4/3）/ `hotCursor` / `chipsHolder` / `rowChips` 行尾 chip 构建、行尾 chip 的方向键接管（← 到行尾键、↑↓ 按列对齐 chip）、旧键盘尺寸常量 `KEY_WIDTH/KEY_GAP/KEY_HEIGHT/ROW_GAP/SPACE_KEY_WIDTH/FUNCTION_KEY_WIDTH`、`functionKeyWidth()`；
- `handleKeyNav` 的 `DPAD_RIGHT`：`QwertyKeyboard.rightTarget(key)?.let { focusKey(it) }`（行尾原地停住）；
- `QwertyKeyboard.rightTarget` KDoc 同步（行尾 → 原地停住）；`SearchQueries` 注释同步（键盘区只含按键）；
- 热门搜索只在上半屏：无输入 → `buildSuggestions()`（「热门搜索」标题 + 12 词 chips + 用法提示）；无命中空态 → `buildResultList()`（没有找到 + 试试 + 12 词 chips）；两分支互斥，同一时刻只显示一处；键盘区无任何词卡；
- `main` 源码（app/src/main/java + res）grep `tailChip|TailChip|buildTailChip|tailCounts|chipsHolder|hotCursor|行尾热门词|行尾 chip` → **0 命中**；release dex 中 `tailChip` / `buildTailChip` → **0**；`SearchLogicTest` 新增源码级断言固化（含 `buildKeyboard` 内不得出现 `hotKeywords` / `Widgets.chip`）。

### 2. 键盘「阶梯对称式」居中置底（`logic/QwertyKeyboard.kt` 新增 `object QwertyLayout` 纯函数）

- 常量与旧版一致：键宽 66 / 键距 5 / 键高 46 / 行距 5 / 空格 210 / 删除 105 / 清空 105 / 画布宽 960 设计 dp；
- 行宽 = Σ键宽 + (n−1)×键距：**705（QWERTY 10）/ 634（ASDF 9）/ 492（ZXCV 7）/ 430（功能行）**；最宽行 705；
- **行左缩进 = (最宽行宽 − 本行宽) / 2**；字母行等价 `(maxRowKeys − rowKeys)/2 × (keyW + gap)`：**0 / 35.5 / 106.5**（第 2 行相对第 1 行缩进半键、第 3 行再向内 1 键），功能行居中缩进 **137.5**；
- 整块键盘左缘 `(960 − 705)/2 = 127.5`，四行 `rowCenterOnScreenDp(r)` 均 = **480 = 屏宽/2**；字母行首末键中心关于 480 对称（第 1 行 Q 160.5 / P 799.5，第 2 行 A 196，第 3 行 Z 267，功能行左缘 265 右缘 695）；
- `SearchActivity`：`keyboardPanel` = `LinearLayout(VERTICAL, gravity = Gravity.CENTER_HORIZONTAL)` + `setDesignPadding(4f, 6f, 4f, 4f)` + `clipChildren/clipToPadding = false`；每行 `WRAP_CONTENT × dp(QwertyLayout.KEY_HEIGHT_DP)`、`topMargin = dp(ROW_GAP_DP)`（首行 0）；键宽 `dp(QwertyLayout.keyWidthDp(key, rowIndex))`、键距 `dp(QwertyLayout.KEY_GAP_DP)`；`main` 里 `resultsScroll weight=1` → 键盘块贴底（内容底 = 提示条 28 + 10 余量之上）水平居中；
- **焦点环 / 放大余量**：最宽行 705 ≤ 内容区 864（960 − 2×48）；键盘左缘距屏幕边 127.5 设计 dp（焦点环外扩 2–3dp + 1.05× 放大 1.65dp ≪ 留白）；行/容器不裁剪 → 首行 / 末行 / 最左 / 最右焦点环与放大不被裁切；
- **焦点链路不变**：键盘内 ↑↓ 仍按 `QwertyKeyboard.upTarget/downTarget` 逐行按列对齐（Z/X/C→空格、V/B/N→删除、M→清空）；最上行 ↑ → 上方结果 / 热门区；结果区 / 热门 ↓ → 回键盘；BACK 语义不变（结果 / 热门 / 输入条 → 回键盘 → 退出）；删除 / 清空 / 空格可用。

### 3. 单测（186 → 188 条全绿）

- `SearchLogicTest` 10 → **12 条**：新增 `qwertyKeyboardRowsAreCenteredSymmetricStaircase`（行键数 10/9/7/3；常量 66/5/46/5/210/105；行宽 705/634/492/430；缩进 0/35.5/106.5/137.5 并对照阶梯公式；四行中心 = 480、左右缘 = 480 ± 宽/2；字母行首末键中心 x' = 960 − x；Q/A/Z 中心 160.5/196/267；功能行左缘 265 右缘 695+键宽；最宽行 ≤ 内容宽且两侧留白 ≥ 8 设计 dp）；新增 `keyboardHasNoTailChipsAndHotKeywordsOnlyInUpperHalf`（三文件对 `tailChip/TailChip/tailCounts/chipsHolder/hotCursor/行尾热门词/行尾空位/行尾 chip` 0 命中；`buildKeyboard` 内无 `hotKeywords` / `Widgets.chip` / `.chip(`；行宽 WRAP_CONTENT + 容器 `Gravity.CENTER_HORIZONTAL` + `QwertyLayout` 引用 + 无旧键盘尺寸常量；上半屏恰两处热门词渲染、热门搜索标题仅 1 次、键盘构建之前与结果行之后不引用 `hotKeywords`）；既有键盘布局 / 方向键 / 输入缓冲 / BACK / `hsr`·`hongshaorou`·`hongshao`·`mala`·`Mojito`·`bstd` 命中排序 / 小标 / 多词 AND 全绿；
- `UiComplianceTest`：`searchPageNoLegacyInputsAndNoIngredientEntry` 改为「无 tailChip/TailChip/tailCounts/chipsHolder + 容器水平居中 + QwertyLayout 引用」（删除原「行尾热门词限宽 96 / 按列对齐」断言）；版本断言改 `versionCode = 13` / `0.3.1`；
- `PackNetworkTest`：UA → `HowToCookTV/0.3.1`；合计 **188 条全绿**（0 failures / 0 errors）；主代码既有 4 条警告不变、新增 0。

### 4. 构建 / 归档 / 核对（`versionCode=13` / `versionName="0.3.1"`）

- `:app:testDebugUnitTest`（188）+ `:app:assembleDebug` + `:app:assembleRelease` 全过（离线 / no-daemon / in-process）。
- **`HowToCookTV_v0.3.1-release.apk`**：**34,790,336 B**，SHA-256 `eaf5b1b58156898ab904a374313537d667ff45f3faa45f64366d560c0102749e`
  - `aapt2`：vc13 / 0.3.1；签名 `07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7`；release manifest 无 `usesCleartextTraffic`；权限 INTERNET / ACCESS_NETWORK_STATE / REQUEST_INSTALL_PACKAGES；FileProvider `com.yexingyu.howtocook.tv.fileprovider`（`grantUriPermissions=true`）保留；BuildConfig `PACK_MANIFEST_URL=…/releases/download/menu-packs/pack-manifest.json`、`APP_UPDATE_MANIFEST_URL=…/releases/latest/download/update.json`；
  - dex：`HowToCookTV/0.3.1` 1、`releases/latest/download/update.json` 1、`releases/download/menu-packs/pack-manifest.json` 1、`releases/latest/download/pack-manifest` 0、`HowToCookAppUpdate` 1、`QwertyLayout` 3、`tailChip` 0、`buildTailChip` 0、`10.192.` 0、`kuaishou/Kuaishou/dongpiandi/Lantern/testkitchen` 0；
- **`HowToCookTV_v0.3.1-debug.apk`**：**36,234,101 B**，SHA-256 `0b00f7c79033e51861fe1d11950467c6183e5a5c41545b4151366b397701701c`（vc13 / 0.3.1；debug cleartext 保留）。
- 数据未动：v0.3.1 与 v0.3.0 release 包 **754 个 app assets 逐字节相同**（recipes `8bd150ae…`、attribution `32c564df…`、menu-pack `d2823b01…` v4、search-index `053bf86c…`、tips `674e8d9a…`、placeholder `eec55bc3…`；covers 748 = 374 card + 374 full）；debug / release assets 一致；测试菜关键字 0；
- `02-apks` 的 v0.3.0 归档未动：release `aa536be7…57c7`（34,790,457 B）、debug `001f34b2…cf33f`；未改 `update.json` 与 Release（协调者发布；v0.3.1 发布时 `update.json` 的 size/sha256 用 `34790336` / `eaf5b1b5…749e`）。

### 5. 未解决 / 待验证

1. **未上机**（按约定不操作盒子）：键盘「阶梯对称式」居中置底在 1920×1080 主盒上的实际观感（四行左右留白、上下两区比例、焦点环在首行/末行/最左/最右与 1.05× 放大不被裁切、功能行居中）待 W5 主盒截图复验；
2. 未 git（推送由协调者）；`update.json` / Release 由协调者发布（v0.3.1 真值：34,790,336 B / `eaf5b1b58156898ab904a374313537d667ff45f3faa45f64366d560c0102749e`）；数据 / 封面 / 其他功能未改。

---

## v0.3.0 App 自更新「检查应用更新」（WP1.8–10，同名重建，versionCode 仍 12）

> 依据：`release-plan-v030.md` §1.7（签名与 update.json）与 WP1 8–10。只读参考团队旧更新实现（KuaishouTV updater）后**自写自有命名**
> `AppUpdate*` / `HowToCookAppUpdate`（工程内 `kuaishou|快手|lantern|dongpiandi` grep 0 命中，`AppUpdateTest` 固化）。
> 与菜单数据包更新完全分离：菜单 = 固定 tag `menu-packs` 的 `pack-manifest.json`（日志 tag `HowToCookPack`）；
> App = `releases/latest/download/update.json`（日志 tag `HowToCookAppUpdate`）。
> **未 git、未操作盒子；测试夹具不进 assets。**

### 1. 清单（`data/AppUpdate.kt` `AppUpdateConfig` / `AppUpdateRules`）

- 地址：`https://github.com/yexingyu0319/howtocook-tv/releases/latest/download/update.json`（`AppUpdateConfig.DEFAULT_MANIFEST_URL`）；
  `app/build.gradle.kts` 新增 `APP_UPDATE_MANIFEST_URL`（默认即该地址；`-Phowtocook.updateManifestUrl=...` 可覆盖，仅测试包）；
  运行期可改 `AppUpdateConfig.manifestUrl` / `resetManifestUrl()`。
- 六字段严格校验（`Json.parseToJsonElement` 手工逐字段，类型不符即拒，额外未知字段忽略）：
  - `schemaVersion`：JSON 整数且 == 1（字符串 `"1"` / 2 / 缺失 → 「schemaVersion 不受支持 / 缺失」）；
  - `versionCode`：JSON 正整数（0 / 负 / 字符串 / 小数 → 拒绝）；`versionCode > 当前 vc(12)` → `Available`，否则 `UpToDate`；
  - `versionName`：1–32 位 `A-Za-z0-9._+-`；
  - `apkUrl`：必须 `https://github.com/yexingyu0319/howtocook-tv/releases/download/<tag>/<file>.apk`（tag `[A-Za-z0-9][A-Za-z0-9._-]*`、文件名 `<name>.apk`，无 query/fragment/空白/控制字符/`..`）；
  - `sha256`：64 位**小写**十六进制（大写 / 63/65 位 / 非 hex / 非字符串 → 拒绝）；
  - `size`：JSON 整数，5 MB ≤ size ≤ 150 MB（真值字节；0/负/字符串/越界 → 拒绝）。
- 错误文案：清单非法 → `Failed("应用更新清单无效：<字段原因>")`；HTTP 404 → `Failed("尚未发布应用更新清单（HTTP 404）")`；超时/DNS/连接/TLS → `Failed("网络请求失败（…）")`（复用 `PackNetworkErrors.shortReason` 归类）；结果文案 `summaryText`：`已是最新（当前 v0.3.0）` / `发现新版本 vX.Y.Z（当前 0.3.0）`。

### 2. 镜像 / 4 段并行 / 低速换线路

- `AppUpdateMirrors`：与 `PackMirrors` 同组（`gh-proxy.com` → `ghproxy.net` → `ghfast.top`，前缀式 `前缀 + 原地址`）；
  `manifestCandidates` = 原地址优先 → 三条镜像（非 GitHub 地址只原地址）；`apkCandidates` = **镜像优先** → 原地址兜底。
- `AppUpdateCoordinator`（纯 JVM，注入 fetch/now）：清单逐条尝试，连接 6s / 读取 12s，**总预算 25s**（按剩余预算收缩超时，剩余 < 500ms 跳过剩余线路）；每次失败写日志（URL + 异常链），最终失败写汇总（原因、主地址、已试线路数）；清单内容非法直接返回（不逐条重试）。
- `AppUpdateDownloadCoordinator`（纯 JVM，注入单线路下载器）：**同一时刻只用一条线路**；该线路失败 / 低速 → 删半成品 → 换下一条镜像**从头重下**；全部失败 → `下载失败（原因）`；取消（`CancellationException`）直接上抛、不换线路。
- `AppUpdateDownloadPlan`：`size ≥ 4 MB` 切 4 段（`chunk = ceil(size/4)`，闭区间连续无重叠；如 34,234,303 → `0-8558575` / `8558576-17117151` / `17117152-25675727` / `25675728-34234302`）；`< 4 MB` 单段；`Range: bytes=<start>-<end>`。
- `AppUpdatePolicy`：低速 = 已跑 ≥6s 且平均速度 < 120 KB/s（`downloaded*1000/elapsed < 122880`）且距终点 > 512 KB；`speedKbPerSec` / `percent` / `nextCandidate`。
- `data/AppUpdateDownloader.kt`（Android，JDK `HttpURLConnection`，无新依赖）：4 段并行（每段独立 `.partN` 文件 → 按序合并为 `howtocooktv-<vc>.apk`）；进度回调 ~200ms 节流（已下 / 总 / KB/s）；低速看门狗每 250ms 检查并断开连接（`LOW_SPEED`）；HTTP 200 忽略 Range → `RANGE_UNSUPPORTED` 换线路；分块长度/大小不符 → `INCOMPLETE`；`AppUpdateDownloadSession.cancel()` 立即断开连接并标记取消（`CancellationException`），`onDestroy` 时取消进行中的下载。

### 3. 安装前校验 / 安装跳转

- `AppUpdateVerifyRules`（纯）：`checkFile`（size 必须等于清单真值；sha256 一致）；`checkIdentity`：包名 == 已安装应用、安装包 versionCode == 清单且 > 当前、`minSdk ≤ 设备 SDK`、签名非空且包含团队证书 `07d651dfa63af6685b515fd1ac8a048a0d80b39d67328bfa03ed9d9696e62fc7` 且与当前应用签名一致。
- `data/AppUpdateVerifier.kt`：`getPackageInfo` / `getPackageArchiveInfo`（API 28+ `GET_SIGNING_CERTIFICATES`，26–27 回退 `GET_SIGNATURES`）→ `ApkIdentity` → 规则比对；失败给明确中文原因。
- `data/AppUpdateInstaller.kt`：`FileProvider`（`androidx.core.content.FileProvider`，authority `${applicationId}.fileprovider` = `com.yexingyu.howtocook.tv.fileprovider`，`res/xml/app_update_paths.xml` 仅 `<cache-path name="app_updates" path="app-updates/">`）→ 未授权 `canRequestPackageInstalls()` → `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES`（返回 `NeedPermission`，设置页提示后跳系统页，授权回来点「重试」）→ 已授权 `ACTION_VIEW` + MIME `application/vnd.android.package-archive` + `FLAG_GRANT_READ_URI_PERMISSION | FLAG_ACTIVITY_NEW_TASK`（无 Activity 受理时退回 `ACTION_INSTALL_PACKAGE`）。
- `AndroidManifest.xml`：新增 `REQUEST_INSTALL_PACKAGES` 与 FileProvider（`exported=false` + `grantUriPermissions=true` + meta-data `android.support.FILE_PROVIDER_PATHS=@xml/app_update_paths`）。
- `AppUpdateClient.kt`（root）：`currentVersionLabel()` = `v0.3.0 (12)`；`check()` / `download(manifest, onProgress)`（下载到 `cacheDir/app-updates/howtocooktv-<vc>.apk`，先清旧包）/ `cancelDownload()` / `verify(file, manifest)` / `install(file)` / `openUnknownSourcesSettings()`；`HowToCookApplication.appUpdateClient`。

### 4. 设置页「更新」组（保留 W4 5 分组与焦点顺序）

- 新增两行：`应用版本` → `v0.3.0 (12)`；`应用更新` → 状态（`尚未检查` / `正在检查应用更新…` / `已是最新（当前 v0.3.0）` / `发现新版本 vX.Y.Z（当前 0.3.0）` / 失败原因 / `正在下载 43% · 1234 KB/s` / `正在校验安装包…` / `已校验并调起系统安装器（gh-proxy.com 线路）· 安装完成后重新打开应用` / `需要允许「安装未知应用」后重试` / `已取消下载` / `已推迟 vX.Y.Z 的更新提示`）。
- 按钮行：spinner + `[检查应用更新]`（进行中禁用 + `正在检查…` / `正在下载…` / `正在校验…`；失败变 `重试`）+ 下载中显示 `[取消下载]` 并自动聚焦。
- 确认弹窗：`发现新版本 vX.Y.Z（当前 0.3.0）` + `[更新] [稍后]`；更新流程：确认 → 下载（百分比 + 速度 + 取消）→ 校验 → 安装跳转 / 未知来源授权页 → Toast 提示。
- 与菜单数据包更新各用独立状态变量（`app*` vs `busyStatus/busyButtonLabel/updateFailed`）；初始焦点仍是 `检查菜单更新`；焦点链：返回 ↓ → 检查菜单更新 ↓ → 检查应用更新（下载中 `↔ 取消下载`，`取消下载` ↓ 同下一项）↓ → 回滚（如有）→ 清空最近 → 清空收藏。
- 离线 / 无网：检查返回「网络请求失败（域名解析失败 / 无法连接服务器 …）」写状态行 + Toast，不崩；下载中线路全失败给 `下载失败（…）` 并可重试。

### 5. 单测（168 → 185 条全绿）

- 新增 `data/AppUpdateTest` **17 条**：配置常量与 URL 覆盖；合法清单 Available / 同旧版本 UpToDate / 额外字段忽略；坏 schema（2 / 缺失 / 字符串）与非 JSON；坏 versionCode（空 / 0 / 负 / 字符串 / 小数）与 versionName（空 / 空格 / 中文 / 超长 / 非字符串）；apkUrl 12 种越界（http / 他仓 / 他主 / query / fragment / 非 apk / 多级路径 / `..` / 空 tag / 非 GitHub）与合法样例；sha256（空 / 63 / 65 / 大写 / 非 hex / 非字符串）与 size（空 / 字符串 / 0 / 负 / 5MB-1 / 150MB+1 / 小数）+ 边界 5MB / 150MB 合法；镜像派生与顺序（清单原地址优先、APK 镜像优先、非 GitHub 只原地址、线路名）；4 段规划（连续/无重叠/和==size/`Range` 头/阈值 4MB/单段/0 与负）；低速策略（6s 窗、120KB/s 边界 737,280 vs 737,279、512KB 终段保护、速度/百分比/下一线路）；检查协调器镜像回退（超时 6000/12000）、全 404 文案 + 4 条线路日志 + 汇总、超时/DNS 归类、非法清单不重试、25s 预算收缩（6000/12000 → 5000/5000 → 跳过）；下载协调器低速换镜像成功（gh-proxy → ghproxy.net，日志含「切换下一条线路从头重下」）、全失败 `下载失败（HTTP 404）` 且试满 4 条不留半成品、取消不换线路；校验规则（size / SHA-256 / 包名 / 版本号与清单不一致 / 不高于当前 / minSdk / 无签名 / 证书不受信任 / 与当前应用不一致 / 全部通过）；Manifest/BuildConfig/provider_paths/品牌词 0 命中/设置页双入口区分。
- 合计 **185 条全绿**（0 failures / 0 errors）；主代码仅既有 4 条警告（新增 0；`ACTION_INSTALL_PACKAGE` 的 API 35 弃用已 `@Suppress("DEPRECATION")`）。

### 6. 构建与归档（versionCode 12 / 0.3.0 不变）

- `:app:testDebugUnitTest`（185）+ `:app:assembleDebug` + `:app:assembleRelease` 全过（离线 / no-daemon / in-process）。
- 覆盖归档（`02-apks/`）：
  - **`HowToCookTV_v0.3.0-release.apk`**：**34,268,876 B**，SHA-256 `bac7afe1e2a028cf651502baed5da36c687b3054d4af50cb6214c354b8adc105`
    （vc12 / 0.3.0；签名 `07d651df…62fc7`；apksigner verify 通过；release manifest 无 `usesCleartextTraffic`；权限 = INTERNET / ACCESS_NETWORK_STATE / **REQUEST_INSTALL_PACKAGES**（+ androidx 动态接收器权限）；
    `FileProvider` authority `com.yexingyu.howtocook.tv.fileprovider`、`grantUriPermissions=true`、meta-data `android.support.FILE_PROVIDER_PATHS` → `xml/app_update_paths`（release 资源优化重命名 `res/Tm.xml`，内容 `cache-path name=app_updates path=app-updates/`）；
    dex：`releases/latest/download/update.json` 1、`releases/download/menu-packs/pack-manifest.json` 1、`releases/latest/download/pack-manifest` **0**、`HowToCookAppUpdate` 1、`app_update_paths` 1、`.fileprovider` 1、`AppUpdateVerifyRules` 3、`HowToCookTV/0.3.0` 1、`10.192.` **0**、`kuaishou/Kuaishou/dongpiandi/Lantern/testkitchen` **0**）；
  - **`HowToCookTV_v0.3.0-debug.apk`**：**36,150,132 B**，SHA-256 `cecb4585f19edfc415e0f15eab4332e35270af83fcdb4445a2aa410ba29259f6`（vc12/0.3.0；debug cleartext 保留；`res/xml/app_update_paths.xml` 原路径存在，内容同上）。
- BuildConfig（debug & release）：`VERSION_CODE=12` / `VERSION_NAME="0.3.0"` / `PACK_MANIFEST_URL=…/releases/download/menu-packs/pack-manifest.json` / `APP_UPDATE_MANIFEST_URL=…/releases/latest/download/update.json`（无内网 IP）。
- 数据未动：`recipes.json` `7b650fe7…c611`、`attribution.json` `f35ea086…`、`menu-pack.json` `206d53d7…`（v3 / 374）、`search-index.json` `053bf86c…`；covers 748 文件与 0.2.9 逐字节相同；debug/release 的 754 个 app assets 完全一致；APK assets 测试菜关键字 0 命中。

### 7. 未解决 / 待验证

1. **真机自更新未实测**（按约定不操作盒子）：旧版（同包名同签名，如 0.2.8/0.3.0 前构建）→ 设置页「检查应用更新」→ 下载（4 段并行 + 速度）→ 校验 → 安装跳转 → 重开 `versionName=0.3.0`；「安装未知应用」授权页跳转与授权后重试；低速（<120 KB/s 6 秒）换镜像与镜像线路可达性（`gh-proxy.com` / `ghproxy.net` / `ghfast.top` 本机 PC 实测 gh-proxy 可达、ghfast 不通）。待 W5 主盒复验。
2. **`update.json` 与 `v0.3.0` Release 未发布**（W1 负责）：`update.json` 的 `size`/`sha256` 必须与最终 `HowToCookTV_v0.3.0-release.apk` 真值一致（`versionCode=12`、`versionName="0.3.0"`、`apkUrl=…/releases/download/v0.3.0/<file>.apk`）；`/releases/latest` 必须指向 `v0.3.0`，`menu-packs` Release 必须 `make_latest=false`。
3. **未做自动安装后重启**：安装完成后由系统安装器接管，App 不自动重启（提示用户重新打开应用）；如需自动化可用 `Intent.ACTION_PACKAGE_REPLACED` 广播（未接）。
4. 其余同 v0.3.0 一节（外部 `menu-pack.zip` 未重打、`export.py` 未改、换图未做、源数据瑕疵）。

## v0.4.0-dev Worker B（UI）：搜索页「结果 / 候选与键盘重合」修复（versionCode 14 / 0.4.0-dev 开发包）

> 操作者反馈：搜索结果多于一屏（如 `hongshao` 11 道）时结果行与键盘重合；顶部「候选：……」摘要行与结果列表重复。
> 只改 UI 侧（`SearchActivity.kt` + `ui/UiComplianceTest.kt` + `app/build.gradle.kts` 版本号 + 文档）；**不动** `data/`、`logic/` 与 GenTV 面板 / 深链文件（HowToCookHomeContentService / PanelCoverProvider / PanelSnapshot / HomePanelSnapshotBuilder / DeepLinks / PanelProtocol 等）。按 §0：不做 QA / gatekeeper / 双盒，不出 release，不 git、不操作盒子。

1. **根因**：`FocusableScrollView` 全局默认 `clipChildren=false`（详情 / 做饭页靠它让焦点放大不被裁），搜索页 `resultsScroll` 又 `clipToPadding=false` → 结果行超出一屏后画到自身 bounds 之外压到下方键盘上（聚焦行 `translationZ=2` 还盖在键帽 `1` 之上）；顶部 `candidateText`（「候选：红烧鱼 · 简易红烧肉 · …」）与结果列表重复，还挤占结果区高度。
2. **结果区与键盘硬隔离**：`resultsScroll` **仅本页** `clipChildren = true` + `clipToPadding = true`（`FocusableScrollView` 全局默认 false 保持不变，详情 / 做饭页焦点放大不受影响）；结果区底部内边距 `RESULT_BOTTOM_GAP_DP = 14` 设计 dp（12–16 区间）→ 最后一条结果与键盘之间留白。
3. **键盘停靠区**：新增 `keyboardDock`（`wrap_content` 贴底、通栏）：不透明底色 `bg_sunken` + 顶部 1 设计 dp `outline` 细分隔线，`keyboardPanel`（26 键 QWERTY，只含按键）包在其中 → 视觉彻底分层。
4. **纵向三段**：顶栏（固定，`SAFE_TOP_DP` 27 + 高 30）→ 结果 / 热门区（`weight=1`，左右 `SAFE_SIDE_DP` 48）→ 键盘停靠区（`wrap_content`）。结果区可用高度比 0.3.1 多约 20 设计 dp（约 4.4 行可见）；焦点下移只滚结果区，末条结果停在键盘上方。
5. **删除顶部候选摘要行**：删 `candidateText` 与 `buildCandidateLine()`（无输入时的用法提示由热门搜索区的 tip 承担）；右上角保留「命中 N 道」；结果行继续标注「首字母 / 全拼 / 精确 / 菜名 / 别名 / 原料 / 厨具 / 标签」。
6. **保留 0.3.1**：热门搜索只在未输入时于上半屏出现一次、键盘区无 tail chips、26 键 10/9/7 阶梯居中置底、功能行居中、无 T9 / 无常用食材、焦点链路（键盘↑→结果 / 热门、结果↓→键盘、BACK 结果→键盘→退出）、删除 / 清空 / 空格。
7. **单测与构建**：`UiComplianceTest` 搜索页断言改为「无候选摘要行（无 `candidateText` / `buildCandidateLine` / `候选：`）+ 保留「命中 N 道」与 `SearchQueries.matchLabel`」，新增 `searchResultAreaClipIsolatedFromKeyboard`（本页 `clipChildren/clipToPadding = true`、底部留白 12–16、停靠区不透明底 + 分隔线、全局 `FocusableScrollView` 默认仍 false），版本断言改 `versionCode = 14` / `versionName = "0.4.0-dev"`。离线 `:app:testDebugUnitTest` **215 条全绿**（0 failures / 0 errors / 0 skipped，含 Worker A 并行新增的 `TableComboPickerTest` 8 / `TipOfDayTest` 5 等），`:app:assembleDebug` 通过（日志 `build-logs/workerB-v040-test-debug.log`）。
8. **交付 APK**（覆盖旧 dev 包；`02-apks` 里已发布 v0.3.x 归档未动）：`02-apks/HowToCookTV_v0.4.0-dev-debug.apk`，**36,320,435 B**，SHA-256 `6341da6794f24d3b888f5aa40a2ecc4a1af267dca0f977c7a9bb82f7c3bc26a9`；`aapt2 dump badging` → `versionCode='14' versionName='0.4.0-dev'`；`classes5.dex` 含 `RESULT_BOTTOM_GAP_DP` / `keyboardDock`、不含 `candidateText` / `buildCandidateLine`。
9. **待操作者手测**（未上机，按约定不操作盒子）：① 空输入时热门搜索只出现一处、键盘不盖上方；② 输入 `hongshao`（11 条）可上下滚动、最后一条完整停在键盘上方、无重合 / 不闪 / 不截断；③ 输入 `hsr` / `hongshaorou` 的命中数与标签（首字母 / 精确）。
10. **未动**：`data/PackNetwork.kt` 的 `USER_AGENT` 仍为 `HowToCookTV/0.3.1`（data 层常量，本任务只改 UI 侧）；正式 0.4.0 版本号 / release / update.json 之后再说。

## v0.4.0-dev Worker B · 任务 B1：首页按 01-home 落地（+ 先重打含逻辑层的 dev APK）

> 范围：UI 侧独占（`MainActivity` / 新 `TipActivity` / `ui/**` / `res/values/colors.xml` / `AndroidManifest.xml` / 分类页 `CatalogActivity` 入口参数）；**不动** `data/`、`logic/` 逻辑与 GenTV 面板 / 深链文件；不改 374 道菜与 374 张封面；不 git、不操作盒子、不跑 QA/gatekeeper/双盒。

### 0. 步骤 0：先重打一次含 Worker A 逻辑层的 dev APK

- 离线 `:app:testDebugUnitTest` **222 条全绿**（0 failures / 0 errors）+ `:app:assembleDebug` 通过（日志 `build-logs/workerB-b0-rebuild.log`）。
- 覆盖归档：`02-apks/HowToCookTV_v0.4.0-dev-debug.apk`（vc14 / 0.4.0-dev）**36,467,099 B**，SHA-256 `57570e13faedfdf790569d36c9762a9bfd6a49eb2e4238ebb08f480f1be137c0`（含 Worker A 的 tonightMenu / TableComboPicker / TipOfDay / AIR_FRYER / CookSpeech / PanelLeadPicker），供操作者先手测「搜索重合修复 + 逻辑层」。该包随后被 B1 的包覆盖（见下）。

### 1. 首页（01-home.png / 方案 §2）

1. **顶栏（固定不滚）**：`HowToCook TV` + 本机时间＋问候（`HH:mm · 早饭/午饭/晚饭/夜宵时间`，5–9 / 10–13 / 14–20 / 其余，纯函数 `HomeContent.greeting/clockLine`）+ 右侧搜索入口「搜索菜名 / 首字母」（放大镜 + ring 外环）+ `● 离线 · 374 道`（绿点 + 文案）。顶栏总高 = `SAFE_TOP_DP 27 + 28 = 55`，不透明 bg 盖在滚动内容之上。
2. **左侧栏**：推荐（active，左侧 1.5 设计 dp 暖橙指示条）/ 分类 / 收藏 / 最近 / 搜索 + 底部设置；沿用图标 + 标签样式，按效果图改用 0.4.0 圆角 / 底色；左缘仍在 82px 安全线内。
3. **第一行**：左 Hero「今晚吃什么」（`TonightPicker`：kicker + 菜名 32 设计 sp + `RecipeMeta.metaLine`（`约 X 分钟 · 难度 ★★★★ · 约 N 大卡（估算）`）+ 2 行简介（`maxLines=2` 省略，`text_desc` #D8C6B5，不再铺到图上）+ 199×142 成品图右侧 + `▶ 开始做饭` / `换一道`；「换一道」不改一桌菜）＋ 右「一桌菜」卡（`TableComboPicker.pick(recipes, excludeUid=当前 Hero, previous=上次搭配)`，3 张封面 + 菜名 + `荤 · 40 分钟` + 底注 `1 荤 · 1 素 · 1 汤，今晚不用再纠结` + `换一桌`）。
   - **今晚菜单联动**：`store.tonightMenuUids()` 非空 → 标题 `今晚菜单 · 我选的菜`、显示前 3 道、超出显示 `还有 N 道`、`换一桌` 换成 `清空`（`TvConfirmDialog` 确认 → `store.clearTonightMenu()`）；空 → 自动搭配。每道菜可聚焦，OK 进 `DetailActivity`。
4. **第二行**：左「继续做饭」（`store.inProgressRecents()` 最近 3 条：封面 80dp + 菜名 + `步骤 x / y · p%` + `TvProgressBar` 细进度条；点击 `CookActivity.intent(..., resume=true)`，长按收藏；**无进度整行隐藏**，左区不空占位）＋ 右「今日小技巧」卡（`TipOfDay.pickToday(repo.tips())`：`今日小技巧 · N 分钟` + 标题 2 行 + 摘要 2 行 + `查看技巧 ›` 视觉按钮；整卡可聚焦，点击进 `TipActivity`）。
5. **第三行「按场景找」6 张场景卡**（`HomeContent.scenes()`，纯文字 + 极轻暖光，无橙底）：`30 分钟内` → Catalog `WITHIN_30`；`新手友好` → `BEGINNER`；`空气炸锅` → `AIR_FRYER`；`早餐` → 分类 `breakfast`；`汤与粥` → 分类 `soup`；`一桌菜` → 弹层 `HomeTableDialog`（当前搭配 / 今晚菜单 + 换一桌 / 清空 / 关闭，复用 `TableComboPicker`，不新增频道）。
6. **新 `TipActivity`**（只读技巧阅读页）：`‹ 返回` + 标题 + `今日小技巧 · N 分钟` + 清洗后正文（`ui/TipFormatter`：去 `**` / 反引号 / `[文字](链接)`，表格逐行 `单元格 · 单元格` 去竖线与分隔行，`ul/ol` 成行，`img` 跳过；正文字号 13 设计 sp = 26px、代码 / 表格 12 设计 sp = 24px）；`FocusableScrollView` 可滚；无上下篇；BACK 返回。`AndroidManifest.xml` 已注册。
7. **分类页入口**：`CatalogActivity.intent(context, categoryKey, filter)` 支持初始筛选（`EXTRA_FILTER` → `RecipeFilter.fromKey`）；`AIR_FRYER` 第 6 个 chip 自动出现（6 chip + 「共 N 道」约 400 设计 dp < 内容宽 743，不挤爆；最右 chip → 原地停住、最左 chip ← 回侧栏保持）；无结果沿用空态文案不崩。
8. **公共组件 / token（方案 §1）**：`ui/TvSurfaces`（卡片 / Hero / 小技巧 / 场景卡背景 + 径向暖光）、`ui/TvProgressBar`（细进度条）、`ui/TvComponents` 内联于 MainActivity；`values/colors.xml` 升到 0.4.0 token（bg `#14100D`、surface `#1F1813`、surface_focus `#30231B`、card_line/card_line_soft、text_desc `#D8C6B5`、btn_primary/ghost、pill_bg、progress、dot_ok 等；ring `#FFB37A` 不变）；`ui/RecipeCoverView` 新增可选圆角参数（默认 8 不变）。
9. **焦点链**：顶栏搜索 ↔ Hero（开始做饭 / 换一道）→ 一桌菜（换一桌/清空 + 3 道菜）→ 继续做饭（≤3）→ 今日小技巧 → 按场景找（6 张）；每行最左 ← 回左栏对应导航项；最后一行 ↓ 原地停住；每次渲染后 `wireFocus()` 重新接线；返回首页按 tag 恢复上次焦点（无则回 Hero 主按钮）。
10. **单测**：`HomeContentTest` 新增 10 条（问候 / 时钟、桌子文案、`还有 N 道`、时长格式、菜位标签、6 场景与落点、tip 摘要、19 篇内置 tips 清洗 0 残留、TipFormatter 表格 / 列表 / code、`TableComboPicker` 与首页小标）；`UiComplianceTest` 新增 `homeFollowsV040Design` 并更新顶栏高度 / RAIL 常量 / 空态断言。合计 **233 条全绿**（0 failures / 0 errors / 0 skipped）。
11. **构建与归档**：离线 `:app:testDebugUnitTest --rerun` 233 全绿 + `:app:assembleDebug` 通过（日志 `build-logs/workerB-b1-test-build.log`）。
    - **`02-apks/HowToCookTV_v0.4.0-dev-debug.apk`**（覆盖步骤 0 的包；vc14 / 0.4.0-dev）：**36,671,188 B**，SHA-256 `285894bd5406bd6860af10145d88ec0e8a0f1bf63028f8ec890c57daeb93d30e`；`aapt2` 确认 Manifest 注册 `com.yexingyu.howtocook.tv.TipActivity`；`classes3/5.dex` 含 `HomeContent` / `TipFormatter` / `HomeTableDialog` / `TvProgressBar` / `TvSurfaces` / `TipActivity`。v0.3.x 归档未动。
12. **请操作者重点看**：① 首页整体是否与 01-home 一致（Hero / 一桌菜 / 继续做饭 / 今日小技巧 / 6 场景卡 / 左侧栏 / 顶栏时间问候）；② 一桌菜「换一桌」轮换、点菜进详情；在详情加入今晚菜单（B2 才做按钮，本包暂用 `tonightMenu` 需等 B2 或在已有 tonightMenu 数据时看联动）与 6 个场景卡落点（30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥 / 一桌菜弹层）；③ 焦点走一遍：顶栏搜索 → 开始做饭 → 换一道 → 换一桌 → 3 道菜 → 继续做饭 → 小技巧 → 场景卡，及点「查看技巧 ›」进 TipActivity 阅读。
13. **未做 / 待后续**：详情页「加入今晚菜单 / 来源与许可 / 小技巧」与做饭模式（TTS / 计时环）留给 B2 / B3；首页不显示收藏 / 省时菜行（按 01-home）；`PackNetwork.USER_AGENT` 仍 `HowToCookTV/0.3.1`（data 层未动）；生产盒实机观感待操作者手测。

## v0.4.0-dev · 做饭模式步骤页焦点修正（按操作者反馈）

> 操作者反馈：步骤文字不需要选中框，焦点应落在「开始计时」；右键不应直接下一页。此前给文字加焦点环的第一版做法作废。只改 `CookActivity.kt`，不改其它模块与数据；不 git、不发版。

1. **反馈**：文字区处于焦点时会显示大选中框；而且焦点落在文字区时按右键会直接 `advanceStep`，操作者不接受。
2. **最终调整**：
   - `stepScroll` 设为不可聚焦（`isFocusable=false`），不画任何焦点框；移除其焦点环、按键监听与左右切步逻辑。
   - 进入 / 恢复步骤页时，焦点直接落在主操作：有计时 → 「开始计时」；无计时 → 「下一步」（最后一步为「完成做饭」）。
   - 右键不再切换步骤；步骤切换只通过底部「上一步 / 下一步」按钮。
   - 顶栏 / 底部按钮的上下焦点链路改为指向主操作 / 顶栏；长按 OK 手动计时挂到「下一步 / 完成」上（保留原文字区长按能力）。
3. **验证**：离线 `:app:assembleDebug :app:testDebugUnitTest` 通过，242 tests / 0 failures / 0 errors / 0 skipped。实机（10.192.34.202:5555）：牛排第 15 步（有计时）进入即「开始计时」带焦点环，按右键页面不跳步；红烧鱼第 1 步（无计时）进入即「下一步」带焦点环；文字无选中框；左键可从「开始计时」→「下一步」→「上一步」。
4. **APK**：`02-apks/HowToCookTV_v0.4.0-dev-debug.apk`（覆盖 dev 包），36,671,188 B，SHA-256 `f6f63667c7f59c30501b610ce94264ea57e61ca2b95b3995fac2f4b6a51631f1`；vc14 / 0.4.0-dev。

## v0.4.0 正式发布（2026-12-18）
- 四模块（首页/搜索/详情/做饭模式）体验升级 + 做饭步骤焦点修复（步骤文字不参与焦点，默认焦点落「开始计时」/「下一步」，左右键不再切步）。
- App 更新清单地址与 apkUrl 白名单改为 https://github.com/earthpanda/programmer-cook-custom（menu-packs 数据包地址仍为 yexingyu0319/howtocook-tv 固定 tag menu-packs，不变）。
- versionCode 14 / versionName 0.4.0；release APK sha256 14123d08585e76ba5d09a2e2810cd25f7e498486e73445af290c0cd9ea9f1033（34,837,860 B）。
- 构建脚本移除本机 02-keys 绝对路径回退（签名通过 env HOWTOCOOKTV_KEYSTORE_PROPERTIES / local.properties releaseSigningProperties / 工程根 keystore.properties 解析）。

