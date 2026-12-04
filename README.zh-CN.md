# 好人卡

[English](README.md) | 简体中文

好人卡（NiceCard Tavern）是一款受 SillyTavern 启发的独立角色聊天应用，支持 Android 和 Apple 芯片 Mac。导入角色卡即可开始对话，聊天记录保存在本机。没有角色卡也可以直接开始聊天。

**当前状态** · Android 开发预览。调试版可以体验首聊流程。

[开发方案](docs/DEVELOPMENT.zh-CN.md)

## 第一个里程碑

- 导入 PNG 或 JSON 格式的 V2、V3 角色卡，支持单聊开场白和关键词触发的世界书。卡片启用递归扫描时，已触发的条目可以继续触发相关设定。
- 使用用户自备的 API Key 连接 OpenAI 兼容的聊天接口。
- 流式接收回复，在本机保存会话，并在应用重启后继续聊天。

Android 端计划使用 Kotlin、Jetpack Compose 和 Room。首个分发产物是 Android 测试 APK。

## 构建调试 APK

使用 JDK 21 和 Android SDK Platform 36。在仓库根目录运行 `./gradlew :app:assembleDebug :app:testDebugUnitTest`，APK 输出到 `app/build/outputs/apk/debug/app-debug.apk`。

首次试用可以直接开始聊天，也可以导入[虚构 V2 角色卡](app/src/test/resources/moonlit-archive.json)。选择 DeepSeek、OpenAI、OpenRouter 或硅基流动即可预填地址和模型，请使用自己的 API Key。也可以选择「自定义」，填写兼容 OpenAI 的 HTTPS 接口。

在「模型连接」中选择「测试连接」，就能确认当前填写的配置是否能收到回复。测试会发送一条短消息，可能消耗供应商额度。测试结果独立于已保存的连接和聊天记录。

每个 HTTPS 服务地址各自保存模型 ID 和 API Key。要切换时，在「已保存的连接」中选一组，再点「保存连接」。如果地址已有密钥，密钥栏可以留空。

在聊天页点「重新生成回复」可以为最近一条模型回复生成候选，并在候选间切换。「编辑消息」会沿用该消息前的上下文，在新会话发送编辑后的版本，原对话仍可打开。

回复完成后会显示 Markdown 标题、强调、列表、引用和代码。可以选取一段文字，点「消息操作 → 复制消息」复制原文，或用代码块的「复制代码」按钮。图片用文字说明显示，链接以文字呈现。

在会话列表可以按标题搜索，也可以在聊天页选择「更多 → 重命名会话」。自由聊天默认用你发送的第一条消息的开头作为标题。

在聊天页选择「更多 → 归档会话」，可以把会话从常用列表移走。在「已归档」中仍可打开并继续聊天，也可以选择「更多 → 移回会话列表」。导入 ZIP 会创建一个普通会话。

每个会话的草稿会保存在本机，切换会话或重开应用后都能继续编辑。消息已发出但回复失败时，可以点击「重试回复」。导出备份时，未发送的草稿留在设备上。

## 运行 macOS 预览版

在 Apple 芯片 Mac 上安装完整的 JDK 21，再运行 `./gradlew :desktop:runLocal`。好人卡会以隐藏窗口的方式启动，当前窗口保持焦点。需要使用时，点击 Dock 上的好人卡图标。已有应用包时，可以用 `open -gj "NiceCard Tavern.app"` 启动。交互调试可用 `./gradlew :desktop:run`。只构建应用包可用 `./gradlew :desktop:createDistributable`，输出位于 `desktop/build/compose/binaries/main/app`。

桌面聊天文件保存在应用的 Application Support 目录，连接配置使用 macOS 钥匙串。Android 与 macOS 可以用同一种 ZIP 备份迁移会话。

## 迁移会话

在聊天页选择「更多 → 导出聊天备份」，即可把会话标题、消息和原始角色卡（如有）保存为 ZIP。在首页选择「导入聊天」，可以把 ZIP 打开为新会话。也可以单独导出原始 PNG 或 JSON 角色卡。

「导入聊天」也支持不超过 8 MB 的酒馆单聊 JSONL，会保留消息顺序和候选回复。想用角色卡续聊时，先打开该角色的会话，再选「更多 → 导入酒馆聊天」。新会话会沿用当前角色卡，并以文件名作为标题。系统消息、附件和原会话的覆盖设置会跳过。

备份包含聊天正文，不包含模型连接配置和 API Key。请选择可信的保存位置。

## 仓库与本机数据

本仓库公开，用于存放源码、文档和虚构测试数据。真实角色卡、聊天记录、备份和私人笔记请放在 Git 忽略的 `.local/` 目录或仓库之外。凭据和 Android 签名材料请放在本机密钥存储或 CI 的密钥管理中。详见[仓库说明](AGENTS.zh-CN.md)。
