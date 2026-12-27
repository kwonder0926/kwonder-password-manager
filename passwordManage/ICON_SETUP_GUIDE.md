# 图标设置指南

## 📁 目录结构

```
D:\Java\passwordManage\
└── src\
    └── main\
        ├── java\
        │   └── com\kwonder\
        │       └── ...
        └── resources\          ← 资源目录（已创建）
            └── icons\          ← 图标目录（已创建）
                └── app-icon.png    ← 放置您的图标文件
```

## 🎨 图标准备

### 推荐格式和尺寸

1. **PNG格式**（推荐）
   - 主图标：256x256 像素或 512x512 像素
   - 文件名：`app-icon.png`
   - 位置：`src/main/resources/icons/app-icon.png`

2. **多尺寸支持**（可选）
   ```
   src/main/resources/icons/
   ├── app-icon.png      (256x256 或 512x512)
   ├── app-icon-32.png   (32x32，用于小尺寸显示)
   └── app-icon-16.png   (16x16，用于极小尺寸)
   ```

### 图标设计建议

- ✅ 使用透明背景（PNG支持）
- ✅ 简洁明了的设计
- ✅ 高对比度，易于识别
- ✅ 避免过多细节（小尺寸时会模糊）

## 💻 代码说明

已在 `PasswordManagerV2.java` 中添加 `setWindowIcon()` 方法：

```java
private void setWindowIcon() {
    try {
        // 从资源目录加载图标
        java.net.URL iconUrl = getClass().getResource("/icons/app-icon.png");
        if (iconUrl != null) {
            ImageIcon icon = new ImageIcon(iconUrl);
            setIconImage(icon.getImage());
        } else {
            System.out.println("提示: 未找到图标文件 /icons/app-icon.png");
        }
    } catch (Exception e) {
        System.err.println("加载图标失败: " + e.getMessage());
    }
}
```

该方法在 `initializeGUI()` 中被调用，会自动设置：
- 窗口左上角图标
- 任务栏图标
- Alt+Tab 切换时的图标

## 📝 使用步骤

### 1. 准备图标文件

将您的PNG图标文件命名为 `app-icon.png`，放在：
```
D:\Java\passwordManage\src\main\resources\icons\app-icon.png
```

### 2. 编译项目

```bash
cd D:\Java\passwordManage
mvn clean package
```

### 3. 运行程序

```bash
java -jar target/password-manager-1.2.7.jar
```

### 4. 验证效果

- 查看窗口左上角是否显示您的图标
- 查看任务栏是否显示您的图标
- 按 Alt+Tab 查看切换窗口时的图标

## 🔧 常见问题

### Q1: 图标没有显示？

**检查清单：**
1. ✅ 确认文件路径正确：`src/main/resources/icons/app-icon.png`
2. ✅ 确认文件名完全匹配（区分大小写）
3. ✅ 确认是有效的PNG格式
4. ✅ 重新编译项目：`mvn clean package`

### Q2: 如何调试图标加载？

运行程序时，控制台会显示：
- 成功：无输出
- 失败：`提示: 未找到图标文件 /icons/app-icon.png` 或 `加载图标失败: ...`

### Q3: 可以使用ICO格式吗？

Java Swing原生不支持ICO格式。如果需要：
1. 将ICO转换为PNG（推荐使用在线工具）
2. 或者使用第三方库（如 `ico4j`）

### Q4: 需要多个尺寸的图标吗？

Swing会自动缩放图标，但为了最佳效果：
- 提供256x256或512x512的主图标
- Swing会在需要时自动缩放到16x16、32x32等尺寸

## 🎯 示例图标制作工具

免费在线工具：
- [favicon.io](https://favicon.io/) - 生成各种尺寸图标
- [convertio.co](https://convertio.co/zh/ico-png/) - ICO转PNG
- [iloveimg.com](https://www.iloveimg.com/zh-cn) - 图片编辑和调整大小

专业软件：
- Adobe Photoshop
- GIMP（免费开源）
- Paint.NET（Windows免费）

## 📦 Maven资源配置

当前pom.xml已默认配置资源目录，无需额外修改：

```xml
<build>
    <!-- Maven会自动包含 src/main/resources 目录 -->
</build>
```

打包后，图标文件会被包含在JAR文件的根目录下：
```
password-manager-1.2.7.jar
├── com/kwonder/...
├── icons/
│   └── app-icon.png    ← 图标在这里
└── META-INF/...
```

## ✨ 完成！

现在您的密码管理器已经有了自定义图标，让应用更加专业和个性化！
