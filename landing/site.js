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
    const riders = [[cat, [0, 1]], [$('.wordmark .bubble')[0], [2]], ...dots.map((dot) => [dot, [2]]), [$('.wordmark .mobile')[0], [5]], [heart, [6]]]
    const starts = letters.map(() => -99), wave = () => letters.forEach((_, i) => { starts[i] = picture + 1 + i * 2 })
    set.querySelector('.wordmark').addEventListener('pointermove', ({ clientX }) => {
      const i = letters.findLastIndex((letter) => clientX > letter.getBoundingClientRect().left)
      if (i >= 0 && picture - starts[i] > 10) starts[i] = picture + 1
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
      const tall = name.offsetHeight, ups = letters.map((letter, i) => {
        const [up, w, h, lean] = hop[picture - starts[i]] ?? [0, 1, 1 + .012 * Math.sin(picture * .5 - i), 1.1 * Math.sin(Math.floor(picture / 2) * .42 - i * .9)]
        letter.style.transform = `translateY(${(-up * tall).toFixed(1)}px) rotate(${lean.toFixed(2)}deg) scale(${w}, ${h.toFixed(3)})`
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

/* Every time the end of the page comes into view, messages come out of the phone, slide down and drop into the pit. The K heads the scams
   into the bucket. Lengths are units of the picture, --k pixels each in style.css. A tap on the pit makes the bubbles hop. */
{
  const valley = document.querySelector('.valley')
  if (valley) {
    const k = valley.querySelector('.k'), bucket = valley.querySelector('.pail'), folder = k.src.replace(/[^/]+$/, '')
    const still = matchMedia('(prefers-reduced-motion: reduce)'), small = matchMedia('(max-width: 760px)')
    const good = ['lime', 'violet', 'yellow', 'cyan', 'pink', 'orange', 'blue', 'cream'], bad = ['scam-hook', 'scam-parcel', 'scam-lock', 'scam-pound']
    /* Places in the picture, in k (1/1248 of its width). art/3d/valley.py and art/foot.py print the way and the other numbers. */
    const place = {
      width: 1248,
      way: [[250.6, 336.8], [253.0, 342.1], [265.6, 346.3], [285.1, 349.7], [308.0, 352.5], [331.0, 355.0], [353.4, 357.4], [375.7, 359.8], [398.4, 362.2], [421.2, 365.0], [440.9, 369.0], [454.0, 375.4], [453.2, 382.6], [433.7, 388.2], [405.8, 392.4], [379.1, 395.6], [354.4, 398.3], [331.0, 400.6], [307.9, 402.9], [284.0, 405.5], [257.9, 408.7], [228.3, 412.8], [201.0, 418.5], [191.5, 426.2], [203.0, 434.4], [224.0, 439.7], [249.2, 442.6], [275.4, 444.6], [301.2, 446.6], [326.7, 448.8], [352.0, 451.1], [377.5, 453.8], [403.1, 456.6], [428.5, 459.5], [453.5, 462.4], [477.9, 465.0], [501.5, 467.4]],
      head: [706, 404], rim: [935, 392], foot: 612,
      size: (y) => (y - 300) / 7.7,
      lands: [[470, 632], [872, 640], [566, 672], [360, 660], [1000, 640], [690, 684], [430, 690], [924, 690], [270, 684], [800, 676], [1090, 688], [505, 602]],
      lower: [[620, 760], [340, 780], [850, 800], [500, 850], [730, 880], [250, 890], [930, 900], [600, 940]]
    }
    const picture = (name, kind) => {
      const img = new Image()
      img.src = `${folder}${name}.webp`
      img.alt = ''
      img.className = kind
      valley.append(img)
      return img
    }
    let unit, path, wall, things = [], free, k0 = 0
    let wait, count, jump = 0, thud = 0, look = 0
    const lerp = (a, b, t) => a + (b - a) * t, ease = (t) => t * t * (3 - 2 * t)
    const rest = (name, x, y, i) => ({ img: picture(`message-${name}`, 'bubble'), on: 'pit', x, y, w: place.size(y), lean: (i * 47 % 60) - 30, flat: .82, hop: 0, push: 0, tilt: 0 })

    function start() {
      things.forEach(({ img }) => img.remove())
      wall?.remove()
      k0 = valley.clientWidth
      unit = k0 / place.width
      wall = picture('valley-wall', 'wall')
      wall.style.zIndex = 20
      /* The way down in even steps of one unit. */
      path = []
      place.way.forEach((b, i, way) => {
        if (!i) return
        const a = way[i - 1], before = way[i - 2] ?? a, after = way[i + 1] ?? b, n = Math.round(Math.hypot(b[0] - a[0], b[1] - a[1]))
        for (let j = 0; j < n; j++) {
          const t = j / n
          path.push([0, 1].map((c) => .5 * (2 * a[c] + (b[c] - before[c]) * t + (2 * before[c] - 5 * a[c] + 4 * b[c] - after[c]) * t * t + (3 * a[c] - before[c] - 3 * b[c] + after[c]) * t ** 3)))
        }
      })
      things = []
      free = small.matches ? place.lands.flatMap((spot, i) => place.lower[i] ? [spot, place.lower[i]] : [spot]) : [...place.lands]
      wait = .9; count = 0; jump = thud = look = 0
      if (still.matches) things.push(...free.slice(0, 5).map(([x, y], i) => rest(good[i], x, y, i)))
      draw()
    }

    function send() {
      const scam = count % 4 === 2
      things.push({ img: picture(`message-${scam ? bad[Math.floor(count / 4) % 4] : good[count % 8]}`, 'bubble'), on: 'slide', scam, s: 0, v: 40, w: 31, x: 0, y: 0, lean: 0, flat: 1, sway: Math.random() * 6 })
      count++
    }
    /* Something drops into the pit: what lies near it hops. */
    function shove(x, y, hard) {
      for (const d of things) {
        if (d.on !== 'pit') continue
        const far = Math.hypot(d.x - x, (d.y - y) * 1.6)
        if (far && far < 150) { d.push -= hard * (1 - far / 150); d.tilt += (d.x > x ? 1 : -1) * hard * .22 * (1 - far / 150) }
      }
    }
    const fly = (d, to, high, time, then) => Object.assign(d, { on: 'air', from: [d.x, d.y], to, high, time, t: 0, then, w0: d.w, lean0: d.lean })

    function step(h) {
      for (const d of things) {
        if (d.on === 'slide') {
          const i = Math.min(path.length - 2, Math.floor(d.s)), [x, y] = path[i], [X, Y] = path[Math.min(path.length - 1, i + 6)], slope = Math.atan2(Y - y, X - x)
          // Steep parts are fast, flat parts slow it down a little.
          d.v += (560 * Math.sin(slope) - 1.15 * d.v + 60) * h
          d.v = Math.max(50, d.v)
          d.s += d.v * h
          const done = d.s / path.length
          d.w = lerp(31, 41, done)
          d.x = x; d.y = y - d.w * .22
          d.lean = (Math.abs(slope) > 1.57 ? slope - Math.sign(slope) * Math.PI : slope) * 57.3 * .8 + 6 * Math.sin(d.s / 26 + d.sway)
          d.seen = Math.min(1, d.s / 26)
          if (d.scam && !d.told && done > .35) { d.told = true; look = .0001 }
          if (d.s >= path.length - 2) {
            if (d.scam) fly(d, place.head, 58, .62, 'head')
            else {
              if (!free.length) { const old = things.find((o) => o.spot && o.on === 'pit'); if (old) { old.on = 'sink'; old.t = 0; free.push(old.spot) } }
              d.spot = free.shift()
              const far = Math.hypot(d.spot[0] - d.x, d.spot[1] - d.y)
              fly(d, d.spot, 34 + far * .13, .5 + far / 900, 'land')
            }
          }
        } else if (d.on === 'air') {
          d.t += h / d.time
          const t = Math.min(1, d.t), [x, y] = d.from, [X, Y] = d.to
          d.x = lerp(x, X, t)
          d.y = lerp(y, Y, t) - 4 * d.high * t * (1 - t)
          const W = d.then === 'land' ? place.size(Y) : d.then === 'in' ? 38 : 46
          d.w = lerp(d.w0, W, t)
          d.lean = d.lean0 + (d.then === 'in' ? 400 : d.then === 'head' ? -40 : (X > x ? 1 : -1) * 36) * t
          if (d.then === 'head' && !d.up && d.t * d.time > d.time - .3) { d.up = true; jump = .0001 }
          if (t < 1) continue
          if (d.then === 'land') { Object.assign(d, { on: 'pit', hop: 0, push: -95, tilt: 0, flat: .82 }); shove(X, Y, 120) }
          else if (d.then === 'head') fly(d, place.rim, 104, .92, 'in')
          else { d.on = 'gone'; d.img.remove(); thud = .0001 }
        } else if (d.on === 'pit') {
          // A spring: down again, a small bounce, still.
          d.push += (-d.hop * 210 - d.push * 9) * h * 1.6
          d.hop = d.hop + d.push * h
          d.tilt *= 1 - 5 * h
        } else if (d.on === 'sink') d.t += h * 1.6
      }
      things = things.filter((d) => { if (d.on === 'sink' && d.t >= 1) { d.img.remove(); return false } return d.on !== 'gone' })
      if (jump) { jump += h; if (jump > 1.5) jump = 0 }
      if (look) { look += h; if (look > 3) look = 0 }
      if (thud) { thud += h; if (thud > 1) thud = 0 }
    }
    let landed = false
    function draw() {
      /* The K notices a scam, ducks, jumps, heads it away and lands in the pit. */
      let up = 0, wide = 1, tall = 1, turn = 0
      if (look) turn = -5 * ease(Math.min(1, look * 3)) * (1 - ease(Math.max(0, Math.min(1, (look - 1.6) * 2.4))))
      if (jump) {
        const t = jump
        if (t < .14) { const p = ease(t / .14); tall = 1 - .13 * p; wide = 1 + .09 * p; landed = false }
        else if (t < .62) { const p = (t - .14) / .48; up = 4 * 36 * p * (1 - p); const s = Math.max(0, 1 - p * 3); tall = 1 + .1 * Math.sin(Math.min(1, p * 2) * Math.PI) - .13 * s; wide = 1 - .06 * Math.sin(Math.min(1, p * 2) * Math.PI) + .09 * s; turn += 13 * Math.sin(p * Math.PI) }
        else {
          const p = t - .62, s = Math.exp(-p * 7) * Math.cos(p * 19)
          tall = 1 - .12 * s; wide = 1 + .08 * s
          if (!landed) { landed = true; shove(place.head[0], place.foot + 20, 150) }
        }
      }
      k.style.transform = `translateY(${(-up * unit).toFixed(2)}px) rotate(${turn.toFixed(2)}deg) scale(${wide.toFixed(3)}, ${tall.toFixed(3)})`
      const beat = thud ? Math.exp(-thud * 5) * Math.sin(thud * 17) : 0
      bucket.style.transform = `scale(${(1 + .05 * Math.abs(beat)).toFixed(3)}, ${(1 + .07 * Math.abs(beat)).toFixed(3)}) rotate(${(3 * beat).toFixed(2)}deg)`
      for (const d of things) {
        const down = d.on === 'sink' ? ease(d.t) : 0, w = d.w * 1.24, lie = d.on === 'pit' || d.on === 'sink'
        d.img.style.width = `${(w * unit).toFixed(2)}px`
        d.img.style.zIndex = d.on === 'slide' ? 10 : d.on === 'air' ? (d.then === 'in' && d.t > .5 ? 30 : d.then === 'land' && d.t > .5 ? Math.round(d.to[1]) : 1300) : Math.round(d.y)
        d.img.style.opacity = d.on === 'slide' ? d.seen : d.on === 'sink' ? Math.min(1, (1 - d.t) * 3) : 1
        const squash = lie ? d.flat - Math.max(0, d.hop) * .012 : 1, lift = lie ? Math.min(6, d.hop) : 0
        d.img.style.transform = `translate(${((d.x - w / 2) * unit).toFixed(2)}px, ${((d.y + lift - w * .5 + down * w * .3) * unit).toFixed(2)}px) scale(${(1 - .35 * down).toFixed(3)}, ${(Math.max(.6, squash) * (1 - .6 * down)).toFixed(3)}) rotate(${(d.lean + (d.tilt ?? 0)).toFixed(2)}deg)`
      }
    }

    let frame, last, left = 0
    function play(now) {
      frame = requestAnimationFrame(play)
      const h = Math.min(.05, (now - (last ?? now)) / 1000)
      last = now
      if (Math.abs(valley.clientWidth - k0) > 2) start()
      wait += h
      if (wait > (count % 4 === 3 ? 2.1 : 1.25)) { wait = 0; send() }
      for (left += h; left >= 1 / 120; left -= 1 / 120) step(1 / 120)
      draw()
    }
    new IntersectionObserver(([{ isIntersecting }]) => {
      cancelAnimationFrame(frame)
      if (!isIntersecting) return
      last = undefined
      start()
      if (!still.matches) frame = requestAnimationFrame(play)
    }, { rootMargin: '-30px' }).observe(valley)
    valley.addEventListener('pointerdown', ({ clientX, clientY }) => {
      const box = valley.getBoundingClientRect()
      if (place) shove((clientX - box.left) / unit, (clientY - box.top) / unit, 170)
    })
  }
}
