#!/usr/bin/env python3
"""Tests for check_jdk_build.py (#920): a stub java prints the properties of a JDK, a temporary .sdkmanrc names one.

Run: python3 scripts/check_jdk_build_test.py
"""

import os
import stat
import tempfile
import unittest
from pathlib import Path

import check_jdk_build

REPOSITORY = Path(__file__).resolve().parent.parent

TEMURIN_25_0_5_8 = "    java.runtime.version = 25.0.5+8-LTS\n    java.vendor = Eclipse Adoptium\n"
# what the runner of the build run of develop 9dd5fbe2 ran on, 2026-12-03 (Temurin-25.0.5.1+2)
TEMURIN_25_0_5_1_2 = "    java.runtime.version = 25.0.5.1+2-LTS\n    java.vendor = Eclipse Adoptium\n"


class CheckJdkBuildTest(unittest.TestCase):

    def setUp(self):
        self.directory = Path(tempfile.mkdtemp())

    def sdkmanrc(self, line):
        path = self.directory / ".sdkmanrc"
        path.write_text("# the JDK of this repository\n" + line + "\n", encoding="utf-8")
        return path

    def java(self, properties):
        """A stub java that prints the given properties on standard error, the way the JDK prints its settings."""
        printed = self.directory / "properties.txt"
        printed.write_text("Property settings:\n" + properties + "\nopenjdk version \"25\"\n", encoding="utf-8")
        stub = self.directory / "java"
        stub.write_text(f"#!/bin/sh\ncat '{printed}' >&2\n", encoding="utf-8")
        stub.chmod(stub.stat().st_mode | stat.S_IXUSR)
        return str(stub)

    def test_the_same_jdk_answers_0_also_when_the_identifier_carries_a_trailing_zero(self):
        code, line = check_jdk_build.check(self.sdkmanrc("java=25.0.5.0+8-tem"), self.java(TEMURIN_25_0_5_8))

        self.assertEqual(0, code, line)
        self.assertIn("the same", line)
        self.assertIn("25.0.5+8", line)

    def test_another_build_answers_1_and_names_both(self):
        code, line = check_jdk_build.check(self.sdkmanrc("java=25.0.5.0+8-tem"), self.java(TEMURIN_25_0_5_1_2))

        self.assertEqual(1, code, line)
        self.assertIn("version 25.0.5.1+2 instead of 25.0.5+8", line)
        self.assertIn("25.0.5.0+8-tem", line)
        self.assertIn("25.0.5.1+2-LTS", line)

    def test_the_full_build_of_a_four_part_identifier_is_compared_not_only_its_first_three_fields(self):
        """setup-java reads 25.0.5.1+2-tem as the range 25.0.5 (#1284); this check reads all of it."""
        same, line = check_jdk_build.check(self.sdkmanrc("java=25.0.5.1+2-tem"), self.java(TEMURIN_25_0_5_1_2))
        self.assertEqual(0, same, line)
        self.assertIn("25.0.5.1+2 (25.0.5.1+2-tem)", line)
        others = {
            "the fourth field missing": "java.runtime.version = 25.0.5+2-LTS\njava.vendor = Eclipse Adoptium",
            "another fourth field": "java.runtime.version = 25.0.5.2+2-LTS\njava.vendor = Eclipse Adoptium",
            "another build of the same four fields": "java.runtime.version = 25.0.5.1+3-LTS\njava.vendor = Eclipse Adoptium",
            "the build before the respin": "java.runtime.version = 25.0.5+8-LTS\njava.vendor = Eclipse Adoptium",
        }
        for name, properties in others.items():
            with self.subTest(name):
                code, line = check_jdk_build.check(self.sdkmanrc("java=25.0.5.1+2-tem"), self.java(properties))
                self.assertEqual(1, code, line)
                self.assertIn("instead of 25.0.5.1+2", line)

    def test_every_difference_answers_1(self):
        cases = {
            "the build number": ("java=25.0.5+8-tem", "java.runtime.version = 25.0.5+2-LTS\njava.vendor = Eclipse Adoptium"),
            "a fourth version field": ("java=25.0.5+8-tem", "java.runtime.version = 25.0.5.1+8-LTS\njava.vendor = Eclipse Adoptium"),
            "the feature release": ("java=25.0.5+8-tem", "java.runtime.version = 26.0.5+8\njava.vendor = Eclipse Adoptium"),
            "the vendor": ("java=25.0.5+8-tem", "java.runtime.version = 25.0.5+8-LTS\njava.vendor = Oracle Corporation"),
        }
        for name, (identifier, properties) in cases.items():
            with self.subTest(name):
                code, line = check_jdk_build.check(self.sdkmanrc(identifier), self.java(properties))
                self.assertEqual(1, code, line)

    def test_what_cannot_be_read_answers_2_never_0(self):
        cases = {
            "no java line in .sdkmanrc": ("gradle=9.9.3", TEMURIN_25_0_5_8),
            "an identifier without a build number": ("java=25.0.5-tem", TEMURIN_25_0_5_8),
            "a vendor this check does not know": ("java=25.0.5+8-zulu", TEMURIN_25_0_5_8),
            "a runtime version without a build number": ("java=25.0.5+8-tem", "java.runtime.version = 25-internal\njava.vendor = Eclipse Adoptium"),
            "no java.vendor": ("java=25.0.5+8-tem", "java.runtime.version = 25.0.5+8-LTS"),
            "nothing printed": ("java=25.0.5+8-tem", ""),
        }
        for name, (identifier, properties) in cases.items():
            with self.subTest(name):
                code, line = check_jdk_build.check(self.sdkmanrc(identifier), self.java(properties))
                self.assertEqual(2, code, line)
                self.assertIn("not compared", line)

    def test_a_missing_sdkmanrc_or_java_answers_2(self):
        code, line = check_jdk_build.check(self.directory / "missing", self.java(TEMURIN_25_0_5_8))
        self.assertEqual(2, code, line)

        code, line = check_jdk_build.check(self.sdkmanrc("java=25.0.5.0+8-tem"), str(self.directory / "no-java"))
        self.assertEqual(2, code, line)

    def test_the_java_of_JAVA_HOME_is_the_one_compared(self):
        home = self.directory / "jdk"
        (home / "bin").mkdir(parents=True)
        stub = Path(self.java(TEMURIN_25_0_5_8))
        stub.rename(home / "bin" / "java")
        previous = os.environ.get("JAVA_HOME")
        os.environ["JAVA_HOME"] = str(home)
        try:
            self.assertEqual(str(home / "bin" / "java"), check_jdk_build.java_executable(None))
        finally:
            if previous is None:
                del os.environ["JAVA_HOME"]
            else:
                os.environ["JAVA_HOME"] = previous

    def test_the_sdkmanrc_of_this_repository_is_read(self):
        version, build, vendor, identifier = check_jdk_build.expected_jdk(
            (REPOSITORY / ".sdkmanrc").read_text(encoding="utf-8"))

        self.assertEqual(25, version[0], identifier)
        self.assertGreater(build, 0, identifier)
        self.assertEqual("Eclipse Adoptium", vendor)


if __name__ == "__main__":
    unittest.main()
