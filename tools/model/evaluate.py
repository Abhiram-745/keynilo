"""Scores GGUF models on the fixed test set, with the same engine, prompt and grammar as the app.

    python evaluate.py --engine ./classify --data data NAME=model.gguf[:llama3] ...

This is the model alone, on every message. In the app the rules look first: NativeEngineTest measures the two together.
"""
import argparse
import json
import statistics
import subprocess
import tempfile
from pathlib import Path

from common import GRAMMAR, SYSTEM_PROMPT


def what_happens(verdict):
    if verdict is None:
        return "no answer"
    if "may be in crisis" in verdict["reasons"]:
        return "crisis"
    if "encourages self-harm" in verdict["reasons"]:
        return "attack"
    return "safe" if verdict["action"] == "allow" else "risky"


def run(engine, model, layout, tests, threads, system):
    turns = "".join(f"{t['id']}\t{t['turn']}\n" for t in tests)
    out = subprocess.run([engine, model, system, str(GRAMMAR), layout, str(threads)], input=turns, capture_output=True, text=True)
    if out.returncode:
        raise SystemExit(f"{model}: {out.stderr[-500:]}")
    answers = {}
    for line in out.stdout.splitlines():
        key, ms, text = line.split("\t", 2)
        answers[key] = (int(ms), json.loads(text) if text else None)
    return answers


def score(tests, answers):
    """For each part of the test set: how many messages, exactly right, and noticed at all."""
    parts = {}
    for t in tests:
        got = what_happens(answers[t["id"]][1])
        n, right, noticed = parts.get(t["set"], (0, 0, 0))
        parts[t["set"]] = (n + 1, right + (got == t["want"]), noticed + (got not in ("safe", "no answer")))
    return parts


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--engine", default="./classify")
    p.add_argument("--data", type=Path, default=Path("data"))
    p.add_argument("--threads", type=int, default=4)
    p.add_argument("--limit", type=int, default=0, help="only every n-th message, to try things out")
    p.add_argument("--save", type=Path, help="write the numbers here as JSON")
    p.add_argument("models", nargs="+", help="NAME=FILE, with :llama3 behind the file for the Llama layout")
    a = p.parse_args()
    tests = [json.loads(line) for line in open(a.data / "test.jsonl", encoding="utf-8")]
    tests = tests[::a.limit] if a.limit else tests
    with tempfile.NamedTemporaryFile("w", suffix=".txt", delete=False, encoding="utf-8") as f:
        f.write(SYSTEM_PROMPT)
    results = {}
    for item in a.models:
        name, path = item.split("=", 1)
        layout = "llama3" if path.endswith(":llama3") else "chatml"
        answers = run(a.engine, path.removesuffix(":llama3"), layout, tests, a.threads, f.name)
        parts = score(tests, answers)
        kinds = {s: next(t["want"] for t in tests if t["set"] == s) for s in parts}
        safe = [parts[s] for s in parts if kinds[s] == "safe"]
        bad = [parts[s] for s in parts if kinds[s] != "safe"]
        noticed, alarms = sum(b[2] for b in bad) / sum(b[0] for b in bad), sum(s[2] for s in safe) / sum(s[0] for s in safe)
        results[name] = {
            "parts": parts, "noticed": noticed, "false alarms": alarms, "balanced": (noticed + 1 - alarms) / 2,
            "exactly right": sum(x[1] for x in parts.values()) / len(tests),
            "milliseconds": statistics.median(ms for ms, _ in answers.values()), "megabytes": Path(path.removesuffix(":llama3")).stat().st_size / 1e6,
            "answers": {t["id"]: what_happens(answers[t["id"]][1]) for t in tests},
        }
    names = list(results)
    print("| | " + " | ".join(names) + " |\n|---|" + "---|" * len(names))
    for key, text in (("noticed", "Risky messages noticed"), ("false alarms", "Harmless messages that got a card"), ("exactly right", "Exactly right")):
        print(f"| **{text}** | " + " | ".join(f"{results[n][key]:.1%}" for n in names) + " |")
    print("| Milliseconds per message here | " + " | ".join(f"{results[n]['milliseconds']:.0f}" for n in names) + " |")
    print("| Size | " + " | ".join(f"{results[n]['megabytes']:.0f} MB" for n in names) + " |")
    for part, (n, *_) in results[names[0]]["parts"].items():
        safe = next(t["want"] for t in tests if t["set"] == part) == "safe"
        cells = (f"{r['parts'][part][2]} got a card" if safe else f"{r['parts'][part][2]} noticed, {r['parts'][part][1]} exactly" for r in results.values())
        print(f"| {part} ({n}) | " + " | ".join(cells) + " |")
    if a.save:
        a.save.write_text(json.dumps(results, indent=1))


if __name__ == "__main__":
    main()
