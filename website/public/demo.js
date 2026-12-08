const demo = document.querySelector('.demo')
const controls = demo.querySelector('.sample-controls')
const prompt = demo.querySelector('.dialogue [data-prompt]')
const reply = demo.querySelector('.dialogue [data-reply]')

controls.hidden = false
controls.addEventListener('click', (event) => {
  const option = event.target.closest('button')
  if (!option || option.getAttribute('aria-pressed') === 'true') return

  controls.querySelector('[aria-pressed="true"]').setAttribute('aria-pressed', 'false')
  option.setAttribute('aria-pressed', 'true')
  prompt.textContent = option.dataset.prompt
  reply.textContent = option.dataset.reply
})

const journey = document.querySelector('[data-journey]')
if (journey) {
  const tablist = journey.querySelector('[role="tablist"]')
  const tabs = [...tablist.querySelectorAll('[role="tab"]')]
  const panels = tabs.map(tab => document.getElementById(tab.getAttribute('aria-controls')))

  function selectTab(index) {
    tabs.forEach((tab, position) => {
      const active = index === position
      const panel = panels[position]
      tab.setAttribute('aria-selected', String(active))
      tab.tabIndex = active ? 0 : -1
      panel.hidden = !active
    })
  }

  panels.forEach((panel, index) => {
    panel.setAttribute('role', 'tabpanel')
    panel.setAttribute('aria-labelledby', tabs[index].id)
    panel.tabIndex = 0
  })

  tablist.addEventListener('click', event => {
    const index = tabs.indexOf(event.target.closest('[role="tab"]'))
    if (index >= 0) selectTab(index)
  })

  tablist.addEventListener('keydown', event => {
    const current = tabs.indexOf(event.target)
    if (current < 0) return

    let next
    switch (event.key) {
      case 'ArrowLeft':
        next = (current - 1 + tabs.length) % tabs.length
        break
      case 'ArrowRight':
        next = (current + 1) % tabs.length
        break
      case 'Home':
        next = 0
        break
      case 'End':
        next = tabs.length - 1
        break
      default:
        return
    }
    event.preventDefault()
    selectTab(next)
    tabs[next].focus()
  })

  selectTab(0)
  tablist.hidden = false
  journey.classList.add('is-interactive')
}
