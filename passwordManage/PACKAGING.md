# Windows 打包说明

## 生成标准安装包

标准安装包支持通过 UAC 安装到 `C:\Program Files`。应用数据不会写入安装目录，而是写入：

```text
%APPDATA%\KwonderPasswordManager
```

首次启动时会自动把工作目录或旧安装目录中的 `config.dat`、`vault.db`、`passwords.dat`、`gui.properties` 迁移到该目录，且不会覆盖已有数据。

```powershell
powershell -ExecutionPolicy Bypass -File .\build-windows.ps1
```

生成文件：

```text
release\installer\可豌豆的密码管理工具-1.2.7.exe
```

安装后显示名称：

```text
可豌豆的密码管理工具
```

实际安装目录保持纯英文，避免中文路径兼容问题：

```text
C:\Program Files\KwonderPasswordManager
```

桌面与开始菜单快捷方式同样使用中文显示名称。

## 版本与覆盖安装规则

- 安装器使用固定 UpgradeCode `{1A07FCA8-CFCE-3EB3-8D86-2E1F60F6A317}`。
- 每次构建都会生成新的 ProductCode；不要复用已发布版本的 ProductCode。
- 安装包版本高于已安装版本时，可直接覆盖安装，并通过 `RemoveExistingProducts` 清理旧版本文件。
- 安装包版本等于或低于已安装版本时，安装器会在安装界面弹出中文提示并停止安装，避免误降级。
- 覆盖安装与卸载均不会删除 `%APPDATA%\KwonderPasswordManager` 中的密码库和配置数据。
- 正式发布必须递增版本号；同版本重复发布会让 Windows Installer 判定为维护/冲突安装，无法当作正常升级。

版本拦截提示文案：

```text
检测到已安装相同或更高版本的 [产品名称]（安装包版本 [版本号]）。
安装已取消，请先卸载现有版本或使用更高版本的安装包。
```

## 升级安装与重启提示

- 1.2.6 起，安装包产品语言固定为简体中文（2052），并设置 `MSIRESTARTMANAGERCONTROL=Disable`、`MSIDISABLERMRESTART=1`，不再显示英文的 Restart Manager“文件正在使用”对话框。
- 安装、覆盖升级与卸载前，安装器会自动关闭正在运行的 `KwonderPasswordManager.exe`，正常流程不需要重启系统。
- 如果系统仍提示重启（例如 Windows 自身有待处理的更新），请先点“否”，不要立即重启。
- 历史版本（1.2.5 及更早）如遇到“必须重新启动系统”提示，可在管理员 PowerShell 中运行 `tools\Clear-KwonderPendingRename.ps1`；脚本只清理 `C:\Program Files\KwonderPasswordManager` 下的待删除记录，并自动备份原始队列。

## 生成每用户安装包

每用户安装包默认安装到当前用户目录，不需要管理员权限：

```powershell
powershell -ExecutionPolicy Bypass -File .\build-windows.ps1 -PerUser
```

生成文件：

```text
release\installer\可豌豆的密码管理工具-PerUser-1.2.7.exe
```

## 打包优化

- 使用 jlink 裁剪运行时，仅保留应用需要的 JDK 模块。
- Maven Shade 只保留 Windows x64 的 SQLite 和 JNativeHook 原生库。
- JAR 体积约 1.1MB，标准安装包约 34MB。
