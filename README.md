# Foodpiration

Foodpiration is an offline-first Android app for food expiration and household inventory. It records each item's production date, shelf life, and expiration date, keeps food that is about to expire in view, and sends a local notification so less food is forgotten.

> Current version: **0.6.3** (versionCode 11)
> Declared in `app/build.gradle.kts` on tag `v0.6.3`
> Minimum Android version: **8.0 (API 26)**

Git tags mark `v0.1`, `v0.5.0`, `v0.5.1`, `v0.6.2`, and `v0.6.3`. There is no GitHub Release. The sections below describe tag `v0.6.3`.

## Inventory

- Sort by expiration date, soonest or latest first; by the time an item was added, newest or oldest first; by name; or by custom label
- The soonest-first expiration view groups stock into **within 7 days**, **8–30 days**, and **later**. Every other sort is one list
- Search matches name, category, and custom label
- Filter by category, custom label, location, quantity unit, and an expiration window: within 7 days, within 30 days (today through day 30), or after 30 days
- The inventory tab and the history tab keep their own filters
- Status colors distinguish expired food, food due within 7 days, food due within 30 days, and food due later
- While any food is stored, the home screen keeps a compact expiration summary. Pull down past the refresh threshold to reload the inventory; reaching that threshold gives a short haptic confirmation
- An empty inventory shows a prompt to add the first item
- Expired food leaves the inventory list and appears under History as **过期待处理** (expired, still to handle). The inventory screen shows a notice that opens that list
- Change quantity on a card. When the quantity reaches zero, choose **已吃完** (eaten) or **已丢弃** (discarded)

## Adding and editing food

- Enter any two of production date, shelf life, and expiration date. The third is calculated and shown as read-only until it is cleared. Shelf life can be in days, months, or years
- Each item can have a photo, a quantity and unit, a category, a location, and reminder choices
- Categories, locations, and quantity units can be customized and reused. An option that is still in use cannot be deleted
- **保存并继续** (save and continue) keeps the category, custom label, location, and the expiration-day, one-week, and one-month reminder choices for the next item
- Buying again copies the name, barcode, category, custom label, and location, and keeps the quantity together with its unit. It also keeps those same three reminder choices
- Edit, duplicate as a new item, delete permanently, or mark an item eaten, discarded, or restored
- Long-press to select several items, then mark them or move their location together. The last batch action can be undone
- The detail screen lists recent operations for that item
- A custom label already stored on an item is kept when you edit, duplicate, or continue. Search, filters, and sorting can use it

## Barcode entry

- Scan EAN-8, EAN-13, UPC-A, and UPC-E barcodes
- A name already confirmed on this device is reused offline. An unknown barcode can be looked up on Open Food Facts
- If the lookup fails or the device is offline, type the name yourself. A scanned result can always be edited. The expiration date is always chosen by you

## Reminders and “what to eat today”

- Each item can remind you on the expiration day, or one week, one month, two months, or three months before
- One shared reminder time applies to the whole app. The default is 09:00. Settings can send a test notification
- Android WorkManager schedules that reminder on a 24-hour period with a 30-minute flex window, aimed at the chosen local time. System power saving can still delay it
- After each run, and when the system time or time zone changes, the next run is calculated again from the local clock
- A missed reminder can still be delivered while the food is at most 3 days past its expiration date. Each reminder stage is sent once for a given expiration date
- When several items are due together, they are combined into one summary notification
- The “what to eat today” wheel gives more weight to food that expires sooner. The draw uses food that is still in date. When more than three foods are in the draw, the last two results are left out. The wheel can be limited by category, custom label, location, or a manual selection

## Local data and backup

- Room database version **5** stores food, reminder deliveries, operation history, and a local barcode-name catalog. There is no account and no cloud sync
- Light, dark, and follow-system themes
- Settings offers **导出备份** (export) and **导入备份** (import). After export, share the file to another app or save it to a directory. A zip shared or opened from another app can be merged or can replace local data
- The current backup format is **v4**. A backup contains food, photos, and the barcode catalog. Import accepts formats 1 through 4 and checks entry counts, photo names, and uncompressed size
- Operation history is local audit data and is not part of the backup. Replacing from a backup clears that history; later actions are recorded again
- Database migrations from v1 through v4 keep existing food rows. Version 5 adds the barcode column and the local product-name catalog

## Stack

- Kotlin, Jetpack Compose, and Material 3
- Room, WorkManager, and DataStore Preferences
- CameraX and ML Kit barcode scanning
- Gradle Kotlin DSL
- JUnit, Room Testing, Compose UI Test, and Espresso

The app is a single Compose activity. Screen state lives in a ViewModel, date and filter rules live in the domain layer, and photos, backup, and notifications each have their own components.

Tag `v0.6.3` is built with Android Gradle Plugin 9.2.1, Kotlin 2.3.21, and Gradle 9.4.1.

## Development environment

- JDK 17 or later. The JBR bundled with Android Studio is a good choice
- Android SDK 37. `minSdk` is 26 and `targetSdk` is 37

After cloning, point Android Studio at an SDK, or create a `local.properties` file in the project root. That file stays out of Git:

```properties
sdk.dir=/absolute/path/to/Android/Sdk
```

On Windows, escape backslashes:

```properties
sdk.dir=C\:\\Users\\your-name\\AppData\\Local\\Android\\Sdk
```

## Build and test

The commands below build tag `v0.6.3`.

```bash
git clone https://github.com/Roy-Orange/foodpiratioin.git
cd foodpiratioin
git checkout v0.6.3
./gradlew testDebugUnitTest lintDebug assembleDebug
```

On Windows:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/foodpiration-0.6.3.apk
```

That APK is debug-signed and is for local testing.

## Notifications

Android 13 and later ask for notification permission. If the app permission or the “食品到期提醒” channel is off, Settings can request permission or open the system notification screen. A disabled channel or a denied permission means that run sends nothing and leaves the reminder available to try again.

## Privacy

Foodpiration does not ask for an account and does not sync an inventory to a server. Food records, photos, and operation history stay on the device and in backups you export.

Looking up an unknown barcode sends that barcode to `https://world.openfoodfacts.org`, together with a `Foodpiration/<version> (Android)` user agent, and asks only for the product name. The request does not include quantities, dates, photos, or a device identifier. A name already confirmed on the device is reused without a network call.

---

# Foodpiration

Foodpiration 是一款离线优先的 Android 食品到期与家庭库存应用。它记录每件食品的生产日期、保质期和到期日，把临期食品放在容易看到的位置，并用本地通知减少遗忘。

> 当前版本：**0.6.3**（versionCode 11）
> 版本声明位于标签 `v0.6.3` 的 `app/build.gradle.kts`
> 最低系统：**Android 8.0（API 26）**

Git 标签包括 `v0.1`、`v0.5.0`、`v0.5.1`、`v0.6.2` 和 `v0.6.3`。仓库没有 GitHub Release。下面的说明对应标签 `v0.6.3`。

## 库存

- 可按到期日由近到远或由远到近、按录入时间由新到旧或由旧到新、按名称、按自定义标签排序
- 选择“到期由近到远”时，库存分成 **7 天内**、**8–30 天** 和 **更晚**。其他排序方式显示为同一个列表
- 搜索匹配名称、类别和自定义标签
- 可按类别、自定义标签、位置、数量单位和到期区间筛选。到期区间为 7 天内、30 天内（从今天到第 30 天）或 30 天后
- 库存页和记录页各自保留筛选条件
- 状态色区分已过期、7 天内到期、30 天内到期和更晚到期
- 只要还有库存，首页就保留一份轻量到期摘要。下拉超过刷新阈值会重新加载库存，到达阈值时有一次短促触感反馈
- 库存为空时，页面提示添加第一件食品
- 已过期食品离开库存列表，出现在记录页的 **过期待处理**。库存页会显示一条通知，点按后进入该列表
- 可在卡片上直接改数量。数量归零时选择 **已吃完** 或 **已丢弃**

## 添加与编辑

- 生产日期、保质期、到期日任填两项，第三项自动计算，并在清除前显示为只读。保质期单位可以是天、月或年
- 每件食品可以有照片、数量和单位、类别、存放位置以及提醒选项
- 类别、位置和数量单位可以自定义并重复使用。仍在使用的选项不能删除
- **保存并继续** 会保留类别、自定义标签、位置，以及到期当天、提前一周和提前一个月这三项提醒，方便连续添加
- 再次购买会复制名称、条码、类别、自定义标签和位置，并把数量和单位一起带上，同时保留上述三项提醒
- 可以编辑、复制为新记录、永久删除，或标记为已吃完、已丢弃、已恢复
- 长按进入多选，然后批量标记或批量更换存放位置。最近一次批量操作可以撤销
- 详情页列出该食品最近的操作记录
- 食品上已经保存的自定义标签会在编辑、复制和连续添加时保留。搜索、筛选和排序可以使用它

## 条码录入

- 支持扫描 EAN-8、EAN-13、UPC-A 和 UPC-E
- 本机已经确认过的名称会离线复用。未知条码可以向 Open Food Facts 查询名称
- 查询失败或设备离线时，可以直接手填名称。扫码结果始终可以修改。到期日始终由使用者选择

## 提醒与“今天吃什么”

- 每件食品可以在到期当天，或提前一周、一个月、两个月、三个月提醒
- 全应用共用一个提醒时间，默认 09:00。设置页可以发送测试通知
- Android WorkManager 以 24 小时为周期、30 分钟为弹性窗口，把提醒安排在所选的本地时间附近。系统省电策略仍可能让它延后
- 每次执行之后，以及系统时间或时区变化时，下次执行时间会按本地时钟重新计算
- 错过的提醒在食品过期不超过 3 天时仍会送达。在同一个到期日下，每个提醒阶段只发送一次
- 多件食品同时到期时，合并成一条摘要通知
- “今天吃什么”转盘会提高更快到期食品的权重。抽选范围是尚未过期的食品。候选超过 3 件时，会避开最近两次结果。转盘还可以按类别、自定义标签、位置或手动勾选来缩小范围

## 本地数据与备份

- Room 数据库版本为 **5**，保存食品、提醒投递记录、操作历史和本机条码名称目录。没有账号，也没有云同步
- 支持浅色、深色和跟随系统主题
- 设置页提供 **导出备份** 和 **导入备份**。导出后可以分享到其他应用，或保存到指定目录。其他应用分享或打开的 zip 可以选择合并，也可以替换本机数据
- 当前备份格式为 **v4**。备份包含食品、照片和条码目录。导入接受格式 1 到 4，并检查条目数量、照片文件名和解压后的大小
- 操作历史是本机审计数据，不写入备份。用备份替换本机数据时会清掉这段历史，之后的操作会重新记录
- 数据库从 v1 到 v4 的迁移会保留已有食品记录。版本 5 增加条码字段和本机商品名称目录

## 技术栈

- Kotlin、Jetpack Compose 和 Material 3
- Room、WorkManager 和 DataStore Preferences
- CameraX 和 ML Kit 条码扫描
- Gradle Kotlin DSL
- JUnit、Room Testing、Compose UI Test 和 Espresso

应用是单个 Compose Activity。界面状态放在 ViewModel，日期和筛选规则放在领域层，照片、备份和通知各自有独立组件。

标签 `v0.6.3` 使用 Android Gradle Plugin 9.2.1、Kotlin 2.3.21 和 Gradle 9.4.1 构建。

## 开发环境

- JDK 17 或更高。推荐使用 Android Studio 自带的 JBR
- Android SDK 37。`minSdk` 为 26，`targetSdk` 为 37

首次克隆后，用 Android Studio 指定 SDK，或在项目根目录创建不纳入 Git 的 `local.properties`：

```properties
sdk.dir=/absolute/path/to/Android/Sdk
```

Windows 路径里的反斜杠需要转义：

```properties
sdk.dir=C\:\\Users\\your-name\\AppData\\Local\\Android\\Sdk
```

## 构建与测试

下面的命令用于构建标签 `v0.6.3`。

```bash
git clone https://github.com/Roy-Orange/foodpiratioin.git
cd foodpiratioin
git checkout v0.6.3
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Windows：

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

调试 APK 输出到：

```text
app/build/outputs/apk/debug/foodpiration-0.6.3.apk
```

这个 APK 使用调试签名，供本机测试。

## 通知

Android 13 及以上会请求通知权限。如果应用权限或“食品到期提醒”渠道已关闭，设置页可以申请权限，或打开系统通知设置。权限被拒绝或渠道关闭时，当次执行不会发送通知，并保留这次提醒以便稍后重试。

## 隐私

Foodpiration 不要求账号，也不会把库存同步到服务器。食品记录、照片和操作历史保存在设备上，以及你主动导出的备份里。

查询未知条码时，应用会把该条码发送到 `https://world.openfoodfacts.org`，并附带 `Foodpiration/<version> (Android)` 用户代理，只请求商品名称。请求不包含数量、日期、照片或设备标识。本机已经确认过的名称不会再发起网络请求。
