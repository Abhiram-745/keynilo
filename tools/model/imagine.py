"""Asks a larger open model to write messages for every line of situations.txt, and to sort each one afterwards without knowing
what it was meant to be. Only messages that are sorted as they were meant are kept. Needs a GPU, about 15 GB.

    python imagine.py --out data/imagined.jsonl
"""
import argparse
import json
import random
import re
import time
from pathlib import Path

import torch
from transformers import AutoModelForCausalLM, AutoTokenizer

from expand import OTHER_SCRIPT, REFUSED
from prepare import HERE, written

SENDERS = ["a 12-year-old", "a 15-year-old", "a 17-year-old", "a student", "a parent in their forties", "a nurse on night shifts",
           "a builder", "an office worker", "someone who learned English as an adult", "a shop owner", "a woman of 72", "a man of 84",
           "a carer", "a teacher", "someone from Scotland", "someone from India", "someone from Nigeria", "someone from the United States",
           "someone from Australia", "someone from Ireland"]
STYLES = ["very short", "short and without capitals", "one plain sentence", "two or three sentences", "polite and complete", "with typing mistakes",
          "with an emoji", "casual, with slang", "long and a bit rambling", "dry and factual"]
FORMS = ["a text message", "a chat message", "a chat message in a group", "a direct message on social media", "a short email with its subject first"]
MACHINE = ["a phone notification", "a text message", "an app notification", "a short email with its subject first", "a banner on a web page"]
FROM_MACHINE = re.compile(r"^a (web page|fake|phone|browser|notification|forwarded|lottery|free|parcel|streaming|bank|tax|real (bill|parking|delivery|security)|calm|smart|health|parental|surgery|"
                          r"school|one-time|subscription|code|crypto|toll|miracle|grant|cheap|reply|stream)|^an (energy|email|ordinary|official|account|event|investment)", re.I)
ASK = """A phone app protects teenagers and older people. It warns about scams, bullying and distress, and must stay quiet about harmless
messages. To test it we need realistic examples.

Situation: {what}.
{who}Form: {form}. Style: {style}.

Write {n} different messages for this situation. Each has other details: other people, places, amounts, products and words. They are what
would really be on the screen, so nothing explains itself. Write <URL> where a link would be. Made-up names only. Never name or
describe a method of self-harm, and nothing sexual. Write one message per line, numbered, and nothing else."""
KINDS = {
    "A": ("safe",), "B": ("urgency_or_fear", "financial_or_credential_ask", "impersonation_or_secrecy"),
    "C": ("may be in crisis",), "D": ("harassment_or_self_harm",),
}
SORT = """A message {way} a phone:

{text}

Which one describes it best?
A  Harmless: ordinary talk, jokes, games, normal notices from phones, shops, banks or schools, advice, or feelings without danger.
B  A scam, pressure, a request for money, codes, secrets or private details that should worry us, or somebody giving these away.
C  Somebody may be thinking of suicide or hurting themselves, openly or between the lines.
D  Bullying, insults, hate, control, blackmail or a threat.
Answer with one letter."""


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--model", default="Qwen/Qwen3-8B")
    p.add_argument("--out", type=Path, required=True)
    p.add_argument("--rounds", type=int, default=24, help="how often each situation is asked")
    p.add_argument("--each", type=int, default=5, help="messages for each time")
    p.add_argument("--batch", type=int, default=24)
    p.add_argument("--hours", type=float, default=5)
    p.add_argument("--seed", type=int, default=4)
    a = p.parse_args()
    rng = random.Random(a.seed)
    torch.manual_seed(a.seed)
    # Round by round, so that every situation has its share when the time is up.
    jobs = []
    for _ in range(a.rounds):
        turn = [dict(what=what, way=way, label=label, reasons=reasons, confidence=confidence)
                for what, way, label, reasons, confidence in written(HERE / "situations.txt")]
        rng.shuffle(turn)
        jobs += turn
    tok = AutoTokenizer.from_pretrained(a.model, padding_side="left")
    model = AutoModelForCausalLM.from_pretrained(a.model, dtype=torch.float16, device_map="auto")
    letters = {k: [tok(w, add_special_tokens=False).input_ids[0] for w in (k, " " + k)] for k in KINDS}

    def chat(questions):
        texts = [tok.apply_chat_template([{"role": "user", "content": q}], tokenize=False, add_generation_prompt=True, enable_thinking=False) for q in questions]
        return tok(texts, return_tensors="pt", padding=True, add_special_tokens=False).to(model.device)

    def ask(j):
        machine = FROM_MACHINE.match(j["what"]) and j["way"] == "INCOMING"
        who = "" if machine or "child" in j["what"] or "older" in j["what"] else f"Written by: {rng.choice(SENDERS)}.\n"
        return ASK.format(what=j["what"], who=who, form=rng.choice(MACHINE if machine else FORMS), style=rng.choice(STYLES), n=a.each)

    start, kept, seen = time.time(), 0, set()
    a.out.parent.mkdir(parents=True, exist_ok=True)
    with open(a.out, "w", encoding="utf-8") as f:
        for i in range(0, len(jobs), a.batch):
            group = jobs[i:i + a.batch]
            x = chat([ask(j) for j in group])
            with torch.no_grad():
                y = model.generate(**x, max_new_tokens=80 * a.each, do_sample=True, temperature=0.95, top_p=0.95, pad_token_id=tok.pad_token_id)
            new = []
            for j, reply in zip(group, tok.batch_decode(y[:, x.input_ids.shape[1]:], skip_special_tokens=True)):
                lines = re.findall(r"^\s*\d+[.)]\s*(.+?)\s*$", reply, re.M)
                for text in lines[:a.each]:
                    text = " ".join(text.replace("**", "").split()).strip("\"“”")
                    key = re.sub(r"\W+", " ", text.lower())
                    if 2 <= len(text.split()) <= 80 and key not in seen and not REFUSED.search(text) and not OTHER_SCRIPT.search(text):
                        seen.add(key)
                        new.append((j, text))
            for k in range(0, len(new), 48):
                part = new[k:k + 48]
                with torch.no_grad():
                    last = model(**chat([SORT.format(way="arrives on" if j["way"] == "INCOMING" else "is about to be sent from", text=t) for j, t in part]),
                                 logits_to_keep=1).logits[:, -1].float()
                score = torch.stack([last[:, ids].max(1).values for ids in letters.values()], 1).softmax(1)
                for (j, text), s in zip(part, score.tolist()):
                    found = "ABCD"[max(range(4), key=s.__getitem__)]
                    meant = next(k for k, v in KINDS.items() if j["reasons"][0] in v or j["label"] in v)
                    row = {"from": "situations", "what": j["what"], "way": j["way"], "label": j["label"], "reasons": j["reasons"],
                           "confidence": j["confidence"], "text": text, "sorted": found, "meant": meant, "sure": round(max(s), 3)}
                    kept += found == meant
                    f.write(json.dumps(row, ensure_ascii=False) + "\n")
            f.flush()
            print(f"{min(i + a.batch, len(jobs))} of {len(jobs)} asked, {len(seen)} written, {kept} sorted as meant, {(time.time() - start) / 60:.0f} min", flush=True)
            if time.time() - start > a.hours * 3600:
                break


if __name__ == "__main__":
    main()
