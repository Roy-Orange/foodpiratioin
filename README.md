# Foodpiration

Foodpiration is an Android app that runs offline on the device and helps a household manage food expiration. It records each item's production date, shelf life, and expiration date, and sends a system notification at a time the user chooses.

Current version: **V0.1**

## First-release features

- Sort by expiration date, soonest first or latest first, with name search and filters for type and location
- Orange within a week, yellow within a month, and red when expired; expired items are shown by pulling down on the home screen
- Enter any two of production date, shelf life, and expiration date, and the third is calculated automatically
- Reminders on the expiration day, or one week, one month, two months, or three months in advance
- Edit, delete, and mark an item as eaten
- A local Room database, with no account and no online data sync

## Development environment

- Android Studio Quail 1 Patch 2 or a newer stable release
- JDK 17 or later (the JBR bundled with Android Studio is recommended)
- Android SDK 37, with a minimum of Android 8.0 (API 26)

This machine is configured to use `D:\AndroidDev\Sdk`. After the first clone, create a `local.properties` file in the project root. It is not tracked by Git:

```properties
sdk.dir=D\:\\AndroidDev\\Sdk
```

## Build and test

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `app\build\outputs\apk\debug\app-debug.apk`. This is a test package and is not suitable for long-term distribution as a formally signed release.

## Notifications

Reminders are run by Android WorkManager around one shared time configured in the app. System power-saving mode may cause a small delay. Android 13 and later require notification permission. If the device is off or a task is delayed, the app catches up on the next run by sending only the single most urgent reminder, so it does not flood the user with repeats.

---

# Foodpiration

Foodpiration 是一个本机离线运行的 Android 食品到期管理应用。它帮助家庭记录食品的生产日期、保质期和到期日，并在用户选择的时间发送系统通知。

当前版本：**V0.1**

## 首版功能

- 到期日由近到远或由远到近排序，支持名称搜索、类型和位置筛选
- 一周内橙色、一个月内黄色、已过期红色；已过期食品通过首页下拉显示
- 生产日期、保质期、到期日任填两项，自动计算第三项
- 到期当天、提前一周、一个月、两个月、三个月提醒
- 编辑、删除和标记已吃完
- Room 本地数据库，无账号、无联网数据同步

## 开发环境

- Android Studio Quail 1 Patch 2 或更新稳定版
- JDK 17 或更高（推荐使用 Android Studio 内置 JBR）
- Android SDK 37，最低支持 Android 8.0（API 26）

本机配置使用 `D:\AndroidDev\Sdk`。首次克隆后在项目根目录创建不纳入 Git 的 `local.properties`：

```properties
sdk.dir=D\:\\AndroidDev\\Sdk
```

## 构建与测试

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

调试 APK 生成在 `app\build\outputs\apk\debug\app-debug.apk`。这是测试安装包，不适合作为长期正式签名版本分发。

## 通知说明

提醒由 Android WorkManager 在统一设置时间附近执行。系统省电模式可能造成小幅延迟；Android 13 及以上需要授予通知权限。设备关机或任务延迟时，应用会在下次执行时补发当前最紧急的一条提醒，避免重复轰炸。
