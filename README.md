# RoleCard Tavern

English | [简体中文](README.zh-CN.md)

RoleCard Tavern is a local-first character chat app for Android and Apple silicon Macs, inspired by SillyTavern. Start a free chat or bring your own character card, model connection, and conversation history.

## Get the preview

- **Android 8.0 or later.** Install a signed APK from the [release page](https://github.com/Andy115951/rolecard-chat/releases) when a preview is available.
- **Apple silicon Mac.** Look for the macOS DMG in the [preview build artifacts](https://github.com/Andy115951/rolecard-chat/actions/workflows/verify-previews.yml). Read the [installation notes](docs/PREVIEW-INSTALL.md) before installing.

## Start chatting

1. On Android, tap **Choose a model** at the bottom of **Chats**. On Mac, open **Model connection**. Choose a provider and enter your own API key or connect to a compatible local server.
2. Choose **New chat** to chat without a card, or open **Characters** and import a [sample character card](app/src/test/resources/moonlit-archive.json).
3. To resume an existing conversation, choose **Import chats** and select a SillyTavern JSONL file or a compatible ZIP backup.

Chats stay on your device. When you send a message, the app sends the context for that request to the model service you chose. Chat backups omit model connections and credentials.

The [user guide](docs/USER-GUIDE.md) covers group chats, world books, reply versions, story branches, and backup and restore.

## Build from source

Use JDK 21 and Android SDK 36 for `./gradlew :app:assembleDebug`. On Apple silicon macOS, `./gradlew :desktop:runLocal` launches an isolated preview in the background. See the [development plan](docs/DEVELOPMENT.md) for testing and packaging and the [public preview checklist](docs/PUBLIC-PREVIEW-CHECKLIST.md) for release review.

This is a public repository. Use fictional test data and keep real chats, credentials, and signing material out of Git. [Repository rules](AGENTS.md)
