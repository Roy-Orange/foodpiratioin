# Foodpiration

Foodpiration 是一款离线优先的 Android 食品保质期与库存管理应用。它帮助你记录食品的生产日期、保质期和到期日，优先处理临期食品，并通过本地通知减少遗忘和浪费。

> 当前应用版本：**0.6.0**
> 最低支持：**Android 8.0（API 26）**

## 功能亮点

### 库存与临期管理

- 按到期日、名称或标签排序，支持名称搜索以及类别、自定义标签、位置、数量单位和到期区间筛选
- 用红、橙、黄等状态色区分已过期、一周内到期和一个月内到期的食品
- 下拉库存页可刷新数据并展示库存概览，达到刷新阈值时提供触感反馈
- 生产日期、保质期、到期日任填两项，自动计算第三项
- 支持食品照片、数量与单位、类别、自定义标签和存放位置
- 可在食品卡片上直接增减数量；数量归零时选择“已吃完”或“已丢弃”

### 快捷操作

- 支持扫描 EAN-8、EAN-13、UPC-A 和 UPC-E 商品条码；优先复用本机确认名称，未知条码可查询 Open Food Facts
- 条码查询失败或离线时可立即手动填写；扫码结果始终可修改，到期日仍由用户明确选择
- 编辑、复制并新增、再次购买、永久删除，以及标记为吃完、丢弃或恢复
- 长按进入多选，批量标记、批量移动存放位置，并支持即时撤销
- 食品详情页展示最近操作记录
- “保存并继续”保留常用录入项，适合连续添加食品
- 类别、位置和数量单位可自定义、复用和管理；正在使用的选项不会被误删

### 提醒与推荐

- 支持到期当天及提前一周、一个月、两个月、三个月提醒
- 可设置统一提醒时间并发送测试通知
- 因关机或系统调度延迟错过提醒时，可在过期 3 天内补发一次
- 多件食品同时临期时合并为摘要通知
- “今天吃什么”转盘会提高临期食品的推荐权重；库存超过 3 种时避开最近两次结果

### 本地数据与备份

- 使用 Room 将数据和操作记录保存在设备本地，无需账号或联网同步
- 支持浅色、深色和跟随系统主题
- 可导出备份到指定目录，或通过系统分享面板发送到聊天、网盘等 App
- 可从文件导入，也可从其他 App 直接分享或打开备份并选择合并或替换
- 备份包含食品数据和照片，并对文件数量、大小及压缩内容进行安全校验

## 技术栈

- Kotlin
- Jetpack Compose + Material 3
- Room
- WorkManager
- DataStore Preferences
- Gradle Kotlin DSL
- JUnit、Room Testing、Compose UI Test 与 Espresso

应用采用单 Activity 的 Compose 界面，业务逻辑集中在 ViewModel 与领域层，本地数据、照片、备份和通知分别由独立组件管理。

## 开发环境

- Android Studio 最新稳定版
- JDK 17（推荐使用 Android Studio 内置 JBR）
- Android SDK 37

首次克隆后，请通过 Android Studio 配置 SDK，或在项目根目录创建不纳入 Git 的 `local.properties`：

```properties
sdk.dir=你的 Android SDK 绝对路径
```

Windows 路径中的反斜杠需要转义，例如：

```properties
sdk.dir=C\:\\Users\\your-name\\AppData\\Local\\Android\\Sdk
```

## 构建与测试

克隆项目：

```powershell
git clone https://github.com/Roy-Orange/foodpiratioin.git
cd foodpiratioin
```

运行单元测试、Lint 并构建调试 APK：

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

macOS 或 Linux：

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

调试 APK 输出到：

```text
app/build/outputs/apk/debug/foodpiration-0.6.0.apk
```

该 APK 使用调试签名，适合本地测试，不建议作为长期正式版本分发。

## 通知说明

提醒由 Android WorkManager 在设定时间附近执行，因此系统省电策略可能造成小幅延迟。Android 13 及以上需要授予通知权限；若通知渠道被关闭，可从应用设置页跳转到系统通知设置重新启用。

## 数据兼容

- 当前数据库版本为 **Room v5**
- 已有 v3 数据会原地迁移，食品、提醒记录和照片均会保留
- 旧版备份仍可导入；当前备份格式为 **v4**
- 操作历史属于本机审计信息，导入备份后会从新的操作开始记录
- v5 数据库会无损增加食品条码与本机商品名称目录，可从 0.4.x/0.5.x 直接升级并保留本地数据

## 隐私

Foodpiration 不要求注册账号，也不提供云端同步。食品信息、照片和操作记录默认仅保存在你的设备及你主动导出的备份中。

扫描未知商品条码时，应用会将该条码发送给 Open Food Facts 查询商品名称；不会上传库存数量、到期日、照片或设备身份。已在本机确认过的条码名称会优先离线复用。
