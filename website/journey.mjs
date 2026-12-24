import { escapeHtml as esc, icon, themes } from './elements.mjs'

export const screens = ['home', 'library', 'chat', 'settings', 'world']

// Both the hero and the gallery open the same full-size, unmodified captures.
export function device(id, t, asset, hero = false) {
  const desktop = id === 'mac'
  const alt = desktop ? t.macAlt : t.screens[screens.indexOf(id)][3]
  const shot = theme => asset(`assets/screens/${t.locale}-${id}-${theme}.webp`)
  const day = shot('day')
  const night = shot('night')
  return `<a href="${day}" class="device ${desktop ? 'mac' : 'phone'}" data-screen="${id}"
      data-day="${day}" data-night="${night}" aria-label="${t.view} · ${esc(alt)}">
    ${desktop ? '<span class="traffic" aria-hidden="true"><i></i><i></i><i></i></span>' : ''}
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="${night}">
      <img src="${day}" width="${desktop ? 2080 : 720}" height="${desktop ? 1544 : 1520}"
        ${hero ? 'fetchpriority="high"' : 'loading="lazy"'} alt="${esc(alt)}" decoding="async">
    </picture>
  </a>`
}

export function renderGallery(t, asset) {
  // Without scripts the tab links lead to five separate, fully visible figures.
  return `<section class="section shell gallery" id="screens" aria-labelledby="gallery-title">
    <div class="section-head" id="features">
      <h2 id="gallery-title">${t.gallery}</h2>
      ${themes(t, t.galleryLook, 'gallery')}
    </div>
    <div class="gallery-layout" id="showcase">
      <div class="screen-tabs" aria-label="${t.galleryNav}" data-tablist>
        ${screens.map((id, i) => `<a id="tab-${id}" href="#view-${id}">
          ${icon(id)}<span>${t.screens[i][0]}</span>${icon('chevron')}
        </a>`).join('')}
      </div>
      <div class="screen-panels">
        ${screens.map((id, i) => {
          const [, heading, description] = t.screens[i]
          return `<div class="screen-panel" id="view-${id}">
            <div class="screen-copy">
              <span class="ornament" aria-hidden="true">${icon('star')}</span>
              <h3>${heading}</h3><p>${description}</p>
              <button class="text-action" type="button" data-zoom>${icon('expand')}${t.zoom}</button>
            </div>
            <div class="screen-figure">${device(id, t, asset)}</div>
          </div>`
        }).join('')}
      </div>
    </div>
    <p class="gallery-note">${t.galleryNote}</p>
  </section>`
}

export function lightbox(t) {
  return `<dialog id="viewer" aria-labelledby="viewer-heading">
    <div class="viewer-bar">
      <strong aria-live="polite" id="viewer-heading"></strong>
      <div class="viewer-tools">
        <button type="button" data-step="-1" aria-label="${t.back}">${icon('chevron')}</button>
        <button type="button" data-step="1" aria-label="${t.next}">${icon('chevron')}</button>
        <button type="button" data-dismiss aria-label="${t.close}">${icon('close')}</button>
      </div>
    </div>
    <div class="viewer-image"><img alt=""></div>
  </dialog>`
}
