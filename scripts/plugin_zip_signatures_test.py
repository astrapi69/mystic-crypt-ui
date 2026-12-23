#!/usr/bin/env python3
"""Tests for plugin-zip-signatures.py, which signs the shipped plugin zips with the plugin signing subkey and checks
that each one carries a good signature by exactly that subkey before the installer packs it (#1093).

Every key here is a throwaway key made at runtime in a temporary GnuPG home, without a passphrase: a primary key that only
certifies, with a plugin signing subkey and a release signing subkey, the shape of the real release key. The release
subkey is the newer one and the last in the key, the shape once a new release subkey replaces an expired one: given a
subkey's fingerprint without `!`, gpg signs with the key's newest signing subkey, so here only the `!` makes the plugin
subkey sign, and a sign command without it fails these tests. The pinned
fingerprints are read from a pins file of the test's own (`--pins`), never from a real key, and the public key is given
as a file, so no test reaches a key server or any real GnuPG home. One test reads the repository's own pins and finds the
published plugin subkey there; it signs nothing.

Run: python3 scripts/plugin_zip_signatures_test.py
"""

import os
import re
import shutil
import subprocess
import tempfile
import time
import unittest
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent
SCRIPT = SCRIPTS / "plugin-zip-signatures.py"
MAKEFILE = SCRIPTS.parent / "Makefile"
PLACEHOLDER = "0" * 40
# the plugin signing subkey of the release key, made 2026-12-23 and published on keys.openpgp.org; written out here
# rather than read from verify-installer.sh, so that a change of the pin there fails this test until it is changed too
PUBLISHED_PLUGIN_SUBKEY = "1FE473B1B777570A73CA8C3722E9BA0CD1F35C4D"
DAY = 24 * 60 * 60
INSTALL_XML = "<installation>\n{entries}</installation>\n"


def gpg(home, *arguments):
    """Runs gpg in the given home, without a terminal, without a passphrase and with its messages in English"""
    return subprocess.run(
        ["gpg", "--homedir", str(home), "--batch", "--no-tty", "--pinentry-mode", "loopback", "--passphrase", "",
         *arguments], capture_output=True, text=True, check=True, env={**os.environ, "LC_ALL": "C"})


def fingerprints(home, user_id):
    """The fingerprints of the key with the given user id, the primary key's first"""
    listing = gpg(home, "--with-colons", "--fingerprint", "--fingerprint", "--list-keys", user_id).stdout
    return [line.split(":")[9] for line in listing.splitlines() if line.startswith("fpr:")]


class PluginZipSignaturesTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        cls.directory = Path(tempfile.mkdtemp())
        cls.home = cls.directory / "signer"
        cls.home.mkdir(mode=0o700)
        now = int(time.time())
        gpg(cls.home, "--faked-system-time", str(now - 20 * DAY), "--quick-gen-key",
            "Throwaway <throwaway@example.invalid>", "ed25519", "cert", "never")
        primary = fingerprints(cls.home, "throwaway@example.invalid")[0]
        gpg(cls.home, "--faked-system-time", str(now - 10 * DAY), "--quick-add-key", primary, "ed25519", "sign",
            "never")
        gpg(cls.home, "--faked-system-time", str(now - DAY), "--quick-add-key", primary, "ed25519", "sign", "never")
        cls.primary, cls.plugin_subkey, cls.release_subkey = fingerprints(cls.home, "throwaway@example.invalid")
        cls.key_file = cls.directory / "key.asc"
        cls.key_file.write_text(gpg(cls.home, "--armor", "--export", cls.primary).stdout)
        cls.pins = cls.directory / "pins.sh"
        cls.pins.write_text(f'release_key="{cls.primary}"\nplugin_subkey="{cls.plugin_subkey}"\n')
        cls.placeholder_pins = cls.directory / "placeholder-pins.sh"
        cls.placeholder_pins.write_text(f'release_key="{cls.primary}"\nplugin_subkey="{PLACEHOLDER}"\n')
        cls.install_xml = cls.directory / "install.xml"
        cls.install_xml.write_text(INSTALL_XML.format(entries=cls.entries("a", "b", "c")))

    @staticmethod
    def entries(*names):
        return "".join(f'<singlefile src="../plugins/{name}-plugin/build/plugin-dist/{name}-plugin-1.0.0.zip" '
                       f'target="x" />\n<singlefile src="../plugins/{name}-plugin/build/plugin-dist/'
                       f'{name}-plugin-1.0.0.zip.asc" target="x.asc" />\n' for name in names)

    @classmethod
    def tearDownClass(cls):
        subprocess.run(["gpgconf", "--homedir", str(cls.home), "--kill", "all"], capture_output=True)
        shutil.rmtree(cls.directory, ignore_errors=True)

    def setUp(self):
        self.work = Path(tempfile.mkdtemp(dir=self.directory))
        self.zips = []
        for name in ("a-plugin-1.0.0.zip", "b-plugin-1.0.0.zip", "c-plugin-1.0.0.zip"):
            zipped = self.work / name
            zipped.write_bytes(os.urandom(2048))
            self.zips.append(zipped)

    def script(self, *arguments):
        return subprocess.run(["python3", "-I", str(SCRIPT), *arguments], capture_output=True, text=True,
                              env={**os.environ, "GNUPGHOME": str(self.home)})

    def sign(self, *zips, pins=None):
        return self.script("sign", "--pins", str(pins or self.pins), "--install-xml", str(self.install_xml),
                           *map(str, zips or self.zips))

    def check(self, *zips, pins=None):
        return self.script("check", "--pins", str(pins or self.pins), "--key-file", str(self.key_file),
                           "--install-xml", str(self.install_xml), *map(str, zips or self.zips))

    def sign_by(self, zipped, key):
        gpg(self.home, "--yes", "--armor", "--detach-sign", "--local-user", key + "!", "--output", str(zipped) + ".asc",
            str(zipped))

    def verified_by(self, zipped, subkey):
        return subprocess.run(
            ["python3", "-I", str(SCRIPTS / "release-signature.py"), "verify", str(zipped), str(zipped) + ".asc",
             self.primary, "--key-file", str(self.key_file), "--subkey", subkey], capture_output=True, text=True)

    def test_sign_writesASignatureBesideEveryZip_madeByExactlyThePluginSubkey(self):
        run = self.sign()

        self.assertEqual(0, run.returncode, run.stderr)
        for zipped in self.zips:
            self.assertEqual(0, self.verified_by(zipped, self.plugin_subkey).returncode, zipped.name)
            self.assertNotEqual(0, self.verified_by(zipped, self.release_subkey).returncode,
                                f"{zipped.name} must not verify as the release subkey's")

    def test_theReleaseSubkeyIsTheNewerOneAndTheLastInTheKey(self):
        listing = gpg(self.home, "--with-colons", "--list-keys", self.primary).stdout
        created = [int(line.split(":")[5]) for line in listing.splitlines() if line.startswith("sub:")]

        self.assertEqual(2, len(created), listing)
        self.assertGreater(created[1], created[0], listing)
        self.assertEqual([self.primary, self.plugin_subkey, self.release_subkey],
                         fingerprints(self.home, "throwaway@example.invalid"))

    def test_thePluginSubkeyWithoutAnExclamationMark_wouldSignWithTheNewerReleaseSubkey(self):
        zipped = self.zips[0]
        gpg(self.home, "--yes", "--armor", "--detach-sign", "--local-user", self.plugin_subkey, "--output",
            str(zipped) + ".asc", str(zipped))

        self.assertEqual(0, self.verified_by(zipped, self.release_subkey).returncode, zipped.name)
        self.assertNotEqual(0, self.verified_by(zipped, self.plugin_subkey).returncode, zipped.name)

    def test_sign_isRefused_whileThePluginSubkeyIsThePlaceholder_andWritesNothing(self):
        run = self.sign(pins=self.placeholder_pins)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("plugin signing subkey is not set", run.stderr)
        self.assertEqual([], [path for path in self.work.iterdir() if path.name.endswith(".asc")])

    def test_sign_isRefused_forAZipThatDoesNotExist(self):
        self.install_xml.write_text(INSTALL_XML.format(entries=self.entries("missing")))
        try:
            run = self.sign(self.work / "missing-plugin-1.0.0.zip")
        finally:
            self.install_xml.write_text(INSTALL_XML.format(entries=self.entries("a", "b", "c")))

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("missing-plugin-1.0.0.zip", run.stderr)

    def test_sign_isRefused_whenInstallXmlNamesAZipTheCallDoesNotList(self):
        self.install_xml.write_text(INSTALL_XML.format(entries=self.entries("a", "b", "c", "d-SNAPSHOT")))
        try:
            run = self.sign()
        finally:
            self.install_xml.write_text(INSTALL_XML.format(entries=self.entries("a", "b", "c")))

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("install.xml names 4 plugin zips", run.stderr)
        self.assertEqual([], [path for path in self.work.iterdir() if path.name.endswith(".asc")])

    def test_check_isRefused_whenInstallXmlNamesAZipTheCallDoesNotList(self):
        self.sign()
        self.install_xml.write_text(INSTALL_XML.format(entries=self.entries("a", "b", "c", "d-SNAPSHOT")))
        try:
            run = self.check()
        finally:
            self.install_xml.write_text(INSTALL_XML.format(entries=self.entries("a", "b", "c")))

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("install.xml names 4 plugin zips", run.stderr)

    def with_a_zip_in_another_element(self):
        self.install_xml.write_text(INSTALL_XML.format(
            entries=self.entries("a", "b", "c")
            + '<file src="../plugins/d-plugin/build/plugin-dist/d-plugin-1.0.0.zip" />\n'))

    def restore_install_xml(self):
        self.install_xml.write_text(INSTALL_XML.format(entries=self.entries("a", "b", "c")))

    def test_sign_isRefused_whenAZipIsNamedInAnElementOtherThanSinglefile(self):
        self.with_a_zip_in_another_element()
        try:
            run = self.sign()
        finally:
            self.restore_install_xml()

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("install.xml names 4 plugin zips", run.stderr)

    def test_check_isRefused_whenAZipIsNamedInAnElementOtherThanSinglefile(self):
        self.sign()
        self.with_a_zip_in_another_element()
        try:
            run = self.check()
        finally:
            self.restore_install_xml()

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("install.xml names 4 plugin zips", run.stderr)

    def test_pins_nameThePublishedPluginSubkey_inTheRepositorysOwnScript(self):
        run = self.script("pins")

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(f"the plugin signing subkey is {PUBLISHED_PLUGIN_SUBKEY}\n", run.stdout)

    def test_check_passes_whenEveryZipCarriesAGoodSignatureByThePluginSubkey(self):
        self.sign()

        run = self.check()

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertIn("3 plugin zips", run.stdout)

    def test_check_isRefused_whenASignatureFileIsMissing(self):
        self.sign()
        (Path(str(self.zips[1]) + ".asc")).unlink()

        run = self.check()

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("b-plugin-1.0.0.zip", run.stderr)
        self.assertIn("no signature", run.stderr)

    def test_check_isRefused_whenTheSignatureIsByAnotherSubkeyOfTheSameKey(self):
        self.sign()
        self.sign_by(self.zips[2], self.release_subkey)

        run = self.check()

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("c-plugin-1.0.0.zip", run.stderr)

    def test_check_isRefused_whenTheZipChangedAfterItWasSigned(self):
        self.sign()
        self.zips[0].write_bytes(self.zips[0].read_bytes() + b"x")

        run = self.check()

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("a-plugin-1.0.0.zip", run.stderr)

    def test_check_isRefused_whileThePluginSubkeyIsThePlaceholder(self):
        self.sign()

        run = self.check(pins=self.placeholder_pins)

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("plugin signing subkey is not set", run.stderr)

    def test_check_namesEveryFailure_notOnlyTheFirst(self):
        self.sign()
        Path(str(self.zips[0]) + ".asc").unlink()
        Path(str(self.zips[2]) + ".asc").unlink()

        run = self.check()

        self.assertEqual(1, run.returncode, run.stderr)
        self.assertIn("a-plugin-1.0.0.zip", run.stderr)
        self.assertIn("c-plugin-1.0.0.zip", run.stderr)


class InstallerTargetsTest(unittest.TestCase):
    """The installer targets pack the zips that were signed, and do not build them again (#1093)"""

    @staticmethod
    def prerequisites(target):
        text = MAKEFILE.read_text()
        match = re.search(rf"^{re.escape(target)}:([^#\n]*)", text, re.MULTILINE)
        assert match, f"the Makefile has no target {target}"
        return match.group(1).split()

    def test_izpackInstaller_checksTheSignaturesAndDoesNotBuildThePluginsAgain(self):
        prerequisites = self.prerequisites("izpack-installer")

        self.assertIn("check-plugin-zip-signatures", prerequisites)
        self.assertNotIn("plugins", prerequisites)

    def test_izpackInstallerSigned_checksTheSignaturesAndDoesNotBuildThePluginsAgain(self):
        prerequisites = self.prerequisites("izpack-installer-signed")

        self.assertIn("check-plugin-zip-signatures", prerequisites)
        self.assertNotIn("plugins", prerequisites)

    def test_signPluginZips_refusesThePlaceholderBeforeItBuildsAnything(self):
        prerequisites = self.prerequisites("sign-plugin-zips")

        self.assertIn("plugin-subkey-set", prerequisites)
        self.assertIn("plugins", prerequisites)
        self.assertLess(prerequisites.index("plugin-subkey-set"), prerequisites.index("plugins"))


if __name__ == "__main__":
    unittest.main()
