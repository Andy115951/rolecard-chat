const paths = {
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5"/>',
  moon: '<path d="M20.6 14a9 9 0 0 1-10.7-10.7A9 9 0 1 0 20.6 14Z"/>',
  globe: '<circle cx="12" cy="12" r="9.5"/><path d="M2.6 12h18.8M12 2.5c-5.5 4.5-5.5 14.5 0 19 5.5-4.5 5.5-14.5 0-19Z"/>',
  down: '<path d="M12 3v13m-5-5 5 5 5-5M4 16v3a1.5 1.5 0 0 0 1.5 1.5h13A1.5 1.5 0 0 0 20 19v-3"/>',
  out: '<path d="M5 19 19 5M6 5h13v13"/>',
  arrow: '<path d="M3 12h17m-7-7 7 7-7 7"/>',
  chevron: '<path d="m9 5 7 7-7 7"/>',
  menu: '<path d="M3 6h18M3 12h18M3 18h18"/>',
  close: '<path d="m5 5 14 14M5 19 19 5"/>',
  plus: '<path d="M4 12h16M12 4v16"/>',
  check: '<path d="m4 12 5 5L20 6"/>',
  expand: '<path d="M15 4h5v5M4 15v5h5m6 0h5v-5M4 9V4h5"/>',
  phone: '<rect x="5.5" y="2" width="13" height="20" rx="3"/><path d="M11 18.5h2"/>',
  desktop: '<rect x="2.4" y="3.5" width="19.2" height="14" rx="2"/><path d="M12 17.5v3M8 21h8"/>',
  home: '<path d="M3 10 12 3l9 7v9a2 2 0 0 1-2 2h-5v-7h-4v7H5a2 2 0 0 1-2-2Z"/>',
  library: '<rect x="7.5" y="3" width="13" height="17" rx="2" transform="rotate(9 14 12)"/><path d="m4.6 6-1 .3a2 2 0 0 0-1.5 2.2L4.6 21l3-.5m2.7-6.1a4 4 0 0 1 7 .9"/><circle cx="14.4" cy="9" r="2.2"/>',
  chat: '<path d="M6.5 18.5 3 21V6a3 3 0 0 1 3-3h12a3 3 0 0 1 3 3v9a3 3 0 0 1-3 3H7Z"/><path d="M8 8.5h8m-8 4h5"/>',
  settings: '<path d="M3 7h3m5 0h10M3 17h10m5 0h3"/><circle cx="8.5" cy="7" r="2.5"/><circle cx="15.5" cy="17" r="2.5"/>',
  world: '<path d="M12 6c-2-2-6-2.5-10-1.5V19c4-1 8-.5 10 1.5 2-2 6-2.5 10-1.5V4.5C18 3.5 14 4 12 6Zm0 0v14.5"/>',
  star: '<path fill="currentColor" stroke="none" d="M12 0c1.8 8.8 3.2 10.2 12 12-8.8 1.8-10.2 3.2-12 12C10.2 15.2 8.8 13.8 0 12 8.8 10.2 10.2 8.8 12 0Z"/>',
  reset: '<path d="M3 10a9 9 0 1 1 2 8M3 4v6h6"/>',
  move: '<path d="M3 7h17m-5-5 5 5-5 5M21 17H4m5-5-5 5 5 5"/>',
  model: '<circle cx="12" cy="5" r="3"/><circle cx="5" cy="18" r="3"/><circle cx="19" cy="18" r="3"/><path d="m6.4 15.2 4.2-7.4m2.8 0 4.2 7.4M8 18h8"/>',
  code: '<path d="m7 7-5 5 5 5m10-10 5 5-5 5M14 4l-4 16"/>',
}

export function icon(name) {
  if (!(name in paths)) throw new Error('Unknown icon ' + name)
  return `<svg class="icon i-${name}" width="24" height="24" viewBox="0 0 24 24" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" fill="none" aria-hidden="true">${paths[name]}</svg>`
}

export const escapeHtml = value => String(value).replace(/[&<>"']/g, c => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
})[c])

export function selector(label, name, choices, index = 0) {
  return `<div class="switch" role="group" aria-label="${escapeHtml(label)}" data-setting="${name}">
    ${choices.map((text, i) => `<button type="button" aria-pressed="${i === index}">${text}</button>`).join('')}
  </div>`
}

export const themes = (t, label, group) => selector(label, group, [
  icon('sun') + '<span>' + t.day + '</span>', icon('moon') + '<span>' + t.night + '</span>',
])
