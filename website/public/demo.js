const root = document.documentElement
const system = matchMedia('(prefers-color-scheme: dark)')
const one = selector => document.querySelector(selector)
const all = selector => Array.from(document.querySelectorAll(selector))
const settings = Object.fromEntries(all('[data-setting]').map(el => [el.dataset.setting, el]))
const tabs = all('[data-tablist] a')
const panels = tabs.map(tab => one(tab.hash))
const reader = one('.passage')
const viewer = one('#viewer')
const slide = one('.viewer-image img')
const navigation = one('#navigation')
const toggle = one('.nav-toggle')
const theme = one('#theme')
let current = 0
let viewIndex = 0
let viewSet = []
let galleryLook
let paperLook

function activeTheme() {
  return root.dataset.theme || (system.matches ? 'night' : 'day')
}

function select(group, index) {
  Array.from(settings[group].children).forEach((button, i) => {
    button.setAttribute('aria-pressed', String(i === index))
  })
}

function showTheme(container, mode) {
  const url = container.dataset[mode]
  const image = container.querySelector('img')
  const source = container.querySelector('source')
  if (image.getAttribute('src') !== url) image.src = url
  if (source) source.remove()
  if (container.matches('a')) container.setAttribute('href', url)
  container.dataset.mode = mode
}

function renderGallery() {
  const mode = galleryLook || activeTheme()
  select('gallery', mode === 'night' ? 1 : 0)
  showTheme(panels[current].querySelector('.device'), mode)
}

function renderPaper() {
  const mode = paperLook || activeTheme()
  select('paper', mode === 'night' ? 1 : 0)
  reader.dataset.paper = mode
}

function renderSite() {
  const mode = activeTheme()
  root.dataset.look = mode
  theme.setAttribute('aria-pressed', String(mode === 'night'))
  showTheme(one('.panorama'), mode)
  for (const device of all('.product .device')) showTheme(device, mode)
  renderGallery()
  renderPaper()
}

theme.addEventListener('click', () => {
  const next = activeTheme() === 'day' ? 'night' : 'day'
  if (next === (system.matches ? 'night' : 'day')) delete root.dataset.theme
  else root.dataset.theme = next
  try {
    if (root.dataset.theme) localStorage.setItem('rolecard.theme', next)
    else localStorage.removeItem('rolecard.theme')
  } catch {}
  galleryLook = paperLook = undefined
  renderSite()
})
system.addEventListener('change', renderSite)

function showMenu(open) {
  navigation.classList.toggle('is-open', open)
  toggle.setAttribute('aria-expanded', String(open))
  toggle.setAttribute('aria-label', open ? toggle.dataset.close : toggle.dataset.open)
}

toggle.addEventListener('click', event => {
  const open = !navigation.classList.contains('is-open')
  showMenu(open)
  if (open && !event.detail) navigation.querySelector('a').focus()
})
document.addEventListener('click', event => {
  if (!toggle.contains(event.target)) showMenu(false)
})
document.addEventListener('focusin', event => {
  if (!navigation.contains(event.target) && !toggle.contains(event.target)) showMenu(false)
})
document.addEventListener('keydown', event => {
  if (event.key === 'Escape' && navigation.classList.contains('is-open')) {
    showMenu(false)
    toggle.focus()
  }
})

for (const [key, group] of Object.entries(settings)) {
  Array.from(group.children).forEach((button, i) => {
    button.addEventListener('click', () => {
      select(key, i)
      if (key === 'gallery') {
        galleryLook = i ? 'night' : 'day'
        renderGallery()
      } else if (key === 'paper') {
        paperLook = i ? 'night' : 'day'
        renderPaper()
      } else {
        reader.dataset[key] = String(i)
      }
    })
  })
}

function changeScreen(index, focus = false) {
  current = (index + tabs.length) % tabs.length
  tabs.forEach((tab, i) => {
    const active = i === current
    tab.tabIndex = active ? 0 : -1
    tab.setAttribute('aria-selected', String(active))
    panels[i].hidden = !active
  })
  renderGallery()
  if (focus) tabs[current].focus()
}

const tablist = one('[data-tablist]')
const mobile = matchMedia('(max-width: 860px)')
function orientTabs() {
  tablist.setAttribute('aria-orientation', mobile.matches ? 'horizontal' : 'vertical')
  showMenu(false)
}
tablist.setAttribute('role', 'tablist')
orientTabs()
mobile.addEventListener('change', orientTabs)
tabs.forEach((tab, i) => {
  tab.setAttribute('role', 'tab')
  tab.setAttribute('aria-controls', panels[i].id)
  panels[i].setAttribute('role', 'tabpanel')
  panels[i].setAttribute('aria-labelledby', tab.id)
  tab.addEventListener('click', event => {
    event.preventDefault()
    changeScreen(i)
  })
})
tablist.addEventListener('keydown', event => {
  const targets = {
    ArrowLeft: current - 1, ArrowRight: current + 1, ArrowUp: current - 1, ArrowDown: current + 1,
    Home: 0, End: tabs.length - 1, ' ': tabs.indexOf(event.target),
  }
  if (!Object.hasOwn(targets, event.key)) return
  event.preventDefault()
  changeScreen(targets[event.key], true)
})
changeScreen(Math.max(0, panels.findIndex(panel => '#' + panel.id === location.hash)))
renderSite()

function viewItem(index) {
  viewIndex = (index + viewSet.length) % viewSet.length
  const target = viewSet[viewIndex]
  if (target.closest('.gallery')) changeScreen(viewIndex)
  const image = target.querySelector('img')
  slide.alt = image.alt
  slide.src = target.href
  one('#viewer-heading').textContent = target.dataset.screen === 'mac' ? 'macOS' :
    tabs[panels.findIndex(p => p.querySelector('.device').dataset.screen === target.dataset.screen)].textContent.trim()
}

for (const device of all('.device')) {
  device.addEventListener('click', event => {
    if (!viewer.showModal || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return
    event.preventDefault()
    viewSet = all(device.closest('.gallery') ? '.gallery .device' : '.product .device')
    viewItem(viewSet.indexOf(device))
    viewer.showModal()
    root.classList.add('zoomed')
    one('[data-dismiss]').focus()
  })
}
for (const button of all('[data-zoom]')) {
  button.addEventListener('click', () => button.closest('.screen-panel').querySelector('.device').click())
}
for (const button of all('[data-step]')) {
  button.addEventListener('click', () => viewItem(viewIndex + Number(button.dataset.step)))
}
viewer.addEventListener('keydown', event => {
  if (event.key === 'ArrowRight') viewItem(viewIndex + 1)
  if (event.key === 'ArrowLeft') viewItem(viewIndex - 1)
})
viewer.addEventListener('click', event => {
  if (event.target === viewer || event.target.classList.contains('viewer-image') || event.target.closest('[data-dismiss]')) viewer.close()
})
viewer.addEventListener('close', () => {
  root.classList.remove('zoomed')
  if (viewSet[viewIndex].closest('.gallery') && !panels[current].contains(document.activeElement)) {
    tabs[current].focus({ preventScroll: true })
  }
})

const message = one('#line')
const statusLine = one('.trial-count')
const entries = all('[data-terms]').map(row => ({ row, words: JSON.parse(row.dataset.terms) }))
function trial() {
  const text = message.value.toLowerCase()
  let count = 0
  for (const { row, words } of entries) {
    const word = words.find(keyword => text.includes(keyword))
    const label = row.querySelector('[data-term]')
    label.textContent = word ? label.dataset.label + ' · ' + word : label.dataset.default + ' · ' + words.join(' / ')
    row.classList.toggle('active', !!word)
    row.querySelector('p').hidden = !word
    if (word) count++
  }
  const labels = statusLine.dataset
  statusLine.textContent = !count ? labels.none : count === 1 ? labels.one : labels.many.replace('#', count)
}
message.addEventListener('input', trial)
one('[data-reset]').addEventListener('click', () => {
  message.value = message.defaultValue
  trial()
  message.focus({ preventScroll: true })
})
trial()

function expirePreview() {
  const limit = Number(one('#get').dataset.expires)
  if (!limit || Date.now() < limit) return
  delete one('#get').dataset.expires
  const note = one('[data-expired]')
  if (note) note.textContent = note.dataset.expired
  for (const link of all('[data-archive]')) {
    link.href = link.dataset.archive
    link.querySelector('span').textContent = link.dataset.alternative
  }
  for (const tag of all('[data-pattern]')) tag.textContent = tag.dataset.pattern
}
expirePreview()
window.addEventListener('pageshow', expirePreview)
document.addEventListener('visibilitychange', expirePreview)
for (const link of all('[data-archive]')) link.addEventListener('click', expirePreview)
for (const button of all('[data-copy]')) {
  if (!navigator.clipboard?.writeText) button.hidden = true
  const label = button.textContent
  button.addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(button.previousElementSibling.textContent)
      button.textContent = button.dataset.copied
      setTimeout(() => { button.textContent = label }, 1600)
    } catch {
      const range = document.createRange()
      range.selectNodeContents(button.previousElementSibling)
      const selection = window.getSelection()
      selection.removeAllRanges()
      selection.addRange(range)
    }
  })
}
root.classList.add('ready')
