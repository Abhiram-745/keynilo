/* On every page: the menu closes when one of its links leads to a place on the same page, and the name in the footer rises when it is seen. */
{
  const menu = document.querySelector('.menu')
  menu?.addEventListener('click', ({ target }) => { if (target.closest('a')) menu.hidePopover() })

  const name = document.querySelector('.wordmark')
  if (name) new IntersectionObserver(([entry], seen) => {
    if (!entry.isIntersecting) return
    name.classList.add('in')
    seen.disconnect()
  }, { threshold: .3 }).observe(name)

  if (!document.querySelector('.hero')) {
    const entrance = new IntersectionObserver((entries) => {
      for (const { isIntersecting, target } of entries) if (isIntersecting) target.classList.add('in')
    }, { threshold: .25 })
    document.querySelectorAll('[data-rise]').forEach((line) => entrance.observe(line))
  }

  // "Copy" by the email address, for people whose browser has no mail app.
  const copy = document.querySelector('[data-copy]')
  copy?.addEventListener('click', async () => {
    await navigator.clipboard.writeText(copy.dataset.copy)
    copy.textContent = 'Copied'
    setTimeout(() => { copy.textContent = 'Copy address' }, 2000)
  })
}
