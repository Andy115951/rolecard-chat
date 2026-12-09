import { createHash } from 'node:crypto'
import { cp, mkdir, readFile, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { journeyFor, renderShowcase } from './journey.mjs'
import { renderExperience, experienceAssets } from './experience.mjs'

const root = fileURLToPath(new URL('.', import.meta.url))
const output = resolve(process.argv[2] ?? resolve(root, 'dist'))
const project = 'https://github.com/Andy115951/rolecard-chat'
const assetNames = ['styles.css', 'demo.js', 'assets/icon.png', 'assets/tavern-night.webp', ...experienceAssets]
const assetVersions = new Map(await Promise.all(assetNames.map(async name => {
  const contents = await readFile(resolve(root, 'public', name))
  if (!contents.length) throw new Error(`Empty site asset: ${name}`)
  return [name, createHash('sha256').update(contents).digest('hex').slice(0, 12)]
})))
const versioned = (name) => `${name}?v=${assetVersions.get(name)}`

const copy = {
  zh: {
    lang: 'zh-CN', otherPath: 'en/', otherLabel: 'English', prefix: './',
    product: '罗卡', subname: 'RoleCard Tavern', navLabel: '主导航', skip: '跳到内容',
    features: '功能', get: '获取罗卡', github: 'GitHub 项目',
    category: '本地角色聊天',
    line1: '开一段对话，', line2: '写一段故事。',
    intro: '导入角色卡进入一段故事，或从一句话开始自由聊天。接上自己的模型，聊天记录留在你的设备上。',
    featuresLink: '探索功能', platforms: 'Android · Apple 芯片 Mac · 开发预览',
    demo: '对话示例', demoTitle: '雨夜酒馆', demoCharacter: '旅人', sampleLabel: '切换对话示例',
    examples: [
      { label: '初次相遇', prompt: '外面的雨还没停。这里有空位吗？', reply: '“窗边还有一个位子。”旅人往里挪了挪，“坐吧。桌上的地图还没看完，也许你正好看得懂。”' },
      { label: '推进故事', prompt: '地图上这个红圈，是哪里？', reply: '旅人把灯拨亮：“一座废弃的灯塔。昨晚，我又看到塔顶的灯亮了。”' },
      { label: '另开一段', prompt: '如果这是个新故事，我们从哪儿开始？', reply: '“从退潮开始吧。等潮水落下，你会在码头下面发现一扇从来没有打开过的门。”' },
    ],
    featureTitle: '用你喜欢的方式开聊。',
    cards: [
      ['cards', '角色卡', '导入角色卡、选择开场，也能让多个角色出现在同一场对话里。'],
      ['world', '世界书与记忆', '导入酒馆世界书，按关键词把地点、人物和规则带进对话。同一会话可附加多本世界书，也能加入会话记忆和作者备注。'],
      ['chat', '自由聊天', '没有卡也能直接聊。支持 DeepSeek 等常用供应商，也可配置兼容的 API。'],
      ['archive', '本地档案', '保存在设备上的会话、草稿和角色卡，支持搜索、分支和导出备份。'],
    ],
    downloadTitle: '在你的设备上开聊。',
    downloadIntro: '公开的 Android 安装包会列在发布页。开发测试版可以从构建记录下载。',
    android: 'Android', androidText: 'Android 8.0 及以上',
    mac: 'macOS', macText: 'Apple 芯片 Mac',
    releases: '查看 Android 发布', testBuilds: '查看测试构建', aboutTitle: '使用前了解一下',
    faq: [
      ['需要什么才能让模型回复？', '准备一个你有权使用的模型 API。你可以选择内置供应商，或输入自己的服务地址、模型 ID 和 API 密钥。模型费用和用量按所选供应商的规则计算。'],
      ['聊天记录保存在哪里？', '聊天记录和草稿保存在设备上。生成回复时，应用会把请求所需的上下文发送给你配置的模型服务。官网的对话示例使用虚构内容。'],
    ],
    footer: '受 SillyTavern 启发的独立项目。',
    description: '罗卡是适用于 Android 和 Apple 芯片 Mac 的本地角色聊天应用。支持角色卡、世界书、自由聊天和自选模型。',
  },
  en: {
    lang: 'en', otherPath: '../', otherLabel: '简体中文', prefix: '../',
    product: 'RoleCard Tavern', subname: '罗卡', navLabel: 'Main navigation', skip: 'Skip to content',
    features: 'Features', get: 'Get RoleCard Tavern', github: 'GitHub project',
    category: 'Local roleplay chat',
    line1: 'Start a chat.', line2: 'Write a story.',
    intro: 'Bring a character card or start with a line of your own. Connect a model you trust and keep your chat history on your device.',
    featuresLink: 'Explore features', platforms: 'Android · Apple silicon Mac · Development preview',
    demo: 'Sample conversation', demoTitle: 'The Rainy Tavern', demoCharacter: 'Traveler', sampleLabel: 'Choose a sample conversation',
    examples: [
      { label: 'First meeting', prompt: 'The rain hasn’t let up. Is that seat taken?', reply: '“The window seat is free.” The traveler moves over. “I can’t make sense of this map. Perhaps you can.”' },
      { label: 'Follow the story', prompt: 'What’s the red circle on the map?', reply: 'The traveler turns up the lamp. “An abandoned lighthouse. Last night, I saw the light at the top come on again.”' },
      { label: 'Start another', prompt: 'If this is a new story, where do we begin?', reply: '“At low tide. When the water goes out, you’ll find a door beneath the pier that’s never been opened.”' },
    ],
    featureTitle: 'Make the conversation yours.',
    cards: [
      ['cards', 'Character cards', 'Import a card, choose an opening, or bring several characters together in a group chat.'],
      ['world', 'World books & memory', 'Import SillyTavern lorebooks and bring places, people, and rules into context when keywords match. Attach multiple books to a chat and add story memory or an author’s note.'],
      ['chat', 'Free chat', 'Start a conversation without a card. Use a built-in provider such as DeepSeek or configure a compatible API.'],
      ['archive', 'Local history', 'Keep chats, drafts, and cards on your device. Search your history, branch a conversation, or export a backup.'],
    ],
    downloadTitle: 'Start on your device.',
    downloadIntro: 'Public Android installers appear on GitHub Releases. Development builds are available from the build runs.',
    android: 'Android', androidText: 'Android 8.0 or later',
    mac: 'macOS', macText: 'Apple silicon Mac',
    releases: 'Android releases', testBuilds: 'Test builds', aboutTitle: 'Before you start',
    faq: [
      ['What do I need for model replies?', 'You need access to a model API. Choose a built-in provider or enter your own service address, model ID, and API key. Your provider handles usage and billing.'],
      ['Where are my conversations stored?', 'Chats and drafts are stored on your device. When you ask for a reply, the app sends the context needed for that request to your configured model provider. This website uses fictional chats for its examples.'],
    ],
    footer: 'An independent project inspired by SillyTavern.',
    description: 'RoleCard Tavern is a local-first roleplay chat app for Android and Apple silicon Macs, with character cards, world books, free chat, and your choice of model.',
  },
}

const chars = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }
const escape = (text) => text.replace(/[&<>"]/g, (char) => chars[char])
function render(t) {
  const e = escape
  const relative = t.prefix
  const asset = name => relative + versioned(name)
  const first = t.examples[0]
  const story = journeyFor(t.lang)
  return `<!doctype html>
<html lang="${t.lang}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="theme-color" content="#21191c">
  <title>${e(t.product)} · ${e(t.category)}</title>
  <meta name="description" content="${e(t.description)}">
  <meta property="og:title" content="${e(t.product)} · ${e(t.category)}">
  <meta property="og:description" content="${e(t.description)}">
  <meta property="og:type" content="website">
  <link rel="alternate" hreflang="zh-CN" href="${relative}">
  <link rel="alternate" hreflang="en" href="${relative}en/">
  <link rel="icon" href="${asset('assets/icon.png')}" type="image/png">
  <link rel="stylesheet" href="${asset('styles.css')}">
  <script src="${asset('demo.js')}" defer></script>
</head>
<body>
  <a class="skip-link" href="#main">${e(t.skip)}</a>
  <header class="site-header">
    <div class="shell bar">
      <a class="brand" href="${relative}${t.lang === 'en' ? 'en/' : ''}">
        <img src="${asset('assets/icon.png')}" alt="" width="38" height="38">
        <span>${e(t.product)}<small>${e(t.subname)}</small></span>
      </a>
      <nav aria-label="${e(t.navLabel)}">
        <a class="nav-features" href="#features">${e(t.features)}</a>
        <a class="nav-experience" href="#experience">${e(story.nav)}</a>
        <a class="nav-releases" href="#get">${e(t.get)}</a>
        <a class="language" href="${t.otherPath}" lang="${t.lang === 'en' ? 'zh-CN' : 'en'}">${e(t.otherLabel)}</a>
      </nav>
    </div>
  </header>
  <main id="main">
    <section class="hero" aria-labelledby="title">
      <div class="shell hero-grid">
        <div class="hero-copy">
          <p class="category"><span aria-hidden="true"></span>${e(t.category)}</p>
          <h1 id="title">${e(t.line1)}<br><em>${e(t.line2)}</em></h1>
          <p class="hero-intro">${e(t.intro)}</p>
          <div class="hero-actions">
            <a class="button primary" href="#get">${e(t.get)} <span aria-hidden="true">↓</span></a>
            <a class="button quiet" href="#features">${e(t.featuresLink)}</a>
          </div>
          <p class="platforms">${e(t.platforms)}</p>
        </div>
        <div class="stage">
          <img class="hero-photo" src="${asset('assets/tavern-night.webp')}" alt="" width="1280" height="854" fetchpriority="high">
          <section class="demo" aria-labelledby="demo-title">
            <div class="demo-header">
              <div class="avatar" aria-hidden="true">✦</div>
              <div>
                <h2 id="demo-title">${e(t.demoTitle)}</h2>
                <p>${e(t.demo)}</p>
              </div>
            </div>
            <div class="dialogue" aria-live="polite" aria-atomic="true">
              <p class="say user" data-prompt>${e(first.prompt)}</p>
              <div class="say reply"><span>${e(t.demoCharacter)}</span><p data-reply>${e(first.reply)}</p></div>
            </div>
            <div class="sample-controls" aria-label="${e(t.sampleLabel)}" role="group" hidden>
              ${t.examples.map(({label, prompt, reply}, i) => `<button type="button" aria-pressed="${i === 0}" data-prompt="${e(prompt)}" data-reply="${e(reply)}">${e(label)}</button>`).join('\n              ')}
            </div>
          </section>
        </div>
      </div>
    </section>
    <section class="features section" id="features" aria-labelledby="features-title">
      <div class="shell">
        <div class="feature-heading">
          <h2 id="features-title">${e(t.featureTitle)}</h2>
          <a href="#showcase">${e(story.jump)} <span aria-hidden="true">↓</span></a>
        </div>
        <div class="feature-grid">
          ${t.cards.map(([icon, title, desc]) => `<article class="feature">
            <div class="feature-icon shape-${icon}" aria-hidden="true"><span></span></div>
            <h3>${e(title)}</h3><p>${e(desc)}</p>
          </article>`).join('\n          ')}
        </div>
      </div>
    </section>
    ${renderShowcase(story, e)}
    ${renderExperience(t.lang, asset, e)}
    <section class="download section" id="get" aria-labelledby="get-title">
      <div class="shell download-panel">
        <div>
          <h2 id="get-title">${e(t.downloadTitle)}</h2>
          <p>${e(t.downloadIntro)}</p>
          <div class="download-actions">
            <a class="button primary" href="${project}/releases">${e(t.releases)} <span aria-hidden="true">↗</span></a>
            <a class="button quiet" href="${project}/actions/workflows/verify-previews.yml">${e(t.testBuilds)}</a>
          </div>
        </div>
        <dl class="device-list">
          <div><dt>${e(t.android)}</dt><dd>${e(t.androidText)}</dd></div>
          <div><dt>${e(t.mac)}</dt><dd>${e(t.macText)}</dd></div>
        </dl>
      </div>
    </section>
    <section class="faq section" aria-labelledby="about-title">
      <div class="shell faq-grid">
        <h2 id="about-title">${e(t.aboutTitle)}</h2>
        <div>
          ${t.faq.map(([question, answer]) => `<details><summary>${e(question)}</summary><p>${e(answer)}</p></details>`).join('\n          ')}
        </div>
      </div>
    </section>
  </main>
  <footer>
    <div class="shell footer-row">
      <div><strong>${e(t.product)}</strong><p>${e(t.footer)}</p></div>
      <a class="footer-link" href="${project}">${e(t.github)} <span aria-hidden="true">↗</span></a>
    </div>
  </footer>
</body>
</html>
`
}

await mkdir(resolve(output, 'en'), { recursive: true })
await mkdir(resolve(output, 'assets'), { recursive: true })
for (const name of assetNames) {
  await cp(resolve(root, 'public', name), resolve(output, name))
}
await writeFile(resolve(output, 'index.html'), render(copy.zh))
await writeFile(resolve(output, 'en/index.html'), render(copy.en))
