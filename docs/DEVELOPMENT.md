# Development plan

English | [简体中文](DEVELOPMENT.zh-CN.md)

RoleCard Tavern is an independent, local-first Android client inspired by SillyTavern. The first release targets people with access to an OpenAI-compatible chat API. A character card is optional.

## Milestone 1 · First conversation

- Start a card-free chat, pick up a recent conversation, or import a card from the Android file picker.
- Create a character with a name, description, and optional openings. Choose an opening if there are several. Open a chat and save an exportable V2 JSON card locally.
- Read Character Card V1, V2, and V3 in JSON and standard PNG metadata, plus legacy Pygmalion JSON. Preserve the original card. Apply character, scenario, example dialogue, solo greetings, and basic keyword-triggered embedded lore to the conversation. V3 cards can use a nickname in speech and prompts. [Character Card V3 specification](https://github.com/kwaroran/character-card-spec-v3/blob/main/SPEC_V3.md)
- When the user needs to connect, offer provider presets with an editable model ID and a user-provided API key. Custom profiles let the user enter an OpenAI-compatible HTTPS endpoint. Send requests directly to the configured endpoint.
- Stream responses and allow stopping or retrying. Persist the conversation on the device so it can be reopened after an app restart.

Use Kotlin and Jetpack Compose for the UI, Room for conversation storage, and Android Keystore to protect the connection profile. Keep import and prompt construction separate from Android UI code. Use fictional, reproducible fixtures in tests.

## Development order

1. Create the Android build and implement card import, greeting selection, and prompt construction.
2. Build the recent-chat, conversation, and connection screens. Verify draft retention, streaming, and retry behavior.
3. Build a debug APK. Verify first chat and restart on Android before preparing a signed public preview.
4. Export the chat’s card and a portable per-chat ZIP. Restore backups as new conversations, leaving the current data intact. The ZIP contains a versioned conversation JSON and an optional PNG, JSON, or CHARX card. Connection profiles and API keys stay on the device.
5. Support regeneration with reply alternatives, and edit a user message by sending it in a separate conversation. Keep the selected reply and alternatives in version 2 of the backup format. Version 1 backups can still be restored.
6. Use Kotlin Multiplatform for the shared engine and Compose Multiplatform for the desktop app. Android and desktop use the same JVM card parser, prompt builder, model client, and ZIP format. The conversation composer is compiled from the same Compose source. Keep data paths, file pickers, and credential storage platform-specific.
7. Verify the first desktop flow on Apple silicon macOS. Evaluate the iOS-specific networking, file and secure storage layers next, then package and test each desktop target independently. Evaluate richer lore rules and additional migration formats.

## Motion and interaction responsiveness

Include motion and responsiveness in feature work on Android and macOS. Review the main flows together before each preview so transitions and feedback feel consistent across the app.

- Use short, consistent transitions for navigation, dialogs, and changes in state. Give taps and clicks immediate feedback. Use visual effects to clarify what changed, and make them simpler when they cause dropped frames. Respect platform motion preferences where available and keep essential feedback visible with animations disabled.
- Keep typing, scrolling, searching, and switching chats responsive while replies stream or files are processed. Run expensive work off the UI thread, batch streamed updates when needed, and avoid redrawing the whole conversation for each chunk. Keep message positions and the draft stable while content updates.
- Verify keyboard and focus behavior when opening or dismissing dialogs, returning to a chat, and resizing or rotating the app. Keep the primary action reachable on compact screens and at larger text sizes. Starting a local preview or running a background task should leave the current app in focus.

The home, chat, and initial connection screens use a short entrance translation. The connection, import, chat menu, and request preview dialogs use a smaller entrance translation. Dismissal immediately restores interaction with the previous screen. The Android animator scale controls whether the app draws the transition. macOS reads Reduce Motion on launch and whenever the window regains focus. Check that both settings remove the app’s entrance motion.

For preview acceptance, use the same fictional long chat with Markdown, images, and a streaming reply on a modest Android device or emulator and on macOS. Scroll both near and away from the latest message, type while the reply streams, then stop it, switch chats, and return to the draft. Repeat the main transitions with reduced motion or animations disabled. If an interaction stutters or responds late, record the platform and steps, capture frame timings or a UI-thread trace, and compare the same flow after the fix.

## Mobile chat review

Check light and dark chats, a 320 dp screen with 200% text, and a group with consecutive speakers. Verify that tapping a player bubble exposes the message menu, long pressing selects text, and search and context exclusions stay visible. Switching saved versions or testing world books must make zero model requests.

Check that the settings sheet reflects the active chat. Open a book, filter entries, run a trial, edit a result and return. Preserve the draft and list position, and ask before discarding unsaved edits. Capture the Android screens and a complete macOS preview window using fictional data when reviewing shared UI changes.

## Android home and character library review

- Use fictional data to check an empty list, a free chat, an illustrated chat, pins, drafts, and archived chats. A featured ID must never appear again in the list. A missing image must allow opening the chat. Disable message previews and the story cover, then restart and verify both choices.
- Search, filter and scroll in each tab, switch tabs and return from a chat. Canceling a filter change preserves the results. Applying it preserves the search text. Check long-press chat actions, card details, resume, new chat, imports and card management.
- Check light and dark themes, 320 dp width at 200% font size, landscape and the open keyboard. Scroll a long list and check thumbnail loading and bounded preview reads near the viewport. After changing shared card actions, also check the Mac library entry point and chat window.

## First chat and imported chat acceptance

Use a clean Android installation and a fresh macOS preview profile with a fictional connection and chat data. For a card-free first chat, count taps or clicks and interrupting dialogs from opening the app to sending the first message. Then regenerate, switch between two reply versions, and select another saved model. On macOS, first-time setup stays in the main chat window. Check that the local address and model ID are editable, that going back or cancelling preserves the draft, and that Save and send resumes the first message. Record the counts for each stage separately and check that world books and prompt controls are discoverable from the chat menu.

Repeat with a single card, a standalone group JSONL, and a chat backup. Confirm which assets appear in each import preview, send a reply after opening the chat, and repeat with a group whose matched cards exceed the settings limit. Verify that the preview offers a smaller speaker list and that the transcript can still be opened. Compare the four menu groups on Android and macOS and record any platform-specific differences.

## Chatbox ZIP acceptance

Use fictional chats and an isolated Chatbox profile. Import a V2 and a V3 backup into RoleCard, export to V2 ZIP and open each file with the Chatbox importer. Compare the active text, roles, titles, pinned and archived status. Check a single chat and a filtered selection. Confirm that an unrelated chat, connection data and drafts stay out of both archives.

In RoleCard, add a JPEG, reply versions, an alternate opening and a message excluded from context. Verify the image bytes, parent of each branch, active reply and opening history. Repeat with versions turned off and excluded messages turned on. Check each manifest size and SHA-256 against the uncompressed entry.

On an isolated Android emulator, reclaim the background app process while the system save picker is open. Finish saving. Verify the ZIP opens and contains exactly the selected chats and options. Repeat after cancelling the picker and starting a different export.

## Cross-platform preview acceptance

Find feature-specific regression scenarios in the [preview acceptance archive](PREVIEW-ACCEPTANCE-ARCHIVE.md).

## Acceptance for an internal APK

- From a clean install, open a card-free chat, connect a test model, and see a streaming reply.
- Import a fictional V2 card and send a message in the character conversation.
- Verify that the outgoing messages contain relevant character fields and matching lore, and omit unmatched lore.
- Reject invalid cards clearly. A connection failure should leave the draft or the sent turn available to retry.
- After restarting the app, open the saved conversation and continue without reimporting the card.
- Check the compact layout and keyboard behavior with English and Simplified Chinese strings.

### Compare Android streaming responsiveness

Use two copies of the same fictional chat with Markdown and attached images. Feed the same text at the same cadence from a local model fixture. Include a long paragraph without a hard line break, then a short new line and a normal completion. Start the comparison at the same part of the stream for both builds.

Run `adb shell dumpsys gfxinfo app.nicecard.tavern reset`, then repeat the same scroll and draft input with the same Android display and animation settings. Capture `adb shell dumpsys gfxinfo app.nicecard.tavern framestats`. Record the measurement window, total frames, janky frames, and the 95th and 99th percentile durations. Verify the saved reply and draft, and check how the conversation resumes after switching chats.

## Continuous build checks

The preview workflow runs for pull requests to `main`, changes pushed to `main`, and manual runs. The Android job builds and tests the debug and release variants, signs the preview APK with a temporary key, and verifies its signature and SHA-256 checksum. The Mac job runs desktop tests, builds the Apple silicon DMG, and verifies the disk image, app signature, and executable architecture. These checks run without release credentials. Successful runs on the main branch or started manually attach separate Android and Mac test downloads, each with the installer, SHA-256 checksum, and installation notes. Pull requests run the checks. Test downloads expire after 14 days. [Verify previews workflow](../.github/workflows/verify-previews.yml)

## Package a preview

Set the preview version and build number in `gradle.properties`. Increase `niceCardBuild` for each published update. Android uses it for `versionCode` and the Mac installer uses `1.0.<build>` to satisfy the packager's positive major-version requirement.

### Android APK

Use JDK 21 and Android SDK 36 with Build Tools 36.0.0. Set `ANDROID_HOME` to the SDK directory, or set `ANDROID_BUILD_TOOLS` to use a different Build Tools directory.

```sh
bash scripts/package-android-preview.sh "$ANDROID_RELEASE_KEYSTORE" "$ANDROID_RELEASE_KEY_ALIAS"
```

Provide the release keystore path and alias. The script runs release tests, builds the APK, prompts for the signing passwords, verifies the signature and writes the APK and its SHA-256 checksum to `.local/builds`. For release automation, supply `NICECARD_ANDROID_KEYSTORE_PASSWORD` and `NICECARD_ANDROID_KEY_PASSWORD` through the CI secret store. Keep the release keystore outside Git and reuse its signing identity for compatible upgrades. [Android app signing](https://developer.android.com/studio/publish/app-signing) · [apksigner](https://developer.android.com/tools/apksigner)

The draft release workflow compares the candidate APK with the last published Android preview before attaching the release assets. To repeat the check locally, run `bash scripts/verify-android-preview-upgrade.sh previous.apk candidate.apk`. Both must have the same verified signer and the candidate must have a higher `versionCode`. If another preview has been published since preparing the draft, compare against that APK before publishing. [Android app versioning](https://developer.android.com/studio/publish/versioning)

The release APK uses the same application ID as the debug APK. Different signing keys require separate installations. Install the first release on a clean test device or emulator. To move a debug chat, export its ZIP and verify the file before switching installations. Set up model connections again after the move.

### Apple silicon Mac

Use a full ARM64 JDK 21 such as Temurin on an Apple silicon Mac. Set `JAVA_HOME` to that JDK when running the script.

```sh
bash scripts/package-macos-preview.sh
```

The script runs desktop tests, builds the DMG, and mounts it read-only to check the app’s bundle ID, version, signature, and ARM64 launcher and Java runtime. It prints the paths to the verified DMG and SHA-256 checksum under `.local/builds`. Before distributing a Mac build for download, use a Developer ID certificate and notarize the distribution. Generate the SHA-256 checksum of the finalized DMG after signing and notarizing, and test installation on a Mac that has never run the app. [Compose native distributions](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html) · [Apple distribution guide](https://developer.apple.com/documentation/xcode/packaging-mac-software-for-distribution)

Keep private examples, raw feedback, and records in the ignored `.local/` directory or outside the repository. Keep credentials and release signing material in secret storage. Results recorded here use fictional data.
