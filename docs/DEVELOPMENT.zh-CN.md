# 开发方案

[English](DEVELOPMENT.md) | 简体中文

罗卡（RoleCard Tavern）是一款受 SillyTavern 启发的独立 Android 客户端，聊天记录优先保存在本机。首版面向已有 OpenAI 兼容聊天接口的用户，角色卡可选。

## 里程碑一 · 完成首聊

- 在首页直接开始自由聊天，也可以打开最近会话或通过 Android 文件选择器导入角色卡。
- 填写角色名字、设定和可选的开场白。多条开场白可先选一条，再打开会话。本机保存可导出的 V2 JSON 角色卡。
- 读取 JSON 格式和标准 PNG 元数据中的 V1、V2、V3 角色卡，以及旧版 Pygmalion JSON，并保留原文件。聊天采用卡内的人设、场景、示例对话、单聊开场白和按关键词触发的基础世界书。V3 卡的昵称可用于开场白和提示词。[V3 角色卡规范](https://github.com/kwaroran/character-card-spec-v3/blob/main/SPEC_V3.md)
- 用户需要连接时，可以选供应商、调整预填的模型 ID，并填入自己的 API Key。选择「自定义」时可以填写兼容 OpenAI 的 HTTPS 地址。请求直接发送到配置的接口。
- 流式显示回复，支持停止和重试。会话保存在本机，重启后可以继续聊。

UI 使用 Kotlin 和 Jetpack Compose，会话用 Room 存储，连接配置用 Android Keystore 保护。导入和提示词组装与 Android 界面分开。测试使用可复现的虚构数据。

## 开发顺序

1. 建立 Android 构建，完成导卡、开场白选择和提示词组装。
2. 实现最近会话、聊天和模型连接页面，验证草稿保留、流式回复和失败重试。
3. 构建调试 APK，在 Android 上验证首聊和重启续聊，再准备签名公开预览版。
4. 支持导出会话中的角色卡和单个会话的 ZIP 备份。备份恢复为新会话，原有会话继续保留。ZIP 包含有版本号的会话 JSON，角色会话还包含 PNG、JSON 或 CHARX 卡片。模型连接配置和 API Key 留在设备上。
5. 支持重新生成和切换候选回复。编辑用户消息时，在新会话发出修改后的版本。备份格式第 2 版保留选中的回复和其他候选，第 1 版备份仍可恢复。
6. 共享核心使用 Kotlin Multiplatform，桌面版使用 Compose Multiplatform。安卓和桌面共用 JVM 角色卡解析器、提示词组装、模型请求和 ZIP 格式，聊天输入栏也从同一份 Compose 源码编译。文件选择、数据目录和密钥存储按各平台适配。
7. 先在 Apple 芯片 Mac 验证桌面首聊。再评估 iOS 的网络、文件和安全存储适配，以及逐个验证桌面安装包。继续评估更完整的世界书规则及其他迁移格式。

## 界面动效与交互流畅度

Android 和 macOS 在实现功能时同步优化动效和响应速度。每个预览版发布前，把主要操作连起来走一遍，核对全局的转场和反馈是否一致。

- 页面切换、弹窗和状态变化使用简短、一致的动效。点击后立即给出反馈。特效用来帮助用户看清发生了什么，造成掉帧时就简化。平台支持时遵循系统的减少动态效果偏好，关闭动画后仍能看清关键状态。
- 流式生成和处理文件期间，输入、滚动、搜索和切换会话都应保持响应。把耗时操作移出 UI 线程，必要时合并流式更新，避免每收到一小段内容就重绘整段会话。内容更新时保持消息阅读位置和草稿稳定。
- 打开或关闭弹窗、回到会话、横竖屏切换或调整窗口大小时，核对键盘和焦点行为。小屏幕和大字体下也要能触达主要操作。本地预览启动或后台任务运行时，保持当前正在使用的应用拥有焦点。

首页、聊天页和首次连接页面使用短距离入场动效。模型管理、导入、聊天菜单和请求预览弹窗的入场位移更小。关闭弹窗后可以立即操作原页面。Android 动画时长比例为零时关闭入场动效。macOS 在启动及窗口重新获得焦点时读取「减少动态效果」。验收时核对两种设置都能关闭应用的入场动效。

预览验收时，在性能一般的 Android 设备或模拟器和 macOS 上使用同一段虚构长会话，包含 Markdown、图片和流式回复。在最新消息附近和较早消息处分别滚动，试着边生成边输入，再停止回复、切换会话并回到草稿。在减少动态效果或关闭动画的设置下重复主要转场。遇到卡顿或反馈延迟时，记录平台和复现步骤，抓取帧耗时或 UI 线程跟踪，再用相同流程对比修复前后的表现。

## 移动聊天界面验收

检查浅色与深色聊天页、320 dp 宽屏幕和 200% 字号，以及连续多名角色发言的群聊。确认轻点玩家气泡能打开消息操作，长按能选择文字，搜索定位与排除标记清晰。切换已保存的版本或试跑世界书时，模型请求数应为零。

核对设置抽屉中的当前会话状态。打开世界书、筛选条目、试跑、编辑结果并返回。检查草稿和列表位置有无丢失，以及放弃未保存的编辑前是否有确认提示。改动共享界面时，使用虚构数据留存 Android 各页面和 macOS 预览完整窗口截图。

## 首聊与导入续聊验收

使用全新安装的 Android 应用和干净的 macOS 预览数据，使用虚构连接和聊天资料。无卡首聊从打开应用开始，到发出首条消息为止，记录点击次数和打断操作的弹窗数。再重新生成、切换两个回复版本并换到另一已保存模型，按步骤分别记录。macOS 在聊天主窗口内完成首次连接。检查本机服务地址和模型 ID 能否输入，返回供应商列表或退出设置后草稿是否保留，以及「保存并发送」能否继续首聊。确认世界书和提示词工具可以从聊天菜单找到。

分别导入单张角色卡、群聊 JSONL 和会话备份，核对每种预览里显示的资料，打开后发出一条续聊消息。再用匹配角色卡合计超出设定上限的群聊验证，确认预览提示可以少选几张卡，聊天记录也能照常打开。对照 Android 和 macOS 的四个菜单分组，记录平台差异。

## 跨端预览验收

各功能的历史回归场景见[预览版验收归档](PREVIEW-ACCEPTANCE-ARCHIVE.zh-CN.md)。

## 内测 APK 验收

- 全新安装后，直接开始自由聊天，连接测试模型并看到流式回复。
- 导入一张虚构的 V2 卡，在角色会话里发送一条消息。
- 检查发给模型的消息包含相关角色字段和匹配的世界书条目，未命中的条目不进入上下文。
- 无效角色卡会给出清晰错误。连接失败时，草稿或已发出的消息仍可用于重试。
- 重启后能打开已保存的会话续聊，无需再次导卡。
- 使用英文和简体中文检查窄屏布局和键盘交互。

### 对比 Android 流式生成的响应速度

使用两份相同的虚构会话，包含 Markdown 和图片附件。由本机模拟接口以相同节奏返回同一段文字。先生成一段没有手动换行的长段落，再另起一行正常结束。两版应用都从流式回复的同一阶段开始测量。

执行 `adb shell dumpsys gfxinfo app.nicecard.tavern reset`，保留同样的 Android 屏幕和动画设置，重复同样的滚动和草稿输入。执行 `adb shell dumpsys gfxinfo app.nicecard.tavern framestats` 采集数据。记录测量时段、总帧数、卡顿帧数以及第 95 和第 99 百分位的帧耗时。核对保存的回复和草稿，并检查切换会话后能否继续阅读。

## 自动构建检查

向 `main` 提交拉取请求、推送变更或手动触发时，都会运行预览版检查。Android 构建并测试调试版和发布版，使用临时密钥给预览 APK 签名，并验证签名和 SHA-256 校验值。Mac 运行桌面测试，构建 Apple 芯片版 DMG，并验证磁盘映像、应用签名和可执行文件架构。这些检查无需正式发布凭据。主分支和手动触发的构建成功后，会分别提供 Android 和 Mac 测试 ZIP，内含安装包、SHA-256 校验文件和双语安装说明。拉取请求会运行检查。测试下载保留 14 天。[预览版检查工作流](../.github/workflows/verify-previews.yml)

## 打包预览版

在 `gradle.properties` 中设置预览版本和构建号。每次发布更新时，提高 `niceCardBuild`。Android 用它作为 `versionCode`，Mac 安装包使用 `1.0.<构建号>`，满足打包工具对主版本号为正数的要求。

### Android APK

使用 JDK 21、Android SDK 36 和 Build Tools 36.0.0。将 `ANDROID_HOME` 设为 SDK 目录，也可以通过 `ANDROID_BUILD_TOOLS` 指定其他版本的 Build Tools 目录。

```sh
bash scripts/package-android-preview.sh "$ANDROID_RELEASE_KEYSTORE" "$ANDROID_RELEASE_KEY_ALIAS"
```

传入发布用密钥库的路径和别名。脚本会运行发布构建的测试、生成 APK、询问签名密码并校验签名，然后将 APK 和 SHA-256 校验文件写入 `.local/builds`。自动化发布时，从 CI 的密钥存储注入 `NICECARD_ANDROID_KEYSTORE_PASSWORD` 和 `NICECARD_ANDROID_KEY_PASSWORD`。发布密钥库放在 Git 之外，后续覆盖升级沿用同一个签名身份。[Android 应用签名](https://developer.android.com/studio/publish/app-signing) · [apksigner](https://developer.android.com/tools/apksigner)

发布草稿的工作流会在上传附件前，将候选 APK 与最近公开发布的 Android 预览版比较。也可以在本机运行 `bash scripts/verify-android-preview-upgrade.sh previous.apk candidate.apk`。两个包必须使用同一个通过验证的签名，候选包的 `versionCode` 必须更高。如果准备草稿后又公开了另一个预览版，发布前要与该 APK 复核。[Android 应用版本管理](https://developer.android.com/studio/publish/versioning)

发布 APK 和调试 APK 使用同一个应用 ID。两者签名不同时无法覆盖安装。首次验证发布构建时，使用全新的测试机或模拟器。要迁移调试版会话，先导出 ZIP 并确认文件可用，再切换安装。迁移后重新配置模型连接。

### Apple 芯片 Mac

在 Apple 芯片 Mac 上使用完整的 ARM64 JDK 21，如 Temurin。运行脚本时，将 `JAVA_HOME` 指向该 JDK。

```sh
bash scripts/package-macos-preview.sh
```

脚本会运行桌面测试、构建 DMG，并以只读方式挂载映像，校验应用包 ID、版本、签名，以及启动程序和内置 Java 运行时的 ARM64 架构。验证通过后，脚本会输出 DMG 与 SHA-256 校验文件在 `.local/builds` 中的路径。对外提供下载前，使用 Developer ID 证书签名并提交 Apple 公证。签名和公证完成后，为最终 DMG 生成 SHA-256 校验文件，并在从未运行过罗卡的 Mac 上验证安装。[Compose 原生安装包](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html) · [Apple 分发指南](https://developer.apple.com/documentation/xcode/packaging-mac-software-for-distribution)

私人示例、内测反馈原文和实际记录放在 Git 忽略的 `.local/` 目录或仓库外。凭据和发布签名材料放在密钥存储。本方案中的测试结果使用虚构数据。
