# Build brief: Safety Keyboard Android app (Claude Code, Opus 5.6)

> **Source of truth for design:** Figma file https://www.figma.com/design/9oflr89DcvHuyN08fnry6X/Safety-App (link access: anyone can edit). Build the UI to match it, and the refined screens and handoff spec from Claude Design in `design-pack/`.

## Goal

Turn the existing skeleton into a **real, Play Store publishable Android app**: a privacy-first safety AI keyboard for **teenagers and older adults**. A fine-tuned **Llama-3.2-1B-Instruct**, exported as **GGUF Q4_K_M (about 808 MB)**, runs **on the device** through llama.cpp. It classifies messages into:

`safe`, `urgency_or_fear`, `financial_or_credential_ask`, `impersonation_or_secrecy`, `harassment_or_self_harm`

Keep the model at 1B. Do not propose a larger model: it must stay fast and fit comfortably on a phone.

Hard constraints carried over from the project:
- Android reads incoming messages with **NotificationListenerService**, and checks the user's drafts with its own **IME keyboard**.
- **No AccessibilityService** for messages or typing. (Since 2026-12-27 there is one optional exception, asked for by the owner: `web/PageGuard.kt`, off by default and limited to browsers.)
- UK crisis support: **Samaritans 116 123** (and 999 for immediate danger).

## What is already in this repo

- `android/`: the working skeleton (Kotlin, AGP 8.13.2, Kotlin 2.3.0, Gradle 8.14.3, minSdk 30, compileSdk/targetSdk 36, arm64-v8a). It uses plain Android Views, not Compose.
  - `PreFilter.kt`: `TextNormaliser` (NFKC, strips invisible characters, replaces links, emails, phones and long numbers with `<URL>`/`<EMAIL>`/`<PHONE>`/`<NUMBER>`, and trims to 400 head + 200 tail characters) and `PreFilter` (regex gate from `prefilter_rules.json`, with a weighted fallback).
  - `SafetyPipeline.kt`: clean → regex gate → model → verdict. One shared instance, an in-memory cache of the last 32 answers, falls back to the rules when the model is missing, too slow or broken. The model lives at `filesDir/model.gguf`.
  - `SafetyClassifier.kt`: `LlamaCppClassifier` with JNI (`NativeLlama`), a 12 s timeout with a native cancel, idle unload after 5 min, and a CPU-feature check (`asimddp`/`asimdhp`) so old phones fall back to the rules.
  - `cpp/safety_llama.cpp` + `cpp/CMakeLists.txt`: the llama.cpp bridge. It uses the GBNF grammar `assets/safety.gbnf`, keeps the system prompt prefix cached, and does no logging. It is pinned to llama.cpp **b13604**.
  - `SafetyContract.kt`: labels, actions (`allow`, `warn`, `block_and_pause`), the system prompt, strict JSON parsing, and the `Policy` action table.
  - `MessageListenerService.kt`: reads MessagingStyle notifications from watched apps only, after consent. It dedupes by hash and records risks in `RiskStore` (in memory).
  - `SafetyKeyboardService.kt`, `PauseView.kt`, `PauseActivity.kt`: a basic keyboard. It checks drafts 700 ms after typing stops, pauses before a reply when the listener flagged something, takes back risky sends, and shows a support card for crisis cases.
  - `Settings.kt`: the only stored data (switches, watched apps, one trusted number). `SetupActivity.kt`: the old setup screen.
  - Flavours: `offline` (no INTERNET permission) and `cloud` (optional Safe Browsing link check).
  - Tests: `ContractTest.kt` with `parity_cases.json`, plus `UrlCheckerTest`.
- `android/android.md`: how the skeleton works, how to build it, and how to test it with adb.
- `docs/schema.md`: the output JSON schema, system prompt, token layout and action table. **Do not change the prompt or schema** without retraining.
- `design-pack/`: `DESIGN_BRIEF.md`, screen images, illustrations, and `figma/` exports.

**Reuse the detection code as it is.** Move `PreFilter`, `SafetyPipeline`, `SafetyClassifier`, `SafetyContract`, `RiskStore`, the listener, the JNI bridge and the assets into the new app. Change them only where the new architecture needs it (for example, a model path or download state), and keep their behaviour and tests passing.

## Tech stack

- **Kotlin + Jetpack Compose**, single-activity, Navigation Compose.
- **Material 3, heavily customised**: a custom `ColorScheme`, `Typography` and shapes built from the tokens below. No default purple, and no stock Material look.
- Coroutines/Flow, DataStore (or the existing SharedPreferences) for settings, Room or a small local store for alert history (see Privacy).
- WorkManager or a foreground download for the model.
- Fonts bundled: **Bricolage Grotesque** (display and headings) and **DM Sans** (body). Both are SIL OFL.

### Design tokens
| Token | Value |
|---|---|
| Mint background | `#F2F5EE` |
| Line / divider | `#E3E8DE` |
| Green primary | `#9FE870` |
| Forest (text, dark cards) | `#163300` |

Illustrations are transparent PNGs that float free, with no box behind them. Convert them to WebP for the APK.

### Liquid glass tab bar
A floating oval pill like iOS 26 / ChatGPT mobile:
- Backdrop blur with refraction at the edges (for example, Haze or a custom RenderEffect/AGSL shader on Android 13+, with a fallback blur or translucent tint on older versions).
- A bright specular rim.
- A lighter inner pill behind the selected tab that slides with a spring.
- A soft shadow.
- Dark or tinted enough to stay readable over the mint background.
- Tabs: Home, People, Help, Settings.

## App structure

1. **Onboarding** (first launch only): 01 Welcome → 02a/b/c How it works (pager) → 03 Privacy promise → 04 Turn on (deep links to the keyboard settings, the input-method picker and notification access, with live status of each step) → model download step (see below) → 04b All set. Add onboarding motion as described in `DESIGN_BRIEF.md`, and respect reduced motion.
2. **Home (05)**: protection status (keyboard enabled? notification access granted? model ready?), quick actions, stats, recent alerts.
3. **Alert detail (06)**: category chip, sender, the message, a plain-English explanation built from the verdict's reasons, and the actions Block sender (explain how, in the chat app), Ask someone I trust (opens the user's messaging app with a short prefilled text that leaves out the risky message) and It's fine.
4. **Trusted people (08)**: add, edit and remove trusted contacts. Store them locally only.
5. **Get help (09)**: Samaritans 116 123 call button (`ACTION_DIAL`, so the user confirms the call), coping tips, and "In danger right now? Call 999."
6. **Settings (10)**: carefulness level (Relaxed / Balanced / Careful), toggles for keyboard warnings, checking notifications and larger text, watched apps, language, About your privacy, Delete alert history, model status (re-download or delete), and licences ("Built with Llama").

## Keyboard (IME) module

- An `InputMethodService` with a Compose-based input view (`ComposeView` inside the IME window).
- A proper key layout: letters, shift, symbols, delete with repeat, space, and an enter/send key. Consider adapting **FlorisBoard** (Apache 2.0) if building a full keyboard is too much. Respect its licence.
- Call the pipeline on the draft (debounced, as `checkSoon()` does now).
- **Inline warning (07)**: a calm strip or card above the keys showing the category and short advice, with "See why". Risky sends get a pause with choices. Crisis cases show the support card and **never block sending**.
- Pause before replying when the listener flagged a message in the same app (existing `RiskStore` logic).
- Keep password fields unchecked (`EditorInfo` input type), and never learn or log typed text.

## Notification listener

- Keep the existing consent gating: access granted in system settings, the "check notifications" switch on, and the app in the watched-apps list.
- Show a gentle warning notification that opens Alert detail.
- Handle rebinds, group summaries and MessagingStyle. Document the known limits: open chats, muted chats, and OTP messages hidden on Android 15+.

## On-device model (llama.cpp via JNI)

- Keep the existing JNI bridge and CMake setup (llama.cpp b13604, NDK 29.0.14206865, CMake 3.31.6), **or** move to llama.cpp's official `llama.android` example or a maintained binding if that is easier to keep up to date. Either way, keep the grammar-constrained JSON output, the cached system prompt prefix, the timeout and cancel, and no logging of message text.
- Vendor llama.cpp as a pinned git submodule or a download step in CI. Do not commit build outputs.

## Getting the model onto the phone

The GGUF is about **808 MB**. **Recommendation: download on first run** (with an option to do it later).
- Bundling would push the app past Play's size limits for the base module and make every update huge.
- Host the file on a stable HTTPS URL (for example, a GitHub Release asset or object storage). Record its **SHA-256** and byte size in the app.
- Download with resume (HTTP Range), and show progress, pause and retry. Prefer Wi-Fi, and warn on mobile data.
- Write to a temp file, **verify the SHA-256**, then move it atomically to `filesDir/model.gguf`. Delete bad files.
- Check free storage first (about 1 GB needed).
- Until the model is ready, the app still works on the regex rules, and the UI says so.
- Keep a "load from file" option for development only.
- The download is the **only** network use, next to families and a daily list of scam websites (added later, at the owner's request). It sends no identifiers beyond what any HTTPS request reveals.

## Privacy (core promise)

- **No network except the model download.** Make the release build have INTERNET only for that. Drop the `cloud` Safe Browsing flavour from the release, or keep it off by default and declare it.
- No analytics, crash reporting that uploads data, ads or accounts.
- Message text is processed in memory only. If alert history is kept so Home and Alert detail can show it, store it **locally, encrypted** (for example, SQLCipher or a Keystore-wrapped key), with a retention limit and "Delete alert history". Never store message text unless it is needed for the detail screen, and say clearly in the privacy screen what is stored.
- `allowBackup=false` and the existing `no_backup` rules. Exclude the model and any history from backup and device transfer.
- No message content in logs, including in native code.

## Play Store readiness

- **targetSdk 36** (or whatever the current Play requirement is at submission), minSdk 30.
- **Permissions and declarations:**
  - `BIND_NOTIFICATION_LISTENER_SERVICE`: notification access is a sensitive permission. Prepare the Play Console declaration explaining the core safety feature, and show a prominent in-app disclosure and consent before sending the user to the setting.
  - IME: declare the keyboard properly (`method.xml`). Explain in the listing that it is a keyboard, and give clear setup steps.
  - `POST_NOTIFICATIONS` for warnings.
  - INTERNET only for the model download.
  - No AccessibilityService, SMS or call-log permissions.
- **Data safety form:** state that messages are processed on the device and not collected or shared. If nothing leaves the device, "no data collected" applies. Check this against the final behaviour, including the model download host's logs.
- **Privacy policy:** a public URL is required. Draft one in `docs/PRIVACY_POLICY.md` covering on-device processing, the model download, local storage, retention and deletion, children's privacy, and contact details.
- **Content and audience:** decide the target age group. If it includes children, follow the Families policy. Keep the listing claims modest: it is a helper, not a guarantee.
- **Llama licence:** include "Built with Llama", the licence text and notice, and keep "Llama" at the start of the model name.
- **Signing:** Play App Signing. Create an upload keystore outside git, and read its passwords from environment variables or `local.properties` (git-ignored).
- **Release build:** R8/minify with keep rules for JNI, and produce a signed **AAB** (`bundleRelease`). Add 16 KB page-size support for native libs.
- App icon (adaptive), splash screen, and store listing assets and screenshots.

## Tests

- Keep the existing unit tests passing (contract and parity with Python, rules).
- Unit tests: normaliser edge cases, verdict → UI mapping, model checksum verification, and download resume.
- Compose UI tests for onboarding, Home, Alert detail and Settings, including large font scale.
- Instrumented tests for the IME warning and the listener, using the adb test notification from `android.md`.
- Screenshot tests (Paparazzi or Roborazzi) compared against the Figma exports.
- A CI workflow (GitHub Actions) that builds, runs unit tests and lint.

## Milestones

1. **Project setup:** Compose app shell with the theme, tokens and fonts. Move the existing detection code in, and get the unit tests green.
2. **UI:** all screens 01 to 10 from the design, the liquid glass tab bar, and onboarding motion.
3. **Services:** IME with the inline warning, and the notification listener wired to Home and Alert detail.
4. **Model:** llama.cpp build, first-run download with SHA-256 verification, progress UI, and rules-only fallback.
5. **Privacy and hardening:** storage, deletion, no logging, backup rules.
6. **Quality:** tests, accessibility (TalkBack, large text), performance and battery on a real phone.
7. **Release:** signing, AAB, privacy policy, Play declarations and the data safety draft. Produce a release checklist in `docs/RELEASE.md`.

Work milestone by milestone, commit after each, and keep a short `PROGRESS.md`.
