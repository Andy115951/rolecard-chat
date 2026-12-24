# RoleCard Tavern website

English | [简体中文](README.zh-CN.md)

This static site serves Simplified Chinese at `/` and English at `/en/`. The five-screen gallery and the Mac window use captures of the running app. The typography and world book examples use fictional text and simple keyword matches in the browser. They do not contact a model.

## Build and check

Use Node.js 22 or later from this directory. No package installation is required.

```sh
node --test test.mjs
node build.mjs
python3 -m http.server 4190 --bind 127.0.0.1 --directory dist
```

The offline build links to successful **Verify previews** runs on `main`. For deployment, use an authenticated GitHub CLI and a fresh directory. This reads public build metadata and checks both artifact names, sizes and expiration times. The site links to the run and shows the ZIP names. After the first ZIP expires the interactive page falls back to the successful builds list. The list is also permanently linked below the cards.

```sh
out="$(mktemp -d)"
node build.mjs "$out" --with-builds
```

Review both routes in light and dark mode at mobile and desktop widths. Check the gallery, keyboard navigation, reading controls, lore matches and both GitHub links. Deploy only that verified directory to the existing unlisted VibeDrop site. Keep the deployment record, login and site identifier outside Git. [VibeDrop CLI guide](https://vibedrop.cc/skill.md)

```sh
vibedrop deploy "$out" --slug "${VIBEDROP_SLUG:?Set the existing site slug}" --unlisted --title "罗卡 · RoleCard Tavern"
```

## Downloads and assets

Both `release` entries in [build.mjs](build.mjs) default to `null`. Test builds require a GitHub sign-in and expire after 14 days. For a future published installer, set the corresponding `version`, `tag`, `published` (UTC date), `url` and `sha256`. The build checks the public release metadata and digest with GitHub CLI before adding an installer link. It never signs or publishes application packages.

The launcher icon comes from the Android app. [Screens](public/assets/screens) contains 24 WebP captures of fictional Mistport conversations, characters and settings across both languages and themes. Use isolated sample data for replacements. Strip metadata and check all screens for private information before committing.

The two original ImageGen panoramas show the same engraved harbor at dawn and by lantern light, with a lighthouse, sailing ships and a watercolor sky. The migration illustration reuses an earlier original character-card image. Only the assets selected in [build.mjs](build.mjs) are copied into a fresh output directory.
