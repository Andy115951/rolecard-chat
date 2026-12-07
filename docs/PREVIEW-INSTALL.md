# Install a NiceCard Tavern test build

English | [简体中文](PREVIEW-INSTALL.zh-CN.md)

Extract the ZIP before opening the installer. The `.sha256` file identifies the expected installer contents. On a Mac or a machine with `shasum`, open a terminal in the extracted folder and run `shasum -a 256 -c ./*.sha256`. Proceed when the check reports `OK`.

## Android

Transfer the APK to a clean Android device or emulator with Android 8.0 or later. Open it in the device’s file manager and follow the installation prompt.

Each CI run uses a temporary signing key. To move chats from an existing installation, first export and verify a library backup. Use a clean test device or restore the backup after switching installations, then configure the model connection again.

## Mac

Use an Apple silicon Mac. Open the DMG and drag NiceCard Tavern to Applications.

The disk image is a test build. If macOS blocks it, use the project’s notarized release when available.

[Project and build runs](https://github.com/Andy115951/rolecard-chat/actions/workflows/verify-previews.yml)
