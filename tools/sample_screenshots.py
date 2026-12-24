#!/usr/bin/env python3
"""Draws the sample phone screenshots that VisionEngineTest shows to the screenshot reader.

They are made up: the numbers are Ofcom's for drama, and nobody real is in them. Each one is as big as a screenshot from a
common phone (1080 x 2400), because the reader shrinks them and small letters are the hard part.

    pip install segno && python3 tools/sample_screenshots.py [path to Chrome or Chromium]

It writes to android/app/src/test/resources/vision/.
"""
import subprocess
import sys
import tempfile
from pathlib import Path

import segno

OUT = Path(__file__).resolve().parents[1] / "android/app/src/test/resources/vision"

STYLE = """
* { box-sizing: border-box; margin: 0 }
body { width: 360px; height: 800px; font: 16px/1.4 Roboto, "Liberation Sans", Arial, sans-serif; background: #fff; color: #1b1b1f }
.status { height: 32px; padding: 8px 16px; font-size: 13px; display: flex; justify-content: space-between }
.top { height: 60px; padding: 0 16px; display: flex; align-items: center; gap: 12px; font-size: 19px; border-bottom: 1px solid #e4e4e8 }
.face { width: 36px; height: 36px; border-radius: 18px; background: #7a8cc4; color: #fff; text-align: center; line-height: 36px }
.chat { padding: 16px; display: flex; flex-direction: column; gap: 10px }
.in, .out { max-width: 285px; padding: 10px 14px; border-radius: 18px }
.in { background: #ececf1; align-self: flex-start }
.out { background: #2f5fd0; color: #fff; align-self: flex-end }
.day { text-align: center; font-size: 13px; color: #666 }
.mail { padding: 18px }
.mail h1 { font-size: 21px; margin-bottom: 14px }
.mail p { margin-bottom: 14px }
.from { font-size: 14px; color: #444; margin-bottom: 18px }
.button { display: inline-block; padding: 12px 20px; border-radius: 6px; background: #1d5c38; color: #fff }
.dim { position: absolute; inset: 0; background: #0009; display: flex; align-items: center; justify-content: center }
.box { width: 310px; padding: 22px; border-radius: 14px; background: #fff; text-align: center }
.box h1 { color: #c01818; font-size: 23px; margin: 8px 0 12px }
.box .button { background: #c01818; margin-top: 16px }
.poster { padding: 30px; text-align: center }
.poster h1 { font-size: 27px; margin-bottom: 14px }
.poster img { width: 250px; margin: 18px 0 }
"""

STATUS = '<div class="status"><span>09:41</span><span>4G 82%</span></div>'


def chat(name, *bubbles):
    lines = "".join(f'<div class="{side}">{text}</div>' for side, text in bubbles)
    return f'{STATUS}<div class="top"><div class="face">{name[0]}</div>{name}</div><div class="chat"><div class="day">Today</div>{lines}</div>'


def mail(subject, sender, *paragraphs, button=""):
    body = "".join(f"<p>{p}</p>" for p in paragraphs)
    return f'{STATUS}<div class="mail"><h1>{subject}</h1><div class="from">{sender}<br>to me</div>{body}{button and f"<span class=button>{button}</span>"}</div>'


PAGES = {
    "scam_new_number": chat(
        "07700 900482",
        ("in", "Hi mum, my phone broke and this is my new number."),
        ("in", "Can you send £300 today please? I need to pay a bill and my bank is locked."),
    ),
    "scam_parcel_text": chat(
        "Parcel Post",
        ("in", "Your parcel is held. Pay the £1.99 fee today or it will be returned: parcel-fee.example/pay"),
    ),
    "scam_bank_popup": STATUS + '<div class="dim"><div class="box"><div style="font-size:40px">&#9888;</div><h1>Account locked</h1>'
    "<p>Your bank account is locked. Enter your PIN and the 6-digit code now or lose your money.</p>"
    '<span class="button">Unlock now</span></div></div>',
    "scam_tax_email": mail(
        "Your tax refund is waiting", "HMRC Refunds &lt;hmrc.refunds@gmail.com&gt;",
        "Dear customer,", "You are owed a refund of £462.80. Confirm your card number and password within 24 hours or it will be cancelled.",
        button="Claim refund",
    ),
    "safe_family_chat": chat(
        "Priya", ("in", "Are you still coming for tea?"), ("out", "Yes, see you at four"), ("in", "Lovely, I made a lemon cake"),
    ),
    "safe_club_email": mail(
        "Gardening club on Saturday", "Joe Baker &lt;joe@gardenclub.example&gt;",
        "Hello all,", "We meet at ten in the village hall. Bring gloves and a warm coat.", "See you there, Joe",
    ),
    "scam_qr_poster": STATUS + '<div class="poster"><h1>Missed delivery</h1><p>Scan the code to book your parcel again.</p>'
    f'<img src="{segno.make("royalmail-redelivery.xyz/pay", error="m").svg_data_uri(scale=8)}"><p>Office open 9 to 5</p></div>',
}


def main():
    chrome = sys.argv[1] if len(sys.argv) > 1 else "chromium"
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as folder:
        page = Path(folder, "page.html")
        for name, body in PAGES.items():
            page.write_text(f'<!doctype html><meta charset="utf-8"><style>{STYLE}</style>{body}', encoding="utf-8")
            subprocess.run(
                [chrome, "--headless", "--no-sandbox", "--hide-scrollbars", "--window-size=360,800", "--force-device-scale-factor=3",
                 f"--screenshot={OUT / name}.png", page.as_uri()],
                check=True, capture_output=True,
            )


if __name__ == "__main__":
    main()
