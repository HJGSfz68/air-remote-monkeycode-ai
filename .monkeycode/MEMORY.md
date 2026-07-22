# 用户指令记忆

本文件记录了用户的指令、偏好和教导，用于在未来的交互中提供参考。

## 格式

### 用户指令条目
用户指令条目应遵循以下格式：

[用户指令摘要]
- Date: [YYYY-MM-DD]
- Context: [提及的场景或时间]
- Instructions:
  - [用户教导或指示的内容，逐行描述]

### 项目知识条目
Agent 在任务执行过程中发现的条目应遵循以下格式：

[项目知识摘要]
- Date: [YYYY-MM-DD]
- Context: Agent 在执行 [具体任务描述] 时发现
- Category: [运维部署|构建方法|测试方法|排错调试|工作流协作|环境配置]
- Instructions:
  - [具体的知识点，逐行描述]

## 去重策略
- 添加新条目前，检查是否存在相似或相同的指令
- 若发现重复，跳过新条目或与已有条目合并
- 合并时，更新上下文或日期信息
- 这有助于避免冗余条目，保持记忆文件整洁

## 条目

[Android 构建环境]
- Date: 2026-07-21
- Context: Agent 在执行 Android App 环境部署和工程初始化时发现
- Category: 构建方法
- Instructions:
  - Android SDK 位于 `/opt/android-sdk`，Android 16 构建使用 Gradle `/opt/gradle/gradle-8.11.1/bin/gradle`。
  - Android App 工程位于 `/workspace/android-app`。
  - 构建调试 APK 使用：`ANDROID_HOME=/opt/android-sdk ANDROID_SDK_ROOT=/opt/android-sdk /opt/gradle/gradle-8.11.1/bin/gradle assembleDebug`。
  - 构建发布 APK 和执行检查使用：`ANDROID_HOME=/opt/android-sdk ANDROID_SDK_ROOT=/opt/android-sdk /opt/gradle/gradle-8.11.1/bin/gradle assembleRelease lint`。
