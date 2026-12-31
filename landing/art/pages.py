"""Writes the reading pages of the site: privacy.html and terms.html, out of docs/, install.html, questions.html
and 404.html, and features.html, pricing.html and enterprise.html out of art/pages/.

    python3 landing/art/pages.py      run it again after a change to docs/PRIVACY_POLICY.md or docs/TERMS.md

The menu and the footer come from tour.html, so that a change there needs a new run too.
"""
import re
import sys
from pathlib import Path

SITE = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(SITE.parent / "tools"))
from privacy_page import block  # noqa: E402

TOUR = (SITE / "tour.html").read_text(encoding="utf-8")
between = lambda a, b: TOUR[TOUR.index(a):TOUR.index(b) + len(b)]
SYMBOLS, FOOTER = between('<svg width="0"', "</svg>\n\n").strip(), between('<footer id="get">', "</footer>")
BAR = between('  <nav class="bar"', "Try it on Android</a>\n  </div>").replace(' aria-current="page"', "")
INSTALL = """
<ol class="steps">
<li><h2>Download it</h2><p>Open this page on your Android phone and tap the button. If your browser asks whether to keep the file, keep it.</p><a class="button" data-get href="https://github.com/Abhiram-745/keynilo/releases/latest">Download Kaution<svg aria-hidden="true"><use href="#arrow"/></svg></a></li>
<li><h2>Open the file</h2><p>Android asks first, because Kaution doesn’t come from an app store. Allow your browser to install apps, then tap <b>Install</b>.</p></li>
<li><h2>Follow the app</h2><p>It shows you how to switch on the keyboard, and asks before it checks anything.</p></li>
<li><h2>Let the AI download</h2><p>It’s about 986 MB, or 397 MB on phones with less memory, once, so stay on Wi-Fi. Until it’s there, simple built-in rules do the checking.</p></li>
</ol>
<h2>Android says “Restricted setting”?</h2>
<p>That happens with apps that don’t come from a store. Open the app’s info page, tap the three dots, choose <b>Allow restricted settings</b> and try again.</p>
<h2>Will it work on my phone?</h2>
<p>You need Android 10 or newer and a 64-bit phone. The AI needs at least 4 GB of memory. On a phone with less, the built-in rules do the checking. There is no iPhone version.</p>
<h2>Something not working?</h2>
<p><a href="https://github.com/Abhiram-745/keynilo/issues">Tell us on GitHub</a>. Please leave out private messages, because everyone can read it.</p>
"""

QUESTIONS = """
<h2>Will it work on my phone?</h2>
<p>Kaution is free for Android 10 and up. Our <a href="install.html">installation guide</a> walks you through getting the early release from GitHub.</p>
<h2>Can I choose the apps?</h2>
<p>Yes. Pick individual apps or include all your chats, email and social apps. Turn on “Check every app” to include most other alerts, like those from your bank.</p>
<h2>Can Kaution see my screen?</h2>
<p>No. It checks only the notifications and drafts you allow, plus text and pictures you share with it. It can’t browse your chats and skips password and PIN fields.</p>
<h2>Can I keep my usual keyboard?</h2>
<p>Yes. You can still check notifications, share a screenshot or select text to check it. Warnings as you type need the Kaution keyboard.</p>
<h2>Do I need the AI download?</h2>
<p>No. Basic message and QR code checks work straight away. The optional AI helps pick up subtler signs of pressure. A separate download reads text in screenshots and photos. All these checks work offline.</p>
<h2>How do family alerts work?</h2>
<p>Join a family with a code and opt in to automatic alerts for high-risk messages. You can turn sharing off anytime, or use Kaution on your own without an account.</p>
<h2>Can it miss a scam?</h2>
<p>Yes. It can also flag a safe message by mistake. If you’re unsure, pause and contact the person or organisation using a number you already trust.</p>
"""


def curly(text):
    """Printed quotation marks, but not inside a tag."""
    text = re.sub(r"(?<=\w)'", "’", text)
    return re.sub(r'(<[^>]*>)|"([^"<>]*)"', lambda m: m[1] or f"“{m[2]}”", text)


def shell(name, title, headline, about, style, body, scripts=()):
    styles = "\n".join(f'<link rel="stylesheet" href="{file}">' for file in style.split())
    scripts = "".join(f'\n<script src="{file}" {"type=\"module\"" if file == "people.js" else "defer"}></script>' for file in scripts)
    (SITE / f"{name}.html").write_text(f"""<!doctype html>
<html lang="en-GB">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}</title>
<meta name="description" content="{about}">
<meta name="theme-color" content="#9FE870">
<meta property="og:title" content="{headline}">
<meta property="og:description" content="{about}">
<meta property="og:type" content="website">
<meta property="og:image" content="https://keynilo.vercel.app/img/share-family.jpg">
<meta name="twitter:card" content="summary_large_image">
<link rel="icon" href="img/icon.svg" type="image/svg+xml">
<link rel="preload" href="fonts/bricolage_grotesque_extrabold.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="style.css">
{styles}
<script>document.documentElement.classList.add('js')</script>
<script src="get.js" defer></script>
<script src="site.js" defer></script>{scripts}
</head>
<body>

{SYMBOLS}

{body}

{FOOTER}
</body>
</html>
""", encoding="utf-8")


PAINTINGS = {"install": ("books", 735, 694), "questions": ("join", 994, 698), "privacy": ("signin", 539, 727), "terms": ("letter", 824, 698), "404": ("garden", 708, 674)}


def page(name, title, about, lead, body):
    picture, width, height = PAINTINGS[name]
    shell(name, f"Kaution: {title[0].lower() + title[1:]}", title, about, "read.css", f"""{BAR}

<header class="top" id="top">
  <img class="cloud a" src="img/cloud-a.webp" alt="" width="700" height="300">
  <img class="guard {picture}" src="img/paintings/{picture}.webp" alt="" width="{width}" height="{height}">
  <div class="layer front" aria-hidden="true"><img src="img/day-front.webp" alt="" width="2400" height="520"></div>
  <div class="wrap"><h1>{title}</h1>{lead}</div>
</header>

<main class="read">
{body}
</main>""")


def plan(name, title, headline, about, style="plans.css", scripts=()):
    bar = BAR.replace(f'<a href="{name}.html">', f'<a href="{name}.html" aria-current="page">', 1)
    body = (SITE / "art/pages" / f"{name}.html").read_text(encoding="utf-8").strip()
    shell(name, title, headline, about, style, f"""{bar}

<header class="masthead" id="top"></header>

<main>
{body}
</main>""", scripts)


def document(file, name, about):
    title, date, *rest = re.split(r"\n\s*\n", (SITE.parent / "docs" / file).read_text(encoding="utf-8").strip())
    page(name, title.lstrip("# ").replace("Kaution privacy", "Privacy"), about, block(date), curly("\n".join(map(block, rest))).replace("https://keynilo.vercel.app/privacy", "privacy.html"))


document("PRIVACY_POLICY.md", "privacy", "What Kaution looks at, what it keeps, and what family mode sends. Your messages never leave your phone.")
document("TERMS.md", "terms", "The terms for using Kaution, in plain words.")
page("install", "Install Kaution", "How to put Kaution on your Android phone, step by step.", "<p>It takes four steps, on your Android phone.</p>", INSTALL)
page("questions", "Got questions?", "Which phones Kaution works on, what it can see, and how family alerts work.", "<p>Short answers to what people ask most.</p>", QUESTIONS)
plan("features", "Kaution features: what it does for you", "What it does for you",
     "Scam warnings, family alerts, QR code checks and more. Eight things Kaution does on your phone.",
     "plans.css features.css", ("vendor/embla-carousel.umd.js", "vendor/embla-carousel-auto-scroll.umd.js", "carousel.js", "spot.js", "people.js"))
plan("pricing", "Kaution pricing: free for you and your family", "Free for you and your family",
     "Kaution is free for people and families. Care homes, charities and other organisations can contact us.", scripts=("people.js",))
plan("enterprise", "Kaution Enterprise: for care homes and charities", "Help more people spot scams",
     "Kaution for care homes, retirement villages and charities. It warns people about scam messages on their own phones.", scripts=("people.js",))
page("404", "Lost page", "There is nothing at this address.", "<p>There’s nothing at this address.</p>", """
<div class="lost"><div><p>The link may be old, or have a typing mistake in it.</p><a class="button" href="./">Go to the start</a></div></div>
""")
# It is shown at any address, so its links start at the root.
lost = SITE / "404.html"
lost.write_text(re.sub(r'((?:href|src)=")(?:\./|(?![\w]+:|#))', r"\1/", lost.read_text(encoding="utf-8")), encoding="utf-8")
