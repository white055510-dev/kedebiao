# 课的表 (kedebiao)

> **长按拖拽调课 · 锁屏上课提醒 · 主页天气 · 免费开源**

一个干净、够用的安卓课程表 App：数据全在本地、无账号、无广告、不上传课表。
基于 [WakeUp 课程表开源版](https://github.com/YZune/WakeupSchedule_Kotlin)（Apache 2.0）改造，重做了上课提醒，加入长按拖拽调课与主页天气。

[下载 APK](https://github.com/white055510-dev/kedebiao/releases/latest) ｜ [Google Play](https://play.google.com/store/apps/details?id=com.baishihao.kedebiao.pro) ｜ [酷安](https://www.coolapk.com/apk/159120) ｜ [更新日志](CHANGELOG.md)

---

## 界面预览

**教务导入 · 自动识别教务类型，支持联网搜索本校教务系统**

<img src="screenshots/01-school-list.png" width="300" alt="选择学校：自动识别教务类型、联网搜索、输入网址直达">

**天气与反馈**

| 主页天气 · 手动选城市，不申请定位权限 | 联系作者 · 邮箱 + GitHub Issues |
|:---:|:---:|
| <img src="screenshots/02-weather.png" width="390" alt="天气详情：当前温度与今日区间"> | <img src="screenshots/03-contact.png" width="390" alt="联系作者：QQ 邮箱、Gmail 与 GitHub Issues"> |

## 功能

**课表**

- 周视图课表，左右滑动切换周次，支持 1~30 周
- 长按课程拖动即可换时间段 / 换星期，松手直接保存，无需进编辑页
- 单双周、连堂课、自定义节次时间、多套课表切换
- 时间轴按「节次数字 + 开始时间 + 结束时间」三行显示，一行看清上下课时间
- 主题色、深浅色模式（跟随系统）、课程背景、字体大小可调
- 桌面小部件：日视图 / 今日课程

**上课提醒（重点重做过）**

- 独立后台调度，不再依赖桌面小部件是否被添加
- 提前 5~60 分钟可调，滚动排未来 3 天的课，每天 00:10 自动重排，开机自动重排
- 锁屏上以深色大卡片弹出，显示课程名、地点、教师与「还有 20 分钟上课」
- 通知内可一键「预约免打扰」：上课期间自动静音，下课后恢复
- 点击通知点亮屏幕并直达课表

**导入**

- 从教务系统导入：强智、旧强智、正方、新正方、URP、新 URP，支持自动识别教务类型
- 学校列表内置常见高校并支持联网搜索，也可直接输入教务网址
- 支持 CSV 导入、从分享的课表文件导入、导出为图片 / CSV / ics 日历

**其他**

- 主页顶栏天气：手动选城市（不申请定位权限），显示天气图标、当前温度与今日区间，数据来自 [open-meteo](https://open-meteo.com/)
- 添加 / 编辑课程页返回即退出，不再有「再按一次」二次确认

## 与上游版本的差异

| 模块 | 改动 |
|---|---|
| 上课提醒 | 从桌面小部件的 `onUpdate` 里剥离为独立 `AlarmManager` 调度 + `BroadcastReceiver`；3 天滚动窗口；`setAlarmClock` 规避国产 ROM 对 `setExactAndAllowWhileIdle` 的降级；深色 RemoteViews 大卡片；真免打扰 |
| 课表主页 | 新增长按拖拽调课；时间轴改三行布局，行高 56dp → 64dp（含存量课表迁移）；顶栏新增天气 |
| 学校选择 | 去掉分组与星标，下拉新增「旧强智」，说明文案重写，问题反馈入口改为邮箱 + GitHub Issues 双通道 |
| 课程编辑 | 取消返回时的二次确认 |
| 工程 | 签名密码与 AppCenter 密钥移出仓库，改由本地 `secrets.properties` 注入 |

逐条明细（含 24 条 Bug 的现象 / 根因 / 修复）见 [CHANGELOG.md](CHANGELOG.md)。

## 下载

### 直接下 APK（不用商店）

**[→ 下载最新版 APK](https://github.com/white055510-dev/kedebiao/releases/latest)** · 约 3.5 MB · Android 5.0（API 21）及以上 · 包名 `com.baishihao.kedebiao.pro`

下载 `kedebiao-x.xxx-google-release.apk` 直接安装即可。手机提示「未知来源」时，在设置里给浏览器/文件管理器放行一次。

> **签名提醒**：仓库不含正式证书，这个 APK 用调试证书签名，与商店版**签名不同、不能覆盖升级**。装之前先在旧版里导出课表备份，卸载旧版再装，否则会报「应用未安装」。想长期用、想收更新，还是走下面的商店渠道。

### 商店渠道

| 渠道 | 包名 | 说明 |
|---|---|---|
| Google Play | `com.baishihao.kedebiao.pro` | 推荐，可直接升级 |
| 酷安 / 应用商店 | `com.baishihao.kedebiao` | 华为、小米、OPPO、VIVO 等 |
| 自行编译 | `com.baishihao.kedebiao` | 见下节 |

> 各渠道包名/签名不同，**不能互相覆盖安装**；切换渠道前请先导出课表备份。

## 自行编译

**环境**

| 项 | 版本 |
|---|---|
| JDK | 11（Gradle 7.2 不支持 JDK 17+） |
| Gradle | 7.2（随 wrapper 提供，无需单独安装） |
| AGP | 7.1.3 |
| Kotlin | 1.6.21 |
| compileSdk / buildTools | 34 / 34.0.0 |
| minSdk / targetSdk | 21 / 29 |

**步骤**

```bash
# 1. 指定本机 SDK 路径（该文件不会入库）
echo "sdk.dir=/path/to/Android/Sdk" > local.properties     # Windows 写成 D\:\\Android\\Sdk

# 2. 可选：需要打 release 包或启用崩溃统计时，复制模板并填写
cp secrets.properties.example secrets.properties

# 3. 编译
./gradlew assembleGoogleDebug     # 产物 app/build/outputs/apk/google/debug/
./gradlew assembleNormalRelease   # 未配置签名时产出未签名包
```

**关于 `secrets.properties`**

仓库里不含任何密码。签名与 AppCenter 密钥都从这个被 gitignore 的本地文件读取；文件不存在时 `release` 包不签名、崩溃统计不上报，`debug` 构建完全不受影响。字段说明见 [secrets.properties.example](secrets.properties.example)。

**Windows 编译提示**

- 用 Git Bash 时命令前加 `MSYS_NO_PATHCONV=1`，否则 `/sdcard/...` 这类路径会被改写
- kapt 报 `error=206`、或 Kotlin 增量缓存损坏时，先 `./gradlew clean`，仍失败则删除项目根目录与 `app/` 下的 `build/`

## 目录结构

```
app/src/main/java/com/baishihao/kedebiao/
├── schedule/            课表主页、拖拽、分页、时间轴
├── course_add/          添加 / 编辑课程
├── schedule_import/     教务导入、学校列表、各校解析器
├── schedule_settings/   课表设置（节次时间、主题、提醒）
├── settings/            全局设置
├── weather/             天气（城市表、open-meteo 请求、城市选择页）
├── schedule_appwidget/  课表小部件
├── today_appwidget/     今日课程小部件
├── bean/ dao/           数据模型与 Room DAO
├── utils/               工具、常量、上课提醒 CourseRemindReceiver
└── base_view/           基类 Activity / Fragment
```

## 数据与隐私

- 课表、设置全部存在本机（Room 数据库 + SharedPreferences），不登录、不上传、无云同步
- 联网只发生在三处：天气查询（open-meteo）、教务导入（你填的学校服务器）、检查更新
- release 包默认启用 AppCenter 崩溃统计；把 `secrets.properties` 里的 `appCenterSecret` 留空即可完全关闭

## 已知限制

- 时间设置页仍保留「真的不保存吗」二次确认，与课程编辑页行为不一致
- 新建课表的开学日期默认值仍为 2020-02-03，需手动改
- 仓库不含 release 签名文件，无法直接产出可上架的正式包
- 部分国产 ROM 需手动允许「自启动 / 后台运行」，否则上课提醒可能被系统杀掉
- 天气依赖 `api.open-meteo.com`，网络不可达时静默不显示

## 开源协议

[Apache License 2.0](LICENSE)。原项目版权归 **YZune（杨增）** 所有，本项目为其衍生作品，署名与修改说明见 [NOTICE](NOTICE)。

按协议要求，二次分发（含上架应用商店）请保留版权声明与 NOTICE，并说明你所做的修改。

## 致谢

- [WakeUp 课程表开源版](https://github.com/YZune/WakeupSchedule_Kotlin) — 本项目的基线
- [CourseAdapter](https://github.com/YZune/CourseAdapter) — 教务网页解析
- AndroidX、Kotlin、Material Components、Room、Retrofit、jsoup、Glide、Gson、Toasty、BaseRecyclerViewAdapterHelper、NumberPickerView、ColorPicker、QuickSideBar、TextDrawable、android-target-tooltip 等开源库

## 反馈

- 使用问题、教务适配建议：[GitHub Issues](https://github.com/white055510-dev/kedebiao/issues)（推荐，方便其他人一起看）
- 邮件：`357221851@qq.com` ／ `white055510@gmail.com`

App 内「侧栏 → 吐个槽」和选学校页的 ⚠️ 都能打开同一个对话框，点邮箱那一行即复制。
