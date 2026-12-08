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
