'use strict'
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
   somebody types in the red bubble, the heart beats, and the bee flies from place to place and sits down there. With reduced motion everything stands still. */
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
    const folder = name.src.slice(0, name.src.lastIndexOf('/') + 1)
    let poses, wings
    // Where the bee can sit: on what, how far across and how far down it.
    const perches = [[name, .29, .035], [name, .425, .245], [heart, .3, .16], [name, .655, .37], [name, .505, .38], [name, .915, .36], [name, .07, .84], [name, .935, .82]]
    const place = ([on, x, y]) => {
      const a = on.getBoundingClientRect(), b = set.getBoundingClientRect()
      return [a.left - b.left + a.width * x - bee.offsetWidth * .55, a.top - b.top + a.height * y - bee.offsetHeight * .86]
    }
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
      const typing = picture % 48
      dots.forEach((dot, i) => { dot.style.translate = typing < 27 && Math.floor(typing / 3) % 4 === i ? '0 -26%' : '' })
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

/* Every time the footer comes into view, messages roll out of the phone and down the slide. The logo at the bend knocks the scams into the
   bucket; everything else lands in the pit, where the discs push each other about. A tap on the pit makes them hop.
   Lengths are units of the landscape picture, --k pixels each in style.css. */
{
  const land = document.querySelector('footer .land')
  if (land) {
    const things = land.querySelector('.things'), keeper = land.querySelector('.keeper'), sender = land.querySelector('.sender'), pails = land.querySelectorAll('.pail')
    const still = matchMedia('(prefers-reduced-motion: reduce)'), small = matchMedia('(max-width: 640px)')
    const folder = sender.src.slice(0, sender.src.lastIndexOf('/') + 1)
    const good = ['message', 'email', 'photo', 'website', 'family'], bad = ['hook', 'prize', 'bank']
    const R = 26, SLIDE = .56, G = 1150
    /* The middle of a disc on its way down, measured in the picture of the slide. */
    const way = [[228, 122], [300, 131], [400, 149], [500, 169], [600, 189], [700, 208], [790, 224], [860, 246], [902, 282], [898, 326], [850, 355], [760, 375], [680, 390], [600, 405], [520, 420], [440, 440], [375, 470], [345, 512], [368, 552], [430, 580], [500, 592], [600, 606], [700, 624], [800, 640], [880, 652], [950, 648], [1010, 620], [1050, 594]].map(([x, y]) => [(x - 166) * SLIDE + 60, (y - 80) * SLIDE + 64])
    /* The same way in even steps of one unit. */
    const path = []
    way.forEach((b, i) => {
      if (!i) return
      const a = way[i - 1], before = way[i - 2] ?? a, after = way[i + 1] ?? b, n = Math.round(Math.hypot(b[0] - a[0], b[1] - a[1]))
      for (let j = 0; j < n; j++) {
        const t = j / n, spline = (k) => .5 * (2 * a[k] + (b[k] - before[k]) * t + (2 * before[k] - 5 * a[k] + 4 * b[k] - after[k]) * t * t + (3 * a[k] - before[k] - 3 * b[k] + after[k]) * t ** 3)
        path.push([spline(0), spline(1)])
      }
    })
    const bend = path.findIndex(([, y], i) => i > 700 && y > (478 - 80) * SLIDE + 64)
    /* The floor of the pit: a little under the edge of the meadow in front of it. */
    const edge = [[0, 457], [148, 444], [288, 428], [388, 421], [488, 428], [588, 441], [688, 452], [798, 451], [918, 437], [1018, 434], [1148, 440], [1248, 450]]
    const at = (x) => { const i = Math.max(1, edge.findIndex(([X]) => X >= x)), [a, b] = [edge[i - 1], edge[i]]; return a[1] + (b[1] - a[1]) * (x - a[0]) / (b[0] - a[0]) }
    const pit = () => small.matches ? { from: 22, to: 566, floor: (x) => at(x + 560) + 149, most: 34, first: 11 } : { from: 588, to: 1240, floor: (x) => at(x) + 54, most: 46, first: 17 }

    let discs = [], hole, k, clock = 0, wait = 0, count = 0, swing = 0, thump = 0, puff = 0, k0 = 0
    const add = (kind, more) => {
      const img = new Image(104, 104)
      img.src = `${folder}disc-${kind}.webp`
      img.alt = ''
      things.append(img)
      const disc = { img, x: 0, y: 0, ox: 0, oy: 0, turn: Math.random() * 6, ...more }
      discs.push(disc)
      return disc
    }
    const drop = (disc, x, y, vx, vy) => Object.assign(disc, { on: 'pit', x, y, ox: x - vx / 120, oy: y - vy / 120, wide: 1 })
    /* The pit: positions remember where they were, so that pushing apart is all it takes. */
    function settle() {
      const list = discs.filter((d) => d.on === 'pit'), h = 1 / 120
      for (const d of list) {
        const vx = Math.max(-4.5, Math.min(4.5, (d.x - d.ox) * .996)), vy = Math.max(-2.7, Math.min(9, (d.y - d.oy) * .998)) // no push throws a disc into the sky
        d.ox = d.x; d.oy = d.y
        d.x += vx; d.y += vy + G * h * h
        d.touch = false
      }
      for (let round = 0; round < 5; round++) {
        for (let i = 0; i < list.length; i++) for (let j = i + 1; j < list.length; j++) {
          const a = list[i], b = list[j], x = b.x - a.x, y = b.y - a.y, far = x * x + y * y
          if (far >= 4 * R * R || !far) continue
          const long = Math.sqrt(far), push = (2 * R - long) / long * .46
          a.x -= x * push; a.y -= y * push; b.x += x * push; b.y += y * push
          a.touch = b.touch = true
        }
        for (const d of list) {
          const floor = hole.floor(d.x) - R
          if (d.y > floor) { d.y = floor; d.touch = true; d.ox += (d.x - d.ox) * .02 }
          // The sides lean outwards, so nothing stands in a column there.
          const lean = Math.max(0, floor - d.y) * .3
          if (d.x < hole.from + R - 20 + lean) d.x = hole.from + R - 20 + lean
          if (d.x > hole.to - R + 14 - lean) d.x = hole.to - R + 14 - lean
        }
      }
      for (const d of list) {
        const moved = d.x - d.ox
        if (d.touch) { d.ox += moved * .02; d.oy += (d.y - d.oy) * .06; d.spin = moved / R }
        if (Math.abs(moved) < .012 && Math.abs(d.y - d.oy) < .03 && d.touch) { d.ox = d.x; d.oy = d.y }
        d.turn += d.spin = Math.max(-.12, Math.min(.12, d.spin ?? 0))
      }
    }
    function ride(d, h) {
      const i = Math.min(path.length - 2, Math.max(0, Math.floor(d.s))), [x, y] = path[i], [X, Y] = path[i + 1], tx = X - x, ty = Y - y, long = Math.hypot(tx, ty) || 1
      const speed = 215 + 235 * ty / long
      d.v += (Math.max(130, speed) - d.v) * Math.min(1, h * 2.6)
      d.s += d.v * h
      d.x = x; d.y = y
      d.turn += d.v * tx / long / R * h
      // Round a bend a disc is seen from its edge.
      d.wide = .42 + .58 * Math.min(1, Math.abs(tx / long) * 1.25)
      if (d.scam && !d.seen && d.s > bend - 78) { d.seen = true; swing = .0001 }
      if (d.scam && d.s >= bend) { d.on = 'out'; d.t = 0; d.from = [d.x, d.y]; thump = .0001 }
      else if (!d.scam && !d.seen && d.s > bend - 60) { d.seen = true; puff = .0001 }
      else if (d.s >= path.length - 2) drop(d, d.x, d.y, 200 + Math.random() * (small.matches ? 60 : 260), -170 - Math.random() * 110)
    }
    /* Knocked off: a high curve that ends in the bucket. */
    function out(d, h) {
      d.t += h
      const t = d.t / .78, [x, y] = d.from
      d.x = x + (58 - x) * Math.min(1, t * 1.04)
      d.y = y + (372 - y) * t - 330 * t * (1 - t)
      d.turn -= 9 * h
      d.wide = 1
      if (t >= 1) { d.x = 58; d.y = 372 + (t - 1) * 330; if (t > 1.22) { d.on = 'gone'; d.img.remove() } }
      if (t >= 1 && !d.landed) { d.landed = true; clock = .0001 }
    }
    const spring = (t, quick, fade) => Math.sin(t * quick) * Math.exp(-t * fade)
    function pose(h) {
      const u = `${k}px`
      // The logo swings back a little, strikes and sways until it stands still. For real messages it only nods.
      let lean = 0
      if (swing) {
        swing += h
        const t = swing
        lean = t < .16 ? 13 * Math.sin(t / .16 * Math.PI / 2) : t < .29 ? 13 - 84 * ((t - .16) / .13) ** 1.7 : t < .55 ? -71 + 71 * (1 - (1 - (t - .29) / .26) ** 2) : 9 * spring(t - .55, 13, 4)
        if (t > 1.8) swing = 0
      } else if (puff) {
        puff += h
        lean = 7 * spring(puff, 9, 3)
        if (puff > 1.6) puff = 0
      }
      keeper.style.transform = `rotate(${lean.toFixed(2)}deg)`
      if (clock) clock += h
      const shake = clock ? 7 * spring(clock, 19, 4.6) : 0
      pails.forEach((pail) => { pail.style.transform = clock ? `rotate(${shake.toFixed(2)}deg) scaleY(${(1 - .06 * spring(clock, 16, 6)).toFixed(3)})` : '' })
      if (clock > 1.5) clock = 0
      thump += thump ? h : 0
      const pop = Math.max(0, 1 - wait * 4)
      sender.style.transform = `scale(${(1 + .035 * pop).toFixed(3)}, ${(1 - .03 * pop).toFixed(3)})`
      for (const d of discs) {
        if (d.on === 'gone') continue
        const grown = d.on === 'ride' ? Math.min(1, .25 + d.s / 46) : 1
        d.img.style.zIndex = d.on === 'pit' ? 2 : ''
        d.img.style.transform = `translate(${((d.x - R) * k).toFixed(2)}px, ${((d.y - R) * k).toFixed(2)}px) scale(${(grown * (d.wide ?? 1)).toFixed(3)}, ${grown.toFixed(3)}) rotate(${d.turn.toFixed(3)}rad)`
      }
    }
    function send() {
      const scam = count % 4 === 2
      add(scam ? bad[Math.floor(count / 4) % 3] : good[Math.floor(count * 1.3) % 5], { on: 'ride', s: 0, v: 90, scam })
      count++
    }
    function start() {
      discs.forEach((d) => d.img.remove())
      discs = []
      hole = pit()
      k = land.clientWidth / (small.matches ? 590 : 1248)
      k0 = land.clientWidth
      wait = 0; swing = thump = puff = clock = 0
      const first = still.matches ? hole.most : hole.first
      for (let i = 0; i < first; i++) drop(add(good[(i * 2 + Math.floor(i / 5)) % 5]), hole.from + 40 + Math.random() * (hole.to - hole.from - 80), hole.floor(hole.from + 100) - 60 - 34 * i, 0, 0)
      for (let i = 0; i < (still.matches ? 900 : 700); i++) settle()
      pose(0)
    }
    let frame, last, left = 0
    function play(now) {
      frame = requestAnimationFrame(play)
      const h = Math.min(.05, (now - (last ?? now)) / 1000)
      last = now
      if (Math.abs(land.clientWidth - k0) > 2) start()
      wait += h
      if (discs.filter((d) => d.on !== 'gone').length < hole.most && wait > (count % 5 === 4 ? 1.15 : .72)) { wait = 0; send() }
      for (left += h; left >= 1 / 120; left -= 1 / 120) {
        for (const d of discs) if (d.on === 'ride') ride(d, 1 / 120); else if (d.on === 'out') out(d, 1 / 120)
        settle()
      }
      discs = discs.filter((d) => d.on !== 'gone')
      pose(h)
    }
    new IntersectionObserver(([{ isIntersecting }]) => {
      cancelAnimationFrame(frame)
      if (!isIntersecting) return
      last = undefined
      start()
      if (!still.matches) frame = requestAnimationFrame(play)
    }, { rootMargin: '-40px' }).observe(land)
    land.addEventListener('pointerdown', ({ clientX, clientY }) => {
      const box = land.getBoundingClientRect(), x = (clientX - box.left) / k, y = (clientY - box.top) / k
      for (const d of discs) {
        const far = Math.hypot(d.x - x, d.y - y)
        if (d.on === 'pit' && far < 150) { d.oy = d.y + 2.7 * (1 - far / 190); d.ox = d.x - (d.x - x) / 60 }
      }
    })
  }
}
