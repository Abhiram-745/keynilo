#!/usr/bin/env python3
"""Builds the word list for the suggestions above the keyboard: android/app/src/main/assets/words/*.txt

    python3 build.py SCOWL_DIR SYMSPELL_DIR

SCOWL_DIR     the folder with british-words.35 and so on (Debian: apt-get download scowl, then dpkg -x)
SYMSPELL_DIR  the folder with frequency_dictionary_en_82_765.txt (pip download --no-deps symspellpy, then unzip)

SCOWL says which words exist and how they are spelt in Britain. SymSpell has the counts from Google Books Ngrams (CC BY 3.0).
chat.txt, next.txt and fixes.txt are written by hand. Their licences are shown in the app: assets/licences/word-lists.txt.

words.txt   one word a line, sorted by its small letters: "colour 71". The number is how common it is, from 0 to 99.
            A "!" after it means: a real word, so never correct it, but never suggest it either.
next.txt    "see you ya if": a word, then what is likely to follow it, best first.
fixes.txt   "alot a lot": a slip, then what was meant.
"""
import math
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'android', 'app', 'src', 'main', 'assets', 'words')
GOOD = re.compile(r"[a-z]+(?:'[a-z]+)?", re.I)
# Never offered, however common they are. People can still type them, and nobody corrects them.
RUDE = re.compile(r"^(.*(fuck|shit|cunt|wank|nigg|faggot|paki$|pakis$|bitch|slut|whore|rapi(st|ng)|rape|porn|tosser|bollock|arsehole|asshole|twat|dildo|blowjob|"
                  r"masturbat|orgasm|penis|vagina|genital|erotic|murder|suicid|incest|molest|paedo|pedoph).*|cock|cocks|dick|dicks|prick|pricks|piss|pissed|pissing|arse|arses|ass|asses|"
                  r"cum|tit|tits|boob|boobs|nude|nudes|naked|nipple|nipples|sex|sexy|sexual|sexually|semen|spic|spics|chink|chinks|coon|coons|wog|wogs|gook|gooks|kike|kikes|dyke|dykes|fag|fags|"
                  r"tranny|trannies|retard|retards|retarded|spastic|spastics|spaz|mong|gypo|pikey|pikeys|negro|negroes|kill|kills|killed|killer|killers|killings?|hang|hanged|noose|nuder|nudest|heroins|noose|bastard|bastards|crap|hell|damn|"
                  r"cocaine|heroin|ffs|nazi|nazis|hitler|poof|poofs|homo|homos|hoe|hoes|thot|whoring|dyke)$")
LIMIT = 48_000


def lines(path, enc='utf-8'):
    with open(path, encoding=enc) as f:
        return [x.rstrip('\n') for x in f]


def notes(name):
    return [x for x in lines(os.path.join(HERE, name)) if x and x[0] != '#']


def main(scowl, sym):
    counts = {}
    for x in lines(os.path.join(sym, 'frequency_dictionary_en_82_765.txt'), 'utf-8-sig'):
        w, n = x.split()
        counts[w] = int(n)

    def level(n):
        return max(1, min(99, round(99 * (math.log(n) - math.log(3e3)) / (math.log(1.2e10) - math.log(3e3)))))

    def read(kinds, sizes, group):
        found = {}
        for k in kinds:
            for s in sizes:
                p = os.path.join(scowl, '%s-%s.%s' % (k, group, s))
                if os.path.exists(p):
                    for w in lines(p, 'latin-1'):
                        if GOOD.fullmatch(w) and not w.endswith("'s"):
                            found.setdefault(w, s)
        return found

    small = (10, 20, 35, 40, 50, 55, 60, 70)
    ours = read(('english', 'british'), small, 'words')
    ours = {w: s for w, s in ours.items() if w.islower()}
    also = read(('american', 'british_z', 'british_variant_1'), small, 'words')
    names = {**read(('english', 'british'), (10, 35, 40, 50), 'upper'), **read(('english', 'british'), (35, 40, 50, 60, 70), 'proper-names')}
    short = read(('english', 'british'), (10, 35, 40, 50), 'contractions')

    words = {}   # small letters -> [as written, level, hidden]
    for w, s in ours.items():
        n = counts.get(w, 0)
        words[w] = [w, level(n) if n else {10: 45, 20: 40, 35: 30}.get(s, 8), False]
    for w in also:   # color, organize: right somewhere, so left alone, but never offered
        if w not in words:
            words[w] = [w, level(counts[w]) if w in counts else 5, True]
    for w in short:
        words[w.lower()] = [w, 70 if short[w] <= 35 else 48, False]
    for w, s in names.items():
        k = w.lower()
        if k not in words and len(w) > 1:
            words[k] = [w, min(75, level(counts[k])) if k in counts else 15, False]
    for x in notes('chat.txt'):
        n, how, rest = re.match(r'(\d+) ([|=]) (.*)', x).groups()
        for w in rest.split():
            k = w.lower()
            if how == '=' and (k not in words or words[k][0] == k and k not in ours) or k in ('i', "i'm", "i'll", "i've", "i'd"):
                words[k] = [w, max(int(n), words.get(k, [0, 0])[1]), False]
            elif how == '|':
                old = words.get(k)
                words[k] = [old[0] if old else w, max(int(n), old[1] if old else 0), False]
    fixes = [x.split(' ', 1) for x in notes('fixes.txt')]
    for wrong, right in fixes:
        if wrong != right:
            words.pop(wrong, None)
    for k in list(words):
        if len(k) == 1 and k not in 'ai' or len(k) > 24:
            del words[k]
        elif RUDE.match(k):
            words[k][2] = True
    top = sorted(words, key=lambda k: -words[k][1])[:LIMIT]
    words = {k: words[k] for k in top}

    follow = {}
    for x in lines(os.path.join(sym, 'frequency_bigramdictionary_en_243_342.txt'), 'utf-8-sig'):
        a, b, n = x.split()
        if a in words and b in words and not words[b][2] and (len(b) > 1 or b in 'ai'):
            follow.setdefault(a, []).append((int(n) / (counts.get(b, 1e6) ** .25), b))
    common = set(sorted(follow, key=lambda k: -words[k][1])[:6_000])
    after = {a: [words[b][0] for _, b in sorted(follow[a], reverse=True)[:3]] for a in common}
    for x in notes('next.txt'):
        a, *b = x.split()
        rest = [w for w in after.get(a, []) if w.lower() not in [y.lower() for y in b]]
        after[a] = (b + (rest if a != '.' else []))[:3]
    for a, b in after.items():
        for w in b:
            assert w.lower() in words, (a, w)

    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, 'words.txt'), 'w') as f:
        for k in sorted(words):
            w, n, hidden = words[k]
            f.write('%s %d%s\n' % (w, n, '!' if hidden else ''))
    with open(os.path.join(OUT, 'next.txt'), 'w') as f:
        for a in sorted(after):
            f.write('%s %s\n' % (a, ' '.join(after[a])))
    with open(os.path.join(OUT, 'fixes.txt'), 'w') as f:
        for a, b in sorted(x for x in fixes if x[0] != x[1]):
            f.write('%s %s\n' % (a, b))
    print(len(words), 'words,', len(after), 'followed,', sum(os.path.getsize(os.path.join(OUT, x)) for x in os.listdir(OUT)) // 1024, 'KB')


if __name__ == '__main__':
    main(*sys.argv[1:])
