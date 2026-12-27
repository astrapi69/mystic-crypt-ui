#!/usr/bin/env python3
"""Tests for compare-release.py, which compares what a published installer packs with a rebuild of its tag (#920).

Every installer and every tree here is built in a temporary directory with zipfile and zlib: the packs hold zlib
streams one after another, as the real ones do, and the application jar in the installer carries what jarsigner adds
to it. The exit codes and the output are read from a subprocess run with python3 -I.

Run: python3 scripts/compare_release_test.py
"""

import io
import subprocess
import sys
import tempfile
import unittest
import warnings
import zipfile
import zlib
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "compare-release.py"
APPLICATION_CLASS = "io/github/astrapi69/mystic/crypt/StartMysticCryptApplication.class"
MANIFEST = "META-INF/MANIFEST.MF"
MAIN_SECTION = "Manifest-Version: 1.0\r\nImplementation-Version: 9.9\r\n\r\n"
DIGESTS = f"Name: {APPLICATION_CLASS}\r\nSHA-256-Digest: YWJj\r\n\r\n"
SIGNATURE = b"-----BEGIN PGP SIGNATURE-----\nabc\n-----END PGP SIGNATURE-----\n"


def zip_of(entries):
    """A zip archive of the given name and content pairs, two of one name included"""
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w") as archive, warnings.catch_warnings():
        warnings.simplefilter("ignore", UserWarning)
        for name, content in entries:
            archive.writestr(name, content)
    return buffer.getvalue()


def rebuilt_jar(*more, main_section=MAIN_SECTION):
    return zip_of([(MANIFEST, main_section), (APPLICATION_CLASS, "class"), ("ui/messages.properties", "a=b"), *more])


def released_jar(*more, manifest=MAIN_SECTION + DIGESTS, application_class="class"):
    """The same jar as jarsigner leaves it: digests in the manifest, the signature files in front"""
    return zip_of([(MANIFEST, manifest), ("META-INF/RELEASE.SF", "digests"), ("META-INF/RELEASE.RSA", "signature"),
                   (APPLICATION_CLASS, application_class), ("ui/messages.properties", "a=b"), *more])


def plugin_zip(name, content="class"):
    return zip_of([("plugin.properties", f"plugin.id={name}\n"), ("Plugin.class", content)])


def streams(*files):
    return b"".join(zlib.compress(file) for file in files)


class CompareReleaseTest(unittest.TestCase):

    def setUp(self):
        self._directory = tempfile.TemporaryDirectory()
        self.addCleanup(self._directory.cleanup)
        self.directory = Path(self._directory.name)
        self.tree = self.directory / "tree"
        self.write("LICENSE", b"the licence")
        self.write("build/libs/mystic-crypt-ui-9.9-all.jar", rebuilt_jar())
        for plugin in ("checksum-plugin", "wifi-qr-plugin"):
            self.write(f"plugins/{plugin}/build/plugin-dist/{plugin}-1.0.0.zip", plugin_zip(plugin))

    def write(self, name, content):
        path = self.tree / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(content)

    def compared(self, jar=None, executables=None, plugins=None):
        """Runs the script on an installer with the given packs; what is not given is what the tree would give"""
        installer = self.directory / "installer.jar"
        if executables is None:
            executables = streams(b"the licence", jar or released_jar())
        if plugins is None:
            plugins = streams(plugin_zip("checksum-plugin"), plugin_zip("wifi-qr-plugin"))
        with zipfile.ZipFile(installer, "w") as archive:
            archive.writestr("resources/packs/pack-executables", executables)
            archive.writestr("resources/packs/pack-plugins", plugins)
        return subprocess.run([sys.executable, "-I", str(SCRIPT), str(installer), str(self.tree)],
                              capture_output=True, text=True, timeout=60)

    def assert_differs(self, run, *named):
        self.assertEqual(1, run.returncode, run.stdout + run.stderr)
        for text in named:
            self.assertIn(text, run.stdout + run.stderr)

    def test_compare_passes_andSaysHowMuchItCompared_whenOnlyTheSignatureIsAdded(self):
        run = self.compared()

        self.assertEqual(0, run.returncode, run.stdout + run.stderr)
        self.assertIn("ok application jar 9.9: 3 entries, the signature aside", run.stdout)
        self.assertIn("ok plugin zip checksum-plugin: byte for byte", run.stdout)
        self.assertIn("ok other packed files: 1 of 1 in the tree", run.stdout)
        self.assertIn("the installer of 9.9 packs what the tree builds: the application jar, 2 plugin zips and 1 other "
                      "file", run.stdout)

    def test_compare_fails_andNamesTheEntry_whenTheApplicationJarDiffers(self):
        cases = {
            "another class": (released_jar(application_class="another"), APPLICATION_CLASS),
            "an entry only the release has": (released_jar(("Added.class", "x")), "Added.class"),
            "an entry of one name twice": (released_jar(("ui/messages.properties", "a=c")), "ui/messages.properties"),
            "another main section": (released_jar(manifest=MAIN_SECTION.replace("\r\n\r\n", "\r\nClass-Path: x.jar"
                                                                                            "\r\n\r\n") + DIGESTS),
                                     MANIFEST),
            "a manifest section that is no digest": (released_jar(manifest=MAIN_SECTION + "Name: a\r\nSealed: true"
                                                                                          "\r\n\r\n"), MANIFEST),
            "a digest section with more in it": (released_jar(manifest=MAIN_SECTION + "Name: a\r\nSealed: true\r\n"
                                                                                      "SHA-256-Digest: YWJj\r\n\r\n"),
                                                 MANIFEST),
        }
        for name, (jar, entry) in cases.items():
            with self.subTest(name):
                self.assert_differs(self.compared(jar=jar), "FAILED application jar 9.9", entry)

    def test_compare_fails_whenTheReleaseLacksAnEntryOfTheRebuild(self):
        self.write("build/libs/mystic-crypt-ui-9.9-all.jar", rebuilt_jar(("Missing.class", "x")))

        self.assert_differs(self.compared(), "FAILED application jar 9.9", "Missing.class")

    def test_compare_fails_andNamesThePlugin_whenItsZipDiffers(self):
        plugins = streams(plugin_zip("checksum-plugin", "another"), plugin_zip("wifi-qr-plugin"))

        run = self.compared(plugins=plugins)

        self.assert_differs(run, "FAILED plugin zip checksum-plugin")
        self.assertIn("ok plugin zip wifi-qr-plugin", run.stdout)

    def test_compare_fails_whenThePluginWasNotRebuilt(self):
        plugins = streams(plugin_zip("checksum-plugin"), plugin_zip("another-plugin"))

        self.assert_differs(self.compared(plugins=plugins), "FAILED plugin zip another-plugin", "not in the tree")

    def test_compare_fails_andNamesThePlugin_whenTheTreeHoldsTwoZipsOfIt(self):
        self.write("plugins/checksum-plugin/build/plugin-dist/checksum-plugin-0.9.0.zip",
                   plugin_zip("checksum-plugin", "of an earlier build"))

        self.assert_differs(self.compared(), "two plugin zips", "checksum-plugin")

    def test_compare_passes_andNamesThePlugin_whenTheReleaseDoesNotShipIt(self):
        run = self.compared(plugins=streams(plugin_zip("checksum-plugin")))

        self.assertEqual(0, run.returncode, run.stdout + run.stderr)
        self.assertIn("built and not shipped: wifi-qr-plugin", run.stdout)

    def test_compare_passes_andCountsTheSignatures_whenEachPluginZipIsSigned(self):
        plugins = streams(plugin_zip("checksum-plugin"), SIGNATURE, plugin_zip("wifi-qr-plugin"), SIGNATURE)

        run = self.compared(plugins=plugins)

        self.assertEqual(0, run.returncode, run.stdout + run.stderr)
        self.assertIn("2 plugin signatures, which a rebuild cannot have", run.stdout)

    def test_compare_fails_andSaysWhereItIs_whenAPackedFileIsNotInTheTree(self):
        run = self.compared(executables=streams(b"another licence", released_jar()))

        self.assert_differs(run, "FAILED other packed files: 1 of 1 not in the tree", "pack-executables", "15 bytes")

    def test_compare_fails_whenAPackHoldsBytesThatAreNoStream(self):
        for name, executables in {"between two": streams(b"the licence") + b"\x00\x01" + streams(released_jar()),
                                  "at the end": streams(b"the licence", released_jar()) + b"\x00\x01"}.items():
            with self.subTest(name):
                self.assert_differs(self.compared(executables=executables), "pack-executables", "no packed file")

    def test_compare_fails_whenThereIsNothingToCompare(self):
        cases = {"no application jar": ({"executables": streams(b"the licence")}, "no application jar"),
                 "no plugin zip": ({"plugins": b""}, "no plugin zip")}
        for name, (packs, reason) in cases.items():
            with self.subTest(name):
                self.assert_differs(self.compared(**packs), reason)

    def test_compare_fails_andNamesTheFile_whenTheTreeHoldsNoApplicationJar(self):
        (self.tree / "build/libs/mystic-crypt-ui-9.9-all.jar").unlink()

        self.assert_differs(self.compared(), "mystic-crypt-ui-9.9-all.jar")


if __name__ == "__main__":
    unittest.main()
