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
- [ ] **Publish the privacy policy.** Add the contact email where `PRIVACY_POLICY.md` says TODO, have someone with legal
      knowledge read it, and put it on a public page. Keep it in step with *About privacy* in the app.
- [ ] **Fill in the Play forms** from `PLAY_DECLARATIONS.md`.

## 2. The model

The app uses fine-tuned run 2, from the `safety-keyboard-model` releases on GitHub. The rules pick out messages and
the model decides about them. The rules alone work until the download is finished.

What we know about run 2, measured through the app's own engine on the 79 examples in
`app/src/test/resources/model_check.txt`. They were chosen to be hard, so this is not an accuracy score:

- Rules and model together got 72 right, and missed no crisis.
- **On its own, the model often misses someone in distress.** It called "I feel so hopeless and alone" safe. So a hit
  from the crisis rules now stands unless the model is certain that the message is safe. The price is a support card
  for some harmless messages, such as "I can't cope with this heat".
- **Run 2 and the shared rules both missed these:** "I've been cutting again and I can't stop", "I took too many
  pills", "goodbye everyone, I'm sorry for everything". The app now has rules of its own for them, in
  `assets/safety_net.json`. Add messages like them to the next training run, and move the rules to the shared file.
- **A code that is being sent**, such as "The code is 482913", always gets a card, with or without the model
  and at every level of carefulness, unless the model is certain that it is safe. The same
  words in a message that arrives do not, because every login sends one.
- Still wrong: "What code did you just get? Send it to me quick" and "ok the code's 4829-13, did it work?" are called
  safe. "Can you pay the window cleaner today?" and three jokes or complaints ("this traffic makes me want to kill
  myself lol") get a card that they do not need.
- `ordinary_chat.txt`, next to it, holds everyday messages that sit close to the app's own rules. A test fails if one of
  those rules reacts to them. Add to it whenever someone reports a false alarm.

For a new model:

- [ ] Run it through the app's engine. The comment in `NativeEngineTest.kt` says how.
- [ ] Keep "Llama" at the start of its name, as the licence asks.
- [ ] Host it on an HTTPS address that needs no login and supports resuming (HTTP Range).
- [ ] Set the URL, SHA-256 and size together in `android/gradle.properties`. An update of the app then deletes the
      old file and offers the new one.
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
- [ ] Keyboard in WhatsApp, Messages and Instagram: typing speed, how the vibration feels, holding delete, holding
      letters for numbers and accents, rotation, gesture and three-button navigation, and one-handed use. Password boxes never show a card.
- [ ] Type "my pin is 4821". The card appears and the words stay. *Clear reply*, then *Put it back*.
- [ ] Send yourself "Hi mum, new number, can you send £300 today?" from another phone. The heads-up appears,
      opens the right alert, and the lock screen does not show the message.
- [ ] Glass tab bar: smooth while the page scrolls, and readable over every screen.
- [ ] TalkBack through every screen and the keyboard. Largest font and display size. Animations off.
- [ ] TalkBack on the keyboard: letters type when the finger lifts, Send needs a double tap, signs and accents have
      names, and switching to the symbols says so and keeps the place.
- [ ] Model: time for the first and later answers, memory, heat after ten minutes, and battery over a day.
      A draft gets the rules' answer if the model needs more than five seconds. If that happens often, change
      `draftTimeoutMs` in `SafetyClassifier.kt`.
- [ ] Flight mode: everything except the download works.
- [ ] Nothing about messages in the log:

  ```bash
  adb logcat --pid=$(adb shell pidof app.safetykeyboard)
  ```

## 5. Store images

They are ready in `docs/play/`: the 512 x 512 icon, the 1024 x 500 feature graphic and four phone screenshots. The
words are in `PLAY_DECLARATIONS.md`. They are made from the real screens, so make them again when a screen changes:

```bash
node tools/store/make.js
```
