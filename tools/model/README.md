# Training the on-phone model

Fine-tunes a small Qwen model that gives the same answers in the same format as run 2, the Llama model that the app had before, and
measures both on the same messages.

## Run it on Kaggle

1. Open [the notebook in Kaggle](https://www.kaggle.com/kernels/welcome?src=https://github.com/Abhiram-745/keynilo/blob/main/tools/model/train_on_kaggle.ipynb).
2. In *Session options*, choose **GPU T4 x2** and turn **Internet** on.
3. **Save Version > Save & Run All.** The page can be closed.

The output has the models (`.gguf`), `results.json` with the comparison, and the logs. `QUICK_TEST = True` tries all steps in a
few minutes first.

## Which model

| | |
|---|---|
| `Qwen/Qwen2.5-1.5B-Instruct` | **In the app now**, from the second round. 986 MB |
| `Qwen/Qwen3-0.6B` | **On phones with less memory**, from the first round. 397 MB and faster. The second round made it worse |

On the 1,496 messages of the test set, the model alone:

| | Run 2 (Llama 1B) | 1.5B, round 1 | 1.5B, round 2 | 0.6B, round 1 | 0.6B, round 2 |
|---|---|---|---|---|---|
| Risky messages noticed | 82.0% | 88.8% | 89.9% | 87.9% | 87.5% |
| Harmless ones flagged | 11.4% | 4.3% | 4.2% | 6.7% | 6.5% |
| Exactly right | 81.6% | 91.2% | 91.7% | 88.9% | 89.0% |

It still notices fewer scam texts than run 2 did: 217 of 250, not 230.

### Round 3: phone notices, and blends

Both models took some harmless phone notices ("Battery low", "Powering off") for threats. Two more trainings with `written/round3.txt`
cured that, but each result was worse than before at something else, such as distress or scam texts. The average of several trained models
(`blend.py`) is better than its parts:

- **Large:** 1.5B of round 2, round 3 and round 3b, from their Q4_K_M files.
- **Small:** 0.6B of round 1 and round 3, from their Q8_0 files.

| | Large, round 2 | Large, blend | Small, round 1 | Small, blend |
|---|---|---|---|---|
| Risky messages noticed | 89.9% | 89.6% | 87.9% | 87.8% |
| Harmless ones flagged | 4.2% | 3.2% | 6.7% | 5.9% |
| Exactly right | 91.7% | 92.3% | 88.9% | 89.7% |
| In the app, unseen, Balanced (467) | 334 right | 339 right | 331 right | 330 right |
| In the app, unseen, Careful (467) | 411 right | 412 right | 387 right | 399 right |
| ... distress noticed, Careful (97) | 89 | 87 | 83 | 87 |
| ... harmless flagged, Careful (213) | 7 | 9 | 17 | 14 |
| Harmless phone notices flagged, Careful (90) | 11 | 1 | 7 | 0 |

The gains outside phone notices are small, and several candidates were compared on these same messages, so do not read much into them.
Round 3b had only 120 of the harmless notices that `expand.py` wrote. With all 571, the models trusted short service texts too much.

Both are Apache 2.0. Qwen3.5-0.8B does not fit yet: the app's bridge keeps the system prompt in memory and forgets each message
after it, and that model's memory cannot be cut back like that.

`safety_llama.cpp` sees from the model whether to write the ChatML layout of Qwen or the one of Llama. The system prompt, the grammar
and the JSON stay the same.

## The messages

`prepare.py` builds everything from these, with each download pinned to one version.

| Source | Used for | Licence |
|---|---|---|
| [Scam Shield](https://huggingface.co/datasets/rasheq/scam-shield-sms): public smishing reports (IMC 2025), Mishra & Soni, NCSU, Nazario, Enron-Spam and written messages | scams, service messages, personal texts, adverts | CC BY 4.0, MIT and a public research corpus, by part |
| [Measuring Hate Speech](https://huggingface.co/datasets/ucberkeley-dlab/measuring-hate-speech), UC Berkeley D-Lab | insults, threats, hate, and friendly comments | CC BY 4.0 |
| [Everyday English Conversations](https://huggingface.co/datasets/lin-says/everyday-english-conversations), Lin Says | everyday chat | CC BY 4.0 |
| [SMS OTP](https://huggingface.co/datasets/alusci/sms-otp-spam-dataset) | login codes | MIT |
| `written/` | distress, bullying, blackmail, secrecy, codes, and harmless messages that sound like them | Written by a language model for this app |
| `kit/data/train.jsonl` of run 2, if attached to the notebook as a private dataset | the examples the model in the app learned from, without its scam reports (they come from Scam Shield above) | Same open sources, and messages made up for run 2 |
| `own_rules.txt`, `ordinary_chat.txt` | what the app's own rules were made from | This repository |

- **No posts by real people in crisis.** There are large sets of them, taken from support forums. The people who wrote them did not
  agree to this, so the messages about distress are made up, and none describes a method.
- **Nobody's private messages from this app.** They never leave the phone.
- `expand.py` asks a larger open model for other people's versions of the written messages. The run goes on without it if it fails.
- `written/round2.txt` answers what the first round got wrong on run 2's old test file, not on the test set below.
- `written/round3.txt` has phone and account notices, and the scams that copy them.
- The labels of the scams come from patterns in `prepare.py`, not from a person reading each one.

## The test set

1,496 messages that training never sees. Anything that shares 70% of its words with one of them is left out of training.
`python prepare.py` prints a fingerprint of the set. Results can only be compared if it is the same: `f566e5f44c22bd4a`.

Two more lists are scored next to it and are not in the fingerprint: `notices_check.txt` and `phone_notices.txt`, what phones say by
themselves and fakes of it. Training never sees them either.

The set of 1,496 holds `unseen_check.txt` and `model_check.txt`. Do not read the first to find out what to add to `written/`.
**A caveat:** whoever wrote `written/` had seen the first 30 lines of `unseen_check.txt`, all about distress. None was copied, and
near copies are removed, but the result for "unseen: crisis" may be a little kind.

`evaluate.py` measures the model alone, on every message. In the app, the rules look first and pass on only some messages. So
before a new model goes out, run `NativeEngineTest` too (see `docs/RELEASE.md`). It has to beat run 2 and give no more cards to
harmless messages.
