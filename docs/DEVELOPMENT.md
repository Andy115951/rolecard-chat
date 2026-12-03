# Development plan

English | [简体中文](DEVELOPMENT.zh-CN.md)

NiceCard Tavern (NCT) is an independent, local-first Android client inspired by SillyTavern. The first release targets people with access to an OpenAI-compatible chat API. A character card is optional.

## Milestone 1 · First conversation

- Start a card-free chat, pick up a recent conversation, or import a card from the Android file picker.
- Read Character Card V2 in JSON and standard PNG metadata. Preserve the original card. Apply character, scenario, example dialogue, greetings, and basic keyword-triggered embedded lore to the conversation. More elaborate SillyTavern rules can produce different results.
- When the user needs to connect, offer provider presets with an editable model ID and a user-provided API key. Custom profiles let the user enter an OpenAI-compatible HTTPS endpoint. Send requests directly to the configured endpoint.
- Stream responses and allow stopping or retrying. Persist the conversation on the device so it can be reopened after an app restart.

Use Kotlin and Jetpack Compose for the UI, Room for conversation storage, and Android Keystore to protect the connection profile. Keep import and prompt construction separate from Android UI code. Use fictional, reproducible fixtures in tests.

## Development order

1. Create the Android build and implement card import, greeting selection, and prompt construction.
2. Build the recent-chat, conversation, and connection screens. Verify draft retention, streaming, and retry behavior.
3. Build a debug APK. Verify first chat and restart on Android before preparing a signed public preview.
4. Export the original card and a portable per-chat ZIP. Restore backups as new conversations, leaving the current data intact. The ZIP contains a versioned conversation JSON and an optional original PNG or JSON card. Connection profiles and API keys stay on the device.
5. Extend everyday chat controls and evaluate richer lore rules and additional migration formats.

## Acceptance for an internal APK

- From a clean install, open a card-free chat, connect a test model, and see a streaming reply.
- Import a fictional V2 card and send a message in the character conversation.
- Verify that the outgoing messages contain relevant character fields and matching lore, and omit unmatched lore.
- Reject invalid cards clearly. A connection failure should leave the draft or the sent turn available to retry.
- After restarting the app, open the saved conversation and continue without reimporting the card.
- Check the compact layout and keyboard behavior with English and Simplified Chinese strings.

Keep private examples, raw feedback, and records in the ignored `.local/` directory or outside the repository. Keep credentials and release signing material in secret storage. Results recorded here use fictional data.
