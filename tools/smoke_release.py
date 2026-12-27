"""Starts the shrunk release build on a connected Android and uses it, to catch what R8 can break.

    python3 tools/smoke_release.py app-release-unsigned.apk pictures/

Goes through the setup, checks that the native engine is loaded, times cold starts, and opens our keyboard in another app.
The APK is signed with a throwaway key.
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


def alive():
    pid = adb("shell", "pidof", APP, check=False).strip()
    if not pid:
        print(adb("logcat", "-d", "-b", "crash"))
        sys.exit("the app is not running")
    return pid.split()[0]


def find(what, seconds=60):
    """The middle of the first thing on the screen that `what` accepts."""
    end = time.time() + seconds
    while time.time() < end:
        adb("shell", "uiautomator", "dump", "/sdcard/screen.xml", check=False)
        screen = adb("shell", "cat", "/sdcard/screen.xml", check=False)
        if screen.startswith("<?xml"):
            for node in ET.fromstring(screen).iter("node"):
                if what(node):
                    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
                    return (x1 + x2) // 2, (y1 + y2) // 2
        time.sleep(1)
    picture("release missing")
    alive()
    sys.exit("not on the screen")


def tap(text):
    print("tap", text, flush=True)
    # A page that is still sliding in lets the tap fall on the page before it. Wait until the button holds still.
    at = None
    while at != (at := find(lambda n: n.get("text") == text)):
        time.sleep(1)
    adb("shell", "input", "tap", *map(str, at))
    time.sleep(2)


with tempfile.TemporaryDirectory() as folder:
    key, signed = os.path.join(folder, "key.jks"), os.path.join(folder, "signed.apk")
    run("keytool", "-genkeypair", "-keystore", key, "-storepass", "throwaway", "-alias", "k", "-keyalg", "RSA", "-dname", "CN=Test")
    tools = os.path.join(os.environ["ANDROID_HOME"], "build-tools")
    newest = max(os.listdir(tools), key=lambda v: [int(n) for n in re.findall(r"\d+", v)])
    run(os.path.join(tools, newest, "apksigner"), "sign", "--ks", key, "--ks-pass", "pass:throwaway", "--out", signed, apk)
    adb("uninstall", APP, check=False)
    adb("install", signed)

adb("logcat", "-b", "crash", "-c", check=False)
adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")
tap("Carry on without an account")
tap("Just me")
tap("Skip")
tap("Do this later")   # Android's three switches
tap("Do this later")   # keep it running
tap("Do this later")   # the island
find(lambda n: n.get("text") == "Add the smarter AI checker")   # only offered once the native engine has loaded
picture("release 1 after setup")
print("the engine is loaded")

# The sign-in library only starts here. No account is made: Google's page opens, or a line that there is no connection.
tap("Do this later")   # the smarter checker
tap("Go to home")
tap("People")
adb("shell", "input", "swipe", "500", "1500", "500", "700", "400")   # the family is further down
tap("Family alerts")
tap("Set up my family")
tap("Continue with Google")
time.sleep(15)
picture("release 1b signing in")
if APP in adb("logcat", "-d", "-b", "crash"):
    sys.exit(adb("logcat", "-d", "-b", "crash"))
alive()
print("signing in starts")



def cold_start():
    """Milliseconds from the tap on the icon to the first picture, in three tries."""
    times = []
    for _ in range(3):
        adb("shell", "am", "force-stop", APP)
        time.sleep(1)
        times.append(int(re.search(r"TotalTime: (\d+)", adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity"))[1]))
        time.sleep(1)
    return times


# Google Play compiles what the start-up profile lists when it installs the app. "verify" is what a phone does without one.
# The emulator is slow by fits and starts, so take turns and look at the best time of each.
times = {"verify": [], "speed-profile": []}
for mode in [*times] * 2:
    adb("shell", "cmd", "package", "compile", "-m", mode, "-f", APP)
    times[mode] += cold_start()
for mode, tries in times.items():
    print(f"cold start, {mode}: best {min(tries)} ms of {tries}", flush=True)
alive()

keyboard = f"{APP}/.keyboard.SafetyKeyboardService"


def chosen():
    return f"{APP}/" in adb("shell", "settings", "get", "secure", "default_input_method")


adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "1")   # emulators say that they have a real one
adb("shell", "ime", "enable", keyboard)
# After all those stops and compiles, Android can go back to its own keyboard just after it was told to use ours.
for attempt in range(1, 6):
    adb("shell", "ime", "set", keyboard)
    time.sleep(3)
    if chosen():
        break
    print(f"Android went back to its own keyboard, attempt {attempt}", flush=True)
adb("shell", "am", "start", "-W", "-a", "android.intent.action.INSERT", "-t", "vnd.android.cursor.dir/contact")
x, y = find(lambda n: n.get("class") == "android.widget.EditText")
adb("shell", "input", "tap", str(x), str(y))
time.sleep(5)
picture("release 2 keyboard in Contacts")
alive()
if "mInputShown=true" not in adb("shell", "dumpsys", "input_method"):
    sys.exit("the keyboard did not open")
if not chosen():
    sys.exit("the keyboard was not chosen")

crashes = adb("logcat", "-d", "-b", "crash")
if APP in crashes:
    sys.exit(crashes)
print("the release build works")
adb("shell", "am", "force-stop", "com.google.android.contacts")   # its text box is in the way of the next tests
adb("shell", "input", "keyevent", "KEYCODE_HOME")
adb("uninstall", APP)   # it has another key than the debug build that is tested next
