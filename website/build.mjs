import { createHash } from 'node:crypto'
import { mkdir, readFile, writeFile } from 'node:fs/promises'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { en, zh } from './copy.mjs'
import { icon, escapeHtml as esc } from './elements.mjs'
import { device, screens, renderGallery, lightbox } from './journey.mjs'
import { renderExperience, renderMigration } from './experience.mjs'
import { currentPreview, project, renderDownloads, validateRelease } from './distribution.mjs'

// Set each platform independently, only after publishing and verifying its assets.
// The website build never publishes files or invokes a signing workflow.
const release = {
  android: null,
  macos: null,
}
for (const [platform, item] of Object.entries(release)) validateRelease(platform, item)
const args = process.argv.slice(2)
const preview = args.includes('--with-builds') ? currentPreview() : null
const root = fileURLToPath(new URL('.', import.meta.url))
const output = resolve(args.find(arg => !arg.startsWith('--')) ?? resolve(root, 'dist'))

const resources = [
  'styles.css', 'demo.js', 'assets/icon.png', 'assets/harbor.webp', 'assets/harbor-night.webp',
  'assets/preview-template.webp',
]
for (const { locale } of [zh, en]) {
  for (const id of [...screens, 'mac']) {
    for (const mode of ['day', 'night']) resources.push(`assets/screens/${locale}-${id}-${mode}.webp`)
  }
}

async function emit(file, contents) {
  const destination = resolve(output, file)
  await mkdir(dirname(destination), { recursive: true })
  await writeFile(destination, contents)
}

const versions = new Map()
await Promise.all(resources.map(async filename => {
  const bytes = await readFile(resolve(root, 'public', filename))
  if (!bytes.length) throw new Error('Empty asset ' + filename)
  versions.set(filename, createHash('sha256').update(bytes).digest('hex').slice(0, 12))
  await emit(filename, bytes)
}))

const sections = ['screens', 'experience', 'connect', 'get', 'faq']

function render(t) {
  const chinese = t.locale === 'zh'
  const relative = chinese ? './' : '../'
  const other = chinese ? 'en/' : '../'
  const asset = name => {
    if (!versions.has(name)) throw new Error('Unknown site asset ' + name)
    return relative + name + '?v=' + versions.get(name)
  }
  const docs = name => project + '/blob/main/docs/' + name + (chinese ? '.zh-CN' : '') + '.md'
  const migrationLink = docs('USER-GUIDE') + (chinese ? '#迁移会话' : '#move-a-conversation')
  const logo = `<a class="brand" href="#top"><img alt="" width="36" height="36" src="${asset('assets/icon.png')}">
    <span>${t.product}</span>${chinese ? '<small lang="en">RoleCard Tavern</small>' : ''}</a>`
  const nav = sections.map((key, i) => `<a href="#${key}">${t.sections[i]}</a>`).join('')
  return `<!doctype html>
<html lang="${t.lang}" id="top">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <meta name="description" content="${esc(t.summary)}">
  <meta property="og:title" content="${esc(t.title)}">
  <meta property="og:description" content="${esc(t.summary)}">
  <meta property="og:type" content="website">
  <meta property="og:locale" content="${chinese ? 'zh_CN' : 'en_US'}">
  <meta name="color-scheme" content="light dark">
  <meta name="theme-color" media="(prefers-color-scheme: light)" content="#fcf9f5">
  <meta name="theme-color" media="(prefers-color-scheme: dark)" content="#211d20">
  <title>${esc(t.title)}</title>
  <link rel="alternate" hreflang="zh-CN" href="${relative}">
  <link rel="alternate" hreflang="en" href="${relative}en/">
  <link rel="icon" type="image/png" href="${asset('assets/icon.png')}">
  <script>
    try {
      const theme = localStorage.getItem('rolecard.theme')
      if (theme === 'day' || theme === 'night') document.documentElement.dataset.theme = theme
    } catch {}
  </script>
  <link rel="stylesheet" href="${asset('styles.css')}">
  <script defer src="${asset('demo.js')}"></script>
</head>
<body>
  <a class="skip" href="#main">${t.skip}</a>
  <header class="site-header">
    <div class="shell masthead">
      ${logo}
      <nav id="navigation" aria-label="${t.nav}">${nav}</nav>
      <div class="tools">
        <a class="language" href="${other}" lang="${chinese ? 'en' : 'zh-CN'}">${icon('globe')}${t.alternate}</a>
        <button type="button" id="theme" aria-label="${t.changeTheme}" title="${t.changeTheme}">${icon('moon')}${icon('sun')}</button>
        <a class="source" href="${project}" aria-label="${t.source}" title="${t.source}">${icon('code')}<span>GitHub</span></a>
        <button type="button" class="nav-toggle" aria-expanded="false" aria-controls="navigation"
          aria-label="${t.menu}" data-open="${t.menu}" data-close="${t.closeMenu}">${icon('menu')}${icon('close')}</button>
      </div>
    </div>
  </header>
  <main id="main">
    <section class="hero" aria-labelledby="title">
      <picture class="panorama" data-day="${asset('assets/harbor.webp')}" data-night="${asset('assets/harbor-night.webp')}">
        <source media="(prefers-color-scheme: dark)" srcset="${asset('assets/harbor-night.webp')}">
        <img src="${asset('assets/harbor.webp')}" alt="" width="2048" height="768" fetchpriority="high">
      </picture>
      <div class="shell hero-inner">
        <div class="pitch">
          <p class="eyebrow">${icon('star')}${t.kicker}</p>
          <h1 id="title">${t.headline[0]} <em>${t.headline[1]}</em></h1>
          <p class="intro">${t.intro}</p>
          <div class="cta">
            <a class="button primary" href="#android">${icon('phone')}${t.androidCta}</a>
            <a class="button quiet" href="#macos">${icon('desktop')}${t.macCta}</a>
          </div>
          <p class="platform-note">${!release.android && !release.macos ? t.preview + ' · ' : ''}${t.platformNote}</p>
        </div>
        <div class="product">
          ${device('mac', t, asset, true)}
          ${device('home', t, asset, true)}
        </div>
      </div>
    </section>
    ${renderGallery(t, asset)}
    ${renderExperience(t)}
    ${renderMigration(t, asset, migrationLink)}
    ${renderDownloads(t, release, preview, docs)}
    <section class="shell section questions" id="faq" aria-labelledby="questions-title">
      <h2 id="questions-title">${t.sections.at(-1)}</h2>
      <div>${t.questions.map(([title, answer]) => `<details><summary>${title}${icon('plus')}</summary><p>${answer}</p></details>`).join('')}</div>
    </section>
  </main>
  <footer>
    <div class="shell footer-inner">
      <div>${logo}<p>${t.independent}</p></div>
      <div class="footer-links">
        <a href="${docs('USER-GUIDE')}">${t.docs}</a>
        <a href="${project}">${t.source} ${icon('out')}</a>
        <a href="#top">${t.top} ${icon('arrow')}</a>
      </div>
    </div>
  </footer>
  ${lightbox(t)}
</body>
</html>
`
}

await emit('index.html', render(zh))
await emit('en/index.html', render(en))
