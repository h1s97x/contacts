# Changelog

All notable changes to ZenKit Contacts will be documented in this file.

The format is based on Keep a Changelog.

## [0.1.0] — 2026-12-28

### Added

- 仓库骨架：单模块 Android app（`com.zenkit.contacts`），Kotlin 2.4.21 + Compose 1.7.8 + Material 3 1.4.0 + AGP 9.4.1 + Gradle 9.8.2，compileSdk / targetSdk 36、minSdk 26、JVM 17；以 composite build 引用 `zenkit-common`。
- `domain/` 纯 Kotlin 层：
  - 联系人 / 摘要 / 草稿模型与电话·邮箱·地址类型枚举、`ContactDate`。
  - `PhoneFormatter`：归一化、`0086` / `86` 去区号、中国大陆 3-4-4 与区号分组格式化、5–15 位合法性校验。
  - `Pinyin`：零依赖 GBK + GB2312 一级字库边界字拼音首字母；`ContactIndex`：A–Z 分组与 `Collator` 中文排序。
  - `ContactSearch`：空格分词，姓名子串 / 拼音首字母前缀 / 号码片段（含区号归一化）/ 邮箱子串匹配，可叠加仅收藏筛选。
  - `ContactDates`：`yyyy-MM-dd` / `--MM-DD` 解析、周岁、下次周年（2 月 29 日平年落 2 月 28 日）、倒数文案、生日 / 纪念日摘要、DatePicker 毫秒往返。
  - `ContactValidator`：草稿清洗（去首尾空白、丢弃空行、按规范化号码去重）与长度 / 格式 / 「至少一项身份信息」校验。
- `data/` 层：`ContactsRepository` 接口、`SystemContactsRepository`（读取摘要与详情，新建 / 编辑 / 删除 / 收藏均通过 `ContentProviderOperation` 或 `ContentResolver` 写入系统通讯录）、纯 Kotlin `ContactAssembler` 与类型常量映射、`AppContainer`。
- 权限：仅声明 `READ_CONTACTS`、`WRITE_CONTACTS`（无 `INTERNET`）；首次引导页、被拒空状态、重新授权、前往系统设置，`onResume` 自动复查权限。
- UI（全简体中文）：
  - 列表页：头像 / 显示名 / 首选号码 / 星标，搜索框，全部 / 收藏胶囊，吸顶 A–Z 分组头（`LazyColumn` + `stickyHeader`），右侧字母索引条（点按 + 滑动），新建悬浮按钮，加载 / 失败 / 空 / 无结果状态。
  - 详情页：大头像、显示名、副标题、拨号 / 短信快捷按钮、电话 / 邮箱 / 地址 / 重要日期 / 备注卡片，收藏与编辑。
  - 编辑页：姓名 / 公司 / 职位、多条电话·邮箱·地址（类型下拉、动态增删）、生日与纪念日日期选择器（支持只记月日）、备注、错误标红、保存加载态。
  - 写操作二次确认：保存新联系人、保存修改、删除、收藏 / 取消收藏、放弃修改。
  - 系统跳转：拨号（`ACTION_DIAL`）、短信（`ACTION_SENDTO`）、邮件（`ACTION_SENDTO`）；无可用应用时 Snackbar 提示。
  - 主题：`ZenKitTheme` + 浅 / 深两套 `ContactsPalette`（橙色强调色）、`ContactsTypography`、`ContactsShapes`；Canvas 绘制 `AppIcon` 图标集；`ContactAvatar` 照片异步加载与 LruCache。
- 接入 ZenKit v1 统一应用图标（`contacts`）：`mipmap-xxxhdpi/ic_launcher_foreground.png` + `ic_launcher_background.png` 作为自适应图标前景 / 背景层，`mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml` 引用；由完整图标 `contacts.png` 生成 mdpi–xxxhdpi 的 `ic_launcher.png` / `ic_launcher_round.png` 传统兜底；移除占位图标（`values/colors.xml`、`drawable/ic_launcher_foreground.xml`）。
- 单元测试 64 个（8 个文件）：`PhoneFormatterTest` 7、`PinyinTest` 7、`ContactIndexTest` 5、`ContactSearchTest` 10、`ContactDisplayTest` 6、`ContactDatesTest` 11、`ContactValidatorTest` 10、`ContactAssemblerTest` 8。
- 文档：`README.md`、`docs/EXECUTION_PLAN.md`、`CHANGELOG.md`。

### Verified

- `:app:testDebugUnitTest`：64 个测试全部通过。
- `:app:assembleDebug`：构建成功，`app/build/outputs/apk/debug/app-debug.apk`，10,769,014 字节（约 10.3 MB）。
- `aapt2 dump badging`：包名 `com.zenkit.contacts`、版本 0.1.0 (1)、应用名「联系人」、自适应图标指向 `mipmap-anydpi-v26/ic_launcher.xml`、权限仅 `READ_CONTACTS` 与 `WRITE_CONTACTS`。

### Not yet verified / Known limitations

- 未做模拟器 / 真机交互验收（本机两台模拟器正被其他会话占用，未抢占）。
- 搜索不支持全拼（`zhangsan`），拼音首字母仅支持前缀匹配；GB2312 二级字库生僻字与繁体字归入 `#`，多音字取 GB2312 排序读音。
- 编辑联系人会改写所选 RawContact（优先本地账户，否则第一条）上由本应用管理的资料行，第三方同步账户可能被同步覆盖；其他事件类型、头像、群组、关系、网站等行保留但不展示。
- 列表一次加载全部联系人摘要，未做分页；未做 ViewModel / UI 自动化测试；仅 debug 构建；暂无 `.cnb.yml` CI。
