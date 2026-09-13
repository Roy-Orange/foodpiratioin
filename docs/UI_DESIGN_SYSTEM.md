# Foodpiration UI 设计规范

> 版本：1.0  
> 基准：Foodpiration V0.4.0、Apple iOS 27 视觉语言、Android Jetpack Compose / Material 3  
> 更新日期：2026-09-13（同步 0.6.3 首页、录入、记录与设置行为）
> 状态：后续 UI 设计与实现的唯一视觉基准

## 1. 目的与边界

本规范用于统一 Foodpiration 的视觉、组件、交互和无障碍实现。目标是在 Android 上形成接近 iOS 27 的清晰层级、同心圆角、轻盈材质和克制动效，同时保留 Android 用户熟悉的返回、权限、系统栏、字体缩放与触控行为。

本规范不改变食品录入、库存管理、历史记录、通知、备份或“今天吃什么”等业务逻辑。

### 1.1 平台原则

- **视觉参考 Apple，行为遵循 Android。** 不模拟 iPhone 系统栏、Home Indicator、iOS 返回手势或权限弹窗。
- **使用 Android 系统字体。** 不把 SF Pro 打包进 Android 应用。
- **使用 Material 3 作为实现基础。** 通过主题令牌和有限的自定义容器获得 iOS 27 气质，不重新实现系统级交互。
- **不复制 Apple 资产。** Apple Figma UI Kit 只用于研究结构、比例、状态和层级；项目不包含、导出或再分发其中的组件、图标和模板。

### 1.2 术语

- **内容层（Content layer）**：食品卡片、表单、详情、历史记录等承载信息的区域。
- **功能层（Control layer）**：顶部导航、底部操作区、浮动按钮、菜单和弹层等控制内容的区域。
- **标准表面（Standard surface）**：不透明或近似不透明的背景，用于内容层。
- **玻璃表面（Glass surface）**：带透明度、模糊、细描边和轻微高光的功能层表面。

## 2. 设计原则

### 2.1 内容优先

- 首屏首先回答“哪些食品需要优先处理”，装饰不能与食品状态争夺注意力。
- 每个页面只保留一个最主要操作；次要操作进入菜单、底部弹层或次级按钮。
- 卡片中的信息顺序固定为：名称 → 到期状态 → 位置/类别/标签 → 数量操作。

### 2.2 清晰层级

- 层级通过字号、字重、间距、表面和位置共同表达，不只依靠阴影。
- 内容层使用稳定表面；功能层可以悬浮并使用玻璃材质。
- 相邻层级最多使用三种同时可见的表面，防止“卡片套卡片”。

### 2.3 同心与和谐

- 内外嵌套元素保持视觉同心：内层圆角约等于外层圆角减去两者间距。
- 同一行控件优先保持相同高度；图标、文本基线和触控区域居中对齐。
- 圆角只使用本规范中的语义令牌，不使用临时数值。

### 2.4 克制使用 Liquid Glass

- 玻璃仅用于功能层：顶部导航、底部操作区、浮动控件、菜单、Dialog 和 Bottom Sheet。
- 食品卡片、表单分组、统计内容和页面背景不得使用玻璃材质。
- 单一画面最多出现两个大面积玻璃容器；按钮内部的微型玻璃效果不计入。
- 透明度、模糊或性能不可用时，必须回退到等价的不透明表面，不能牺牲可读性。

### 2.5 状态冗余表达

- 到期状态同时使用颜色、文字和必要的图标/位置提示。
- 错误、成功、选中、禁用和加载状态均不能只改变颜色。
- 破坏性操作使用明确动词，并在不可撤销时二次确认。

### 2.6 轻量动效

- 动效用于解释层级和状态变化，不用于持续吸引注意。
- 常规页面不使用弹跳式位移；转盘是唯一允许明显娱乐性动效的功能。
- 用户关闭系统动画或动画时长缩放为 0 时，所有非必要动效立即完成。

## 3. 设计令牌

令牌名是设计与代码之间的公共接口。Compose 实现可采用 Kotlin camelCase，但必须保留同一语义，例如 `color.text.primary` 对应 `AppColors.textPrimary`。

### 3.1 色彩

#### 3.1.1 基础语义色

| 令牌 | 浅色模式 | 深色模式 | 用途 |
|---|---:|---:|---|
| `color.brand.primary` | `#2563EB` | `#A9C7FF` | 主操作、焦点、品牌识别 |
| `color.brand.onPrimary` | `#FFFFFF` | `#003062` | 主色容器上的内容 |
| `color.brand.container` | `#DBEAFE` | `#16477F` | 选中、强调区背景 |
| `color.brand.onContainer` | `#163B7A` | `#D7E3FF` | 强调区内容 |
| `color.background` | `#F6F9FF` | `#10131A` | 页面底色 |
| `color.surface.primary` | `#FFFFFF` | `#171A21` | 卡片、表单、详情 |
| `color.surface.secondary` | `#EDF3FC` | `#252A34` | 次级分组、输入背景 |
| `color.surface.tertiary` | `#E3EBF7` | `#303641` | 按下、弱分隔区域 |
| `color.text.primary` | `#111827` | `#F7F9FC` | 标题、正文 |
| `color.text.secondary` | `#475569` | `#C4CAD4` | 辅助信息 |
| `color.text.tertiary` | `#64748B` | `#9DA5B2` | 占位符、低优先信息 |
| `color.outline` | `#CBD5E1` | `#8D9199` | 边框、分隔线 |
| `color.scrim` | `#0F172A` 32% | `#000000` 48% | 模态遮罩 |
| `color.success` | `#16794A` | `#75D7A5` | 成功、已完成 |
| `color.warning` | `#A45100` | `#FFB86B` | 警告、临近风险 |
| `color.error` | `#C62828` | `#FFB4AB` | 错误、破坏性操作 |
| `color.onError` | `#FFFFFF` | `#68000A` | 错误容器上的内容 |

#### 3.1.2 到期状态色

| 令牌 | 浅色模式 | 深色模式 | 配套文字 |
|---|---:|---:|---|
| `color.expiry.expired` | `#C62828` | `#FFB4AB` | “已过期 N 天” |
| `color.expiry.today` | `#B42318` | `#FFB4AB` | “今天到期” |
| `color.expiry.week` | `#B45309` | `#FFB86B` | “N 天后到期” |
| `color.expiry.month` | `#8A5A00` | `#E8C36A` | “N 天后到期” |
| `color.expiry.later` | `#2563EB` | `#A9C7FF` | “N 天后到期” |
| `color.expiry.inactive` | `#64748B` | `#9DA5B2` | “已吃完”或“已丢弃” |

使用规则：

- 状态色可用于 4dp 左侧指示条、状态文字和小图标，不得作为整张食品卡片的高饱和背景。
- 黄色或橙色文字只在 `surface.primary` / `background` 上使用上述深色值；不可直接使用明亮的 `#F59E0B` 作为浅色模式正文。
- 品牌蓝不表示成功；“已吃完”使用成功色或中性色，并始终附带文字。
- 所有正文组合需满足 WCAG AA：普通正文至少 4.5:1，大字、图标和控件边界至少 3:1。

#### 3.1.3 玻璃颜色

| 令牌 | 浅色模式 | 深色模式 |
|---|---:|---:|
| `color.glass.regular` | `#FFFFFF` 72% | `#20242C` 78% |
| `color.glass.strong` | `#FFFFFF` 86% | `#20242C` 90% |
| `color.glass.border` | `#FFFFFF` 58% | `#FFFFFF` 16% |
| `color.glass.highlight` | `#FFFFFF` 38% | `#FFFFFF` 10% |
| `color.glass.shadow` | `#0F172A` 12% | `#000000` 38% |

### 3.2 字体

默认字体为 Android 系统 sans-serif；中文由系统字体回退。数字统计和数量可启用等宽数字特性 `tnum`。字号使用 `sp`，不得用 `dp`，不得关闭系统字体缩放。

| 令牌 | 字号/行高 | 字重 | 用途 |
|---|---:|---:|---|
| `type.display` | 34sp / 41sp | 700 | 仅用于关键结果或转盘结果 |
| `type.title.large` | 28sp / 34sp | 700 | 页面大标题、空状态主标题 |
| `type.title.medium` | 22sp / 28sp | 700 | 区块标题、Dialog 标题 |
| `type.title.small` | 20sp / 25sp | 600 | 卡片组标题 |
| `type.headline` | 17sp / 22sp | 600 | 食品名称、列表主信息 |
| `type.body` | 17sp / 24sp | 400 | 主要正文、输入内容 |
| `type.callout` | 16sp / 22sp | 500 | 按钮、强调说明 |
| `type.subhead` | 15sp / 20sp | 400 | 次要信息、表单辅助文字 |
| `type.footnote` | 13sp / 18sp | 400 | 元数据、错误说明 |
| `type.caption` | 12sp / 16sp | 500 | Badge、计数、最弱标签 |

规则：

- 页面标题最多两行；食品名称最多两行；按钮标签原则上单行。
- 文字放大至 200% 时，按钮可增高、双列可改为单列、底部按钮可纵向堆叠。
- 不通过减小字号修复溢出；优先增加高度、换行、缩短文案或改变布局。
- 全大写英文不用于中文界面，也不依赖字距表达层级。

### 3.3 间距

采用 4dp 基础网格。

| 令牌 | 数值 | 用途 |
|---|---:|---|
| `space.0` | 0dp | 无间距 |
| `space.1` | 4dp | 图标内部、紧密元素 |
| `space.2` | 8dp | 同组元素、按钮图标与文字 |
| `space.3` | 12dp | 卡片内部行间距 |
| `space.4` | 16dp | 页面水平边距、卡片内边距 |
| `space.5` | 20dp | 弹层水平边距 |
| `space.6` | 24dp | 区块间距、宽松容器内边距 |
| `space.8` | 32dp | 页面大区块分隔 |
| `space.10` | 40dp | 空状态内容间距 |
| `space.12` | 48dp | 大型留白、触控基准 |
| `space.16` | 64dp | 空状态顶部留白 |

默认页面水平边距为 16dp；Bottom Sheet 和 Dialog 内容边距为 20dp；相邻食品卡片间距为 10–12dp。

### 3.4 圆角

| 令牌 | 数值 | 用途 |
|---|---:|---|
| `radius.small` | 12dp | 小按钮、菜单项选中态、Badge |
| `radius.medium` | 16dp | 输入框、Chip、头像 |
| `radius.large` | 20dp | 食品卡片、表单分组 |
| `radius.xlarge` | 24dp | 概览卡片、Bottom Sheet |
| `radius.full` | 50% / `CircleShape` | 胶囊按钮、圆形图标按钮 |

同心规则：若外层圆角为 24dp、内边距为 8dp，则内层圆角使用 16dp；若计算值不在令牌表中，向最近的较小令牌取值。只有完全胶囊形或圆形控件使用 `radius.full`。

### 3.5 尺寸与触控

| 令牌 | 数值 | 用途 |
|---|---:|---|
| `size.touch.min` | 48dp | 所有可交互目标的最小触控区 |
| `size.icon.small` | 18dp | 紧凑辅助图标 |
| `size.icon.medium` | 24dp | 默认图标 |
| `size.icon.large` | 32dp | 空状态、小型展示 |
| `size.avatar` | 56dp | 食品 Emoji 或缩略图 |
| `size.control` | 52dp | 搜索、主要输入、普通按钮 |
| `size.control.large` | 56dp | 页面主按钮、转盘按钮 |
| `size.topBar` | 56dp + 系统状态栏 | 顶部功能层 |
| `size.card.minHeight` | 92dp | 食品卡片，不含字体放大后的增长 |

视觉图标可小于 48dp，但承载它的点击区域不得小于 48×48dp。相邻独立触控区至少保留 8dp 可辨识间隔，或通过明确边界区分。

### 3.6 材质、描边与阴影

| 令牌 | 定义 | 用途 |
|---|---|---|
| `material.content` | 不透明 `surface.primary`，1dp 低对比描边 | 食品卡片、表单、详情 |
| `material.glass.regular` | 24dp blur + `glass.regular` + 1dp `glass.border` | 顶栏、底栏、菜单 |
| `material.glass.strong` | 32dp blur + `glass.strong` + 1dp `glass.border` | Dialog、Bottom Sheet |
| `material.glass.clear` | 16dp blur + 白/黑 48% | 仅覆盖照片或转盘图形的短标签 |
| `border.subtle` | 1dp，`outline` 22% | 普通卡片 |
| `border.selected` | 2dp，`brand.primary` | 选中卡片 |
| `elevation.floating` | 8dp，低不透明阴影 | FAB、浮动功能层 |
| `elevation.modal` | 16dp，配合 scrim | Dialog、Bottom Sheet |

实现回退：

- Android 12 / API 31 及以上可在性能允许时使用真实背景模糊。
- API 30 及以下、低性能设备、预览或模糊不可用时，`glass.regular` 改用 96% 不透明度，`glass.strong` 改为 100% 不透明度；布局、描边和内容颜色保持一致。
- 玻璃后的内容滚动到文字密集区域时，功能层必须升级为 `glass.strong` 或增加滚动边缘渐隐。
- 不使用高斯模糊模拟卡片阴影，不给内容卡片叠加彩色光晕。

### 3.7 动效

| 令牌 | 时长 | 缓动 | 用途 |
|---|---:|---|---|
| `motion.instant` | 100ms | linear-out | 按压反馈、图标切换 |
| `motion.fast` | 160ms | `cubic-bezier(0.2, 0, 0, 1)` | Chip、选中态、数量变化 |
| `motion.standard` | 240ms | `cubic-bezier(0.2, 0, 0, 1)` | 页面内容状态变化 |
| `motion.emphasized` | 320ms | `cubic-bezier(0.2, 0, 0, 1)` | Bottom Sheet、FAB 变化 |
| `motion.modal` | 400ms | `cubic-bezier(0.2, 0, 0, 1)` | 全屏转场、Dialog |

规则：

- 按压：视觉缩放最低为 0.98，持续 100ms；不改变布局尺寸。
- 页面进入：透明度 0→1，可配合最多 12dp 位移；禁止大幅飞入。
- Bottom Sheet 从底部移动并淡入遮罩；Dialog 只使用淡入和 0.98→1 的轻微缩放。
- 列表删除先收起高度再移除；可撤销操作随后显示 Snackbar。
- 转盘旋转总时长 2.4–3.2s，先加速后减速；减少动画时直接展示结果并保留 160ms 淡入。

## 4. 通用组件状态

所有交互组件按以下矩阵实现；不适用的状态可省略，但不得创造未定义的视觉状态。

| 状态 | 视觉变化 | 行为 |
|---|---|---|
| 默认 | 标准表面、正常文字和描边 | 可交互 |
| 按下 | 表面加深一级或透明黑/白叠层 6%，轻微缩放 | 动作在抬起后触发 |
| 聚焦 | 2dp `brand.primary` 焦点环，不能只改变颜色 | 键盘/无障碍焦点可见 |
| 选中 | 品牌容器 + 选中图标/描边 | 语义暴露 `selected=true` |
| 禁用 | 内容 38% 不透明度、容器 50%，无阴影 | 不响应点击，不显示按压态 |
| 加载 | 保留原尺寸，标签可替换为进度指示 | 阻止重复提交 |
| 错误 | 错误色描边 + 错误文字 + 可选图标 | 说明如何修复 |
| 破坏性 | 使用 `error` 文字/图标；仅主要确认可用实色错误容器 | 不可撤销时二次确认 |

## 5. 组件规范

### 5.1 顶部栏

- 高度 56dp，另加 `statusBarsPadding()`；内容水平边距 8dp。
- 使用 `material.glass.regular`；滚动内容进入栏下方时启用滚动边缘渐隐。
- 首页：左侧 48dp 品牌图标区，中间 168dp 分段选择器，右侧 48dp 设置按钮。
- 二级页：左侧返回、标题、可选右侧操作。标题使用 `type.title.small`，长标题单行省略。
- Android 系统返回键、返回手势和顶部返回按钮执行同一动作；未保存表单必须先确认。

Compose 基础：`Surface` + `statusBarsPadding()`，后续可封装为 `AppGlassTopBar`，不使用 iOS 导航栏资源。

### 5.2 分段选择器

- 默认高度 36dp，整体为胶囊形；每段最小触控区通过外围容器扩展到 48dp。
- 选中项使用 `surface.primary` 与轻描边；未选中项透明。
- 切换时使用 `motion.fast` 平移选中背景，不交叉淡化文字。
- 当前项目仅用于“库存 / 记录”，不承载三个以上入口。

Compose 基础：保留 `SingleChoiceSegmentedButtonRow` 语义，自定义颜色、圆角和外层触控尺寸。

### 5.3 按钮

| 类型 | 高度 | 外观 | 使用场景 |
|---|---:|---|---|
| Primary | 52dp，关键页 56dp | 品牌蓝实色、白色文字、胶囊或 16dp 圆角 | 保存、查看结果、开始转盘 |
| Tonal | 52dp | `brand.container` | 今天吃什么、非破坏性强调操作 |
| Secondary | 52dp | 透明/表面色 + 1dp 描边 | 取消、导出、次要操作 |
| Text | 最小 48dp | 无容器 | Dialog、列表尾部操作 |
| Destructive | 52dp | 默认错误色文字；最终确认可用错误实色 | 永久删除、覆盖数据 |
| Icon | 48×48dp | 圆形透明或玻璃表面 | 返回、设置、更多、筛选 |

- 一屏只有一个视觉上最强的 Primary。
- 文案使用“动词 + 对象”，如“保存食品”“清除筛选”；空间受限时可用明确短动词。
- 图标位于文字前，间距 8dp；纯图标按钮必须提供 `contentDescription`。

### 5.4 FAB

- 高度 56dp，内容水平内边距 20dp，使用 `radius.full` 和 `elevation.floating`。
- 仅在当前页面的主操作是“添加食品”时显示；表单、详情、设置、选择模式和空库存首页不显示。
- 显示/隐藏使用 `motion.emphasized` 的淡入与 8dp 垂直位移。
- 文字放大造成溢出时改为 56×56dp 图标 FAB，但无障碍名称仍为“添加食品”。

### 5.5 食品卡片

- 使用 `material.content`、`radius.large`，最小高度 92dp，内容间距 12dp。
- 左侧 4dp 状态条；随后为 56dp 图片/Emoji、主信息列、48dp 更多操作。
- 名称使用 `type.headline`，状态使用 `type.subhead` 600，元数据使用 `type.footnote`。
- 默认卡片背景不随到期状态变色；状态色仅用于左条、状态文字和必要图标。
- 选中状态同时使用 2dp 品牌描边、浅品牌容器和勾选图标。
- 滑动操作保留 Android `SwipeToDismissBox`：右滑“已吃完”，左滑“编辑”；背景必须显示图标和文字。
- 长按进入多选；TalkBack 必须暴露查看、选择和更多操作，不能要求用户只能滑动。

### 5.6 概览与统计卡片

- 外层使用 `brand.container`、`radius.xlarge`、18–20dp 内边距，不使用玻璃。
- 标题使用 `type.title.medium`，说明使用 `type.subhead`。
- 首页常驻“今天到期 / 7 天内”轻量摘要；完整概览通过刷新展开。统计与操作在窄屏或字体缩放达到 130% 时换行，不能截断标签。
- 选中统计项使用 `surface.primary` 92% 与 `radius.medium`，并提供选中语义。

### 5.7 搜索框与筛选

- 搜索框高度 52dp、`radius.medium`，使用 `surface.primary`，前置搜索图标。
- 筛选按钮为 52dp 视觉容器、至少 52×52dp 触控区；有筛选时显示小型计数 Badge 或选中底色。
- 活跃筛选以可关闭 Chip 横向滚动；最后一个操作为“全部清除”。
- 搜索为空、无结果和输入错误是三个不同状态，文案不得混用。

### 5.8 Chip

- 默认高度 40dp；管理类 Chip 高度 48dp；水平内边距 12dp，元素间距 8dp。
- 未选中使用 `surface.primary` + 1dp `outline` 45%；选中使用 `brand.container` + `brand.primary` 描边。
- 删除入口不能只在长按后出现；长按可作为快捷方式，但编辑/管理页面需提供可发现的删除操作。
- 关闭图标具有独立语义，但整个 Chip 仍需满足 48dp 触控高度或由父容器扩展。

### 5.9 输入框、下拉选择与日期

- 默认高度至少 52dp，`radius.medium`，1dp 描边；聚焦 2dp 品牌描边；错误 2dp 错误描边。
- 标签持续可见，不能仅依赖 placeholder；错误说明放在字段下方，使用 `type.footnote`。
- 只读日期字段仍可点击打开选择器；派生日期使用次级表面并显示“自动计算”。
- 清除和日历图标各自拥有 48dp 触控区，窄屏时不得相互重叠。
- Android 日期和时间选择使用平台 Dialog；不仿制 iOS 滚轮选择器。

### 5.10 数量步进器

- 减少、当前数量、增加组成单一语义组；两个图标按钮触控区均为 48dp。
- 当前数量使用 `type.callout` 和等宽数字，可点击精确输入。
- 减到 0 时不直接修改状态，显示“已吃完 / 已丢弃 / 取消”选择。
- 按钮禁用或到达业务边界时需显示禁用状态并提供无障碍原因。

### 5.11 菜单

- 使用 `material.glass.regular` 或不透明回退，`radius.medium`，最小宽度 196dp。
- 菜单项最小高度 48dp，图标 24dp，文字使用 `type.callout`。
- 相关操作分组，破坏性操作置底并在前方添加分隔线。
- 菜单不承载复杂表单；超过 7 个操作时按情境精简或改用 Bottom Sheet。

### 5.12 Snackbar

- 使用强不透明深色/浅色反相表面，圆角 16dp，距离底部操作区至少 12dp。
- 信息简短说明结果；可撤销操作提供单一“撤销”按钮。
- 普通信息显示约 4 秒；包含操作时约 8–10 秒，并允许无障碍服务延长。
- Snackbar 不使用红色整块背景表示一般错误，错误通过图标、文字和语义表达。

### 5.13 Dialog

- 宽度受系统窗口约束，使用 `material.glass.strong`、`radius.xlarge` 和 `color.scrim`。
- 标题使用 `type.title.medium`，正文使用 `type.body`，按钮最小高度 48dp。
- 中文按钮从次要到主要排列；破坏性主要操作使用错误色。
- 三个及以上同级选择不塞入横向按钮区，改用纵向列表或 Bottom Sheet。
- 点击遮罩只关闭无数据损失的 Dialog；导入、保存和处理中不可关闭。

### 5.14 Bottom Sheet

- 顶角 `radius.xlarge`，使用 `material.glass.strong`，最大高度为可用窗口的 90%。
- 顶部包含拖动把手、标题和可选关闭按钮；底部使用 `navigationBarsPadding()`。
- 长列表在 Sheet 内滚动，标题和主要确认区固定。
- 筛选 Sheet 保持“全部清除 / 查看结果”底部双按钮；字体放大时纵向排列。

### 5.15 空状态

- 内容居中但保持阅读顺序：32–54dp 图标 → 20dp 标题 → 说明 → 主要操作。
- 无库存：标题“还没有食品”，主要操作“添加食品”。
- 无筛选结果：标题“没有符合条件的食品”，主要操作“清除筛选”。
- 错误状态需要说明恢复方法，并提供“重试”或明确下一步。
- 不使用仅为装饰的大型插画；Emoji 可作为食品语境的轻量装饰。

### 5.16 “今天吃什么”转盘

- 全屏内容层使用 `background`，顶部关闭与标题使用标准顶部栏。
- 转盘本体使用品牌容器、次级容器和状态色的低饱和版本；文字必须保持可读。
- 中央按钮为 62dp 圆形标准表面；指针使用错误/强调色但不表示错误。
- 结果卡片使用 `brand.container` 和 `radius.large`，不使用玻璃。
- 底部主按钮高度 56dp；旋转期间禁用关闭和重复触发，并显示明确的运行状态。
- 结果同时通过文字和 TalkBack announcement 宣布；减少动画时跳过旋转。

## 6. 页面模式

### 6.1 库存页

有库存时顺序固定为：顶部栏 → 轻量临期摘要 → 搜索与筛选 → 分组标题 → 食品卡片 → FAB。

- 页面水平边距 16dp，顶部内容间距 10–12dp，底部为 FAB 和系统导航预留至少 96dp。
- 默认按到期由近到远排列，分组顺序为：7 天内、8–30 天、更晚；空分组不显示。已过期食品在记录页显示，库存页提供提醒入口。
- 选择录入时间、名称、标签或到期倒序时，使用整体排序列表，不再按到期区间分组。
- “30 天内”概览和筛选包含今天至第 30 天。跨午夜及返回应用时刷新日期状态。
- 状态条和标题颜色一致，但分组标题仍附带文字与数量。
- 空库存且无筛选时隐藏概览、搜索和筛选，FAB 隐藏，由空状态集中提供“添加食品”主操作。

### 6.2 历史页

- 沿用库存页的搜索、筛选、卡片和间距体系。
- 库存与记录分别保存筛选条件。记录页不使用仅面向未来的到期区间筛选，避免隐藏已过期食品。
- 第一分组命名为“过期待处理”，明确这些食品仍处于活动状态；数量归零使用与库存一致的“已吃完 / 已丢弃”处理流程。
- “已吃完”和“已丢弃”通过文字、图标与中性/错误语义区分。
- 恢复、再次购买、永久删除放入卡片菜单；永久删除必须确认。
- 批量选择时顶部栏进入选择模式，底部显示固定操作栏，系统返回退出选择模式。

### 6.3 添加/编辑页

- 使用单列滚动表单，名称与到期日作为首屏核心，以标题、留白和轻分隔组织，避免外层卡片和输入框重复嵌套。
- 生产日期与保质期放在轻量展开区；可手动项与自动计算只读项必须有明确文案，日期字段主体整行可打开日期选择器。
- 类别、位置和单位归入同一管理区，只提供一次选择与管理说明。“再次购买”成对继承有效数量和单位，并在折叠区外展示继承摘要；原数量为零时两者同时清空。
- 底部保存栏使用玻璃功能层；主操作为“保存”或“保存修改”，新增模式才显示“保存并继续”。
- 宽度小于 320dp 或字体缩放达到 130% 时，底部按钮纵向排列。
- 表单错误滚动到首个错误字段并请求焦点；任何离开脏表单的入口（包括“查看相关食品”）均复用离开确认。
- 编辑时重扫条码仍保存到原食品；异步查询商品名称不得清除用户已填写内容的未保存状态。

### 6.4 食品详情页

- 视觉顺序：照片/Emoji → 名称 → 大字号剩余天数/到期状态 → 核心日期 → 数量与位置 → 标签 → 最近操作 → 次要操作。
- 可编辑信息不伪装为静态文本；统一通过顶部“编辑”或明确行操作进入编辑。
- “吃完”“丢弃”等高频操作可放在底部功能层；永久删除只在更多菜单中出现。
- 最近操作使用时间线或分隔列表，不为每条记录创建独立高阴影卡片。

### 6.5 设置页

- 分组顺序：提醒设置 → 外观 → 数据与备份。
- 每个设置行最小高度 52dp，标题和说明左对齐，控件右对齐；字体放大时改为上下排列。
- 通知权限遵循 Android 系统流程；禁用时跳转系统设置，不模拟 iOS 设置页。
- 数据与备份只显示“导出备份”“导入备份”两个一级入口；导出后再以可点击设置行选择分享、上次目录或其他目录。覆盖当前数据必须使用破坏性确认。

### 6.6 全屏转盘

- 作为临时全屏任务覆盖当前页面，不改变主导航选择。
- Android 返回与左上关闭行为一致；旋转期间需等待结束或先明确停止。
- 关闭后回到原滚动位置；查看结果详情时关闭转盘再进入详情。

## 7. 响应式、系统栏与无障碍

### 7.1 响应式

- 基准设计宽度为紧凑手机 360–430dp；不得为单一设备宽度写死布局。
- 小于 320dp 或字体放大时：横向按钮改纵向、统计项改纵向、元数据允许换行。
- 横屏时内容最大宽度建议 680dp 并居中；不无限拉伸卡片和表单。
- 所有列表保留系统栏、IME、顶部栏、底部栏和 FAB 的安全间距。

### 7.2 系统行为

- 顶部栏使用 `statusBarsPadding()`；底部栏和 Sheet 使用 `navigationBarsPadding()`。
- 输入页响应 IME inset，聚焦字段不得被键盘或保存栏遮挡。
- Android 返回优先级：关闭菜单/Sheet/Dialog → 退出选择模式 → 关闭表单/详情/设置 → 系统导航。
- 权限、文件选择、日期时间选择与分享继续使用 Android 系统能力。

### 7.3 无障碍

- 最小触控区 48×48dp；普通正文对比度 4.5:1；大字、图标与控件边界 3:1。
- 支持至少 200% 字体缩放，不裁切主要内容或操作。
- Emoji 和照片必须有与功能相关的描述；纯装饰图标设置为空语义。
- 图标按钮提供动作名称，例如“筛选”“减少牛奶的数量”，不只描述图形。
- 选中、展开、禁用、错误和加载状态暴露对应 Compose semantics。
- 焦点顺序遵循视觉阅读顺序；Dialog 打开后焦点进入标题或首个操作，关闭后返回触发控件。
- 不使用颜色、振动或声音作为唯一反馈。

## 8. Compose 映射

### 8.1 令牌结构

建议将现有 `FoodpirationTheme` 扩展为语义令牌，而不是在 Composable 内直接写颜色和尺寸：

```kotlin
@Immutable
data class AppColors(
    val textPrimary: Color,
    val textSecondary: Color,
    val surfacePrimary: Color,
    val surfaceSecondary: Color,
    val expiryExpired: Color,
    val expiryWeek: Color,
    val expiryMonth: Color,
    val expiryLater: Color,
    val glassRegular: Color,
    val glassStrong: Color,
)

object AppSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val section = 32.dp
}

object AppRadii {
    val small = 12.dp
    val medium = 16.dp
    val large = 20.dp
    val xLarge = 24.dp
}
```

### 8.2 Material 3 对应关系

| 规范组件 | Compose 基础 | 项目封装建议 |
|---|---|---|
| 顶部栏 | `Surface` / `Row` | `AppGlassTopBar` |
| 按钮 | `Button` / `FilledTonalButton` / `OutlinedButton` | `AppPrimaryButton` 等语义封装 |
| 食品卡片 | `Card` + `combinedClickable` | 保留 `FoodCard`，改用令牌 |
| 输入框 | `OutlinedTextField` | `AppTextField` |
| Chip | `FilterChip` / `InputChip` | `AppFilterChip` / `ManageableChoiceChip` |
| 分段选择 | `SingleChoiceSegmentedButtonRow` | `AppSegmentedControl` |
| Sheet | `ModalBottomSheet` | `AppBottomSheet` |
| Dialog | `AlertDialog` | `AppConfirmDialog` |
| Snackbar | `SnackbarHost` | 统一 `AppSnackbarHost` 配色与圆角 |
| 滑动卡片 | `SwipeToDismissBox` | 保留手势并增加可访问替代操作 |

### 8.3 实现约束

- 禁止在页面 Composable 中新增未登记的 `Color(0x...)`、圆角或常用间距；先补充主题令牌。
- `MaterialTheme.colorScheme` 继续承载标准 Material 语义，Foodpiration 专用状态通过扩展主题提供。
- Blur 必须是渐进增强；任何玻璃组件都先实现不透明回退。
- 动效统一读取系统动画缩放；测试环境可关闭无限或长时动效。
- UI 测试依赖的现有 `testTag` 和内容描述在视觉重构中保留，除非同步更新测试。

## 9. 现有 UI 迁移表

| 当前区域 | 处理 | 下一步实现要求 |
|---|---|---|
| `FoodpirationTheme` 蓝白浅/深配色 | **保留并扩展** | 拆分语义色、到期色、材质和完整 Typography |
| 首页顶部栏 | **重新设计** | 玻璃功能层、滚动边缘效果、保留 Android inset |
| 库存/记录分段选择 | **令牌化** | 统一高度、胶囊圆角、选中动画与 48dp 触控区 |
| 临期概览卡片 | **保留结构并令牌化** | 使用品牌容器，不使用玻璃；响应字体放大 |
| 搜索与筛选 | **优化** | 统一 52dp 高度、筛选激活标记、Chip 状态 |
| `FoodCard` | **重新设计外观** | 4dp 状态条、20dp 圆角、语义色和清晰信息层级 |
| `QuantityStepper` | **保留行为并优化** | 等宽数字、组语义、48dp 控件和边界状态 |
| `FormSection` | **令牌化** | 20dp 圆角、标准内容表面、统一标题和间距 |
| `Field` / `EditableChoice` / `DateInput` | **统一封装** | 标签、错误、聚焦、只读和清除状态一致 |
| 顶部/底部保存与选择栏 | **重新设计材质** | 功能层玻璃、系统栏 inset、窄屏纵向按钮 |
| Dialog / Bottom Sheet / Menu | **统一外观** | 强玻璃或不透明回退、24/16dp 圆角、破坏性分组 |
| FAB | **保留用途并优化** | 56dp 高度、胶囊外观、正确显示条件与动效 |
| 空状态 | **补全规范** | 区分无数据、无结果、错误及对应 CTA |
| “今天吃什么”转盘 | **保留特色并优化** | 降低色彩噪音、减少动画替代、结果 announcement |
| Material Icons 与食品 Emoji | **保留** | 统一 18/24/32dp 规格；不导入 SF Symbols |

推荐实施顺序：主题令牌 → 通用表面与按钮 → 顶部/底部功能层 → 食品卡片 → 表单 → 弹层 → 各页面组合 → 动效与无障碍验收。

## 10. 命名约定

- 设计令牌：点分层级、小写语义名，如 `color.expiry.week`、`radius.large`。
- Kotlin 令牌：camelCase，如 `expiryWeek`、`surfacePrimary`。
- Composable：`App` + 语义名，如 `AppGlassTopBar`，业务组件保留业务名，如 `FoodCard`。
- 布尔状态使用正向语义：`selected`、`enabled`、`loading`、`destructive`。
- 禁止使用外观编号命名，如 `blue1`、`card2`、`bigRadius`；使用角色和用途命名。
- Figma 如建立项目文件，页面建议为 `Foundations`、`Components`、`Patterns`、`Screens`；变量命名与本规范一致。

## 11. 设计与代码评审清单

### 11.1 Foundations

- [ ] 所有颜色、字号、间距和圆角均来自语义令牌。
- [ ] 浅色与深色模式均已检查，文字和图标对比度达标。
- [ ] 到期、错误、选中和禁用状态不只依靠颜色。
- [ ] 内容层没有滥用玻璃、模糊、阴影或高光。

### 11.2 Components

- [ ] 所有交互目标至少 48×48dp，并提供按下、聚焦和禁用状态。
- [ ] 组件在加载、错误、空数据和长文案下不改变关键布局或丢失操作。
- [ ] Dialog、Sheet、菜单和 Snackbar 的层级与关闭行为一致。
- [ ] 破坏性操作位置、颜色、文案和确认流程明确。

### 11.3 Layout

- [ ] 页面使用 16dp 水平边距和 4dp 网格，没有临时间距。
- [ ] 系统状态栏、导航栏、IME、FAB 和底部操作栏不会遮挡内容。
- [ ] 320dp 紧凑宽度、横屏和 200% 字体缩放均可完成主要任务。
- [ ] Android 返回键/手势与页面返回、弹层关闭行为一致。

### 11.4 Accessibility and motion

- [ ] TalkBack 能识别控件名称、角色、状态和替代操作。
- [ ] 焦点顺序与视觉顺序一致，模态关闭后焦点正确恢复。
- [ ] 关闭动画时功能完整，转盘可直接给出结果。
- [ ] 图片、Emoji、图标和状态提示具有正确语义。

### 11.5 Regression

- [ ] 库存、历史、添加/编辑、详情、设置和转盘页面均完成视觉检查。
- [ ] 搜索、筛选、多选、滑动、数量归零、撤销、备份和权限流程行为未改变。
- [ ] 现有 UI 测试的 `testTag`、文本语义和关键控件仍可定位。

## 12. 官方参考与授权说明

- [Apple iOS 27 and iPadOS 27 UI Kit（Figma Community）](https://www.figma.com/community/file/1651309003795292092/ios-and-ipados-27)
- [Apple Human Interface Guidelines](https://developer.apple.com/design/human-interface-guidelines/)
- [Apple HIG：Materials / Liquid Glass](https://developer.apple.com/design/human-interface-guidelines/materials)
- [Apple HIG：Designing for iOS](https://developer.apple.com/design/human-interface-guidelines/designing-for-ios)
- [Apple Design Resources](https://developer.apple.com/design/resources/)
- [Material Design 3](https://m3.material.io/)
- [Android Accessibility](https://developer.android.com/guide/topics/ui/accessibility)

Apple 资料用于研究和参考。本规范中的 Foodpiration 令牌、Compose 映射和组件规则是面向本 Android 项目的独立实现，不授予复制、打包或再分发 Apple 设计资产的权利。若官方指南或 Android 平台要求更新，以可访问性、平台行为和业务可用性为优先，并在修改本文件版本后再实施。
