# Public preview checklist

English | [简体中文](PUBLIC-PREVIEW-CHECKLIST.zh-CN.md)

- [ ] Record Android and macOS first-chat steps and dialog counts. Check first chat with a single model, then continue from a single card, a group JSONL, and an older chat ZIP. Check dialog focus and the reduced-motion setting. [Acceptance flows](DEVELOPMENT.md#first-chat-and-imported-chat-acceptance)
- [ ] Attach the before-and-after frame timing results for the same fictional long chat on both platforms. Include the device, refresh rate, animation settings, streaming cadence, and actions used in the comparison. [Motion and responsiveness](DEVELOPMENT.md#motion-and-interaction-responsiveness)
- [ ] Run Android and desktop test suites on the candidate commit. Verify APK install or upgrade and the arm64 DMG, signature, and checksums. Review Android signing continuity and Mac distribution signing and notarization before public downloads. [Packaging](DEVELOPMENT.md#package-a-preview)
- [ ] Review the complete change from `main`, including commits, fixtures, screenshots, logs and packaged files. Keep real chats and cards, credentials, private endpoints, and signing material in local storage or CI secrets. Review both language versions of the public docs and link installation instructions. [Repository rules](../AGENTS.md)
- [ ] Record the candidate commit and provide the APK and DMG with checksums. Include the measured paths, any remaining device-specific findings, and the release notes in the draft PR. Get the maintainer’s approval before publishing or merging.
