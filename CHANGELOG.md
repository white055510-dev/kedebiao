# 课的表 · 更新日志

> 版本：**3.621**（versionCode 90）
> 基线：基于开源项目 [WakeUp 课程表](https://github.com/YZune/WakeupSchedule_Kotlin)（Apache 2.0）改造
> 本文档记录本改造版自 **2026-12-06** 起的全部功能变更与 Bug 修复，按时间倒序；第二部分是 Bug 档案（现象 / 根因 / 修复），排查同类问题时可直接查表。

---

## 一、版本更新

### 2026-12-09（深夜）：开源到 GitHub

仓库地址：https://github.com/white055510-dev/kedebiao （public，Apache-2.0）

#### 1. 公开前清理仓库内敏感信息
- `app/build.gradle`：删除硬编码的 `keyAlias` / `keyPassword` / `storePassword` / `storeFile`，改为读取根目录 `secrets.properties`；文件不存在时 release 包不签名，debug 不受影响。
- `App.kt`：AppCenter 密钥从明文中移除，改由 `BuildConfig.APPCENTER_SECRET` 注入，未配置时不启动崩溃上报。
- `gradle.properties`：注释掉本机的 `org.gradle.java.home`（原值指向作者机器的 JDK 路径，会让其他人构建直接失败）。
- 新增 `secrets.properties.example` 作为模板；`secrets.properties`、`local.properties`、`*.jks` 全部加入 `.gitignore`。

#### 2. 联系作者改为两个邮箱 + Issues
- 侧栏「吐个槽」与选学校页 ⚠️ 原先各写一份 `AlertDialog`，现合并为共用组件，只维护一处。
- 新增 `utils/ContactDialog.kt` + `res/layout/dialog_contact.xml`：三行可点条目 —— QQ 邮箱 `357221851@qq.com`（点击复制）、Gmail `white055510@gmail.com`（点击复制）、GitHub Issues（点击打开浏览器）。
- 整行可点而非只有按钮，`contentDescription` 设为完整邮箱，读屏软件能念出来。
- `Const.kt` 新增 `URL_GITHUB_REPO` / `URL_GITHUB_ISSUES`。

#### 3. 开源配套文档
- `README.md` 重写：功能清单、与上游的差异对照表、编译环境与步骤、目录结构、数据与隐私说明、已知限制。
- 新增 `NOTICE`：按 Apache 2.0 第 4 条保留原作者 YZune（杨增）署名，并列出本项目对原作品的修改。
- 新增 `.gitattributes`：`gradlew` 强制 LF，避免 Windows 克隆后在 Linux/macOS 上执行报 `$'\r'`。
- `.gitignore` 重写，补齐 `.idea/`、密钥文件、打包产物。

#### 4. 发布可安装的 Release 包
- 打 `assembleGoogleRelease`（`minifyEnabled` + `shrinkResources`），APK 由 6.8 MB 降到 3.5 MB。
- 因仓库不含正式签名证书，release 包临时用调试证书签名，挂到 GitHub Releases（tag `v3.621`）供直接下载。
- 由此带来的限制已写进 README 与 Release 说明：与商店版签名不同，**不能覆盖升级**，安装前需备份并卸载旧版。
- 真机验证：release 包覆盖安装在原调试包之上（同一调试证书），课表、天气、课程数据均正常；联系作者弹窗（含两个邮箱）在混淆后的包中排版无异常。

---

### 2026-12-09（下）

#### 1. 主页日期右侧新增天气
- 位置：`12月9日` 右边，显示「图标 + 当前温度 + 今日区间」，例如 `☁ 3° 3°~7°`。
- 方案：**手动选城市**（不申请定位权限），数据源 `api.open-meteo.com`（免费、无需 key）。
- 交互：未设城市时显示淡淡的「天气」占位，点击进选择页；设好后点击弹详情（天气描述 / 现在温度 / 今日区间 / 更换城市）。
- 刷新：有缓存先显示，30 分钟内不重复请求；请求失败或无网**静默处理**，不弹错误、不占位留白。
- 新增文件：
  - `weather/WeatherCity.kt`（约 110 个城市 + 经纬度 + 搜索）
  - `weather/WeatherRepo.kt`（网络请求 4s 超时、缓存、WMO 代码 → 图标/描述映射）
  - `weather/WeatherCityActivity.kt` + `activity_weather_city.xml` + `item_weather_city.xml`
  - `res/drawable/ic_weather_{sun,partly,cloud,rain,snow,thunder,fog,moon}.xml`（8 个描边矢量图标，颜色跟随课表文字色）
- 改动文件：`ScheduleActivityUI.kt`（weatherGroup 及其约束）、`ScheduleActivity.kt`（refreshWeather / bindWeather / applyWeatherColor / 详情弹窗）、`ids.xml`、`Const.kt`（新增 `REQUEST_CODE_WEATHER_CITY = 110`）、`AndroidManifest.xml`

#### 2. 添加/编辑课程页返回不再二次确认
- 原来按返回会弹「真的不保存吗？那再按一次退出编辑哦」，现在直接退出。
- 改动：`course_add/AddCourseActivity.kt`，删除 `exitBy2Click()`、`isExit` 字段及三个无用 import，`onBackPressed()` 直接 `finish()`。

#### 3. 上课提醒：深色大卡片通知 + 真免打扰
- 通知样式按正版一比一复刻：深色圆角大卡片、白色标题「20 分钟后上课」、副标题课程时间地点、底部两个胶囊按钮（预约免打扰 / 我知道啦）。
- 「预约免打扰」不再是摆设：点击后真正写入系统勿扰策略，课程结束后自动恢复原状态。
- 新增/改动：
  - `notification_remind.xml`、`notification_remind_compact.xml`（大卡 + 折叠两套布局，折叠态高度受限必须拆）
  - `notification_card_bg.xml`、`notification_pill_bg.xml`、`notification_dots_tile.xml`
  - `SilenceActionActivity.kt`（用 Activity 承载按钮点击，绕开广播失效）
  - `RemindWakeActivity.kt`（透明主题点亮屏幕，保证息屏时锁屏可见）
  - `CourseRemindReceiver.kt`（`applySilence` / `restoreDnd`）
  - 通知渠道换为 `schedule_reminder`（IMPORTANCE_HIGH + LOCKSCREEN_VISIBILITY_PUBLIC）

#### 4. 高级设置新增三项
- 「测试提醒通知」：60 秒后走真实闹钟链路发一条，用于验证权限/渠道是否正常。
- 「提醒状态」：显示「已排 N 条提醒，覆盖到 M 月 d 日」，点击可立刻重排。
- 「锁屏通知显示」：直达系统的锁屏通知设置。

---

### 2026-12-09（上）

#### 1. 上课提醒脱离桌面小部件
- 原来必须添加「日视图小部件」才会排闹钟；现在独立运行，`CourseRemindReceiver` 自己查库、自己排。
- 排程窗口 **3 天**，每天 00:10 心跳自动往后滚动，开机（`BootReceiver`）、覆盖安装（`MY_PACKAGE_REPLACED`）、回到主页（`onStart`）都会重排。
- 闹钟类型改用 `setAlarmClock`，解决 ColorOS 上 `setExactAndAllowWhileIdle` 被降级到 45 秒~1 小时窗口导致的迟到问题。
- 删除 `TodayCourseAppWidget` 里旧的排程与通知逻辑，避免同一节课弹两次。

#### 2. 长按课程拖拽换位置
- 长按卡片 → 抬起影子跟随手指 → 松手落点即保存，无需二次确认。
- 实现要点：影子拖动（Bitmap 快照 + 顶层 overlay）、禁止父 ScrollView 拦截、节次按 `行高 = itemHeight + marginTop` 反算。
- 涉及：`ScheduleFragment.kt`（startDrag / moveDrag / endDrag / resolveDropTarget）、`ScheduleViewModel.kt`、`CourseDao.kt`（`updateCoursePosition`）。

#### 3. 时间轴排版 + 行高调整
- 时间轴改为「节次数字在上，开始/结束时间小字紧贴其下，整体垂直居中」，字号 8~8.5dp、透明度 62%。
- 行高 `itemHeight` 56 → 64dp（含小部件），存量课表用一次性标记 `bumped_item_height_to64` 自动抬升。

#### 4. 选择学校页精简
- 删除说明文字「如何正确选择教务类型」、列表里的 ⭐ 分组（帮助/自动识别/上次记录）与「通」分组（6 个通用类型）。
- 下拉菜单新增「旧强智」；说明文案改为「本APP没有收录所有学校，可自行在下面搜索框搜索本校教务系统……如有问题，请点击：⚠️」。
- 点 ⚠️ 弹出与侧栏「吐个槽」一致的邮箱联系对话框。

---

### 2026-12-08

- **自动识别教务类型**：新增「自动识别（推荐）」选项，按页面关键字（正方 / 强智 / URP / font 课格）依次尝试解析器，取第一个非空结果；搜索网址路径的默认选项也改为自动识别。
- **新增 font 课格解析器** `FontTableParser.kt`：兼容 `<font>课程名</font><br>教师<br>1-9[1-2]<br>教室` 这种二次开发页面（原正方解析器只认 `Table1`，该校只解析出 4 门课）。
- **正方解析器不再依赖固定 id**：`Parser.findCourseTable()` 按「星期表头 + 节次正则 + 行列数」打分挑选表格。
- 导入失败时把 HTML 存到 `getExternalFilesDir/debug/last_import_source.html`，错误提示显示真实异常信息，便于定位。

### 2026-12-07

- **学校列表联网搜索**：顶部常驻搜索框，输入网址直接打开，输入学校名走 Bing 搜索；可选教务类型。
- **学期开始日期改为三列滚轮**（年/月/日），替换系统日历弹窗，日数随年月联动、支持闰年。
- **新手教程提示框放大**（240 → 280dp），新增「跳过」按钮，可一键结束整段引导。
- **工程升级以支持新版 Android Studio**：AGP 3.5.3 → 7.1.3、Gradle 5.4.1 → 7.2、Kotlin 1.3.61 → 1.6.21、compileSdk 29 → 34、Room 2.2.3 → 2.4.3。

### 2026-12-06

- **清除苏大相关全部内容**：`suda_life` 模块、苏大教务导入分支与学校条目、`SudaBean`、4 个苏大布局、侧栏「苏大生活」入口及相关设置项、关于页苏大社团介绍。
- **清除联系方式**：微博、QQ 私聊、QQ 公众号、微信公众号、QQ 群、申请适配表单里的 QQ 字段；保留 support.qq.com 反馈入口（后改为邮箱弹窗）。
- **移除捐赠与申请适配**：捐赠页/首次启动捐赠弹窗/支付宝账号与付款码/付费解锁文案；申请适配整包及相关入口。
- **修复主题「跟随系统」**：API 23–28 原来用 `MODE_NIGHT_AUTO_BATTERY`（只有省电模式才变深色），改为 `MODE_NIGHT_FOLLOW_SYSTEM`。
- **导入走 CSV 半自动路线**：Excel 导入改 UTF-8 优先解码、CSV 解析兼容周次列逗号分段、内置 `assets/course_template.csv`、模板按钮从失效网盘链接改为复制到剪贴板；另附本机小工具 `E:\Kedebiao\课表转CSV工具.html`。

---

## 二、Bug 档案（现象 → 根因 → 修复）

### 导入相关

| # | 现象 | 根因 | 修复 |
|---|---|---|---|
| 1 | 点了导入没有任何课 | 内置学校条目 URL 为空、类型写错（正方老结构）；后端 `i.kede.fun` 502 | 修正学校条目 URL/类型，改走 CSV 与自动识别路线 |
| 2 | 导入报 `getElementsByTag` 空指针 | `QzParser` 强依赖 `#kbtable`，新版页面没有该 id | 找不到 id 时按 `div.kbcontent` 扫描所有 `<table>`，找不到抛友好提示 |
| 3 | 正方页面导入报「没有找到课表」 | `getElementById("Table1")` 返回 null（该校表格 id 是 `mytable`） | 新增 `findCourseTable()` 特征扫描，两个正方解析器改用它 |
| 4 | 课程名显示成 `<font style="...` | 用 `substringAfter("\">")` 只认 `<a>` 标签 | 先用 `@@BR@@` 占位替换 `<br>`，再用 `Jsoup.parse().text()` 取纯文本 |
| 5 | 12 门课只导入 4 门 | 老解析器不认 `<font>` 课格结构 | 新增 `FontTableParser`，按 `<font>` + `<br>` 拆分字段 |
| 6 | 周三凭空多出周四的课 | `day = 列索引 - 1` 写死，但「上午/下午」单元格 rowspan 合并导致各行 td 数不同（9 或 8） | 新增 `findMondayColumn()`，按行内「一二三四五」定位周一列再算 day |
| 7 | 导入成功但课表空白、顶部显示「非本周」 | 开学日期仍是默认 `2020-02-03`，算出来第 25 周 | 在设置里改学期开始日期（或当前周）；默认值逻辑待改 |
| 8 | 日期滚轮跨月闪退 | `NumberPickerView` 的 `setDisplayedValues` 会校验 `maxValue-minValue+1 <= 数组长度`，旧 maxValue=30 配 28 天数组直接抛异常 | displayedValues 固定为 1..31，只通过 `setMaxValue` 限制可选天数 |
| 9 | 登录后提示「账号密码错误」 | 默认伪装 PC UA 导致教务识别异常，实际是网页自己报的错 | 强化注意事项文案；页面加载后检测验证码元素并提示，不改默认 UA |

### 课表界面相关

| # | 现象 | 根因 | 修复 |
|---|---|---|---|
| 10 | 长按拖拽不跟手 | ①每天栏 `clipChildren=true` 裁掉横向移出的卡片 ②卡片在 ScrollView 内，纵向移动被当滚动拦截 ③直接改原卡片位移会被兄弟列盖住 | 改为影子拖动：Bitmap 快照 + 顶层 overlay，`requestDisallowInterceptTouchEvent(true)`，原卡片降透明度占位 |
| 11 | 时间轴太挤，上下格时间贴在一起 | 开始时间 `gravity=TOP`、结束时间 `gravity=BOTTOM`，被拉到格子边缘 | 改为竖向容器整体居中，字号降到 8~8.5dp、透明度 62% |
| 12 | 行高改 64dp 后没生效 | 迁移在 `App.onCreate` 异步执行，与 Activity 读表存在竞态，内存旧值写回覆盖 | 改到 `ScheduleActivity.initTheme()` 里按标记抬升，再落库 |
| 13 | 查数据库以为迁移没生效 | Room 默认 WAL 模式，只拷 `.db` 看不到最新写入 | 连 `-wal`、`-shm` 一起拷出再查 |
| 14 | 添加课程页返回要点两次 | `exitBy2Click()` 的双击退出逻辑 | 直接 `finish()`，删除提示条 |

### 上课提醒相关

| # | 现象 | 根因 | 修复 |
|---|---|---|---|
| 15 | 开了提醒但当天没有任何反应 | 只排「当天且未开始」的课，且只在打开 App 时排；课都上完了就一条闹钟都没有 | 改为滚动窗口（3 天）+ 每日 00:10 心跳 + 开机/覆盖安装/回主页重排 |
| 16 | 提醒比课程时间晚约 1 分钟 | ColorOS 把 `setExactAndAllowWhileIdle` 降级成 45 秒~1 小时窗口 | 改用 `setAlarmClock`（windowLength=0），实测准点；代价是状态栏出现闹钟图标 |
| 17 | 通知卡片完全不显示 | RemoteViews 不支持裸 `<View>` 标签，自定义布局解析失败 | 全部换成 `ImageView` + bitmap tile 画圆角/胶囊 |
| 18 | 通知折叠态卡片底部被裁 | 折叠态可用高度远小于展开态 | 拆成 `notification_remind_compact.xml` 与 `notification_remind.xml` 两套 |
| 19 | 通知上的按钮点了没反应 | ColorOS 自定义通知布局里按钮的 PendingIntent 广播被拦 | 按钮改由 `SilenceActionActivity` 承载（Activity 跳转可靠） |
| 20 | 测试提醒显示的时间对不上 | 提示文案用了「现在 + 提前分钟」但和真实触发时刻不一致 | 显示时间统一按「触发时刻 + 提前分钟数」反推 |
| 21 | 提醒可以连续点很多次 | 没有节流 | 入口加 1.5 秒节流 + 重复请求忽略 |
| 22 | 息屏时锁屏不显示卡片 | ①系统级「锁屏/横幅/铃声/振动」四个开关被关 ②全屏意图未授权 | 手动打开系统开关、授权全屏意图；新增 `RemindWakeActivity` 点亮屏幕 + 渠道改为 PUBLIC |

### 天气相关

| # | 现象 | 根因 | 修复 |
|---|---|---|---|
| 23 | 编译报 `Unresolved reference: gravity` | `LinearLayoutCompat.LayoutParams` 没有 `gravity`（只有 `LinearLayout.LayoutParams` 有） | 去掉子 View 的 params.gravity，靠父容器 `gravity=CENTER_VERTICAL` |
| 24 | 编译报 `Unresolved reference: LinearLayoutCompat` | `ScheduleActivityUI.kt` 原本没 import 该类 | 补 `import androidx.appcompat.widget.LinearLayoutCompat` |

---

## 三、构建与安装

```bash
# 编译（google 渠道，包名 com.baishihao.kedebiao.pro）
cd /e/Kedebiao/WakeupSchedule_Kotlin-master/WakeupSchedule_Kotlin-master
./gradlew assembleGoogleDebug

# 安装
"D:/Android/Sdk/platform-tools/adb.exe" install -r app/build/outputs/apk/google/debug/app-google-debug.apk
```

| 渠道 | 包名 | 产物 |
|---|---|---|
| google | `com.baishihao.kedebiao.pro` | `app/build/outputs/apk/google/debug/app-google-debug.apk` |
| huawei | `com.baishihao.kedebiao` | `app/build/outputs/apk/huawei/debug/app-huawei-debug.apk` |
| normal | `com.baishihao.kedebiao` | `app/build/outputs/apk/normal/debug/app-normal-debug.apk` |

注意事项：
- Git Bash 下 adb 的 `/sdcard/...` 会被转成 Windows 路径，需先 `export MSYS_NO_PATHCONV=1`。
- Windows 上 kapt 偶发 `CreateProcess error=206`（命令行过长），先 `./gradlew --stop`，再加 `-Pkotlin.compiler.execution.strategy=in-process` 重编。
- Kotlin 增量缓存偶尔损坏（`PersistentEnumerator storage corrupted`），删 `app/build/kotlin` 后重编。
- release 签名文件缺失（原配置指向 `/Volumes/Document/kedebiao.jks`），目前只能出 debug 包。

---

## 四、已知限制 / 待办

- **天气依赖外网**：`api.open-meteo.com` 不可达时天气静默不显示，可考虑增加备用接口。
- **天气城市需手动选**：不申请定位权限，未设置时只显示「天气」占位。
- **时间设置页仍二次确认**：`settings/TimeSettingsActivity.kt` 还保留「真的不保存吗」提示，与添加课程页行为不一致。
- **学期开始日期默认值**：新建课表仍是 `2020-02-03`，容易算出「非本周」导致误以为导入失败。
- **release 包无法构建**：缺 `.jks` 签名文件。
- **开机重排未做真机重启验证**：`BootReceiver` 代码已就位，尚未实际断电重启测试。
