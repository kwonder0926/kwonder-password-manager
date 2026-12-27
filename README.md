# Kwonder Password Manager（可豌豆密码库）

![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Swing + FlatLaf](https://img.shields.io/badge/UI-Swing%20%2B%20FlatLaf%203.5.4-005FB8)
![SQLite](https://img.shields.io/badge/Storage-SQLite%20WAL-003B57?logo=sqlite&logoColor=white)
![Encryption](https://img.shields.io/badge/Encryption-AES--256--GCM-2E7D32)
![Version](https://img.shields.io/badge/Version-1.3.0-blue)
![Platform](https://img.shields.io/badge/Platform-Windows%20x64-0078D6?logo=windows&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-green)

一款**本地优先、轻量安全**的 Windows 桌面端密码管理工具，基于 Java 21 + Swing + FlatLaf 构建，数据完全加密保存在本机 SQLite 保险库中，无需联网、无云端账号依赖。

---

## 界面预览

<!--
  截图放置说明：
  请将你的主页截图保存为 docs/screenshots/main-window.png，GitHub 会自动在此显示。
  注意：截图前请务必切换到测试数据或遮挡真实账号/网址/备注，避免隐私泄露！
-->

![Kwonder Password Manager 主界面预览](docs/screenshots/main-window.png)

---

## 核心功能

### 安全与加密存储
- **主密码保护**：使用 `PBKDF2WithHmacSHA256`（100,000 次迭代，256-bit 密钥）派生加密密钥。
- **字段级强加密**：密码、历史密码以及自定义字段值均采用 **AES-256-GCM**（随机 12 字节 IV + 128-bit 认证标签）独立加密后写入 SQLite（WAL 模式）。
- **本地存储**：所有数据仅保存在 `%APPDATA%\KwonderPasswordManager\`，不上传任何服务器；旧版 `vault.db` 打开时自动无损迁移。
- **修改主密码 & 备份**：支持在线重新派生密钥并全量重加密（含历史密码与自定义字段），支持一键备份 `vault.db`；明文导出前需二次校验主密码。

### 高效管理与多类型支持
- **左侧分类栏 + 收藏置顶**：可折叠分类导航（固定「全部记录」「★ 我的收藏」「未分类」+ 自定义分类），支持新建/右键重命名/删除分类；点击表格星标即可收藏并始终置顶。
- **多类型模板**：支持 **网站账号（WEBSITE）**、**API 密钥（API_KEY）**、**其他（OTHER）**，表单标签与底部快捷复制按钮文案随选中类型动态切换。
- **加密自定义字段**：记录内可动态增删自定义字段，支持勾选脱敏显示；底栏「更多复制 ▾」可快速复制任意自定义字段。
- **一键跳转网址**：底栏与右键菜单均支持调用系统默认浏览器打开网址（缺协议自动补全 `https://`）。
- **历史密码记录**：修改密码时自动将非空旧密码头插保存（最多保留 20 条），编辑窗可点击「历史密码 (N)」查看、显隐或复制；新密码与上次历史一致时会给出轻量提示。
- **安全体检（健康度检查）**：自动检测弱密码、重复密码分组与超过 180 天未更新的条目（`API_KEY` 自动跳过弱密码与超期检测），展示综合评分并提供「去修改」一键直达。

### 桌面体验与主题皮肤
- **7 套可实时切换皮肤**：`Windows 11`（Fluent/WinUI 3）、`macOS 原生`（Sequoia/Aqua）、`苹果液态玻璃`、`iOS`、`Android Material 3`、`Windows XP`、`Windows 2000`。
- **桌面集成**：单实例唤醒、系统托盘（设置中可选择关闭时**直接退出**或**最小化到系统托盘**）、可自定义**全局快捷键**呼出/隐藏窗口。
- **编辑器细节**：全项目输入框统一支持 `Ctrl+Z` / `Ctrl+Y` / `Ctrl+Shift+Z` 撤销重做；内置中英文与等宽字体，开箱即用。

---

## 下载与安装（Windows）

前往本仓库的 [Releases 页面](https://github.com/kwonder0926/kwonder-password-manager/releases) 下载安装包：

- `kwonder-password-manager-<version>.exe`：标准安装包（需要管理员权限，默认安装到 `Program Files`）
- `kwonder-password-manager-peruser-<version>.exe`：当前用户安装包（无需管理员权限）

> 安装包已内置 `jlink` 精简后的 Java 21 运行时，**无需本机额外安装 JDK/JRE**。覆盖安装升级不会删除 `%APPDATA%\KwonderPasswordManager\` 中的密码库数据。

---

## 常用快捷键

| 快捷键 | 功能 |
|--------|------|
| `Ctrl + N` | 新增记录 |
| `Ctrl + F` | 聚焦搜索框 |
| `Ctrl + E` | 编辑当前选中记录 |
| `Ctrl + G` | 打开密码生成器 |
| `Ctrl + Z` / `Ctrl + Y` / `Ctrl + Shift + Z` | 输入框撤销 / 重做 |
| `Delete` | 删除选中记录 |
| `Esc` | 最小化主窗口 |
| 自定义全局热键 | 任意窗口下呼出 / 隐藏本程序（需在「设置」中开启） |

---

## 从源码构建

### 环境要求
- **JDK 21+**
- **Maven 3.8+**
- **Windows PowerShell**（仅打包 `.exe` 安装包时需要；`build-windows.ps1` 会按需自动下载便携版 WiX 3.14）

### 命令

```powershell
cd passwordManage

# 编译
mvn clean compile

# 打包 Fat JAR（产物：target/password-manager-<version>.jar）
mvn clean package -DskipTests

# 直接运行
java -jar target/password-manager-1.3.0.jar

# 构建 Windows 标准版安装包（产物：release/installer/kwonder-password-manager-<version>.exe）
powershell -ExecutionPolicy Bypass -File .\build-windows.ps1 -Version 1.3.0

# 构建当前用户版安装包（产物：release/installer/kwonder-password-manager-peruser-<version>.exe）
powershell -ExecutionPolicy Bypass -File .\build-windows.ps1 -Version 1.3.0 -PerUser
```

---

## 项目结构

```text
├── docs/screenshots/              # README 预览截图目录
└── passwordManage/                # Maven 主工程
    ├── pom.xml                    # Java 21 + FlatLaf + sqlite-jdbc + jnativehook
    ├── build-windows.ps1          # jlink + jpackage + WiX 打包脚本
    ├── AGENTS.md                  # AI 开发与架构指南
    └── src/main/java/com/kwonder/
        ├── PasswordManagerV2.java # 主入口与主窗口
        ├── model/                 # 数据模型（EntryType / CustomField / PasswordEntry / PasswordHistory）
        ├── storage/               # SQLite 存储、无损迁移与字段加密仓储
        ├── util/                  # 加密、密码生成与安全体检引擎
        ├── desktop/               # 单实例、托盘、全局快捷键与 gui.properties
        ├── theme/                 # 7 套主题调色板与 ThemeManager
        └── ui/                    # 自定义 Swing 组件、分类栏与弹窗
```

---

## 数据位置与安全说明

- **用户数据目录**：`%APPDATA%\KwonderPasswordManager\`
  - `vault.db`：加密后的 SQLite 保险库
  - `config.dat`：主密码校验配置
  - `gui.properties` / `theme.properties`：界面、快捷键与主题偏好
  - `native/`：JNativeHook 本地库缓存目录（自动从只读安装目录分离）
- **重要提醒**：请务必牢记主密码，本地加密保险库无找回机制；建议定期通过菜单「备份保险库…」留存备份。
- **公开源码提示**：本项目为个人本地工具开源分享，请勿将真实密码库（`vault.db`、`config.dat` 等）或明文导出文件提交至任何 Git 仓库。

---

## 反馈与交流

如遇到问题或有改进建议，欢迎通过 [GitHub Issues](https://github.com/kwonder0926/kwonder-password-manager/issues) 反馈。

---

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
