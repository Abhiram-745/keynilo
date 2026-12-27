#!/usr/bin/env python3
"""Makes android/app/src/main/assets/bad_sites.bin, the list of reported fake websites that the app carries.

    python3 tools/links/build_list.py            downloads both lists
    python3 tools/links/build_list.py bad.txt top.csv

The sites come from Phishing.Database (MIT licence, https://github.com/Phishing-Database/Phishing.Database). Names that very many
people visit are taken out with the Tranco list (https://tranco-list.eu), because a mistake about one of those would be the worst
mistake we can make. The Tranco list itself does not go into the app.

The file holds the first 5 bytes of the SHA-256 of each name, sorted. That is all it takes to look one up, and it is a tenth of
the size. detect/KnownSites.kt reads it.
"""

import hashlib
import io
import re
import sys
import urllib.request
import zipfile
from collections import Counter
from pathlib import Path

BAD = "https://phish.co.za/latest/phishing-domains-ACTIVE.txt"
TOP = "https://tranco-list.eu/top-1m.csv.zip"
SHARED = 20      # a name with this many reported sites under it hosts other people's pages, and is not itself the problem
BYTES = 5
OUT = Path(__file__).resolve().parents[2] / "android/app/src/main/assets/bad_sites.bin"
NAME = re.compile(r"^(?=.{4,253}$)([a-z0-9_]([a-z0-9_-]{0,61}[a-z0-9_])?\.)+[a-z][a-z0-9-]*[a-z0-9]$")


def fetch(url: str) -> bytes:
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "list-builder"}), timeout=120) as answer:
        return answer.read()


def names(bad: str, top: str) -> set[str]:
    busy = {line.split(",")[1].strip() for line in top.splitlines()}
    found = {line.strip().lower().rstrip(".").removeprefix("www.") for line in bad.splitlines()}
    found = {name for name in found if NAME.match(name)}
    under = Counter(name.split(".", i)[i] for name in found for i in range(1, name.count(".")))
    return {name for name in found if name not in busy and under[name] < SHARED}


def main() -> None:
    if len(sys.argv) == 3:
        bad, top = (Path(p).read_text(encoding="utf-8") for p in sys.argv[1:])
    else:
        bad = fetch(BAD).decode()
        top = zipfile.ZipFile(io.BytesIO(fetch(TOP))).read("top-1m.csv").decode()
    found = names(bad, top)
    if len(found) < 100_000:
        sys.exit(f"Only {len(found)} names. Something is wrong with the list, so the old file stays.")
    marks = sorted({hashlib.sha256(name.encode()).digest()[:BYTES] for name in found})
    OUT.write_bytes(b"".join(marks))
    print(f"{len(found)} sites, {OUT.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
