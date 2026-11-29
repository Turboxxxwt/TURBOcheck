# 取件助手

一个给大学生用的极简安卓 App：自动识别取件通知与短信里的取件码，按「区域 → 货架 → 层位」三级定位，到驿站一眼找到包裹。纯本地、无广告、无联网。

**当前版本：v4.0（versionCode 31）**

## 下载安装

直接到 [Releases 页面](https://github.com/Turboxxxwt/qujian-helper/releases) 下载最新版的 `Qujian-v4.0.apk` 安装即可（Android 8.0+）。每次发版都会在该页面提供对应 APK。

## 核心功能

- **自动识别取件码**：通过 `NotificationListenerService` 读取用户授权后的取件通知，通知和短信都能识别，不用手抄。
- **短信库识别**：除实时广播外，还能扫描历史短信提取取件码，兼容一加 15 等会拦截静态广播的定制系统。
- **三级定位**：区域 → 货架 → 柜号层位（如「室内货架区 · 004货架 · 6排6007」），位置按数字自然排序。
- **身份码直达**：首页一键跳转拼多多身份码、淘宝身份码、微信扫一扫。
- **桌面快捷入口**：长按桌面 App 图标，直接进入身份码/扫一扫，无需打开 App（Android 8+）。
- **后台识别保持**：常驻前台服务 + 开机自启，未打开 App 也能识别；退出时只关界面并移除最近任务卡片，后台守护不中断。
- **电池优化白名单**：一键跳转华为/荣耀、小米/红米、OPPO/一加/realme、vivo/iQOO、三星、魅族等主流品牌的后台设置页。
- **取件日志**：按日期分组，长按可删除记录。
- **隐私合规**：首次启动须阅读并同意《用户使用协议》；数据只存本机，不上传、无埋点、无网络权限。

## 关于识别能力

拼多多、淘宝、京东等都没有开放取件码接口。本 App 走 Android 官方 `NotificationListenerService`：

- 只读取用户主动授权后、系统推送出来的通知。
- 不反编译、不模拟点击、不读取 App 私有数据、不上传任何内容。
- 身份码由各平台账号实时生成，通知里不会出现，因此只提供直达入口，不自动读取其内容。

识别规则集中在 `core/CodeParser.kt`，新增平台只需补一条规则与对应测试用例。

## 编译运行

1. 用 Android Studio（Ladybug 或更新版本）打开本目录。
2. 首次打开自动下载 Gradle 与依赖。
3. 连接手机（开发者选项 + USB 调试），点运行。

要求：Android 8.0（API 26）及以上，compileSdk 35。

命令行：

```bash
./gradlew assembleDebug   # 产物：app/build/outputs/apk/debug/app-debug.apk
./gradlew test            # 跑解析器测试
```

## 目录结构

```
app/src/main/java/com/student/qujian/
├── MainActivity.kt                       # 页面路由 / 协议 / 更新公告 / 退出
├── model/Pickup.kt                       # 数据模型
├── core/CodeParser.kt                    # 取件码解析与三级分类（核心）
├── core/PickupStore.kt                   # 本地存储与去重
├── core/AppLinks.kt                      # 身份码跳转 scheme
├── core/GuardHelper.kt                   # 电池白名单多品牌跳转
├── core/ShortcutHelper.kt                # 桌面长按快捷入口
├── service/PickupNotificationListener.kt # 通知监听
├── service/GuardService.kt               # 后台常驻服务
├── service/BootReceiver.kt               # 开机自启
├── service/SmsMonitor.kt                 # 短信库识别
└── ui/                                   # Compose 界面（首页/设置/日志/关于/协议等）
```

## 隐私

- 不申请网络权限（`android.permission.INTERNET` 未声明）。
- 数据存在 `SharedPreferences`，只在本机。
- 短信权限默认关闭，开启后也只解析取件码。
