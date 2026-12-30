#!/usr/bin/env python3
"""Tests for check-plugin-versions.py, the check of the release gate that a changed plugin has a higher version (#1614).

The installer is built in a temporary directory with zipfile and zlib, its pack holds zlib streams one after another as
a real one does, and the built plugin zips lie beside it. The script is run as the Makefile runs it, in a subprocess
with python3 -I, and its exit code, standard output and standard error are read.

Run: python3 scripts/check_plugin_versions_test.py
"""

import io
import subprocess
import sys
import tempfile
import unittest
import zipfile
import zlib
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "check-plugin-versions.py"


def plugin_zip(plugin, version, files=None, time=(2026, 1, 1, 0, 0, 0), compression=zipfile.ZIP_DEFLATED):
    buffer = io.BytesIO()
    entries = {"plugin.properties": f"plugin.id={plugin}\nplugin.version={version}\n",
               "classes/A.class": "a", **(files or {})}
    with zipfile.ZipFile(buffer, "w") as archive:
        for name, content in entries.items():
            entry = zipfile.ZipInfo(name, time)
            entry.compress_type = compression
            archive.writestr(entry, content)
    return buffer.getvalue()


class CheckPluginVersionsTest(unittest.TestCase):

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.directory = Path(directory.name)

    def installer(self, *zips):
        path = self.directory / "installer.jar"
        with zipfile.ZipFile(path, "w") as archive:
            archive.writestr("resources/packs/pack-plugins", b"".join(zlib.compress(content) for content in zips))
        return path

    def compare(self, published, built):
        paths = []
        for number, content in enumerate(built):
            path = self.directory / f"built-{number}.zip"
            path.write_bytes(content)
            paths.append(str(path))
        return self.run_script("compare", str(self.installer(*published)), "8.20", *paths)

    def run_script(self, *arguments, tags=""):
        return subprocess.run([sys.executable, "-I", str(SCRIPT), *arguments], input=tags, capture_output=True,
                              text=True, check=False)

    def assert_passes(self, answer, *lines):
        self.assertEqual(0, answer.returncode, answer.stdout + answer.stderr)
        self.assertEqual(list(lines), answer.stdout.splitlines())

    def assert_refuses(self, answer, *parts):
        self.assertEqual(1, answer.returncode, answer.stdout + answer.stderr)
        for part in parts:
            self.assertIn(part, answer.stdout + answer.stderr)

    def test_an_unchanged_plugin_keeps_its_version(self):
        answer = self.compare([plugin_zip("a-plugin", "1.0.0")], [plugin_zip("a-plugin", "1.0.0")])

        self.assert_passes(answer, "a-plugin 1.0.0: as in 8.20",
                           "1 plugins compared with 8.20, 0 of them changed without a higher version")

    def test_another_time_and_compression_are_no_change(self):
        answer = self.compare([plugin_zip("a-plugin", "1.0.0")],
                              [plugin_zip("a-plugin", "1.0.0", time=(2027, 5, 5, 5, 5, 4),
                                          compression=zipfile.ZIP_STORED)])

        self.assert_passes(answer, "a-plugin 1.0.0: as in 8.20",
                           "1 plugins compared with 8.20, 0 of them changed without a higher version")

    def test_a_changed_plugin_with_the_same_version_is_refused_and_its_entries_are_named(self):
        cases = {"changed": ({"classes/A.class": "b"}, "classes/A.class"),
                 "added": ({"lib/b.jar": "b"}, "lib/b.jar")}
        for name, (files, entry) in cases.items():
            with self.subTest(name):
                answer = self.compare([plugin_zip("a-plugin", "1.0.0")], [plugin_zip("a-plugin", "1.0.0", files)])

                self.assert_refuses(answer, "a-plugin 1.0.0: CHANGED since 8.20, which shipped 1.0.0",
                                    f"changed: {entry}\n", "1 of them changed without a higher version")

    def test_an_entry_that_is_gone_is_a_change(self):
        answer = self.compare([plugin_zip("a-plugin", "1.0.0", {"lib/b.jar": "b"})], [plugin_zip("a-plugin", "1.0.0")])

        self.assert_refuses(answer, "changed: lib/b.jar\n")

    def test_five_changed_entries_are_named_and_the_rest_counted(self):
        answer = self.compare([plugin_zip("a-plugin", "1.0.0")],
                              [plugin_zip("a-plugin", "1.0.0", {f"lib/{n}.jar": "x" for n in range(7)})])

        self.assert_refuses(answer, "lib/0.jar, lib/1.jar, lib/2.jar, lib/3.jar, lib/4.jar and 2 more")

    def test_a_higher_version_passes_and_numbers_are_compared_as_numbers(self):
        for published, built in (("1.0.0", "1.0.1"), ("1.9.0", "1.10.0"), ("1.9.9", "2.0.0")):
            with self.subTest(f"{published} -> {built}"):
                answer = self.compare([plugin_zip("a-plugin", published)], [plugin_zip("a-plugin", built)])

                self.assert_passes(answer, f"a-plugin {published} -> {built}: 1 entries changed",
                                   "1 plugins compared with 8.20, 0 of them changed without a higher version")

    def test_a_lower_version_is_refused(self):
        answer = self.compare([plugin_zip("a-plugin", "1.10.0")], [plugin_zip("a-plugin", "1.9.0")])

        self.assert_refuses(answer, "a-plugin 1.9.0: CHANGED since 8.20, which shipped 1.10.0")

    def test_a_new_plugin_and_one_no_longer_shipped_are_listed_and_pass(self):
        answer = self.compare([plugin_zip("a-plugin", "1.0.0"), plugin_zip("old-plugin", "1.2.0")],
                              [plugin_zip("a-plugin", "1.0.0"), plugin_zip("new-plugin", "1.0.0")])

        self.assert_passes(answer, "a-plugin 1.0.0: as in 8.20", "new-plugin 1.0.0: new, 8.20 did not ship it",
                           "old-plugin: no longer shipped, 8.20 shipped 1.2.0",
                           "1 plugins compared with 8.20, 0 of them changed without a higher version")

    def test_every_plugin_is_judged_before_the_check_fails(self):
        answer = self.compare([plugin_zip("a-plugin", "1.0.0"), plugin_zip("b-plugin", "1.0.0")],
                              [plugin_zip("a-plugin", "1.0.0", {"x": "x"}), plugin_zip("b-plugin", "1.0.0", {"y": "y"})])

        self.assert_refuses(answer, "a-plugin 1.0.0: CHANGED", "b-plugin 1.0.0: CHANGED",
                            "2 plugins compared with 8.20, 2 of them changed")

    def test_nothing_compared_is_a_failure(self):
        answer = self.compare([plugin_zip("a-plugin", "1.0.0")], [plugin_zip("b-plugin", "1.0.0")])

        self.assert_refuses(answer, "nothing was compared")

    def test_an_installer_that_cannot_be_read_or_packs_no_plugin_is_a_failure(self):
        built = self.directory / "built.zip"
        built.write_bytes(plugin_zip("a-plugin", "1.0.0"))
        damaged = self.directory / "damaged.jar"
        damaged.write_bytes(b"no installer")

        self.assert_refuses(self.run_script("compare", str(damaged), "8.20", str(built)), "cannot be read")
        self.assert_refuses(self.run_script("compare", str(self.installer(b"text")), "8.20", str(built)),
                            "no plugin zip")

    def test_a_built_zip_that_is_missing_damaged_or_twice_there_is_a_failure(self):
        installer = str(self.installer(plugin_zip("a-plugin", "1.0.0")))
        built = self.directory / "built.zip"
        built.write_bytes(plugin_zip("a-plugin", "1.0.0"))
        damaged = self.directory / "damaged.zip"
        damaged.write_bytes(b"no zip")

        self.assert_refuses(self.run_script("compare", installer, "8.20", str(self.directory / "missing.zip")),
                            "missing.zip cannot be read")
        self.assert_refuses(self.run_script("compare", installer, "8.20", str(damaged)), "damaged.zip cannot be read")
        self.assert_refuses(self.run_script("compare", installer, "8.20", str(built), str(built)),
                            "two of the built zips name the plugin.id a-plugin")

    def test_a_version_in_another_form_is_a_failure(self):
        for version in ("1.0", "1.0.0-SNAPSHOT", "01.0.0"):
            with self.subTest(version):
                answer = self.compare([plugin_zip("a-plugin", "1.0.0")], [plugin_zip("a-plugin", version)])

                self.assert_refuses(answer, f"has the version {version}, not MAJOR.MINOR.PATCH")

    def test_the_release_before_is_the_highest_one_below_the_version(self):
        tags = "RELEASE-8.9\nRELEASE-8.21\nRELEASE-8.20\nRELEASE-8.20.1\nRELEASE-0.0.0-probe\nv9.0\n"
        for version, expected in (("8.22-SNAPSHOT", "8.21"), ("8.21", "8.20.1"), ("8.20.2", "8.20.1"),
                                  ("8.20.1", "8.20"), ("8.20", "8.9")):
            with self.subTest(version):
                self.assert_passes(self.run_script("release-before", version, tags=tags), expected)

    def test_no_release_before_is_a_failure(self):
        for tags in ("", "RELEASE-8.21\n", "RELEASE-8.20\n"):
            with self.subTest(tags):
                self.assert_refuses(self.run_script("release-before", "8.20", tags=tags), "is a release below 8.20")

    def test_a_call_in_another_form_is_a_failure(self):
        for arguments in ((), ("compare",), ("compare", "installer.jar", "8.20"), ("release-before",),
                          ("release-before", "develop")):
            with self.subTest(arguments):
                self.assertEqual(1, self.run_script(*arguments).returncode)


if __name__ == "__main__":
    unittest.main()
