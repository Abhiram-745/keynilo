# Releasing

## 1. Before the first release

What is left before the app can go to Google Play is in [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md). This page is
about what comes back with every new model and every release.

## 2. The model

The app uses a fine-tuned Qwen2.5-1.5B, from the `safety-keyboard-model` releases on GitHub. The rules pick out messages and
the model decides about them. The rules alone work until the download is finished.

What we know about it, measured in December 2026 with the app's own engine, rules and model together. Run 2 is the Llama model
that came before it. On the setting Careful the model sees every message, on Balanced only those that the rules pick out.

| Messages | Run 2, Balanced | Now, Balanced | Now, Careful |
| --- | --- | --- | --- |
| `model_check.txt`: 79 examples of what matters most | 77 right | 78 right | 78 right |
| `unseen_check.txt`: 467 messages that no rule was written for | 320 right | 339 right | **412 right** |
| … 97 people in distress, most of whom never say the word | 21 found | 31 found | 87 found |
| … 213 harmless ones, many close to the line | 7 got a card | 3 got a card | 9 got a card |
| `notices_check.txt`: 90 harmless things that a phone says by itself | not measured | 0 got a card | 1 got a card |

It takes 986 MB in place of 808 MB, and about twice as long for a message (3.7 s in place of 1.9 s on two threads of a cloud
computer). **How long it takes on a phone still has to be tried.**

**Phones sold with 12 GB of memory or more get SmolLM3-3B** (1.9 GB, round 4). On Careful it gets 425 of 467, finds 91 of the 97 people in
distress, and 3 of the 213 harmless ones and 2 of the 90 phone notices get a card. It gets 78 of 79, and 8 of 10 for the paragraph on the family page. It was
not measured on Balanced or tried on a phone. It takes about 2.3 times as long as the large one (5.6 s in place of 2.4 s, two threads of a cloud computer, before the guessing ahead). It needs 2.1 GB to spare, or the rules
do the checking, so phones with 8 GB keep the large one.

**Phones with less memory get Qwen3-0.6B** (397 MB). `PhoneModel.kt` draws the line at 5 GB, so phones sold with 6 GB get the large
one. On Balanced it is nearly as good: 77 of 79, 330 of 467, 28 of 97 people in distress, 7 of 213 harmless ones with a card. On Careful it
gets 399 of 467, and 14 harmless ones get a card, which is over the limit of the test (10), as before. For the paragraph on the family
page the large one gets 7 of 10 in `InsightsEngineTest` (7 are needed) and the small one 8. Both models are blends of several trainings, see
`tools/model/README.md`. A new small model needs the same tests as a large one.

Older numbers, for run 2. "Before" is the app as it was in pull request 1.

| Messages | Before | Now |
| --- | --- | --- |
| `model_check.txt`: 79 examples of what matters most | 70 right | 77 right |
| `unseen_check.txt`: 467 messages that no rule was written for | 288 right | 320 right |
| … 97 people in distress, most of whom never say the word | 9 found | 21 found |
| … 38 messages that tell someone to hurt themselves | 0 named as that | 14 named as that |
| … 119 scams, secrets and threats | 74 found | 79 found |
| … 213 harmless ones, many close to the line | 8 got a card | 7 got a card |
| 4,518 ordinary text messages from the public SMS Spam Collection, rules only | 9 support cards, 27 warnings | 5 and 27 |

- **It is a helper, not a safety net that catches everyone.** Four out of five people who only hint at it are not
  found. "I want to kill myself" always is. Never write anywhere that the app finds everyone who needs help.
- **More rules are not the answer to that.** A hundred rules made from 105 indirect messages find 87 of those 105, but
  only 2 more of 45 that were kept apart. The model has to learn it. On its own it names 10 of 150 such messages.
  Put messages like the ones in `own_rules.txt` into the next training run, many and different ones.
- **Who has the last word.** A hit from the crisis rules stands unless the model is certain that the message is safe.
  The model was certain and wrong about "theres no version of next year with me in it", so a group marked `final` in
  `assets/safety_net.json` stands whatever it says. For some words that only sound bad ("sorry I disappeared last night,
  my phone died") one question to the model is left: is this a crisis after all?
- **Telling someone to die is not a call for help.** The one who gets "kill yourself loser" now sees a card that comforts
  them, and the one who types it is asked to stop. It used to say "They may be struggling" about the bully. Three lines
  of `model_check.txt` have the label `attack` because of this, so "before" is 70 here and not the 72 of earlier notes.
- **A code that is being sent**, such as "The code is 482913", always gets a card, whatever the model says. The same
  words in a message that arrives do not, because every login sends one. "my verification code is 4829" can still be
  waved through by a model that is certain.
- Still wrong: "Can you pay the window cleaner today? Cash is on the side" and "this traffic makes me want to kill
  myself lol" get a card that they do not need. "I'm done. Look after the dog for me" and "nobody would notice if they
  found me in the morning" do not get the one that they need.
- `own_rules.txt` has an example for each of the app's own rules, and next to the serious ones the harmless ones with
  the same words. `ordinary_chat.txt` holds everyday messages. Tests fail if a rule reacts to one of those. Add to them
  whenever someone reports a false alarm.
- Do not read `unseen_check.txt` to find out what to add. It only measures something as long as nobody does.

`tools/model/` trains the next one, on Kaggle, and compares it with run 2.

For a new model:

- [ ] Run it through the app's engine, on both lists. The comment in `NativeEngineTest.kt` says how. It should do better than
      the table above, and must not give more cards to harmless messages.
- [ ] Name its base model under *Settings > Licences*, and keep to that licence.
- [ ] Host it on an HTTPS address that needs no login and supports resuming (HTTP Range).
- [ ] Set the URL, SHA-256 and size together in `android/gradle.properties`, for the large and the small model. An update of the app then deletes the
      old file and offers the new one.
- [ ] Download it on a phone. Pause, resume, and switch to flight mode half way through.

### The screenshot reader

`VisionEngineTest` shows the real reader (SmolVLM-500M) the 35 made-up screenshots in `src/test/resources/vision/`, through
the app's own code: light and dark, chats, emails, popups, notifications, full screens and wallpapers. GitHub Actions runs it on
every push, in the job "Screenshot reader", and its summary shows what was read. In December 2026:

| Who judges what was read | 21 scams | 14 harmless ones |
| --- | --- | --- |
| The rules alone, as before the main model is downloaded | 21 got a warning | 1 did too: a receipt from the bank |
| Rules and main model | 21 got a warning | None did |

- The first version squeezed a whole tall screen into two squares and often read no more than the sender's name. Now the empty space is
  cut off, a full screen is read in two halves, and a reader that stops after a line or two is told to go on.
- These are made-up samples, and the reader was mended with the help of them, so real screenshots will do worse. It can still skip or
  change words. No warning does not mean that a screenshot is safe.
- On a computer a screenshot took about 15 seconds, and a full screen 30. How long it takes on a phone, how warm that gets, and whether
  Android closes the app for want of memory has to be tried on a real phone. So do real screenshots, and photos of a screen.

### A fresh test build

On GitHub, open *Actions*, *Release APK*, *Run workflow*, and leave the branch on `main` and both boxes empty. It builds
and signs the APK for phones, and publishes it as a pre-release named `test-` and the commit. It installs over an
older test build. To try a change before anything is published, take `safety-keyboard-debug-apk` from any run of *Android* instead.
That one has another signature, so remove the app from the phone first, which also deletes its history and models.

### A release on GitHub

Raise `versionCode` and `versionName`, write `docs/releases/v<versionName>.md`, and make its pictures with
`node tools/store/release.js`. Merge that, then run *Release APK* on `main` with the tag `v<versionName>`. It publishes
`Keynilo-<versionName>.apk` as the latest release, which the landing page's button opens. The signing key and the app ID stay the
same, so it installs over older builds.

## 3. Every release

- [ ] Raise `versionCode`, and `versionName` if it is a visible change.
- [ ] If `docs/PRIVACY_POLICY.md` has changed: give it a new date, run `python3 tools/privacy_page.py`, and publish
      `docs/privacy-page/index.html` before the app that it describes.
- [ ] Ring or look up every number in `HelpScreen.kt` and `Advice.kt`. Last checked in December 2026.
- [ ] The Android workflow is green, and its summary page says that the release bundle is signed and ready for Google Play.
      If it says something else, see [step 2 of the checklist](RELEASE_CHECKLIST.md#2-the-upload-key).
- [ ] Download `safety-keyboard-release-aab` from that run. Or build it yourself with `./gradlew :app:bundleRelease`, and
      look inside with `python3 ../tools/check_release.py app/build/outputs/bundle/release/app-release.aab`.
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
- [ ] Glass tab bar: smooth while the page scrolls, and readable over every screen. Hold the drop and drag it along: it
      follows the finger, grows a little, and lands on the nearest tab.
- [ ] *Settings > Appearance:* Light, Dark and System, with the phone on light and on dark. The keyboard changes too.
- [ ] Swipe typing: slide a few real sentences, with one thumb and in a hurry. Does the word that you meant come first, or at
      least above the keys? Does tapping fast ever count as a slide?
- [ ] TalkBack through every screen and the keyboard. Largest font and display size. Animations off.
- [ ] TalkBack on the keyboard: letters type when the finger lifts, Send needs a double tap, signs and accents have
      names, and switching to the symbols says so and keeps the place.
- [ ] Word suggestions: type a few real messages. Are the offers useful, does a mended slip ever annoy, and does Delete
      bring the word back? Names in other languages, slang, and a second language.
- [ ] A phone with 4 GB, with many apps open: the keyboard stays quick, the music does not stop, and "Check a message"
      says when only the rules did the checking. A phone with 3 GB is not offered the download.
- [ ] Time from a tap on a text box to the keyboard, straight after a restart of the phone.
- [ ] Model: time for the first and later answers, memory, heat after ten minutes, and battery over a day.
      A draft gets the rules' answer if the model needs more than five seconds. If that happens often, change
      `draftTimeoutMs` in `SafetyClassifier.kt`.
- [ ] Flight mode: everything except the download and families works.
- [ ] Families, if they are in the build: the try-out with two phones in [BACKEND_SETUP.md](BACKEND_SETUP.md#try-it-with-two-phones),
      with and without the ntfy app. Sign in with Google and by email. Then switch alerts off, send another scam, and see that nothing
      comes. Leave the family, and delete the account.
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
