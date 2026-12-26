/* The plain row remains scrollable without the carousel script. */
function mountCards(section) {
  const viewport = section.querySelector('.card-window')
  const cards = [...viewport.querySelectorAll('article')]
  const status = section.querySelector('.announce')
  const reduced = matchMedia('(prefers-reduced-motion: reduce)')

  // The slide sets the snap width. Its coloured panel extends into both neighbours.
  cards.forEach((card, i) => {
    const slide = document.createElement('div')
    slide.className = 'slide'
    slide.setAttribute('role', 'group')
    slide.setAttribute('aria-roledescription', 'slide')
    slide.setAttribute('aria-label', `${i + 1} of ${cards.length}`)
    card.before(slide)
    slide.append(card)
  })
  section.classList.add('ready')
  const drift = EmblaCarouselAutoScroll({
    playOnInit: false, startDelay: 0, speed: .7,
    breakpoints: { '(max-width: 659px)': { speed: .44 } },
  })
  const carousel = EmblaCarousel(viewport, {
    loop: true, dragFree: true, startIndex: 2, duration: 32,
    // Centre the pair together at the two-panel breakpoint in style.css.
    breakpoints: {
      '(min-width: 660px) and (max-width: 970px)': { align: (view, panel) => view / 2 - panel },
    },
  }, [drift])

  let visible = false
  let paused = false
  let dragging = false
  function sync() {
    if (visible && !document.hidden && !reduced.matches && !paused && !dragging &&
        !viewport.querySelector('a:hover, a:focus-visible') && !viewport.matches(':focus-visible')) {
      drift.play()
    } else {
      drift.stop()
    }
  }

  new IntersectionObserver(([entry]) => {
    visible = entry.isIntersecting
    sync()
  }).observe(viewport)
  document.addEventListener('visibilitychange', sync)
  reduced.addEventListener('change', sync)
  carousel.on('reInit', sync)
  // A vertical swipe can release the row without ever firing a slide settle.
  let resume
  carousel.on('pointerDown', () => {
    clearTimeout(resume)
    dragging = true
  })
  carousel.on('pointerUp', () => {
    dragging = false
    resume = setTimeout(sync, 1400)
  })
  viewport.addEventListener('focusin', sync)
  viewport.addEventListener('focusout', () => requestAnimationFrame(sync))
  viewport.querySelectorAll('a').forEach(link => {
    link.addEventListener('mouseenter', sync)
    link.addEventListener('mouseleave', sync)
  })

  // Pause to read a panel, leaving vertical scrolling entirely to the page.
  viewport.addEventListener('click', event => {
    if (event.target.closest('a') || reduced.matches) return
    paused = !paused
    sync()
  })
  viewport.addEventListener('keydown', event => {
    if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
    event.preventDefault()
    drift.stop()
    if (event.key === 'ArrowLeft') carousel.scrollPrev(reduced.matches)
    else carousel.scrollNext(reduced.matches)
    status.textContent = cards[carousel.selectedScrollSnap()].querySelector('h2').textContent
  })
}

if (window.EmblaCarousel && window.EmblaCarouselAutoScroll) {
  document.querySelectorAll('.cards').forEach(mountCards)
}
