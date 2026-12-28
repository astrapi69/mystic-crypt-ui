#!/usr/bin/env python3
"""Fixture tests for assemble_changelog.py. Run: python3 scripts/assemble_changelog_test.py"""

import json
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from subprocess import CompletedProcess
from tempfile import TemporaryDirectory

from assemble_changelog import (advisory_published, assemble, dependency_bullets, insert,
                                parse_name, pull_request_state, subjects_since_last_tag,
                                unmerged_fragments)

ADVISORY = "GHSA-abcd-efgh-2345"

NOT_FOUND = ('{"message":"Not Found","documentation_url":"https://docs.github.com/rest/'
             'security-advisories/global-advisories#get-a-global-security-advisory","status":"404"}')

SCRIPT = Path(__file__).resolve().parent / "assemble_changelog.py"

CHANGELOG = ("## Change log\n----------------------\n\n"
             "Version 8.14\n-------------\n\nFIXED:\n- old\n")

FRAGMENT = "- a save keeps its backup (#847)\n"

PULL_REQUEST = "repos/{owner}/{repo}/pulls/900"

# gh api repos/{owner}/{repo}/pulls/900, as GitHub's REST interface answers for a merged pull request; every
# other call fails, gh pr view among them, which asks the GraphQL interface
STUB_GH = """#!/bin/sh
if [ "$1 $2" = 'api repos/{owner}/{repo}/pulls/900' ]; then
    echo '{"number":900,"state":"closed","merged":true}'
    exit 0
fi
echo "gh: $1 $2 is not answered here (HTTP 403)" >&2
exit 1
"""

JETTISON_ADVISORIES = {"GHSA-x27m-9w8j-5vcw": "2022-09-17T00:00:41Z",
                       "GHSA-grr4-wv38-f68w": "2022-12-13T15:30:27Z",
                       "GHSA-7rf3-mqpx-h7xg": "2022-12-13T15:30:26Z",
                       "GHSA-q6g2-g7f3-rr83": "2023-03-22T06:30:21Z"}


def fragment(directory, name, text):
    path = Path(directory) / name
    path.write_text(text, encoding="utf-8")
    return path


def global_advisory(advisory_id=ADVISORY):
    return f"advisories/{advisory_id}"


def repository_advisory(repository, advisory_id=ADVISORY):
    return f"repos/astrapi69/{repository}/security-advisories/{advisory_id}"


def gh_answering(advisories):
    """Stands in for subprocess.run and answers gh api as gh does (measured 2026-11-20): a known
    path's advisory as JSON with exit 0, any other path a 404, whose error body gh prints on
    standard output, with exit 1."""
    def run(command, **options):
        path = command[2]
        if path in advisories:
            return CompletedProcess(command, 0, json.dumps(advisories[path]), "")
        return CompletedProcess(command, 1, NOT_FOUND, "gh: Not Found (HTTP 404)\n")
    return run


def gh_offline(command, **options):
    """gh without a connection (measured 2026-11-20): nothing on standard output, exit 1."""
    return CompletedProcess(command, 1, "", "dial tcp: connect: connection refused\n")


class AssembleTest(unittest.TestCase):

    def test_sections_come_in_the_files_order_with_upper_case_headings(self):
        with TemporaryDirectory() as directory:
            fragments = [
                fragment(directory, "900.fixed.md", "- a save keeps its backup (#847)"),
                fragment(directory, "901.added.md", "- a release key plugin (#644)"),
                fragment(directory, "902.security.md", "- jsoup 1.23.2 instead of 1.22.2 (#688)"),
            ]
            block = assemble("8.15", fragments)
        self.assertEqual("""Version 8.15
-------------

SECURITY:
- jsoup 1.23.2 instead of 1.22.2 (#688)

ADDED:
- a release key plugin (#644)

FIXED:
- a save keeps its backup (#847)
""", block)

    def test_a_multi_line_bullet_keeps_its_continuation_lines(self):
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.changed.md",
                                  "- the first line\n  and its continuation (#1)")]
            block = assemble("8.15", fragments)
        self.assertIn("- the first line\n  and its continuation (#1)", block)

    def test_an_unpublished_advisory_id_in_a_fragment_is_refused_without_repeating_it(self):
        """The refusal names the fragment, not the id: an advisory that is not published leaves no
        trace, and the output of a release pull request's run is one more place it would be read."""
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.security.md",
                                  "- a hole in the reader (GHSA-abcd-efgh-2345)")]
            with self.assertRaises(SystemExit) as refused:
                assemble("8.16", fragments, lambda advisory_id: False)
        refusal = str(refused.exception)
        self.assertIn("900.security.md names an advisory id whose advisory is not published", refusal)
        self.assertNotIn("abcd-efgh-2345", refusal.lower())

    def test_the_default_refuses_every_advisory_id(self):
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.security.md", "- x (GHSA-abcd-efgh-2345)")]
            with self.assertRaises(SystemExit):
                assemble("8.16", fragments)

    def test_a_published_advisory_id_in_a_fragment_is_kept(self):
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.security.md", "- x (ghsa-abcd-efgh-2345)")]
            block = assemble("8.16", fragments, lambda advisory_id: True)
        self.assertIn("ghsa-abcd-efgh-2345", block)

    def test_a_fragment_naming_advisories_of_the_global_database_is_kept(self):
        """The 8.14 SECURITY block named the four advisories of jettison (CHANGELOG.md, #684)."""
        answers = gh_answering({global_advisory(advisory_id): {"state": None,
                                                               "published_at": published_at}
                                for advisory_id, published_at in JETTISON_ADVISORIES.items()})
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "684.security.md",
                                  "- jettison 1.5.7 instead of 1.5.1 in the installer (#684), 1.5.1"
                                  " has four high advisories (" + ", ".join(JETTISON_ADVISORIES)
                                  + ")")]
            block = assemble("8.16", fragments,
                             lambda advisory_id: advisory_published(advisory_id, answers))
        self.assertIn("four high advisories (" + ", ".join(JETTISON_ADVISORIES) + ")", block)

    def test_the_neutral_security_line_without_an_id_passes(self):
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.security.md",
                                  "- Fixes a security issue; its advisory follows after the release.")]
            block = assemble("8.16", fragments)
        self.assertIn("SECURITY:\n- Fixes a security issue", block)

    def test_a_fragment_without_a_bullet_is_refused(self):
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.fixed.md", "no bullet")]
            with self.assertRaises(SystemExit):
                assemble("8.15", fragments)

    def test_a_wrong_name_is_refused(self):
        for name in ("x.fixed.md", "900.misc.md", "900.fixed.txt", "900.md"):
            with TemporaryDirectory() as directory:
                with self.assertRaises(SystemExit):
                    parse_name(fragment(directory, name, "- a"))

    def test_a_fragment_of_an_unmerged_pull_request_is_named(self):
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.fixed.md", "- merged"),
                         fragment(directory, "901.added.md", "- open")]
            strays = unmerged_fragments(fragments,
                                        lambda number: "MERGED" if number == "900" else "OPEN")
        self.assertEqual(["901.added.md"], [path.name for path in strays])

    def test_every_fragment_merged_means_no_strays(self):
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.fixed.md", "- merged")]
            self.assertEqual([], unmerged_fragments(fragments, lambda number: "MERGED"))

    def test_the_state_of_a_pull_request_is_what_the_rest_interface_says(self):
        cases = (("merged", {"state": "closed", "merged": True}, "MERGED"),
                 ("closed without a merge", {"state": "closed", "merged": False}, "CLOSED"),
                 ("open", {"state": "open", "merged": False}, "OPEN"))
        for name, answer, state in cases:
            with self.subTest(name):
                self.assertEqual(state, pull_request_state("900", gh_answering({PULL_REQUEST: answer})))

    def test_a_pull_request_nobody_can_say_the_state_of_is_refused_with_the_reason(self):
        for name, run, reason in (("an unknown number", gh_answering({}), "HTTP 404"),
                                  ("gh without a connection", gh_offline, "connection refused")):
            with self.subTest(name):
                with self.assertRaises(SystemExit) as refusal:
                    pull_request_state("900", run)
                self.assertIn("#900", str(refusal.exception))
                self.assertIn(reason, str(refusal.exception))

    def test_insert_puts_the_block_above_the_previous_version(self):
        changelog = ("## Change log\n----------------------\n\n"
                     "Version 8.14\n-------------\n\nFIXED:\n- old\n")
        result = insert(changelog, "Version 8.15\n-------------\n\nFIXED:\n- new\n")
        self.assertTrue(result.index("Version 8.15") < result.index("Version 8.14"))
        self.assertTrue(result.startswith("## Change log\n----------------------\n\nVersion 8.15"))

    def test_insert_refuses_an_unknown_heading(self):
        with self.assertRaises(SystemExit):
            insert("# Something else\n", "Version 8.15\n")


class DependenciesTest(unittest.TestCase):
    """The build(deps) subjects since the last tag become the section DEPENDENCIES; a pull request that
    brought a fragment of its own is skipped, since its fragment already stands in its own section (#1123)."""

    SUBJECTS = [
        "build(deps): update dependency gradle to v9.9.4 (#1380)",
        "fix(entry): refuse custom field names (#1369)",
        "build(deps): update github actions (#1381)",
        "build: own-display 1.1 gives the runners a display (#1365)",
        "build(deps-dev): something else (#1382)",
    ]

    def test_only_build_deps_subjects_are_collected_in_the_order_given(self):
        self.assertEqual(["- update dependency gradle to v9.9.4 (#1380)",
                          "- update github actions (#1381)"],
                         dependency_bullets(self.SUBJECTS, set()))

    def test_a_pull_request_with_a_fragment_of_its_own_is_skipped(self):
        self.assertEqual(["- update github actions (#1381)"],
                         dependency_bullets(self.SUBJECTS, {"1380"}))

    def test_every_pull_request_with_a_fragment_means_no_bullets(self):
        self.assertEqual([], dependency_bullets(self.SUBJECTS, {"1380", "1381"}))

    def test_a_release_without_such_commits_has_no_bullets(self):
        self.assertEqual([], dependency_bullets(["fix(tree): a leaf (#1363)", "docs: a text (#1)"], set()))
        self.assertEqual([], dependency_bullets([], set()))

    def test_a_subject_without_a_number_is_read(self):
        self.assertEqual(["- update dependency y to v3"],
                         dependency_bullets(["build(deps): update dependency y to v3"], set()))

    def test_a_breaking_build_deps_pull_request_without_a_fragment_is_refused(self):
        """A breaking change is called out (release-workflow.md) and brings a fragment like every
        breaking change: a build(deps)! subject without one is no plain bullet (#1123)."""
        for subject in ("build(deps)!: update dependency x to v2 (#7)",
                        "build(deps)!: update dependency x to v2"):
            with self.subTest(subject):
                with self.assertRaises(SystemExit) as refused:
                    dependency_bullets(["build(deps): update dependency y to v3 (#6)", subject], set())
                self.assertIn("breaking", str(refused.exception))
                self.assertIn("fragment", str(refused.exception))

    def test_a_breaking_build_deps_pull_request_with_a_fragment_is_skipped(self):
        self.assertEqual([], dependency_bullets(["build(deps)!: update dependency x to v2 (#7)"], {"7"}))

    def test_a_reverted_bump_is_dropped(self):
        subjects = ["build(deps): update dependency gradle to v9.9.4 (#1380)",
                    "build(deps): update github actions (#1381)",
                    'Revert "build(deps): update dependency gradle to v9.9.4 (#1380)"']
        self.assertEqual(["- update github actions (#1381)"], dependency_bullets(subjects, set()))

    def test_a_squashed_revert_with_its_own_number_drops_the_bump_too(self):
        subjects = ["build(deps): update dependency gradle to v9.9.4 (#1380)",
                    'Revert "build(deps): update dependency gradle to v9.9.4 (#1380)" (#1390)']
        self.assertEqual([], dependency_bullets(subjects, set()))

    def test_a_revert_of_something_else_drops_nothing(self):
        subjects = ["build(deps): update github actions (#1381)",
                    'Revert "fix(entry): refuse custom field names (#1369)" (#1390)']
        self.assertEqual(["- update github actions (#1381)"], dependency_bullets(subjects, set()))

    def test_an_unpublished_advisory_id_in_a_dependency_subject_is_refused_without_repeating_it(self):
        with self.assertRaises(SystemExit) as refused:
            assemble("8.19", [], lambda advisory_id: False,
                     [f"- update dependency x to v2 ({ADVISORY}) (#7)"])
        self.assertIn("build(deps)", str(refused.exception))
        self.assertIn("#7", str(refused.exception))
        self.assertNotIn(ADVISORY.lower(), str(refused.exception).lower())

    def test_a_published_advisory_id_in_a_dependency_subject_is_kept(self):
        block = assemble("8.19", [], lambda advisory_id: True,
                         [f"- update dependency x to v2 ({ADVISORY}) (#7)"])
        self.assertIn(f"DEPENDENCIES:\n- update dependency x to v2 ({ADVISORY}) (#7)", block)

    def test_the_same_subject_twice_gives_one_bullet(self):
        subject = "build(deps): update github actions (#1381)"
        self.assertEqual(["- update github actions (#1381)"], dependency_bullets([subject, subject], set()))

    def test_the_section_comes_last_with_an_upper_case_heading(self):
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.fixed.md", "- a save keeps its backup (#847)"),
                         fragment(directory, "901.removed.md", "- the old export (#12)")]
            block = assemble("8.19", fragments, dependencies=["- update github actions (#1381)"])
        self.assertEqual("""Version 8.19
-------------

FIXED:
- a save keeps its backup (#847)

REMOVED:
- the old export (#12)

DEPENDENCIES:
- update github actions (#1381)
""", block)

    def test_without_dependencies_the_block_has_no_such_section(self):
        with TemporaryDirectory() as directory:
            fragments = [fragment(directory, "900.fixed.md", "- a save keeps its backup (#847)")]
            block = assemble("8.19", fragments, dependencies=[])
        self.assertNotIn("DEPENDENCIES", block)
        self.assertEqual("Version 8.19\n-------------\n\nFIXED:\n- a save keeps its backup (#847)\n", block)

    def test_the_subjects_are_those_of_the_commits_no_release_tag_reaches_oldest_first(self):
        calls = []

        def run(command, **options):
            calls.append(command)
            if command[:3] == ["git", "tag", "--list"]:
                return CompletedProcess(command, 0, "RELEASE-8.17\nRELEASE-8.18\nRELEASE-8.17.1\n", "")
            return CompletedProcess(command, 0, "build(deps): one (#1)\nbuild(deps): two (#2)\n", "")

        self.assertEqual(["build(deps): one (#1)", "build(deps): two (#2)"],
                         subjects_since_last_tag(run=run))
        self.assertIn("RELEASE-*", calls[0])
        log = calls[1]
        self.assertIn("--reverse", log)
        self.assertEqual(["HEAD", "--not", "RELEASE-8.17", "RELEASE-8.18", "RELEASE-8.17.1"],
                         log[log.index("HEAD"):log.index("HEAD") + 5])

    def test_no_release_tag_is_refused_and_not_read_as_no_changes(self):
        for name, answer in (("none listed", CompletedProcess([], 0, "", "")),
                             ("git failing", CompletedProcess([], 128, "", "fatal: not a git repository\n"))):
            with self.subTest(name):
                with self.assertRaises(SystemExit) as refused:
                    subjects_since_last_tag(run=lambda command, **options: answer)
                self.assertIn("release tag", str(refused.exception))

    def test_a_failing_git_log_is_refused(self):
        def run(command, **options):
            if command[:3] == ["git", "tag", "--list"]:
                return CompletedProcess(command, 0, "RELEASE-8.18\n", "")
            return CompletedProcess(command, 128, "", "fatal: bad revision\n")

        with self.assertRaises(SystemExit):
            subjects_since_last_tag(run=run)


class AdvisoryPublishedTest(unittest.TestCase):

    def test_which_advisories_count_as_published(self):
        cases = (
            ("an entry of the global database with its publication date",
             gh_answering({global_advisory(): {"state": None,
                                               "published_at": "2022-12-13T15:30:26Z"}}), True),
            ("a published advisory of randomizer",
             gh_answering({repository_advisory("randomizer"): {
                 "state": "published", "published_at": "2026-10-30T13:21:21Z"}}), True),
            ("a published advisory of mystic-crypt-ui",
             gh_answering({repository_advisory("mystic-crypt-ui"): {
                 "state": "published", "published_at": "2026-11-18T07:41:08Z"}}), True),
            ("a published advisory of bibliogon, outside the first five repositories asked",
             gh_answering({repository_advisory("bibliogon"): {
                 "state": "published", "published_at": "2026-12-08T00:00:00Z"}}), True),
            ("a withdrawn advisory of mystic-crypt, public since its publication",
             gh_answering({repository_advisory("mystic-crypt"): {
                 "state": "withdrawn", "published_at": "2026-11-20T09:00:00Z"}}), True),
            ("a draft of a family repository",
             gh_answering({repository_advisory("mystic-crypt"): {"state": "draft",
                                                                 "published_at": None}}), False),
            ("an entry of the global database without a publication date",
             gh_answering({global_advisory(): {"state": None, "published_at": None}}), False),
            ("an id nobody knows, a 404 everywhere", gh_answering({}), False),
            ("gh without a connection", gh_offline, False),
        )
        for name, run, published in cases:
            with self.subTest(name):
                self.assertEqual(published, advisory_published(ADVISORY, run))


class CommandLineTest(unittest.TestCase):
    """The script as the release pull request calls it: as a program, in a repository.

    The script works on the repository it lies in, so each test copies it into a throwaway one that
    has a CHANGELOG.md and one fragment; gh is a stub that answers for a merged pull request, so the
    script's own check of the fragments passes as it does in a release."""

    def setUp(self):
        self.root = Path(tempfile.mkdtemp(prefix="assemble-changelog-test."))
        self.addCleanup(shutil.rmtree, self.root, True)
        repository = self.root / "repository"
        (repository / "scripts").mkdir(parents=True)
        self.script = repository / "scripts" / SCRIPT.name
        shutil.copy(SCRIPT, self.script)
        shutil.copy(SCRIPT.parent / "advisory_repositories.py", self.script.parent)
        self.changelog = repository / "CHANGELOG.md"
        self.changelog.write_text(CHANGELOG, encoding="utf-8")
        (repository / "changelog.d").mkdir()
        (repository / "changelog.d" / "README.md").write_text("# Changelog fragments\n", encoding="utf-8")
        self.fragment = repository / "changelog.d" / "900.fixed.md"
        self.fragment.write_text(FRAGMENT, encoding="utf-8")
        self.repository = repository
        self.git("init", "-q")
        self.commit("chore: start")
        self.git("tag", "RELEASE-8.14")
        stub_directory = self.root / "bin"
        stub_directory.mkdir()
        gh = stub_directory / "gh"
        gh.write_text(STUB_GH, encoding="utf-8")
        gh.chmod(0o755)
        self.environment = dict(os.environ, PATH=f"{stub_directory}{os.pathsep}{os.environ['PATH']}")

    def git(self, *arguments):
        subprocess.run(["git", "-c", "user.name=Test", "-c", "user.email=test@example.invalid",
                        "-c", "commit.gpgsign=false", *arguments],
                       cwd=self.repository, check=True, capture_output=True, text=True)

    def commit(self, subject):
        self.git("commit", "-q", "--allow-empty", "-m", subject)

    def run_script(self, *arguments):
        return subprocess.run([sys.executable, str(self.script), *arguments], env=self.environment,
                              capture_output=True, text=True, timeout=60)

    def assert_nothing_changed(self):
        self.assertEqual(self.changelog.read_text(encoding="utf-8"), CHANGELOG, "CHANGELOG.md was rewritten")
        self.assertTrue(self.fragment.is_file(), "the fragment was deleted")
        self.assertEqual(self.fragment.read_text(encoding="utf-8"), FRAGMENT)

    def assert_written_as(self, version):
        self.assertTrue(self.changelog.read_text(encoding="utf-8").startswith(
            "## Change log\n----------------------\n\n"
            f"Version {version}\n-------------\n\nFIXED:\n- a save keeps its backup (#847)\n\nVersion 8.14\n"),
            self.changelog.read_text(encoding="utf-8"))
        self.assertFalse(self.fragment.exists(), "the fragment is still there")

    def test_help_prints_the_usage_and_changes_no_file(self):
        for option in ("--help", "-h"):
            with self.subTest(option):
                result = self.run_script(option)

                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assertIn("usage: scripts/assemble_changelog.py", result.stdout)
                self.assertIn("--write", result.stdout)
                self.assert_nothing_changed()

    def test_what_is_no_call_of_the_script_is_refused_and_changes_no_file(self):
        refused = {
            "an unknown option alone": ("--dryrun",),
            "an unknown option after the version": ("8.15", "--force"),
            "an unknown option before the version": ("--force", "8.15"),
            "an abbreviated option": ("8.15", "--wri"),
            "a second version": ("8.15", "8.16", "--write"),
            "--write together with --dry-run": ("8.15", "--write", "--dry-run"),
            "--write without a version": ("--write",),
            "no argument": (),
        }
        for name, arguments in refused.items():
            with self.subTest(name):
                result = self.run_script(*arguments)

                self.assertEqual(result.returncode, 2, result.stdout + result.stderr)
                self.assertIn("usage: scripts/assemble_changelog.py", result.stderr)
                self.assert_nothing_changed()

    def test_a_first_argument_that_is_no_release_version_is_refused_even_with_write(self):
        for no_version in ("release", "8", "v8.15", "8.15-SNAPSHOT", "8.15.1.2", "8.15.", ".15", "8,15", ""):
            with self.subTest(no_version):
                result = self.run_script(no_version, "--write")

                self.assertEqual(result.returncode, 2, result.stdout + result.stderr)
                self.assertIn("is no release version", result.stderr)
                self.assert_nothing_changed()

    def test_a_version_alone_prints_the_block_and_changes_no_file(self):
        result = self.run_script("8.15")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("Version 8.15\n-------------\n\nFIXED:\n- a save keeps its backup (#847)\n", result.stdout)
        self.assertIn("nothing written, nothing deleted", result.stdout)
        self.assert_nothing_changed()

    def test_a_dry_run_prints_the_block_and_changes_nothing(self):
        result = self.run_script("8.15", "--dry-run")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("Version 8.15\n-------------\n\nFIXED:\n- a save keeps its backup (#847)\n", result.stdout)
        self.assertIn("nothing written, nothing deleted", result.stdout)
        self.assert_nothing_changed()

    def test_write_inserts_the_block_and_deletes_the_fragment(self):
        for version, arguments in (("8.15", ("8.15", "--write")), ("8.14.1", ("--write", "8.14.1"))):
            with self.subTest(version):
                self.changelog.write_text(CHANGELOG, encoding="utf-8")
                self.fragment.write_text(FRAGMENT, encoding="utf-8")

                result = self.run_script(*arguments)

                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assert_written_as(version)
                self.assertIn(f"CHANGELOG.md carries Version {version} from 1 fragment(s)", result.stdout)

    def test_the_dependency_commits_since_the_tag_become_a_section_without_the_ones_with_a_fragment(self):
        self.commit("build(deps): update dependency gradle to v9.9.4 (#1380)")
        self.commit("fix(entry): refuse custom field names (#1369)")
        self.commit("build(deps): bump a library, with a fragment of its own (#900)")

        result = self.run_script("8.15")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("Version 8.15\n-------------\n\nFIXED:\n- a save keeps its backup (#847)\n\n"
                      "DEPENDENCIES:\n- update dependency gradle to v9.9.4 (#1380)\n", result.stdout)
        self.assertNotIn("bump a library", result.stdout)
        self.assert_nothing_changed()

    def test_a_commit_before_the_tag_is_not_collected(self):
        self.commit("build(deps): an old update (#1000)")
        self.git("tag", "RELEASE-8.14.1")

        result = self.run_script("8.15")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertNotIn("DEPENDENCIES", result.stdout)

    def test_a_release_without_dependency_commits_has_no_such_section(self):
        self.commit("fix(entry): refuse custom field names (#1369)")

        result = self.run_script("8.15")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertNotIn("DEPENDENCIES", result.stdout)

    def test_write_puts_the_section_into_the_changelog(self):
        self.commit("build(deps): update github actions (#1381)")

        result = self.run_script("8.15", "--write")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("from 1 fragment(s) and 1 dependency update(s)", result.stdout)
        self.assertIn("FIXED:\n- a save keeps its backup (#847)\n\nDEPENDENCIES:\n- update github actions (#1381)\n"
                      "\nVersion 8.14\n", self.changelog.read_text(encoding="utf-8"))

    def test_a_release_of_dependency_updates_alone_is_assembled(self):
        self.fragment.unlink()
        self.commit("build(deps): update github actions (#1381)")

        result = self.run_script("8.15")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("Version 8.15\n-------------\n\nDEPENDENCIES:\n- update github actions (#1381)\n", result.stdout)

    def test_a_repository_without_a_release_tag_is_refused_and_changes_no_file(self):
        self.git("tag", "-d", "RELEASE-8.14")

        result = self.run_script("8.15", "--write")

        self.assertNotEqual(result.returncode, 0)
        self.assertIn("release tag", result.stdout + result.stderr)
        self.assert_nothing_changed()

    def test_a_hotfix_tagged_on_a_side_branch_and_merged_after_the_next_release_is_not_listed_twice(self):
        main = "master"
        self.git("branch", "-m", main)
        self.git("checkout", "-q", "-b", "hotfix", "RELEASE-8.14")
        self.commit("build(deps): hotfix bump (#1500)")
        self.git("tag", "RELEASE-8.14.1")
        self.git("checkout", "-q", main)
        self.commit("chore: something between (#1499)")
        self.commit("build(deps): bump in 8.15 (#1501)")
        self.git("tag", "RELEASE-8.15")
        self.git("merge", "-q", "--no-ff", "-m", "Merge branch hotfix", "hotfix")
        self.commit("build(deps): bump after 8.15 (#1502)")

        result = self.run_script("8.16")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("DEPENDENCIES:\n- bump after 8.15 (#1502)\n", result.stdout)
        self.assertNotIn("#1500", result.stdout)
        self.assertNotIn("#1501", result.stdout)

    def test_a_breaking_build_deps_commit_without_a_fragment_is_refused_and_changes_no_file(self):
        self.commit("build(deps)!: update dependency x to v2 (#1600)")

        result = self.run_script("8.15", "--write")

        self.assertNotEqual(result.returncode, 0)
        self.assertIn("breaking", result.stdout + result.stderr)
        self.assert_nothing_changed()

    def test_a_reverted_bump_is_not_listed(self):
        self.commit("build(deps): update dependency gradle to v9.9.4 (#1380)")
        self.commit('Revert "build(deps): update dependency gradle to v9.9.4 (#1380)" (#1390)')

        result = self.run_script("8.15")

        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertNotIn("DEPENDENCIES", result.stdout)


if __name__ == "__main__":
    unittest.main(verbosity=1)
