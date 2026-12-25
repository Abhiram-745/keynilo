/* The download buttons lead to the newest version's page on GitHub. On Android, this looks up the file itself, so that the
   download starts with one tap. Anywhere else, the first stop is the page that explains how to install it. */
const android = /Android/i.test(navigator.userAgent)
document.querySelectorAll('[data-get]').forEach((link) => link.addEventListener('click', async (event) => {
  if (event.ctrlKey || event.metaKey || event.shiftKey) return
  event.preventDefault()
  let place = link.href
  if (!android && !document.querySelector('.steps')) place = 'install.html'
  else try {
    const answer = await fetch('https://api.github.com/repos/Abhiram-745/keynilo/releases/latest', { signal: AbortSignal.timeout(3000) })
    place = (await answer.json()).assets.find(({ name }) => name.endsWith('.apk')).browser_download_url
  } catch { /* the page it is */ }
  location.href = place
}))
