# Safety Keyboard starter kit

An on-device AI that spots dangerous messages and pauses people before they reply. It is built for
teenagers and older adults, for a student competition, and it works with no internet connection.

It looks for scams, pressure and scares, requests for money or passwords, impersonation, requests for
secrecy, bullying, and signs that someone may need help. A small language model
(Llama 3.2 1B, fine-tuned by you) runs on the phone. Simple rules decide which messages it needs to see.

> This is a learning project, not a finished safety product. It will miss some risky messages and
> flag some safe ones. If someone is in danger, call 999. In the UK, Samaritans are free to call at any
> time on **116 123**.

## How it works

```mermaid
flowchart TB
    subgraph BUILD["On your computer and a free cloud GPU"]
        S["generate_synthetic.py<br/>LLM writes example messages"] --> D["prepare_data.py<br/>clean, label, split"]
        O["Open datasets<br/>(datasets.md)"] --> D
        H["Your hand-labelled rows"] --> D
        D --> T["train_unsloth.ipynb<br/>QLoRA on a T4"]
        T --> E["evaluate.py<br/>scores and false alarms"]
        T --> G[("GGUF, 4-bit<br/>about 0.8 GB")]
    end
    subgraph PHONE["On the phone, offline"]
        N["Incoming notification"] --> C["Clean text"]
        K["Draft in the keyboard"] --> C
        C --> F{"Regex rules hit?"}
        F -- "no, about 9 in 10 everyday messages" --> Q["Do nothing"]
        F -- "yes" --> M["Model + JSON grammar"]
        M --> A{"action"}
        A -- "warn" --> W["Advice strip"]
        A -- "block_and_pause" --> B["Pause screen, 10 s"]
        A -- "may be in crisis" --> X["Support card, never blocks"]
    end
    G --> M
    B -. "only if the user taps" .-> U["Optional: Safe Browsing link check,<br/>text to a trusted person"]
```

## What is in the kit

| File | What it is for |
|---|---|
| `schema.md` | The JSON the model must return, the exact system prompt, and how to choose a label |
| `datasets.md` | Open datasets for each label, with links, licences and ethics rules |
| `generate_synthetic.py` | Writes balanced example messages through an LLM API, including safe look-alikes |
| `synthetic_prompts.md` | The same prompts to paste into Claude or ChatGPT by hand |
| `prepare_data.py` | Merges everything into chat-format train, validation and test files |
| `train_unsloth.ipynb` | Fine-tunes on Kaggle or Colab, evaluates, saves the LoRA and exports the GGUF |
| `evaluate.py` | Per-label scores, confusion matrix, JSON validity and false alarms on look-alikes |
| `android/` | Android app skeleton and `android.md` |
| `ios_notes.md` | What is possible on an iPhone |
| `competition_tips.md` | Metrics table, demo script, privacy story, limits and ethics |
| `safety_common.py`, `requirements.txt` | Shared code for the scripts, and what to install |
| `.gitignore` | Keeps your data, models and keys off GitHub |

## Quick start: check that it all runs (10 minutes, no key, no GPU)

You need Python 3.10 or later.

```bash
cd safety-keyboard-kit
python -m venv .venv && source .venv/bin/activate      # Windows: .venv\Scripts\activate
pip install -r requirements.txt

python safety_common.py                                # checks that every copy of the contract matches
python generate_synthetic.py --provider offline        # template messages, for testing only
python prepare_data.py --no-open                       # builds data/train.jsonl, val.jsonl, test.jsonl
python evaluate.py --rules                             # scores the regex rules: your baseline
```

## The real thing

```bash
# 1. Example messages from an LLM (under US$1 with a small model at December 2026 prices)
export ANTHROPIC_API_KEY=...            # or OPENAI_API_KEY. Windows PowerShell: $env:ANTHROPIC_API_KEY="..."
python generate_synthetic.py --provider anthropic
#    No key? Use synthetic_prompts.md, then: python generate_synthetic.py --import-files data/manual/*.txt   # saved to data/synthetic_manual.jsonl, which prepare_data.py adds to the rest

# 2. Add the open datasets (downloads about 150 MB)
python prepare_data.py

# 3. Label data/review_queue.csv by hand, save it as data/reviewed.csv, and run step 2 again

# 4. Upload data/notebook_upload.zip to Kaggle or Colab and run train_unsloth.ipynb there

# 5. Put the GGUF on your phone: see android/android.md
```

Before step 1, read "Check the provider's terms" in `synthetic_prompts.md`. If you are under 18, an adult
needs to hold the account.

## Roadmap

Estimates for a team of two or three, about 45 to 60 hours in total over six weeks. The app and the model
can be built in parallel.

| Week | Goal | Hours | Done when |
|---|---|---:|---|
| 1 | Read `schema.md`, run the quick start, get the Android app running with rules only | 8-10 | A fake "Hi mum" message triggers the pause screen on your phone |
| 2 | Make synthetic data, add open data, hand-label 300 messages in pairs | 10-12 | `reviewed.csv` exists and two people agree on at least 80% of a shared 50 |
| 3 | First training run, read every line of `errors.csv` | 6-8 | You beat the rules-only baseline and can name the two worst weaknesses |
| 4 | Fix the data, not the settings: add 200 messages aimed at those weaknesses, retrain | 6-8 | Fewer than 5% false alarms on look-alikes |
| 5 | Put the model on the phone, measure speed, test with five people | 8-12 | Median time measured, one change made because of a tester |
| 6 | Metrics table, demo video, slides, rehearsal | 8-10 | The demo works in flight mode twice in a row |

If time is short, skip the 3B model, the cloud link check and iOS. Do not skip hand-labelling.

**Optional upgrade to 3B.** Change one line in the notebook. Expect better accuracy, about 2 GB on the phone
and answers two to three times slower. Try it only when better data stops helping.

## What has been tested

Checked on 22 December 2026, on a Linux computer with no GPU and no phone attached.

| Part | Tested | Not tested yet |
|---|---|---|
| Scripts | Every step, with the real open datasets | Real calls to the paid LLM APIs. Stand-in servers were used |
| Notebook | Everything after the install cell, on 320 messages: training, scoring, GGUF export and a check of the exported file | The install cell and training on a Kaggle or Colab GPU. Do a `QUICK_TEST` run first |
| Android | Builds with and without the model engine. Unit tests pass, the keyboard and pause screens were tested in Robolectric (a simulated Android), and the engine ran a trained model on Linux | A real phone: speed, battery and behaviour inside real chat apps |
| Link check | Google's published examples | Real calls to Safe Browsing |
| iOS | Nothing was built | Everything |

That small training run raised macro-F1 on 103 test messages from 0.18 for the base model to 0.52. It shows
that the pieces fit together. It is not a result to quote: your own data and a full run will differ.

## Good to know

- **Kaggle no longer has the P100.** It was retired on 15 September 2026, and current PyTorch does not support it. Use *GPU T4 x2* on Kaggle or a T4 on Colab. The notebook warns you if it finds a P100. Google Cloud plans to [switch off the T4](https://docs.cloud.google.com/compute/docs/eol/t4-eos) on 1 August 2027, so check what the free sites offer if you train after that.
- **MediaPipe's LLM API is deprecated on Android**, so this kit uses llama.cpp. `android.md` compares the options.
- **The licence for the model** lets you use and share it, if you show "Built with Llama", include the licence and its one-line notice, and start the model's name with "Llama". Read the [Llama 3.2 licence](https://github.com/meta-llama/llama-models/blob/main/models/llama3_2/LICENSE) and its use policy.
- **Data credits** to copy into your entry are at the end of `datasets.md`.
