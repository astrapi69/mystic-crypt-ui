#!/usr/bin/env python3
"""Tests for double-build.sh against a throwaway git repository whose gradlew is a stub (#1000).

The stub records the arguments and the GRADLE_USER_HOME of every call and leaves the files the script
copies, so no real build runs and no real keystore is involved.
Like IzPack it refuses to build an installer when a plugin zip has no .asc beside it.

stand-in-signatures.sh, which writes those files where nobody signs, is tested here as well.

Run: python3 scripts/double_build_test.py
"""

import os
import secrets
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parent / "double-build.sh"
STAND_INS = SCRIPT.parent / "stand-in-signatures.sh"
ALIAS = "throwaway-alias"
INHERITED_HOME = "inherited-home"

STUB_GRADLEW = """#!/bin/sh
{
  printf 'CALL\\n'
  printf 'HOME=%s\\n' "${GRADLE_USER_HOME-unset}"
  printf 'RO=%s\\n' "${GRADLE_RO_DEP_CACHE-unset}"
  for argument in "$@"; do printf 'ARG=%s\\n' "$argument"; done
} >> "$STUB_LOG"
mkdir -p build/libs build/signed build/distributions plugin-api/build/libs
case " $* " in *" checksumInstaller "*)
  for zip in plugins/*/build/plugin-dist/*.zip; do
    if [ ! -s "$zip.asc" ]; then echo "CompilerException: $zip.asc" >&2; exit 1; fi
  done
esac
if [ -n "${STUB_BUILDS_NOTHING-}" ]; then exit 0; fi
echo jar > build/libs/mystic-crypt-ui-1.jar
echo all > build/libs/mystic-crypt-ui-1-all.jar
echo "api ${STUB_API_DIFFERS:+$TZ}" > plugin-api/build/libs/mystic-crypt-ui-plugin-api-1.jar
echo "sources $TZ" > plugin-api/build/libs/mystic-crypt-ui-plugin-api-1-sources.jar
echo "javadoc $TZ" > plugin-api/build/libs/mystic-crypt-ui-plugin-api-1-javadoc.jar
echo signed > build/signed/mystic-crypt-ui-1.jar
echo installer > build/distributions/mystic-crypt-ui-1-installer.jar
for plugin in plugins/*/; do
  mkdir -p "${plugin}build/plugin-dist"
  echo "zip ${STUB_DIFFERS:+$TZ}" > "${plugin}build/plugin-dist/$(basename "$plugin").zip"
  if [ "${STUB_EXTRA_IN-}" = "$TZ" ]; then echo extra > "${plugin}build/plugin-dist/extra.zip"; fi
done
"""


def locales_present():
    names = subprocess.run(["locale", "-a"], capture_output=True, text=True).stdout.lower()
    return "de_de.utf8" in names and "en_us.utf8" in names


def git(repo, *arguments):
    subprocess.run(["git", "-c", "user.name=test", "-c", "user.email=test@example.org", "-C", str(repo),
                    *arguments], check=True, capture_output=True)


def parse_calls(log):
    calls = []
    for line in log.read_text().splitlines():
        if line == "CALL":
            calls.append({"home": None, "ro": None, "args": []})
        elif line.startswith("HOME="):
            calls[-1]["home"] = line[len("HOME="):]
        elif line.startswith("RO="):
            calls[-1]["ro"] = line[len("RO="):]
        elif line.startswith("ARG="):
            calls[-1]["args"].append(line[len("ARG="):])
    return calls


@unittest.skipUnless(locales_present(), "needs the de_DE.utf8 and en_US.utf8 locales the script requires")
class DoubleBuildTest(unittest.TestCase):

    def setUp(self):
        self.root = Path(tempfile.mkdtemp(prefix="double-build-test."))
        self.addCleanup(shutil.rmtree, self.root, True)
        self.repo = self.root / "repo"
        (self.repo / "plugins" / "alpha-plugin").mkdir(parents=True)
        (self.repo / "plugins" / "alpha-plugin" / "plugin.properties").write_text("id=alpha\n")
        gradlew = self.repo / "gradlew"
        gradlew.write_text(STUB_GRADLEW)
        gradlew.chmod(0o755)
        git(self.repo.parent, "init", "-q", str(self.repo))
        git(self.repo, "add", ".")
        git(self.repo, "commit", "-q", "-m", "stub")
        self.commit = subprocess.run(["git", "-C", str(self.repo), "rev-parse", "HEAD"], check=True,
                                     capture_output=True, text=True).stdout.strip()
        self.inherited = self.root / INHERITED_HOME
        (self.inherited / "wrapper").mkdir(parents=True)
        (self.root / "tmp").mkdir()
        self.store_password = secrets.token_hex(16)
        self.key_password = secrets.token_hex(16)
        self.keystore = self.root / "throwaway.p12"
        self.stub_log = self.root / "stub.log"

    def run_script(self, mode, extra_env=None):
        env = dict(os.environ, STUB_LOG=str(self.stub_log), GRADLE_USER_HOME=str(self.inherited),
                   TMPDIR=str(self.root / "tmp"), MYSTIC_CRYPT_STORE_PASSWORD=self.store_password,
                   MYSTIC_CRYPT_KEY_PASSWORD=self.key_password)
        # the slot of the machine that runs the suite decides nothing: each test sets what it needs
        for name in ("GRADLE_RO_DEP_CACHE", "GRADLE_SLOT", "GRADLE_SLOT_RUNNER", "DOUBLE_BUILD_ONLINE"):
            env.pop(name, None)
        if extra_env:
            env.update(extra_env)
        return subprocess.run(["bash", str(SCRIPT), str(self.repo), self.commit, "/java", str(self.keystore),
                               ALIAS, mode], env=env, capture_output=True, text=True, timeout=120)

    def calls_of(self, mode):
        result = self.run_script(mode)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        return parse_calls(self.stub_log)

    def assert_every_call_names_the_throwaway_keystore(self, calls):
        expected = {f"-Prelease.mystic-crypt.store.file={self.keystore}", "-Prelease.mystic-crypt.store.type=PKCS12",
                    f"-Prelease.mystic-crypt.key.alias={ALIAS}"}
        for call in calls:
            self.assertTrue(expected <= set(call["args"]), f"a call lacks the keystore properties: {call['args']}")

    def test_installer_mode_every_call_names_the_throwaway_keystore(self):
        calls = self.calls_of("installer")
        self.assertEqual(len(calls), 8, "per build: publish, one plugin zip, createAllDependendiesJar, checksumInstaller")
        self.assert_every_call_names_the_throwaway_keystore(calls)

    def test_archives_mode_every_call_names_the_throwaway_keystore(self):
        calls = self.calls_of("archives")
        self.assertEqual(len(calls), 6, "per build: publish, one plugin zip, jar withAllDependendiesJar")
        self.assert_every_call_names_the_throwaway_keystore(calls)

    def test_two_builds_that_agree_end_green_and_say_how_many_artifacts_were_compared(self):
        result = self.run_script("archives")

        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn("4 artifacts, all identical", result.stdout)

    def test_what_makes_the_double_build_red(self):
        cases = [("an artifact differs", {"STUB_DIFFERS": "1"},
                  ["alpha-plugin.zip", "DIFFERENT", "1 of 4 artifacts differ"]),
                 ("the jar of the plugin API differs", {"STUB_API_DIFFERS": "1"},
                  ["mystic-crypt-ui-plugin-api-1.jar", "DIFFERENT", "1 of 4 artifacts differ"]),
                 ("an artifact only the second build has", {"STUB_EXTRA_IN": "Pacific/Auckland"},
                  ["only in build 2: extra.zip", "1 in one build only"]),
                 ("an artifact only the first build has", {"STUB_EXTRA_IN": "Europe/Berlin"},
                  ["only in build 1: extra.zip", "1 in one build only"]),
                 ("no artifact at all", {"STUB_BUILDS_NOTHING": "1"}, ["no artifact was compared"])]
        for name, stub, expected in cases:
            with self.subTest(name):
                result = self.run_script("archives", stub)

                self.assertEqual(1, result.returncode, result.stdout + result.stderr)
                for text in expected:
                    self.assertIn(text, result.stdout)

    def test_the_archives_mode_is_offline_unless_it_is_told_to_go_online(self):
        self.assertTrue(all("--offline" in call["args"] for call in self.calls_of("archives")))
        self.stub_log.unlink()

        result = self.run_script("archives", {"DOUBLE_BUILD_ONLINE": "1"})

        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        online = parse_calls(self.stub_log)
        self.assertEqual(len(online), 6)
        self.assertTrue(all("--offline" not in call["args"] for call in online))

    def test_each_build_has_a_gradle_user_home_of_its_own_and_not_the_inherited_one(self):
        calls = self.calls_of("installer")
        first, second = {call["home"] for call in calls[:4]}, {call["home"] for call in calls[4:]}
        self.assertEqual(len(first), 1, "one home for all calls of build 1")
        self.assertEqual(len(second), 1, "one home for all calls of build 2")
        self.assertNotEqual(first, second)
        self.assertNotIn(str(self.inherited), first | second)

    def test_the_dependencies_come_read_only_from_the_inherited_cache(self):
        calls = self.calls_of("installer")
        self.assertEqual({call["ro"] for call in calls}, {str(self.inherited / "caches")})

    def test_a_given_read_only_cache_wins_over_the_default(self):
        cache = str(self.root / "given-cache")
        result = self.run_script("archives", {"GRADLE_RO_DEP_CACHE": cache})
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual({call["ro"] for call in parse_calls(self.stub_log)}, {cache})

    def test_the_wrapper_distribution_is_linked_into_each_home(self):
        calls = self.calls_of("archives")
        for home in {call["home"] for call in calls}:
            self.assertEqual(os.path.realpath(Path(home) / "wrapper"), os.path.realpath(self.inherited / "wrapper"))

    def test_gradle_slot_runner_runs_every_call_through_the_wrapper_it_names(self):
        slot = self.root / "slot.sh"
        slot_log = self.root / "slot.log"
        slot.write_text('#!/bin/sh\ntree=$1; log=$2; shift 2\nprintf \'%s\\n\' "$tree" >> "$SLOT_LOG"\n'
                        '(cd "$tree" && ./gradlew "$@") > "$log" 2>&1\n')
        slot.chmod(0o755)
        result = self.run_script("installer", {"GRADLE_SLOT_RUNNER": str(slot), "SLOT_LOG": str(slot_log)})
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        trees = slot_log.read_text().split()
        self.assertEqual(len(trees), 8)
        self.assertEqual(len(set(trees)), 2, "the slot gets the tree of each build")
        self.assert_every_call_names_the_throwaway_keystore(parse_calls(self.stub_log))

    def test_a_failing_call_through_the_slot_stops_the_double_build(self):
        slot = self.root / "slot.sh"
        slot.write_text("#!/bin/sh\necho refused > \"$2\"\nexit 3\n")
        slot.chmod(0o755)
        result = self.run_script("installer", {"GRADLE_SLOT_RUNNER": str(slot)})
        self.assertEqual(result.returncode, 2)
        self.assertIn("build 1 failed", result.stderr)
        self.assertIn("refused", result.stderr)

    def test_the_slot_number_a_slot_sets_is_not_taken_for_a_wrapper(self):
        result = self.run_script("installer", {"GRADLE_SLOT": "1"})
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assert_every_call_names_the_throwaway_keystore(parse_calls(self.stub_log))

    def test_inside_a_slot_a_runner_is_not_asked_for_a_second_slot(self):
        slot = self.root / "slot.sh"
        slot_log = self.root / "slot.log"
        slot.write_text('#!/bin/sh\ntree=$1; log=$2; shift 2\nprintf \'%s\\n\' "$tree" >> "$SLOT_LOG"\n'
                        '(cd "$tree" && ./gradlew "$@") > "$log" 2>&1\n')
        slot.chmod(0o755)
        result = self.run_script("installer", {"GRADLE_SLOT": "1", "GRADLE_SLOT_RUNNER": str(slot),
                                               "SLOT_LOG": str(slot_log)})
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertFalse(slot_log.exists(), "no call queued through the runner")
        self.assertEqual(len(parse_calls(self.stub_log)), 8, "every call ran ./gradlew directly")

    def test_no_call_has_a_password_among_its_arguments(self):
        calls = self.calls_of("installer")
        for call in calls:
            for argument in call["args"]:
                self.assertNotIn(self.store_password, argument)
                self.assertNotIn(self.key_password, argument)


class StandInSignaturesTest(unittest.TestCase):

    def setUp(self):
        self._directory = tempfile.TemporaryDirectory()
        self.addCleanup(self._directory.cleanup)
        self.tree = Path(self._directory.name)

    def zip_of(self, plugin):
        path = self.tree / "plugins" / plugin / "build" / "plugin-dist" / f"{plugin}-1.0.0.zip"
        path.parent.mkdir(parents=True)
        path.write_text("zip")
        return path

    def stand_ins(self):
        return subprocess.run(["bash", str(STAND_INS), str(self.tree)], capture_output=True, text=True, timeout=30)

    def test_every_plugin_zip_gets_a_file_that_says_it_is_no_signature(self):
        zips = [self.zip_of("alpha-plugin"), self.zip_of("beta-plugin")]

        run = self.stand_ins()

        self.assertEqual(0, run.returncode, run.stdout + run.stderr)
        for zipped in zips:
            self.assertIn("no signature", Path(f"{zipped}.asc").read_text())

    def test_a_signature_that_is_there_is_never_replaced(self):
        signature = Path(f"{self.zip_of('alpha-plugin')}.asc")
        signature.write_text("a signature")

        run = self.stand_ins()

        self.assertNotEqual(0, run.returncode, run.stdout + run.stderr)
        self.assertIn(str(signature), run.stderr)
        self.assertEqual("a signature", signature.read_text())

    def test_a_tree_without_plugin_zips_is_a_failure(self):
        run = self.stand_ins()

        self.assertNotEqual(0, run.returncode, run.stdout + run.stderr)
        self.assertIn("no plugin zip", run.stderr)


if __name__ == "__main__":
    unittest.main()
