/* The founders' cards. Without this script the row still scrolls by itself. */
{
  const section = document.querySelector('.founders')
  const row = section.querySelector('.voices')
  const [back, on] = section.querySelectorAll('.turn button')
  const still = matchMedia('(prefers-reduced-motion: reduce)')
  if (window.EmblaCarousel) {
    section.classList.add('ready')
    // A card comes to rest where the first one started, also where the row begins inside the page's margin.
    const margin = () => parseFloat(getComputedStyle(row.firstElementChild).paddingLeft)
    const cards = EmblaCarousel(row, { align: margin, containScroll: 'trimSnaps', duration: 26 })
    const ends = () => {
      back.disabled = !cards.canScrollPrev()
      on.disabled = !cards.canScrollNext()
    }
    back.addEventListener('click', () => cards.scrollPrev(still.matches))
    on.addEventListener('click', () => cards.scrollNext(still.matches))
    row.addEventListener('keydown', (event) => {
      if (event.key === 'ArrowLeft') cards.scrollPrev(still.matches)
      else if (event.key === 'ArrowRight') cards.scrollNext(still.matches)
      else return
      event.preventDefault()
    })
    cards.on('select', ends).on('reInit', ends)
    ends()
  }
}
