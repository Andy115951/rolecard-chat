# 罗卡

[English](README.md) | 简体中文

罗卡（RoleCard Tavern）是一款受 SillyTavern 启发的本地优先角色聊天应用，支持 Android 和 Apple 芯片 Mac。可以直接开始自由聊天，也可以导入自己的角色卡和聊天记录。

## 下载预览版

- **Android 8.0 或更新版本。** 签名预览 APK 可用时，可从[发布页](https://github.com/Andy115951/rolecard-chat/releases)下载安装。
- **Apple 芯片 Mac。** 在[预览构建产物](https://github.com/Andy115951/rolecard-chat/actions/workflows/verify-previews.yml)中查找 macOS DMG，安装前请看[安装说明](docs/PREVIEW-INSTALL.zh-CN.md)。

## 开始聊天

1. 在 Android 的「会话」页点左下角的「选择模型」，在 Mac 上打开「模型连接」。选择供应商并填写自己的 API Key，或连接兼容的本机服务。
2. 在 Android 点「新对话」，在 Mac 点「开始聊天」，就能自由聊天。想和角色聊，可以先在「角色库」导入[示例角色卡](app/src/test/resources/moonlit-archive.json)。
3. 想继续以前的会话，点「导入聊天」，选择 SillyTavern JSONL 文件或兼容的 ZIP 备份。

会话保存在本机。发消息时，应用会将本次请求的上下文发送到你选定的模型服务。会话备份不包含模型连接和凭据。

群聊、世界书、回复版本、剧情分支和备份恢复的用法见[使用指南](docs/USER-GUIDE.zh-CN.md)。

## 从源码构建

使用 JDK 21 和 Android SDK 36，运行 `./gradlew :app:assembleDebug` 生成 Android APK。在 Apple 芯片 Mac 上运行 `./gradlew :desktop:runLocal`，可从后台启动独立预览。测试和打包步骤见[开发方案](docs/DEVELOPMENT.zh-CN.md)，公开前核对[预览发布清单](docs/PUBLIC-PREVIEW-CHECKLIST.zh-CN.md)。

本仓库公开。请使用虚构测试资料，将真实聊天、凭据和签名材料留在 Git 之外。 [仓库说明](AGENTS.zh-CN.md)
