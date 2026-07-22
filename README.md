# 空调万能遥控器

由 MonkeyCode-AI 制作的 Android 空调红外万能遥控器，支持真实 Flipper-IRDB 空调码组、功能扫频、码组保存和 Android 16 `3×4` 桌面小组件。

## 下载

打开软件发布页：[`release-site/index.html`](release-site/index.html)

APK 下载文件：[`MonkeyCode-AI-AirRemote-1.1.apk`](release-site/downloads/MonkeyCode-AI-AirRemote-1.1.apk)

- 版本：1.1 (2)
- 目标系统：Android 16 / API 36
- 最低系统：Android 6.0 / API 23
- 红外码组：153 个
- SHA-256：`85fb45c385a4b86c6a2cceca5a8daa0766d62450fbfd5098edf5c043ba9ddc84`

## 使用方法

1. 下载并安装 APK。
2. 确认手机内置红外发射器，并确认系统向第三方应用开放标准红外接口。
3. 打开应用，将手机顶部对准空调接收窗口。
4. 长按任一功能键进行扫频。
5. 空调响应后松手，应用自动保存最后一次成功发送的码组。
6. 配对完成后，短按制冷、开关、制热、模式、风量或上下摆风进行控制。

## Android 16 桌面小组件

安装应用后，长按桌面空白区域，选择“小组件”，添加“空调遥控器 3×4”。小组件与主应用共用遥控状态和码组。

- 点击六个功能键，发送已保存码组。
- 点击“扫频”进入桌面扫频模式。
- 点击目标功能键逐个测试候选码组。
- 空调响应后点击“保存响应码组”。
- 点击标题或码组名称，打开主应用的码组选择器。

## 工程目录

- `android-app/`：Android 16 应用源码、红外码库和小组件实现。
- `release-site/`：响应式软件发布页、Logo 和 APK 下载文件。
- `.monkeycode/specs/`：功能需求与技术设计文档。

## 构建

```bash
ANDROID_HOME=/opt/android-sdk ANDROID_SDK_ROOT=/opt/android-sdk /opt/gradle/gradle-8.11.1/bin/gradle assembleRelease lint
```

构建环境使用 Android SDK Platform 36、Android Gradle Plugin 8.10.1、Gradle 8.11.1 和 JDK 17。

## 兼容性说明

手机红外是单向发射能力，应用通过用户观察空调响应完成码组配对。实际控制能力受手机红外硬件、系统接口开放情况和空调型号影响。APK 使用 Android 调试证书签名，适合直接安装测试。
