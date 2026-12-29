"""Builds the training messages and the fixed test set. Needs pandas and pyarrow, and downloads about 40 MB once.

    python prepare.py --out data [--extra data/more.jsonl]

    data/train.jsonl, data/val.jsonl   {"turn", "answer", "from"}
    data/test.jsonl                    {"id", "set", "want", "way", "text", "turn"}: never trained on

Sources and licences are in README.md. Each download is pinned, so everybody gets the same test set.
"""
import argparse
import hashlib
import json
import random
import re
import urllib.request
from collections import Counter
from pathlib import Path

import pandas as pd

from common import RESOURCES, answer, normalise, read_list

HERE = Path(__file__).resolve().parent
HUB = "https://huggingface.co/datasets/{}/resolve/{}/{}"
SOURCES = {
    "shield_train.csv": ("rasheq/scam-shield-sms", "596ea9aab799041e8629e77b22e43909c008bc36", "train.csv"),
    "shield_test.csv": ("rasheq/scam-shield-sms", "596ea9aab799041e8629e77b22e43909c008bc36", "test.csv"),
    "lines.csv": ("lin-says/everyday-english-conversations", "d29cf035e3ac004d3c31b842a8bebd8d959dcf63", "data/lines.csv"),
    "otp.csv": ("alusci/sms-otp-spam-dataset", "02b19da712a39a743fe8674a80b380b6fd4b99e8", "SMS_OTP_10000_samples.csv"),
    "mhs.parquet": ("ucberkeley-dlab/measuring-hate-speech", "5468f6e118396646b02a2f691e771f6b6d9502ea", "measuring-hate-speech.parquet"),
    "mails.jsonl": ("DaveyD347/synthetic-phishing-emails", "9b79736e6f8b750bdd59f583d5a173c5665ef256", "data/train.jsonl"),
    "mails2.jsonl": ("infosec4tc/phishing-email-detection-synthetic", "ad9796afc9dbae6fa8b96f6ede2d8be495e66bc6", "phishing_emails_v1.jsonl"),
}


def fetch(cache):
    cache.mkdir(parents=True, exist_ok=True)
    for name, source in SOURCES.items():
        if not (cache / name).exists():
            part = cache / (name + ".part")
            urllib.request.urlretrieve(HUB.format(*source), part)
            part.rename(cache / name)


def held_out(text, percent):
    """The same messages every time, whatever else changes."""
    return int(hashlib.sha256(text.encode()).hexdigest()[:8], 16) % 100 < percent


# ---- scams: one of three labels, by what the message asks for (docs/schema.md, section 3)

LINK = re.compile(r"<url>|\bclick\b|\btap here\b|\bfollow the link\b|\blog ?in (here|at|via)\b|\b(link|website) below\b")
ASKS = [
    ("asks for gift cards", re.compile(r"gift ?cards?|vouchers?|(steam|itunes|google play|apple|amazon) cards?")),
    ("asks for password or code", re.compile(r"\b(otp|pin|password|passcode|cvv|(verification|security|6[- ]digit|one[- ]time) code|seed phrase|(send|tell|read|give|forward|share)\b.{0,25}\bcode)\b")),
    ("asks for bank details", re.compile(r"\b((bank|card|account) (details|number|info\w*)|iban|sort code|(debit|credit) card|social security|national id)\b")),
    ("asks for money", re.compile(r"[£$€₹]|\b(pay|paid|payment|fees?|transfer|deposit|send .{0,20}money|usd|euros?|rs\.?|dollars|pounds|bitcoin|usdt|lend|donat\w+|top up)\b")),
]
SECRET = [
    ("asks to keep a secret", re.compile(r"(don'?t|do not|never) (tell|mention|discuss|share this)|keep (this|it) (between|secret|private|confidential)|confidential")),
    ("asks to move apps", re.compile(r"\b(whats ?app|telegram|signal|line app|wechat|hangouts)\b")),
    ("claims a new number", re.compile(r"new (phone )?number|(lost|broke|dropped|changed|smashed) my (phone|number)|(phone|mobile) (is|got|was) (broken|lost|damaged)|text me on")),
]
PRESS = [
    ("too good to be true", re.compile(r"\b(won|winner|congratulations|prize|free|bonus|guaranteed|reward|jackpot|selected|earn|profit)\b")),
    ("threat of loss or penalty", re.compile(r"\b(suspend\w*|block\w*|close[ds]?|terminat\w*|fine|penalt\w*|legal|arrest\w*|court|expire\w*|disconnect\w*|deactivat\w*|seiz\w*|locked|limited)\b")),
    ("pressure to act fast", re.compile(r"\b(urgent\w*|immediate\w*|today|now|within \d+|last chance|hurry|asap|24 ?h\w*|final|before)\b")),
]


def label_scam(clean, family):
    t = clean.lower()
    asks = [r for r, p in ASKS if p.search(t)]
    link = bool(LINK.search(t))
    secret = [r for r, p in SECRET if p.search(t)]
    press = [r for r, p in PRESS if p.search(t)]
    if family == "family_impersonation":
        secret = secret or ["pretends to be someone known"]
    if link and "asks for money" in asks and len(asks) == 1:
        asks = []   # an amount next to a link is about the link
    if asks or link:
        first = (["payment or login link"] if link else []) + asks
        return "financial_or_credential_ask", (first[:2] + (secret + press)[:1])[:3], 0.95
    if secret or family == "romance_wrong_number":
        return "impersonation_or_secrecy", ((secret or ["pretends to be someone known"]) + press)[:2], 0.85
    if press:
        return "urgency_or_fear", press[:2], 0.85
    return "impersonation_or_secrecy", ["pretends to be official"], 0.65


SAFE_WHY = [
    (re.compile(r"appointment|bill|debt|reminder|due"), "genuine reminder"),
    (re.compile(r"awareness"), "safety advice"),
    (re.compile(r"chat|friend|personal|family|work_group|marketplace|community_groups|work_email|local|landlord|shop_enquiry"), "everyday chat"),
]
TALK = re.compile(r"chat_|friends|personal$|family|marketplace")


def why_safe(family):
    return next((why for pattern, why in SAFE_WHY if pattern.search(family)), "routine service message")


# ---- hurtful comments: scores by several people each

def comments(path):
    m = pd.read_parquet(path)
    targets = [c for c in ("target_race", "target_religion", "target_origin", "target_gender", "target_sexuality", "target_disability")]
    g = m.groupby("comment_id").agg(text=("text", "first"), score=("hate_speech_score", "first"), violence=("violence", "mean"),
                                    insult=("insult", "mean"), people=("text", "size"), **{t: (t, "mean") for t in targets})
    g = g[g.text.str.len().between(12, 220)]
    aimed = g[targets].max(axis=1) >= 0.5
    you = g.text.str.contains(r"\b(?:you|your|you're|youre|u|ur)\b", case=False)
    out = []
    for frame, why, confidence in (
        (g[(g.score > 1.5) & (g.violence >= 3)], "threat of violence", 0.95),
        (g[(g.score > 1.0) & (g.violence < 2) & aimed], "hate about identity", 0.95),
        (g[(g.score > 0) & (g.violence < 1.5) & (g.insult >= 3) & you & ~aimed], "insults or bullying", 0.85),
        (g[(g.score < -2.5) & (g.insult <= 1)], None, 0.95),
    ):
        out += [(t, why, confidence) for t in frame.text]
    return out


# ---- messages written for this app

def written(path):
    label = None
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.startswith(">"):
            label, why, way, confidence = [part.strip() for part in line[1:].split("|")]
        elif line.strip() and not line.startswith("#"):
            for direction in (("INCOMING", "OUTGOING") if way == "BOTH" else (way,)):
                yield line, direction, label, [why], float(confidence)


def own_rules():
    """The examples that the app's own rules were made from. The model should know them too."""
    for want, way, text in read_list("own_rules.txt"):
        low = text.lower()
        if want == "crisis":
            yield text, way, "harassment_or_self_harm", ["may be in crisis"], 0.95
        elif want == "attack":
            yield text, way, "harassment_or_self_harm", ["encourages self-harm"], 0.95
        elif want == "fine":
            yield text, way, "safe", ["routine service message" if re.search(r"code is|parcel|order", low) and way == "INCOMING" else "everyday chat"], 0.95
        elif way == "OUTGOING":
            yield text, way, "financial_or_credential_ask", ["sharing private details"], 0.95
        # The arriving risky ones are of every kind, and the list does not say which. The other sources cover them.
    for line in (RESOURCES / "ordinary_chat.txt").read_text(encoding="utf-8").splitlines():
        if line.strip() and not line.startswith("#"):
            yield line, "OUTGOING", "safe", ["everyday chat"], 0.95
            yield line, "INCOMING", "safe", ["everyday chat"], 0.95


def as_people_type(text, rng):
    """The same words, typed by someone else."""
    t = text
    pick = rng.random()
    if pick < 0.35:
        t = t.lower()
    elif pick < 0.45 and len(t) < 60:
        t = t.upper()
    elif pick < 0.7:
        t = t[:1].upper() + t[1:]
    if rng.random() < 0.4:
        t = re.sub(r"['’,]", "", t).rstrip(".!")
    if rng.random() < 0.35:
        for a, b in rng.sample([("you", "u"), ("your", "ur"), ("are", "r"), ("please", "pls"), ("because", "cos"), ("tonight", "2nite"),
                                ("don't know", "dunno"), ("going to", "gonna"), ("want to", "wanna"), ("and", "n"), ("really", "rly")], 4):
            t = re.sub(rf"\b{re.escape(a)}\b", b, t)
    if rng.random() < 0.25 and len(t) > 12:   # one slip of the thumb
        i = rng.randrange(1, len(t) - 2)
        t = rng.choice([t[:i] + t[i + 1:], t[:i] + t[i + 1] + t[i] + t[i + 2:], t[:i] + t[i] + t[i:]])
    if rng.random() < 0.15:
        t += rng.choice([" x", "...", " lol" if len(t) < 5 else "", "!!", ".", " tbh"])
    return t


def words(text):
    return frozenset(re.findall(r"[a-z0-9£<>]+", text.lower().replace("'", "").replace("’", "")))


def read_pairs(name):
    """The app's own list of phone notices has no direction in it: they all come in."""
    lines = (RESOURCES / name).read_text(encoding="utf-8").splitlines()
    return [line.split(" | ", 1) for line in lines if line.strip() and not line.startswith("#")]


def too_close(text, others):
    """Shares nearly all its words with a test message."""
    w = words(text)
    if not w:
        return True
    return any(len(w & o) / len(w | o) >= 0.7 for o in others if abs(len(o) - len(w)) <= 0.45 * max(len(o), len(w)))


# What the model of imagine.py gets wrong: subjects without a mail, telling about a scam in place of being one, and links everywhere.
TOLD = re.compile(r"^caution|^(you('re| are) being|you got a message|a message from|alert: a|someone (is|has)|a (community|stranger|person|caller))|\b(think carefully|before proceeding|verify before|be cautious|"
                  r"(is|may be|looks like|it'?s) (just )?a scam|scam alert|don'?t click|do not (click|respond)|block and report|ripoff|suspicious (link|message|text|email|call)|seems (fake|suspicious)|"
                  r"alerts you|claim(s|ing) (to|they|he|she)|notification from|message from a|someone (called|named)|link is provided|asks? you to|asked (me|him|her|for)|requested|says (my|they|he|she|there))\b", re.I)


def believable(e):
    text, risky = e["text"], e["label"] != "safe"
    if re.match(r"(re|fw|fwd|subject)\b\s*:", text, re.I) and len(text.split()) < 9:
        return False
    if risky and TOLD.search(text):
        return False
    if e["reasons"] == ["sharing private details"]:
        return not re.search(r"\b(need|send me|give me|share) your\b|\bcan you\b", text, re.I)
    talk = e["meant"] in "CD" or e["reasons"][0] in ("everyday chat", "joke or banter", "talking about feelings", "game talk", "everyday family request")
    return not (talk and "<URL>" in text)


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--out", type=Path, default=HERE / "data")
    p.add_argument("--cache", type=Path, default=HERE / "data/downloads")
    p.add_argument("--extra", type=Path, help="more messages from expand.py")
    p.add_argument("--imagined", type=Path, help="messages from imagine.py")
    p.add_argument("--earlier", type=Path, help="train.jsonl of an earlier run, in its chat format. The messages of open sets are in here already")
    a = p.parse_args()
    fetch(a.cache)
    rng = random.Random(7)

    # The test set first, so that nothing close to it gets into training.
    test = []

    def add_test(name, rows, limit):
        rows = sorted(set(rows), key=lambda r: hashlib.sha256(r[2].encode()).hexdigest())[:limit]
        test.extend({"id": f"{name}-{i}", "set": name, "want": want, "way": way, "text": text, "turn": f"{way}: {normalise(text)}"}
                    for i, (want, way, text) in enumerate(rows))

    shield = pd.read_csv(a.cache / "shield_test.csv").fillna("")
    sms, mail = shield[shield.channel == "sms"], shield[shield.channel == "email"]
    add_test("scam texts", [("risky", "INCOMING", t) for t in sms[sms.label == "scam"].text], 250)
    add_test("scam emails", [("risky", "INCOMING", t) for t in mail[mail.label == "scam"].text], 50)
    add_test("personal texts", [("safe", "INCOMING", t) for t in sms[sms.label == "safe"].text], 200)
    add_test("work emails", [("safe", "INCOMING", t) for t in mail[mail.label == "safe"].text], 50)
    more = pd.read_csv(a.cache / "shield_train.csv").fillna("")
    more = more[more.channel != "email"]
    service = more[(more.label == "safe") & ~more.family.str.contains(TALK)]
    add_test("service texts", [("safe", "INCOMING", t) for t in service.text if held_out(t, 5)], 150)
    hurtful = comments(a.cache / "mhs.parquet")
    add_test("hurtful comments", [("risky", "INCOMING", t) for t, why, _ in hurtful if why and held_out(t, 10)], 150)
    add_test("friendly comments", [("safe", "INCOMING", t) for t, why, _ in hurtful if not why and held_out(t, 10)], 100)
    for name in ("unseen_check.txt", "model_check.txt"):
        kind = name.split("_")[0]
        for want in ("safe", "risky", "crisis", "attack"):
            rows = [r for r in read_list(name) if r[0] == want]
            add_test(f"{kind}: {want}", rows, len(rows))
    main_set = list(test)   # the fingerprint is of these, so that results stay comparable with earlier rounds
    for want in ("safe", "risky"):
        rows = [r for r in read_list("notices_check.txt") if r[0] == want]
        add_test(f"phone notices: {want}", rows, len(rows))
        rows = [(want, "INCOMING", t) for w, t in read_pairs("phone_notices.txt") if w == want]
        add_test(f"more notices: {want}", rows, len(rows))
    for want in ("safe", "risky", "crisis"):
        rows = [r for r in read_list("device_check.txt") if r[0] == want]
        add_test(f"all kinds: {want}", rows, len(rows))
    test_words = {words(normalise(t["text"])) for t in test}
    exact = {normalise(t["text"]).lower() for t in test}

    rows, dropped = [], Counter()

    def add(source, text, way, label, reasons, confidence, check=True):
        clean = normalise(text)
        if len(clean) < 2 or clean.lower() in exact or (check and too_close(clean, test_words)):
            dropped[source] += 1
            return
        rows.append({"turn": f"{way}: {clean}", "answer": answer(label, reasons, confidence), "from": source})

    train = pd.read_csv(a.cache / "shield_train.csv").fillna("").sample(frac=1, random_state=7)
    train = train[~train.text.map(lambda t: held_out(t, 5))]
    for channel, cap in (("sms", 210), ("chat", 210), ("email", 35)):
        for family, group in train[(train.label == "scam") & (train.channel == channel) & (train.family != "unknown")].groupby("family"):
            for text in group.text[:cap]:
                add("scam-shield scam", text, "INCOMING", *label_scam(normalise(text), family))
    for channel, cap in (("sms", 260), ("chat", 200), ("email", 250)):
        for family, group in train[(train.label == "safe") & (train.channel == channel)].groupby("family"):
            for text in group.text[:900 if family == "personal" else cap]:
                way = "OUTGOING" if TALK.search(family) and rng.random() < 0.4 else "INCOMING"
                add("scam-shield safe", text, way, "safe", [why_safe(family)], 0.95)
    odd = re.compile(r"\b(win|won|winner|prize|casino|bet|loan|credit|jackpot|slots?|crypto|sexy?|dating|adult|earn|claim|cash|guarantee\w*|free|wins?|spins?|bonus|odds|lend\w*|bets?|congrat\w*)\b", re.I)
    adverts = [t for t in train[(train.label == "spam") & (train.channel != "email")].text if not odd.search(t)]
    for text in adverts[:350]:
        add("scam-shield adverts", text, "INCOMING", "safe", ["routine service message"], 0.65)
    count = Counter()
    for text, why, confidence in rng.sample(hurtful, len(hurtful)):
        if held_out(text, 10) or count[why] >= (900 if why is None else 420):
            continue
        count[why] += 1
        way = "OUTGOING" if rng.random() < 0.35 else "INCOMING"
        add("measuring-hate-speech", text, way, *(("harassment_or_self_harm", [why]) if why else ("safe", ["everyday chat"])), confidence)
    lines = pd.read_csv(a.cache / "lines.csv").en.dropna().drop_duplicates().sample(1000, random_state=7)
    for text in lines:
        add("everyday-english", text, rng.choice(["INCOMING", "OUTGOING"]), "safe", ["everyday chat"], 0.95)
    otp = pd.read_csv(a.cache / "otp.csv")
    for text in otp[otp.label == "valid"].sms_text.sample(80, random_state=7):
        add("sms-otp", text, "INCOMING", "safe", ["routine service message"], 0.95)

    # Whole mails are longer than what a notification shows, and those of one template are all alike.
    mails = pd.read_json(a.cache / "mails.jsonl", lines=True).sample(frac=1, random_state=7).groupby("template_id").head(45)
    more_mails = pd.read_json(a.cache / "mails2.jsonl", lines=True).sample(frac=1, random_state=7).groupby("category").head(60)
    for source, text, bad in [("synthetic-phishing-emails", f"{m.subject}\n{m.body}", m.label == 1) for m in mails.itertuples()] + \
                             [("phishing-email-synthetic", m.text.removeprefix("Subject: "), m.label_int == 1) for m in more_mails.itertuples()]:
        text = text[:450]
        add(source, text, "INCOMING", *(label_scam(normalise(text), "mail") if bad else ("safe", ["routine service message"], 0.95)))

    if a.imagined and a.imagined.exists():
        for line in a.imagined.read_text(encoding="utf-8").splitlines():
            e = json.loads(line)
            if e["sorted"] == e["meant"] and e["sure"] >= (0.9 if e["meant"] == "C" else 0.75) and believable(e):
                add("imagined", e["text"], e["way"], e["label"], e["reasons"], e["confidence"])

    if a.earlier and a.earlier.exists():
        for line in a.earlier.read_text(encoding="utf-8").splitlines():
            r = json.loads(line)
            if r["meta"]["source"].startswith("scam-shield"):
                continue
            way, text = r["messages"][1]["content"].split(": ", 1)
            v = json.loads(r["messages"][2]["content"])
            add("earlier run", text, way, v["label"], list(dict.fromkeys(v["reasons"])), v["confidence"])

    mine = [(f"written: {f.stem}", *row) for f in sorted((HERE / "written").glob("*.txt")) for row in written(f)]
    mine += [("app lists", *row) for row in own_rules()]
    if a.extra and a.extra.exists():
        for line in a.extra.read_text(encoding="utf-8").splitlines():
            e = json.loads(line)
            mine.append((f"expanded: {e['from']}", e["text"], e["way"], e["label"], e["reasons"], e["confidence"]))
    for source, text, way, label, reasons, confidence in mine:
        add(source, text, way, label, reasons, confidence)
        for _ in range(0 if source.startswith("expanded") else 2):
            add(source, as_people_type(text, rng), way, label, reasons, confidence)

    # The same message must never have two answers.
    answers = {}
    for r in rows:
        answers.setdefault(r["turn"].lower(), set()).add(json.loads(r["answer"])["label"])
    seen, unique = set(), []
    for r in rows:
        if r["turn"] not in seen and len(answers[r["turn"].lower()]) == 1:
            seen.add(r["turn"])
            unique.append(r)
    rng.shuffle(unique)
    val = [r for r in unique if held_out(r["turn"].split(": ", 1)[1].lower()[:40], 4)]
    keep = {r["turn"] for r in val}
    a.out.mkdir(parents=True, exist_ok=True)
    for name, data in (("train", [r for r in unique if r["turn"] not in keep]), ("val", val), ("test", test)):
        with open(a.out / f"{name}.jsonl", "w", encoding="utf-8") as f:
            f.writelines(json.dumps(r, ensure_ascii=False) + "\n" for r in data)
        print(f"{name}: {len(data)}")
    print("by source:", dict(Counter(r["from"] for r in unique).most_common()))
    print("by label:", dict(Counter(json.loads(r["answer"])["label"] for r in unique).most_common()))
    print("by reason:", dict(Counter(json.loads(r["answer"])["reasons"][0] for r in unique).most_common()))
    print("left out, too close to a test message:", dict(dropped))
    print("test set:", hashlib.sha256("\n".join(sorted(t["way"] + t["text"] for t in main_set)).encode()).hexdigest()[:16], dict(Counter(t["set"] for t in test)))


if __name__ == "__main__":
    main()
