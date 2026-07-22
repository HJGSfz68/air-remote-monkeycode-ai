# Android 16 空调遥控桌面小组件设计

Feature Name: android-16-air-remote-widget
Updated: 2026-07-22

## 描述

新增固定 `3×4` 的原生 `RemoteViews` 桌面小组件，并让主应用和小组件共享红外码库、已配对码组及遥控状态。Launcher 的长按操作由系统占用，小组件通过显式扫频模式提供完整的功能键扫频能力。

## 架构

```mermaid
graph TD
    Launcher["Android 16 Launcher"] --> Provider["AirRemoteWidget(AppWidgetProvider)"]
    Activity["MainActivity"] --> State["SharedPreferences"]
    Provider --> State
    Activity --> Library["AirRemoteLibrary"]
    Provider --> Library
    Library --> Assets["Flipper IR TSV"]
    Library --> IR["ConsumerIrManager"]
```

## 组件与接口

- `AirRemoteWidget`：接收小组件按钮 `PendingIntent`，更新状态、执行发送、推进扫频并刷新所有实例。
- `AirRemoteLibrary`：加载 TSV 码库、按名称查找码组并通过 `ConsumerIrManager` 发送真实波形。
- `MainActivity`：保留触摸长按连续扫频，并将遥控状态持久化后同步到小组件。
- `air_remote_widget.xml`：呈现状态屏、六个主功能键、状态提示和扫频控制栏。
- `air_remote_widget_info.xml`：声明 Android 16 的 `3×4` 目标单元格和固定尺寸范围。

## 数据模型

- 共用状态：码组名称、码组索引、温度、风量、模式、电源和上下摆风。
- 小组件扫频状态：扫频模式、下一候选索引、最近候选码组和操作提示。
- 码组以名称作为稳定标识，索引仅用于当前版本快速定位。

## 正确性属性

- 普通遥控发送只使用已保存码组。
- 扫频只发送包含目标功能且硬件接受的码组。
- 保存操作只保存最近一次成功提交给红外硬件的候选码组。
- 主应用和所有小组件实例读取同一份持久化状态。

## 错误处理

- 红外硬件缺失、波形被拒绝和功能缺失均转为小组件状态提示及短时 Toast。
- TSV 单条格式错误只跳过当前记录，后续码组继续加载。
- 候选索引越界时拒绝保存并提示重新测试。

## 测试策略

- 使用 Gradle `assembleRelease` 验证 API 36 编译和资源打包。
- 使用 Android Lint 检查 Manifest、RemoteViews 和最低系统版本兼容性。
- 使用 `aapt dump badging/xmltree` 验证目标 SDK、Provider、权限和小组件元数据。
- 使用真机验证 Launcher `3×4` 占位、六个功能、扫频推进、保存与主应用状态同步。

## 参考

[^1]: Android Developers App Widgets - https://developer.android.com/develop/ui/views/appwidgets
[^2]: Android Developers AppWidgetProviderInfo - https://developer.android.com/reference/android/appwidget/AppWidgetProviderInfo
