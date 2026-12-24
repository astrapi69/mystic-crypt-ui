#!/usr/bin/env python3
"""Tests for scripts/measure-vault-limits.sh and the Makefile target that starts it (#1394).

The script is run against a fake tree (a gradlew that writes the class path file, a slot runner that records its call)
and a fake JDK whose java records its arguments, one per line, so that nothing is built and no vault is read. What is
proven: the Gradle step respects the slot, java runs in the foreground with the vault and the key file as one argument
each whatever characters their names hold, nothing prints a path of the arguments, the exit code of the tool is told,
and the heap option reaches java.

Run: python3 scripts/measure_vault_limits_test.py
"""

import os
import shutil
import stat
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCRIPT = ROOT / "scripts" / "measure-vault-limits.sh"
# the one place that says with which flags the application's JVM starts: the launchers source it, and so does the script
FIND_JAVA = Path("src") / "main" / "resources" / "doc" / "find-java.sh"
OUTER_RUN = ("GRADLE_SLOT", "GRADLE_SLOT_RUNNER", "GITHUB_ACTIONS", "MAKEFLAGS", "MFLAGS", "MAKELEVEL",
             "MAKEOVERRIDES", "MAKEFILES", "TARGET", "VAULT", "KEYFILE", "XMX", "JAVA_HOME", "VAULT_LIMITS_TREE")
# a name with a space, a double quote, a backtick, a dollar sign and a backslash, which a shell would read again
AWKWARD = 'a b "q" `echo hacked` $HOME \\x'
AWKWARD_FOR_MAKE = 'a b "q" `echo hacked` \\x'


def launcher_flags():
    """The JVM_FLAGS the launchers get from find-java.sh, read by sourcing the real file the way they do"""
    result = subprocess.run(["bash", "-c", 'source "$1" && printf "%s\\n" "${JVM_FLAGS[@]}"', "bash", str(ROOT / FIND_JAVA)],
                            capture_output=True, text=True, check=True)
    return result.stdout.splitlines()


LAUNCHER_FLAGS = launcher_flags()


def executable(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")
    path.chmod(path.stat().st_mode | stat.S_IXUSR)


class Fixture:
    """A fake tree and a fake JDK in a temporary directory"""

    def __init__(self, folder):
        self.folder = Path(folder)
        self.tree = self.folder / "tree"
        self.jdk = self.folder / "jdk"
        self.record = self.folder / "java-arguments.txt"
        self.gradle_calls = self.folder / "gradle-calls.txt"
        self.runner_calls = self.folder / "runner-calls.txt"
        (self.tree / FIND_JAVA).parent.mkdir(parents=True, exist_ok=True)
        shutil.copy(ROOT / FIND_JAVA, self.tree / FIND_JAVA)
        classpath = 'mkdir -p build/vault-limits && printf "%s" "the-class-path" > build/vault-limits/classpath.txt\n'
        executable(self.tree / "gradlew", '#!/bin/sh\nprintf "%s\\n" "$@" >> "' + str(self.gradle_calls) + '"\n' + classpath)
        executable(self.jdk / "bin" / "java",
                   '#!/bin/sh\nfor argument in "$@"; do printf "%s\\n" "$argument"; done > "' + str(self.record)
                   + '"\nexit "${FAKE_JAVA_EXIT:-0}"\n')
        executable(self.folder / "runner.sh",
                   '#!/bin/sh\nprintf "%s\\n" "$@" > "' + str(self.runner_calls) + '"\ncd "$1" && mkdir -p build/vault-limits'
                   + ' && printf "%s" "the-class-path" > build/vault-limits/classpath.txt\n')

    def environment(self, **extra):
        env = {name: value for name, value in os.environ.items() if name not in OUTER_RUN}
        env.update(VAULT_LIMITS_TREE=str(self.tree), JAVA_HOME=str(self.jdk))
        env.update(extra)
        return env

    def run_script(self, **extra):
        return subprocess.run(["bash", str(SCRIPT)], cwd=self.folder, env=self.environment(**extra),
                              capture_output=True, text=True, check=False)

    def arguments_of_java(self):
        return self.record.read_text(encoding="utf-8").splitlines() if self.record.exists() else None

    def arguments_after_the_launchers_flags(self):
        """What java was given after the flags of the launchers, which it must have been given first"""
        arguments = self.arguments_of_java()
        assert arguments[:len(LAUNCHER_FLAGS)] == LAUNCHER_FLAGS, arguments
        return arguments[len(LAUNCHER_FLAGS):]


class TheTargetStartsTheToolTest(unittest.TestCase):

    def setUp(self):
        self._folder = tempfile.TemporaryDirectory()
        self.addCleanup(self._folder.cleanup)
        self.fixture = Fixture(self._folder.name)

    def test_inside_the_slot_gradle_runs_here_and_java_gets_each_path_as_one_argument(self):
        result = self.fixture.run_script(GRADLE_SLOT="1", VAULT=AWKWARD, KEYFILE=AWKWARD + "2")

        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(["vaultLimitsClasspath", "-q", "--console=plain"],
                         self.fixture.gradle_calls.read_text(encoding="utf-8").splitlines())
        self.assertEqual(["-cp", "the-class-path", "io.github.astrapi69.mystic.crypt.vault.limits.VaultLimitsMain",
                          AWKWARD, AWKWARD + "2"], self.fixture.arguments_after_the_launchers_flags())

    def test_java_starts_with_the_flags_the_launchers_give_it_and_the_flags_come_from_their_file(self):
        self.fixture.run_script(GRADLE_SLOT="1", VAULT="v", XMX="4g")

        arguments = self.fixture.arguments_of_java()
        self.assertTrue(LAUNCHER_FLAGS, "find-java.sh names flags")
        self.assertEqual(LAUNCHER_FLAGS, arguments[:len(LAUNCHER_FLAGS)])
        self.assertEqual("-Xmx4g", arguments[len(LAUNCHER_FLAGS)])
        self.assertIn("--sun-misc-unsafe-memory-access=allow", arguments)

    def test_a_tree_without_the_launchers_file_starts_nothing(self):
        (self.fixture.tree / FIND_JAVA).unlink()

        result = self.fixture.run_script(GRADLE_SLOT="1", VAULT="v")

        self.assertEqual(3, result.returncode)
        self.assertIn("find-java.sh", result.stderr)
        self.assertFalse(self.fixture.gradle_calls.exists())
        self.assertIsNone(self.fixture.arguments_of_java())

    def test_without_a_key_file_java_gets_the_vault_alone(self):
        self.fixture.run_script(GRADLE_SLOT="none", VAULT=AWKWARD)

        self.assertEqual(AWKWARD, self.fixture.arguments_after_the_launchers_flags()[-1])
        self.assertEqual(4, len(self.fixture.arguments_after_the_launchers_flags()))

    def test_through_the_slot_runner_gradle_goes_to_the_runner_and_java_runs_here(self):
        result = self.fixture.run_script(GRADLE_SLOT_RUNNER=str(self.fixture.folder / "runner.sh"), VAULT="v")

        self.assertEqual(0, result.returncode, result.stderr)
        self.assertFalse(self.fixture.gradle_calls.exists(), "gradlew was not started directly")
        called = self.fixture.runner_calls.read_text(encoding="utf-8").splitlines()
        self.assertEqual([str(self.fixture.tree), str(self.fixture.tree / "build/vault-limits/gradle.log"),
                          "vaultLimitsClasspath", "-q", "--console=plain"], called)
        self.assertEqual("v", self.fixture.arguments_after_the_launchers_flags()[-1])

    def test_without_a_slot_nothing_is_built_and_nothing_is_started(self):
        result = self.fixture.run_script(VAULT="v")

        self.assertEqual(3, result.returncode)
        self.assertIn("GRADLE_SLOT_RUNNER", result.stderr)
        self.assertFalse(self.fixture.gradle_calls.exists())
        self.assertIsNone(self.fixture.arguments_of_java())

    def test_without_a_vault_it_prints_the_usage_and_starts_nothing(self):
        result = self.fixture.run_script(GRADLE_SLOT="1")

        self.assertEqual(3, result.returncode)
        self.assertIn("usage: make measure-vault-limits", result.stderr)
        self.assertIsNone(self.fixture.arguments_of_java())

    def test_the_heap_option_reaches_java_and_is_absent_by_default(self):
        self.fixture.run_script(GRADLE_SLOT="1", VAULT="v", XMX="4g")
        with_heap = self.fixture.arguments_after_the_launchers_flags()
        self.fixture.run_script(GRADLE_SLOT="1", VAULT="v")

        self.assertEqual("-Xmx4g", with_heap[0])
        self.assertEqual("-cp", self.fixture.arguments_after_the_launchers_flags()[0])

    def test_the_exit_code_of_the_tool_is_the_scripts_and_is_told(self):
        result = self.fixture.run_script(GRADLE_SLOT="1", VAULT="v", FAKE_JAVA_EXIT="1")

        self.assertEqual(1, result.returncode)
        self.assertIn("exit code 1", result.stderr)

    def test_a_clean_run_prints_nothing_and_never_a_path_of_the_arguments(self):
        result = self.fixture.run_script(GRADLE_SLOT="1", VAULT=AWKWARD, KEYFILE=AWKWARD + "2")

        self.assertEqual("", result.stdout + result.stderr)

    def test_a_failure_prints_no_path_of_the_arguments(self):
        result = self.fixture.run_script(GRADLE_SLOT="1", VAULT=AWKWARD, KEYFILE=AWKWARD + "2", FAKE_JAVA_EXIT="2")

        self.assertNotIn("echo hacked", result.stdout + result.stderr)
        self.assertNotIn(AWKWARD, result.stdout + result.stderr)

    def test_a_failed_gradle_step_is_told_and_starts_no_java(self):
        executable(self.fixture.tree / "gradlew", "#!/bin/sh\nexit 1\n")

        result = self.fixture.run_script(GRADLE_SLOT="1", VAULT="v")

        self.assertEqual(5, result.returncode)
        self.assertIsNone(self.fixture.arguments_of_java())


class TheMakefileTargetTest(unittest.TestCase):

    def setUp(self):
        self._folder = tempfile.TemporaryDirectory()
        self.addCleanup(self._folder.cleanup)
        self.fixture = Fixture(self._folder.name)

    def make(self, *arguments, **extra):
        env = self.fixture.environment(**extra)
        return subprocess.run(["make", "measure-vault-limits", *arguments], cwd=ROOT, env=env,
                              capture_output=True, text=True, check=False)

    def test_make_passes_an_awkward_vault_name_to_java_as_one_argument_and_echoes_nothing(self):
        result = self.make("VAULT=" + AWKWARD_FOR_MAKE, "KEYFILE=" + AWKWARD_FOR_MAKE + "2", GRADLE_SLOT="1")

        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual([AWKWARD_FOR_MAKE, AWKWARD_FOR_MAKE + "2"], self.fixture.arguments_after_the_launchers_flags()[-2:])
        self.assertEqual("", result.stdout + result.stderr, "the recipe is silent: no path, no class path")

    def test_make_without_a_slot_refuses_and_starts_nothing(self):
        result = self.make("VAULT=v")

        self.assertNotEqual(0, result.returncode)
        self.assertIsNone(self.fixture.arguments_of_java())

    def test_make_through_the_slot_runner_runs_java_in_the_foreground(self):
        result = self.make("VAULT=v", GRADLE_SLOT_RUNNER=str(self.fixture.folder / "runner.sh"))

        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual("v", self.fixture.arguments_after_the_launchers_flags()[-1])

    def test_the_target_is_not_a_guarded_gradle_target_because_it_builds_through_the_slot_itself(self):
        database = subprocess.run(["make", "-pRrq"], cwd=ROOT, env={**os.environ, "GRADLE_SLOT": "1"},
                                  capture_output=True, text=True, check=False).stdout.splitlines()
        guarded = [line for line in database if line.startswith("GRADLE_TARGETS :=")]

        self.assertEqual(1, len(guarded))
        self.assertNotIn("measure-vault-limits", guarded[0].split())
        script = SCRIPT.read_text(encoding="utf-8")
        self.assertIn("GRADLE_SLOT_RUNNER", script)
        self.assertIn("GRADLE_SLOT", script)


if __name__ == "__main__":
    unittest.main()
