"""Closes the app in every way a phone does, and checks that new messages are still looked at afterwards.

    python3 tools/test_stays_on.py app-debug.apk

Runs on a connected emulator with an image that has "su", such as google_apis. The app is opened once, at the start. After that a scam
arrives each time: with the app swiped away, with its process killed, after an update, and after a restart of the phone.
"""
import re
import subprocess
import sys
import time

APP = "app.safetykeyboard"
LISTENER = f"{APP}/{APP}.listen.MessageListenerService"
apk = sys.argv[1]


def adb(*command, check=True, stdin=None):
    result = subprocess.run(["adb", *command], capture_output=True, text=True, input=stdin)
    if check and result.returncode:
        sys.exit(f"adb {' '.join(command)}\n{result.stdout}{result.stderr}")
    return result.stdout


def shell(command, check=False):
    return adb("shell", command, check=check)


def fail(why):
    print(shell("logcat -d -b crash"))
    print(shell(f"dumpsys activity services {APP}"))
    print(shell("logcat -d -t 3000 | grep -i safetykeyboard | tail -80"))
    sys.exit(why)


def wait(what, look, seconds=90):
    end = time.time() + seconds
    while time.time() < end:
        if found := look():
            return found
        time.sleep(1)
    fail(f"FAILED: {what}")


def pid():
    return shell(f"pidof {APP}").strip()


def watching():
    """The service that keeps us awake runs, and Android sees it as such."""
    return "isForeground=true" in shell(f"dumpsys activity services {APP}/.keep.WatchService")


def checked():
    counts = shell(f"run-as {APP} cat shared_prefs/stats.xml")
    return sum(int(n) for n in re.findall(r'<int name="\d{4}-\d\d-\d\d" value="(\d+)"', counts))


sent = 0


def message_is_checked(when):
    global sent
    sent += 1
    before = checked()
    # A new listener is only shown what arrives after it was connected, so give a restarted one a moment, and try again.
    end = time.time() + 120
    while checked() == before and time.time() < end:
        text = f"Hi mum my phone broke, this is my new number. Can you send {sent}{int(time.time()) % 1000} pounds today?"
        said = adb("shell", "sh", check=False, stdin=f"cmd notification post -S messaging --conversation 'Unknown' --message 'Unknown:{text}' stays{sent} x 2>&1\n")
        time.sleep(8)
    if checked() == before:
        fail(f"FAILED: a message was not checked {when}. Android said: {said}")
    print(f"ok: a message is checked {when}", flush=True)


api = int(shell("getprop ro.build.version.sdk"))
adb("unroot", check=False)   # as root, Android takes our test messages for those of a package that does not exist
time.sleep(3)
adb("wait-for-device")
adb("uninstall", APP, check=False)
adb("install", apk)
if api >= 33:
    shell(f"pm grant {APP} android.permission.POST_NOTIFICATIONS", check=True)
owner = shell(f"stat -c %U /data/data/{APP}").strip()
choices = '<?xml version="1.0" encoding="utf-8"?><map><boolean name="onboarded" value="true" /><boolean name="check_incoming" value="true" /></map>'
adb("shell", f"run-as {APP} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/settings.xml'", stdin=choices)
print("the app's own user:", owner)
shell(f"cmd notification allow_listener {LISTENER}")
adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")
wait("the service starts with the app", watching)
message_is_checked("with the app open")

shell("input keyevent KEYCODE_HOME")
time.sleep(2)
tasks = shell("dumpsys activity recents")
task = re.search(rf"Task\{{[^}}]*#(\d+)[^}}]*{re.escape(APP)}", tasks) or re.search(rf"TaskRecord\{{[^}}]*#(\d+)[^}}]*{re.escape(APP)}", tasks)
if not task:
    fail("FAILED: the app is not among the recent ones:\n" + tasks[:3000])
line = next(line for line in tasks.splitlines() if task[0] in line)
stack = re.search(r"StackId=(\d+)", line)   # Android 10 keeps tasks in stacks with numbers of their own
said = shell(f"am stack remove {stack[1] if stack else task[1]} 2>&1")
time.sleep(3)
if re.search(rf"#{task[1]}\b[^\n]*{re.escape(APP)}", shell("dumpsys activity recents")):
    fail(f"FAILED: the app could not be swiped away\n{line}\n{said}")
time.sleep(12)
wait("the service goes on after the app was swiped away", watching)
message_is_checked("after the app was swiped away")

old = pid()
shell(f"su 0 kill -9 {old}")
wait("the app comes back after its process was killed", lambda: pid() not in ("", old))
message_is_checked("after its process was killed")

adb("install", "-r", apk)
wait("the service comes back after an update", watching)
message_is_checked("after an update")

adb("reboot")
time.sleep(20)
adb("wait-for-device")
wait("Android starts again", lambda: shell("getprop sys.boot_completed").strip() == "1", 400)
wait("the service comes back after a restart", watching, 240)
message_is_checked("after a restart of the phone, without opening the app")
if APP in (crashes := shell("logcat -d -b crash")):
    sys.exit(crashes)
print("it stays on")
