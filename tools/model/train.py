"""Fine-tunes a small Qwen model on data/train.jsonl and saves it, merged, in Hugging Face format.

    python train.py --base Qwen/Qwen3-0.6B --out runs/qwen3-0.6b

Plain PyTorch with a LoRA, because that changes less often than the training libraries. One GPU with 15 GB is enough.
"""
import argparse
import gc
import json
import math
import random
import re
import time
from pathlib import Path

import torch
import torch.nn.functional as F
from peft import LoraConfig, get_peft_model
from transformers import AutoModelForCausalLM, AutoTokenizer

from common import prompt


def load(path, tok, head, tail):
    rows = []
    for line in open(path, encoding="utf-8"):
        r = json.loads(line)
        # Like the app: the message on its own, so it cannot contain control tokens.
        question = head + tok(r["turn"], add_special_tokens=False, split_special_tokens=True).input_ids + tail
        reply = tok(r["answer"], add_special_tokens=False).input_ids + [tok.convert_tokens_to_ids("<|im_end|>")]
        label_end = len(tok(re.match(r'\{"label":"[a-z_]+"', r["answer"]).group(0), add_special_tokens=False).input_ids)
        rows.append((question, reply, label_end))
    return rows


def batches(rows, size, rng):
    """Messages of about the same length together, in random order."""
    order = sorted(range(len(rows)), key=lambda i: len(rows[i][0]) + rng.random() * 12)
    groups = [order[i:i + size] for i in range(0, len(order), size)]
    rng.shuffle(groups)
    return [[rows[i] for i in g] for g in groups]


def collate(group, pad, device):
    longest = max(len(q) + len(a) for q, a, _ in group)
    ids = torch.full((len(group), longest), pad)
    mask = torch.zeros_like(ids)
    where, gold, in_label = [], [], []
    for i, (q, a, label_end) in enumerate(group):
        ids[i, :len(q) + len(a)] = torch.tensor(q + a)
        mask[i, :len(q) + len(a)] = 1
        for j, token in enumerate(a):
            where.append((i, len(q) + j - 1))
            gold.append(token)
            in_label.append(j < label_end)
    rows, cols = zip(*where)
    return (ids.to(device), mask.to(device), torch.tensor(rows, device=device), torch.tensor(cols, device=device),
            torch.tensor(gold, device=device), torch.tensor(in_label, device=device))


def answer_logits(model, ids, mask, rows, cols):
    """Only where the answer is. The whole prompt times 150,000 words would not fit."""
    inner = model.get_base_model()
    hidden = inner.model(input_ids=ids, attention_mask=mask, use_cache=False).last_hidden_state
    return inner.lm_head(hidden[rows, cols]).float()


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--base", default="Qwen/Qwen3-0.6B")
    p.add_argument("--data", type=Path, default=Path("data"))
    p.add_argument("--out", type=Path, required=True)
    p.add_argument("--epochs", type=int, default=3)
    p.add_argument("--batch", type=int, default=16)
    p.add_argument("--at-once", type=int, default=8, help="how many of a batch go through the card together. Fewer need less memory")
    p.add_argument("--lr", type=float, default=2e-4)
    p.add_argument("--rank", type=int, default=32)
    p.add_argument("--max-steps", type=int, default=0, help="stop early, to try things out")
    p.add_argument("--max-hours", type=float, default=0, help="stop in time to export the model")
    a = p.parse_args()
    device = "cuda" if torch.cuda.is_available() else "cpu"
    rng = random.Random(1)
    torch.manual_seed(1)

    tok = AutoTokenizer.from_pretrained(a.base)
    before, _, after = prompt("")
    head, tail = (tok(t, add_special_tokens=False).input_ids for t in (before, after))
    train, val = (load(a.data / f"{n}.jsonl", tok, head, tail) for n in ("train", "val"))
    if a.max_steps:
        val = val[:64]
    pad = tok.pad_token_id if tok.pad_token_id is not None else tok.convert_tokens_to_ids("<|endoftext|>")

    # The weights stay in half precision and only the small LoRA is trained, in full precision.
    model = AutoModelForCausalLM.from_pretrained(a.base, dtype=torch.float16 if device == "cuda" else torch.float32)
    layers = ["q_proj", "k_proj", "v_proj", "o_proj", "gate_proj", "up_proj", "down_proj"]
    model = get_peft_model(model, LoraConfig(r=a.rank, lora_alpha=a.rank, lora_dropout=0.0, target_modules=layers, task_type="CAUSAL_LM"))
    for q in model.parameters():
        if q.requires_grad:
            q.data = q.data.float()
    model.to(device)
    model.print_trainable_parameters()

    params = [q for q in model.parameters() if q.requires_grad]
    opt = torch.optim.AdamW(params, lr=a.lr, weight_decay=0.01)
    per_epoch = math.ceil(len(train) / a.batch)
    total = a.max_steps or per_epoch * a.epochs
    schedule = torch.optim.lr_scheduler.LambdaLR(
        opt, lambda s: min((s + 1) / max(1, total * 0.04), 0.05 + 0.95 * 0.5 * (1 + math.cos(math.pi * min(1, s / total)))))   # sees a later change of total
    scaler = torch.amp.GradScaler("cuda", enabled=device == "cuda")

    def autocast():
        return torch.autocast(device, dtype=torch.float16, enabled=device == "cuda")

    @torch.no_grad()
    def check():
        """Loss, and how often the label is right. All its words come before any other choice, so this is what the app would get."""
        model.eval()
        loss = right = 0
        for i in range(0, len(val), 32):
            group = val[i:i + 32]
            ids, mask, rows, cols, gold, in_label = collate(group, pad, device)
            with autocast():
                logits = answer_logits(model, ids, mask, rows, cols)
            loss += F.cross_entropy(logits, gold).item() * len(group)
            wrong = rows[(logits.argmax(-1) != gold) & in_label].unique()
            right += len(group) - len(wrong)
        model.train()
        return loss / len(val), right / len(val)

    start, step, best, stopped = time.time(), 0, None, False
    a.out.mkdir(parents=True, exist_ok=True)
    model.train()
    for epoch in range(a.epochs):
        for group in batches(train, a.batch, rng):
            tokens = sum(len(reply) for _, reply, _ in group)
            loss = 0.0
            for i in range(0, len(group), a.at_once):
                ids, mask, rows, cols, gold, _ = collate(group[i:i + a.at_once], pad, device)
                with autocast():
                    logits = answer_logits(model, ids, mask, rows, cols)
                part = F.cross_entropy(logits, gold, reduction="sum") / tokens
                scaler.scale(part).backward()
                loss += part.detach()
            scaler.unscale_(opt)
            torch.nn.utils.clip_grad_norm_(params, 1.0)
            scaler.step(opt)
            scaler.update()
            opt.zero_grad(set_to_none=True)
            schedule.step()
            step += 1
            if step % 50 == 0 or step in (1, 10):
                minutes = (time.time() - start) / 60
                print(f"step {step}/{total}  loss {loss.item():.3f}  {minutes:.0f} min, about {minutes / step * (total - step):.0f} to go"
                      + (f"  {torch.cuda.max_memory_allocated() / 1e9:.1f} GB" if device == "cuda" else ""), flush=True)
            if step == 200 and a.max_hours:   # too much for the time there is: slow down in time for the end, not in the middle
                fits = int(a.max_hours * 3600 * 0.95 / ((time.time() - start) / step))
                if fits < total:
                    print(f"{total} steps do not fit in {a.max_hours} hours, so it will be {fits}", flush=True)
                    total = fits
            if step >= total or (a.max_hours and time.time() - start > a.max_hours * 3600):
                stopped = True
                break
        loss, right = check()
        print(f"after epoch {epoch + 1}: validation loss {loss:.4f}, label right {right:.1%}", flush=True)
        if best is None or loss < best:
            best = loss
            model.save_pretrained(a.out / "lora")
        if stopped:
            break

    # Merge into weights as they were published, on the CPU, so nothing is lost to rounding on the way.
    from peft import PeftModel
    del model, params, opt, schedule, loss, logits, part
    gc.collect()
    base = AutoModelForCausalLM.from_pretrained(a.base, dtype=torch.float32)
    merged = PeftModel.from_pretrained(base, a.out / "lora").merge_and_unload().to(torch.float16)
    merged.save_pretrained(a.out / "merged")
    tok.save_pretrained(a.out / "merged")
    print("saved", a.out / "merged")


if __name__ == "__main__":
    main()
