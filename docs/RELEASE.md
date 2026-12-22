# Release checklist

## 1. Before the first release

- [ ] **Keep or change the app ID.** It is `app.safetykeyboard` in `android/app/build.gradle.kts`. It can never
      change after the first upload to Play.
- [ ] **Make an upload key** and store it somewhere safe outside this repository:

  ```bash
  keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
  ```

- [ ] **Give the key to GitHub Actions** as four repository secrets: `UPLOAD_KEYSTORE_BASE64` (the output of
      `base64 -w0 upload.jks`), `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_ALIAS` and `UPLOAD_KEY_PASSWORD`. For
      builds on your own computer, put `storeFile`, `storePassword`, `keyAlias` and `keyPassword` in
      `android/keystore.properties`, which git ignores.
- [ ] **Publish the privacy policy.** Fill in the brackets in `PRIVACY_POLICY.md` and put it on a public page.
- [ ] **Fill in the Play forms** from `PLAY_DECLARATIONS.md`.

## 2. Switch the model on

Until this is done the rules make every decision, and release builds do not offer the download.

- [ ] Fine-tune, convert to GGUF `Q4_K_M`, and check it on the held-out messages. Decide the pass mark first.
      The untuned base model is not good enough: it called a "Hi mum, send £300" message safe.
- [ ] Keep "Llama" at the start of the model's name, as its licence asks.
- [ ] Host the file on an HTTPS address that needs no login and supports resuming (HTTP Range).
- [ ] Set all four values in `android/gradle.properties`:

  ```bash
  sha256sum model.gguf
  stat -c %s model.gguf
  ```

  ```properties
  safety.model.url=https://...
  safety.model.sha256=...
  safety.model.bytes=...
  safety.model.tuned=true
  ```

- [ ] Download it on a phone. Pause, resume, and switch to flight mode half way through.

## 3. Every release

- [ ] Raise `versionCode`, and `versionName` if it is a visible change.
- [ ] Ring or look up every number in `HelpScreen.kt` and `Advice.kt`. Last checked in December 2026.
- [ ] The Android workflow is green. Download `safety-keyboard-release-aab` from it, or run
      `./gradlew :app:bundleRelease` and `python3 ../tools/check_release.py app/build/outputs/bundle/release/app-release.aab`.
- [ ] Work through the phone tests below.
- [ ] Upload to internal testing first. Wait for the pre-launch report before you go further.
- [ ] Upload `mapping.txt` with it if Play does not pick it up from the bundle.

## 4. Phone tests

The automated tests run on a computer. These need a real phone. Use one from about 2020 and one current one.

- [ ] First run: every onboarding page, *Not now* on each disclosure, then *I agree*.
- [ ] Install from Play's internal track. A sideloaded build can hit Android's "Restricted setting" message.
- [ ] Keyboard in WhatsApp, Messages and Instagram: typing speed, holding delete, numbers and symbols, rotation, and
      one-handed use. Password boxes never show a card.
- [ ] Type "my pin is 4821". The card appears and the words stay. *Clear reply*, then *Put it back*.
- [ ] Send yourself "Hi mum, new number, can you send £300 today?" from another phone. The heads-up appears,
      opens the right alert, and the lock screen does not show the message.
- [ ] Glass tab bar: smooth while the page scrolls, and readable over every screen.
- [ ] TalkBack through every screen and the keyboard. Largest font and display size. Animations off.
- [ ] Model: time for the first and later answers, memory, heat after ten minutes, and battery over a day.
- [ ] Flight mode: everything except the download works.
- [ ] Nothing about messages in the log:

  ```bash
  adb logcat --pid=$(adb shell pidof app.safetykeyboard)
  ```

## 5. Store images

Play needs a 512 x 512 icon, a 1024 x 500 feature graphic, and at least two phone screenshots. The images in
`android/app/src/test/screenshots/` come from the real screens and are a good start.
