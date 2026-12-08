const journey = {
  'zh-CN': {
    nav: '路线图',
    jump: '查看功能演示',
    title: '从开场到续写。',
    lead: '同一个灯塔故事，看看罗卡怎样安排角色、保留不同走向，再把线索接起来。',
    tabs: '已支持的功能',
    example: '功能示意',
    scenes: [
      {
        type: 'group',
        tab: '多角色群聊',
        description: '用 @ 指定下一位发言角色。多人在场时，可以事先排好发言顺序，让他们依次回应。',
        example: {
          title: '灯塔小队',
          order: '本轮发言',
          speakers: ['领航员', '记录员'],
          messages: [
            ['你', '@领航员，退潮前能赶到灯塔吗？'],
            ['领航员', '走旧栈桥能快一些。我来带路。'],
            ['记录员', '那我把潮汐时间记在地图背面。'],
          ],
        },
      },
      {
        type: 'branches',
        tab: '剧情分支与回复版本',
        description: '从选中的消息开出另一条剧情。挑选保留的回复版本，两条故事都能继续聊。',
        example: {
          title: '通往灯塔的岔路',
          start: '潮水退去，码头下露出一扇门。',
          paths: [
            ['当前回复', '推开门，走进通往灯塔的暗道。'],
            ['另一条分支', '把门的位置标在地图上，先去旧栈桥。'],
          ],
        },
      },
      {
        type: 'migration',
        tab: '酒馆资料迁移',
        description: '导入 SillyTavern 的角色卡、聊天、世界书或账户备份。也可以将选好的会话或整个罗卡资料库导出成 ZIP。',
        example: {
          title: '把故事带过来',
          origins: 'SillyTavern',
          files: ['角色卡', '聊天记录', '世界书', '账户备份 ZIP'],
          target: '罗卡资料库',
          options: ['导入前预览', '会话或整库导出'],
        },
      },
      {
        type: 'reading',
        tab: '长聊工具',
        description: '收藏关键消息、按正文搜索，再从上次的位置接着读。也能翻译选中的消息，或用设备上的语音朗读回复。',
        example: {
          title: '重新找到那条线索',
          term: '退潮',
          before: '等到',
          after: '，就去看看码头下面的门。',
          actions: ['收藏消息', '恢复阅读位置', '翻译', '朗读'],
        },
      },
      {
        type: 'preview',
        tab: '请求预览',
        description: '发送前可以查看要交给模型的聊天记录、角色设定和命中的世界书条目。角色忘了约定时，可以从这里检查设定有没有随请求带上。',
        example: {
          title: '下一次请求',
          fields: [
            ['聊天记录', '码头下的门与退潮时间'],
            ['角色设定', '领航员熟悉旧港水道'],
            ['命中的世界书', '旧港潮汐 · 关键词「退潮」'],
          ],
        },
      },
    ],
    roadmapTitle: '开发路线图',
    roadmapIntro: '这些功能还在规划中，从更舒服地读长文，到更省事地开新故事。',
    plans: [
      ['reading', '阅读设置', '调整消息字号和行距，先提供三档字号，方便在小屏上阅读长段回复。'],
      ['template', '一键开局模板', '把角色阵容、玩家身份、世界书和模型存为一个有名字的模板。下次选中它就能开聊。'],
      ['chapter', '章节与剧情回顾', '给长聊标章节。回顾已发生的事、人物关系和未解线索，确认后再写入会话记忆。'],
      ['world', '世界书试跑', '输入一句测试台词，检查哪条会触发、哪条被条件或预算拦下，省去反复发请求试模型。'],
      ['backup', '加密自动备份', '定期加密保存聊天和角色资料，保留多个历史版本，恢复前可预览备份内容。'],
    ],
  },
  en: {
    nav: 'Roadmap',
    jump: 'Explore the demos',
    title: 'From the opening scene onward.',
    lead: 'Follow one fictional lighthouse story to see how RoleCard Tavern handles its cast, branching paths, and clues.',
    tabs: 'Available features',
    example: 'Feature illustration',
    scenes: [
      {
        type: 'group',
        tab: 'Group chat',
        description: 'Use @ to address the next speaker. When several characters are present, save a speaking order so they can respond in turn.',
        example: {
          title: 'The lighthouse crew',
          order: 'Speaking order',
          speakers: ['Navigator', 'Archivist'],
          messages: [
            ['You', '@Navigator, can we make it to the lighthouse before low tide?'],
            ['Navigator', 'The old pier is quicker. Follow me.'],
            ['Archivist', 'I’ll write the tide times on the back of the map.'],
          ],
        },
      },
      {
        type: 'branches',
        tab: 'Branches & reply versions',
        description: 'Take the story in a different direction from a selected message. Compare preserved reply versions and keep either branch going.',
        example: {
          title: 'Two ways to the lighthouse',
          start: 'The tide falls, revealing a door beneath the dock.',
          paths: [
            ['Current reply', 'Open the door and take the tunnel to the lighthouse.'],
            ['Another branch', 'Mark the door on the map and head for the old pier.'],
          ],
        },
      },
      {
        type: 'migration',
        tab: 'SillyTavern migration',
        description: 'Import SillyTavern cards, chats, lorebooks, or an account backup. Export selected chats or back up your entire RoleCard Tavern library as a ZIP.',
        example: {
          title: 'Bring the story with you',
          origins: 'SillyTavern',
          files: ['Character cards', 'Chats', 'World books', 'Account backup ZIP'],
          target: 'RoleCard Tavern library',
          options: ['Preview before importing', 'Export chats or the whole library'],
        },
      },
      {
        type: 'reading',
        tab: 'Long-chat tools',
        description: 'Bookmark a clue, search the conversation, and pick up at your previous reading position. Translate selected messages or have your device read a reply aloud.',
        example: {
          title: 'Find that clue again',
          term: 'low tide',
          before: 'At ',
          after: ', look for the door under the dock.',
          actions: ['Bookmark', 'Resume reading', 'Translate', 'Read aloud'],
        },
      },
      {
        type: 'preview',
        tab: 'Request preview',
        description: 'See the history, character settings, and triggered lore that will go to the model. If a character forgets something important, check what the request actually contains.',
        example: {
          title: 'The next request',
          fields: [
            ['Chat history', 'The door under the dock and the tide times'],
            ['Character settings', 'The navigator knows the old harbor channels'],
            ['Triggered lore', 'Old harbor tides · keyword “low tide”'],
          ],
        },
      },
    ],
    roadmapTitle: 'Development roadmap',
    roadmapIntro: 'Planned features for easier reading, quicker openings, and stories that hold together over time.',
    plans: [
      ['reading', 'Reading settings', 'Start with three message text sizes and add adjustable line spacing for long replies on small screens.'],
      ['template', 'Reusable opening templates', 'Save a cast, player role, world books, and model as one named template. Pick it whenever you want to start a new chat.'],
      ['chapter', 'Chapters & story recaps', 'Mark chapters and review events, relationships, and unresolved clues before adding the recap to chat memory.'],
      ['world', 'World book test mode', 'Try a sample line to see which entries trigger and which are held back by conditions or budgets.'],
      ['backup', 'Encrypted automatic backups', 'Back up chats and characters on a schedule, keep previous versions, and preview what each backup contains before restoring.'],
    ],
  },
}

function renderScene({ type, example }, e) {
  switch (type) {
    case 'group':
      return `<div class="scene-order"><span>${e(example.order)}</span>${example.speakers.map(speaker => `<b>${e(speaker)}</b>`).join('<span aria-hidden="true">→</span>')}</div>
      <ul class="scene-dialogue">${example.messages.map(([speaker, line]) => `<li><b>${e(speaker)}</b><p>${e(line)}</p></li>`).join('')}</ul>`
    case 'branches':
      return `<p class="scene-origin">${e(example.start)}</p>
      <ul class="scene-branches">${example.paths.map(([label, text]) => `<li><b>${e(label)}</b><p>${e(text)}</p></li>`).join('')}</ul>`
    case 'migration':
      return `<div class="scene-transfer">
        <div><b>${e(example.origins)}</b><ul>${example.files.map(file => `<li>${e(file)}</li>`).join('')}</ul></div>
        <span class="scene-arrow" aria-hidden="true">→</span>
        <div><b>${e(example.target)}</b><ul>${example.options.map(option => `<li>${e(option)}</li>`).join('')}</ul></div>
      </div>`
    case 'reading':
      return `<p class="scene-query"><span aria-hidden="true"></span>${e(example.term)}</p>
      <blockquote>${e(example.before)}<mark>${e(example.term)}</mark>${e(example.after)}</blockquote>
      <ul class="scene-chips">${example.actions.map(action => `<li>${e(action)}</li>`).join('')}</ul>`
    case 'preview':
      return `<dl class="scene-fields">${example.fields.map(([label, value]) => `<div><dt>${e(label)}</dt><dd>${e(value)}</dd></div>`).join('')}</dl>`
  }
}

export function journeyFor(language) {
  return journey[language]
}

export function renderShowcase(content, e) {
  return `<section class="journey section" id="showcase" aria-labelledby="journey-title">
    <div class="shell">
      <div class="journey-heading">
        <h2 id="journey-title">${e(content.title)}</h2>
        <p>${e(content.lead)}</p>
      </div>
      <div class="journey-console" data-journey>
        <div class="journey-tabs" role="tablist" aria-label="${e(content.tabs)}" hidden>
          ${content.scenes.map(({ type, tab }, index) => `<button type="button" role="tab" id="tab-${type}" aria-controls="panel-${type}" aria-selected="${index === 0}" tabindex="${index === 0 ? 0 : -1}">${e(tab)}</button>`).join('\n          ')}
        </div>
        ${content.scenes.map(scene => `<article class="journey-panel journey-${scene.type}" id="panel-${scene.type}" aria-labelledby="scene-${scene.type}-title">
          <div class="journey-copy">
            <h3 id="scene-${scene.type}-title">${e(scene.tab)}</h3>
            <p>${e(scene.description)}</p>
          </div>
          <figure class="scene-figure">
            <figcaption><span>${e(scene.example.title)}</span><small>${e(content.example)}</small></figcaption>
            ${renderScene(scene, e)}
          </figure>
        </article>`).join('\n        ')}
      </div>
    </div>
  </section>`
}

export function renderRoadmap(content, asset, e) {
  return `<section class="roadmap section" id="roadmap" aria-labelledby="roadmap-title">
    <div class="shell roadmap-grid">
      <div class="roadmap-intro">
        <h2 id="roadmap-title">${e(content.roadmapTitle)}</h2>
        <p>${e(content.roadmapIntro)}</p>
        <img src="${asset('assets/tavern-chart.webp')}" width="1000" height="750" alt="" loading="lazy">
      </div>
      <ul class="roadmap-plans">
        ${content.plans.map(([icon, title, text]) => `<li>
          <span class="feature-icon roadmap-icon shape-${icon}" aria-hidden="true"><span></span></span>
          <div><h3>${e(title)}</h3><p>${e(text)}</p></div>
        </li>`).join('\n        ')}
      </ul>
    </div>
  </section>`
}
