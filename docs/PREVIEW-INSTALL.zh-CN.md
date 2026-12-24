# 安装罗卡预览版

[English](PREVIEW-INSTALL.md) | 简体中文

登录 GitHub，打开最近一次[检查通过的主分支构建](https://github.com/Andy115951/rolecard-chat/actions/workflows/verify-previews.yml?query=branch%3Amain+event%3Apush+is%3Asuccess)。在 **Artifacts** 区域选择名称以 `rolecard-android-test-` 或 `rolecard-macos-arm64-test-` 开头的 ZIP。测试文件保留 14 天。若下载已过期，请查看是否有更新的成功构建。[GitHub 下载说明](https://docs.github.com/zh/actions/managing-workflow-runs-and-deployments/managing-workflow-runs/downloading-workflow-artifacts)

解压 ZIP。把安装包和 `.sha256` 校验文件放在同一个目录，在装有 `shasum` 的电脑上进入该目录，运行 `shasum -a 256 -c ./*.sha256`。看到 `OK` 表示文件校验通过。

## Android

在 Android 8.0 或更新版本上打开解压出的 APK，按系统提示安装。

**如果已安装罗卡，请先保护聊天记录。** 每次测试构建都使用临时签名，Android 无法直接覆盖安装不同签名的版本。卸载会删除本机会话和设置。请保留现有应用，先导出整库备份并确认可以恢复，再考虑换装。换装后可恢复备份，再配置模型连接。[Android 应用签名](https://developer.android.com/studio/publish/app-signing)

## Mac

在 Apple 芯片 Mac 上打开 DMG，把罗卡拖到「应用程序」。测试版未经公证，如果 macOS 阻止打开，请等待公证版。
