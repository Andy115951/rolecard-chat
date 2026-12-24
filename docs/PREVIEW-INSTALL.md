# Install a RoleCard Tavern preview

English | [简体中文](PREVIEW-INSTALL.zh-CN.md)

Sign in to GitHub and open a recent [successful main build](https://github.com/Andy115951/rolecard-chat/actions/workflows/verify-previews.yml?query=branch%3Amain+event%3Apush+is%3Asuccess). In **Artifacts**, choose the ZIP starting with `rolecard-android-test-` or `rolecard-macos-arm64-test-`. Test files expire after 14 days. If a download has expired, check for a newer successful build. [GitHub download instructions](https://docs.github.com/en/actions/managing-workflow-runs-and-deployments/managing-workflow-runs/downloading-workflow-artifacts)

Extract the ZIP. Keep the installer and its `.sha256` file together. On a computer with `shasum`, verify the download from that folder with `shasum -a 256 -c ./*.sha256`. Look for `OK`.

## Android

On Android 8.0 or later, open the extracted APK and follow the installation prompt.

**Already using RoleCard Tavern?** Each test build uses a temporary signing key. Android cannot install it over a build signed with a different key. Uninstalling deletes local chats and settings. Keep your current app until you have exported a full library backup and verified that it can be restored. After switching builds, restore the backup and set up your model connection again. [Android app signing](https://developer.android.com/studio/publish/app-signing)

## Mac

On an Apple silicon Mac, open the DMG and drag RoleCard Tavern to Applications. The test build is not notarized. If macOS blocks it, wait for a notarized installer.
