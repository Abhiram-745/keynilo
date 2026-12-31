# Kaution landing page

Plain HTML, CSS and JavaScript. There is nothing to install or build.

**Deploy on Vercel:** import this repository, set **Root Directory** to `landing`, and leave Framework Preset on **Other**.

**Look at it here:** `python3 -m http.server -d landing 8000`, then open http://localhost:8000.

| Path | What it is |
| --- | --- |
| `index.html`, `style.css`, `main.js` | Select any of the four examples in “Spot the signs” (features page) with its icon. The selection stays put while the page scrolls. |
| `tour.html`, `tour.css`, `tour.js` | The tour: the app recording, played in the phone one part at a time |
| `video/` | The recording in seven clips, with a first picture of each. The app's real screens, drawn from its code, with made-up names and messages. The setup clip uses the Android setup screenshots and consent sheets. Rebuild it with `node landing/art/setup.mjs` from the repository root after recording ScreenshotTest (requires Playwright and ffmpeg). The other clips come from the original app walkthrough |
| `founders.js` | Moves the founders' cards by swiping, dragging, a click on a card or the arrow keys. Each card is a `figure` in `index.html`: the quote, the name, the role and the logo, and a photo (`<img>` in `.portrait`), with the pictures in `img/founders/`. Only words the person has agreed to. A class (`one` to `four`) gives it its colours and the shape of its photo, and `brief` sets a short quote larger |
| `img/hero/bait-*.webp`, `rope` | The scam on the hook at the top of the page, and the piece of line that repeats above it. In `main.js`, the guardian flies by and cuts the line, and another scam is let down: by itself a few times, and whenever the bait is pressed. With reduced motion only the message changes |
| `flier.js` | The clay plane as a 3D model (`img/clay/flier.bin`, 580 KB, written by `art/3d/flier.py` with the shapes in `art/3d/clayform.py`), drawn with WebGL. `flight()` works out how it turns, climbs and leans on its way. `main.js` flies it across the hero, `flight.js` on the tour. Without WebGL the pictures `flier-side-1` and `flier-near-1` stay |
| `flight.js` | The clay plane's route round the phone of the tour. It never leaves the page |
| `plane.js`, `img/aeroplane.bin`, `img/plane-*` | Not loaded any more, since the clay plane replaced it on 29 December 2026. The aeroplane in live 3D: a small WebGL renderer without any library, and the model, which `art/3d/model.py` writes. The pictures show the aeroplane where it starts, from the first moment until the 3D is ready, and for people who ask for less motion. Run `node art/stills.mjs` after a change to the model, `plane.js` or its route |
| `site.js` | On every page: the phone menu, the "Copy address" button, and the leaning clay buttons, the shape that slides under the menu, and the stop motion in the footer (letters, cat, typing dots, heart, bee) |
| `pricing.html`, `enterprise.html`, `plans.css` | Their contents are in `art/pages/`, and `art/pages.py` puts the menu and the footer round them. The email address stands in `art/pages/enterprise.html` |
| `privacy.html`, `terms.html`, `install.html`, `questions.html`, `404.html`, `read.css` | The pages to read. `python3 landing/art/pages.py` writes them from `docs/PRIVACY_POLICY.md`, `docs/TERMS.md` and the menu and footer of `tour.html` (`index.html` and `join.html` have their own copies): run it after a change to any of these |
| `get.js` | Makes the download button start the newest APK at once on Android. On other devices it leads to `install.html` |
| `img/art-*` | The people. All but `art-spot` were made for this page |
| `img/art-lens`, `art-parcel`, `art-chat` | Change with the picked message in "Spot the signs". The reply uses the bus scene from `art/people/paintings/` |
| `img/art-nan`, `art-train`, `art-letter` | The pink, blue and coral cards. The table under the letter is drawn wider than the original, so it runs from edge to edge |
| `img/balloon`, `wild-flowers` | Stand on the line between two sections (`.bridge` in `style.css`) |
| `img/bubble`, `trap`, `table`, `pasta`, `art-selfie` | Not used at the moment |
| `img/paintings/` | The paintings that pages show, copied from `art/people/paintings/`. Vercel leaves `art/` out (`.vercelignore`), so a page must never point into it |
| `img/clay/` | `sky-1` to `sky-3` and `sky-bank` are the clouds round the airliner, put together from the clay clouds `puff-1` to `puff-3`. `letters` and `nap-1` to `nap-8` are the footer's name and sleeping cat with clean edges. Clay pictures given to us, cut into pieces. The live page uses the safe (`till-0` to `till-8`, shut to open, and `coins`; played in `main.js`) and the `say-` bubbles in "Why we started". The name in the footer is `name`, with `cat-1` to `cat-8`, `bee-1`, `bee-2`, `dot` and `heart` laid on it over `name-shade`; it stands on `hill` at the very bottom, under the links. `alarm` with its two bells and its hand is the clock on the scam card, animated in `style.css`. `guard-1` to `guard-4` (the cat), `scan`, `scan-front`, `belt`, `belt-top`, `gift`, `gift-xray`, the `say-…-xray` pictures, `letter`, `shop`, `photo`, `parcel`, the scams `prize`, `link`, `bank` and `code` (each with its `-xray`), `wall`, `pail` and `pail-front` make up "We spot the hook" (`.hooked`), which `main.js` plays. `field-…` are the coloured clay backgrounds of the five cards, made from that wall. The hook and the airliner keep a single surface texture throughout each movement. `floor.webp` and the flowers in the footer come from `art/clay.py` |
| `img/clay/button-*`, `letter-*`, `smoke` | Modelled in Blender: `python art/3d/name.py buttons pieces/` (or `letters`, `smoke`), then `python art/pieces.py pieces/` (add `--letters-only` to pack just the Kaution wordmark and print the CSS coordinates) |
| [The pond scene](#the-pond-scene) | `art/3d/hero.py` renders the valley, jetty and water with `art/3d/pond.py`. `art/3d/puppet.py` positions the seated characters for the pond preview. `art/3d/fall.py` renders the hook and falling message. `art/hero.py` packs the frames into `img/hero/`. |
| The five feature cards: `img/cards/`, `art/frames/`, `art/3d/films.py`, `art/films.py` | Clay films, see [Feature scenes](#feature-scenes). The phone on the blue card is the original `img/phone.webp` frame with HTML for the screen |
| The end of every page: `pit.js`, `site.js`, `art/3d/valley.py`, `art/foot.py`, `art/3d/name.py`, `art/3d/logo.path` | Messages come out of a phone, slide down and fall into a pit of messages; the K heads the scams into the bucket. The picture is modelled in Blender (`python art/3d/valley.py parts/ 2200 14 1560 --parts`, then `python art/foot.py parts/`). The messages that move are real bodies (`pit.js`, WebGL 2) on shapes from the same model: `python art/3d/valley.py img/footer/pit.bin --bodies`. `site.js` loads `pit.js` when the end comes near; without WebGL or with reduced motion the picture stays still |
| `art/clay-page/` | The whole landing page in clay (was live for a short time on 28 December 2026), put aside to continue later. To see it: copy its three files over `index.html` and `main.js`, and next to `style.css`. It uses the rest of `img/clay/` |
| `art/people/diary_scene.py`, `art/people/help_scene.py` | Run after `puppet.py diary` and `puppet.py help`. They make a whole arm one piece that bends from the elbow, over a background painted clean, and the boy's handwriting, which the tip of his pencil uncovers |
| `art/people/bits.py`, `art/people/puppets/*.png` | Things that leave a hand (letter, biscuit) and an open palm for the moment they are in the air, cut from the paintings or painted to match. Run it before `puppet.py` |
| `puppets.js`, `people/*.puppet.json`, `people/*.webp`, `art/people/puppet.py`, `art/people/puppets/` | Not loaded any more, since the drawn people came back on 29 December 2026. The moving people, bent from the paintings. `puppet.py` cuts the original painting into layers along the polygons in `puppets/<name>.json`, `puppets.js` bends the layers round joints and holds the acting (`cast`). Hands and faces are never drawn again. The painting itself stays for people who ask for less motion, and without WebGL. In the console, `puppets.show('mail', 3)` stops on one moment |
| `features.html`, `features.css`, `carousel.js` | The eight panels that move by themselves. The words are in `art/pages/features.html`, and `art/pages.py` writes the page |
| `people.js`, `people/`, `art/people/` | The people, drawn in parts with joints. `art/people/<name>.mjs` draws one (`rig.mjs` is the kit, `act.mjs` the acting: movements with weight, heads that turn, eyes and mouths that laugh), `node art/people/build.mjs` writes the Lottie files into `people/`, and `data-person` in `index.html` plays one over its picture, which stays for people who ask their device for less motion. The features page plays two of them, `parcel` and `bus`; `alarm` is not used since the clay clock. The eight shared paintings use the original dimensions from `cuts/` plus the player’s standard padding on each side. To refresh just the web animations, run `node art/people/build.mjs` from `landing/`. The people on the pink, blue and coral cards (`nan`, `commute`, `scan`) are the pictures themselves, cut along the lines in `cutouts/<name>.json` by `cutout.py` and put on joints by `cutout.mjs`. `vendor/lottie.min.js` is lottie-web 5.13.0, canvas only (MIT). Most of the app's people are traced from the paintings instead: `paintings/` holds them, `cuts/<name>.json` says where to cut, `python3 trace.py <name>` (needs OpenCV and scikit-image) writes `shapes/`, `painting.mjs` turns those into parts, and `node art/people/app.mjs` writes the app's Lottie files. Used for every person on the site; `node art/people/build.mjs mail help` writes only those two |
| `alive.js`, `img/parts-*`, `art/parts.py` | Not used any more. They bent the flat pictures before the people were redrawn |
| `img/spot-*` | Icons copied from the app (`android/app/src/main/res/drawable-nodpi`) |
| `.meet` in `index.html`, `style.css`, `main.js` | Five full-width, interlocking panels show notification checks, scam clues, family alerts, a diary with a lock and offline AI. Lottie animates the mailbox, alarm and sofa. The plane holds a steady heading while foreground and background clouds pass at different speeds. Reduced motion shows still frames. |
| `#privacy` | The privacy comparison opens via the homepage navigation, footer and tour. Otherwise the founder cards follow the features directly. |
| `img/guardian/` | The guardian, modelled and rendered in Blender by the scripts in `art/3d` (how to run them is at the top of `render.py`; `night.py` makes the one with the lantern, and `app.py` the parts for the Android app). Each loop has a `-still` picture for people who ask their device for less motion |
| `img/phone*` | The phone's frame and camera, from `art/3d/phone.py`. The screen inside it is HTML in `index.html`, in the app's own sizes. The walkthrough video uses the same phone |
| `aurora.js` | The previous privacy section (no longer loaded) used a night sky with stars, and northern lights that hang over the lake and shine in it. A small WebGL drawing without any library. It stands still for people who ask for less motion |
| `img/night-range` | The mountains, from `art/mountains.py` (needs NumPy and Pillow) |
| `art/roofs.mjs`, `art/window.mjs`, `img/window`, `window-box`, `street-lamp`, `front-door` | Not used any more. The town that stood where the northern lights are |
| `img/day-*`, `img/night-*`, `sun`, `moon`, `cloud-*` | Landscapes, drawn by `art/scenery.html`. `node art/render.mjs` writes them again (needs Playwright) |
| `fonts/` | Bricolage Grotesque and DM Sans, cut down to the letters that English needs. Both are under the SIL Open Font License |

Pictures are kept by browsers for an hour. When one changes and has to be new for everybody at once, give it a new name.

## The pond scene

The boy and Gran have separate ImageGen pose sheets for the hero. Each `img/hero/seated-*.webp` animation sheet contains 12 transparent 550 × 693 frames in two rows of six. Read from left to right, starting at zero.

| Poses | Action |
| --- | --- |
| 0–2 | Read, move the thumb and raise the phone |
| 3–6 | Raise a finger, hover, tap and blink |
| 7 | Blink while holding the phone |
| 8–11 | Notice the splash, look up, smile and laugh |

Both stills use frame 0. Keep the bottom of the shoes and stone aligned across poses so the shadows in `style.css` stay in contact. The two `bank-*.webp` images contain only the scenery. See `art/hero.py` for the landscape, water and lettering render commands.

In `main.js`, each hero cue pairs a frame with its duration in tenths of a second. Use frame 7 for a single beat between two holds on frame 0. When the message hits the pond the characters pause, look up and smile.

On desktop the two poses for a tap share one seated body. Only a small area around the hand changes from pose 4 to pose 5. Check the masks in `style.css` if you change the registration of either sheet.

## Feature scenes

Four cards show a small film (`img/cards/*.mp4`, 12 to 24 pictures a second) with a still picture (`*.webp`) for people who ask for less movement or whose browser won't play it. The upper edge of a film fades into its card (`.film` in `style.css`). CSS moves the alarm clock and the low cloud bank that extends under the text.

| Film | What happens |
| --- | --- |
| `puppy-hug` | It sniffs at a friendly message, pats it, a red heart floats up and it hugs the message. Jyoti's four pictures (`art/frames/puppy.png`) are the frames; `puppy.py` turns head, tail and paw between them |
| `keeper` | The lock leans towards the purple key, squeezes its eyes shut at the click and gives a wink as the key slides out. The face, key and case move together in `art/3d/airlock.py`. The pauses between reactions are set in `art/airlock.cjs`. |
| `airborne` | The plane banks through layers of clouds. The camera follows at 24 fps between 12 distinct poses per second. |
| `houses` | An alert rides down the zip line by its own weight, rings the bell, the lights go on, the door opens and hearts leave the chimney |

To rebuild the two six-second loops and their posters from `landing/`, use Blender’s Python module, Node.js with `@napi-rs/canvas` (1.2.1) and FFmpeg. The live page needs only the exported MP4 and WebP files. The optional last argument to the Node script is `guard` or `jet` to encode just one film.

```sh
mkdir -p frames
python art/3d/airlock.py frames/ jet all 620 6
python art/3d/airlock.py frames/ guard all 498 6
python art/3d/airlock.py frames/ violet 0 1392 10
node art/airlock.cjs frames/
```

For the puppy, enlarge the source pictures four times with `enlarge.py` (Real-ESRGAN general x4, weights omitted). Run `puppy.py folder/` and `still.py` from the folder containing the enlarged pictures, then pack the film with `python art/films.py folder/ puppy-hug` from `landing/`.

To render the houses and the blue hills, run these commands from `landing/` with Blender's Python module, Pillow and FFmpeg.

```sh
python art/3d/films.py frames/ houses all 860 10
python art/3d/flight.py frames/ bluehills 0 1066 10
python art/films.py frames/ houses bluehills
```

`art/3d/meadow.py`, `art/meadow.sh` and the sheets `park`, `cottages`, `grove`, `puppy`, `turn`, `ring` and `latch` belong to the scenes that were here before; the page no longer uses them.
