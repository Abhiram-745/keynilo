/* The code comes after the # of the link. Browsers keep that part to themselves, so this website never learns it. */
const code = location.hash.slice(1).toUpperCase()
if (/^[2-9A-HJ-NP-Z]{8}$/.test(code)) {
  document.querySelector('[data-code]').hidden = false
  document.querySelector('[data-no-code]').hidden = true
  document.querySelector('[data-open]').href = `keynilo://join/${code}`
  const spoken = document.querySelector('[data-spoken]')
  spoken.textContent = `${code.slice(0, 4)}-${code.slice(4)}`
  spoken.setAttribute('aria-label', [...code].join(' '))
}
