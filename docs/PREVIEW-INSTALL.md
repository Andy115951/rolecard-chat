# Install a RoleCard Tavern preview

English | [简体中文](PREVIEW-INSTALL.zh-CN.md)

If you downloaded a ZIP from a build run, extract it first. Keep the installer and its `.sha256` file together. On a computer with `shasum`, verify the download from that folder with `shasum -a 256 -c ./*.sha256`. Look for `OK`.

## Android

On Android 8.0 or later, download the release APK, open it from your downloads, and follow the system installation prompt. [Android preview releases](https://github.com/Andy115951/rolecard-chat/releases)

Updates signed with the public preview key can be installed over an existing public preview while keeping local chats and settings. CI test APKs use temporary signing keys. When switching from a differently signed build, export and verify a library backup first. Android requires uninstalling the old build in that case, which removes its local data. Restore the backup and set up your model connection again after installing the preview. [Android app signing](https://developer.android.com/studio/publish/app-signing)

## Mac

On an Apple silicon Mac, open the test DMG and drag RoleCard Tavern to Applications. If macOS blocks the test build, use a notarized installer when one is available. [Development test builds](https://github.com/Andy115951/rolecard-chat/actions/workflows/verify-previews.yml)
