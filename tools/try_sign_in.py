"""Signs in on a connected Android with the live services, the way a person does. It catches what no test with a fake account can.

    python3 tools/try_sign_in.py app-release-unsigned.apk pictures/

Opens Google's page and comes back, then makes an account with one of Clerk's test addresses, which send no mail and take
the code 424242. It makes a family with it, and deletes both again. An unsigned APK is signed with a throwaway key.
"""
import os
import re
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET

APP = "app.safetykeyboard"
apk, pictures = sys.argv[1:3]
os.makedirs(pictures, exist_ok=True)
wrong = []


def run(*command, check=True):
    result = subprocess.run(command, capture_output=True, text=True)
    if check and result.returncode:
        sys.exit(f"{' '.join(command)}\n{result.stdout}{result.stderr}")
    return result.stdout


def adb(*command, check=True):
    return run("adb", *command, check=check)


def picture(name):
    with open(os.path.join(pictures, name + ".png"), "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, check=True).stdout)


def middle(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    return (x1 + x2) // 2, (y1 + y2) // 2


def nodes():
    """What is on the screen. A slow emulator says that its own home screen "isn't responding" on top of the app: that is told to wait."""
    found = dump()
    stuck = [n.get("text") for n in found if re.search("isn.t responding", n.get("text") or "")]
    if stuck and "Keynilo" not in stuck[0]:
        print(stuck[0], flush=True)
        for node in found:
            if node.get("text") == "Wait":
                adb("shell", "input", "tap", *map(str, middle(node)))
                time.sleep(2)
        return dump()
    return found


def dump():
    adb("shell", "rm", "-f", "/sdcard/screen.xml", check=False)
    adb("shell", "uiautomator", "dump", "/sdcard/screen.xml", check=False)
    screen = adb("shell", "cat", "/sdcard/screen.xml", check=False)
    return list(ET.fromstring(screen).iter("node")) if screen.startswith("<?xml") else []


def words():
    return [w for n in nodes() for w in (n.get("text"), n.get("content-desc")) if w]


def find(text, seconds=40, scroll=False):
    """The middle of what says this, or nothing."""
    end = time.time() + seconds
    while time.time() < end:
        for node in nodes():
            if text in (node.get("text"), node.get("content-desc")):
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
                if y2 - y1 > 10:
                    return middle(node)
        if scroll:
            adb("shell", "input", "swipe", "500", "1500", "500", "900", "400")
        time.sleep(1)
    return None


def tap(text, **more):
    at = None
    while at != (at := find(text, **more)) and at:
        time.sleep(.5)
    print("tap", text, at, flush=True)
    if not at:
        picture(f"missing {text}")
        print(words())
        log()
        sys.exit(f"not on the screen: {text}")
    adb("shell", "input", "tap", *map(str, at))
    time.sleep(2)


def log():
    print(adb("logcat", "-d", "-b", "crash", check=False)[-6000:])
    print(adb("shell", "dumpsys", "activity", "exit-info", APP, check=False)[:3000])
    lines = adb("logcat", "-d", check=False).splitlines()
    print("\n".join(l for l in lines if re.search(r"clerk|safetykeyboard|SSO|AndroidRuntime", l, re.I))[-9000:], flush=True)


def sign_in():
    """With the email address, from the page that asks for it."""
    tap("Email address")
    x, y = find("you@example.com") or find("Email address")
    adb("shell", "input", "tap", str(x), str(y + 20))
    time.sleep(2)
    adb("shell", "input", "text", mail)
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    if not find("Check your email", 45):
        picture("4 no code page")
        print(words())
        log()
        sys.exit("the code was not sent")
    x, y = find("123456") or find("The code")
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1)
    adb("shell", "input", "text", "424242")


with tempfile.TemporaryDirectory() as folder:
    if "unsigned" in apk:
        key, signed = os.path.join(folder, "key.jks"), os.path.join(folder, "signed.apk")
        run("keytool", "-genkeypair", "-keystore", key, "-storepass", "throwaway", "-alias", "k", "-keyalg", "RSA", "-dname", "CN=Test")
        tools = os.path.join(os.environ["ANDROID_HOME"], "build-tools")
        newest = max(os.listdir(tools), key=lambda v: [int(n) for n in re.findall(r"\d+", v)])
        run(os.path.join(tools, newest, "apksigner"), "sign", "--ks", key, "--ks-pass", "pass:throwaway", "--out", signed, apk)
        apk = signed
    adb("uninstall", APP, check=False)
    adb("install", apk)

# Chrome would like to be set up first.
adb("shell", "echo 'chrome --disable-fre --no-default-browser-check --no-first-run' > /data/local/tmp/chrome-command-line")
adb("shell", "am", "set-debug-app", "--persistent", "com.android.chrome", check=False)

adb("logcat", "-c", check=False)
adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")
find("Continue with Google")
time.sleep(8)   # a tap got lost once while an emulator was still drawing the first page
picture("1 welcome")
tap("Continue with Google")
end = time.time() + 45
top = ""
while time.time() < end and "chrome" not in top:
    time.sleep(2)
    top = "\n".join(l for l in adb("shell", "dumpsys", "activity", "activities").splitlines() if "ResumedActivity" in l)
time.sleep(10)
picture("2 google")
seen = words()
print("in front:", top, "\n", seen, flush=True)
if not any("accounts.google." in w for w in seen) or "chrome" not in top:
    wrong.append("Google's page did not open")
    log()
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(4)
picture("3 back")
print(words(), flush=True)

mail = f"keynilo-device-{int(time.time())}+clerk_test@example.com"
print("account", mail, flush=True)   # to delete it by hand if this stops half way
tap("Use my email")
sign_in()
time.sleep(12)
picture("5 after the code")
print(words(), flush=True)
if not find("Set up my family", 30):
    log()
    sys.exit("signing in did not work")
tap("Set up my family")
picture("6 create")
print(words(), flush=True)
x, y = find("Priya") or find("Your first name")
adb("shell", "input", "tap", str(x), str(y))
time.sleep(1)
adb("shell", "input", "text", "Tester")
adb("shell", "input", "keyevent", "KEYCODE_BACK")   # the keyboard
tap("Create my family")
time.sleep(10)
picture("7 invitation")
print(words(), flush=True)
if not find("Send the invitation", 20):
    wrong.append("no family was made, or no invitation")
    log()
tap("Carry on", scroll=True)
if find("Allow", 5):   # Android asks about notifications
    tap("Allow")
tap("Do this later")   # the switches for this phone, which a guardian can leave for another day
picture("8 all set")
print(words(), flush=True)
tap("Go to home")
if not find("Tester’s family", 20):
    wrong.append("the family is not on Home")
picture("9 home")
print(words(), flush=True)

tap("Settings")
tap("Account")
tap("Sign out")
tap("Sign out")   # the same words on the button of the question
time.sleep(6)
picture("9a signed out")
print(words(), flush=True)
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(2)
tap("People")
tap("Family alerts", scroll=True)
tap("I’m in a family already", scroll=True)
sign_in()
if not find("Tester’s family", 40):
    wrong.append("signing in again did not lead back to the family")
    log()
picture("9b back in")
print(words(), flush=True)
tap("Account", scroll=True)
tap("Delete my account")
picture("9c delete")
print(words(), flush=True)
tap("Delete it")
if not find("Your account is gone", 20):
    wrong.append("the account was not deleted")
picture("10 deleted")
print(words(), flush=True)
if wrong:
    sys.exit("; ".join(wrong))
print("signing in works")
