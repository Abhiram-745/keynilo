# Design brief: Safety App (Android), UI refinement

> **Source of truth:** Figma file https://www.figma.com/design/9oflr89DcvHuyN08fnry6X/Safety-App (link access: anyone can edit). If a screenshot in this pack disagrees with the Figma file, the Figma file wins.

## What the app is

A privacy-first safety keyboard for **teenagers and older adults**. It reads incoming messages (through Android notification access) and the user's own drafts (through its keyboard). A small AI model runs **on the phone** and flags scams, pressure tactics, requests for money, codes or passwords, impersonation, secrecy or grooming, bullying and signs of self-harm. When something looks risky it gives a calm heads-up and a moment to pause. It never sends anything off the phone. The UK crisis line shown in the app is **Samaritans 116 123**.

The look we want is **Wise (the consumer money app)**: friendly, calm, confident, lots of well-made UI, and it must not look AI-generated.

## Files in this pack

- `screens/`: one image per screen, named by screen.
  - `01` to `04b`: clean 390×844 exports of the onboarding.
  - `05-home-editor-crop.png`: cropped from a Figma editor screenshot. It includes a blue selection outline and the "Zoom to selection" pill, and its tab bar is an unfinished earlier version.
  - `06-alert-detail-editor-crop-partial.png`: cropped from the editor and **cut off on the right edge**.
  - `08`/`09`/`10` `-older.png`: **earlier versions** from before the Wise polish. 08 and 09 still show empty placeholder boxes where the illustrations go. There is no screenshot of 07 Keyboard warning.
  - Use the Figma file or `figma/` exports for the current 05 to 10.
- `figma/`: where the `.fig` export and the per-screen PNG exports from Figma go. **If files are here, use them as the reference.**
- `illustrations/`: 10 flat 2D illustrations with transparent backgrounds (welcome, how-read, how-nudge, how-choose, privacy, turn-on, all-set, home-protected, trusted-people, get-help).
- `reference/`: an onboarding contact sheet and a close-up of the tab bar (an unfinished version).

## Screens

**Onboarding**
1. **01 Welcome**: illustration of a teen and a grandparent on their phones. Big headline "CHAT SAFELY. STAY YOU.", the line "A keyboard that gives you a gentle nudge when a message looks risky.", primary button "Get started", and the text button "I already set it up".
2. **02a How it works 1**: a grandparent with a magnifier over a phone. "We spot the signs". Next, with a page indicator.
3. **02b How it works 2**: a teen reading a warning on a phone. "You get a calm heads-up". Next.
4. **02c How it works 3**: a grandparent choosing from three options. "You stay in charge". "Got it".
5. **03 Privacy promise**: a house with a locked phone. "Your messages never leave your phone", then the question "Who should know when one looks risky?" with two cards: "Just me" (picked to begin with, everything stays on the phone) and "Family mode". The picture changes with the answer. "Carry on".
6. **04 Turn on**: a hand switching on a toggle. "Turn on in 3 steps", with a numbered list: 1 Turn on the keyboard, 2 Make it your keyboard, 3 Allow notification access. "Open keyboard list" and "Do this later".
7. **04b All set**: a teen and a grandparent high-fiving under a shield. "You're all set!". "Add someone I trust" and "Go to home". After family mode was picked: "Connect my family" and "Do this later".

**Main app** (liquid glass tab bar: Home, People, Help, Settings)
8. **05 Home**: avatar and "Hi Sam", a notification bell, a dark forest hero card "Protection is on · Checked on this phone" with the shield illustration, three quick actions (Check a text, Get help, Privacy), "Recent alerts" with "See all" and alert rows, and one "This week" bar chart (286) that also says how many looked risky. Until something was checked there is no chart.
9. **06 Alert detail**: back button, "Take a moment", a yellow category chip "Money or password ask", "From +44 7700 900482 · not in your contacts", the quoted message, an explanation card ("Asks for your bank code. Real banks never ask you to send a code…"), then the buttons "Block sender", "Ask someone I trust" and "It's fine".
10. **07 Keyboard warning**: the inline warning shown inside the keyboard while typing or before replying. It should be calm, short and easy to read at keyboard size. It offers advice and choices such as going back to the message, and a support card for crisis cases.
11. **08 Trusted people**: "Trusted people", "Pick who to ask when something feels off. They only see what you send them.", the trusted-people illustration, a list of people (avatar initial, name, relation, number, chevron), and "Add a person".
12. **09 Get help**: the get-help illustration (two people talking on a sofa), "You're not alone", "Unkind or upsetting messages are not your fault.", a dark forest card "Samaritans · free, day or night · 116 123" with "Call Samaritans", then "You don't have to reply", "Save it, then block the sender", "Tell someone you trust", and "In danger right now? Call 999."
13. **10 Settings**: "Settings", "How careful should we be?" as a segmented control (Relaxed / Balanced / Careful) with a helper line, toggles for Keyboard warnings, Check notifications and Larger text, rows for Language (English (UK)), About your privacy and Delete alert history.

## Design tokens

| Token | Value | Use |
|---|---|---|
| Mint | `#F2F5EE` | App background, tinted cards |
| Line | `#E3E8DE` | Dividers, card outlines, subtle fills |
| Green | `#9FE870` | Primary buttons, accents, chart bars |
| Forest | `#163300` | Headings, primary button text, dark hero cards |
| White | `#FFFFFF` | Cards on mint, secondary buttons |
| Warning chip | soft yellow (as in 06) | Risk category chip. Keep it gentle, never alarming red |

- **Display and headings:** Bricolage Grotesque (bold or extra-bold, tight leading).
- **Body, labels and buttons:** DM Sans.
- Radii: large rounded cards (about 20–28), pill buttons, circular icon chips.
- Spacing: a 4/8 pt grid, 20–24 side margins.

## Liquid glass tab bar (important)

A floating **oval pill** in the iOS 26 / ChatGPT mobile liquid glass style:
- It floats above the content with side margins, and content scrolls underneath it.
- **Refraction and blur:** the content behind is blurred and slightly bent at the edges.
- **Bright rim:** a thin, bright, specular highlight around the edge, lighter at the top.
- **Selected tab:** a **lighter inner pill** behind the selected icon and label, which slides between tabs.
- A soft drop shadow so it lifts off the background.
- Dark or tinted glass, so it stays clearly visible on the mint and white backgrounds. The current version is too faint: the alert text behind it bleeds through, and the labels are hard to read. Fix this without losing the glass look.
- Icons: Home, People, Help, Settings, in a consistent line-icon style.

## What to refine

- **Premium, not AI-made:** Wise-level polish. Strong type hierarchy, confident headline sizes, and no generic gradients, glows or stock layouts.
- **Consistent spacing and alignment:** one grid, consistent card padding and radii, and aligned baselines across all screens.
- **Illustrations:** keep them free-floating on the background, with no box, card or coloured rectangle behind them, like Wise. Replace the empty placeholder boxes on 08 and 09.
- **Complete 05 to 10** to the same standard as the onboarding, and design 07 Keyboard warning in the same style.
- **Accessibility:** teens and older adults use this. Body text at least 16 sp, large tap targets (48 dp or more), strong contrast (forest on green, not white on green), and a larger-text variant of the key screens.
- **Tone:** calm and reassuring, never scary. Warnings are "take a moment", not alarms.
- **Onboarding motion ideas:**
  - Illustrations float or pop in with a slight overshoot.
  - Headlines reveal line by line.
  - Elements slide or parallax between 02a, 02b and 02c.
  - The toggle on 04 flips on, the shield on 04b pops in, and the progress dots morph.
  - Buttons have a subtle press scale.
  - Respect reduced motion.
- **Tab transitions:** the selected inner pill slides with a spring, and the glass reacts subtly.

## What to output

1. Refined versions of all 15 screens (01 to 10, including 02a/b/c and 04b) as 390×844 frames, plus larger-text variants of 05, 06 and 07.
2. A component sheet: buttons (primary, secondary, text), cards, chips, list rows, toggles, the segmented control, the tab bar with its states, and the keyboard warning.
3. A handoff spec: tokens (colour, type scale, spacing, radii, shadows), component states, and motion specs (duration, easing, triggers). Compose-ready code or values are ideal, because the app will be built in Jetpack Compose.
4. Keep the copy as it is unless it is unclear. Keep it plain, kind UK English.
