# ZenKit Contacts 执行计划

## P0 — Repository scaffold

- [x] 明确 Android 原生技术路线（Compose + Material 3，纯本地，不申请 `INTERNET`）
- [x] 建立单模块 Android app 骨架（`app/` + 纯 Kotlin `domain/`）
- [x] 对齐兄弟仓工程结构：`org.gradle.jvmargs`、版本目录 `gradle/libs.versions.toml`、`APP_ID` / 版本号写在 `gradle.properties`
- [x] 接入 `zenkit-common`（composite build，`-PzenkitCommonPath=...`；不改共享库）
- [x] 配置 `origin` → `https://cnb.cool/h1s97x/apps/contacts.git`，分支 `main`（首次推送等待用户确认）
- [ ] `.cnb.yml` CI（等待 zenkit-infra 模板）

## P1 — Domain layer

- [x] `domain/model`：`Contact` / `ContactSummary` / `ContactDraft`，电话·邮箱·地址类型枚举，`ContactDate`
- [x] `domain/format/PhoneFormatter`：归一化、去 `0086` / `86` 规范化、中国大陆 3-4-4 与区号分组格式化、5–15 位合法性
- [x] `domain/index/Pinyin`：零依赖 GBK + GB2312 一级字库边界字求拼音首字母（生僻字归 `#`）
- [x] `domain/index/ContactIndex`：分组键、Collator 中文排序、A–Z + `#` 分组
- [x] `domain/search/ContactSearch`：空格分词、姓名子串 / 首字母前缀 / 号码片段 / 邮箱子串
- [x] `domain/date/ContactDates`：`yyyy-MM-dd` / `--MM-DD` 解析、周岁、下次周年（2 月 29 日 → 平年 2 月 28 日）、倒数、生日 / 纪念日摘要、DatePicker 毫秒往返
- [x] `domain/validation/ContactValidator`：草稿清洗（去空白、丢空行、按规范化号码去重）与校验
- [x] 单元测试：`PhoneFormatterTest`(7) / `PinyinTest`(7) / `ContactIndexTest`(5) / `ContactSearchTest`(10) / `ContactDisplayTest`(6) / `ContactDatesTest`(11) / `ContactValidatorTest`(10)

## P2 — Data layer（系统通讯录）

- [x] `ContactsRepository` 接口与 `ContactWriteException`
- [x] `ContactAssembler`：Data 行 → `Contact` 的纯 Kotlin 装配器、类型常量映射（含单测 8 个）
- [x] `SystemContactsRepository`
  - [x] `loadSummaries`：Phone / Email / Contacts 三次查询合成列表摘要（`IN_VISIBLE_GROUP=1`）
  - [x] `loadContact`：Contacts 照片 + RawContacts 收藏 + Data 行装配
  - [x] `createContact`：本地账户 RawContact + Data 行批量插入
  - [x] `updateContact`：优先本地 RawContact，删除本应用管理的资料行后重建
  - [x] `deleteContact`：按聚合联系人 URI 删除
  - [x] `setStarred`：更新 RawContact `STARRED`
  - [x] `SecurityException` 等异常统一转为中文提示
- [x] `ContactsPermissions`：读 / 写检查、跳转应用详情设置
- [x] `AppContainer` / `ContactsApplication`

## P3 — UI layer（Compose + Material 3）

- [x] 主题：`ContactsTheme`（`ZenKitTheme` 之上叠加 `ContactsPalette` 浅 / 深色板与 `ContactsTypography`）
- [x] 组件：Canvas `AppIcon` 图标集、`ContactAvatar`（照片异步加载 + LruCache，失败回退首字头像）
- [x] `ContactsViewModel` + `ContactsUiState`：单状态流 + 事件流；权限状态机（检查中 / 首次引导 / 被拒 / 已授权）、列表、详情、编辑、确认对话框
- [x] 权限页：首次引导、被拒空状态、重新授权、前往系统设置
- [x] 列表页：标题与统计、搜索框（自动聚焦、取消收起并清空）、全部 / 收藏胶囊、吸顶分组头、A–Z 索引条（点按 + 滑动 + 字母气泡）、悬浮新建按钮、加载 / 失败 / 空 / 无结果状态
- [x] 详情页：头像、显示名、副标题、拨号 / 短信快捷按钮、电话 / 邮箱 / 地址 / 重要日期 / 备注卡片、收藏与编辑
- [x] 编辑页：基本信息、动态电话 / 邮箱 / 地址行与类型下拉、生日与纪念日日期选择器（含「只记录月日」开关）、备注、校验标红、保存按钮加载态
- [x] 写操作二次确认：保存新联系人 / 保存修改 / 删除 / 收藏 / 取消收藏 / 放弃修改
- [x] 系统 Intent：拨号 `ACTION_DIAL`、短信 `ACTION_SENDTO`、邮件 `ACTION_SENDTO`，无可用应用时 Snackbar 提示
- [x] 返回键处理：编辑页先触发放弃确认；详情页返回列表

## P4 — Icon integration（ZenKit v1）

- [x] 从 `zenkit-app-icons.zip` 解压到仓库外临时目录（不提交资产包）
- [x] `mipmap-xxxhdpi/ic_launcher_foreground.png`、`ic_launcher_background.png`（`contacts-foreground.png` / `contacts-background.png`，432×432）
- [x] `mipmap-anydpi-v26/ic_launcher.xml`、`ic_launcher_round.xml`：`<adaptive-icon>` 引用前景 / 背景层
- [x] `contacts.png` 生成 mdpi / hdpi / xhdpi / xxhdpi / xxxhdpi 的 `ic_launcher.png`、`ic_launcher_round.png` 传统兜底
- [x] 移除占位图标资源（`values/colors.xml`、`drawable/ic_launcher_foreground.xml`）
- [x] `AndroidManifest.xml` 的 `android:icon` / `android:roundIcon` 指向 `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`

## P5 — Verification & release

- [x] `:app:testDebugUnitTest`：64 个单测全部通过
- [x] `:app:assembleDebug`：构建成功，APK 约 10.3 MB
- [x] `aapt2 dump badging` 核对包名、应用名、图标、权限
- [ ] 模拟器 / 真机交互验收（两台模拟器被其他会话占用，未抢占）
- [ ] 真机 / 模拟器：权限引导 → 授权 → 读取系统联系人 → 新建 / 编辑 / 删除 / 收藏 → 拨号 / 短信跳转全链路
- [ ] Release 签名、混淆与版本发布流程
- [ ] 首次推送 `main` 到 CNB 并配置 `.cnb.yml`

## 后续版本候选

- [ ] 全拼搜索与多音字（可在 domain 层引入拼音字典表，或以首字母 + 全拼映射表实现，不引入网络依赖）
- [ ] 联系人头像编辑、联系人分组、批量操作、vCard 导入导出
- [ ] 大通讯录分页 / 增量加载
- [ ] ViewModel 单测（内存 Fake 仓库）与 Compose UI 测试
- [ ] 英文资源与深色模式细节走查
