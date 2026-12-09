#!/usr/bin/env python3
"""Tests for check_advisory_repositories.py, the weekly check that every public repository of astrapi69 with a
published advisory is in scripts/advisory_repositories.py.

The check is driven as a program, the way its workflow runs it. GitHub is never asked: every test puts a fake gh
first on PATH, which answers from a file the test writes. A listing it knows it prints the way gh api --paginate
prints the pages of a JSON array, one after the other; an endpoint it is told to refuse it answers with "gh:
Forbidden (HTTP 403)" on standard error and exit 1; anything else with a 404 and exit 1, so a test that asks
GitHub unexpectedly fails visibly.

Run: python3 scripts/check_advisory_repositories_test.py
"""

import json
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCRIPT = ROOT / "scripts" / "check_advisory_repositories.py"
sys.path.insert(0, str(ROOT / "scripts"))
from advisory_repositories import ADVISORY_OWNER, ADVISORY_REPOSITORIES  # noqa: E402

LISTED, OTHER_LISTED = ADVISORY_REPOSITORIES[0], ADVISORY_REPOSITORIES[1]
# made up: names no repository of the owner has
UNLISTED, SECOND_UNLISTED, PRIVATE = "made-up-project", "another-made-up-project", "made-up-private-lab"

FAKE_GH = '''
import json, os, sys
arguments = sys.argv[1:]
with open(os.environ["FAKE_GH_CALLS"], "a", encoding="utf-8") as calls:
    calls.write(" ".join(arguments) + "\\n")
endpoint = next((word for word in arguments[1:] if not word.startswith("-")), None)
with open(os.environ["FAKE_GH_ANSWERS"], encoding="utf-8") as handle:
    answers = json.load(handle)
if answers.get("offline") or arguments[:1] != ["api"]:
    print(f'Get "https://api.github.com/{endpoint}": dial tcp: connect: connection refused', file=sys.stderr)
    sys.exit(1)
if endpoint in answers.get("errors", {}):
    print(f"gh: Forbidden (HTTP {answers['errors'][endpoint]})", file=sys.stderr)
    sys.exit(1)
if endpoint in answers.get("pages", {}):
    for page in answers["pages"][endpoint]:
        sys.stdout.write(json.dumps(page))
    sys.exit(0)
print(json.dumps({"message": "Not Found", "status": "404"}))
print("gh: Not Found (HTTP 404)", file=sys.stderr)
sys.exit(1)
'''

REPOSITORIES = f"users/{ADVISORY_OWNER}/repos?per_page=100"


def advisories(name):
    return f"repos/{ADVISORY_OWNER}/{name}/security-advisories?per_page=100"


def repository(name, private=False):
    return {"name": name, "private": private}


def advisory(state):
    return {"state": state}


class CheckTest(unittest.TestCase):
    """A temporary directory with a fake gh, and the check run against what it answers"""

    def setUp(self):
        self.directory = Path(tempfile.mkdtemp(prefix="check-advisory-repositories-test-"))
        self.addCleanup(shutil.rmtree, self.directory, ignore_errors=True)
        self.answers = self.directory / "gh-answers.json"
        self.calls = self.directory / "gh-calls.txt"
        fake_gh = self.directory / "bin" / "gh"
        fake_gh.parent.mkdir()
        fake_gh.write_text(f"#!{sys.executable}\n{FAKE_GH}", encoding="utf-8")
        fake_gh.chmod(0o755)
        self.environment = dict(os.environ)
        self.environment.update({
            "PATH": f"{fake_gh.parent}{os.pathsep}{os.environ.get('PATH', '')}",
            "FAKE_GH_ANSWERS": str(self.answers),
            "FAKE_GH_CALLS": str(self.calls),
        })

    def answer(self, repositories, advisories_of=None, errors=None):
        """The fake gh lists the repositories (one list per page) and the advisories of each"""
        pages = {REPOSITORIES: repositories}
        for name, found in (advisories_of or {}).items():
            pages[advisories(name)] = [found]
        self.answers.write_text(json.dumps({"pages": pages, "errors": errors or {}}), encoding="utf-8")

    def check(self, environment=None):
        return subprocess.run([sys.executable, "-I", str(SCRIPT)], capture_output=True, text=True,
                              env=self.environment if environment is None else environment,
                              cwd=str(self.directory))

    def asked(self):
        return self.calls.read_text(encoding="utf-8") if self.calls.exists() else ""

    def test_every_repository_with_a_published_advisory_is_listed(self):
        self.answer([[repository(LISTED), repository(OTHER_LISTED), repository(UNLISTED)]],
                    {LISTED: [advisory("published")], OTHER_LISTED: [], UNLISTED: []})
        result = self.check()
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertIn("3 public repositories of astrapi69 asked, 1 with a published advisory, "
                      "none missing from scripts/advisory_repositories.py", result.stdout)

    def test_a_repository_with_a_published_advisory_missing_from_the_list(self):
        self.answer([[repository(LISTED), repository(UNLISTED)]],
                    {LISTED: [advisory("published")], UNLISTED: [advisory("draft"), advisory("published")]})
        result = self.check()
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn(f"{UNLISTED} has a published advisory and is missing from scripts/advisory_repositories.py",
                      result.stdout)
        self.assertIn("2 public repositories of astrapi69 asked, 2 with a published advisory, 1 missing",
                      result.stdout)

    def test_each_missing_repository_is_named(self):
        self.answer([[repository(UNLISTED), repository(SECOND_UNLISTED)]],
                    {UNLISTED: [advisory("published")], SECOND_UNLISTED: [advisory("published")]})
        result = self.check()
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        for name in (UNLISTED, SECOND_UNLISTED):
            self.assertIn(f"{name} has a published advisory and is missing", result.stdout)

    def test_a_withdrawn_advisory_was_published_and_counts(self):
        self.answer([[repository(UNLISTED)]], {UNLISTED: [advisory("withdrawn")]})
        result = self.check()
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn(f"{UNLISTED} has a published advisory and is missing", result.stdout)

    def test_an_advisory_that_was_never_published_does_not_count(self):
        for state in ("draft", "triage", "closed"):
            with self.subTest(state):
                self.answer([[repository(UNLISTED)]], {UNLISTED: [advisory(state)]})
                result = self.check()
                self.assertEqual(0, result.returncode, result.stdout + result.stderr)
                self.assertIn("1 public repository of astrapi69 asked, 0 with a published advisory", result.stdout)

    def test_a_private_repository_is_not_asked(self):
        self.answer([[repository(LISTED), repository(PRIVATE, private=True)]], {LISTED: []})
        result = self.check()
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertNotIn(PRIVATE, self.asked())
        self.assertIn("1 public repository of astrapi69 asked", result.stdout)

    def test_every_page_of_the_listing_is_read(self):
        self.answer([[repository(LISTED)], [repository(UNLISTED)]],
                    {LISTED: [], UNLISTED: [advisory("published")]})
        result = self.check()
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn(f"{UNLISTED} has a published advisory and is missing", result.stdout)

    def test_a_refused_question_fails_and_names_the_endpoint(self):
        self.answer([[repository(LISTED), repository(UNLISTED)]], {LISTED: []}, errors={advisories(UNLISTED): 403})
        result = self.check()
        self.assertEqual(2, result.returncode, result.stdout + result.stderr)
        self.assertIn(advisories(UNLISTED), result.stdout + result.stderr)
        self.assertIn("HTTP 403", result.stdout + result.stderr)

    def test_a_refused_listing_fails(self):
        self.answer([[repository(LISTED)]], {LISTED: []}, errors={REPOSITORIES: 403})
        result = self.check()
        self.assertEqual(2, result.returncode, result.stdout + result.stderr)
        self.assertIn(REPOSITORIES, result.stdout + result.stderr)

    def test_no_public_repository_is_no_green(self):
        for listing in ([[]], [[repository(PRIVATE, private=True)]]):
            with self.subTest(listing):
                self.answer(listing)
                result = self.check()
                self.assertEqual(2, result.returncode, result.stdout + result.stderr)
                self.assertIn("no public repository", result.stdout + result.stderr)

    def test_an_answer_that_is_not_json_fails(self):
        self.answer([[repository(LISTED)]])
        pages = json.loads(self.answers.read_text(encoding="utf-8"))
        pages["pages"][advisories(LISTED)] = ["<html>"]
        self.answers.write_text(json.dumps(pages), encoding="utf-8")
        result = self.check()
        self.assertEqual(2, result.returncode, result.stdout + result.stderr)
        self.assertIn(advisories(LISTED), result.stdout + result.stderr)

    def test_without_a_connection_it_fails(self):
        self.answers.write_text(json.dumps({"offline": True}), encoding="utf-8")
        result = self.check()
        self.assertEqual(2, result.returncode, result.stdout + result.stderr)

    def test_without_gh_it_fails(self):
        environment = dict(self.environment)
        empty = self.directory / "empty"
        empty.mkdir()
        environment["PATH"] = str(empty)
        result = self.check(environment)
        self.assertEqual(2, result.returncode, result.stdout + result.stderr)
        self.assertIn("gh", result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
