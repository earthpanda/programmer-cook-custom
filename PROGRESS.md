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

## v0.5.0-dev 整改① · 删除整套「做饭模式」（versionCode 15 / 0.5.0-dev）

> 任务：直接删掉「开始做饭」整套功能——不再保留逐步做饭模式、开始做饭入口、继续做饭、做饭进度、计时/语音等依赖做饭模式的入口和页面；菜谱只保留原料和操作步骤，在详情页直接、完整、清晰展示，让用户一眼看完；清理死代码 / 无入口页面，确保没有空按钮、死链接或首页残留入口。
> 只改代码 / 资源 / 测试 / 文档；不动 374 菜谱 / 封面 / 内置包 v4 / `attribution.json`，不动 `update.json` / Release / 签名 key / `PACK_MANIFEST_URL` / `APP_UPDATE_MANIFEST_URL`；不做视觉改版（Worker R 方案待确认）；未 git commit / push、未操作盒子。

### 1. 删除清单（文件 / 类 / 入口）

- **整文件删除**（main）：`CookActivity.kt`（整套做饭模式：备料页 / 一屏一步 / 完成页 / 退出确认 / 屏幕常亮 / 进度持久化）、`logic/CookSpeech.kt`（语音朗读 TTS 与 `CookSpeechPolicy`）、`ui/TvTimerRingView.kt`（计时环）、`ui/TvProgressBar.kt`（只被首页「继续做饭」卡用）、`logic/CookingSteps.kt`（仅保留详情页需要的部分，见下）；资源 `res/drawable/ic_timer.xml`、`res/values/styles.xml` 的 `TextAppearance.HowToCook.CookStep` / `CookStepLong`。
- **整文件删除**（test）：`logic/CookSpeechTest.kt`、`logic/CookingStepsTest.kt`（改为 `logic/StepCopyTest.kt` 3 条：`sectionHeading` 规则 + 全量 374 道全局编号 / 阶段标题）。
- **`AndroidManifest.xml`**：删除 `<activity android:name=".CookActivity" …>` 注册。
- **保留并精简**：新增 `logic/StepCopy.kt` —— 只保留 `StepCopy.sectionHeading(sectionIndex, sectionCount, title)`（多阶段 `阶段 S · 标题` / 单阶段只显示标题 / 无标题 null，供 `DetailSections` 详情页操作步骤分组使用）。`CookStep`、`CookingSteps.build/summary`、`CookingTimers`、`StepCopy.stepTag/sectionLine/resumeToast/sectionProgress` 全部随做饭模式删除。`StepHighlighter` / `StepSpans` 保留（详情页步骤清洗与关键词高亮仍用）。
- **首页 `MainActivity`**：Hero 主按钮 `heroStartBtn`「▶ 开始做饭」→ `heroDetailBtn`「查看做法」（`openDetail(recipe)` 进详情，默认焦点 / 焦点链同步改名）；删除 `continueViews`、`buildContinueSection`、`MAX_CONTINUE_CARDS`、`store.inProgressRecents()` 读取、`toggleFavorite`（仅进度卡长按用）；`renderRow2()` 只保留「今日小技巧」卡（贴右、左侧留空占位）；`wireFocus()` 去进度卡节点（一桌菜 ↓ / 场景卡 ↑ 直接连「今日小技巧」）；提示条 `OK` 文案「打开 · 查看做法」；KDoc 同步。
- **详情页 `DetailActivity` / `DetailContent`**：删除 `startBtn`（「▶ 开始做饭」）与 `DetailContent.START_LABEL`；`加入今晚菜单` 由 ghost 升为**主按钮 + 默认焦点**（`Widgets.primaryPill`，功能性替换，视觉 token 未改）；焦点链 / 初始焦点 / 提示条（`OK` → 「加入今晚菜单 · 收藏」）同步。**操作步骤全量展示已核对无截断 / 折叠**：`DetailSections.rightColumn` 对 `recipe.steps.flat` 全量渲染（阶段标题 + 全局编号 `${index + 1}.` + 清洗后正文，无 maxLines 限制），左栏原料 / 工具 / 计算 / 小技巧 + 右栏操作步骤 / 附加内容两栏各自 `FocusableScrollView` 可滚动。
- **`UserState` / `UserStore`**：删除 `RecentEntry.stepIndex / stepTotal / percent / hasProgress / stepNumber`、`UserSettings`（`keepScreenOn` / `speakEnabled`）与 `UserState.settings`；删除 `UserStore.updateProgress / clearProgress / inProgressRecents / progressOf / keepScreenOn / setKeepScreenOn / speakEnabled / setSpeakEnabled`；`HowToCookJson` 已开 `ignoreUnknownKeys = true`，旧 JSON 的 `stepIndex / stepTotal / percent / settings.speakEnabled / settings.keepScreenOn` 反序列化静默忽略、不崩，再次落盘不再写旧字段。`schemaVersion` / `favorites` / `recents` / `tonightMenu` 不变。
- **最近观看 `CollectionActivity`**：最近卡副信息只留 `看过 · 相对时间`（去掉步骤进度 / 百分比分支与 `progressPercent`）；空态副文案改「打开任意菜谱详情，这里会记下观看记录」；清空最近确认文案去掉「（包括做饭进度）」。`CardSubtitle` 去掉 `progressPercent`，`RecipeCardView.bind` 去掉 `progressPercent` 参数，`RecipeCoverView` 删除进度叠层 `ProgressOverlayView` / `setProgress`。
- **设置页 `SettingsActivity`**：清空最近观看确认文案去掉「与其中的做饭进度」；无做饭 / 语音相关设置项（设置项原本就没有语音开关，无需删 UI）。
- **`RecipeMeta`**：删除 `formatDuration`（只被做饭完成页「用时」用）；`RecipeMetaTest.durationFormat` 用例一并删除。
- **深链 / 路由**：`DeepLinkRoute.Continue` / `DeepLinkRoute.Cook` 与 `DeepLinks.ACTION_CONTINUE` / `cookAction` 在解析层保留兼容（不崩）；`MainActivity.applyRoute` —— `Continue` → 留在首页并聚焦 Hero「查看做法」；`Cook(id)` → 进对应菜谱详情页（id 不存在 → 留首页）。
- **GHCP 九卡（`PanelSnapshot.kt` / `HomePanelSnapshotBuilder.kt`）**：第 3 张叠卡由「继续做饭」换成 **「早餐」分类卡**：`id = "breakfast"`、`title = "早餐"`、`subtitle = "元气开场 · N 道"`（真实计数：`repo.categories()` 的 breakfast count，无数据兜底 `元气开场`）、`image` = 早餐代表菜封面（手抓饼优先 → 早餐首个有封面菜 → 兜底封面）、`actionId = "howtocooktv://category/breakfast"`、`showCaption = true`（沿用原叠卡槽位与样式，不进 `group`，九卡 1/2/3/3 布局不变）；`PanelInputs.continueDish/continueStep/continueTotal/continuePercent` 换成 `breakfastCount/breakfastCoverUri`；lead（今晚吃什么）、今日推荐、分类（荤 / 素 / 汤与粥）、快捷（全部菜谱 / 我的收藏 / 最近观看）不变；`protocolMajor=1`、只做协议校验不做 UID 校验、快照 ≤ 65,536 B、ttl 60 不变。

### 2. grep 复检（整改后）

- `app/src/main`（java + res + `AndroidManifest.xml`）对 `CookActivity|开始做饭|继续做饭|计时|语音朗读|CookSpeech|TvTimerRingView|cookingProgress` → **0 命中**（KDoc / 注释一并改写为「旧逐步引导模式 / 进度行 / 时间圆环 / 语音播报 / 分钟数解析」）。
- `README.md` 同规则 → **0 命中**（相关章节改写并新增 0.5.0-dev 小节）。
- `PROGRESS.md` → 仅历史小节 + 本节删除清单保留旧名（代码 / 可见文案 0 残留；assets 里 `tips.json` 的「计时」属原始菜谱技巧数据，按约定不动）。
- 护栏单测固化：`UiComplianceTest.cookingModeFullyRemovedFromMain`（4 个已删文件不存在 / Manifest 不注册 / 关键词主代码 + 资源 0 命中 / 首页无进度行 / 详情主按钮「加入今晚菜单」/ 详情仍全量渲染步骤 / 深链解析兼容 / 九卡早餐卡）。

### 3. 单测与构建

- 删除 `CookSpeechTest`、`CookingStepsTest`；新增 `StepCopyTest`（3 条）；`UiComplianceTest` 10 → **11 条**（删 3 处旧做饭断言、改 首页焦点链 / 版本 vc15 + 0.5.0-dev、新增做饭模式删除护栏）；`PanelSnapshotTest` 第 3 卡断言改早餐（richInputs 用 `breakfastCount = 25`，兜底 `元气开场`）；`UserStoreTest` 改 **12 条**（删进度 / keepScreenOn / speakEnabled 用例，旧 JSON 带已删字段仍可读 + 落盘不写旧字段）；`DeepLinksTest` 增早餐分类 + 旧 `continue`/`cook` 兼容断言；`RecipeMetaTest` 删 `durationFormat`。
- 离线 `:app:testDebugUnitTest` → **227 条全绿**（0 failures / 0 errors / 0 skipped），日志 `build-logs/workerC-v050-test-debug.log`。
- 离线 `:app:assembleDebug` → 通过，日志 `build-logs/workerC-v050-assembleDebug.log`。

### 4. 版本与交付

- `app/build.gradle.kts`：`versionCode = 15` / `versionName = "0.5.0-dev"`（`PACK_MANIFEST_URL` / `APP_UPDATE_MANIFEST_URL` 未动；`PackNetwork.USER_AGENT` 保持 `HowToCookTV/0.3.1`，data 层本轮未动）。
- debug APK 归档：`C:\ks02\github-apk-sources\02-apks\HowToCookTV_v0.5.0-dev-debug.apk`，**36,252,047 B**，SHA-256 `8b8d61ac2cf2f44c1bd8aa2531721e477a30c072a766da886735792e1d26c95d`；`HowToCookTV_v0.4.0-dev-debug.apk` / `HowToCookTV_v0.4.0-release.apk` 未动。

### 5. 遗留 / 待后续

1. 视觉改版（Worker R 方案）待操作者确认后实施；详情页主按钮由「加入今晚菜单」担任属功能性替换，其余视觉 token 未改。
2. 上机 / 主盒复验按约定本轮不操作盒子：首页 Hero 主按钮「查看做法」、第二行仅小技巧卡、详情页两栏全量阅读、GHCP 面板第 3 卡「早餐」点击落早餐分类页待实测。
3. 旧 `howtocooktv://continue` / `cook?id=` 深链已改为落首页 / 详情页；面板不再下发旧 actionId。

## v0.5.0-dev 整改①（续）· 按 `v050-lean-redesign.md` brief 收敛（versionCode 15 / 0.5.0-dev）

> 协调者转达操作者确认的统一约束（brief：`C:\Users\yexingyu\Desktop\HowToCook\collab\run_ac674e8d8ebd\specs\v050-lean-redesign.md`），在上节删做饭模式基础上「一并做」：首页三区 / 场景删一桌菜 / 详情只原料+步骤 / 左栏紧凑胶囊 / grep 含「常亮」零残留。
> 只改代码 / 资源 / 测试 / 文档；仍不动 374 菜谱 / 封面 / 许可 / 数据包 / 更新链路、不动 `update.json` / Release / 签名 key；未 git commit / push、未操作盒子。

### 1. 本轮改动

1. **首页（首屏只留三个内容区，不补新模块）**：Hero 主按钮「查看做法」→ **「看做法」**（`heroDetailBtn`，只 `openDetail`，默认焦点），保留「换一道」；4.0 进度卡行保持删除且不补新模块；**第二行「按场景找」**删掉重复的「一桌菜」入口，`HomeContent.scenes()` 从 6 → **5**（30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥），由 6 个大卡改为**一行 5 颗紧凑胶囊**（`buildScenePill`：24 设计 dp 高、8 设计 dp 间距、10.5 设计 sp，`pill_bg` 深底 + 细描边，聚焦 ring 外环）；**第三行「今日小技巧」**压成一条**低高度入口卡**（水平一行：kicker + 标题 12.5 设计 sp + 「查看技巧 ›」，整条 `FocusableCardView` 可聚焦，点击进 `TipActivity`；无 tips 时给不可聚焦占位行）；焦点链同步为 顶栏搜索 ↔ Hero → 一桌菜 → 5 颗场景胶囊 → 今日小技巧行；提示条 `OK` → 「打开 · 看做法」。`HomeContent.tipSummary`（旧卡摘要）与 `HomeScene.opensTableDialog` 删除。
2. **删除无入口弹层**：`ui/HomeTableDialog.kt`（原「一桌菜」场景入口打开的搭配弹层）随场景入口一起删除，`MainActivity.showTableDialog()` / `onSceneClick` 弹层分支一并移除；「一桌菜」模块本身（首页第一行：3 道菜 + 换一桌 / 清空）保留；`HomeContent.tableFoot` 仍用于首页一桌菜卡片底注。
3. **详情页（正文只有「原料（含份量）」+「操作步骤」）**：
   - 删除独立「计算」大段；新增 `DetailContent.servingHint(recipe)`（`servingHint` 字段 → `rawLines` 首行「…：」份量标签 → `baseServings` → null）把份量 / 人数写在「必备原料」标题旁（10.5 设计 sp）；
   - 新增 `DetailContent.amountEntries(recipe)`（`AmountKind.GROUP / ITEM / NOTE`）：把 `calculation.rawLines` 里的用量并入原料块（首行份量标签不重复；「：」短句 → 分组小标；>26 字或「。」结尾 → 低权重说明；含数量 / 单位 → 用量行；其余短句 → 分组小标），小标题「用量」；
   - 操作步骤保持全量（阶段标题 `阶段 S · 标题` + 全局连续编号 + `StepSpans` 时间 / 火力加粗，不截断不折叠）；「附加内容」保留为低权重 `10.5` 设计 sp 说明行；
   - 「小技巧」从左边整栏移出：只放在**步骤区末尾一行低权重提示** `小技巧：{标题} ›`（可聚焦 → `TipActivity`，单行省略，不单独占一栏 / 一卡）；`DetailSections.leftColumn` 去掉 tip 参数，`rightColumn` 返回 `DetailRightColumn(root, tipView)`；
   - **两栏高度自适应**：`columns` 仍占剩余高度（给可用上限），两栏 `FocusableScrollView` 改 `LayoutParams(…, WRAP_CONTENT)` + `isFillViewport = false` → 内容短时卡片随内容收短（不拉成等高大空框），长内容在可用高度内自然滚动不压出卡片；
   - 字号：正文 12.5 设计 sp（原 11.5）、辅助 10.5 设计 sp（原计算 10）、节标题 16 / 小节 13.5 不变；`来源与许可 ›` 链接 10 → 10.5 设计 sp；
   - 主按钮仍为「加入今晚菜单」（默认焦点），辅助动作只留 收藏 / 加入今晚菜单 / 来源与许可。
4. **左栏导航（保持五项：推荐 / 分类 / 收藏 / 最近 / 搜索；设置保留底部）**：`railItem` 选中底由固定 38×34 大方框改为**紧贴内容的紧凑胶囊**（内边距左右 9 / 上下 6 设计 dp、圆角 10 设计 dp；未选中透明同样紧凑），保留**左侧 2 设计 dp 暖橙细线**（条高 16）；标签 12 设计 sp、`maxLines = 1`、不截断不缩小；外层 `MATCH_PARENT` + 内容 `WRAP_CONTENT` 居中，五项位置固定。
5. **死代码清理**：删除 `Widgets.statusPill`（原常亮角标，唯一调用方已随做饭模式删除）；`HomeContent.tipSummary` 删除（测试改用 `TipFormatter.cleanInline`）。

### 2. grep 复检（本轮后）

- `app/src/main`（java + res + `AndroidManifest.xml`）对 `CookActivity|开始做饭|继续做饭|计时|语音朗读|屏幕常亮|CookSpeech|TvTimerRingView|cookingProgress` → **0 命中**（含「常用于做饭模式注释」一并改写；`Widgets.statusPill` 的「常亮」注释已随方法删除）。
- `README.md` 同规则 → **0 命中**（首页 / 详情 / 按键表 / 已知限制 / 0.5.0 小节全部按本轮精简改写）。
- `PROGRESS.md` → 仅历史小节保留旧名（代码 / 可见文案 0 残留；assets `tips.json` 的原始技巧文本未动）。
- 护栏单测更新：`UiComplianceTest.cookingModeFullyRemovedFromMain`（关键词加「屏幕常亮」、Hero「看做法」、详情无「计算」大段 / 份量在原料标题旁 / 用量并入原料 / 小技巧只在步骤末尾 / 两栏 wrap_content + `isFillViewport = false` / 正文字号 ≥12.5、辅助 ≥10.5）与 `homeFollowsV040Design`（场景 5 个无「一桌菜」、紧凑胶囊、小技巧低高度入口行、无 ring 大框、左栏紧凑胶囊 / 2 设计 dp 细线 / 12 设计 sp 标签、无 HomeTableDialog）。

### 3. 单测与构建（本轮）

- 删除 / 改写：`HomeContentTest`（`tableFoot` 保留、场景 6→5 且断言无「一桌菜」、tip 摘要改用 `TipFormatter.cleanInline`）、`DetailContentTest`（旧 `tipSummary` 用例 → `tipLineIsPlainTextOneLine` + `servingHintSitsBesideIngredientHeading` + `amountEntriesMergeIntoIngredientBlockWithoutCalculationSection` + `realRecipesExposeServingAndAmountsWithoutStandaloneCalculation`，用 拔丝土豆 / 宫保鸡丁 真实数据）、`UiComplianceTest`（首页三区 / 详情两块 / 左栏紧凑胶囊护栏）。
- 离线 `:app:testDebugUnitTest` → **230 条全绿**（0 failures / 0 errors / 0 skipped），日志 `build-logs/workerC-v050-test-debug.log`。
- 离线 `:app:assembleDebug` → 通过，日志 `build-logs/workerC-v050-assembleDebug.log`。

### 4. 版本与交付（本轮，覆盖上一稿数字）

- `versionCode = 15` / `versionName = "0.5.0-dev"`；`aapt2 dump badging` → `versionCode='15' versionName='0.5.0-dev'`。
- debug APK 归档：`C:\ks02\github-apk-sources\02-apks\HowToCookTV_v0.5.0-dev-debug.apk`，**36,323,153 B**，SHA-256 `de4011be0d670108e4105141e0d399b2aabe9b238951ec2186dd9b587a6a8f62`；`HowToCookTV_v0.4.0-dev-debug.apk` / `HowToCookTV_v0.4.0-release.apk` 未动。

### 5. 遗留 / 待后续（本轮）

1. 视觉细节（Worker R 的 `home.png / detail.png / search.png`、暖光浓度 / 背景明暗推荐方案）待操作者确认后再落代码；本轮只按 brief 收敛结构 / 字号下限 / 左栏 / 详情两栏，未换设计 token。
2. brief §5.4 搜索页（去中英混排装饰标题、单一命中标签等）与分类 / 收藏 / 最近 / 设置页截断清理未在本轮动。
3. 上机 / 主盒复验按约定本轮不操作盒子：首页三区、场景 5 胶囊、小技巧入口行、详情两栏自适应高度与步骤末尾小技巧行、左栏紧凑胶囊焦点观感、GHCP 九卡第 3 卡「早餐」落分类页待实测。

## v0.5.0-dev 整改①（续 2）· 左栏五项导航「焦点即切换」（brief §5.1 / §9 新增）

> 操作者新增交互要求（已写入 `v050-lean-redesign.md` §5.1 与 §9 验收）：左侧五项导航（推荐 / 分类 / 收藏 / 最近 / 搜索）焦点落到哪一项就立即显示对应页面，不需要 OK 二次确认、不弹确认框、不等第二次按键；只有焦点真正移动到另一项时才切换；切换后焦点仍留在该导航项上，不自动跳走；该规则只用于左侧导航，不改变页面内按钮的正常 OK 确认逻辑；不加新页面 / 新提示 / 新动画。

1. **实现（`MainActivity.kt`）**：`railItem(key, iconRes, label, active, switchOnFocus = false, onClick)` 新增 `switchOnFocus` —— 五项导航传 `true`，`installFocusScale(1.04f) { focused -> if (switchOnFocus) handleRailFocus(key, focused) }`（onFocusChange 触发，不走 onClick）；`handleRailFocus(key, focused)`：非焦点（blur）直接返回；焦点移到另一导航项时先清旧抑制；`RAIL_RECOMMEND`（= 首页本身）直接返回 —— 不跳转、不动焦点；同一项已被抑制（刚从该项返回）则忽略；否则 `railSuppressKey = key` 并 `launchRailTarget(key)`。`launchRailTarget(key)` 分发：`catalog → CatalogActivity`、`favorites → CollectionActivity(MODE_FAVORITES)`、`recent → CollectionActivity(MODE_RECENT)`、`search → SearchActivity`（推荐不跳转；不新增页面 / 引导页 / 确认框 / 动画）。`OK` 仍保留：分类 / 收藏 / 最近 / 搜索上按 OK 强制重开（`launchRailTarget`，忽略抑制），推荐上按 OK 仍 `focusHero()`；底部「设置」`switchOnFocus` 默认 `false`（不在五项焦点切换规则内，仍按 OK 打开）；页面内按钮 OK 逻辑未改。
2. **防误触发 / 防重复刷新**：新增 `railSuppressKey` 记住刚切换项 —— 目标页返回首页时系统恢复焦点到同一项（或任何同项再次 hasFocus）不重复启动；焦点移到左栏以外的页面内容时由 `root.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus -> clearRailSuppressionOnContentFocus(newFocus) }` 解除抑制（tag 非 `rail:` 即解除）；左栏内换到另一项时在 `handleRailFocus` 里按 key 比对解除；初始焦点仍为 Hero 主按钮「看做法」（不在左栏），不触发误切。提示条「方向键」文案改「浏览 · 左栏焦点即切换」。
3. **测试与护栏**：`UiComplianceTest.leftRailFocusSwitchesImmediatelyWithoutOk`（五项 `switchOnFocus = true` / onFocusChange 触发 `handleRailFocus` / 四个频道页落点 / 推荐不跳转且不自动 `focusHero` / 切换路径无 `TvConfirmDialog` / `railSuppressKey` 抑制与解除 / 设置仍按 OK 打开）；`mainTopBarHasNoDuplicateNavigationTabs` 的左栏入口断言改按 `RAIL_*` 常量匹配。离线 `:app:testDebugUnitTest` → **231 条全绿**（0 failures / 0 errors / 0 skipped），日志 `build-logs/workerC-v050-test-debug.log`；离线 `:app:assembleDebug` 通过，日志 `build-logs/workerC-v050-assembleDebug.log`。
4. **交付（覆盖上一稿数字）**：`versionCode = 15` / `versionName = "0.5.0-dev"`（aapt2 badging 确认）；APK 归档 `C:\ks02\github-apk-sources\02-apks\HowToCookTV_v0.5.0-dev-debug.apk`，**36,454,412 B**，SHA-256 `ce79e255de62f2af4b1c883b859fd6114895b74d25e765f85d48a7c5405d1f0a`；`HowToCookTV_v0.4.0-dev-debug.apk` / `HowToCookTV_v0.4.0-release.apk` 未动；grep 复检（`app/src/main` 与 `README.md` 对 `CookActivity|开始做饭|继续做饭|计时|语音朗读|屏幕常亮|CookSpeech|TvTimerRingView|cookingProgress`）仍 **0 命中**。
5. **遗留**：焦点即切换的真机观感（先从内容区 ← 落到「分类 / 最近」等会立即跳页、从目标页 BACK 返回后焦点回到原导航项且不重复启动）待主盒遥控器实测；其余遗留同上（Worker R 视觉细节、搜索页 §5.4 项、分类 / 收藏 / 最近 / 设置截断清理）。

## v0.5.0-dev 整改①（续 3）· 主盒回归修复：左栏标签被截成单字（versionCode 15 / 0.5.0-dev）

> 操作者装主盒截图（`verify\v050-dev-mainbox-home.png`）：首页三区 / 场景 5 胶囊 / 小技巧条 / Hero 都正常，但左栏六项文字被截成单字（「推 / 分 / 收 / 最 / 搜 / 设」）。本轮只修左栏截断，主题视觉改版等 R 修订稿确认后再做。

1. **根因**：`railItem` 的标签 TextView 用默认 `linearParams(top = 2f)`（宽 = MATCH_PARENT）嵌在 wrap_content 的竖排项里；项被父容器（旧左栏宽 84 − 左内缩 36 = 48 设计 dp）以 AT_MOST 测量 → 项内容最大 48，减胶囊左右内边距 9×2 = 30 设计 dp，而 12 设计 sp 的 CJK 字宽 ≈ 12 设计 dp/字（两字 24，含字形 advance 实测需 32）→ 30 装不下两字，TextView 无 ellipsize 直接裁成 1 字（六项全中，设置同理）。
2. **修法（`MainActivity.kt`）**：
   - 左栏宽 `RAIL_WIDTH_DP` **84 → 100 设计 dp**（U 审计建议；内缩仍 36 → 项区 64，可聚焦项左缘 ≈ 86px ≥ 72px 安全线）；
   - 标签 TextView 宽改 **`WRAP_CONTENT`**（`item.addView(text, linearParams(width = WRAP_CONTENT, top = 2f))`），不写 ellipsize / maxWidth / 写死小宽；两字 + 胶囊左右 9×2 = 42 ≤ 64 项区，六项（推荐 / 分类 / 收藏 / 最近 / 搜索 / 设置）文字完整；
   - 抽出常量：`RAIL_WIDTH_DP = 100f`、`RAIL_ITEM_PAD_H_DP = 9f`、`RAIL_ITEM_PAD_V_DP = 6f`、`RAIL_LABEL_SP = 12f`（胶囊仍 9/6 设计 dp 贴内容；外层 `MATCH_PARENT` + 内容 `WRAP_CONTENT` 居中 → 位置固定不跳）。
3. **测试护栏**：新增 `UiComplianceTest.leftRailLabelsAreNotTruncated` —— `RAIL_WIDTH_DP` 解析值 ≥ 左内缩 36 + 胶囊左右 9×2 + 两字 `RAIL_LABEL_SP` 12×2（= 78）且等于 100；标签加参 `WRAP_CONTENT`；胶囊内边距走常量 9/6；外层 MATCH_PARENT 居中；`private fun railItem(` 实现体内无 `.ellipsize` / `.maxWidth` / `dp(38f)` / `dp(24f)` 写死小宽；六项标签齐全。`sharedSafeAreaAndBottomMarginConstantsAndUsage` / `homeFollowsV040Design` 的 84f 与旧内边距/字号断言同步改常量。
4. **构建与交付**：离线 `:app:testDebugUnitTest` **232 条全绿**（0 failures / 0 errors / 0 skipped，`build-logs/workerC-v050-test-debug.log`）+ `:app:assembleDebug` 通过（`build-logs/workerC-v050-assembleDebug.log`）；覆盖归档 `C:\ks02\github-apk-sources\02-apks\HowToCookTV_v0.5.0-dev-debug.apk` = **36,380,318 B**，SHA-256 `ee5209845c7ef1f926059a6c49fe508f01c90ce3d8af3dfefe8ed73183ec970e`（vc15 / 0.5.0-dev，aapt2 badging 确认）；`HowToCookTV_v0.4.0-*` 未动。
5. **遗留**：主盒重装新包确认六项（推荐 / 分类 / 收藏 / 最近 / 搜索 / 设置）文字完整、胶囊贴合、焦点即切换观感；主题视觉改版等 Worker R 修订稿确认后再做。

## v0.5.0-dev 整改①（续 4）· 撤销「焦点即切换」，左栏改回 OK / 点击切换（brief §5.1 第 62 行、§9 第 142 行已更新）

> 操作者改主意，brief §5.1 / §9 已改：取消「焦点即切换」——焦点在五项导航间移动只显示焦点态、不切页、不刷新内容；只有按 OK / 点击当前导航项才切换页面；切换后不弹二次确认框，焦点仍留在该导航项上。保留左栏紧凑胶囊、100 设计 dp 宽、标签完整（不截断）等既有修复。

1. **撤销（`MainActivity.kt`）**：删除 `switchOnFocus` 参数与 `installFocusScale` 的焦点回调切页；删除 `handleRailFocus` / `launchRailTarget` / `clearRailSuppressionOnContentFocus` / `railSuppressKey` 字段 / `root.viewTreeObserver.addOnGlobalFocusChangeListener` 全局焦点监听 / `focusHero()`（已无引用）；`railItem` 回到 `installFocusScale(1.04f)` + `setOnClickListener { onClick() }`，只有 OK / 点击当前导航项才切换页面。
2. **改回 OK / 点击切换**：`buildRail` 五个导航项直接挂原有 onClick —— 分类 → `CatalogActivity`、收藏 → `CollectionActivity(MODE_FAVORITES)`、最近 → `CollectionActivity(MODE_RECENT)`、搜索 → `SearchActivity`、底部设置 → `SettingsActivity`；「推荐」= 首页本身，空 lambda（不跳页、不动焦点）；不弹确认框（无 `TvConfirmDialog`）；切换后焦点留在导航项（`onResume` 只在 `currentFocus == null` 时才 `restoreFocusAfterResume`，其首行 `if (currentFocus != null) return`）；页面内按钮 OK 逻辑不变；无新页面 / 提示 / 动画；首页提示条文案改回「方向键 浏览 / 选择 · OK 选择 / 打开 · BACK 返回」。保留上一轮左栏修复：紧凑胶囊 9/6 内边距、`RAIL_WIDTH_DP = 100f`、`RAIL_ITEM_PAD_H_DP = 9f`、`RAIL_ITEM_PAD_V_DP = 6f`、`RAIL_LABEL_SP = 12f`、标签 `WRAP_CONTENT` 不截断、位置固定不跳。
3. **测试**：`UiComplianceTest.leftRailFocusSwitchesImmediatelyWithoutOk` → 改名/改写为 **`leftRailSwitchesOnOkOrClickOnly`**：断言已无 `switchOnFocus` / `handleRailFocus` / `railSuppressKey` / `launchRailTarget` / `clearRailSuppressionOnContentFocus` / `焦点即切换` 字样与全局焦点监听（焦点移动不切页）；`railItem` 仅 `setOnClickListener { onClick() }`；四个频道页 + 设置的 OK 落点（正则匹配 `railItem(RAIL_*, …) { … startActivity(…) }`）；推荐为空 lambda 且无 `focusHero`；无 `TvConfirmDialog`；无 `requestFocus`（不跳焦点）；`root.post { if (currentFocus == null) restoreFocusAfterResume() }` 保留；提示条「方向键 浏览 / 选择」「OK 选择 / 打开」存在。`leftRailLabelsAreNotTruncated`、`mainTopBarHasNoDuplicateNavigationTabs`（按 `RAIL_*` 常量）保持通过。
4. **构建与交付**：离线 `:app:testDebugUnitTest` **232 条全绿**（0 failures / 0 errors / 0 skipped，`build-logs/workerC-v050-test-debug.log`）+ `:app:assembleDebug` 通过（`build-logs/workerC-v050-assembleDebug.log`）；覆盖归档 `C:\ks02\github-apk-sources\02-apks\HowToCookTV_v0.5.0-dev-debug.apk` = **36,309,712 B**，SHA-256 `e97771161de3ecd69e3b5594a62d55b6758f46c3ea2d939fd4995c3e1491c6c2`（vc15 / 0.5.0-dev，aapt2 badging 确认）；`HowToCookTV_v0.4.0-*` 未动；grep `app/src/main` / `README.md` 对做饭模式关键词仍 0 命中。
5. **遗留**：主盒重装新包确认左栏焦点移动不切页、OK / 点击才切换、焦点留在导航项、标签完整；主题视觉改版等 Worker R 修订稿确认后再做。

## v0.5.0-dev Wave 2 · R1 视觉底座「炉火暖光」：colors token + EmberBackdrop + TvSurfaces / 照片光晕

> 方向 A「炉火暖光」的视觉底座（proposal §2 / §6 #1–#3）。只动 `app/src/main/res/values/colors.xml`、新建 `ui/EmberBackdrop.kt`、`ui/TvSurfaces.kt`、`ui/TvActivity.kt`（仅 `newRoot()`）、`test/.../ui/UiComplianceTest.kt`；不动 MainActivity / DetailActivity / DetailSections / SearchActivity / CatalogActivity / CollectionActivity / SettingsActivity / TipActivity / data / logic / build.gradle.kts / AndroidManifest.xml / 374 菜谱与封面 / GenTV 面板与深链；未 git、未操作盒子、未覆盖 `02-apks` 的 v0.4.0 资产、未跑 QA / gatekeeper。

### 1. colors.xml（三级明暗 + 两档描边 + 三级文字）

新增 token：

| token | 值 | 用途 |
|---|---|---|
| `bg_0` | `#100D0B` | 屏底最深 |
| `bg_1` | `#1A130E` | 屏底上缘渐层起点 |
| `card_0` | `#1D1714` | 卡片底 |
| `card_1` | `#251C17` | 卡片中（小技巧 / 场景卡顶色 / pill_bg） |
| `card_2` | `#2D211A` | 卡片亮（Hero 顶色 / 聚焦底） |
| `line_1` | `#1AFFECD6` | 弱描边（10% 暖白） |
| `line_2` | `#33FFECD6` | 强描边（20% 暖白） |
| `t_1` | `#FFF4E8` | 主文字 |
| `t_2` | `#D9C7B5` | 次文字 |
| `t_3` | `#A99684` | 弱文字 |
| `amber_accent` | `#F09A4C` | 小指示 / 暖晕色 |
| `ok` | `#A6D693` | 正向状态点 |

旧名字映射（**全部保留名字**，其他文件引用不破）：`bg`/`bg_sunken → #100D0B`、`surface → #1D1714`、`surface_focus → #2D211A`、`card_2 → #2D211A`、`on_surface → #FFF4E8`、`on_surface_variant → #D9C7B5`、`text_tertiary → #A99684`、`text_desc → #D9C7B5`、`card_line → #1AFFECD6`、`card_line_soft → #12FFECD6`（比 `line_1` 更弱一档，说明：`soft()` 场景卡描边用）、`pill_bg → #251C17`、`btn_primary_bg → #3E2C1F`、`amber → #F09A4C`（旧 `amber` 全工程 0 引用，直接指向新强调色）、`dot_ok → #A6D693`、`scene_bg_top → #1A130E`、`scene_bg_bottom → #100D0B`；`ring #FFB37A`、`primary #FF7A2F`、`outline`、`on_primary`、`btn_primary_line`、`btn_ghost_*`、`progress_*`、`dot_sep`、`hint_bar_bg`、`key_cap_*`、`semantic_*`、`white` 原值保留兼容。

### 2. 新增 `ui/EmberBackdrop.kt`（屏底三层暖光，纯代码 drawable）

- `EmberBackdropDrawable : Drawable()`：底 → 顶 4 层 = ① 顶部渐层 `#1A130E → #100D0B`（`bg_1 → bg_0`）② 右上主光椭圆 1100×600（效果图 1920 宽基准）`rgba(240,154,76,.15)` = `0x26F09A4C` ③ 左下环境光椭圆 900×560 `rgba(201,122,60,.10)` = `0x1AC97A3C` ④ 暗角 `rgba(0,0,0,.34)` = `0x57000000`（径向 `0 → 0.58 → 1` 透明到黑）。径向光 = 单位半径 `RadialGradient` + `Matrix` 缩放成椭圆（复用同一个 Matrix），**shader 只在 `onBoundsChange` 重建，`draw()` 里零对象分配**；尺寸全按 View 边界比例换算。
- `EmberBackdrop.attach(root: FrameLayout)` / `applyTo(view: View)` / `drawable()`：把 drawable 设为页面 root 的 **`background`**（天然最底层）。说明：各页 `buildContent()` 都会 `root.removeAllViews()`，子 View 方案会被清掉，background 方案不会被清；也不新增子 View，所以不需要 `isFocusable` / `clickable` / `importantForAccessibility` 设置（无焦点拦截）。重复调用幂等。
- 未新增 XML 资源文件（纯 drawable 方案，减少代码、无 res/drawable 变更）。

### 3. `ui/TvSurfaces.kt`（接口签名全部保留，新增 3 个）

- `card(context, 13f)`：`#1F1815 → card_0 #1D1714` 纵向渐变 + 1px `line_1` 描边（圆角 13 设计 dp = 26px 效果图；描边仍 `UiScale.dp(0.5f).coerceAtLeast(1)`）。现有 3 处调用点（MainActivity 576 / DetailActivity 318,320 / DetailSourceDialog 127）无需改、直接生效。
- `hero(context, 13f)`：`card_2 → card_0` 渐变 + `line_2` 描边 + 右上暖光 `0x26F09A4C`（半径 240 设计 dp）；`tip(context, 13f)`：`card_1 → card_0` + `line_1` + 暖光 `0x1AF09A4C`（200 设计 dp）；`soft(context, 9.5f)`：`card_1 → card_0` + `card_line_soft`；`pill(...)` 签名/实现不变。
- 新增 `photoGlow(context, radiusDesign = 13f, spreadDesign = PHOTO_GLOW_SPREAD_DP = 30f)`：照片暖晕（近似 `0 0 56–64px rgba(240,154,76,.26)`），内部 `PhotoGlowDrawable` 由外向内叠 10 层圆角矩形（`amber_accent`，alpha 0 → 0.26），无 shader / 无 Bitmap、draw 内不分配对象。
- 新增 `primaryButton(context, radiusDesign = 999f)`：渐变 `#3E2C1F → #2A1F18` + 1px `line_2` 描边；`primaryButtonStates(context, radiusDesign = 999f)`：全状态（未聚焦同 `primaryButton`，聚焦 / 按下 = 渐变底 + ring `#FFB37A` 焦点环 1.5 设计 dp = 3px @主盒）。**说明：现有 `Widgets.primaryPill/ghostPill/chip` 自绘实现未改（不在本轮写作用域），R2 首页 / R3 详情 / R4 搜索可在需要时改用这两个新 drawable。**
- 焦点环保持 ring `#FFB37A` 3px，现有实现未改。

### 4. `TvActivity.newRoot()`

仅把 `setBackgroundColor(getColor(R.color.bg))` 换成 `EmberBackdrop.attach(this)`（全屏兜底）；`clipChildren = false`、`SAFE_TOP_DP = 27`、`SAFE_SIDE_DP = 48`、`HINT_BAR_HEIGHT_DP = 28`、`CONTENT_BOTTOM_MARGIN_DP = 38`、`addHintBar` 全部未动；移除了不再使用的 `R` import。

### 5. 既有颜色调用点影响说明

- 全工程 `R.color.*` 扫描：`amber` / `card_2` / `btn_primary_*` / `btn_ghost_*` / `scene_bg_*` / `progress_*` / `dot_sep` / `key_cap_*` / `semantic_*` / `white` 仅有定义、无代码引用；其余引用（`bg`、`bg_sunken`、`surface`、`surface_focus`、`outline`、`on_surface`、`on_surface_variant`、`text_desc`、`text_tertiary`、`pill_bg`、`card_line`、`card_line_soft`、`ring`、`primary`、`dot_ok`、`hint_bar_bg`）均为同名保留 → **所有调用点编译 / 语义不变，仅取值随新 token 整体变暖变深**（如 `bg #14100D → #100D0B`、`surface #1F1813 → #1D1714`、`surface_focus #30231B → #2D211A`、`on_surface #FFF3E6 → #FFF4E8`、`on_surface_variant #C9B6A4 → #D9C7B5`、`text_tertiary #9A8979 → #A99684`）。
- 页面内少量硬编码色未动（按作用域留给 R2/R3/R4）：`MainActivity` 顶栏/左栏/卡片局部 `0xFF100D0A/0xFF2A1E17/0xFF2B1E17`、`CatalogActivity` 侧栏 `0xFF110E0C`、`Widgets` `0xFF2A1F18/0xFF2E231C/0xFF1D1814/0xFF6B5645`、`DetailActivity.pageBackground()`（见遗留）。

### 6. 测试与构建

- `UiComplianceTest.homeFollowsV040Design` 的旧 token 断言同步为 `bg #100D0B` / `surface #1D1714` / `ring #FFB37A`；新增 `emberWarmVisualFoundationTokensBackdropAndSurfaces`（新 token 12 项 + 旧名映射 13 项 + 兼容 token 保留；`EmberBackdrop.kt` 暖光色值 / 渐层 / `attach` / `applyTo` / background 挂载 / `onBoundsChange` 重建 shader / draw 内无 Gradient 分配 / 无可聚焦子 View；`TvActivity.newRoot` 挂载与 SAFE_* 常量；`TvSurfaces` 签名保持 + `photoGlow` / `primaryButton` / `primaryButtonStates` + `line_1`/`line_2`/`ring` 使用）。
- 离线 `:app:testDebugUnitTest` → **233 条全绿**（0 failures / 0 errors / 0 skipped，`UiComplianceTest` 16 条），日志 `build-logs/r1-visual-test.log`（编译 0 warning）。
- 离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**，日志 `build-logs/r1-visual-base.log`；未复制 / 未覆盖 `02-apks` 任何 APK。

### 7. 遗留 / 交接 R2 / R3 / R4

1. **DetailActivity** 在 `buildContent()` 里 `root.background = pageBackground()`（不透明 `#19130F → #120E0B` 渐变 + 右上光），会覆盖 `newRoot()` 挂的 EmberBackdrop → **详情页当前不显示新暖光底**；由 R3 把 `pageBackground()` 改为 `EmberBackdrop.drawable()`（或直接删掉该行交回 newRoot 兜底）。
2. `photoGlow` / `primaryButton` / `primaryButtonStates` 本轮只提供 API 与实现，**页面尚未接入**（R2 首页 Hero/一桌菜照片、R3 详情封面、R4 搜索可选用）；默认 `PHOTO_GLOW_SPREAD_DP = 30f`、峰值 alpha `0.26`。
3. 主盒截图验收 / QA / gatekeeper 由协调者统一执行（本轮未装盒）；`Widgets` 内硬编码色值未改（写作用域外）。
4. `colors.xml` 的 `card_line_soft` 取值 `#12FFECD6`（比 `line_1 #1AFFECD6` 弱一档）为避免 `soft()` 场景卡描边与普通卡同强。



## v0.5.0-dev Wave 2 · R4 搜索页「炉火暖光」：SearchActivity 按 search.png / search-hot.png 落地

- 写作用域：SearchActivity.kt、logic/SearchQueries.kt（仅 matchLabel 注释）、	est/.../logic/SearchLogicTest.kt；未动 MainActivity / Detail* / UiComplianceTest / Widgets / TvSurfaces / EmberBackdrop / TvActivity / data / build.gradle.kts / AndroidManifest / 374 数据 / GenTV；未 git、未操作盒子、未覆盖 2-apks。

1. **结果态（search.png）**：行高 46 设计 dp（92px）+ 行间距 4 设计 dp（8px）；封面 52×29 设计 dp（104×58px）；菜名 12.5 设计 sp（25px）不截断（无 ellipsize）；副信息 10.5 设计 sp（21px）；命中标签每行只保留一个（SearchQueries.matchLabel(hit)：精确 / 首字母 / 全拼 / 菜名 / 别名 / 原料 / 厨具 / 标签 / 内容 中取最有用的一个，不堆多标签）；RESULT_BOTTOM_GAP_DP = 31f（4×(46+4)+31 = 231 设计 dp，4 行整行对齐、最后一条完整停在键盘上方）；结果区 clipChildren=true / clipToPadding=true 隔离保持。
2. **输入条**：输入显示 17 设计 sp / 700；占位符收短为 输入菜名或拼音首字母；右上「命中 N 道」保留；删掉旧中英混排长占位与冗长提示段落（只留一行直接提示）。
3. **键盘**：键 66×46 设计 dp（132×92px）、键距 5 设计 dp（10px），三行 10/9/7 阶梯居中、功能行居中（QwertyLayout 未改）；键盘停靠区约 210 设计 dp = 420px（4×46 + 3×5 + 上下 10 内边距 + 顶部 1 细线）；键帽文字字母 16 设计 sp（32px）/ 功能键 12.5 设计 sp（25px）；焦点环 1 个（ring #FFB37A，1.5 设计 dp = 3px）；无 tail chips。
4. **空态（search-hot.png）**：热门词仅空输入时出现一次，2×5 等宽 chip（高 30 设计 dp = 60px、文字 13 设计 sp = 26px，	ake(HOT_KEYWORD_COUNT)，weight=1）；无摘要、无第二处热门词（无命中空态不再放热门词）、无提示段落。
5. **视觉**：新 token card_0 / card_1 / card_2、line_1 / line_2、	_1 / 	_2 / 	_3；无橙底按钮；背景沿用 R1 EmberBackdrop（不覆盖 
oot.background）；字号下限辅助 ≥21px、正文 ≥25px。
6. **行为不变**：26 键 / 首字母 / 全拼 / 精确自动识别、删除 / 清空 / 空格、焦点链、BACK（结果→键盘→退出）、howtocooktv://search?q= 预填。
7. **测试 / 构建**：SearchLogicTest **13 条全绿**（tests=13 failures=0 errors=0 skipped=0，日志 uild-logs/r4-search-test.log；新增 searchPageFollowsV050EmberWarmDesign，更新热门词单处断言）；离线 :app:assembleDebug **BUILD SUCCESSFUL**（日志 uild-logs/r4-search.log）；未复制 / 未覆盖 2-apks。
8. **遗留**：并行 R2/R5 编辑中的 MainActivity / SettingsActivity 曾短暂编译失败（其修复后本轮编译 / 构建通过）；UiComplianceTest.searchResultAreaClipIsolatedFromKeyboard 仍是 0.4.0 旧断言（RESULT_BOTTOM_GAP_DP = 14f、12–16 区间），0.5.0 按规范改为 31f，需 R2 侧同步（未改该文件）。

---

## v0.5.0-dev Wave 2 · R5 其它页视觉与公共组件「炉火暖光」

> 依据：`proposal.md` §6 #16 + §5（Worker U 审计数值 `audit/ui-fix-050.md`：C-01/C-03/C-04/C-05/C-06/C-07、G-01…G-04、§4 字号下限）+ `v050-lean-redesign.md`。
> 写作用域：`CatalogActivity` / `CollectionActivity` / `SettingsActivity` / `TipActivity` / `ui/Widgets` / `ui/RecipeCardView` / `ui/RecipeCoverView` / `ui/ContinuousRecipeGrid` / `ui/HintBarView` / `ui/FocusableCardView`（+ `PROGRESS.md`）。
> 未改：MainActivity / HomeContent / Detail* / SearchActivity / TvSurfaces / EmberBackdrop / TvActivity / UiComplianceTest / data / logic / build.gradle.kts / AndroidManifest.xml / 374 菜谱与封面 / GenTV 面板与深链；未 git、未操作盒子、未覆盖 `02-apks`。

### 1. 公共组件（公开 API 签名全部不变，只改内部 token / 字号 / 尺寸常量；新增为纯增量）

| 文件 | 改动 |
|---|---|
| `ui/Widgets.kt` | 全部色值切新 token（`t_1/t_2/t_3`、`card_0/1/2`、`line_1/line_2`、`ring`）；`primaryPill` 改走 R1 `TvSurfaces.primaryButtonStates`（渐变 + line_2 + 聚焦 ring 3px）；`ghostPill` = card_1 + 1px line_1，聚焦 card_2 + ring 3px；`chip` 默认 12.5 设计 sp（原 9.5）、选中 = card_1 + line_2、聚焦 card_2 + ring、`ellipsize=END`；`pillBase` 聚焦缩放 1.05→1.04、上下内边距 4.5 设计 dp；新增常量 `BACK_PILL_SP = 12f` / `BACK_PILL_HEIGHT_DP = 24f` 与 `backPill()`（G-04 统一返回胶囊）。`SidebarItemView` 改**紧凑胶囊**：名称 12 设计 sp（原 10.5）/ 计数 10.5 设计 sp（原 8.5）、padding 9/6、圆角 10 设计 dp、选中 `card_2→card_1` 渐变 + line_2、聚焦 card_2 + ring 3px；名称 `WRAP_CONTENT` 不截断（去掉 weight=1 的截断路径）；`sidebarItem()` 签名不变 |
| `ui/RecipeCardView.kt` | 默认 `subDesignSp` 9→**10.5**（21px）；菜名 `t_1`、副信息 `t_2`；`FocusableCardView` 圆角 8→13、聚焦缩放 1.05→**1.04**；封面圆角 10 设计 dp；**新增 `onMeasure`**：按实测宽算 16:9 封面高（卡片宽跟随列宽，不再写死 170 设计 dp）；`NAME_AREA_DP`/`SUB_AREA_DP`/`bind()`/构造参数名全部保留 |
| `ui/RecipeCoverView.kt` | 叠 1px `line_2` 细描边（`foreground` 圆角描边，裁在 `clipToOutline` 内，不改布局、不改构造 / `bind` 签名） |
| `ui/ContinuousRecipeGrid.kt` | 卡片 `LayoutParams` 改 **`MATCH_PARENT` 宽** + 新增 `GridSpacing`（`ItemDecoration`）：列距 8 设计 dp（左右各半，4 列等宽）、行距 8 设计 dp（底部）；删除旧固定 `dp(CARD_WIDTH)` 宽与 bottomMargin → 消掉「4 列固定 340px、列宽 428 → 88px 空洞」（U C-01 / C-02）。`subDesignSp` 9→**10.5**（常量 `SUBTITLE_SP`）；新增 `COLUMN_GAP = 8f`；`CARD_WIDTH` 保留作未测量时封面高兜底；构造 / `submit` / `focusIndex` / `focusByUid` / 方向键接管 / 分批窗口逻辑未动 |
| `ui/HintBarView.kt` | 说明 / 页名 / 键帽全部 **10.5 设计 sp = 21px**（原 9.5 / 9 / 被钳 12sp）；键帽高 **16 设计 dp = 32px**（`minimumHeight`）、card_1 + 1px line_1 细线；底部条高沿用 `TvActivity.HINT_BAR_HEIGHT_DP = 28`；新增 `setContentInset(left, right)`（**左缘对齐主内容**：分类页 188 设计 dp = 侧栏 176 + 主区左 12；收藏 / 设置 / 技巧 48 设计 dp）；所有单行文本补 `ellipsize=END`（G-03）；`setHints()` 签名不变 |
| `ui/FocusableCardView.kt` | 焦点外发光改 `0x33F09A4C`（amber_accent 20%，与 R1 暖光同色系）；ring 保持 `ring #FFB37A` 3px；默认 `focusedScale` 1.05→**1.04**（brief：不放大超过 1.04）；`FocusableRowView` 默认 1.015 不变 |

### 2. 页面（只换 token + 字号下限 + 伸缩修法，结构 / 交互 / 数据 / 深链不变）

- **CatalogActivity**：标题 20 设计 sp `t_1` + 计数 10.5 `t_2`；搜索 chip / 6 个筛选 chip（含 AIR_FRYER）12.5 设计 sp（6 chip ≈ 520 设计 dp + 「共 N 道」 ≈ 650 ≤ 主区 724 设计 dp，不挤爆、不截断，`ellipsize=END` 兜底）；「共 N 道」10.5、空态 12.5；标题行高 24→26 设计 dp（容 48px 胶囊）。**侧栏**：宽 157→**176 设计 dp**（`SIDEBAR_WIDTH_DP`，左内缩 36 / 右 9 不变；最长 7 字分类名 + 3 位计数在紧凑胶囊内不截断）；侧栏底 `card_0 + line_1`、品牌标 `card_2 + line_2`、副标 8.5→10.5、分组标题 7.5→10.5；每条改为「固定 26 设计 dp 槽位 + 左侧 2 设计 dp `amber_accent` 选中细线 + 左缘固定 6 设计 dp 的紧凑胶囊」（`addSidebarItem`，选中细线在胶囊外 8px 处）；提示条 `setContentInset(188, 48)`。
- **CollectionActivity**：返回改 `Widgets.backPill`（12 设计 sp / 24 设计 dp 高，G-04 统一）、「清空」12.5 设计 sp / 26 设计 dp 高、标题行高 26→28 设计 dp；计数 10.5 `t_2`（单行 END）；空态副文 11→12.5、空态按钮 12→12.5；卡片宽随列宽自适应（见 `ContinuousRecipeGrid`），副信息 10.5 设计 sp = 21px（`RecipeFilters.cardSubtitle` / `看过 · 相对时间`，无进度残留）；提示条 `setContentInset(48, 48)`。
- **SettingsActivity**：5 分组（应用信息 / 数据包 / 更新 / 存储 / 关于与许可）与焦点顺序、检查菜单更新 / 检查应用更新行为全部不变、无新设置项；面板底改 `TvSurfaces.card(13f)`（渐变 + 1px line_1）；分组标题 11.5→13.5 设计 sp `t_2`；行 label 10→10.5、label 列 64→72 设计 dp、行 value 11→12.5 `t_1`（maxLines 2 + END 保留）；返回胶囊 12 设计 sp / 24 设计 dp、其余按钮 10.5/11→12.5 设计 sp 且高 24→26 设计 dp；加载 / spinner 色切 `t_1/t_2`；长句改短（离线说明、更新说明、更新 / 回滚 / 应用更新弹层文案）；提示条 `setContentInset(48, 48)`。
- **TipActivity**：标题 16 设计 sp = **32px / 800 字重**（`sans-serif-black`，`t_1`）；正文 13 设计 sp = 26px（≥ 25px）/ 行距 1.5 可滚；代码块 / 表格 12→12.5 设计 sp，代码块底 `card_0 + line_1`；辅助 meta 10.5 `t_2` + END；返回胶囊 `Widgets.backPill`（样式统一）；提示条 `setContentInset(48, 48)`。

### 3. 合规自查（写作用域 10 文件）

- 字号：无 < 10.5 设计 sp（grep 7/8/9/9.5/10 字面量只剩 dp / 圆角 / 边距）；正文 ≥ 12.5、辅助 ≥ 10.5。
- 色值：`R.color.*` 只出现 `t_1/t_2/t_3`、`card_0/1/2`、`line_1/line_2`、`ring`、`amber_accent`、`hint_bar_bg`；十六进制字面量只剩焦点外发光 `0x33F09A4C`；无 `R.color.primary/amber/on_primary/semantic_warn`、无橙底按钮。
- 焦点环：`Widgets` / `FocusableCardView` 均 3px `ring`（`dp(1.5f).coerceAtLeast(3)`），全屏仅当前焦点一处。
- 内部设计标签 / 做饭模式残留：写作用域 10 文件 grep 0 命中。

### 4. 构建 / 单测

- 离线 `:app:assembleDebug`：**BUILD SUCCESSFUL in 1m 45s**（`build-logs\r5-other.log`，39 tasks：6 executed / 33 up-to-date）。
- 离线 `:app:testDebugUnitTest`：**BUILD SUCCESSFUL in 2m 40s**，**243 条全绿（0 failures / 0 errors / 0 skipped）**（`build-logs\r5-other-test.log`；含 `UiComplianceTest` 17 条 — R2 已把分类侧栏断言同步为 `SIDEBAR_WIDTH_DP = 176f` 并兼容 `RecipeCardView` 的 `t_2` 写法）。
- 遗留：未上机验证（按约定不操作盒子）；网格 `MATCH_PARENT` + `ItemDecoration` 在真机上的列宽 / 焦点放大观感、侧栏 176 设计 dp 的长分类名（酱料和其它材料）实际宽度、提示条左缘对齐需主盒截图复验。

## v0.5.0-dev Wave 2 · R2 首页视觉「炉火暖光」：MainActivity + HomeContent 按 home.png 落地

> 依据：`collab\run_ac674e8d8ebd\design\v050-redesign\home.png` + `proposal.md` §3.1、§6 #4–#10、§7（方向 A 炉火暖光，R1 视觉底座之上）。写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`ui/HomeContentTest.kt`、`ui/UiComplianceTest.kt`。未改其他 Activity / `ui/Widgets.kt` / `ui/TvSurfaces.kt` / `ui/EmberBackdrop.kt` / `ui/TvActivity.kt` / `ui/HintBarView.kt` / `data/` / `logic/` / `build.gradle.kts` / `AndroidManifest.xml` / 374 数据 / GenTV 面板与深链；未 git、未操作盒子、未覆盖 `02-apks`。

### 1. 关键尺寸实现对照（设计值 → 代码）

| 区 | 设计（px @1920 / 设计 dp） | 实现 |
|---|---|---|
| 顶栏 | 高 110（27+28）；品牌 34/800、时间 24、搜索胶囊 46 高 / 文字 25、`● 离线 · N 道` 22 | `TOPBAR_HEIGHT_DP = 27 + 28`；品牌 `17f`、时间 `12f`；搜索胶囊自绘（`card_0` + `line_1`，高 `dp(23f)`，文字 `12.5f`，图标 11dp + 间距 5dp，聚焦 ring 3px + `surface_focus`）；离线 `11f` + `dot_ok` 圆点 4.5dp |
| Row1 | y 122（距顶栏 12）、高 458；Hero 1012 × 458 + gap 24 + 一桌菜 540 × 458 | `ROW1_TOP_DP = 6`、`HERO_HEIGHT_DP = 229`、`COL_GAP_DP = 12`、`SIDE_CARD_WIDTH_DP = 270` |
| Hero | 内边距 30/36/14；文字列 530 + 封面 408 × 291（204 × 145.5）+ 暖晕 + 1px line_2；kicker 21 + 8px 橙点；菜名 64/800（最小 52）；事实条 `约 90` 30/800 + `分钟` 21 ｜ `★★★★` + `难度` ｜ `1790` + `大卡 · 估算`；简介 25 × 2 行；按钮高 56 | `HERO_PAD_LEFT_DP 18 / HERO_PAD_RIGHT_DP 7 / HERO_PAD_V_DP 15`、`HERO_TEXT_RIGHT_PAD_DP = 7 + 204 + 12 = 223`（文字列 265 设计 dp = 530px）；`HERO_COVER_WIDTH_DP 204`、`HERO_COVER_HEIGHT_DP 145.5`、`HERO_COVER_RADIUS_DP 10`；光晕 `TvSurfaces.photoGlow(radius 10, spread 10)` 作为比封面大一圈的 View 居中垫在封面下（不占布局宽），hero `clipChildren = true`（对齐 `overflow:hidden`），封面 `foreground` 1px `line_2`；kicker `10.5f` 弱文字 + `amber_accent` 4dp 圆点；菜名 `32f`（`HomeContent.heroTitleSp` + 真实字宽自适应，最小 `26f`，不 ellipsize）；事实条 `HomeContent.heroFacts` + `heroFactsValueSp`（数字 `15f`/800、单位 `10.5f`，过宽只缩数字到 `10.5f`，分隔线 1px `line_1` 左右各 8dp）；`heroSummary` `12.5f` × 2 行；按钮高 `HERO_BUTTON_HEIGHT_DP 28`：「看做法」`TvSurfaces.primaryButtonStates`（聚焦 ring 3px）+「换一道」`card_1` + `line_1`（聚焦 ring 3px + `surface_focus`），文字 `12.5f`、`1.04` 焦点放大 |
| 一桌菜 | 540 × 458；内边距 24/26/20；头 44（一桌菜 32/800 + 今晚搭配 21 + 换一桌 25/高 44）；3 列 gap 12 → 封面 155 × 87（16:9）；菜名 25 可 2 行；副 21；foot 21 + 1px 分隔线 | `TvSurfaces.card`，`setDesignPadding(13, 12, 13, 10)`；头 `TABLE_HEAD_HEIGHT_DP 22`（`16f`/800 + `10.5f` 弱 + 换一桌 `12.5f`/高 `22f`/圆角 999/`card_1`+`line_1`）；网格 `weight 1` 垂直居中、`TABLE_COL_GAP_DP 6`、封面高 `TABLE_COVER_HEIGHT_DP 43.5`（半径 7dp + 1px `line_1`）、菜名 `12.5f` `maxLines = 2`、副 `10.5f` `maxLines = 2`；底部分隔线（1px `line_1`）+ foot `10.5f` 弱文字（`HomeContent.tableFoot`，未加桌合计等新信息）；`TableComboPicker` / `store.tonightMenuUids()` / `tonightFoot` 联动不变 |
| 按场景找 | 头 40（15.5/800）+ 12 + 5 张 302 × 96、gap 16；标题 27/800 + 副 21；无道数 / 无图标 | 头 `15.5f` + 高 `20f`；`SCENE_CARD_HEIGHT_DP 48`、`SCENE_GAP_DP 8`、5 张 `weight 1`；`FocusableCardView(10f, 1.03f)` + `TvSurfaces.soft(10f)`，内边距 11，标题 `13.5f`/800 + 副 `10.5f` 弱；落点不变（WITHIN_30 / BEGINNER / AIR_FRYER / breakfast / soup） |
| 今日小技巧 | 1576 × 116（788 × 58）；kicker 21 + 标题 32/800 单行 + `查看技巧 ›` 25 / 高 48；不显示摘要；整条可聚焦、focusedScale 1.0 | `TIP_ROW_HEIGHT_DP 58`，`TvSurfaces.tip(13f)`，`setDesignPadding(14, 0, 14, 0)`，`FocusableCardView(13f, focusedScale = 1.0f)`，kicker `10.5f` 弱 + 标题 `16f`/800 单行，右侧药丸 `12.5f` / 高 `TIP_ACTION_HEIGHT_DP 24` / `card_1` + `line_1`（视觉药丸不可聚焦），点击进 `TipActivity`；**无摘要** |
| 左栏 | 栏宽 200（100dp）/ 内缩 72（36dp）；槽 128 × 64（64 × 32）；胶囊横排 icon 24 + gap 4 + 标签 24/700、`min-width 112`（56dp）、内边距 18/12（9/6）、圆角 24（12）；指示条 4 × 32（2 × 16）暖橙、距胶囊 8px、胶囊左缘固定 x = 84 | `RAIL_WIDTH_DP 100`、`RAIL_PAD_LEFT_DP 36` / `TOP 24` / `BOTTOM 9`（品牌标 28dp 顶对齐 y=48px，橙色 `amber_accent` 火焰）；`RAIL_SLOT_WIDTH_DP 64`、`RAIL_SLOT_HEIGHT_DP 32`、`RAIL_CAPSULE_LEFT_DP 6`、`RAIL_ICON_SIZE_DP 12`、`RAIL_ICON_GAP_DP 2`、`RAIL_ITEM_MIN_WIDTH_DP 56`（`minimumWidth`）、`RAIL_ITEM_RADIUS_DP 12`、`RAIL_LABEL_SP 12`；选中 = 深色渐变 `#2C2019 → #201812` + 1px `line_2`，未选中 `t_3`；`installFocusScale(1.04f)` + 聚焦 ring 3px + `surface_focus`；指示条 `Shapes.roundRect(color(R.color.amber_accent), 1dp)` 2 × 16dp；**交互保持按 OK / 点击才切换、焦点移动不切页、不弹确认、切换后焦点留在导航项**（未加回「焦点即切换`） |
| 提示条 | 左缘对齐 248（124dp）；`方向键 浏览/选择` `OK 看做法 · 换一道` `BACK 返回` | `addHintBar(...)` 后 `hintBar.setPadding(dp(RAIL_WIDTH_DP + 24f), 0, dp(SAFE_SIDE_DP), 0)`（`HINT_BAR_LEFT_ALIGN_DP = 124`）；OK 文案改「看做法 · 换一道」；`HintBarView` 的页名 21 / 键帽 21×32 属 R5 写作用域（本轮未改该文件） |
| 留白 | 三区总高 908 ≤ 1004（留 96px） | 三区总高 = 6 + 229 + 16 + (20 + 6 + 48) + 16 + 58 = 399 设计 dp（含顶栏 55 → 454 ≤ 502 可用高），余下留白，不补模块 / 不加卡片 |

### 2. HomeContent 新增纯函数（可单测）

- `HomeContent.HeroFact(value, unit)` + `heroFacts(recipe)` / `heroFacts(minutes, difficulty, calories)`：`约 X` + `分钟` / `★★★★` + `难度` / `N` + `大卡 · 估算`（无时长 → `时长未知`；无热量省略第三项；时长统一用总分钟，保证事实条只占一项不换行）。
- `HERO_TITLE_SP 32f` / `HERO_TITLE_MIN_SP 26f` / `HERO_TEXT_WIDTH_DP 265f`、`HERO_FACT_VALUE_SP 15f` / `HERO_FACT_VALUE_MIN_SP 10.5f` / `HERO_FACT_UNIT_SP 10.5f`、`HERO_FACT_GAP_DP 3f`、`HERO_FACT_DIVIDER_DP 16.5f`。
- `textWidthDp(text, sp)`（粗估宽度）、`heroTitleSp(name)`（32 → 最小 26）、`heroFactsWidthDp(facts, valueSp)`、`heroFactsValueSp(facts)`（15 → 最小 10.5）。

### 3. 测试与构建

- `HomeContentTest` 11 → **14 条**：新增 `heroFactsSplitNumberAndUnit`、`heroTitleFitsForAllRecipes`（374 道全部 ≥ 26 设计 sp 且估宽 ≤ 265）、`heroFactsFitForAllRecipes`（374 道全部在 10.5–15 设计 sp 内放得进 265）。
- `UiComplianceTest` 16 → **17 条**：新增 `homeMatchesEmberWarmDesign`（Hero / 一桌菜 / 场景 / 小技巧 / 左栏 / 顶栏 / 提示条 / 三区总高 / 字号下限 26+ 断言）；同步本轮改动：`homeFollowsV040Design`（`buildSceneCard` / 小技巧内边距 / 焦点链命名 / 「看做法」主按钮）、`sharedSafeAreaAndBottomMarginConstantsAndUsage`（左栏 24 顶部 / 常量）、`leftRailSwitchesOnOkOrClickOnly`（OK 文案 `看做法 · 换一道`）、`leftRailLabelsAreNotTruncated`（横排 gap 2 / 槽内 leftMargin 6）。
- **并行同步**：R3 / R4 / R5 同目录落盘导致 4 条旧断言与源码不符，按各自新设计同步（`RecipeCardView` 副标题 `R.color.t_2`、`RESULT_BOTTOM_GAP_DP` 14 → 31 区间、`CatalogActivity` `SIDEBAR_WIDTH_DP = 176f`、`DetailActivity` 主按钮 `12.5f`）。
- 离线 `:app:testDebugUnitTest --tests …HomeContentTest --tests …UiComplianceTest` → `HomeContentTest tests=14 failures=0`、`UiComplianceTest tests=17 failures=0`（日志 `build-logs\r2-home-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL in 18s`（日志 `build-logs\r2-home.log`）；APK 内 dex 含 `HeroFact` / `photoGlow` / `primaryButtonStates` / `heroFactsValueSp` / `RAIL_CAPSULE_LEFT_DP` / `TIP_ROW_HEIGHT_DP`；**未复制 / 未覆盖 `02-apks` 任何 APK**。

### 4. 遗留 / 交接

1. **`HintBarView` 字号与键帽**（页名 21、键帽 21 / 高 32）在 R5 写作用域（`ui/HintBarView.kt`），本轮只从 `MainActivity` 设了首页提示条左缘 124 设计 dp / 右缘 48 设计 dp 的内边距；如 R5 改了 `HintBarView` 内部 padding，首页的 `setPadding` 会在 `addHintBar` 之后覆盖首页实例（其它页不受影响）。
2. **照片暖晕近似**：`TvSurfaces.photoGlow(radius 10, spread 10)`（设计 `0 0 60px 10px rgba(240,154,76,.26)`，30 设计 dp 模糊）；光晕 View 比封面大 20 设计 dp 并居中垫在下方，hero `clipChildren = true` 对齐 `overflow:hidden`，不占布局宽度、不外溢到邻卡。
3. **Hero 背景暖光**：沿用 R1 `TvSurfaces.hero`（右上 240 设计 dp 暖光），未另做居中径向光。
4. 未上机（按约定不操作盒子）；真实字体下的 hero 事实条 / 菜名换行余量、左栏横排胶囊观感待主盒截图复验（proposal §6.1 第 5 步）。
5. 其他页（详情 / 搜索 / 分类 / 收藏 / 设置 / 控件）由 R3 / R4 / R5 负责；`Widgets.primaryPill / ghostPill` 仍被更新提示条使用（只改传入字号 10.5 → 12.5，未改 Widgets）。

## v0.5.0-dev Wave 2 · R3 详情视觉「炉火暖光」：Detail* 按 detail 效果图落地

> 按 `design/v050-redesign/detail.png` + `proposal.md` §3.2 / §6 #11–#14 / §7 落地详情页。只改 `DetailActivity.kt`、`ui/DetailContent.kt`、`ui/DetailSections.kt`、`ui/DetailSourceDialog.kt`、`test/.../ui/DetailContentTest.kt`（`ui/DetailTipPicker.kt` 无需改）；未动 MainActivity / SearchActivity / Widgets / TvSurfaces / EmberBackdrop / TvActivity / UiComplianceTest / data / logic / build.gradle.kts / AndroidManifest.xml / 374 数据 / GenTV 面板与深链；未 git、未操作盒子、未覆盖 `02-apks`。

### 1. 背景（`DetailActivity`）

- 删掉 `root.background = pageBackground()` 与整个 `pageBackground()`（原不透明 `#19130F → #120E0B` 渐变 + 右上光，会盖住 R1 的 EmberBackdrop），连带删除 `GLOW_WIDTH_DP` / `GLOW_HEIGHT_DP` 与 `GradientDrawable` / `LayerDrawable` import；屏底交回 `TvActivity.newRoot()` 挂的 `EmberBackdrop`（`root.background` 不受 `removeAllViews()` 影响）。

### 2. Hero（§6 #11）

| 项 | 落点（设计 dp / 效果图 px） |
|---|---|
| 顶栏 | 高 `TOP_BAR_HEIGHT_DP = 24f`（48px）；`‹ 返回` `Widgets.ghostPill(..., 12f)`；面包屑 12 设计 sp `text_tertiary`，间距 8dp |
| 封面 | 250 × 140.5 设计 dp（500×281px），圆角 `COVER_RADIUS_DP = 10f`（20px）；新增私有 `CoverGlowFrame`（`TvSurfaces.photoGlow(radius, spread=26dp)` 画在封面**外侧**、不改布局尺寸）+ 1px `line_2` 描边（等于效果图 `border: 1px solid`） |
| 菜名 | `TITLE_SP = 29f`（58px）800 / 行距 1.1 / 字距 0.03em，`maxLines = 1`（真实数据最长菜名 10 字 = 580px < 1196px，不截断） |
| 元信息 | `META_SP = 11.5f`（23px）`on_surface_variant` 单行，`top 4dp`；文案仍走 `DetailContent.metaLine`（缺失时长「时长未知」） |
| 简介 | 12.5 设计 sp（25px）× 2 行、行距 1.5、`maxWidth = SUMMARY_MAX_WIDTH_DP = 575f`（1150px）、`text_desc` |
| 动作行 | 高 `ACTION_HEIGHT_DP = 26f`（52px）、间距 7dp；`加入今晚菜单` `Widgets.primaryPill(..., 12.5f)`（默认焦点，已加入 `✓ 已在今晚菜单`）· `收藏` `ghostPill(..., 12.5f)` · `来源与许可 ›` 10.5 设计 sp（21px）`text_tertiary` 文本链（`left = 10dp`） |

### 3. 正文两块（§6 #12 / #13）

- **左卡「必备原料」**（宽 `LEFT_COLUMN_WIDTH_DP = 250f` = 500px）：份量提示 10.5 设计 sp（21px）`text_tertiary` 挂 `必备原料` 旁；**合并两层列表** —— `DetailContent.mergedIngredientRows(recipe, amountEntries(recipe))`：有 ITEM 时以用量行为主（食材名 + 克数一体，12.5 设计 sp / 1.35 行距、`· ` 小圆点弱文字色 + 正文主文字色、上下各 2dp）；GROUP 若其实是食材（如「小葱挽成结」命中 `ingredients` 的「小葱」）升级为正文行，否则作低权重分组小标（21px `t_3`）；NOTE 21px `t_3`；一条 ITEM 都没有时回退 `ingredientNames` 食材名列表。工具（118 道菜有）压成末尾一行 21px `工具：A · B`，多数菜不占行。用真实数据核对：**可乐鸡翅 = 9 行全是正文 ITEM**（9 行 = 462px 一屏看全）。
- **右卡「操作步骤」**（宽 1204px）：头行 22dp = `操作步骤` 16 设计 sp（32px）800 + 右 `共 N 步 · 附注 M 条` 21px `t_3`（`DetailContent.stepCountLine`，附注条数 = `noteItems` 清洗后条数；无附注只写步数、无步骤不显示）；步骤正文 12.5 设计 sp（25px）/ 行距 1.4、编号列 `STEP_NUM_WIDTH_DP = 20f`（40px）+ 间距 `STEP_NUM_GAP_DP = 6f`（12px），编号 12.5 设计 sp 700 `t_3`、`maxLines = 1`（两位数不换行）；时间 / 火力仍走 `StepSpans` 行内加粗（未新增右侧 tag 列）；多阶段菜 `StepCopy.sectionHeading` 插 `阶段 S · 标题`（13.5 设计 sp = 27px）；`附加内容` 低权重（21px `on_surface_variant`）；步骤末尾一行 21px `小技巧：… ›`（可聚焦 → `TipActivity`）；不截断、可自然滚动。
- 右卡内容仍由 `DetailSections.rightColumn` 返回 `DetailRightColumn(root, tipView)`，焦点链未改。

### 4. 两栏高度自适应（§6 #14）

- 卡片底（`TvSurfaces.card(context, 13f)`）+ 内边距（`COLUMN_PAD_H = 12f` / `COLUMN_PAD_V = 10f`，对照 `.col { padding: 20px 24px }`）**移到内层 root**（`DetailSections.columnRoot`，左卡 = `leftColumn` 根、右卡 = `right.root`）；外层 `FocusableScrollView` 透明、去 padding、`isFillViewport = false` + `WRAP_CONTENT`（`columns.addView(leftScroll/rightScroll, … WRAP_CONTENT)` 两行原样保留）→ 短内容卡片随内容收短、长内容在剩余高度内滚动。
- 焦点环改画在外层滚动容器的 `foreground`（`ring #FFB37A` 1.5 设计 dp = 3px，画在内容之上；短内容时与卡片同框、长内容时框住可见区），不放大。

### 5. 来源与许可弹层（`DetailSourceDialog`）

只换 token / 字号，内容与滚动、焦点归还逻辑不变：副标题 → 21px `t_3`，行标签 10 → 10.5 设计 sp（21px），行值 11.5 → 12.5 设计 sp（25px / 行距 1.4），`关闭` 药丸 11.5 → 12.5 设计 sp；面板底仍 `TvSurfaces.card(context, 13f)`。

### 6. 纯函数新增（`DetailContent`）

`ingredientNames` / `toolItems` / `toolLine` / `mergedIngredientRows` / `ingredientRows` / `noteItems` / `stepCountLine`（原 `crumb` / `metaLine` / `summary` / `servingHint` / `amountEntries` / `cleanInline` / `tipLine` / 按钮文案全部保留，语义未变）。

### 7. 测试与构建

- `DetailContentTest` 新增 5 条（合并原料行优先用量 / 真分组小标保持低权重 / 无用量回退食材名 + 工具行 / `toolLine` 走 `tools[]` / `stepCountLine` 步数与附注）→ **16 条全绿**。
- 离线 `:app:testDebugUnitTest` → **243 条全绿**（0 failures / 0 errors / 0 skipped；`DetailContentTest` 16、`UiComplianceTest` 17），日志 `build-logs/r3-detail-test.log`。（`UiComplianceTest.cookingModeFullyRemovedFromMain` 原断言 `Widgets.primaryPill(this, DetailContent.tonightLabel(false), 12f)` 随正文字号升到 12.5 设计 sp，已由 R2 同步为 `12.5f` 并兼容两种写法。）
- 离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**，日志 `build-logs/r3-detail.log`；未复制 / 未覆盖 `02-apks` 任何 APK。

### 8. 遗留

1. 主盒截图验收（详情 3 张：步骤少 / 步骤多「宫保鸡丁」/ 来源弹层）由协调者统一执行；本轮未装盒。
2. 封面 1px `line_2` 描边与暖晕由 `DetailActivity` 内的 `CoverGlowFrame` 画出（`RecipeCoverView` 归 R5，未改）；若后续 `RecipeCoverView` 原生支持描边可回收该容器。
3. `Widgets.primaryPill / ghostPill` 未改用 `TvSurfaces.primaryButtonStates`（`Widgets.kt` 归 R5）；`DetailContent` 的 `mergedIngredientRows` / `stepCountLine` 可直接被后续页面复用。

---

## v0.5.0-dev Wave 3 · F2 详情：焦点顺序 / 滚动阅读 / 提示条一致 / 焦点框不压字 / 去卡片描边（手测必修 §11.5–§11.7）

> 依据：`collab\run_ac674e8d8ebd\specs\v050-lean-redesign.md` §11 第 5、6 条及第 7 条详情部分（该 spec 文件当前工作树未落盘，按任务书条目执行）。
> 写作用域：`DetailActivity.kt` / `ui/DetailContent.kt` / `ui/DetailSections.kt` / `ui/DetailSourceDialog.kt` / `test/.../ui/DetailContentTest.kt`（`DetailTipPicker.kt` 无需改）。
> 未改：MainActivity / HomeContent / UiComplianceTest / SearchActivity / Catalog / Collection / Settings / TipActivity / Widgets / TvSurfaces / EmberBackdrop / TvActivity / colors / data / logic / build.gradle.kts / AndroidManifest / 374 数据 / GenTV 面板与深链；未 git、未操作盒子、未覆盖 `02-apks`；版本保持 vc15 / 0.5.0-dev。

### 1. 焦点顺序（§11.5）

- 默认焦点仍为「加入今晚菜单」（`tonightBtn.post { if (!tonightBtn.isFocused) tonightBtn.requestFocus() }` 保留）。
- 动作行（加入今晚菜单 / 收藏 / 来源与许可）**↓ 一律先落「操作步骤」阅读区** `rightScroll`（`tonightBtn/favBtn/sourceLink.nextFocusDownId = rightScroll.id`）。
- 阅读区 = `FocusableScrollView`：获焦后 ↑↓ 直接滚动（每次 35 设计 dp），**不再画焦点环**（删除 `styleColumn` 的 foreground 焦点环，`foreground = null`）→ 正文上不出现「选中一段字」的框；当前可滚动由提示条 `方向键 滚动步骤` 提示。
- 只有阅读区已滚到末尾、`canScrollVertically(1) == false` 交还 ↓ 时，才按 `rightScroll.nextFocusDownId = tipView.id` 轮到步骤末尾「小技巧」行；从动作行不会再直接落到该细条；左栏（原料）↓ 也先回到步骤区，不再直落小技巧。
- 左栏原料与右栏步骤 ◀▶ 互通（同为无环阅读区，提示 `方向键 滚动原料`）；小技巧行 ↑ 回阅读区、← 回原料栏。

### 2. 底部提示条与焦点一致（§11.6）

- 新增纯函数 `DetailContent.hintsFor(area, inTonightMenu, favorite)` + `enum DetailFocusArea { BACK, TONIGHT, FAVORITE, SOURCE, INGREDIENTS, STEPS, TIP }`；`DetailContent.downFocusChain(hasTip)` 表达向下焦点链（TONIGHT → STEPS → TIP）。
- `DetailActivity.bindHints(view, area)` 包装（不覆盖 `installFocusScale` / 链接自身的焦点动效监听）+ `refreshHints()`（`updateStateButtons` 末尾也会刷新，按钮文案变了提示同步）。
- 文案：`OK 加入今晚菜单`（已加入 → `OK 移出今晚菜单`）/ `OK 收藏`（已收藏 → `OK 取消收藏`）/ `OK 查看来源与许可` / `方向键 滚动步骤` / `方向键 滚动原料` / `OK 查看小技巧` / `OK 返回`，各区域都带 `BACK 返回`；默认焦点不再写误导的「加入今晚菜单 · 收藏」。21px 与 `HintBarView` 样式未动，右端仍 `菜谱详情 · 离线`。

### 3. 焦点框不压字（§11.6）

- 详情按钮 / 链接内边距覆盖为左右 14 / 上下 6 设计 dp（`PILL_CONTENT_PAD_H_DP/V_DP`）：`tonightBtn`（`Widgets.primaryPill(this, DetailContent.tonightLabel(false), 12.5f)` 原字面保留）、`favBtn`、`sourceLink`（原 7/4 → 14/6）；药丸高仍 26 设计 dp（52px，25px 字 + 24px 内边距 = 49px 不裁字）。
- 小技巧行内边距 4/4 → `DetailSections.TIP_PAD_H_DP 8f / TIP_PAD_V_DP 7f`，圆角 9 设计 dp，聚焦 = `surface_focus` 底 + ring 3px（读起来是一条按钮而不是被选中的正文行）。
- 来源弹层「关闭」药丸内边距 14/6、高 24 → 26 设计 dp。

### 4. 详情观感（§11.7 详情部分）

- 两栏卡片**不再描边**（去掉 `TvSurfaces.card`）：左「必备原料」`card_1 → card_0`（次级面），右「操作步骤」`card_2 → card_1`（稍亮主面）；与更沉的屏底（F4 的 bg_0）拉开底 / 卡 / 图三层明暗；全页只保留封面那一圈 1px `line_2` 描边 + 暖晕。
- 字阶：栏头 16 → 17 设计 sp（34px）800；**步骤正文 12.5 → 13.5 设计 sp（27px）/ 行距 1.45**，编号 13.5 设计 sp `t_2` 加粗，时间 / 火力仍走 `StepSpans(keywordBold = true)` 行内加粗；原料行 12.5 设计 sp / 1.4 行距；辅助 10.5。
- 成品大图 250×140.5 → 264×148.5 设计 dp（528×297px，16:9），Hero 高 147 → 152 设计 dp；菜名 29 → 32 设计 sp（64px，与首页 Hero 同档），简介最大行宽 575 → 560 设计 dp。
- 来源弹层面板改无描边 `card_2 → card_0` 渐变（遮罩已压暗底层）；未新增模块 / 卡片。

### 5. 测试 / 构建

- `DetailContentTest` 16 → **19 条全绿**（新增 `downFocusChainEntersReadingAreaBeforeTipRow` / `hintsFollowFocusedControl` / `focusRingPaddingAndBorderlessCardsMatchLeanRedesign`），快照 `build-logs/f2-results/TEST-...DetailContentTest.xml`，日志 `build-logs/f2-detail-test.log`。
- 离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**，日志 `build-logs/f2-detail.log`。
- 离线 `:app:testDebugUnitTest` → **257 条 / 2 failures**（快照 `build-logs/f2-results-full/`，日志 `build-logs/f2-detail-test-all.log`），两条失败都不在本轮写作用域：`UiComplianceTest.homeFollowsV040Design`（F1 首页）与 `UiComplianceTest.emberWarmVisualFoundationTokensBackdropAndSurfaces`（colors.xml `bg_0` 已被 F4 调成 #0B0908，断言仍写 #100D0B）。详情相关断言（`cookingModeFullyRemovedFromMain` / `emptyStatesCopyAndCardMetaCleanup` / `hintBarRightTextsAreFunctionalStatusNotDesignLabels` / `sharedSafeAreaAndBottomMarginConstantsAndUsage`）全过。
- 并行说明：多个 worker 同时跑 Gradle 会互相删 `app/build`（`Unable to delete directory kotlin-classes` / `Failed to clean up output files`），本轮用重试跑通，未改任何共享构建配置。

### 6. 遗留

1. 主盒实机观感（步骤少 / 步骤多 / 小技巧聚焦 / 来源弹层）未验，按约定不操作盒子。
2. `UiComplianceTest` 两条失败需 F1 同步（首页断言 + colors `bg_0`），本轮未改该文件。
3. 阅读区无焦点环时完全靠提示条提示当前可滚动，主盒上若觉得反馈偏弱，可后续在卡片左缘加极小指示（本轮按 §11.5「不要画焦点环在正文上」未加）。

## v0.5.0-dev 手测必修 · Worker F1 首页（焦点同步 / 一桌菜三列一致 / 几何邻接 / 默认焦点与提示条 / 首页观感）

> 依据：`collab/run_ac674e8d8ebd/specs/v050-lean-redesign.md` §11 第 1、2、3、6 条 + 第 7 条首页部分（`task-050-f1-home-fixes.md`）。
> 写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`、`test/.../ui/UiComplianceTest.kt`（UiComplianceTest 由 F1 独占同步）。未改 Detail* / SearchActivity / Catalog / Collection / Settings / Widgets / TvSurfaces / EmberBackdrop / TvActivity / colors.xml / data / logic / build.gradle.kts / AndroidManifest / 374 数据 / GenTV；未 git、未操作盒子、未覆盖 `02-apks`；版本保持 vc15 / 0.5.0-dev。

### 1. 对照 §11 修复

1. **焦点与页面同步（§11.1）**：`HomeContent.restoreFocusTag(currentTag, lastContentTag)`（纯函数）—— 返回首页时焦点停在左栏任一项（如从分类页 BACK 时残留的 `rail:catalog`）→ 目标改为主内容默认焦点 `hero_detail`（Hero「看做法」），左栏选中 / 焦点态回到「推荐」；焦点丢失 → 回上次内容区 tag 或默认「看做法」；内容区焦点保持（从详情返回保留原焦点）。`MainActivity.onResume` 的 `root.post` 用该函数做 `restoreHomeFocusTag`；`wireRailFocus()` 让左栏六项上下只在栏内移动、→ 回 Hero「看做法」，仍只在 OK / 点击切页（无焦点即切换，无 onFocusChange 切页）。
2. **一桌菜三列一致（§11.2）**：`HomeContent` 新增固定尺寸常量 `TABLE_COL_WIDTH_DP = 232/3 = 77.33`（270 − 13×2 − 6×2 等分）、`TABLE_COVER_ASPECT = 16/9`、`TABLE_COVER_HEIGHT_DP = 43.5`、`TABLE_NAME_LINES = 2` / `TABLE_NAME_HEIGHT_DP = 32.5`（12.5 设计 sp × 1.3 × 2）、`TABLE_SUB_HEIGHT_DP = 27.3`、`TABLE_TEXT_INSET_DP = 6`、`TABLE_ITEM_HEIGHT_DP = 116.3`。`renderTable()` 三列等权固定宽 + 卡片固定高（`FocusableCardView` 8dp 圆角 / 1.03×），封面 16:9 固定高（去 line_1 描边），菜名 `maxLines=2` + 固定两行高 + 垂直居中（单行菜名也占两行，卡片高度不跳），副信息固定其下（两行高 + 左右 / 底 6 设计 dp 内边距 → 焦点环 / 放大不压字、不溢出卡片）；空位占位列同宽同高。
3. **方向键几何邻接（§11.3）**：`HomeContent` 新增 `FocusRect` + `focusBelow / focusUp / focusRight / focusLeft`（矩形中心：↓↑ 同列优先 `dy + 2·dx`；→← 只认中心在右侧 / 左侧 + 垂直重叠 ≥ 50% + 边缘间隙 ≤ 64 设计 dp；无候选返回 -1）。`MainActivity.applyGeometryFocus()` 在每次渲染 + 全局布局后取各可聚焦控件的 `getLocationInWindow` 矩形重接 nextFocus（候选：Hero 2 按钮 / 换一桌 / 3 道菜 / 5 个场景 / 小技巧），无合法目标（含「换一道」→ 右侧无对齐列）`nextFocus = 自身 id` 原地停住，不回绕、不跨列乱跳；顶层 `wireFocus()` / 全局布局监听触发，`homeContent` 布局变化自动重算（签名去重）。Hero ↑ → 顶部搜索、← → 左栏「推荐」保留；更新提示条显示时 Hero ↑ 不被几何覆盖。
4. **默认焦点 + 提示条一致（§11.6）**：`DEFAULT_FOCUS_TAG = hero_detail`，冷启动 `heroDetailBtn.post { requestFocus(); updateHint(DEFAULT_FOCUS_TAG) }`；`HomeContent.okHint(tag, tableActionLabel)` / `hintHints(tag)` 纯函数：默认 / 看做法 → `看做法`；换一道 → `换一道`；一桌菜 → `打开菜谱`；场景 / 左栏 → `打开`；小技巧 → `查看技巧`；顶栏搜索 → `搜索`；换一桌 / 清空 → `换一桌 / 清空`。所有内容 / 左栏 / 顶栏焦点回调统一走 `onHomeFocus(tag)` → `updateHint(tag)`（`HintBarView.setHints`，文字仍走 HintBarView 10.5 设计 sp = 21px），彻底删掉首页写死的「OK 看做法 · 换一道」。
5. **首页观感（§11.7 首页部分）**：去边框 —— 左栏底 / 品牌标 / 选中胶囊去描边，顶栏搜索胶囊、换一道、换一桌药丸默认态去 line_1 线，Hero / 一桌菜封面不再叠 MainActivity 重描边（仅保留 `RecipeCoverView` 极淡 `photo_edge`），场景小卡从 `TvSurfaces.soft`（hairline）改无描边 `card_1 → card_0` 渐变，一桌菜页脚去掉分隔线。
   拉开层级 / 主角突出 —— Hero 成品图 204×145.5 → **204×158 设计 dp**、暖晕 10 → 12 设计 dp，Hero / 一桌菜 / 场景卡用 card_2 / card_1 / card_0 明暗分层（无卡套卡）；三区间距 `ROW_GAP_DP` 16 → **20 设计 dp**（三区总高 407 ≤ 可用 447，仍留白不补模块）；一桌菜图片与菜名成为卡片主角（卡片自身无背景，直接落在 `TvSurfaces.card` 上）。不加模块 / 卡片。

### 2. 测试 / 构建

- `HomeContentTest` 14 → **19 条**：新增 `tableCardHasFixedColumnsCoverAndTwoLineHeights`、`focusBelowPicksGeometricallyAlignedNeighbour`（第 3 道 ↓ → 汤与粥 / 第 1 道 ↓ → 早餐 / 小技巧 ↓ 原地）、`focusRightNeverWrapsOrJumpsAcrossColumns`（换一道 → 不回看做法 = -1；右移不左移；桌内 / 场景 / ↑← 对称）、`defaultFocusIsHeroPrimaryAndHintFollowsFocus`、`returnHomeFocusSyncsWithCurrentPage`。
- `UiComplianceTest` 17 条同步：`homeFollowsV040Design`（几何邻接断言替换旧顺序焦点链；colors 改按 token 映射校验）、`leftRailSwitchesOnOkOrClickOnly`（返回首页焦点同步 + 动态提示条断言）、`homeMatchesEmberWarmDesign`（统一两行高 / 固定尺寸常量 / 内边距 / 场景卡无描边 / 新行距）、`emberWarmVisualFoundationTokensBackdropAndSurfaces`（改为 token 存在 + 旧名映射 + 明暗层级 + 签名校验，适配 F4 全局视觉调色）。
- 离线 `:app:testDebugUnitTest`（全量）→ **BUILD SUCCESSFUL，257 条全绿（0 failures / 0 errors / 0 skipped）**，其中 `HomeContentTest` 19、`UiComplianceTest` 17；日志 `build-logs/f1-home-test-all.log`（相关子集 `build-logs/f1-home-test.log`）。
- 离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**，日志 `build-logs/f1-home.log`。

### 3. 遗留 / 说明

1. 主盒真机观感 / 方向键手感（几何邻接在 1080p 实屏、不同滚动位置、今晚菜单 3 道 vs 少于 3 道、更新提示条共存）未上机验证（按约定不操作盒子）；几何函数与 nextFocus 逻辑已单测覆盖，真机若某列像素偏差导致落点不同可调 `FOCUS_EDGE_GAP_DP` / `FOCUS_COLUMN_PENALTY`。
2. 首页观感依赖 F4 的全局视觉（colors / TvSurfaces / Widgets / FocusableCardView 仍在并行改动）；`UiComplianceTest` 的全局视觉断言已按当前工作树同步，若 F4 后续再调色调（token 值）需保持旧名映射与 card_0 > bg_0 的明暗关系。
3. 数据包更新提示条（banner 的「更新 / 稍后」按钮）焦点未单独配动态 OK 文案（沿用进入前提示条文案），如需可后续按 tag 补齐。

## v0.5.0-dev 手测必修 · F3 搜索页（默认焦点 / 提示条一致 / 观感）

> 按 `specs/v050-lean-redesign.md` §11（第 4、6 条及 7 条搜索部分）落盘。只改 `SearchActivity.kt`、`logic/SearchQueries.kt`、`test/.../logic/SearchLogicTest.kt`；未动 MainActivity / Detail* / UiComplianceTest / Catalog / Collection / Settings / Tip / Widgets / TvSurfaces / EmberBackdrop / TvActivity / colors / data / build.gradle.kts / AndroidManifest.xml / 374 数据 / GenTV 面板与深链；未 git、未装盒、未覆盖 02-apks；版本仍 vc15 / 0.5.0-dev。

### 1. 默认焦点（§11.4）
- 根因：`buildContent()` 把「返回」最先加入已挂载的根视图，系统自动把默认焦点给了它；旧代码 `firstKeyView?.post { if (currentFocus == null) … }` 因 `currentFocus` 已非空而永不纠正。
- 改为 `applyInitialFocus(...)` 立即请求 + `root.post { applyInitialFocus(initialFocus) }` 布局后再兜底（去掉 `currentFocus == null` 守卫）：空输入 / 预填无结果 → 键盘首键 **Q**；深链 `q=` 预填且有结果 → **输入条**（按 ↓ 直接进第一条结果）。策略为纯函数 `SearchHintPolicy.initialFocus(hasPrefill, hasHits)`。
- 「返回」仍可聚焦（`Widgets.backPill`，OK 返回 / BACK 退出），但 ↓ 直接进键盘（不再穿过两行热门词）、→ 进输入条。
- 方向键链保持：键盘最上行 ↑ → 结果 / 热门；结果首行 / 热门首行 ↑ → 输入条；结果末行 / 热门末行 ↓ → 回键盘；BACK 语义保持 结果 → 键盘 → 退出（`SearchBackPolicy` 未变）。热门 chip 点击后焦点显式交给第一条结果（无结果回键盘），不再落到「返回」。

### 2. 提示条一致（§11.6）
- 新增 `SearchHintPolicy`（`SearchFocusTarget`：BACK / INPUT / KEYBOARD / HOT / RESULT / NONE）：`hints(target)` 与 `hintLine(target)` 给出各焦点落点文案：
  - 键盘 `OK 输入 · 方向键 移动 · BACK 退出`；结果 `OK 打开 · ↑ 回键盘 · BACK 返回`；热门 `OK 搜索 · BACK 回键盘`；输入条 `OK 键盘 · ↓ 下移 · BACK 返回`；返回 `OK 返回 · ↓ 进键盘`；无焦点 `方向键 移动 · OK 选择 · BACK 返回`。
- `SearchActivity` 持有 `hintBar: HintBarView`，用 `root.viewTreeObserver.addOnGlobalFocusChangeListener` 监听全局焦点变化 → `updateHintBar(newFocus)`；结果行 / 热门 chip 以 `tag`（`TAG_RESULT` / `TAG_HOT`）区分（不新增控件），相同目标不重复刷新；`onDestroy` 摘掉监听。默认焦点（键盘 Q）下提示条即键盘那一套。

### 3. 观感（§11.7 搜索部分）
- 减少深棕叠深棕与多余描边：搜索页不再引用 `line_1` / `line_2`（旧：键帽 29 圈 line_2 描边、结果行 / 标签 / 输入条 / 热门 chip 各一圈 line_1）。
- 拉开层级（底 → 键盘台 → 键帽 → 结果卡 → 焦点）：页面底 EmberBackdrop（不变）→ 键盘停靠台 `bg_sunken` + 1 条 `outline` 细分隔线 → 键帽 `card_0` 实底（无逐键描边）→ 结果卡 `card_1 → card_0` 轻渐变无描边 → 焦点 `card_2` + ring #FFB37A。
- 文字层级：输入条 17 设计 sp/700 `t_1`（card_1 实底无描边，聚焦 card_2 + ring，占位符 t_3）；菜名 12.5 设计 sp/700 `t_1`；命中标签改为 `card_2` 实底无描边 + `t_2`（每行仍只一个）；副信息退到 `t_3`；「热门搜索」小标题 12.5 设计 sp `t_2`；热门 chip `card_1` 实底无描边（文字 13 设计 sp `t_1`）。
- 保持：26 键阶梯对称居中（`QwertyLayout` 未动）、热门仅空态一次、结果区严格裁剪与键盘隔离、单命中标签、封面 52×29、行高 46 / 间距 4 / 底部 31、无新增模块 / 控件。

### 4. 测试与构建
- `SearchLogicTest` 13 → **16 条**：新增 `searchDefaultFocusLandsOnKeyboardOrInputNeverBack`、`searchHintBarFollowsFocusTarget`、`searchLeanRedesignRemovesExtraStrokesAndLiftsHierarchy`；`searchPageFollowsV050EmberWarmDesign` 的 token 断言同步去掉 line_1 / line_2。
- 离线 `:app:testDebugUnitTest`（SearchLogicTest + UiComplianceTest 搜索 / 提示条 / 安全区 4 条）+ `:app:assembleDebug` → **BUILD SUCCESSFUL in 2m 5s**；`SearchLogicTest tests=16 failures=0`、搜索相关 `UiComplianceTest tests=4 failures=0`，日志 `build-logs/f3-search.log`（另留 `build-logs/f3-search-test.log`）。
- 并行注记：期间 F1 / F4 在同工作树改 MainActivity / HomeContent / colors.xml，全量 UiComplianceTest 另有 4 条主盒 / 色值断言暂红（`leftRailSwitchesOnOkOrClickOnly`、`homeMatchesEmberWarmDesign`、`homeFollowsV040Design`、`emberWarmVisualFoundationTokensBackdropAndSurfaces`），均不在搜索页断言内，由 F1 / F4 收口。

### 5. 遗留
1. 未装盒 / 未截主盒图（按约定不操作盒子）：进入搜索首焦点是否落在 Q 键、提示条随焦点切换、键盘台 / 结果卡 / 键帽明暗层级需主盒截图复验。
2. 结果态提示条按反馈原文保留 `↑ 回键盘`（实际方向键：结果末行 ↓ 回键盘、首行 ↑ 进输入条），如需与实际按键一致可改为 `↓ 回键盘`。
3. F4 调整 colors.xml 数值后，搜索页只用 token 名（`card_0 / card_1 / card_2 / bg_sunken / outline / t_1 / t_2 / t_3 / ring`），自动跟随新色值。
---

## v0.5.0-dev Wave 2 · F4 手测必修：焦点框内边距 + 观感层级 + 分类/收藏/设置/技巧

> 依据：`v050-lean-redesign.md` §11.5（分类页卡片焦点环压到「约 30 分钟 · 难度 ★★★」）与 §11.7（观感单调、深棕卡片叠深棕卡片、边框多、层级弱）。
> 写作用域：`ui/RecipeCardView.kt`、`ui/RecipeCoverView.kt`、`ui/ContinuousRecipeGrid.kt`、`ui/Widgets.kt`、`ui/HintBarView.kt`、`ui/FocusableCardView.kt`、`CatalogActivity.kt`、`CollectionActivity.kt`、`SettingsActivity.kt`、`TipActivity.kt`、`res/values/colors.xml`、`ui/TvSurfaces.kt`、`ui/EmberBackdrop.kt`、`ui/TvActivity.kt`，新增测试 `ui/CardFocusVisualTest.kt`。
> 未改：MainActivity / HomeContent / Detail* / SearchActivity / data/ / logic/ / build.gradle.kts / AndroidManifest.xml / 374 数据 / GenTV 面板与深链 / `UiComplianceTest.kt`（F1 独占）。版本仍 `versionCode 15` / `0.5.0-dev`；未 git、未操作盒子、未覆盖 `02-apks`。

### 1. §11.5 焦点框压字（统一到所有卡片）

- **根因**：`RecipeCardView` 原内容贴卡片边界（只有底部 4 设计 dp padding），`FocusableCardView` 的 ring（1.5 设计 dp）+ 外发光（3.5 设计 dp，合计从边界向内探 5 设计 dp）直接压在封面 / 副信息边缘。
- **修法（`RecipeCardView.kt`）**：卡片内容四周留内边距 `CARD_PAD_H_DP = 7f` / `CARD_PAD_TOP_DP = 6f` / `CARD_PAD_BOTTOM_DP = 7f`（设计 dp），均大于 `RING_INTRUDE_DP = 5f`（ring 1.5 + glow 3.5）→ 焦点环 / 外发光只落在内边距里，**不再压封面、菜名、「约 30 分钟 · 难度 ★★★」**；`onMeasure` 按「实测宽 − 左右内边距」算 16:9 封面高；`focusedScale = 1.04f`（≤1.04）；卡片**无底色、无描边**（图片本身当主角）。封面与菜名间距 `NAME_TOP_DP = 3f`，菜名区 21 / 副信息区 17 设计 dp 固定高度 + 垂直居中（不裁字）。
- **不裁切**：网格行 / 列间距仍 8 设计 dp（半距 4 设计 dp = 8px > 1.04 放大每侧溢出 ≈2.9 设计 dp）；`RecyclerView` 顶部 4 / 底部 10 设计 dp 内边距、`clipChildren = true`（滚动不盖 chips / 标题）；卡片高 ≈138 设计 dp（与改前一致），首屏 2 整行 + 第 3 行约 90% 可见（连续滚动）。
- **一致范围**：分类 / 收藏 / 最近共用 `ContinuousRecipeGrid` → `RecipeCardView`；`FocusableCardView` KDoc 写明「内容必须用内边距留 ≥6 设计 dp」；搜索页结果行是 `FocusableRowView`（由 F3 的 SearchActivity 自己设内边距，本轮未改 SearchActivity）。

### 2. §11.7 观感层级（全局 token + 组件实现同步）

- **colors.xml（旧名保留，值整体拉开）**：

| token | 旧 | 新 | 说明 |
|---|---|---|---|
| `bg_0` / `bg` / `bg_sunken` | `#100D0B` | `#0B0908` | 屏底更沉（暖黑），不再深棕叠深棕 |
| `bg_1` | `#1A130E` | `#17110D` | 顶部渐层起点 |
| `card_0` / `surface` | `#1D1714` | `#221A15` | 卡片底（比底亮约 18 级） |
| `card_1` | `#251C17` | `#2E221A` | 卡片上缘 / 抬升（+9 级） |
| `card_2` / `surface_focus` | `#2D211A` | `#3D2C20` | 高亮 / 聚焦（+11 级） |
| `line_1` / `card_line` | `#1AFFECD6` (10%) | `#14FFECD6` (8%) | 弱描边更淡 |
| `line_2` | `#33FFECD6` (20%) | `#2EFFECD6` (18%) | 强描边更淡 |
| `card_line_soft` | `#12FFECD6` | `#0DFFECD6` (5%) | 极淡 divider / hairline |
| `t_1` / `on_surface` | `#FFF4E8` | `#FFF5EA` | 主文字 |
| `t_2` / `on_surface_variant` / `text_desc` | `#D9C7B5` | `#D8C6B3` | 次文字 |
| `t_3` / `text_tertiary` | `#A99684` | `#A3917E` | 弱文字 |
| `pill_bg` | `#251C17` | `#2E221A` | = card_1 |
| `scene_bg_top` / `scene_bg_bottom` | `#1A130E` / `#100D0B` | `#17110D` / `#0B0908` | 同 bg_1 / bg_0 |
| `hint_bar_bg` | `#0E0A08` | `#080605` | 提示条更沉 |
| `photo_edge`（新增） | — | `#1FFFD9B3` | 照片极淡暖边（12%） |
| 不变 | `amber_accent #F09A4C`、`ok #A6D693`、`ring #FFB37A`、`primary #FF7A2F`、`btn_primary_bg #3E2C1F`、`outline`、`semantic_*`、`key_cap_*`、`white` | | |

- **EmberBackdrop**：屏底渐层 `#17110D → #0B0908`（新增常量 `COLOR_BASE_BOTTOM`）；三层暖光常量（`0x26F09A4C` / `0x1AC97A3C` / `0x57000000`）与 `attach/applyTo/drawable` 不变。
- **TvSurfaces**：`card()`（`card_1 #2E221A → card_0 #221A15`）、`hero()`（`card_2 → card_0` + 暖光）、`tip()`（`card_1 → card_0` + 暖光）**一律去掉描边**，靠明暗分层；`soft()` 保留 `card_line_soft` 极淡 hairline；`pill/photoGlow/primaryButton/primaryButtonStates` 签名与实现不变。
- **Widgets**：`chip` 文字层级（未选中 `t_2`、选中 / 聚焦 `t_1`），底色 / 描边走新 token；`sidebarItem` 选中改为 `card_2 → card_1` 渐变底（去掉 line_2 描边，靠明暗 + 左侧 2 设计 dp 暖橙细线立住）；`backPill` / `ghostPill` / `primaryPill` 签名不变。
- **RecipeCardView / ContinuousRecipeGrid**：菜名字号 13.5 设计 sp（`NAME_SP`，27px，原 12.5）、副信息 10.5 设计 sp `t_2` → 两级差拉开；卡片无底无边；封面圆角 10 + 极淡暖边。
- **RecipeCoverView**：照片细边由 `line_2`（20% 白框）降为 `photo_edge`（12% 暖白），不再每张图一圈硬框。
- **HintBarView**：顶部细线改 `card_line_soft`（5%）；其余不变。
- **CatalogActivity**：侧栏不再套整块 card_0 + 1px 描边，胶囊直接浮在 bg_0 上，右缘只留 1px `card_line_soft` 极淡 divider；侧栏几何（`SIDEBAR_WIDTH_DP = 176f`、`setDesignPadding(36f, 11f, 9f, 9f)`、槽位 26 设计 dp、胶囊 9/6 内边距）**未动** → 长分类名 + 计数仍不截断；标题 20→22 设计 sp、计数 / 「共 N 道」改 `t_3`；筛选 chip 行 6 个 chip 几何未动（不挤爆、不截断）。
- **CollectionActivity**：标题 20→22 设计 sp；计数改 `t_3`；卡片同网格；清空 / 空态逻辑不变。
- **SettingsActivity**：5 分组与焦点顺序 / 检查更新 / 回滚 / 清空逻辑全部不变；面板底走新的无描边 `TvSurfaces.card`，面板间距 6→10、内边距 11、分组标题下距 6；行 label 由 `t_2` 降为 `t_3`（值 `t_1` 不变），行上下 4 设计 dp。
- **TipActivity**：顶栏下加一条 1px `card_line_soft` hairline；阅读时长 meta 改 `t_3`；正文 / 标题 / 代码块字号与滚动不变。
- **同屏一个焦点环**：卡片 ring 只在 `isFocused` 绘制；chip / sidebar / 按钮的 ring 只在 `state_focused`；Android 焦点天然唯一。

### 3. 新增测试与验证

- 新增 `app/src/test/java/com/yexingyu/howtocook/tv/ui/CardFocusVisualTest.kt`（**3 条**）：
  1. `recipeCardContentPaddingKeepsFocusRingOffText`（内边距 ≥6 且 > 环内探 5 设计 dp；focusedScale = 1.04；无卡片底 / 边框；菜名 13.5 / 副 10.5）；
  2. `gridGapsFitFocusScaleWithoutClipping`（行列间距一半 ≥ 放大溢出；`NAME_SP` / `SUBTITLE_SP`；`clipChildren = true`）；
  3. `surfacesAndColorsBuildClearHierarchy`（bg_0 < card_0 < card_1 < card_2 每级亮度差 ≥8；t_1 > t_2 > t_3 相邻 ≥20；line_1/line_2/photo_edge；`TvSurfaces.card` 无描边；封面走 `photo_edge` 不再 `line_2`）。
- 相关单测（`CardFocusVisualTest` 3 + `SearchLogicTest` 16 + `HomeContentTest` 19 + `DetailContentTest` 19 = **57 条全绿**）：日志 `build-logs/f4-cards-test.log`，结果归档 `build-logs/f4-related-results/`。
- 全量 `:app:testDebugUnitTest` 并发跑过一次（**257 条，255 通过，2 失败均在 `UiComplianceTest`**，归档 `build-logs/f4-test-results/` + `build-logs/f4-test-summary.txt`），其余测试套件（含 3 条新增）全绿。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL in 1m 22s`（日志 `build-logs/f4-cards.log`）。

### 4. 留给 F1（`UiComplianceTest.kt`，本轮未改）的 2 条断言

因 F4 改了 `colors.xml` / `EmberBackdrop` / `TvSurfaces`，`UiComplianceTest` 有 2 条旧断言失败，需 F1 按新值同步（不是产品缺陷）：

1. `homeFollowsV040Design`：`<color name="bg">#100D0B</color>` → `#0B0908`；`<color name="surface">#1D1714</color>` → `#221A15`（`ring #FFB37A` 不变）。
2. `emberWarmVisualFoundationTokensBackdropAndSurfaces`：
   - `newTokens`：`bg_0 #0B0908`、`bg_1 #17110D`、`card_0 #221A15`、`card_1 #2E221A`、`card_2 #3D2C20`、`line_1 #14FFECD6`、`line_2 #2EFFECD6`、`t_1 #FFF5EA`、`t_2 #D8C6B3`、`t_3 #A3917E`（`amber_accent #F09A4C`、`ok #A6D693` 不变）；
   - `mapped`：`bg/bg_sunken #0B0908`、`surface #221A15`、`surface_focus #3D2C20`、`on_surface #FFF5EA`、`on_surface_variant #D8C6B3`、`text_tertiary #A3917E`、`text_desc #D8C6B3`、`card_line #14FFECD6`、`pill_bg #2E221A`（`btn_primary_bg #3E2C1F`、`ring #FFB37A`、`primary #FF7A2F` 不变）；
   - EmberBackdrop：顶部渐层改为 `COLOR_BASE_TOP: Int = 0xFF17110D.toInt()` + `COLOR_BASE_BOTTOM: Int = 0xFF0B0908.toInt()`（原断言查 `0xFF1A130E.toInt()` / `0xFF100D0B.toInt()`；`COLOR_MAIN_GLOW/AMBIENT_GLOW/VIGNETTE` 不变）；
   - TvSurfaces：`CARD_TOP = 0xFF2E221A.toInt()`（原 `0xFF1F1815`）；`card/tip/hero` 已去描边 → `TvSurfaces.kt` 里不再出现 `context.color(R.color.line_1)`（`line_2` 仍在 `primaryButton/primaryButtonStates`）；其余签名 / `photoGlow` / `primaryButton*` / `ring` 断言保持通过。

### 5. 遗留

1. 未上机（按约定不操作盒子）：主盒截图复验分类 / 收藏 / 最近 / 设置 / 技巧 5 屏的焦点环内边距、bg→卡→图三级明暗、卡片菜名 13.5 观感；搜索页结果行（F3 作用域，`FocusableRowView` 是否留 ≥6 设计 dp 内边距）与首页 Hero / 一桌菜（F1 作用域）一并看。
2. 分类网格首屏由 2 整行 + 第 3 行 ≈90% 组成（连续滚动不受影响）；若主盒觉得第 3 行露得少，可再调 `RecipeCardView` 的 `CARD_PAD_*`（但需保持 ≥6 设计 dp 不压字）。
3. `TvSurfaces.card` 无描边后，详情两栏（DetailSections 复用 `TvSurfaces.card`）与设置面板边界靠明暗区分；若主盒觉得边界弱，可只在需要处加 `card_line_soft` hairline（不影响本轮 API）。

## v0.5.0-dev Wave 3 · WB 首页（v0.5.0 收敛 · P0-2 Hero / P1-4 场景卡与小技巧 / 首页观感）

> 依据：`collab/run_ac674e8d8ebd/research/phone-ui/report.md` §4（P0-2、P1-4、§4.4）+ `specs/v050-lean-redesign.md` §5.2 / §11 + `design/v050-redesign/home.png`（`measure-home.txt`）；`specs/task-060-wb-home.md`。
> 写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`。未改 UiComplianceTest（WA 独占）、Detail* / SearchActivity / Catalog / Collection / Settings / Tip / Widgets / TvSurfaces / EmberBackdrop / TvActivity / colors / data / logic / build.gradle.kts / AndroidManifest / 374 数据 / GenTV 面板与深链；未 git、未操作盒子、未覆盖 `02-apks`；versionCode 仍 15 / 0.5.0-dev。
> §11 的 7 条修复全部保留（默认焦点「看做法」+ 提示条跟随、一桌菜三列一致、方向键几何邻接、分类返回焦点同步、左栏 OK 才切换）。

### 1. 改动（只做减法 / 视觉收敛）

| 项 | 改动 | 落地 |
|---|---|---|
| P0-2 Hero 成品图 | 封面 204×158 → **204×145.5 设计 dp（408×291px）**，与 home.png `.heroArt` 一致；继续走 `TvSurfaces.photoGlow` 暖晕（10dp 圆角 + 12dp 光晕，裁在 Hero 卡内）；`heroCover.bind(..., full = true)` 取 `covers/full` 960×540 大图（480 图在 544px 显示会发糊） | `MainActivity.HERO_COVER_HEIGHT_DP = 145.5f`、`HERO_COVER_WIDTH_DP = 204f`、`HERO_COVER_RADIUS_DP = 10f` |
| P0-2 Hero 文字 | 菜名 32/800（最小 26）、事实条一行（数字 15/800 + 单位 10.5 + 1px 分隔线，超宽只缩数字）、简介 ≤2 行 + 行盒 1.5 设计 sp（`HERO_SUMMARY_LINE_FACTOR = 1.15`，不再 1.5× 撑高）、「看做法」主按钮 +「换一道」次按钮（默认焦点仍「看做法」） | `HomeContent.HERO_*`、`MainActivity.buildHero / bindHero / fitHero*` |
| 一桌菜 | 副信息两行 → **固定一行** `荤 · 40 分钟`（`TABLE_SUB_LINES = 1`，高 13.65 设计 dp）；菜名两行高 32.5（去掉 TextView lineSpacing 倍率，避免 CJK 行盒再 ×1.3 被裁）；卡高 116.3 → **102.65 设计 dp**；三列等宽 / 16:9 封面 43.5 设计 dp / 底部 6 设计 dp 内边距（焦点框不压副信息）不变 | `HomeContent.TABLE_SUB_LINES`、`MainActivity.renderTable` |
| P1-4 场景卡 / 小技巧 | 5 个 151×48 紧凑小卡（无道数 / 无图标）、小技巧 58 设计 dp 一条入口（无摘要）内容未加未减；只统一圆角 | 未动文案与结构 |
| 圆角统一 | 一桌菜卡 / 场景卡 `8f / 10f` → `TvRadii.CARD_DP`（13）；一桌菜封面 `7f` → `TvRadii.PHOTO_MIN_DP`（9）；小技巧入口「查看技巧 ›」药丸 `999f / 0.5f` → `TvRadii.PILL_DP / TvRadii.HAIRLINE_DP` | `MainActivity`（引用 WA 的 `TvRadii`） |
| 首页观感 | 左栏底 / 品牌标 / 选中胶囊的去写死旧深棕 hex → `bg_1 → bg_0`（半透明）、`card_2 → card_1`（选中胶囊与 `Widgets.sidebarItem` 同一规格，无描边）、`card_2 → card_0`（品牌标）；顶栏不透明底 `bg` → `bg_0` | `MainActivity.buildRail / railItem / buildTopBar`、`withAlpha()` |

### 2. 测试 / 构建

- `HomeContentTest` 19 → **20 条**：`tableCardHasFixedColumnsCoverAndTwoLineHeights` 改为「副信息一行」（`TABLE_SUB_LINES = 1`、13.65、卡高 102.65、底部内边距 > 焦点环内探 5）；新增 `homeHeroTableScenesAndTipConvergeToV050Layout`（Hero 204×145.5 = 408×291px / photoGlow / `full = true` / 文字列 265 让位 / 菜名 32-26 / 事实条 15-10.5 / 简介 2 行 / 看做法 + 换一道 / 三列等宽 / 副信息单行 / `TvRadii` 圆角 / 场景 5 张 48 / 小技巧 58 无摘要）。
- 离线 `:app:testDebugUnitTest` + `:app:assembleDebug` → **BUILD SUCCESSFUL**（日志 `build-logs/wb-home.log`；单测汇总 `build-logs/wb-test-summary.txt`：32 个测试类 0 failures / 0 errors，其中 `HomeContentTest` 20、`UiComplianceTest` 18）。
- 说明：首次单独跑 `:app:testDebugUnitTest` 时与同目录并行 worker 的 gradle 撞车（共用 `app/build`），出现 `ClassNotFoundException`（32 条 initializationError），重跑即全绿；`UiComplianceTest` 的 Hero 封面高度断言已由 WA 同步为 `145.5f`。

### 3. 遗留

1. 未上机（按约定不操作盒子）：1080p 主盒逐屏看 Hero 封面 204×145.5 的裁切 / 暖晕强度、事实条一行在长数值菜谱（约 1440 分钟 / 5 星 / 4 位卡路里）是否仍不换行、一桌菜副信息单行后三列视觉密度、场景卡 13 圆角与效果图 10 圆角的观感差。
2. `TvSurfaces.hero / card / tip` 仍按 `13f` 字面量调用（WA 的 UiComplianceTest 断言该字符串），未改成 `TvRadii.CARD_DP` 引用。
3. 五个 worker 共用 `app/build`：同一时刻跑 gradle 会互相清产物，收口后建议由协调者再跑一次全量校验。

---

## v0.5.0-dev 收敛 · Worker WD 搜索（P1-5 结果行 + 前缀高亮 + 空态 / 视觉）

> 依据：`collab\run_ac674e8d8ebd\research\phone-ui\report.md` §4（P1-5、P0-4）+ `specs\v050-lean-redesign.md` §5.4 / §11（spec 与设计图未落在当前工作树，按任务书条目执行）。
> 写作用域：`SearchActivity.kt`、`logic/SearchQueries.kt`、`test/.../logic/SearchLogicTest.kt`；未改 MainActivity / Detail* / Catalog / Collection / Settings / TipActivity / Widgets / TvSurfaces / EmberBackdrop / TvActivity / colors / UiComplianceTest / data / logic 其它 / build.gradle.kts / AndroidManifest / 374 数据 / GenTV 面板与深链；未 git、未操作盒子、未覆盖 `02-apks`；版本保持 vc15 / 0.5.0-dev。

### 1. P1-5 结果行（三列对齐）
- 结果行改为三列：封面 52×29 设计 dp 定宽 → 菜名 + 副信息（weight=1，同一左缘）→ 命中标签（`TAG_COLUMN_WIDTH_DP = 46` 设计 dp 固定列宽，右对齐到行内边距；行内边距 6/3/8/3，给焦点环留 ≥5 设计 dp）。
- 菜名 12.5 设计 sp / 700 `t_1` 不截断（无 ellipsize）；副信息 10.5 设计 sp `t_3`；命中标签每行只留 1 个（`SearchQueries.matchLabel(hit)`，10.5 设计 sp `t_2`、`card_2` 实底无描边）；右上「命中 N 道」保留。

### 2. 前缀 / 差值高亮（香哈式，Spannable）
- `SearchQueries` 新增 `HighlightRange`、`tokenRanges`、`inputHighlightRanges`、`highlightRanges`（纯函数）：
  - 菜名直接包含查询词 → 命中子串首次出现（中文 / 英文数字菜名，如 `mojito` → Mojito）；
  - 纯 ASCII 词命中首字母 → 首字母下标映射回菜名字符（`hs` → 红烧鱼「红烧」；`hsr` → 徽派红烧肉「红烧肉」；`scjd` → 西红柿炒鸡蛋「炒鸡蛋」）；
  - 纯 ASCII 词命中全拼 → 按首字母把拼音切音节再映射回菜名字符（`hongshao` → 「红烧」；`hongshaorou` → 简易红烧肉「红烧肉」；`mala` → 麻辣香锅「麻辣」）；
  - 仅原料 / 厨具 / 标签 / 正文命中 → 菜名不高亮；多词重叠区间合并（`hong shao rou` → 红烧肉 整段）。
- `SearchActivity`：`highlightedName()` 与 `highlightedInput()` 用 `SpannableString` + `ForegroundColorSpan(amber_accent)`；输入条与结果菜名同色一致；输入条有命中才高亮（空格不亮，末尾光标 `▏` 保留），无命中照常 `t_1`。

### 3. 空态
- 空输入：热门 2×5 等宽 chip 只出现一次（`repo.hotKeywords()` 全文 1 处），保留单行「热门搜索」中文分区小标题，无中英装饰标题 / 无冗长提示；提示只留输入条占位符一行。
- 无命中：两行并一行 `没有找到「X」 · 换个菜名或首字母试试`（14 设计 sp / 700 `t_1`）。

### 4. 视觉
- 结果卡背景改走 WA 的 `TvSurfaces.card(this, RESULT_CARD_RADIUS_DP = 6f)`（card_1 → card_0 轻渐变、无描边），删除手写 `GradientDrawable` / `Shapes.gradient`。
- 层级保持：EmberBackdrop 底 → 键盘台 `bg_sunken` + 1 条 `outline` 细分隔线 → 键帽 `card_0` 实底（无逐键描边）→ 结果卡 `TvSurfaces.card` → 焦点 `card_2` + `ring`；搜索页无 `line_1` / `line_2` 描边；焦点环 3px 唯一；保留 §11：默认焦点 Q / 输入条、提示条随焦点、26 键阶梯、结果与键盘裁剪隔离、无排序 Tab / 筛选行。

### 5. 测试 / 构建
- `SearchLogicTest` 16 → **21 条**（新增 `searchResultRowAlignsCoverTextAndHitTagColumns`、`searchHighlightMarksMatchedPrefixInDishName`、`searchInputHighlightCoversMatchedTokens`、`searchActivityAppliesSpannablePrefixHighlight`、`searchEmptyStatesKeepSingleHintLineAndSingleHotRow`；同步结果卡走 `TvSurfaces.card` 与 nameLine 移除后的源码护栏）。
- 离线 `:app:testDebugUnitTest --tests ...SearchLogicTest` → **BUILD SUCCESSFUL**，`SearchLogicTest tests=21 failures=0`。
- 离线全量 `:app:testDebugUnitTest` → **BUILD SUCCESSFUL**，**32 套件 / 276 条 / 0 failures / 0 errors / 0 skipped**（`SearchLogicTest` 21、`UiComplianceTest` 18、`HomeContentTest` 20、`DetailContentTest` 25、`CardFocusVisualTest` 3 均全绿）。
- 离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（合并日志 `build-logs/wd-search.log`；另 `wd-search-test.log` / `wd-search-test-full.log` / `wd-assemble.log`）。
- 说明：沙箱写入子目录的权限未配置（`build-logs` / `app` / `build` / `verify` / `.gradle` / `.kotlin` 无法写入），已按 `diagnose-windows-sandbox-acl` 脚本修复（报告 `C:\ks02\acl-reports-wd\`）；Gradle 离线运行需读写 `~/.gradle`。

### 6. 遗留
1. 未操作盒子 / 未截图：结果行三列对齐、前缀高亮观感、标签列宽 46 设计 dp（「首字母」三字是否舒适）需主盒截图复验；若字体偏宽可调 `TAG_COLUMN_WIDTH_DP`。
2. 拼音 → 菜名字符映射用「首字母贪心切音节」近似（可单测、同一菜名确定），极端多音 / 连续相同首字母菜名可能高亮偏一位，属观感级。
3. `specs\v050-lean-redesign.md` / `design\v050-redesign\search*.png` 未在当前工作树落盘：空态「热门搜索」小标题按任务书「删装饰性中英标题」理解为已删装饰性中英标题、保留功能性中文分区标题，如需彻底去掉可改一处 `textView("热门搜索", ...)`。

---

## v0.5.0-dev 收敛 · Worker WC 详情页（P0-3 / P1-1 / P1-2 / P1-3 / P2-2，versionCode 仍 15）

> 依据：`collab\run_ac674e8d8ebd\research\phone-ui\report.md` §4（P0-3 / P1-1 / P1-2 / P1-3 / P2-2）+ `specs\v050-lean-redesign.md`（§5.3 / §11）+ `design\v050-redesign\detail.png`。
> 写作用域：`DetailActivity.kt`、`ui/DetailContent.kt`、`ui/DetailSections.kt`、`ui/DetailSourceDialog.kt`、`ui/StepSpans.kt`（按任务「沿用 StepSpans 扩展」）、`test/.../ui/DetailContentTest.kt`。
> 未改：MainActivity / HomeContent / SearchActivity / Catalog / Collection / Settings / TipActivity / Widgets / TvSurfaces / EmberBackdrop / TvActivity / colors / UiComplianceTest / data / logic / build.gradle.kts / AndroidManifest / 374 数据 / GenTV 面板与深链；未 git、未操作盒子、未覆盖 `02-apks`；§11 修复全部保留（焦点顺序 加入今晚菜单→阅读区（无环）→末尾小技巧、提示条随焦点、阅读区不画焦点环、焦点框不压字、两栏高度自适应）。

### 1. 逐项对照

| 项 | 交付 |
|---|---|
| **P0-3 操作步骤** | 步骤正文 `STEP_SP = 12.5f`（25px）/ 行距 `STEP_LINE_SPACING = 1.45f`（1.4–1.5）；编号列 `STEP_NUM_WIDTH_DP = 20f`（独立 20 设计 dp，`maxLines = 1` 两位数不换行）；**时间 / 火力加粗**（`StepHighlighter` highlight + `keywordBold = true`）、**状态词加粗**（`StepSpans` 新增 `STATUS_REGEX`：变色/断生/金黄/收汁/浓稠…）；**步骤内数字 / 单位词 amber 小面积着色**（`StepSpans` 新增 `NUMBER_REGEX` + `numberColor = context.color(R.color.amber_accent)`，只染数字与单位词本身：`10 分钟`、`180℃`、`5g`、`10 ～ 12 只`，不做色块；纯函数 `numberRanges` / `statusRanges` 可单测）；标题 `操作步骤 · 共 N 步`（`DetailContent.stepTitle`）+ 右侧 `附注 M 条`（`stepNoteTag`）；**当前步骤整块高亮**：`ActiveStepDrawable`（淡底 `card_2` alpha 96 + 左侧 2 设计 dp `amber_accent` 小竖条，**不是焦点环**），`rightScroll.setOnScrollChangeListener` → `DetailContent.activeStepIndex(rowTops, scrollY)` 取「最靠顶（顶边 ≤ scrollY 的最后一个）」步骤，`StepRowHolder.setActive` 只切行背景 |
| **P1-1 原料区** | `DetailContent.ingredientColumns` 把每行拆两列（`鸡翅` / `10 ～ 12 只`、`手枪腿` / `1 支（约 350g）`、`盐、糖` / `5g`、`大蒜` / `四五瓣、小米辣一两根`；无用量 → 右列空、左列独占一行）；左列名称左对齐（权重 1.35），右列用量 `gravity = Gravity.END` 右对齐（权重 1）；行间 `card_line_soft`（5% 暖白）极淡细线；**默认全展开、无 `maxLines` / `ellipsize`、任何用量不截断**；`servingHint` 仍写在「必备原料」标题旁（只读，不做步进器） |
| **P1-2 Hero** | 封面 264 × 148.5 设计 dp（528×297px，16:9）+ `TvSurfaces.photoGlow` 暖晕 + 1px `line_2` 保持；菜名 `TITLE_SP = 29f`（58px）800；**元信息一行（图标 + 数值）**：`DetailContent.metaItems`（时间 / 难度 / 份量 / 热量）+ `metaIconRes` 复用现有矢量图（`ic_nav_clock` / `ic_star` / `ic_nav_grid` / `ic_logo_flame`，未新增资源）；简介 ≤ 2 行（`maxLines = 2`）；标题在封面右侧（与 `detail.png` 一致） |
| **P1-3 时间** | `Recipe` 无分项时间字段 → 只用 `estimatedMinutes` 走 `RecipeMeta.durationText`（`约 N 分钟 / 约 H 小时`），缺失「时长未知」；**不编造「准备 / 烹饪 / 总计」三列**（单测断言 metaItems 文案不含这些词） |
| **P2-2 小技巧** | 保持步骤区末尾一行低权重（`AUX_SP = 10.5f` = 21px `t_3`），不单独占栏 / 卡；补 `t_3` 色与「左栏不放小技巧」护栏 |
| **视觉** | 三文件（DetailActivity / DetailSections / DetailSourceDialog）只用新 token：`t_1 / t_2 / t_3`、`card_0/1/2`、`card_line_soft`、`amber_accent`、`ring`、`line_2`；清掉 `on_surface / on_surface_variant / text_desc / text_tertiary / surface_focus / primary` 旧名；两栏仍无描边（`Shapes.gradient` card_2→card_1 / card_1→card_0）、`wrap_content` + `isFillViewport = false` 高度自适应 |
| **测试 / 构建** | `DetailContentTest` 19 → **25 条**（新增 `heroMetaItemsAreIconValuePairsWithoutInventedTimeBreakdown`、`ingredientColumnsAlignNamesLeftAndAmountsRight`、`stepTitleShowsStepCountAndNoteTag`、`activeStepIndexHighlightsTopmostVisibleStep`、`stepSpansMarkNumbersAndStatusWords`、`detailMatchesV050ConvergeDesign`）全绿；离线 `:app:testDebugUnitTest` **BUILD SUCCESSFUL，276 条 / 0 failures / 0 errors**（含 `UiComplianceTest` 18、`HomeContentTest` 20、`CardFocusVisualTest` 3）；离线 `:app:assembleDebug` **BUILD SUCCESSFUL**；日志 `build-logs/wc-detail.log`（含 `wc-detail-test-all.log` / `wc-detail-assemble.log`） |

### 2. 关键代码落点

- `ui/StepSpans.kt`：`build(..., numberColor: Int? = null, statusBold: Boolean = true)`（旧签名兼容）；`numberRanges(text)` / `statusRanges(text)` 纯 Kotlin 区间（JVM 单测直接跑）。
- `ui/DetailContent.kt`：新增 `MetaIcon` / `MetaItem` / `IngredientColumns`、`metaItems` / `servingValue`（`META_SERVING_MAX_CHARS = 8`）/ `stepTitle` / `stepNoteTag` / `ingredientColumns` / `activeStepIndex`；原有 `crumb / metaLine / summary / servingHint / amountEntries / mergedIngredientRows / ingredientRows / noteItems / stepCountLine / cleanInline / tipLine / hintsFor / downFocusChain` 语义未变。
- `ui/DetailSections.kt`：`StepRowHolder` + `DetailRightColumn(root, tipView, stepRows)`；`ActiveStepDrawable`（淡底 + 左竖条）；`ingredientRow`（两列）；常量 `STEP_NUM_WIDTH_DP = 20f`、`STEP_BAR_WIDTH_DP = 2f`、`STEP_HIGHLIGHT_ALPHA = 96`、`INGREDIENT_NAME_WEIGHT = 1.35f`、`INGREDIENT_AMOUNT_WEIGHT = 1f`、`STEP_SP = 12.5f`、`BODY_SP = 12.5f`、`AUX_SP = 10.5f`。
- `DetailActivity.kt`：`TITLE_SP = 29f`、`META_ICON_DP = 11f`、`buildMetaRow` / `metaIconRes` / `updateActiveStep`；滚动监听与 `rightScroll.post` 初始高亮；焦点链 / 提示条 / 动作行 / 封面容器保持原样。
- `ui/DetailSourceDialog.kt`：只换 token 名（`t_1 / t_3`），面板仍无描边 `card_2 → card_0`。

### 3. 遗留 / 说明

1. **未上机**（按约定不操作盒子）：当前步骤高亮随滚动的实际手感、两列原料在超长用量下的换行观感、元信息图标行在 1920×1080 上的间距待主盒复验。
2. **元信息份量项上限**：只显示 `baseServings`（`N 人份`）或 ≤ 8 字的份量标签，更长的份量说明只留在「必备原料」标题旁（避免元信息一行溢出；全量最宽约 425 设计 dp < 可用 584）。
3. **并行中间态**：全量测试一度出现 `MiscScreensTest.catalogChipsSkipUnavailableFocusTargets` 失败（`CatalogChips`，属分类页并行改动），随后重跑全绿（276/0）；与详情页改动无关。
4. `app-debug.apk`（36,674,129 B，未归档、未覆盖 `02-apks`）dex 已核对含 `ActiveStepDrawable` / `StepRowHolder` / `MetaIcon` / `stepNoteTag` / `ingredientColumns`。

---

## v0.5.1 方案 B「晨光暖纸」主题层 + 顶栏导航 TopNavBar（Worker WA）

> 依据：specs/v051-layout-redesign.md + design/v051-options/light/style-light.css / home-v3.html + 协调者邮件（B 浅色唯一皮肤、顶栏替代左栏、TopNavBar 一行接入、齿轮设置入口）。
> 写作用域：
es/values/colors.xml、ui/TvSurfaces.kt、ui/EmberBackdrop.kt、ui/TvActivity.kt、ui/Widgets.kt、ui/RecipeCoverView.kt、ui/RecipeCardView.kt、ui/TopNavBar.kt（新增）、	est/.../ui/UiComplianceTest.kt（独占）。未改其它 Activity / data / logic / build.gradle.kts / AndroidManifest / 374 数据；未 git、未操作盒子、未覆盖 02-apks；版本仍 vc15 / 0.5.0-dev。

### 1. TopNavBar（替代左栏，全站复用）

- 新增 ui/TopNavBar.kt：品牌 HowToCook（火焰标 + 字）+ 5 tab（推荐 / 分类 / 收藏 / 最近 / 搜索）+ 弹性空白 + 时间·问候 + ● 离线 · N 道 + 齿轮设置。
- **API（一行接入）**：
  - TopNavBar.attach(root: FrameLayout, currentTab: TopNavTab, onSelect: (TopNavTab) -> Unit, onSettings: (() -> Unit)? = null, onTabFocused: ((TopNavTab?) -> Unit)? = null): TopNavBar
  - TopNavBar.attach(activity: TvActivity, currentTab, onSelect, onSettings = null, onTabFocused = null): TopNavBar?（用 TvActivity.rootView）
  - TvActivity.attachTopNav(currentTab, onSelect, onSettings = null, onTabFocused = null): TopNavBar?
  - enum class TopNavTab(val label, val key)：RECOMMEND(推荐,recommend) / CATALOG(分类,catalog) / FAVORITES(收藏,favorites) / RECENT(最近,recent) / SEARCH(搜索,search)；TopNavTab.fromKey(key)
  - 方法：setCurrentTab / selectedTab / setClock / setOfflineCount / setOfflineText / setOnTabSelected / setOnSettingsClick / setOnTabFocused / 	abView(tab) / 	abViews() / settingsView() / ocusTab(tab)
  - 常量：BAR_HEIGHT_DP=32、TOP_INSET_DP=20、SIDE_INSET_DP=40、CONTENT_TOP_DP=52、TAB_HEIGHT_DP=24、TAB_PAD_H_DP=11、TAB_SP=12、TAB_GAP_DP=3、BRAND_SP=16、AUX_SP=10.5、GEAR_BOX_DP=22、GEAR_ICON_DP=12、SETTINGS_DESC="设置"
- 样式：当前 tab = 
av_active_bg #2E2118 深褐实底 + 
av_active_text #FFF6EA 奶白字；非当前 	_2；焦点 = ring #D9741F 3px（TvRadii.ringPx）+ 1.04（TvRadii.FOCUS_SCALE）；齿轮 contentDescription = "设置"、可聚焦、默认进 SettingsActivity；tab 只有 OK / 点击才回调 onSelect（焦点移动只显焦点态，不切页）；全顶栏 clipChildren=false。

### 2. colors.xml：方案 B「晨光暖纸」token（旧名全部映射 B 值）

| 角色 | token | B 值 |
|---|---|---|
| 页面底 / 顶部 | g_0 / g / g_1 | #F7F1E7 / #F7F1E7 / #FCF8F1 |
| 键盘底（旧 g_sunken） | kb_bg / g_sunken | #F1E6D6 |
| 白卡 / 抬升 1 / 抬升 2 | card_0(=surface) / card_1(=pill_bg,btn_ghost_bg) / card_2(=surface_focus) | #FFFDF9 / #F5EBDD / #EDDFCD |
| 描边（暖褐 alpha） | line_1(=card_line,outline,card_line_soft 同系) / line_2 | #1F462D19 (12%) / #38462D19 (22%)；card_line_soft #14462D19 (8%) |
| 文字 | 	_1(=on_surface) / 	_2(=on_surface_variant,text_desc) / 	_3(=text_tertiary) | #2A1C12 / #5B4635 / #8B7564 |
| 强调 | mber_accent / mber / primary | #C66A1D |
| 焦点环 / 正向 | 
ing / ok(=dot_ok,semantic_ok) | #D9741F / #3F8A4A |
| 浅色暖光底 | glow_main / glow_ambient / ignette | #8CFFCC8C (.55) / #66FFDEB4 (.40) / #14785028 (.08) |
| 照片 | photo_edge / photo_glow | #1A462D19 / #4DF09A4C (.30) |
| 顶栏 / 主按钮 | 
av_active_bg(=btn_primary_bg,btn_primary_line) / 
av_active_text(=on_primary) / 
av_selected_bg / rand_badge_bg / mber_soft | #2E2118 / #FFF6EA / #F0DFC8 / #FFF6E9 / #FFD9B6 |
| 搜索键盘 | key_bg_top / key_bg_bottom | #FFFDF9 / #FAF2E6 |
| 其它兼容 | scene_bg_top / scene_bg_bottom / progress_track / progress_fill / dot_sep / hint_bar_bg / semantic_warn #B7791F / semantic_error #C0392B / key_cap_bg #FFFDF9 / key_cap_stroke / shadow_soft #125A3214 / white | — |

- 已清掉全部 A 深色死色（#100D0B / #1D1714 / #2D211A / #221A15 / #2E221A / #3D2C20 / #FFF4E8 / #FFB37A / #F09A4C 等）。

### 3. 公共组件 / 背景（全部读 token，不写十六进制）

- TvSurfaces：card = card_0 白卡 + 1px line_1；hero = scene_bg_top→bottom 暖白渐变 + photo_glow 右上光 + 1px line_1；	ip = 渐变 + 1px line_1；soft = card_1 + 1px line_1；pill / photoGlow / primaryButton（tn_primary_bg 深褐 + tn_primary_line）/ primaryButtonStates（深褐底 + ring 3px）签名不变；photoGlow 峰值 alpha 取 photo_glow token 的 alpha。
- EmberBackdrop：改浅色暖光并读 token（R.color.bg_1 / bg_0 / glow_main / glow_ambient / vignette）；顶部渐变 46% 处回到底色，主光椭圆 1200×620 @(86%,-10%)，环境光 900×520 @(-8%,108%)，暗角 0.62 起；EmberBackdropDrawable(context)，pplyTo 用 iew.context（换肤只改 colors.xml）。
- Widgets：primaryPill 深褐底 + on_primary 奶白字；ghostPill/ackPill = tn_ghost_bg + 1px line_1 + 	_1；chip 未选 card_0+line_1+	_2 / 选中 card_1+line_2+	_1 / 聚焦 card_2+ring；SidebarItemView 选中 
av_selected_bg+line_2、圆角 12、1.04；不依赖左栏。
- TvActivity：新增 
ootView 与 ttachTopNav(...)；
ewRoot() 仍挂 EmberBackdrop + clipChildren=false + clipToPadding=false。
- RecipeCardView：菜名 2 行不截断（NAME_LINES=2、NAME_AREA_DP=35）、内容内边距 7/6/7 设计 dp（环不压字）、无卡片底 / 描边、副信息 	_2、封面圆角 TvRadii.PHOTO_MAX_DP、焦点 1.04。
- RecipeCoverView：16:9 居中裁切（CENTER_CROP + Glide centerCrop）、统一色调滤镜（饱和 0.96 / 对比 1.03，自定义 ImageView 在 setImageDrawable 后保持）、无封面 PlaceholderCoverView 剪影、只留 photo_edge 暖边。

### 4. 测试 / 构建

- UiComplianceTest 同步 B：homeFollowsV040Design（ring #D9741F）、emberWarmVisualFoundationTokensBackdropAndSurfaces（B token 值 + 明暗关系 + EmberBackdrop 读 token + TvSurfaces 无十六进制）、searchResultAreaClipIsolatedFromKeyboard（kb_bg / line_1）；新增 waGlobalVisualTokensRadiiFocusAndCoverPolicy（B token 值与关系、主题集中守卫、7 页 newRoot、TopNavBar/齿轮/tab 只点击切换、TvRadii、Widgets、RecipeCardView、RecipeCoverView）与 codeOnly 辅助。
- 结果见本节末尾（测试/构建运行记录）。

---

## v0.5.1 方案 B「晨光暖纸」+ 详情按 v051 §3（Worker WC，versionCode 仍 15）

> 依据：协调者新消息（方案 B 浅色，只做 B 不做双主题开关；视觉样式集中到 token / 主题层；详情按 `specs\v051-layout-redesign.md` §3 + `design\v051-options\light\detail-light.png` / `style-light.css`）。
> 写作用域：`DetailActivity.kt`、`ui/DetailSections.kt`、`ui/DetailSourceDialog.kt`、`test/.../ui/DetailContentTest.kt`（`ui/DetailContent.kt` / `ui/StepSpans.kt` 上轮已改，本轮未动逻辑）；未改 versionCode / 其它页面 / Widgets / TvSurfaces / colors / data / logic / 374 数据；未 git、未操作盒子、未覆盖 `02-apks`。

### 1. 详情页 B 浅色 + v051 §3

| 项 | 交付 |
|---|---|
| 大封面 | `COVER_WIDTH_DP = 300f` / `COVER_HEIGHT_DP = 169f`（600×338px，16:9）+ `COVER_RADIUS_DP = 14f`（28px）+ `TvSurfaces.photoGlow` 暖晕（token `photo_glow` 已减弱）+ 1px `line_2` 描边（`TvRadii.hairlinePx()`）；`HERO_HEIGHT_DP = 172f` |
| 标题 / 元信息 / 简介 / 动作 | 菜名 29 设计 sp（58px）800；元信息一行图标+数值（时间/难度/份量/热量，`DetailContent.metaItems`）；简介 ≤2 行；`加入今晚菜单`（`Widgets.primaryPill` 走 WA 的 B 主按钮：深褐 `btn_primary_bg` + 奶白 `on_primary` + ring 3px）/`收藏`（ghost）/`来源与许可 ›` |
| 原料两列 | `TvSurfaces.card` 白卡（`card_0` + 1px `line_1`，圆角 `TvRadii.CARD_DP`）；两列「名称｜用量」（左名右量、右对齐）+ `card_line_soft` 极淡细线（高 `TvRadii.hairlinePx()`），默认全展开不截断；份量写标题旁 |
| 操作步骤 | 栏头 16 设计 sp（32px）800；标题 `操作步骤 · 共 N 步` + `附注 M 条`；编号列 20 设计 dp（40px，`t_3` 700 `maxLines=1`）；正文 12.5 设计 sp（25px）/ 行距 1.45 `t_1`；时间/火力/状态词加粗；**数字/单位词 `R.color.amber_accent` 小面积着色**（B 值 #C66A1D）；**当前步骤橙左条 + 淡底高亮**：`ActiveStepDrawable` 淡底取 `R.color.amber_soft`（alpha 120）+ 左侧 2 设计 dp `R.color.amber_accent` 竖条（`TvRadii.ROW_DP` 圆角，**不是焦点环**），随滚动由 `DetailContent.activeStepIndex` 更新；小技巧末尾一行 21px `t_3` |
| 视觉集中到主题层 | 颜色全部 `R.color.*`（`t_1/t_2/t_3`、`card_*`、`line_*`、`card_line_soft`、`amber_accent`、`amber_soft`、`photo_glow`、`ring`），**5 个详情文件 0 个十六进制色值字面量、0 旧 token 名**；卡片/弹层走 `TvSurfaces.card`，圆角 `TvRadii.CARD_DP` / `ROW_DP` / `PILL_DP`，描边 `TvRadii.hairlinePx()`，焦点环 `TvRadii.ringPx()`；`DetailSourceDialog` 遮罩由 `R.color.t_1` + `SCRIM_ALPHA=153` 合成（去掉 `0x99000000`），面板改 `TvSurfaces.card` |
| 保留 §11 | 默认焦点「加入今晚菜单」、↓ 先入阅读区（无环）、阅读区滚到底才到小技巧、提示条随焦点、焦点框内边距 ≥6 不压字、两栏 `wrap_content` + `isFillViewport=false` 高度自适应 |

### 2. 测试 / 构建

- `DetailContentTest` **25 条全绿**（`detailMatchesV050ConvergeDesign` 新增 B 浅色断言：大封面 300×169/圆角 14、`TvSurfaces.card`、`amber_soft`+`amber_accent` 当前步骤高亮、`TvRadii.ringPx/hairlinePx`、5 文件无十六进制色值、无旧 token 名、colors.xml 已切 B 浅色（bg_0 亮 > 0.8 / t_1 深 < 0.25 / 卡 ≥ 底）；`focusRingPaddingAndBorderlessCardsMatchLeanRedesign` → `focusRingPaddingAndCardsUseSharedThemeLayer`）。
- 离线 `:app:testDebugUnitTest --tests …DetailContentTest` → `BUILD SUCCESSFUL`，`tests=25 failures=0 errors=0 skipped=0`（日志 `build-logs/wc-detail-b-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL in 2m`（日志 `build-logs/wc-detail-b-assemble.log`；APK 36,674,633 B，dex 含 `ActiveStepDrawable` / `StepRowHolder` / `MetaIcon` / `amber_soft`）。
- 说明：期间其它并行 worker 在改 MainActivity / HomeContent / UiComplianceTest，测试编译曾因他们未完成的常量引用失败，等其落盘后本轮重跑通过；全量测试由协调者 / WA 统一收口。

### 3. 遗留 / 给 WA 的清单

1. **建议新增 `TvRadii` 常量**：详情大封面圆角 28px = 14 设计 dp（当前用 `DetailActivity.COVER_RADIUS_DP = 14f` 常量）；小技巧行 / 当前步骤淡底圆角 9 设计 dp（`DetailSections.TIP_RADIUS_DP = 9f`）可按需收进 `TvRadii`。
2. **建议新增 token（可选）**：`amber_soft` 已存在并被本轮用作当前步骤淡底（alpha 120）；弹层遮罩用 `t_1` 153 alpha 合成，如后续做统一 `scrim` token 可替换。
3. 未上机：大封面 600×338 + 暖晕在 1080p 下的观感、当前步骤橙左条 + 淡底的可见度、白卡细线对比度待主盒截图复验（按约定不操作盒子）。
4. 元信息图标沿用现有矢量图（clock/star/grid/flame，tint `t_3`）；如需线性单色图标可另出资源。

---

## v0.5.1 布局改版 · Worker WD 搜索（方案 B「晨光暖纸」浅色 + v051 §4）

> 依据：`collab\run_ac674e8d8ebd\specs\v051-layout-redesign.md` §4 + `design\v051-options\light\search-light.png` / `search-hot-light.png` / `style-light.css`（协调者最高优先消息）。写作用域：`SearchActivity.kt`、`logic/SearchQueries.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子、未覆盖 `02-apks`；版本保持 vc15 / 0.5.0-dev。

### 1. 搜索页切 B 浅色 + v051 §4 布局
- 顶栏：返回 `Widgets.backPill`（B 次按钮）+ 大输入框 17 设计 sp / 700（34px，`card_0` 白底 + 1px `line_1`、圆角 `INPUT_CORNER_DP = 8`，聚焦 ring 3px，光标 `▏` 用 `ring` 色）+ 右侧「命中 N 道」11 设计 sp `t_2`；间距按效果图 13 / 8 设计 dp。
- 结果行（search-light.png）：白卡 `TvSurfaces.card(this, TvRadii.ROW_DP)`（`card_0` + 1px `line_1`、圆角 6 设计 dp）；封面 52×29 → 内容列 weight=1：第一行「菜名 12.5 设计 sp / 700 `t_1` 不截断 + 命中标签（10.5 设计 sp `t_2`、`card_2` 底 + 1px `line_1`、高 `TAG_HEIGHT_DP = 16`、圆角 4、与菜名间距 5；每行只留 1 个）」→ 第二行副信息 10.5 设计 sp `t_3`；行高 46 / 间距 4 / 底部 31 设计 dp 保持；右上「命中 N 道」保留（v051 效果图标签回到菜名同行，撤掉上一轮固定列宽右对齐）。
- 空态（search-hot-light.png）：`resultsScroll.isFillViewport = true` + `resultsColumn.gravity = Gravity.CENTER_VERTICAL` 让热门块在结果区垂直居中；标题「热门搜索」13.5 设计 sp / `t_1`、高 20 设计 dp；2×5 等宽 chip 高 30、圆角 8、`card_0` 白底 + 1px `line_1`、文字 13 设计 sp / `t_1`、行列间距 7 设计 dp、行内左右内缩 4 设计 dp 防聚焦环被裁；仍只在空输入出现一次。
- 键盘：停靠台 `kb_bg`（#F1E6D6）+ 顶部 1px `line_1`；键帽 `key_bg_top → key_bg_bottom` 浅键帽渐变 + 1px `line_1`、圆角 `TvRadii.KEYCAP_DP = 7`，聚焦 / 按下 `card_2` + ring 3px；字母 16 设计 sp `t_1`、功能键 12.5 设计 sp `t_2`；26 键 10/9/7 阶梯、对称居中、结果区裁剪隔离、默认焦点 Q / 输入框、提示条随焦点、BACK 语义全部保持。
- 主题集中：SearchActivity 只引用 `R.color.*` token（`card_0` / `card_2` / `line_1` / `t_1` / `t_2` / `t_3` / `ring` / `amber_accent` / `kb_bg` / `key_bg_top` / `key_bg_bottom`）与共享 `TvRadii.*` / `TvSurfaces.card`，无十六进制字面量；前缀 / 差值高亮（`SearchQueries.highlightRanges` + `inputHighlightRanges` + Spannable）保留，匹配色 `amber_accent`，光标 `ring`。

### 2. 测试 / 构建
- `SearchLogicTest` **21 条全绿**：`searchPageFollowsV050EmberWarmDesign` → `searchPageFollowsV051LightDesign`、`searchLeanRedesign…` → `searchPageUsesLightTokensAndThemeSurfacesOnly`、`searchResultRowAligns…` → `searchResultRowFollowsV051LightLayout`，并更新高亮 / 空态断言（光标 ring 色、空态居中、chip 间距 / 圆角、无 `line_2`、无十六进制字面量）。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=21 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`，合并日志 `build-logs/wd-search.log`）。
- 并行说明：期间 WB / WA 正在改 MainActivity / HomeContent / UiComplianceTest，测试编译曾因他们未完成的常量引用（`TABLE_*` 等）失败，待其落盘后本轮 SearchLogicTest + assembleDebug 重跑通过；全量测试当前另有 7 条失败均在其它模块（`HomeContentTest` 1、`CardFocusVisualTest` 1、`UiComplianceTest` 5），搜索相关断言全过，收口归协调者 / WA。

### 3. 遗留 / 给 WA 的清单
1. 未操作盒子 / 未截图：B 浅色下输入框白底 + 细线对比、结果卡白卡细线、键盘 `kb_bg` + 浅键帽渐变、热门垂直居中与 chip 间距需主盒截图复验（按约定不操作盒子）。
2. 键帽聚焦底目前用 `card_2`（#EDDFCD）；效果图 `.key.focus` 为更浅的 #FFF1DF，如需精确可请 WA 增 token（如 `key_focus_bg`）或保持现状。
3. 输入框聚焦为「card_0 白底 + ring」而非 `card_2` 抬升底（按 style-light `.focus` 只换描边 / 外环），若全站统一为聚焦抬升请 WA 统一后同步一处 stateList。
4. `UiComplianceTest` 搜索断言已由 WA 同步为接受 `kb_bg` / `line_1`（或旧名同值），无需额外改动。

---

## v0.5.0 收敛 · Worker WE：分类 / 收藏 / 最近 / 设置 / 技巧 + 焦点记忆 / 提示条 / 卡片网格（versionCode 仍 15）

> 依据：`collab\run_ac674e8d8ebd\research\phone-ui\report.md` §4（P1-6 / P1-7 / P0-4）+ `specs\v050-lean-redesign.md`（§5.5 / §11）+ `design\v050-redesign\left-nav.png`；视觉一律取 WA 的「晨光暖纸」token / `TvSurfaces` / `TvRadii`（不改色值，随 token 自动适配浅色）。
> 写作用域：`CatalogActivity.kt`、`CollectionActivity.kt`、`SettingsActivity.kt`、`TipActivity.kt`、`ui/ContinuousRecipeGrid.kt`、`ui/FocusableCardView.kt`、`ui/HintBarView.kt`、`test/.../ui/CardFocusVisualTest.kt`，新增 `test/.../MiscScreensTest.kt`、`PROGRESS.md`。
> 未改：MainActivity / HomeContent / Detail* / SearchActivity / Widgets / TvSurfaces / EmberBackdrop / TvActivity / TopNavBar / colors.xml / RecipeCardView / RecipeCoverView / data / logic / build.gradle.kts / AndroidManifest / 374 数据 / GenTV 面板与深链 / `UiComplianceTest.kt`（WA 独占）；未 git、未操作盒子、未覆盖 `02-apks`；版本仍 `versionCode 15` / `0.5.0-dev`。

### 1. P1-6 分类页：chip 带命中数 + 无结果置灰跳过焦点（单层，不钻页）

| 项 | 实现 |
|---|---|
| 命中数 | `refresh()` 里 `chipCounts = CatalogChips.counts(base)`（当前分类 × 6 个筛选，全部 = 分类总数，走 `RecipeFilters.count`）；`updateChips()` 把文案改成 `CatalogChips.label(f, count)` = `标签 命中数` → `全部 374` / `30 分钟内 156` / `空气炸锅 0` |
| 无结果 chip | `CatalogChips.isAvailable(count) = count > 0`；命中 0 → `chip.isEnabled = false`、`chip.isFocusable = false`、`chip.alpha = CHIP_DISABLED_ALPHA (0.38)`，点击监听里再判 `!chip.isEnabled`；方向键的默认焦点搜索自动跳过不可聚焦项（置灰 chip 永远拿不到焦点） |
| 焦点落点 | `CatalogChips.focusOrder(current, counts)`：当前选中（可用才留）→ 其后最近可用 → 其前最近可用；`focusSelectedChip()`（网格首行 ↑）、`focusFirstCardOrChip()`（空结果）、`restoreGridFocus()`（返回丢焦点）全走它；全不可用 → `focusSidebarSelected()` 回侧栏 |
| chip 行边界键 | 最左「可用」chip ← 回侧栏当前分类（`CatalogChips.firstAvailable`）；最右「可用」chip → 原地停住（`lastAvailable`） |
| 无结果结果区 | `emptyText` 改 `CatalogChips.emptyText(filter, base.size)`：分类本身空 → `这个分类暂时没有菜谱`；筛选筛空 → `「空气炸锅」在本分类没有匹配的菜 · 换个筛选或分类`；`countText`（共 N 道）0 条时一起置灰（alpha 0.38） |
| 不挤爆 | chip 文案变长：左右内边距 11 → `CHIP_PAD_H_DP = 8f`（上下仍 4.5），6 chip + 「共 N 道」仍 ≤ 主区 724 设计 dp；`maxLines=1` + END 兜底；间距 `CHIP_GAP_DP = 5f` |
| 分类项 / 侧栏 | 分类项带数量（全部 + 10 类）+ 当前项左侧 2 设计 dp 暖橙竖条 + 浅底（`Widgets.sidebarItem` 选中底，随 WA B 主题 token `nav_selected_bg` 自动变浅色）；仍为单层、不做多层钻页 |

### 2. P1-7 提示条随焦点（4 页）+ 焦点记忆 / 刷新不闪

- **`CatalogActivity` + `CatalogHints`**（纯逻辑）：`root.viewTreeObserver.addOnGlobalFocusChangeListener` → `zoneOf(view)` 判区域（侧栏 / 筛选 chip / 搜索 chip / 网格），只有区域变化才 `hintBar.setHints(...)`；文案：侧栏 `方向键 浏览/选择 · OK 切换分类 · → 看菜品 · BACK 返回`；chip `←→ 切换筛选 · OK 应用筛选 · ↓ 看菜品 · BACK 返回`；搜索 chip `OK 搜索菜名 · ↓ 看菜品 · BACK 返回`；网格 `方向键 · OK 查看详情 · 长按 OK 收藏/取消 · ▼ 到底继续加载（还有未加载时）· BACK 返回`。右侧页名仍 `HINT_RIGHT = "分类 · 离线"`。
- **`CollectionActivity` + `CollectionHints`**：顶部按钮（返回 / 清空）`←→ 选择按钮 · OK 确定 · ↓ 看菜品 · BACK 返回`；空态按钮 `OK 去分类逛逛 / 返回首页 · BACK 返回`；网格 `方向键 · OK 查看详情 · 长按 OK 取消收藏（收藏页）/ 收藏 / 取消收藏（最近页）· ▼（还有时）· BACK 返回`；右侧仍 `hintRightText()`。
- **`SettingsActivity` + `SettingsHints`**：`OK …` 跟当前焦点按钮（返回上一页 / 检查菜单更新 / 检查应用更新 / 取消下载 / 回滚到内置数据包 / 清空最近观看 / 清空收藏 / 确定兜底），按钮忙碌态在 `renderUpdateUi` / `renderAppUpdateUi` 里同步；`方向键 选择`、`BACK 返回`、`rightText = "设置 · 离线"` 不变。
- **`TipActivity` + `TipHints`**：正文 `方向键 滚动阅读 · BACK 返回`；焦点在「‹ 返回」胶囊 `OK 返回上一页 · ↓ 滚动阅读 · BACK 返回`；右侧 `厨房技巧 · 离线` 不变。
- **`HintBarView.setHints` 不重建**：`hints + rightText` 签名一致直接 return（焦点在同一区域连续移动时零 `removeAllViews`、不闪）；签名变化才重建。
- **焦点记忆 + 滚动位置**：Catalog 保留 uid 恢复（`grid.focusByUid` → 已 attach 就 `requestFocus + requestRectangleOnScreen` 最小滚动，不动滚动位置；空结果回可用 chip）；Collection：`onResume` 只在 `currentFocus == null` 或焦点那张 uid 已不在列表里时才下一轮恢复（不再无条件 `focusByUid` 触滚动）；`restoreFocusOrEmpty(fallbackIndex)` 把「取消收藏后列表项消失」的落点从「跳回第 0 项」改成**原位置（越界取末项）**；`onCardLongPress` 记住 `indexBefore`。
- **列表刷新不闪骨架**：`CollectionListDiff`（纯逻辑，`uid + \u0001 + 副信息` 签名）：`submittedKeys` 与新签名一致 → **不 `grid.submit`**（保留旧内容 / 滚动位置 / 焦点，不重绑定）；空列表已是空也不再重复提交；内容真的变了才 `submit(resetScroll = !restoreFocus)`。Catalog 切换分类 / 筛选是同帧同步 `submit`，无中间骨架帧。

### 3. P0-4 卡片 / 网格（分类 / 收藏 / 最近一致）

- `FocusableCardView`：焦点环宽 / 外发光宽 / 内探距离集中为常量 `RING_WIDTH_DP = 1.5f`、`GLOW_WIDTH_DP = 3.5f`、`RING_INTRUDE_DP = 5f`（与 `RecipeCardView.RING_INTRUDE_DP` 同源，测试断言相等）、`GLOW_ALPHA = 0x33`、`FOCUS_SCALE = 1.04f`；**外发光颜色改为由 `R.color.ring` token 派生**（`(ring and 0x00FFFFFF) or (0x33 shl 24)`），浅色主题 `ring #D9741F` 下自动变暖橙光、不再写死旧的 `0x33F09A4C`；环只在 `isFocused` 绘制（同屏一个焦点环）。
- `ContinuousRecipeGrid`：RecyclerView 左右 padding 4 → 0、只留 `GRID_PAD_TOP_DP = 4f` / `GRID_PAD_BOTTOM_DP = 10f`，列距仍走 `GridSpacing` 的对称半距（左右各 4 设计 dp）→ **首列左缘 = 内容左缘 + 4 设计 dp，与标题 / chip 行对齐**，4 列等宽铺满、无列间空洞；卡片宽仍 `MATCH_PARENT` + `RecipeCardView.onMeasure` 16:9 自适应；行 / 列距 8 设计 dp 的一半（4）仍 ≥ 1.04 放大每侧溢出（≈2.9–3.4 设计 dp），`clipChildren = true` 不盖 chips。
- 分类 / 收藏 / 最近共用同一 `ContinuousRecipeGrid` + `RecipeCardView`（WA 的白卡无边、菜名 2 行 13.5 设计 sp）→ 三页完全一致。

### 4. 设置 / 小技巧页

- 已在新 token 上：设置面板 `TvSurfaces.card(13f)`、5 分组（应用信息 / 数据包 / 更新 / 存储 / 关于与许可）、`PANEL_TITLE_SP 13.5` / `LABEL_SP 10.5` / `VALUE_SP 12.5` / `BUTTON_SP 12.5`、返回胶囊统一 `Widgets.backPill`、焦点顺序与检查菜单 / 应用更新 / 回滚 / 清空行为不变（本轮只加「提示条 OK 文案跟焦点按钮」）。
- 技巧页：`TITLE_SP 16`（32px / 800）/ `BODY_SP 13`（26px，≥ 12.5）/ 代码与表格 12.5 / meta 10.5、`Widgets.backPill` 统一、`TipFormatter.lines` 清洗、顶部 hairline 保留；只加「提示条随焦点」。
- 写作用域 7 个文件 `R.color.*` 只剩 `t_1/t_2/t_3`、`card_0/1/2`、`line_1/line_2`、`card_line_soft`、`ring`、`amber_accent`、`hint_bar_bg`；无旧 token 名、无 < 10.5 设计 sp 的常量。

### 5. 测试 / 构建

- 新增 `MiscScreensTest`（6 条，`app/src/test/java/com/yexingyu/howtocook/tv/MiscScreensTest.kt`）：
  1. `catalogChipsCarryPerCategoryCounts`（6 个筛选计数 = `RecipeFilters.count`；`30 分钟内 156` / `全部 374` / `空气炸锅 0`；每个分类「全部」= 分类总数；真实数据里确有 0 命中组合）；
  2. `catalogChipsSkipUnavailableFocusTargets`（置灰判定、`focusOrder` 跳过不可用、全灰回空、空结果文案）；
  3. `hintBarsFollowFocusZone`（Catalog 4 区 / Collection 3 区 × 收藏·最近 / Settings OK 文案 / Tip 2 区）；
  4. `collectionListDiffSkipsUnchangedResubmit`（同 → 不重提交；顺序 / 副信息 / 少项 → 视为变化；空 → 空一致）；
  5. `screensWireChipCountsHintZonesAndFocusMemory`（4 页确实接上焦点监听 / 置灰 / 焦点跳过 / 不重复提交 / 原位置恢复 / `hintRightText()` / `HINT_RIGHT`）；
  6. `settingsAndTipKeepFontFloorTokensBackPillAndFocusOrder`（5 分组、字号下限、backPill、TvSurfaces.card、焦点顺序、无旧 token）。
- `CardFocusVisualTest` 同步（3 条）：`FocusableCardView` 改断言常量 + 与 `RecipeCardView.RING_INTRUDE_DP` 相等；网格补「MATCH_PARENT / 对称半距 / GridSpacing / 左右不留 padding」；`surfacesAndColorsBuildClearHierarchy` 改为**主题无关**（`#RRGGBB` 与 `#AARRGGBB` 都读；只断言 `bg_0 ≠ card_0`、三档卡面互异、`|t_i − bg_0|` 逐级递减、`line_1/line_2/ring` token 存在、焦点环走 `R.color.ring` 且只在 `isFocused` 绘制、`TvSurfaces.card` 签名 + 设置面板走它）——WA 切 B 浅色后原 `card_0 < card_1 < card_2` 亮序断言不再成立。
- 离线 `:app:testDebugUnitTest`（全量，11:11:28）：**BUILD SUCCESSFUL in 2m 4s**；`suites=32 tests=281 failures=0 errors=0 skipped=0`（`MiscScreensTest 6` / `CardFocusVisualTest 3` / `UiComplianceTest 18`（WA 独占，未改，全绿））；结果归档 `build-logs/we-misc-results/*.xml`，日志 `build-logs/we-misc-test.log`。
- 离线 `:app:assembleDebug`（11:13:08）：**BUILD SUCCESSFUL in 1m 32s**（39 tasks：4 executed / 35 up-to-date），APK `app/build/outputs/apk/debug/app-debug.apk` 36,674,633 B（未复制 / 未覆盖 `02-apks`）；日志 `build-logs/we-misc-build.log`，合并 `build-logs/we-misc.log`。
- 并行说明：本轮 WA / WB / WC / WD 正在同一工作树改 TopNavBar / 主题 B / 首页 / 详情 / 搜索，多次编译因他们未落盘的引用（`TvRadii`、`COLOR_BASE_*`、`TABLE_*`、`FOCUS_TAG_*`）短暂失败，等其落盘后上述两条命令连续通过；全量测试的 5 条并行阶段失败（HomeContentTest 1 / CardFocusVisualTest 1 / UiComplianceTest 5）现已全部转绿（`CardFocusVisualTest` 1 条由本轮改写）。

### 6. 遗留 / 给协调者

1. **v0.5.1 §5 / §6 未做**（本轮 brief 是 v0.5.0 §5.5 / §11，对照要点仍是「分类侧栏」）：`CatalogActivity` 仍是「左侧分类栏 + 右侧网格」，没有改为「顶栏 `TopNavBar` + 分类 chips 横排」；`CollectionActivity` / `SettingsActivity` / `TipActivity` 也还没 `attachTopNav`。如需切到 v051 布局，请单独派单（改动集中在：Catalog 侧栏 → 横排分类 chip 两行、3 页接 `TopNavBar.attach`、提示条左缘 48 设计 dp）。
2. 未上机（按约定不操作盒子）：chip 带命中数后的整行宽（6 chip + 「共 N 道」）、置灰 chip / 空结果观感、浅色下「焦点环 + 同色 20% 暖光」的浓淡、网格首末列与标题 / chip 行对齐、Collections 取消收藏后焦点回原位置，均需主盒截图复验。
3. 首页左栏（现为 `TopNavBar`）「按 OK 才切换 / 焦点留导航项」不在本轮写作用域，未改；核对当前 MainActivity / TopNavBar 源码仍为点击/OK 切换。
4. Catalog 侧栏在浅色下的品牌标（`card_2 + line_2`）与右缘 `card_line_soft` hairline 观感待主盒看（色值全走 WA token，如需换 `brand_badge_bg` 请 WA 统一）。
- 运行结果：离线 `:app:testDebugUnitTest` 全量 **281 条 / 32 套件 / 0 失败 / 0 错误**（`UiComplianceTest` 18 条全绿，含新增 `waGlobalVisualTokensRadiiFocusAndCoverPolicy`）；离线 `:app:assembleDebug` **BUILD SUCCESSFUL**，APK `app\build\outputs\apk\debug\app-debug.apk`（36,674,633 bytes，2026-12-21 11:13:05）；日志汇总 `build-logs\wa-global.log`（另 `wa-test.log` / `wa-build.log`）。
- 并发备注：期间其它 worker 在写 MainActivity / HomeContent / Detail* / Search*，出现过临时编译失败与 Kotlin 增量缓存互删（ClassNotFoundException / Could not delete caches-jvm），安静窗口重试后一次全绿；最终快照已包含 WB 的 TopNavBar 接入与 WD/WC 的 B token 改动。
- 遗留：① 其它页面（Catalog / Collection / Detail / Search / Settings / Tip）尚未接 TopNavBar（顶栏由 WB/WC/WD/WE 各自接入，`TopNavBar.attach(root/activity, tab, onSelect)` 一行即可）；② `HintBarView` 键帽圆角仍 4 设计 dp、搜索键帽圆角/行圆角在各自 Activity 内，建议后续改用 `TvRadii.KEYCAP_DP` / `TvRadii.ROW_DP`（不在 WA 写作用域）；③ `colors.xml` 中 `card_line_soft`/`outline` 等旧名仍与 `line_1` 同值，其它页面迁完后可只保留新名；④ 未上机截图复验（按约定不操作盒子）。

---

## v0.5.1 顶栏导航 · Worker WD 搜索页接入 TopNavBar

> 依据：协调者「TopNavBar.kt 已就绪（WA）」+ `ui/TopNavBar.kt` 实际签名 + v051 §1（顶栏导航 / 内容 80px 边距 / 顶部 40px）。写作用域：`SearchActivity.kt`、`logic/SearchQueries.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子、未覆盖 `02-apks`；版本保持 vc15。

### 1. 搜索页接入公共顶栏（TopNavBar）
- `buildContent()` 开头 `attachTopNav(currentTab = TopNavTab.SEARCH, onSelect = …, onSettings = …)`：当前 tab = 搜索（深褐实底 + 奶白字）；`TopNavTab.SEARCH -> Unit`，推荐 / 分类 / 收藏 / 最近只有 OK / 点击才 `startActivity` 切页（推荐 `Intent(this, MainActivity::class.java)`、分类 `CatalogActivity.intent(this, null)`、收藏 / 最近 `CollectionActivity.intent(this, MODE_*)`），齿轮进 `SettingsActivity`；`nav.setOfflineCount(repo.recipeCount)`、`setClock(HomeContent.clockLine(hour, min))` 随 `onResume` 刷新。
- 内容区 `frameParams(top = contentTopInsetDp(), bottom = CONTENT_BOTTOM_MARGIN_DP)`：已挂顶栏 → `TopNavBar.CONTENT_TOP_DP`（52 设计 dp），顶栏缺失时退回 `TvActivity.SAFE_TOP_DP`；左右边距与提示条内边距统一 `TopNavBar.SIDE_INSET_DP`（40 设计 dp = 80px，与顶栏对齐）；搜索顶栏（返回 + 输入框 + 命中数）紧接顶栏下方留 `TOP_BAR_TOP_GAP_DP = 4`，其余布局（结果行 / 空态热门 / 键盘停靠区）不变。
- 焦点衔接：顶栏 tab / 齿轮 `nextFocusDownId = inputDisplay.id`；搜索顶栏「返回」与输入框 ↑ → `topNav.focusTab(TopNavTab.SEARCH)`（几何邻接）；默认焦点仍显式落在键盘首键 Q / 预填结果的输入框（不停在顶栏 / 返回）。
- 提示条：`SearchFocusTarget` 新增 `NAV`（顶栏 tab / 齿轮），`SearchHintPolicy.targetOf(..., inNav = false)` 带默认参数（旧调用兼容），`hints(NAV) = OK 切换 · ↓ 进页面 · BACK 返回`；`SearchActivity.focusTargetOf` 传 `inNav = isInside(view, topNav)`，全局焦点监听同步刷新提示条；`hintBar.setContentInset(40, 40)`。

### 2. 测试 / 构建
- `SearchLogicTest` 21 → **22 条全绿**：新增 `searchPageAttachesTopNavBarAndKeepsFocusChain`（attachTopNav / 当前 tab / 路由 / 离线 + 时钟 / CONTENT_TOP_DP + SAFE_TOP_DP 回退 / SIDE_INSET_DP / 提示条边距 / ↓↑ 焦点衔接 / 默认焦点不变）；`searchHintBarFollowsFocusTarget` 增加 `NAV` 落点与文案断言。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=22 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线全量 `:app:testDebugUnitTest` → **BUILD SUCCESSFUL**，**32 套件 / 281 条 / 0 failures / 0 errors / 0 skipped**（`SearchLogicTest` 22、`UiComplianceTest` 18、`HomeContentTest` 24、`CardFocusVisualTest` 3、`DetailContentTest` 25 均全绿）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`，合并日志 `build-logs/wd-search.log`）。
- 并发备注：期间其它 worker 同时构建导致 Kotlin 增量缓存互删，重试后全绿；无代码改动冲突。

### 3. 遗留
1. 未操作盒子 / 未截图：顶栏 + 搜索顶栏叠放后的纵向压缩（结果区可见 3 整行 + 第 4 行约半行，底部留 31 设计 dp；键盘仍 210 设计 dp 贴底）与 ↑↓ 衔接观感待主盒复验。
2. 顶栏「搜索」tab 选中当前页为 no-op；若产品希望「再按搜索清空关键词」可后续加。
3. `UiComplianceTest.sharedSafeAreaAndBottomMarginConstantsAndUsage` 对 SearchActivity 的 `SAFE_TOP_DP` 断言已通过「顶栏缺失回退 SAFE_TOP_DP」保持通过；待其它页面都接入 TopNavBar 后，WA 可统一把该断言改为「已接顶栏页面用 CONTENT_TOP_DP」。

## v0.5.1 首页整版重做 v3（Worker WB · 顶栏导航 / 整幅出血 Hero / 一桌菜 3 横卡 / 5 个菜谱内容行 / 晨光暖纸）

> 依据：`specs/v051-layout-redesign.md` §1/§2.1/§2.2/§7 + 样张 `design/v051-options/light/home-v3.png` / `home-v3.html`（1920×1080 量取，px ÷ 2 = 设计 dp）+ 协调者四条增量消息（token 集中、B 浅色、首页重做、v2 精进、v3 整合）。
> 写作用域：只改 `MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）。**未改** `UiComplianceTest.kt`（WA 独占）、`TopNavBar.kt`、`TvSurfaces.kt`、`colors.xml`、Detail* / Search / Catalog / Collection / Settings / Tip / data / logic / build.gradle.kts / AndroidManifest / 374 数据；未 git、未操作盒子、未覆盖 `02-apks`；versionCode 仍 15 / 0.5.0-dev。

### 1. 改动（按 home-v3 逐项）

| 项 | 落地 | 关键常量（`HomeContent`，设计 dp / sp） |
|---|---|---|
| 顶栏导航替代左栏 | 调 WA 的 `attachTopNav(TopNavTab.RECOMMEND, …)` + 齿轮 `onSettings`；推荐/分类/收藏/最近/搜索 tab 有落点、只有 OK / 点击才切换；**左栏 rail / RAIL_* / buildRail 全部删除**；内容从 `TopNavBar.CONTENT_TOP_DP`（52）起、底部 `CONTENT_BOTTOM_MARGIN_DP`（38）；提示条 `setContentInset(40, 40)` | `CONTENT_SIDE_PAD_DP = 40`、`CONTENT_WIDTH_DP = 880`、`CONTENT_TOP_GAP_DP = 8` |
| Hero 左文右整幅出血图 | 图 360×178（720×356px），右缘贴屏右（右出血 40 + 屏外多画 20 → 只用 uniform 圆角 20 设计 dp 即得「左圆角、右侧直角贴边」）；`FadeOverlayView` 左端 28% bg_0→透明渐隐融入纸底；`covers/full`（full=true）；文字列 380 宽（40..420），图从 600 起（渐隐 600..700）→ 文字不压图；不叠描边 / 不加 `TvSurfaces.hero` 卡 | `HERO_HEIGHT_DP = 178`、`HERO_TEXT_WIDTH_DP = 380`、`HERO_COVER_WIDTH_DP = 360`、`HERO_COVER_RADIUS_DP = 20`、`HERO_COVER_FADE_RATIO = 0.28` |
| Hero 文字 | kicker `今晚吃什么` 10.5；菜名 **37/800**（74px，字距 0.04em）长名自适应最小 26（`heroTitleWidthDp` 含字距、实测 `paint.measureText` 逐 0.5 缩，374 道全部单行不截断）；事实条一行（数字 15/800 + 单位 10 + 1px 分隔线），**时长 / 热量数字 `amber_accent` 暖橙，星级 `t_1`，单位 `t_3`**；简介 12sp × 2 行（行盒 1.5）；「看做法」= `Widgets.primaryPill`（深褐 + `on_primary` 奶白字 + ring 焦点）+「换一道」= `Widgets.ghostPill`；按钮高 26 / 间距 7 | `HERO_TITLE_SP = 37`、`HERO_TITLE_MIN_SP = 26`、`HERO_TITLE_LETTER_SPACING = 0.04`、`HERO_FACT_* 15/10/3/9/18.5`、`HERO_SUMMARY_SP = 12`、`HERO_BUTTON_HEIGHT_DP = 26` |
| 一桌菜（功能全保留） | 标题前 **2.5×12 暖橙竖条** + 标题 15/800 + 今晚搭配 / 我选的菜 + 右侧「换一桌 / 清空」药丸（11sp/高 20）；一排 **3 张横向白卡** `TvSurfaces.card`（圆角 10、内边距 5、高 68）+ 图 103×58（≈16:9、圆角 8）+ 菜名 13/700（2 行）+ `荤 · 40 分钟` 9.5；自动搭配 / 今晚菜单 / 换一桌 / 清空（确认弹层）/ 点菜进详情全部保留；按样张去掉底部「1 荤 · 1 素 · 1 汤」页脚 | `TABLE_CARD_WIDTH_DP = 285.33`、`TABLE_CARD_HEIGHT_DP = 68`、`TABLE_COVER_* 103×58/8`、`TABLE_ROW_GAP_DP = 12` |
| 按场景找 → 5 个菜谱内容行 | `30 分钟内`（156）/ `新手友好`（134）/ `空气炸锅` / `早餐`（25）/ `汤与粥`（24）：标题前暖橙竖条 + 标题 14/800 + **真实计数**（`sceneRecipes` 走 `RecipeFilters` / 分类 key，与分类页同口径）；每行 `HorizontalScrollView` 一排**等宽铺满 5 张**菜品卡（卡宽 168.8 = (880−9×4)/5，图高 86 圆角 8，菜名 11 + `约 X 分钟 · 难度 ★★` 9 走 `RecipeFilters.cardSubtitle`），每行最多铺 10 张（2 屏），左右键行内移动并自动滚动，上下键按几何换行 | `DISH_CARD_WIDTH_DP = 168.8`、`DISH_COVER_HEIGHT_DP = 86`、`DISH_ROW_VISIBLE = 5`、`DISH_ROW_MAX_ITEMS = 10` |
| 今日小技巧 | 低高度一条入口 58（整条可聚焦 `focusedScale 1.0`、`TvSurfaces.tip`、无摘要、OK 进 TipActivity），`查看技巧 ›` 药丸 24 | `TIP_ROW_HEIGHT_DP = 58` |
| 焦点 / 提示条 / §11 不回退 | 默认焦点 = Hero「看做法」；全部可聚焦控件统一注册表 + 同一 `OnKeyListener`：↑↓←→ 按**当前真实矩形**走 `focusBelow/focusUp/focusRight/focusLeft`（内容行 ←→ 先走行内相邻卡、行外卡片不参与上下邻接 → 不跨列 / 不回绕、无邻接原地停住）；顶栏 ↑ 原地 / ↓ 回「看做法」/ ←→ 只在顶栏内（含齿轮）；Hero ↑ → 更新提示条按钮（有）或顶栏「推荐」；全局焦点变化 → `lastFocusTag` + 提示条 OK 文案；返回首页 `restoreFocusTag`（`nav:*` / `banner:*` → `hero_detail`，内容区保持原焦点） | `HomeContent.okHint / hintHints / restoreFocusTag / isContentTag` |
| 颜色 / 主题集中 | MainActivity **零十六进制颜色字面量**（旧 `0x99100D0B` 等全部去掉；渐隐用 `Color.argb(0, …)` 拆通道）；全部 `R.color.*`（B 浅色 token：bg_0 / card_0 / card_1 / card_2 / t_1 / t_2 / t_3 / amber_accent / line_1 / on_primary / ring / bg_0 渐隐）+ `TvSurfaces.*` / `Widgets.*` / `TvRadii.*`；无 `TvSurfaces.hero` / `photoGlow` 深色卡残留 | `HomeContent` 常量 + `TvRadii` |

### 2. 测试 / 构建

- `HomeContentTest` **24 条全绿**（日志 `build-logs/wb-v051-home-test.log`，`app/build/test-results/.../HomeContentTest.xml`：tests=24 failures=0 errors=0）：更新 `scenesMatchDesignOrderAndTargets` / `heroFacts*` / `heroTitleFitsForAllRecipes`（37 起、10 字长名 36.5）/ `heroFactsFitForAllRecipes` / 几何邻接（按 v3 坐标）/ `defaultFocusIsHeroPrimaryAndHintFollowsFocus`（含 `dish:*` `nav:*` `banner:*`）/ `returnHomeFocusSyncsWithCurrentPage`；新增 `sceneRowsUseRealFilterAndCategoryCounts`（30 分钟内=156、早餐=25、汤与粥=24、新手友好 / 空气炸锅 = `RecipeFilters.count`）、`heroLayoutMatchesV3Mockup`、`tableCardsMatchV3Mockup`、`dishRowsMatchV3Mockup`、`topNavRowMovesWithinItselfOnlyWithLargeGap`、`homeMatchesV3StructureAndLightTokenPolicy`（顶栏接入 / 无左栏 / 出血 Hero / 渐隐 / 白卡 / 内容行 / 几何邻接 / 无十六进制颜色 / 无深色死常量 / 无做饭残留）。
- 离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK `app-debug.apk`；日志 `build-logs/wb-v051-home-test.log`）。
- 全量 `:app:testDebugUnitTest`（最终快照 11:17，`build-logs/wb-v051-test-summary.txt` / `build-logs/wb-v051-test-full.log`）：**32 个测试类 281 条全绿（0 failures / 0 errors）**，含 `HomeContentTest` 24、`UiComplianceTest` 18（WA 新写的 v0.5.1 首页护栏全部通过）；11:05 曾有一次 `UiComplianceTest.sharedSafeAreaAndBottomMarginConstantsAndUsage` 因 SearchActivity（WD 作用域）失败，随后 WD 已修。
- 说明：五个 worker 共用 `app/build`，本轮多次撞车（`kotlin-classes` 被并发清理 / `test-results` 删不掉），重跑即过；最终 `compileDebugKotlin` 0 warning、`assembleDebug` UP-TO-DATE。
- 为不阻塞同包单测编译，`HomeContent` 保留两个 0.5.0 旧名常量（`TABLE_COL_WIDTH_DP = TABLE_CARD_WIDTH_DP`、`TABLE_TEXT_INSET_DP = TABLE_CARD_PAD_DP`），语义已变，新断言请用 `TABLE_CARD_* / TABLE_COVER_*`。
- 另外清理了两个旧 API：`tableFoot`（按样张去掉一桌菜页脚）、`SCENE_*` 的 subtitle；`tonightFoot` 仅保留为纯函数（未在界面使用）。

### 3. 遗留

1. **未上机（按约定不操作盒子）**：1080p 主盒逐屏看 顶栏 + Hero 出血图（左渐隐接缝 / 左圆角 / 上下留白）、一桌菜 3 白卡、5 行内容行（一屏 1–2 行、行内横向滚动焦点手感）、提示条与滚动条；Hero 左渐隐用 `bg_0` 覆盖近似 CSS mask，若主盒觉得与页面暖光有轻微色差可改 `bg_1` 或改成真 alpha mask。
2. 样张与协调者文字有 2 处小差：菜名样张 74px（=37 设计 sp，已按样张）vs 消息「72/800」；菜品卡图在样张是 337.6×172（≈1.96:1，已按样张 5 等宽 + 图高 86 + centerCrop）vs 消息「16:9」；如需严格 16:9 可把 `DISH_COVER_HEIGHT_DP` 调到 94.95（行高 +9）。
3. 小字按样张取 9–9.5 设计 sp（菜名 11 / 副信息 9 / 计数 9.5，主盒实为 18–19px）；若主盒觉得偏小可整体 +1 设计 sp。
4. 顶栏 tab 的提示条文案统一为「OK 打开」（推荐为当前页 no-op）；数据包更新提示条按 `banner:update` / `banner:later` 给「更新 / 稍后」。
5. 内容行每行最多铺 `DISH_ROW_MAX_ITEMS = 10` 张（2 屏）；若希望铺满该行全部命中（如 30 分钟内 156 张）需改 MainActivity 取数上限并评估内存 / 构建耗时。

---

## v0.5.1 布局改版 · Worker WE：分类 / 收藏 / 最近 / 设置 接顶栏 + 分类 chips 带数量 + 4 列大卡网格 + 空态去逛逛（versionCode 仍 15）

> 依据：协调者消息「【新 spec 最高优先】分类/收藏/最近/设置：去左侧栏改顶栏、分类 chips 带数量、4 列大卡网格、空态引导、B 浅色」+「TopNavBar.kt 已就绪」+ `specs/v051-layout-redesign.md` §1 / §5 / §6 / §7 + `design/v051-options/light/style-light.css`（B token）。
> 写作用域：`CatalogActivity.kt`、`CollectionActivity.kt`、`SettingsActivity.kt`、`test/.../MiscScreensTest.kt`（重写）、`PROGRESS.md`；`TipActivity.kt` / `ui/ContinuousRecipeGrid.kt` / `ui/FocusableCardView.kt` / `ui/HintBarView.kt` / `CardFocusVisualTest.kt` 沿用上一轮（已走 B token / `TvRadii`）。未改：MainActivity / HomeContent / Detail* / SearchActivity / Widgets / TvSurfaces / EmberBackdrop / TvActivity / TopNavBar / colors.xml / RecipeCardView / RecipeCoverView / data / logic / build.gradle.kts / AndroidManifest / 374 数据 / `UiComplianceTest.kt`（WA 独占）；未 git、未操作盒子、未覆盖 `02-apks`；版本仍 `versionCode 15` / `0.5.0-dev`。

### 1. 分类页（`CatalogActivity`，v051 §5）

| 项 | 落地 |
|---|---|
| 去左侧大分类栏 → 公共顶栏 | 删除 `buildSidebar` / `SidebarItemView` / `SIDEBAR_WIDTH_DP` / `sectionLabel` / 侧栏品牌标与分隔线（`Widgets.sidebarItem` 0 引用）；`attachTopNav(currentTab = TopNavTab.CATALOG, onSelect = { onNavTabSelected(it) }, onSettings = { SettingsActivity })`；顶栏 5 tab 路由齐全（推荐 → `MainActivity` `CLEAR_TOP|SINGLE_TOP`、收藏 / 最近 → `CollectionActivity`、搜索 → `SearchActivity`，分类 = 当前页 Unit）；`setOfflineCount(repo.recipeCount)` + `setClock(HomeContent.clockLine(...))`（`onResume` 刷新）；内容 `frameParams(top = contentTopInsetDp(), bottom = CONTENT_BOTTOM_MARGIN_DP)`，`contentTopInsetDp() = if (topNav != null) TopNavBar.CONTENT_TOP_DP else TvActivity.SAFE_TOP_DP`；`setDesignPadding(TopNavBar.SIDE_INSET_DP, 0, SIDE_INSET_DP, 0)`（40 设计 dp）|
| 分类 chips 横排（带真实数量） | 一行 11 个 chip：全部 374 + 10 类（按 `CatalogChips.CATEGORY_ORDER`：荤菜 111 / 素菜 65 / 汤与粥 24 / 早餐 25 / 主食 59 / 水产 28 / 甜品 19 / 饮料 23 / 酱料和其它材料 10 / 半成品加工 10），文案 `CatalogChips.label(name, count)` = `名称 数量`；**12 设计 sp 粗体 / 左右 6 设计 dp / 间距 5**（`rowWidthDp` 估算 ≈ 804 ≤ 内容宽 880，单测断言）；容器 `HorizontalScrollView`（`clipChildren=false` + 上下 4 设计 dp，放不下时横向可滚、焦点自动滚入可见区）；**选中 = 深褐 `nav_active_bg` 实底 + 奶白 `nav_active_text`**（与顶栏当前 tab 同一套当前态），未选中 = `card_0` 白底 + 1px `line_1` + `t_2`，聚焦 = `card_2` + ring 3px + 1.04（`TvRadii.ringPx / FOCUS_SCALE / PILL_DP / hairlinePx`）；数量 0 兜底置灰 + 不可点 + 不可聚焦；**只按 OK（点击）才切分类，切换后焦点留在该分类 chip 上** |
| 筛选 chips（带当前分类命中数） | 沿用 `Widgets.chip`（12.5 设计 sp，左右 8 / 上下 4.5 设计 dp）+ `CatalogChips.counts(base)` → `30 分钟内 156`、`难度 ≤2 134`、`空气炸锅 0`；**命中 0 → 置灰（alpha 0.38）+ 不可点 + 不可聚焦**（方向键跳过）；`focusOrder` 从当前筛选起先往后、再往前找最近可用 chip，全灰回分类 chip；无结果结果区文案 `CatalogChips.emptyText(filter, base.size)`（`这个分类暂时没有菜谱` / `「空气炸锅」在本分类没有匹配的菜 · 换个筛选或分类`）+ 「共 0 道」一起置灰 |
| 4 列大卡网格 | `ContinuousRecipeGrid`（卡片宽 `MATCH_PARENT` 随列宽、16:9 封面、菜名 2 行 13.5 设计 sp、副信息 `RecipeFilters.cardSubtitle` = `约 X 分钟 · 难度 ★★` 10.5 设计 sp）；左右 padding 0 + 对称半列距 4 设计 dp → 首末列与 chips 行对齐、4 列等宽无空洞；连续追加批次、无页码不变；标题行整行删除（搜索已进顶栏，不再有「搜索菜名 / 首字母」chip）|
| 焦点几何邻接 | 顶栏 tab / 齿轮 ↓ → 当前分类 chip（`nextFocusDownId` + KeyListener 双保险）；分类 chip ↑ → `topNav.focusTab(CATALOG)`、↓ → 当前筛选 chip（置灰则最近可用）；筛选 chip ↑ → 当前分类 chip、↓ → 网格（`focusGridFromChips` 按记忆卡片）、最左 / 最右可用 chip ←→ 原地停住；网格首行 ↑ → 当前筛选 chip（`upFocusTargetId` 兜底）、行首 ← `onLeftEdge = { true }` 原地停住（无左侧栏）；返回 / 重建按 uid 恢复焦点与滚动（`restoreGridFocus`）|
| 提示条随焦点（`CatalogHints`） | 4 区：`ZONE_NAV`（方向键 浏览导航 · OK 切换页面 · ↓ 看分类 · BACK 返回）/ `ZONE_CATEGORY`（←→ 选分类 · OK 切换分类 · ↓ 选筛选 · BACK）/ `ZONE_FILTER`（←→ 换筛选 · OK 应用筛选 · ↓ 看菜品 · BACK）/ `ZONE_GRID`（方向键 浏览 / 选择 · OK 查看详情 · 长按 OK 收藏 / 取消 · ▼ 到底继续加载（还有时）· BACK 返回）；`root.viewTreeObserver.addOnGlobalFocusChangeListener` → 区域变化才 `setHints`（同签名不重建）；`setContentInset(TopNavBar.SIDE_INSET_DP, SIDE_INSET_DP)`；右侧页名仍 `HINT_RIGHT = "分类 · 离线"` |
| 纯逻辑（可单测） | `CatalogChips`：`label(name|filter, count)` / `isAvailable` / `counts` / `firstAvailable` / `lastAvailable` / `focusOrder` / `orderIndex` / `emptyText` / `rowWidthDp` / `textWidthDp` |

### 2. 收藏 / 最近（`CollectionActivity`，v051 §6）

- **顶栏**：`attachTopNav(currentTab = navTab, onSelect, onSettings)`，`navTab = if (isFavorites) TopNavTab.FAVORITES else TopNavTab.RECENT`；收藏 ↔ 最近走 `switchMode`（`startActivity(intent(this, newMode)) + finish()`，不叠栈）；**删除返回胶囊**（顶栏取代）；`setOfflineCount` + `setClock`；内容 `top = contentTopInsetDp()`、`SIDE_INSET_DP` 左右。
- **标题行**：`我的收藏 / 最近观看` 16 设计 sp 粗体 + `共 N 道 · 长按 OK 可取消收藏`（最近：`共 N 条 · 最多保留 50 条`）10.5 `t_3` + 右侧「清空」`Widgets.ghostPill`（高 24 设计 dp，有数据才可聚焦）；标题行高 26 设计 dp。
- **网格**：同一 `ContinuousRecipeGrid`（4 列、16:9、菜名 2 行、`约 X 分钟 · 难度 ★★` / 最近 `看过 · 相对时间`）；行首 ← 原地停住；首行 ↑ → 顶栏当前 tab。
- **空态**：一句说明 + 「去逛逛」主按钮（`Widgets.primaryPill` 深褐底 + 奶白字）：收藏 → `CatalogActivity`；最近 → `MainActivity`（`CLEAR_TOP|SINGLE_TOP`）。
- **焦点 / 刷新**（沿用上一轮并适配顶栏）：清空 ↓ → `focusGridOrEmpty()`（记忆卡片 / 第 0 项 / 空态按钮）、↑ → 顶栏当前 tab；顶栏 ↓ → 同上；`onResume` 内容未变（`CollectionListDiff` 签名一致）→ 不重新 submit（保留旧内容 / 滚动 / 焦点，不闪骨架），只在焦点丢失或 uid 消失时按 `indexBefore` 恢复（取消收藏后落原位置）。
- **提示条（`CollectionHints`）**：`ZONE_NAV`（浏览导航 / OK 切换页面 / ↓ 看菜品）/ `ZONE_HEADER`（OK 清空列表 · ↓ 看菜品 · BACK）/ `ZONE_EMPTY`（OK 去逛逛 · BACK）/ `ZONE_GRID`（长按 OK 取消收藏（收藏页）/ 收藏 / 取消收藏（最近页）· ▼ · BACK）；右侧仍 `hintRightText()`。

### 3. 设置（`SettingsActivity`，v051 §6）

- **顶栏**：`attachTopNav(currentTab = TopNavTab.RECOMMEND, onSelect, onSettings = { finish() })` 后把 `tabViews` 全部 `isSelected = false` → **设置页挂顶栏但不高亮任何 tab**；tab 只有 OK / 点击才切页（推荐 / 分类 / 收藏 / 最近 / 搜索 五路由）；齿轮 / OK = 回上一页（不再叠一层设置页）；`setOfflineCount` + `setClock`；删除返回胶囊。
- **内容**：`top = contentTopInsetDp()`、`SIDE_INSET_DP` 左右；页面标题「设置」16 设计 sp；**5 分组卡片不变**（应用信息 / 数据包 / 更新 / 存储 / 关于与许可，`TvSurfaces.card(13f)`）；字号不变（分组标题 13.5 / label 10.5 / value 12.5 / 按钮 12.5）；检查菜单更新 / 检查应用更新 / 取消下载 / 回滚 / 清空 最近 · 收藏 / spinner / 禁用 / 重试 / 上次检查 全部原样。
- **焦点**：`wireNavFocus()`（`ensureNavViewIds()` 给 WA 顶栏视图补稳定 id）：顶栏 tab / 齿轮 ↓ → `checkUpdateBtn`，`checkUpdateBtn.nextFocusUpId` → 顶栏「推荐」tab；其余顺序不变（检查菜单更新 ↓ 检查应用更新 →（下载中 取消下载）→ 回滚 → 清空最近 → 清空收藏）；初始焦点仍 `checkUpdateBtn.post { if (currentFocus == null) checkUpdateBtn.requestFocus() }`。
- **提示条（`SettingsHints.hints(okLabel, zone)`）**：`ZONE_NAV`（浏览导航 / OK 切换页面 / ↓ 设置项 / BACK）/ `ZONE_ITEM`（方向键 选择 · OK 跟当前焦点按钮：检查菜单更新 / 检查应用更新 / 取消下载 / 回滚到内置数据包 / 清空最近观看 / 清空收藏 / 确定 · BACK）；右侧仍 `"设置 · 离线"`。

### 4. 技巧页（`TipActivity`）

- 只读阅读页（非主导航），保持 `‹ 返回` 胶囊 + 提示条随焦点（正文 / 返回）；B token、字号（16 / 13 / 12.5 / 10.5）沿用上一轮，本轮未改。

### 5. 测试 / 构建

- `MiscScreensTest` 重写为 **8 条**（`app/src/test/java/com/yexingyu/howtocook/tv/MiscScreensTest.kt`）：
  1. `catalogChipsCarryRealCounts`（6 筛选计数 = `RecipeFilters.count`；`全部 374` / `30 分钟内 156` / `荤菜 111` / `空气炸锅 0`；10 类都有数量；真实数据有 0 命中组合）；
  2. `catalogCategoryChipsOrderAndSingleRowFit`（10 类顺序 = v051 §5；全部 + 10 类一行估算宽 ≤ 内容宽 880）；
  3. `catalogFilterChipsSkipUnavailableFocusTargets`（置灰判定 / `focusOrder` 跳过 / 全灰回空 / 空结果文案 / 6 筛选 + 共 N 道 ≤ 880）；
  4. `hintBarsFollowFocusZone`（分类 4 区 / 收藏 3 区 + 空态 / 设置 2 区 / 技巧 2 区）；
  5. `collectionListDiffSkipsUnchangedResubmit`；
  6. `catalogPageUsesTopNavAndCategoryChips`（`attachTopNav(currentTab = CATALOG)`、无 `sidebarItem` / `sectionLabel` / `SIDEBAR_WIDTH_DP`、深褐选中 chip、数量、横向滚动、置灰跳过焦点、几何邻接、`HINT_RIGHT`、`intent(...)` 深链入口）；
  7. `collectionAndSettingsPagesUseTopNav`（`navTab` FAVORITES/RECENT、去 `backPill`、空态去逛逛、`focusGridOrEmpty`、不重复提交、设置无高亮 tab / `tabView.isSelected = false` / `wireNavFocus` / 初始焦点）；
  8. `settingsAndTipKeepFontFloorTokensPanelsAndUpdateBehaviour`（5 分组 / 字号下限 / `TvSurfaces.card` / 更新检查行为 / 写作用域 7 文件无旧 token、无 A 深色死色、无 < 10.5 字号常量）。
- 离线 `:app:testDebugUnitTest`（全量，11:24-11:26，日志 `build-logs/we-v051-test.log`，归档 `build-logs/we-v051-results/*.xml`）：**32 套件 283 条，282 通过 / 1 失败 / 0 错误**；`MiscScreensTest 8/0`、`CardFocusVisualTest 3/0`、`UiComplianceTest 18/1`（唯一失败见下），其余 30 套件全绿。
- **唯一失败（WA 独占文件，本轮未改，需 WA 同步）**：`UiComplianceTest.catalogSidebarNoLongerDuplicatesGlobalNavigation` —— 旧断言 `catalog.contains("sectionLabel(\"分类\")")` 与 `catalog.contains("Widgets.sidebarItem(this, \"全部\"")`，与 v051 §5「去掉左侧大分类栏」直接冲突；请把该测试改为断言 `attachTopNav(` + `currentTab = TopNavTab.CATALOG` + `categoryChips` / `CatalogChips.label` + `!catalog.contains("Widgets.sidebarItem(")`。
- 离线 `:app:assembleDebug`（11:27:45，日志 `build-logs/we-v051-build.log`，合并 `build-logs/we-v051.log`）：**BUILD SUCCESSFUL in 24s**（`compileDebugKotlin` 已在上一条 test 编译通过，`packageDebug` + `assembleDebug` 执行），APK `app/build/outputs/apk/debug/app-debug.apk` 36,674,633 B（未复制 / 未覆盖 `02-apks`）。

### 6. 遗留 / 给协调者

1. **`UiComplianceTest.catalogSidebarNoLongerDuplicatesGlobalNavigation` 需 WA 同步**（见上，旧侧栏断言 vs v051 去侧栏）；除它之外全量 283 条已绿。
2. **未上机（按约定不操作盒子）**：1080p 主盒复验 ① 分类 chips 一行 11 个在真实字体下是否放得下（估算 804 / 预算 880，放不下时 `HorizontalScrollView` 可滚、焦点自动滚入）；② 深褐选中 chip + 奶白字的对比、聚焦 chip（card_2 + ring）与选中态区分；③ 分类页无标题行后首屏可视行数（顶栏 52 + chips ≈ 33 + 筛选行 ≈ 30 → 网格 ≈ 370 设计 dp，约 2 行大卡）；④ 收藏 / 最近空态「去逛逛」；⑤ 设置页无高亮 tab 的顶栏观感与齿轮 OK 返回上一页。
3. 设置页「齿轮」在本页的行为是 `finish()`（回上一页），如果协调者希望是「无操作」或「回首页」请告知，一行可改。
4. 收藏 ↔ 最近切换用 `startActivity + finish()`（同一页面换模式不叠栈）；顶栏「推荐」统一 `CURRENT_TOP|SINGLE_TOP` 回首页（`MainActivity` 为 singleTop，不新开栈）。
5. 分类 / 收藏 / 设置三页的顶栏 `setClock` 只在构建与 `onResume` 刷新（不像首页有分钟定时器），如需跨分钟自走可复用首页的定时器策略。
---

## v0.5.1 §9 顶栏修复：实底遮挡 + 停留即切换（Worker WA）

> 依据：specs/v051-layout-redesign.md §9（操作者主盒 vc16 实测）。写作用域：ui/TopNavBar.kt、ui/TvActivity.kt（attachTopNav 透传参数）、	est/.../ui/UiComplianceTest.kt；未改其它 Activity / colors / data / logic / build.gradle.kts / AndroidManifest；未 git、未操作盒子、未覆盖 02-apks；versionCode 未动（协调者统一升 17）。

### 1. 顶栏实底 / 遮挡（§9-1）
- TopNavBar.init：ackground = NavBarSolidDrawable(context) —— **完全不透明**（PixelFormat.OPAQUE）的 g_1 #FCF8F1 实底，仅下缘 BAR_FADE_DP = 10 设计 dp 渐隐到 g_0 #F7F1E7；颜色取 R.color.bg_1/bg_0 token（无十六进制）。
- z-order：elevation = UiScale.dpf(BAR_ELEVATION_DP)（2 设计 dp）+ attach 时 ar.bringToFront() → 滚动内容永远压在顶栏实底之下，不再透到 HowToCook / 推荐 字上。
- 顶栏几何不变：BAR_HEIGHT_DP = 32、TOP_INSET_DP = 20、CONTENT_TOP_DP = 52。

### 2. 停留即切换（§9-2，去抖 250ms）
- 新增 TAB_DWELL_MS = 250L（200–300ms 区间）；焦点落到**非当前** tab → scheduleDwell(tab)：先 cancelDwell()（
emoveCallbacks(dwellRunnable)）再 postDelayed(dwellRunnable, TAB_DWELL_MS)；到点 ireDwell() 仅在「仍在该 tab 焦点 + 已附着窗口 + tab != currentTab」时调 onSelect(tab)。
- 焦点移走（pendingDwellTab == tab 时 cancelDwell()）/ 离窗（onDetachedFromWindow）/ setCurrentTab 均取消 pending；快速扫过多个 tab 只触发最后停留的那个（不会连开多个 Activity）。
- **当前 tab 不触发**：scheduleDwell 与 ireDwell 双重 if (tab == currentTab) return；初始聚焦当前 tab（ocusTab(currentTab) / utoFocusCurrentTab）不切页。
- 点击 / OK 仍保留 .setOnClickListener { onSelect?.invoke(tab) }（兜底，不依赖）；只对顶部导航生效，内容按钮逻辑未动。
- ttach(root, currentTab, onSelect, onSettings, onTabFocused, autoFocusCurrentTab: Boolean = true) / ttach(activity: TvActivity, …, autoFocusCurrentTab = true) / TvActivity.attachTopNav(…, autoFocusCurrentTab = true)：默认 true，自动聚焦当前 tab（双 post，且仅当 
oot.findFocus() == null 时才 ocusTab(currentTab) → 页面自己的初始焦点优先）；冷启动首页传 false 由 WB 处理。

### 3. 测试 / 构建
- UiComplianceTest.leftRailSwitchesOnOkOrClickOnly 重写为停留去抖断言（250ms 常量与区间、postDelayed/removeCallbacks 取消、currentTab 双重不触发、焦点回调只 scheduleDwell 不直接 onSelect、离窗取消、点击兜底、autoFocusCurrentTab 透传 + findFocus 守卫、focusTab 存在）；waGlobalVisualTokensRadiiFocusAndCoverPolicy 增实底遮挡断言（NavBarSolidDrawable 取 bg_1/bg_0、OPAQUE、下缘渐隐 8–12 设计 dp、elevation + bringToFront）并同步 KDoc。
- 结果：离线 :app:testDebugUnitTest 全量 **283 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 18 条、SearchLogicTest 22 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 36,468,570 bytes，2026-12-21 13:21:16）；日志 uild-logs\wa-vc17.log。
- 并发备注：首跑时 SearchLogicTest.searchDefaultFocusLandsOnCurrentNavTab 因 WD 正在改 SearchActivity 临时失败一次，重试即全绿。
- 遗留：① MainActivity 冷启动需 WB 传 utoFocusCurrentTab = false（否则冷启动焦点会落到当前「推荐」tab；不会触发误切）；② 其余页面用默认 true，页面自己的初始焦点（卡 / 键盘 / 设置项）优先于自动聚焦；③ HintBarView/搜索键帽圆角等仍不在 WA 域；④ 未上机复测（按约定不操作盒子）。

---

## v0.5.1 §9 小配套 · Worker WD 搜索（顶栏停留 250ms 即切换）

> 依据：§9 第 2 条（顶部导航改为停留即切换）+ 协调者派单。写作用域：`SearchActivity.kt`、`logic/SearchQueries.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子、未覆盖 `02-apks`；版本保持 vc15。

### 1. 默认焦点 / 顶栏切换配套
- 进入搜索页默认焦点改为顶栏当前 tab「搜索」：`SearchInitialFocus` 新增 `NAV_TAB`，`SearchHintPolicy.initialFocus()` 一律返回 `NAV_TAB`（与预填无关）；`SearchActivity.applyInitialFocus` 调 `topNav?.focusTab(TopNavTab.SEARCH)`（与 `TopNavBar` 的 `autoFocusCurrentTab = true` 双保险；`attachTopNav` 显式传 `autoFocusCurrentTab = true`）；顶栏缺失时兜底键盘首键 Q。26 键键盘、结果区、BACK / 提示条行为不变；`↓` 从顶栏 tab → 输入框（`nextFocusDownId = inputDisplay.id`），输入框 ↓ → 结果 / 热门，末行 ↓ → 键盘仍可达；预览预填 `q=` 只填词不抢焦点。
- `onNavTabSelected`：`RECOMMEND` 分支改为 `Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_FOCUS_NAV_TAB, true)`（读 WB 在 MainActivity 定义的 `EXTRA_FOCUS_NAV_TAB = "focus_nav_tab"`），让首页把焦点留在顶栏「推荐」tab；其余 tab 走既有 intent。
- 提示条：`SearchFocusTarget.NAV` 文案改为 §9 口径 `方向键 停留切换 · ↓ 进页面 · BACK 返回`（旧「OK 切换」作废）。

### 2. 测试 / 构建
- `SearchLogicTest` 22 条全绿：`searchDefaultFocusLandsOnKeyboardOrInputNeverBack` → `searchDefaultFocusLandsOnCurrentNavTab`（纯函数 4 组预填组合一律 `NAV_TAB`；源码护栏 `topNav?.focusTab(TopNavTab.SEARCH)` / `NAV_TAB` 分支 / `nextFocusDownId = inputDisplay.id` / 无顶栏兜底键盘 Q / 预填输入框兜底）；`searchPageAttachesTopNavBarAndKeepsFocusChain` 增 `autoFocusCurrentTab = true` 与 `MainActivity.EXTRA_FOCUS_NAV_TAB` 断言；NAV 提示文案同步。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=22 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`，合并日志 `build-logs/wd-search.log`）。
- 离线全量 `:app:testDebugUnitTest` → 32 套件 / **286 条 / 1 失败**，唯一失败为 `HomeContentTest.section9ScrollClipFocusChainAndNavTabExtra`（WB 自己的首页 §9 用例：`verticalFallback 兜底（最后一行 ↓ → 今日小技巧）`，与本轮搜索改动无关）；`SearchLogicTest` 22、`UiComplianceTest` 18 全绿，搜索相关断言全过。

### 3. 遗留
1. 未操作盒子 / 未截图：进入搜索页焦点落「搜索」tab、停留切页去抖（250ms）与 ↓ 到输入框 / 键盘的实机手感需主盒复验（按约定不操作盒子）。
2. 全量测试中 WB 的 `HomeContentTest.section9ScrollClipFocusChainAndNavTabExtra` 失败由 WB 收口。
3. 其它页面（分类 / 收藏 / 详情 / 设置 / 技巧）若也要「进入落当前 tab」，按同一口径 `SearchInitialFocus.NAV_TAB` 思路接 `attachTopNav(autoFocusCurrentTab = true)` + 页面初始焦点让位即可。

## v0.5.1 §9 首页修复（Worker WB · 滚动/遮挡/焦点链 + 顶栏 extra + 背景小插图 + 温暖话术）

> 依据：`specs/v051-layout-redesign.md` §9（操作者主盒 vc16 实测）+ 样张 `design/v051-options/light/home-v4.png` / `home-v4.html`。
> 写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt` + 新建 `res/drawable/ic_illus_pot|garlic|chili|bowl.xml`（+ PROGRESS）。**未改** `TopNavBar.kt` / `TvActivity.kt` / `TvSurfaces.kt` / `colors.xml` / `UiComplianceTest.kt` / 其它页面 / data / logic / build.gradle.kts / AndroidManifest / 374 数据；未 git、未操作盒子、未覆盖 `02-apks`；versionCode 未动（协调者统一升 17）。

### 1. 滚动 / 遮挡 / 焦点链（§9-1）

1. **内容不画到顶栏上**：首页滚动容器 `ScrollView` 保持 `topMargin = dp(TopNavBar.CONTENT_TOP_DP)`（52 设计 dp，顶栏下）、`bottomMargin = dp(TvActivity.CONTENT_BOTTOM_MARGIN_DP)`（38 设计 dp，提示条上），显式 `clipChildren = true` + `clipToPadding = true`；`buildContent()` 末尾再 `topNav?.bringToFront()`（配合 WA 顶栏的实底 `NavBarSolidDrawable` + `elevation = 2`），滚动内容永远压在顶栏实底之下、不再透到 HowToCook / 推荐字上。
2. **聚焦卡完整露出**：新增 `ensureFocusedVisible(v)`，在全局焦点监听、方向键移动、`onResume` 恢复、换一道 / 换一桌 后统一调用（`homeScroll.post`，等自动滚动完成后兜底）：以 scroll 自己的可见矩形为可见区（= 顶栏下 52 / 提示条上 38，再留 `FOCUS_VISIBLE_MARGIN_DP = 2` 呼吸余量），纵向超出 → `homeScroll.scrollBy(0, dy)`；行内菜品卡横向超出 → 最近的 `HorizontalScrollView.scrollBy(dx, 0)`；只校正 scroll 的后代（顶栏 tab / 齿轮不触发回顶）。
3. **↓/↑ 焦点链（修「汤与粥行两张卡来回跳」）**：
   - 根因：`HomeContent.focusBelow/focusUp` 只判 `centerY` 大小，同排两张卡（菜名换行导致高度差几像素时）中心 Y 有差 → 互相被当成「下方 / 上方」候选，于是在同排卡之间来回跳、进不了「今日小技巧」。
   - 修复：`HomeContent` 新增 `sameRow(from, c)`（两矩形垂直重叠 ≥ 较矮者高度的 50% ⇒ 同一行），`focusBelow` **与** `focusUp` 先 `if (sameRow(from, c)) return` → 同排卡永不参与上下邻接（同排只用 ←/→ 行内相邻）。
   - 链完整：5 个内容行最后一行（汤与粥）↓ → 今日小技巧行（`verticalFallback` 兜底：`tipRect.top >= fromRect.bottom - 1` 直接落 tip，不被列宽 / 横向视口规则卡住）→ 再 ↓ 原地停住（`from === tip` 返回 null）；↑ 反向（小技巧行 ↑ → `verticalFallback` 取上方最近列内容卡 / 几何 `focusUp` 同列最近卡）。
   - 方向键仍先走 `HomeContent.focusBelow/focusUp/focusRight/focusLeft`（真实窗口矩形，行内横向滚出屏外的卡不参与上下）；←/→ 行内仍走 `dishRowNeighbors`（行内末尾停住，`HorizontalScrollView` 自动滚到新卡）；顶栏 ↑ 原地、↓ 回「看做法」、←/→ 只在顶栏内。

### 2. 顶栏停留切换配套（§9-2）

- `MainActivity` 新增 `EXTRA_FOCUS_NAV_TAB = "focus_nav_tab"` 与 `focusNavTabOnLaunch`：`onCreate` 读 intent extra；`buildContent` 调 `attachTopNav(..., autoFocusCurrentTab = focusNavTabOnLaunch)`；冷启动无 extra → `false`，默认焦点仍「看做法」（`heroDetailBtn.post { requestFocus() }`）；带 `focus_nav_tab=true` → 初始焦点落顶栏「推荐」tab（`focusOwnNavTab()`），**聚焦当前 tab 不触发停留切换**；`onNewIntent` 热启动带同一 extra 也会把焦点交给「推荐」tab。顶栏 tab 的 250ms 停留即切换 / 去抖 / 当前 tab 不触发由 WA 的 `TopNavBar` 实现（`TAB_DWELL_MS = 250`），首页无需额外代码。

### 3. 背景小插图（§9-3，按 home-v4.png 位置：px ÷ 2 = 设计 dp）

| 插图 | 位置 | 尺寸 / 透明度 | 落地 |
|---|---|---|---|
| 蒸汽锅 `ic_illus_pot` | Hero 左文列（到 420）与成品图（600 起渐隐）之间的空隙：Hero 局部 (433, 45) | 75 × 75 设计 dp / α 0.34 | `buildHero()` 内 `FrameLayout.LayoutParams(Gravity.TOP or START)` + left/topMargin |
| 蒜头 `ic_illus_garlic` | 一桌菜标题行副标题右侧（gap 6） | 25 × 25 / α 0.36 | `buildTableHead()`，副标题后 |
| 碗 `ic_illus_bowl` | 一桌菜「换一桌」药丸左侧（与药丸间距 105） | 27 × 27 / α 0.30 | `buildTableHead()`，药丸前（marginEnd 105） |
| 辣椒 `ic_illus_chili` | 「30 分钟内」标题行副文案右侧（gap 6） | 23 × 23 / α 0.38 | `buildRowHead(scene, count, withChili = sceneIndex == 0)` |

- 4 个新建 VectorDrawable：`res/drawable/ic_illus_{pot,garlic,chili,bowl}.xml`，96×96 viewBox、`strokeColor="#B88F6A"`（暖棕线描）、`fillColor="#00000000"`、`strokeWidth 3 / 3.2`、round cap/join，路径逐条照 home-v4.html 的 SVG；
- 统一 `doodleView(resId, sizeDp, alpha)`：`isFocusable = false`、`isFocusableInTouchMode = false`、`isClickable = false`、`IMPORTANT_FOR_ACCESSIBILITY_NO` → **不参与焦点、不可点、不抢主体**；位置都不压字（蒸汽锅在文字列右空隙，其余在标题行空白处）。

### 4. 温暖话术（§9-4，只放现有标题 / 副标题旁，不新增模块 / 不改菜名数据）

- Hero kicker：`今晚吃什么`（10.5 设计 sp）+ `· 已经替你想好了`（9.5 设计 sp，gap 5）→ `HERO_KICKER` / `HERO_KICKER_SUB`；
- 一桌菜副标题：`今晚搭配 · 一荤一素一汤，刚刚好`（`TABLE_SUBTITLE`；今晚菜单模式仍 `我选的菜`）；
- 5 个内容行：`30 分钟内` 156 道 · 下班回家，半小时就能开饭 / `新手友好` · 照着做，第一次也不翻车 / `空气炸锅` · 少洗一个锅，省心 / `早餐` · 早起十分钟，吃口热的 / `汤与粥` · 慢慢煲一锅，暖胃暖心（`HomeScene.blurb` + `sceneBlurb()` 渲染成 `· <blurb>`；真实「N 道」计数保留）。

### 5. 测试 / 构建

- `HomeContentTest` 24 → **27 条**（`build-logs/wb-vc17.log`，`app/build/test-results/.../HomeContentTest.xml`：tests=27 / failures=0 / errors=0）：新增 `focusBelowSkipsSameRowSiblingsAndReachesTipRow`（同排高度不等的汤卡不互跳、↓ 落 tip、tip ↓ -1、↑ 回最近列）、`warmCopyAndDoodleLayoutMatchV4Mockup`（话术常量 + 4 个 VectorDrawable 的 #B88F6A / 无填充 / 96 viewBox / round 描边 + 插图尺寸·alpha·位置不压字）、`section9ScrollClipFocusChainAndNavTabExtra`（scroll 顶栏下 clip、ensureFocusedVisible、verticalFallback、EXTRA_FOCUS_NAV_TAB / autoFocusCurrentTab、插图不可聚焦、话术接线）；同步 `tableCardCopySwitchesWithTonightMenu`（新副标题）与 `scenesMatchDesignOrderAndTargets`（5 条 blurb）。
- 离线全量 `:app:testDebugUnitTest` → **32 个测试类 286 条全绿（0 failures / 0 errors）**，含 `HomeContentTest` 27、`UiComplianceTest` 18（`build-logs/wb-vc17-test-summary.txt`）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（`app-debug.apk` 36,736,875 B；`build-logs/wb-vc17.log`）。
- 并发备注：期间与其它 worker 共用 `app/build` 多次撞车（`kotlin-classes/debugUnitTest` 被并发清理 → `NoSuchFileException`；`assembleDebug` 与 `compileDebugUnitTestKotlin` 不同批次成功），安静后重跑即全绿；`compileDebugKotlin` 0 warning。

### 6. 遗留

1. **未上机（按约定不操作盒子）**：需主盒复验——滚动时内容是否完全被顶栏实底遮住、聚焦卡是否总在顶栏下 / 提示条上完整露出（含 5 个内容行的最后一行与今日小技巧）、汤与粥行 ↓ 是否直达今日小技巧再 ↓ 原地、行内 ←/→ 滚动与 ↑ 回上行的落点手感、4 个线描小插图的观感（透明度可调 `HomeContent.ILLUS_*_ALPHA`）。
2. 蒸汽锅放在 Hero 内部（随内容滚动）；若主盒希望插图固定在纸面上不随滚动，需要改成页面级背景层（会触碰其它 worker 的布局层）。
3. 顶栏 `focus_nav_tab` extra 只有首页消费（冷启动 / 热启动都支持）；其它页面是否发这个 extra 由发起方（如「返回首页」入口）决定。
4. 汤与粥 / 早餐行每行仍最多铺 `DISH_ROW_MAX_ITEMS = 10` 张卡（2 屏）；行内左侧第一张 / 最右张的焦点环外沿会被 HorizontalScrollView 裁掉 <1 设计 dp。

## v0.5.1 §9 追加 · 内容行首列聚焦被左裁修复（Worker WB）

> 依据：协调者「§9 追加」消息（主盒复现：焦点落「汤与粥」行首卡「昂刺鱼豆腐汤」时，放大 1.04 后左缘被 HorizontalScrollView 裁掉——菜名「昂」左半、「约 40 分钟」的「约」被切；截图 tt.png / ttcrop.png）。写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；**未改**其它文件；未 git、未操作盒子、未覆盖 `02-apks`；versionCode 未动。

### 1. 根因与修复

- **根因**：内容行 `HorizontalScrollView` 之前只有上下 3 设计 dp 的 halo padding、**左右 padding 为 0**，而 `clipChildren` 默认 true → 卡片聚焦放大 1.04 后每侧向外溢出 `168.8 × 0.02 = 3.376` 设计 dp，首列卡片的左溢出（+ 焦点环 / 暖光）直接超出 hsv 左边界被裁；末列同理会裁右缘。
- **修法（`MainActivity.buildSceneRows`）**：
  - `HomeContent` 新增 `DISH_ROW_HALO_H_DP = 8f`（横向 halo：≥ 聚焦溢出 3.376 + 2 设计 dp 余量，取 8）与纯函数 `focusOverflowDp(sizeDp, focusScale = TvRadii.FOCUS_SCALE)`、`DISH_CARD_HEIGHT_ESTIMATE_DP = 120f`；
  - 每行 `HorizontalScrollView`：`setPadding(haloH, haloV, haloH, haloV)`（`haloH = dp(DISH_ROW_HALO_H_DP)`、`haloV = dp(DISH_ROW_HALO_PAD_DP)`）、`clipToPadding = false`、**`clipChildren = true`**（说明见下）；行内 `row` LinearLayout `clipChildren = false`，`section` / `host` 也 `clipChildren = false`；
  - **保持第一列左缘与区块标题 / Hero 对齐（不整体右移）**：`section.addView(hsv, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))` 手动 `leftMargin = -haloH` / `rightMargin = -haloH`（`linearParams()` 内部 `UiScale.dp` 会把负值 coerce 成 0，故不能用它）→ hsv 边界 = 内容盒左右各外扩 8 设计 dp（32…928），`paddingLeft = 8` 把首卡顶回 40 设计 dp ✓；
  - **为什么 hsv 自身保留 `clipChildren = true`**：`clipChildren = false` 会让行内 10 张卡（1769 设计 dp）在缩放 / 滚动时整条画到 hsv 外面（滚出视口的卡会盖到页面左右边距与标题上）；正确做法是「halo 撑大 bounds（负 margin）+ 自身裁在扩大后的 bounds」，聚焦放大后的卡片（36.6…923.4 / 行末 1604.8…1780.4）全部落在 hsv 可视窗口内，滚出视口的卡仍在 halo 边缘被裁。
- **逐行验证（几何，写进单测）**：5 个内容行同一布局 → 首列聚焦左缘 40 − 3.376 = 36.624 ≥ 32（hsv 左界）；一屏末列（第 5 张）聚焦右缘 920 + 3.376 = 923.376 ≤ 928；行内滚到最右（`maxScroll = 1769 + 16 − 896 = 889`）时第 10 张右缘在视口 888、聚焦后 891.376 ≤ 896；相邻卡间隙 9 − 2×3.376 = 2.248 设计 dp → 不压相邻卡；菜名 / `约 X 分钟 · 难度 ★★★` 在卡片 bounds 内，不再被裁字。
- **其它可聚焦位置检查（非我文件，写进回报）**：一桌菜 3 列（285.33 × 0.02 = 5.7 溢出）→ 左 34.3 > 0、右 925.7 < 960，外层 `homeContent` / `tableHost` / 桌菜 row 均 `clipChildren=false` → 不裁；Hero 按钮（看做法 40−1.3 > 0）、换一桌药丸（920+1.1 < 960）不裁；分类 chips / 搜索热门词 hsv 已是 `clipChildren=false / clipToPadding=false`（OK）；分类·收藏·最近的 `ContinuousRecipeGrid`（RecyclerView `clipChildren=true`、左右不留 padding、列间距对称半距 4 设计 dp，列宽 ≈ 214 → 聚焦溢出 4.28 > 4）建议 WE 复核；`SearchActivity.resultsScroll` 为 `clipChildren=true + clipToPadding=true`，建议 WD 复核结果行首列左右内边距。

### 2. 测试 / 构建

- `HomeContentTest` 27 → **29 条**：新增 `dishRowHorizontalHaloKeepsFirstAndLastCardUnclipped`（halo 常量 / 溢出公式 / 首列对齐 / 首末列与行末聚焦不越界 / 源码护栏：`setPadding(haloH, haloV, haloH, haloV)`、`clipToPadding = false`、`leftMargin = -haloH`、`rightMargin = -haloH`、row/section/host `clipChildren = false`、旧 `setPadding(0, …)` 不再出现）、`tableAndHeroFocusOverflowStaysWithinScreen`（一桌菜 3 列 + Hero 按钮 + 换一桌药丸溢出不出屏、外层不裁）。
- 离线全量 `:app:testDebugUnitTest` → **32 个测试类 288 条全绿（0 failures / 0 errors）**，含 `HomeContentTest` 29、`UiComplianceTest` 18（`build-logs/wb-vc17-test-summary.txt`）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（`app-debug.apk` 13:43:28，`build-logs/wb-vc17.log`）。
- 并发备注：编译 / 测试与其它 worker 共用 `app/build`，安静窗口内重跑通过。

### 3. 遗留 / 主盒截图建议点

1. **未上机（按约定不操作盒子）**：建议主盒逐行截图验证① 汤与粥行首卡「昂刺鱼豆腐汤」聚焦（对照 ttcrop.png：应看到完整「昂刺鱼豆腐汤」+「约 40 分钟 · 难度 ★★★」+ 完整左焦点环）；② 30 分钟内行首卡「红烧冬瓜」聚焦；③ 行内按 → 到第 5 张 / 滚到行末第 10 张聚焦右缘；④ 首卡聚焦时左缘仍与标题「一桌菜」/ Hero 左边 40 设计 dp 对齐；⑤ 上下行切换时聚焦卡完整可见。
2. 横向滚到中途时，上一张卡的最右 8 设计 dp 会出现在页面 40 设计 dp 边距的最内侧（halo 区域），属 halo 方案的正常边沿，不影响文字。
---

## vc17 主盒复检：顶栏 top inset（0..20 设计 dp）漏底修复（Worker WA）

> 依据：主盒 vc17 滚动截图 erify\v051-vc17-focus-6.png —— 滚动后内容仍出现在顶栏上方那条 20 设计 dp 的 top inset（y=0..36px 露出菜名一行）。写作用域：ui/TopNavBar.kt、	est/.../ui/UiComplianceTest.kt；其余未动，未改 versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

- **根因**：TopNavBar.attach 之前把视图 	opMargin = TOP_INSET_DP(20)、高 BAR_HEIGHT_DP(32) → 实底只盖 20..52 设计 dp，0..20 这条缝透出下面滚动的内容。
- **修法（TopNavBar.kt）**：attach 时视图改为 height = CONTENT_TOP_DP（52 设计 dp）、	opMargin = 0、Gravity.TOP → 视图从屏幕最顶端 y=0 铺到 bar 下缘；NavBarSolidDrawable 覆盖整个视图边界（OPAQUE g_1 实底），下缘渐隐改为按像素 UiScale.dpf(BAR_FADE_DP)（固定 10 设计 dp，不再按视图高度比例放大）；用 ar.setDesignPadding(SIDE_INSET_DP, TOP_INSET_DP, SIDE_INSET_DP, 0f) 把品牌 / tab / 时钟 / 齿轮让到 y=20..52，bar 视觉几何与 BAR_HEIGHT_DP=32 / TOP_INSET_DP=20 / CONTENT_TOP_DP=52 常量不变；elevation + ringToFront() 保持 z-order 在滚动内容之上。
- **测试（UiComplianceTest）**：改为断言顶栏不再用 	opMargin = UiScale.dp(TOP_INSET_DP)、视图高 UiScale.dp(CONTENT_TOP_DP) 且 CONTENT_TOP_DP == TOP_INSET_DP + BAR_HEIGHT_DP、ar.setDesignPadding(SIDE_INSET_DP, TOP_INSET_DP, SIDE_INSET_DP, 0f)、实底 OPAQUE、渐隐按像素 UiScale.dpf(TopNavBar.BAR_FADE_DP)；elevation + bringToFront 断言保留。
- **验证**：离线 :app:testDebugUnitTest 全量 **288 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 18 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 36,395,227 bytes @ 2026-12-21 13:52:59）；日志 uild-logs\wa-vc17b.log。
- 遗留：未上机截图复检（按约定不操作盒子）；其它页面滚动区仍以 TopNavBar.CONTENT_TOP_DP 为顶边距（未改），顶栏实底现在覆盖 0..52，任何页面滚到顶栏下都不再透字。

## vc17 主盒复检 · 聚焦卡底部被提示条切半行修复（Worker WB）

> 依据：协调者 vc17 实测复检（`verify/v051-vc17-focus-6.png`：聚焦「汤与粥」行首卡「昂刺鱼豆腐汤」时，卡片底部「约 40 分钟 · 难度 ★★★」被底部 hint bar 切掉半行、焦点环下沿没露全；「昂」字完整说明上一轮横向 halo 修复已生效）。写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；未改其它文件；未 git、未操作盒子；versionCode 未动。

### 1. 根因

- 截图量取：汤与粥行头 amber 竖条 y=724..745px → scrollY ≈ 681 设计 dp，卡片布局底缘 ≈ 1136..1139 设计 dp，落到 scroll 裁剪底边（502 设计 dp=1004px）之下约 5 设计 dp → 副信息行被横切；
- **根因 1（矩形算错）**：`rectInWindow(v)` 用 `v.getLocationInWindow(loc)` 取左上角（**它会把视图自身的 scale 矩阵算进去**——FocusableCardView / 药丸聚焦 `animate().scaleX(1.04)`），却用未缩放的 `v.width/v.height` 拼右下角 → 聚焦瞬间得到「左上偏移 −2%、右下少 2%」的矩形，底边比真实可视底边**小约 4.9 设计 dp** → `ensureFocusedVisible` 误判「已完全露出」，实际放大后的卡底已越过 502 裁剪边；
- **根因 2（余量不足）**：旧 `FOCUS_VISIBLE_MARGIN_DP = 2`，即使按未缩放矩形校正，底边也只到 500，放大 1.04 后 502.46 > 502 仍被裁。

### 2. 修复

1. `rectInWindow(v)` 改为**纯布局矩形**：沿父链累加 `left/top`、逐级减去父容器 `scrollX/scrollY`（不再调用 `getLocationInWindow`）→ 焦点缩放动画期间矩形稳定；
2. 新增 `focusedVisualRect(v)`：布局矩形按 `FOCUS_SCALE_MAX = TvRadii.FOCUS_SCALE`（1.04）四周外扩 `HomeContent.focusOverflowDp(尺寸, 1.04)`（焦点环 / 暖光在 `FocusableCardView` 里内探绘制，已含在 bounds 内）；
3. `HomeContent` 新增 `FOCUS_VISIBLE_MARGIN_DP = 4f` 与纯函数 `focusSafeBandDp(scrollTop, scrollBottom, topBarBottom, hintBarTop, margin)` = `[max(scroll 上缘, 顶栏下缘) + 4, min(scroll 下缘, 提示条上缘) − 4]`；首页实际常量：顶栏下缘 = `TopNavBar.CONTENT_TOP_DP` 52、scroll = 52…540−38=502、提示条上缘 = 540−`HINT_BAR_HEIGHT_DP` 28 = 512 → **安全带 [56, 498]**（距提示条上缘 14 ≥ 4 设计 dp，也在 scroll 裁剪边内 4 设计 dp）；
4. `ensureFocusedVisible(v)`：以 `focusedVisualRect` 判定、用安全带校正纵向（`vr.top < safeTop` / `vr.bottom > safeBottom` → `homeScroll.scrollBy`）；顶栏下缘 / 提示条上缘取**实际视图矩形**（`topNav` / `hintBarView` 的 `rectInWindow`，随常量自适应）；横向同样改用 `focusedVisualRect` + 4 设计 dp 余量 → 行内菜品卡左右完整（配合上一轮 8 设计 dp halo）；只校正 `homeScroll` 后代（新增 `isInHomeScroll(v)`）。
- 几何校验（写进单测）：汤与粥首卡布局 [1016, 1139]、聚焦放大外扩 2.46 → 需 scrollY = 1139+2.46−(498−52) = 695.46 ≤ maxScroll 768 ✓ 可达；聚焦后底边落在 498 设计 dp（距提示条上缘 14、距 scroll 裁剪边 4）；反证旧逻辑（未缩放矩形 + 2dp 余量）会把放大后底边顶出 502 裁剪边。

### 3. 测试 / 构建

- `HomeContentTest` 29 → **30 条**：新增 `focusedVisualRectIncludesScaleAndSafeBandClearsHintBar`（HOME 常量下的安全带 [56, 498]、距顶栏/提示条/裁剪边均 ≥ 4、旧 bug 反证、需 scrollY 可达；源码护栏：不再调用 `getLocationInWindow(`、布局矩形沿父链累加 − 父 scroll、`focusedVisualRect` 按 1.04 外扩、`FOCUS_SCALE_MAX = TvRadii.FOCUS_SCALE`、安全带取 topNav / hintBarView 实际矩形、纵向安全带校正、横向 `focusedVisualRect` + 4dp、滚动区外不校正）；同步 `section9ScrollClipFocusChainAndNavTabExtra` 的余量断言（2 → 4 设计 dp 与安全带走 `focusSafeBandDp`）。
- 离线全量 `:app:testDebugUnitTest` → **32 个测试类 289 条全绿（0 failures / 0 errors）**（`HomeContentTest` 30、`UiComplianceTest` 18；`build-logs/wb-vc17-test-summary.txt`）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK `app-debug.apk` 13:58:31；`build-logs/wb-vc17.log`）。

### 4. 遗留 / 主盒复验点

1. **未上机（按约定不操作盒子）**：建议主盒复拍——① 汤与粥行首卡「昂刺鱼豆腐汤」聚焦：应完整显示「昂刺鱼豆腐汤」+「约 40 分钟 · 难度 ★★★」+ 完整左/下焦点环，底边离提示条 ≥ 14 设计 dp；② 早餐行 / 空调炸锅行 / 30 分钟内行聚焦下行时同验；③ 聚焦最底「今日小技巧」行应贴安全带下沿（距提示条 ≥ 4）且完整；④ 顶部：从下方 ↑ 回 Hero「看做法」时焦点环不被顶栏实底压住（≥ 4 设计 dp）。
2. 横向首列「昂」完整已确认（上一轮 8 设计 dp halo 生效）；本轮只改纵向矩形与余量，横向判定同步换成放大后矩形（首卡 layout left 40 → visual 36.62 ≥ hsv 左界 32+4=36 → 不会误触发横向滚动）。
3. **`rectInWindow` 不再用 `getLocationInWindow`** 后，`geometricNeighbor` / `verticalFallback` 用的也是布局矩形（与缩放无关，更稳定）；如后续有页面依赖 `getLocationInWindow` 的缩放后坐标，需另行注意。

---

## v0.5.1 vc18 复测修正 · Worker WD 搜索（P0-2 加载页居中 + P1-2 默认焦点 / 可达性 / 提示条）

> 依据：`review-1221\review.md` P0-2 / P1-2 + `specs\v051-layout-redesign.md` §10（搜索页特例：进入搜索默认聚焦输入框 / 键盘）。写作用域：`SearchActivity.kt`、`logic/SearchQueries.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子、未覆盖 `02-apks`；版本保持 vc17 / 0.5.0-dev。

### 1. P0-2 加载页居中
- `onCreate`：`loadingView` 自身 `gravity = Gravity.CENTER`，`root.addView(loadingView, frameParams(gravity = Gravity.CENTER))`（命名参数传 gravity，不再把 `Gravity.CENTER` 误当 `width` 导致 17px 宽竖排被裁）。

### 2. P1-2 默认焦点（§10 搜索页特例）
- 撤销 vc17「进入落顶栏搜索 tab」：`SearchInitialFocus` 恢复 `{ KEYBOARD, INPUT }`，`SearchHintPolicy.initialFocus()` 恢复 `if (hasPrefill && hasHits) INPUT else KEYBOARD`；`applyInitialFocus` 恢复键盘首键 Q / 预填输入框；`attachTopNav(..., autoFocusCurrentTab = false)`（顶栏 tab 仍可聚焦、停留切换仍生效，但不作进入默认焦点）。

### 3. P1-2 可达性与提示条
- 键盘任意键 ↑ → `focusContentTopFromKeyboard()`：有命中 → 结果区第一项（第一条结果，不再先走同列上一行键 W/S）；空态 → 第一个热门词；无匹配 → 输入框。
- 输入框 ↓ → 键盘（保持）；↑ → 顶栏「搜索」tab；← → 返回；→ 原地。结果末行 / 热门末行 ↓ → 回键盘；结果首行 / 热门首行 ↑ → 输入框（保持）。
- `SearchHintPolicy`：`KEYBOARD` = `↑ 结果 · OK 输入`；`RESULT` = `OK 打开 · ↓ 键盘`；`INPUT` = `↓ 键盘`；`NAV` 保持 `方向键 停留切换 · ↓ 进页面 · BACK 返回`；新增 `SearchFocusTarget.NO_RESULT`（有输入 0 命中且焦点在键盘 / 输入框）= `无匹配 换个菜名或首字母 · BACK 返回`，`targetOf(..., noResult = false)`，`focusTargetOf` 传 `noResult = input.value.isNotBlank() && currentHits.isEmpty()`；`refreshResults()` 末尾 `updateHintBar()` 使命中数变化立即刷新提示条。

### 4. 测试 / 构建
- `SearchLogicTest` 22 → **24 条全绿**：`searchDefaultFocusLandsOnKeyboardOrInputNeverBack`（纯函数 4 组 + 源码护栏：`autoFocusCurrentTab = false`、无 `NAV_TAB`、键盘 Q / 输入框、返回 ↓ 键盘）；新增 `searchDirectionalReachabilityMatchesVc18`（键盘 ↑→结果/热门/输入框、不再调 `upTarget`、输入框 ↓→键盘、结果末行 ↓→键盘、首行 ↑→输入框）与 `searchLoadingStateCentersText`（命名参数 gravity、无 `frameParams(Gravity.CENTER)`、loadingView 自身居中）；`searchHintBarFollowsFocusTarget` 同步新文案 + `NO_RESULT` 落点 + 活动侧 `noResult` 传参 / 刷新断言。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=24 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`）。
- 离线全量 `:app:testDebugUnitTest` → 32 套件 / **294 条 / 1 失败**，唯一失败为 WB 的 `HomeContentTest.everyOverflowAncestorDisablesBothClipsAndLoadingViewIsCentered`（断言 `mainLf` 即 MainActivity 仍有 `frameParams(Gravity.CENTER)`，属 WB 首页加载页 P0-2 收口）；`SearchLogicTest` 24、`UiComplianceTest` 18 全绿，搜索相关断言全过。合并日志 `build-logs\wd-vc18.log`。

### 5. 遗留
1. 未操作盒子 / 未截图：加载页居中、进入落键盘 Q / 预填输入框、键盘 ↑ 跳第一条结果与提示条新文案需主盒复验（按约定不操作盒子）。
2. 全量测试唯一失败在 WB 的 `MainActivity` 加载页写法（`HomeContentTest` 断言），由 WB 收口。
3. `lastResultView` 现仅写不读（键盘 ↑ 已不记忆上次结果，固定落第一条结果），保留字段不影响行为，后续可清。

---

## vc18 · Worker WC 详情小修：原料行长名称折行时用量仍首行右对齐（review P1-4）

> 依据：`review-1221\review.md` P1-4 + `detail-from-search.png`（红烧鱼「必备原料」长条原料：名称过长折行 + 用量被挤成下一行右对齐，扫读不齐）。只改 `ui/DetailSections.kt`（`ingredientRow` 与原料列常量）+ `DetailContentTest.kt` + 本节记录；未改 versionCode / 其它内容 / 数据；未 git、未操作盒子。

1. **改法（`DetailSections.ingredientRow`）**：每行仍横向 `LinearLayout`（`Gravity.TOP`）；**名称列 `weight = 1`**（`INGREDIENT_NAME_WEIGHT = 1f`，`LinearLayout.LayoutParams(0, WRAP_CONTENT, weight)`）占满用量列以外的宽度，长名称只在左列内自然折行（不设 maxLines / ellipsize / maxWidth，不截断）；**用量列 `wrap_content`**（`LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)` + 左间距 6 设计 dp）固定贴右：`gravity = Gravity.TOP or Gravity.END`，与名称第一行顶部对齐（不整体掉到下一行）；新增 `INGREDIENT_AMOUNT_MAX_WIDTH_DP = 130f` 只防超长用量把名称列挤没（名称列至少剩约 90 设计 dp），超过时用量在自己右列内折行（仍右对齐、不截断）。去掉旧的 `INGREDIENT_AMOUNT_WEIGHT` 平分权重。行距（`ROW_LINE_SPACING = 1.4`）、`card_line_soft` 行间极淡细线、行内上下 2.5 设计 dp 内边距不变；无用量行仍左列独占一行。
2. **用例（`DetailContentTest` 25 → 26 条）**：新增 `ingredientRowKeepsLongNameWrappedAndAmountOnFirstLine`（红烧鱼真实数据：`姜丝，以正常老姜切｜2-3 片，然后片丝即可`、`蒜瓣｜3-4 个，拍碎或者切碎或者切片`、`干辣椒（依照个人口味）｜2-3 个，切碎`、`香菜按照个人口味｜`（无用量）、`盐｜10g，如果辣椒辣度高，建议多一点`；源码护栏：行横向 + TOP、名称 weight=1 且前半段无 maxLines/ellipsize/maxWidth、用量列 WRAP_CONTENT 无 weight、`Gravity.TOP or Gravity.END`、maxWidth 上限、无截断、行距 1.4、细线 card_line_soft）；`detailMatchesV050ConvergeDesign` 同步新常量 / 右对齐写法断言。
3. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=26 failures=0 errors=0 skipped=0**（`build-logs\wc-vc18-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（`build-logs\wc-vc18.log`，合并了测试摘要）。期间并行 worker 构建曾导致 Gradle 删除 `test-results/binary` 冲突（`Failed to delete some children`），重跑通过。
4. **遗留**：未上机（按约定不操作盒子）——红烧鱼长条原料在 1080p 下「名称左列折行 / 用量首行右对齐」观感待主盒截图复验；`INGREDIENT_AMOUNT_MAX_WIDTH_DP` 若主盒觉得用量列偏窄/偏宽可在 90–130 设计 dp 间微调。
---

## vc18 复测修复（Worker WA）：设置页顶栏「无当前 tab」+ 顶栏 ↑ 停住

> 依据：
eview-1221/review.md P0-3 / P1-4 + spec §10。写作用域：ui/TopNavBar.kt、ui/TvActivity.kt（attachTopNav 参数可空）、	est/.../ui/UiComplianceTest.kt；其余未动，未改 versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

- **TopNavBar 支持「无当前 tab」（P0-3）**：内部 currentTab: TopNavTab?；setCurrentTab(tab: TopNavTab?)（传 
ull = 5 个 tab 全部 isSelected=false、无选中样式）、新增 clearCurrentTab()、selectedTab: TopNavTab?、hasCurrentTab；ttach(root…, currentTab: TopNavTab?, …) / ttach(activity: TvActivity, currentTab: TopNavTab?, …) / TvActivity.attachTopNav(currentTab: TopNavTab?, …) 全部改为可空（非空调用源码兼容）；utoFocusCurrentTab 改为 al initialTab = currentTab; if (autoFocusCurrentTab && initialTab != null) …——currentTab == null 时**不**自动聚焦任何 tab（交给页面自己的首项，或 TopNavBar.focusSettings() 聚焦齿轮）；currentTab == null 时任意 tab 都是「非当前」，停留 250ms 即触发 onSelect；齿轮保持 isFocusable = true，新增 ocusSettings()。
- **顶栏 ↑ 原地停住（P1-4）**：TopNavBar.dispatchKeyEvent 吃掉 KEYCODE_DPAD_UP（只此一键，其余交回 super / 页面 OnKeyListener）；KeyEvent 只沿焦点视图祖先链下发 → 只在焦点位于顶栏 tab / 齿轮时生效，内容区 ↑ 不受影响。MainActivity 自己的几何邻接对 nav 视图 DIR_UP -> null 已原地停住；Catalog/Collection/Settings 的 onNavKey 对 ↑ 返回 false 时由本拦截兜住。
- **给 WE 的接入**：SettingsActivity 把 ttachTopNav(currentTab = TopNavTab.RECOMMEND, …) 改成 currentTab = null（并删掉手工 	abView.isSelected = false 循环），然后 
av?.focusSettings() 或让设置内容首项拿默认焦点。
- **测试（UiComplianceTest）**：新增断言 setCurrentTab(tab: TopNavTab?)、clearCurrentTab() = setCurrentTab(null)、iew.isSelected = (t == tab)、al initialTab = currentTab + if (autoFocusCurrentTab && initialTab != null) 且不再出现 ar.focusTab(currentTab)、TvActivity.attachTopNav currentTab: TopNavTab?、isFocusable = true + ocusSettings()、dispatchKeyEvent 吃 KEYCODE_DPAD_UP 且只拦 UP、顶栏不调 moveFocus(；ocusTab(initialTab) 同步。
- **验证**：离线 :app:testDebugUnitTest 全量 **294 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 18 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 36,412,734 bytes @ 2026-12-21 14:32:25）；日志 uild-logs\wa-vc18.log（另 wa-vc18-test.log / wa-vc18-build.log）。
- **关于 Ui.kt rameParams**：确认根因是 rameParams(Gravity.CENTER) 把 Gravity.CENTER(17) 当 width；Ui.kt 已有命名参数 gravity: Int = -1，正确写法是 rameParams(gravity = Gravity.CENTER)；不加新重载（un frameParams(gravity: Int, …) 会和 width: Int 首参产生重载歧义、破坏现有调用方），由各页自己改调用点即可；未改 Ui.kt。
- 并发备注：期间 WB/WD/WE 正在改各自测试，多轮出现临时失败（SearchLogicTest NAV_TAB、DetailContentTest、HomeContentTest），重试后全绿。

## vc18 复测修复（Worker WB）：首列聚焦裁字真正根因（clipToPadding）+ 加载页竖排 + 一桌菜时长未知

> 依据：`review-1221/review.md`（vc17 主盒复测）P0-1 / P0-2 / P1-3 + 截图 `crop-card-left.png` / `01-home-top.png` / `02-home-after-load.png`。写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；未改其它文件；未 git、未操作盒子、未覆盖 `02-apks`；versionCode 未动。

### 1. P0-1 首列聚焦仍被裁 —— 真正根因：`clipToPadding` 默认 true

- **上一轮为什么没生效**：只设了 `clipChildren = false`，但 Android 的 **`clipToPadding` 默认 true** —— 它按「padding 盒 / 自身 bounds」给子 View 做 canvas 裁切（与 clipChildren 独立）。因此：
  - 内容行 `row` LinearLayout（bounds 40..1769）、`section`、`host`（40..920）、以及带 40 设计 dp padding 的 `homeContent`（padding 盒 **40..920**）任一层都会把首卡 1.04 放大后的左沿（**36.62 < 40**）裁掉 → 8 设计 dp 的 hsv halo 根本轮不到生效；
  - 同一根因还让 Hero 右出血图被裁在 920（`02-home-after-load.png` 里成品图没到屏右 960）、一桌菜 3 列 / Hero 按钮 / 药丸聚焦外沿被裁。
- **修法（逐层同时关掉两种 clip）**：`homeContent`、`bannerHost`、`hero`（FrameLayout）、Hero 左文列、Hero 按钮行、`tableHost`、`tipHost`、`buildTableHead` / `buildRowHead` 的标题行、一桌菜卡片 `row`、`buildSceneRows` 的 `host` / `section` / `row` 全部 `clipChildren = false` + `clipToPadding = false`；
  - 唯一横向裁切层只留两处：① 行内 `hsv`（`clipToPadding = false` + `clipChildren = true`，bounds 经负 margin + 8 设计 dp padding 外扩到 **32..928**，首卡 visual left 36.62 ≥ 32、末列 923.38 ≤ 928、行末第 10 张 891.38 ≤ 896）；② 页面 `ScrollView`（`clipChildren = true` + `clipToPadding = true`，边界 **0..960 / 52..502**，保证不画到页面边 / 顶栏 / 提示条上）；Hero 出血（右缘 980）由 ScrollView 裁到 960 ✓；
  - 首列仍与区块标题 / Hero 左对齐（40 设计 dp），未右移。

### 2. P0-2 加载页竖排

- 根因：`root.addView(loadingView, frameParams(Gravity.CENTER))` —— `Ui.frameParams` 第 1 个参数是 **width**，`Gravity.CENTER = 17` → 宽 17px，文案被压成一列竖排。
- 修复：`frameParams(gravity = Gravity.CENTER)`（width MATCH_PARENT / height WRAP_CONTENT / 居中）→ 加载页居中完整。
- **同 bug 还在其它 6 个页面（不在我作用域，未改，建议协调者派活）**：`CatalogActivity.kt:113`、`CollectionActivity.kt:90`、`DetailActivity.kt:100`、`SearchActivity.kt:138`、`SettingsActivity.kt:105`、`TipActivity.kt:62` —— 全是 `frameParams(Gravity.CENTER)`。

### 3. P1-3 一桌菜「时长未知」

- `HomeContent.tableItemSub(label, minutes)`：无时长（null / ≤0）只返回分类（`素` / `汤`），有时长仍 `荤 · 40 分钟`；`shortDuration` 语义不变（其它调用方 / 详情仍用「时长未知」）。

### 4. 测试 / 构建

- `HomeContentTest` 30 → **31 条**：新增 `everyOverflowAncestorDisablesBothClipsAndLoadingViewIsCentered`（homeContent / bannerHost / hero / tableHost / tipHost 均同时 clipChildren=false + clipToPadding=false；Hero 内 ≥3 处、一桌菜 ≥2 处、内容行 host/section/row ≥3 处；hsv 唯一横向裁切层（clipChildren=true）+ ScrollView 边界；首卡 visual left 36.624 ≥ hsv 左界 32、末列 923.376 ≤ 928；`frameParams(gravity = Gravity.CENTER)` 且不再有把 Gravity.CENTER 当 width 的写法）；`tableItemSubAndDuration` 改为「无时长只留分类」+ 全量 374 道断言无「时长未知」；`tableComboWorksWithHomeDishes` 同步。
- 离线全量 `:app:testDebugUnitTest` → **32 个测试类 294 条全绿（0 failures / 0 errors）**（`HomeContentTest` 31、`UiComplianceTest` 18；`build-logs/wb-vc18-test-summary.txt`）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（`build-logs/wb-vc18.log`）。

### 5. 遗留 / 复验点（未上机，按约定不操作盒子）

1. 主盒复验：① 5 个内容行首列聚焦（汤与粥「昂刺鱼豆腐汤」/ 30 分钟内「拔丝土豆」/ 新手友好「白灼菜心」/ 空气炸锅「空气炸锅脆皮现腌炸鸡」）左缘完整、焦点环完整、不再裁字；② 末列聚焦右缘完整；③ 冷启动加载页「正在加载…」居中一行完整；④ 一桌菜无时长卡只显示「素」/「汤」；⑤ 顺带确认 Hero 成品图右侧出血到屏右（960）恢复（之前被同一 clipToPadding 裁在 920）。
2. 其它 6 页加载页 `frameParams(Gravity.CENTER)` 同 bug 待对应 worker 修（清单见上）。

---

## vc18 · Worker WC 详情加载页竖排同 bug 修复（DetailActivity）

1. `DetailActivity.onCreate` 加载视图：`root.addView(loadingView, frameParams(Gravity.CENTER))` → `root.addView(loadingView, frameParams(gravity = Gravity.CENTER))`（`frameParams` 第 1 个位置参数是 `width: Int`，旧写法把 Gravity 值 17 当宽度 → 宽 17px 竖排；改命名参数后 width 默认 MATCH_PARENT、height WRAP_CONTENT、「正在加载…」/「找不到这道菜谱 · 按 BACK 返回」/加载失败文案均整屏居中完整）。`DetailActivity` 其余 `frameParams(...)` 调用（主内容 height=MATCH_PARENT + bottom=…）均为命名参数，无同类误用。
2. `DetailContentTest` 26 → **27 条**：新增 `loadingViewIsCenteredWithNamedGravityParam`（断言 `root.addView(loadingView, frameParams(gravity = Gravity.CENTER))` 存在、全文无 `frameParams(` 后直接跟 `Gravity.` 的位置参数写法、DetailActivity 所有 `frameParams` 调用均以 `width/height/gravity/left/top/right/bottom =` 开头、加载文案仍用 `main_status_loading`）。
3. 验证：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=27 failures=0 errors=0 skipped=0**（`build-logs\wc-vc18-loading-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（`build-logs\wc-vc18-loading.log`）。未改 versionCode、未 git、未操作盒子。
4. 遗留：未上机复验详情加载页居中（按约定不操作盒子）。
---

## vc19 封面加载提速（Worker WA）：RecipeCoverView.bind 目标尺寸 override + 无过渡 + 剪影占位

> 依据：udit-1221/report.md P1-2（启动后 4.5s hero + 一桌菜 3 张封面空白、约 6.5s 才出现；50+ 张按原图 960×540 解码叠加慢）。写作用域：ui/RecipeCoverView.kt、	est/.../ui/UiComplianceTest.kt；其它未动，未改 versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

- **API 变更（WB 调用方）**：un bind(recipe: Recipe, palettes: PlaceholderPaletteMap, full: Boolean = false, targetWidthPx: Int = 0, targetHeightPx: Int = 0) —— 默认 0 保持旧行为；两者同时 > 0 时给 Glide .override(targetW, targetH) 按实际显示 px 解码（调用方按设计 dp 用 UiScale.dp(...) 换算，如 Hero 720×356、一桌菜 206×117、行卡 338×172）。
- **无过渡动画**：.transition(GenericTransitionOptions.withNoTransition<Drawable>())（Glide 4.16 DrawableTransitionOptions 没有 withNoTransition()，改用 GenericTransitionOptions.withNoTransition<Drawable>()；不写 crossFade）。
- **缓存命中**：记录 oundUri / boundWidthPx / boundHeightPx；三者相同 → sameRequest 不重新发请求（RecyclerView 复用/状态刷新命中 Glide 内存缓存）；换 uri 或换目标尺寸（full vs thumb / 不同显示尺寸）重新请求，Glide 默认按 override 尺寸分缓存 key 不会串图。
- **首帧前不空白**：发起请求前先 placeholderView.visibility = VISIBLE + placeholderView.bind(recipe, palettes)（剪影占位）；RequestListener onResourceReady → 隐藏占位，onLoadFailed → 回到占位；无封面分支照旧占位 + clearImage() 清请求状态。
- **测试（UiComplianceTest waGlobal… 第 8 段）**：bind 可选目标尺寸签名（正则匹配）、if (targetW > 0 && targetH > 0) builder.override(targetW, targetH)、不传尺寸不 override / 不出现 Target.SIZE_ORIGINAL、GenericTransitionOptions.withNoTransition<Drawable>()、无 crossFade、sameRequest 三同命中缓存、换尺寸重新请求、首帧前 VISIBLE + bind、onResourceReady 隐藏 / onLoadFailed 回到占位 + .listener(coverRequestListener)。
- **验证**：离线 :app:testDebugUnitTest 全量 **296 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 18 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 36,484,879 bytes @ 2026-12-21 15:15:01）；日志 uild-logs\wa-vc19.log（另 wa-vc19-test.log / wa-vc19-build.log）。
- 遗留：主盒首屏提速需 WB 在 MainActivity / HomeContent 传 target 尺寸（Hero 720×356、一桌菜 206×117、行卡 338×172；当前 MainActivity 仍用默认 0 → 行为不变，尚无提速收益）；未上机复测。

---

## vc19 · Worker WC 详情两小修（P0-3 无时长不写「时长未知」/ P0-5 加载页左对齐）

> 依据：`audit-1221\report.md` P0-3（`detail-hero.png` 详情 meta 显示「时长未知」）与 P0-5（`v18-01-top.png` 加载页文字靠左）。只改 `ui/DetailContent.kt`（`metaItems`）、`DetailActivity.kt`（`loadingView.gravity`）、`DetailContentTest.kt`；未改 versionCode / 其它内容 / 数据；未 git、未操作盒子。

1. **P0-3 时长未知（`DetailContent.metaItems`）**：只有 `estimatedMinutes != null && > 0` 时才加 `MetaIcon.TIME` 项（沿用 `RecipeMeta.durationText` → 「约 N 分钟 / 约 H 小时」）；**无时长数据（null / ≤ 0）整项隐藏**，不写「时长未知」、不编造分项——只展示确定信息（难度 / 份量 / 热量）。Hero 原本就走 `metaItems`（不调用旧 `metaLine`），所以详情 meta 不再出现「时长未知」。全量 374 道：有时间数据的照旧显示「约 …」，75 道无时长的只少时间这一项。
2. **P0-5 加载页左对齐（`DetailActivity`）**：`loadingView` 构造里加 `gravity = Gravity.CENTER`（TextView 自身 gravity 默认 START/TOP，width = MATCH_PARENT 时文字会靠左上）；配合上一轮的 `root.addView(loadingView, frameParams(gravity = Gravity.CENTER))`（width 默认 MATCH_PARENT、height WRAP_CONTENT），「正在加载…」/「找不到这道菜谱 · 按 BACK 返回」/加载失败文案均水平 + 垂直居中。
3. **用例（`DetailContentTest` 27 → 28 条）**：`heroMetaItemsAreIconValuePairsWithoutInventedTimeBreakdown` 改为无时长时无 TIME 项（null 与 0 都验证）+ 全量 374 道时间项数量与 `estimatedMinutes` 一致、文本 0 次「时长未知」；新增 `missingDurationHidesTimeItemAndNeverShowsUnknown`（75 道缺时长菜谱无 TIME 项但仍保留难度等确定信息、全量 374 道 metaItems 无「时长未知」、30 分钟样本 = `约 30 分钟`、源码护栏 Hero 只用 `metaItems` 不调用 `metaLine`）；`loadingViewIsCenteredWithNamedGravityParam` 增加 loadingView 构造块 `gravity = Gravity.CENTER` 断言。
4. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=28 failures=0 errors=0 skipped=0**（`build-logs\wc-vc19-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（`build-logs\wc-vc19.log`，含测试摘要）。期间并行 worker 的 `RecipeCoverView.withNoTransition` 中间态造成一次编译失败，待其落盘后重跑通过。
5. **遗留**：未上机（按约定不操作盒子）——详情无时长菜谱 meta 行（少一项后的间距）与加载页文字居中待主盒复验；其它页面（首页 / 一桌菜 / 分类等）的「时长未知」由各自 worker 按 P0-3 处理。

## vc19 首页必修（Worker WB）：hero 回顶 / 首列裁字换稳方案 / hero 无时长 / 清空可达 / 加载页居中 / 首屏分批加载

> 依据：`audit-1221/report.md`（vc18 严格审计）+ 截图 `down-02.png` / `crop-vc18-cardclip.png` / `hero-shuffle.png` / `home-tonightmenu.png` / `tonight-up.png` / `v18-01-top.png` / `home-fresh.png` / `home-fresh2.png`。写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；未改其它文件；未 git、未操作盒子、未覆盖 `02-apks`；versionCode 未动。

### 1. P0-1 hero 滚回顶部

- 全局焦点监听最前加：`if (newFocus === heroDetailBtn || newFocus === heroShuffleBtn) scrollHeroToTop()`（`homeScroll.post { scrollTo(0, 0) }`）→ ↓×3 再 ↑×3 回「换一道」/「看做法」时整块 Hero（kicker / 菜名 / 事实条 / 大图）回到可视区；默认焦点、换一道、返回首页回「看做法」同样生效。
- 测试：`heroFocusScrollsBackToTop`（来源断言：监听条件 + 顺序 scrollHeroToTop → bindDishCardNeighborhood → ensureFocusedVisible + 换一道后也回顶）。

### 2. P0-2 行首卡仍左裁 —— 换「hsv 不裁 + 页面裁」稳方案

- **复盘 vc18 真相**：截图量取 + uiautomator（`audit-1221/home-fresh.xml`）显示首卡被裁在 **40 设计 dp**（不是 32），且右侧第 6 张卡在 930..960 可见——即上一轮「hsv padding 8 + 负 margin + clipChildren=true」的 bounds 并没有真的扩到 32..928（负 margin 方案不可靠，行/子层仍把首卡 1.04 放大后的左沿 36.62 切掉）；同时菜品卡文字 0 左右内边距，**焦点环（0..1.5 设计 dp 内探）本身压在首个字上**（「拔」「约」看起来被切）。
- **修法**：内容行 `HorizontalScrollView` 改为 `clipChildren = false` + `clipToPadding = false`、去掉左右 padding 与负 margin（`setPadding(0, haloV, 0, haloV)`，上下仍 3 设计 dp 给聚焦放大）；行内容回到内容盒 40..920 与区块标题左缘对齐；横向裁切只由页面 `homeScroll`（0..960）与屏边负责 → 首卡 visual left = 40 − 3.376 = **36.624 ≥ 0** 必不被裁，末列 923.376 ≤ 960；外层 `row / section / host / homeContent / hero / 标题行 / 一桌菜 row` 仍逐层 `clipChildren=false + clipToPadding=false`（vc18 保留）。
- **文字不压字**：菜品卡菜名 / 副信息左右加 `DISH_TEXT_PAD_H_DP = 2` 设计 dp（≥ 焦点环 1.5 设计 dp）→ 放大后环落在内边距里、不再盖首个字。
- 测试：`dishRowClipHandedToPageScrollSoFirstCardIsNeverCut`（首卡 36.624 ≥ 0 / 末列 ≤ 960 / 纵向 2.4 ≤ 3 / 文字内边距 ≥ 1.5；来源断言 hsv 双 clip 均 false、无负 margin / 无左右 halo padding、文字 `setDesignPadding(textPadH, 0f, textPadH, 0f)`）。

### 3. P0-3 Hero 事实条不再显示「时长未知」

- `HomeContent.heroFacts`：无时长（null / ≤0）**整段省略**（`durationFact` 返回 null），只留 `★★★★ 难度` +（有热量时）`N 大卡 · 估算`；不编造。一桌菜 `tableItemSub` 已无「时长未知」（vc18，再确认）。
- 测试：`heroFactsSplitNumberAndUnitWithAmberAccent` 改为「无时长 → 只有难度(+热量)」+ 全量 374 道断言事实条无「未知」、无时长菜首项是难度；`heroFactsFitForAllRecipes` 同步。

### 4. P0-4 一桌菜右上动作（换一桌 / 清空）可达

- `moveFocus`：`dir == DIR_UP && tableItemViews.contains(from)` → 先到 `tableActionView`（自动搭配 = 换一桌；今晚菜单 = 清空；1 / 2 / 3 张卡都可达）；`dir == DIR_DOWN && from === tableActionView` → `nearestTableCard()`（按中心 x 最近）回卡片；动作 → / ← 只有 1 个动作时原地（`HomeContent.nextActionIndex` 支持将来「换一桌 + 清空」两个动作时 →/← 切换）。
- `HomeContent` 纯函数：`tableCardUpTarget(actionCount)` / `nearestByCenterX(centers, x)` / `nextActionIndex(current, count, dir)`；提示条沿用 `okHint(table-action, tableActionLabel)` → `OK 换一桌` / `OK 清空`。
- 测试：`tableActionReachableFromAnyCardAndBack`（1 / 2 / 3 张卡动作 ↓ 落点；同时两动作 →← 切换与越界原地；提示文案；来源断言 moveFocus 两条规则 + nearestTableCard）。

### 5. P0-5 加载页仍左对齐

- 根因：vc18 只改了 `frameParams(gravity = Gravity.CENTER)`（width MATCH_PARENT），TextView 自身 `gravity` 仍 START → 文字贴左。现 `loadingView = textView(...).apply { gravity = Gravity.CENTER }` + `frameParams(gravity = Gravity.CENTER)` → 水平 + 垂直居中。
- 测试：`everyOverflowAncestorDisablesBothClipsAndLoadingViewIsCentered` 增「TextView 自身 gravity = Gravity.CENTER」断言。

### 6. P1-2 首屏图片慢：分批加载 + 尺寸 override

- **分批**：每行首帧只绑前 5 张（`HomeContent.shouldPreloadDish(index)`），第 6–10 张懒绑——行内 `hsv.setOnScrollChangeListener` 用 `HomeContent.dishRowBindUpTo(scrollX / dpf(1))`（首个可见 + 5 + 1 预取，夹 5..10）补绑；焦点落到懒绑卡（或左右邻居）时 `bindDishCardNeighborhood` 立即补绑（焦点监听 + moveFocus 各一处）。首帧请求数从 54（5×10 + 3 + hero）降到 **29（5×5 + 3 + hero）**，其中首屏可见 5 张行卡 + 一桌菜 3 张 + hero。
- **尺寸 override**（配合 WA 的 `RecipeCoverView.bind(..., targetWidthPx, targetHeightPx)`）：行卡 `338×172`（`full=false` 480×270 缩略图）、一桌菜 `206×116`（`full=false`）、Hero `760×356`（`full=true` 960×540 大图）；配合 WA 的剪影占位 + 无过渡，不再按 960×540 全尺寸解码 50+ 张。
- 测试：`dishRowsPreloadFirstFiveAndLazyBindRestWithSizeOverride`（预绑 0..4 / 懒绑 5..9；`dishRowBindUpTo(0)=6`、`(pitch)=7`、`(4×pitch)=10`、负值夹 6；来源断言预绑调用、滚动 / 聚焦懒绑、三处 override 尺寸与 full 取值）。

### 7. 测试 / 构建

- `HomeContentTest` 31 → **34 条全绿**（新增 `heroFocusScrollsBackToTop`、`tableActionReachableFromAnyCardAndBack`、`dishRowsPreloadFirstFiveAndLazyBindRestWithSizeOverride`；重写 `dishRowClipHandedToPageScrollSoFirstCardIsNeverCut`（原 halo 测试）；更新 heroFacts / heroFactsFit / overflow 祖先 / loadingView / hero bind 断言）。
- 离线全量 `:app:testDebugUnitTest` → **32 个测试类 299 条全绿（0 failures / 0 errors）**（`HomeContentTest` 34、`UiComplianceTest` 18；`build-logs/wb-vc19-test-summary.txt`）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 15:23:36；`build-logs/wb-vc19.log`）。

### 8. 遗留 / 主盒逐条截图点

1. **P0-1**：冷启动 → ↓×3 → ↑×3（焦点回「换一道」）：应看到整块 Hero（今晚吃什么 / 菜名 / 事实条 / 大图 + 看做法 / 换一道）完整在顶栏下。
2. **P0-2**：↓ 到 30 分钟内首卡「拔丝土豆」、汤与粥首卡「昂刺鱼豆腐汤」、新手友好「白灼菜心」、空气炸锅「空气炸锅脆皮现腌炸鸡」：应看到完整焦点环（左缘 36.6 设计 dp）、菜名 / 「约 X 分钟」完整、环不压首字；再按 → 到末列、↓↑ 换行同验。注：hsv 不裁后，行内滚到中途时上一张卡的尾部会出现在页面 40 设计 dp 边距内（按协调者「横向裁切交给 homeScroll 0..960」的方案，属预期）。
3. **P0-3**：对无时长菜按「换一道」到（如 75 道无时长菜中任一道）→ Hero 事实条只剩 `★★★ 难度 ｜ N 大卡 · 估算`（无「时长未知」）。
4. **P0-4**：详情加入 1 道 / 2 道菜 → 回首页「今晚菜单 1–2 张卡」：在卡片上按 ↑ 应到「清空」（提示条 `OK 清空`），按 ↓ 回卡片；自动搭配 3 张卡任意一张 ↑ → 「换一桌」（`OK 换一桌`），↓ 回最近卡片。
5. **P0-5**：冷启动加载瞬间：`正在加载菜谱…` 应屏幕正中一行。
6. **P1-2**：冷启动首屏（hero 大图 + 一桌菜 3 图 + 30 分钟内前 5 图）应在 1.5s 内出图（或先剪影占位）；按 → 到第 6 张卡时才加载该卡封面。
7. 其它：REPO 其它 6 页 `frameParams(Gravity.CENTER)`（Catalog/Collection/Detail/Search/Settings/Tip）的 loadingView 同 bug 由对应 worker 处理；`audit-1221` 里 P0-3 详情「时长未知」= WC 域（已在 vc19 WC 条目修复）、P0-4「全部 374」重名 chip = WE 域。
## vc19 复检 · WB 焦点链补充：一桌菜动作 ↑ → Hero「换一道」→「看做法」（整块 Hero 回顶）

> 主盒实测：一桌菜卡 ↑ → 清空/换一桌 ✓，但「清空/换一桌」按 ↑ 到不了 Hero 两按钮（up7 落在 30 分钟内首卡），从内容区回不到「看做法 / 换一道」，Hero 回顶（P0-1）也无路径触发。写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；未改其它文件；未 git、未操作盒子。

### 1. 根因

- 一桌菜动作（换一桌 / 清空）在标题行最右（中心 x≈885 设计 dp），Hero 两按钮在最左（x≈73 / 146 设计 dp）—— 距离 > 700 设计 dp，超过 `HomeContent.focusUp` 的列宽上限 `max(宽) × 3 ≈ 210 设计 dp` → `focusUp` 返回 -1、`verticalFallback` 只管「今日小技巧」→ 动作上按 ↑ 没有目标（焦点卡住 / 退回几何落点），Hero 两按钮从内容区不可达。

### 2. 修法（`MainActivity.moveFocus` 显式接链 + `HomeContent` 纯逻辑）

- **动作 ↑ → Hero「换一道」**：`dir == DIR_UP && from === tableActionView -> heroShuffleBtn.takeIf { it.isFocusable } ?: geometricNeighbor(from, dir)`；焦点落到「换一道」即触发全局焦点监听的 `scrollHeroToTop()` → 整块 Hero 回顶。
- **Hero 两按钮 ↓ → 一桌菜第一张卡（无卡则右上动作）**：`nearestTableCard(from)`（按 anchor 中心 x 取水平最近桌菜卡；`nearestTableCard()` 改为 `nearestTableCard(anchor: View)`，动作 ↓ 与 Hero ↓ 共用）→ 兜底 `tableActionView` → 几何邻接。
- 「换一道」←/→ ↔「看做法」：沿用同行几何邻接（间隙 7 设计 dp，`focusRight/focusLeft` 已互达并在单测断言）。
- 整条 ↑ 链：任一内容行卡 → 上一行（几何）→ … → 30 分钟内卡 → 一桌菜卡（↑ → 动作）→ 动作（↑ → 换一道）→ 换一道（← → 看做法）→ 看做法（↑ → 顶栏「推荐」）；每一次进入 Hero 两按钮都由焦点监听滚回顶部。
- 「换一道」按 OK：`bindHero(next)` + `scrollHeroToTop()` + toast，**不 requestFocus** → 焦点保留在「换一道」、页面保持回顶。
- `HomeContent` 新增纯函数：`tableActionUpTarget()`（= `hero_shuffle`）、`heroDownTarget(cardCount, hasAction)`（有卡 → `table:0`；无卡有动作 → `table-action`；都无 → null 走几何）。

### 3. 测试 / 构建

- `HomeContentTest` 34 → **35 条**：新增 `heroButtonsReachableFromAnyRowAndShuffleKeepsFocus`（`tableActionUpTarget()` / `heroDownTarget(1·2·3 卡 / 0 卡+动作 / 0 卡无动作)`；反证几何：`focusUp(pill, [看做法, 换一道]) == -1`；`focusUp(row1[0], table + pill + hero) == 0`；看做法→换一道 / 换一道←看做法；来源断言两条 moveFocus 规则 + `nearestTableCard(anchor)` + 换一道 OK 保留焦点 / 回顶）；同步 `tableActionReachableFromAnyCardAndBack` 的 `nearestTableCard(from)` 断言。
- 离线全量 `:app:testDebugUnitTest` → **32 个测试类 300 条全绿（0 failures / 0 errors）**（`HomeContentTest` 35、`UiComplianceTest` 18；`build-logs/wb-vc19-test-summary.txt`）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 15:40:24；`build-logs/wb-vc19.log`）。

### 4. 主盒复验点（未上机，按约定不操作盒子）

1. 「今晚菜单 1–2 张卡」→ 卡 ↑ 到「清空」→ 再 ↑ 应到 Hero「换一道」且整块 Hero 回顶（今晚吃什么 / 菜名 / 事实条 / 大图可见，提示条 `OK 换一道`）→ 再 ← 到「看做法」。
2. 任意内容行（30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥）一路按 ↑：… → 一桌菜卡 → 一桌菜动作 →「换一道」→「看做法」，每一步都能走通并最终回到 Hero 顶部。
3. 「看做法」↓ → 一桌菜第一张卡（换一道 ↓ 同理）；「换一道」←/→ ↔「看做法」；「换一道」按 OK 后焦点仍在「换一道」、页面保持回顶。

---

## v0.5.1 vc20 复测修正 · Worker WD 搜索（焦点结果行被底部 padding 裁剪）

> 依据：vc19 主盒实测（now2.png / crop-now2.png：焦点第 4 条「小炒鸡肝」只露上沿，ScrollView bounds [80,180][1840,582]，可见区在 ~523 被截）+ 派单根因。写作用域：`SearchActivity.kt`、`logic/SearchQueries.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子、未覆盖 `02-apks`；versionCode 保持 vc17。

### 1. 根因与修法（方案 1：clipToPadding=false）
- 根因：`resultsScroll` 同时 `clipToPadding = true` 与 `setDesignPadding(2f, 0f, 2f, RESULT_BOTTOM_GAP_DP=31f)` → 裁剪盒 = bounds 去掉 31 设计 dp paddingBottom（582−62=520），而 ScrollView 聚焦滚动按完整 height 把行底对齐到 582 → 聚焦行底落进 padding 区被切。
- 修法：`resultsScroll` 改 `clipToPadding = false`，保留 `clipChildren = true`（裁到结果区边界，不画到上方搜索顶栏）与左右 2 设计 dp / 底部 31 设计 dp padding（仍作滚动余量：滚到底时最后一条与键盘留 31 设计 dp；clip 盒 = 结果区顶 → 键盘 dock 顶）。
- 键盘 dock 保持不透明 `kb_bg` 且在本区之后绘制，内容即使画到底边也被 dock 盖住，不会透到键盘上；「无匹配」单行 / 热门 2×5 居中 / 6 条以上长列表滚动均不受影响。
- 新增 `FOCUS_SCROLL_MARGIN_DP = 3f` + `ensureResultRowVisible(row)`：结果行获焦后 `row.post { ensureResultRowVisible(row) }`，按真实可视区（`resultsScroll.height`，top=结果区顶、bottom=键盘 dock 顶）校正 `scrollY`，上下各留 3 设计 dp 余量（覆盖 1.04 放大溢出约 1 设计 dp + 焦点环），并夹在 `[0, resultsColumn.height + paddingTop + paddingBottom − height]` 内。

### 2. 测试 / 构建
- `SearchLogicTest` 24 → **25 条全绿**：新增 `searchFocusedResultRowIsNeverClippedByBottomPadding`（resultsScroll apply 块 `clipChildren=true + clipToPadding=false + setDesignPadding(2f,0f,2f,RESULT_BOTTOM_GAP_DP)`、全文无 `clipToPadding = true`、键盘 dock 不透明底、`row.post { ensureResultRowVisible(row) }`、余量常量 3、以 `resultsScroll.height` 为可视高、上下 margin 判定、滚动范围含 paddingBottom、`coerceIn(0, maxScroll)`）；两条旧断言 `clipToPadding = true` 同步为 `clipToPadding = false`。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=25 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`）。
- 离线全量 `:app:testDebugUnitTest` → 32 套件 / **301 条 / 1 失败**，唯一失败为 WA 的 `UiComplianceTest.searchResultAreaClipIsolatedFromKeyboard`（仍在断言 `SearchActivity 必须 clipToPadding = true`，是旧口径，需 WA 同步为 `clipToPadding = false`）；`SearchLogicTest` 25 条全绿、搜索相关断言全过。合并日志 `build-logs\wd-vc20.log`。

### 3. 遗留
1. 需 WA 同步 `UiComplianceTest.searchResultAreaClipIsolatedFromKeyboard`：`clipToPadding = true` → `clipToPadding = false`（本轮作用域不含 UiComplianceTest）。
2. 未操作盒子 / 未截图：主盒复验「输入 x（60 道）滚动到第 4 条小炒鸡肝完整显示」「首条 / 末条 / 6 条以上长列表」「无匹配空态 / 热门态」；键盘 dock 不透明底兜底不压键盘（按约定不操作盒子）。
3. 结果行聚焦 1.04 横向放大会被 resultsScroll（`clipChildren=true`）左右裁掉约 17 设计 dp（竖向已由本次修复保证完整）；如主盒反馈焦点环左右边也要完整，可把 resultsScroll 改通栏 + 左右加 42 设计 dp padding（或缩小行横向 scale），本轮按派单保留 `clipChildren=true` + 左右 2dp padding 未动。

---

## vc20 测试同步（Worker WA）：搜索 resultsScroll 裁剪断言改 clipToPadding = false

> 背景：WD vc20 把 SearchActivity.resultsScroll 改为 clipToPadding = false（修复聚焦结果行被底部 31dp padding 裁掉，新增 ensureResultRowVisible）；UiComplianceTest.searchResultAreaClipIsolatedFromKeyboard 仍断言旧口径 clipToPadding = true。写作用域：	est/.../ui/UiComplianceTest.kt（仅此一处）；未改产品代码 / versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

- 断言改为：clipChildren = true 保留（结果区裁到自身边界，仍与键盘分隔）；clipToPadding = false（vc20：底部 RESULT_BOTTOM_GAP_DP = 31 只作滚动余量、不进裁剪盒）；ssertFalse 守住 resultsScroll apply 块内不再出现 clipToPadding = true；两者都在 
esultsScroll = FocusableScrollView(this).apply { … } 块内（仅本页生效）。
- 隔离说明（写进注释）：结果区下方由键盘停靠区不透明底色 kb_bg 盖住（原「不透明底 + 顶部细线」断言保留），内容不会透到键盘上。
- 新增断言：ensureResultRowVisible 存在且聚焦后 
ow.post { ensureResultRowVisible(row) }；RESULT_SIDE_PAD_DP（20 设计 dp，容纳 1.04 放大）与 setDesignPadding(RESULT_SIDE_PAD_DP, RESULT_TOP_PAD_DP, RESULT_SIDE_PAD_DP, RESULT_BOTTOM_GAP_DP)。
- 验证：离线 :app:testDebugUnitTest 全量 **301 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 18 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 36,421,108 bytes @ 2026-12-21 15:56:56）；日志 uild-logs\wa-vc20.log。

### vc20 追加 · WD 搜索焦点行左右裁切（左右 halo 20 设计 dp）+ 底部余量校准

- `SearchActivity.kt`：`resultsScroll` padding 改为 `setDesignPadding(RESULT_SIDE_PAD_DP=20f, RESULT_TOP_PAD_DP=2f, RESULT_SIDE_PAD_DP, RESULT_BOTTOM_GAP_DP=31f)` + `clipChildren=true` + `clipToPadding=false`：行宽 = 960 − 2×40（内容距屏幕）− 2×20 = 840 设计 dp，1.04 放大每侧溢出 16.8 ≤ 20，视觉 left 43.2 ≥ ScrollView 左界 40、right 916.8 ≤ 920 → 缩略图圆角 / 焦点环左右边完整；顶部 2 设计 dp 兜首行上溢出；底部 31 设计 dp 仍作滚动余量。
- `FOCUS_SCROLL_MARGIN_DP` 3 → **6 设计 dp**；`ensureResultRowVisible` 行可视坐标改为 `padTop + row.top/bottom − scrollY`（计入 paddingTop），上下各留 6 设计 dp（行底距键盘 dock 顶 ≥ 4 + 1.04 放大溢出约 1），滚动夹在 `[0, paddingTop + resultsColumn.height + paddingBottom − height]`。
- `SearchLogicTest` 仍 25 条全绿：`searchFocusedResultRowIsNeverClippedByBottomPadding` 扩展左右 halo 断言（RESULT_SIDE_PAD_DP=20、溢出 ≤ padding、左右视觉缘在 40..920 内、顶部 2dp、margin ≥ 4+溢出、visualTop/visualBottom + padTop 坐标）并同步 `searchPageFollowsV051LightDesign` 的 padding 断言。
- 验证：离线 SearchLogicTest 25 条全绿；`:app:assembleDebug` BUILD SUCCESSFUL；离线全量 `:app:testDebugUnitTest` **32 套件 / 303 条 / 0 failures / 0 errors / 0 skipped**（WA 已同步 UiComplianceTest 的 vc20 断言，全绿）；合并日志 `build-logs\wd-vc20.log`。
- 遗留：未操作盒子 / 未截图，待主盒拍第 1 条 / 中间 / 末条聚焦三张图复验四边完整与键盘上方 ≥4 设计 dp；输入框/「命中 N 道」保持原 40 设计 dp 外边距未动（行内缩 20dp 与输入框左缘不强行对齐，按派单「自己权衡」）。
---

## vc20 必修 · Worker WC 详情：焦点卡死在底部「小技巧」行修复

> 依据：操作者 vc19 主盒实测（`now-1221\ud-00.png` … `ud-04-up3.png`：菠菜炒鸡蛋等带小技巧菜谱，焦点在「小技巧」行时 ↑×3 / ↓ 无反应，提示条却写「▲ 回到步骤」；uiautomator focused 始终 `[644,913][1800,965]`）。
> 改动：`ui/FocusableScrollView.kt`、`DetailActivity.kt`、`DetailContentTest.kt`；未改 versionCode / 其它内容 / 数据；未 git、未操作盒子。

1. **根因**：`FocusableScrollView.onKeyDown` 不判断焦点归属——tip 是 `rightScroll` 内容里的子 View，tip 聚焦时 ↑ 冒泡到 `rightScroll.onKeyDown`，`canScrollVertically(-1)` 为真就 `smoothScrollBy` 并 `return true`（焦点不动）；且不能用 `hasFocus()`（子 View 聚焦时它同样为 true），必须用 `isFocused()`。
2. **`ui/FocusableScrollView.kt`**：`onKeyDown` 改为 `if (scrollKeysEnabled && isFocused())` 才消费 ↑/↓ 滚动，子 View 聚焦时直接 `return super.onKeyDown(keyCode, event)` 交还焦点系统按 nextFocus 移动；滚到顶 / 底仍返回 false（不设陷阱）；新增 `companion object { const val SCROLL_STEP_DP = 35f }`，滚动与详情 tip ↑ 回滚共用同一步长；`clipToPadding/clipChildren = false` 等默认不变。
3. **`DetailActivity.kt`**：
   - 新增 `wireTipKeys(tipView)`（`wireFocus` 里给 tip 挂 `setOnKeyListener`）：**↑** → `rightScroll.requestFocus()` + `rightScroll.post { scrollReadingAreaUp() }`（有滚动空间才 `smoothScrollBy(0, -35dp)`，即时可见有反应、`updateActiveStep` 随滚动更新当前步骤高亮），**↓** → 消费事件原地停住；← → / OK / BACK 交还系统（← 去左栏、OK 看小技巧、BACK 返回）；提示条 `▲ 回到步骤` 与实际一致（焦点切到 rightScroll 后提示条随之变 `方向键 滚动步骤`）。
   - 焦点链补全（验收路径）：默认「加入今晚菜单」→ ↓ `rightScroll` → 滚到底 ↓ `rightScroll.nextFocusDownId = tipView.id` → `tip ↑` 回 `rightScroll` 并上滚 → `↑` 一路滚到顶（`canScrollVertically(-1)` false → false）→ `rightScroll.nextFocusUpId = tonightBtn.id` → 动作行 ↑ 显式回顶栏 `‹ 返回`（新增 `tonightBtn/favBtn/sourceLink.nextFocusUpId = backBtn.id`）；左栏（原料）同样排查：`leftScroll` 自身聚焦才滚、↑ 回返回、↓/→ 回 rightScroll、右栏 ◀ 回左栏，往返都活。
4. **用例（`DetailContentTest` 28 → 30 条）**：新增 `focusableScrollViewOnlyConsumesArrowsWhenItOwnsFocus`（`scrollKeysEnabled && isFocused()`、无 `hasFocus()`、非聚焦 `return super.onKeyDown(keyCode, event)`、到边 return false、`SCROLL_STEP_DP == 35f`、默认裁剪设置不变）；新增 `tipRowUpReturnsToStepsAndCompleteFocusChainIsWired`（tip ↑ requestFocus + scrollReadingAreaUp + ACTION_DOWN、↓ 消费停住、tip nextFocusUpId/LeftId、scrollReadingAreaUp 只在 canScrollVertically(-1) 时滚一档、完整验收链 默认→右栏→tip→↑右栏→↑动作行→↑返回、左栏往返、提示条 `▲ 回到步骤` / `方向键 滚动步骤` 一致）。
5. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=30 failures=0 errors=0 skipped=0**（`build-logs\wc-vc20-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（`build-logs\wc-vc20.log`，含测试摘要）。
6. **遗留**：未上机（按约定不操作盒子）——主盒按验收脚本复验：详情默认焦点加入今晚菜单 → ↓ 进 rightScroll → ↓ 滚到底（当前步高亮移动）→ ↓ 到小技巧 → ↑ 回 rightScroll → ↑ 一路回顶 → ↑ 加入今晚菜单/收藏 → ↑ 返回；每一步焦点可见/有反应/提示条一致；左栏 ↓ 与右栏 ◀ 往返一起复验。

---

## v0.5.1 vc20b 复检 · Worker WD 搜索（结果行溢出裁剪失效 → 外层 ResultClipLayout 显式 clipRect）

> 依据：主盒 vc20 复装实测（verify\vc20-search-first.png / vc20-search-row4.png：结果行叠到返回 / 输入框 / 顶栏上，「命中 60 道」被遮，底部行透到键盘 dock 与提示条下）。写作用域：`SearchActivity.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子、未覆盖 `02-apks`；versionCode 保持 vc17。

### 1. 诊断与修法
- 观测：vc20 后焦点行 bounds [120,282][1800,378] / [120,488][1800,582]（左右 120..1800 说明 20 设计 dp halo 生效、resultsScroll 水平 bounds 仍 80..1840），但滚动内容画到了 y≈90（压搜索顶栏）与 y≈1020（键盘 dock / 提示条下）——`resultsScroll` 在 `clipToPadding = false` 下自身 `clipChildren = true` 不再限制子绘制（vc19 clipToPadding=true 时是裁到 padding 盒 520px 才看起来在裁）。
- 修法（外层容器方案）：新增 `private class ResultClipLayout(context) : FrameLayout(context)`（padding 0，`clipChildren=true` + `clipToPadding=true`），重写 `dispatchDraw` 显式 `canvas.save(); canvas.clipRect(0, 0, width, height); super.dispatchDraw(canvas); canvas.restoreToCount(save)` —— 不依赖平台 `clipChildren`/`clipToPadding` 组合，把滚动内容与 1.04 放大严格裁到结果区 bounds（顶 = 搜索顶栏下、底 = 键盘 dock 顶）。
- 结构：`main` 的 weight=1 子项改为 `resultsClip: ResultClipLayout`（`main.addView(resultsClip, linearParams(height = 0, left = SIDE_INSET_DP, top = 4f, right = SIDE_INSET_DP).apply { weight = 1f })`），`resultsScroll` 以 MATCH_PARENT 填满 `resultsClip`；`resultsScroll` 保留 `clipChildren = true` + `clipToPadding = false` + `setDesignPadding(RESULT_SIDE_PAD_DP=20f, RESULT_TOP_PAD_DP=2f, RESULT_SIDE_PAD_DP, RESULT_BOTTOM_GAP_DP=31f)` 与 `ensureResultRowVisible`（余量 `FOCUS_SCROLL_MARGIN_DP = 6f`，行底距 dock ≥ 4 + 1.04 溢出）不变。
- 结果：首行完整在搜索顶栏下方（顶部 2 设计 dp + 6 设计 dp 余量）、末行完整在键盘 dock 上方（≥ 4 设计 dp）、左右 1.04 溢出在 20 设计 dp halo 内，四边不被裁也不越界；空态 / 无匹配 / 6 条以上长列表同样被外层 bounds 裁剪。

### 2. 测试 / 构建
- `SearchLogicTest` 25 → **26 条全绿**：新增 `searchResultAreaUsesOuterClipContainer`（`ResultClipLayout` 类存在、`canvas.clipRect(0, 0, width, height)` 在 `super.dispatchDraw` 前且有 save/restore、`val resultsClip = ResultClipLayout(this)`、`resultsScroll` MATCH_PARENT 填满、`main.addView(resultsClip, … weight = 1f)`、`resultsScroll` 不再直接进 main、resultsScroll 仍 clipChildren=true + clipToPadding=false + 20dp halo、margin=6）；`searchFocusedResultRowIsNeverClippedByBottomPadding` 的「无 clipToPadding=true」改为限定 resultsScroll apply 块（外层 ResultClipLayout 允许 clipToPadding=true）。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=26 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`）。
- 离线全量 `:app:testDebugUnitTest` → **32 套件 / 304 条 / 0 failures / 0 errors / 0 skipped**（含 WA `UiComplianceTest` 18 条全绿）；合并日志 `build-logs\wd-vc20b.log`。

### 3. 遗留
1. 未操作盒子 / 未截图：由协调者重装后主盒复验 q=x / 「命中 60 道」滚动时首行在输入行下方、末行在键盘上方、四边焦点环完整、不再压在顶栏 / 键盘 / 提示条上（按约定不操作盒子）。
2. `ResultClipLayout` 定义在 `SearchActivity.kt` 内部（未新增文件）；若后续其它页面复用可迁到 `ui/` 公共组件（WA 域）。
3. `resultsScroll` 自身 `clipChildren = true` 在 clipToPadding=false 下不再承担裁剪（保留仅为与 WA `UiComplianceTest` 源码护栏一致），真正裁剪由外层显式 clipRect 负责。

---

## vc20 复检 · Worker WC：rightScroll 拿不到焦点的根因修复（小技巧 ↑ 仍卡死）

> 依据：协调者 vc19 主盒 vc20 复测（菠菜炒鸡蛋详情：`加入今晚菜单 ↓` 直接跳到「小技巧」；`左栏 →` 回小技巧；`tip ↑ ×10` 焦点不动；uiautomator 两个 ScrollView 都 focusable=true、leftScroll 可被 ← 聚焦、rightScroll 却从不成为 focused）。
> 改动：`ui/FocusableScrollView.kt`、`DetailActivity.kt`（`buildColumnScroll` 显式重申）、`DetailContentTest.kt`；未改 versionCode / 其它内容 / 数据；未 git、未操作盒子。

1. **根因（why rightScroll focus fails）**：`ScrollView` 自己的构造函数 `initScrollView()` 会把 `descendantFocusability` 设成 **`FOCUS_AFTER_DESCENDANTS`（子 View 优先）**，我们 `FocusableScrollView.init` 只设了 `isFocusable = true`，没覆盖它。于是：
   - `leftScroll` 内容（原料）没有可聚焦子 View → `requestFocus()` 走不到子 View，回退到 `super.requestFocus()` → leftScroll 自身聚焦 ✓；
   - `rightScroll` 内容里有可聚焦的 **tip（小技巧行）** → 对 rightScroll 的 `requestFocus()` / nextFocus 落点会先走 `onRequestFocusInDescendants()` → 焦点被 tip 顶掉，rightScroll 自身永远拿不到焦点：所以「加入今晚菜单 ↓」跳过阅读区直接落 tip、「左栏 →」回到 tip、「tip ↑ 调 `rightScroll.requestFocus()`」实际聚焦的还是 tip → 焦点不动。上一轮 `isFocused()` 修的是按键消费，但焦点从没落到 rightScroll，所以仍卡死。
2. **修法（方案 A，真机可聚焦）**：
   - `ui/FocusableScrollView.kt` 的 `init` 增加 `descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS`（覆盖 ScrollView 构造的 AFTER_DESCENDANTS；容器自身优先，tip 仍可按 id / nextFocus / requestFocus 显式聚焦）；`isFocusable = true` 保留。
   - `DetailActivity.buildColumnScroll()` 显式重申 `isFocusable = true` + `descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS`（左右栏同一 builder，焦点能力完全一致），并写注释说明根因；其余焦点链不变（`tonightBtn/favBtn/sourceLink.nextFocusDownId = rightScroll.id`、`rightScroll.nextFocusDownId = tipView.id`、`rightScroll.nextFocusUpId = tonightBtn.id`、`tonightBtn/favBtn/sourceLink.nextFocusUpId = backBtn.id`、`leftScroll.nextFocusRightId = rightScroll.id`、`wireTipKeys`：tip ↑ → `rightScroll.requestFocus()` + 向上滚一档、↓ 停住）。
   - 影响面核对：TipActivity / DetailSourceDialog 的 `scroll.requestFocus()` 无聚焦子 View → 仍聚焦 ScrollView 自身；SearchActivity 结果区行是直接 `row.requestFocus()` / nextFocus 目标，不受影响（`FocusableScrollView` 的 `scrollKeysEnabled` / `isFocused()` 消费逻辑与默认 `clipToPadding/clipChildren=false` 不变）。
3. **用例（`DetailContentTest` 30 → 31 条）**：`focusableScrollViewOnlyConsumesArrowsWhenItOwnsFocus` 补 `FOCUS_BEFORE_DESCENDANTS` + `isFocusable = true` 断言；新增 `rightScrollCanTakeFocusWithFocusableTipChild`（FocusableScrollView / buildColumnScroll 均为容器自身优先、左右栏同 builder、无 `isFocusable=false` / 无 `AFTER_DESCENDANTS` 赋值、↓/→/tip ↑ 目标均为 rightScroll.id、`rightScroll.id` 由 `generateViewId()` 生成、验收链保持）。
4. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=31 failures=0 errors=0 skipped=0**（`build-logs\wc-vc20b-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（`build-logs\wc-vc20b.log`，含测试摘要）。
5. **上机复验（由协调者重装后逐步 dump）**：打开菠菜炒鸡蛋详情 → 默认焦点「加入今晚菜单」→ ↓ 应落 rightScroll（focused=ScrollView bounds=[620,478][1824,985]，提示条「方向键 滚动步骤」）→ ↓ 滚到底（当前步高亮下移）→ ↓ 才落「小技巧」→ ↑ 回 rightScroll 并上滚一档 → ↑ 一路滚回顶（提示条一致）→ ↑ 回「加入今晚菜单」→ ↑ 回「‹ 返回」；左栏 ←/→/↓ 往返与 tip ← 到 leftScroll 一并看。

---

## vc20 复检（第二轮）· Worker WC：改方案 B —— 右栏焦点锚点 `stepsAnchor`（不再赌 ScrollView 聚焦）

> 依据：协调者主盒复测（装含 `FOCUS_BEFORE_DESCENDANTS` 的包后仍完全一样：`加入今晚菜单 ↓` 直落「小技巧」、`左栏 →` 回小技巧、`tip ↑ ×10` 不动；dex 已含改动）。结论：该机 `rightScroll` 聚焦链路不可靠，按任务要求换方案 B。
> 改动：`ui/DetailSections.kt`、`DetailActivity.kt`、`DetailContentTest.kt`（`FocusableScrollView.kt` 保留 vc20 的 `isFocused()` 消费 + `SCROLL_BEFORE` 兜底不动）；未改 versionCode / 其它内容 / 数据；未 git、未操作盒子。

1. **方案 B 实现**：
   - `DetailSections.rightColumn` 在右栏内容最顶部（标题行「操作步骤」之前）插入 `stepsAnchor`：普通 `View`（不是 ViewGroup / ScrollView）——`id = generateViewId()`、`isFocusable = true`、`isFocusableInTouchMode = false`、`isClickable = false`、`setWillNotDraw(true)`、`contentDescription = "步骤区"`（常量 `STEPS_ANCHOR_DESCRIPTION`）、宽 `MATCH_PARENT`、高 `STEPS_ANCHOR_HEIGHT_DP = 1f` 设计 dp（`coerceAtLeast(1)`）；`DetailRightColumn` 新增 `stepsAnchor: View? = null` 回传。
   - `DetailActivity` 焦点路径改为锚点：`tonightBtn/favBtn/sourceLink.nextFocusDownId = anchor.id`；`anchor.nextFocusUpId = tonightBtn.id`；`anchor.nextFocusLeftId = leftScroll.id`；`anchor.nextFocusRightId = anchor.id`（→ 原地停住）；`anchor.nextFocusDownId = tipBtn?.id ?: anchor.id`；`leftScroll.nextFocusRightId = anchor.id`；`leftScroll.nextFocusDownId = anchor.id`；`tipView.nextFocusUpId = anchor?.id ?: rightScroll.id`；`tipView.nextFocusLeftId = leftScroll.id`；保留旧 rightScroll 接线为兜底（anchor 为空时）。`bindHints(stepsAnchor, DetailFocusArea.STEPS)` → 锚点获焦时提示条显示「方向键 滚动步骤」。
   - **锚点自身按键** `wireAnchorKeys(anchor)` + `handleAnchorScrollKey(event, forward)`：仅在 `ACTION_DOWN` 时判断 `rightScroll.canScrollVertically(±1)`——能滚 → `rightScroll.smoothScrollBy(0, ±UiScale.dp(SCROLL_STEP_DP))` 并返回 true（消费、步骤区滚动、当前步高亮随 `updateActiveStep` 更新）；滚到底 ↓ 返回 false → 系统走 `anchor.nextFocusDownId = tip`；滚到顶 ↑ 返回 false → 系统走 `anchor.nextFocusUpId = tonightBtn`。
   - **tip ↑**：`wireTipKeys(tipView, anchor)` → `anchor?.requestFocus()` + `rightScroll.post { scrollReadingAreaUp() }`（请求锚点聚焦会触发 ScrollView.requestChildFocus 滚回顶部可见，若仍有上行空间再补滚一档）；tip ↓ 消费停住；←→/OK/BACK 交还系统。**彻底移除 `rightScroll.requestFocus()`**（`rightScroll` 不需要可聚焦）。
   - 验收路径：默认「加入今晚菜单」→ ↓ `stepsAnchor`（uiautomator 应见 `android.view.View`，提示条「方向键 滚动步骤」，页面显示步骤区）→ ↓/↑ 步骤滚动（当前步高亮变化）→ 到底 ↓ 到小技巧 → ↑ 回 `stepsAnchor`（滚回顶部）→ ↑ 回「加入今晚菜单」→ ↑ 回「‹ 返回」；左栏 ◀▶（`leftScroll` ⇄ `anchor`）与 tip ← 到左栏往返一致。
2. **用例（`DetailContentTest` 仍 31 条，改写 2 条 / 更新 3 处）**：`rightScrollCanTakeFocusWithFocusableTipChild` → 重写为 `stepsAnchorIsReadingFocusTargetWithoutScrollViewFocus`（锚点普通 View / focusable / 非触摸模式 / id / 无障碍名「步骤区」/ 在「操作步骤」标题行之前 / 高 1 设计 dp / `DetailRightColumn` 回传；接线 tonight/fav/source ↓、anchor ↑/←/→/↓、leftScroll ▶/↓、tip ↑；`wireAnchorKeys`/`handleAnchorScrollKey` 的 canScrollVertically ±1、true/false 语义与 35dp 步长；无 `rightScroll.requestFocus()`）；`tipRowUpReturnsToStepsAndCompleteFocusChainIsWired` 同步锚点链（tip ↑ `anchor?.requestFocus()`、tip nextFocusUpId、完整验收链与左栏往返、`方向键 滚动步骤` / `▲ 回到步骤` 一致）。
3. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=31 failures=0 errors=0 skipped=0**（`build-logs\wc-vc20c-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 36,587,788 B，sha256 `e1ede227adf81bf628d086b7a52b5e45ee7d97aafd9edd3173bec02393676348`；dex 核对含 `buildStepsAnchor` / `stepsAnchor` / `STEPS_ANCHOR_DESCRIPTION` / `wireAnchorKeys` / `handleAnchorScrollKey`）；合并日志 `build-logs\wc-vc20c.log`。
4. **遗留**：上机由协调者重装后逐步 uiautomator dump 验证（预期焦点对象从 TextView 变为 `android.view.View` 锚点；若 `↓` 在步骤区滚不动时直接到小技巧，说明该菜步骤内容不足一屏（`canScrollVertically(1)` 恒 false），属预期）；锚点本身不可见（1 设计 dp 透明），焦点反馈靠提示条变化 + 步骤滚动 + 当前步高亮。

---

## vc20d 追加 · Worker WC：详情删小技巧行 + 两栏整栏焦点环 + overlay 细滚动条

> 依据：协调者 vc20 追加要求（操作者新要求，基于 vc20c stepsAnchor 方案）。改动：`ui/DetailSections.kt`、`DetailActivity.kt`、`ui/DetailContent.kt`、`ui/FocusableScrollView.kt`、`DetailContentTest.kt`；未改 versionCode / 其它页面 / 数据；未 git、未操作盒子。

1. **删除详情底部「小技巧：xxx ›」整行**：
   - `DetailSections.rightColumn(context, recipe)` 去掉 `tip: Tip?` / `onTipClick` 参数与 tip 视图生成（含 `TIP_PAD_H_DP` / `TIP_PAD_V_DP` / `TIP_RADIUS_DP` 常量与 `DetailRightColumn.tipView` 字段）；右栏只到「附加内容」为止（菜谱原文提示 / 小贴士保留）。
   - `DetailActivity` 去掉 `tipBtn` / `wireTipKeys` / `scrollReadingAreaUp` / `openTip` / `DetailTipPicker` / `tips` / `DetailTipArea.TIP` 相关（`loadRecipe` 由 Triple 改 Pair；不再引用 `TipActivity`）。
   - `DetailContent`：删 `TIP_PREFIX` / `tipLine()` / `DetailFocusArea.TIP`（枚举 6 项）/ `hintsFor(TIP)`；`downFocusChain()` 无参 → `[TONIGHT, STEPS]`。`DetailTipPicker.kt` 文件保留（详情不再引用；其 picker 单测保留）。首页「今日小技巧」与 TipActivity 未动。
2. **两栏整栏焦点边框（vc20d）**：
   - `DetailSections` 新增 `columnNormalBackground`（`TvSurfaces.card` 白卡）、`columnFocusedBackground`（`card_2` 淡底亮起）、`columnFocusRing`（`ring` token 3px `TvRadii.ringPx()` 圆角环，drawable 透明底描边）。
   - `DetailActivity.bindColumnFocus(focusView, card, scroll)`：焦点落原料栏 `leftScroll` → leftCard 换 `card_2` + leftScroll.foreground = ring；焦点落步骤栏 `stepsAnchor` → rightCard 换 `card_2` + rightScroll.foreground = ring；失焦回白卡 + `foreground = null`（全屏同时只有一个环）。先挂 `bindColumnFocus` 再 `bindHints`（后者包装 previous listener，互不覆盖）。
   - 焦点链（无小技巧）：动作行 `tonightBtn/favBtn/sourceLink ↓` = `stepsAnchor`；`anchor ↑` = `tonightBtn`；`anchor ↓` = `anchor.id`（滚到底原地停住，不再跳任何行）；`anchor ◀` = `leftScroll` ⇄ `leftScroll ▶` = `anchor`；`leftScroll ↑` = `backBtn`、`leftScroll ↓` = `anchor`、`leftScroll ←` = 自身（停住）；动作行 ↑ = `backBtn`；`backBtn ↓` = `tonightBtn`。锚点按键仍 ↑↓ 滚 rightScroll（35dp，`canScrollVertically` 能滚才消费）。
3. **overlay 细滚动条（不占位）**：
   - `FocusableScrollView` 新增 `overlayScrollbarEnabled / overlayScrollbarWidthDp / overlayScrollbarColor`；`dispatchDraw` 末尾 `drawOverlayScrollbar(canvas)` 自绘（不改布局、不新增子 View、不拦截焦点 / 触摸）；`onScrollChanged` → `invalidate()`；贴右边缘内缩 2 设计 dp、宽 2.5 设计 dp、圆角（胶囊），内容不足一屏（`content <= viewport`）隐藏；纯函数 `scrollbarThumb(viewport, content, scrollY, minThumb)`（thumb 高 = 可视/内容 比例、下限 18 设计 dp，top = scrollY/range × (可视 − 高)），JVM 单测锁定。
   - `DetailActivity.buildColumnScroll()` 给左右两栏开启：宽 `SCROLLBAR_WIDTH_DP = 2.5f`、颜色 `withAlpha(color(R.color.t_3), SCROLLBAR_ALPHA = 120)`（暖棕 `t_3` token 调 alpha，无十六进制）。
4. **用例（`DetailContentTest` 31 → 33 条，更新多条）**：删 `tipLineIsPlainTextOneLine` → 新增 `detailHasNoTipLineOrTipActivityEntry`（无 tipLine/TIP_PREFIX/tip 控件/TipActivity 入口、附加内容保留、Manifest 仍注册 TipActivity）；`downFocusChainStopsAtStepsColumnWithoutTip`、`hintsFollowFocusedControl`（6 区域、无 TIP）；`focusChainWithoutTipStopsAtStepsBottomAndSwapsColumns`（替换旧 tipRow 用例：anchor ↓ 到底停住、↑ 回动作行、两栏 ⇄、提示条一致）；`stepsAnchorIsReadingFocusTargetWithoutScrollViewFocus` 同步（anchor ↓ = anchor.id、无 tipView/tipBtn、DetailRightColumn 回传 `return DetailRightColumn(col, stepRows, stepsAnchor)`）；新增 `twoColumnsShowWholeColumnFocusRingAndPaleBackground`（栏外观 API / 绑定 / 先栏外观后 bindHints / 单环 foreground 切换）；新增 `columnScrollbarsAreOverlayAndProportional`（自绘 overlay 不 addView、onScrollChanged invalidate、纯函数 thumb 比例 / 上下限 / 越界夹取、宽 2.5、t_3+alpha、两栏均开启）；`detailMatchesV050ConvergeDesign` P2-2 段改为「无 tip 行 + 附加内容保留」。
5. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=33 failures=0 errors=0 skipped=0**（`build-logs\wc-vc20d-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 36,472,815 B，sha256 `ed7f59cfb71af0ca29ddeac2dadbbfb5beb1c3cbffffd60265044eb313789ccd`；dex 含 `columnFocusRing` / `columnFocusedBackground` / `bindColumnFocus` / `overlayScrollbarEnabled` / `scrollbarThumb` / `ScrollbarThumb` / `withAlpha`，已无 `wireTipKeys` / `tipView` / `scrollReadingAreaUp`）；合并日志 `build-logs\wc-vc20d.log`。
6. **需协调者 / WA 跟进**：`UiComplianceTest.cookingModeFullyRemovedFromMain` 第 357 行仍断言 `sections.contains("DetailContent.tipLine(tip)")`（小技巧只放在步骤末尾一行）——本轮按操作者要求删除了该行，需 WA（独占 UiComplianceTest）改为「详情不再有 tipLine / TipActivity 入口，附加内容保留」；本轮未改 UiComplianceTest。
7. **主盒验证点（协调者）**：① 详情无小技巧行（只到附加内容）；② 原料栏获焦整栏 3px 暖橙环 + card_2 淡底；③ 步骤栏（stepsAnchor）获焦整栏环 + 淡底；④ 两栏可滚且有细滚动条、不压字、不足一屏隐藏；⑤ 动作行 ↓ 进步骤栏 / 滚到底停住 / ↑ 回顶 / 两栏 ◀▶ 互换链路截图。

---

## vc20 追加（Worker WA）：UiComplianceTest 同步「详情页删除底部小技巧行」

> 背景：操作者新要求 — 详情页删除底部「小技巧：xxx ›」整行（入口 / 焦点节点 / 测试断言一并删）；首页「今日小技巧」+ TipActivity 保留。WC 已改完 DetailSections / DetailActivity / DetailContent。写作用域：	est/.../ui/UiComplianceTest.kt（仅此一处）；未改产品代码 / versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

- 断言改：sections 不再含 	ipLine / 	ipView / 	ipSummary；DetailActivity.kt / ui/DetailSections.kt / ui/DetailContent.kt 三文件均 ssertFalse 含 TipActivity / 	ipLine / 「小技巧：」；保留并加强：DetailContent.noteItems(recipe) + subHead(context, "附加内容")（附加内容保留）、un rightColumn( + stepsAnchor（右栏步骤焦点锚点）；首页「今日小技巧」→ TipActivity 断言（homeFollowsV040Design）保持不动。
- 新增两栏焦点环断言（vc20d）：DetailSections.columnFocusRing(this) + un columnFocusRing(context: Context) + TvRadii.ringPx()；columnFocusedBackground(this) / columnNormalBackground(this)；scroll.foreground = if (hasFocus) ring else null（焦点环画 foreground、不占布局）。
- 验证：离线 :app:testDebugUnitTest 全量 **307 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 18 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 36,472,815 bytes @ 2026-12-21 17:04:32）；日志 uild-logs\wa-vc20b.log（另 wa-vc20b-test.log / wa-vc20b-build.log）。
---

## vc20e 复检 · Worker WC：详情栏滚动裁剪 + 整栏焦点环/滚动条改为「视口坐标 overlay」

> 依据：协调者 vc20d 主盒复检（红烧鱼 13 步：未滚动正常；按 ↓ 滚到底后橙环/淡底只到 y≈656，步骤 9–13 画在环外纸底上到 y≈980）。截图 `verify\vc20d-detail-steps-focus.png` / `vc20d-detail-steps-bottom.png` / `vc20d-detail-ingredients-focus.png` 像素核对：未滚动右栏环 y=478..1003（高 525 = 栏可视高）；滚到底后环 y=137..662（整体上移 341 = scrollY），滚动条同样上移；卡片底 card_2 实际覆盖 140..1003 但文字在环外；内容顶溢出到 hero 区域（视口裁剪未生效）。改动：`ui/FocusableScrollView.kt`、`DetailActivity.kt`、`DetailContentTest.kt`；未改 versionCode / 其它内容 / 数据；未 git、未操作盒子。

1. **根因**：
   - `View.draw(Canvas, parent, time)` 会按 `(-scrollX, -scrollY)` 平移画布再调用 `draw()`；滚动容器的 `View.foreground` 与我们在 `dispatchDraw` 里自绘的 overlay 都画在这张**已平移**的画布上 → 环 / 滚动条随 scrollY 上移（滚到底时环只剩上半栏 137..662），肉眼即「环和卡片只到半栏、步骤 9–13 在环外」。
   - 子内容裁剪：`clipChildren = true` 在该机（硬件加速）未把滚动内容裁到可视区 → 滚动后的内容（顶部）越过 ScrollView 边界画到 hero 区域 / 栏外。
2. **修法（`ui/FocusableScrollView.kt`）**：
   - `dispatchDraw` 在 `super.dispatchDraw` 前显式 `canvas.save()` + `canvas.clipRect(clipLeft, clipTop, clipRight, clipBottom)`（用 `scrollX/scrollY` 换算成内容坐标窗口：`clipLeft = sx (+paddingLeft if clipToPadding)`、`clipTop = sy …`、`clipRight = sx + width (-paddingRight…)`、`clipBottom = sy + height (-paddingBottom…)`），画完子内容 `restoreToCount` —— 任何滚动位置下步骤文字都裁在栏可视区内，不画出环外 / 卡片外 / hero 上；`clipToPadding` 语义保留。
   - 新增 `overlayFocusRing: Drawable?`；`dispatchDraw` 末尾 `drawViewportOverlay(canvas)`：`canvas.save(); canvas.translate(scrollX, scrollY)` 抵消滚动偏移后再 `clipRect(0,0,width,height)`，在**视口坐标**里先画 `ring.setBounds(0, 0, width, height); ring.draw(canvas)`（整栏 3px ring 固定覆盖「栏顶 → 栏底」，不随内容移动），再画 overlay 细滚动条（同在视口坐标 → 滚到底 thumb 贴栏底，不随内容偏移）；`onScrollChanged` 在 `overlayScrollbarEnabled || overlayFocusRing != null` 时 `invalidate()`。
   - `DetailActivity.bindColumnFocus`：`scroll.foreground = ring` → **`scroll.overlayFocusRing = if (hasFocus) ring else null; scroll.invalidate()`**（不再用会随滚动平移的 foreground）；卡片底 `card.background = if (hasFocus) focused else normal` 不变（`card_2` 淡底铺满内容 + 视口裁剪 → 整栏可视区统一淡底）。焦点链不变：动作行 ↓ 进步骤栏锚点、滚到底停住、↑ 一路回顶 → 回动作行 → 回返回；两栏 ◀▶ 互换（无小技巧行）。
3. **用例（`DetailContentTest` 33 → 34 条）**：新增 `scrollContentClippedToViewportAndFocusRingFixedOnScroll`（clip 计算/顺序：clipRect 先于 super.dispatchDraw 再 drawViewportOverlay；`clipLeft/Top/Right/Bottom` 用 scrollX/scrollY；save/restoreCount；`overlayFocusRing` 字段；`drawViewportOverlay` 的 `canvas.translate(scrollX, scrollY)` + `clipRect(0,0,width,height)` + `ring.setBounds(0,0,width,height)` + `drawOverlayScrollbar`；drawOverlayScrollbar 不再叠加 scrollY；`bindColumnFocus` 走 overlayFocusRing + invalidate、不再用 foreground；左右栏同 buildColumnScroll；滚到底停住 / 到顶回动作行 / ↑ 回返回不变）；同步 `twoColumnsShowWholeColumnFocusRingAndPaleBackground`（overlayFocusRing + invalidate、断言无 scroll.foreground）与 `columnScrollbarsAreOverlayAndProportional`（drawViewportOverlay / onScrollChanged 条件）。
4. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=34 failures=0 errors=0 skipped=0**（`build-logs\wc-vc20e-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 36,473,367 B，sha256 `f6fd158f19e22f333b7836cc808cffe619164251091fa22a92aeb6ea733b3b2f`；dex 含 `overlayFocusRing` / `drawViewportOverlay` / `clipLeft`）；合并日志 `build-logs\wc-vc20e.log`。
5. **主盒复验点（协调者）**：红烧鱼详情 → 焦点步骤栏（环 + `card_2` 淡底覆盖整栏至底、与左栏同高同宽）→ ↓ 滚到底：橙环仍固定 478..1003、步骤 9–13 裁在环内、滚动条 thumb 贴栏底右侧不压字 → ↑ 一路回顶 → ↑ 回动作行 → ↑ 返回；左栏同样滚动裁剪 / 环固定 / 滚动条正确。

---

## vc20f · Worker WC：原料栏滚到底按 ↓ 原地停住（不再跳操作步骤栏）

> 依据：操作者实测 bug（红烧鱼详情：焦点在左栏「必备原料」滚到底按 ↓ 跳到右栏「操作步骤」，因为 `leftScroll.nextFocusDownId = stepsAnchor.id`）。改动：`DetailActivity.kt`、`DetailContentTest.kt`；未改 versionCode / 其它内容 / 数据；未 git、未操作盒子。

1. **修法（`DetailActivity.wireFocus`）**：去掉 `if/else` 两个分支里的 `leftScroll.nextFocusDownId = anchor.id` / `rightScroll.id`，改为分支外统一 `leftScroll.nextFocusDownId = leftScroll.id` —— 原料栏滚到底按下 ↓：`FocusableScrollView.onKeyDown` 在 `canScrollVertically(1) == false` 时返回 false 交还焦点系统，`nextFocusDownId = 自身` → `focusSearch` 回到当前焦点自身 → 焦点原地停住，**不跳右栏**。两栏切换只保留 ◀▶：`leftScroll.nextFocusRightId = anchor.id`、`anchor.nextFocusLeftId = leftScroll.id`；其余保持不变：左栏 ← 原地停住、左栏 ↑ 回返回（保持现状）、左栏 ↓ 不再换栏、动作行 ↓ 进步骤栏锚点、锚点底部 ↓ 停住（`anchor.nextFocusDownId = anchor.id`）、锚点顶部 ↑ 回今晚菜单、动作行 ↑ 回返回。注释同步。
2. **用例（`DetailContentTest` 34 → 35 条）**：新增 `ingredientColumnBottomDownStaysPutInsteadOfJumpingToSteps`（`leftScroll.nextFocusDownId = leftScroll.id`、不得出现 `= anchor.id` / `= rightScroll.id`、两栏 ◀▶ 互换、左栏 ← 停住、左栏 ↑ 回返回、`FocusableScrollView` 边界返回 false + 自身可聚焦、步骤栏 ↓ 停住 / ↑ 回今晚菜单、提示条一致）；同步 `stepsAnchorIsReadingFocusTargetWithoutScrollViewFocus`（左栏 ↓ 断言改原地停住）与 `focusChainWithoutTipStopsAtStepsBottomAndSwapsColumns`（左栏 ↓ 原地停住 + 不得指向 anchor/rightScroll）。
3. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=35 failures=0 errors=0 skipped=0**（`build-logs\wc-vc20f-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 36,473,347 B，sha256 `d72cb88a53e5c8012ddd4f921f75473be28ba7355c82ae126268e528977ab31d`）；合并日志 `build-logs\wc-vc20f.log`。
4. **主盒复验点**：红烧鱼详情 → 焦点左栏原料 → 滚到底继续按 ↓：焦点仍停左栏（环仍左栏、提示条 `方向键 滚动原料`），不跳右栏；按 → 才切到步骤栏（环切右栏）；左栏按 ↑ 一路回顶再按 ↑ 回「‹ 返回」；步骤栏底 ↓ 停住、↑ 回今晚菜单、↑ 返回。

---

## v0.5.1 vc21 · Worker WD 搜索（结果行内边距 / 输入框聚焦不缩放）

> 依据：vc20 主盒实测截图 n9-result-focus.png / n9-crop-left.png（焦点行缩略图贴边被裁、焦点环贴边无留白）与 n5-search.png / n5-crop-top.png（输入框聚焦 1.04 放大盖住「命中 N 道」）。写作用域：`SearchActivity.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子；versionCode 保持 v17。

### 1. 结果行内边距（缩略图圆角 / 焦点环之间留白）
- `resultRow` 的 `setDesignPadding(6f, 3f, 8f, 3f)` → `setDesignPadding(RESULT_ROW_PAD_H_DP = 12f, RESULT_ROW_PAD_V_DP = 6f, RESULT_ROW_PAD_H_DP, RESULT_ROW_PAD_V_DP)`：
  焦点环 + 暖光内探 5 设计 dp（ring 1.5 + glow 3.5）后左右仍留 7 设计 dp、上下内容居中后各 ≥ 7 设计 dp，缩略图圆角与焦点环之间有清晰留白、不被裁。
- 行高保持 46 设计 dp：行内文本块高度 21 + 15 → `RESULT_NAME_LINE_HEIGHT_DP = 18f` / `RESULT_SUB_HEIGHT_DP = 14f`（18 + 14 + 2×6 = 44 ≤ 46；封面 29 + 12 = 41 ≤ 46，不裁字不溢出）。
- resultsScroll 左右 halo 20 设计 dp、ensureResultRowVisible（margin 6）/ ResultClipLayout 外层裁剪保持不变 → 首行 / 中间 / 末行与滚动仍完整。

### 2. 输入框聚焦不放大（「命中 N 道」完整可见）
- `inputDisplay.installFocusScale(TvRadii.FOCUS_SCALE)` → `inputDisplay.installFocusScale(INPUT_FOCUS_SCALE = 1f)`：聚焦只保留 ring 3px，不再 1.04 放大把右缘伸到命中数上；「命中 N 道」仍为独立 `wrap_content` 列、`maxLines = 1`、无 ellipsize、left 8 设计 dp，任何焦点状态完整可见。

### 3. 测试 / 构建
- `SearchLogicTest` 26 → **27 条全绿**：新增 `searchRowPaddingAndInputFocusScaleAvoidClipping`（RESULT_ROW_PAD_H_DP=12 ≥10 且减 5 后 ≥5、RESULT_ROW_PAD_V_DP=6、行 padding 走常量且旧 6/3/8/3 已删、文本块 + padding ≤ 46、封面 + padding ≤ 46、INPUT_FOCUS_SCALE=1f 且不再用 TvRadii.FOCUS_SCALE、命中数 wrap 列 / maxLines=1 / 不 ellipsize）。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=27 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`）。
- 离线全量 `:app:testDebugUnitTest` → **32 套件 / 311 条 / 0 failures / 0 errors / 0 skipped**；合并日志 `build-logs\wd-vc21.log`。

### 4. 遗留
1. 未操作盒子 / 未截图：主盒复验焦点行缩略图左圆角与焦点环之间的 7 设计 dp 留白、行内文本不挤、输入框聚焦时「命中 N 道」4 字 + 数字完整（由协调者重装截图）。
2. 行高仍 46 设计 dp（未增高），靠文本块 18/14 让出上下 padding；若主盒觉得菜名与副信息稍紧，可把行高提到 48–50 并同步 `RESULT_ROW_HEIGHT_DP` 与测试。
3. 输入框聚焦不放大：若后续设计希望输入框也轻放大，需要给命中数留 ≥ 20 设计 dp 间距或独立列宽。

## vc21 首页菜品卡文字贴焦点环修复（Worker WB）

> 依据：操作者 vc20 实测（`now-1221/n4.png`、`n4-crop-text.png`）：「30 分钟内」首卡「拔丝土豆」聚焦时文字起点 x≈77、焦点环内缘 x≈76，文字贴环；「约 30 分钟 · 难度 ★★★」贴左右边像跑出卡片。根因：`DISH_TEXT_PAD_H_DP = 2f`、`DISH_CARD_PAD_BOTTOM_DP = 3f` 都小于 FocusableCardView 焦点环内探 5 设计 dp（ring 1.5 + 暖光 3.5）。写作用域：`ui/HomeContent.kt`、`MainActivity.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；未改其它文件；未 git、未操作盒子；versionCode 未动。

### 1. 改动

| 项 | 旧 → 新（设计 dp） | 说明 |
|---|---|---|
| 菜品卡文字左右内边距 `DISH_TEXT_PAD_H_DP` | 2 → **9** | 环内探 5 + 留白 4 = 9；菜名 / 副信息不再贴环（`textPadH` 同时用于 name / sub 的 `setDesignPadding`） |
| 菜品卡底部内边距 `DISH_CARD_PAD_BOTTOM_DP`（= `DISH_CARD_BOTTOM_PAD_DP`） | 3 → **9** | 副信息文字底到卡片边界 9 → 距环内缘 4 设计 dp |
| 新增常量 | `CARD_RING_INTRUDE_DP = 5f`（= FocusableCardView.RING_INTRUDE_DP）、`CARD_TEXT_RING_GAP_DP = 4f`、`CARD_TEXT_SAFE_INSET_DP = 9f`、`DISH_TEXT_WIDTH_DP = 168.8 − 18 = 150.8` | 口径集中、可单测 |
| 卡高估算 `DISH_CARD_HEIGHT_ESTIMATE_DP` | 120 → **126** | 底内边距 +6（纵向聚焦溢出 2.52 ≤ 行 halo 3 设计 dp 仍够） |
| 长菜名 / 副信息截断 | 保持 `maxLines = 1` + `ellipsize = END`（一桌菜卡名 `maxLines = TABLE_NAME_LINES = 2` + END） | 文字可用宽 150.8：全量 374 道最长 10 字菜名（10×11 = 110）与最长副信息（≈124）都放得下不截断，超长时兜底截断在卡内不越出 |
| 卡宽 / 5 卡等宽 | 不变：`DISH_CARD_WIDTH_DP = 168.8` → 5×168.8 + 4×9 = 880 = 内容宽 | 5 张仍等宽铺满一行 |
| 一桌菜横卡 | 文字列加 `setDesignPadding(0, 0, CARD_TEXT_RING_GAP_DP = 4, 0)`（卡内边距 5 = 环内探 5、封面不被环压；文字右缘距卡边界 5+4 = 9） | 防白卡内文字贴右环；卡名 2 行 + END、副信息 1 行 + END |

### 2. 其它页面同类问题排查（非我作用域，仅回报）

- `RecipeCardView`（WA 的公共卡，分类 / 收藏 / 最近网格用）：`CARD_PAD_H_DP = 7f`、`CARD_PAD_BOTTOM_DP = 7f` → 距环内探 5 只剩 **2 设计 dp**（< 4 留白），建议 WA 调到 ≥ 9（或 `CARD_PAD_H/BOTTOM = 9`）供 WE 网格受益。
- `SearchActivity`（WD）：结果行 `RESULT_ROW_PAD_H_DP = 12f`（减 5 后留 7 ✅）、热门 chip 有 padding ✅；分类页 chips `CHIP_PAD_H_DP ≈ 11` ✅ —— 无同类问题。
- 详情页（WC）的 `TvSurfaces.card` 面板非 `FocusableCardView`（无环内探）—— 不涉及。

### 3. 测试 / 构建

- `HomeContentTest` 35 → **36 条**：新增 `dishCardTextClearsFocusRingAndLongNamesStayInsideCard`（`DISH_TEXT_PAD_H_DP == 9f`、`DISH_CARD_PAD_BOTTOM_DP == 9f`、`CARD_RING_INTRUDE_DP == FocusableCardView.RING_INTRUDE_DP == 5f`、`CARD_TEXT_RING_GAP_DP == 4f`、两者 ≥ 5+4；`DISH_TEXT_WIDTH_DP == 150.8` 且 5×168.8+4×9 = 880；全量 374 道菜名 / 副信息宽 ≤ 150.8；来源断言：菜品卡 `maxLines = 1 + ellipsize END` ≥2 处、`textPadH = HomeContent.DISH_TEXT_PAD_H_DP`、底部 `DISH_CARD_PAD_BOTTOM_DP`、一桌菜文字列 `setDesignPadding(0f, 0f, HomeContent.CARD_TEXT_RING_GAP_DP, 0f)`、一桌菜 `TABLE_NAME_LINES + END`、`TABLE_CARD_PAD_DP 5 ≥ 5`、`5 + 4 ≥ 9`）；同步 `dishRowClipHandedToPageScrollSoFirstCardIsNeverCut` 的内边距断言（2 → 9 / 底部 9）。
- 离线 `:app:testDebugUnitTest --tests 'com.yexingyu.howtocook.tv.ui.HomeContentTest'` → **36 条全绿**；全量 `:app:testDebugUnitTest` → **32 个测试类 311 条全绿（0 failures / 0 errors）**（`HomeContentTest` 36、`UiComplianceTest` 18）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 17:41:50 起含本次改动；`build-logs/wb-vc21.log`、`build-logs/wb-vc21-test-summary.txt`）。

### 4. 主盒截图点（协调者执行）

1. 首页「30 分钟内」首列（拔丝土豆）/ 中间列（炒滑蛋）/ 末列（炒土豆和胡萝卜蒸菜）聚焦：文字起点 x 应从 ~77 退到卡内 9 设计 dp（≈ x 80+18=98px 起），菜名与「约 X 分钟 · 难度 ★★★」四周都不贴焦点环，副信息右缘距环 ≥4 设计 dp、底部距环 ≥4 设计 dp。
2. 一桌菜 3 张白卡聚焦（尤其第 3 张「换一桌」旁）：文字不贴右环。
3. 长菜名卡（如「空气炸锅脆皮现腌炸鸡」「烤箱版巴斯克芝士蛋糕」）：单行完整不越出卡。

---

## v0.5.1 vc21b · Worker WD 搜索（全站取消焦点放大：去掉放大 halo，恢复正常边距）

> 依据：操作者指示「全站取消焦点放大（focusedScale 全 1.0），删掉为 1.04 放大加的额外 halo padding / 负 margin / 平移补丁，布局回到正常边距」（WA 把 `TvRadii.FOCUS_SCALE` → 1.0）。写作用域：`SearchActivity.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子；versionCode 保持 v17。

### 1. SearchActivity 变更
- 删除 `RESULT_SIDE_PAD_DP = 20f` 放大 halo：`resultsScroll` 改 `setDesignPadding(2f, RESULT_TOP_PAD_DP=2f, 2f, RESULT_BOTTOM_GAP_DP=31f)`（左右 2 设计 dp normal，行与页面 40 设计 dp 安全边距对齐）；保留 `clipChildren=true` + `clipToPadding=false` + 外层 `ResultClipLayout` 显式 clipRect 裁剪。
- `FOCUS_SCROLL_MARGIN_DP` 6 → **4 设计 dp**（无 1.04 溢出后行底距键盘 dock 顶 ≥ 4 即够）；`ensureResultRowVisible` 逻辑不变（计入 paddingTop，夹在 `[0, paddingTop + column.height + paddingBottom − height]`）。
- 保留 `resultRow` 内边距 `RESULT_ROW_PAD_H_DP = 12f / RESULT_ROW_PAD_V_DP = 6f`、行高 46、文本块 18/14、`ResultClipLayout` 外层裁剪、`INPUT_FOCUS_SCALE = 1f`（输入框不缩放，命中数完整）。
- 同步删除/停用放大相关注释与补丁：热门 chip 行缩放 halo `HOT_ROW_INSET_DP` 20→**0f**（不再内缩 4 设计 dp）；键盘键 / 热门词 / 结果行 `installFocusScale(TvRadii.FOCUS_SCALE)` 与 `focusedScale = TvRadii.FOCUS_SCALE` 保留引用 WA 常量（WA 已把 `FOCUS_SCALE` 改为 1.0f → 自动不缩放）；SearchActivity 无自写 1.04/1.03/1.05 缩放。

### 2. 测试 / 构建
- `SearchLogicTest` 27 条全绿：`searchPageFollowsV051LightDesign` 改为断言 `setDesignPadding(2f, RESULT_TOP_PAD_DP, 2f, RESULT_BOTTOM_GAP_DP)`；`searchFocusedResultRowIsNeverClippedByBottomPadding` 改为：无 `RESULT_SIDE_PAD_DP`、左右 2 设计 dp、与 40 设计 dp 安全边距对齐、`FOCUS_SCROLL_MARGIN_DP = 4f`（≥4）、ensure 坐标 / 滚动范围 / clamp、不自写 1.04/1.03/1.05 缩放；`searchResultAreaUsesOuterClipContainer` 同步正常 2dp 边距与 margin 4；`searchRowPaddingAndInputFocusScaleAvoidClipping`（行 padding 12/6、行高 46 容纳、`INPUT_FOCUS_SCALE = 1f`、命中数完整）保持通过。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=27 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`）。
- 离线全量 `:app:testDebugUnitTest` → 32 套件 / **313 条 / 1 失败**，唯一失败为 WA 的 `UiComplianceTest.searchResultAreaClipIsolatedFromKeyboard`（仍断言 `RESULT_SIDE_PAD_DP in 16f..24f` 与 `setDesignPadding(RESULT_SIDE_PAD_DP, …)`，属 vc20 halo 旧口径；需 WA 同步为本轮正常边距 `setDesignPadding(2f, RESULT_TOP_PAD_DP, 2f, RESULT_BOTTOM_GAP_DP)`）；`SearchLogicTest` 27 条全绿。合并日志 `build-logs\wd-vc21b.log`。

### 3. 遗留
1. 需 WA 同步 `UiComplianceTest.searchResultAreaClipIsolatedFromKeyboard` 第 186–189 行：去掉 `RESULT_SIDE_PAD_DP` 16..24 断言，改断言 `setDesignPadding(2f, RESULT_TOP_PAD_DP, 2f, RESULT_BOTTOM_GAP_DP)`（本文件属 WA）。
2. 未操作盒子 / 未截图：主盒复验取消放大后搜索页（焦点行仅 3px 橙环、行正常边距、行左右缘与输入框/页面 40 设计 dp 对齐、缩略图圆角与焦点环留白仍 7 设计 dp、命中 N 道完整、滚动 ensure 仍完整）。
3. `HOT_ROW_INSET_DP` 保留常量为 0f 便于日后调整；如需彻底删除可连同 `setDesignPadding(HOT_ROW_INSET_DP, 0f, HOT_ROW_INSET_DP, 0f)` 一并移除。

---

## vc21 · Worker WC：详情页取消焦点放大（focusedScale = 1.0，只留 3px 橙环 + 轻底色 / 文字色）

> 依据：操作者最新指示「全站取消焦点放大，焦点只留 3px 橙环 + 轻底色/描边」。改动：`DetailActivity.kt`、`DetailContentTest.kt`；未改 versionCode / 其它页面 / 数据；未 git、未操作盒子。

1. **改动**：`DetailActivity.buildSourceLink` 的焦点回调去掉 `.animate().scaleX/scaleY(if (hasFocus) 1.03f else 1f)`（及 translationZ 抬升），只保留 `v.setTextColor(color(if (hasFocus) R.color.t_1 else R.color.t_3))` + 背景状态列表（聚焦 `card_2` 轻底 + 3px `ring`/`TvRadii.ringPx()`，失焦透明），scale 恒为 1.0。
2. **排查**：Detail 域 7 个文件（DetailActivity / ui/DetailContent / ui/DetailSections / ui/DetailSourceDialog / ui/DetailTipPicker / ui/FocusableScrollView / ui/StepSpans）grep `.scaleX|.scaleY|installFocusScale|focusedScale|FOCUS_SCALE|1.02–1.06f|负 margin/halo 补偿` → 全部 0 命中；上轮改动保持不动（stepsAnchor 锚点、视口 overlay 焦点环 `overlayFocusRing` + `card_2` 淡底、overlay 细滚动条、无小技巧行、左栏底 ↓ 停住、焦点链/提示条）。
3. **用例（`DetailContentTest` 35 → 36 条）**：新增 `detailHasNoFocusScaleAnimation`（7 文件无 scale 动画/放大 API/1.02–1.06 字面量/负 margin 补偿；buildSourceLink 保留颜色 + 背景焦点态 + ring 环、无 `.animate()`；并回归断言 stepsAnchor / overlayFocusRing / overlay 滚动条 / 左栏底 ↓ 停住 / 无 tip 行仍在）。
4. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=36 failures=0 errors=0 skipped=0**（`build-logs\wc-vc21b-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 36,423,721 B，sha256 `ee65d616af7d7e1e835ffb312e25cc77b2520725d3022cf9647d483b53167dca`）；合并日志 `build-logs\wc-vc21b.log`。期间并行 worker 的 Gradle 构建多次造成 `app/build` 删除冲突与 UiComplianceTest 中间态编译失败，待其落盘后重跑通过。
5. **遗留**：详情页其它可聚焦控件（`加入今晚菜单` / `收藏` 走 `Widgets.primaryPill/ghostPill`、来源弹层「关闭」走 `Widgets.ghostPill`）的放大由 WA 统一在 Widgets/TvRadii 去掉（不在本 worker 写作用域）；主盒复验：详情各控件聚焦不再放大、只有 3px 橙环 + 轻底色 + 文字色变化。

---

## vc21b（Worker WA）：全站取消焦点放大，只保留 3px 焦点环

> 操作者：「真的处理不好就别做选中放大了，挂个边框就好了。」写作用域：ui/TvSurfaces.kt、ui/FocusableCardView.kt、ui/Ui.kt、ui/RecipeCardView.kt、ui/Widgets.kt、ui/TopNavBar.kt、ui/TvActivity.kt（注释）、	est/.../ui/UiComplianceTest.kt、	est/.../ui/CardFocusVisualTest.kt（仅 1.04→1.0 断言）；未改 versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

- **常量**：TvRadii.FOCUS_SCALE 1.04 → **1.0f**；FocusableCardView.FOCUS_SCALE 1.04 → **1.0f**；FocusableRowView 默认 ocusedScale = 1.0f。
- **FocusableCardView**：构造 ocusedScale: Float = 1.0f（@Suppress("UNUSED_PARAMETER") 保留参数仅为调用方源码兼容，传任何值都不会放大）；焦点回调去掉 .animate().scaleX/scaleY，改为 scaleX/scaleY = 1f + 	ranslationZ(2f) 轻抬 + invalidate() + onFocusChanged；焦点环绘制不变（3px ring + 20% 暖光外发光，RING_INTRUDE_DP 仍 5）；KDoc 同步。
- **Ui.kt installFocusScale**：签名保留 un View.installFocusScale(focusedScale: Float = 1.0f, onChanged: ((Boolean) -> Unit)? = null)，ocusedScale 被忽略 / 强制 scaleX = scaleY = 1f，不再 .animate()；只保留 onChanged 回调 + 	ranslationZ 轻抬。
- **RecipeCardView**：ocusedScale = 1.0f。**Widgets / TopNavBar**：installFocusScale(TvRadii.FOCUS_SCALE) 自动变 1.0（焦点环 3px ring / card_2 底色不变，KDoc 去掉「1.04 轻放大」）。**TvActivity** 注释同步。
- **测试**：UiComplianceTest 改 TvRadii.FOCUS_SCALE == 1.0f、FocusableCardView.FOCUS_SCALE == 1.0f、默认 ocusedScale = 1.0f、RecipeCardView focusedScale = 1.0f；新增公共层 6 文件无 .animate( / scaleX(if (hasFocus) / ocusedScale > 1 / 1.0x 系数断言，并对**全站 main 源码**（含各 Activity）扫描 .animate().scale、scaleX(if (hasFocus)、ocusedScale > 1 必须为空；搜索裁剪断言兼容 WD vc21 去掉左右 halo（无 RESULT_SIDE_PAD_DP 时断言 setDesignPadding(2f, RESULT_TOP_PAD_DP, 2f, RESULT_BOTTOM_GAP_DP)）。CardFocusVisualTest 仅同步 1.04→1.0 的两条断言 + 溢出=0 计算。
- **验证**：离线 :app:testDebugUnitTest 全量 **313 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 18 条、CardFocusVisualTest 3 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 36,423,721 bytes @ 2026-12-21 18:01:38）；日志 uild-logs\wa-vc21b.log。
---

## vc21 追加（Worker WA）：RecipeCardView 文字内边距 ≥9 设计 dp + 搜索裁剪断言同步 vc21b

- ui/RecipeCardView.kt：CARD_PAD_H_DP 7 → **9**、CARD_PAD_BOTTOM_DP 7 → **9**（= 焦点环 + 暖光内探 RING_INTRUDE_DP 5 + 留白 4，网格卡文字左右 / 底部不贴环）；CARD_PAD_TOP_DP 保持 6（封面上方无文字，≥ 内探 5）；KDoc 同步。onMeasure 按 measured - paddingLeft - paddingRight 自动重算封面高，16:9 不变。
- 	est/.../UiComplianceTest.kt：
  - 卡片内边距断言改为「四周 ≥ 6 且全部 > 内探 5」+ 新增「左右 / 底部 ≥ 9 设计 dp（= 5 + 4 留白）」。
  - searchResultAreaClipIsolatedFromKeyboard 改为 vc21b 口径：setDesignPadding(2f, RESULT_TOP_PAD_DP, 2f, RESULT_BOTTOM_GAP_DP)（左右 2 设计 dp 正常边距）、ssertFalse 不再有 RESULT_SIDE_PAD_DP（20 设计 dp 放大 halo 已删）、FOCUS_SCROLL_MARGIN_DP = 4f、HOT_ROW_INSET_DP = 0f。
- 验证：离线 :app:testDebugUnitTest 全量 **313 条 / 32 套件 / 0 失败 / 0 错误**；:app:assembleDebug **BUILD SUCCESSFUL**（APK 36,543,899 bytes @ 2026-12-21 18:04:53）；日志 uild-logs\wa-vc21c.log。
## vc21b 全站取消焦点放大 · WB 首页清理（去 halo/负 margin、菜品卡正常内边距 12/底 9、focusOverflow=0）

> 依据：协调者转达操作者指示「全站取消焦点放大（focusedScale 全 1.0），焦点只留 3px 橙环；删掉为容纳 1.04 放大加的 halo padding / 负 margin / 平移补丁」。WA 已落：`TvRadii.FOCUS_SCALE = 1.0`、`FocusableCardView` 默认 1.0（无 scale 动画、只 translationZ + 环）、`installFocusScale` 去 scale。写作用域：`ui/HomeContent.kt`、`MainActivity.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；未改其它文件；未 git、未操作盒子；versionCode 未动。

### 1. 改动

| 项 | vc21 → vc21b |
|---|---|
| 内容行 hsv | 已是 `setPadding(0, rowPadV, 0, rowPadV)`（vc19 起已无左右 halo / 负 margin）；常量 `DISH_ROW_HALO_PAD_DP` → **`DISH_ROW_PAD_V_DP = 3f`**（正常上下留白），局部变量 `haloV` → `rowPadV`；**删掉 `DISH_ROW_CLIP_LEFT_DP`**（halo 时代遗留）；MainActivity/HomeContent 无任何 `DISH_ROW_HALO*` / `haloH` / `haloV` 残留 |
| 菜品卡文字左右内边距 `DISH_TEXT_PAD_H_DP` | 9 → **12**（正常内边距；环内探 5 后仍留 7 ≥ 4） |
| 菜品卡底部内边距 `DISH_CARD_PAD_BOTTOM_DP` | 9（≥ 8 保持） |
| 文字可用宽 `DISH_TEXT_WIDTH_DP` | 150.8 → **144.8**（= 168.8 − 12×2）；5 卡仍等宽铺满 880（卡宽 168.8 / 间距 9 不变）；全量 374 道最长 10 字菜名 ≈110、最长副信息 ≈124 仍在 144.8 内单行完整，超长由 `maxLines=1 + ellipsize END` 兜底截断 |
| 卡高估算 `DISH_CARD_HEIGHT_ESTIMATE_DP` | 126（底内边距 9 不变） |
| `focusOverflowDp` | 保留函数，但 `TvRadii.FOCUS_SCALE = 1.0` → **恒 0**；`FOCUS_SCALE_MAX = TvRadii.FOCUS_SCALE = 1.0` → `focusedVisualRect` 不再外扩（等于纯布局矩形），`ensureFocusedVisible` 安全带走纯布局 rect；卡片 `focusedScale = TvRadii.FOCUS_SCALE`（= 1.0）自动不放大，无 1.04 硬编码残留 |
| 一桌菜横卡 / 小技巧行 | 无 scale 补偿：桌菜卡 5 设计 dp 内边距 + 文字列 paddingEnd 4（正常留白）、小技巧 `focusedScale = 1.0f`；`clipChildren=false + clipToPadding=false` 仅保留给 Hero 右出血用 |

### 2. 测试 / 构建

- `HomeContentTest` **36 条全绿**：`dishRowClipHandedToPageScrollSoFirstCardIsNeverCut` 重写为 vc21b 口径（`TvRadii.FOCUS_SCALE == 1.0`；`focusOverflowDp` 横/纵 = 0；首列 visual left = 40、末列 visual right = 920 都在 0..960；`DISH_ROW_PAD_V_DP = 3`；`DISH_TEXT_PAD_H_DP = 12`、底 9；源码断言：无 `DISH_ROW_HALO*` / `haloH` / `haloV`、无负 margin、hsv `clipToPadding=false + clipChildren=false + setPadding(0, rowPadV, 0, rowPadV)`、`rowPadV = dp(DISH_ROW_PAD_V_DP)`、`focusedVisualRect` 走 `focusOverflowDp` + `FOCUS_SCALE_MAX`、MainActivity 无 `1.04` 硬编码）；`dishCardTextClearsFocusRingAndLongNamesStayInsideCard` 更新（12 / 9 / 144.8 / 距环内缘 ≥ 4 / 374 道宽断言）；`focusedVisualRectIncludesScaleAndSafeBandClearsHintBar` 与 `tableAndHeroFocusOverflowStaysWithinScreen` 外扩由 2.46 改为 **0**（needScroll = 1139 − (498 − 52) = 693）。
- 期间遇到并发构建撞车（其它 worker 同时 build 导致 `MiscScreensTest` 瞬时 unresolved / test classes 被清），安静窗口重试后恢复正常，非代码问题。
- 离线 `:app:testDebugUnitTest --tests HomeContentTest` → 36 条全绿；全量 `:app:testDebugUnitTest` → **32 个测试类 313 条全绿（0 failures / 0 errors）**（`HomeContentTest` 36、`UiComplianceTest` 18）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 18:04:53；`build-logs/wb-vc21b.log`、`build-logs/wb-vc21b-test-summary.txt`）。

### 3. 主盒复验点（协调者执行）

1. 首页任何聚焦位置（Hero 按钮 / 一桌菜卡 / 内容行菜品卡 / 药丸 / 小技巧行 / 顶栏）：只出现 3px 橙环 + 轻底色，**不再放大**（卡尺寸与未聚焦一致，首列「拔丝土豆」左缘 = 40 设计 dp 与标题对齐、无裁切）。
2. 「30 分钟内」首列 / 中间 / 末列聚焦：文字（菜名 + 约 X 分钟 · 难度）距卡片左右各 12 设计 dp、距底 9 设计 dp，不再贴环、不越出卡；5 张卡仍等宽铺满一行。
3. 一桌菜 3 张白卡聚焦：文字距右环 ≥ 4 设计 dp。
4. 长菜名卡（空气炸锅脆皮现腌炸鸡 / 烤箱版巴斯克芝士蛋糕）单行完整。

---

## v0.5.1 vc21c · Worker WD 搜索（键盘 ↑ 改回逐行上移，仅顶行进结果）

> 依据：操作者反馈（键盘出现后字母区按 ↑ 直接跳到结果列表打断输入，不接受 vc18「任意键 ↑ 优先到第一条结果」）。写作用域：`SearchActivity.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子；versionCode 保持 21。

### 1. SearchActivity 变更
- `handleKeyNav` 的 `KEYCODE_DPAD_UP`：改回 `val up = QwertyKeyboard.upTarget(key); if (up != null) focusKey(up) else focusContentTopFromKeyboard()`：
  - 键盘内逐行上移（第 3 行 → 第 2 行 → 第 1 行；`S ↑ → W`、`Z ↑ → A`）；
  - 只有焦点在第一行（QWERTYUIOP，`upTarget == null`）再按 ↑ 才 `focusContentTopFromKeyboard()`（有命中 → 第一条结果；空输入 → 热门词；无匹配 → 输入框，落点不变）；
  - 其它方向 / OK / 删除 / 清空不变；结果列表 ↑ 回输入框、输入框 ↑ 回顶栏「搜索」tab、输入框 ↓ 回键盘、结果/热门末行 ↓ 回键盘等既有路径保持。
- 同步 KDoc（顶部方向键说明与 `focusContentTopFromKeyboard` 注释）。

### 2. 测试 / 构建
- `SearchLogicTest` 27 条全绿：`searchDirectionalReachabilityMatchesVc18` → `searchKeyboardUpMovesWithinRowsThenReachesResults`：
  - 纯函数：`S ↑ → W`、`Z ↑ → A`；第一行 QWERTYUIOP 的 `upTarget` 全为 null（才进内容区）；
  - 源码：UP 分支先 `val up = QwertyKeyboard.upTarget(key)`，`if (up != null) focusKey(up)`，`else { focusContentTopFromKeyboard() }`（upTarget 在 fallback 之前，不再无条件跳结果）；
  - `focusContentTopFromKeyboard` 落点（有命中 → firstFocusableIn(resultsColumn) 第一条结果；空态 → 热门；无 → focusInputDisplay）与输入框 ↓→键盘 / ↑→顶栏、结果末行 ↓→键盘、首行 ↑→输入框保持断言。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=27 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`）。
- 离线全量 `:app:testDebugUnitTest` → **32 套件 / 313 条 / 0 failures / 0 errors / 0 skipped**（`UiComplianceTest` 18 条同步后全绿）；合并日志 `build-logs\wd-vc21c.log`。

### 3. 遗留
1. 未操作盒子 / 未截图：主盒复验「输入 x 后连按 ↑：键盘内 S→W、Z→A 逐行上移 → 第一行再 ↑ 到第一条结果」轨迹（由协调者做）。
2. `searchKeyboardUpMovesWithinRowsThenReachesResults` 为源码级 + 纯函数护栏，未做 UI 渲染测试（同全项目惯例）。

---

## v0.5.1 vc22 · Worker WD 搜索（初始焦点落顶栏「搜索」tab + 切页防堆栈）

> 依据：audit-1223 证据 `01-nav-search.png` + 派单两条。写作用域：`SearchActivity.kt`、`logic/SearchQueries.kt`、`test/.../logic/SearchLogicTest.kt`；未改其它文件、未 git、未操作盒子；versionCode 保持 21。

### 1. 初始焦点：顶栏当前「搜索」tab（不再落键盘 Q）
- `SearchInitialFocus` 新增 `NAV_TAB`（`INPUT` / `KEYBOARD` 仅作无顶栏兜底）；`SearchHintPolicy.initialFocus(hasPrefill, hasHits)` 一律返回 `NAV_TAB`（顶栏停留切换 / 深链 `q=` / 建议 任何入口一致）。
- `attachTopNav(..., autoFocusCurrentTab = true)`（TopNavBar 自动聚焦当前 tab，聚焦当前 tab 不触发停留切换）；`applyInitialFocus` 的 `NAV_TAB` 分支：`topNav?.focusTab(TopNavTab.SEARCH)` → 缺失时兜底 `inputDisplay.requestFocus()` → 最后才 `focusKeyboard()`（不自动聚焦键盘字母区）。
- 路径：进入搜索焦点在「搜索」tab → `↓` → 输入框（顶栏 tab/齿轮 `nextFocusDownId = inputDisplay.id`）→ `↓` → 键盘（输入框 DOWN → `focusKeyboard()`）；热门词建议点击后落第一条结果、兜底输入框（不再 `focusKeyboard()`）；深链 `q=` 只填词不抢焦点；vc21c 键盘内 ↑ 逐行上移（`S↑→W`、`Z↑→A`、第一行再 ↑ 到结果）完全保留。
- `SearchHintPolicy.hints(NAV)` = `↓ 进输入框 · 方向键 停留切换 · BACK 返回`。

### 2. 切页防堆栈
- `onNavTabSelected` 的推荐 / 分类 / 收藏 / 最近分支全部走新 `openNavTab(intent)`：
  `intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)` → `startActivity(intent)` → `finish()`；`RECOMMEND` 仍带 `MainActivity.EXTRA_FOCUS_NAV_TAB = true`；`SEARCH -> Unit`。从搜索页 BACK 直接回 MainActivity，不压 Collection / Catalog 堆栈。

### 3. 测试 / 构建
- `SearchLogicTest` 27 → **28 条全绿**：`searchDefaultFocusLandsOnKeyboardOrInputNeverBack` → `searchInitialFocusLandsOnCurrentNavTabThenDownToInputAndKeyboard`（纯函数 4 组预填组合一律 `NAV_TAB`；`autoFocusCurrentTab = true`；NAV_TAB 分支先 focusTab → 兜底输入框 → 最后键盘且不直接 firstKeyView；顶栏 ↓ → 输入框；输入框 ↓ → 键盘；建议点击落第一条结果 / 输入框且不聚焦键盘；返回 ↓ 键盘保持）；新增 `searchNavTabSwitchClearsStackAndFinishes`（四分支走 openNavTab、`CLEAR_TOP or SINGLE_TOP`、`startActivity(intent)`、`finish()`）；`searchHintBarFollowsFocusTarget` NAV 文案更新为 `↓ 进输入框 · 方向键 停留切换 · BACK 返回`；`searchPageAttachesTopNavBarAndKeepsFocusChain` 同步分支与 autoFocus / 默认焦点断言；`searchKeyboardUpMovesWithinRowsThenReachesResults`（S↑→W / Z↑→A / 第一行才进结果）保留。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=28 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`）。
- 离线全量 `:app:testDebugUnitTest` → **32 套件 / 315 条 / 0 failures / 0 errors / 0 skipped**；合并日志 `build-logs\wd-vc22.log`。

### 4. 遗留
1. 未操作盒子 / 未截图：主盒复验进入搜索焦点在顶栏「搜索」tab（环在 tab、提示条 `↓ 进输入框 · 方向键 停留切换 · BACK 返回`）→ ↓ 输入框 → ↓ 键盘（首键 Q）；输入 x 后连按 ↑ 键盘内逐行到顶行再到第一条结果；顶栏停留切到分类/收藏/最近/推荐后 BACK 直接回 MainActivity。
2. 其它页面切页防堆栈（Catalog/Collection/Detail 等返回栈）不在本轮搜索作用域，如需统一请协调者在各页同步 `CLEAR_TOP | SINGLE_TOP + finish()`。

---

## vc22（Worker WA）：顶栏 dwell 500ms + 真实用户按键门控 + 防堆栈 switchTab + 齿轮回上一页

> 依据：udit-1223 三项修复（顶栏停留切换误触发 / 程序设焦触发 dwell / Activity 堆栈）。写作用域：ui/TopNavBar.kt、ui/TvActivity.kt、	est/.../ui/UiComplianceTest.kt、MiscScreensTest.kt（仅 1 行过时断言 250L→500L）；未改其它 Activity / versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

- **去抖加长 + 重置**：TopNavBar.TAB_DWELL_MS 250 → **500L**（450–600 区间）；新增 onKeyDown(event)（任何 ACTION_DOWN → cancelAllDwell()，方向键 ACTION_DOWN 另刷新 lastUserKeyAt）、cancelAllDwell()；TvActivity.dispatchKeyEvent 先调 TopNavBar.onKeyDown(event)，TvActivity.onPause() 调 TopNavBar.cancelAllDwell()；ttach 时在 root 注册 ViewTreeObserver.OnGlobalFocusChangeListener —— 焦点离开顶栏（!isOwnFocus(newFocus)）立即 cancelDwell()（离窗摘监听）；tab 失焦仍 if (pendingDwellTab == tab) cancelDwell()。快速扫过只可能触发最后停留的 tab。
- **程序设焦 / 初始聚焦不触发**：新增 USER_KEY_WINDOW_MS = 800L、lastUserKeyAt、isDirectionKey(keyCode)（DPAD 四向）、hasRecentUserKey(now)；scheduleDwell 在 	ab == currentTab 判定后立即 if (!hasRecentUserKey()) return 才 postDelayed(dwellRunnable, TAB_DWELL_MS)；ireDwell 触发前再查一次窗口；TopNavBar.dispatchKeyEvent 也调 onKeyDown(event)（非 TvActivity 宿主同样生效）。currentTab == null（设置页）仍 5 tab 无选中、不自动聚焦任何 tab；即使焦点落到 tab，没有真实用户方向键也不排程不触发。
- **防堆栈切页约定（给 WB/WD/WE）**：新增 TopNavBar.switchTab(activity: Activity, target: Intent) —— 	arget.addFlags(FLAG_ACTIVITY_CLEAR_TOP or FLAG_ACTIVITY_SINGLE_TOP); activity.startActivity(target); activity.finish()；各页 onSelect 里改成 TopNavBar.switchTab(this, CatalogActivity.intent(this, null))（切回「推荐」= MainActivity 也 finish 当前页），使任意 tab 页 BACK 都直接回 MainActivity；当前页 = 当前 tab 时不调（dwell 本身也不触发）。
- **齿轮**：setOnSettingsClick(null) 时默认行为改为 handleSettingsClick()：context is SettingsActivity → inish()（回上一页），否则 startActivity(SettingsActivity)。
- **测试**：UiComplianceTest 更新/新增（TAB_DWELL_MS == 500L 且在 450–600、USER_KEY_WINDOW_MS == 800L、hasRecentUserKey 在 scheduleDwell / fireDwell 双重门控、isDirectionKey DPAD 四向 + lastUserKeyAt = SystemClock.uptimeMillis()、onKeyDown → cancelAllDwell、TvActivity dispatchKeyEvent/onPause、全局焦点监听仅取消不调 onSelect、switchTab 四要素、齿轮默认 finish/进设置、null currentTab 无真实按键不触发）；MiscScreensTest 只把 TAB_DWELL_MS = 250L 过时断言改成 500L。
- **验证**：离线 :app:testDebugUnitTest 全量 **315 条 / 32 套件 / 0 失败 / 0 错误**；:app:assembleDebug **BUILD SUCCESSFUL**（APK 36,425,385 bytes @ 2026-12-23 09:40:43）；日志 uild-logs\wa-vc22.log。
- 遗留：各页 onSelect 改用 TopNavBar.switchTab(this, …) 需 WB/WD/WE 在 MainActivity/Catalog/Collection/Search/Settings 里替换（本轮未动其文件）。
---

## vc23（Worker WA）：顶栏标语「书卷小楷」样式 C（ZCOOL XiaoWei）

> 操作者选定配色 C（	agline-mockups/C-书卷小楷.png）。写作用域：ui/TopNavBar.kt、
es/values/colors.xml、	est/.../ui/UiComplianceTest.kt；字体与 OFL 由操作者放入 ssets/fonts/（未改 / 未另拷）；未改 versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

- **字体**：新增 private object TaglineFont（@Volatile cached: Typeface?）—— 运行时 Typeface.createFromAsset(context.assets, TopNavBar.TAGLINE_FONT_ASSET)（onts/ZCOOLXiaoWei-Regular.ttf）只解析一次并缓存；失败回退默认字重不崩；不依赖系统字体、不用 emoji；只在标语 TextView 上应用。
- **位置**：TopNavBar.init 在 	absRow 之后插入 [View weight=1] → 标语组 → [View weight=1] → 时钟（原单 spacer 替换为夹心 spacer），标语在 5 tab 与右侧（时钟/离线/齿轮）之间剩余空间居中（1080p 估算中心 ≈ x1143，样张 1156，不重叠不挤；小屏按 UiScale 等比）。所有使用 TopNavBar 的页面自动一致显示。
- **样式**：文案 今天好好吃饭了吗；TAGLINE_SP = 13.5f（27px@1080p，走 context.textView + UiScale）；TAGLINE_LETTER_SPACING = 0.185f；颜色 token 	agline_text #644830；字两侧 ● 2dp → 细线 23×1dp（tagline_line #998F735A） → 9dp → 文字 → 9dp → 细线 → 2dp → ●，圆点 	agline_dot #C46A2E 3 设计 dp（6px）。
- **非焦点装饰**：标语组与文字 isFocusable=false、isClickable=false、importantForAccessibility = NO，不装 installFocusScale、不 
equestFocus；maxLines=1 + Ellipsize END（极窄可截断不压字）；不改变顶栏高度（CONTENT_TOP_DP 52）与其它控件位置。
- **测试（UiComplianceTest 新增 	opNavTaglineMatchesStyleC，19 条）**：token 值（#644830 / #998F735A / #C46A2E）、字体资产存在且 assets 下只有 1 份 ttf + OFL 文件、createFromAsset(context.assets, TopNavBar.TAGLINE_FONT_ASSET)、TaglineFont 缓存、不依赖系统字体名、文案纯中文、字号/字距/细线长粗/间距/圆点常量、字号走 context.textView(TAGLINE_TEXT, TAGLINE_SP, …)、颜色走 token、源码顺序 tabsRow → 标语 → 时钟且两侧各一个 (0,1,1f) spacer、uildTagline 内非焦点/无障碍 NO/无 installFocusScale/无 requestFocus/单行截断。
- **验证**：离线 :app:testDebugUnitTest 全量 **316 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 19 全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 40,529,745 bytes @ 2026-12-23 09:50:19，含 6.3MB 字体）；日志 uild-logs\wa-vc23.log。
- **主盒待验证点**：① 标语字体真的渲染成 ZCOOL XiaoWei 小楷（非系统默认字）、字距 0.185 视觉是否接近样张（可微调）；② 1080p 下「搜索」tab 右缘 — 标语 — 时钟  9:24 · 早饭时间 无重叠、标语中心 ≈ x1150–1160；③ 标语两侧细线/圆点粗细观感（2px 线、6px 点）；④ 极窄/其它分辨率不压字（必要时截断）；⑤ 无焦点环落到标语上（D-pad 只在 tab / 齿轮 / 内容间走）。
---

## vc24 · Worker WC：详情删除「来源与许可」UI 入口（动作行只剩 加入今晚菜单 / 收藏）

> 依据：操作者要求删除详情 Hero 动作行的「来源与许可 ›」链接及其焦点节点 / 按键 / 提示条；只删 UI 入口（attribution.json / 许可文本 / 菜谱数据不动）。改动：`DetailActivity.kt`、`ui/DetailContent.kt`、`ui/DetailSections.kt`（注释）、`DetailContentTest.kt`；未改 versionCode / `ui/DetailSourceDialog.kt`（文件保留、无入口）/ assets；未 git、未操作盒子。

1. **DetailActivity.kt**：删 `sourceLink` 字段、动作行第三个控件（`buildSourceLink()`）与 `buildSourceLink()` / `showSourceDialog()` 方法、`DetailSourceDialog` import、`AUX_SP` 常量、未再使用的 `Shapes` import；动作行只剩 `加入今晚菜单`（`Widgets.primaryPill`，默认焦点）+ `收藏`（`Widgets.ghostPill`）；`bindHints` 去掉 SOURCE；焦点链同步：`tonightBtn.nextFocusRightId = favBtn.id`、`favBtn.nextFocusLeftId = tonightBtn.id`、`favBtn.nextFocusRightId = favBtn.id`（行尾 → 原地停住）、两者 `nextFocusUpId = backBtn.id`、`nextFocusDownId = anchor.id`（锚点兜底 rightScroll）；上一轮全部保持（stepsAnchor、锚点按键滚 rightScroll、滚到底停住、overlayFocusRing + card_2 淡底、overlay 细滚动条、左栏底 ↓ 停住、无小技巧行、无焦点放大）。
2. **ui/DetailContent.kt**：删 `SOURCE_LINK_LABEL`、`DetailFocusArea.SOURCE` 与 `hintsFor(SOURCE)` 分支（焦点区域枚举剩 `BACK, TONIGHT, FAVORITE, INGREDIENTS, STEPS` 5 项）；`ui/DetailSections.kt` 注释同步。`ui/DetailSourceDialog.kt` 文件保留（`DetailSourceInfo` 纯数据 / 既有单测仍可用）但 `DetailActivity` 不再引用；assets 未动。
3. **用例（`DetailContentTest` 36 → 37 条）**：新增 `sourceLicenseUiEntryRemoved`（DetailContent 无 SOURCE_LINK_LABEL / DetailFocusArea.SOURCE /「查看来源与许可」/「来源与许可」，枚举 5 项且各区域提示无来源；DetailActivity 无 sourceLink / buildSourceLink / showSourceDialog / DetailSourceDialog / 入口文案；动作行只有 2 个按钮；今晚菜单 ↔ 收藏、↑ 回返回、↓ 进步骤栏；bindHints 6 调用 + 1 定义且无 SOURCE/TIP；DetailSourceDialog.kt / attribution.json / recipes.json 仍在；stepsAnchor / overlayFocusRing / 左栏底 ↓ 停住 / 无 tip 回归）；同步 `hintsFollowFocusedControl`（去掉 SOURCE、5 区域）、`stepsAnchorIsReadingFocusTargetWithoutScrollViewFocus`（去 sourceLink 断言）、`focusChainWithoutTipStopsAtStepsBottomAndSwapsColumns`（动作行只剩今晚菜单 ↔ 收藏、无 sourceLink）、`detailMatchesV050ConvergeDesign`（栏焦点环 TvRadii.ringPx 断言移到 DetailSections）、`detailHasNoFocusScaleAnimation`（去 buildSourceLink 断言，改断言 buildSourceLink/sourceLink 已删 + 栏 ring/card_2 仍在）。
4. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=37 failures=0 errors=0 skipped=0**（`build-logs\wc-vc24-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（`build-logs\wc-vc24.log`；APK 40,041,021 B，sha256 `946ad742661d635538b1a7d1bbbdca6234d922c60d99002edc91e9740c228348`；dex 核对：无 `showSourceDialog` / `buildSourceLink` / 「来源与许可 ›」文案，`DetailSourceInfo` 纯数据仍保留，`overlayFocusRing` / `stepsAnchor` 仍在）。
5. **UiComplianceTest**：grep 无 `sourceLink` / `SOURCE_LINK` / `DetailSourceDialog` / 「来源与许可」相关断言 → 预计不受影响；本轮只按要求跑 `DetailContentTest`，全量单测由协调者统一收口。
6. **遗留 / 主盒复验**：详情 Hero 动作行只显示「加入今晚菜单」「收藏」两按钮（无「来源与许可 ›」）；←→ 只在两按钮间移动（收藏 → 原地停住）；↓ 进步骤栏、↑ 回返回；底部提示条不再出现「OK 查看来源与许可」；数据文件 / attribution.json 未动。

---

## vc24 撤销 · Worker WC：详情「删除来源与许可 UI 入口」作废，已完整还原到 vc23

> 依据：协调者【撤销】消息（操作者更正「只做设置页焦点顺序修复」）。本轮把 vc24 的删除全部还原，未做其它改动。

1. **还原文件**：`DetailActivity.kt`、`ui/DetailContent.kt`、`ui/DetailSections.kt`（注释）、`DetailContentTest.kt`。
   - `DetailContent.kt`：恢复 `SOURCE_LINK_LABEL = "来源与许可 ›"`、`DetailFocusArea.SOURCE`（枚举 6 项 `BACK, TONIGHT, FAVORITE, SOURCE, INGREDIENTS, STEPS`）、`hintsFor(SOURCE)`（`OK 查看来源与许可`）。
   - `DetailActivity.kt`：恢复 `DetailSourceDialog` / `Shapes` import、`sourceLink` 字段、动作行第三控件 `buildSourceLink()` + `showSourceDialog()`、`bindHints(sourceLink, SOURCE)`、`AUX_SP` 常量、焦点链（`tonightBtn→favBtn→sourceLink`、`sourceLink←favBtn`、三者 ↑ 回返回、↓ 进步骤栏锚点 / 兜底 rightScroll）、KDoc；`buildSourceLink` 保持 vc21 的「无 scale 放大、只留文字色 + 背景焦点态（card_2 + ring 3px）」。
   - `DetailSections.kt`：恢复「来源与许可不随栏滚动，由 Hero 链接打开弹层（见 [DetailSourceDialog]）」等注释；vc20d/vc20e/vc20f/vc21 改动（stepsAnchor、overlayFocusRing + card_2 淡底、overlay 细滚动条、无小技巧行、左栏底 ↓ 停住、无焦点放大）全部保持。
   - `DetailContentTest.kt`：删除 vc24 新增的 `sourceLicenseUiEntryRemoved`；还原 `hintsFollowFocusedControl`（含 SOURCE、6 区域）、`stepsAnchorIsReadingFocusTargetWithoutScrollViewFocus`（sourceLink ↓ 锚点）、`focusChainWithoutTipStopsAtStepsBottomAndSwapsColumns`（收藏 / 来源与许可 ↓ 锚点、三者 ↑ 返回、原 KDoc）、`detailMatchesV050ConvergeDesign`（`detail` + `sections` 的 `TvRadii.ringPx()`）、`detailHasNoFocusScaleAnimation`（来源链接保留聚焦文字色 / STATE_FOCUSED / ring + ringPx / 无 `.animate()`）。测试条数回到 **36**。
2. **验证**：grep 确认 `SOURCE_LINK_LABEL` / `sourceLink` / `buildSourceLink` / `showSourceDialog` / `DetailSourceDialog` / 「来源与许可」在 DetailActivity / DetailContent / DetailSections 均恢复；离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=36 failures=0 errors=0 skipped=0**（`build-logs\wc-vc24-revert-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 40,206,176 B，sha256 `4394273d095f724efe97091c26711606d7178db91d9c4a951bee81e7d56cad6f`；dex 重新含 `showSourceDialog` / `buildSourceLink` / 「来源与许可 ›」/ `DetailSourceDialog`）；日志 `build-logs\wc-vc24-revert.log`。未改 versionCode、未 git、未操作盒子。
3. **撤销说明**：`PROGRESS.md` 上一节「vc24 删除来源与许可 UI 入口」记录保留作历史，但代码已回到 vc23 状态（来源链接 / 弹层 / 提示 / 测试全部恢复）。

---

## vc25 · Worker WC：详情删「来源与许可」UI 入口（重做）+ 东方食帖标题 / 印章

> 依据：操作者 vc25 要求（之前撤销的现重新做）。改动：`DetailActivity.kt`、`ui/DetailContent.kt`、`ui/DetailSections.kt`、`DetailContentTest.kt`；未改 versionCode / `ui/Fonts.kt`（WA 提供）/ `ui/DetailSourceDialog.kt`（保留无入口）/ assets；未 git、未操作盒子。

1. **A 删除「来源与许可」UI 入口**：同 vc24 方案重新执行——`DetailActivity` 删 `sourceLink` 字段、动作行第三控件、`buildSourceLink()` / `showSourceDialog()`、`DetailSourceDialog` / `Shapes` import、`AUX_SP`；动作行只剩 `加入今晚菜单`（`primaryPill`，默认焦点）+ `收藏`（`ghostPill`）；`bindHints` 去 SOURCE；焦点链 `tonightBtn.nextFocusRightId = favBtn.id`、`favBtn.nextFocusLeftId = tonightBtn.id`、`favBtn.nextFocusRightId = favBtn.id`（行尾停住）、两者 `↑ backBtn`、`↓ anchor`；`DetailContent` 删 `SOURCE_LINK_LABEL`、`DetailFocusArea.SOURCE`、`hintsFor(SOURCE)`（枚举 5 项）；`DetailSourceDialog.kt` 保留（`DetailSourceInfo` 纯数据 / 既有单测可用）但无入口；`attribution.json` / 许可文本 / 菜谱数据未动。
2. **B 东方食帖标题 / 印章**：
   - Hero 大菜名：`typeface = Fonts.brush(this@DetailActivity)`（MaShanZheng 毛笔体），`TITLE_SP = 29f`、`maxLines = 1` + `ellipsize = END` 保持不变；菜名与印章放进横向 `titleRow`：菜名 `weight = 1`（占满印章以外宽度，长名省略不溢出、不挤印章）。
   - 印章：`ImageView` 加载 `R.drawable.seal_shi`，`SEAL_SIZE_DP = 12f`（11–12 设计 dp 见方）、`SEAL_GAP_DP = 6f`，在菜名右侧；`isFocusable = false`、`isFocusableInTouchMode = false`、`isClickable = false`、`importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO`、`contentDescription = null`、无 id / 无按键 / 不进焦点链。
   - 两栏标题：`DetailSections.head()` 加 `typeface = Fonts.brush(context)`（「必备原料」「操作步骤 · 共 N 步」均毛笔体），`HEAD_SP = 16f` / `HEAD_ROW_HEIGHT_DP = 22f` / `headRow` 布局与右侧 `stepNoteTag`（附注）不变、不挤掉「共 N 步」。
   - 正文 / 步骤 / 原料用量保持原清晰无衬线体（`rightColumn` 步骤正文与 `ingredientRow` 均无 `Fonts.brush` / 无 `typeface =`）；橙环 / 淡底 / overlay 滚动条 / stepsAnchor / 左栏底停住 / 无小技巧行 / 无焦点放大全部保留。
3. **C 用例（`DetailContentTest` 36 → 38 条）**：新增 `sourceLicenseUiEntryRemoved`（DetailContent 无 SOURCE_LINK_LABEL / SOURCE 区域 / 查看来源与许可 / 来源与许可，枚举 5 项；DetailActivity 无 sourceLink / buildSourceLink / showSourceDialog / DetailSourceDialog / 入口文案；动作行 2 按钮 + 今晚菜单↔收藏 + ↑ 回返回 + ↓ 进步骤栏；bindHints 7 处含定义且无 SOURCE/TIP；DetailSourceDialog.kt / attribution.json / recipes.json 仍在；回归 stepsAnchor/overlayFocusRing/左栏底停住/无 tip）；新增 `easternFoodPosterBrushTitleAndSeal`（Fonts.kt 存在；Hero 菜名 `Fonts.brush(this@DetailActivity)` 且保持 29sp/单行省略/weight=1；DetailActivity 仅 1 处 brush；印章 seal_shi、尺寸 12 设计 dp、间距 >0、非聚焦/非可点/无障碍忽略/无 id/无 requestFocus/不进焦点链、在菜名右侧；DetailSections 仅 head() 1 处 brush，HEAD_SP 16 / HEAD_ROW_HEIGHT_DP 22 / stepTitle+stepNoteTag 保留；rightColumn / ingredientRow 无 brush 无 typeface；回归 stepsAnchor/overlayFocusRing/滚动条/左栏底停住/无 tip/无放大）；同步 `hintsFollowFocusedControl`（5 区域）、`stepsAnchor…`（去 sourceLink）、`focusChain…`（动作行只 tonight↔fav）、`detailMatchesV050ConvergeDesign`（ringPx 在 DetailSections）、`detailHasNoFocusScaleAnimation`（buildSourceLink/sourceLink 已删、无 .animate()）。
4. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=38 failures=0 errors=0 skipped=0**（`build-logs\wc-vc25-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**；期间并行 Gradle 曾把共享 `app-debug.apk` 写成截断文件（缺 EOCD），已删输出重打包并校验：**APK 44,087,831 B，zip 完整（entries=1460，testzip 无错），sha256 `d95aa0656caa3a0e2cfdb35d0ec940ffef1e3bb51816c36976fc1579f6fb93fb`**；dex 核对含 `seal_shi` / `Fonts`，已无 `showSourceDialog` / `buildSourceLink` / 「来源与许可 ›」文案；`res/drawable-nodpi-v4/seal_shi.png` 已打包；合并日志 `build-logs\wc-vc25.log`。
5. **遗留 / 主盒复验**：详情 Hero 只显示 加入今晚菜单 / 收藏（无来源链接），底部提示无「OK 查看来源与许可」；菜名 / 两栏标题为毛笔体（MaShanZheng），标题右侧小印章清晰不抢焦点、不参与方向键；长菜名省略不溢出；正文 / 步骤 / 原料用量保持清晰字体；橙环 / 淡底 / 滚动条 / 焦点链不变。`UiComplianceTest` 由协调者处理（本轮只跑 DetailContentTest）。

---

## vc25（Worker WA）：东方食帖公共层 —— Fonts + 宣纸底图 + 纸卡质感

> 操作者要求把 ③「东方食帖」风格做进应用（参照 qwen-image-out/variant3-xuan.png）。写作用域：新增 ui/Fonts.kt、ui/EmberBackdrop.kt、ui/TvSurfaces.kt、
es/values/colors.xml、ui/TopNavBar.kt（仅字体调用迁移）、	est/.../ui/UiComplianceTest.kt；未改 Home/Detail/Settings 等页面文件、未改 assets、未改 versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

### 1. ui/Fonts.kt（新）
- object Fonts { fun brush(context: Context): Typeface; fun tagline(context: Context): Typeface }；
  BRUSH_ASSET = "fonts/MaShanZheng-Regular.ttf"、TAGLINE_ASSET = "fonts/ZCOOLXiaoWei-Regular.ttf"；
  Typeface.createFromAsset(context.assets, assetPath) + 各自 @Volatile 缓存（双检锁 synchronized(this)）+ 
unCatching … getOrElse { Typeface.DEFAULT } 失败回退不崩。
- TopNavBar 标语字体由原 TaglineFont 改为 label.typeface = Fonts.tagline(context)（行为不变；TopNavBar.TAGLINE_FONT_ASSET 常量保留同值）。

### 2. 宣纸底图全站统一（EmberBackdrop.kt）
- 新增 PAPER_ASSET = "backdrop/bg_xuan.webp"、PAPER_ALPHA = 0.88f（0.82–0.92）；private object BackdropPaper：assets 读一次 + BitmapFactory.decodeStream + @Volatile cached/attempted → 全进程只 decode 一次（39KB webp），失败静默跳过（回退暖光底）。
- 绘制顺序：底色渐层 → **宣纸图（center-crop：按视口比例居中裁源图，不拉伸；Paint.FILTER_BITMAP_FLAG）** → 右上主光 → 左下环境光 → 暗角；draw 内零 decode / 零对象分配（src/dst Rect 复用）；不新增子 View、不拦焦点。
- colors.xml：glow_main #8CFFCC8C→#2EFFCC8C（~18%）、glow_ambient #66FFDEB4→#1FFFDEB4（~12%）下调，宣纸感更纯。

### 3. 纸卡质感（TvSurfaces.kt + colors token）
- 新 token：paper_card #F2FFFDF9（95% 白纸卡底）、paper_edge #33B08A63（20% 暖棕纸边）、paper_shadow #1F6B4A2E（12% 暖棕软阴影）、ink #2A1C12（墨色，同 t_1）。
- 新 PaperShadowDrawable（PAPER_SHADOW_SPREAD_DP = 3、PAPER_SHADOW_LAYERS = 3）：由外向内 3 层圆角矩形自卡片边界外扩 1/2/3 设计 dp，外层 alpha 更低（base/3 → base），轻柔暖棕无硬黑边。
- card() = layer(paperShadow, paper_card + 1px paper_edge)；hero() = layer(paperShadow, scene 渐变 + paper_edge, photo_glow)；	ip() = layer(paperShadow, scene 渐变 + paper_edge)；soft() = layer(paperShadow, card_1 + paper_edge)。圆角 13 不 变、焦点环 / 文字色 / 其它 token 不变；设置面板 / 搜索行 / 分类卡 / 一桌菜共用 TvSurfaces 自动纸卡化。

### 4. 测试 / 构建
- UiComplianceTest：新增 easternScrollThemeAssetsFontsAndPaperCards（素材存在、Fonts API/缓存/回退、EmberBackdrop 宣纸参数/单次 decode/center-crop/绘制顺序/无 draw 解码/缺失跳过/不加子 View、paper_* + ink token 值与 alpha 范围、TvSurfaces 纸卡与 PaperShadowDrawable/无 Color.BLACK）；同步：	opNavTaglineMatchesStyleC 字体断言改 Fonts.tagline + 无 TaglineFont + assets 仅两份 ttf（ZCOOL+马善政）；waGlobal 的 TvSurfaces 断言改 paper_card/paper_edge/paperShadow；settingsPageIsGroupedWithLoadingAndRetryStates 按 WE vc25 改 4 分组并断 panel("关于与许可") 不存在。
- 结果：离线 :app:testDebugUnitTest 全量 **321 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 20 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 44,087,831 bytes @ 2026-12-23 10:53:26，含两份字体 + 宣纸图）；日志 uild-logs\wa-vc25.log。
- 主盒待验证点：① 宣纸底图四角淡墨远山是否可见但不压文字、中部留白干净（亮度/对比）；② 纸卡软阴影观感（1–3dp 外扩是否被父容器裁剪、是否够柔和不脏）；③ 顶栏实底（bg_1 不透明）与宣纸底衔接；④ 启动首帧 decode 39KB 宣纸是否可接受；⑤ Home/Catalog/Collection/Search/Settings/Detail/Tip 七页统一观感。
## vc25 东方食帖 · WB 首页（毛笔 Hero 菜名 + 区块标题、朱砂印章 seal_shi）

> 依据：vc25「东方食帖」任务（WA 公共层新增 `ui/Fonts.kt`：`Fonts.brush(context)` 马善政毛笔 / `Fonts.tagline(context)` ZCOOL；纸卡底 TvSurfaces 统一）。写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；未改 Detail / Settings / 公共层；未 git、未操作盒子；versionCode 未动。

### 1. 改动

| 项 | 内容 |
|---|---|
| Hero 菜名 | `typeface = Fonts.brush(this@MainActivity)`（马善政毛笔；`textView("", HERO_TITLE_SP, t_1, bold = true)` 构造与原 37sp 起自适应缩号规则不变，仍不省略不截断） |
| Hero 菜名行 | 新增横向 `heroTitleRow`（`gravity = CENTER_VERTICAL`）：`heroTitle`（wrap）+ `heroSeal`（12 设计 dp 见方，`left = HERO_SEAL_GAP_DP` 12）；整行 `left.addView(heroTitleRow, top = HERO_TITLE_TOP_DP)` |
| 印章 | `ImageView`：`setImageResource(R.drawable.seal_shi)`（drawable-nodpi）、`FIT_CENTER`、`isFocusable=false`、`isFocusableInTouchMode=false`、`isClickable=false`、`importantForAccessibility=NO`、`contentDescription=null`，不进 `registerStop` / 焦点链 |
| Hero 菜名可用宽 | `HomeContent.HERO_SEAL_SIZE_DP = 12f`、`HERO_SEAL_GAP_DP = 12f`、`HERO_TITLE_WIDTH_DP = HERO_TEXT_WIDTH_DP 380 − 24 = 356`；`heroTitleSp(name, widthDesignDp = HERO_TITLE_WIDTH_DP)` 默认改 356（旧 380 仍可显式传入）；`bindHero` 用 `titleMaxWidth = maxWidth − dp(SEAL_SIZE + SEAL_GAP)` 调 `fitHeroTitle`（事实条仍按 380）→ 长标题缩号后印章仍在右侧不被挤掉；10 字长名 36.5 → 34 设计 sp（10×34 + 9×0.04×34 = 352.24 ≤ 356） |
| 区块标题改毛笔（字号不变） | `buildTableHead` 标题（「一桌菜」/「今晚菜单 · 我选的菜」）、`buildRowHead` 标题（30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥）、`renderTipRow` 标题（今日小技巧）均 `typeface = Fonts.brush(this@MainActivity)`；左侧橙色小竖条保留；正文 / 副标题 / 计数 / 副文案 / 事实条 / 简介 / 按钮 / 卡片菜名与副信息一律保持清晰字体（不毛笔） |
| 其余 | 布局、5 卡铺满、12/9 内边距、无焦点放大、焦点链、底图 / 纸卡均不动（来自公共层） |

### 2. 测试 / 构建

- `HomeContentTest` 36 → **37 条全绿**：`heroTitleFitsForAllRecipes` 更新（`HERO_SEAL_SIZE_DP = 12`、`HERO_SEAL_GAP_DP = 12`、`HERO_TITLE_WIDTH_DP = 356`；10 字长名 → 34 设计 sp，显式 380 仍 36.5；全量 374 道菜名 ≤ 356 且菜名 + 印章 + 间距 ≤ 380）；新增 `easternPosterTitlesUseBrushFontAndHeroSeal`（Fonts.brush API / 字体资源 / 回退 DEFAULT；seal_shi 资源文件存在 + 12 设计 dp ∈ 11–12；来源断言 heroTitle 与 3 处区块标题都 `typeface = Fonts.brush(this@MainActivity)`、≥4 处；印章属性全套 + 不在焦点链；heroTitleRow 横向行；`fitHeroTitle` 扣 24 设计 dp；菜品卡 / 一桌菜白卡 / 事实条 / 摘要不含 Fonts.；字号规格 37/14/16 不变）。
- 离线 `:app:testDebugUnitTest --tests HomeContentTest` → 37 条全绿；全量 `:app:testDebugUnitTest` → **32 个测试类 321 条全绿（0 failures / 0 errors）**（`HomeContentTest` 37、`UiComplianceTest` 20）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 10:53:26 含本次改动；`build-logs/wb-vc25.log`、`build-logs/wb-vc25-test-summary.txt`）。

### 3. 主盒复验点（协调者执行）

1. 首页 Hero：菜名「小龙虾 / 宫保鸡丁」等为马善政毛笔字，右侧紧跟朱砂印章 seal_shi（12 设计 dp）；「换一道」到 10 字长名（空气炸锅脆皮现腌炸鸡 / 烤箱版巴斯克芝士蛋糕）时菜名缩号、印章仍在右侧不被挤掉；印章无焦点环、方向键不会落到它。
2. 区块标题「一桌菜」「30 分钟内」「新手友好」「空气炸锅」「早餐」「汤与粥」「今日小技巧」为毛笔字；左侧橙色小竖条仍在、字号与行高与 vc21b 一致无溢出。
3. 正文（副标题「今晚搭配 · 一荤一素一汤，刚刚好」/「156 道」/ 副文案 / 事实条 / 简介 / 按钮 / 一桌菜与菜品卡菜名 / 副信息）仍是清晰黑体，不是毛笔。
4. 卡片内边距 12/9、5 卡铺满、无焦点放大等 vc21b 状态不回归。

---

## vc26 · Worker WC：详情两栏等高（#4）+ 「附加内容」标题 brush（#5）

> 依据：协调者 vc26 任务（操作者「必备原料框与操作步骤框高度不一致 → 两栏卡片等高、同一 top/bottom 对齐、内容各自内部滚动」+ 东方食帖字体细节）。改动：`DetailActivity.kt`、`ui/DetailSections.kt`、`DetailContentTest.kt`；未改 versionCode / 其它页面 / 数据；未 git、未操作盒子。

1. **A 两栏等高（#4）**：
   - `DetailActivity.buildContent`：`columns` 仍占满剩余高度（`LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)` + `topMargin = dp(SECTION_GAP_DP)`）；内部 `leftScroll` 改 `LinearLayout.LayoutParams(dp(LEFT_COLUMN_WIDTH_DP), MATCH_PARENT)`、`rightScroll` 改 `LinearLayout.LayoutParams(0, MATCH_PARENT, 1f)`、栏间距竖线同样 `MATCH_PARENT` → 左右滚动容器同一 top / 同一 bottom（不再各自 wrap_content 高低不齐）。
   - `buildColumnScroll`：`isFillViewport = false` → **`isFillViewport = true`** —— ScrollView 在内容高度 < 视口时把内层卡片（`leftCard` / `right.root`）重新 measure 到视图高度 → 短内容左卡也撑到栏底、与右卡 top/bottom 完全对齐（圆角底对齐）；内容长时保持内容高度在各自栏内滚动。
   - overlay 焦点环 `overlayFocusRing`（视口坐标）、细滚动条（`scrollbarThumb(content, viewport)` 按各自 content/viewport 比例、短栏隐藏）、`stepsAnchor` 锚点与按键、左栏底 ↓ 停住、无小技巧行、无焦点放大全部保持；`FocusableScrollView` 裁剪/视口绘制逻辑未动。
2. **B 字体（#5）**：`DetailSections.subHead(context, text, brush = false)` 增加可选 brush；「附加内容」标题传 `brush = true` 使用 `Fonts.brush`（MaShanZheng），阶段标题（`subHead(context, headingText)`）保持清晰 sans；原料名 / 用量 / 步骤正文 / 附加内容正文继续无衬线体（无 brush / 无 typeface 覆盖）。未再加额外墨迹/印章装饰（避免挤布局；Hero 已有 seal_shi 印章）。
3. **用例（`DetailContentTest` 38 → 39 条）**：新增 `columnsAreEqualHeightAndScrollIndependently`（columns weight=1 占满剩余高度；leftScroll 宽固定 + 高 MATCH_PARENT、rightScroll weight 1 + 高 MATCH_PARENT、竖线 MATCH_PARENT；不再 wrap_content 高；`isFillViewport = true` 且无 `isFillViewport = false`；左右共用 `buildColumnScroll` 各自内部滚动；`scrollbarThumb` 按各自 content/viewport 比例——视口 400 内容 800→高 200、内容 1600→高 100、内容 ≤ 视口→null；回归 overlayFocusRing / overlay 滚动条 / stepsAnchor / 左栏底停住 / 无 tip / 无放大）；`easternFoodPosterBrushTitleAndSeal` 同步（DetailSections `Fonts.brush` 2 处：head() + subHead；subHead 默认 sans、附加内容 `brush = true`、阶段标题不传 brush）。
4. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=39 failures=0 errors=0 skipped=0**（`build-logs\wc-vc26-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 43,945,186 B，zip 完整 entries=1457，sha256 `08237a805a457ab414b1138b4e1bb60980252858a4ffe7d2161933f7f60ac808`）；日志 `build-logs\wc-vc26.log`。
5. **需协调者 / WA 同步 UiComplianceTest**（本轮未改）：`UiComplianceTest.kt` 第 393–395 行仍断言旧布局串——`columns.addView(leftScroll, … dp(LEFT_COLUMN_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT)`、`columns.addView(rightScroll, … 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)`、`detail.contains("isFillViewport = false")`；现按操作者要求改为 `MATCH_PARENT` 高 + `isFillViewport = true`（两栏等高），请 WA/协调者更新为新的等高断言。
6. **主盒复验点**：详情「必备原料」与「操作步骤」两卡顶/底对齐等高（短原料栏卡片也撑到栏底）；长内容各自内部滚动、滚动条按各自内容比例、不足一屏隐藏；「附加内容」小标题毛笔体、正文仍清晰 sans；环/淡底/锚点/左栏底停住/无小技巧行/无放大不变。

---

## vc26（Worker WA）：顶栏立即切页（去 dwell）+ 字体层级 API

> 写作用域：ui/TopNavBar.kt、ui/Fonts.kt、	est/.../ui/UiComplianceTest.kt、MiscScreensTest.kt（仅 vc22 旧 dwell 断言 1 处）；未改 Home/Detail/Settings/Catalog 产品文件、未改 versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

### A) 顶栏切页去延迟（#2：焦点一进入 tab 立即切页）
- 删除 TAB_DWELL_MS 与 postDelayed(dwellRunnable, …)；新增 SWITCH_DELAY_MS = 0L（无延迟口径）。
- 焦点因真实用户方向键进入非当前 tab → scheduleSwitch（cancelSwitch() 先清 + switchInFlight / 	ab == currentTab / hasRecentUserKey() 三重门控）→ post(switchRunnable) 下一帧（≈16ms，≤1 帧 coalesce 只取最后落点）→ ireSwitch() 兜底复核（in-flight / 该 tab 仍聚焦 / 已附着窗口 / 非当前 tab / 用户按键窗口内）→ switchInFlight = true 后调 onSelect(tab)。
- 防重复：switchInFlight 置位后忽略后续残余焦点事件；任何按键 ACTION_DOWN（onKeyDown → cancelAllDwell）清 pending 并把所有顶栏 switchInFlight = false；TvActivity.onPause 仍 cancelAllDwell()；tab 失焦 / 全局焦点离开顶栏 / 离窗 cancelSwitch()。
- 保留 vc22 门控：USER_KEY_WINDOW_MS = 800、初始布局 / 
equestFocus() / ocusTab / utoFocusCurrentTab / 无障碍 / 程序设焦不触发；currentTab == null（设置页）5 tab 无选中、不自动聚焦、无真实用户按键不触发；	ab == currentTab 不触发；点击 / OK 兜底仍在；switchTab（CLEAR_TOP|SINGLE_TOP + finish）契约不变。

### B) 字体层级 API（#5）
- Fonts 新增 un card(context: Context): Typeface = tagline(context)（站酷小薇；与 tagline 同一份 @Volatile 缓存，不重复解析）；
- 新增 object Typography { fun applyBrush(tv); fun applyCard(tv); fun applyTagline(tv) }（	v.typeface = Fonts.brush/card/tagline(tv.context)）；
- Fonts KDoc 角色表：大标题 = brush（马善政毛笔）；区块标题 = brush；卡片菜名 / 副标题 / 次级标题 = card（站酷小薇）；顶栏标语 = tagline（站酷小薇）；导航标签（顶栏 tab / 时间 / 离线）、药丸按钮文字、正文 = 系统 sans（不调 Fonts）。

### 测试 / 构建
- UiComplianceTest：leftRailSwitchesOnOkOrClickOnly 重写为 vc26 立即切换断言（SWITCH_DELAY_MS == 0L、无 postDelayed( / 无 TAB_DWELL_MS、post(switchRunnable)、switchInFlight 防重复与置位顺序、三重门控 regex、fireSwitch 复核 regex、取消 / 全局焦点 / 按键 / pause）；waGlobal 同步；新增 ontRolesBrushCardTaglineAndSansFallback（Fonts.card 复用 ZCOOL 缓存、Typography helper、角色表 KDoc、TopNavBar tab / 时钟 / 离线与 Widgets 保持 sans、标语走 Fonts.tagline）；同步 WC vc26 详情改动（两栏等高 MATCH_PARENT + isFillViewport = true；subHead(context, "附加内容" 可带 brush 参数）。
- MiscScreensTest：仅把 TAB_DWELL_MS = 500L 旧断言改为「无 postDelayed / SWITCH_DELAY_MS = 0L」。
- 结果：离线 :app:testDebugUnitTest 全量 **326 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 21 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 44,179,433 bytes @ 2026-12-23 14:32:20）；日志 uild-logs\wa-vc26.log。
- 主盒待验证：① 焦点进入 tab 立即切页（无 500ms 等待）且不抖；② 快速连按左右经过多个 tab 时每页 CLEAR_TOP|SINGLE_TOP + finish 栈始终 [Main, 最新页]、BACK 直回首页；③ 设置页焦点落到 tab 无真实按键不触发、有真实方向键立即切；④ 字体角色由 WB/WC 在各页接入后观感（brush 大标题 / card 卡片字）。
## vc26 · WB 首页：快速连按 ↓ 重叠修复（裁剪链回收 + 滚动合并）+ 字体层级（卡片菜名 ZCOOL XiaoWei）

> 依据：操作者 vc25 审计 #3「首页快速连按 ↓（14 次）时菜品名与顶栏/标签文字重叠」、#5「字体层级（卡片菜名 / 一桌菜卡名用 ZCOOL XiaoWei）」。写作用域：`MainActivity.kt`、`HomeContentTest.kt`（+ PROGRESS）；未改公共层 / 其它页；未 git、未操作盒子；versionCode 未动。参考文档 `research/vc26/01-research-kuaishou-scroll.md` 尚未产出（缺失）。

### A. #3 快速连按 ↓ 重叠 —— 根因与修复

**根因（两路打架的滚动 + 一条越界绘制许可）**
1. **滚动竞争产生中间错位帧**：每次焦点变化会触发 **2 次** `ensureFocusedVisible`（全局焦点监听 + `moveFocus`），每次 `homeScroll.post{}` 一个新任务，14 次快按（~100ms）会排 ~28 个滚动任务；每个任务各自 `scrollBy(dy)`，而且**旧焦点的任务执行时会把页面滚回旧位置**；再加上 `ScrollView.requestChildFocus → scrollToDescendant` 自带一路**即时 `scrollTo`**（无安全带，直接贴边）。三路滚动互相覆盖 → 中间帧「焦点位置 ≠ 滚动位置」，焦点卡短暂越出安全带 / 与邻行错位 → 看到菜品名压到顶栏 / 区块标签上。
2. **vc18 遗留的越界绘制许可**：为 1.04 放大加的 `clipChildren=false / clipToPadding=false` 整条链（homeContent / bannerHost / tableHost / tipHost / hero 子列 / 按钮行 / 一桌菜 row / 卡片 / section / host / **hsv** / dish row）在 vc21b 取消放大后已无必要，却一直留着 —— 行内卡片与文字根本不被本行 / 本区裁剪，任何中间帧都直接画到相邻区块的标签文字上；`hsv` 更是连 40..920 都不裁（行末卡还会画到页面 40 设计 dp 边距里）。

**修复**
1. **裁剪链回收（子行不得越界绘制）**：
   - `ScrollView` → 新增私有 `HomeScrollView`（`clipChildren=true + clipToPadding=true`，视口 0..960 / 52..502，顶栏下方干净裁剪 + 顶栏 `bringToFront` 仍保持 z 最高）；
   - `homeContent`：`clipChildren=true + clipToPadding=false`（裁到整页 0..960；不按 40..920 padding 盒裁，Hero 右出血仍到屏边）；
   - `hero`：**仅此一处**保留 `clipChildren=false + clipToPadding=false`（成品图右出血）；
   - 内容行 `hsv`：`clipChildren=true + clipToPadding=false`（裁在内容盒 40..920；无放大后首卡 40..208.8、环内探都在卡内 → 不被裁）；
   - `row / section / host / tableHost / tipHost / bannerHost / 一桌菜 row / 卡片 / 文字列 / 按钮行 / 左文列 / 事实条` 全部 `clipChildren=true`；仅 `buildTableHead` / `buildRowHead` 标题行保留 `clipChildren=false`（毛笔字行盒可能略高于 19 设计 dp，避免切字；仍在 ScrollView 视口内）。全文件 `clipChildren=false` 从 22 处降到 **3 处**（Hero + 2 标题行）。
2. **滚动合并 + 禁用 ScrollView 自带跳滚**：
   - `ensureFocusedVisible` 改为**单飞合并**（`pendingEnsure`）：每帧至多 post 一次，执行时取 `currentFocus ?: v` **按当前焦点重算**（旧焦点不再把页面滚回去），真正滚动在 `applyEnsureFocusedVisible`（纵向 `homeScroll.scrollBy` + 行内 `HorizontalScrollView.scrollBy`，安全带仍 [56, 498] 设计 dp = 顶栏下 52 + 4 余量）；
   - 新增 `HomeScrollView`：`override fun requestChildFocus(child, focused)` **不调 super** → 不再有 ScrollView 自带的即时 `scrollToDescendant` 与 ensure 打架；一次按键只产生「1 个合并任务 + 1 次确定滚动」。
3. 行横滑（`hsv` 滚动）、焦点链（↑↓←→ 几何邻接 / 一桌菜动作 / Hero 回顶）、首卡贴边（40 设计 dp）、12/9 内边距、无放大均不变。

### B. #5 字体层级

| 元素 | 字体 | 说明 |
|---|---|---|
| Hero 菜名 | `Fonts.brush`（马善政毛笔，vc25 已做） | 37 设计 sp 起自适应缩号 + 印章 `seal_shi` |
| 区块标题（一桌菜 / 5 个内容行 / 今日小技巧） | `Fonts.brush`（vc25 已做） | 14 / 16 设计 sp 不变 |
| **菜品卡菜名**（内容行） | **`Fonts.card`**（ZCOOL XiaoWei，= tagline） | 11 设计 sp 不变；`maxLines=1 + ellipsize END` 截断保留（144.8 可用宽内 374 道全放得下） |
| **一桌菜卡名** | **`Fonts.card`**（ZCOOL XiaoWei） | `maxLines=2 + END` 保留 |
| 菜品卡 / 一桌菜副信息（约 X 分钟 · 难度 ★★★） | **保持 body sans** | 9 设计 sp（18px）且含数字 + ★，ZCOOL XiaoWei 小楷细笔画在 18px 可读性差 → 按任务允许项保持 sans（回报已说明） |
| Hero 事实条 / 简介 / 按钮 / 区块计数 + 副文案 / 小技巧 kicker | body sans | 不变 |
| 细腻墨迹 / 印章细节 | 未新增 | 已有 Hero 印章 seal_shi + 蒜 / 椒 / 碗 doodle 已是克制的东方食帖细节；再叠会花，按要求克制 |

（`Fonts.card(context)` = `tagline(context)`，WA vc26 已落盘，`assets/fonts/ZCOOLXiaoWei-Regular.ttf` 在位。）

### C. 测试 / 构建

- `HomeContentTest` 37 → **38 条全绿**：
  - 重写 `everyOverflowAncestorDisablesBothClipsAndLoadingViewIsCentered` → `scrollViewportClipsCleanlyUnderTopBarAndLoadingViewIsCentered`（`HomeScrollView` + clip 双 true；homeContent/bannerHost/tableHost/tipHost `clipChildren=true + clipToPadding=false`；仅 Hero 保留双 false、标题行 2 处 `clipChildren=false`；hsv/row/section/host/一桌菜 row/菜品卡 `clipChildren=true`；`clipChildren=false` 总数 == 3；loadingView 居中保留）；
  - 新增 `rapidDownScrollIsCoalescedAndScrollViewDoesNotJumpPerFocus`（`pendingEnsure` 单飞、执行取 `currentFocus ?: v`、ensure 内不直接 scrollBy、`HomeScrollView` 覆盖 `requestChildFocus` 且无 `super.requestChildFocus`、安全带 52+4=56 / 498）；
  - `dishRowClipHandedToPageScrollSoFirstCardIsNeverCut`、`tableAndHeroFocusOverflowStaysWithinScreen` 同步 hsv/row/homeContent/tableHost 的 `clipChildren=true`；
  - `easternPosterTitlesUseBrushFontAndHeroSeal` 更新字体层级：菜品卡 / 一桌菜卡名 `Fonts.card` 各 1 处、绝不 `Fonts.brush`；副信息 / 事实条 / 摘要无字体定制；`Fonts.card = tagline`（ZCOOL）；
  - `focusedVisualRectIncludesScaleAndSafeBandClearsHintBar` 适配拆分后的 `ensureFocusedVisible`（`return` 而非 `return@post`）。
- 离线 `:app:testDebugUnitTest --tests HomeContentTest` → **38 条全绿**；全量 `:app:testDebugUnitTest` → **32 个测试类 326 条全绿（0 failures / 0 errors）**（`HomeContentTest` 38、`UiComplianceTest` 21）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 14:32:20 起含本次改动；`build-logs/wb-vc26.log`、`build-logs/wb-vc26-test-summary.txt`）。

### D. 主盒复验点（协调者执行） / 转 WA 参考

1. **#3**：冷启动首页后 `adb shell input keyevent 20` ×14（~100ms 间隔）截图：应无菜品名压顶栏 / 压区块标签，滚动位置与焦点一致（焦点卡完整落在顶栏下 4 设计 dp 内、提示条上 4 设计 dp 内），无上下抖；再 ↑ ×14 回 Hero 两按钮并整块 Hero 回顶。
2. **#5**：30 分钟内首列「拔丝土豆」菜名为 ZCOOL XiaoWei（小楷衬线感），副信息「约 30 分钟 · 难度 ★★★」仍清晰 sans；一桌菜 3 张白卡菜名 ZCOOL；Hero / 区块标题仍毛笔；方向键 / 焦点环 / 长名截断（空气炸锅脆皮现腌炸鸡）不回归。
3. **转 WA 参考**：`FocusableCardView` 聚焦时仍设 `translationZ = 2f`（vc21 取消放大后已无 z 抬升必要）；若主盒快按仍见任何 Z 层绘制异常/阴影鬼影，建议 WA 把 `translationZ` 固定 0f（现改成 `tv_surfaces` 纸卡 drawable 后也不依赖 Z）。此外 `ClipToPadding` 相关：全局 `FocusableScrollView` 默认 `clipChildren=false/clipToPadding=false` 是其它页的（WD 已在搜索页单独收窄），本页已用独立 `HomeScrollView`。

## vc26 追加（WB）：HomeScrollView 显式视口 clipRect 兜底（源审线索 / research 01 §0.3 · §2.3-1）

- 依据：协调者转来 `recon-code 02-code-audit.md` 线索与 `research/vc26/01-research-kuaishou-scroll.md`（已产出，前一轮缺失）：快手裁剪分层 + 我们 vc20e 已自证「`clipChildren` 对滚动容器在硬件加速下不可靠」→ 建议给首页 ScrollView 补一道与 `FocusableScrollView` vc20e / Search `ResultClipLayout` 同构的**显式 canvas.clipRect**。
- 改动（`MainActivity.kt` 的 `HomeScrollView`）：新增 `override fun dispatchDraw(canvas: Canvas)` —— `save()` → `canvas.clipRect(scrollX, scrollY, scrollX + width, scrollY + height)`（scrollX/scrollY 换算回内容坐标 = 不随滚动移动的可见窗口；本视图 padding 0 → 等价 0..960 × 52..502 设计 dp）→ `super.dispatchDraw(canvas)` → `restoreToCount(save)`。与既有的 `clipChildren=true + clipToPadding=true`、顶栏不透明实底 + elevation 2dp + `topNav?.bringToFront()` 形成双保险：快按 ↓ 时滚动内容永不画到顶栏（0..52）或提示条上。
- 其余（vc26 前一轮已做，未动）：滚动合并 `pendingEnsure` + `currentFocus` 重算、`HomeScrollView.requestChildFocus` 不调 super（禁 ScrollView 自带即时跳滚）、全链裁剪回收（`clipChildren=false` 22 → 3：Hero + 2 标题行）、卡片菜名 `Fonts.card`（ZCOOL XiaoWei）/ 副信息保持 sans。
- 未采纳（评估后）：research §2.3-3/4「按连按分 3 档滚动时长 + 连按期间 suppress focus visuals」—— 我们不用平滑滚动（`ensureFocusedVisible` 是每帧一次的确定性 `scrollBy` + 安全带），不存在待处理动画队列；连按关焦点环会丢失「焦点在哪」的即时反馈且引入 64ms 重试状态机，收益低、回归风险高，故不改，仅在回报说明。
- 测试 / 构建：`rapidDownScrollIsCoalescedAndScrollViewDoesNotJumpPerFocus` 增 5 条源码断言（`HomeScrollView.dispatchDraw(canvas: Canvas)`、`canvas.clipRect(scrollX, scrollY, scrollX + width, scrollY + height)`、`save()/restoreToCount`、clipRect 在 `super.dispatchDraw` 之前）；`:app:testDebugUnitTest --tests HomeContentTest` → 38 条全绿；全量 → 32 类 326 条全绿（0 failures / 0 errors）；`:app:assembleDebug` → BUILD SUCCESSFUL（APK 14:39:01 含改动；`build-logs/wb-vc26.log`、`build-logs/wb-vc26-test-summary.txt`）。
- 主盒复验：`adb shell input keyevent 20` ×14 快按截图应无内容画到顶栏 / 提示条，焦点卡完整在安全带 [56, 498] 内。

---

## vc26b（Worker WA）：焦点回调去 translationZ（固定 0）

- ui/FocusableCardView.kt：onFocusChangeListener 去掉 	ranslationZ = if (hasFocus) 2f else 0f（vc21 取消放大后已无必要，快滚时可能造成子 View 抬升 z 层异常）；保留 scaleX/scaleY = 1f + invalidate() + onFocusChanged + 3px 焦点环 / 暖光外发光绘制；KDoc 同步。
- ui/Ui.kt：installFocusScale 去掉 .translationZ = if (hasFocus) 1f else 0f（Widgets / TopNavBar / 各 Activity 的胶囊 / chip / 按钮随之固定 0）；保留强制 scale = 1f + onChanged 回调 + 焦点环 selector。
- 	est/.../UiComplianceTest.kt：waGlobal 断言改为——FocusableCardView 与 Ui.kt 代码（去注释后）不得出现 	ranslationZ / elevation / setElevation；保留 invalidate + onFocusChanged、focus ring、无 scale 动画等断言。
- 验证：离线 :app:testDebugUnitTest 全量 **326 条 / 32 套件 / 0 失败 / 0 错误**；:app:assembleDebug **BUILD SUCCESSFUL**（APK 44,179,433 bytes @ 2026-12-23 14:42:09）；日志 uild-logs\wa-vc26b.log。
## vc26b P0 回归修复（Worker WB）：HomeScrollView.requestChildFocus 必须调 super（首页焦点冻结）

- **主盒现象（vc26，sha e09fad1e…）**：首页焦点完全冻结 —— 初始焦点「看做法：烙饼」，→ / ↓ / ↑ 焦点都不动（dump 同一节点，截图正常）。
- **根因**：vc26 新增的 `private class HomeScrollView : ScrollView` 里把 `requestChildFocus(child, focused)` 写成**空实现（不调 super）**。`View.requestFocus` 让子 View 拿到焦点后要靠父链 `requestChildFocus` 一路冒泡到 `ViewRootImpl` 才算真正落焦 → super 被吞 → ViewRootImpl 永远收不到新焦点 → 全部方向键焦点移动失效（且 `ensureFocusedVisible(currentFocus ?: v)` 也拿不到新焦点，连带滚动校正失效）。
- **修复（MainActivity.kt `HomeScrollView`）**：
  ```kotlin
  override fun requestChildFocus(child: View?, focused: View?) {
      val sx = scrollX; val sy = scrollY
      super.requestChildFocus(child, focused)                       // 必须：父链冒泡 → ViewRootImpl 真正落焦
      if (scrollX != sx || scrollY != sy) scrollTo(sx, sy)         // 抵消 ScrollView 的即时 scrollToDescendant（无安全带）
  }
  ```
  滚动校正仍由 `ensureFocusedVisible` 合并（pendingEnsure 单飞、下一帧一次、按当前焦点重算、安全带 [56, 498]）；`dispatchDraw` 显式 `canvas.clipRect(scrollX, scrollY, scrollX + width, scrollY + height)` 视口裁剪保留；`clipChildren=true + clipToPadding=true` + 顶栏实底/elevation/bringToFront 保留。
- **测试**：`rapidDownScrollIsCoalescedAndScrollViewDoesNotJumpPerFocus` 把「无 super.requestChildFocus」断言改为：必须 `super.requestChildFocus(child, focused)`（防回归）、super 前 `val sx = scrollX / val sy = scrollY`、super 后 `scrollTo(sx, sy)`、顺序 super 在前恢复在后、禁止空 body 的 requestChildFocus；`HomeContentTest` 38 条全绿；全量 `:app:testDebugUnitTest` 32 类 326 条全绿（0 failures / 0 errors）；`:app:assembleDebug` BUILD SUCCESSFUL（APK 14:48:31 含改动；`build-logs/wb-vc26b.log`、`build-logs/wb-vc26b-test-summary.txt`）。
- **主盒复验**：首页初始焦点「看做法」→ ↓ 一桌菜卡 → ↓ 30 分钟内首卡 → …；←/→ 行内移动；↑ 一路回顶栏「推荐」tab；Hero 回顶、清空/换一桌可达、快按 ↓ ×14 无重叠均恢复；焦点卡完整在安全带 [56, 498] 内。

---

## vc27 · Worker WC：详情撤掉毛笔字体、恢复无衬线粗体（印章 / 等高 / 环比保留）

> 依据：操作者「新字体好丑，立刻改回去」+ 协调者 vc27 任务。改动：`DetailActivity.kt`、`ui/DetailSections.kt`、`DetailContentTest.kt`；未改 versionCode / `ui/Fonts.kt`（WA 已移除 brush 仅留 tagline）/ 其它页面 / 数据；未 git、未操作盒子。

1. **Hero 菜名**：`DetailActivity` 去掉 `import ...Fonts` 与 `typeface = Fonts.brush(this@DetailActivity)` → 恢复 `textView(recipe.name, TITLE_SP, color(R.color.t_1), bold = true)`（sans-serif-medium 粗体黑字）；`TITLE_SP = 29f`、`maxLines = 1`、`ellipsize = END`、`letterSpacing 0.03` 保留；标题行 `titleRow`（菜名 weight=1 + 右侧 `seal_shi` 印章 12 设计 dp / 非焦点 / 不可点 / 无障碍忽略）结构完整保留。
2. **DetailSections**：`head()` 去掉 `.apply { typeface = Fonts.brush(context) }` → 原 `context.textView(cleanInline(text), HEAD_SP, color, bold = true)`（必备原料 / 操作步骤 · 共 N 步，HEAD_SP 16f / HEAD_ROW_HEIGHT_DP 22f / stepTitle + stepNoteTag 不变）；`subHead` 去掉 `brush` 参数与分支 → 原 `context.textView(text, SUBHEAD_SP, color, bold = true)`，「附加内容」调用恢复 `subHead(context, "附加内容")`；阶段标题 / 步骤正文 / 原料名 / 用量保持 sans 不动；KDoc 同步。
3. **保留项**：印章 `seal_shi`（Hero titleRow）、两栏等高（MATCH_PARENT 高 + `isFillViewport = true`）、`overlayFocusRing` + `card_2` 淡底、overlay 细滚动条、`stepsAnchor` 锚点与按键、左栏底 ↓ 停住、无小技巧行、无来源入口、无焦点放大全部未动。
4. **用例（`DetailContentTest` 39 条，重写 1 条）**：`easternFoodPosterBrushTitleAndSeal` → `detailDomainUsesSansBoldWithoutBrushAndKeepsSeal`：断言详情域 7 文件（DetailActivity / DetailContent / DetailSections / DetailSourceDialog / DetailTipPicker / FocusableScrollView / StepSpans）无 `Fonts.brush` / 无 `ui.Fonts` / 无 `typeface =`；Hero 菜名 `textView(..., bold = true)` 无 typeface 覆盖；印章全部属性与 titleRow 结构保留；`DetailSections` `Fonts.brush` 计数 0、`head()` / `subHead()` 恢复原 textView bold 写法、无 `brush` 参数 / 无 `brush = true`、「附加内容」调用恢复；栏头字号行高 / stepTitle+stepNoteTag / 正文 sans 断言保留；回归两栏等高 / overlayFocusRing / 滚动条 / stepsAnchor / 左栏底停住 / 无 tip / 无放大。
5. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=39 failures=0 errors=0 skipped=0**（`build-logs\wc-vc27-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 43,948,240 B，zip 完整 entries=1458，sha256 `d883de3d382a1314bc6fa1dba89ddf87dfb88c7678a8d6ca2cd140655f96c365`；dex 核对无 `brush`、Fonts 仅剩 `tagline`、`seal_shi` / `overlayFocusRing` / `stepsAnchor` 已打包）；合并日志 `build-logs\wc-vc27.log`。期间 WA 同步移除 `Fonts.brush` 时 CollectionActivity / SettingsActivity 中间态曾致一次编译失败，待其落盘后重跑通过。
6. **遗留 / 主盒复验**：详情 Hero 菜名与两栏标题 / 附加内容小标题恢复无衬线粗体黑字；标题右侧 `seal_shi` 印章保留；宣纸底 / 纸卡 / 两栏等高 / 橙环 / 滚动条 / 焦点链不变。

---

## vc27（Worker WA）：字体回退 —— 撤 Ma Shan Zheng 毛笔；ZCOOL 只留顶栏标语

> 操作者：现在这个新字体好丑，立刻改回去（撤毛笔体；ZCOOL 只保留顶栏标语「今天好好吃饭了吗」+ 细线橙点；宣纸底纹 / 印章不动）。写作用域：ui/Fonts.kt、ssets/fonts/（删 MaShan）、ui/RecipeCardView.kt（共享组件去 Fonts.card 引用以保证编译 + 回退 sans）、	est/.../UiComplianceTest.kt、HomeContentTest.kt（1 行 WB 过时 Hero 封面 override 断言顺手同步）；未改 versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

- **ui/Fonts.kt**：只保留 object Fonts { const val TAGLINE_ASSET = "fonts/ZCOOLXiaoWei-Regular.ttf"; fun tagline(context: Context): Typeface }（@Volatile taglineCache + 双检锁 + Typeface.createFromAsset(context.assets, TAGLINE_ASSET)，失败回退 Typeface.DEFAULT）；删除 rush()、card()、BRUSH_ASSET、object Typography 及 pplyBrush/applyCard/applyTagline。
- **资源**：删除 pp/src/main/assets/fonts/MaShanZheng-Regular.ttf（5.8MB）与 OFL-MaShanZheng.txt；保留 ZCOOLXiaoWei-Regular.ttf + OFL-ZCOOLXiaoWei.txt；ssets/backdrop/bg_xuan.webp、
es/drawable-nodpi/seal_shi.png / seal_wei.png 未动；TopNavBar.kt 未改（标语 / 细线 / 橙点保持）。
- **ui/RecipeCardView.kt**：去掉 
ameView.typeface = Fonts.card(context)（菜名恢复系统 sans-serif 粗体；13.5 设计 sp / 2 行不截断不变），KDoc 同步 vc27。
- **其它页面**：WB/WC/WE 并行把 MainActivity / DetailActivity / DetailActivity 列 / CollectionActivity / SettingsActivity 等处的 Fonts.brush / Fonts.card 调用回退为系统 sans（已确认 main 源码代码层 0 处引用）。
- **测试（UiComplianceTest）**：	opNavTaglineMatchesStyleC 改（ttf 只剩 ZCOOL 一份、Fonts.tagline 用 createFromAsset(context.assets, TAGLINE_ASSET) + 无 brushCache）；easternScrollThemeAssetsFontsAndPaperCards 改（MaShan ttf + OFL 断言不存在、fonts 目录只剩 ZCOOL+OFL；Fonts 只剩 tagline、无 brush/card/Typography/BRUSH_ASSET）；ontRolesBrushCardTaglineAndSansFallback 重写为 c27FontFallbackTaglineOnlySansEverywhere（Fonts 只剩 tagline；**全站 main 源码去注释后无 Fonts.brush / Fonts.card / Typography.apply / MaShanZheng / pplyBrush / pplyCard 防回潮 watchdog**；顶栏 tab/时间/离线、Widgets、RecipeCardView 均 sans；标语仍 Fonts.tagline；宣纸 / 印章保留）。
- **顺手 1 行**：HomeContentTest.homeMatchesV3StructureAndLightTokenPolicy 的 WB 过时断言（Hero 封面 override 仍查旧 	argetWidthPx = dp(HERO_COVER_WIDTH_DP，MainActivity 已改 HERO_COVER_WIDTH_DP + HERO_COVER_OFFSCREEN_DP）同步为新表达式——与字体无关，仅为全量绿。
- **验证**：离线 :app:testDebugUnitTest 全量 **326 条 / 32 套件 / 0 失败 / 0 错误**；:app:assembleDebug **BUILD SUCCESSFUL**（APK 43,948,240 bytes @ 2026-12-23 15:11:30）；APK 内 ssets/fonts/ 仅 ZCOOLXiaoWei-Regular.ttf + OFL-ZCOOLXiaoWei.txt（已确认无 MaShan），ssets/backdrop/bg_xuan.webp 与 seal_shi/wei.png 仍在；日志 uild-logs\wa-vc27.log。
## vc27 · 字体回退（Worker WB 首页）：撤掉 Ma Shan Zheng 毛笔与 ZCOOL XiaoWei，恢复无衬线粗体

> 依据：操作者「现在用的这个新字体好丑，立刻改回去」。只改 `MainActivity.kt`、`HomeContentTest.kt`（+ PROGRESS）；未改公共层 / 其它页 / versionCode；未 git、未操作盒子。

### 改动

| 元素 | vc25 / vc26 → vc27 |
|---|---|
| Hero 菜名 | 去掉 `typeface = Fonts.brush(this@MainActivity)` → 恢复 `textView("", HERO_TITLE_SP, color t_1, bold = true)` 默认无衬线粗体（37 设计 sp / 缩号到 26 / 印章行结构 / 可用宽 356 全保留） |
| 7 处区块标题（一桌菜 / 今晚菜单 · 我选的菜 / 30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥 / 今日小技巧） | 去掉 `Fonts.brush` → 默认无衬线粗体（14 / 16 设计 sp 与橙色 `sectionBar()` 保留） |
| 菜品卡菜名 / 一桌菜卡名 | 去掉 `Fonts.card`（ZCOOL XiaoWei）→ 默认无衬线粗体（11 设计 sp / 2 行与单行截断 / 144.8 可用宽 / 12·9 内边距全保留）；副信息本来 sans 不动 |
| `import com.yexingyu.howtocook.tv.ui.Fonts` | 移除；MainActivity 里已无 `Fonts` / `typeface =` / `setTypeface` 任何引用（编译产物 `MainActivity.class` 亦无 `ui/Fonts` 引用） |
| 保留不动 | Hero 印章 `seal_shi`（12 设计 dp、行结构、非焦点）、宣纸底 / 纸卡（公共层）、布局 / 焦点链 / 裁剪链（vc26 `HomeScrollView` + super.requestChildFocus + 显式 clipRect）/ 滚动合并 / 5 卡铺满 / 无放大 |
| 公共层 | `ui/Fonts.kt` 未动（其它页若还引用不受影响；首页不再调用） |

### 备注（踩坑）

- 本轮用 PowerShell `Set-Content` 改 MainActivity 时被写成 **CRLF** 行尾（并带 BOM），导致若干按 `"\n"` 匹配源码的测试断言失败（`homeMatchesV3StructureAndLightTokenPolicy` 等）→ 已恢复 **UTF-8 无 BOM + LF**（与 HomeContent / 测试文件一致），后续勿用 `Set-Content` 直接改源文件。
- 期间两次并发构建撞车（`Failed to delete some children` / `No tests found` / `NoClassDefFoundError`），安静窗口重试后正常。

### 测试 / 构建

- `HomeContentTest` 38 条全绿：`easternPosterTitlesUseBrushFontAndHeroSeal` 重写为 `heroSealStructureKeptAndTitlesUseDefaultSansBold` —— 断言 MainActivity 无 `Fonts.` / `typeface =` / `setTypeface` / 不再 import Fonts；Hero 菜名 `textView("", HERO_TITLE_SP, t_1, bold = true)` 且 apply 块无 typeface；印章资源 / 12 设计 dp / 非焦点属性 / 标题行结构 / 可用宽扣 24 全保留；3 处区块标题 `textView(…, SP, t_1, bold = true)` + `sectionBar()` 保留；菜品卡 / 一桌菜卡名 `textView(…, SP, t_1, bold = true)` 无 typeface；字号 37/14/16/11 不变。
- 离线 `:app:testDebugUnitTest --tests HomeContentTest` → 38 条全绿；全量 `:app:testDebugUnitTest` → **32 个测试类 326 条全绿（0 failures / 0 errors）**（`HomeContentTest` 38、`UiComplianceTest` 21）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（`MainActivity.class` 15:31:33 已无 `ui/Fonts` 引用；`dexBuilderDebug/packageDebug/assembleDebug UP-TO-DATE`，APK 15:11:30 = 内容一致的 APK，由另一 worker 用同一份无 Fonts 字节码打包；`build-logs/wb-vc27.log`、`build-logs/wb-vc27-test-summary.txt`）。

### 主盒复验

1. 首页 Hero 菜名（烙饼 / 小龙虾）、一桌菜与 5 个内容行 + 今日小技巧区块标题、菜品卡与一桌菜卡名全部是无衬线粗体（不是毛笔 / 小楷），字号字重与 vc23 前一致。
2. 印章 seal_shi（Hero 菜名右侧 12 设计 dp）、橙色竖条、宣纸底、纸卡、12/9 内边距、5 卡铺满、焦点链（↓/↑/←/→、动作 ↑ → 换一道、↑ 回顶栏）、快按 ↓ ×14 无重叠均不回归。

---

## v0.5.1 vc28 · Worker WD 搜索（A 宋韵食帖：方向 4 结果优先+浮层键盘 + 方向 2 候选行，去掉扫码）

> 依据：操作者确认按 `design/vc27-options/A-songyun/search-landing.png / search-overlay.png / search-exact.png / search-notes.md` 实现；**扫码输入不做**（无扫码 pill / 无二维码 / 无 QR）。写作用域：`SearchActivity.kt`、`logic/SearchQueries.kt`、`test/.../logic/SearchLogicTest.kt`、`PROGRESS.md`、`build-logs/wd-vc28.log`；未改公共层与其它页面、未 git、未操作盒子；versionCode 未动（当前 27）。

### 1. 三态（落地 / 输入浮层 / 结果）
- **落地态（默认，无键盘）**：顶栏（tab=搜索，`autoFocusCurrentTab = true`，焦点默认顶栏搜索 tab vc22）→ 细输入条 30 设计 dp（`paper_card` + 1px `rule_main` + 圆角 2dp；放大镜 13dp + 占位「按 OK 输入菜名或拼音首字母」+ 朱砂光标 `▏`；右侧计数「共 374 道 / 命中 N 道 / 精确命中 1 道」）→ 内容区：**壹 分类** 10 个水彩磁贴（38dp `ic_cat_*` + serifSemiBold 13sp 类名 + 9sp 件数，72dp 高；OK 进对应分类页 `CatalogActivity.intent(this, cat.key)`）、**贰 热门搜索** 10 个热词 chip（27dp 高/圆角 3/间距 8；OK 直接搜）、**叁 最近在看** 1 张 198dp 大图卡（280×157.5 纸相框封面 + serifBold 48sp 菜名 + `seal_wei` 23dp + 事实条 + 摘要 2 行 + 看做法/收藏；无最近观看显示「还没有最近在看 · 去分类里挑一道试试」）。
- **输入浮层态（细输入条 OK 打开）**：`overlayHost` 高 178 设计 dp（≈33% 屏）贴内容区底（bottomMargin = `CONTENT_BOTTOM_MARGIN_DP`），不重排不缩背景结果；顶部细双线（1px `line_1` + 2dp + 1px `rule_soft`）→ 候选行（最多 5 条，前缀亮 t_1+BOLD、补全灰 t_3，←→ 选、OK 采用 `input.set(cand.word)` 后焦点留原列）→ 3 行 26 键（`QwertyKeyboard.rows[0..2]`，键帽 60×32dp、间隙 5dp、圆角 2.5dp、`paper_frame` + 1px `key_stroke`、15sp）+ 功能行（空格 300 / 删除 120 / 清空 95 / 收起 95，高 28dp）；浮层开时 `resultsScroll.descendantFocusability = FOCUS_BLOCK_DESCENDANTS` 焦点陷阱，输入条 ↑/←/→ 不再逃逸；底行 ↓ / 收起 / BACK 收浮层（底行 ↓ 落内容首项，收起/BACK 回细输入条并恢复背景可聚焦）。
- **结果态（无键盘，满屏）**：即时出结果；模糊命中 56dp 行卡列表（12/6 内边距、70×40 缩略图、serifSemiBold 15sp 菜名 + 前缀朱砂高亮、单命中标签 14dp、`RecipeFilters.cardSubtitle` meta（星朱砂）+ ›）；**精确命中**（`SearchQueries.evaluate` / `exactRecipeMatch`：全名精确或唯一菜名命中）→ 首条 214dp 大图卡（316×178 16:9 纸相框封面 `full=true` + serifBold 50sp 菜名 + `seal_shi` 25dp + 事实条 `DetailContent.facts` + 摘要 2 行 + 墨底「看做法」）+「壹 · 其他相关 共 N 道」3 列网格（`rest.chunked(3)` + `bindGridNav`，>6 道显示「还有 N 道 · 按下 ↓ 继续浏览」）；多命中 / `x` 等短查询走行卡列表；无结果一行文案 +「壹 · 换词建议」chips（`SearchQueries.noResultSuggestions`）。
- **逻辑层新增**（`logic/SearchQueries.kt`）：`CandidateWord(word, highlight)`、`candidates(rawQuery, hits, limit=5)`；`noResultSuggestions(rawQuery, hotKeywords, limit=6)`；`SearchFocusTarget` 增 `CANDIDATE / LANDING / BIG_CARD / SUGGESTION`；`SearchHintPolicy` 新文案（顶栏/输入条/落地/热词/浮层键盘/候选/大图卡/行卡/换词建议/无结果/无）；`SearchBackPolicy` 改为逐级（OVERLAY→CLOSE_OVERLAY；INPUT/CONTENT→FOCUS_NAV；NAV/OTHER→EXIT_SEARCH）。

### 2. 焦点 / 按键 / 裁剪 / 主题
- 默认焦点：顶栏搜索 tab → ↓ 细输入条（`nextFocusDownId = inputBar.id`）→ ↓ 内容首项 / 浮层首项；输入条 OK 开浮层落键盘首键 Q；无任何入口自动聚焦键盘字母区。
- 键盘 ↑ 逐行上移（vc21c 保留：`S↑→W`、`Z↑→A`）；仅顶行 ↑ → 候选行（同列）；候选 ↓ 回键盘顶行同列、↑ 回细输入条；功能行 ↑ 回第三行对应键（Z/V/M 区间）、↓ / 收起 ↓ 收浮层；收起键 ↑ → M、←/→ 在功能行与收起间移动；候选 OK 采用。
- 唯一 3px ring、无放大（`TvRadii.FOCUS_SCALE = 1.0`；`INPUT_FOCUS_SCALE = 1f`；全文无自写 1.04/1.03）；结果区仍 `clipChildren=true` + `clipToPadding=false` + padding `2/2/2/31` + 外层 `ResultClipLayout` 显式 `clipRect`；`ensureResultRowVisible` 改为按 `resultsColumn` 坐标系累加（支持网格卡），margin 4 设计 dp；全部颜色走 A token（`paper_card / paper_frame / rule_main / rule_card / rule_soft / cinnabar / cinnabar_soft / t_1..t_3 / ink / ring / kb_bg / nav_bar_bg / key_stroke / card_2 / btn_primary_bg / on_primary / btn_ghost_*`），无十六进制字面量；`TvSurfaces.card/doubleRuleH`、`Fonts.serifBold/serifSemiBold`、`ic_cat_*` 10 个、`seal_shi/seal_wei`。
- 扫码：未实现（无扫码 pill / 无二维码 / 无 QR 字样，源码护栏固定）。

### 3. 测试 / 构建
- `SearchLogicTest` 27 条全绿：新增/更新 `exactRecipeMatchDetectsFullNameOrUniqueNameHit`、`candidatesGivePrefixHighlightedSuggestionsUpToFive`、`noResultSuggestionsPreferRelatedHotWords`、`searchHintPolicyCoversVc28States`、`searchBackPolicyIsStepwise`、`searchInitialFocusLandsOnCurrentNavTabThenDownToInputBar`、`searchPageAttachesTopNavBarAndKeepsFocusChain`、`searchNavTabSwitchClearsStackAndFinishes`、`searchLandingStateHasCategoriesHotWordsAndRecent`、`searchOverlayKeyboardAndCandidatesFollowVc28A`、`searchKeyboardUpMovesWithinRowsThenReachesCandidates`、`searchResultStateRowsAndExactBigCardFollowVc28A`、`searchFocusedItemIsNeverClippedAndOuterClipContainerKept`、`searchPageUsesOnlySongyunTokensAndNoFocusScale`、`searchLoadingStateCentersText`；纯逻辑（键盘布局/方向、输入缓冲、高亮、查询排序、matchLabel）保持；另含无扫码断言。
- 离线 `:app:testDebugUnitTest --tests …SearchLogicTest` → `BUILD SUCCESSFUL`，`tests=27 failures=0 errors=0 skipped=0`（日志 `build-logs/wd-search-test.log`）。
- 离线 `:app:assembleDebug` → `BUILD SUCCESSFUL`（日志 `build-logs/wd-assemble.log`）。
- 离线全量 `:app:testDebugUnitTest` → 32 套件 / **303 条 / 13 失败**：全部为并行 WA/WB 其它页面/公共层在途（MiscScreensTest 2 分类、DetailContentTest 3 详情、HomeContentTest 1 首页、UiComplianceTest 7 全局/分类/卡片/顶栏字体/详情文案）；**搜索相关全过**：`SearchLogicTest` 27/27、`UiComplianceTest.searchResultAreaClipIsolatedFromKeyboard` 与 `searchPageNoLegacyInputsAndNoIngredientEntry` 均 OK。合并日志 `build-logs\wd-vc28.log`。

### 4. 遗留
1. 未操作盒子 / 未截图：主盒复验三态（落地 / 浮层候选键盘 / 精确大图卡 + 无结果）、焦点环唯一与浮层陷阱、最近大卡（无最近观看看空态）。
2. 最近在看大卡整卡一个焦点（OK 打开详情）；卡内「看做法」「收藏」为展示标签（收藏状态读 `store.isFavorite`），如需独立收藏焦点可后续加。
3. 全量 13 条非搜索失败由 WA/WB 收口；公共层/其它页面本轮未改。

---

## vc28（Worker WA）：方向 A「宋韵食帖」公共层

> 操作者选定 A「宋韵食帖」。写作用域：ui/Fonts.kt、
es/values/colors.xml、ui/EmberBackdrop.kt、ui/TvSurfaces.kt、ui/TopNavBar.kt、ui/Widgets.kt、	est/.../UiComplianceTest.kt；未改其它页面（WB/WC/WE 并行迁移），未改 versionCode，未 git / 未操作盒子 / 未覆盖 02-apks。

### 1) ui/Fonts.kt
- 保留 	agline(context)（ZCOOL，TAGLINE_ASSET = "fonts/ZCOOLXiaoWei-Regular.ttf"）
- 新增 serifSemiBold(context)（SERIF_SEMIBOLD_ASSET = "fonts/NotoSerifSC-SemiBold.otf"，区块 / 栏头 / 卡名 / 阶段小标题）
- 新增 serifBold(context)（SERIF_BOLD_ASSET = "fonts/NotoSerifSC-Bold.otf"，大标题 / 页标题 / 序号 壹贰叁）
- 三个字体各自 @Volatile 缓存 + 双检锁 synchronized(this) + Typeface.createFromAsset(context.assets, assetPath)，失败 
unCatching … getOrElse { Typeface.DEFAULT }；无 brush/card/Typography。

### 2) 
es/values/colors.xml（A 色板，旧 token 名全部保留映射）
- 新：cinnabar #FFB0422A / cinnabar_soft #8CB0422A（55%）/ paper_card #FFFCF9F2（不透明）/ paper_frame #FFFDFBF5 / 
ule_strong #FFCBB794 / 
ule_main #FFD9C9AE / 
ule_card #FFE2D5BF / 
ule_weak #FFEADFCB / 
ule_soft #FFDDCDB2 / offline_green #FF6F8555 / ink_step #FF33241A / g_fallback #FFF7F1E6 / 
av_bar_bg #FFFAF5EB / tn_ghost_line #FFC6B292 / tn_small_bg #99FDFBF5 / tn_small_line #FFD3C1A6 / shadow_frame #1A543A20 / key_cap_stroke #FFCDBA9F / input_stroke #FFC9B69E。
- 改值（同名）：paper_card→#FFFCF9F2、paper_edge→rule_card、paper_shadow→#12543A20（7%）、	_1 #2A1C12 / 	_2 #5B4635 / 	_3 #8B7564 保留、
ing #D9741F（唯一橙）保留、mber_accent/amber/primary→#FFB0422A（旧橙强调直接变朱砂）、ok/dot_ok/semantic_ok→offline_green、tn_primary_bg→#FF2A1C12、on_primary→#FFFCF6EA、
av_active_bg→cinnabar、
av_active_text→#FFFCF6EA、	agline_text #FF6B5540 / 	agline_line→rule_strong / 	agline_dot→cinnabar、line_1→rule_card / line_2→rule_main / card_line_soft→rule_weak、g_0 #FFF4EDE0 / g_1 #FFF9F4EA。

### 3) ui/EmberBackdrop.kt
- PAPER_ASSET = "backdrop/bg_paper.webp"；BackdropPaper @Volatile 缓存 Bitmap（BitmapFactory.decodeStream 全进程只 decode 一次）；center-crop（mpAspect > viewAspect → cropW / cropH，src / dst Rect 复用）；Paint.FILTER_BITMAP_FLAG；draw 只 drawBitmap（失败 paper == null → drawRect 纯色 g_fallback）；**不再有旧渐变 / 暖光 / 暗角**，不引用 g_xuan；仍以 root background 挂载、不加子 View、不拦焦点、opacity OPAQUE。

### 4) ui/TvSurfaces.kt
- TvRadii：CARD_DP=4f、FRAME_DP=3f、FRAME_IMAGE_DP=1.5f、TAG_DP=1.5f、BTN_DP=4f、SMALL_BTN_DP=3f、PHOTO_MIN_DP=2.5f、PHOTO_MAX_DP=3f、KEYCAP_DP=2.5f、ROW_DP=4f、PILL_MIN_DP=3f、PILL_DP=999f、HAIRLINE_DP=0.5f、RING_DP=1.5f、FOCUS_SCALE=1.0f、BADGE_DP=3f（hairlinePx() / 
ingPx() 不变）。
- card(context, radiusDesign = 4f) = layer(cardShadow, paper_card + 1px 
ule_card + hairline)；rame(context, 3f) = layer(frameShadow, paper_frame + 1px 
ule_main)；hero(context, 3f) = rame；	ip(context, 4f) = card；soft(context, 4f) = paper_frame + 
ule_card + cardShadow。
- 阴影：PaperShadowDrawable(radiusPx, spreadPx, dyPx, layers, color) 外扩 + 下移；卡片 CARD_SHADOW_SPREAD_DP=3 / CARD_SHADOW_DY_DP=1 / CARD_SHADOW_LAYERS=2 + paper_shadow；相框 FRAME_SHADOW_SPREAD_DP=8 / FRAME_SHADOW_DY_DP=3 / FRAME_SHADOW_LAYERS=3 + shadow_frame。
- 按钮：primaryButton(context, BTN_DP)（墨 tn_primary_bg + 1px line）/ primaryButtonStates(context, BTN_DP)（聚焦 = 墨底 + ring 3px）/ ghostButton(context, BTN_DP)（透明 + 1px tn_ghost_line #C6B292）/ smallButton(context, SMALL_BTN_DP)（tn_small_bg 半透明纸白 + 1px tn_small_line #D3C1A6）/ chipTag(context, TAG_DP)（透明 + 1px cinnabar_soft）；旧 pill() / photoGlow() 保留。
- 双线：doubleRuleH(context) / doubleRuleV(context)（DoubleRuleDrawable：1px 
ule_strong + 4px gap（DOUBLE_RULE_GAP_DP = 2f）+ 1px 
ule_soft，总厚 3 设计 dp）。

### 5) ui/TopNavBar.kt
- 品牌：ImageView R.drawable.seal_shi 17dp（BADGE_SIZE_DP=17f，删 FlameMarkView）+ BRAND_SP=16.5f 宋体 700 	ypeface = Fonts.serifBold(context)，BRAND_TEXT="HowToCook"。
- tab：NavTabDrawable(context) 状态化 drawable —— state_selected 画底部居中 2dp 朱砂短下划线（TAB_UNDERLINE_DP=17f、TAB_UNDERLINE_THICK_DP=1f、cinnabar），state_focused 画 3px 
ing 环；激活文字 cinnabar、非激活 	_2、聚焦 	_1；**去掉深褐药丸底**；tab 文字仍系统 sans 粗体（TAB_SP=12f 不变）。
- 顶栏底：NavBarSolidDrawable = 不透明 
av_bar_bg #FAF5EB + 底部细双线（1px 
ule_strong + 4px gap + 1px 
ule_soft）+ elevation；BAR_HEIGHT_DP=32/TOP_INSET_DP=20/SIDE_INSET_DP=40/CONTENT_TOP_DP=52 不变。
- 离线圆点 → offline_green；时钟 / 问候 / 374 道 / 齿轮 / 标语（ZCOOL + 细线 + 朱砂圆点，	agline_* token 改 A 值）保留；**dwell/即切/门控/switchTab 逻辑未动**。

### 6) ui/Widgets.kt
- primaryPill = TvSurfaces.primaryButtonStates（墨底 4dp）；ghostPill/ackPill = 透明 + 1px tn_ghost_line + 圆角 4dp，聚焦 paper_frame + ring；chip = 纸白 + 
ule_card，选中 cinnabar_soft 细框 + 朱砂字 + 1.5dp；侧栏 
efreshState 选中名称转 cinnabar。

### 7) 测试 / 构建
- UiComplianceTest 重写/新增 vc28 断言：字体资产（NotoSerifSC-SemiBold/Bold otf + ZCOOL + OFL，fonts 目录 4 文件）、Fonts 三 API + 缓存 + 回退、色板新 token 值 + 旧 token 映射、EmberBackdrop（bg_paper 单图 / center-crop / bg_fallback 兜底 / 无旧暖光引用 / bg_xuan 已删）、TvSurfaces（card/frame/hero/tip/soft/ghost/small/chipTag/doubleRule/阴影参数）、TopNavBar（seal 品牌 / 激活朱砂下划线 NavTabDrawable / 纸色实底细双线 / offline_green / 逻辑未动断言保留）、10 个 ic_cat_* 存在；同步 WC/WE 新页面结构断言（DetailSections 栏头 columnHead/附加内容 subHead/STEP_SP=12f/AUX_SP=10f；Catalog buildCategoryTiles + CatalogChips.CATEGORY_ORDER + ic_cat_；RecipeCardView serifSemiBold 菜名 / t_3 副信息 / COVER_RADIUS_DP=3f）。
- 结果：离线 :app:testDebugUnitTest 全量 **303 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 21 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 41,985,646 bytes @ 2026-12-23 17:33:10）；日志 uild-logs\wa-vc28.log。
- 主盒待验证：① 纸底 bg_paper 观感（远山只在边缘、卡下干净）；② 纸卡 4dp 圆角 + 1px rule_card + 7% 轻阴影是否轻透；③ 相框 5dp 内衬 + 浅阴影；④ 顶栏 seal + 宋体 HowToCook + 朱砂下划线激活态 + 底细双线；⑤ 朱砂 tag / 按钮 4dp 形态；⑥ 宋体 600/700 在小屏字号观感。
---

## vc28 · Worker WC：全量实现「A 宋韵食帖」· 详情页（书页两栏 / 帖头 / 宋体层级）

> 依据：操作者选定 A 方向 + 协调者 vc28 任务 + 设计说明 `design/vc27-options/A-songyun/notes.md`、`detail.png`、`detail.html`、`style.css`。改动：`DetailActivity.kt`、`ui/DetailSections.kt`、`ui/DetailContent.kt`（新增纯数据 helper）、`DetailContentTest.kt`；未改 versionCode / WA 公共层 / 其它页面 / 数据；未 git、未操作盒子。

1. **帖头**：`DetailActivity` 顶部改为「左封面纸相框 + 图注 ／ 右 返回·面包屑·帖号 + 标题行 + 事实条 + 摘要 + 动作行」：
   - 返回 ghost 小胶囊：`TvSurfaces.ghostButton(this, TvRadii.BTN_DP)`（1px `btn_ghost_line`）+ `btn_ghost_bg`，聚焦叠 3px `ring`；高 18 设计 dp。
   - 面包屑 `DetailContent.crumb` 改「分类 · 菜名」；行右端 ZCOOL 小楷（`Fonts.tagline`）「食帖 · 第 N 帖」（`DetailContent.folioText`，`folioNumber` 按 uid 稳定 1..374）。
   - 封面纸相框：`TvSurfaces.frame(this, TvRadii.FRAME_DP)`（`paper_frame` + 1px `rule_main` + 圆角 3 + 10% 阴影）+ 纸白内衬 5 设计 dp（内图 290×161 设计 dp，圆角 1.5 设计 dp）；下方图注（sans 10 设计 sp `t_3`）：左「菜名 · 分类」（`photoCaptionLeft`），右「共 N 步 · 约 X 分钟」（`photoCaptionRight`）。
2. **标题行 / 事实条 / 摘要 / 动作**：
   - 菜名 `Fonts.serifBold` 52 设计 sp（墨色 `ink`、字距 0.06em≈3 设计 dp、`maxLines=1` + `maxWidth = 430` 省略不溢出）+ 25 设计 dp `seal_shi` + 右端 52 设计 dp 分类水彩小景（`DetailContent.categoryScene` → `R.drawable.ic_cat_{huncai,sucai,tangzhou,zaocan,zhushi,shuichan,tianpin,yinliao,jiangliao,banjiayou}`）；印章与水彩均走 `decorativeImage`（不可聚焦/不可点/无障碍忽略/无 id/不进焦点链）。
   - 事实条 `DetailContent.facts`：`约 X 分钟 ｜ 难度 ★★★★ ｜ 570 大卡 · 估算`（竖线 1px `rule_main`，星标 `cinnabar`，数字 16 设计 sp 粗体）；无时长数据整项隐藏（不写「时长未知」）。
   - 摘要 sans 12 设计 sp / 行高 1.55，≤2 行；动作行 `buildActionPill`：主按钮 `TvSurfaces.primaryButtonStates(this, TvRadii.BTN_DP)`（墨底 `btn_primary_bg` + `on_primary` 字，28 设计 dp / 圆角 4 设计 dp），次按钮 `TvSurfaces.ghostButton(this, TvRadii.BTN_DP)` + 聚焦 ring；仍只有 加入今晚菜单 / 收藏 两按钮、无来源入口。
3. **书页两栏**（保持等高 top/bottom 一致、各自内部滚动、overlay 橙环 / 滚动条 / `stepsAnchor` / 左栏底停住 / 无小技巧行 / 无放大）：
   - 未聚焦栏透明、聚焦 `paper_frame` 轻底 + 3px `ring`（`ringPx`）环（圆角 4 设计 dp）；两栏之间 `DetailSections.verticalDoubleRule`（`TvSurfaces.doubleRuleV`：rule_strong + rule_soft，宽 3 设计 dp，左右各 11 设计 dp）；`leftScroll` 264 设计 dp、`rightScroll` weight=1，二者 MATCH_PARENT 高 + `isFillViewport=true`。
   - 栏头：朱砂序号 `壹/贰`（`Fonts.serifBold` 18）+ 朱砂竖杠（`cinnabar_soft` 1×14）+ 标题「必备原料 / 操作步骤」（`Fonts.serifSemiBold` 18）+ 右侧 sans 10 设计 sp 辅助（`ingredientsAux` = 共 N 项；`stepsAux` = 共 N 步 · 附注 M 条）；栏头下横细双线 `TvSurfaces.doubleRuleH`。
   - 原料行：名称 sans bold 12 设计 sp + 用量 sans 11.5 设计 sp 右对齐（TOP|END，maxWidth 150，不截断），行底点线 `DottedRuleView`（`rule_card` 短线）；可选食材归「可额外」朱砂小标 + 朱砂名称行（`optionalIngredientNames` / `isOptionalIngredient`，`ingredientCount` = 必需行 + 可额外 1 行）；工具行低权重；左栏底部引文 = 2 设计 dp 朱砂竖条 + ZCOOL 引文（`Fonts.tagline`，`quoteText` 取第一条说明性 NOTE，最多 2 行）+ 17 设计 dp `seal_wei`（装饰非焦点）。
   - 步骤：阶段小标题 = 朱砂方点 4 设计 dp + `Fonts.serifSemiBold` 14 设计 sp；步骤行 = 朱砂序号 sans bold（独立 20 设计 dp 列）+ 正文 12 设计 sp / 行高 1.55（时间/火力/状态词加粗，数字/单位词改 `cinnabar` 着色）；当前步 = `cinnabar_soft` 浅朱砂底 + 2 设计 dp 朱砂左条；步骤间 1px `rule_weak` 细线；「附加内容」保留为同款朱砂方点小标题 + 低权重条目。
4. **橙强调 → 朱砂**：标题/序号/星/步骤号/引文条/当前步改用 `cinnabar`/`cinnabar_soft`；焦点环仍 `ring`（#D9741F）不变、无放大；详情域无十六进制字面量。
5. **DetailContent 新纯数据 helper**（便于单测）：`RecipeFacts` / `facts`、`CategoryScene` / `categoryScene`、`folioNumber` / `folioText`、`photoCaptionLeft/Right`、`optionalIngredientNames` / `isOptionalIngredient` / `ingredientCount` / `ingredientsAux` / `stepsAux`、`quoteText`、常量 `ORDINAL_ONE/TWO`、`COLUMN_INGREDIENTS/STEPS`、`OPTIONAL_LABEL`、`SECTION_NOTES`。
6. **测试（`DetailContentTest` 39 → 40 条全绿）**：新增 `songyunDetailHelpersFactsFolioSceneCaptionAndQuote`（事实条无时长隐藏、帖号稳定、10 类水彩映射、图注、可选食材/计数/引文、常量）；重写 `detailMatchesVc28SongyunDesign`（帖头/标题行/装饰图非焦点/事实条/动作行公共 helper/栏头序号与宋体/双线/原料点线与可额外/引文/阶段与步骤/当前步朱砂/无 tip/无来源/token 护栏与 colors.xml 色值）；`detailDomainUsesSansBoldWithoutBrushAndKeepsSeal` → `detailDomainUsesSerifTitlesAndSansBodyWithoutBrush`（宋体只做标题/序号/阶段/引文，正文与原料 sans，无 Fonts.brush）；`focusRingPaddingAndCardsUseSharedThemeLayer` → `focusRingPaddingAndPageColumnsMatchSongyunDesign`；同步 crumb「分类 · 菜名」、missingDuration 走 `facts`、ingredientRow（150 上限/点线）、两栏（竖双线 helper）、sourceLicense（buildActionPill）、原回归（等高 / overlay 环 / 滚动条 / 锚点 / 左栏底停住 / 无放大）。
7. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=40 failures=0 errors=0 skipped=0**（`build-logs\wc-vc28-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 41,985,646 B，zip 完整 entries=1470，sha256 `0111e4b38caf0d51205b452a5752adfe8d084c8810bb05606edfe302148e4fc5`；含 `ic_cat_*.png`×10、NotoSerifSC-Bold/SemiBold、seal_shi/seal_wei）；合并日志 `build-logs\wc-vc28.log`。期间并行 worker 反复改 SearchActivity / HomeContent / HomeContentTest 造成多次中间态编译失败与构建缓存冲突，等其落盘后通过。
8. **需协调者 / WA 同步 UiComplianceTest**（本轮未改）：仍断言旧详情结构的三处需按 A 稿更新——① `DetailContent.servingHint(recipe)` + `headRow.addView(head(context, "必备原料")`（A 稿栏头改为 `columnHead(壹, "必备原料", aux)`，份量提示已让位给「共 N 项」）；② `private const val BODY_SP = 12.5f` / `AUX_SP = 10.5f`（A 稿步骤正文 12、辅助 10）；其余详情断言已兼容（`TvSurfaces.primaryButtonStates(`、`recipe.steps.flat.forEach { step ->`、`"必备原料"` / `"附加内容"` / `subHead(context, "附加内容"`、`DetailContent.amountEntries/noteItems`、`tonightBtn.post`、`columnFocusRing/columnFocusedBackground/columnNormalBackground`、`isFillViewport = true`、两栏 MATCH_PARENT 均在）。
9. **主盒复验点**：详情帖头（封面纸相框+图注、返回胶囊、面包屑分类 · 菜名、ZCOOL 帖号）；标题行宋体 52 菜名 + 25 印章 + 52 分类水彩小景（水产=鱼小景）；事实条星/数字朱砂；宋体栏头 壹｜必备原料 / 贰｜操作步骤 + 双线 + 竖双线；原料点线表 + 可额外朱砂；阶段方点 + 步骤朱砂序号 + 当前步浅朱砂底/朱砂左条；左栏底部 ZCOOL 引文 + seal_wei；两栏等高、橙环/滚动条/焦点链/左栏底停住不变、无放大。

## vc28 · 宋韵食帖 A · WB 首页（Noto Serif SC 标题 / 朱砂强调 / 纸卡相框 / 序号区块头 / 水彩图标）

> 依据：`design/vc27-options/A-songyun/{notes.md,home.png,home.html,style.css}`（1920×1080，1 设计 dp = 2px）；WA 公共层已落：`Fonts.serifBold/serifSemiBold`（NotoSerifSC-Bold/SemiBold.otf）、colors 新 tokens（cinnabar / cinnabar_soft / paper_card / paper_frame / rule_strong / rule_main / rule_card / rule_weak / rule_soft / btn_* / nav_bar_bg / offline_green…）、`TvSurfaces.{card 4dp, frame 3dp, tip, ghostButton, smallButton, chipTag, doubleRuleH, primaryButtonStates}`、`res/drawable-nodpi/ic_cat_*.png` 10 张。写作用域：`MainActivity.kt`、`ui/HomeContent.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；未改公共层 / 其它页 / versionCode；未 git、未操作盒子。

### 1. Hero（vc28）

- kicker：朱砂圆点 3.5 设计 dp（`cinnabar`）+ 「今晚吃什么 · 已经替你想好了」无衬线 11 设计 sp（t_2）。
- 菜名：`Fonts.serifBold` 70 设计 dp（140px）、字距 5 设计 dp（0.0714 em）、t_1；长名自适应缩到最小 26 设计 sp（不省略）；可用宽 = 文字列 500 − 印章 27 − 间距 11 = **462**（10 字长名 → 43 设计 sp）。
- 印章：`seal_shi` 27 设计 dp（上偏移 13 设计 dp、间距 11），非焦点 / 不可点 / 无障碍隐藏、不进焦点链（标题行结构保留）。
- 事实条（新模型 `HomeContent.HeroFacts(stars, calories, caloriesUnit, duration)`）：`难度 ★★★★ ｜ 1185 大卡 · 估算 ｜ 约 1 小时`；星朱砂（字距 1.5 设计 dp）、大卡数字 16 设计 sp 粗体 t_1、其余 11 设计 sp t_3；分隔线 1px×11 设计 dp `rule_main` 左右各 9；无时长 / 无热量整段省略（无「时长未知」）。
- 摘要 12 设计 sp ≤ 2 行、行高 1.6（倍率 1.23）。
- 按钮：看做法 = 墨 `btn_primary_bg #2A1C12` + `on_primary #FCF6EA`（`Widgets.primaryPill` → `TvSurfaces.primaryButtonStates`，聚焦 3px ring）；换一道 = `ghostPill`（`btn_ghost_bg/line #C6B292`）；高 28 设计 dp、圆角 4、字 13 粗体、字距 1 设计 dp、左右 20。
- 右侧封面：纸相框 `TvSurfaces.frame`（`paper_frame` + 1px `rule_main` + 圆角 3 + 阴影 10%，内衬 5 设计 dp）包 `RecipeCoverView`（图 320×180 圆角 1.5，override 640×360）→ 相框 330×190 右缘对齐内容右缘 920（不再出血 / 不渐隐）；删除 `FadeOverlayView` 与 `ic_illus_pot` 锅 doodle。

### 2. 区块头（7 处：一桌菜 / 今晚菜单 / 5 内容行 / 今日小技巧）

- 新增 `sectionHead(ordinal, title, sub, trailing)`：朱砂序号 壹…柒（`Fonts.serifBold` 16 设计 sp）→ 0.5 设计 dp 竖杠（`cinnabar_soft`，14 高，左 6 / 右 7）→ 标题 `Fonts.serifSemiBold` 20 设计 sp（字距 1 设计 dp）→ 副标题无衬线 10.5 设计 sp（左 9）→ 细双线拉通（`TvSurfaces.doubleRuleH`，weight 1，左右各 11）→ 右侧小按钮 `miniButton`（高 22、圆角 3、`btn_small_bg` + 1px `btn_small_line #D3C1A6`，聚焦 3px ring）。
- 一桌菜：`buildTableHead = sectionHead(0, …)`，右侧动作改 `miniButton`（换一桌 / 清空）。
- 内容行：`buildRowHead(scene, ordinal, countLabel, allButton)`；副标题合并为 `156 道 · 下班回家，半小时就能开饭`；新增 **「全部 N 道 ›」小按钮**（focus tag `scene-all:<key>`、hint `查看全部`、OK → `CatalogActivity.intent(ctx, categoryKey, filter)`，纳入 `sceneAllStops` / `collectContentStops` / `wireFocus`）。
- 今日小技巧：`renderTipRow` 顶部加 `sectionHead(6, "今日小技巧", null, null)`（柒）；旧 `sectionBar()` / `doodleView()` 删除（首页不再用线描 doodle）。

### 3. 一桌菜纸卡

- 高 52、圆角 4、`TvSurfaces.card(4)`（`paper_card` + 1px `rule_card` + 轻阴影）、内边距左右 9 / 上下 6；三张等宽 (880 − 14×2)/3 = 284、间距 14。
- 缩略图 70×40 圆角 2.5 + 1px `rule_weak` 纸框（override 140×80）；菜名 `Fonts.serifSemiBold` 15 设计 sp 单行截断；**朱砂细框标签**（`TvSurfaces.chipTag`，`cinnabar` 9 设计 sp）「荤 / 素 / 汤」+ 时间无衬线 10 设计 sp（`tableTimeLabel`，无时长省略）；右端 **42 设计 dp 水彩图标**（`tableIconKey` → `ic_cat_huncai / ic_cat_sucai / ic_cat_tangzhou`，非焦点 / 无障碍隐藏）。

### 4. 网格卡（30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥）

- 封面 16:9 高 84、圆角 3、`TvSurfaces.card(3)`（1px `rule_card` + 轻阴影），override 330×168px；**下方无卡底**：菜名 `Fonts.serifSemiBold` 15 设计 sp（单行 END 截断，字距 0.5 设计 dp）+ meta 无衬线 10 设计 sp（`metaWithCinnabarStars` 把 ★ 染朱砂）。
- 卡宽 (880 − 13.5×4)/5 = **165.2**、间距 13.5 → 5 卡等宽铺满一行；文字左右 9 / 底 9（焦点环内探 5 不压字）；行 hsv 仍 `clipChildren=true + clipToPadding=false + setPadding(0, 3dp, 0, 3dp)`（首卡 40 贴边、不越界）。
- 今日小技巧条：纸卡（`TvSurfaces.tip(4)`，高 52）+ 左 1px 朱砂竖条引文感 + kicker 10.5 / 标题 14 粗体 + 查看技巧 › 小按钮（高 22）。

### 5. Keep / 回归

- 焦点环 3px `ring #D9741F` 唯一、不放大、无 scale；焦点链（Hero ↔ 一桌菜 ↔ 动作 ↔ 内容行 ↔ 小技巧、动作 ↑ → 换一道、↑ 一路回顶栏）；`HomeScrollView`（super.requestChildFocus + 恢复 scroll + 显式 clipRect 视口裁剪）；ensure 单飞合并；印章非焦点；行横滑 / 分批懒绑（override 改 640×360 / 140×80 / 330×168）。橙色文字 / 竖条全部改朱砂（`amber_accent` 在 MainActivity 不再出现；只剩 `ring` 焦点环）。

### 6. 测试 / 构建

- `HomeContentTest` 重写为 vc28 口径 **16 条全绿**（Hero 事实条新模型 + 全量 374 无「未知」；菜名 70→43 自适应 + 印章 27/11/13 + 可用宽 462；事实条宽 ≤ 500；Hero/区块头/一桌菜/网格卡/小技巧几何常量；字体角色 serifBold/serifSemiBold 且无 brush/card；朱砂 tokens 且无 amber_accent；纸卡 / 相框 / 双线 / 小按钮 / chipTag / 水彩图标；印章结构；焦点链 + 提示条；滚动裁剪 + vc26b super.requestChildFocus 回归；分批懒绑 override）。
- 全量 `:app:testDebugUnitTest` → **32 个测试类 303 条全绿（0 failures / 0 errors）**（`HomeContentTest` 16、`UiComplianceTest` 21）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 17:27:41 起含改动；`build-logs/wb-vc28.log`、`build-logs/wb-vc28-test-summary.txt`）。
- 期间多次并发构建撞车（SearchActivity / WC 在途编辑 / 类目录被清）在安静窗口重试后正常；另 HomeContentTest 旧断言（vc3/vc4 mockup 系列）随 vc28 重写为 16 条聚焦新口径。

### 7. 主盒复验点（未上机，按约定不操作盒子）

1. Hero：菜名宋体 700 70 设计 dp + 右上 27 设计 dp 印章；事实条「难度 ★★★★｜1185 大卡·估算｜约 1 小时」（星朱砂）；看做法墨底 28 高、换一道描边；右侧纸相框 330×190 右缘对齐 920（不再出血到屏边）。
2. 7 处区块头：「壹/贰/… | 一桌菜 / 30 分钟内 …」宋体 600 20 + 细双线拉通 + 右侧小按钮（换一桌 / 全部 156 道 ›）；内容行「全部 N 道 ›」可聚焦（OK 进分类页带筛选）。
3. 一桌菜三卡：纸卡 52 高、70×40 缩略图、朱砂「荤/素/汤」标签 + 时间、右端水彩图标 42（荤 huncai / 素 sucai / 汤 tangzhou）。
4. 网格卡：封面 84 高纸框 + 下方无卡底宋体 15 菜名 + 无衬线 10 meta（★ 朱砂）、5 卡铺满、12→9 文字内边距不贴环；长菜名（空气炸锅脆皮现腌炸鸡）单行省略。
5. 焦点环 / 焦点链 / 快按 ↓ ×14 无重叠 / 行横滑 / 首卡 40 贴边不回归；橙色只在焦点环上出现。

---

## vc28b（Worker WA）：UiComplianceTest 详情断言同步 A 稿

- WC vc28 详情改版后，UiComplianceTest 详情段落后 3 处旧断言已全部同步（vc28 已改，本轮补齐细节断言并复验）：
  - DetailContent.servingHint(recipe) + headRow.addView(head(context, "必备原料") → 改为 DetailSections.columnHead(context, DetailContent.ORDINAL_ONE, "必备原料", DetailContent.ingredientsAux(recipe)) + 右栏 columnHead(..., DetailContent.ORDINAL_TWO, "操作步骤", DetailContent.stepsAux(recipe))；
  - BODY_SP = 12.5f → private const val STEP_SP = 12f；AUX_SP = 10.5f → private const val AUX_SP = 10f；
  - 新增：栏头下横细双线走 TvSurfaces.doubleRuleH（rule_strong + rule_soft）、两栏间竖双线 DetailSections.verticalDoubleRule → TvSurfaces.doubleRuleV、左栏底部引文 Fonts.tagline ZCOOL + R.drawable.seal_wei（DetailSections.QUOTE_SEAL_DP == 17f）、标题行 DetailActivity 的 R.drawable.seal_shi 保留。
- 无产品代码改动（仅 	est/.../UiComplianceTest.kt）。
- 验证：离线 :app:testDebugUnitTest 全量 **303 条 / 32 套件 / 0 失败 / 0 错误**（UiComplianceTest 21 条全绿）；:app:assembleDebug **BUILD SUCCESSFUL**（APK 41,985,646 bytes，up-to-date @ 2026-12-23 17:33:10）；日志 uild-logs\wa-vc28b.log。
## vc28b · WB 首页首屏垂直节奏收紧（「30 分钟内」首行 meta 不再被提示条截半行）

> 依据：vc28 主盒实测 `verify/vc28-home.png` —— 初始焦点「看做法」、页面未滚动时「30 分钟内」5 张卡副信息行（约 X 分钟 · 难度 ★）在 y≈1000 被提示条（1002 起）截半行。写作用域：`ui/HomeContent.kt`、`MainActivity.kt`、`test/.../ui/HomeContentTest.kt`（+ PROGRESS）；未改其它文件；versionCode 未动；未 git、未操作盒子。

### 收紧项（合计 ≈ −16 设计 dp，让首行 meta 底 510 → 492 设计 dp = 984px，距安全下界 498 留 6dp）

| 常量 | 旧 → 新（设计 dp） |
|---|---|
| `CONTENT_TOP_GAP_DP`（顶栏下到 Hero） | 6.5 → **3** |
| `HERO_TEXT_TOP_PAD_DP` | 3 → **0** |
| `HERO_TITLE_TOP_DP` | 2 → **0** |
| `HERO_FACT_TOP_DP` | 4 → **3** |
| `HERO_SUMMARY_TOP_DP` | 5 → **4** |
| `HERO_ACTIONS_TOP_DP` | 7 → **5** |
| kicker 行高（新常量 `HERO_KICKER_HEIGHT_DP`） | 14 → **13** |
| `SECTION_GAP_DP`（Hero→一桌菜、一桌菜→内容行） | 10 → **9**（共省 2） |
| `TABLE_ROW_TOP_DP`（区头→桌菜卡） | 4 → **3** |
| `DISH_ROW_TOP_DP`（区头→网格行） | 4 → **3** |
| `DISH_COVER_HEIGHT_DP`（网格封面） | 84 → **82** |
| `DISH_NAME_TOP_DP`（封面→菜名） | 4 → **3** |
| `DISH_CARD_HEIGHT_ESTIMATE_DP` | 131 → **128** |

- 新增 `HomeContent.firstScreenMetaBottomDp(heroHeightDp = HERO_HEIGHT_DP)` / `firstScreenCardBottomDp()` / `FIRST_SCREEN_SAFE_BOTTOM_DP = 502 − 4 = 498`：
  `52 + 3 + 195 + 9 + 22 + 3 + 52 + 9 + 22 + 3 + 3 + 128 − 9 = 492` 设计 dp（984px）→ ≤ 498（996px 之上）；卡片底（含 9dp 内边距）501 ≤ 502（滚动视口下缘）；Hero 实际渲染多 2–3dp（197/198）时仍 ≤ 498。
- 视觉：Hero 左文列 ~195 与纸相框 190 高度匹配（mockup 195）；其余字体 / 朱砂 / 纸卡 / 相框 / 水彩图标 / 区块头 / 焦点链 / 裁剪 / 滚动全部不变（↓ 滚动后各行照常）。

### 测试 / 构建

- `HomeContentTest` 16 → **17 条全绿**：新增 `firstScreenVerticalRhythmKeepsFirstRowMetaAboveHintBar`（meta 底 492 ≤ 498、余量 ≥ 4、卡底 501 ≤ 502、Hero 197/198 仍放得下、收紧常量断言、kicker 高走常量）；同步 `heroLayoutMatchesSongyunMockup` / `sectionHeadAndTableCardsMatchSongyun` / `dishRowsMatchSongyunMockup` 的新值。
- 离线 `:app:testDebugUnitTest --tests HomeContentTest` → 17 条全绿；全量 `:app:testDebugUnitTest` → **32 个测试类 305 条全绿（0 failures / 0 errors）**（`HomeContentTest` 17、`UiComplianceTest` 21）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 17:54:01 含改动；`build-logs/wb-vc28b.log`、`build-logs/wb-vc28b-test-summary.txt`）。

### 主盒复验

1. 冷启动首页（初始焦点「看做法」、未滚动）：「30 分钟内」首行 5 张卡的副信息行（约 X 分钟 · 难度 ★）完整可见，底部不被提示条截；首行卡片底约 y≈1002 贴滚动视口下缘（仅 9dp 内边距被视口裁，文字完整）。
2. Hero 与一桌菜之间、一桌菜与 30 分钟内之间间距略收紧（各 −1~3dp），整体仍贴合 A 稿（Hero ≈195、相框 330×190）。
3. ↓ 滚到 30 分钟内 / 新手友好 / 空气炸锅 / 早餐 / 汤与粥 / 今日小技巧：各行正常、焦点环完整、快按 ↓ ×14 不重叠。

---

## vc28b · Worker WC：主盒 P0 修复（详情页只渲染封面上半部分 / 下面全空）

> 依据：协调者主盒复验 `verify\vc28-detail.png` / `vc28-detail2.png` + uiautomator dump（事实条 / 摘要 / 动作行 / 两栏全无）。改动：`DetailActivity.kt`、`DetailContentTest.kt` + `assets/fonts/NotoSerifSC-{Bold,SemiBold}.otf`（WOFF2→真实 OTF）；未改 versionCode / 其它页面 / 数据；未 git、未操作盒子。

1. **根因（布局测量）**：`buildTitleRow` 里标题与分类水彩之间的「弹簧」用了裸 `View(this)` + `linearParams(width = 0).apply { weight = 1f }`——`LinearLayout.LayoutParams` 默认 `height = WRAP_CONTENT`；而裸 `View.onMeasure` 默认实现 `getDefaultSize(getSuggestedMinimumHeight(), heightMeasureSpec)` 在 **AT_MOST** 下直接取 `specSize`。标题行所在高度规格是 `AT_MOST(≈900px)`（heroRight 的可用高度），于是这颗 1px 宽的弹簧被量成 **~900px 高**，`titleRow`（进而 `heroRight`、`heroRow`）膨胀到几乎占满 content 的 950px 可用高度：事实条被推到 y≈1012 被提示条/屏底遮住，摘要 / 动作行被推到屏外；`columns`（height=0, weight=1）拿到的剩余高度 ≈ 0 → 两栏整块不可见。封面（photoCol ~376px）与标题/面包屑正常显示，与主盒截图、dump（无 难度/大卡/摘要/必备原料/操作步骤 节点）完全吻合；logcat 无异常是因为纯测量问题、无崩溃。
2. **修法**：弹簧显式极小高度——`row.addView(View(this), linearParams(width = 0, height = dp(1f)).apply { weight = 1f })`（1 设计 dp ≈ 2px，不再参与行高）；标题行高度回到 ~130px，heroRight ≈ 372px < photoCol ≈ 376px，`columns` 得到剩余 ≈ 554px。其余加权 TextView（面包屑 / 栏头辅助 / 阶段标题 / 引文）自带文字高度计算，不受影响；全文件排查无其它「无显式高度的裸 View」子节点（事实条竖线 / 阶段方点 / 竖杠 / 点线 / 细线 / 锚点都带显式 LayoutParams）。
3. **顺带修复主盒可见的第二个缺陷（宋体回退黑体）**：截图里菜名 / 栏头实为系统 sans —— 检查 `assets/fonts/NotoSerifSC-Bold.otf` / `SemiBold.otf` 文件头为 `77 4F 46 32` = **`wOF2`（WOFF2）**，Android `Typeface.createFromAsset` 不支持 WOFF2 → `Fonts.load` 回退 `Typeface.DEFAULT`。已用 fontTools（解 woff2 → flavor=None）把两份字体就地转换为真实 OTF（`OTTO`，711,052 / 707,740 B，CJK 子集 2551 字形），文件名 / `Fonts.kt` 不变；APK 内已核对为 `OTTO`。WA 若会重新生成字体请保留真实 sfnt 格式。
4. **测试**：`DetailContentTest` 40 → 41 条全绿——新增 `titleRowSpacerIsTinyAndSerifFontsAreRealSfnt`（弹簧必须 `height = dp(1f)`、禁止默认 WRAP 弹簧；事实条 / 摘要 / 动作行 / heroRow+columns 无条件加入；宋体资产头必须 OTTO/TTF 且非 `wOF2`）。
5. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=41 failures=0 errors=0 skipped=0**（`build-logs\wc-vc28b-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 42,172,644 B，zip 完整 entries=1470，sha256 `fdc307acfd0f95a7af479e3e1767cf2aff023617d5cf2b8f16fc331d61ce9c51`，asset 字体为 OTTO）；合并日志 `build-logs\wc-vc28b.log`。
6. **主盒复验预期**：详情页首屏完整显示 封面纸相框+图注 → 返回/面包屑/帖号 → 宋体 52 菜名 + 25 印章 + 52 分类水彩小景 → 事实条（约 40 分钟｜难度★★★★｜570 大卡·估算）→ 摘要 2 行 → 加入今晚菜单（墨底）/收藏 → 壹 必备原料 ｜ 贰 操作步骤 两栏（等高、竖双线、各自滚动、橙环、步骤锚点、左栏底停住）；标题/栏头/序号为真正 Noto Serif SC。

## vc28c · WB 首页首屏再收紧（按主盒实机量取校准 vc28b 模型偏差）

> 依据：vc28b 主盒实测 `verify/vc28b-home.png`：封面 y 780..941、菜名 959..985、**meta 字形 997..1010 被提示条（1002 起）截**。vc28b 模型 492 设计 dp 与实机差 ≈ +20 设计 dp。写作用域：`ui/HomeContent.kt`、`HomeContentTest.kt`（+ PROGRESS）；MainActivity 未改（全走常量）；versionCode 未动；未 git、未操作盒子。

### 1. 实机量取与偏差定位（px ÷ 2 = 设计 dp）

| 元素 | 实机 y（px） | 实机 dp | vc28b 模型 dp | 差 |
|---|---|---|---|---|
| Hero 顶 / 底 | 111 / 538 | 55.5 / 269 | 55 / 250 | **Hero 实高 214 vs 模型 195 = +19** |
| 一桌菜头 / 卡 | 563..594 / 601..705 | 281..297 / 300.5..352.5 | 278..300 / 303..355 | ≈ −2（行盒取整） |
| 行二头 / 封面 | 735..766 / 780..941 | 367..383 / 390..470.5 | 364..386 / 389..471 | ≈ +1 |
| 菜名 / meta 字形 | 959..985 / 997..1010 | 479.5..492.5 / 498.5..505 | — | 模型 meta 盒底 514（字形 ≈ 506） |

- **主因**：Noto Serif SC 700 70 设计 dp 的**行盒实高 101.5 设计 dp**（字体上下留白大）→ Hero 左文列实高 **214**（A 稿 195），比模型多 19–20 设计 dp；另网格卡内菜名/ meta 行盒（21.5 / 14.5）也略高于粗估。不能靠压 `setLineSpacing` multiplier 缩行盒（会裁字），故改为「校准模型 + 从间距/封面收回」。
- **vc28b 主盒缺口**：meta 字形底 505~506 设计 dp（1010~1012px）需 ≤ 495（990px）→ 至少再收 10–12 设计 dp；本次实际收 ≈ **21 设计 dp**。

### 2. 改动

| 常量 | vc28b → vc28c |
|---|---|
| `CONTENT_TOP_GAP_DP` | 3 → **2** |
| `HERO_KICKER_HEIGHT_DP` | 13 → **12** |
| `HERO_FACT_TOP_DP` | 3 → **2** |
| `HERO_SUMMARY_TOP_DP` | 4 → **3** |
| `HERO_ACTIONS_TOP_DP` | 5 → **4** |
| `HERO_SUMMARY_LINE_FACTOR` | 1.23 → **1.15**（摘要 2 行 ≈ 36） |
| `SECTION_GAP_DP` | 9 → **8**（Hero→桌菜、桌菜→行二，共 −2） |
| `TABLE_ROW_TOP_DP` | 3 → **2** |
| `DISH_ROW_TOP_DP` | 3 → **2** |
| `DISH_COVER_HEIGHT_DP` | 82 → **76** |
| `DISH_NAME_TOP_DP` | 3 → **1** |
| `DISH_SUB_TOP_DP` | 1 → **0** |
| `DISH_CARD_HEIGHT_ESTIMATE_DP` | 128 → **122** |
| 新增校准常量 | `HERO_TITLE_ROW_HEIGHT_DP = 102.5`、`HERO_FACT_ROW_HEIGHT_DP = 18.5`、`HERO_SUMMARY_HEIGHT_DP = 36`、`heroHeightEstimateDp() = max(195, 190, 左文列分量和) = 206`、`FIRST_SCREEN_META_TARGET_DP = 495` |

- `firstScreenMetaBottomDp(hero = heroHeightEstimateDp())`：vc28b 常量代回 = 514（模型盒底，实机字形 ≈ 506 ✓ 校准）；vc28c = `52+2+206+8+22+2+52+8+22+2+3+122−9 = 492`（盒底）→ **meta 字形底预期 ≈ 489 设计 dp = 978px**（提示条 1002px 之上 24px；模型偏保守 → 实机预计 978~984px）；卡片底（含 9 内边距）501 ≤ 502（滚动视口下缘）。Hero 实机 208 时仍 ≤ 495。

### 3. 主盒复测预期 y 值（px，对比 vc28b）

- Hero 顶 110；Hero 底 ≈ 482（55 + 206）×2 → 一桌菜头 ≈ 248..270 设计 dp（496..540px）；桌菜卡 272..324（544..648px）；
- 行二头 ≈ 332..354（664..708px）；封面 ≈ 357..433 设计 dp（**714..866px**，高 76）；菜名 ≈ 436..458（**872..916px**）；**meta 字形 ≈ 461..476 设计 dp（922..952px）** → 整行 5 卡（封面 + 菜名 + meta）完整在 952px 以上，距提示条 1002 留 ≈ 50px。
- 封面 76 设计 dp（vc28b 82 / A 稿 84）略矮以腾出首屏；其余字体 / 朱砂 / 纸卡 / 相框 / 水彩图标 / 区块头 / 焦点链 / 裁剪 / 滚动不变。

### 4. 测试 / 构建

- `HomeContentTest` 17 条全绿（`firstScreenVerticalRhythmKeepsFirstRowMetaAboveHintBar` 重写：校准 500（Hero 214 代回）、`heroHeightEstimateDp() == 206`、`firstScreenMetaBottomDp() == 492`、字形底 489 ≤ 495、相对 vc28b 514 再收 ≥ 20、Hero 208 仍达标；同步 hero/table/dish 常量断言）。
- 全量 `:app:testDebugUnitTest` → **32 个测试类 305 条全绿（0 failures / 0 errors）**（HomeContentTest 17、UiComplianceTest 21）；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 18:03:23 含改动；`build-logs/wb-vc28c.log`、`build-logs/wb-vc28c-test-summary.txt`）。

---

## v0.5.1 vc28b · Worker WD 搜索小修（热门搜索栏头「12 个热词」= 实际 chip 数）

> QA 偏差：落地「贰 热门搜索」栏头写 12 个热词但仅渲染 10 个 chip（第 10 个后 RIGHT 停住）。修法：补齐 12 个热词（保持 mockup 栏头 12 个热词）并让栏头计数与实际渲染列表同源。写作用域：`SearchActivity.kt`、`SearchLogicTest.kt`、`PROGRESS.md`、`build-logs/wd-vc28b.log`；未动公共层/其它页面、未 git、未操作盒子、versionCode 仍 28。

- `HOT_PER_ROW` 5→6、`HOT_ROWS` 2、`HOT_KEYWORD_COUNT` = 12；新增 `HOT_ROW_GAP_DP = 6f`。
- `buildHotRow` → `buildHotRows(hotWords)`：按 `words.chunked(HOT_PER_ROW)` 渲染两行（每行 6 个 wrap_content chip，高 27dp / 圆角 3 / 间距 8），所有 chip 收进 `landingChips` 可聚焦；`hotWords` 先 `.take(HOT_KEYWORD_COUNT)`，栏头用 `${hotWords.size} 个热词`（与渲染列表同源，无二次截断）。
- `wireLandingFocus` 热词焦点改成 6×2 网格：行内 ←→（行首/行尾停住）、↑ 第一行回分类磁贴 / 第二行回第一行同列、↓ 第一行到第二行同列 / 第二行到最近在看（无则原地）。
- `SearchLogicTest` 同步：仓库热词 ≥12、栏头数字 == 可聚焦 chip 数（12）、常量 6×2、`buildHotRows(hotWords)` 同源无二次截断、`words.chunked(HOT_PER_ROW)`、`landingChips` 全收、两行焦点导航源码断言。
- 验证：离线 `SearchLogicTest` 27/27 全绿；`:app:assembleDebug` BUILD SUCCESSFUL；离线全量 `:app:testDebugUnitTest` **32 套件 / 305 条 / 0 failures**（`UiComplianceTest` 搜索两条护栏 OK）；合并日志 `build-logs\wd-vc28b.log`。
- 遗留：主盒复验落地热门区两行 12 chip 全可见可聚焦、栏头 12 个热词（内容总高略增约 33dp，最近在看下移少量，可滚动）；未截图/未操作盒子。

---

## v0.5.1 vc28d · Worker WD 搜索小修（落地分类磁贴件数「N 道」不再被底裁）

> QA 主盒 dump：磁贴高 72dp 时图标 38 + 名称（Noto Serif 行高 ~37px）+ 件数（~24px）+ padding/间距 超出 144px，件数 bounds 仅 11px 被裁。写作用域：`SearchActivity.kt`、`SearchLogicTest.kt`、`PROGRESS.md`、`build-logs/wd-vc28c.log`；未动公共层/其它页面、未 git、未操作盒子、versionCode 仍 28。

- 磁贴 `TILE_HEIGHT_DP` 72→**82f**；内部三行全部定高：图标 38（`TILE_ICON_DP`）+ 名称行高 21（`TILE_NAME_HEIGHT_DP`，上间距 1）+ 件数行高 13（`TILE_COUNT_HEIGHT_DP`）+ padding 上下 3/3、左右 2 = 79 ≤ 82，留有 3dp 余量。
- 名称 `TILE_NAME_SP = 13f`（serifSemiBold，gravity=center）、件数 `TILE_COUNT_SP = 10f`（minSp=10f，主盒字形 ~20px；行高 13 设计 dp = 26px ≥ 20px），文本视图不再靠 wrap_content 撑高；`setDesignPadding(TILE_PAD_H_DP, TILE_PAD_TOP_DP, TILE_PAD_H_DP, TILE_PAD_BOTTOM_DP)`。
- `SearchLogicTest` 同步：解析源码常量断言 `TILE_HEIGHT_DP ≥ padTop+icon+nameTop+nameH+countH+padBottom`、件数行高 ≥10dp（主盒 ≥20px 不裁）、件数字号 ≥10sp、名称/件数固定行高与 padding/行高传参源码断言。
- 验证：离线 `SearchLogicTest` 27/27 全绿；`:app:assembleDebug` BUILD SUCCESSFUL；离线全量 `:app:testDebugUnitTest` 32 套件 / 305 条 / 0 failures；日志 `build-logs\wd-vc28c.log`。
- 遗留：未操作盒子未截图，主盒复验 10 个磁贴「65 道 / 111 道 …」完整显示（件数 ~20px 不被裁），落地内容总高再 +10dp 左右可滚动。

---

## vc29 · Worker WC：详情步骤末行被裁半行 + 底部安全区

> 依据：操作者主盒证据 audit-1223\vc28\detail-01.png（vc28 红烧鱼详情：步骤第 7 条在底部被裁半行、紧贴提示条；原料栏大片空白，两栏等高 OK）+ 协调者 vc29 任务。改动：`DetailActivity.kt`、`ui/DetailSections.kt`、`DetailContentTest.kt`；未改 versionCode / TvActivity 共用常量 / `FocusableScrollView` / 其它页面 / 数据；未 git、未操作盒子。

1. **根因 / 现状核对**：两栏内层 root 的上下内边距都只有 `COLUMN_PAD_V = 4 设计 dp`；滚动视口底 = `content` 底 = 屏底 `CONTENT_BOTTOM_MARGIN_DP(38)`（= 1004px），提示条顶 = 屏底 28 设计 dp（1024px）→ 视口底距提示条仅 10 设计 dp（20px）；内容底部只剩 4 设计 dp（8px），滚到底时最后一行几乎贴住裁切线/提示条，滚到中途时下一行直接被视口裁成半行且贴着提示条。`FocusableScrollView` 裁剪/滚动逻辑本身正确（`clipBottom = sy + height`，滚动范围含子内容全高，`isFillViewport = true` 等高不变），问题只是底部安全留白与视口 inset 不足。
2. **修法**：
   - `DetailSections.COLUMN_BOTTOM_SAFE_DP = 16f`（设计 dp，≈42px @主盒）；`columnRoot` 改为 `setDesignPadding(0f, COLUMN_PAD_V, 0f, COLUMN_BOTTOM_SAFE_DP)` —— 左右两栏共用同一 root（左栏原料也配一致 16dp，不额外加大空白；等高撑满空白仍由 `isFillViewport` 提供）。滚动范围把底部 padding 计入子内容高度 → 滚到底时最后一条步骤完整显示在视口裁切线以上 16 设计 dp，不再半行。
   - `DetailActivity.DETAIL_BOTTOM_INSET_DP = 8f`（设计 dp）：详情 `content` 底边 = `TvActivity.CONTENT_BOTTOM_MARGIN_DP + DETAIL_BOTTOM_INSET_DP`（38+8=46，仍引用共用常量，其它 6 页不动）→ 视口底距提示条顶 18 设计 dp（≈48px）；滚到底最后一步距提示条 18+16=34 设计 dp，完整不贴条。
   - `FocusableScrollView` 视口 clip / overlay 环 / 滚动条未改（仍按 `height` 裁剪、两栏等高 MATCH_PARENT + `isFillViewport=true`）。
3. **冷启动 / 首屏配合 WA 提速**：`DetailActivity.loadRecipe` 的 `withContext(Dispatchers.IO)` 块在 `repo.preload()` / `recipeById` 之前预热三种字体（`Fonts.serifBold(app)` / `serifSemiBold(app)` / `tagline(app)`，Fonts 内 `@Volatile` 缓存命中），主线程 `buildContent` 首次用字体不再解析 700KB OTF；封面 `RecipeCoverView.bind` 走 Glide 异步；当前步高亮 `rightScroll.post` 延后首帧后；`buildContent` 内无文件 / 仓库 IO（测试护栏）。`onCreate` 首帧仅 loadingView。
4. **测试（`DetailContentTest` 41 → 43 条全绿）**：新增 `columnsHaveBottomSafeAreaAndViewportInset`（COLUMN_BOTTOM_SAFE_DP=16 在 12–16 区间；columnRoot 底部 padding；左右栏同用 columnRoot；最后一步后无分隔线；DETAIL_BOTTOM_INSET_DP=8 且 content bottom = 共用常量 + inset；视口底距提示条 18dp≥12、最后一步距提示条 34dp≥24；共用常量 38/28 不动；FocusableScrollView 按 height 裁剪、两栏 fillViewport 不变；374 道数据覆盖长步骤（红烧鱼 13 步）/短步骤（≤3 步）/多原料（≥10 项）/少原料（≤3 项））；新增 `coldStartPreloadsFontsAndRecipeOffMainThread`（IO 块含 preload/recipeById + 三字体预热；buildContent 无 File/readText/repo.preload；封面 Glide 异步；当前步 post）。
5. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=43 failures=0 errors=0 skipped=0**（`build-logs\wc-vc29-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 42,478,905 B，zip 完整 entries=1470，sha256 `2b53fba797f78ccc06b545502e5c7414049e83aaf1f73143c89924ef13a1c73a`）；合并日志 `build-logs\wc-vc29.log`。期间并行 SearchLogicTest / 构建缓存冲突出现过一次中间态失败，等其落盘后通过。
6. **主盒复验点**：详情两栏滚动到底时最后一条步骤完整显示、距底部提示条约 34 设计 dp（不半行、不贴条）；左栏底部 16 设计 dp 留白、等高空白仍正常；中途滚动时视口裁切线在提示条上方约 18 设计 dp；长步骤（红烧鱼 13 步）/短步骤/多/少原料均无半行或空白异常；橙环 / 滚动条 / 焦点链 / 锚点 / 左栏底停住不变；冷启动首屏更快（字体解析移 IO、封面 Glide、无主线程 IO）。


---

## vc29 补充 · Worker WC：QA-VC28-02（首屏半行硬切）/ QA-VC28-03（短料左栏大片空白）

> 依据：协调者消息 msg_cc81dcd0f0f4 + QA-A before 报告 `research\vc26\qa-vc28-full\qa-A-images.md`（QA-VC28-02 根因补充：视口底无整行吸附/渐隐、`COLUMN_BOTTOM_SAFE_DP` 只作用于末尾且需 ≥1 行高度差；QA-VC28-03 短料左栏底部 ~190px 空白）。改动：`DetailSections.kt`、`DetailContent.kt`、`DetailActivity.kt`、`ui/FocusableScrollView.kt`、`DetailContentTest.kt`；未改 versionCode / 其它页面 / 数据；未 git、未操作盒子。

1. **QA-VC28-02（P1）**：
   - **末尾整行缓冲**：`COLUMN_BOTTOM_SAFE_DP` 16 → **32 设计 dp**（≈85px @主盒；单行步骤行高 ≈ 5+18.6+5 ≈ 29 设计 dp，满足「≥ 一整行高度差值」），两栏 `columnRoot` 底部统一 32dp；滚到底时最后一条步骤底边在视口裁切线上方 32dp（距提示条顶 18+32=50 设计 dp），完整不半行。
   - **首屏 / 中段半行柔化**：`FocusableScrollView` 新增视口底部渐隐 overlay（`viewportFadeHeightDp` / `viewportFadeColor`，默认 0 = 其它页面不受影响）；在 `drawViewportOverlay` 视口坐标里画 `LinearGradient`（`Color.TRANSPARENT → bg_0` 纸底，缓存 shader 滚动不重复分配），画在环 / 滚动条之下；详情两栏设 `VERTICAL_BOTTOM_FADE_DP = 10f`（8–12 设计 dp / ≈20–27px）→ 中段被裁行向纸底渐隐收尾，不再硬切半行；滚到底时渐隐只覆盖底部 32dp 安全留白的最下 10dp，最后一步仍完整清晰。
   - 视口底 inset 保持 vc29 前一步：`DETAIL_BOTTOM_INSET_DP = 8f`（视口底距提示条 18 设计 dp）。
2. **QA-VC28-03（P2）**：短原料菜（如烙饼 3 项）左栏底部空 → `DetailContent.ingredientsTail(recipe)`（`共 N 项 · 按人数换算`，N 与栏头一致）+ `tailRow`（1px `rule_weak` 细线 weight=1 + sans 10sp `t_3` 文案）；`leftColumn` 末尾先放 `View` 弹簧（`LayoutParams(MATCH_PARENT, 0, 1f)`，裸 View 显式 height=0 防 AT_MOST 量满）再放尾注：内容长时弹簧 0 高、尾注紧跟内容；短内容被 `isFillViewport` 撑满视口时弹簧吃满余量，把尾注钉在栏底，与右栏最后一步滚到底的 32dp 安全线同一基线（空白以书页尾注收尾，不再大片突兀空白）。
3. **测试（`DetailContentTest` 43 条全绿，更新 1 条断言的数值/新增断言）**：`columnsHaveBottomSafeAreaAndViewportInset` 现断言 `COLUMN_BOTTOM_SAFE_DP = 32f`（≥29 单行行高、≤48）、滚到底距提示条 ≥40（实 50）、`VERTICAL_BOTTOM_FADE_DP = 10f`（8–12）且两栏开启 `bg_0` 渐隐、`FocusableScrollView` 渐隐 overlay（`LinearGradient` / `drawBottomFade` / 默认 0 关闭）、左栏 weight 弹簧 + `tailRow(context, DetailContent.ingredientsTail(recipe))` + `DetailContent.ingredientsTail` 与栏头计数一致；长/短步骤、多/少原料覆盖保留。
4. **验证**：离线 `:app:testDebugUnitTest --tests …DetailContentTest` → **BUILD SUCCESSFUL，tests=43 failures=0 errors=0 skipped=0**（`build-logs\wc-vc29-test.log`）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 42,406,819 B，zip 完整 entries=1470，sha256 `90dc0373ecf5e4c7359fed4e097defa1c0d92ac26f615284cb42fd4b9bd4e92e`）；合并日志 `build-logs\wc-vc29.log`。
5. **主盒复验点**：首屏步骤栏第 7 条底部呈纸底渐隐（不再硬切半行）；滚到底最后一条完整、距提示条约 50 设计 dp；短料菜（烙饼/皮蛋瘦肉粥）左栏底部有细线 + 「共 N 项 · 按人数换算」尾注钉在栏底（与右栏末行同一基线），不再大片空白；长料菜（宫保鸡丁）尾注紧跟内容；两栏等高 / 橙环 / 滚动条 / 焦点链 / 锚点 / 左栏底停住不变。

---

## v0.5.1 vc29 · Worker WD 搜索修复（磁贴「酱料和其它材料」两行完整 + 首开骨架/后台预热/延迟构建）

> 依据：audit-1223\vc28 证据（磁贴截断「酱料和其…」；首开 ≥5s 米白空白屏，无顶栏无加载提示）。写作用域：`SearchActivity.kt`、`logic/SearchQueries.kt`、`SearchLogicTest.kt`、`PROGRESS.md`、`build-logs/wd-vc29.log`；未改公共层/其它页面、未 git、未操作盒子、versionCode 仍 28。

### 1. 分类磁贴长名截断（全部 10 个完整、对齐、无省略号）
- `TILE_HEIGHT_DP` 82→**90f**：图标 38 + 名称两行定高 32（`TILE_NAME_HEIGHT_DP`，行距 0.92）+ 件数 13 + 上间距 1 + padding 2/2 = 88 ≤ 90。
- 磁贴名称 `maxLines = 2`、**去掉 `ellipsize`**、`gravity = CENTER`、`TILE_NAME_SP = 12f`（serifSemiBold）：10 列内宽 (880−9×8)/10−2×2 = 76.8dp，7 字「酱料和其它材料」×12 = 84dp > 76.8 → 自动折两行「酱料和其 / 它材料」完整显示；其余 9 个单行名称在两行定高框内垂直居中，与件数行基线全对齐。
- 长文本排查：热门词条 / 候选 chip 均 wrap_content 不截断（热词最长 6 字）；结果行与 3 列网格文本列宽 186dp ≥ 10 字 ×15sp=150dp；大图卡 / 最近卡标题新增纯函数 `SearchQueries.titleSpFor(name, baseSp, maxWidthDp, letterSpacing=0.04, minSp=34)` 自适应缩字号（大图卡可用宽 483、最近卡 523；数据集最长 10 字菜名大图卡缩到 ~46.4sp 不省略），`titleWithSeal` 接入。

### 2. 首开提速（SearchActivity 侧）
- **onCreate 只搭空骨架**：`buildShell()` 先挂顶栏（`attachTopNav`）+ 细输入条（占位可见、计数留空）+ 内容区容器 + 浮层容器 + 提示条，再挂居中「正在加载…」覆盖层，最后才 `loadData()`；onCreate / buildShell 内不访问 `repo` / `store` / `Fonts`，不构建键盘与候选。
- **重活全部挪到 `withContext(Dispatchers.IO)`**：`repo.preload()` + 预热 `repo.allRecipes()` / `repo.categories()` / `repo.hotKeywords()`（避免 374 条 associateBy / JSON 懒加载落主线程）+ `store.recents()` 首次读盘 + `Fonts.serifBold/serifSemiBold/tagline(applicationContext)` 字体解析；完成后回主线程填 `palettes` / 离线数 / 预填 / `refreshResults()`，再 `root.removeView(loadingView)` 撤掉加载层。
- **延迟构建**：`buildOverlayHost()` 首帧不再建 29+ 键（`keyboardBuilt` 标记，首次 `openOverlay()` 才 `buildOverlayKeyboard()`）；候选只在浮层打开时计算（`currentCandidates = if (overlayOpen) candidates(...) else emptyList()`，openOverlay 时补算）。
- **最近在看封面**：Glide 按 280×157.5 目标尺寸异步解码（`targetWidthPx/targetHeightPx` override），不在主线程解大图。
- 未加载时计数不读 repo：`hitCountText.text = if (loaded) "共 N 道" else ""`。
- 说明：首开首帧仍受 `TvActivity.newRoot() → EmberBackdrop` 同步解 `backdrop/bg_paper.webp` 与 `HowToCookApplication.repository` 解析影响，属 WA 公共层提速范围（本轮未动公共层）。

### 3. 测试 / 构建
- `SearchLogicTest` 27 → **29 条全绿**：新增 `titleSpForFitsLongDishNamesInBigAndRecentCards`（10 字菜名大图卡缩字号且不超 483、最近卡不超 523、短名保持、网格/热词/候选不截断）与 `searchFirstOpenShowsShellBeforeBackgroundPreload`（onCreate/buildShell 不读 repo/store/Fonts；IO 预热清单；loading 挂/撤；键盘懒构建；候选延后；最近封面带目标尺寸）；磁贴断言升级为两行折行（`maxLines = 2`、无 ellipsize、行距、12sp、磁贴高 ≥ 三行合计、最长分类名 7 字超出内宽 76.8dp 需两行）。
- 离线 `SearchLogicTest` 29/29 全绿；离线 `:app:assembleDebug` BUILD SUCCESSFUL；离线全量 `:app:testDebugUnitTest` 32 套件 / 311 条 / 2 失败（均 WB `HomeContentTest` 首页：meta 星朱砂 / 卡片副信息分钟数），搜索相关全过（`SearchLogicTest` 29/29、`UiComplianceTest` 搜索两条护栏 OK）；日志 `build-logs\wd-vc29.log`。
- 遗留：未操作盒子未测首开耗时；首开 ≤2.5s 目标需 WA 公共层（backdrop 异步 / repo 解析）合流后主盒实测；磁贴 90dp 使落地内容再 +8dp（可滚动）。

### vc29 补充 · QA-VC28-10 搜索无结果空态（不再大片空白）
- `buildNoResult(query)` 重做整块**垂直居中**（`resultsColumn.gravity = Gravity.CENTER_VERTICAL`，依赖 `fillViewport` 撑满内容区）：48 设计 dp 印章 `seal_shi`（四周内缩 2dp 不贴边，非焦点装饰）→ serifSemiBold 18 设计 sp 标题「没有找到「X」」（长查询折行不省略）→ ZCOOL 引文式提示 12.5 设计 sp「没找到这道菜，换个菜名或首字母再试试」（`Fonts.tagline`）→「换词建议」caption + 6 个可聚焦热词 chips（`TAG_SUGGESTION`，行内 ←→、↑ 回细输入条、OK 直接搜；仍由 `SearchQueries.noResultSuggestions` 生成）。
- 新增常量：`NO_RESULT_SEAL_DP = 48f`、`NO_RESULT_SEAL_INSET_DP = 2f`、`NO_RESULT_TITLE_SP = 18f`、`NO_RESULT_SUB_SP = 12.5f`、`NO_RESULT_HINT_SP = 11f`。
- `SearchLogicTest` 同步：无结果块居中、seal_shi 48 + 内缩 2、serifSemiBold 18 标题、ZCOOL 引文文案与 `Fonts.tagline`、换词建议 caption/tag/chips 居中/焦点接线、`noResultSuggestions` 复用。
- 验证：`SearchLogicTest` 29/29 全绿；`:app:assembleDebug` BUILD SUCCESSFUL；全量 `:app:testDebugUnitTest` 32 套件 / 311 条 / 1 失败（WB `HomeContentTest.cardNamesAutoShrinkSoNoHomeNameIsEllipsized` 首页），搜索相关全过；日志 `build-logs\wd-vc29.log`（追加）。
- 遗留：未操作盒子未截图，主盒复验无结果态（如输入 `zzzz`）：印章 + 标题 + ZCOOL 引文 + 6 换词 chips 垂直居中不空大片；焦点到首个 chip 有 3px 橙环。

---

## vc29 · Worker WA：公开层收尾（QA-VC28-07 下划线 + 冷启动预热验证）

> 写作用域：`ui/TopNavBar.kt`、`test/.../ui/UiComplianceTest.kt`（+ 本段 PROGRESS）；EmberBackdrop / Fonts / HowToCookApplication / RecipeRepository 冷启动改动沿用前序落盘（本机编译+测试验证）。未改 versionCode（仍 28）/ 未 git / 未操作盒子。

### 1. QA-VC28-07：顶栏当前 tab 下划线
- 位置（沿用前序）：按文字度量 —— `centerY + (descent - ascent)/2 + 1dp 间隙`，水平居中于文字正下方；焦点环画在 tab view 边缘（`ringPx` 内缩，主盒 3px → 底 45..48px），下划线落在 40..42px，**与焦点环底边错开不重合**。
- **长度（本轮补完）**：`buildTab` 里 `val textWidth = v.paint.measureText(tab.label)` 传给 `NavTabDrawable(context, textHalf, textWidth)`；`underlineW = if (textWidthPx > 0f) textWidthPx else UiScale.dpf(TAB_UNDERLINE_DP)`（两字实测 ≈ 24 设计 dp，旧固定 17dp = 34px 偏短；5 个 tab 均两字 → 等宽一致；测量无效回落 17dp 兜底，`TAB_UNDERLINE_DP` 常量保留）。
- UiComplianceTest 同步：`NavTabDrawable(context, textHalf, textWidth)` 签名、measureText 长度断言、`textWidthPx` 回落断言；原「下划线不贴底边」等断言保留。

### 2. 冷启动预热（已确认完整）
- `EmberBackdrop.warmUp(context)` → `BackdropPaper.warm`：单线程 executor 后台 decode 一次 `backdrop/bg_paper.webp`（`@Volatile` 缓存 + WeakReference 监听 → 就绪 post 主线程 `invalidateSelf()`）；首帧未就绪先画 `bg_fallback` 纯色，无白屏。
- `Fonts.warmUp(context)`：单后台线程依序预热 serifSemiBold / serifBold / tagline（各自 `@Volatile` 缓存 + 锁，主线程早到不重复解析）。
- `HowToCookApplication.onCreate`：调 `EmberBackdrop.warmUp` + `Fonts.warmUp`，并起 daemon 线程跑 `repository.preload()` 与 `Glide.get(applicationContext)` 预热（不在主线程同步 preload）。
- `RecipeRepository.preload()` 预热 recipes / recipeById / recipeByUid / categoryCount 派生缓存；`loadCatalog` 双线程并发解析（recipes.json 与 search-index/placeholder/tips 重叠）。

### 3. 验证 / 预计收益
- `:app:testDebugUnitTest --tests UiComplianceTest` → BUILD SUCCESSFUL（日志 `build-logs\wa-vc29-test.log`）。
- 全量 `:app:testDebugUnitTest` + `:app:assembleDebug` → **BUILD SUCCESSFUL**，32 套件 / **311 条 / 0 failures / 0 errors**；APK `app/build/outputs/apk/debug/app-debug.apk` 41,965,396 B @ 2026-12-24 09:43:57（entries=1470，classes3.dex 已含 vc29 下划线新代码）；日志 `build-logs\wa-vc29.log`。
- 冷启动预计收益：底图 decode（1920×1080 ARGB ≈ 8MB，约 150–300ms）+ 三套字体 createFromAsset（含 6.3MB ZCOOL，约 100–200ms）+ 仓库解析（并发后 1.95s→1.58s，且整块移出主线程）+ Glide 首初始化（≈180ms）均不再压首帧；预计冷启动首帧提前 ≈ 0.8–1.2s、首帧渲染后可更快进入可交互首页（待主盒实测确认）。
- 遗留：未操作盒子，主盒复验顶栏激活下划线（居中文字正下方、长度随字宽、与焦点环不重合，5 tab 一致）与冷启动首帧耗时需上机确认。
---

## v0.5.1 vc30 · Worker WD 搜索 P2×2 修复（QA-VC28-11 无结果空态浮层避让 + QA-VC28-12 磁贴 4+3 折行）

> 依据：协调者 vc30 任务（QA-A-after 发现 QA-VC28-11 / QA-VC28-12）。写作用域：`SearchActivity.kt`、`logic/SearchLogicTest.kt`、`PROGRESS.md`、`build-logs/wd-vc30.log`；未改 versionCode、公共层 / 其它页面 / 数据；未 git、未操作盒子。

### 1. QA-VC28-11（P2）：无结果空态在浮层键盘打开时被半行硬裁
- **根因**：vc29 无结果空态靠 `resultsColumn.gravity = Gravity.CENTER_VERTICAL` 在整块结果区（405.5 设计 dp = 811px，y 193..1004px）垂直居中；浮层键盘贴底高 178 设计 dp（上沿 = 540−38−178 = 324 设计 dp = 648px）盖住结果区下部，空态块「换词建议」标题落在 y≈640..665 被浮层上沿硬裁半行。
- **修法**：新增 `noResultBlock` / `noResultHint` 引用与 `applyNoResultAvoidance()` / `refreshNoResultAvoidance()`：
  - 浮层打开：`resultsColumn.gravity = Gravity.TOP` + 整块 `topMargin = noResultOverlayTopMarginPx(viewport, overlay, clearance, padTop, blockHeight)`，把整块（印章 / 标题 / ZCOOL 引文 /「换词建议」/ chips）居中在「内容顶 paddingTop .. 浮层上沿 − `NO_RESULT_OVERLAY_CLEARANCE_DP`(12 设计 dp)」的可用区里，整块底边在浮层上沿之上 ≥12 设计 dp（主盒典型块高 ~380px → margin ≈ 23px，标题底 y≈530px ≪ 648px）；
  - 关浮层：`resultsColumn.gravity = Gravity.CENTER_VERTICAL`、`topMargin = 0`、标题恢复 `VISIBLE` → 回到 vc29 居中；
  - 极端长查询块高于可用区：隐藏「换词建议」标题 + 顶对齐兜底（chips 仍完整、可聚焦）；
  - 触发点：`openOverlay()` / `closeOverlay()` / `buildNoResult()`（同步 + `post` 到测量后按真实块高重算）。
- **不变**：浮层高 178dp / 键盘几何 / 焦点陷阱（`resultsScroll.descendantFocusability = FOCUS_BLOCK_DESCENDANTS`）/ 关浮层回细输入条或内容首项 / chips 焦点接线（`TAG_SUGGESTION`、←→、↑ 回输入条）/ 空态块内容与字号全部保留。

### 2. QA-VC28-12（P2）：磁贴「酱料和其它材料」两行断成 6+1
- **根因**：12 设计 sp 下内宽 76.8dp 一行可放 6 字（72dp），7 字名自动折成「酱料和其它材」/「料」= 6+1 参差。
- **修法**：新增纯函数 `searchTileLabel(name)`：手动断点表 `TILE_LABEL_BREAKS = mapOf("酱料和其它材料" to "酱料和\n其它材料")`（语义在「和」后断开，两行 3+4 均衡，观感最佳）；≤ `TILE_NAME_SINGLE_LINE_MAX_CHARS`(6) 字原样单行；其它超长名按 `(len+1)/2` 均分兜底。`buildCategoryTiles` 改用 `textView(searchTileLabel(cat.nameZh), TILE_NAME_SP, …)`。
- **不变**：`TILE_HEIGHT_DP = 90`（不动）、`TILE_NAME_SP = 12`、名称定高 32 / 行距 0.92 / maxLines = 2 / 无 ellipsize、件数行 13 设计 dp、10 枚磁贴等宽高（`weight = 1`）与件数基线对齐、分类数据 `cat.nameZh` 原样未改。

### 3. 测试 / 构建（`SearchLogicTest` 29 → 31 条全绿）
- 新增 `searchCategoryTileWrapsCondimentLabelFourThree`：`searchTileLabel("酱料和其它材料") == "酱料和\n其它材料"`（3+4，两行均 ≤6 字、每行 ≤ 内宽 76.8dp、拼回原名）、10 枚分类逐一校验（其余 9 枚原样单行）、`TILE_HEIGHT_DP = 90` / `TILE_NAME_SP = 12` / `TILE_COUNT_HEIGHT_DP = 13` 不动、源码护栏（`searchTileLabel(cat.nameZh)`、手动断点表、maxLines=2、无 ellipsize）。
- 新增 `searchNoResultShiftsAboveOverlayKeyboardWhenOpen`：避让常量 12dp、`applyNoResultAvoidance` 浮层态 `Gravity.TOP` / 关浮层 `Gravity.CENTER_VERTICAL` + `topMargin = 0` + 标题恢复可见、按 `dp(OVERLAY_HEIGHT_DP)` 与 `resultsScroll.height` 计算、纯函数 `noResultOverlayTopMarginPx` 在主盒 2x 几何（视口 811px / 浮层 356px / 余量 24px / 顶 padding 4px）下验证块底+余量 ≤ 浮层上沿 455px、标题底 ≤ 浮层上沿−余量、超高/未测量回 0；`openOverlay` / `closeOverlay` / `buildNoResult` 调用点、chips 焦点接线保留。
- 验证：离线 `:app:testDebugUnitTest --tests *SearchLogicTest` → **BUILD SUCCESSFUL，tests=31 failures=0 errors=0 skipped=0**；离线 `:app:testDebugUnitTest --tests *UiComplianceTest` → **BUILD SUCCESSFUL**（搜索源码护栏无回归）；离线 `:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 42,069,617 B，sha256 `0c49ebdc6bb424becfc9eabab5dfe52b0861190c3633f50a359000085f062e4a`）；日志 `build-logs\wd-vc30.log`。
- 遗留：未操作盒子未截图；主盒复验点 —— 输入无结果词（如 `zzzz`）打开浮层：无结果块整体上移，印章/标题/引文/「换词建议」/chips 全部完整在键盘上沿之上（无半行文字），关浮层后恢复垂直居中、chips 可聚焦；落地磁贴「酱料和 / 其它材料」两行均衡，与其余 9 枚同高、件数对齐。

---

## v0.5.1 vc30 · Worker WE 设置 P3 文案 + 空态提示条复核（QA-VC28-12 / QA-VC28-13）

> 写作用域：`SettingsActivity.kt`（文案）、`CollectionActivity.kt`（空态提示折算 + 同规则清空弹窗文案）、`test/.../MiscScreensTest.kt`、`PROGRESS.md`、`build-logs/we-vc30.log`；未改 versionCode；未 git、未操作盒子。

### 1. QA-VC28-12（P3）：清空收藏确认弹窗 N=1 读作「将删除全部 1 道收藏」
- **修法**：新增纯函数 `SettingsActivity.clearFavoritesMessage(count)`：`count == 1` → `将删除 1 道收藏，操作不可撤销。`；`count > 1` → `将删除全部 N 道收藏，操作不可撤销。`（与「清空最近观看」弹窗同句式「将删除 …，操作不可撤销。」）。`confirmClearFavorites()` 改走该函数；标题「清空收藏？」/ 按钮「清空」「取消」/ 默认焦点「取消」/ 关闭回触发按钮（`TvConfirmDialog`）均不变。
- **同规则同步（CollectionActivity）**：收藏 / 最近页 `confirmClear()` 原同样硬编码「将删除全部 N 道收藏」「将删除全部 N 条最近观看记录」，改为 `CollectionActivity.clearFavoritesMessage(count)` / `clearRecentMessage(count)`（N == 1 去掉「全部」，N > 1 保留「全部 N 道 / N 条」）。

### 2. QA-VC28-13（P3，vc29 已改 `CollectionHints.ZONE_NAV`）：空态提示条残留卡片键位复核
- **复核**：`CollectionHints.ZONE_NAV` 已是「方向键 浏览导航 / OK 切换页面 / ↓ 看菜品 / BACK 返回」；`ZONE_EMPTY` 为「OK 回推荐 / BACK 返回」；但 `zoneOf(view == null)` 及未命中分支直接回 `ZONE_GRID`，空态（收藏 / 最近清空后或空列表首次进入）在焦点尚未落到空态按钮前，提示条仍会显示网格卡片键位「方向键 浏览 / 选择 · OK 查看详情 · 长按 OK 收藏/取消收藏 · ▼ 到底继续加载」。
- **修法**：
  - `CollectionHints.effectiveZone(zone, listEmpty)`（纯函数）：`listEmpty && zone != ZONE_NAV` → `ZONE_EMPTY`，顶栏导航区保持 `ZONE_NAV`；
  - `CollectionActivity`：新增 `isListEmpty()`（`!::grid.isInitialized || grid.items.isEmpty()`）；`zoneOf(view)` 结果经 `effectiveZone` 折算；`updateHintBar()` 取 `effectiveZone(hintZone, isListEmpty())` 后再出文案；`refresh()` 末尾按 `zoneOf(currentFocus)` 重算 `hintZone` 并刷新提示条（空 ↔ 满切换即时切换）；`buildContent()`（换模式重建）先把 `hintZone` 复位 `ZONE_GRID`，避免沿用上一模式残留区域。
  - 满态网格键位（含「长按 OK 取消收藏 / 收藏·取消收藏」）与 `ZONE_NAV` / `ZONE_HEADER` / `ZONE_EMPTY` 文案本身不变。

### 3. 测试 / 构建
- `MiscScreensTest` 13 → **15 条全绿**：新增 `vc30ClearFavoritesCopyIsSingularFriendly`（设置页 N=1 / N=3 / N=12 文案、无「全部 1 道」、不再硬编码旧串、标题/按钮/默认焦点/回触发焦点不变；收藏 / 最近页 N=1 / N=5 两例）与 `vc30EmptyCollectionHintsDropCardKeys`（`effectiveZone` 满态原样 / 空态折算 `ZONE_EMPTY`；空态提示只剩 OK 回推荐 / BACK 返回，无「长按 OK」「▼」「查看详情」「收藏」；`ZONE_NAV` vc29 四条文案锁定；满态网格卡片键位锁定；源码护栏 `zoneOf` / `updateHintBar` / `refresh` / `buildContent` 折算点）；同步 `collectionAndSettingsPagesUseTopNav` 的提示条文案断言为 `CollectionHints.effectiveZone(hintZone, isListEmpty())` + `CollectionHints.hints(zone, hasMore, isFavorites)`。
- 验证：`:app:testDebugUnitTest --tests *MiscScreensTest :app:assembleDebug` → **BUILD SUCCESSFUL**（`MiscScreensTest` tests=15 failures=0 errors=0 skipped=0；APK `app/build/outputs/apk/debug/app-debug.apk` 41,978,135 B @ 2026-12-24 10:53:37）；日志 `build-logs\we-vc30.log`。
- 遗留：未操作盒子未截图；主盒复验点 —— 设置页仅 1 道收藏时点「清空收藏」弹窗读作「将删除 1 道收藏，操作不可撤销。」、多道仍为「将删除全部 N 道收藏…」；收藏 / 最近清空后空态提示条为「OK 回推荐 · BACK 返回」（焦点在顶栏时为导航四条），无「长按 OK」残留；有菜品时网格提示条仍有「长按 OK 取消收藏 / 收藏·取消收藏」。

---

## v0.5.1 vc30 · Worker WC：详情 Hero 长菜名自适应缩号（QA-VC28-11）

> 问题：详情 Hero 菜名固定 52 设计 sp + `maxLines=1` / `ellipsize=END` / `maxWidth=430` 设计 dp，8 字以上中文菜名被截成「澳门湿版免治…」（374 道中 13 道）。写作用域：`DetailActivity.kt`、`ui/DetailContent.kt`、`DetailContentTest.kt`、`PROGRESS.md`、`build-logs/wc-vc30.log`；未改 versionCode / 其它页面 / 数据 / 印章与分类小景尺寸；未 git、未操作盒子。

### 1. 修法（照首页 `HomeContent.cardNameSp` 思路做 detail 版）

- `DetailContent` 新增常量与纯函数（JVM 单测可跑）：
  - `TITLE_BASE_SP = 52f`、`TITLE_MIN_SP = 34f`、`TITLE_SHRINK_STEP_SP = 0.5f`、`TITLE_LETTER_SPACING = 0.06f`、`TITLE_MAX_WIDTH_DP = 430f`、`TITLE_FIT_SAFETY_DP = 4f`；
  - `titleWidthDp(name, sp)`：按 Android 实际排版保守粗估——中文 / 全角 1.0 em、拉丁与数字 0.56 em、空格 0.28 em、`·` 0.4 em、其余 0.6 em，字距按 `name.length` 个计（含末字，与首页一致）；
  - `titleSpFor(name, maxWidthDesign = TITLE_MAX_WIDTH_DP)`：从 52 设计 sp 起逐 **0.5** 缩，直到预估宽 ≤ `430 − 4`（4dp 余量防字形 advance 舍入 / 回退字体贴边被椭圆化）；下限 **34 设计 sp**；缩到下限仍放不下（约 >12 字）才返回 34 交给 `ellipsize=END` 兜底。
- `DetailActivity.buildTitleRow`：`val titleSp = DetailContent.titleSpFor(recipe.name, TITLE_MAX_WIDTH_DP)`，菜名 TextView `designTextSize(titleSp)`（初始仍 `textView(recipe.name, TITLE_SP, …)`，随后覆盖）；字距改走 `DetailContent.TITLE_LETTER_SPACING`（= 0.06）；其余全部保留：`maxLines=1`、`ellipsize=END`、`maxWidth = dp(TITLE_MAX_WIDTH_DP)`、`serifBold`、`ink`、`nameGroup` + 弹簧显式 `height = dp(1f)`、25dp `seal_shi`（非焦点装饰）、52dp 分类水彩小景（非焦点装饰）。
- 宽度预算：标题列宽 = 960 − 48×2 −（290 + 5×2）− 20 = **544 设计 dp**；标题行占 430（菜名）+ 10（印章间距）+ 25（印章）+ 52（小景）= **517 ≤ 544**（弹簧余 27dp），印章 / 小景不被挤掉。

### 2. 13 道长名结果（374 道全量）

| 字数（中文） | 数量 | 最终 sp |
|---|---|---|
| 10 字（烤箱版巴斯克芝士蛋糕 / 空气炸锅脆皮现腌炸鸡 / 酸梅汤（半成品加工）） | 3 | **40.0** |
| 9 字（炒土豆和胡萝卜蒸菜 / 澳门湿版免治牛肉饭） | 2 | **44.5** |
| 8 字（微波炉腊肠煲仔饭 / 无厨师机蜂蜜面包 / 空气炸锅照烧鸡饭 / 奥尔良风味烤鸡腿 / 金针菇日本豆腐煲 / 巴基斯坦牛肉咖喱 / 电饭煲三文鱼炊饭 / 西红柿土豆炖牛肉） | 8 | **50.0** |

- 13 道长名最终 sp 区间 **40.0–50.0 设计 sp**；374 道全部预估宽 ≤ 426 ≤ 430，单行完整显示不省略；≤7 字短名保持 52 设计 sp。
- 混合名 `Mojito莫吉托`（6 拉丁 + 3 汉字）宽 358.8 ≤ 430 → 保持 52.0 设计 sp。

### 3. 测试 / 构建

- `DetailContentTest` 43 → **45 条全绿**（原 43 条回归全保留）：
  - 新增 `heroTitleAutoShrinksSoAll374NamesFitWithoutEllipsis`：遍历 374 道断言 `titleSpFor` 宽 ≤ 430、字号在 34–52、步长 0.5、触发缩号恰 13 道；代表例断言 10 字 → 40.0、9 字 → 44.5、8 字 → 50.0、Mojito莫吉托 → 52.0；下限行为（13 字 → 34 且宽 > 430 交 END；11 字仍能放下）；
  - 新增 `detailTitleRowUsesAdaptiveTitleSpAndKeepsSealSceneAndTinySpacer`：源码护栏——缩号走 `DetailContent.titleSpFor(recipe.name, TITLE_MAX_WIDTH_DP)`、`designTextSize(titleSp)`、字距 0.06、END / maxWidth 430、印章 25 / 间距 10 / 小景 52、弹簧 `height = dp(1f)`、装饰图不可聚焦、标题行 517 ≤ 列宽 544。
- 验证：`DetailContentTest` → **BUILD SUCCESSFUL，tests=45 failures=0 errors=0 skipped=0**；`:app:assembleDebug` → **BUILD SUCCESSFUL**（APK 41,963,171 B @ 2026-12-24 11:12:16，sha256 `6ea84b89bf69cef27844faa0df403fca15a9285f4dacf76ff8ae351ca401de33`）；日志合并 `build-logs\wc-vc30.log`。
- 遗留：未操作盒子未截图；主盒复验点 —— 「澳门湿版免治牛肉饭」详情 Hero 完整单行显示（44.5 设计 sp，无「…」），「烤箱版巴斯克芝士蛋糕」40 设计 sp 同样完整，25dp 印章与 52dp 分类小景仍在原右侧位置不被挤掉，标题行高度与 vc28 一致（弹簧仍 1dp，不撑高首屏）。

---

## vc30 · Worker WA：冷启动首屏内容就绪（QA-VC28-06：1.35s 首帧 → 5.3s 内容可见 → 目标 ≤2.5s）

> 依据：QA-A-after 实测 vc29 冷启 `am start -W TotalTime` 1345ms（加载页出现），但首屏可见内容（顶栏 + Hero + 一桌菜 + 30 分钟内首行卡）在 ~4–5s（加载页「正在加载菜谱…」持续到 ~5.3s）。写作范围：`data/RecipeRepository.kt`、`data/HowToCookModels.kt`、`data/MenuPackRepository.kt`、`HowToCookApplication.kt`、`ui/Fonts.kt`、`ui/RecipeCoverView.kt`、`logic/TonightPicker.kt`、`MainActivity.kt`、`assets/data/home-index.json`（新增）、`tools/gen_home_index.py`（新增）、`test/.../data/HomeIndexTest.kt`（新增）、`test/.../ui/UiComplianceTest.kt`（断言同步 + vc30 护栏）、本段 PROGRESS、`build-logs/wa-vc30.log`。未改 versionCode（仍 29）、未 git、未操作盒子。

### 1. 根因：1.35s → 5.3s 主线程在等什么

- **活动包解析把全量 JSON 解析塞进了启动链路**：`HowToCookApplication.repository`（`ensureActive()` → `MenuPackRepository.loadActiveRepository`）会 `repo.preload()` 完整解析 4 个 JSON（recipes.json 3.0MB 61% 是 steps/calculation/ingredients，双线程也要 ~1.58s），且 `Application.onCreate` 预热线程与 `MainActivity.loadData()` 的 IO 协程都卡在这一个 `Lazy` 上；主线程 1.35s 首帧时后台 4 条重线程（全量解析 2 条 + 字体 + 底图 + Glide）把 TV 盒 CPU 吃满。
- **全量解析完成后主线程一次性构建整页**：`buildContent()` 同步建 5 个场景行 × 10 张卡 = 50 张卡（~500+ View，含 50 个 `RecipeCoverView` + 50 个 `PlaceholderCoverView` + 100+ 个 Noto 宋体 TextView）、Hero、一桌菜 3 卡、小技巧行；同时同步发起 **29 个 Glide 请求**（Hero 1 + 桌菜 3 + 每行前 5 张 ×5）；再叠一整页 layout/measure/draw 与字体首用——合计 2.5–3.5s（TV 盒主线程）。
- **字体预热单线程队列**：`Fonts.warmUp` 原先在一条线程里顺序解析 serifSemiBold → serifBold → **6.3MB ZCOOL tagline**；而首屏 `buildContent()` 里 `TopNavBar` 一上来就要 `serifBold` + `tagline`，主线程在字体锁上等最慢的 6MB 字体。
- **小技巧行依赖 tips**（153KB JSON，随全量解析才可得），首屏路径也被它拖着一起等。

### 2. 修法（a + b + c 组合）

- **(a) 首页轻量索引 + 延迟全量**：
  - 新增 `tools/gen_home_index.py` → `assets/data/home-index.json`（374 条、235,522 B，只含首页字段：id / name / category / categoryName / summary / difficulty / calories / estimatedMinutes / coverStatus / cover.file / cover.fullFile / tags / tools / airFryer；不含 steps / ingredients / calculation / search-index / tips，体积 3.0MB → 0.23MB）。
  - `RecipeRepository.preloadHome()`：有索引时仅解析 home-index + placeholder（~50ms 级）并映射成轻量 `Recipe`（与全量同序同 id；`airFryer` 命中记入 `searchText`，与 `RecipeFilters.mentionsAirFryer` 口径完全一致——单测逐条比对）；无索引（外部数据包）/ 索引异常回退完整目录（`HomeCatalog.complete = true`）。新增 `homeRecipes()` / `homeRecipeCount` / `homePalettes()` / `homeRecipeById()` / `homeRecipesByUids()`；`recipeCount` 改走轻量计数；全量 `preload()` 与 `loadCatalog()` 双线程解析保持原样不动。
  - `MenuPackRepository.loadActiveRepositoryFast()`：活动包解析只做清单 / 结构校验并打开仓库，不在启动链路解析 JSON；外部包内容损坏时 `HowToCookApplication.fallbackFromBrokenActivePack()` 回退内置包（同旧回落语义）；切包 / 回滚仍走完整版 `loadActiveRepository`。
  - `Application.onCreate` 预热线程改成 `repository.preloadHome()`；**全量解析（3MB recipes.json + search-index + tips）推迟到首屏内容帧绘制之后**由 `MainActivity.startFullCatalogIfNeeded()` 在 IO 后台补，完成后才渲染今日小技巧行。
- **(b) 首屏只建首屏**：`buildContent()` 只同步建「顶栏 + Hero + 一桌菜 + 第 1 个内容行（30 分钟内）」；其余 4 行由 `appendNextSceneRow()` 在首帧后**每帧补 1 行**（`homeScroll.postOnAnimation`），不再一次性建 50 张卡；小技巧行等全量数据就绪（`tipReady`）后渲染，`renderTipRow` 在 `!tipReady` 时直接 return（不阻塞主线程）。
- **(c) 封面 Glide 延后**：`RecipeCoverView.bind(..., deferImage)` 首帧前只绑占位剪影（`pendingUri`），`MainActivity.deferCovers` 控制；首屏内容帧绘制后 `flushDeferredCovers()` 统一 `startPendingImage()`（Hero / 桌菜 / 行卡）；行滚动 / 聚焦懒绑仍即时请求。
- **字体并行**：`Fonts.warmUp` 拆两线程——`howtocook-font-tagline`（6.3MB ZCOOL）与 `howtocook-fonts`（先 Noto Bold 后 SemiBold）并行，顶栏不再排在 6MB 字体后面。
- **测量日志**：`MainActivity` 关键节点 `Log.i("HowToCookStartup", "... sinceProcessStart=NNNms")`：`home_data_ready` / `home_content_first_frame`（首屏内容帧 OnPreDraw）/ `home_deferred_rows_done` / `home_full_catalog_ready`；QA 可 `adb logcat -s HowToCookStartup` 对照 `am start -W` 与截图。
- **加载页**：保留原居中「正在加载菜谱…」文案（`loadingView` 结构与断言未动），不强制骨架。

### 3. 预期收益（主盒实测前推算）

- 首屏数据等待：~1.58s 全量解析 → ~0.05–0.2s 轻量索引（省 ~1.4s，且 Application 启动不再被 2 条 JSON 线程抢 CPU，首帧 1.345s 亦应前移）。
- 首屏主线程构建：50 卡（~500+ View）+ 29 个 Glide 请求 → 11 卡（顶栏/Hero/桌菜 3 卡/首行 10 卡）+ 占位（0 个 Glide 请求），build+layout 省 ~1.5–2.5s。
- 两项叠加后预计首屏内容帧（顶栏 + Hero + 一桌菜 + 30 分钟内首行卡）落在 **~1.0–1.8s**（≤2.5s 目标；以主盒 3 次冷启中位 + `HowToCookStartup` 日志为准）。其余 4 行与小技巧在之后数帧 / 全量就绪后补齐（均在首屏之下，不影响首屏可见内容）。

### 4. 测试 / 构建

- 新增 `HomeIndexTest`（4 条）：home-index 与 recipes.json 同序同 id；374 条首页字段（name/category/summary/difficulty/calories/minutes/cover/uid/tags/tools/placeholderGlyph/hasCover/mentionsAirFryer/dishMeta/heroFacts）逐条一致；5 个场景行命中数与顺序一致（空气炸锅 10 道）；`preloadHome()` 轻量路径 + 外部包无索引回退完整目录。
- `UiComplianceTest` 同步：vc29 预热断言改成 `preloadHome()` + 字体两线程；新增 `vc30ColdStartFirstScreenContentReady` 源码护栏（索引资产 / 轻量接口 / 快速包解析 / 首屏只建首行 / 封面延后 / 首帧后全量 / 小技巧守卫）；`RecipeCoverView.bind` 签名正则允许可选 `deferImage`。
- `HomeContentTest` 既有断言全部保留未改（首屏行构建串、`shouldPreloadDish`、`deferImage` 加在参数尾部不破坏三段 override 字符串断言）。
- 全量 `:app:testDebugUnitTest`：**33 套件 / 322 条 / 0 failures / 0 errors / 0 skipped，BUILD SUCCESSFUL**（含本人工件 4+1 条与并行工人的新增行；vc29 基线 311 条全绿）。日志 `build-logs/wa-vc30-test.log`。
- `:app:assembleDebug`：**BUILD SUCCESSFUL**，APK `app/build/outputs/apk/debug/app-debug.apk` **41,963,171 B @ 2026-12-24 11:12:16**，entries=1471，已核对 `classes5.dex` 含完整 `MainActivity` 及 `HowToCookStartup`/`home_data_ready`/`home_content_first_frame`/`appendNextSceneRow`/`startFullCatalogIfNeeded`，`classes6.dex` 含 `home-index.json` 路径，资产 `assets/data/home-index.json` 235,522 B。日志 `build-logs/wa-vc30.log`。
- 说明：期间同目录并行工人（wc / wd / we）同时跑 Gradle，曾把增量 dex 输出与 Kotlin 增量缓存写乱；本人工件最终做了一次 `:app:clean` 后重新全量编译 / 单测 / 打包，以上数字与 dex 核对均来自 clean 后的干净产物。
- 遗留：主盒实机 3 次 force-stop → `am start` 复测首屏内容出现时间（`adb logcat -s HowToCookStartup` 看 `home_content_first_frame sinceProcessStart=…ms`，或 100ms 截图法）；确认 Hero 封面在首帧后 ~100–300ms 内换上（首帧先画占位剪影）。
