#!/usr/bin/env python3
"""Tests for release-signature.py, which checks the OpenPGP signature of a release file against the release key (#1108).

Every key here is a throwaway key made at runtime in a temporary GnuPG home, without a passphrase: a key A whose primary
key only certifies and whose subkey signs, the shape of the real release key, and a key B whose primary key signs. The
script is run as verify-installer.sh runs it, in a subprocess with python3 -I, and given the public key as a file, so
no test reaches a key server.

Run: python3 scripts/release_signature_test.py
"""

import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "release-signature.py"


def gpg(home, *arguments, check=True):
    """Runs gpg in the given home, without a terminal and without a passphrase"""
    return subprocess.run(
        ["gpg", "--homedir", str(home), "--batch", "--no-tty", "--pinentry-mode", "loopback", "--passphrase", "",
         *arguments], capture_output=True, text=True, check=check)


def fingerprints(home, user_id):
    """The fingerprints of the key with the given user id, the primary key's first"""
    listing = gpg(home, "--with-colons", "--fingerprint", "--fingerprint", "--list-keys", user_id).stdout
    return [line.split(":")[9] for line in listing.splitlines() if line.startswith("fpr:")]


class ReleaseSignatureTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        cls.directory = Path(tempfile.mkdtemp())
        cls.home = cls.directory / "signer"
        cls.home.mkdir(mode=0o700)
        gpg(cls.home, "--quick-gen-key", "Throwaway A <a@example.invalid>", "ed25519", "cert", "never")
        primary_a = fingerprints(cls.home, "a@example.invalid")[0]
        gpg(cls.home, "--quick-add-key", primary_a, "ed25519", "sign", "never")
        cls.primary_a, cls.subkey_a = fingerprints(cls.home, "a@example.invalid")
        gpg(cls.home, "--quick-gen-key", "Throwaway B <b@example.invalid>", "ed25519", "sign", "never")
        cls.primary_b = fingerprints(cls.home, "b@example.invalid")[0]
        cls.key_a = cls.directory / "a.asc"
        cls.key_b = cls.directory / "b.asc"
        cls.key_a.write_text(gpg(cls.home, "--armor", "--export", cls.primary_a).stdout)
        cls.key_b.write_text(gpg(cls.home, "--armor", "--export", cls.primary_b).stdout)

    @classmethod
    def tearDownClass(cls):
        subprocess.run(["gpgconf", "--homedir", str(cls.home), "--kill", "all"], capture_output=True)
        shutil.rmtree(cls.directory, ignore_errors=True)

    def setUp(self):
        self.work = Path(tempfile.mkdtemp(dir=self.directory))
        self.release = self.work / "release.jar"
        self.release.write_bytes(os.urandom(4096))
        self.signature = self.work / "release.jar.asc"

    def sign(self, key):
        gpg(self.home, "--armor", "--detach-sign", "--local-user", key + "!", "--output", str(self.signature),
            str(self.release))

    def verify(self, primary, key_file, signature=None):
        return subprocess.run(
            ["python3", "-I", str(SCRIPT), "verify", str(self.release), str(signature or self.signature), primary,
             "--key-file", str(key_file)], capture_output=True, text=True)

    def test_verify_passes_whenTheSubkeyOfTheNamedPrimaryKeySigned(self):
        self.sign(self.subkey_a)

        answer = self.verify(self.primary_a, self.key_a)

        self.assertEqual(0, answer.returncode, answer.stderr)
        self.assertIn(self.subkey_a, answer.stdout)
        self.assertIn(self.primary_a, answer.stdout)

    def test_verify_passes_whenTheNamedPrimaryKeyItselfSigned(self):
        self.sign(self.primary_b)

        answer = self.verify(self.primary_b, self.key_b)

        self.assertEqual(0, answer.returncode, answer.stderr)
        self.assertIn(self.primary_b, answer.stdout)

    def test_verify_takesTheFingerprintAsTheReleaseKeyDocumentsShowIt_withSpacesAndInLowerCase(self):
        self.sign(self.subkey_a)
        shown = " ".join(re.findall("....", self.primary_a.lower()))

        answer = self.verify(shown, self.key_a)

        self.assertEqual(0, answer.returncode, answer.stderr)

    def test_verify_fails_whenAnotherKeySigned(self):
        self.sign(self.primary_b)
        both = self.work / "both.asc"
        both.write_text(self.key_a.read_text() + self.key_b.read_text())

        answer = self.verify(self.primary_a, both)

        self.assertEqual(1, answer.returncode, answer.stdout)
        self.assertIn(self.primary_b, answer.stderr)
        self.assertIn(self.primary_a, answer.stderr)

    def test_verify_fails_whenTheFileChangedAfterItWasSigned(self):
        self.sign(self.subkey_a)
        with self.release.open("ab") as release:
            release.write(b"x")

        answer = self.verify(self.primary_a, self.key_a)

        self.assertEqual(1, answer.returncode, answer.stdout)
        self.assertIn("bad signature", answer.stderr)

    def test_verify_fails_whenThereIsNoSignatureFile(self):
        answer = self.verify(self.primary_a, self.key_a)

        self.assertEqual(1, answer.returncode, answer.stdout)
        self.assertIn("no signature", answer.stderr)

    def test_verify_fails_whenTheKeyFileHoldsNoKeyWithTheNamedFingerprint(self):
        self.sign(self.subkey_a)

        answer = self.verify(self.primary_a, self.key_b)

        self.assertEqual(1, answer.returncode, answer.stdout)
        self.assertIn(self.primary_a, answer.stderr)

    def test_verify_refusesAFingerprintThatIsNotFortyHexDigits(self):
        self.sign(self.subkey_a)

        for wrong in ("", self.primary_a[:-1], self.primary_a[:-1] + "G", self.primary_a + "0"):
            with self.subTest(fingerprint=wrong):
                answer = self.verify(wrong, self.key_a)

                self.assertEqual(2, answer.returncode, answer.stdout)
                self.assertIn("40 hex digits", answer.stderr)


if __name__ == "__main__":
    unittest.main(verbosity=2)
