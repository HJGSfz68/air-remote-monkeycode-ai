# 空调万能遥控器软件发布页设计

Feature Name: software-release-page
Updated: 2026-07-22

## 描述

发布页采用单页静态网站，使用原生 HTML、CSS 和 JavaScript。APK 与 Logo 作为本地静态资源部署，下载按钮使用浏览器原生下载行为。

## 组件与接口

- `index.html`：产品信息、功能介绍、教程、兼容性和下载入口。
- `styles.css`：响应式布局、产品视觉和移动端固定下载栏。
- `script.js`：导航位置状态与下载交互标记。
- `downloads/MonkeyCode-AI-AirRemote-1.1.apk`：在线下载文件。

## 正确性属性

- 页面所有下载入口指向同一个已验证 APK。
- 页面展示的版本、大小、哈希和码组数量与 APK 一致。
- MonkeyCode-AI 制作信息在首屏、下载区和页脚展示。

## 测试策略

- 启动静态服务器并验证首页、图片、CSS、JavaScript 与 APK 请求状态。
- 检查桌面和移动端布局中的文字溢出与下载按钮可见性。
- 比对网页下载 APK 与原始 APK 的 SHA-256。
