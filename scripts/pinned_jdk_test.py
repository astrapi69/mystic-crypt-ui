#!/usr/bin/env python3
"""Tests for the Makefile's guard that the release is packaged with the JDK .sdkmanrc names, and with no other.

The Makefile pins JAVA_HOME to where SDKMAN installs the JDK .sdkmanrc names and falls back to the shell's JAVA_HOME
where that directory does not exist, for CI runners, which get their JDK from setup-java. Packaging must not fall
back: the release text names the JDK the installer was built with. So `pinned-jdk` fails, with the command that
installs the JDK, unless it is there, and both packaging targets start with it.

Each test runs make in this repository with HOME set to an empty temporary directory, so the pinned path points into
it; a stub `bin/java` there stands for an installed JDK. Nothing is built.

Run: python3 scripts/pinned_jdk_test.py
"""

import os
import re
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
IDENTIFIER = re.search(r"^java=(\S+)$", (ROOT / ".sdkmanrc").read_text(encoding="utf-8"), re.M).group(1)
PACKAGING = ("izpack-installer", "izpack-installer-signed")
TARGET = re.compile(r"^([A-Za-z0-9][A-Za-z0-9_-]*):(?!=)(.*)$")
# make is started by make in CI and by this suite's callers: nothing of the outer run may reach the inner one
OUTER_RUN = ("GRADLE_SLOT", "GRADLE_SLOT_RUNNER", "GITHUB_ACTIONS", "MAKEFLAGS", "MFLAGS", "MAKELEVEL", "MAKEOVERRIDES",
             "MAKEFILES", "TARGET", "JAVA_HOME")


def make(arguments, home):
    env = {name: value for name, value in os.environ.items() if name not in OUTER_RUN}
    env.update(LC_ALL="C", HOME=str(home))
    return subprocess.run(["make", *arguments], cwd=ROOT, env=env, capture_output=True, text=True, check=False)


class PinnedJdkTest(unittest.TestCase):

    def setUp(self):
        self.home = Path(tempfile.mkdtemp())
        self.pinned = self.home / ".sdkman" / "candidates" / "java" / IDENTIFIER

    def install_stub(self):
        java = self.pinned / "bin" / "java"
        java.parent.mkdir(parents=True)
        java.write_text("#!/bin/sh\nexit 0\n", encoding="utf-8")
        java.chmod(0o755)

    def test_pinnedJdk_fails_andNamesTheInstallCommand_whenTheJdkOfSdkmanrcIsNotInstalled(self):
        answer = make(["pinned-jdk"], self.home)

        self.assertNotEqual(0, answer.returncode, answer.stdout)
        self.assertIn("not installed", answer.stderr)
        self.assertIn(str(self.pinned), answer.stderr)
        self.assertIn(f"sdk install java {IDENTIFIER}", answer.stderr)

    def test_pinnedJdk_passes_andNamesTheJdk_whenItIsInstalled(self):
        self.install_stub()

        answer = make(["pinned-jdk"], self.home)

        self.assertEqual(0, answer.returncode, answer.stderr)
        self.assertIn(str(self.pinned), answer.stdout)

    def test_pinnedJdk_fails_whenTheDirectoryIsThereButHoldsNoJava(self):
        self.pinned.mkdir(parents=True)

        answer = make(["pinned-jdk"], self.home)

        self.assertNotEqual(0, answer.returncode, answer.stdout)
        self.assertIn("not installed", answer.stderr)

    def test_everyPackagingTarget_startsWithPinnedJdk(self):
        database = make(["-pRrq"], self.home).stdout.splitlines()
        prerequisites = {}
        for before, line in zip([""] + database, database):
            found = TARGET.match(line)
            if found and before != "# Not a target:":
                prerequisites[found.group(1)] = found.group(2).split()

        for target in PACKAGING:
            with self.subTest(target=target):
                self.assertIn(target, prerequisites, "the target exists")
                self.assertEqual("pinned-jdk", (prerequisites[target] or [None])[0],
                                 f"{target}: {prerequisites[target]}")


if __name__ == "__main__":
    unittest.main(verbosity=2)
