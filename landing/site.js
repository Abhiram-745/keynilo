'use strict'
/* On every page: the menu closes when one of its links leads to a place on the same page, and the clay in the footer moves. */
{
  const menu = document.querySelector('.menu')
  menu?.addEventListener('click', ({ target }) => { if (target.closest('a')) menu.hidePopover() })

  // The menu bar: the green shape goes to the name under the pointer, and back to the page you are on.
  const links = document.querySelector('.links'), names = [...links?.querySelectorAll('a') ?? []]
  for (const name of names) {
    const text = name.textContent
    name.innerHTML = '<span class="roll"><span></span></span>'
    Object.assign(name.querySelector('.roll > span'), { textContent: text }).dataset.text = text
  }
  const go = (name) => {
    links.style.setProperty('--seen', name ? 1 : 0)
    if (name) { links.style.setProperty('--from', name.offsetLeft); links.style.setProperty('--wide', name.offsetWidth) }
  }
  const home = names.find((name) => name.hasAttribute('aria-current'))
  for (const name of names) { name.addEventListener('pointerenter', () => go(name)); name.addEventListener('focus', () => go(name)) }
  links?.addEventListener('pointerleave', () => go(home))
  links?.addEventListener('focusout', () => go(home))
  if (home) { document.fonts?.ready.then(() => go(home)); addEventListener('resize', () => go(home)) }

  // The clay buttons lean towards the pointer. Nothing runs while no pointer is on them; each waves once when it comes into view.
  const buttons = document.querySelectorAll('.button, .flank a')
  if (!matchMedia('(prefers-reduced-motion: reduce)').matches) {
    if (matchMedia('(hover: hover)').matches) for (const button of buttons) {
      let box
      button.addEventListener('pointerenter', () => { box = button.getBoundingClientRect() })
      button.addEventListener('pointermove', ({ clientX, clientY }) => {
        button.style.setProperty('--turn', `${(((clientX - box.left) / box.width - .5) * 24).toFixed(1)}deg`)
        button.style.setProperty('--tip', `${(((clientY - box.top) / box.height - .5) * -26).toFixed(1)}deg`)
      })
      button.addEventListener('pointerleave', () => { button.style.removeProperty('--turn'); button.style.removeProperty('--tip') })
    }
    const greet = new IntersectionObserver((entries) => {
      for (const { isIntersecting, target } of entries) if (isIntersecting) {
        greet.unobserve(target)
        setTimeout(() => target.classList.add('hello'), 500)
        target.addEventListener('animationend', ({ animationName }) => { if (animationName === 'hello') target.classList.remove('hello') })
      }
    }, { threshold: 1 })
    addEventListener('load', () => buttons.forEach((button) => greet.observe(button)))
  }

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
   the letters sway and hop one after the other, somebody types in the red bubble, the heart beats, and the bee flies from place to place and sits down there. With reduced motion everything stands still. */
{
  const set = document.querySelector('footer .set'), name = set?.querySelector('.name'), bee = set?.querySelector('.bee')
  if (bee && matchMedia('(prefers-reduced-motion: reduce)').matches) set.classList.add('calm')
  if (bee && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
    const $ = (selector) => [...document.querySelectorAll(selector)]
    const [cat] = $('.wordmark .cat'), [heart] = $('.wordmark .heart'), dots = $('.wordmark .dot')
    const photos = (list) => {
      const ready = []
      list.forEach((src, i) => {
        const photo = new Image()
        photo.onload = () => { ready[i] = src }
        photo.src = src
      })
      return ready
    }
    const folder = bee.src.slice(0, bee.src.lastIndexOf('/') + 1), letters = [...name.querySelectorAll('img:not(.floor)')]
    let poses, wings
    // Where the bee can sit: on what, how far across and how far down it.
    const perches = [[cat, .82, .1], [letters[3], .3, .06], [heart, .3, .16], [letters[4], .55, .05], [letters[5], .75, .74], [letters[6], .6, .04], [letters[0], .12, .9], [letters[6], .7, .94]]
    const place = ([on, x, y]) => {
      const a = on.getBoundingClientRect(), b = set.getBoundingClientRect()
      return [a.left - b.left + a.width * x - bee.offsetWidth * .55, a.top - b.top + a.height * y - bee.offsetHeight * .86]
    }
    // One hop in eight pictures: down, off, up, falling, squashed, still. In turn: height (of the name's), width, height of the letter, lean.
    const hop = [[0, 1.07, .9, 0], [.1, .96, 1.07, -3], [.17, .98, 1.03, -4], [.18, 1, 1, 2], [.1, .97, 1.05, 3], [0, 1.09, .87, 0], [0, .97, 1.04, 0], [0, 1.02, .98, 0]]
    // What lies on which letter goes along with it.
    const riders = [[$('.wordmark .bubble')[0], [2]], ...dots.map((dot) => [dot, [2]]), [$('.wordmark .mobile')[0], [5]], [heart, [6]]]
    // The cat sleeps on K and E, so these three are one piece: they hop, lean and squash together, round one point on the floor.
    const pair = [letters[0], letters[1], cat], one = (i) => i < 2 ? 0 : i
    const starts = letters.map(() => -99), wave = () => letters.forEach((_, i) => { starts[i] = picture + 1 + one(i) * 2 })
    set.querySelector('.wordmark').addEventListener('pointermove', ({ clientX }) => {
      const i = letters.findLastIndex((letter) => clientX > letter.getBoundingClientRect().left)
      if (i >= 0 && picture - starts[i] > 10) letters.forEach((_, n) => { if (one(n) === one(i)) starts[n] = picture + 1 })
    })
    let picture = 0, at = perches[0], to = at, left = 24, whole = 1, way = 1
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
      if (picture % 75 === 8) wave()
      const tall = name.offsetHeight, foot = [name.offsetWidth * .18, tall * .97]
      for (const part of pair) part.style.transformOrigin = `${foot[0] - part.offsetLeft}px ${foot[1] - part.offsetTop}px`
      const ups = letters.map((letter, n) => {
        const i = one(n)
        const [up, w, h, lean] = hop[picture - starts[i]] ?? [0, 1, 1 + .012 * Math.sin(picture * .5 - i), 1.1 * Math.sin(Math.floor(picture / 2) * .42 - i * .9)]
        letter.style.transform = `translateY(${(-up * tall).toFixed(1)}px) rotate(${lean.toFixed(2)}deg) scale(${w}, ${h.toFixed(3)})`
        if (!n) cat.style.transform = letter.style.transform
        return up * tall
      })
      const typing = picture % 48
      for (const [thing, on] of riders) {
        const dot = dots.indexOf(thing), type = dot >= 0 && typing < 27 && Math.floor(typing / 3) % 4 === dot ? thing.offsetHeight * .26 : 0
        thing.style.translate = `0 ${(-type - on.reduce((sum, i) => sum + ups[i], 0) / on.length).toFixed(1)}px`
      }
      heart.style.scale = [1.07, 1.13, 1.04, 1.1, 1.05, 1.02][picture % 13] ?? 1

      let [x, y] = place(at), lean = 0, wing = 0
      if (to !== at) {
        left -= 1
        const done = 1 - left / whole, k = soft(done), [X, Y] = place(to), far = Math.hypot(X - x, Y - y)
        const high = Math.min(90, 24 + far * .14) * 4 * done * (1 - done), sway = Math.sin(done * Math.PI)
        x += (X - x) * k + 16 * sway * Math.sin(picture * .55)
        y += (Y - y) * k - high + 9 * sway * Math.cos(picture * .8)
        lean = done < .75 ? 9 * sway : -8 * sway
        wing = picture % 2
        if (!left) {
          at = to
          left = 16 + Math.floor(Math.random() * 16)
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
      poses ??= photos([1, 2, 3, 4, 5, 6, 7, 8].map((n) => `${folder}doze-${n}.webp`))
      wings ??= photos([1, 2].map((n) => `${folder}bee-${n}.webp`))
      timer = setInterval(shoot, 100)
    }, { rootMargin: '200px' }).observe(set)
  }
}

/* While the end of the page is in view, messages come out of the phone, slide down and fall into the pit (pit.js, loaded when it comes near).
   A tap on the pit makes them hop. With reduced motion the picture stays still. */
{
  const valley = document.querySelector('.valley')
  if (valley && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
    let game, seen = false
    new IntersectionObserver(([{ isIntersecting }], watch) => {
      if (!isIntersecting) return
      watch.disconnect()
      const script = document.createElement('script')
      script.src = new URL('../../pit.js', valley.querySelector('.k').src)
      script.onload = async () => { game = await pit(valley, valley.querySelector('.k'), valley.querySelector('.pail')).catch(() => {}); game?.play(seen) }
      document.head.append(script)
    }, { rootMargin: '900px' }).observe(valley)
    new IntersectionObserver(([{ isIntersecting }]) => { seen = isIntersecting; game?.play(seen) }, { rootMargin: '-30px' }).observe(valley)
    valley.addEventListener('click', (event) => game?.knock(event)) // a click, so that a finger that only scrolls does not stir the pit
  }
}
