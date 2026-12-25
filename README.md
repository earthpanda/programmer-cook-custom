# HowToCook TV

把 [HowToCook](https://github.com/Anduin2017/HowToCook)（Unlicense）的 **374 道菜谱** 做成遥控器好用的 Android TV 应用：离线优先、1080p、10-foot 界面。

- 包名：`com.yexingyu.howtocook.tv`（minSdk 26 / targetSdk 35）
- 当前版本：**`0.5.0-dev`（versionCode 54）**
- 视觉：**「宋韵食帖」** 暖纸 `#F5EFE3` + 朱砂 `#B0422A` + 墨 `#2A1C12` + 宋体标题 + 水彩分类图标 + 印章；GenTV 面板为深色墨瓷/暖暮胡桃整屏

## 功能

- **推荐首页**：今晚吃什么（Hero：看做法 / 换一道，按日期种子每天换）＋ 一桌菜 / 按场景找（30 分钟内、新手友好、空气炸锅、早餐、汤与粥）＋ 今日小技巧
- **分类**：10 个分类 + 筛选（时间、难度、新手友好、空气炸锅）+ 连续滚动网格
- **收藏 / 最近**：4 列滚动网格，长按 OK 收藏；**遥控器 MENU 键清空**（弹确认框）
- **搜索**：落地页（分类磁贴 / 热门词 / 最近在看）+ 26 键 QWERTY 软键盘；支持全拼、首字母、精确命中大图卡与「其他相关」；选中候选后收键盘并直接把焦点落到命中菜品卡
- **详情**：Hero 封面 + 菜名自适应缩号 + 难度/热量/时间/简介 +「加入今晚菜单」「收藏」；两栏「必备原料 / 操作步骤」（各自滚动、栏头吸顶、步骤高亮）
- **设置**：应用信息 / 数据包（可回滚内置包）/ 检查更新 / 清空最近与收藏
- **焦点**：全站只有一个 3px 暖橙焦点环（不放大），按元素尺度分档
- **GenTV 面板**：GHCP1 声明式 `layout`（`template=layout`，1148×420dp 画布），整屏背景随 App 切换，10 个可点入口（今晚主推、今日推荐、最近观看、我的收藏、全部菜谱、寻味搜索、4 分类）；旧宿主回退 `media_grid` / `media_row`

## 构建 / 安装

```powershell
$env:JAVA_HOME='C:\Android\jdk17\jdk-17.0.21.1+2'; $env:ANDROID_HOME='C:\Android\sdk'
gradlew.bat --no-daemon --console=plain --offline -Pkotlin.incremental=false -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest :app:assembleDebug
adb install -r -g -t app\build\outputs\apk\debug\app-debug.apk
```

依赖全部在本地 Gradle 缓存中，可离线构建；`local.properties`、keystore 不入库。

## 数据与素材

- 菜谱内容：HowToCook（Unlicense，374 道），固定四节结构
- 菜品封面：随包 480×270 / 960×540 WebP，逐图许可见 `app/src/main/assets/data/attribution.json`
- 字体：Noto Serif SC（OFL）、ZCOOL XiaoWei（OFL，见 `assets/fonts/OFL-ZCOOLXiaoWei.txt`）
- 图标与装饰：应用自绘 / Gemini 生成（无第三方版权）
- 本应用仅做展示与聚合；菜谱文字版权归原作者与 HowToCook 贡献者
