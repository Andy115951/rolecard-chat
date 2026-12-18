export const experienceAssets = [
  'assets/preview-reading.webp',
  'assets/preview-template.webp',
  'assets/preview-chapter.webp',
  'assets/preview-world.webp',
  'assets/preview-backup.webp',
]

const experience = {
  'zh-CN': {
    title: '罗卡体验',
    intro: '从一张开局卡到一段长故事。调调阅读字号，或用一句台词看看世界书如何回应。',
    concept: '网页概念演示',
    concepts: {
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
        detail: '一张开局卡，把角色阵容、玩家身份、世界书和模型摆在一起。',
        preview: '开局模板',
        name: '雾港灯塔',
        subtitle: '退潮之后，旧港露出了一条新路。',
        settings: [['角色阵容', '守夜人、领航员'], ['玩家身份', '来访旅人'], ['世界书', '雾港地图、旧港潮汐'], ['模型', 'DeepSeek']],
      },
      chapter: {
        title: '章节与剧情回顾',
        detail: '翻看故事章节，把发生过的事、人物关系和待解线索接起来。',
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
        detail: '看看一份加密备份的历史版本，以及收藏在里面的聊天、角色卡和世界书。',
        preview: '备份历史',
        encrypted: '已加密',
        versions: [['今天 · 20:30', '包含最近的会话'], ['昨天 · 20:30', '上一个版本']],
        contents: ['聊天记录', '角色卡', '世界书'],
      },
    },
  },
  en: {
    title: 'Explore the Tavern',
    intro: 'From the first scene to a story worth keeping. Try the reading controls or see how a sample line triggers a world book.',
    concept: 'Website concept demos',
    concepts: {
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
        detail: 'See the whole setup on one opening card, from the cast and player role to the lorebooks and model.',
        preview: 'Opening template',
        name: 'The Fog Harbor Lighthouse',
        subtitle: 'At low tide, a new path appears in the old harbor.',
        settings: [['Cast', 'Keeper and navigator'], ['Player role', 'Visiting traveler'], ['Lorebooks', 'Harbor map and tides'], ['Model', 'DeepSeek']],
      },
      chapter: {
        title: 'Chapters & story recaps',
        detail: 'Revisit story chapters and pick up the events, relationships, and loose ends that matter.',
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
        detail: 'Explore the version history of an encrypted backup and see the chats, cards, and lorebooks it contains.',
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

export function renderExperience(language, asset, e) {
  const content = experience[language]
  return `<section class="experience section" id="experience" aria-labelledby="experience-title">
    <span id="roadmap" class="experience-anchor" aria-hidden="true"></span>
    <div class="shell">
      <div class="experience-heading">
        <div><p class="experience-caption">${e(content.concept)}</p><h2 id="experience-title">${e(content.title)}</h2></div>
        <p>${e(content.intro)}</p>
      </div>
      <div class="experience-gallery">
        ${Object.entries(content.concepts).map(([type, plan]) => `<article class="experience-card concept-${type}" aria-labelledby="concept-${type}-title">
          <header class="experience-card-copy">
            <h3 id="concept-${type}-title">${e(plan.title)}</h3>
            <p>${e(plan.detail)}</p>
          </header>
          <figure class="concept-art">
            <img src="${asset(`assets/preview-${type}.webp`)}" alt="" width="960" height="640" loading="lazy" decoding="async">
            <div class="concept-window">
              <div class="concept-title"><span aria-hidden="true"></span><strong>${e(plan.preview)}</strong></div>
              ${previews[type](plan, e)}
            </div>
          </figure>
        </article>`).join('\n        ')}
      </div>
    </div>
  </section>`
}
