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
  - [x] `deleteContact`：按 `CONTACT_ID` 删除 RawContacts（API 36 上对聚合 URI 执行 delete 返回 0 行，模拟器实测后修正）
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

## P6 — v0.2.0 视觉与动效升级（ColorOS 17 风格）

- [x] 主题重构：`ContactsPalette` 扩充语义色（`surfaceAlt` / `accentSoft` / `onAccentSoft` / `danger` / `onDanger` / `dangerSoft` / `hairline` / `scrim` / `shimmerBase` / `shimmerHighlight`）并重定浅 / 深两套取值；`ContactsShapes` 大圆角体系；`ContactsTypography` 字体层级
- [x] 动效与触感基础：`ui/components/ContactsMotion.kt`（`ContactsHaptics`、`Modifier.pressScale`、`Reveal`）
- [x] 多选与批量操作（原「后续版本候选」中的批量操作）：`ui/selection/SelectionOps.kt`（toggle / toggleAll / prune、`BatchOutcome`）、`ContactsUiState` 多选字段与派生属性、`ContactsViewModel` 批量收藏 / 取消收藏 / 删除与两次确认、列表勾选圆圈 / 多选头部 / 底部操作条；`SelectionOpsTest` 9 个用例
- [x] 列表重做：标题 / 搜索 / 多选三种头部形态与切换动效、卡片化分组行与吸顶分组头、骨架屏流光、空 / 错误 / 无结果状态、索引条字母气泡与逐格触感、FAB 动效、统一渐变首字头像
- [x] 详情页：头像投影、分块错峰入场、拨号 / 短信主次按钮与禁用态、星标回弹、信息卡片
- [x] 编辑 / 新建页改为底部弹层（顶部 28dp 圆角、拖拽把手、圆角表单卡片、胶囊添加按钮、圆角日期选择器）；确认对话框重做；权限检查脉冲动画与引导页分块入场
- [x] 代码自查两轮（全量通读 UI / ViewModel / 状态层）：修复索引条组合期写状态、编辑弹层退场层级、深色 Snackbar 配色
- [x] 共享模拟器关键界面实测（列表 / 搜索 / 索引条 / 多选 / 详情 / 编辑弹层 / 权限引导，深浅色；未覆盖项保留在 P7）
- [ ] 真机验收：权限引导 → 授权 → 读取系统联系人 → 新建 / 编辑 / 删除 / 收藏 → 拨号 / 短信跳转全链路

## P7 — v0.2.0 验收（模拟器 `CnbPocket_API36`，四轮浅色 / 深色截图自查；前三轮主屏，第四轮改在模拟副屏复验删除修复）

- [x] 权限引导页（浅色 / 深色）与系统权限弹窗（允许）
- [x] 拒绝权限后的「需要通讯录权限」空状态页、点「重新授权」→ 允许 → 列表自动恢复
- [x] 列表深色 / 浅色、加载骨架（深色）、索引条拖动气泡与「拖到空字母吸附到最近分组」
- [x] 搜索切换与搜索时隐藏索引条、收藏筛选
- [x] 多选与批量操作：勾选、已选头部、操作条、确认对话框、结果提示条（浅色 / 深色）
- [x] 新建联系人 → 保存前确认 → 保存成功提示条 → 列表刷新；搜索新建联系人 → 多选 → 批量删除确认 → 删除成功（第三轮发现删除失败并修复；第四轮模拟副屏用 `TestDel` 复验：Snackbar「已删除 1 位联系人」、计数恢复 21 位、`content query` 确认聚合联系人与 RawContact / Data 行已清除）
- [x] 搜索无结果空状态（保留关键词时显示「没有找到匹配的联系人」与「清除筛选」）
- [x] 详情页（浅色 / 深色）：信息卡片、星标切换
- [x] 编辑底部弹层（浅色 / 深色）：表单布局、日期选择器固定简体中文并回填日期、未保存返回「放弃修改？」确认
- [x] 修复实测中发现的问题并重新提交（索引条吸附、搜索隐藏索引条、深色闪屏、日期选择器中文、删除联系人失败）
- [ ] 「前往系统设置」跳转并在系统设置改权限后返回自动刷新
- [ ] 详情页单条删除、编辑后保存修改确认、类型下拉菜单、纪念日选择
- [ ] 标题随滚动收起、空通讯录（0 位联系人）状态、部分失败（部分成功）的批量结果提示
- [ ] 真机 / ColorOS 实机验收（触感与弹簧手感、拨号 / 短信跳转、大字体 / 横屏、可同步账户删除）

## P8 — v0.0.1 ColorOS 风格改版与「电话」联动（本轮）

- [x] 固定深色主题与 ColorOS 绿主色、冷启动深色窗口、图标扩充（`511714c`）
- [x] 纯 Kotlin 二维码生成器与 `QrCodeTest` 6 条（`8938197`）
- [x] 数据层：`CallLogSource` / `AndroidCallLogSource`、`ContactGroups`、`LocalModels`、`ExternalContactLink`、`ContactIntents`（`ACTION_DIAL`，优先 `com.zenkit.phone`）、`ContactsRepository` 机主资料 / SIM / 合并 / lookup（`492efe1`）
- [x] 状态与 ViewModel：三 Tab 子页面、通话权限与加载筛选、拨号盘、我的名片、VIP、显示设置、默认保存位置、SIM、合并确认、紧急与医疗、外部链接消费（`7eb913e`）
- [x] 界面：底部悬浮胶囊导航、绿色 FAB、通话页、首页改造、我的名片、我的群组、联系人管理与 7 个子页、详情页改版（二维码 / 更多菜单 / 紧急 / 医疗）、`MainActivity` 处理 `onNewIntent`（`03e1af4`）
- [x] Manifest：`READ_CALL_LOG`、`singleTop`、lookup / 自定义 scheme intent-filter（`492efe1`）
- [x] 单测：`ContactsViewModelTest` 扩充至 51 条，全仓 173 条全部通过（`1bb144f`）
- [x] `:app:testDebugUnitTest :app:assembleDebug` 通过，APK 约 10.9 MB
- [ ] 真机 / 模拟器验收（本轮未开模拟器）：通话权限与真实 CallLog、拨号跳转与回退、外部链接跳转、二维码扫码、SIM / 机主资料 / 合并 / 账号分组、固定深色视觉与拨号盘软键盘避让

## 后续版本候选

- [x] 全拼搜索与多音字（`PinyinTable` + `Pinyin` 异读，零网络依赖；`86fba42`）
- [x] 联系人转发（分享单张 vCard）、vCard 导入导出（`6abca8d` + `32bd910`）
- [x] 联系人头像编辑（更换 / 移除，详情页点按头像；`84847c7`）
- [x] 大通讯录分页 / 增量加载（每页 80 位，索引条跳转自动扩展；`e5f68a0`）
- [x] ViewModel 单测（内存 Fake 仓库与环境，51 条；`d4bf699` 起，后续补至 173 条总计）
- [x] 智能分组与 VIP 分组（只读聚合 + 本地 VIP；`03e1af4`）
- [x] 合并联系人（同名同号分组经 `AggregationExceptions` 合并，待真机验证系统实际行为；`492efe1` + `03e1af4`）
- [ ] 系统自定义群组写入（需系统 Group API 与账号依赖，待真机验证系统通讯录账号场景）
- [ ] Compose UI 测试（需模拟器或仪器测试环境，本轮不开 AVD）
- [ ] 英文资源与界面走查（需完整翻译校对与多语言切换测试，且真机走查未做）
