/* The phone in "Safer typing": somebody asks for a sign-in code, it is typed one key at a time, and the keyboard warns.
   It runs only while it is on the screen. */
{
  const phone = document.querySelector('.key-demo')
  const typed = phone.querySelector('.typed')
  const words = [...phone.querySelectorAll('.words span')]
  const keys = new Map()
  for (const key of phone.querySelectorAll('.keycaps i')) {
    const name = key.dataset.key || key.textContent
    key.dataset.char = key.textContent
    keys.set(name, key)
  }

  // What the strip above the keys offers, by the word so far. A space at the end means that the word is finished.
  const offers = {
    '': 'I The I’m', m: '“M” My Me', my: '“My” My Mum', 'my ': 'name number mum',
    c: 'can could come', co: '“co” come could', cod: '“cod” code codes', code: '“code” code codes', 'code ': 'is for to',
    i: 'is it in', is: '“is” is it', 'is ': 'the not a', 'i ': 'am will have',
    n: 'need now not', ne: 'need never new', nev: '“nev” never news', neve: '“neve” never nerve', never: '“never” never nerve', 'never ': 'said got had',
    s: 'said so see', sh: 'she should share', sha: '“sha” share shall', shar: '“shar” share sharp', share: '“share” share shared', 'share ': 'it that my',
    codes: '“codes” codes coded',
  }
  const suggest = () => {
    const last = typed.textContent.toLowerCase().match(/\S*\s?$/)[0]
    offers[last]?.split(' ').forEach((word, i) => { words[i].textContent = word })
  }

  let seen = false, wake
  const wait = async (ms) => {
    await new Promise((done) => setTimeout(done, ms))
    while (!seen || document.hidden) await new Promise((done) => { wake = done })
  }
  const between = (low, high) => low + Math.random() * (high - low)
  const has = (name, on) => phone.classList.toggle(name, on)

  async function press(name, change, hold = between(65, 105)) {
    const key = keys.get(name)
    key.classList.add('down')
    change?.()
    await wait(hold)
    key.classList.remove('down')
  }
  async function type(text) {
    has('tapping', true)
    for (const char of text) {
      const layout = /[0-9]/.test(char) ? 'numbers' : 'letters'
      if (char !== ' ' && phone.dataset.layout !== layout) {
        await wait(between(120, 200))
        await press('layout', () => { phone.dataset.layout = layout })
        await wait(between(170, 260))
      }
      await press(char === ' ' ? 'space' : char.toLowerCase(), () => {
        typed.textContent += char
        has('shift', false)
        suggest()
      })
      // Thumbs are quick inside a word, and slower between words and with numbers.
      await wait(layout === 'numbers' ? between(110, 210) : char === ' ' ? between(110, 190) : between(35, 115))
    }
    has('tapping', false)
  }
  // The delete key takes one letter, and then runs on while it is held down.
  async function clear() {
    has('tapping', true)
    const key = keys.get('delete')
    key.classList.add('down')
    for (let first = true; typed.textContent; first = false) {
      typed.textContent = typed.textContent.slice(0, -1)
      if (!/[0-9]{4}/.test(typed.textContent)) has('alert', false)
      suggest()
      await wait(first ? 420 : 75)
    }
    key.classList.remove('down')
    phone.dataset.layout = 'letters'
    has('shift', true)
    has('tapping', false)
  }

  async function chat() {
    has('live', true)
    for (;;) {
      has('alert', false); has('sent', false); has('shift', true); has('quiet', true)
      phone.dataset.layout = 'letters'
      typed.textContent = ''
      suggest()
      await wait(700)
      has('waiting', true); has('quiet', false)
      await wait(1500)
      has('waiting', false)
      await wait(1500)
      await type('My code is 482913')
      await wait(180)
      has('alert', true)
      await wait(3000)
      await clear()
      await wait(500)
      await type('I never share codes')
      await wait(450)
      typed.textContent = ''
      has('sent', true); has('shift', true)
      suggest()
      await wait(4200)
    }
  }
  if (!matchMedia('(prefers-reduced-motion: reduce)').matches) {
    let started = false
    new IntersectionObserver(([entry]) => {
      seen = entry.isIntersecting
      if (!seen) return
      if (started) wake?.()
      else { started = true; chat() }
    }, { threshold: .2 }).observe(phone)
    document.addEventListener('visibilitychange', () => { if (!document.hidden) wake?.() })
  }
}
