# Prepare an Android preview release

English | [简体中文](ANDROID-PREVIEW-RELEASE.zh-CN.md)

Use the **Prepare Android preview release** workflow from the default branch. It tests and builds an unsigned, non-debuggable APK before accessing the signing credentials. It signs the APK, verifies the certificate and checksum, and attaches the APK and installation notes to a draft prerelease. Review the draft and its assets before publishing it on GitHub Releases.

## Configure signing

Use the same protected PKCS#12 keystore and key alias for each public Android preview. Keep a recoverable copy of the keystore and passwords in the maintainer’s secure storage. Configure the following values in the repository’s Actions settings. [Android app signing](https://developer.android.com/studio/publish/app-signing) · [GitHub Actions secrets](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets)

| Setting | Value |
| --- | --- |
| Secret `NICECARD_ANDROID_PREVIEW_KEYSTORE_BASE64` | Base64-encoded PKCS#12 keystore |
| Secret `NICECARD_ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| Secret `NICECARD_ANDROID_KEY_PASSWORD` | Key password, which may match the keystore password |
| Variable `NICECARD_ANDROID_PREVIEW_KEY_ALIAS` | Signing key alias |
| Variable `NICECARD_ANDROID_PREVIEW_CERT_SHA256` | The alias’s 64-digit SHA-256 certificate fingerprint. Colons and uppercase letters are accepted. |

You can read the public certificate fingerprint with `keytool -list -v -keystore path/to/preview.p12 -alias preview`. Use your keystore path and alias. The workflow rejects a different signer before producing release assets.

## Prepare a draft

1. Set the next `niceCardVersion` and increase `niceCardBuild` in `gradle.properties`. Both values must advance for each new public preview.
2. Run **Prepare Android preview release** from the default branch. The tag follows the APK version, for example `v0.1.30-preview`. The workflow stops if the tag or release already exists.
3. Open the draft prerelease. Check its target commit and the APK, SHA-256 file and two installation guides. Add the release notes. Publish the draft after it is ready to share. [Managing GitHub releases](https://docs.github.com/en/repositories/releasing-projects-on-github/managing-releases-in-a-repository)

Use **Verify previews** for short-lived CI test downloads. Its Android fixtures use a temporary signing identity. The Apple silicon Mac development preview continues to use that build workflow. [Installation notes](PREVIEW-INSTALL.md)
