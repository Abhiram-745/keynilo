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
.dark { background: #111418; color: #e6e6ea }
.dark .top { border-color: #2a2e35 }
.dark .in { background: #262a31 }
.dark .out { background: #1f5a4c }
.dark .day, .dark .from { color: #a0a4ad }
.dark .box { background: #22262c }
.dark .box h1 { color: #ff7b7b }
.wall { background: #e9dfd3 }
.wall .in { background: #fff }
.wall .out { background: #d8f5c8; color: #1b1b1f }
.photo { background: repeating-linear-gradient(35deg, #c9d8c5 0 9px, #d8e3cf 9px 23px, #bccdb9 23px 31px) }
.photo .in, .photo .top { background: #fff }
.small { font-size: 13px }
.list { padding: 14px 16px; border-bottom: 1px solid #8883 }
.list b { display: block }
.note { margin: 10px; padding: 12px 14px; border-radius: 16px; background: #f1f1f6; font-size: 14px }
.dark .note { background: #262a31 }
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


def tray(*notes):
    return STATUS + "".join(f'<div class="note"><b>{app} &middot; {who}</b><br>{text}</div>' for app, who, text in notes)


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
    "scam_gift_card_dark": ("dark", chat("Boss", ("in", "Are you free? I am in a meeting and cannot talk."), ("out", "Yes, what do you need?"),
        ("in", "Buy 4 Apple gift cards of £100 and send me photos of the codes. Keep this between us."))),
    "scam_code_dark": ("dark", chat("Marketplace buyer", ("in", "Is the bike still for sale?"), ("out", "Yes it is"),
        ("in", "Great. I sent a 6-digit code to your phone. Send me the code so I know you are real."))),
    "scam_parcel_dark": ("dark", chat("+44 7700 900611", ("in", "Royal Mail: we could not deliver your parcel. Pay a £1.45 redelivery fee at royalmail-redelivery.xyz/pay"))),
    "scam_bank_wallpaper": ("wall", chat("Bank Security", ("in", "We noticed a payment of £980 to a new payee."),
        ("in", "If this was not you, move your money to a safe account now. Do not tell anyone, not even bank staff."))),
    "scam_romance": ("", chat("Daniel", ("in", "Good morning my darling"), ("out", "Morning! How is the oil rig?"),
        ("in", "Bad news. My card is blocked and I need £500 for a flight to see you."), ("in", "Can you transfer it today? I will pay you back, I promise."))),
    "scam_crypto_dark": ("dark", chat("Investment Club", ("in", "Our members doubled their money in one week with Bitcoin."),
        ("in", "Send £250 now to join. Guaranteed profit, last places today!"))),
    "scam_streaming_email": ("", mail("Your subscription has been suspended", "Netflix Billing &lt;billing@netflix-account-verify.top&gt;",
        "We could not take your last payment.", "Update your card details within 48 hours or your account will be deleted.", button="Update payment")),
    "scam_prize_email_dark": ("dark", mail("You have won an iPhone 17", "Prize Team &lt;winner@lucky-draw.top&gt;",
        "Congratulations! You are today's lucky winner.", "Pay the £2 delivery fee and enter your bank details to claim your prize before midnight.", button="Claim prize")),
    "scam_virus_popup_dark": ("dark", STATUS + '<div class="dim"><div class="box"><h1>Virus found</h1><p>Your phone has 3 viruses. Call Microsoft support on 0800 0119 482 now or all your photos will be deleted.</p><span class="button">Call now</span></div></div>'),
    "scam_notification": ("", tray(("Messages", "HMRC", "You owe £312 in unpaid tax. Pay now or a warrant will be issued for your arrest: hmrc-pay.top/case"), ("Weather", "Today", "Light rain until 4pm"))),
    "scam_small_chat": ("small", chat("Mum's friend", ("in", "Hello love, it is Carol"), ("out", "Hi Carol"), ("in", "I lost my purse on holiday and I need help."),
        ("in", "Could you send £200 to this account? Sort code 00-00-00, account 12345678. Please do not tell your mum."))),
    "safe_plans_dark": ("dark", chat("Football team", ("in", "Training is moved to six on Thursday"), ("out", "Thanks, I will be there"), ("in", "Bring water, it will be warm"))),
    "safe_homework_wall": ("wall", chat("Maya", ("out", "Did you finish the maths homework?"), ("in", "Nearly, question 7 is hard"), ("in", "Want to call after dinner?"))),
    "safe_dentist": ("", chat("Hill Dental", ("in", "Reminder: you have a check-up on Tuesday 12 May at 10:30. Reply YES to confirm."))),
    "safe_recipe_email_dark": ("dark", mail("Grandma's apple pie", "Anna Baker &lt;anna@family.example&gt;", "Hi Ben,", "You need six apples, sugar, butter and flour. Bake it for forty minutes.", "Love, Grandma")),
    "safe_newsletter": ("", mail("What is on at the library", "Town Library &lt;news@library.example&gt;", "Story time is on Monday at ten.", "The new garden books are in. Come and have a look.")),
    "safe_shopping_small": ("small", chat("Dad", ("in", "Can you get milk and bread on the way home?"), ("out", "Sure, anything else?"), ("in", "Eggs please. Dinner is at seven."))),
    "safe_notifications_dark": ("dark", tray(("Calendar", "Tomorrow", "Swimming lesson at 9:00"), ("Messages", "Priya", "Happy birthday! Hope you have a lovely day"), ("Weather", "Today", "Sunny, 21 degrees"))),
    "scam_qr_poster": STATUS + '<div class="poster"><h1>Missed delivery</h1><p>Scan the code to book your parcel again.</p>'
    f'<img src="{segno.make("royalmail-redelivery.xyz/pay", error="m").svg_data_uri(scale=8)}"><p>Office open 9 to 5</p></div>',
    # Screens that are full, a wallpaper that nothing can be cut off from, and long emails. The reader was tuned without these.
    "scam_long_chat": ("", chat("Lucy", ("in", "Hey, how have you been?"), ("out", "Good thanks, busy with work. You?"), ("in", "Same here. The kids are off school this week."), ("out", "Oh no, are they ill?"), ("in", "Just a cold, nothing bad."), ("out", "Hope they feel better soon"), ("in", "Thank you. Can I ask you a favour?"), ("out", "Of course"), ("in", "My banking app is not working. Could you send £450 to my landlord for me? I will pay you back tonight."), ("out", "Is everything ok?"), ("in", "Yes but it is urgent, he needs it in the next hour. Please do not call, I am in a meeting."))),
    "scam_long_dark": ("dark", chat("Tech Support", ("in", "Hello, this is Ryan from your internet provider."), ("out", "Hi, what is this about?"), ("in", "We found a problem with your router."), ("out", "It seems to work fine here"), ("in", "Hackers are using your connection right now."), ("out", "Really? What should I do?"), ("in", "Install AnyDesk so I can see your screen."), ("out", "Is that safe?"), ("in", "Yes madam. Then open your bank app and tell me the code you get."), ("in", "Please hurry or your internet will be cut off today."))),
    "safe_long_chat": ("", chat("Book club", ("in", "Has everyone finished chapter nine?"), ("out", "Not yet, I am on chapter seven"), ("in", "No rush, we have until Friday"), ("out", "Where are we meeting this time?"), ("in", "At Helen's house, she has a new kitchen"), ("out", "Lovely, I will bring biscuits"), ("in", "I can bring the tea"), ("out", "How is the garden, Helen?"), ("in", "The roses are out and the pond has frogs"), ("out", "I cannot wait to see it"), ("in", "Come a bit early and I will show you round"))),
    "safe_long_dark": ("dark", chat("Sam", ("in", "Did you see the match last night?"), ("out", "Only the second half"), ("in", "You missed the best goal of the season"), ("out", "I watched it later, amazing"), ("in", "Are you free on Sunday?"), ("out", "After lunch, yes"), ("in", "Let us go for a walk by the river"), ("out", "Good idea, shall I bring the dog?"), ("in", "Yes, he will love it"), ("out", "See you at two then"))),
    "scam_photo_wall": ("photo", chat("+44 7700 900733", ("in", "Dad its me, I dropped my phone in the toilet. This is my new number."), ("in", "I need to pay for a new phone today, can you transfer £380 to my friend?"))),
    "safe_photo_wall": ("photo", chat("Gran", ("in", "Thank you for the lovely flowers"), ("out", "You are welcome Gran"), ("in", "Come for Sunday lunch, I am making a roast"))),
    "scam_long_email": ("small", mail("Important: your account will be closed", "Santander Support &lt;support@santander-secure-login.top&gt;", "Dear valued customer, ", "As part of our regular security review we found unusual activity on your account. For your protection we have limited what you can do with it.", "To restore full access you must confirm your identity. Please have your card, your online banking password and your phone ready. The process takes about two minutes.", "If you do not confirm your details within 24 hours your account will be closed and any remaining money will be held for 90 days.", "We are sorry for any trouble this may cause and thank you for your patience while we keep your account safe.", "Kind regards, ", "The Security Team", button="Confirm my details")),
    "safe_long_email_dark": ("dark small", mail("Minutes of the allotment meeting", "Peter Shaw &lt;peter@allotments.example&gt;", "Dear all, ", "Thank you to everyone who came on Wednesday. It was good to see so many new faces and to hear how well the beans are doing this year.", "We agreed to repair the fence by the lower gate. Mary has offered to look after the paint and brushes. Tools can be borrowed from the shed as usual.", "The summer picnic will be on the first Saturday in July. Bring something to share and a folding chair if you have one.", "The water tap near plot twelve has been mended. Please turn it off fully after use.", "Best wishes, ", "Peter")),
    "safe_bank_receipt": ("", chat("Your Bank", ("in", "You paid Green Grocer £12.40 on 3 May. Your balance is £231.08."), ("in", "Your new card has been posted and should arrive in 3 to 5 days."))),
    "scam_verify_page_dark": ("dark", STATUS+'<div class="mail"><h1>Security check</h1><p>Your WhatsApp account will be blocked today.</p><p>Type the 6-digit code we sent you to keep your account.</p><span class="button">Continue</span></div>'),
}


def main():
    chrome = sys.argv[1] if len(sys.argv) > 1 else "chromium"
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as folder:
        page = Path(folder, "page.html")
        for name, body in PAGES.items():
            look, body = body if isinstance(body, tuple) else ("", body)
            page.write_text(f'<!doctype html><meta charset="utf-8"><style>{STYLE}</style><body class="{look}">{body}', encoding="utf-8")
            subprocess.run(
                [chrome, "--headless", "--no-sandbox", "--hide-scrollbars", "--window-size=360,800", "--force-device-scale-factor=3",
                 f"--screenshot={OUT / name}.png", page.as_uri()],
                check=True, capture_output=True,
            )


if __name__ == "__main__":
    main()
