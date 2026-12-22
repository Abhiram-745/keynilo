# Android app

A working skeleton you can run on a phone today. It starts with regex rules only, so you can test the
keyboard and warnings before your model is trained. Add the model later without changing any Kotlin.

![The three main screens: a pause before a reply, a held draft, and a support card](screens.png)

*Drawn from this code in a simulator. On a phone, they open in place of the keys.*

## How a message flows

```mermaid
flowchart LR
    N[Notification] --> L[MessageListenerService]
    K[Draft in the keyboard] --> P
    L --> P[SafetyPipeline]
    P --> C[Clean text] --> G{Regex rules hit?}
    G -- no --> OK[Do nothing]
    G -- yes --> M[Model in llama.cpp] --> V[Verdict]
    M -. missing or too slow .-> R[Rules decide] --> V
    V -- incoming --> W[Warning + RiskStore]
    V -- outgoing --> B[Strip, pause or support card]
    W --> B2[Keyboard pauses before the reply]
```

## Files

| File | What it does |
|---|---|
| `SafetyContract.kt` | Labels, actions, system prompt and the action table from `schema.md` |
| `PreFilter.kt` | Cleans text and runs the regex gate, so the model only sees suspicious messages |
| `SafetyClassifier.kt` | Inference wrapper: loads the GGUF, runs it with a time limit, unloads it when idle |
| `cpp/safety_llama.cpp` | Small bridge to llama.cpp: fixed output grammar, no chat memory, no logging |
| `SafetyPipeline.kt` | Joins the pieces and falls back to the rules when the model cannot answer |
| `MessageListenerService.kt` | Reads incoming message notifications, with consent, and shows our warning |
| `SafetyKeyboardService.kt` | Keyboard that checks drafts and pauses before a reply or send |
| `PauseView.kt`, `PauseActivity.kt` | The warn, pause and support screens, and the advice text |
| `SetupActivity.kt`, `Settings.kt` | Consent, on/off switches, model file picker, paste-to-check |
| `UrlChecker.kt` (two versions) | Does nothing in the `offline` app; asks Safe Browsing in the `cloud` app |
| `assets/prefilter_rules.json`, `assets/safety.gbnf` | Regex rules and output grammar, shared with Python |

## Run it

You need [Android Studio](https://developer.android.com/studio) and a phone with Android 11 or later.

**1. Open and run.** Open the `android` folder in Android Studio, wait for the sync, connect your phone
with USB debugging on, and press Run. Keep the build variant `offlineDebug`. (To use the command line
instead, install JDK 17 or later and run `./gradlew installOfflineDebug` inside `android`.)

**2. Set it up on the phone.** In the app: switch on both checks, allow notification access, choose the
apps to watch, turn on the Safety Keyboard and switch to it.

**3. Test without a second phone.** Debug builds list "Test messages from adb" as an app to watch.
Tick it, then run this on your computer:

```bash
adb shell "cmd notification post -S messaging --conversation 'Unknown' --message 'Unknown:Hi mum, my phone broke, this is my new number. Can you send 300 pounds today?' demo1 x"
```

A warning appears. Now open any chat app and tap its text box: the pause screen opens where the keys would
be. Test messages count for every app, but a real message only affects the app it arrived in. Run the
command again with other messages to see what gets through.

**4. Add the model engine.** Inside the `android` folder:

```bash
git clone --depth 1 --branch b13604 https://github.com/ggml-org/llama.cpp
```

In Android Studio's SDK Manager, *SDK Tools* tab, install NDK `29.0.14206865` and CMake `3.31.6`. Sync and
run again. The first build compiles llama.cpp and takes several minutes. Stay on tag `b13604`: llama.cpp
changes its C functions often, and `safety_llama.cpp` is written for that release.

**5. Add your model.** Copy `Llama-3.2-1B-SafetyKeyboard-Q4_K_M.gguf` to the phone's Downloads folder,
then tap *Choose the model file* in the app. To try the engine before you have trained anything, use the
[untuned base model](https://huggingface.co/unsloth/Llama-3.2-1B-Instruct-GGUF) (`Q4_K_M`, 808 MB). Expect poor
answers from it.

**6. Run the tests.** `./gradlew testOfflineDebugUnitTest`, or the green arrow beside `ContractTest` in
Android Studio, checks that the Kotlin prompt, cleaning and rules match the Python versions. Run it
whenever you edit the prompt or rules.

## How it blocks without AccessibilityService

A keyboard cannot see or stop the Send button inside a chat app. This is what it does instead:

- **Before a reply:** the listener remembers that a risky message arrived in, say, WhatsApp. When the user taps a text box there, the pause screen opens where the keys would be.
- **Before a send:** drafts are checked 0.7 seconds after typing stops, only in the apps the user picked. If a draft gives away money or private details, the keyboard takes the text back out of the box and holds it, so there is nothing to send. *Put my message back* unlocks after 10 seconds.
- **Someone in crisis:** the support card appears, the draft stays, and sending always works.

Know these limits and tell the judges about them:

- A fast typist can press the app's own Send button before the check finishes. The keyboard then offers advice on what to do next, such as calling the bank.
- The pause follows the app, not the exact chat, because a keyboard is not told which chat is open.
- Notifications miss chats that are open on screen, muted chats, and messages that the sender's app hides.
- Android 15 and later hide one-time codes from notification listeners. That is good for users, and it means the app never sees those codes.
- Voice notes, images and stickers are not checked.

## Which engine?

| Option | Status in December 2026 | Use it when |
|---|---|---|
| **llama.cpp** (this kit) | Active. Runs the GGUF from the notebook directly, supports grammars | Default choice |
| **MediaPipe LLM Inference** | Deprecated on Android and iOS. [Google's guide](https://developers.google.com/edge/mediapipe/solutions/genai/llm_inference) now redirects to LiteRT-LM | Avoid for new work |
| **[LiteRT-LM](https://ai.google.dev/edge/litert-lm/android)** | Google's replacement, with GPU and NPU support | You want speed on recent phones and have time to convert your model to `.litertlm` |

To switch, write another class that implements `SafetyClassifier` and create it in `SafetyPipeline`.

## Speed and size

Measure on your own phone, fully charged and again after ten minutes of use, and report the median and
the slowest 5%. The model writes about 30 tokens per answer, so expect a few seconds on a mid-range phone.
That is fine for incoming messages and noticeable on Send.

- The system prompt is processed once when the model loads, so later messages are much quicker than the first.
- The model needs roughly 1 GB of memory while loaded and is dropped after five quiet minutes.
- To go faster, train the model to write only the label and reasons, about a third fewer tokens. Take the confidence from the probability of the label's first token in `safety_llama.cpp`, which is also finer than the model's own three levels, and let `Policy.actionFor()` work out the action. Change the schema, grammar and training data together.

## Play Store and installing outside it

- **AccessibilityService:** Google Play [restricts it](https://support.google.com/googleplay/android-developer/answer/10964491). Apps that are not disability tools need a declaration and a separate consent screen. This kit does not use it.
- **Monitoring other people:** Play only allows apps that monitor someone else for parents and employers, with a constant notification and the [`isMonitoringTool`](https://support.google.com/googleplay/android-developer/answer/12955211) flag. This app is for the phone's own user. Do not add remote viewing, hidden mode or alerts that go out without the user pressing send.
- **"Restricted setting" message:** Android 13 and later can grey out notification access for apps installed from a file. Open *Settings > Apps > Safety Keyboard*, tap the three dots and choose [*Allow restricted settings*](https://support.google.com/android/answer/12623953). Try this well before demo day.
- **Developer verification:** Android is starting to require registered developers for apps installed outside Play, in four countries since September 2026 and worldwide in 2027. Installing with Android Studio or `adb` still works, and there is a [free account for students](https://developer.android.com/developer-verification/guides) that covers up to 20 devices.

## Prove the privacy claims

Run these in front of the judges. They are stronger than any slide.

```bash
# The offline app cannot use the internet: INTERNET is not in the list
adb shell dumpsys package org.example.safetykeyboard | grep "android.permission"

# Nothing about messages is written to the log while you test
adb logcat --pid=$(adb shell pidof org.example.safetykeyboard)

# The only saved files are settings.xml and your model (debug builds only)
adb shell run-as org.example.safetykeyboard ls shared_prefs files
```

Then switch on flight mode and show that everything still works.

## The optional cloud version

Choose the `cloudDebug` variant to add a *Check the link with Google* button to warnings.

1. Create a [Safe Browsing API key](https://developers.google.com/safe-browsing/reference), and restrict it to this app and this API.
2. Put `safeBrowsingKey=YOUR_KEY` in `android/local.properties`. Never commit that file.

Nothing is sent until the user taps the button. Google then gets the first four bytes of a hash, not the
link or message, though it does see the phone's IP address. The API is free for non-commercial use only.

Trusted-contact alerts need no cloud at all: the app opens the user's own messaging app with a short text
that leaves out the risky message, and the user presses send.

## Turning the skeleton into a product

- Replace the basic key layout. [FlorisBoard](https://github.com/florisboard/florisboard) (Apache 2.0) and [HeliBoard](https://github.com/Helium314/HeliBoard) (GPL 3.0) are open-source keyboards. Call `checkSoon()` after each key and `sendPressed()` from the Enter key.
- Ask teenagers and older adults to read every line in `Advice`. Change the words they stumble on.
- Test with TalkBack and the largest font size.
- Move advice text into `strings.xml` so it can be translated. The rules and training data are English only.
