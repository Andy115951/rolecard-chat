# NiceCard Tavern

English | [简体中文](README.zh-CN.md)

NiceCard Tavern (好人卡) is an independent Android roleplay chat app inspired by SillyTavern. The project aims to bring SillyTavern V2 character cards to your phone, with a short setup flow and local chat history.

**Status:** Planning. An installable APK is the first milestone.

## First milestone

- Import a Character Card V2 file in PNG or JSON format, with its greetings and basic keyword-triggered lore.
- Connect to an OpenAI-compatible chat endpoint with a user-provided API key.
- Stream a reply, save the conversation locally, and reopen it after restarting the app.

The planned Android stack is Kotlin, Jetpack Compose, and Room. The first distribution artifact is an Android test APK.

## Repository and local data

This is a public repository. Source, documentation, and fictional test fixtures belong here. Keep real cards, chat history, backups, and private notes in an ignored `.local/` directory or outside the checkout. Keep credentials and Android signing material in local secret storage or a CI secret store. See [repository instructions](AGENTS.md).
