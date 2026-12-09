# 安装罗卡预览版

[English](PREVIEW-INSTALL.md) | 简体中文

从构建记录下载的 ZIP 要先解压。把安装包和 `.sha256` 校验文件放在同一个目录，在装有 `shasum` 的电脑上进入该目录，运行 `shasum -a 256 -c ./*.sha256`。看到 `OK` 表示文件校验通过。

## Android

在 Android 8.0 或更新版本上下载发布页的 APK，从下载目录打开，按系统提示安装。 [Android 预览发布页](https://github.com/Andy115951/rolecard-chat/releases)

使用公开预览签名的更新可直接覆盖安装，保留本机会话和设置。CI 测试 APK 使用临时签名。换装不同签名的版本前，请先导出并验证整库备份。遇到签名不同时，Android 要求先卸载原版本，卸载会删除原版本的本机数据。安装预览版后可恢复备份，再配置模型连接。 [Android 应用签名](https://developer.android.com/studio/publish/app-signing)

## Mac

在 Apple 芯片 Mac 上打开测试版 DMG，把罗卡拖到「应用程序」。如果 macOS 阻止打开，可在公证版发布后使用它。 [开发测试构建](https://github.com/Andy115951/rolecard-chat/actions/workflows/verify-previews.yml)
