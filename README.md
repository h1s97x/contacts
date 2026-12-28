# ZenKit 联系人（ZenKit Contacts）

面向国内使用习惯的 Android 原生通讯录应用，全简体中文界面，直接读写系统通讯录（`ContactsContract`），纯本地、无网络权限、无账号、无云同步、无 AI、无广告、无统计。

> 当前状态：**v0.2.0 视觉与动效升级版**（debug APK 已产出，73 个 JVM 单元测试全部通过；已在共享模拟器 `CnbPocket_API36` 上完成浅色 / 深色关键界面自查，详见「验证结果」）。

## 功能

### 联系人列表

- 读取系统联系人：头像（有照片显示照片，否则按姓名生成彩色首字头像）、显示名（姓名 → 公司 → 首个号码 → 邮箱 → 「未命名联系人」）、首选号码（按 3-4-4 / 区号规则格式化）、收藏星标。
- A–Z 快速索引：按显示名首字拼音首字母分组，右侧 27 格索引条（A–Z 与 `#`）支持点按与滑动，并显示当前字母气泡；滚动时顶部吸顶分组头（`LazyColumn` + `stickyHeader`）。
- 搜索：顶部搜索框，支持姓名子串、拼音首字母前缀（如 `zs` → 张三）、号码片段（含 `+86` / `0086` 归一化）、邮箱子串；空格分词，多个关键字需同时命中。
- 筛选：「全部 / 收藏」胶囊切换，可与搜索叠加；无结果时提供「清除筛选」。
- 新建联系人悬浮按钮（+），多选时自动收起。
- 多选与批量操作：长按联系人进入多选（行内勾选圆圈、顶部「已选 N 项」与「全选 / 取消全选」、底部悬浮操作条），可批量收藏、取消收藏、删除；每个批量写操作先弹确认对话框，完成后用提示条汇报结果（全部成功 / 部分失败列出失败数与原因 / 失败原因），全部成功才退出多选，部分失败保留失败的选中项；返回键与左上角关闭按钮均可退出多选。
- 状态兜底：加载骨架（流光扫过 8 行占位）、读取失败（可重试）、还没有联系人、没有匹配结果（搜索无结果与收藏为空给出不同引导），均带淡入缩放动效。

### 联系人详情

- 大头像、显示名、副标题（公司 · 职位）。
- 快捷操作：「拨号」「短信」跳转系统拨号盘 / 短信应用（仅 `ACTION_DIAL` / `ACTION_SENDTO`，不直接拨出、不自动发送）；无号码时按钮置灰并提示。
- 信息卡片：电话（每行可点按拨号，右侧圆形按钮发短信）、邮箱（点按发邮件）、地址、重要日期（生日显示格式 · 周岁 · 倒数，纪念日显示格式 · 第 N 年 · 倒数）、备注；无内容的卡片不展示。
- 顶栏：返回、添加到收藏 / 取消收藏（二次确认，星标切换有回弹动效）、编辑。

### 新建 / 编辑 / 删除

- 编辑页字段：姓名、公司、职位；多条电话（手机 / 住宅 / 工作 / 其他）；多条邮箱（个人 / 工作 / 其他）；多条地址（住宅 / 工作 / 其他）；生日与纪念日（Material 3 日期选择器，支持「只记录月日（不记年份）」）；备注。
- 动态增删电话、邮箱、地址行；类型通过下拉菜单选择。
- 校验：姓名最多 60 字、公司 / 职位最多 100 字、备注最多 2000 字；号码规范化后 5–15 位数字、邮箱格式校验；姓名、电话、邮箱至少填写一项；保存时错误项标红并给出中文提示。
- **写操作二次确认**：保存新联系人（「保存新联系人？」）、保存修改（「保存修改？」）、删除（「删除联系人？」）、收藏 / 取消收藏均弹出确认对话框；编辑页有未保存修改时返回会提示「放弃修改？」。
- 写入方式：`ContentProviderOperation` 批量提交；新建时插入本地账户的 RawContact 及 Data 行；编辑时只重写本应用管理的资料行（姓名、公司职位、电话、邮箱、地址、生日 / 纪念日、备注），保留头像、群组、关系等其他行；删除按聚合联系人的 `CONTACT_ID` 删除其全部 RawContacts；收藏更新 RawContact 的 `STARRED`。
- 操作结果用底部 Snackbar 提示；写入失败（无权限、联系人已被删除等）给出中文错误。

### 权限

- 仅声明 `READ_CONTACTS`、`WRITE_CONTACTS`，**没有 `INTERNET` 权限**。
- 首次进入显示引导页说明用途，点击「允许访问通讯录」后拉起系统权限弹窗；被拒绝后显示「需要通讯录权限」空状态，可「重新授权」或「前往系统设置」。
- 从系统设置返回应用时在 `onResume` 自动重新检查权限并刷新数据。

### 视觉与交互

- Jetpack Compose + Material 3，单 Activity 全屏 edge-to-edge + 单个根 ViewModel（`StateFlow` 状态 + `SharedFlow` 事件）。
- **ColorOS 17 风格色板**：在 `zenkit-common` 的 `ZenKitTheme` 之上定义浅 / 深两套 `ContactsPalette`（橙色强调色 `#FE8B28` / `#FF9A45`、柔和强调底色 `accentSoft`、危险色、发丝线 `hairline`、骨架屏 `shimmerBase` / `shimmerHighlight` 等），深色模式跟随系统；浅色背景使用 `ZenKitColors.LightBackground`，卡片与输入框用 `surface` / `surfaceAlt` 分层。
- **大圆角与间距体系**：`ContactsShapes` 统一卡片 22dp / 小卡片 18dp、编辑弹层顶部 28dp、输入与下拉 16dp、菜单 20dp、胶囊全圆角；页面左右留白 20dp，卡片内 12–14dp，列表行高 64dp；同组联系人拼成圆角卡片块（组首 20dp、组尾 20dp、组内 4dp），分组头与卡片间留出呼吸感。
- **字体层级**：`ContactsTypography` 定义 32sp 页面大标题、26sp 详情姓名、22sp 多选标题、18sp 卡片标题、16sp 正文、14sp 辅助、12 / 11sp 标签，字重与行高成对定义。
- **统一头像**：`ContactAvatar` 无照片时按姓名生成「纵向渐变 + 顶部高光 + 细描边」的彩色首字头像（10 色稳定哈希，`AvatarColors.forName`），列表 44dp、详情 104dp，浅 / 深色描边透明度不同；有照片时异步解码淡入，LruCache 16 MB。
- **组件**：Canvas 绘制的 `AppIcon`（19 种图标，可调描边宽度）、`PillButton`（主 / 次按钮）、`FilterPill`、`StateBadge`（空状态渐变徽标）、`SectionHeader`（强调竖条 + 字母 + 计数）、`AlphabetIndexBar`（拖动时右侧字母气泡）、`SelectionActionBar`（底部悬浮胶囊操作条）、详情信息卡。
- **动效**（`ui/components/ContactsMotion.kt`）：
  - `pressScale`：所有可点按元素按下时弹性缩小（0.84–0.97 倍，弹簧阻尼 0.55），松手回弹；列表行按下 0.978 倍。
  - `Reveal`：详情页、权限引导页内容分块错峰淡入上移（每块间隔 50–70ms）；空状态 / 错误状态淡入 + 0.94 倍缩放入场。
  - 列表首屏逐行入场（每行延迟 26ms，最多错峰 8 行），已出现的联系人不会重复播放。
  - 标题栏：列表滚动后大标题收紧、副标题淡出、底部分隔线渐显；搜索 / 多选切换用 `AnimatedContent` 上滑淡入切换头部形态，筛选胶囊随多选展开 / 收起。
  - 索引条：拖动时字母逐格高亮并触发 `CLOCK_TICK` 触感，右侧 60dp 橙色气泡跟随显示当前字母，抬手后气泡缩放淡出。
  - 页面转场（`ContactsApp` 的 `AnimatedContent`）：进入详情自右推入、列表左移 1/4 并淡出；返回列表详情向右滑出、列表回位；编辑 / 新建以底部弹层（顶部 28dp 大圆角 + 20dp 投影）自下而上弹簧滑入，关闭时向下滑出；弹层退出时保持在最上层露出下层页面。
  - 编辑弹层内：新增行用 `animateContentSize` 平滑展开，类型下拉使用 Material 3 `DropdownMenu`，日期选择器统一为圆角 28dp 与橙色调。
  - 确认对话框：52dp 圆形语义图标（保存 / 编辑 / 删除 / 收藏 / 放弃分别配色）+ 胶囊按钮；破坏性操作确认触发拒绝触感，普通确认触发确认触感。
  - 收藏星标切换带回弹缩放；多选勾选圆圈弹簧放大；底部操作条自下滑入。
  - 加载骨架：8 行 64dp 占位，渐变高光 1300ms 循环扫过。
- **触感**（`ContactsHaptics`）：点按 `CONTEXT_CLICK`、索引拖动 / 勾选 `CLOCK_TICK`、长按 `LONG_PRESS`、确认 `CONFIRM`、破坏性操作 / 失败 `REJECT`（API 30+，低版本回退 `LONG_PRESS`）。
- **提示条**：Snackbar 为 18dp 圆角，浅色为深底白字、深色为 `surfaceAlt` 底正常文字色，位于底部操作条与悬浮按钮之上。
- 仅图标资源使用 ZenKit v1 统一图标：`mipmap-xxxhdpi/ic_launcher_foreground.png` + `ic_launcher_background.png` 作为自适应图标前景 / 背景层，`mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml` 引用；另将完整图标 `contacts.png` 生成 mdpi–xxxhdpi 传统 `ic_launcher.png` / `ic_launcher_round.png` 兜底。`AndroidManifest.xml` 的 `android:icon` / `android:roundIcon` 指向 `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`（本轮未改动图标）。

### 首版明确未做

- 账号登录、云同步、云备份、联系人分享 / 二维码、导入导出 vCard、合并 / 转发联系人。
- 全拼搜索（如 `zhangsan`）、拼音多音字纠错、生僻字首字母识别、通话记录 / 拨号盘、群组管理、铃声与自定义字段。
- 编辑头像、编辑其他应用写入的扩展字段（仅保留不展示）。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose（`compose-bom` 未使用，显式 1.7.8）+ Material 3 1.4.0
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，JVM 17
- minSdk 26 / targetSdk 36 / compileSdk 36
- ViewModel：`lifecycle-viewmodel-compose` 2.10.0 + `lifecycle-runtime-compose`（`collectAsStateWithLifecycle`）
- 共享设计系统：`com.zenkit:common` 0.1.0（本仓库不修改，通过 `-PzenkitCommonPath=F:/code/h1s97x/zenkit-common` 以 composite build 引用；复用 `ZenKitTheme`、`ZenKitColors`、`ZenKitShapes`）
- 依赖原则：除 Compose / AndroidX / `zenkit-common` 外不引入额外三方库（不依赖 libphonenumber、Room、DataStore 等）；测试只用 `kotlin("test-junit")`
- 数据来源：系统 `ContactsContract`（`Contacts` / `RawContacts` / `Data`），不设本地数据库
- 界面文案：未使用多语言资源体系，`res/values/strings.xml` 仅含 `app_name`（联系人），界面中文文案直接写在 Compose 代码中

## 权限与隐私

- `AndroidManifest.xml` 只声明 `android.permission.READ_CONTACTS` 与 `android.permission.WRITE_CONTACTS`，**未声明 `INTERNET`**，无任何网络代码。
- 除系统通讯录外不保存任何数据；仅在 `SharedPreferences`（`contacts_prefs`）中记录一个「是否已弹过权限请求」的布尔值，用于区分首次引导与被拒空状态。
- 无账号、无云同步、无崩溃上报、无埋点。

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/contacts/
  MainActivity.kt              单 Activity，edge-to-edge，onResume 触发权限检查与数据刷新
  ContactsApplication.kt       持有 AppContainer
  domain/                      纯 Kotlin 业务逻辑（不依赖 Android，全部可 JVM 单测）
    model/ContactModels.kt     联系人 / 摘要 / 草稿模型，电话·邮箱·地址·日期类型枚举
    format/PhoneFormatter.kt   号码归一化、去区号规范化、中国大陆格式化、合法性判断
    format/ContactDisplay.kt   显示名回退链、副标题、头像首字缩写
    index/Pinyin.kt            零依赖拼音首字母（GBK 编码 + GB2312 一级字库边界字）
    index/ContactIndex.kt      A–Z 分组建模与中文拼音排序（Collator zh_CN）
    search/ContactSearch.kt    搜索分词与匹配（姓名 / 首字母前缀 / 号码 / 邮箱）
    date/ContactDates.kt       生日纪念日解析、格式化、周岁、倒数、2 月 29 日处理
    validation/ContactValidator.kt  草稿清洗与校验
  data/                        ContactsContract 读写
    ContactsRepository.kt      仓库接口与 ContactWriteException
    SystemContactsRepository.kt 系统通讯录实现（3 次查询列表、详情、批量写入、删除、收藏）
    ContactAssembler.kt        Data 行 → 领域模型的纯 Kotlin 装配器与类型映射
    AppContainer.kt            轻量手动依赖容器
  permissions/ContactsPermissions.kt  读写权限检查与跳转应用设置
  ui/
    ContactsViewModel.kt       列表 / 详情 / 编辑 / 多选状态，批量收藏·删除、确认弹窗、事件流、IO 调度
    ContactsUiState.kt         所有界面状态（含多选 selection / batchBusy 与派生属性）与事件模型
    ContactsApp.kt             页面路由与转场（AnimatedContent）、返回键、权限弹窗启动、Snackbar、确认对话框
    ContactIntents.kt          拨号 / 短信 / 邮件系统 Intent 跳转
    selection/SelectionOps.kt  多选集合的纯 Kotlin 操作（toggle / toggleAll / prune）与 BatchOutcome 结果汇总
    screen/ContactListScreen.kt    首页：标题 / 搜索 / 多选三种头部、筛选胶囊、骨架屏、吸顶分组列表、索引条与字母气泡、悬浮按钮、多项操作条
    screen/ContactDetailScreen.kt  详情页：大头像、快捷操作、信息卡片、星标回弹、分块入场
    screen/ContactEditorScreen.kt  新建 / 编辑底部弹层：动态表单、类型下拉、日期选择器、校验、保存按钮
    screen/PermissionScreen.kt     权限检查脉冲动画、权限引导页与拒绝空状态
    components/ContactsIcons.kt    Canvas 绘制的 AppIcon 图标集（19 种）
    components/ContactsMotion.kt   动效与触感基础：ContactsHaptics、pressScale、Reveal
    components/ContactAvatar.kt    统一渐变首字头像、照片异步加载（LruCache 16 MB）与淡入
    theme/ContactsTheme.kt     浅 / 深色 ContactsPalette、ContactsTypography、ContactsShapes
app/src/main/res/
  values/strings.xml           应用名（联系人）
  values/themes.xml            无 ActionBar 的启动主题
  mipmap-anydpi-v26/           自适应图标（ic_launcher / ic_launcher_round）
  mipmap-xxxhdpi/              自适应前景 / 背景层 PNG（432×432）
  mipmap-mdpi … xxxhdpi/       传统兜底 PNG（48 / 72 / 96 / 144 / 192）
app/src/test/java/com/zenkit/contacts/
  domain/PhoneFormatterTest.kt   7 个用例
  domain/PinyinTest.kt           7 个用例
  domain/ContactIndexTest.kt     5 个用例
  domain/ContactSearchTest.kt    10 个用例
  domain/ContactDisplayTest.kt   6 个用例
  domain/ContactDatesTest.kt     11 个用例
  domain/ContactValidatorTest.kt 10 个用例
  data/ContactAssemblerTest.kt   8 个用例
  ui/SelectionOpsTest.kt         9 个用例（多选 toggle / 全选 / 裁剪与 BatchOutcome 文案）
```

## 构建与测试

环境要求：JDK 17、Android SDK（compileSdk 36）。需搭配本地 `zenkit-common` 源码：

```bash
# 单元测试（73 个）
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain
```

本机 C 盘空间紧张时建议把 Gradle 缓存放到其他盘：`GRADLE_USER_HOME=F:/gradle ./gradlew ...`。

## 验证结果

- `:app:testDebugUnitTest`：**73 个测试全部通过**（9 个测试文件，BUILD SUCCESSFUL，0 失败 / 0 跳过）。
- `:app:assembleDebug`：**构建成功**，APK 约 10.8 MB（11,371,122 字节，`app/build/outputs/apk/debug/app-debug.apk`）。
- `aapt2 dump badging` 核对产物：包名 `com.zenkit.contacts`、版本 0.2.0 (2)、应用名「联系人」、`android:icon` 指向 `res/mipmap-anydpi-v26/ic_launcher.xml`、权限仅 `READ_CONTACTS`、`WRITE_CONTACTS` 与 AndroidX 自动附加的 `com.zenkit.contacts.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`（无 `INTERNET`）。
- **模拟器自查**（共享模拟器 `CnbPocket_API36`，1080×2400，系统语言英文，预置 21 位联系人；按「浅色 / 深色关键界面」逐屏截图核对，共四轮：前三轮在主屏，第四轮主屏被其他会话持续抢占，改在模拟器内建的模拟副屏上复验删除修复）：
  - 浅色：权限引导页 → 系统权限弹窗（允许）→ 列表（分组卡片、展开的大标题、渐变首字头像、收藏星标）→ 索引条拖动（字母气泡跟随、滚动到对应分组）→ 搜索（`zs` 命中张三 / 郑爽，搜索时隐藏索引条）→ 收藏筛选 → 多选与批量操作（勾选、已选数头部、底部操作条、确认对话框、结果 Snackbar）→ 详情页（信息卡片、星标切换）→ 编辑底部弹层（表单分组、添加按钮、日期选择器、放弃修改确认）。
  - 权限链路补验：撤销权限后冷启动回到引导页 → 系统弹窗点「Don't allow」→「需要通讯录权限」空状态页（三条说明 +「重新授权」「前往系统设置」）→ 点「重新授权」→ 允许 → 列表自动恢复 21 位联系人。
  - 新建链路（第三轮）：列表悬浮按钮 → 新建联系人弹层（姓名、号码输入与校验样式）→ 保存前确认「保存新联系人？」→ Snackbar「已保存新联系人」并回到列表（22 位）→ 搜索 `TestQA` 命中 → 长按进入多选 → 批量删除确认「删除所选联系人？」→ 确认后报「删除失败：联系人不存在或已被删除」（见下方 ⑤）。
  - 删除修复复验（第四轮，模拟副屏 `overlay_display_devices 1080×2400/420`，与主屏隔离）：新建联系人弹层输入 `TestDel` 与手机号 → 保存前确认「保存新联系人？」→「正在保存…」→ 列表 22 位、索引条新增 T → 搜索 `TestDel` 命中 1 位 → 长按进入多选「已选 1 项」→ 底部操作条「删除」→ 确认「删除所选联系人？」→ Snackbar「已删除 1 位联系人」、退出多选、计数恢复 21 位 → 搜索框保留 `TestDel` 时显示「没有找到匹配的联系人」空状态与「清除筛选」；`adb content query` 确认聚合联系人、RawContact 与 Data 行均已删除，通讯录剩 21 位。
  - 深色：列表、详情、编辑弹层、多选、确认对话框、结果 Snackbar、权限引导页、冷启动闪屏与加载骨架；确认深色下无白底闪烁、Snackbar 为深色底。
  - 日期选择器在英文系统下固定显示简体中文（标题「选择日期 / 选定的日期」、月份「2026年12月」、星期「一…日」、取消 / 确定），点选日期并确定能正确回填（生日 2026年12月15日）。
  - 自查中发现并修复 5 个问题后复验通过：① 索引条拖到没有联系人的字母时列表不动 → 吸附到后面最近的有联系人分组；② 搜索时右侧仍显示灰色索引条 → 搜索时隐藏；③ 深色模式冷启动闪屏为白底 → 增加 `values-night` 深色窗口主题与底色；④ 日期选择器英文系统下标题为英文 → 对话框内容内层再提供中文上下文；⑤ 批量删除报「删除失败：联系人不存在或已被删除」→ 删除改为按 `CONTACT_ID` 删除 RawContacts（API 36 上直接对 `Contacts` 聚合 URI 执行 delete 返回 0 行），第四轮在模拟副屏复验通过。
- **未做真机实测**：
  - 真机上的触感反馈（`ContactsHaptics`）与弹簧动效手感、以及 OPPO ColorOS 17 系统环境下（而非 AOSP 模拟器）的状态栏 / 导航栏 / 字体渲染差异。
  - 「前往系统设置」跳转并在系统设置里改权限后返回自动刷新；「拨号」「短信」跳转系统拨号盘 / 短信应用。
  - 详情页单条删除、编辑后保存修改确认（「保存修改？」）、电话 / 邮箱 / 地址类型下拉菜单、删除单条电话 / 邮箱 / 地址行、纪念日（非生日）选择。
  - 列表标题随滚动收起、空通讯录（0 位联系人）状态、部分失败（部分成功）的批量结果提示。
  - 超大字体系数、横屏、折叠屏、小屏设备、深色模式下系统权限弹窗本身的配色。
  - release 构建签名、混淆与多 ABI / split APK 体积；第三方可同步账户（OPPO / Google 等）联系人的删除与编辑在真实同步账户下的表现。

## 已知限制与风险

- **拼音首字母**：仅覆盖 GB2312 一级汉字（常用字），二级字库生僻字与繁体字归入 `#`；多音字取 GB2312 排序读音（如「曾」按 Z 处理而非 C）；拉丁字母名称的 `Pinyin.initials` 返回全部字母大写序列，因此英文名搜索以姓名子串为主。
- **搜索不支持全拼**（`zhangsan` 不能命中「张三」），也不支持拼音首字母子串（仅前缀）。带空格的 `+86 138...` 搜索因按空格分词，`+86` 单独作为关键字无法命中；不带空格的 `+8613800138000` / `008613800138000` 可正常命中。
- **编辑写入策略**：编辑时优先选择本地账户（`ACCOUNT_TYPE` / `ACCOUNT_NAME` 为空）的 RawContact，找不到则改写该聚合联系人的第一条 RawContact，并删除其被本应用管理的 6 类资料行（以及生日 / 纪念日事件行）后重建。第三方同步账户的 RawContact 被改动后，下次同步可能被覆盖；其他类型事件（如其他纪念日）与头像、群组、关系、网站等行保留但不在本应用展示或编辑。新建联系人写入本地账户，不指定 SIM / Google 账户。
- **删除策略**：按 `CONTACT_ID` 删除该聚合联系人下的全部 RawContacts（API 36 模拟器实测直接对 `Contacts` 聚合 URI 执行 `delete` 返回 0 行）。本地联系人（空账号）被物理删除；可同步账户的 RawContact 会被标记待删、聚合联系人立即消失，但真实同步账户下仍需系统同步适配器完成后续清理，该场景未实测。
- **号码校验为宽松规则**：规范化后 5–15 位数字即可保存，不校验号码归属地或运营商；格式化只处理中国大陆 11 位手机号与带区号固话（010 / 02x 三位区号，其余四位），其他号码原样显示数字。
- **一次性加载全部联系人**：列表查询一次读出全部摘要（3 次查询）并在内存中分组 / 过滤，未做分页或增量加载；超大通讯录（数千条以上）滚动仍依赖 `LazyColumn` 复用，但首次加载与分组排序耗时未做专项优化。
- **未做配置变更与小屏适配的专门验证**：横屏、折叠屏、超大字体的界面表现未实测。
- **未做 ViewModel / 界面自动化测试**：73 个单测只覆盖 `domain/`、纯 Kotlin 的 `ContactAssembler` 与 `ui/selection/SelectionOps`；`SystemContactsRepository`、`ContactsViewModel` 与所有 Compose 界面依赖设备实测。
- **动效节奏与触感强度未经真机体感确认**：`pressScale` 按压回弹、`Reveal` 分块入场、编辑弹层弹簧滑入 / 滑出、星标回弹与索引条触感只能在真机上确认手感；模拟器上核对了各动效的起止状态与静态观感，未做逐帧性能分析。
- **仅在 debug 签名下构建**：未配置 release 签名与混淆规则；仓库暂无 `.cnb.yml` CI。

## 对共享库 zenkit-common 的建议（本次未修改）

本次只复用 `ZenKitTheme`、`ZenKitColors`、`ZenKitShapes`，以下内容先在本应用本地实现，建议在出现第二个同类工具复用时再下沉：

- 语义色板：`surfaceAlt`、`accentSoft` / `onAccentSoft`、`danger` / `dangerSoft`、`hairline`、`scrim`，以及浅 / 深两套完整取值。
- 字体层级：页面大标题、卡片标题、正文、辅助说明、胶囊标签的统一 `Typography`。
- 通用组件：Canvas 图标集、胶囊按钮（`PillButton`）、筛选胶囊、确认 / 破坏性 `AlertDialog`、空状态 / 错误状态徽标、吸顶分组头、字母索引条。
- 动效与触感基础：`ContactsHaptics`、`Modifier.pressScale`、`Reveal`（0.2.0 新增，见 `ui/components/ContactsMotion.kt`）。
- 纯 Kotlin 工具：`Pinyin`（拼音首字母）、`PhoneFormatter`、`ContactDates` 中的日期相对标签、`SelectionOps`（多选集合操作）。
