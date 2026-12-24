# Keynilo landing page

Plain HTML, CSS and JavaScript. There is nothing to install or build.

**Deploy on Vercel:** import this repository, set **Root Directory** to `landing`, and leave Framework Preset on **Other**.

**Look at it here:** `python3 -m http.server -d landing 8000`, then open http://localhost:8000.

| Path | What it is |
| --- | --- |
| `index.html`, `style.css`, `main.js` | The page |
| `img/art-*` | The people. All but `art-spot` were made for this page |
| `img/spot-*` | Icons copied from the app (`android/app/src/main/res/drawable-nodpi`) |
| `img/guardian-*`, `img/plane*` | The guardian and its aeroplane, modelled and rendered in Blender by the scripts in `art/3d` (how to run them is at the top of `render.py`; `app.py` makes the parts for the Android app). Each loop has a `-still` picture for people who ask their device for less motion |
| `img/day-*`, `img/night-*`, `sun`, `moon`, `cloud-*` | Landscapes, drawn by `art/scenery.html`. `node art/render.mjs` writes them again (needs Playwright) |
| `fonts/` | Bricolage Grotesque and DM Sans, cut down to the letters that English needs. Both are under the SIL Open Font License |

Once the site has its address, put it in front of `/img/share.jpg` in `index.html` (`https://…/img/share.jpg`). Some apps only show the preview picture of a shared link when its address is complete.
