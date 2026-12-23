"""Tries sign_bundle.py with keys that are made here and thrown away. The Android workflow runs this on every push, so
the signing is known to work before the real key is there.

    python3 tools/test_sign_bundle.py
"""
import base64
import contextlib
import io
import os
import subprocess
import tempfile
import unittest
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from unittest import mock

import sign_bundle


class SignBundleTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        folder = tempfile.TemporaryDirectory()
        cls.addClassCleanup(folder.cleanup)
        cls.folder = Path(folder.name)
        with ThreadPoolExecutor() as pool:
            cls.key, cls.other, cls.old, cls.short = pool.map(cls.make, (
                ("-alias", "upload", "-validity", "10000"),
                ("-alias", "my-key", "-validity", "10000"),
                # The old kind of key store, where a key can have a password of its own.
                ("-alias", "upload", "-validity", "10000", "-storetype", "JKS", "-keypass", "battery staple"),
                ("-alias", "upload", "-validity", "30"),
            ), "1234")

    @classmethod
    def make(cls, options, name):
        file = cls.folder / f"{name}.jks"
        subprocess.run(
            ["keytool", "-genkeypair", "-keystore", str(file), "-storepass", "correct horse", "-keyalg", "RSA", "-keysize", "2048",
             "-dname", "CN=Somebody Private", *options], check=True, capture_output=True)
        return base64.b64encode(file.read_bytes()).decode()

    def run_with(self, **secrets):
        """Signs a new, small bundle. Returns how it ended, what it said, and whether there is a signature."""
        bundle, page = self.folder / "app.aab", self.folder / "summary.md"
        page.unlink(missing_ok=True)
        with zipfile.ZipFile(bundle, "w") as z:
            z.writestr("base/manifest/AndroidManifest.xml", "hello")
        env = {k: v for k, v in os.environ.items() if not k.startswith("UPLOAD_")} | {"UPLOAD_" + k: v for k, v in secrets.items()}
        said = io.StringIO()
        with mock.patch.dict(os.environ, env | {"GITHUB_STEP_SUMMARY": str(page)}, clear=True), contextlib.redirect_stdout(said):
            code = sign_bundle.main(str(bundle))
        said = said.getvalue()
        # GitHub would show "upload" as ***, because it is the value of a secret.
        for private in ("correct horse", "battery staple", "Somebody Private", "upload"):
            self.assertNotIn(private, said + page.read_text())
        names = zipfile.ZipFile(bundle).namelist()
        self.assertIn("base/manifest/AndroidManifest.xml", names)
        return code, said, any(n.endswith(".RSA") for n in names)

    def test_signs_with_all_four_secrets(self):
        code, said, signed = self.run_with(KEYSTORE_BASE64=self.key, KEYSTORE_PASSWORD="correct horse", KEY_ALIAS="upload", KEY_PASSWORD="correct horse")
        self.assertEqual((0, True), (code, signed), said)
        self.assertRegex(said, r"is signed and ready.*([0-9A-F]{2}:){31}[0-9A-F]{2}")

    def test_the_name_and_the_second_password_can_be_left_out(self):
        code, said, signed = self.run_with(KEYSTORE_BASE64=self.key, KEYSTORE_PASSWORD="correct horse")
        self.assertEqual((0, True), (code, signed), said)

    def test_forgives_how_things_are_copied(self):
        lines = "\n".join(self.key[i:i + 76] for i in range(0, len(self.key), 76)) + "\n"
        code, said, signed = self.run_with(KEYSTORE_BASE64=lines, KEYSTORE_PASSWORD="correct horse\n", KEY_ALIAS="UPLOAD\r\n", KEY_PASSWORD="\n")
        self.assertEqual((0, True), (code, signed), said)

    def test_a_key_can_have_its_own_password(self):
        for store in (self.old, self.key):   # the second one never had it, but keytool does not say so when you make the key
            code, said, signed = self.run_with(KEYSTORE_BASE64=store, KEYSTORE_PASSWORD="correct horse", KEY_PASSWORD="battery staple")
            self.assertEqual((0, True), (code, signed), said)

    def test_without_a_key_the_build_goes_on_unsigned(self):
        code, said, signed = self.run_with(KEYSTORE_BASE64="", KEYSTORE_PASSWORD="", KEY_ALIAS="", KEY_PASSWORD="")
        self.assertEqual((0, False), (code, signed))
        self.assertIn("::notice::The release bundle is not signed, because there is no key", said)

    def test_half_a_key_is_named_and_the_build_goes_on(self):
        code, said, signed = self.run_with(KEYSTORE_BASE64=self.key, KEY_ALIAS="upload")
        self.assertEqual((0, False), (code, signed))
        self.assertIn("::warning::", said)
        self.assertIn("missing: UPLOAD_KEYSTORE_PASSWORD.", said)

    def test_a_key_that_does_not_work_stops_the_build_and_says_why(self):
        for secrets, why in (
            (dict(KEYSTORE_BASE64=self.key, KEYSTORE_PASSWORD="wrong"), "UPLOAD_KEYSTORE_PASSWORD does not open"),
            (dict(KEYSTORE_BASE64="not base64!", KEYSTORE_PASSWORD="correct horse"), "UPLOAD_KEYSTORE_BASE64 is not base64"),
            (dict(KEYSTORE_BASE64=base64.b64encode(b"hello").decode(), KEYSTORE_PASSWORD="correct horse"), "UPLOAD_KEYSTORE_BASE64 is not a key store"),
            (dict(KEYSTORE_BASE64=self.other, KEYSTORE_PASSWORD="correct horse"), "It has: my-key"),
            (dict(KEYSTORE_BASE64=self.old, KEYSTORE_PASSWORD="correct horse", KEY_PASSWORD="wrong"), "Look at UPLOAD_KEY_PASSWORD"),
        ):
            with self.subTest(why):
                code, said, signed = self.run_with(**secrets)
                self.assertEqual((1, False), (code, signed), said)
                self.assertIn("::error::", said)
                self.assertIn(why, said)

    def test_warns_about_a_key_that_ends_too_soon(self):
        code, said, signed = self.run_with(KEYSTORE_BASE64=self.short, KEYSTORE_PASSWORD="correct horse")
        self.assertEqual((0, True), (code, signed), said)
        self.assertIn("::warning::The key stops working in", said)


if __name__ == "__main__":
    unittest.main()
