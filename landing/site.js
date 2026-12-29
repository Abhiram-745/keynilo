/* On every page: the menu closes when one of its links leads to a place on the same page, and the clay in the footer moves. */
{
  const menu = document.querySelector('.menu')
  menu?.addEventListener('click', ({ target }) => { if (target.closest('a')) menu.hidePopover() })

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

/* The clay at the end of a page, in stop motion: ten pictures a second. The cat breathes and swings its tail (eight photos),
   somebody types in the red bubble, the heart beats, and the bee flies from place to place and sits down there. */
{
  const set = document.querySelector('footer'), name = set?.querySelector('.name'), bee = set?.querySelector('.bee')
  if (bee && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
    const $ = (selector) => [...document.querySelectorAll(selector)]
    const [cat] = $('.wordmark .cat'), [heart] = $('.wordmark .heart'), dots = $('.wordmark .dot'), flowers = $('.floor .flower')
    const photos = (list) => {
      const ready = []
      list.forEach((src, i) => {
        const photo = new Image()
        photo.onload = () => { ready[i] = src }
        photo.src = src
      })
      return ready
    }
    const folder = name.src.slice(0, name.src.lastIndexOf('/') + 1)
    let poses, wings
    // Where the bee can sit: on what, how far across and how far down it.
    const family = document.querySelector('.friends')
    const perches = [[name, .29, .035], [name, .425, .245], [heart, .3, .16], [flowers[1], .62, .3], [name, .655, .36], [flowers[0], .42, .3], [family, .5, .585], [family, .8, .06]].filter(([on]) => on)
    const place = ([on, x, y]) => {
      const a = on.getBoundingClientRect(), b = set.getBoundingClientRect()
      return [a.left - b.left + a.width * x - bee.offsetWidth * .55, a.top - b.top + a.height * y - bee.offsetHeight * .86]
    }
    let picture = 0, at = perches[0], to = at, left = 24, whole = 1, way = 1, nudged, nudge = 0
    const soft = (x) => x * x * (3 - 2 * x)
    function next() {
      const others = perches.filter((perch) => perch !== at)
      to = others[Math.floor(Math.random() * others.length)]
      const [x, y] = place(at), [X, Y] = place(to)
      way = X < x ? -1 : 1
      left = whole = Math.round(Math.min(34, 13 + Math.hypot(X - x, Y - y) / 32))
    }
    function shoot() {
      picture++
      if (picture % 4 === 0 && poses[picture / 4 % 8]) cat.src = poses[picture / 4 % 8]
      const typing = picture % 48
      dots.forEach((dot, i) => { dot.style.translate = typing < 27 && Math.floor(typing / 3) % 4 === i ? '0 -26%' : '' })
      heart.style.scale = [1.07, 1.13, 1.04, 1.1, 1.05, 1.02][picture % 13] ?? 1
      nudge *= .84
      if (picture % 2) flowers.forEach((flower, i) => {
        flower.style.rotate = `${(2.2 * Math.sin(picture / 8 + 2 * i) + (flower === nudged ? 9 * nudge * Math.cos(picture * 1.1) : 0)).toFixed(1)}deg`
      })

      let [x, y] = place(at), lean = 0, wing = 0
      if (to !== at) {
        left -= 1
        const done = 1 - left / whole, k = soft(done), [X, Y] = place(to), far = Math.hypot(X - x, Y - y)
        const high = Math.min(150, 40 + far * .22) * 4 * done * (1 - done), sway = Math.sin(done * Math.PI)
        x += (X - x) * k + 16 * sway * Math.sin(picture * .55)
        y += (Y - y) * k - high + 9 * sway * Math.cos(picture * .8)
        lean = done < .75 ? 9 * sway : -8 * sway
        wing = picture % 2
        if (!left) {
          at = to
          left = 16 + Math.floor(Math.random() * 16)
          nudged = at[0]
          nudge = 1
        }
      } else {
        if (left < 4 || left === 12 || left === 14) wing = left % 2
        left -= 1
        if (!left) next()
      }
      if (wings[wing]) bee.src = wings[wing]
      bee.style.transform = `translate(${x.toFixed(1)}px, ${y.toFixed(1)}px) scaleX(${way}) rotate(${lean.toFixed(1)}deg)`
    }
    let timer
    new IntersectionObserver(([{ isIntersecting }]) => {
      clearInterval(timer)
      if (!isIntersecting) return
      poses ??= photos([1, 2, 3, 4, 5, 6, 7, 8].map((n) => `${folder}cat-${n}.webp`))
      wings ??= photos([1, 2].map((n) => `${folder}bee-${n}.webp`))
      timer = setInterval(shoot, 100)
    }, { rootMargin: '200px' }).observe(set)
  }
}
