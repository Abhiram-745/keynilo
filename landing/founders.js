/* The founders' cards. Up to 1100 px they are a row to swipe, which still scrolls by itself without this script. */
{
  const section = document.querySelector('.founders')
  const row = section.querySelector('.voices')
  const still = matchMedia('(prefers-reduced-motion: reduce)')
  if (window.EmblaCarousel) {
    section.classList.add('ready')
    // A card comes to rest where the first one started, also where the row begins inside the page's margin.
    const margin = () => parseFloat(getComputedStyle(row.firstElementChild).paddingLeft)
    const cards = EmblaCarousel(row, { align: margin, containScroll: 'trimSnaps', duration: 26, breakpoints: { '(min-width: 1101px)': { active: false } } })
    // A card that is partly hidden comes in when it is clicked, and a trackpad moves the row sideways.
    const figures = [...row.querySelectorAll('figure')]
    const wide = matchMedia('(min-width: 1101px)')
    row.addEventListener('click', ({ target }) => {
      if (wide.matches) return
      const card = figures.indexOf(target.closest('figure'))
      if (card >= 0) cards.scrollTo(Math.min(card, cards.scrollSnapList().length - 1), still.matches)
    })
    let swiped = 0
    row.addEventListener('wheel', (event) => {
      if (wide.matches || Math.abs(event.deltaX) <= Math.abs(event.deltaY)) return
      event.preventDefault()
      // One swipe sends many of these events, and moves one card.
      const again = event.timeStamp - swiped > 160
      swiped = event.timeStamp
      if (!again || Math.abs(event.deltaX) < 4) return
      if (event.deltaX > 0) cards.scrollNext(still.matches)
      else cards.scrollPrev(still.matches)
    }, { passive: false })
    row.addEventListener('keydown', (event) => {
      if (wide.matches) return
      if (event.key === 'ArrowLeft') cards.scrollPrev(still.matches)
      else if (event.key === 'ArrowRight') cards.scrollNext(still.matches)
      else return
      event.preventDefault()
    })
  }
}
