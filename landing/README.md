# Keynilo landing page

Plain HTML, CSS and JavaScript. There is nothing to install or build, unless you change the 3D aeroplane.

**Deploy on Vercel:** import this repository, set **Root Directory** to `landing`, and leave Framework Preset on **Other**.

**Look at it here:** `python3 -m http.server -d landing 8000`, then open http://localhost:8000.

| Path | What it is |
| --- | --- |
| `index.html`, `style.css`, `main.js` | The page |
| `tour.html`, `tour.css`, `tour.js` | The tour: the app recording, played in the phone one part at a time |
| `video/` | The recording in seven clips, with a first picture of each. The app's real screens, drawn from its code, with made-up names and messages. The clips are cut from the app walkthrough, which is not in this repository |
| `flight.js` | The aeroplane's route round the headline. It never leaves the page |
| `plane.js`, `img/plane.bin` | The aeroplane in live 3D. `plane.js` is built from `art/plane.js` and [three.js](https://threejs.org) (MIT licence); the command is at its top. `art/3d/model.py` writes `plane.bin` |
| `img/art-*` | The people. All but `art-spot` were made for this page |
| `img/spot-*` | Icons copied from the app (`android/app/src/main/res/drawable-nodpi`) |
| `img/guardian-*`, `img/plane-still.webp` | The guardian and its aeroplane, modelled and rendered in Blender by the scripts in `art/3d` (how to run them is at the top of `render.py`; `night.py` makes the one with the lantern, and `app.py` the parts for the Android app). Each loop has a `-still` picture for people who ask their device for less motion |
| `img/phone*` | The phone's frame and camera, from `art/3d/phone.py`. The screen inside it is HTML in `index.html`, in the app's own sizes. The walkthrough video uses the same phone |
| `img/day-*`, `img/night-*`, `sun`, `moon`, `cloud-*` | Landscapes, drawn by `art/scenery.html`. `node art/render.mjs` writes them again (needs Playwright) |
| `fonts/` | Bricolage Grotesque and DM Sans, cut down to the letters that English needs. Both are under the SIL Open Font License |

Once the site has its address, put it in front of `/img/share.jpg` in `index.html` (`https://…/img/share.jpg`). Some apps only show the preview picture of a shared link when its address is complete.
