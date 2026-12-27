# AGENTS.md

本文件为 AI 编码助手提供「可豌豆密码库 / Kwonder Password Manager」项目的准确上下文、架构约定与操作指南。所有内容基于当前代码仓库核实；注意 `README.md` 与 `REFACTORING.md` 中部分信息已过时（如 Java 8/17、无外部依赖、旧版版本号 1.2.7 等），**请以本文件和 `pom.xml` 为准**。

## 1. 项目概览

- **项目名称**: Kwonder Password Manager（可豌豆密码库）
- **Maven 坐标**: `com.kwonder:password-manager:1.3.0`（目录：`passwordManage/`）
- **技术栈**: Java **21** + Swing + **FlatLaf 3.5.4** + **SQLite (`sqlite-jdbc 3.45.3.0`)** + **JNativeHook 2.2.2**（全局快捷键）
- **入口主类**: `com.kwonder.PasswordManagerV2`
- **目标平台**: 主要面向 Windows 桌面端（`pom.xml` shade 过滤排除了 Linux/Mac/Android 等 native 库，仅保留 Windows x64）
- **编码**: 全部源文件与资源使用 UTF-8

## 2. 目录与模块结构

源代码根目录：`passwordManage/src/main/java/com/kwonder/`

| 包 / 文件 | 职责 |
|-----------|------|
| `PasswordManagerV2.java` | 主入口与主窗口（~2300 行）：认证流程、主表格、搜索/排序、导入导出、CRUD 对话框、备份、修改主密码、菜单与快捷键 |
| `model/` | 数据模型：`EntryType`（`WEBSITE`/`API_KEY`/`OTHER` 与动态标签文案）、`CustomField`（名/值/脱敏）、`PasswordEntry`（含分类/收藏/自定义字段/最多 20 条头插历史与旧版 JSON 兼容）、`PasswordHistory` |
| `storage/` | 持久化层：`AppPaths`（用户数据目录与旧便携文件迁移）、`SqliteVault`（WAL 模式 + 自动 `ALTER TABLE` 兼容迁移）、`PasswordRepository`（参数化 SQL + `password`/`history`/`custom_fields` 字段级 AES-256-GCM 加密 + 分类 CRUD）、`PasswordVaultService`（门面层）、`LegacyDatMigrator` / `LegacyJsonEntriesParser`（旧版 `passwords.dat` 迁移） |
| `util/` | 工具类：`EncryptionUtil`（PBKDF2WithHmacSHA256 + AES-256-GCM 字段加密 + 旧版 AES-CBC）、`PasswordGeneratorUtil`（密码生成与强度评估）、`SecurityHealthChecker`（弱密码/重复/超 180 天未更新体检，`API_KEY` 跳过弱密码与超期） |
| `desktop/` | 桌面集成：`GuiSettings`（`gui.properties` 持久化，含关闭托盘选项、侧边栏折叠与 v2 排序列迁移）、`SingleInstanceActivator`（回环端口单实例唤醒）、`TrayManager`（系统托盘图标与右键菜单）、`GlobalHotkeyManager`（JNativeHook 全局热键） |
| `theme/` | 皮肤引擎：`ThemeType`（7 套主题枚举）、`ThemePalette`（配色/圆角/斑马纹/玻璃/3D 令牌 record）、`ThemeManager`（核心入口：切换 LaF、UIManager 默认值、按钮样式、表格配置、液态玻璃模糊背景）、`ThemeSettings`（`theme.properties`）、`ThemeButtonStyle`、`ThemeMenuBorder`、`DialogScrim` |
| `ui/` | 自定义组件与工具：`UIUtils`（组件工厂、角色样式、Undo/Redo、密码框右键菜单、主题刷新）、`FontManager`、`ThemeButton` + `ThemeButtonUI`、`ThemeSurfacePanel`、`ThemeRootPaneUI` + `ThemeTitlePane`、`ThemeVectorIcon`、`AppIconFactory`、`CategorySidebarPanel`（左侧可折叠分类栏）、`HistoryPasswordDialog`（历史密码查看弹窗）、`SecurityHealthDialog`（安全体检弹窗）、`SettingsDialog`、`AboutDialog` |

资源目录：`passwordManage/src/main/resources/`
- `fonts/AppSans-Regular.otf`、`fonts/AppMono-Regular.ttf`
- `icons/app-icon.png`

根级构建与发布文件（位于 `passwordManage/`）：
- `pom.xml`：Maven 21 + Shade Fat JAR（剔除签名文件与非 Windows x64 原生库）
- `build-windows.ps1`：完整打包脚本（Maven 打包 → `jlink` 精简运行时 → `jpackage` app-image → WiX 3.14 Windows 安装包）
- `packaging/installer-resources/`：自定义安装器后处理资源
- `tools/wix314/`：便携版 WiX Toolset（不要改动）
- `release/`：打包输出目录（不要误提交或手动编辑二进制产物）
- `资源/`：原始图标素材

## 3. 构建、运行与打包命令

在 `passwordManage/` 目录下执行（Windows PowerShell 5.1 环境，命令分隔用 `;` 而非 `&&`）：

```powershell
# 编译检查（推荐日常改动后先跑）
mvn -q compile

# 打包 Fat JAR（产物：target/password-manager-1.3.0.jar）
mvn clean package -DskipTests

# 运行应用
java -jar target/password-manager-1.3.0.jar

# 打包 Windows EXE 安装包（会调用 jlink + jpackage + WiX）
# 产物统一使用英文前缀，便于 GitHub Releases 识别：
#   release/installer/kwonder-password-manager-<version>.exe
#   release/installer/kwonder-password-manager-peruser-<version>.exe
powershell -ExecutionPolicy Bypass -File .\build-windows.ps1 -Version 1.3.0
# Per-User 安装包加 -PerUser
```

> **提示**: 当前项目**没有**单元测试目录（`src/test` 不存在）。UI/主题改动需通过 `mvn compile` / `mvn package -DskipTests` 确保编译通过，并在需要时用桌面环境人工目测各主题与窗口状态。

## 4. 数据存储与安全约定

- **数据目录** (`AppPaths.dataDirectory()`):
  - Windows：`%APPDATA%\KwonderPasswordManager\`
  - 其他系统：`~/.KwonderPasswordManager/`
  - 启动时会尝试从工作目录 / 可执行文件上层目录迁移旧的便携版 `config.dat`、`vault.db`、`passwords.dat`、`gui.properties`。
- **关键文件**:
  - `config.dat`：主密码哈希（当前 `EncryptionUtil.generatePasswordHash` 为 SHA-256 Base64；注意不要随意变更格式以免现有用户无法解锁）
  - `vault.db`（WAL 模式）：`entries` 表（含 `entry_type`/`category`/`favorite` 兼容迁移列）、`password_history` 表（最新在前，最多保留 20 条）、`custom_fields` 表（`field_value_cipher` 同为 AES-256-GCM 密文）、`categories` 表（自定义分类）；`site`/`url`/`username`/`notes`/时间戳为明文，密码/历史密码/自定义字段值为 **AES-256-GCM（12 字节随机 IV + 128-bit Tag）** 密文
  - `gui.properties`：单实例、端口、全局快捷键、表格排序列/方向
  - `theme.properties`：当前主题（`ThemeType.getPersistedName()`）
- **密钥派生**: `EncryptionUtil.generateKey()` 使用 `PBKDF2WithHmacSHA256`（100,000 次迭代，256-bit，固定 salt + pepper）。**未经明确迁移方案，禁止修改 salt/pepper/迭代次数/哈希算法**，否则会导致已有密码库无法解密。
- **敏感数据**: 仓库根目录 `passwordManage/vault.db` 和 `config.dat` 可能是本地测试文件，切勿在日志/回复中输出明文密码或修改用户真实数据目录。
- **导出/导入格式**: 明文 `.txt`（V2 格式带 `# V2` 标记与 9 列 `|` 分隔）；导出前必须二次校验主密码。

## 5. 主题与 UI 开发约定

本项目支持 7 套可实时切换的皮肤（`ThemeType`）：
`APPLE_LIQUID_GLASS`、`MACOS_SEQUOIA`（默认显示名：`macOS 原生`）、`WINDOWS_11`（默认启动主题）、`WINDOWS_XP`、`WINDOWS_2000`、`IOS`、`ANDROID_MATERIAL_3`。

修改或新增 UI 组件时务必遵守以下规则：

1. **禁止硬编码颜色/字体**:
   - 面板一律用 `UIUtils.createPanel / createCanvasPanel / createToolbarPanel / createCardPanel / createDialogPanel / createDividerPanel`。
   - 按钮一律用 `UIUtils.createButton / createStandardButton / createPrimaryButton / createDangerButton / createLargeButton / createIconButton`（底层为 `ThemeButton` + `ThemeButtonUI`）。
   - 标签/文本颜色通过 `UIUtils.applyTextRole(label, TextRole.*)` 绑定角色，切换主题时 `UIUtils.refreshThemeTree()` 会自动刷新。
   - 字体通过 `UIUtils.applyFont(comp, FontManager.Role.*)` 绑定角色；内置 `AppSans-Regular.otf` 和 `AppMono-Regular.ttf` 保证中文显示，不要假设系统一定安装 macOS 字体（如 SF Pro / PingFang SC）。
   - 输入框使用 `UIUtils.styleTextField / styleSearchField / stylePasswordField / styleTextArea`（已统一挂载 `UndoManager` 支持 `Ctrl+Z` / `Ctrl+Y` / `Ctrl+Shift+Z`；密码框另带 `Ctrl+C/V` 与主题感知右键菜单；回填已有记录后可调用 `UIUtils.clearUndoHistory(...)`）。
2. **自定义 PopupMenu 必须注册**:
   - 所有 `JPopupMenu` 需调用 `ThemeManager.registerThemeAwarePopup(popup)`，否则动态切换主题时弹窗样式不会刷新。
3. **ThemeColor 包装**:
   - `ThemeManager.applyUiDefaults()` 中的颜色值会被 `wrapThemeColors()` 包装成 `UIResource`，让 FlatLaf 在 `updateComponentTreeUI` 时正确更新。
4. **表格渲染与排序**:
   - `Table.alternateRowColor` 必须由 `palette.zebraStriping()` 控制（`WINDOWS_11` 无斑马纹，`MACOS_SEQUOIA` / `IOS` 有斑马纹）。
   - `PasswordManagerV2.PaddingCellRenderer` 直接使用 `table.getSelectionBackground()/Foreground()`，保证失焦点击底部按钮时选中态依然清晰可见；由于 Swing 复用 renderer 实例，每次 `getTableCellRendererComponent` 都必须完整重置状态。
   - 表格模型列：`0=序号`、`1=★收藏`（单击切换并置顶，始终作第一排序键 DESC）、`2=网站/应用`、`3=URL`、`4=用户名`（表头右侧 `45px` 热区切换显示/隐藏）、`5=密码`（禁排序）、`6=备注`、`7=创建时间`、`8=修改时间`、`9=ID`（隐藏，禁排序）。
   - `PasswordManagerV2` 顶部提供左侧分类栏折叠按钮，底栏按当前选中记录 `EntryType` 动态更新文案（`导入…`/`导出…` 已收进右上角 `⋯` 菜单，避免窄窗口溢出）。
   - 表格视觉风格差异点集中在：`ThemeManager`（调色板/LaF/rowHeight/headerHeight/centerTitle）、`ThemeSurfacePanel`（工具栏/卡片边框与渐变）、`ThemeTitlePane`（标题栏渐变与底线）、`ThemeButtonUI`（WinUI 3 底边立体感 vs Aqua 渐变与圆角）、`PaddingCellRenderer`（Win11 左侧 3px 强调竖条 + 上下边线 vs macOS 满行实色高亮）。
5. **自定义矢量图标**:
   - 优先使用 `ThemeVectorIcon`（支持按 UIManager 键或按钮角色动态取色），避免依赖系统 Emoji 字体或低清位图。

## 6. 关键工程坑点与约束

- **认证对话框 owner 必须为 `null`**: `showSetupDialog()` / `showLoginDialog()` 故意使用 `new JDialog((Window) null, ...)`。切勿改回 `this`，否则 Windows 模态框销毁时会把未显示的主窗口错误恢复为隐藏状态，导致解锁后只剩托盘图标。
- **JNativeHook 绝不能阻塞 EDT，且必须先设置可写 native 目录**:
  - JNativeHook 2.2.2 的 `DefaultLibraryLocator` 默认把 `JNativeHook.x86_64.dll` 解压到 JAR 所在目录；安装在 `Program Files` 只读目录时会直接抛 `UnsatisfiedLinkError`（拒绝访问）。
  - 必须在任何类触发 `GlobalScreen` 类加载之前调用 `GlobalHotkeyManager.configureNativeLibraryPath()`（已放在 `PasswordManagerV2.main()` 与 `GlobalHotkeyManager` 静态块首行，指向 `%APPDATA%\KwonderPasswordManager\native`，失败回退到 `java.io.tmpdir`），录制快捷键时统一走 `GlobalHotkeyManager.ensureNativeHookRegistered()`。
  - 全局热键注册/注销必须在后台守护线程异步执行（参见 `registerGlobalHotkeyAsync()` 与 `exitApplication()`），回调须走 `PasswordManagerV2::toggleWindowFromHotkey`（避免锁库状态下误展示主窗口）。
- **关闭窗口行为**: `GuiSettings` 的 `close.minimizeToTray` 控制点击主窗口关闭按钮时是最小化到系统托盘还是直接退出（默认 `false` 直接退出；托盘不可用时自动回退为退出）。主菜单“退出”和托盘菜单“退出”始终直接调用 `exitApplication()`，不得派发 `WINDOW_CLOSING`。
- **退出兜底**: `exitApplication()` 会立即隐藏窗口并在后台清理资源 + 3 秒兜底 `System.exit(0)`，避免 SQLite/NativeHook 卡死 EDT。
- **已知小差异**:
  - 修改版本号时需同步更新 `pom.xml`、`build-windows.ps1` 与 `AboutDialog.java`（当前均为 `1.3.0`）。
  - `PasswordManagerV2.java` 较长，做改动时保持最小侵入，避免顺手重构无关区域；如需拆分新模块，按现有 `ui/`、`theme/`、`storage/`、`desktop/` 职责归位。
  - `README.md` 与 `REFACTORING.md` 仍保留历史说明，未更新前不要直接照抄其中命令或依赖描述。
- **主界面底部按钮**: `复制密码` 是最高频操作，使用 `ThemeButton.PRIMARY` 角色 + `ThemeVectorIcon.copy(...)` + 加粗字体突出显示；新增按钮时注意不要削弱其视觉层级。

## 7. 修改代码后的自检清单

1. 是否在 `passwordManage/` 下执行 `mvn compile`（涉及打包/依赖时执行 `mvn package -DskipTests`）且零报错？
2. 若新增/修改了主题属性，是否同时检查了 `ThemeManager`、`ThemeSurfacePanel`、`ThemeTitlePane`、`ThemeButtonUI`、`PaddingCellRenderer` 以及**全部 7 套主题**（尤其注意 `WINDOWS_2000` / `WINDOWS_XP` 经典主题和 `APPLE_LIQUID_GLASS` 透明玻璃主题）？
3. 是否避免了硬编码颜色/字体，且所有新 `JPopupMenu` 都调用了 `ThemeManager.registerThemeAwarePopup()`？
4. 若修改涉及密码存储/加解密/导出导入，是否保持了对现有 `config.dat`、`vault.db`、`passwords.dat` 的向后兼容？
