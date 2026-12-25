# Keynilo landing page

Plain HTML, CSS and JavaScript. There is nothing to install or build.

**Deploy on Vercel:** import this repository, set **Root Directory** to `landing`, and leave Framework Preset on **Other**.

**Look at it here:** `python3 -m http.server -d landing 8000`, then open http://localhost:8000.

| Path | What it is |
| --- | --- |
| `index.html`, `style.css`, `main.js` | The page |
| `tour.html`, `tour.css`, `tour.js` | The tour: the app recording, played in the phone one part at a time |
| `video/` | The recording in seven clips, with a first picture of each. The app's real screens, drawn from its code, with made-up names and messages. The clips are cut from the app walkthrough, which is not in this repository |
| `flight.js` | The aeroplane's route round the headline. It never leaves the page |
| `plane.js`, `img/aeroplane.bin`, `img/plane-*` | The aeroplane in live 3D: a small WebGL renderer without any library, and the model, which `art/3d/model.py` writes. The pictures show the aeroplane where it starts, from the first moment until the 3D is ready, and for people who ask for less motion. Run `node art/stills.mjs` after a change to the model, `plane.js` or its route |
| `privacy.html`, `terms.html`, `install.html`, `404.html`, `read.css` | The pages to read. `python3 landing/art/pages.py` writes them from `docs/PRIVACY_POLICY.md`, `docs/TERMS.md` and the footer of `tour.html`: run it after a change to any of these |
| `get.js` | Makes the download button start the newest APK at once on Android. On other devices it leads to `install.html` |
| `img/art-*` | The people. All but `art-spot` were made for this page |
| `img/art-lens`, `art-parcel`, `art-chat` | Change with the picked message in "We spot the signs". The grandfather (`art-lens`) also stands in for messages without a picture |
| `img/art-nan`, `art-train`, `art-letter` | The pink, blue and coral cards. The table under the letter is drawn wider than the original, so it runs from edge to edge |
| `img/balloon`, `wild-flowers` | Stand on the line between two sections (`.bridge` in `style.css`) |
| `img/bubble`, `trap`, `table`, `pasta`, `art-selfie` | Not used at the moment |
| `alive.js` | Makes the people act: they type, blink, look around, breathe, and one tosses her parcel. A shader bends each flat picture around a few pins. A new picture needs its eyes and pins in `cast`, in its own pixels, and `data-alive` in `index.html` |
| `people.js`, `people/`, `art/people/` | The people that are redrawn in parts with joints. `art/people/<name>.mjs` draws one, `node art/people/build.mjs` writes the Lottie files into `people/`, and `data-person` in `index.html` plays one over its picture. `vendor/lottie.min.js` is lottie-web 5.13.0, canvas only (MIT). They replace `alive.js` one by one |
| `img/parts-*` | The typing fingers and the parcel, cut out of the pictures so that they can move. `python3 art/parts.py` writes them again |
| `img/spot-*` | Icons copied from the app (`android/app/src/main/res/drawable-nodpi`) |
| `img/guardian/` | The guardian, modelled and rendered in Blender by the scripts in `art/3d` (how to run them is at the top of `render.py`; `night.py` makes the one with the lantern, and `app.py` the parts for the Android app). Each loop has a `-still` picture for people who ask their device for less motion |
| `img/phone*` | The phone's frame and camera, from `art/3d/phone.py`. The screen inside it is HTML in `index.html`, in the app's own sizes. The walkthrough video uses the same phone |
| `art/roofs.mjs` | Draws the town that leads from day to night (rooftops, windows, the big window, the street) straight into `index.html`. `node art/roofs.mjs` writes it again |
| `img/day-*`, `img/night-*`, `sun`, `moon`, `cloud-*` | Landscapes, drawn by `art/scenery.html`. `node art/render.mjs` writes them again (needs Playwright) |
| `fonts/` | Bricolage Grotesque and DM Sans, cut down to the letters that English needs. Both are under the SIL Open Font License |

Pictures are kept by browsers for an hour. When one changes and has to be new for everybody at once, give it a new name.
