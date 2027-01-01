#!/usr/bin/env python3
"""Tests for run-isolated.sh in a throwaway checkout whose java is a stub, so nothing is signed or started.

The stub writes the arguments of every call to a file.

Run: python3 scripts/run_isolated_test.py
"""

import os
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "run-isolated.sh"

STUB_JAVA = """#!/bin/sh
printf '%s\\n' "$*" >> "$STUB_LOG"
"""


class RunIsolatedTest(unittest.TestCase):

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.checkout = self.root / "checkout"
        self.log = self.root / "java.log"
        java = self.root / "jdk/bin/java"
        java.parent.mkdir(parents=True)
        java.write_text(STUB_JAVA)
        java.chmod(0o755)
        self.write("gradle.properties", "projectName=x\nprojectVersion=9.9-SNAPSHOT\n")
        self.write("plugins/some-plugin/build/plugin-dist/some-plugin-1.0.0.zip", "zip")

    def write(self, name, text):
        file = self.checkout / name
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text)

    def start(self):
        home = self.root / "home"
        home.mkdir(exist_ok=True)
        return subprocess.run(["bash", str(SCRIPT), str(self.root / "profile")], cwd=self.checkout,
                              env={**os.environ, "HOME": str(home), "JAVA_HOME": str(self.root / "jdk"),
                                   "STUB_LOG": str(self.log)},
                              capture_output=True, text=True)

    def calls(self):
        return self.log.read_text().splitlines() if self.log.exists() else []

    def test_the_jar_of_this_version_is_started(self):
        self.write("build/libs/mystic-crypt-ui-9.9-SNAPSHOT-all.jar", "jar")
        run = self.start()
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(2, len(self.calls()), self.calls())
        self.assertTrue(self.calls()[1].endswith("-jar build/libs/mystic-crypt-ui-9.9-SNAPSHOT-all.jar"),
                        self.calls()[1])

    def test_a_jar_of_an_earlier_version_is_never_started(self):
        self.write("build/libs/mystic-crypt-ui-9.8-SNAPSHOT-all.jar", "jar")
        run = self.start()
        self.assertEqual(1, run.returncode)
        self.assertIn("mystic-crypt-ui-9.9-SNAPSHOT-all.jar", run.stderr)
        self.assertIn("make run", run.stderr)
        self.assertEqual([], self.calls())

    def test_the_jar_of_this_version_is_started_beside_others(self):
        for version in ("9.8-SNAPSHOT", "9.9-SNAPSHOT", "9.10-SNAPSHOT", "1.0"):
            self.write(f"build/libs/mystic-crypt-ui-{version}-all.jar", "jar")
        run = self.start()
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertTrue(self.calls()[1].endswith("-jar build/libs/mystic-crypt-ui-9.9-SNAPSHOT-all.jar"),
                        self.calls()[1])

    def test_a_checkout_that_was_never_built_is_refused(self):
        run = self.start()
        self.assertEqual(1, run.returncode)
        self.assertIn("make run", run.stderr)
        self.assertEqual([], self.calls())


if __name__ == "__main__":
    unittest.main()
