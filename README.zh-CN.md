# 好人卡

[English](README.md) | 简体中文

好人卡（NiceCard Tavern）是一款受 SillyTavern 启发的独立 Android 角色聊天应用。计划让用户把 SillyTavern V2 角色卡带到手机上，快速开始对话，并在本机保存聊天记录。

**当前状态**为规划阶段。第一个里程碑是交付可安装的 APK。

## 第一个里程碑

- 导入 PNG 或 JSON 格式的 V2 角色卡，支持开场白和按关键词触发的基础世界书。
- 使用用户自备的 API Key 连接 OpenAI 兼容的聊天接口。
- 流式接收回复，在本机保存会话，并在应用重启后继续聊天。

Android 端计划使用 Kotlin、Jetpack Compose 和 Room。首个分发产物是 Android 测试 APK。

## 仓库与本机数据

本仓库公开，用于存放源码、文档和虚构测试数据。真实角色卡、聊天记录、备份和私人笔记请放在 Git 忽略的 `.local/` 目录或仓库之外。凭据和 Android 签名材料请放在本机密钥存储或 CI 的密钥管理中。详见[仓库说明](AGENTS.zh-CN.md)。
