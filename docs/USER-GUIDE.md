# RoleCard Tavern user guide

English | [简体中文](USER-GUIDE.zh-CN.md) | [Project overview](../README.md)

RoleCard Tavern (罗卡) is an independent roleplay chat app for Android and Apple silicon Macs, inspired by SillyTavern. It brings character cards into a short setup flow with local chat history. You can also start a chat without a card.

**Status** · Development previews for Android and Apple silicon Macs.

[Development plan](DEVELOPMENT.md)

## Download a test build

Public, signed Android preview APKs are listed on the release page when published. Install the APK from your downloads on Android 8.0 or later. [Android preview releases](https://github.com/Andy115951/rolecard-chat/releases)

Sign in to GitHub, open a successful main-branch or manually triggered **Verify previews** run, and download the Android or Mac ZIP under **Artifacts**. Extract the installer and read the included installation notes. Artifacts are kept for 14 days. [Verify previews runs](https://github.com/Andy115951/rolecard-chat/actions/workflows/verify-previews.yml) · [Installation notes](PREVIEW-INSTALL.md)

## Check the installed version

Open **More chat actions** (⋯) at the top of the chat list and choose **About RoleCard Tavern**. The same menu is available on Android even when the list is empty.

The menu shows the version with the build number in parentheses. On Android the build number is `versionCode`. **Copy version info** copies only the app name, platform, version, and build number.

## Android home and character library

- **Chats**. Tap **Default model** at the bottom left to select or manage a connection. Tap **New chat** at the bottom right to start without a character, or use the arrow for more opening options. **Import chats → Choose files** accepts Chatbox, SillyTavern and RoleCard backups.
- **Continue chat**. When the last chat you opened has artwork, tap its cover to resume. The chat appears only once. The regular list takes over during search, with filters, in short landscape windows, or when a cover would displace a pinned chat. In **⋯ → Chat list display**, switch off **Story cover** and **Show message previews** independently.
- **Find and organize**. Tap the magnifying glass to search. Use **Filters** for search scope, groups, archives, drafts or reading progress. Tap **Apply** to update the list or go back to discard filter changes. Touch and hold a cover or chat row to rename, pin, move to a group or archive.
- **Characters**. Tap a portrait to read the card, then choose **Start chat**. The **⋯** beside a name offers **Resume**, **Chat history** and **Set up new chat**. In **Manage card**, edit a saved card, set its portrait, update embedded world info or export the card. Search by name or tag and filter by one-on-one chat history, favorites or specific tags.
- **Add a character**. Tap **Import cards** at the top or **New character** at the bottom. Scroll below the unfiltered gallery to resume a recent one-on-one or group chat, manage saved roles or start a group chat.

## First milestone

- Import V1, V2, and V3 character cards in PNG or JSON, older Pygmalion JSON cards, and V3 CHARX files, with solo greetings and keyword-triggered lore. Embedded SillyTavern lore can use per-entry scan depth, whole-word and case-sensitive matches, secondary keyword rules, and recursion filters.
- Connect to an OpenAI-compatible chat endpoint with a user-provided API key.
- Stream a reply, save the conversation locally, and reopen it after restarting the app.

Android uses Kotlin, Jetpack Compose, and Room. The Mac preview uses Compose Multiplatform and shares the chat engine with Android.

## Build the debug APK

Use JDK 21 and Android SDK Platform 36. Run `./gradlew :app:assembleDebug :app:testDebugUnitTest` from the checkout. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

Start a chat directly or try the [fictional V2 card](../app/src/test/resources/moonlit-archive.json). Choose DeepSeek, OpenAI, Claude (Anthropic), Gemini (Google), OpenRouter, or SiliconFlow to prefill the endpoint and model. Bring your own API key, or select Custom to enter an OpenAI-compatible HTTPS endpoint.

To choose a model, generation preset or world books before starting without a character card, open **New chat options → Set up free chat**. You can try a line in **Test world books** before choosing **Start chat**. These choices apply to the new conversation. Use **New chat** to open immediately with your defaults.

Choose **New chat options → New group chat** on the home screen to add two or more cards from your library or recent character chats. Choose **Speaking order** to review all selected characters and move them up or down. The first character replies by default, and the order is saved for group rounds. To begin with a saved opening, select **Choose an opening** and preview a greeting from any selected character, including V3 group-only greetings. The preview uses the saved default player role and the current group. Select **I’ll write the first message** or start the group directly to begin with an empty chat. The opening is saved with its speaker and travels with chat backups. When you’re ready, send your first message or use **Send options → Let several characters reply**. [Character Card V3 group-only greetings](https://github.com/kwaroran/character-card-spec-v3/blob/main/SPEC_V3.md#group_only_greetings)

In the group picker, choose **Import cards** to add files or **Create character** to save a new card from the editor. Both actions return to the group picker with the characters and chat settings you already chose.

Before starting the group, open **Chat settings** to choose a saved model, generation preset, and any world books for its first request. Starting the group directly uses the app defaults.

For your first connection with a built-in provider, pick it from the provider list, enter your API key, and save. If you need a key, **Get an API key** opens the provider’s official page in your browser. Return to the app and paste the key. Use **Back** to return to the provider list. If you already wrote a message, choose **Save and send** to save the connection and send that draft. Open **Model options** to edit the suggested model, discover other models, or adjust streaming. You can test the connection from the main form. Changing an editable server address clears a key entered for the previous address.

When connection setup opens from a draft or a failed reply, choose **Save only** to apply the connection and return to the chat. Your saved messages and draft are ready when you want to send or retry.

To use a model running on the same device, start a compatible local server and choose **Model connection → Local server**. The default is Ollama at `http://127.0.0.1:11434/v1`. For LM Studio, use `http://127.0.0.1:1234/v1` or the address shown in LM Studio. Use **Find models** or enter a model ID, then test and save. Fill in the API key if the local server uses authentication. For a server on another device, use its HTTPS address. [Ollama OpenAI compatibility](https://docs.ollama.com/api/openai-compatibility#local-server-usage) · [LM Studio OpenAI compatibility](https://lmstudio.ai/docs/developer/openai-compat)

In **Model connection**, choose **Test connection** to check whether the model can return a usable reply and finish the response. The test sends one short prompt, which may use provider credits. Your saved settings and chats stay separate from the test. The result appears near the save button. Use **Stop test** to end a slow test and keep editing the same connection. If a streaming test returns no usable reply, choose **Test without streaming** to test a complete reply. Saving then keeps streaming off for that model. If a service explicitly rejects streaming during a chat, choose **Use complete replies** beside the error, then **Save and continue** to retry the saved message.

In **Model connection**, turn off **Stream replies** if the selected service returns complete replies. The app displays the response when it arrives. The connection test, chat, and drafting or translation requests use the selected reply mode. Each saved model has its own setting, and streaming is enabled initially. [OpenAI Chat Completions](https://developers.openai.com/api/reference/resources/chat/subresources/completions/methods/create) · [Claude Messages](https://platform.claude.com/docs/en/api/messages/create) · [Gemini GenerateContent](https://aistudio.google.com/api-reference/generate-content/generate-content)

Select **Claude (Anthropic)** and enter a Claude Console workspace API key to connect directly to Claude. The preset starts with Claude Haiku 5.5. Use **Find models** to pick a model available to your key, or enter its ID. Direct Claude chats use Claude’s sampling settings and an output limit of 4,096 tokens when the chat’s limit field is blank. [Claude Messages API](https://platform.claude.com/docs/en/api/messages/create) · [Claude model IDs](https://platform.claude.com/docs/en/models/overview)

Select **Gemini (Google)** and enter a Google AI Studio API key to connect to the Gemini Developer API. The preset starts with Gemini 3.5 Flash-Lite. You can use **Find models** or enter a model ID. Direct Gemini chats use Gemini’s sampling settings. Set an output limit for the chat or leave it blank to use the selected model’s default. [Gemini 3.5 Flash-Lite](https://aistudio.google.com/docs/models/gemini-3.5-flash-lite) · [Gemini streaming API](https://aistudio.google.com/api-reference/generate-content/stream-generate-content)

Once you enter a service address and key, **Find models** lets you search and select a model ID from the service’s list. Correct any address, model ID, or key errors shown beside the corresponding field. The selection fills the form. Use **Save connection** to apply it. Services without a model list can use a manually entered model ID.

In the app’s **Model connection** settings, use **Find models → Select multiple** to save several models at the same address. You can change the search while keeping your selections. The existing default stays selected. If this is your first connection, the first model you check becomes the default. New models use the form’s streaming setting. Entering a new API key also updates the key shared by other models at that address.

You can save multiple model IDs under one HTTPS address. In **Model connection**, enter or pick another model ID and save it as the app’s default. Models at that exact address share one API key. Leave the key blank to reuse it, or enter a new key to update the address.

Open **Default model** in the chat list to choose another saved model. New chats and chats following the app default use the selected model. Choose **Model connection** in the same menu to manage your connections.

When a picker has at least five saved models, search by model ID, provider name, or service address. This works when switching the default or chat model, opening a saved connection, and choosing a model for a template or a reply that needs another model.

Select the model name under a chat’s title to choose a model for that conversation or **Use default model**. A new chat follows the default. A branch inherits the selected model. The selection is stored on this device. If a chat’s selected model was removed, choose a saved model when prompted and confirm to continue the reply. If no models are saved, set up a connection to continue. Choose **Set as default model** to pick the model for new chats and chats that follow the default.

Use **Model connection for this chat** in the model menu to set up the current conversation. If a request fails to reach the service, choose **Fix model connection**. **Save and continue** applies the repaired connection to this chat and retries the same reply. For a network, API key, or address error, choose **Switch model and retry** to use a different saved model in this chat. If the model rejects an image or the provider reports a balance or quota issue, choose **Change model connection** to retry with another saved model. If there is no other saved model, configure a connection and choose **Save and continue**. These recovery actions keep the app’s default model, the saved message and any new draft. **Generate reply** can also request a reply to an unanswered message.

When an OpenAI-compatible service reports that the model is unavailable, choose **Edit model ID** to see the model field and **Find models**. You can also retry with another saved model.

Use **Chat settings → Generation settings** to adjust temperature and the maximum output tokens for the current conversation. Leave either field blank or choose **Use model defaults**. Branches and ZIP backups carry the settings. Depending on the model, the output limit may include reasoning, and some models ignore temperature in thinking mode. [OpenAI Chat Completions](https://developers.openai.com/api/reference/resources/chat/subresources/completions/methods/create) · [DeepSeek thinking mode](https://api-docs.deepseek.com/guides/thinking_mode/)

From the chat list, open **Model connection → New chat defaults** to choose the starting temperature, maximum output tokens and history length. Every fresh free chat or character chat gets its own copy. Existing chats, branches and imported backups keep their own settings.

Open **Generation presets** from either generation settings or new chat defaults to save the values in the form under a name. Selecting a preset fills the form for review, and **Save** applies it. Saved presets are included in library backups.

Use **Generation presets → Import SillyTavern preset** to open a shared Chat Completion JSON up to 8 MB. RoleCard Tavern uses the file name and saves valid values for temperature, output token limit, Top P, Frequency penalty, and Presence penalty. A same-name preset with different settings gets a numbered name. Select the imported preset and choose **Save** to apply it. [SillyTavern preset format](https://github.com/SillyTavern/SillyTavern/blob/release/public/scripts/openai.js#L4231)

Expand **Advanced sampling** to set Top P, Frequency penalty, or Presence penalty for compatible OpenAI-style models. Lower Top P narrows the set of eligible tokens. A positive Frequency penalty discourages repeated wording, and a positive Presence penalty favors tokens the model has yet to use. Leave a field blank to use the model default. The values carry over through presets, branches and chat backups. Each model decides which sampling options it supports. [OpenAI sampling parameters](https://developers.openai.com/api/reference/resources/chat/subresources/completions/methods/create) · [DeepSeek thinking mode](https://api-docs.deepseek.com/guides/thinking_mode/)

With a direct DeepSeek connection using `deepseek-flash` or `deepseek-v4-pro`, **Generation settings** also lets you follow the model default, turn thinking on, or turn it off for this chat. Branches and ZIP backups keep the choice. [DeepSeek thinking mode](https://api-docs.deepseek.com/guides/thinking_mode/)

To remove a configuration, choose it from **Saved models** in **Model connection**, then select **Remove saved model**. The API key is removed when you remove the final model at that address. If you remove the default, the confirmation shows which saved model will take its place.

On Android, tap your message to edit, copy, branch or delete it. Touch and hold text to select it. Character replies have a separate message menu. An accent line marks the current search result and a label marks messages excluded from context.

**Extend this reply** asks the model to continue and keeps the original. **Regenerate** requests another answer. Tap **Version** beside a speaker to browse, compare or switch saved versions locally. **View full reply and options** also lets you branch from a version. On macOS, use the arrows beside the version count to switch directly. **Delete this version** removes an unused alternative while keeping the current reply.

On Android, tap the gear to check world books, chat memory, your role and generation settings at a glance. Open **World info** and tap **Books** to change books. Search titles, keywords or text, or filter by status. Run a trial from the bottom bar to see matched keys and reasons for exclusions. Open an editable result to change its entry and return to the trial with the test line intact.

While previewing an alternative, choose **Compare with current** to see the first text difference. Use **Show full reply** to return to the complete candidate. You can then use the candidate in this chat or create a branch where available.

Choose **Edit message → Save** to correct your last message in place. For an earlier message, **Save in this chat** keeps all later messages. **Save to new branch** keeps the conversation through the edited message. Both actions save locally. Choose **Send in new chat** to create a branch and request a reply in one step.

To explore another path, open a message’s menu and choose **Branch from here**. The new chat includes the selected message and its preceding context. If the message has several reply versions, preview them and choose which one to use. **Create branch** in the reply versions preview also works for the newest reply. In the creation notice, choose **Jump to source message** to see where you branched. Choose **Back to reading position** to resume where you left off. From a branch, choose **Chat settings → Back to source chat** to reopen its source at the saved reading position. If the source was deleted, **Back to earlier chat** opens the nearest surviving ancestor when one exists.

On an earlier reply, choose **Regenerate in new branch** to try another response using the messages before that reply. The branch opens on the new candidate and keeps the copied reply in **Reply versions**. You can return to the source chat with its later messages and draft.

When a story has related conversations, select the chat title to open **Story branches**, or find it under **More**. Search by title to jump to a branch, including one created from another branch. The main story and current conversation appear first when available. Each branch shows its source if that chat is still in the library, and archived chats are labeled in the list. Each conversation keeps its own draft. A library ZIP preserves links between chats included together. Restoring those links requires library format version 7.

In **Story branches**, choose **Compare** next to another chat to see the first message where the two transcripts differ. If the text first changes late in a long message, the preview jumps to that passage and highlights the change. Select an attached image to enlarge it and close the preview to return to the comparison. Use **Back** to return to the branch list with your search, or open either chat to continue reading or writing. The comparison uses the current messages, including any edits made after diverging.

After permanently deleting an intermediate branch, its remaining descendants are still available in **Story branches**. A library ZIP containing a descendant and its surviving ancestor links the two when restored.

Use **Edit reply** in the assistant message menu to save a correction. Editing the latest reply creates another version in the current chat. For an earlier reply, **Save in this chat** adds a new version and keeps later messages. **Save to new branch** starts a branch at the corrected reply. Both edits are saved locally.

Choose **Message actions → Delete message** and confirm to remove a single message and all its saved versions. To remove several at once, choose **Chat settings → Manage chat → Delete multiple messages**. Search by speaker or message text and select the rows you want, then review the total and confirm. The other messages and your draft stay in the conversation.

**Stop** saves the reply text already received. To extend a saved partial reply, choose **Continue reply** in the status above the composer. The original and extended replies are available as alternatives in the same message. Any unsent draft stays in the composer.

If a model reaches its output limit after returning text, the app saves the text and shows **Continue reply** beside the notice. The continuation uses the same speaker. A multi-character round ends at the reply that hit the limit. [OpenAI finish reasons](https://developers.openai.com/api/reference/resources/chat/subresources/methods/create) · [Claude stop reasons](https://platform.claude.com/docs/en/api/messages/create) · [Gemini finish reasons](https://aistudio.google.com/api-reference/generate-content#Resource:Candidate)

Open **Chat settings → Model and prompts → Token usage** to see the latest completed reply request and the reported totals for the current chat. Each total adds the counts the provider returned for that field. The dialog shows how many completed requests reported usage, including continuations and regenerations. Recording starts with new replies, and the figures stay on the current device. [OpenAI streaming usage](https://developers.openai.com/cookbook/examples/how_to_stream_completions) · [Claude streaming usage](https://platform.claude.com/docs/en/build-with-claude/streaming) · [Gemini usage metadata](https://aistudio.google.com/api-reference/generate-content#Resource:UsageMetadata)

If the connection drops while a reply is streaming, the app saves the text received so far. Choose **Continue reply** in the interruption message to resume. If the service disconnects or limits requests during a reply and you have another saved model, choose **Switch model and continue**. Confirm a model to continue the saved reply with the same speaker. The new model applies to this chat and your unsent draft stays in the composer. If the connection drops before the reply starts, use **Generate reply**. If the service limits requests before any reply arrives, **Switch model and retry** lets you retry the saved message with another saved model.

When you reopen the chat on the same device, **Continue reply** appears again while the last reply is still unfinished.

If continuing, regenerating, or requesting the next reply fails temporarily, choose **Retry reply** beside the error to repeat that action. The saved reply and your unsent draft stay in the chat.

If a reply reaches the app’s length limit, the chat keeps the text that fits. Use the action beside the notice to continue the reply or generate the next one. In a paused group round, use **Resume round** to move on to the remaining speakers.

If Android closes the app during generation, reopen the conversation to recover the reply through its latest local save. The recovered reply can be continued in the chat.

On macOS, closing the window or quitting during generation stops the request and saves the text received so far. After a force quit, reopen the conversation to recover the last locally saved text and choose **Continue reply**.

If a request exceeds the model’s context window, choose **Adjust chat history**. Select a shorter range for the chat or lower the output token limit, then choose **Save and retry** to resume the same action with the updated settings. Choose **Save** to apply the changes without making a request. The chat keeps its saved messages and your unsent draft.

While a provider streams reasoning before an answer, the chat shows **Model is thinking…**. You can stop the request at any point. The conversation saves the visible reply.

Choose **Send options → Generate next reply** to let the model add a new turn after its last reply. The same action is available in the latest assistant message’s **Message actions**. It works in free chats and character chats, including after a character’s opening. Your unsent text and images stay in the composer. If a group round has paused, use **Resume round** to let the remaining characters speak in order.

Choose **Create character** and enter a name and description. Add an optional opening message or expand **Alternate openings** to write more. Open **More character settings** to add a personality, scenario, or example dialogue. **Create and chat** lets you choose an opening if the card has several. The new V2 JSON card is available under **Chat settings → Import and export → Export character card** and is included in ZIP backups. [Character Card V2 specification](https://github.com/malfoyslastname/character-card-spec-v2/blob/main/spec_v2.md)

Choose **Chat settings → Characters and speakers → Edit character** to update this chat’s copy of a card, including the fields under **More character settings**. The next model request uses the updated settings. The edited openings are available when starting a fresh chat with that card. PNG cards keep their image and embedded lore.

In a character chat, choose **Chat settings → Manage chat → New chat with this character** to reuse the card in a fresh conversation. Choose an opening if the card offers several. The earlier conversation and its draft remain available.

Import a card from the home screen, or choose **Characters → Set up new chat** from a character’s menu, to preview the opening. Select **My role** to set a name and description for the new chat or choose a saved role. The preview changes as soon as you apply it. Choose an opening or **I’ll write the first message** to start with the card and an empty transcript. On Android, tap a portrait to preview the card and choose **Start chat**. On Mac, selecting a saved character starts a chat directly.

In that opening screen, **Saved world books** shows the selected books. Select up to nine standalone books and choose **Apply**. Choose **Test world books** in the picker to try the current selection before applying it. Back returns to the same selection and search. **Import JSON** accepts multiple SillyTavern world books at once. Successfully imported books are selected up to the opening’s limit, with one book per name. Changing the selection only affects this opening. These books apply from the first request. Use **Chat settings** to choose a model or generation preset. You can cancel the opening before creating a chat. Imported books remain in the library.

Single-character and group opening lists show short previews so you can compare the options. Select a long opening and choose **Read full opening** to read it in full. **Back** returns to the list with the same opening selected.

Choose **Chat settings → Manage chat → New chat with these settings** to reuse the character, player role, world info, scenario and prompts, reply instructions, generation settings, model selection, and pinned speaker. A character chat starts at an opening and a free chat starts empty. Story memory and drafts stay with the source conversation.

In a conversation with messages, choose **Chat settings → Characters and speakers → Continue with a character card** and select a card from **Characters** or open a card file. The app creates a new branch with the existing history and the selected card. Reply alternatives, the player role, chat memory, standalone world info, and model settings carry over. Earlier replies keep their speaker names, including in the history sent to the model. New replies and regenerations use the selected character’s name. **Continue reply** asks the model to extend the selected reply in its original speaker’s voice. Speaker names carry through reply alternatives, ZIP backups, and Markdown exports. The original conversation keeps its draft.

In any chat, choose **Chat settings → My role** to set an optional name and role description. The model receives these settings with future messages. A fresh chat with the same card carries the settings forward and uses the name in its opening. Leave the name blank to use `User`. Descriptions can contain up to 2,000 characters. ZIP backups store them in version 5 for character chats and version 6 for free chats. Restore a version 6 backup with a build that supports roles in free chats.

Open **Characters → Saved roles** to create, edit, or remove reusable roles. In a chat, **Save as reusable role** adds a role to the same on-device list. Edits in the list apply the next time you choose that role. Choose a saved role before starting a character chat to preview its greeting with that name. In an existing chat, choose **Saved roles**, then **Apply to chat**. Conversation ZIP backups carry the role applied to each chat.

Open a role in **Characters → Saved roles** and choose **Set as default for new chats**. New free chats, group chats, and character chats started from the library or a card use that role. You can choose a different role on the character’s opening screen. A chat started from an existing chat’s settings keeps that chat’s role. Full library backups restore the default when the destination has no default.

Choose **Chat settings → World info** to add an entry or import a standalone SillyTavern World Info JSON, including in a card-free chat. Search entries by title, keyword, or content. Open an entry to edit it, set it to always active, disable it, or remove it. The same screen can export the working copy as JSON. ZIP backups and conversation branches preserve the current copy. Use **Copy from chat** to reuse standalone world info from another chat, including an archived one. Each chat keeps its own copy. [SillyTavern World Info](https://docs.sillytavern.app/usage/core-concepts/worldinfo/)

In a chat’s world book, a saved world book, or a card’s embedded book, choose **Manage entries** to search and select several entries at once. Use **Select all results** to select the current matches. **Enable** and **Disable** show how many entries will change in the book you opened.

In a character or group opening, choose **Chat settings → Test world books** and enter a sample message to check the selected opening, role, and books before creating the chat. A group sample can mention a speaker with `@`. You can also run a test from the **World info** editor in an existing chat. Results show which enabled entries would be included and why others were held back, including keyword conditions, cooldown, and each book’s budget. In an existing conversation, the test uses its history and next speaker. Run it from an entry editor or **Book settings** to include your unsaved changes. For example, lower the token budget and check which entries would be skipped before saving. The sample stays on the device and the test leaves the chat draft and saved entries as they are. Choose **Test chat draft** to evaluate the full draft, including a draft with only images, without retyping it into the sample field.

Search test results by entry or world book name. The search includes entries whose keywords did not match the sample. Choose **Edit entry** beside a result in a conversation or saved-book test to open its settings. Returning runs the test again with the same sample message and keeps your search.

When the chat already has a book, choose **Copy from chat → Merge entries** to add entries from another chat. Choose **Merge entries from JSON** to add entries from a file. Both keep the current book’s name and scan settings, adding a copy of each new entry with its rules. Identical entries are skipped. The merged book must fit within 128 entries and 512 KB. Choose **Replace book** or **Replace JSON** when you want to switch to a different book.

Choose **World info → Saved world books → Save this book** to name a reusable copy of the current standalone book. In another chat, search the saved list by name and choose **Use in this chat**, **Replace book**, or **Merge entries**. Each chat keeps its own copy. To update a saved book, save the edited chat copy under the same name and choose **Replace saved copy**. From the home screen, open **More chat actions → Saved world books**, select a book, and choose **Start chat with this book**. The new conversation starts with a copy of that book for this chat only. Use **Import JSON** in that list to select multiple standalone SillyTavern world books. The result shows how many were added, already saved, or skipped. A repeated import reuses the existing copy. Different contents with the same name get a numbered copy.

Open a book under **Saved world books → Edit saved book** to change its entries or scan settings directly in the library. Use **Test world books** with a sample message. A test opened from the entry editor or **Book settings** includes the unsaved changes. Saved edits apply to future uses of the book. Existing conversations keep their own copies.

To use several independent books, open **World info → Saved world books**, select a book, and choose **Add as another book**. To add several at once, choose **Add several books**, check the saved copies you want, and select **Add selected**. Search keeps your selections, and the picker shows how many additional books can fit. Books already used in the chat keep their existing copies. Each book keeps its own scan settings, recursion, and token budget. Open a book under **Additional books in this chat** to edit its entries or settings, export its JSON, or detach it. Edits apply to this conversation’s copy. To replace that copy with the saved version, choose **Update this chat’s copy** and confirm. **Request preview** names the book beside each matching entry. Branches and RoleCard Tavern ZIP backups keep the attached copies. Backups with additional books use chat format version 18.

In **Saved world books**, open a book and choose **Set as default for new chats**. New free chats, character chats, and group chats start with a copy. Open **Saved world books** from a character opening or **Chat settings → Saved world books** in group setup to add more books, swap the default book, or clear the selection. Books inherited from a previous chat are marked **From this setup**. Changing or clearing the default applies to future chats. **Start fresh with current settings** uses the source chat’s world book selection. A full library ZIP carries the default and restores it when the destination has no default book.

Imported standalone and embedded SillyTavern world info can place matched entries at a specified depth in the history sent to the model. Depth 0 goes after the latest message, and depth 1 goes before it. When extending a reply, depth 0 goes before that reply. The configured system, user, or assistant role applies to the model request.

Entries can also match against selected sources such as the player’s role description, character details, or scenario. Action filters apply to regular messages, regenerations, and continuations. A regular retry uses the same rules as sending the original message.

In the standalone world info editor, open an entry’s **Advanced rules** to choose its insertion position, additional sources, and chat actions. Changes are saved with the world info copy in this chat and are included in JSON exports.

In **Advanced rules → Replying character**, restrict a standalone or embedded entry by character name, nickname, or card tag. Enter one per line. **Only matches** requires a match in both fields when you fill both. **Exclude matches** skips the entry when either field matches. Group rounds check each replying card separately, including for always-active entries. When a SillyTavern account ZIP contains the character files and tag assignments needed by a standalone world book, RoleCard Tavern converts filters it can match unambiguously to character names or nicknames. Check entries marked **Needs review** for rules that still need a selection in RoleCard Tavern. [SillyTavern character filters](https://github.com/SillyTavern/SillyTavern/blob/release/public/scripts/world-info.js#L4476)

Open **Matching rules** on an entry to set whole-word matching, case sensitivity, the number of messages to scan, and a secondary keyword condition. A blank scan count uses the book’s default. Set it to 0 to skip chat messages. Clear the secondary keywords to remove their condition.

In **World info → Book settings**, set the default number of recent messages to scan and whether entries can trigger other entries. An entry can use its own scan count and control whether it can trigger or be triggered by other entries under **Advanced rules**. Book settings carry over when you copy the book, restore a chat backup, or reimport its JSON in RoleCard Tavern. [World Info activation rules](https://docs.sillytavern.app/usage/core-concepts/worldinfo/#activation-settings)

Standalone world books support regular expressions in primary and secondary keyword fields. Enter one per line. For example, `/comet\s+\d{1,2}/i` matches without regard to case. V3 cards with regex matching enabled use their patterns without slash delimiters. **Request preview** shows the entries that match. Patterns use RE2 syntax. Imported entries with unsupported syntax, such as lookaround or backreferences, stay in the file and are skipped with a compatibility notice. [SillyTavern regex keys](https://docs.sillytavern.app/usage/core-concepts/worldinfo/#regular-expression-regex-as-keys) · [RE2 syntax](https://github.com/google/re2/wiki/Syntax)

Under **Advanced rules**, set **Activation chance (%)** to control how often a matching entry is included. A value of 0 skips the entry, and 100 includes it whenever it meets the other rules. This applies to always-active and recursively matched entries too. Turning off **Use activation chance** keeps the saved percentage for later. Group selection runs before the chance check. Request preview, sending, and retrying the same request context use the same result. The setting travels with standalone books, character cards, and backups. [SillyTavern activation chance](https://docs.sillytavern.app/usage/core-concepts/worldinfo/#probability-trigger-)

Under **Advanced rules → Inclusion groups**, enter one or more comma-separated names. Standalone and card entries with the same group name share one slot in the request. Turn on **Prioritize this entry** to choose it over other matches, or set a weight for weighted selection. When several prioritized entries match, the highest insertion order wins. **Prefer entries matching more keywords** lets an entry yield to one with a higher match count. Weighted selection is repeatable for the same request context, so **Request preview** shows the same entries as sending. Group rules travel with the world book or character card. [SillyTavern inclusion groups](https://docs.sillytavern.app/usage/core-concepts/worldinfo/#inclusion-group)

In **Advanced rules → Minimum messages to activate**, enter the number of messages the conversation must reach before the entry can match. The opening and the message being sent both count. The app counts messages eligible for context before applying the history length limit. Leave the field blank or enter `0` to remove the delay. Standalone and card world books preserve this SillyTavern rule when imported, edited, exported, or backed up. [SillyTavern timed effects](https://docs.sillytavern.app/usage/core-concepts/worldinfo/#timed-effects)

In **Advanced rules**, enter **Keep active (messages)** to keep an entry eligible after it triggers. The **Cooldown (messages)** starts after that period and pauses the entry even when its keywords match. Both fields accept a blank value or 0 to turn that effect off. Messages eligible for model context count, including a new draft when it is being sent. The app records the trigger when it saves the reply, and that reply counts as one of the following messages. The timer carries over when reopening the chat, branching from the relevant reply, or restoring the chat ZIP. Request preview shows still-active entries without advancing the timer. [SillyTavern timed effects](https://docs.sillytavern.app/usage/core-concepts/worldinfo/#timed-effects)

Under **Book settings**, set an **Estimated token budget** to limit how much a standalone or embedded book adds per request. Leave it blank or enter 0 for no limit. Each book has its own budget, estimated from the entry text after placeholders are expanded. In each matching pass, the app checks still-active entries first, then always-active entries, and uses the entry’s priority or insertion order within each class. An entry that exceeds the remaining budget is skipped in full, leaving room for smaller entries. **Exempt from the book’s token budget** keeps an entry eligible without using that budget. Request preview shows how many entries were skipped. Book settings carry over in JSON and ZIP backups. [SillyTavern world info budget](https://docs.sillytavern.app/usage/core-concepts/worldinfo/#context--budget) · [Character book fields](https://github.com/malfoyslastname/character-card-spec-v2/blob/main/spec_v2.md#character_book)

In an entry’s **Advanced rules**, use **Recursion delay level** to start checking it during recursive scanning. Lower levels are checked first. Leave the field blank or enter `0` for normal matching. Enable recursive scanning in the book and allow the entry to be triggered by other entries. Standalone and card world info preserve this rule when imported, edited, or exported. [SillyTavern recursive scanning](https://docs.sillytavern.app/usage/core-concepts/worldinfo/#recursive-scanning)

Under **Advanced rules → Insert entry**, you can put an entry before or after example dialogue or the chat’s author’s note. Note placements follow the note’s own frequency, insertion depth, and message role.

Choose **Named outlet** to give an entry a name, then use `{{outlet::Name}}` in the main system prompt or reply instructions. Matching entries for that name appear in insertion order. Outlet names are case-sensitive. Use **Request preview** to see the resulting text. Standalone and card world books preserve these placements when imported and exported. [SillyTavern world info placement](https://docs.sillytavern.app/usage/core-concepts/worldinfo/#insertion-position)

In a character chat, open **World info → Card world info** to add, search, or read entries embedded in its character card. Choose an entry to edit its title, main keywords, text, or activation settings. Open **Matching rules** when adding or editing an entry to set the scan count, whole-word and case-sensitive matching, or a secondary keyword condition. Use **Edit entry → Remove entry** to remove it after confirmation. The changes apply to this chat’s card copy and are included in card exports, conversation branches, and ZIP backups.

In **Card world info**, use **Book settings** to set the card book’s default scan count and recursive scanning. Open an entry’s **Advanced rules** to set its insertion position and message role, additional keyword sources, chat actions, and recursion rules. The same controls are available when you open a saved card’s world info from **Characters**.

Card text, persona templates, and world info can refer to the current names, description, personality, scenario, and persona. For example, `{{scenario}}` inserts the card’s scenario and `<USER>` inserts the player name. Opening previews and requests use the same substitutions. [SillyTavern macros](https://docs.sillytavern.app/usage/core-concepts/macros/#common-macros-by-category)

In **More character settings**, you can edit the card’s system prompt and reply instructions. A blank system prompt uses the app’s roleplay prompt. Include `{{original}}` in a custom system prompt to insert that default. Card details show the saved text. In **Request preview**, the card’s reply instructions and any per-chat reply instructions appear after the conversation, in the final user message sent to the model. [Character Card V2 specification](https://github.com/malfoyslastname/character-card-spec-v2/blob/main/spec_v2.md#system_prompt)

**More character settings** also lets you edit the character note and choose where it appears in the model’s chat history and which message role it uses. Depth 0 places it after the latest message and depth 1 places it before that message. Leave the note blank to clear it. Imported settings travel with the card and its backups. [SillyTavern character notes](https://docs.sillytavern.app/usage/core-concepts/characterdesign/#characters-note)

Open **Characters** from the conversation list to start with a card from an existing chat, including an archived chat. Identical card files appear once, using the most recently updated chat. Search by character name or by tags stored in the card. PNG portraits appear in the character library, card details, and chats. Cards without a readable portrait display an initial.

On Android choose **⋯ → Resume**, or on Mac choose **Resume** beside a card, to reopen its most recently active conversation, including its draft. To find an earlier conversation, open the card’s menu and choose **Chat history**. Search by title when more than one chat uses the card. Archived chats are labeled in the list.

In **Characters**, choose **New character** (**Create character** on Mac) to write and save a card for later, or **Import cards → Import from files** to add PNG, JSON, or CHARX files. Select several files at once to import a batch. The library reports how many cards were added, skipped as duplicates, or failed to import. Choose **View added cards** to review, organize, or start a chat with the new cards. **Back to all cards** restores the previous search and filters. The menu beside each character lets you export its card or open **Card details** to read the character settings and creator notes before starting a chat. In a character chat, open **Chat settings → Characters and speakers → Card details** to read them again.

To import copied character card JSON, open **Characters → Import cards → Paste card JSON**. JSON copied with a Markdown code fence also works. For a direct HTTPS link to a PNG, JSON, or CHARX card, choose **Import from link**, then **Download and preview**. In the preview, open **Card details** to read the full description, creator notes, and card settings. **Save character to library** keeps the preview open with your chosen greeting, player role, and chat settings. Select **Start chat** to use them now or **Close** to leave the card in your library for later.

Older Tavern V1 cards and Pygmalion JSON files can use the same file, paste, or direct link import. Use the original character profile and greeting to start a chat. Exports and chat backups preserve the imported bytes until you edit the card. Saving changes to the character settings or embedded world book writes V2 metadata to the edited copy. PNG cards retain their image. [Tavern V1 card format](https://github.com/malfoyslastname/character-card-spec-v2/blob/main/spec_v1.md) · [SillyTavern JSON import](https://github.com/SillyTavern/SillyTavern/blob/release/src/endpoints/characters.js#L819)

Open a `.charx` file directly to use its character and see its embedded main portrait if supported by your device. Saving, editing, exporting, and backing up the card preserve the packaged assets. Backups with CHARX cards require an app version that supports the format. [Character Card V3 specification](https://github.com/kwaroran/character-card-spec-v3/blob/main/SPEC_V3.md#charx)

On Android, share a single PNG, JSON, or CHARX character card from your file manager to **RoleCard Tavern**. The preview lets you save it to **Characters** or start a chat.

You can also share a direct HTTPS card link from your Android browser to **RoleCard Tavern**. Review or edit the prefilled address, then choose **Download and preview**.

Choose **Save character to library** from a recent character’s menu (under **Manage card** on Android), or from **Chat settings → Characters and speakers** in a character chat. Saved cards appear at the top of **Characters** and can start a conversation after the original chat is deleted. Use **Remove** in a saved character’s menu to remove that copy.

Choose **Favorite character** in a saved card’s menu to put it at the top of the character list. Choose **Remove from favorites** to undo it. A full library backup carries favorites for cards added during restore. Existing copies keep their local favorite status.

Open a saved card’s menu in **Characters**. Choose **Manage card → Edit character** on Android or **Edit character** on Mac. The changes apply to the saved card, its exports, and new conversations started from it. Existing conversations keep their own card settings and history.

Open **More character settings → Tags** when creating or editing a character. Enter one tag per line. Search for these tags in **Characters** and review them in **Card details**. Clearing the field removes all tags from that copy of the card. Tags travel with card exports and backups.

Open **Filters** (**Filter cards** on Mac) to show favorites or select one or more tags. Each result must have every selected tag and match any search text you enter. **Clear filters** keeps that text. The same filters are available when choosing library cards for a group or speaker list. Changing the filters keeps the characters you've already selected.

Choose **Card world info** in the same menu to add, edit, disable, or remove embedded entries before starting a chat. New chats and card exports use the saved rules.

Choose **Set portrait** in the menu of a saved character (under **Manage card** on Android) and select a PNG or JPEG up to 12 MB. The portrait appears in the library and in new chats started with that card. JSON cards with a portrait export as PNG, while PNG and CHARX cards keep their format. The portrait also travels in conversation and library backups.

Finished replies display headings, emphasis, lists, quotes, and code. Select a passage to copy it, open **Message actions → Copy message** to copy the original text, or use **Copy code** on a code block. Select an HTTP or HTTPS Markdown link to review its address, then choose **Open link** to open it. Images use their text labels.

Choose **Message actions → Translate message**, pick a language, and select **Translate**. This sends only that message’s text to the model configured for the chat. Choose **Read in chat** to display the translation in the message while you read the conversation. **Show original** switches the message back. The original stays in the conversation and in model requests. Recent translations are saved on this device. Reopen the same message to read, switch between, or copy its saved translations offline. Choose **Translate again** to request a new version from the current model.

Choose **New chat** for a free chat. Open the arrow beside it for **New chat options**, including a character card import, character creation, and group chat. Use **Characters** to find a saved card and **More chat actions** for backups and bulk archive actions. **Import chats** stays visible on the chat list and accepts Chatbox, SillyTavern, and RoleCard backups. An empty chat list also offers **Import character card**.

Choose **Continue chat** on the home screen to reopen the named conversation at its saved reading position with your draft. When available, this shortcut uses the last regular conversation you opened on this device, even if you only read it. When that conversation is unavailable, the shortcut shows the regular conversation with the most recent activity.

Search the conversation list by title or message text. Use **Search in** (under **Filters** on Android) to choose **Chat titles**, **Message text**, **Titles and messages**, or **Bookmarked messages**. Bookmark search looks through the text of saved bookmarks. Jumping from a bookmark result keeps the previous and next match controls on bookmarked messages. A message result opens at its newest match. To open an older match, choose **View matching messages** from that conversation’s menu and select a snippet. A title-only result opens the chat at its saved reading position. Search from the main list to include archived chats. They are marked and grouped after regular results. Open **Archived** to limit the search to archived chats. Free chats use a short excerpt of the first message you send as their default title.

Open a conversation and use **Back** on Android or **Chats** in a narrow Mac window to return to the same place in the list. If you opened it from search, the query and matches stay available. Changing the query or a filter takes you to the start of the new list.

Touch and hold a chat on Android or open the **⋯** menu beside it on Mac to rename, pin, unpin, or archive it directly from the list. Pinning keeps the conversation above your other chats. The menu also works in search results and offers **Move to chats** for archived conversations.

Choose **Move to group** in the chat menu to organize a conversation by story or project. Select an existing group or type a new name and save it. To remove the assignment, choose **No group**. Once a group exists, **Chat groups** filters the list and message search, including in **Archived**. Story branches inherit their source chat's group. Full and selected-chat library ZIPs preserve groups using library format version 8.

In **Chat groups → Move chats to group**, select multiple conversations by title, including archived chats, then choose an existing group, create one, or choose **No group**. Use **Manage groups** to rename a group or remove it. Removing a group moves its conversations to **No group** and keeps their history and drafts.

Select the magnifying glass at the top of a conversation to search message text. Turn on **Bookmarks only** to limit results to bookmarked messages. When you open a hit from the chat list’s bookmark search, editing the keyword keeps that scope. While a reply is streaming, you can use the same action to search messages already saved in the chat. Results show the speaker and a short preview, with newer messages first. Press **⌘F** on Mac or **Ctrl+F** on an Android hardware keyboard to open the search directly. Select a result to bring the highlighted match into view, or press **Enter** or choose **Jump to newest match** to open the first result. Matches in hidden Markdown, such as a link destination, open in that message’s Markdown source. Use the up and down arrows under the chat title to move between matches, or the down arrow with a bar to return to the newest message. Select the keyword to edit it. **Back to reading position** or **Back to latest** ends the search and takes you back to where you started. If you leave the chat while search is open, reopening it uses your saved reading position. Choose **Keep reading here** to end the search and save the currently visible spot. Sending a message ends the search and returns you to the latest messages. When reading older messages, select **Jump to latest** to return to the end of the conversation.

To find a character’s turns, turn on **By speaker** in the same search and enter part of their displayed name. This also finds picture-only messages and works with **Bookmarks only**. Selecting a result takes you to that speaker’s message.

In the chat list, tap **Filters → Bookmarked messages → Apply** on Android or **Bookmarked messages** under the search field on Mac to browse chats with bookmarks. Select a chat to jump to its newest bookmark. Its **⋯ → Bookmarked messages** menu opens all bookmarks in that chat. Type a keyword to narrow the list.

Open **Chat settings → Bookmarked messages** to search bookmarks by text or speaker. Select a result to jump to the message and highlight matching text. In **Add to memory**, check individual messages or choose **Select all results**. The review button counts selections across searches, and the list shows how many selected messages are outside the current results. Cancel the preview to return to the same search and selection. Saving returns you to the bookmark list and clears the selection.

After opening a bookmark, chapter, or story comparison result, use **Back to reading position** to return to the last reading position in that chat, or **Keep reading here** to save the new spot. This also works when a comparison opens another branch. You can jump between several marked messages and still return to where you first started.

While a reply is generating, open another conversation to read, search or write a draft. Use **Replying in …** to return to the original chat. Only one reply generates at a time, and the reply is saved in the chat that requested it.

When you scroll up within a long reply that is still generating, the chat holds your reading position as more text arrives. At the bottom, it follows the ongoing reply. While reading an older message, choose **View live reply** to check the new text. Choose **Back to reading position** to go back or **Keep reading here** to stay with the latest messages.

Each chat remembers where you stopped reading on this device. On Android, if the system clears the app from memory while it is in the background, returning to the same task reopens your chat at its saved reading position with its draft. Use **Resume reading** in the chat list to show chats with a saved reading position and preview the message where you stopped. You can combine it with search, groups, or the archive filter. Reopen a chat to continue at its saved position, even if the app recovers an interrupted reply. When a message matches your search, the row shows that match. Deleting messages keeps your reading position. If you delete the message you were reading, the app uses the closest earlier message, or the next remaining message when there is no earlier one. Choose **Jump to latest** to reopen at the end next time. Opening a message match from the chat list takes you straight to the matching text. Retrying or continuing a reply keeps your reading position. Sending a new message brings you to the latest messages.

RoleCard Tavern chat ZIPs, library ZIPs, and encrypted backups carry the saved reading position. Reopen the restored chat to continue from the same message, laid out for the destination device. Earlier app versions that support the ZIP’s format open the restored chat at its latest message.

Use **Chat settings → Manage chat → Archive chat** to move a conversation out of the main list. Open **Archived** to find and continue it, or choose **Chat settings → Manage chat → Move to chats** to bring it back. A pinned chat stays pinned when you archive it or move it back. An imported ZIP opens as a regular chat.

To move several conversations, open **⋯ (More chat actions)** and choose **Archive chats** in the regular list or **Move chats to list** under **Archived**. The picker follows the chat list’s active group, draft filter, and title or message search. Narrow the picker by title, then check individual chats or choose **Select all results**. Changing the picker’s title search keeps your selections. The move preserves each chat’s messages, draft, pin, and activity time. Choose **Undo** in the confirmation after moving one chat or several to restore them to their previous list.

To remove a chat from this device, open it under **Archived**, choose **Chat settings → Manage chat → Delete permanently**, and confirm. This deletes that conversation and its draft. You can still open a ZIP you exported earlier.

Unsent text is saved on this device for each conversation, including when you switch chats or reopen the app. If a reply fails after you send a message, use **Generate reply** to retry it. Unsent drafts stay on the device by default. Select **Include unsent drafts and images** in a RoleCard Tavern ZIP export to take them to another device. They reopen in the composer as unsent drafts. A ZIP containing drafts requires support for chat backup format version 19.

In the conversation list, choose **Has draft** to find chats with unsent text or pictures. The row shows a draft label, and the content stays in the composer. You can combine it with chat groups, search, or the archive view.

Use **Send options → Add without reply** to save your message locally without contacting a model. You can add several messages and then choose **Generate reply** or select a character and choose **Reply now**. If there is a new draft, **Reply to last message** keeps it in the composer.

Choose **Send options → Expand draft** to write or review a long draft in a larger editor. Use **Send** or the usual send shortcut right from the editor to send the text with its attachments. The editor opens at the cursor or selection you left in the composer. **Save draft** returns you to the composer with the current cursor or selection, ready to keep typing. If you leave with unsaved changes, you can keep editing or discard the changes and return to the previous draft.

In a chat with messages, choose **Send options → Draft my reply** and **Generate draft**. The model uses your role, recent messages, memory and any text in the draft editor to propose your next message. Edit it or cancel, then choose **Use draft** to put it in the composer for review and sending.

Choose **Message actions → Quote message** to add the selected message and its speaker beneath your current draft. You can edit the quote in the composer. If the combined text exceeds 24,000 characters, shorten it in the editor before saving.

Choose **Message actions → Exclude from model context** to keep a message in the conversation while leaving its text and images out of future prompts, world info keyword matching, and drafts generated from chat history. **Include in model context** restores it. Use **Request preview** to check what the next request will include. RoleCard Tavern ZIP backups and SillyTavern JSONL carry the exclusion. [SillyTavern message visibility](https://docs.sillytavern.app/usage/chatting/#message-visibility)

Select the star beside an in-chat search result to bookmark it or remove its bookmark without leaving the results. You can also remove a bookmark from **Bookmarked messages**.

Choose **Message actions → Bookmark message** to save your place. Open **Chat settings → Bookmarked messages** and select an item to jump to it. Picture messages can also be bookmarked. Their thumbnails appear in the list. Use **Remove bookmark** in the same message menu to clear it. Bookmarks follow the message as you switch reply versions and are included in ZIP backups.

Open **Chat settings → Model and prompts → Manage message context**, or use the same action in **Request preview**. Search by speaker or text, then select several messages to exclude or include together. **Only excluded** shows messages you can restore. The action buttons show how many selected messages will change. Closing the panel from the request preview refreshes that preview. The changes carry over when reopening the chat, in RoleCard Tavern ZIP backups, and in SillyTavern JSONL.

New messages and edits to user messages support up to 24,000 characters. Any shortened history is marked in the request. The original messages stay in your conversation and exports.

In **Chat settings → Generation settings**, choose Short, Standard, or Extended for 12,000, 24,000, or 48,000 characters of recent chat history. Choose **Custom** to set a limit from 1,000 to 256,000 characters. Standard is the default. The latest eligible message is sent in full, even when it exceeds the limit. The choice carries over to branches, ZIP backups, and saved generation presets. Longer history can use more input tokens.

Open **Chat settings → Conversation memory** to keep important notes in the model’s context as the chat grows. **Draft from chat** sends recent messages and the notes in the editor to this chat’s model in a separate request. Review and edit the result, then choose **Save** to use it. You can save up to 4,000 characters in each chat. Save an empty field to clear the notes. ZIP backups include them, and a conversation branch starts with its own copy.

Choose **Message actions → Add to memory** to append the message and its speaker to the notes editor. Edit the combined notes and choose **Save** to use them. Shorten the notes if they exceed the 4,000-character limit.

To add several messages at once, open **Chat settings → Bookmarked messages → Add to memory**, select the messages, and choose **Review notes**. The editor appends the selected messages and their speakers to your existing notes in conversation order. Review and save the notes when ready.

After adding a message or bookmarks to memory, choose **Condense into memory** to turn the text in the editor into a shorter draft. It sends only that text to the chat’s model and accepts up to 48,000 characters. Review the result before saving. **Restore text before drafting** brings back the previous text in the editor.

Choose **Chat settings → Model and prompts → Reply instructions** to set the language, tone, or format of replies in a free chat or character chat. The saved instructions apply to future replies in this chat. You can enter up to 2,000 characters or save an empty field to clear them. Branches and ZIP backups carry their own copy.

Choose **Send options → Request preview** to see the messages prepared for the model, including the current draft, matched world info and the history that fits your settings. Expand **Show included world info** to see which entries made it into the request, their source, and what triggered them. Open **Show skipped world info** to search by entry or book name and see why each entry was left out. Select a standalone book’s name there to open its settings and entries. Closing the world info dialog returns to the same preview with the updated request. Use the action menu at the top to switch between sending the draft, replying to the last message, generating the next reply, regenerating, or continuing, when available. Regenerating and continuing preview the character settings used for the latest reply. After reviewing the request, use the confirmation button to run the selected action. Only **Send draft** submits the draft. If you need to choose a model first, the app opens model setup. The same preview is also available from **Chat settings → Characters and speakers**.

Use **Edit entry** in either world info list to open a specific entry in the current chat’s world books or its original character card. Saving returns to the updated preview, keeping the draft, selected action, and skipped-entry search.

Use **Search request text** to find words in the system prompt, included history, or draft for the selected action. Results show highlighted excerpts in request order. Choose **Show full message** to read the original prepared text. Clearing the search returns to the full preview.

The preview shows the model and service for the request. Choose the displayed model to switch among saved connections for this chat. The draft stays in place, and the preview refreshes before you send.

For a draft, choose **Edit draft** in the preview. Saving returns to the updated request so you can review the text and world info matches before sending.

The preview shows the history limit, how many older messages were omitted, and whether the earliest included message was shortened. It also shows how many messages you excluded explicitly. When the limit affects the request, open **Generation settings** to adjust it and return to the same preview.

## Run the macOS preview

On Apple silicon macOS, install a full JDK 21 and run `./gradlew :desktop:runLocal`. The task starts **RoleCard Preview** hidden so your current window keeps focus. Click **RoleCard Preview** in the Dock to show it. The preview uses `.local/macos-preview` and its own Keychain entries for this checkout, including when you reopen it from the Dock. Launch the installed app to use its existing chats and connections. Run `./gradlew :desktop:run` for interactive debugging, or `./gradlew :desktop:createDistributable` to build the app bundle without launching it.

Desktop chat files live in the app’s Application Support folder. The connection is stored in macOS Keychain. The same ZIP backup format moves conversations between Android and macOS.

### Opening templates

In a chat, choose **Chat settings → Manage chat → Save as opening template** and give the setup a name. When you have a saved template, **Start from a template** appears under **New chat options** on the chat list. Choose a template to start a new chat with the saved cast, player role, world books, generation settings, and model selection. Character chats use the usual opening selection when the card offers more than one greeting. Full-library ZIPs and local encrypted backups include opening templates. On restore, the same template is kept once and other templates with the same name get numbered names. ZIPs that include templates require library format version 9 support. Set up any needed models in **Model connection** on your new device.

Use a template’s menu to **Pin template**. Pinned entries appear first in the template list and under **Pinned templates** on the main chat list. Select a name there to start with its saved setup. If its saved model is unavailable, choose a model for the new chat or connect later.

Search by name when the template list grows. Open a template’s menu and choose **View setup** to see its characters, player role, attached world books, and model. The same menu lets you rename it. Future backups use the new name, and restoring the same template keeps the name already on the device.

In a template preview, use **My role** to choose a saved role or edit the name and description. The new chat and its opening use this role. The template keeps its saved role.

Open **Chat settings** in a template preview to swap or remove world books and choose a generation preset for the new chat. The template keeps its saved books and generation settings.

Open **Choose model** in the template preview to select a model for this chat. If the template’s model is unavailable on this device, RoleCard Tavern opens the same chooser before starting. You can also follow the default model or start the chat and connect a model later. This choice applies to the new chat.

In a group template, open **View setup → Choose an opening** to preview greetings from the saved cast, including group-only greetings. Apply an opening and start the chat to keep the speaker’s name on that first message. The template’s default speaker and reply order still apply. To use a greeting every time, open **Edit setup → Default opening** and save it for the template. In **View setup**, choose a different greeting or **I’ll write the first message** for one chat. A template without a default opens an empty group chat.

For a single-character template, choose a greeting or **I’ll write the first message** in **Edit setup → Default opening**, then save. The template opens directly with that choice the next time you use it. **View setup → Choose an opening** applies a different choice to one chat.

Use **Edit setup** from the template’s menu to update its saved role, world books, generation settings, or model. Choose **Save** to use the changes the next time you start a chat with that template.

Use **Speaking order** in **View setup** to pick or reorder the speakers for the new chat’s group rounds. To reuse that order in future chats, make the change in **Edit setup** and save. Clearing the order removes the group-round shortcut. The full cast and default speaker are still available.

To replace the whole template with a chat’s setup, open **Save as opening template → Update an existing template** from that chat. Select the template and confirm **Replace setup**.

### Reading settings

On Android you can also choose the system, light or dark appearance for conversations and their tools.

In a chat, open **Chat settings → Reading settings**. Preview three message text sizes and two line spacings, then choose **Save** to apply your choices to all chats on this device. They apply to sent messages and model replies, including Markdown and replies that are still streaming.

### Chapters and recaps

Open **Message actions → Add chapter** on a saved message. Give the chapter a title and optionally add what happened, how the characters relate, and any unresolved threads. Tap a chapter heading in the transcript to open its recap. **Chat settings → Chapters** opens the list near your reading position. You can search chapter titles and recap notes there. Select a title to jump to its message, or choose **View recap** to read the notes. **Edit chapter** and **Add recap to memory** open from the list and return you to it with your search intact. Review the recap alongside your existing memory before saving it as context for future replies.

When several chapters have recaps, choose **Select recaps for memory** in the chapter directory. Check the chapters you want across searches, then choose **Review memory**. The editor adds the selected recaps in story order after your existing notes. Cancel to return to the same selection, or save to use the updated notes in future replies.

From a chapter recap, choose **Branch from chapter end** to start a new chat that includes the conversation through that chapter’s last message. For a chapter without a recap, open **Chapter actions**. Use **Back to source chat** to go back to the original conversation and its draft.

In a chat with chapters, the shortcut below the header follows your reading position. Select it to open the current chapter in the directory or expand its recap. Closing the directory keeps your place in the chat.

Choose **Draft recap** in the chapter editor to summarize the text from the chapter marker up to the next chapter. This uses the chat’s selected model. Long chapters use the most recent text, and messages excluded from model context are skipped. Review or edit the three suggested fields, or restore your notes from before drafting. Choose **Save** to store the recap. **Save chapter and review memory** also opens the memory editor with the recap and your existing notes. Choose **Save** in that editor to use the updated memory in future replies.

Branches carry the chapters attached to their copied messages. Deleting a message removes its chapter. RoleCard Tavern ZIP backups that contain chapters use conversation format version 20.

### Read replies aloud

Open **Message actions → Read aloud** on a completed reply. Use **Pause**, **Resume**, or **Stop** above the message box. Playback resumes at the start of the interrupted passage. Playback uses an installed system voice and works for saved chats without a model connection. On Android, install an offline voice for the reply’s language if prompted.

While a translation is visible in the chat, **Message actions → Read translation aloud** plays it in the selected language using an installed voice. Switching the message back to its original text stops translation playback.

### Quick phrases

Open **Send options → Quick phrases** in a chat to create reusable text or save the current draft as a phrase. Choose a phrase to insert it at the cursor or replace selected text. At the end of the draft, the phrase starts on a new line. Choose **Append at end** to use a new line while editing earlier text. Search, edit, and remove phrases from the same list. Full RoleCard Tavern library backups include quick phrases. When you import a SillyTavern account backup, text entries in its Quick Replies sets become reusable phrases. [SillyTavern Quick Replies](https://docs.sillytavern.app/usage/st-script/#quick-replies-script-library-and-auto-execution)

### Send a picture

In a chat, open **Send options → Add images** and choose up to four PNG or JPEG files, each up to 20 MB. Check the thumbnails, remove individual images if needed, then send the message with or without text. You can also use **Add without reply** to save it without contacting a model. Choose a model that accepts images when asking for a reply. RoleCard Tavern sends the four most recent images that fit in the selected chat history, and **Request preview** shows which images are included. Images are resized to up to 1,536 pixels on the longest side and saved as JPEGs. Chat drafts and RoleCard Tavern ZIP backups preserve their images. Markdown exports include a text marker for images. [OpenAI image input](https://developers.openai.com/api/docs/guides/images-vision?api-mode=chat) · [Claude vision](https://platform.claude.com/docs/en/build-with-claude/vision) · [Gemini streaming content](https://aistudio.google.com/api-reference/generate-content/stream-generate-content)

While the app adds selected or pasted images, you can keep writing or switch chats. The images appear in the draft of the chat that received them. Send that draft once the images are ready.

With the chat input focused, press **⌘ Enter** on Mac or **Ctrl+Enter** on a physical Android keyboard to send. Enter starts a new line. Paste a copied image directly with **⌘ V** or **Ctrl+V**. Plain text still pastes into the draft.

Copy an image, then choose **Send options → Paste image** to attach it to the draft. On Android, use an app that copies PNG or JPEG image data to the clipboard. On Mac, you can also copy a single PNG or JPEG file in Finder. Pasting appends an image while there is room in the draft.

To correct an attachment on a sent player message, open **Message actions → Edit message**. Add images or replace and remove individual attachments alongside the text. A saved message needs either text or an image. Save the change in the current chat or save it to a new branch. **Send in new chat** uses the edited text and image for the request. The composer draft stays separate. RoleCard Tavern ZIP backups that contain a message with several images use conversation format version 17.

Tap an image in a conversation, the draft, or **Request preview** to enlarge it. Pinch or use **Zoom in** and **Zoom out**, then drag to inspect the enlarged image. Choose **Fit** to see the whole image again. On a keyboard, use **+**, **−**, **0**, and the arrow keys. Choose **Save image** to save a JPEG copy of the image used in the chat.

## Local encrypted backups

Open **Encrypted backups** from the chat list menu. Turn on **Automatic backup** for daily versions, or choose **Back up now**. The latest five versions contain chats, unsent drafts, saved character cards, world books, reusable roles, generation presets, quick phrases, and opening templates. Select a version to see its contents before restoring it. Choose **Back to backup history** to inspect another version. Choose **Choose chats to restore** to find conversations by title or saved group. Each row shows the message count and a short preview of the last message, if any. Choose **Preview** to read excerpts from the latest 20 messages. Returning to the list keeps your search and checked chats. You can show only archived chats, check items individually, or choose **Select all results**. Changing the search or filter keeps your selections. Restored chats appear as new copies and keep their drafts and archive status. A restored branch links to its source when both chats are selected.

Android checks periodically in the background when the device has enough storage and battery. A recent manual backup counts toward the daily interval. On macOS, RoleCard Tavern checks for a missed backup when it opens and while it remains running. These versions stay on the same device and use its Android Keystore or macOS Keychain. The app encrypts each version as it writes it. [Tink streaming encryption](https://developers.google.com/tink/streaming-aead)

To move an earlier version to another device, open it in **Encrypted backups**. Choose **Export this version as ZIP** for the full version, or select chats or library items and choose **Export ZIP** to pack just that selection. Selected chats include the drafts and settings saved in that version. Anyone with the ZIP can read its contents. On the destination device, open it with **Import chats**.

## Move a conversation

### Chatbox ZIP files

On Android or macOS, open **Chat settings → Import and export → Export to Chatbox** for one chat. For several, open **More chat actions → Export library backup → Export to Chatbox**. Select chats individually or use **Select all results**, then check the count and options. To include every chat, clear the search before selecting all.

Choose **Export ZIP**. In Chatbox, use the data import command and choose the intact `rolecard-chatbox-v2.zip`. Every export creates fresh IDs, so importing another export of a chat adds a copy. Keep the unencrypted file private.

- The ZIP carries chat titles, pinned and archived status, speaker names when available, messages in order and their stored JPEGs. RoleCard does not record a send time for each message. The export uses the chat’s last update for sorting.
- Other saved replies become Chatbox branches if **Keep other reply versions** is on. Alternate opening messages become history threads because there is no earlier message to branch from. Separate RoleCard story branches remain separate chats. Select each one you want.
- Messages excluded from context are omitted by default. If included, Chatbox may send them to the model. The ZIP leaves out drafts, cards, world books, memory, prompt settings, bookmarks, chapter markers and connection details. Use a RoleCard backup to keep those chat features.
- **Import chats** reads user and assistant text from Chatbox V2 and V3 ZIPs. It follows the active path of each thread. Attachments, unselected branches and other data that were never imported cannot be recreated by exporting back to Chatbox. Keep the source archive.

### SillyTavern and RoleCard files

Choose a single SillyTavern JSONL or chat backup ZIP under **Import chats**. Review the message count, up to 20 recent excerpts, and any attached character, world books, and unsent draft. Choose **Import as new chat** to save it.

If a JSONL chat references a world book that’s missing, the preview shows its name. Choose **Choose world book file** to attach the corresponding JSON to this chat, or import the chat as shown. The attachment is saved with the chat when you confirm.

When you open a single SillyTavern JSONL from the chat list, the preview preselects a card when exactly one saved card matches the solo speaker's name or nickname. Use **Change card** or **Remove card** before saving. **Choose a role card** lets you pick a character from your library or a card file manually. The imported messages, speaker names, and reply versions are preserved.

Open **Chat settings → Model and prompts → Scenario and prompts** to set the scene, example dialogue, or main system prompt for one conversation. A blank field uses the current speaker’s character card setting when available. Enter `{{original}}` in the main prompt to include the speaker’s regular prompt. Check the result in **Request preview**.

SillyTavern solo and group chats carry these three fields over in JSONL and account ZIP imports. RoleCard Tavern chat and library backups preserve them. To carry them back to SillyTavern, select **Include scenario and prompts** when exporting JSONL. Restoring a RoleCard Tavern backup with these fields requires support for conversation format version 15. [SillyTavern chat settings](https://github.com/SillyTavern/SillyTavern/blob/release/public/script.js#L8290)

Open **Chat settings → Model and prompts → Author’s note** to set a note for the current chat. Choose before the main prompt, after the scenario, or a depth and message role in chat history. Use frequency 0 to pause it, 1 to include it with every reply request, or a higher number to include it on each multiple of that many player messages. Check the effective note in **Request preview**. [SillyTavern Author’s Note](https://docs.sillytavern.app/usage/core-concepts/authors-note/)

Notes saved to individual SillyTavern chats carry over from JSONL files and account ZIPs. RoleCard Tavern chat and library backups preserve the note, including when paused. A conversation branch inherits its note. A new chat starts without one. To carry the note back to SillyTavern, turn on **Include author’s note** when exporting JSONL.

To move several chats at once, use **User Settings → Account → Download Backup** in SillyTavern. In RoleCard Tavern, open **Import chats** and select that ZIP by itself. Review the counts before importing. RoleCard Tavern adds character cards and reusable world books to the library, and adds solo and group transcripts as new conversations. When the same backup contains the matching files, imported chats include the original card, the chat’s linked world book, or the group’s speaker list. Chat text and reply versions are imported. Configure model connections separately. [SillyTavern account backup](https://docs.sillytavern.app/usage/user-settings/#account-management)

In the SillyTavern backup preview, open **Choose chats to import**, and search by title. Choose **Preview** to read recent message excerpts, then check the chats and choose **Import selected**. The selected chats carry their linked cards, world books, player roles, and group speakers. To bring over only standalone cards, saved world books, reusable roles, presets, and quick phrases, check **Only import library items** on the backup preview and choose **Import library items**. To import specific items, open **View library items** and select them by name or type.

Account-assigned tags are merged into the imported cards, keeping existing tags and their spelling. You can search and filter by those tags in the character library, and they stay with the card when you export it or back up the library. [SillyTavern character tag mapping](https://github.com/SillyTavern/SillyTavern/blob/release/public/scripts/tags.js#L613)

Named Chat Completion presets from the account ZIP appear in **Generation presets**. The import carries over valid values for temperature, output token limit, Top P, Frequency penalty, and Presence penalty. Review the preset count before restoring. Conflicting names are numbered, and a preset takes effect after you select it and save the generation settings. Model connections, prompt templates, and the new-chat defaults are configured separately. [SillyTavern preset fields](https://github.com/SillyTavern/SillyTavern/blob/release/public/scripts/openai.js#L289)

An account ZIP can also carry PNG and JPEG chat pictures. RoleCard Tavern restores up to four per message, placing the selected picture first when available and keeping the backup order for the others. The preview counts restored and skipped pictures, including pictures beyond the limit. Open an imported picture to zoom or save it. Character reply pictures are available in the transcript. Player pictures can be included in requests to models that support them. [SillyTavern message attachments](https://github.com/SillyTavern/SillyTavern/blob/release/public/scripts/chats.js#L186)

SillyTavern personas appear under **Characters → Saved roles** with their names and descriptions. A chat with a persona locked to it keeps that name as its current role and retains the original names on earlier messages. The chat also uses a description set to the standard prompt position. Descriptions at other positions stay available in Saved roles for you to apply. This import covers role text and explicit chat locks, with descriptions up to 2,000 characters. A compatible SillyTavern default persona becomes the default for future chats when the destination has none. [SillyTavern personas](https://docs.sillytavern.app/usage/core-concepts/personas/)

Open a chat and choose **Chat settings → Import and export → Export chat backup** to save a ZIP containing its title, messages and current card if present. Use **Import chats** on the home screen to review a ZIP and import it as a new conversation. You can also export the character card separately in its original format.

Choose **Chat settings → Import and export → Export Markdown** to save a readable transcript with the chat title, speakers, and currently selected replies. Each turn preserves its message Markdown.

Choose **Chat settings → Import and export → Export HTML (with images)** to save one web page with the selected replies, speaker names, Markdown formatting, and embedded chat pictures. The file opens offline in a browser. Images linked from message Markdown appear as descriptions.

Choose **Export library backup → Export entire library** to save chats, independently saved cards, reusable roles, and generation presets in one ZIP. On another device, open it with **Import chats**, review what is included, and choose **Restore**. Chats restore as new copies with their pinned status, archive status, and activity time. Saved cards, roles, and presets merge into the existing library. Identical copies are kept once. Presets with the same name and different settings get numbered names. A backup that includes presets requires a build with library format version 4 support. **Include unsent drafts and images** also works for full-library and selected-chat ZIPs.

To move your reusable library without chat history, choose **Export library backup → Export library items only**. The ZIP contains saved character cards, world books, opening templates, roles, generation presets, and quick phrases. Open it with **Import chats**, review the contents, and choose **Restore library items**.

In a ZIP or encrypted backup preview, choose **View library items** to search for independently saved cards, world books, opening templates, roles, generation presets, and quick phrases. Filter by type or search by name, then pick individual items or choose **Select all results**. Changing the search or type keeps your selections and shows how many selected items are outside the current results. **Clear selection** clears all checked items. Choose **Back** to return to the restore options. If the file changes after you review it, open the backup again to review the new contents.

You can switch chats, search saved messages, and write text drafts while RoleCard Tavern exports a chat or a library backup. Send messages and edit saved content after the export finishes.

After you confirm a RoleCard Tavern library restore or a SillyTavern account backup import, the app shows how many chats, character cards, and opening templates it has processed. Choose **Run in background** to browse chats, find messages, and write drafts. Tap the status button to reopen the progress dialog. You can cancel before it saves to the library and retry with the same backup. Sending and editing saved content resume once the restore ends.

After restoring one chat, choose **Open chat** in the confirmation message. For several chats, choose **View chats** to find the new copies by title, including archived chats. **Recent imports and restores** in the conversation list menu shows the chats added by the latest successful import or restore, including a single chat import. The list is available after restarting RoleCard Tavern.

Whole-library exports also include saved world books. On restore, books with the same name and different contents get numbered names. Restoring saved world books requires library format version 5 support.

Choose **Export library backup → Choose chats to export** to pack several specific chats, including archived chats, into one ZIP. Search by title to find chats. Selections stay checked when the search changes. The ZIP contains the selected chats and their attached cards and chat settings. Restore it through **Import chats**.

Open a RoleCard Tavern library ZIP through **Import chats**, then choose **Choose chats to restore** to find chats by title or group. Check the message count or choose **Preview** to read recent messages before restoring a chat. Use **Only archived** when the backup contains both regular and archived chats. Each chat keeps its attached settings, its archived status, and any draft included in the ZIP. Related branches stay linked when restored together. Choose **Restore** on the main preview to bring everything over. To restore the library items alone, check **Only restore library items** and choose **Restore library items**. The same choice is available in mixed encrypted backup previews.

**Import chats** also opens SillyTavern solo and group JSONL files up to 8 MB, preserving message order and reply alternatives. To continue with a character, choose **Import SillyTavern chat** in the menu beside its card in **Characters**. You can also choose **Chat settings → Import and export → Import SillyTavern chat** in a character conversation. Each file creates a new conversation using the selected card and the filename as the title. Standalone JSONL import skips system rows and attachments.

A standalone JSONL import keeps the player name from the file. If the file names a world book that is already saved in RoleCard Tavern, the new chat gets its own copy. When you import from an existing character chat, its configured player name and primary world book take precedence.

If the SillyTavern chat has a saved summary, the JSONL and account ZIP imports put it in **Chat settings → Conversation memory**. You can edit it there before continuing. RoleCard Tavern keeps up to 4,000 characters of the summary. This uses the summary already in the file. [SillyTavern Summarize](https://docs.sillytavern.app/extensions/summarize/)

A group transcript opens as a conversation with its original speaker names and selected replies. You can read it as imported or continue with one selected character card. The card guides new replies, and the model receives the historical speaker labels. [SillyTavern chat files](https://docs.sillytavern.app/usage/core-concepts/chatfilemanagement/#export-as-jsonl)

When you import a standalone group JSONL, the preview shows how many speakers were matched to saved cards by name or nickname. Each match must identify a single saved card. When several cards match or the source uses the same name for different avatars, choose the card yourself in **Review group speakers**. You can also replace or skip a suggested card there. Importing preserves the original messages, speaker names, and reply versions. The first matched or selected speaker replies by default unless you also choose a separate role card. If the suggested cards exceed the settings limit together, choose fewer cards in the review or import the chat history.

After importing the group’s cards into **Characters**, open the speaker picker and select **Recover speakers from history**. The app suggests a card when the speaker name or nickname has one match. Choose a card manually or skip a speaker, then confirm to add the selected cards to this chat’s speaker list. The transcript keeps its original names and messages.

In a chat with saved speakers, type `@` at the beginning of the draft or choose **Send options → Address a speaker**. Choose a name from the suggestions or type a full address such as `@Neri: Where is the map?`. If several speakers share a name, choose one of the suggested names before sending. The app replaces the address and keeps what you typed after it. When the names are identical, use **Choose next speaker** to select a card. **Request preview** uses the chosen speaker for the draft. The address stays in the message, and the chat keeps its default speaker. A manually selected next speaker takes priority.

In a chat with at least two available characters, use **Send options → Let several characters reply**. Tap characters in the order you want them to speak. This chat’s character and saved speakers are available. In a long roster, search by name, nickname, or tag. Searching keeps your selections and shows how many are outside the results. Clear the search to see and reorder the full round. Choose **Start round** to generate one reply per selected character. With a draft in the composer, **Send draft and start** sends it once before the characters reply. If the chat already has model history, check **Keep draft and reply to chat**, then choose **Start round**. The characters continue from the saved messages, and your draft text and images stay in the composer. Each reply sees the earlier replies in the round. Tap **Stop** at any time. The conversation keeps finished replies, along with any reply text saved on interruption.

Choose **Preview first request** after selecting the speaking order. Review the first character’s prepared messages and included world info, then start the round or go back to the same order. Later characters also receive replies already written in this round.

If a round stops, a model request fails, or the app closes during generation, the chat shows who is still scheduled to reply. Choose **Resume round** to continue in that order. If another model is saved, use **Switch model and resume** to pick it for this chat and continue the remaining turns. Use **Adjust remaining speakers** to reorder or skip characters in this round. Saving the adjustment keeps the round paused, along with your draft and the order you saved for future rounds. Choose **End round** and confirm to skip all remaining turns. Any partial reply already saved stays in the transcript. You can extend it with **Continue reply** before resuming. Reopen the chat on the same device to pick up the round when you’re ready.

Speakers who share a nickname are shown by full name in the speaking order and when you resume a round. Cards that still share a name get numbered labels that stay with their cards as you rearrange the order.

The selected characters appear in speaking order. Use the up and down buttons to move them. Choose **Save order** to keep the list for later while leaving the draft in the composer. A newly created group starts with the order you chose when creating it. The send options show the names in order under **Reply in saved order**, or **Send and reply in saved order** when a draft is ready. Use that action to start the round directly. To use the saved order while keeping a draft, open **Let several characters reply** and check **Keep draft and reply to chat**. To remove the saved order, clear the selection and choose **Remove saved order**. Removed speakers drop out of the saved order, which is included in chat ZIP backups.

Select the speaker name above the message box to choose who answers next. Your draft stays in the message box while you choose. If the composer does not show a speaker, open **Chat settings → Characters and speakers → Choose next speaker**. Pick a card from the library or open a card file. The selected name appears above the composer and **Request preview** uses that character’s settings for new replies. Send your message or, if the chat already has model history, choose **Reply now**. With a draft in the composer, open the speaker’s **Options**. Choose **Reply to last message** for an unanswered message, or **Generate next reply** after an assistant reply. Both leave the draft in the composer. The response is saved under the selected name, and the one-reply selection clears. If generation fails before any reply is saved, retry uses the selected character.

In the speaker bar, choose **Options → Keep this speaker** to use the selected character for subsequent new replies in this chat. You can still choose a different character for one reply. After that reply, the previous speaker returns. Use **Options → Restore default speaker** to switch back to the chat’s character or assistant. The setting survives restarting the app and is included in version 9 ZIP backups.

To keep several guests handy, choose **Options → Save to speaker list** after selecting a guest. **Saved speakers** opens the list beside the composer, including characters who have yet to reply. Pick a speaker for one turn. Removing a list entry keeps past replies and the current speaker. The list survives restarting the app and is included in version 10 chat ZIPs.

Open **Chat settings → Characters and speakers → Manage speakers**, or use **Manage speakers** in the speaker options. Add several cards, remove speakers, and choose who replies by default. Select **Save** to apply the changes together. If you remove the current default in this editor, choose a replacement or use the original character or assistant. Previous replies, their alternatives, and your draft stay in the chat.

**Spoke in this chat** lists characters who have replied with saved settings, with a line from their most recent reply. To use the settings from a particular reply, choose **Message actions → Use as next speaker** on that reply. Both actions work after the card is edited or removed from the library and keep your current draft.

When a guest reply is saved, the conversation keeps the card settings it used. Continue or regenerate that reply with the same settings, even after changing the library card. These settings travel in version 8 chat ZIPs and require a build that supports that version to restore.

Use **Import chats** to select several individual chat ZIPs and JSONL files, or open several JSONL files with the same character. Review the filenames, uncheck any you want to leave out, and choose **Import selected**. Successful imports are saved as new conversations. When several chats import successfully, their searchable list opens automatically. If any files were skipped, review the reasons first, then choose **Open chat** or **View chats**, depending on how many were imported. **Open chat** also appears when you import just one selected file from the batch. Open a whole-library ZIP on its own to review and confirm the restore.

When importing several files from the chat list, the review shows the saved card matched to each solo JSONL and how many group speakers have a unique saved-card match. Each chat gets its own role card or speaker list. Turn off **Use matched role cards** to import the JSONL transcripts without applying the suggested cards. If a reviewed speaker or matched card changes before you confirm, the results mark that file for another review.

On Android, open a RoleCard Tavern ZIP backup or SillyTavern JSONL chat with **RoleCard Tavern** from a file manager, or select the app in the system sharing menu. Review and confirm single chats before saving them as new conversations. Library ZIPs restore through the same process as importing from the home screen.

To move a conversation to SillyTavern, choose **Chat settings → Import and export → Export SillyTavern solo chat**, then import the JSONL under the intended character in SillyTavern. The file contains the message text, selected replies, and alternatives. It follows the single-character layout and stores historical speaker names in extra metadata. RoleCard Tavern restores these names when reimporting the file. Export the character card separately if you need it there. [SillyTavern chat import](https://github.com/SillyTavern/SillyTavern/blob/release/src/endpoints/chats.js)

When exporting either SillyTavern JSONL format, select **Include conversation memory** if you want the saved notes to become the summary in SillyTavern. The box starts unchecked each time. In a single-message export, SillyTavern can read the summary when you reopen the chat after adding a second message. [SillyTavern summary storage](https://github.com/SillyTavern/SillyTavern/blob/release/public/scripts/extensions/memory/index.js)

For a conversation with named speakers, choose **Export SillyTavern group chat** in the same menu. Each message carries its speaker name, including player messages, and the file preserves the selected and alternative replies. Open the intended group in SillyTavern and use **Manage chat files** to import the JSONL. Set up the character cards and group members in SillyTavern. [SillyTavern chat files](https://docs.sillytavern.app/usage/core-concepts/chatfilemanagement/)

Backups contain the conversation text. They omit the connection profile and API key. Keep them somewhere you trust.

## Repository and local data

This is a public repository. Source, documentation, and fictional test fixtures belong here. Keep real cards, chat history, backups, and private notes in an ignored `.local/` directory or outside the checkout. Keep credentials and Android signing material in local secret storage or a CI secret store. See [repository instructions](../AGENTS.md).
