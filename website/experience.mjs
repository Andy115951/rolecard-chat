import { escapeHtml as esc, icon, selector, themes } from './elements.mjs'

export function renderExperience(t) {
  return `<section class="section shell experience" id="experience" aria-labelledby="experience-title">
    <div class="section-intro" id="roadmap">
      <h2 id="experience-title">${t.tryTitle}</h2><p>${t.tryIntro}</p>
    </div>
    <div class="examples">
      <article class="example reading">
        <header><h3>${icon('world')}${t.read}</h3>${themes(t, t.readingLook, 'paper')}</header>
        <div class="passage" data-size="0" data-spacing="0">
          <h4>${t.chapter}</h4>
          ${t.passage.map(line => `<p>${esc(line)}</p>`).join('')}
        </div>
        <div class="options">
          <div><span>${t.size}</span>${selector(t.size, 'size', t.sizes)}</div>
          <div><span>${t.spacing}</span>${selector(t.spacing, 'spacing', t.spacings)}</div>
        </div>
      </article>
      <article class="example trial">
        <header><h3>${icon('star')}${t.trial}</h3>
          <button type="button" class="text-action" data-reset>${icon('reset')}${t.reset}</button>
        </header>
        <label for="line">${t.trialLabel}</label>
        <textarea id="line" autocomplete="off" spellcheck="false" rows="2" maxlength="320">${esc(t.sample)}</textarea>
        <div role="status" aria-atomic="true" class="trial-count"
          data-one="${t.matches(1)}" data-many="${t.matches('#')}" data-none="${esc(t.missed)}"></div>
        <ul class="entries">
          ${t.lore.map(([title, words, note]) => `<li data-terms="${esc(JSON.stringify(words))}">
            <div><strong>${title}</strong><span data-term data-label="${t.matchBy}" data-default="${t.phrase}">${t.phrase} · ${words.join(' / ')}</span></div>
            <p>${note}</p>
          </li>`).join('')}
        </ul>
      </article>
    </div>
  </section>`
}

export function renderMigration(t, asset, guide) {
  return `<section class="migration section" id="connect" aria-labelledby="migration-title">
    <div class="shell migration-layout">
      <div class="migration-story">
        <img alt="" loading="lazy" decoding="async" width="960" height="640" src="${asset('assets/preview-template.webp')}">
        <div>
          <h2 id="migration-title">${t.migration}</h2><p>${t.migrationLead}</p>
          <a class="text-action" href="${guide}">${t.transferGuide} ${icon('out')}</a>
        </div>
      </div>
      <div class="sources">
        <div><h3>${icon('library')}SillyTavern</h3><p>${t.tavern}</p></div>
        <div><h3>${icon('move')}Chatbox</h3><p>${t.chatbox}</p><p class="fine">${t.transferNote}</p></div>
        <div><h3>${icon('model')}${t.models}</h3><p>${t.online}</p>
          <ul class="providers">${['DeepSeek', 'OpenAI', 'Claude', 'Gemini', 'OpenRouter', t.locale === 'zh' ? '硅基流动' : 'SiliconFlow'].map(label => `<li>${label}</li>`).join('')}</ul>
          <p>${t.local}</p>
        </div>
      </div>
    </div>
  </section>`
}
