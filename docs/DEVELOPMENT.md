# Development plan

English | [简体中文](DEVELOPMENT.zh-CN.md)

NiceCard Tavern (NCT) is an independent, local-first Android client inspired by SillyTavern. The first release targets people with access to an OpenAI-compatible chat API. A character card is optional.

## Milestone 1 · First conversation

- Start a card-free chat, pick up a recent conversation, or import a card from the Android file picker.
- Create a character with a name, description, and optional openings. Choose an opening if there are several. Open a chat and save an exportable V2 JSON card locally.
- Read Character Card V2 and V3 in JSON and standard PNG metadata. Preserve the original card. Apply character, scenario, example dialogue, solo greetings, and basic keyword-triggered embedded lore to the conversation. V3 cards can use a nickname in speech and prompts. [Character Card V3 specification](https://github.com/kwaroran/character-card-spec-v3/blob/main/SPEC_V3.md)
- When the user needs to connect, offer provider presets with an editable model ID and a user-provided API key. Custom profiles let the user enter an OpenAI-compatible HTTPS endpoint. Send requests directly to the configured endpoint.
- Stream responses and allow stopping or retrying. Persist the conversation on the device so it can be reopened after an app restart.

Use Kotlin and Jetpack Compose for the UI, Room for conversation storage, and Android Keystore to protect the connection profile. Keep import and prompt construction separate from Android UI code. Use fictional, reproducible fixtures in tests.

## Development order

1. Create the Android build and implement card import, greeting selection, and prompt construction.
2. Build the recent-chat, conversation, and connection screens. Verify draft retention, streaming, and retry behavior.
3. Build a debug APK. Verify first chat and restart on Android before preparing a signed public preview.
4. Export the chat’s card and a portable per-chat ZIP. Restore backups as new conversations, leaving the current data intact. The ZIP contains a versioned conversation JSON and an optional PNG or JSON card. Connection profiles and API keys stay on the device.
5. Support regeneration with reply alternatives, and edit a user message by sending it in a separate conversation. Keep the selected reply and alternatives in version 2 of the backup format. Version 1 backups can still be restored.
6. Use Kotlin Multiplatform for the shared engine and Compose Multiplatform for the desktop app. Android and desktop use the same JVM card parser, prompt builder, model client, and ZIP format. The conversation composer is compiled from the same Compose source. Keep data paths, file pickers, and credential storage platform-specific.
7. Verify the first desktop flow on Apple silicon macOS. Evaluate the iOS-specific networking, file and secure storage layers next, then package and test each desktop target independently. Evaluate richer lore rules and additional migration formats.

## Cross-platform preview acceptance

- Search the conversation list for a phrase from an older message. Verify the excerpt, open the matching message, and return to the latest messages. Check that a title still finds its chat and that the archived list searches only archived chats.
- In both a character chat and a free chat, open **More** at compact and large text sizes. Check direct search and character actions, the **Chat settings** and **Import and export** dialogs, and closing each dialog with Back or Escape. Return to the composer and verify its draft. Check that archived chats still offer a separate confirmation for permanent deletion.
- Upgrade the original debug APK in place. Its package ID, signing key, database migrations and Keystore settings must continue to work.
- Open a fictional Android backup on macOS, verify its card and messages, generate a streaming reply and reopen the conversation after restarting.
- Regenerate a reply, switch versions, and edit a message in a new conversation. Preserve earlier replies and the original conversation.
- Edit the latest assistant reply and verify the new text and previous version persist in the same chat. Edit an earlier assistant reply and verify the new branch keeps the edited message and its alternatives. Verify the original transcript and draft, the card and world info in the branch, and that the next user send uses the selected edit. Saving an edit makes no model request.
- Stop a fictional streaming reply after receiving text. Verify that the saved text survives a restart and can be continued as another version of the same response. Verify the original reply and unsent draft remain available, and the continuation instruction does not appear in saved history. Stop before text arrives and verify the user turn can still be retried.
- Choose **Branch from here** on an earlier reply in an archived chat. Preview another saved version, cancel once, then select it and create a branch. Verify the branch ends with that version and keeps the preceding context, original card, roleplay name, and reply alternatives. Check that branching makes no model request, starts with a blank draft, and preserves the original archive status and draft.
- Start a fresh chat from an existing character conversation. Cancel once to verify the source stays open, then choose a different opening and verify the new chat has the same card with fresh history. Reopen the source and verify its messages, reply alternatives, archive status, and draft.
- Create fictional characters with zero, one, and several openings. Back out of opening selection and verify the form keeps its contents. Cancel creation and verify the chat list. Start a chat and verify it uses the selected opening without sending a request, then verify the next request uses the description. Reuse the character from **Characters**. Check the card and chat after V2 JSON export and ZIP restore.
- Edit a fictional JSON card and a dual-format PNG card. Add, edit, and remove alternate openings. Verify the next prompt, the fresh opening, and access to the earlier messages and draft. Reopen another chat with a copy of the card and verify its saved settings. Export the edited card and a backup. Check the PNG artwork, edited openings, lore, and unknown metadata after restoring. [V3 PNG metadata](https://github.com/kwaroran/character-card-spec-v3/blob/main/SPEC_V3.md#pngapng)
- Upgrade a character chat from a version without roleplay names. Set a fictional name, verify it in the next model request and in a fresh opening, and verify the original greeting and draft. Restore a ZIP with the name on the other platform. Clear the field and verify that card placeholders use the default name again.
- Upgrade a character chat with a saved name and draft to Room schema 8. Open **My role** and verify the name and the empty description. Save a fictional description and inspect the next model request and a version 5 ZIP with memory and world info. Verify the role in a branch and a new chat with the same character. Clear both fields and verify the default opening in a fresh chat.
- Apply a fictional reusable role in a free chat. Verify the next model request contains the name and description, and restore the version 6 ZIP with world info and memory. Clear the role and verify later requests keep the conversation history.
- Save a fictional reusable role without applying it to the current chat. Relaunch the app and choose the role for a different card. Check the greeting preview, the saved opening and the next prompt. Open **Characters → Saved roles**, edit the role, and check that a new chat can choose the updated version. Remove it and reopen the earlier chat to verify it keeps its applied name and description.
- Open **Characters** from the conversation list. Verify duplicate card files appear once, different files with the same character name remain listed independently, and cards from archived chats are available. Start with an alternate opening and verify that the source chat stays archived.
- Save a fictional character twice and verify one saved entry appears, above recent cards. Delete its only chat, restart, and open the saved card with an alternate greeting. Remove the saved copy and confirm the new chat can still open and export its card.
- In **Characters**, create a fictional card with several openings and verify the form returns to the library after saving. The conversation list should keep its previous entries. Save a recent character from its menu and verify it moves into the saved cards without opening the source chat. Restart and start a chat with the card created in the library.
- In **Characters**, edit a saved copy of a card with an existing chat. Verify that the updated name and openings are available in the library after restart, that a fresh chat uses the chosen edited opening, and that the source chat retains its card, messages and draft. Export the updated card and restore a library backup containing it. Restore an older backup with the original card alongside the edited version and verify that each can still be opened and exported independently.
- Import fictional JSON and PNG cards together with an identical copy and an invalid file into **Characters**. Verify the picker refreshes and reports additions, duplicates, and failures. Check that no chats were created, canceling the file chooser retains the search, and an invalid file leaves the existing cards available. Export a saved card and a card from a recent chat and compare the files byte for byte with the originals.
- Search **Characters** by a tag on a saved V2 card and a recent V3 card. Check case-insensitive matching, the tag preview, and that both cards remain available under a shared name. Edit the name and compare the original tag values in the exported card.
- Open **Card details** for a fictional V2 card and a V3 card with localized creator notes. Check the description, the notes in the current language, and the fallback for an unavailable language. Close the details and check that the library search is retained. Start a chat from the details and reopen them from **More**. Check that the chat context contains the character description and excludes the creator notes.
- Expand **More character settings** when creating a fictional card and fill in the personality, scenario, and example dialogue. Check that closing and reopening the section retains the inputs. Create a chat, read the fields in **Card details**, then clear one field in **Edit character**. Check the next model request and the exported card.
- Search by conversation title, rename a chat, and reopen it after restarting. Preserve its title in ZIP backups and fill in titles for older free chats with messages.
- Upgrade to Room schema 10 and check that existing chats start unpinned. Pin an older chat and check that it appears above newer chats. Restart, archive it, and move it back. Check that the draft and activity time are preserved, the pin travels with a full-library backup, and an imported single-chat ZIP creates an unpinned copy. Unpin it and verify sorting returns to activity time.
- Search a long fictional conversation. Verify both speakers are searchable, case-insensitive matches show the original text, no results are explained, and selecting an older result reveals the correct message while retaining the draft. Verify **Jump to latest** returns to the newest message and disappears there. Start a reply while reading older messages, then scroll back into history while it generates. Check that arriving text does not take the reader away from the older message.
- In a fictional chat, cancel a message deletion and confirm the original is still present. Delete an older reply with alternatives and an earlier user message, then reopen the chat. Verify the remaining replies, variants, and draft, and check that the next model request and exported backup omit the removed messages.
- Preserve separate local drafts across conversation switches and restart. After sending, retain the sent turn for retries and keep any new text typed during the reply. Keep unsent drafts on the device.
- Paste a long draft and restart the app. Verify that oversized pastes show feedback and preserve the existing draft. Retry a long imported message, confirm the entire latest message reaches the endpoint, and verify history trimming leaves stored messages intact.
- Save fictional conversation memory and reopen the chat with an unsent draft. Verify the draft is still available. Send after the older history has been shortened and inspect the mock endpoint request for the memory. Check that the original messages are still stored. Verify that the memory survives version 4 ZIP export and restore, and that clearing it in a branch leaves the source chat’s memory available.
- Archive and unarchive a chat without altering its messages, card, reply alternatives, or draft. Keep the archive status after restart and on the originating device.
- Delete a fictional archived conversation after confirming. Verify its messages, reply alternatives, draft, and original card copy are removed locally. Canceling preserves the selected chat. Verify active chats, other copies of the card, and exported ZIPs remain available. If file cleanup is interrupted, it should resume at the next launch.
- Verify that both platforms read older backup versions. Keep local data and credentials on each device.
- Open **World info → Copy from chat** and select a fictional world from an archived conversation. Confirm replacement only when the current chat already has a world. Edit an entry in the copy and verify the source book, target messages, and target draft are intact.
- Upgrade Android to Room schema 11 and check that existing chats and saved cards are still available. Back up a free chat, an archived character chat, and an independently saved card in one ZIP. Restore on the other platform and verify the chats, activity times, pin and archive status, reply alternatives, and original saved card bytes. Restore a card-only ZIP, open **Characters** immediately, and import that ZIP again before restarting. Verify the cards are available as soon as the import finishes and identical saved cards are merged. Verify a truncated or invalid saved-card entry leaves both collections intact.
- Export a library containing only a fictional reusable role. Restore it on another device that has a role saved, reopen the library, and import the ZIP again to verify that no role is duplicated. Repeat with a ZIP containing chats and cards. A malformed role entry should leave the target library unchanged.
- Prefer valid V3 metadata in dual-format PNGs and recover a valid V2 copy when V3 metadata is unusable. Skip V3 lore that uses regular expressions or decorators and show the compatibility notice. Preserve the original card bytes during export and restore.
- For V2 and V3 cards with recursive lore enabled, verify that matching lore can activate a chain of entries. Verify each entry appears once in insertion order, secondary keys are respected, and recursion stays off when the card leaves it unspecified.
- Import an embedded SillyTavern lorebook with per-entry scan depth, whole-word and case-sensitive matches, the four secondary keyword modes, and recursion filters. Verify that zero scan depth omits chat text, depth is capped at 12 messages, and the next model request includes the matching entries. Verify that a recursion filter can allow a direct match while excluding a recursive match, or prevent an active entry from triggering others. [SillyTavern’s embedded lorebook mapping](https://github.com/SillyTavern/SillyTavern/blob/release/public/scripts/world-info.js)
- Attach a standalone SillyTavern World Info JSON to a card-free chat and a character chat. Verify that a bad replacement leaves the original attachment intact, matching entries reach the model, and a branch and a version 3 ZIP preserve the attachment. Verify that removal affects only the selected chat. Standalone imports scan four recent messages by default, use per-entry depth, and skip entries that require advanced modes such as regex, timed activation, or groups. Standalone books are scanned independently of embedded lore. [SillyTavern’s World Info export](https://github.com/SillyTavern/SillyTavern/blob/release/public/scripts/world-info.js)
- Add a world info entry in a free chat. Import another book, search for a legacy entry, and edit its keywords, content, and enabled state. Check the next request for matched content and preserve secondary keywords, advanced rules, and the matching original character-book entry in JSON. Export and reopen the edited file. Verify that deleting an entry in a branch leaves the source book intact.
- Import a fictional SillyTavern one-on-one JSONL transcript from the home screen or with the current character card. Verify the selected reply, alternatives, filename title, original conversation, and request context for the next turn. [SillyTavern export implementation](https://github.com/SillyTavern/SillyTavern/blob/release/src/endpoints/chats.js)
- Export a fictional chat as Markdown. Compare the title, speaker labels, emoji, message order and chosen reply with the open chat. In a Markdown reader, verify that each speaker label and turn still renders after an unfinished code fence.
- Export a fictional chat as SillyTavern JSONL. Verify multiline text, non-ASCII text, message order, the active reply, and its alternatives. Confirm that canceling the save leaves the chat and draft available, and that the exported JSONL contains only the transcript and speaker names.
- Test the model connection with a fixed prompt. Check that the response contains visible text and finishes. Reject streams that close without a completion signal or report an interruption such as an abort or a provider error. In a chat, retry after an interruption and verify the sent turn appears only once and the next draft survives. Preserve the current draft, chat history, and stored connection settings during a connection test. [DeepSeek finish reasons](https://api-docs.deepseek.com/api/create-chat-completion/) · [OpenRouter streaming errors](https://learn.openrouter.ai/courses/first-request/stream-it)
- Find models for a fictional HTTPS connection with an empty model field. Verify the request uses the matching service’s models path and exact-address credentials. Select an ID and verify it only fills the form. Verify manual entry is still available if the list request fails.
- Upgrade a stored single connection, save a second address, and switch back with a blank key. Reopen the app and verify that both encrypted profiles remain available and that key reuse matches the exact HTTPS address.
- Save a second model ID at the same exact address with the key blank. In a chat with an unsent draft, select the first model for that chat. Verify selection makes no model request, the next send uses the selected model and shared key, and the second model remains the app default after restart. Replace that address's key and verify other addresses keep their separate keys.
- Remove a fictional saved model from model settings. Verify cancellation and the new default after removing the active model. Verify the remaining models at that address can still use the saved key, the last removal deletes the key, and chats and drafts remain available after restart.
- Upgrade to Room schema 9 and verify that existing chats follow the saved default. Assign a model from another address to one chat, reopen both chats, and inspect their next request URLs and model IDs. Check that a branch uses the same selection and a restored ZIP follows the receiver’s default. Remove a selected model and verify that sending retains the draft until a replacement is selected.
- Simulate a failed reply on a per-chat model and open **Fix model connection**. Verify the address and model are prefilled and the API key field is empty. Save a replacement for this chat and check the existing default, the next unsent draft, and the saved user message. Saving makes no model request. Retry and verify that the replacement connection receives the request and the user message is saved once.
- Upgrade to Room schema 12 and verify existing chats start with model defaults. Set one or both generation options and inspect the next request for the selected endpoint. Fields left blank should be absent from the request. Check the originating chat and draft after clearing the options in a branch and restoring a ZIP. Verify that a length-limited response with text is saved, and that a response with only reasoning and a length finish shows a way back to the settings.
- Display common Markdown in completed replies and keep the original turn text for storage, export, and full-message copying. Verify selection and code copying on a narrow screen. Use the CommonMark parser and render local text nodes. [CommonMark parser](https://github.com/commonmark/commonmark-java)

## Acceptance for an internal APK

- From a clean install, open a card-free chat, connect a test model, and see a streaming reply.
- Import a fictional V2 card and send a message in the character conversation.
- Verify that the outgoing messages contain relevant character fields and matching lore, and omit unmatched lore.
- Reject invalid cards clearly. A connection failure should leave the draft or the sent turn available to retry.
- After restarting the app, open the saved conversation and continue without reimporting the card.
- Check the compact layout and keyboard behavior with English and Simplified Chinese strings.

## Continuous build checks

The preview workflow runs for pull requests to `main`, changes pushed to `main`, and manual runs. The Android job builds and tests the debug and release variants, signs the preview APK with a temporary key, and verifies its signature and SHA-256 checksum. The Mac job runs desktop tests, builds the Apple silicon DMG, and verifies the disk image, app signature, and executable architecture. These checks run without release credentials and publish no downloads. [Verify previews workflow](../.github/workflows/verify-previews.yml)

## Package a preview

Set the preview version and build number in `gradle.properties`. Increase `niceCardBuild` for each published update. Android uses it for `versionCode` and the Mac installer uses `1.0.<build>` to satisfy the packager's positive major-version requirement.

### Android APK

Use JDK 21 and Android SDK 36 with Build Tools 36.0.0. Set `ANDROID_HOME` to the SDK directory, or set `ANDROID_BUILD_TOOLS` to use a different Build Tools directory.

```sh
bash scripts/package-android-preview.sh "$ANDROID_RELEASE_KEYSTORE" "$ANDROID_RELEASE_KEY_ALIAS"
```

Provide the release keystore path and alias. The script runs release tests, builds the APK, prompts for the signing passwords, verifies the signature and writes the APK and its SHA-256 checksum to `.local/builds`. For release automation, supply `NICECARD_ANDROID_KEYSTORE_PASSWORD` and `NICECARD_ANDROID_KEY_PASSWORD` through the CI secret store. Keep the release keystore outside Git and reuse its signing identity for compatible upgrades. [Android app signing](https://developer.android.com/studio/publish/app-signing) · [apksigner](https://developer.android.com/tools/apksigner)

The release APK uses the same application ID as the debug APK. Different signing keys require separate installations. Install the first release on a clean test device or emulator. To move a debug chat, export its ZIP and verify the file before switching installations. Set up model connections again after the move.

### Apple silicon Mac

Use a full ARM64 JDK 21 on an Apple silicon Mac.

```sh
./gradlew :desktop:test :desktop:packageDmg
hdiutil verify desktop/build/compose/binaries/main/dmg/*.dmg
```

This produces a local test disk image. Before distributing a Mac build for download, use a Developer ID certificate and notarize the distribution. Generate the SHA-256 checksum of the finalized DMG after signing and notarizing, and test installation on a Mac that has never run the app. [Compose native distributions](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html) · [Apple distribution guide](https://developer.apple.com/documentation/xcode/packaging-mac-software-for-distribution)

Keep private examples, raw feedback, and records in the ignored `.local/` directory or outside the repository. Keep credentials and release signing material in secret storage. Results recorded here use fictional data.
