"""Makes the web page of the privacy policy out of docs/PRIVACY_POLICY.md.

    python3 tools/privacy_page.py

The result, docs/privacy-page/index.html, is what goes on the public page that the app and Google Play link to. Edit the
policy, run this, and publish the page again. PrivacyTest fails if the two do not say the same.
"""
import html
import re
from pathlib import Path

DOCS = Path(__file__).resolve().parent.parent / "docs"
HEAD = """<!doctype html>
<html lang="en-GB">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>%s</title>
<style>
  :root { color-scheme: light dark; --page: #fafaf7; --ink: #1d2421; --line: #d8ddd9; --card: #eef3ef; --link: #14602b; }
  @media (prefers-color-scheme: dark) { :root { --page: #11150f; --ink: #e8ede6; --line: #353c33; --card: #1f251d; --link: #9fe870; } }
  body { margin: 0; background: var(--page); color: var(--ink); font: 17px/1.6 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }
  main { max-width: 720px; margin: 0 auto; padding: 32px 20px 64px; }
  h1 { font-size: 2rem; line-height: 1.2; margin: 0 0 8px; }
  h2 { font-size: 1.3rem; margin: 36px 0 8px; }
  a { color: var(--link); }
  li { margin: 6px 0; }
  table { border-collapse: collapse; width: 100%%; margin: 12px 0; font-size: 0.95rem; }
  th, td { border: 1px solid var(--line); padding: 8px 10px; text-align: left; vertical-align: top; }
  th { background: var(--card); }
  .table-wrap { overflow-x: auto; }
</style>
</head>
<body>
<main>
"""


def inline(text: str) -> str:
    text = html.escape(" ".join(text.split()), quote=False)
    text = re.sub(r"\[(.+?)\]\((https://[^)\s]+)\)", r'<a href="\2">\1</a>', text)
    text = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text)
    text = re.sub(r"\*(.+?)\*", r"<em>\1</em>", text)
    return re.sub(r"[\w.+-]+@[\w-]+\.[\w.]+\w", lambda m: f'<a href="mailto:{m[0]}">{m[0]}</a>', text)


def block(text: str) -> str:
    """One paragraph, heading, list or table. A blank line ends it."""
    if m := re.match(r"(#+) (.+)", text):
        name = re.sub(r"[^a-z]+", "-", m[2].lower()).strip("-")   # Play Console wants a link that goes right to "deleting-your-account"
        return f'<h{len(m[1])} id="{name}">{inline(m[2])}</h{len(m[1])}>'
    if text.startswith("- "):
        return "<ul>\n" + "\n".join(f"<li>{inline(item)}</li>" for item in re.split(r"\n- ", text[2:])) + "\n</ul>"
    if text.startswith("|"):
        rows = [[inline(cell) for cell in line.strip("| ").split("|")] for line in text.splitlines()]
        head, body = rows[0], rows[2:]
        cells = lambda row, tag: "<tr>" + "".join(f"<{tag}>{cell}</{tag}>" for cell in row) + "</tr>"
        return '<div class="table-wrap"><table>\n<thead>' + cells(head, "th") + "</thead>\n<tbody>\n" + "\n".join(cells(r, "td") for r in body) + "\n</tbody>\n</table></div>"
    return f"<p>{inline(text)}</p>"


def page(policy: str) -> str:
    title = policy.splitlines()[0].lstrip("# ")
    return HEAD % html.escape(title) + "\n".join(block(b) for b in re.split(r"\n\s*\n", policy.strip())) + "\n</main>\n</body>\n</html>\n"


if __name__ == "__main__":
    out = DOCS / "privacy-page" / "index.html"
    out.parent.mkdir(exist_ok=True)
    out.write_text(page((DOCS / "PRIVACY_POLICY.md").read_text(encoding="utf-8")), encoding="utf-8")
    print(f"{out}: publish this file")
