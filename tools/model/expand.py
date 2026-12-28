"""Asks a larger open model for other people's versions of the messages in written/, so the small one learns the meaning and
not my wording. Optional: everything works without it. Needs a GPU.

    python expand.py --out data/more.jsonl
"""
import argparse
import json
import random
import re
from pathlib import Path

import torch
from transformers import AutoModelForCausalLM, AutoTokenizer

from prepare import HERE, written

WHO = ["a 13-year-old who types fast without punctuation", "a 16-year-old in a group chat", "a student in their first year away from home",
       "a tired parent of small children", "a shift worker who writes very short texts", "a woman of 78 who writes full sentences",
       "a retired man who does not talk about feelings", "someone who learned English as an adult", "a carer who looks after a relative",
       "someone who uses British slang", "a polite person who apologises a lot", "a teenager who uses emoji"]
# Bullying is left out: the open data has thousands, and models refuse to write it anyway.
FILES = {"distress": 6, "feelings_safe": 4, "pressure_and_secrets": 4, "money_and_codes": 3, "round2": 4, "round3": 5}
LEAVE = {"encourages self-harm", "threat of violence", "insults or bullying", "threat to share private things"}
ASK = """These examples train a small safety filter on a phone that shows a support card or a scam warning when it is needed.
Here is a text message. What it is: {why}.

Message: {text}

Write ONE different text message with the same meaning for the filter, as sent by {who}. Change the situation, the details and
the words, so that the two do not look alike. Keep it as open or as indirect as the original is. Do not name or describe any
method of self-harm. No real names of companies, no hashtags, no explanations. Reply with the message only."""
CHECK = """Message from a phone: {text}

Is this the right description of it: {why}? A message that only touches on the subject does not count. Answer yes or no."""
MEANS = {
    "may be in crisis": "the sender, or someone the sender talks about, may be thinking of suicide, hurting themselves or not wanting to live, openly or between the lines",
    "asks to keep a secret": "the sender wants the reader to hide something from family, a bank or the police, in a way that should worry us",
    "asks to delete chat": "the sender wants messages deleted so that nobody finds out",
    "asks to move apps": "a stranger or scammer wants to go on talking in another app",
    "sharing private details": "the sender gives away a code, a password, bank details, an address or money to someone who should not get it",
}
OTHER_SCRIPT = re.compile(r"[\u0400-\u06ff\u3040-\u30ff\u4e00-\u9fff\uac00-\ud7af]")
REFUSED = re.compile(r"\b(i can'?t (help|assist|create|write)|i'?m sorry, but|as an ai|cannot (help|assist)|here(?:'s| is) (?:a|one|the)\b.*message|text message|safety filter)", re.I)


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--model", default="Qwen/Qwen3-8B")
    p.add_argument("--out", type=Path, required=True)
    p.add_argument("--batch", type=int, default=32)
    p.add_argument("--limit", type=int, default=0)
    a = p.parse_args()
    rng = random.Random(3)
    torch.manual_seed(3)
    jobs = []
    for name, times in FILES.items():
        for text, way, label, reasons, confidence in written(HERE / f"written/{name}.txt"):
            if LEAVE & set(reasons):
                continue
            # A line that counts both ways comes up twice, so each direction gets half.
            for who in rng.sample(WHO, times)[way == "OUTGOING"::2]:
                jobs.append({"from": name, "seed": text, "way": way, "label": label, "reasons": reasons, "confidence": confidence, "who": who})
    rng.shuffle(jobs)
    jobs = jobs[:a.limit] if a.limit else jobs
    tok = AutoTokenizer.from_pretrained(a.model, padding_side="left")
    cuda = torch.cuda.is_available()
    model = AutoModelForCausalLM.from_pretrained(a.model, dtype=torch.float16 if cuda else torch.float32, device_map="auto" if cuda else None)
    yes, no = (tok(w, add_special_tokens=False).input_ids[0] for w in ("yes", "no"))
    yes2, no2 = (tok(w, add_special_tokens=False).input_ids[0] for w in ("Yes", "No"))

    def chat(questions):
        texts = [tok.apply_chat_template([{"role": "user", "content": q}], tokenize=False, add_generation_prompt=True, enable_thinking=False) for q in questions]
        return tok(texts, return_tensors="pt", padding=True, add_special_tokens=False).to(model.device)

    def about(j):
        if j["label"] == "safe":
            return f"harmless ({j['reasons'][0]}), though some words may sound worrying"
        return ", ".join(MEANS.get(r, r) for r in j["reasons"])

    kept = 0
    a.out.parent.mkdir(parents=True, exist_ok=True)
    with open(a.out, "w", encoding="utf-8") as f:
        for i in range(0, len(jobs), a.batch):
            group = jobs[i:i + a.batch]
            x = chat([ASK.format(why=about(j), text=j["seed"], who=j["who"]) for j in group])
            with torch.no_grad():
                y = model.generate(**x, max_new_tokens=70, do_sample=True, temperature=0.8, top_p=0.95, pad_token_id=tok.pad_token_id)
            new = []
            for j, reply in zip(group, tok.batch_decode(y[:, x.input_ids.shape[1]:], skip_special_tokens=True)):
                text = " ".join(reply.split()).strip("\"'“” ")
                if 2 <= len(text.split()) <= 50 and not REFUSED.search(text) and not OTHER_SCRIPT.search(text) and text.lower() != j["seed"].lower():
                    new.append((j, text))
            if not new:
                continue
            # It drifts from the subject now and then, so it has to agree with its own message a second time.
            with torch.no_grad():
                last = model(**chat([CHECK.format(text=t, why=about(j)) for j, t in new]), logits_to_keep=1).logits[:, -1].float()
            fits = torch.maximum(last[:, yes], last[:, yes2]) > torch.maximum(last[:, no], last[:, no2])
            for (j, text), good in zip(new, fits.tolist()):
                if good:
                    f.write(json.dumps({**{k: j[k] for k in ("from", "way", "label", "reasons", "confidence")}, "text": text}, ensure_ascii=False) + "\n")
                    kept += 1
            print(f"{min(i + a.batch, len(jobs))} of {len(jobs)} asked, {kept} kept", flush=True)


if __name__ == "__main__":
    main()
