# 安装好人卡测试版

[English](PREVIEW-INSTALL.md) | 简体中文

先解压 ZIP，再打开安装包。`.sha256` 文件用于校验安装包。在 Mac 或装有 `shasum` 的电脑上，可在解压后的目录打开终端，运行 `shasum -a 256 -c ./*.sha256`。看到 `OK` 即可继续。

## Android

把 APK 传到一台干净的 Android 8.0 或更新版本设备或模拟器，在文件管理器里打开，并按系统提示安装。

每次 CI 构建会使用临时签名密钥。如果要迁移已有安装里的会话，请先导出并验证整库备份。可以新用一台测试设备，也可以在换装后恢复备份，再配置模型连接。

## Mac

使用搭载 Apple 芯片的 Mac。打开 DMG，把好人卡拖到「应用程序」。

这个磁盘镜像用于测试。如果 macOS 阻止打开，请使用项目后续提供的公证版。

[项目构建记录](https://github.com/Andy115951/rolecard-chat/actions/workflows/verify-previews.yml)
