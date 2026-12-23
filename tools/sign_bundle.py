"""Signs the release bundle with the upload key, if there is one. The Android workflow runs this after the build.

    python3 tools/sign_bundle.py app-release.aab

The key comes from environment variables with the same names as the repository secrets:

    UPLOAD_KEYSTORE_BASE64      the key store, as text
    UPLOAD_KEYSTORE_PASSWORD    its password
    UPLOAD_KEY_ALIAS            the name of the key in it. "upload" if this is left out.
    UPLOAD_KEY_PASSWORD         the password of the key, if it has one of its own

Without a key the bundle stays unsigned, and this says so: a fork has no key, and neither has a new copy of the
project. A key that is there but does not work stops the build. Otherwise nobody would know until Google Play
refuses the bundle.

This is a step of its own, and not part of the Gradle build, so that no plugin or library ever sees the key. It prints
no password, and not the name in the certificate either. Needs keytool and jarsigner, which come with Java.

GitHub blanks out the value of every secret in what it shows. The name of the key is one of them and is mostly "upload",
so what this says does not use that word.
"""
import base64
import binascii
import hashlib
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

STORE, PASSWORD, ALIAS, KEY_PASSWORD = NAMES = (
    "UPLOAD_KEYSTORE_BASE64", "UPLOAD_KEYSTORE_PASSWORD", "UPLOAD_KEY_ALIAS", "UPLOAD_KEY_PASSWORD")
HOW = "Step 2 of docs/RELEASE_CHECKLIST.md says how to add the key."


class Trouble(Exception):
    """The key is there, but cannot be used. The text says which secret to look at."""


def tell(kind: str, text: str) -> None:
    """Shows [text] in the log, at the top of the run, and on its summary page."""
    print(f"::{kind}::{text}")
    if page := os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(page, "a", encoding="utf-8") as f:
            f.write(f"### Release bundle\n\n{text}\n")


def java(tool: str, *args: str, env: dict[str, str]) -> subprocess.CompletedProcess:
    # In English, because we read what it says. Passwords go through the environment, where a list of processes does not show them.
    return subprocess.run([tool, "-J-Duser.language=en", "-J-XX:TieredStopAtLevel=1", *args], env={**os.environ, **env}, capture_output=True)


def sign(bundle: str, store: str, password: str, alias: str, key_password: str) -> str:
    """Returns the fingerprint of the certificate, which is public. Play Console shows the same one."""
    try:
        data = base64.b64decode("".join(store.split()), validate=True)   # some tools break the text into lines
    except binascii.Error:
        raise Trouble(f"{STORE} is not base64 text. {HOW}") from None

    with tempfile.TemporaryDirectory() as folder:   # only the owner can look inside, and it is gone at the end
        file = Path(folder, "upload.jks")
        file.write_bytes(data)
        env = {"STORE_PASSWORD": password, "KEY_PASSWORD": key_password}
        opened = ["-keystore", str(file), "-storepass:env", "STORE_PASSWORD"]

        found = java("keytool", "-list", "-v", *opened, env=env)
        said = found.stdout.decode(errors="replace")
        if found.returncode:
            raise Trouble(f"{PASSWORD} does not open the key store." if "password" in said else f"{STORE} is not a key store.")
        # One part for each key. Their names are not case-sensitive.
        keys = {part.split("\n", 1)[0].strip().lower(): part for part in said.split("Alias name:")[1:] if "PrivateKeyEntry" in part}
        key = keys.get(alias.lower())
        if key is None:
            raise Trouble(f"The key store has no key with the name in {ALIAS}. It has: {', '.join(keys) or 'none at all'}.")
        # Only the old kind has a password for each key. For the new kind keytool takes a second one and then ignores it.
        if "Keystore type: PKCS12" in said:
            env["KEY_PASSWORD"] = password
        if (ends := re.search(r"until: .* (\d{4})", key)) and int(ends[1]) < 2034:
            print(f"::warning::The key stops working in {ends[1]}. Google Play wants one that lasts until after 22 October 2033.")

        # The same algorithms that Gradle uses for a bundle.
        kind = "ECDSA" if re.search(r"Public Key Algorithm: .*\bEC\b", key) else "RSA"
        signed = java("jarsigner", *opened, "-keypass:env", "KEY_PASSWORD", "-sigalg", f"SHA256with{kind}", "-digestalg", "SHA-256", bundle, alias, env=env)
        if signed.returncode:
            raise Trouble(f"The key could not be used. Look at {KEY_PASSWORD}: it is the password of the key, and most keys have the one of the key store.")

        ours = hashlib.sha256(java("keytool", "-exportcert", "-alias", alias, *opened, env=env).stdout).hexdigest()

    # Do not take the tool's word for it. Read the finished file again.
    checked = java("jarsigner", "-verify", bundle, env={})
    theirs = re.search(r"SHA256: ([0-9A-F:]+)", java("keytool", "-printcert", "-jarfile", bundle, env={}).stdout.decode(errors="replace"))
    if checked.returncode or b"jar verified" not in checked.stdout or not theirs or theirs[1].replace(":", "").lower() != ours:
        raise Trouble("The signature in the finished bundle is not the one of this key.")
    return theirs[1]


def main(bundle: str) -> int:
    # Someone may have copied the end of the line along with a password.
    store, password, alias, key_password = (os.environ.get(name, "").strip("\r\n") for name in NAMES)
    if not (store or password or alias or key_password):
        tell("notice", f"The release bundle is not signed, because there is no key. Google Play will not take it. {HOW}")
        return 0
    if missing := [name for name, value in ((STORE, store), (PASSWORD, password)) if not value]:
        tell("warning", f"The release bundle is not signed, because the key is not complete. Still missing: {' and '.join(missing)}. {HOW}")
        return 0
    try:
        fingerprint = sign(bundle, store, password, alias or "upload", key_password or password)
    except Trouble as trouble:
        tell("error", str(trouble))
        return 1
    tell("notice", f"The release bundle is signed and ready for Google Play. SHA-256 fingerprint of the certificate: {fingerprint}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
