# Changelog

All notable changes to Contacts will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

## [0.0.6] - 2027-01-01

本版本为 CI 与覆盖率工程铺设：补齐 PR 检查流水线并启用 Kover 覆盖率门槛；不改变业务功能、不新增运行时依赖；版本号由 0.0.5 升至 0.0.6（`VERSION_CODE=6`）。

### Added

- CNB `.cnb.yml` 新增 `main.pull_request` 的 `pull-request-check` 流水线：PR 创建、重新打开或源分支推送时，与 `main.push` 的 `build-and-test` 一样运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`；`sync-to-github` 仍仅在 `main.push` 执行，PR 作业不引用密钥。
- `app/build.gradle.kts` 新增 Kover debug 变体验证规则：行覆盖率最低 26%（`minBound(26)`），低于门槛时 `:app:koverVerifyDebug` 失败并阻断流水线；Kover 插件保持 `0.9.11`，未新增运行时依赖。
- `README.md` 新增「CI 与覆盖率」说明；`docs/ENGINEERING.md` 更新为当前 16 个测试类 / 227 项单测与最新覆盖率基线；`TODO.md` 同步 0.0.6 工程记录与未验证项。

### Changed

- 覆盖率基线（2027-01-01，`:app` debug 变体，仅 JVM 单测）：行 27.23%（2463 / 9046）、指令 26.46%（24823 / 93815）、分支 36.20%（1844 / 5094）、方法 39.12%（408 / 1043）、类 56.21%（95 / 169）。门槛 26% 低于当前行覆盖率，用于防止覆盖率回退；统计范围包含 Compose UI、`BuildConfig` 等，不含 `androidTest` / 真机插桩。
- 版本号 `0.0.5` → `0.0.6`（`VERSION_CODE=6`）；未申请 `INTERNET` 权限，未引入第三方 SDK。

## [0.0.5] - 2026-12-31

版本号升至 0.0.5（`VERSION_NAME=0.0.5`，`VERSION_CODE=5`）。

### Added

- 字段与 vCard 扩展：联系人新增昵称、网站（主页 / 工作 / 博客 / 其他，仅接受 `http://` / `https://`）、关系（父母 / 子女 / 朋友 / 经理 / 亲戚 / 其他）与即时通讯（QQ / 微信 / Skype / 其他）；号码类型扩展至手机、住宅、工作、工作传真、住宅传真、寻呼机、回拨与其他 8 种。编辑页支持新增 / 修改 / 删除并逐项校验，详情页展示昵称与扩展资料卡片；搜索覆盖昵称、网站、关系与即时通讯；vCard 3.0 读写新增 `NICKNAME`、多 `TYPE` 的 `TEL`、`URL`、`RELATED`、`IMPP` / `X-QQ` / `X-WECHAT` / `X-SKYPE` 等属性。
- 列表滑动快捷动作：联系人列表行右滑露出「拨号」并调起 `ACTION_DIAL`（无号码时提示），左滑露出「收藏 / 取消收藏」并发起二次确认；滑动后行回弹不删除，多选模式下禁用滑动手势。
- 收藏联系人置顶：联系人管理新增「收藏联系人置顶」开关（默认关闭，本机持久化）；开启后收藏联系人在列表最前单独展示「收藏」分组，不再重复出现在字母分组，兼容搜索 / 收藏筛选与增量渲染分页。
- 新增单测 17 条：`ContactAssemblerTest`、`VCardTest`、`ContactValidatorTest`、`ContactSearchTest`、`ContactsViewModelTest` 补充扩展字段读写与校验用例；`ContactIndexTest` 与 `ContactsViewModelTest` 补充置顶分组、窗口截断、收藏同步与持久化用例。

### Changed

- `Contact` / `ContactSummary` / `ContactDraft` 新增 `nickname`、`websites`、`relations`、`ims` 字段，`PhoneType` 扩展至 8 种；`SystemContactsRepository` 读写对应 `Data` 行并纳入受管 mimetype；`ContactAssembler`、`ContactValidator`、`ContactSearch`、`VCard` 同步支持。
- `ContactIndex.buildSections` 新增 `pinStarred` 参数与 `PINNED` 分组键，`ContactsUiState` 新增 `pinStarredContacts`，`ContactsViewModel` 新增 `setPinStarredContacts` 并持久化。
- `ContactsViewModel.requestStarToggle` 支持按联系人 id 发起收藏确认（含确认弹窗的 `contactId`），不依赖详情页已打开；`ContactListScreen` 使用 `SwipeToDismissBox` 实现滑动动作与背景。
- 管理页、详情页与编辑页新增对应开关、卡片与表单；README / TODO / 验收清单同步。

### Tests

- `:app:testDebugUnitTest` 227 条单测全部通过（16 个测试文件，0 失败 / 0 跳过），`:app:assembleDebug` 与 `:app:ktlintCheck` 通过。

## [0.0.4] - 2026-12-31

版本号升至 0.0.4（`VERSION_NAME=0.0.4`，`VERSION_CODE=4`）。

### Added

- 重复联系人增强：按号码相同、邮箱相同或同名同公司（均为非空）识别重复，自动忽略号码空格 / 横线 / 区号差异与邮箱大小写；存在传递关系时（如 A 与 B 同号、B 与 C 同邮箱）自动归为同一组并标注识别原因；合并页展示重复组数与人数摘要，支持单个合并与「一键合并全部」，均二次确认后按组分别经系统聚合例外合并。
- 导入 vCard 去重选项：导入/导出页新增「导入时跳过重复联系人」开关（默认关闭，本机持久化）；开启后导入时跳过与已有联系人或文件内前序名片重复的名片，并汇总提示已导入、跳过重复与失败数量；全部为重复时不新增联系人也不重复加载列表。
- 新增单测：`ContactGroupsTest` 扩充至 10 条（新增邮箱相同、同名同公司、传递合并、导入去重筛选与空名片保留等 4 条）；`ContactsViewModelTest` 扩充至 71 条（新增一键合并、无重复提示、导入去重与设置持久化 3 条）。

### Changed

- `DuplicateFinder` 改为统一 `identityTokens`（规范化号码、小写邮箱、非空姓名 + 公司）与并查集分组，新增 `partitionNewDrafts` 供导入去重复用；`DuplicateGroup` 新增 `reason` 字段。
- `ContactsViewModel` 合并待确认状态改为多组 `pendingMergeGroups`，新增 `requestMergeAll()`；`ContactsUiState` 新增 `skipDuplicateOnImport`，导入结果 `ImportOutcome` 新增 `skipped`。
- 管理页合并说明、空态文案、分组副标题（识别原因与证据）以及导入/导出页开关与规则说明同步更新。

### Tests

- `:app:testDebugUnitTest` 210 条单测全部通过（16 个测试文件，0 失败 / 0 跳过），`:app:assembleDebug` 与 `:app:ktlintCheck` 通过。

## [0.0.3] - 2026-12-31

版本号升至 0.0.3（`VERSION_NAME=0.0.3`，`VERSION_CODE=3`）。

### Added

- 搜索增强：联系人搜索在姓名、号码片段与邮箱之外，新增公司、职位、地址、备注子串匹配；公司与职位同样支持拼音首字母、全拼与混输（可从任意字起始、识别常见多音字），空格分隔的多关键词可跨不同字段同时命中。
- 拨号盘实时联想：输入号码片段（兼容 `+86` / `0086`）或拼音首字母 T9（2–9 键映射，同时覆盖英文名首字母）时，实时展示最多 4 位匹配联系人；按「号码完全一致 → 号码前缀 → 号码包含 → 拼音首字母前缀」排序，同分保持通讯录顺序；点按条目进入联系人详情，点拨打按钮直接经系统拨号界面拨出并收起拨号盘；无输入或仅 `*` / `#` 符号时不显示。
- 新增 `domain/search/DialPadMatcher` 纯逻辑（`t9Code` 与 `match`）及 `ContactsUiState.dialPadMatches` 派生属性。
- 新增单测：`DialPadMatcherTest` 6 条、`ContactSearchTest` 新增 4 条（公司 / 职位子串与拼音、地址 / 备注、跨字段多关键词）、`ContactsViewModelTest` 新增拨号盘联想 1 条。

### Changed

- `ContactSummary` 新增 `addresses` 与 `note` 字段；`SystemContactsRepository.loadSummaries()` 增加完整地址（读取 `FORMATTED_ADDRESS`，缺失时回退街道）与备注批量查询，读取失败保持容错降级。
- 拨号盘底部弹层在输入区与数字键盘之间展示匹配联系人卡片（头像、姓名、格式化号码与拨打按钮），选中联系人或拨号后自动收起并清空输入。

### Tests

- `:app:testDebugUnitTest` 203 条单测全部通过（16 个测试文件，0 失败 / 0 跳过），`:app:assembleDebug` 与 `:app:ktlintCheck` 通过。

## [0.0.2] - 2026-12-30

版本号升至 0.0.2（`VERSION_NAME=0.0.2`，`VERSION_CODE=2`）。

### Fixed

- VIP 联系人列表改用逗号写入并兼容旧的 `0x1F` 分隔格式，进程重建 / 重启后 VIP 不再丢失。
- 编辑联系人保存后回到详情页时重新读取紧急联系人与医疗信息，不再显示为空。
- 切换底部 Tab 时清空上一页残留的列表搜索与通话搜索 / 筛选，并同步重建分组，不再被不可见条件继续过滤。
- 通话记录重试统一走权限同步：重新授权后状态更新为已授权并加载记录，同时回填详情页「最近」号码。
- 我的名片：异步加载或回写机主资料时仅同步用户尚未改动的字段，不再停留在空表单或覆盖输入。
- `MainActivity` 仅在首次创建时消费外部跳转，旋转屏幕等配置变更重建不再重放链接覆盖当前界面。
- vCard 导入达到 5000 张上限时不再多收第 5001 张，缺少 `END:VCARD` 的尾部残缺名片同样受上限约束。
- 删除联系人（单条或批量全部成功）后清理仅绑定该联系人的本机数据（VIP、紧急联系人、医疗信息），避免系统 ID 复用时串号；批量操作循环不再吞掉协程取消。
- 新增真机 / 模拟器验收步骤文档 `docs/ACCEPTANCE.md`，并在 `README` / `TODO` 中链接。
- 机主资料只读取一次：首次有权限时即置位加载标记，`onResume` 与授权回调同时触发时不再重复读取仓库。
- 拨号号码保留 `*`、`#`、`+`、`,`、`;` 等拨号符号（仅去除空格 / 横线 / 括号等分隔符），拨号盘输入 `*100#`、`**61*...#` 等服务代码不再被截断成纯数字。
- 外部跳转链接在解析前同步取走，`onNewIntent` 与 `onResume` 同时到达时只解析并打开一次详情。

### Added

- ColorOS 风格改版：底部悬浮胶囊三 Tab（通话 / 联系人 / 管理）、联系人页绿色「+」与通话页绿色拨号盘悬浮按钮、固定深色主题与 ColorOS 绿主色（`#1FC862`）；`ContactsIcons` 新增拨号盘、通话方向、二维码、紧急、医疗、SIM、合并、隐私、退格、群组等图标。
- 通话页：系统 `CallLog` 通话记录（内存读取、不建副本）、大字标题、搜索与三点菜单、「全部 / 未接」筛选、未接标红、方向图标、SIM 标签与当前运营商、时间格式化与记录详情弹窗（拨号 / 发短信 / 查看联系人）；`READ_CALL_LOG` 缺权限引导（允许 / 重新授权 / 去设置）；应用内拨号盘（长按 `0` 输入 `+`、退格、清空、号码分组）。
- 联系人首页：我的名片、我的群组入口；我的名片首次读取系统机主资料并可本地编辑保存；我的群组含 VIP 联系人（增 / 减）、公司 / 城市 / 名片夹智能分组与账号分组。
- 联系人管理页：显示联系人头像、仅显示有号码的联系人、要显示的联系人（按账号开关）、联系人默认保存位置、导入 / 导出联系人、SIM 卡联系人（尽力读取）、合并重复联系人（同名同号、二次确认、`AggregationExceptions`）、个人信息保护政策 / 收集清单、关于电话本。
- 联系人详情改版：二维码（纯 Kotlin 本地生成联系人 vCard 二维码，超长回退姓名与首选号码）与分享、编辑、更多（收藏 / 取消收藏 / 删除）、大字号码与「最近」通话角标、可编辑紧急联系人与医疗信息（仅存本机）。
- 与「电话」应用联动：拨号统一走 `ACTION_DIAL`，优先显式打开 `com.zenkit.phone`，未安装时提示并回退系统默认拨号器；注册 intent-filter 支持 `content://com.android.contacts/contacts/lookup/...`、`content://com.android.contacts/contacts/<id>` 与 `zenkitcontact://contact/...`，`MainActivity` 处理冷启动与 `onNewIntent`，找不到联系人回退首页并提示。
- 数据与状态层：`CallLogSource` / `AndroidCallLogSource`、`CallLogModels`、`CallLogFormatter`、`ContactGroups`（`SmartGroups` / `DuplicateFinder`）、`LocalModels`（`MyCard` / `EmergencyInfo` / `MedicalInfo`）、`ExternalContactLink`、`ContactIntents`；`ContactsUiState` / `ContactsViewModel` 新增通话、拨号盘、分组、管理设置、SIM、合并、紧急 / 医疗与外部链接处理。
- 纯 Kotlin 二维码生成器 `domain/qr/QrCode`：字节模式 UTF-8、纠错等级 L、版本 1–15，无第三方依赖与网络。
- 新增单测：`QrCodeTest` 7 条（含版本 9→10 长度字段位宽切换、版本 15 容量上限与超限回退 `null` 边界）、`CallLogFormatterTest` 8 条、`ContactGroupsTest` 6 条、`ExternalContactLinkTest` 7 条；`ContactsViewModelTest` 扩充至 67 条（偏好 Fake、FakeCallLogSource、通话权限 / 加载 / 筛选 / 重试、拨号盘、切换 Tab、最近号码、号码定位、我的名片、VIP、显示设置、合并、SIM、紧急与医疗、外部跳转及健壮性回归）；`PhoneFormatterTest` 补 `dialable` 拨号符号保留 1 条。
- 搜索支持全拼、首字母与全拼混输、从姓名任意字起始匹配；新增 `domain/index/PinyinTable`（GB2312 一级字库 3755 字无声调音节区间表）与常见多音字姓氏 / 人名异读（曾、单、解、长、乐、仇、区、查、沈等），零网络与第三方依赖。
- vCard 读写核心 `domain/vcard/VCard`：写出 vCard 3.0（FN / N / ORG / TITLE / TEL / EMAIL / ADR / BDAY / X-ANNIVERSARY / NOTE，CRLF 行尾）；解析兼容 2.1 / 3.0 / 4.0（折行、Quoted-Printable 含 GBK 等字符集、转义、组名前缀、大小写不敏感、日期多格式、非法 UTF-8 回退 GBK、去 UTF-8 BOM），跳过空名片或无效名片，清洗后单次导入上限 5000 张、单文件上限 16 MB。
- 分享联系人：详情页分享按钮生成单张 vCard 交给系统分享面板，优先 `text/x-vcard`，无接收方时退回纯文本。
- 导入 / 导出：列表页「更多」菜单新增「导入 vCard」（系统文件选择器选文档，批量写入系统通讯录并汇总成功 / 失败条数）与「导出全部联系人」（系统保存对话框选位置写出 `.vcf`）。
- 头像编辑：详情页点按头像从系统文件选择器选图（`GetContent`），按最长边 720px 缩放压缩为 JPEG（质量 85）写入系统通讯录 `Photo` 资料行；已有头像时可选择更换或移除；写入 / 移除后通过本地版本号绕过图片缓存刷新列表与详情。
- 大通讯录增量渲染：`ContactIndex.window` 跨分组截取前 N 位，列表状态新增 `renderLimit`（每页 80）、`displaySections` 与 `hasMore`，滚到底部自动加载下一页，筛选变化时重置窗口；字母索引条按完整分组判定可用性，点按未渲染分组时自动扩展窗口并滚动到位。
- `ui/ContactsEnvironment` 抽象：封装运行时权限、SharedPreferences 与文档读写，便于 ViewModel 单测注入内存实现。
- 新增单测：`PinyinTest` 12 条、`ContactSearchTest` 12 条、`VCardTest` 15 条、`ContactIndexTest` 6 条、`ContactsViewModelTest` 36 条（内存 Fake 仓库与环境，覆盖权限、加载、搜索筛选、多选批量操作、详情、新建与编辑校验、删除、收藏、vCard 导入导出、头像与增量渲染）。

### Changed

- 主题固定为深色（不再跟随系统浅色）：冷启动窗口底色、窗口主题与 `ContactsTheme` 默认值同步改为深色，避免首帧白闪。
- 联系人首页头部改为大字标题 + 副标题，右上角保留搜索与三点菜单（编辑、联系人管理、设置、关于）；列表页与详情页按 ColorOS 风格重排（卡片、胶囊按钮、圆形图标按钮）。
- 拨号与短信仍通过系统跳转：所有拨号入口改为 `ACTION_DIAL` 并优先跳本机「电话」应用；不申请 `CALL_PHONE`。
- 应用私有 SharedPreferences 除权限引导状态外，新增本机设置、我的名片、VIP 联系人、紧急联系人与医疗信息（仍不联网、不建私有通讯录 / 通话记录数据库）。
- 列表页按增量窗口渲染，底部新增「正在加载更多联系人…」页脚；索引条可用字母基于完整分组判定。
- 编辑联系人与新建写入策略说明：保留群组、关系等其他资料行；头像仅在本应用更换 / 移除时改写。

### Tests

- 引入 `kotlinx-coroutines-test` 1.11.0 测试依赖；`:app:testDebugUnitTest` 192 条单测全部通过（15 个测试文件，0 失败 / 0 跳过），`:app:assembleDebug` 通过。

## [0.0.1] - 2026-12-29

### 变更

- 套件统一发布：版本号统一为 `0.0.1`（`VERSION_NAME=0.0.1`，`VERSION_CODE=1`），与 ZenKit 其余 App 对齐。
- 包名 / `applicationId` 未改动，功能与代码逻辑无变更。

## [0.2.0] — 2026-12-28

视觉与动效升级（ColorOS 17 风格）+ 多选批量操作；功能范围以 0.1.0 为界，不新增大功能；图标与 `zenkit-common` 未改动。

### Added

- 多选与批量操作：长按联系人进入多选，行内勾选圆圈，顶部「已选 N 项」与「全选 / 取消全选」，底部悬浮操作条提供批量收藏、取消收藏、删除；每个批量写操作先弹确认对话框；完成后以 Snackbar 汇报「全部成功 / 部分失败（列出失败数与原因）/ 失败原因」，全部成功才退出多选，部分失败保留失败项；返回键与关闭按钮可退出多选。
- `ui/selection/SelectionOps.kt`：`toggle` / `toggleAll` / `prune` 纯 Kotlin 多选操作与 `BatchOutcome`（`failed` / `allSucceeded` / `message()`）；`SelectionOpsTest` 9 个用例。
- `ui/components/ContactsMotion.kt`：`ContactsHaptics`（tick `CONTEXT_CLICK` / select `CLOCK_TICK` / longPress `LONG_PRESS` / confirm `CONFIRM` / reject `REJECT`，API 30 以下回退 `LONG_PRESS`）、`Modifier.pressScale` 按压弹性回弹、`Reveal` 分块淡入上移入场。
- 列表：加载骨架（8 行占位 + 1300ms 流光）、空 / 错误 / 无结果状态徽标（渐变圆形 + 图标）与淡入缩放；索引条拖动时的 60dp 字母气泡与逐格触感；分组头强调竖条 + 字母 + 计数。
- 详情页：星标切换回弹动效、加载与错误重试状态。
- 权限页：权限检查中双环脉冲动画；引导页渐变徽标与三条说明分块入场。

### Changed

- 主题：`ContactsPalette` 扩充为 16 个语义色 + `isDark`（`background` / `surface` / `surfaceAlt` / `text` / `muted` / `accent` / `onAccent` / `accentSoft` / `onAccentSoft` / `danger` / `onDanger` / `dangerSoft` / `hairline` / `scrim` / `shimmerBase` / `shimmerHighlight`），浅 / 深两套重新取色；`ContactsShapes` 统一大圆角（卡片 22dp、小卡片 18dp、编辑弹层顶部 28dp、控件 16dp、菜单 20dp、胶囊全圆角）；`ContactsTypography` 重定字体层级（32sp 页面大标题、26sp 详情姓名、22sp 多选标题、18sp 卡片标题等）。
- 列表视觉：标题栏随滚动收紧（大标题上移、副标题淡出、底部分隔线渐显）；标题 / 搜索 / 多选三种头部形态以 `AnimatedContent` 切换；筛选胶囊在进入多选时展开 / 收起；同组联系人行拼成圆角卡片块（组首 / 组尾 20dp、组内 4dp），选中态 `accentSoft` 底 + 强调色描边；首屏逐行淡入上移（每行 26ms，最多错峰 8 行）。
- 头像统一：`ContactAvatar` 无照片时改为纵向渐变 + 顶部高光 + 细描边，按姓名稳定取 10 色之一，首字字号按 1–2 字自适应；照片解码完成后 220ms 淡入。
- 详情页：头像 104dp + 投影，内容分块错峰入场；拨号 / 短信按钮改为主次胶囊样式并带禁用态；电话 / 邮箱 / 地址 / 重要日期 / 备注卡片带 9dp 圆角图标底。
- 新建 / 编辑页改为底部弹层：顶部 28dp 圆角 + 20dp 投影 + 拖拽把手，表单按圆角卡片分组（基本信息 / 电话 / 邮箱 / 地址 / 生日与纪念日 / 备注），胶囊「添加电话 / 邮箱 / 地址」按钮，增删行动态展开，类型下拉为 Material 3 `DropdownMenu`，日期选择器统一 28dp 圆角与橙色调，保存按钮为 54dp 胶囊带加载态。
- 确认对话框重做：28dp 圆角、52dp 圆形语义图标（按保存 / 编辑 / 删除 / 收藏 / 放弃映射图标与配色）、胶囊按钮与触感。
- 页面转场：详情自右推入 / 返回时向右滑出；编辑弹层自下弹簧滑入、关闭向下滑出，退出时保持在最上层。
- Snackbar 圆角改为 18dp，避让底部操作条与悬浮按钮；深色模式为 `surfaceAlt` 底 + 正常文字色，浅色为深底白字。
- 权限引导页与确认弹窗视觉统一（大圆角、渐变徽标、胶囊按钮、分块入场）。
- 版本号升至 0.2.0（versionCode 2）。

### Fixed

- 索引条 `lastActive` 不再在组合期写状态，改为只在于手势回调中更新。
- 页面转场层级：仅「详情返回列表」时列表压在详情下层；编辑弹层退出时保持在最上层向下滑出，不再被下层页面盖住。
- 深色模式 Snackbar 由近白底改为深色 `surfaceAlt` 底，避免夜间刺眼。
- 列表选中态、分组头吸顶、默认头像样式在全应用内统一。
- 模拟器自查后修复：索引条拖到没有联系人的字母时吸附到后面最近的有联系人分组；搜索时隐藏右侧索引条；深色模式冷启动闪屏改用深色窗口主题与底色（`values-night`）；日期选择器在英文系统下标题、月份、星期固定显示简体中文；批量删除报「联系人不存在或已被删除」→ 改为按 `CONTACT_ID` 删除 RawContacts（API 36 上直接对 `Contacts` 聚合 URI 执行 delete 返回 0 行）。

### Verified

- `:app:testDebugUnitTest`：73 个测试全部通过（9 个测试文件，含新增 `SelectionOpsTest` 9 个；0 失败 / 0 跳过）。
- `:app:assembleDebug`：BUILD SUCCESSFUL，`app/build/outputs/apk/debug/app-debug.apk`，11,371,122 字节（约 10.8 MB）。
- `aapt2 dump badging`：包名 `com.zenkit.contacts`、版本 0.2.0 (2)、应用名「联系人」、权限仅 `READ_CONTACTS` 与 `WRITE_CONTACTS`（以及 AndroidX 自动加入的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`，无 `INTERNET`）。
- 共享模拟器 `CnbPocket_API36` 上完成四轮浅色 / 深色关键界面截图自查（前三轮主屏，第四轮主屏被其他会话持续抢占、改在模拟器内建的模拟副屏上复验删除修复）：列表、索引条、搜索、收藏筛选、多选与批量操作、详情、编辑弹层、日期选择器、权限引导 / 拒绝后空状态 / 重新授权、新建保存、批量删除（修复后复验：Snackbar「已删除 1 位联系人」、计数恢复 21 位、`content query` 确认联系人及 RawContact / Data 行已清除）、搜索无结果空状态、放弃修改确认、深色闪屏与加载骨架；发现的问题已修复并复验，逐项清单见 README「验证结果」。

### Not yet verified / Known limitations

- 未验项见 README「验证结果」的「未做真机实测」：真机触感与弹簧手感、ColorOS 真实系统环境差异、「前往系统设置」返回刷新、拨号 / 短信跳转、详情单条删除、保存修改确认、类型下拉菜单、删除单条资料行、纪念日选择、标题收起 / 空通讯录状态、部分失败批量提示、大字体 / 横屏 / 折叠屏、release 签名与混淆、可同步账户下的删除。
- 触感反馈、弹簧动效的细腻程度只能真机体感确认，模拟器仅验证布局与静态观感。
- 搜索不支持全拼（`zhangsan`），拼音首字母仅支持前缀匹配；GB2312 二级字库生僻字与繁体字归入 `#`，多音字取 GB2312 排序读音。
- 编辑联系人会改写所选 RawContact（优先本地账户，否则第一条）上由本应用管理的资料行，第三方同步账户可能被同步覆盖；其他事件类型、头像、群组、关系、网站等行保留但不展示。
- 列表一次加载全部联系人摘要，未做分页；未做 ViewModel / UI 自动化测试；仅 debug 构建；暂无 `.cnb.yml` CI。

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
