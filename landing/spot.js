/* features.html, "Spot the signs": four messages to pick from, each with its own person. */
{
  /* Keep all four examples in one grid cell so the layout doesn't jump when
     the text changes. */
  const spot = document.querySelector('.spot')
  const examples = [...spot.querySelectorAll('[data-example]')]
  const picks = [...spot.querySelectorAll('[data-pick]')]
  const shown = spot.querySelector('.shown')

  function showExample(index) {
    const name = picks[index].dataset.pick
    if (shown.dataset.show === name) return
    shown.dataset.show = name
    examples.forEach(example => {
      const active = example.dataset.example === name
      example.setAttribute('aria-hidden', !active)
      example.classList.toggle('fresh', active)
    })
    picks.forEach((button, i) => button.setAttribute('aria-pressed', i === index))
  }

  picks.forEach((button, index) => button.addEventListener('click', () => showExample(index)))

  new IntersectionObserver(([entry], seen) => {
    if (!entry.isIntersecting) return
    shown.classList.add('in')
    seen.disconnect()
  }, { threshold: .25 }).observe(shown)
}
