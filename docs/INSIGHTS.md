# Family insights

A page for guardians: how many alerts there were in the last four weeks, which kinds, when and about whom, with a short
summary and something that could help. It needs no new data. A guardian's phone already has every alert of the last 30 days
(kind, name and time), so the server and the phones of the members do nothing for it.

## Who does what

| Part | Done by | Why |
|---|---|---|
| Counting, comparing, choosing what to mention | `Insights.kt`, plain code | Small models get it wrong: see below |
| The paragraph at the top | The model of the smarter checker, on the guardian's phone | It reads more easily than a list |
| Checking that paragraph | `Summary.holds` | Only true sentences may be shown |
| "What could help" | Words written by people | Advice about somebody in distress is nothing to improvise |

If there is no model, no memory, no time, or the paragraph does not pass, the page shows the app's own sentences and says
"Counted on this phone". No cloud service is involved.

## What we tried, 25 December 2026

- **Free writing.** Five models of 0.4 to 1.1 GB got the numbers and were asked for a summary. Among the answers: "Mia, a
  1-year-old" and "decreased by 1" for four alerts that became one. Only Qwen2.5-1.5B made no mistake, in two tries.
- **Choosing what matters most** out of four true sentences. The model in the app (run 2) began with a sensible one in 6 of 24
  tries, and with the least useful one in 12. Qwen2.5-1.5B managed 9 of 24.
- **Rewriting true sentences,** which is what the app does. With the engine of the app and run 2, 7 of 10 paragraphs passed. The three
  that were refused were really wrong: one said "in the morning" where the notes said "on Saturday".

The Qwen2.5-1.5B that was trained for the checks gets 8 of 10. One of the two refused ones was wrong, and the other could be read in two ways.

The Qwen3-0.6B for phones with less memory first got 0 of 10, because it answered with JSON as it does for the checks. Since the grammar makes every answer begin with "There", it gets 8 of 10 too.

After a change of the model, run `InsightsEngineTest` (how to is at the top of that file).
