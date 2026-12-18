# RoleCard Tavern website

English | [简体中文](README.zh-CN.md)

The website describes the Android and Apple silicon Mac development previews. The default route is Simplified Chinese and the English route is `/en/`. The sample conversations are fictional and run locally in the browser. The site links to GitHub Releases for public installers.

From this directory, build the static files with Node.js 22 or later.

```sh
node build.mjs
python3 -m http.server 4190 --bind 127.0.0.1 --directory dist
```

Deploy `dist/` to VibeDrop. The build copies only the website assets. To keep the existing address, use the existing site slug with `--slug`. Keep account credentials and deployment records outside tracked files. [VibeDrop CLI guide](https://vibedrop.cc/skill.md)

```sh
vibedrop deploy ./dist --unlisted --title "罗卡 · RoleCard Tavern"
```

The launcher icon is rendered from the app's Android icon. The hero illustration uses built-in ImageGen with an original timber-and-stone tavern on a rainy cobbled lane at midnight. The prompt specifies amber light from an arched window and an open door, dark plum shadows, wet cobblestones, and painterly editorial realism without lettering or recognizable designs. The optimized site asset is [tavern-night.webp](public/assets/tavern-night.webp).

The feature showcase uses a fictional lighthouse story. The experience gallery presents five website interface concepts using HTML previews and original ImageGen backdrops. The art prompts depict a lamplit book for reading, original illustrated cards for templates, a tabbed travel journal for chapters, a brass lens on a nautical chart for lore tests, and a locked archive chest for backups. The resulting WebP files are in [public/assets](public/assets). The reading and keyword examples run entirely in the browser against fictional text and preset outcomes.
