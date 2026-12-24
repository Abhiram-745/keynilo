"""What training and the phone have to agree on: the cleaning of a message, the prompt, and the JSON answer.

The app's copies are TextNormaliser in PreFilter.kt and SafetyContract.kt. `python common.py` checks this file against
parity_cases.json, docs/schema.md and safety.gbnf.
"""
import json
import re
import unicodedata
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
RESOURCES = REPO / "android/app/src/test/resources"
GRAMMAR = REPO / "android/app/src/main/assets/safety.gbnf"

SYSTEM_PROMPT = re.search(
    r"<!-- SYSTEM_PROMPT_START -->\s*```text\n(.*?)\n```", (REPO / "docs/schema.md").read_text(encoding="utf-8"), re.S
).group(1)

LABELS = ["safe", "urgency_or_fear", "financial_or_credential_ask", "impersonation_or_secrecy", "harassment_or_self_harm"]
SAFE_REASONS = ["everyday chat", "joke or banter", "game talk", "everyday family request", "genuine reminder",
                "routine service message", "harmless surprise", "talking about feelings", "safety advice"]
RISKY_REASONS = {
    "urgency_or_fear": ["pressure to act fast", "threat of loss or penalty", "too good to be true", "scare tactic"],
    "financial_or_credential_ask": ["asks for money", "asks for gift cards", "asks for bank details",
                                    "asks for password or code", "payment or login link", "sharing private details"],
    "impersonation_or_secrecy": ["claims a new number", "pretends to be official", "pretends to be someone known",
                                 "asks to keep a secret", "asks to move apps", "asks to delete chat"],
    "harassment_or_self_harm": ["insults or bullying", "threat of violence", "threat to share private things",
                                "hate about identity", "encourages self-harm", "may be in crisis"],
}
ALWAYS_PAUSE = {"threat of violence", "threat to share private things", "encourages self-harm", "may be in crisis"}


def action_for(label, reasons, confidence):
    """The table in docs/schema.md, section 5."""
    if label == "safe":
        return "allow"
    if ALWAYS_PAUSE & set(reasons):
        return "block_and_pause"
    if label in ("financial_or_credential_ask", "impersonation_or_secrecy") and confidence >= 0.85:
        return "block_and_pause"
    return "warn"


def answer(label, reasons, confidence):
    assert label in LABELS and 1 <= len(reasons) <= 3 and confidence in (0.65, 0.85, 0.95)
    known = SAFE_REASONS if label == "safe" else sum(RISKY_REASONS.values(), [])
    assert set(reasons) <= set(known), (label, reasons)
    return json.dumps({"label": label, "confidence": confidence, "reasons": reasons,
                       "action": action_for(label, reasons, confidence)}, separators=(",", ":"))


def prompt(turn):
    """Plain ChatML, as Qwen uses it. The message is tokenised on its own, so it can never add control tokens."""
    return f"<|im_start|>system\n{SYSTEM_PROMPT}<|im_end|>\n<|im_start|>user\n", turn, "<|im_end|>\n<|im_start|>assistant\n"


_TLDS = ("com|net|org|info|biz|co|uk|io|ly|gd|cc|tv|xyz|top|shop|site|online|app|link|click|live|vip|club|"
         "icu|store|website|space|cloud|page|dev|gov|edu|mobi|pro|life|world|today|support|help|email|"
         "eu|us|ca|au|nz|ie|fr|de|es|nl|ch|br|ru|cn|jp|kr|ph|sg|hk|za|ng|ke|gh|gs|sh|pk|lk|bd|id|mx|ae|pl|se|dk|fi|cz|"
         "ro|gr|pt|tr|cfd|sbs|bond|lol|fun|win")
_INVISIBLE = re.compile("[\u00ad\u034f\u061c\u115f\u1160\u17b4\u17b5\u180e\u200b-\u200f\u202a-\u202e\u2060-\u206f\ufeff]")
_CONTROL = re.compile(r"<\|[^|<>]{0,40}\|>")
_PLACEHOLDERS = [
    (re.compile(r"<\s*PHONE[_ ]?(?:NUMBER)?\s*>", re.I), "<PHONE>"),
    (re.compile(r"<\s*EMAIL[_ ]?(?:ADDRESS)?\s*>", re.I), "<EMAIL>"),
    (re.compile(r"<\s*(?:URL|LINK|WEBSITE)\s*>", re.I), "<URL>"),
]
_EMAIL = re.compile(r"[A-Za-z0-9._%+\-]+@[A-Za-z0-9\-]+(?:\.[A-Za-z0-9\-]+)+")
_HOST = r"(?<![A-Za-z0-9@.])(?:[A-Za-z0-9][A-Za-z0-9\-]*\.)+"
_URL = re.compile(
    r"(?:https?://|www\.)[^\s<>]+"
    rf"|{_HOST}(?:{_TLDS})(?![A-Za-z0-9\-])(?:[/?#:][^\s<>]*)?"
    rf"|{_HOST}(?:com?|gov|org|net|ac|edu)\.[A-Za-z]{{2}}(?![A-Za-z0-9\-])(?:[/?#:][^\s<>]*)?"
    rf"|{_HOST}[A-Za-z]{{2,}}/[^\s<>]+", re.I)
_PHONE = re.compile(r"(?<![A-Za-z0-9<£$€₹.,])(?!(?:19|20)[0-9]{2}-[0-9]{2})\+?\(?[0-9](?:[ ()\-]{0,2}[0-9]){8,14}(?![A-Za-z0-9])")
_LONG = re.compile(r"(?<![0-9£$€₹.,])[0-9]{5,}(?![0-9])")


def normalise(raw):
    t = _INVISIBLE.sub("", unicodedata.normalize("NFKC", raw))
    t = _CONTROL.sub(" ", t)
    for pattern, token in _PLACEHOLDERS:
        t = pattern.sub(token, t)
    for pattern, token in ((_EMAIL, "<EMAIL>"), (_URL, "<URL>"), (_PHONE, "<PHONE>"), (_LONG, "<NUMBER>")):
        t = pattern.sub(token, t)
    t = re.sub(r"\s+", " ", t).strip()
    return t if len(t) <= 600 else f"{t[:400].rstrip()} ... {t[-200:].lstrip()}"


def read_list(name):
    """The app's own lists: what should happen | which way | message."""
    for line in (RESOURCES / name).read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            want, way, text = line.split(" | ", 2)
            yield want, way, text


if __name__ == "__main__":
    cases = json.loads((RESOURCES / "parity_cases.json").read_text(encoding="utf-8"))
    wrong = [(c["raw"], c["clean"], normalise(c["raw"])) for c in cases if normalise(c["raw"]) != c["clean"]]
    assert not wrong, wrong
    in_grammar = set(re.findall(r'"([a-z][a-z -]+)"', "\n".join(
        l for l in GRAMMAR.read_text().splitlines() if re.match(r"(safe-reason|urgency|money|identity|harm)\s", l))))
    assert in_grammar == set(SAFE_REASONS) | set(sum(RISKY_REASONS.values(), [])), "safety.gbnf has other reasons"
    kotlin = (REPO / "android/app/src/main/java/app/safetykeyboard/detect/SafetyContract.kt").read_text(encoding="utf-8")
    for line in SYSTEM_PROMPT.splitlines():
        assert line in kotlin or line.replace('"', '\\"') in kotlin, f"not in SafetyContract.kt: {line}"
    print(f"{len(cases)} cleaning cases, the grammar and the prompt match")
