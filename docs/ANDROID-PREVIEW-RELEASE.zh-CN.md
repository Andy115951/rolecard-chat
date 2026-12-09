# 准备 Android 预览版发布

[English](ANDROID-PREVIEW-RELEASE.md) | 简体中文

在默认分支运行 **Prepare Android preview release**。工作流会先测试并构建可分发的非调试 APK，再读取签名凭据。签名后会核验签名证书与文件校验值，并把 APK 和安装说明附到预发布草稿。检查草稿和附件后，可以在 GitHub Releases 发布。

## 配置签名

每次公开 Android 预览都使用同一份受保护的 PKCS#12 密钥库及同一个签名别名。请在维护者的安全存储中保存可恢复的密钥库和密码。到仓库的 Actions 设置中配置以下值。 [Android 应用签名](https://developer.android.com/studio/publish/app-signing) · [GitHub Actions 密钥](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets)

| 设置 | 值 |
| --- | --- |
| 密钥 `NICECARD_ANDROID_PREVIEW_KEYSTORE_BASE64` | 以 Base64 编码的 PKCS#12 密钥库 |
| 密钥 `NICECARD_ANDROID_KEYSTORE_PASSWORD` | 密钥库密码 |
| 密钥 `NICECARD_ANDROID_KEY_PASSWORD` | 签名密钥密码，可以和密钥库密码相同 |
| 变量 `NICECARD_ANDROID_PREVIEW_KEY_ALIAS` | 签名密钥别名 |
| 变量 `NICECARD_ANDROID_PREVIEW_CERT_SHA256` | 该别名对应证书的 64 位十六进制 SHA-256 指纹，支持冒号和大写字母 |

可用 `keytool -list -v -keystore path/to/preview.p12 -alias preview` 查看公开证书指纹，请替换成自己的密钥库路径和别名。证书指纹不符时，工作流会在生成可发布附件前停止。

## 准备草稿

1. 在 `gradle.properties` 设置下一版的 `niceCardVersion`，并提高 `niceCardBuild`。每次公开预览都更新这两个值。
2. 在默认分支运行 **Prepare Android preview release**。标签取自 APK 版本，例如 `v0.1.30-preview`。已有同名标签或发布时运行会停止。
3. 打开预发布草稿，查看目标提交、APK、SHA-256 校验文件和中英文安装说明。填写更新记录，准备好后发布草稿。 [GitHub 发布管理](https://docs.github.com/en/repositories/releasing-projects-on-github/managing-releases-in-a-repository)

短期测试包仍通过 **Verify previews** 提供，其中的 Android 版本使用临时签名。Apple 芯片 Mac 开发预览继续沿用该构建流程。 [安装说明](PREVIEW-INSTALL.zh-CN.md)
