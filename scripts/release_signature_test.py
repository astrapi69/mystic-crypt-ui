#!/usr/bin/env python3
"""Tests for release-signature.py, which checks the OpenPGP signature of a release file against the release key (#1108).

Every key here is a throwaway key made at runtime in a temporary GnuPG home, without a passphrase: a key A whose primary
key only certifies and whose subkey signs, the shape of the real release key, and a key B whose primary key signs. The
script is run as verify-installer.sh runs it, in a subprocess with python3 -I, and given the public key as a file, so
no test reaches a key server.

ReleaseSigningCommandTest measures the gpg command the release workflow signs the installer and the SBOM with
(release-workflow.md step 5), on a key of the real key's shape once a second signing subkey joins it (#1093), and the
git command that tags a release, taken from gradle/tagging.gradle.

Run: python3 scripts/release_signature_test.py
"""

import os
import re
import shutil
import subprocess
import tempfile
import sys
import time
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "release-signature.py"
TAGGING = SCRIPT.parent.parent / "gradle" / "tagging.gradle"
DAY = 86400


def gpg(home, *arguments, check=True):
    """Runs gpg in the given home, without a terminal, without a passphrase and with its messages in English"""
    return subprocess.run(
        ["gpg", "--homedir", str(home), "--batch", "--no-tty", "--pinentry-mode", "loopback", "--passphrase", "",
         *arguments], capture_output=True, text=True, check=check, env={**os.environ, "LC_ALL": "C"})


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
        gpg(cls.home, "--quick-add-key", primary_a, "ed25519", "sign", "never")
        cls.primary_a, cls.subkey_a, cls.other_subkey_a = fingerprints(cls.home, "a@example.invalid")
        gpg(cls.home, "--quick-gen-key", "Throwaway B <b@example.invalid>", "ed25519", "sign", "never")
        primary_b = fingerprints(cls.home, "b@example.invalid")[0]
        gpg(cls.home, "--quick-add-key", primary_b, "ed25519", "sign", "never")
        cls.primary_b, cls.subkey_b = fingerprints(cls.home, "b@example.invalid")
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

    def verify(self, primary, key_file, signature=None, *options):
        return self.script("verify", str(self.release), str(signature or self.signature), primary,
                           "--key-file", str(key_file), *options)

    def script(self, *arguments):
        return subprocess.run(["python3", "-I", str(SCRIPT), *arguments], capture_output=True, text=True)

    def test_verify_passes_whenTheSubkeyOfTheNamedPrimaryKeySigned(self):
        self.sign(self.subkey_a)

        answer = self.verify(self.primary_a, self.key_a)

        self.assertEqual(0, answer.returncode, answer.stderr)
        self.assertIn(self.subkey_a, answer.stdout)
        self.assertIn(self.primary_a, answer.stdout)

    def test_verify_passes_whenTheNamedSigningSubkeySigned(self):
        self.sign(self.subkey_a)

        answer = self.verify(self.primary_a, self.key_a, None, "--subkey", self.subkey_a)

        self.assertEqual(0, answer.returncode, answer.stderr)
        self.assertIn(self.subkey_a, answer.stdout)

    def test_verify_fails_whenAnotherSubkeyOfTheSameKeySigned_andTheSigningSubkeyIsNamed(self):
        self.sign(self.other_subkey_a)

        answer = self.verify(self.primary_a, self.key_a, None, "--subkey", self.subkey_a)

        self.assertEqual(1, answer.returncode, answer.stdout)
        self.assertIn(self.other_subkey_a, answer.stderr)
        self.assertIn(self.subkey_a, answer.stderr)

    def test_verify_fails_whenThePrimaryKeyItselfSigned_andItsOwnSigningSubkeyIsNamed(self):
        self.sign(self.primary_b)

        answer = self.verify(self.primary_b, self.key_b, None, "--subkey", self.subkey_b)

        self.assertEqual(1, answer.returncode, answer.stdout)
        self.assertIn(self.primary_b, answer.stderr)
        self.assertIn(self.subkey_b, answer.stderr)

    def test_verify_fails_whenTheSignatureFileAlsoHoldsASignatureByAnotherSubkey(self):
        gpg(self.home, "--armor", "--detach-sign", "--local-user", self.subkey_a + "!", "--local-user",
            self.other_subkey_a + "!", "--output", str(self.signature), str(self.release))

        answer = self.verify(self.primary_a, self.key_a, None, "--subkey", self.subkey_a)

        self.assertEqual(1, answer.returncode, answer.stdout)
        self.assertIn(self.other_subkey_a, answer.stderr)

    def test_verify_takesTheOptionsInEitherOrder(self):
        self.sign(self.subkey_a)

        answer = self.script("verify", str(self.release), str(self.signature), self.primary_a,
                             "--subkey", self.subkey_a, "--key-file", str(self.key_a))

        self.assertEqual(0, answer.returncode, answer.stderr)

    def test_verify_refusesAnUnknownOption_andTheKeyFileGivenTwice(self):
        self.sign(self.subkey_a)

        for options in (("--sub-key", self.subkey_a), ("--key-file", str(self.key_a))):
            with self.subTest(options=options):
                answer = self.verify(self.primary_a, self.key_a, None, *options)

                self.assertEqual(2, answer.returncode, answer.stdout)

    def test_verify_takesTheSigningSubkeyAsTheDocumentsShowIt_withSpacesAndInLowerCase(self):
        self.sign(self.subkey_a)
        shown = " ".join(re.findall("....", self.subkey_a.lower()))

        answer = self.verify(self.primary_a, self.key_a, None, "--subkey", shown)

        self.assertEqual(0, answer.returncode, answer.stderr)

    def test_verify_refusesASigningSubkeyThatIsNotFortyHexDigits_orGivenTwice(self):
        self.sign(self.subkey_a)

        for options in (("--subkey", self.subkey_a[:-1]), ("--subkey",),
                        ("--subkey", self.subkey_a, "--subkey", self.subkey_a)):
            with self.subTest(options=options):
                answer = self.verify(self.primary_a, self.key_a, None, *options)

                self.assertEqual(2, answer.returncode, answer.stdout)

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


class ReleaseSigningCommandTest(unittest.TestCase):
    """The key that signs when the release key holds two signing subkeys and its primary key is offline

    The release key's primary key may sign and certify and stays offline; the signing machine holds the secret subkeys
    and, for the primary key, only a stub (`sec#`). A second signing subkey, for plugin zips, joins the release subkey
    under the same primary key (#1093). gpg chooses the signing key itself unless the command names one with `!`, so
    these tests make that shape with throwaway keys: the subkeys on an "offline" home, then only the secret subkeys
    exported into the signing home, as the release key guide does. Ed25519 instead of the real key's RSA: which key
    gpg picks does not depend on the algorithm.

    The plugin subkey is made first but dated later than the release subkey (--faked-system-time), so the newest
    subkey is not also the last one in the key: a gpg that took the last subkey would fail the test without `!`.
    """

    @classmethod
    def setUpClass(cls):
        cls.directory = Path(tempfile.mkdtemp())
        offline = cls.directory / "offline"
        offline.mkdir(mode=0o700)
        print("ReleaseSigningCommandTest: " + gpg(offline, "--version").stdout.splitlines()[0], file=sys.stderr)
        now = int(time.time())
        gpg(offline, "--faked-system-time", str(now - 20 * DAY), "--quick-gen-key",
            "Throwaway release key <release@example.invalid>", "ed25519", "sign", "never")
        primary = fingerprints(offline, "release@example.invalid")[0]
        gpg(offline, "--faked-system-time", str(now - DAY), "--quick-add-key", primary, "ed25519", "sign", "never")
        gpg(offline, "--faked-system-time", str(now - 10 * DAY), "--quick-add-key", primary, "ed25519", "sign",
            "never")
        cls.primary, cls.plugin_subkey, cls.release_subkey = fingerprints(offline, "release@example.invalid")
        subkeys = gpg(offline, "--armor", "--export-secret-subkeys", cls.primary).stdout
        subprocess.run(["gpgconf", "--homedir", str(offline), "--kill", "all"], capture_output=True)
        cls.home = cls.directory / "signer"
        cls.home.mkdir(mode=0o700)
        subprocess.run(["gpg", "--homedir", str(cls.home), "--batch", "--pinentry-mode", "loopback", "--passphrase", "",
                        "--import"], input=subkeys, text=True, capture_output=True, check=True)
        cls.release = cls.directory / "release.jar"
        cls.release.write_bytes(os.urandom(4096))

    @classmethod
    def tearDownClass(cls):
        subprocess.run(["gpgconf", "--homedir", str(cls.home), "--kill", "all"], capture_output=True)
        shutil.rmtree(cls.directory, ignore_errors=True)

    def sign(self, local_user):
        """Signs the file with --local-user as given and returns gpg's answer"""
        signature = self.directory / "release.jar.asc"
        signature.unlink(missing_ok=True)
        answer = gpg(self.home, "--armor", "--detach-sign", "--local-user", local_user, "--output", str(signature),
                     str(self.release), check=False)
        return answer, signature

    def signer(self, local_user):
        """The fingerprint of the key that made the signature, as gpg --verify reports it"""
        answer, signature = self.sign(local_user)
        self.assertEqual(0, answer.returncode, answer.stderr)
        status = gpg(self.home, "--status-fd", "1", "--verify", str(signature), str(self.release)).stdout
        valid = [line.split() for line in status.splitlines() if line.startswith("[GNUPG:] VALIDSIG ")]
        self.assertEqual(1, len(valid), status)
        return valid[0][2]

    def test_theSigningHomeHoldsOnlyAStubOfAPrimaryKeyThatMaySignAndCertify(self):
        listing = gpg(self.home, "--with-colons", "--list-secret-keys", self.primary).stdout
        primary = [line.split(":") for line in listing.splitlines() if line.startswith("sec:")]

        self.assertEqual(1, len(primary), listing)
        self.assertEqual("#", primary[0][14], listing)
        self.assertIn("s", primary[0][11], listing)
        self.assertIn("c", primary[0][11], listing)

    def test_thePluginSubkeyIsTheNewerOneAndComesFirstInTheKey(self):
        listing = gpg(self.home, "--with-colons", "--list-keys", self.primary).stdout
        created = [int(line.split(":")[5]) for line in listing.splitlines() if line.startswith("sub:")]

        self.assertEqual(2, len(created), listing)
        self.assertGreater(created[0], created[1], listing)

    def test_theReleaseSubkeyWithAnExclamationMark_signsWithTheReleaseSubkey(self):
        self.assertEqual(self.release_subkey, self.signer(self.release_subkey + "!"))

    def test_thePrimaryKeyWithoutAnExclamationMark_signsWithTheNewestSigningSubkey(self):
        self.assertEqual(self.plugin_subkey, self.signer(self.primary))

    def test_thePrimaryKeyWithAnExclamationMark_isRefusedWhileThePrimaryKeyIsOffline(self):
        answer, signature = self.sign(self.primary + "!")

        self.assertNotEqual(0, answer.returncode, answer.stderr)
        self.assertIn("No secret key", answer.stderr)
        self.assertFalse(signature.exists() and signature.stat().st_size > 0)

    def tag(self, home):
        """Runs the command of the task tagRelease in a new repository whose configuration signs with SSH, as a
        maintainer's own may, and returns git's answer and the repository"""
        command = re.search(r"commandLine (.+?)\n}", TAGGING.read_text(encoding="utf-8"), re.S).group(1)
        words = [plain or quoted.replace("${project.version}", "1.0") or self.release_subkey + "!"
                 for plain, quoted, _ in re.findall(r"""'([^']*)'|"([^"]*)"|(releaseKey\.get\(\))""", command)]
        repository = Path(tempfile.mkdtemp(dir=self.directory))
        environment = {**os.environ, "LC_ALL": "C", "GNUPGHOME": str(home), "GIT_CONFIG_GLOBAL": os.devnull,
                       "GIT_CONFIG_NOSYSTEM": "1"}

        def git(*arguments):
            return subprocess.run(["git", "-C", str(repository), *arguments], capture_output=True, text=True,
                                  env=environment)
        for arguments in (["init", "--quiet"], ["config", "user.name", "Throwaway"],
                          ["config", "user.email", "release@example.invalid"], ["config", "gpg.format", "ssh"],
                          ["commit", "--quiet", "--allow-empty", "--no-gpg-sign", "--message", "released"]):
            self.assertEqual(0, git(*arguments).returncode, arguments)
        self.assertEqual("git", words[0])
        return git(*words[1:]), git

    def test_theTagOfARelease_isSignedWithTheReleaseSubkey(self):
        answer, git = self.tag(self.home)

        self.assertEqual(0, answer.returncode, answer.stderr)
        status = git("-c", "gpg.format=openpgp", "verify-tag", "--raw", "RELEASE-1.0").stderr
        self.assertIn("[GNUPG:] VALIDSIG " + self.release_subkey, status)

    def test_theTagOfARelease_isNotMade_whereTheReleaseSubkeyIsMissing(self):
        empty = self.directory / "empty"
        empty.mkdir(mode=0o700)
        answer, git = self.tag(empty)
        subprocess.run(["gpgconf", "--homedir", str(empty), "--kill", "all"], capture_output=True)

        self.assertNotEqual(0, answer.returncode, answer.stdout)
        self.assertEqual("", git("tag", "--list").stdout)


if __name__ == "__main__":
    unittest.main(verbosity=2)
