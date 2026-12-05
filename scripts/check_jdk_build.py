#!/usr/bin/env python3
"""Compares the JDK a workflow runs on with the one .sdkmanrc names, version, build and vendor (#920).

A release is built with the JDK .sdkmanrc names (`.claude/rules/release-workflow.md`), and the workflows read the
same file with actions/setup-java. setup-java takes only the first three numbers of a version with four,
`25.0.5.0+8` becomes `25.0.5`, and then any 25.0.5 build the runner carries satisfies it: on 2026-12-03 the build
run of develop 9dd5fbe2 ran on Temurin 25.0.5.1+2 while .sdkmanrc named 25.0.5.0+8. This check makes such a run
red instead of letting it test another JDK than the release is built with.

Expected: the `java=` line of .sdkmanrc, `<version>+<build>-<vendor>`, for example `25.0.5.0+8-tem`.
Running: `java.runtime.version` and `java.vendor` of `java -XshowSettings:properties -version`, the java of
JAVA_HOME (setup-java sets it), otherwise the first java on the PATH.
Trailing zero fields of a version are dropped before the comparison, the way the JDK prints its version (JEP 322):
25.0.5.0 and 25.0.5 are the same version, 25.0.5.1 is another one.

Exit codes: 0 the same JDK, 1 another JDK (both named), 2 when either side cannot be read, or the vendor of the
identifier is not known here: a check that cannot compare never reports green.

usage: python3 scripts/check_jdk_build.py [--sdkmanrc <file>] [--java <executable>]
"""

import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

# the vendor part of a SDKMAN identifier and the java.vendor that vendor's builds report
VENDORS = {"tem": "Eclipse Adoptium"}

SDKMANRC_JAVA = re.compile(r"^java\s*=\s*(?P<version>\d+(?:\.\d+)*)\+(?P<build>\d+)-(?P<vendor>[a-z0-9]+)\s*$", re.M)
RUNTIME_VERSION = re.compile(r"^\s*java\.runtime\.version\s*=\s*(?P<version>\d+(?:\.\d+)*)\+(?P<build>\d+)\S*\s*$",
                             re.M)
JAVA_VENDOR = re.compile(r"^\s*java\.vendor\s*=\s*(?P<vendor>.+?)\s*$", re.M)


class Unreadable(Exception):
    """One side of the comparison cannot be read; the check answers exit code 2."""


def version_fields(version):
    """The numbers of a version without its trailing zero fields: 25.0.5.0 and 25.0.5 give (25, 0, 5)."""
    fields = [int(field) for field in version.split(".")]
    while len(fields) > 1 and fields[-1] == 0:
        fields.pop()
    return tuple(fields)


def shown(fields, build):
    """A version as the JDK prints it, for the messages."""
    return ".".join(str(field) for field in fields) + "+" + str(build)


def expected_jdk(sdkmanrc_text):
    """(version fields, build, vendor name, identifier) of the java= line of .sdkmanrc."""
    match = SDKMANRC_JAVA.search(sdkmanrc_text)
    if not match:
        raise Unreadable("no line java=<version>+<build>-<vendor> in .sdkmanrc")
    vendor_id = match.group("vendor")
    if vendor_id not in VENDORS:
        raise Unreadable(f"the vendor '{vendor_id}' of .sdkmanrc is not known to this check; known: "
                         + ", ".join(sorted(VENDORS)))
    identifier = f"{match.group('version')}+{match.group('build')}-{vendor_id}"
    return version_fields(match.group("version")), int(match.group("build")), VENDORS[vendor_id], identifier


def running_jdk(properties_text):
    """(version fields, build, vendor name, java.runtime.version) of what -XshowSettings:properties printed."""
    version = RUNTIME_VERSION.search(properties_text)
    vendor = JAVA_VENDOR.search(properties_text)
    if not version or not vendor:
        raise Unreadable("java -XshowSettings:properties printed no java.runtime.version with a build number, "
                         "or no java.vendor")
    runtime = version.group(0).split("=", 1)[1].strip()
    return version_fields(version.group("version")), int(version.group("build")), vendor.group("vendor"), runtime


def differences(expected, running):
    """What differs between the two, as words; empty when they are the same JDK."""
    found = []
    if (expected[0], expected[1]) != (running[0], running[1]):
        found.append(f"version {shown(running[0], running[1])} instead of {shown(expected[0], expected[1])}")
    if expected[2] != running[2]:
        found.append(f"vendor '{running[2]}' instead of '{expected[2]}'")
    return found


def java_executable(given):
    if given:
        return given
    home = os.environ.get("JAVA_HOME")
    return str(Path(home) / "bin" / "java") if home else "java"


def properties_of(java):
    try:
        completed = subprocess.run([java, "-XshowSettings:properties", "-version"], capture_output=True, text=True,
                                   timeout=60, check=False)
    except (OSError, subprocess.TimeoutExpired) as failure:
        raise Unreadable(f"{java} could not be run: {failure}") from failure
    # the settings go to standard error; both streams are read so that no JDK's choice of stream matters
    return completed.stdout + completed.stderr


def check(sdkmanrc, java):
    """The exit code and the line that says what was compared."""
    try:
        expected = expected_jdk(Path(sdkmanrc).read_text(encoding="utf-8"))
        running = running_jdk(properties_of(java))
    except (OSError, Unreadable) as failure:
        return 2, f"jdk build: not compared, {failure}"
    named = (f".sdkmanrc names {expected[2]} {shown(expected[0], expected[1])} ({expected[3]}), "
             f"{java} is {running[2]} {running[3]}")
    found = differences(expected, running)
    if found:
        return 1, f"jdk build: another JDK than .sdkmanrc names: {'; '.join(found)} - {named}"
    return 0, f"jdk build: the same - {named}"


def main(argv):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--sdkmanrc", default=".sdkmanrc")
    parser.add_argument("--java", default=None)
    arguments = parser.parse_args(argv)
    code, line = check(arguments.sdkmanrc, java_executable(arguments.java))
    print(line)
    return code


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
