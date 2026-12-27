# Android app

Kotlin and Jetpack Compose, Android 10 and later, one module. Every message is checked on the phone, and stays there.

![Welcome, home, alert detail and the keyboard warning](screens.png)

## Build it

You need JDK 17 or later and the Android SDK. For the model engine you also need NDK `29.0.14206865` and CMake
`3.31.6`, from *SDK Tools* in Android Studio.

```bash
git submodule update --init --depth 1 android/llama.cpp
```

```bash
cd android && ./gradlew :app:assembleDebug
```

```bash
cd android && ./gradlew :app:testDebugUnitTest :app:lintDebug
```

Without the submodule the app still builds and runs on the rules alone, which is quicker for UI work.
`bundleRelease` refuses to build without it.

## How a message flows

```mermaid
flowchart LR
    N[Notification] --> L[MessageListenerService]
    K[Draft in the keyboard] --> P
    L --> P[SafetyPipeline]
    P --> C[Clean text] --> G{Rules hit?}
    G -- no --> OK[Forget it]
    G -- yes --> M[Model in llama.cpp] --> V[Verdict]
    M -. not ready or too slow .-> R[Rules decide] --> V
    V -- incoming --> W[Heads-up and encrypted alert]
    V -- outgoing --> B[Card above the keys]
    W --> B2[Reminder before the reply]
    W -. high risk, and the member said yes .-> G2[Family: only the kind of risk and the time]
```

## Where things are

In `app/src/main/java/app/safetykeyboard/`:

| Folder | What it holds |
|---|---|
| `detect/` | The contract from `docs/schema.md`, the rules, the pipeline, and the wrapper around llama.cpp |
| `model/` | The download: resume, SHA-256, pause, and the background job |
| `family/` | Optional: signing in, families, and alerts for guardians. With `model/`, the only code that goes online. [BACKEND_SETUP.md](../docs/BACKEND_SETUP.md) says how it works and how to switch it on |
| `keyboard/` | The keyboard service, its keys, word suggestions, swipe typing, and the warning card |
| `island/` | The island at the top of the screen: what it shows and when (`IslandScript`), how it goes with the camera of the phone (`Place`), how it looks and moves (`IslandBody`, `Shapes`), and its window over other apps (`IslandWindow`) |
| `listen/` | The notification listener, the chat apps it knows, and our own heads-up |
| `data/` | Settings, encrypted alerts and people, and daily counts |
| `connect/` | The ways in from the rest of Android: the quick check over other apps (selected text, Share, copied text), the Quick Settings tile, the widgets, and the buttons on a heads-up |
| `advice/` | Turns a verdict into plain words, highlights and helplines |
| `ui/screens/` | One file per group of screens, numbered as in the design |
| `ui/components/` | Buttons, switches, rows, sheets, headlines, and the liquid glass tab bar |
| `ui/theme/` | Type, shapes, and the light and dark colours |
| `ui/art/` | Mascot, icons and animated scenes |

`app/src/main/cpp/` is the small bridge to llama.cpp. `app/src/main/assets/` holds the rules and the grammar,
which are shared with the Python side.

## Artwork and motion

Choose the artwork by where it appears. The Compose components live in
[`ui/art/`](app/src/main/java/app/safetykeyboard/ui/art).

| Where | What to use |
|---|---|
| Privacy, setup, help and alert rows | `SpotIcon` in `Spots.kt` draws a flat illustration. `AdviceIcon` maps a warning symbol to its illustrated version. |
| Home quick actions and counts | `SpotImage` in `Spots.kt` draws the artwork edge to edge. Pair it with a visible label. |
| Tabs, buttons, compact warning chips and keyboard keys | `SafetyIcons.kt` defines line icons on a 24-unit grid and filled versions for selected tabs. |

Keep the text and accessibility label on the row or control. The decorative images have no description,
so TalkBack reads the action once. Give an icon-only button a label on its touch target.

The app loads the generated WebP artwork directly from [`drawable-nodpi/`](app/src/main/res/drawable-nodpi).
The `spot_*` files supply the illustrated icons. The `art_*` files supply scene layers, backgrounds
and the parts of the mascot. `Mascot.kt` puts those together, waves and
blinks. They are renders of the landing page's 3D guardian: `landing/art/3d/app.py` writes them again. Keep moving
parts separate when replacing assets. In `Scenes.kt`, the conversation and checkmark use the coordinate spaces of the
painted phone and yellow button. Update the anchors if you replace those two paintings. The heart above
the high-five and the sun and shooting star on Home are paths in `Embellishments.kt`.

[`tools/illustrations/scenes.py`](../tools/illustrations/scenes.py) produces the original SVGs and the Android
vector layers for the hand, switch, keyboard, sparks and Help heart. It leaves the WebPs untouched.
To rebuild those two vector scenes, run `python3 tools/illustrations/scenes.py turnon help` from the repository
root in a Python environment with NumPy, OpenCV, SciPy and scikit-image.

Use `rememberEntrance` or `PopIn` from `ui/theme/Motion.kt` for new scene layers. They start in their final
positions when Android's animator duration scale is zero. For custom animations, check `LocalReducedMotion`.

`ui/components/TabBar.kt` keeps the four touch targets fixed while the lens follows a drag. Releasing
selects one tab. Cancelling keeps the current page. `Glass.kt` uses a nearly opaque surface on Android
10–11, live blur on Android 12 and 12L, and adds edge refraction with `RuntimeShader` on Android 13 and later.

## Try it without a second phone

Debug builds list "Test messages from adb" as an app to check. Tick it, then:

```bash
adb shell "cmd notification post -S messaging --conversation 'Unknown' --message 'Unknown:Hi mum, my phone broke, this is my new number. Can you send 300 pounds today?' demo1 x"
```

The model's address, hash and size are in `gradle.properties`. How to check and change it is in `docs/RELEASE.md`.

For an emulator on a PC, build the engine for it too:

```bash
./gradlew :app:installDebug -Psafety.abis=arm64-v8a,x86_64
```

## Ways in from other apps

- **Select text**, then *Check this message* in the menu over it. **Share** does the same for text, screenshots and photos.
- **Check copied text** is a tile for Quick Settings, and a shortcut when you hold the app's icon.
- Four **widgets** for the home screen: *Protection*, *Your garden* (a flower for each day, taller the more was checked), *Quick
  buttons* and *Good to know* (a tip a day). They never say that something was flagged, because anybody can see a home screen.
- A **heads-up** has *Ask someone* and *It’s fine*. When somebody may be in danger it only has *Get help*.

*Settings > Around your phone* adds the widgets and the tile, and explains the rest.

Each widget is drawn for the exact sizes that the home screen gives it (`SafetyWidget.kt`). Their scenery comes from
`landing/art/widget_scenery.py`, and the pictures in Android's own list from `tools/widget_previews.py`.

The checks open `CheckActivity`, a sheet over the app that the person is in. Only `CheckCopiedActivity` reads the clipboard, and
other apps cannot open it. Android 12 and later say so on the screen each time an app reads it.

## Limits to know about

- **The Send button inside a chat app** cannot be seen or stopped by a keyboard. The card appears for strong rule matches while typing, with a fuller check after a short pause, so someone quick can send first. The card then says what to do next, such as calling 159.
- **The reminder before a reply** follows the app, not the exact chat.
- **Notifications miss** chats that are open on screen, muted chats, and messages that the app hides.
- **Android 15 and later** hide one-time codes from notification listeners, so the app never sees them.
- **The island** is a window over other apps, not an accessibility service, so Android keeps taps on the clock and battery for itself.
  What can be tapped hangs below them. It is not there on the lock screen, over apps that hide such windows, or while Do Not Disturb
  is on. The usual heads-up takes over on the lock screen and with Do Not Disturb. When the chat app shows a banner of its own, the island stays small for about five seconds,
  because Android draws banners on top of it.
- **Where the camera is** comes from Android. From Android 12 on that is its real outline, and before that a box around it, which some phones draw too big.
  *Line it up* on the island's page corrects it by hand. Phones with a notch, or with no camera in the screen, have no island while there is nothing to say.
- **Check links** (`web/LinkGuard.kt`) makes Keynilo Android's browser app, looks at the address and passes it on. It does not see links that are tapped inside a
  browser, links that open in an app of their own, such as YouTube, or pages that an app shows in a browser of its own. A short link hides where it goes.
- **Check web pages** (`web/PageGuard.kt`) reads the page in the browsers that `res/xml/page_guard.xml` names. Android 17 switches it off with Advanced
  Protection, and some bank apps refuse to run next to it. It can't see adverts in games and other apps, or words that are part of a picture. It
  warns about an advert's page, and does not take adverts away.
- **Photos, voice notes and stickers** in a chat are not checked. A screenshot is, when somebody shares it with the app, but the
  reader skips words: see [RELEASE.md](../docs/RELEASE.md).
- **The keyboard knows English only:** its suggestions, mended slips and swipe typing use a British word list. Swipe typing was
  measured on 4,816 real slides by volunteers: 91% gave the right word at once, and for 98% it was at least offered.
- **Family alerts** only tell about messages that arrive, never about what somebody types. They are for high risks, and the rules
  alone never call a scam that: this takes the downloaded model.
- **Phones from before about 2019** lack the processor instructions that the engine needs. They use the rules.

## Device tests

`DeviceTest` runs on a real Android: it types on the keyboard, posts a notification, and checks the encrypted history
and the engine. GitHub Actions runs it on Android 10, 12, 14, 15 and 16, and keeps pictures of the screens. With an emulator open:

```bash
./gradlew :app:connectedDebugAndroidTest -Psafety.abis=x86_64
```

## Screenshots

`ScreenshotTest` uses Robolectric and Roborazzi with sample data and reduced motion. From `android/`,
check the saved screenshots and run the separate tab gesture tests without a phone.

```bash
./gradlew :app:verifyRoborazziDebug --tests 'app.safetykeyboard.ScreenshotTest'
./gradlew :app:testDebugUnitTest --tests 'app.safetykeyboard.TabBarTest'
```

After an intentional visual change, record the new images and review the diff in
[`app/src/test/screenshots/`](app/src/test/screenshots). The two `extra Icons` sheets show the icon sets
in light and dark themes. Check the `huge` screenshots for text wrapping and artwork placement at 200% font scale.

```bash
./gradlew :app:recordRoborazziDebug --tests 'app.safetykeyboard.ScreenshotTest'
git diff --stat -- app/src/test/screenshots/
```

To compare screens that share a name and size with the original design, run the optional OpenCV script.

```bash
python3 ../tools/compare_screens.py /tmp/compare
```

## Prove the privacy claims

```bash
adb shell dumpsys package app.safetykeyboard | grep "android.permission"
```

```bash
adb logcat --pid=$(adb shell pidof app.safetykeyboard)
```

Then switch on flight mode: everything still works.
