#!/usr/bin/env python3
"""Tests for fetch-release-jar.sh, which takes a published release's installer and its application jar into a cache.

Nothing here reaches the network: a curl of the test's own stands first on PATH and serves the files of a release
directory the test writes, and records every address it is asked for. The installer is built with zipfile and zlib the
way scripts/installer_pack_test.py builds one, so the real installer-pack.py takes the application jar out of it.

The installer is kept beside the jar: the release smoke installs the very file users downloaded (#1004).

Run: python3 scripts/fetch_release_jar_test.py
"""

import hashlib
import os
import subprocess
import tempfile
import unittest
import zipfile
import zlib
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "fetch-release-jar.sh"
APPLICATION_CLASS = "io/github/astrapi69/mystic/crypt/StartMysticCryptApplication.class"
VERSION = "9.9"
INSTALLER = f"mystic-crypt-ui-{VERSION}-installer.jar"
JAR = f"mystic-crypt-ui-{VERSION}-app.jar"

STUB_CURL = """#!/usr/bin/env bash
# serves the file the address names out of $STUB_RELEASE, the way curl -fsSL -o <file> <address> would
set -euo pipefail
out=""
url=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    -o) out="$2"; shift 2 ;;
    --retry) shift 2 ;;
    -*) shift ;;
    *) url="$1"; shift ;;
  esac
done
printf '%s\\n' "$url" >> "$STUB_CALLS"
source="$STUB_RELEASE/${url##*/}"
[ -f "$source" ] || exit 22
cp "$source" "$out"
"""


def application_jar():
    """A jar that holds the start class and names the version, the stream installer-pack.py looks for"""
    path = Path(tempfile.mkstemp(suffix=".jar")[1])
    try:
        with zipfile.ZipFile(path, "w") as archive:
            archive.writestr(APPLICATION_CLASS, "class")
            archive.writestr("META-INF/MANIFEST.MF", f"Manifest-Version: 1.0\nImplementation-Version: {VERSION}\n")
        return path.read_bytes()
    finally:
        path.unlink()


class FetchCase(unittest.TestCase):
    """A release directory, a cache and a curl of the test's own, all in a temporary directory per test"""

    def setUp(self):
        self._directory = tempfile.TemporaryDirectory()
        self.addCleanup(self._directory.cleanup)
        root = Path(self._directory.name)
        self.release = root / "release"
        self.cache = root / "cache"
        self.unverified_cache = root / "unverified"
        self.calls = root / "calls.txt"
        bin_directory = root / "bin"
        for directory in (self.release, bin_directory):
            directory.mkdir()
        curl = bin_directory / "curl"
        curl.write_text(STUB_CURL, encoding="utf-8")
        curl.chmod(0o755)
        self.calls.write_text("", encoding="utf-8")
        self.environment = dict(os.environ,
                                PATH=f"{bin_directory}{os.pathsep}{os.environ['PATH']}",
                                STUB_RELEASE=str(self.release),
                                STUB_CALLS=str(self.calls),
                                MYSTIC_CRYPT_UI_RELEASE_JARS=str(self.cache),
                                MYSTIC_CRYPT_UI_RELEASE_JARS_UNVERIFIED=str(self.unverified_cache))
        self.installer_bytes = self.publish_installer()

    def publish_installer(self, checksum=None):
        """Writes the release's installer and, unless told otherwise, the checksum file published beside it"""
        path = self.release / INSTALLER
        with zipfile.ZipFile(path, "w") as archive:
            archive.writestr("resources/packs/pack-executables", zlib.compress(application_jar()))
            archive.writestr("resources/packs/pack-plugins", b"")
        content = path.read_bytes()
        digest = checksum or hashlib.sha256(content).hexdigest()
        (self.release / f"{INSTALLER}.sha256").write_text(f"{digest}  {INSTALLER}\n", encoding="utf-8")
        return content

    def fetch(self, *options):
        return subprocess.run(["bash", str(SCRIPT), VERSION, *options], capture_output=True, text=True,
                              env=self.environment, timeout=60)

    def addresses_asked_for(self):
        return [line for line in self.calls.read_text(encoding="utf-8").splitlines() if line]


class TestTheChecksumMatches(FetchCase):

    def test_fetch_cachesTheJarAndKeepsTheInstallerAsPublished_whenTheChecksumMatches(self):
        run = self.fetch()

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertTrue((self.cache / VERSION / JAR).is_file())
        self.assertEqual(self.installer_bytes, (self.cache / VERSION / INSTALLER).read_bytes())

    def test_fetch_asksForNothing_whenTheJarAndTheInstallerAreCached(self):
        self.fetch()
        self.calls.write_text("", encoding="utf-8")

        run = self.fetch()

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual([], self.addresses_asked_for())

    def test_fetch_takesTheInstallerAndLeavesTheJar_whenOnlyTheJarIsCached(self):
        jar = self.cache / VERSION / JAR
        jar.parent.mkdir(parents=True)
        jar.write_bytes(b"a jar cached before the installer was kept")

        run = self.fetch()

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(self.installer_bytes, (self.cache / VERSION / INSTALLER).read_bytes())
        self.assertEqual(b"a jar cached before the installer was kept", jar.read_bytes())


class TestTheChecksumDoesNotMatch(FetchCase):

    def test_fetch_cachesNeitherTheJarNorTheInstaller_whenTheChecksumDoesNotMatch(self):
        self.publish_installer(checksum="0" * 64)

        run = self.fetch()

        self.assertNotEqual(0, run.returncode)
        self.assertIn("does not match the checksum", run.stderr)
        self.assertFalse((self.cache / VERSION / JAR).exists())
        self.assertFalse((self.cache / VERSION / INSTALLER).exists())


class TestWithTheSignature(FetchCase):
    """--with-signature keeps the .asc published beside the installer (#1427)"""

    SIGNATURE = f"{INSTALLER}.asc"

    def publish_signature(self):
        (self.release / self.SIGNATURE).write_text("the signature as published", encoding="utf-8")

    def test_fetch_keepsTheSignatureBesideTheInstaller_whenAskedFor(self):
        self.publish_signature()

        run = self.fetch("--with-signature")

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual("the signature as published",
                         (self.cache / VERSION / self.SIGNATURE).read_text(encoding="utf-8"))
        self.assertEqual(self.installer_bytes, (self.cache / VERSION / INSTALLER).read_bytes())

    def test_fetch_asksForTheSignatureAlone_whenTheRestIsCached(self):
        self.publish_signature()
        self.fetch()
        self.calls.write_text("", encoding="utf-8")

        run = self.fetch("--with-signature")

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual([self.SIGNATURE], [address.rsplit("/", 1)[1] for address in self.addresses_asked_for()])
        self.assertTrue((self.cache / VERSION / self.SIGNATURE).is_file())

    def test_fetch_asksForNothing_whenTheSignatureIsCachedToo(self):
        self.publish_signature()
        self.fetch("--with-signature")
        self.calls.write_text("", encoding="utf-8")

        run = self.fetch("--with-signature")

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual([], self.addresses_asked_for())

    def test_fetch_fails_whenTheReleasePublishesNoSignature(self):
        run = self.fetch("--with-signature")

        self.assertNotEqual(0, run.returncode)
        self.assertIn(self.SIGNATURE, run.stderr)
        self.assertFalse((self.cache / VERSION / self.SIGNATURE).exists())

    def test_fetch_asksForNoSignature_whenNotAskedFor(self):
        self.publish_signature()

        run = self.fetch()

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertFalse((self.cache / VERSION / self.SIGNATURE).exists())

    def test_fetch_keepsNoSignature_whenTheChecksumDoesNotMatch(self):
        self.publish_signature()
        self.publish_installer(checksum="0" * 64)

        run = self.fetch("--with-signature")

        self.assertNotEqual(0, run.returncode)
        self.assertFalse((self.cache / VERSION / self.SIGNATURE).exists())


class TestWithoutAPublishedChecksum(FetchCase):

    def test_fetch_keepsTheInstallerInTheUnverifiedCacheOnly_whenNoChecksumIsPublished(self):
        (self.release / f"{INSTALLER}.sha256").unlink()

        run = self.fetch("--without-published-checksum")

        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(self.installer_bytes, (self.unverified_cache / VERSION / INSTALLER).read_bytes())
        self.assertTrue((self.unverified_cache / VERSION / JAR).is_file())
        self.assertFalse((self.cache / VERSION).exists())


if __name__ == "__main__":
    unittest.main()
