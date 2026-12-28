# ZenKit 联系人（ZenKit Contacts）

面向国内使用习惯的 Android 原生通讯录应用，全简体中文界面，直接读写系统通讯录（`ContactsContract`），纯本地、无网络权限、无账号、无云同步、无 AI、无广告、无统计。

> 当前状态：**v0.1.0 MVP 已可构建**（debug APK 已产出，64 个 JVM 单元测试全部通过；尚未在模拟器 / 真机上做交互验收，详见「验证结果」）。

## 功能

### 联系人列表

- 读取系统联系人：头像（有照片显示照片，否则按姓名生成彩色首字头像）、显示名（姓名 → 公司 → 首个号码 → 邮箱 → 「未命名联系人」）、首选号码（按 3-4-4 / 区号规则格式化）、收藏星标。
- A–Z 快速索引：按显示名首字拼音首字母分组，右侧 27 格索引条（A–Z 与 `#`）支持点按与滑动，并显示当前字母气泡；滚动时顶部吸顶分组头（`LazyColumn` + `stickyHeader`）。
- 搜索：顶部搜索框，支持姓名子串、拼音首字母前缀（如 `zs` → 张三）、号码片段（含 `+86` / `0086` 归一化）、邮箱子串；空格分词，多个关键字需同时命中。
- 筛选：「全部 / 收藏」胶囊切换，可与搜索叠加；无结果时提供「清除筛选」。
- 新建联系人悬浮按钮（+）。
- 状态兜底：读取中、读取失败（可重试）、还没有联系人、没有匹配结果。

### 联系人详情

- 大头像、显示名、副标题（公司 · 职位）。
- 快捷操作：「拨号」「短信」跳转系统拨号盘 / 短信应用（仅 `ACTION_DIAL` / `ACTION_SENDTO`，不直接拨出、不自动发送）；无号码时按钮置灰并提示。
- 信息卡片：电话（每行可点按拨号，右侧圆形按钮发短信）、邮箱（点按发邮件）、地址、重要日期（生日显示格式 · 周岁 · 倒数，纪念日显示格式 · 第 N 年 · 倒数）、备注；无内容的卡片不展示。
- 顶栏：返回、添加到收藏 / 取消收藏（二次确认）、编辑。

### 新建 / 编辑 / 删除

- 编辑页字段：姓名、公司、职位；多条电话（手机 / 住宅 / 工作 / 其他）；多条邮箱（个人 / 工作 / 其他）；多条地址（住宅 / 工作 / 其他）；生日与纪念日（Material 3 日期选择器，支持「只记录月日（不记年份）」）；备注。
- 动态增删电话、邮箱、地址行；类型通过下拉菜单选择。
- 校验：姓名最多 60 字、公司 / 职位最多 100 字、备注最多 2000 字；号码规范化后 5–15 位数字、邮箱格式校验；姓名、电话、邮箱至少填写一项；保存时错误项标红并给出中文提示。
- **写操作二次确认**：保存新联系人（「保存新联系人？」）、保存修改（「保存修改？」）、删除（「删除联系人？」）、收藏 / 取消收藏均弹出确认对话框；编辑页有未保存修改时返回会提示「放弃修改？」。
- 写入方式：`ContentProviderOperation` 批量提交；新建时插入本地账户的 RawContact 及 Data 行；编辑时只重写本应用管理的资料行（姓名、公司职位、电话、邮箱、地址、生日 / 纪念日、备注），保留头像、群组、关系等其他行；删除通过聚合联系人 URI 执行；收藏更新 RawContact 的 `STARRED`。
- 操作结果用底部 Snackbar 提示；写入失败（无权限、联系人已被删除等）给出中文错误。

### 权限

- 仅声明 `READ_CONTACTS`、`WRITE_CONTACTS`，**没有 `INTERNET` 权限**。
- 首次进入显示引导页说明用途，点击「允许访问通讯录」后拉起系统权限弹窗；被拒绝后显示「需要通讯录权限」空状态，可「重新授权」或「前往系统设置」。
- 从系统设置返回应用时在 `onResume` 自动重新检查权限并刷新数据。

### 视觉与交互

- Jetpack Compose + Material 3，单 Activity + 单个根 ViewModel（`StateFlow` 状态 + `SharedFlow` 事件）。
- 主题基于共享库 `zenkit-common` 的 `ZenKitTheme` / `ZenKitShapes`，本应用补充浅 / 深两套 OPPO 风格橙色强调色板、语义色（`accentSoft` / `onAccentSoft` / `danger` / `hairline` 等）与字体层级，深色模式跟随系统。
- 仅图标资源使用 ZenKit v1 统一图标：`mipmap-xxxhdpi/ic_launcher_foreground.png` + `ic_launcher_background.png` 作为自适应图标前景 / 背景层，`mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml` 引用；另将完整图标 `contacts.png` 生成 mdpi–xxxhdpi 传统 `ic_launcher.png` / `ic_launcher_round.png` 兜底。`AndroidManifest.xml` 的 `android:icon` / `android:roundIcon` 指向 `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`。

### 首版明确未做

- 账号登录、云同步、云备份、联系人分享 / 二维码、导入导出 vCard、批量管理（多选删除 / 合并 / 转发）。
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
    ContactsViewModel.kt       列表 / 详情 / 编辑状态，确认弹窗、事件流、IO 调度
    ContactsUiState.kt         所有界面状态与事件模型
    ContactsApp.kt             页面路由、返回键、权限弹窗启动、Snackbar、确认对话框
    ContactIntents.kt          拨号 / 短信 / 邮件系统 Intent 跳转
    screen/ContactListScreen.kt    首页：标题、搜索、筛选、吸顶分组列表、索引条、悬浮按钮
    screen/ContactDetailScreen.kt  详情页：头像、快捷操作、信息卡片
    screen/ContactEditorScreen.kt  新建 / 编辑页：动态表单、类型下拉、日期选择器、校验
    screen/PermissionScreen.kt     权限引导页与拒绝空状态
    components/ContactsIcons.kt    Canvas 绘制的 AppIcon 图标集
    components/ContactAvatar.kt    头像组件与照片异步加载（LruCache）
    theme/ContactsTheme.kt     浅 / 深色 ContactsPalette、字体层级、Shapes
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
```

## 构建与测试

环境要求：JDK 17、Android SDK（compileSdk 36）。需搭配本地 `zenkit-common` 源码：

```bash
# 单元测试（64 个）
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain
```

本机 C 盘空间紧张时建议把 Gradle 缓存放到其他盘：`GRADLE_USER_HOME=F:/gradle ./gradlew ...`。

## 验证结果

- `:app:testDebugUnitTest`：**64 个测试全部通过**（8 个测试文件，BUILD SUCCESSFUL）。
- `:app:assembleDebug`：**构建成功**，APK 约 10.3 MB（10,769,014 字节，`app/build/outputs/apk/debug/app-debug.apk`）。
- `aapt2 dump badging` 核对产物：包名 `com.zenkit.contacts`、版本 0.1.0 (1)、应用名「联系人」、`android:icon` 指向 `res/mipmap-anydpi-v26/ic_launcher.xml`、权限仅 `READ_CONTACTS` 与 `WRITE_CONTACTS`（无 `INTERNET`）。
- **未做模拟器 / 真机实测**：本机两台模拟器正被其他会话占用（前台分别运行其他应用），未抢占；因此列表滚动、权限弹窗、实际读写系统通讯录、拨号 / 短信跳转、日期选择器等交互仅通过编译与单测验证，尚未在设备上人工点验。

## 已知限制与风险

- **拼音首字母**：仅覆盖 GB2312 一级汉字（常用字），二级字库生僻字与繁体字归入 `#`；多音字取 GB2312 排序读音（如「曾」按 Z 处理而非 C）；拉丁字母名称的 `Pinyin.initials` 返回全部字母大写序列，因此英文名搜索以姓名子串为主。
- **搜索不支持全拼**（`zhangsan` 不能命中「张三」），也不支持拼音首字母子串（仅前缀）。带空格的 `+86 138...` 搜索因按空格分词，`+86` 单独作为关键字无法命中；不带空格的 `+8613800138000` / `008613800138000` 可正常命中。
- **编辑写入策略**：编辑时优先选择本地账户（`ACCOUNT_TYPE` / `ACCOUNT_NAME` 为空）的 RawContact，找不到则改写该聚合联系人的第一条 RawContact，并删除其被本应用管理的 6 类资料行（以及生日 / 纪念日事件行）后重建。第三方同步账户的 RawContact 被改动后，下次同步可能被覆盖；其他类型事件（如其他纪念日）与头像、群组、关系、网站等行保留但不在本应用展示或编辑。新建联系人写入本地账户，不指定 SIM / Google 账户。
- **号码校验为宽松规则**：规范化后 5–15 位数字即可保存，不校验号码归属地或运营商；格式化只处理中国大陆 11 位手机号与带区号固话（010 / 02x 三位区号，其余四位），其他号码原样显示数字。
- **一次性加载全部联系人**：列表查询一次读出全部摘要（3 次查询）并在内存中分组 / 过滤，未做分页或增量加载；超大通讯录（数千条以上）滚动仍依赖 `LazyColumn` 复用，但首次加载与分组排序耗时未做专项优化。
- **未做配置变更与小屏适配的专门验证**：横屏、折叠屏、超大字体的界面表现未实测。
- **未做 ViewModel / 界面自动化测试**：64 个单测只覆盖 `domain/` 与纯 Kotlin 的 `ContactAssembler`；`SystemContactsRepository`、`ContactsViewModel` 与所有 Compose 界面依赖设备实测。
- **仅在 debug 签名下构建**：未配置 release 签名与混淆规则；仓库暂无 `.cnb.yml` CI。

## 对共享库 zenkit-common 的建议（本次未修改）

本次只复用 `ZenKitTheme`、`ZenKitColors`、`ZenKitShapes`，以下内容先在本应用本地实现，建议在出现第二个同类工具复用时再下沉：

- 语义色板：`surfaceAlt`、`accentSoft` / `onAccentSoft`、`danger` / `dangerSoft`、`hairline`、`scrim`，以及浅 / 深两套完整取值。
- 字体层级：页面大标题、卡片标题、正文、辅助说明、胶囊标签的统一 `Typography`。
- 通用组件：Canvas 图标集、胶囊按钮（`PillButton`）、筛选胶囊、确认 / 破坏性 `AlertDialog`、空状态 / 错误状态徽标、吸顶分组头、字母索引条。
- 纯 Kotlin 工具：`Pinyin`（拼音首字母）、`PhoneFormatter`、`ContactDates` 中的日期相对标签。
