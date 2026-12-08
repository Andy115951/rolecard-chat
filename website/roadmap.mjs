export const roadmapAssets = [
  'assets/preview-reading.webp',
  'assets/preview-template.webp',
  'assets/preview-chapter.webp',
  'assets/preview-world.webp',
  'assets/preview-backup.webp',
]

const roadmap = {
  'zh-CN': {
    title: '开发路线图',
    intro: '从读完一段长回复，到把一个世界留在身边。先看看这些规划中的界面会是什么样。',
    concept: '概念效果图 · 规划中',
    plans: {
      reading: {
        title: '阅读设置',
        detail: '字号和行距由你调。长段回复也可以按自己的节奏慢慢读。',
        preview: '长篇阅读',
        settings: [
          { key: 'size', label: '字号', choices: [['regular', '默认'], ['large', '大'], ['extra', '特大']] },
          { key: 'spacing', label: '行距', choices: [['regular', '标准'], ['loose', '宽松']] },
        ],
        passage: '灯塔的光扫过水面。旅人翻开皱起的地图，发现昨夜还在岸上的那棵树，正静静立在潮水中。',
      },
      template: {
        title: '一键开局模板',
        detail: '角色阵容、玩家身份、世界书和模型一起保存，下一次开场从这里开始。',
        preview: '开局模板',
        name: '雾港灯塔',
        subtitle: '退潮之后，旧港露出了一条新路。',
        settings: [['角色阵容', '守夜人、领航员'], ['玩家身份', '来访旅人'], ['世界书', '雾港地图、旧港潮汐'], ['模型', 'DeepSeek']],
      },
      chapter: {
        title: '章节与剧情回顾',
        detail: '给长聊标记章节，续写前回顾发生过的事、人物关系和还没解开的线索。',
        preview: '故事章节',
        chapters: ['雨夜相遇', '退潮后的门', '灯塔来信'],
        recap: '续写前回顾',
        notes: [['已发生', '旧码头下发现一扇门'], ['人物关系', '领航员愿意带路'], ['待解线索', '信是谁留下的？']],
      },
      world: {
        title: '世界书试跑',
        detail: '输入一句台词，预览哪些条目会触发，哪些被条件或预算拦下。',
        preview: '测试一条消息',
        sample: '退潮后，去灯塔看看。',
        input: '示例台词',
        run: '试跑',
        entries: [
          ['退潮', '旧港潮汐', '匹配', 'matched'],
          ['灯塔', '塔顶守夜人', '预算拦截', 'held'],
          ['地图', '雾港暗道', '条件未满足', 'held'],
        ],
        empty: '这句示例没有命中条目。',
      },
      backup: {
        title: '加密自动备份',
        detail: '定期保留多个加密版本，恢复前先看看里面有哪些聊天、角色卡和世界书。',
        preview: '备份历史',
        encrypted: '已加密',
        versions: [['今天 · 20:30', '包含最近的会话'], ['昨天 · 20:30', '上一个版本']],
        contents: ['聊天记录', '角色卡', '世界书'],
      },
    },
  },
  en: {
    title: 'Development roadmap',
    intro: 'From settling into a long read to keeping a whole story world close. Preview what these planned features could look like.',
    concept: 'Planned concept',
    plans: {
      reading: {
        title: 'Reading settings',
        detail: 'Read long replies at your own pace with adjustable message text size and line spacing.',
        preview: 'Long-form reading',
        settings: [
          { key: 'size', label: 'Text size', choices: [['regular', 'Default'], ['large', 'Large'], ['extra', 'Extra large']] },
          { key: 'spacing', label: 'Spacing', choices: [['regular', 'Standard'], ['loose', 'Roomy']] },
        ],
        passage: 'The lighthouse beam swept over the water. The traveler opened the creased map. A tree that had stood on the shore last night was now standing quietly in the tide.',
      },
      template: {
        title: 'Reusable opening templates',
        detail: 'Save the cast, player role, lorebooks, and model together to reuse them in your next opening.',
        preview: 'Opening template',
        name: 'The Fog Harbor Lighthouse',
        subtitle: 'At low tide, a new path appears in the old harbor.',
        settings: [['Cast', 'Keeper and navigator'], ['Player role', 'Visiting traveler'], ['Lorebooks', 'Harbor map and tides'], ['Model', 'DeepSeek']],
      },
      chapter: {
        title: 'Chapters & story recaps',
        detail: 'Mark chapters and revisit events, relationships, and loose ends before continuing a long conversation.',
        preview: 'Story chapters',
        chapters: ['A rainy meeting', 'The door at low tide', 'A letter from the lighthouse'],
        recap: 'Before we continue',
        notes: [['Events', 'A door appeared beneath the old pier'], ['Relationships', 'The navigator agreed to help'], ['Unresolved', 'Who left the letter?']],
      },
      world: {
        title: 'World book test mode',
        detail: 'Try a sample line to see what triggers and what is held back by conditions or context budgets.',
        preview: 'Test a message',
        sample: 'At low tide we can visit the lighthouse.',
        input: 'Sample line',
        run: 'Test',
        entries: [
          ['low tide', 'Harbor tides', 'Matched', 'matched'],
          ['lighthouse', 'The keeper upstairs', 'Over budget', 'held'],
          ['map', 'Fog Harbor passage', 'Condition unmet', 'held'],
        ],
        empty: 'This sample line has no matches.',
      },
      backup: {
        title: 'Encrypted automatic backups',
        detail: 'Keep several encrypted versions on a schedule. Preview the chats, cards, and lorebooks before restoring.',
        preview: 'Backup history',
        encrypted: 'Encrypted',
        versions: [['Today · 8:30 pm', 'Includes recent chats'], ['Yesterday · 8:30 pm', 'Previous version']],
        contents: ['Chats', 'Character cards', 'Lorebooks'],
      },
    },
  },
}

function previewReading(plan, e) {
  return `<div class="reading-concept" data-concept-reading data-size="regular" data-spacing="regular">
    ${plan.settings.map(({ key, label, choices }) => `<div class="concept-setting">
      <span>${e(label)}</span>
      <div class="concept-options" role="group" aria-label="${e(label)}" data-preview-setting="${key}">
        ${choices.map(([value, text], i) => `<button type="button" data-value="${value}" aria-pressed="${i === 0}" disabled>${e(text)}</button>`).join('')}
      </div>
    </div>`).join('')}
    <blockquote>${e(plan.passage)}</blockquote>
  </div>`
}

function previewTemplate(plan, e) {
  return `<div class="concept-template-title"><strong>${e(plan.name)}</strong><p>${e(plan.subtitle)}</p></div>
    <dl class="concept-fields">${plan.settings.map(([label, value]) => `<div><dt>${e(label)}</dt><dd>${e(value)}</dd></div>`).join('')}</dl>`
}

function previewChapters(plan, e) {
  return `<ol class="concept-chapters">${plan.chapters.map((chapter, i) => `<li${i === 1 ? ' aria-current="step"' : ''}>${e(chapter)}</li>`).join('')}</ol>
    <div class="concept-recap"><b>${e(plan.recap)}</b>
      <dl class="concept-fields">${plan.notes.map(([label, value]) => `<div><dt>${e(label)}</dt><dd>${e(value)}</dd></div>`).join('')}</dl>
    </div>`
}

function previewWorld(plan, e) {
  const sample = plan.sample.toLowerCase()
  return `<form class="concept-world" data-concept-world>
    <label class="sr-only" for="concept-line">${e(plan.input)}</label>
    <div class="concept-input"><input type="text" id="concept-line" name="line" maxlength="120" value="${e(plan.sample)}" disabled>
      <button type="submit" disabled>${e(plan.run)}</button></div>
    <div aria-live="polite">
      <ul class="concept-results">
        ${plan.entries.map(([trigger, label, result, status]) => `<li data-trigger="${e(trigger)}"${sample.includes(trigger) ? '' : ' hidden'}><span>${e(label)}</span><b class="concept-status ${status}">${e(result)}</b></li>`).join('')}
      </ul>
      <p class="concept-no-match" hidden>${e(plan.empty)}</p>
    </div>
  </form>`
}

function previewBackup(plan, e) {
  return `<div class="backup-concept">
    <p class="backup-encrypted"><span aria-hidden="true"></span>${e(plan.encrypted)}</p>
    <ol class="concept-versions">${plan.versions.map(([date, text]) => `<li><b>${e(date)}</b><span>${e(text)}</span></li>`).join('')}</ol>
    <ul class="concept-backup-files">${plan.contents.map(item => `<li>${e(item)}</li>`).join('')}</ul>
  </div>`
}

const previews = {
  reading: previewReading,
  template: previewTemplate,
  chapter: previewChapters,
  world: previewWorld,
  backup: previewBackup,
}

export function renderRoadmap(language, asset, e) {
  const content = roadmap[language]
  return `<section class="roadmap section" id="roadmap" aria-labelledby="roadmap-title">
    <div class="shell">
      <div class="roadmap-heading">
        <h2 id="roadmap-title">${e(content.title)}</h2>
        <p>${e(content.intro)}</p>
      </div>
      <div class="roadmap-gallery">
        ${Object.entries(content.plans).map(([type, plan]) => `<article class="roadmap-card concept-${type}" aria-labelledby="concept-${type}-title">
          <header class="roadmap-card-copy">
            <h3 id="concept-${type}-title">${e(plan.title)}</h3>
            <p>${e(plan.detail)}</p>
          </header>
          <figure class="concept-art">
            <img src="${asset(`assets/preview-${type}.webp`)}" alt="" width="960" height="640" loading="lazy" decoding="async">
            <div class="concept-window">
              <div class="concept-title"><span aria-hidden="true"></span><strong>${e(plan.preview)}</strong></div>
              ${previews[type](plan, e)}
            </div>
            <figcaption>${e(content.concept)}</figcaption>
          </figure>
        </article>`).join('\n        ')}
      </div>
    </div>
  </section>`
}
