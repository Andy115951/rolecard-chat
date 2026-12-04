# 开发方案

[English](DEVELOPMENT.md) | 简体中文

好人卡（NiceCard Tavern，简称 NCT）是一款受 SillyTavern 启发的独立 Android 客户端，聊天记录优先保存在本机。首版面向已有 OpenAI 兼容聊天接口的用户，角色卡可选。

## 里程碑一 · 完成首聊

- 在首页直接开始自由聊天，也可以打开最近会话或通过 Android 文件选择器导入角色卡。
- 读取 JSON 格式和标准 PNG 元数据中的 V2、V3 角色卡，并保留原文件。聊天采用卡内的人设、场景、示例对话、单聊开场白和按关键词触发的基础世界书。V3 卡的昵称可用于开场白和提示词。[V3 角色卡规范](https://github.com/kwaroran/character-card-spec-v3/blob/main/SPEC_V3.md)
- 用户需要连接时，可以选供应商、调整预填的模型 ID，并填入自己的 API Key。选择「自定义」时可以填写兼容 OpenAI 的 HTTPS 地址。请求直接发送到配置的接口。
- 流式显示回复，支持停止和重试。会话保存在本机，重启后可以继续聊。

UI 使用 Kotlin 和 Jetpack Compose，会话用 Room 存储，连接配置用 Android Keystore 保护。导入和提示词组装与 Android 界面分开。测试使用可复现的虚构数据。

## 开发顺序

1. 建立 Android 构建，完成导卡、开场白选择和提示词组装。
2. 实现最近会话、聊天和模型连接页面，验证草稿保留、流式回复和失败重试。
3. 构建调试 APK，在 Android 上验证首聊和重启续聊，再准备签名公开预览版。
4. 支持导出原始角色卡和单个会话的 ZIP 备份。备份恢复为新会话，原有会话继续保留。ZIP 包含有版本号的会话 JSON，角色会话还包含原始 PNG 或 JSON 卡片。模型连接配置和 API Key 留在设备上。
5. 支持重新生成和切换候选回复。编辑用户消息时，在新会话发出修改后的版本。备份格式第 2 版保留选中的回复和其他候选，第 1 版备份仍可恢复。
6. 共享核心使用 Kotlin Multiplatform，桌面版使用 Compose Multiplatform。安卓和桌面共用 JVM 角色卡解析器、提示词组装、模型请求和 ZIP 格式，聊天输入栏也从同一份 Compose 源码编译。文件选择、数据目录和密钥存储按各平台适配。
7. 先在 Apple 芯片 Mac 验证桌面首聊。再评估 iOS 的网络、文件和安全存储适配，以及逐个验证桌面安装包。继续评估更完整的世界书规则及其他迁移格式。

## 跨端预览验收

- 原调试 APK 可以覆盖升级，继续使用同一包名、签名、数据库迁移和 Keystore 配置。
- 在 macOS 打开虚构的 Android 备份，确认角色卡和消息完整，收到流式回复，重启后继续聊天。
- 重新生成并切换候选，编辑消息后在新会话发送。保留之前的回复和原会话。
- 从已有角色会话开启新聊。先取消一次，确认原会话仍处于打开状态。再选另一个开场，确认新会话沿用同一角色卡并重新开始。返回原会话核对消息、候选回复、归档状态和草稿。
- 按会话标题搜索并重命名，重启后能用新标题找到会话。ZIP 备份保留标题，已有消息的旧自由会话会补上标题。
- 切换会话和重启后，分别恢复各会话的本机草稿。保留已发送的消息以便重试，也保留等待回复时输入的新草稿。未发送的草稿留在设备上。
- 粘贴长草稿后重启应用。验证粘贴内容超长时有提示且保留原草稿。重试一条导入的长消息，确认最新消息完整发到接口，请求里的历史截短不影响已保存的消息。
- 会话能归档和移回，消息、角色卡、候选回复和草稿继续保留。归档状态保存在本机，重启后仍生效。
- 确认删除一条虚构的归档会话，核对本机消息、候选回复、草稿和该会话的角色卡副本已清理。取消时保留所选会话。核对普通会话、其他角色卡副本和已导出的 ZIP 仍可用。如果文件清理在中途停下，应在下次启动时继续。
- 双端都能读取旧版备份。每台设备各自保存聊天数据和连接密钥。
- 将一个常用自由会话和一个已归档的角色会话备份到同一个 ZIP，再用另一个平台恢复。确认原有会话、标题、最近活动时间、归档状态、角色卡原文件及候选回复均正确。格式损坏的整库备份导入失败后，应保留原来的会话列表。
- 同时带 V2 和 V3 数据的 PNG 优先读取有效的 V3。V3 数据损坏时，回读有效的 V2。遇到使用正则或装饰指令的 V3 世界书条目时，跳过该条目并显示兼容提示。导出和恢复时保留角色卡原始文件。
- 在启用递归世界书的 V2、V3 卡片中，验证匹配条目可以依次触发其他条目。确认每条设定按插入顺序只出现一次，依然遵守次要关键词条件，卡片未指定时默认关闭递归。
- 从首页或使用当前角色卡导入一份虚构的酒馆单聊 JSONL。确认选中的回复、候选回复、文件名标题和原会话正确，下一条请求沿用导入的上下文。[SillyTavern 导出实现](https://github.com/SillyTavern/SillyTavern/blob/release/src/endpoints/chats.js)
- 将一份虚构聊天导出为酒馆 JSONL。验证多行文本、非 ASCII 字符、消息顺序、选中的回复和候选回复。取消保存后，确认仍能继续编辑原会话中的草稿，并验证导出的 JSONL 只包含聊天记录和发言人名称。
- 使用固定的短消息测试模型连接。检查回复是否包含可见文本并正常结束。没有结束信号就断开的消息流，以及供应商主动中止或报错的消息流，都应判为失败。在会话里重试中断的回复，验证已发送消息只出现一次，下一条草稿仍在。测试连接期间保留当前草稿、聊天记录和已保存的连接配置。[DeepSeek 结束原因](https://api-docs.deepseek.com/zh-cn/api/create-chat-completion/) · [OpenRouter 流式错误](https://learn.openrouter.ai/courses/first-request/stream-it)
- 模型栏留空时，使用虚构的 HTTPS 连接查找模型。验证请求使用该服务的模型列表路径和与地址完全匹配的密钥。选中 ID 后确认只填入表单。列表请求失败时，仍可手动填写。
- 升级已存有一组连接的旧版本，再保存另一个服务地址，并留空密钥切回原连接。重开应用后仍能选择两组加密配置，密钥只在 HTTPS 地址完全匹配时复用。
- 在有未发送草稿的会话里直接切换已保存的连接。确认切换期间没有模型请求，下一次发送使用选中模型和它自己的已保存密钥，重启后依然选中这组连接。
- 在模型设置中移除虚构的已保存连接。验证取消、移除当前默认连接后选中下一个连接，以及移除最后一个连接后的空状态。重开应用，确认无法再使用已移除的密钥，已有会话和草稿仍然存在。
- 完成的回复显示常见 Markdown 格式，存储、导出和整条复制均使用消息原文。在窄屏上验证文字选取和复制代码。使用 CommonMark 解析器并渲染本地文本节点。[CommonMark 解析器](https://github.com/commonmark/commonmark-java)

## 内测 APK 验收

- 全新安装后，直接开始自由聊天，连接测试模型并看到流式回复。
- 导入一张虚构的 V2 卡，在角色会话里发送一条消息。
- 检查发给模型的消息包含相关角色字段和匹配的世界书条目，未命中的条目不进入上下文。
- 无效角色卡会给出清晰错误。连接失败时，草稿或已发出的消息仍可用于重试。
- 重启后能打开已保存的会话续聊，无需再次导卡。
- 使用英文和简体中文检查窄屏布局和键盘交互。

## 自动构建检查

向 `main` 提交拉取请求、推送变更或手动触发时，都会运行预览版检查。Android 构建并测试调试版和发布版，使用临时密钥给预览 APK 签名，并验证签名和 SHA-256 校验值。Mac 运行桌面测试，构建 Apple 芯片版 DMG，并验证磁盘映像、应用签名和可执行文件架构。这些检查无需正式发布凭据，也不会发布下载文件。[预览版检查工作流](../.github/workflows/verify-previews.yml)

## 打包预览版

在 `gradle.properties` 中设置预览版本和构建号。每次发布更新时，提高 `niceCardBuild`。Android 用它作为 `versionCode`，Mac 安装包使用 `1.0.<构建号>`，满足打包工具对主版本号为正数的要求。

### Android APK

使用 JDK 21、Android SDK 36 和 Build Tools 36.0.0。将 `ANDROID_HOME` 设为 SDK 目录，也可以通过 `ANDROID_BUILD_TOOLS` 指定其他版本的 Build Tools 目录。

```sh
bash scripts/package-android-preview.sh "$ANDROID_RELEASE_KEYSTORE" "$ANDROID_RELEASE_KEY_ALIAS"
```

传入发布用密钥库的路径和别名。脚本会运行发布构建的测试、生成 APK、询问签名密码并校验签名，然后将 APK 和 SHA-256 校验文件写入 `.local/builds`。自动化发布时，从 CI 的密钥存储注入 `NICECARD_ANDROID_KEYSTORE_PASSWORD` 和 `NICECARD_ANDROID_KEY_PASSWORD`。发布密钥库放在 Git 之外，后续覆盖升级沿用同一个签名身份。[Android 应用签名](https://developer.android.com/studio/publish/app-signing) · [apksigner](https://developer.android.com/tools/apksigner)

发布 APK 和调试 APK 使用同一个应用 ID。两者签名不同时无法覆盖安装。首次验证发布构建时，使用全新的测试机或模拟器。要迁移调试版会话，先导出 ZIP 并确认文件可用，再切换安装。迁移后重新配置模型连接。

### Apple 芯片 Mac

在 Apple 芯片 Mac 上使用完整的 ARM64 JDK 21。

```sh
./gradlew :desktop:test :desktop:packageDmg
hdiutil verify desktop/build/compose/binaries/main/dmg/*.dmg
```

这会生成用于本地测试的磁盘映像。对外提供下载前，使用 Developer ID 证书签名并提交 Apple 公证。签名和公证完成后，为最终 DMG 生成 SHA-256 校验文件，并在从未运行过好人卡的 Mac 上验证安装。[Compose 原生安装包](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html) · [Apple 分发指南](https://developer.apple.com/documentation/xcode/packaging-mac-software-for-distribution)

私人示例、内测反馈原文和实际记录放在 Git 忽略的 `.local/` 目录或仓库外。凭据和发布签名材料放在密钥存储。本方案中的测试结果使用虚构数据。
