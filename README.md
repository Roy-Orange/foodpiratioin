# Foodpiration

Foodpiration 是一个本机离线运行的 Android 食品到期管理应用。它帮助家庭记录食品的生产日期、保质期和到期日，并在用户选择的时间发送系统通知。

当前版本：**V0.3.0**

## 首版功能

- 到期日由近到远或由远到近排序，支持名称搜索、类型和位置筛选
- 一周内橙色、一个月内黄色、已过期红色；已过期食品通过首页下拉显示
- 生产日期、保质期、到期日任填两项，自动计算第三项
- 到期当天、提前一周、一个月、两个月、三个月提醒
- 编辑、删除和标记已吃完
- 长按多选后批量标记吃完、丢弃或移动存放位置
- 卡片直接调整库存数量，归零时选择吃完或丢弃
- 通知延迟时在过期 3 天内补发一次，并支持测试通知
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

提醒由 Android WorkManager 在统一设置时间附近执行。系统省电模式可能造成小幅延迟；Android 13 及以上需要授予通知权限。设备关机或任务延迟时，应用会在食品过期 3 天内补发一次；多件食品同时需要关注时会合并为摘要通知。
