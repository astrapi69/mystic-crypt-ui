#!/usr/bin/env python3
"""Tests for private_references.py, the check for references to the private notes (#1103).

Every test makes up its own pattern list in a temporary directory and never reads the maintainer's: a
made-up repository name, a made-up home path and a made-up rule id. The machine's git configuration
is shut out (GIT_CONFIG_GLOBAL, GIT_CONFIG_NOSYSTEM, HOME), so a setting there cannot reach a test.

The check is driven the way its callers drive it: as a program, with git's pre-push lines or Claude
Code's hook input on standard input; the pre-push hook through a real git push to a bare repository
beside the test's own; the tool hook through the command .claude/settings.json gives it.

GitHub is never asked: every sandbox puts a fake gh first on PATH, which answers from a file the test
writes, the way gh 2.46.0 answers (measured 2026-12-07): a found advisory as JSON with exit 0; a 404
with the error body on standard output, "gh: Not Found (HTTP 404)" on standard error and exit 1; no
connection with nothing on standard output, the URL on standard error and exit 1. Without that file
it answers as without a connection, so a test that asks GitHub unexpectedly fails visibly.

Run: python3 scripts/private_references_test.py
"""

import io
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCRIPT = ROOT / "scripts" / "private_references.py"
SETTINGS = ROOT / ".claude" / "settings.json"
VARIABLE = "MYSTIC_CRYPT_PRIVATE_REFERENCES"
GIT_KEY = "mysticcrypt.privateReferences"
ZERO = "0" * 40

# made up for the tests: none of it names anything real
PATTERNS = "\n".join([
    "# a made-up list",
    "private-scratchbook",
    "/home/someone/",
    r"\bQX-9\d\d\b",
    "",
])
REPOSITORY_LINE, HOME_LINE, RULE_LINE = 2, 3, 4

# made up too: the shape of a GitHub advisory id, naming no advisory. Built at run time, so that this
# file carries no advisory id: the check refuses a pushed line with an id GitHub does not know
ADVISORY = "-".join(("GHSA", "abcd", "efgh", "2345"))
# the hyphen as a percent escape, built so that this file holds no such text (the check refuses one)
ESCAPED_HYPHEN = "%" + "2D"
# the other public repositories of astrapi69 that had an advisory on 2026-12-08: 8 of 363 had one, four of
# them outside the five the check first asked (gh api repos/astrapi69/<name>/security-advisories for every public
# repository); and the two that published their first later: lethenon on 2026-12-29 and xml-base on 2027-01-01
OUTSIDE_THE_FIRST_FIVE = ("lethenon", "adaptive-learner", "bibliogon", "gson-extensions", "xstream-extensions",
                          "xml-base")
# the repositories whose own advisories the check asks about, in its order
FAMILY = ("mystic-crypt-ui", "mystic-crypt", "crypt-data", "crypt-api", "randomizer") + OUTSIDE_THE_FIRST_FIVE

FAKE_GH = '''
import json, os, sys
arguments = sys.argv[1:]
with open(os.environ["FAKE_GH_CALLS"], "a", encoding="utf-8") as calls:
    calls.write(" ".join(arguments) + "\\n")
endpoint = arguments[1] if len(arguments) > 1 and arguments[0] == "api" else None
try:
    with open(os.environ["FAKE_GH_ANSWERS"], encoding="utf-8") as handle:
        answers = json.load(handle)
except FileNotFoundError:
    answers = {"offline": True}
if answers.get("logged_out"):
    print("To get started with GitHub CLI, please run:  gh auth login", file=sys.stderr)
    sys.exit(4)
if answers.get("offline") or endpoint is None:
    print(f'Get "https://api.github.com/{endpoint}": dial tcp: connect: connection refused', file=sys.stderr)
    sys.exit(1)
if endpoint in answers.get("errors", {}):
    print(f"gh: Forbidden (HTTP {answers['errors'][endpoint]})", file=sys.stderr)
    sys.exit(1)
if endpoint in answers.get("found", {}):
    print(json.dumps(answers["found"][endpoint]))
    sys.exit(0)
print(json.dumps({"message": "Not Found", "status": "404"}))
print("gh: Not Found (HTTP 404)", file=sys.stderr)
sys.exit(1)
'''


def global_advisory(advisory_id=ADVISORY):
    return f"advisories/{advisory_id}"


def repository_advisory(repository, advisory_id=ADVISORY):
    return f"repos/astrapi69/{repository}/security-advisories/{advisory_id}"


# made up: a third party's repository, whose advisory the global database does not list
THIRD_PARTY = "someone/some-action"


def third_party_advisory(owner_and_name, advisory_id=ADVISORY):
    return f"repos/{owner_and_name}/security-advisories/{advisory_id}"


def advisory_url(owner_and_name, advisory_id=ADVISORY):
    return f"https://github.com/{owner_and_name}/security/advisories/{advisory_id}"


def repository(owner_and_name):
    return f"repos/{owner_and_name}"


# a withdrawn advisory was published, so it is public: it passes (the maintainer, 2026-12-07)
PUBLISHED = {
    "published in the global advisory database": {
        global_advisory(): {"published_at": "2026-11-01T00:00:00Z", "withdrawn_at": None}},
    "published by a repository of the family": {repository_advisory("mystic-crypt"): {"state": "published"}},
    "withdrawn from the global advisory database": {
        global_advisory(): {"published_at": "2026-11-01T00:00:00Z", "withdrawn_at": "2026-11-02T00:00:00Z"}},
    "withdrawn by a repository of the family": {repository_advisory("crypt-api"): {"state": "withdrawn"}},
}

DRAFT = {repository_advisory("mystic-crypt-ui"): {"state": "draft"}}

# made up: one private and one public repository, as gh api repos/<owner>/<name> answers for them
PRIVATE_REPOSITORY, PUBLIC_REPOSITORY = "someone/private-lab", "someone/public-project"
VISIBILITY = {repository(PRIVATE_REPOSITORY): {"private": True, "visibility": "private"},
              repository(PUBLIC_REPOSITORY): {"private": False, "visibility": "public"}}
LET_THROUGH = "1 advisory id named, 1 not published and let through: the target is a private repository"

# the marker a file carries that stays private until its advisory is published, built at run time like ADVISORY, so
# that this file carries no line that holds it: the check refuses a pushed comment line with it
MARKER = "-".join(("private", "until", "advisory"))
MARKED = "the marker of a file kept private until its advisory is published"
MARKED_LET_THROUGH = "1 marked line let through: the target is a private repository"

NOT_PUBLISHED = {
    "a draft": ({"found": DRAFT}, "a draft"),
    "in triage": ({"found": {repository_advisory("crypt-data"): {"state": "triage"}}}, "in triage"),
    "closed": ({"found": {repository_advisory("mystic-crypt-ui"): {"state": "closed"}}}, "closed"),
    "unknown": ({"found": {}}, "unknown"),
    "without a network": ({"offline": True}, "cannot be asked"),
    "gh not logged in": ({"logged_out": True}, "cannot be asked: gh is not logged in"),
    "GitHub refusing every request": (
        {"errors": {endpoint: 403 for endpoint in
                    [global_advisory()] + [repository_advisory(repository) for repository in FAMILY]}},
        "cannot be asked: GitHub answered HTTP 403"),
}


def push_line(branch, local_sha, remote_sha):
    return f"refs/heads/{branch} {local_sha} refs/heads/{branch} {remote_sha}\n"


def matcher_matches(matcher, tool_name):
    """Claude Code's rule for a hook matcher (hooks reference, "Matcher patterns"): "*", "" or none
    matches every tool; one of only letters, digits, "_", "-", spaces, "," and "|" is a list of exact
    names; anything else is a JavaScript regular expression, tested unanchored"""
    if matcher in ("", "*"):
        return True
    if re.fullmatch(r"[A-Za-z0-9_\- ,|]*", matcher):
        return tool_name in {name.strip() for name in re.split(r"[|,]", matcher)}
    return re.search(matcher, tool_name) is not None


class Sandbox(unittest.TestCase):
    """A temporary directory, a made-up pattern list in it, and an environment the machine cannot reach"""

    def setUp(self):
        self.directory = Path(tempfile.mkdtemp(prefix="private-references-test-"))
        self.addCleanup(shutil.rmtree, self.directory, ignore_errors=True)
        self.patterns = self.write("patterns.txt", PATTERNS)
        self.global_config = self.write("gitconfig", "")
        self.answers = self.directory / "gh-answers.json"
        self.calls = self.directory / "gh-calls.txt"
        fake_gh = self.write("bin/gh", f"#!{sys.executable}\n{FAKE_GH}")
        fake_gh.chmod(0o755)
        # CLAUDE_PROJECT_DIR too: the tool hook reads the git config of that checkout
        self.environment = {key: value for key, value in os.environ.items()
                            if key not in (VARIABLE, "CLAUDE_PROJECT_DIR") and not key.startswith("GIT_")}
        self.environment.update({
            "HOME": str(self.directory),
            "PATH": f"{fake_gh.parent}{os.pathsep}{os.environ.get('PATH', '')}",
            "FAKE_GH_ANSWERS": str(self.answers),
            "FAKE_GH_CALLS": str(self.calls),
            "GIT_CONFIG_GLOBAL": str(self.global_config),
            "GIT_CONFIG_NOSYSTEM": "1",
            "GIT_AUTHOR_NAME": "Test Person",
            "GIT_AUTHOR_EMAIL": "test@example.invalid",
            "GIT_COMMITTER_NAME": "Test Person",
            "GIT_COMMITTER_EMAIL": "test@example.invalid",
        })

    def answer(self, answers):
        """What the fake gh answers from now on, and a fresh log of what it is asked"""
        self.answers.write_text(json.dumps(answers), encoding="utf-8")
        self.calls.unlink(missing_ok=True)

    def gh_calls(self):
        return self.calls.read_text(encoding="utf-8").splitlines() if self.calls.exists() else []

    def write(self, name, text):
        path = self.directory / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
        return path

    def named(self, path=None):
        """The environment with the variable naming a list, this sandbox's own when none is given"""
        environment = dict(self.environment)
        environment[VARIABLE] = str(path or self.patterns)
        return environment

    def check(self, arguments, stdin="", environment=None, cwd=None):
        return subprocess.run([sys.executable, "-I", str(SCRIPT), *arguments], input=stdin,
                              capture_output=True, text=True,
                              env=self.named() if environment is None else environment,
                              cwd=str(cwd or self.directory))


class Repository:
    """A throwaway git repository in a sandbox, with a bare repository beside it as its remote"""

    def __init__(self, sandbox):
        self.sandbox = sandbox
        self.work = sandbox.directory / "work"
        self.remote = sandbox.directory / "remote.git"
        self.git_in(sandbox.directory, "init", "-q", "--bare", str(self.remote))
        self.git_in(sandbox.directory, "init", "-q", "-b", "main", str(self.work))
        self.git("remote", "add", "origin", str(self.remote))

    def git_in(self, cwd, *arguments):
        result = subprocess.run(["git", *arguments], cwd=str(cwd), capture_output=True, text=True,
                                env=self.sandbox.environment)
        if result.returncode:
            raise AssertionError(f"git {' '.join(arguments)} failed: {result.stderr}")
        return result.stdout.strip()

    def git(self, *arguments):
        return self.git_in(self.work, *arguments)

    def commit(self, files, message="a change"):
        """Writes the files (None deletes one), commits them and returns the commit"""
        for name, text in files.items():
            path = self.work / name
            if text is None:
                path.unlink()
            else:
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(text, encoding="utf-8")
        self.git("add", "-A", "--", *files)
        self.git("commit", "-q", "-m", message)
        return self.git("rev-parse", "HEAD")

    def publish(self, branch="main"):
        """Pushes HEAD without a hook and fetches, so its commits are on the remote and known to be"""
        self.git("push", "-q", "origin", f"HEAD:refs/heads/{branch}")
        self.git("fetch", "-q", "origin")

    def on_remote(self, branch):
        return subprocess.run(["git", "--git-dir", str(self.remote), "rev-parse", "--verify", "-q",
                               f"refs/heads/{branch}"], capture_output=True,
                              env=self.sandbox.environment).returncode == 0


class SettingTest(Sandbox):
    """Where the list comes from, and what happens when it cannot be had"""

    def setUp(self):
        super().setUp()
        self.repository = Repository(self)
        base = self.repository.commit({"README.md": "a project\n"})
        self.repository.publish()
        head = self.repository.commit({"notes.md": "see private-scratchbook/coding/x.md\n"})
        self.lines = push_line("main", head, base)

    def push_check(self, environment):
        return self.check(["--push", "origin", str(self.repository.remote)], self.lines, environment,
                          self.repository.work)

    def test_without_a_setting_the_push_is_refused_and_says_how_to_name_the_list_or_switch_it_off(self):
        result = self.push_check(self.environment)
        self.assertEqual(1, result.returncode, "a check that cannot check does not report green")
        self.assertIn("push refused, no pattern list is named", result.stderr)
        self.assertIn(VARIABLE, result.stderr)
        self.assertIn(GIT_KEY, result.stderr)
        self.assertIn("none", result.stderr)

    def test_none_in_the_variable_switches_the_check_off_and_says_so(self):
        result = self.push_check(self.named("none"))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn(f"not checked, switched off: the variable {VARIABLE} is none", result.stderr)
        self.assertNotIn("none found", result.stderr)

    def test_none_in_the_git_config_key_switches_the_check_off_and_says_so(self):
        self.repository.git("config", "--file", str(self.global_config), GIT_KEY, "none")
        result = self.push_check(self.environment)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn(f"not checked, switched off: the git config key {GIT_KEY} is none", result.stderr)

    def test_a_list_that_cannot_be_read_refuses_the_push_without_printing_its_path(self):
        missing = self.directory / "missing.txt"
        result = self.push_check(self.named(missing))
        self.assertEqual(1, result.returncode, "a check that cannot check does not report green")
        self.assertIn("cannot be read", result.stderr)
        self.assertIn(VARIABLE, result.stderr)
        self.assertNotIn(str(missing), result.stderr, "the message may land in a public text")

    def test_a_list_without_a_pattern_refuses_the_push(self):
        empty = self.write("empty.txt", "# only a comment\n\n   \n")
        result = self.push_check(self.named(empty))
        self.assertEqual(1, result.returncode)
        self.assertIn("no pattern", result.stderr)

    def test_a_pattern_that_is_no_regular_expression_refuses_the_push_and_names_its_line(self):
        broken = self.write("broken.txt", "# a comment\nprivate-(scratchbook\n")
        result = self.push_check(self.named(broken))
        self.assertEqual(1, result.returncode)
        self.assertIn("line 2", result.stderr)
        self.assertNotIn("private-(scratchbook", result.stderr)

    def test_the_git_config_key_names_the_list_when_the_variable_is_not_set(self):
        self.repository.git("config", "--file", str(self.global_config), GIT_KEY, str(self.patterns))
        result = self.push_check(self.environment)
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn("notes.md line 1", result.stderr)

    def test_the_variable_wins_over_the_git_config_key(self):
        self.repository.git("config", "--file", str(self.global_config), GIT_KEY,
                            str(self.directory / "missing.txt"))
        clean = self.write("clean.txt", "nothing-here-matches\n")
        result = self.push_check(self.named(clean))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("none found", result.stderr)


class PushTest(Sandbox):
    """--push: the added lines and the message of every commit a push adds"""

    def setUp(self):
        super().setUp()
        self.repository = Repository(self)
        self.base = self.repository.commit({"README.md": "a project\n"})
        self.repository.publish()

    def push(self, lines):
        return self.check(["--push", "origin", str(self.repository.remote)], lines, cwd=self.repository.work)

    def test_an_added_line_that_names_the_private_notes_refuses_the_push_naming_commit_file_and_line(self):
        head = self.repository.commit({"docs/notes.md": "first line\nsee private-scratchbook/coding/x.md\n"})
        result = self.push(push_line("main", head, self.base))
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn(f"commit {head[:12]} docs/notes.md line 2", result.stderr)
        self.assertIn(f"pattern on line {REPOSITORY_LINE} of the list", result.stderr)
        self.assertNotIn("private-scratchbook", result.stderr, "a finding names where, never what")

    def test_every_pattern_of_the_list_is_searched_in_every_added_line(self):
        head = self.repository.commit({"a.md": "fine\nunder /home/someone/dev\nas QX-917 says\n"})
        result = self.push(push_line("main", head, self.base))
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn(f"a.md line 2: pattern on line {HOME_LINE} of the list", result.stderr)
        self.assertIn(f"a.md line 3: pattern on line {RULE_LINE} of the list", result.stderr)
        self.assertNotIn("a.md line 1", result.stderr)

    def test_a_removed_line_that_names_the_private_notes_is_no_finding(self):
        dirty = self.repository.commit({"notes.md": "keep\nprivate-scratchbook\n"})
        self.repository.publish()
        clean = self.repository.commit({"notes.md": "keep\n"})
        result = self.push(push_line("main", clean, dirty))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("0 added lines and 1 commit message checked against 3 patterns, none found", result.stderr)

    def test_a_commit_message_that_names_the_private_notes_refuses_the_push(self):
        head = self.repository.commit({"a.md": "fine\n"}, message="a subject\n\nas QX-917 asks")
        result = self.push(push_line("main", head, self.base))
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn(f"commit {head[:12]} message line 3: pattern on line {RULE_LINE}", result.stderr)

    def test_a_new_branch_is_checked_from_where_it_leaves_what_the_remote_has(self):
        # a text the remote already carries is not the push's doing
        self.repository.commit({"old.md": "private-scratchbook\n"})
        self.repository.publish()
        head = self.repository.commit({"a.md": "fine\n"})
        result = self.push(push_line("feature/x", head, ZERO))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("1 added line and 1 commit message checked", result.stderr)

    def test_a_deleted_branch_has_nothing_to_check(self):
        result = self.push(f"(delete) {ZERO} refs/heads/feature/x {self.base}\n")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("nothing to check", result.stderr)

    def test_a_clean_push_says_what_it_checked(self):
        self.repository.commit({"a.md": "one\n"})
        head = self.repository.commit({"b.md": "two\nthree\n"})
        result = self.push(push_line("main", head, self.base))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("3 added lines and 2 commit messages checked against 3 patterns, none found",
                      result.stderr)

    def merge_from_a_published_branch(self):
        """feature/x, with a commit of its own, merging a branch the remote has, which names the notes"""
        self.repository.git("checkout", "-q", "-b", "other")
        self.repository.commit({"other.md": "private-scratchbook\n"})
        self.repository.publish("other")
        self.repository.git("checkout", "-q", "-b", "feature/x", "main")
        self.repository.commit({"a.md": "fine\n"})

    def test_a_merge_is_checked_for_what_it_adds_beyond_its_parents(self):
        self.merge_from_a_published_branch()
        self.repository.git("merge", "-q", "--no-edit", "origin/other")
        head = self.repository.git("rev-parse", "HEAD")
        result = self.push(push_line("feature/x", head, ZERO))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("1 added line and 2 commit messages checked", result.stderr)

    def test_a_line_a_merge_adds_beyond_its_parents_is_found(self):
        self.merge_from_a_published_branch()
        self.repository.git("merge", "-q", "--no-commit", "--no-ff", "origin/other")
        (self.repository.work / "README.md").write_text("a project\nsee /home/someone/x\n", encoding="utf-8")
        self.repository.git("add", "--", "README.md")
        self.repository.git("commit", "-q", "-m", "a merge")
        head = self.repository.git("rev-parse", "HEAD")
        result = self.push(push_line("feature/x", head, ZERO))
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn(f"commit {head[:12]} README.md line 2: pattern on line {HOME_LINE}", result.stderr)
        self.assertNotIn("other.md", result.stderr, "what the remote has is not checked again")

    def test_a_commit_message_that_names_an_advisory_in_draft_refuses_the_push(self):
        self.answer({"found": {repository_advisory("mystic-crypt-ui"): {"state": "draft"}}})
        head = self.repository.commit({"a.md": "fine\n"}, message=f"a subject\n\nthe fix of {ADVISORY}")
        result = self.push(push_line("main", head, self.base))
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn(f"commit {head[:12]} message line 3: an advisory id, a draft", result.stderr)
        self.assertNotIn(ADVISORY, result.stderr, "an unpublished id stays out of the message")

    def test_an_added_line_that_names_a_published_advisory_goes_through_and_says_so(self):
        self.answer({"found": PUBLISHED["published by a repository of the family"]})
        head = self.repository.commit({"CHANGELOG.md": f"- the fix of {ADVISORY}\n"})
        result = self.push(push_line("main", head, self.base))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("1 added line and 1 commit message checked against 3 patterns, none found, "
                      "1 advisory id named and published", result.stderr)

    def push_to(self, url, lines):
        return self.check(["--push", "origin", url], lines, cwd=self.repository.work)

    def test_an_unpublished_advisory_passes_only_where_the_remote_is_a_private_repository(self):
        head = self.repository.commit({"a.md": "fine\n"}, message=f"a subject\n\nthe fix of {ADVISORY}")
        refused = f"commit {head[:12]} message line 3: an advisory id, a draft"
        for case, url, answers, code, expected in (
                ("a private repository over ssh", f"git@github.com:{PRIVATE_REPOSITORY}.git",
                 {"found": {**DRAFT, **VISIBILITY}}, 0, LET_THROUGH),
                ("a private repository over https", f"https://github.com/{PRIVATE_REPOSITORY}",
                 {"found": {**DRAFT, **VISIBILITY}}, 0, LET_THROUGH),
                ("a public repository", f"git@github.com:{PUBLIC_REPOSITORY}.git",
                 {"found": {**DRAFT, **VISIBILITY}}, 1, refused),
                ("a repository GitHub does not show", "git@github.com:someone/not-shown.git",
                 {"found": {**DRAFT, **VISIBILITY}}, 1,
                 f"{refused}; whether the target is private cannot be told: GitHub does not show it"),
                ("a repository GitHub refuses to say anything about", f"git@github.com:{PRIVATE_REPOSITORY}.git",
                 {"found": DRAFT, "errors": {repository(PRIVATE_REPOSITORY): 403}}, 1,
                 f"{refused}; whether the target is private cannot be told: GitHub answered HTTP 403"),
                ("a remote that is no GitHub repository", str(self.repository.remote),
                 {"found": {**DRAFT, **VISIBILITY}}, 1,
                 f"{refused}; whether the target is private cannot be told: the remote is no GitHub repository"),
                ("a host whose name only ends in github.com", f"git@notgithub.com:{PRIVATE_REPOSITORY}.git",
                 {"found": {**DRAFT, **VISIBILITY}}, 1,
                 f"{refused}; whether the target is private cannot be told: the remote is no GitHub repository")):
            with self.subTest(case):
                self.answer(answers)
                result = self.push_to(url, push_line("main", head, self.base))
                self.assertEqual(code, result.returncode, result.stderr)
                self.assertIn(expected, result.stderr)
                self.assertNotIn(ADVISORY, result.stderr)

    def test_a_published_advisory_asks_nothing_about_the_remote(self):
        self.answer({"found": {**PUBLISHED["published in the global advisory database"], **VISIBILITY}})
        head = self.repository.commit({"a.md": f"the fix of {ADVISORY}\n"})
        result = self.push_to(f"git@github.com:{PUBLIC_REPOSITORY}.git", push_line("main", head, self.base))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual([f"api {global_advisory()}"], self.gh_calls())

    def test_the_remote_is_asked_about_once_per_push(self):
        self.answer({"found": {**DRAFT, **VISIBILITY}})
        self.repository.commit({"a.md": f"the fix of {ADVISORY}\n"}, message=f"names {ADVISORY.lower()} too")
        head = self.repository.commit({"b.md": f"and {ADVISORY} again\n"})
        result = self.push_to(f"git@github.com:{PRIVATE_REPOSITORY}.git", push_line("main", head, self.base))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(1, self.gh_calls().count(f"api {repository(PRIVATE_REPOSITORY)}"))

    def test_a_comment_line_with_the_marker_passes_only_where_the_remote_is_a_private_repository(self):
        head = self.repository.commit(
            {"src/RegressionTest.java": f"package a;\n\n// {MARKER}\nclass RegressionTest {{}}\n"})
        refused = f"commit {head[:12]} src/RegressionTest.java line 3: {MARKED}"
        for case, url, code, expected in (
                ("a private repository", f"git@github.com:{PRIVATE_REPOSITORY}.git", 0,
                 f"4 added lines and 1 commit message checked against 3 patterns, none found, no advisory id named, "
                 f"{MARKED_LET_THROUGH}"),
                ("a public repository", f"git@github.com:{PUBLIC_REPOSITORY}.git", 1, refused),
                ("a remote that is no GitHub repository", str(self.repository.remote), 1,
                 f"{refused}; whether the target is private cannot be told: the remote is no GitHub repository")):
            with self.subTest(case):
                self.answer({"found": VISIBILITY})
                result = self.push_to(url, push_line("main", head, self.base))
                self.assertEqual(code, result.returncode, result.stderr)
                self.assertIn(expected, result.stderr)

    def test_the_marker_is_found_after_every_comment_sign_and_in_any_case(self):
        self.answer({"found": VISIBILITY})
        for number, (case, line) in enumerate((
                ("//", f"// {MARKER}"), ("#", f"# {MARKER}"), ("a Javadoc line", f" * {MARKER}"),
                ("/*", f"/* {MARKER} */"), ("<!--", f"<!-- {MARKER} -->"), ("--", f"-- {MARKER}"),
                ("indented, in upper case, with a reason after it", f"\t// {MARKER.upper()}: until its fix is out"))):
            with self.subTest(case):
                head = self.repository.commit({f"marked-{number}.txt": f"{line}\n"})
                result = self.push_to(f"git@github.com:{PUBLIC_REPOSITORY}.git", push_line("main", head, self.base))
                self.assertEqual(1, result.returncode, result.stderr)
                self.assertIn(f"marked-{number}.txt line 1: {MARKED}", result.stderr)

    def test_the_marker_named_inside_a_sentence_is_no_finding_and_asks_nothing_about_the_remote(self):
        self.answer({"found": VISIBILITY})
        head = self.repository.commit({"docs/development.md": f"A test kept private starts with `// {MARKER}`.\n"})
        result = self.push_to(f"git@github.com:{PUBLIC_REPOSITORY}.git", push_line("main", head, self.base))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertNotIn(f"api {repository(PUBLIC_REPOSITORY)}", self.gh_calls())


class FileTest(Sandbox):
    """--file: a text before it is sent, for example a body file before gh"""

    def test_a_file_that_names_the_private_notes_is_a_finding(self):
        body = self.write("body.md", "A title\n\nsee private-scratchbook\n")
        result = self.check(["--file", str(body)])
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn(f"{body} line 3: pattern on line {REPOSITORY_LINE}", result.stderr)

    def test_a_file_with_the_marker_is_a_finding_since_a_file_has_no_target(self):
        body = self.write("RegressionTest.java", f"// {MARKER}\nclass RegressionTest {{}}\n")
        result = self.check(["--file", str(body)])
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn(f"{body} line 1: {MARKED}", result.stderr)

    def test_a_clean_file_says_how_much_it_checked(self):
        body = self.write("body.md", "A title\n\nnothing private\n")
        result = self.check(["--file", str(body)])
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("1 file of 3 lines checked against 3 patterns, none found", result.stderr)

    def test_a_file_that_cannot_be_read_is_refused(self):
        result = self.check(["--file", str(self.directory / "missing.md")])
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn("cannot be read", result.stderr)

    def test_without_a_setting_a_file_is_refused(self):
        body = self.write("body.md", "nothing private\n")
        result = self.check(["--file", str(body)], environment=self.environment)
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn("refused, no pattern list is named", result.stderr)

    def test_none_switches_the_check_of_a_file_off_and_asks_github_nothing(self):
        body = self.write("body.md", f"see private-scratchbook and {ADVISORY}\n")
        result = self.check(["--file", str(body)], environment=self.named("none"))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("not checked, switched off", result.stderr)
        self.assertEqual([], self.gh_calls())


class AdvisoryTest(Sandbox):
    """A GitHub advisory id passes only when its advisory is published, which gh is asked (#1103)"""

    def check_body(self, text):
        self.body = self.write("body.md", f"A title\n\n{text}\n")
        return self.check(["--file", str(self.body)])

    def test_an_id_whose_advisory_is_published_passes_and_says_so(self):
        for case, advisories in PUBLISHED.items():
            with self.subTest(case):
                self.answer({"found": advisories})
                result = self.check_body(f"fixed in {ADVISORY}")
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertIn("1 file of 3 lines checked against 3 patterns, none found, "
                              "1 advisory id named and published", result.stderr)

    def test_an_id_whose_advisory_is_not_published_is_refused_with_the_reason_and_without_the_id(self):
        for case, (answers, reason) in NOT_PUBLISHED.items():
            with self.subTest(case):
                self.answer(answers)
                result = self.check_body(f"fixed in {ADVISORY}")
                self.assertEqual(1, result.returncode, result.stderr)
                self.assertIn(f"{self.body} line 3: an advisory id, {reason}", result.stderr)
                self.assertNotIn(ADVISORY.lower(), result.stderr.lower(), "an unpublished id stays out")

    def test_an_unknown_id_is_refused_and_the_refusal_says_how_to_name_a_third_partys_advisory(self):
        """GitHub's global database does not hold every published repository advisory, so a third party's
        can be unknown here: the refusal stays, and says how to name such an advisory instead (the
        maintainer's decision of 2026-12-11)"""
        self.answer({"found": {}})
        result = self.check_body(f"fixed in {ADVISORY}")
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn(f"{self.body} line 3: an advisory id, unknown to GitHub's advisory database and to the "
                      "family's repositories; a third party's advisory the global database does not hold is "
                      "unknown here too: name it without its id, or link the list "
                      "https://github.com/OWNER/REPO/security/advisories rather than the advisory's own page, "
                      "whose address carries the id; one of the family's own that is not published is neither "
                      "named nor hinted at\n", result.stderr)

    def test_an_id_is_refused_when_gh_is_not_installed(self):
        environment = self.named()
        environment["PATH"] = str(self.directory / "empty")
        (self.directory / "empty").mkdir()
        result = self.check(["--file", str(self.write("body.md", f"fixed in {ADVISORY}\n"))],
                            environment=environment)
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn("an advisory id, cannot be asked: gh is not installed", result.stderr)

    def test_without_a_network_github_is_asked_once_and_the_message_names_no_url_of_the_id(self):
        self.answer({"offline": True})
        result = self.check_body(f"fixed in {ADVISORY}")
        self.assertIn("cannot be asked: GitHub did not answer", result.stderr)
        self.assertNotIn("api.github.com", result.stderr)
        self.assertEqual([f"api {global_advisory()}"], self.gh_calls(), "the next call would fail the same way")

    def test_the_answer_of_a_repository_wins_over_an_error_of_another(self):
        for advisory, expected_code, expected in (
                ({"state": "draft"}, 1, "an advisory id, a draft"),
                ({"state": "published"}, 0, "1 advisory id named and published")):
            with self.subTest(state=advisory["state"]):
                self.answer({"errors": {global_advisory(): 403, repository_advisory("mystic-crypt-ui"): 403},
                             "found": {repository_advisory("crypt-api"): advisory}})
                result = self.check_body(f"fixed in {ADVISORY}")
                self.assertEqual(expected_code, result.returncode, result.stderr)
                self.assertIn(expected, result.stderr)

    def test_the_repositories_are_asked_in_order_until_one_knows_the_id(self):
        self.answer({"found": {repository_advisory("crypt-data"): {"state": "published"}}})
        self.assertEqual(0, self.check_body(f"fixed in {ADVISORY}").returncode)
        self.assertEqual([f"api {global_advisory()}"] + [f"api {repository_advisory(repository)}"
                                                         for repository in FAMILY[:3]], self.gh_calls())

    def test_a_published_advisory_of_a_repository_outside_the_first_five(self):
        """A published advisory passes whichever public repository of astrapi69 with advisories published
        it, not only one of the five the check started with"""
        for name in OUTSIDE_THE_FIRST_FIVE:
            with self.subTest(name):
                self.answer({"found": {repository_advisory(name): {"state": "published"}}})
                result = self.check_body(f"fixed in {ADVISORY}")
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertIn("1 advisory id named and published", result.stderr)

    def test_an_id_is_found_in_any_case_and_inside_an_advisory_url(self):
        self.answer(NOT_PUBLISHED["a draft"][0])
        for text in (f"fixed in {ADVISORY.upper()}", f"fixed in {ADVISORY.lower()}",
                     f"see https://github.com/astrapi69/mystic-crypt-ui/security/advisories/{ADVISORY}"):
            with self.subTest(text=text):
                result = self.check_body(text)
                self.assertEqual(1, result.returncode, result.stderr)
                self.assertIn("an advisory id, a draft", result.stderr)

    def third_party_advisory(self, state, repository_name=THIRD_PARTY):
        return {third_party_advisory(repository_name): {"state": state}}

    def test_a_url_names_the_one_repository_asked_and_a_published_state_passes(self):
        for state in ("published", "withdrawn"):
            with self.subTest(state):
                self.answer({"found": self.third_party_advisory(state)})
                result = self.check_body(f"see {advisory_url(THIRD_PARTY)}")
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertIn("1 advisory id named and published", result.stderr)
                self.assertEqual([f"api {third_party_advisory(THIRD_PARTY)}"], self.gh_calls(),
                                 "only the repository of the URL is asked, not the global database")

    def test_a_url_of_a_family_repository_asks_that_repository_only(self):
        self.answer({"found": {repository_advisory("crypt-api"): {"state": "published"}}})
        result = self.check_body(f"see {advisory_url('astrapi69/crypt-api')}")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual([f"api {repository_advisory('crypt-api')}"], self.gh_calls())

    def test_the_same_id_bare_is_refused_where_the_url_passes(self):
        self.answer({"found": self.third_party_advisory("published")})
        self.assertEqual(0, self.check_body(f"see {advisory_url(THIRD_PARTY)}").returncode)
        self.answer({"found": self.third_party_advisory("published")})
        result = self.check_body(f"see {ADVISORY}")
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn("an advisory id, unknown to GitHub's advisory database", result.stderr)
        self.assertNotIn(f"api {third_party_advisory(THIRD_PARTY)}", self.gh_calls(),
                         "a bare id keeps today's endpoints")

    def test_a_url_whose_repository_does_not_know_the_id_is_refused(self):
        self.answer({"found": {global_advisory(): {"published_at": "2026-11-01T00:00:00Z"},
                              repository_advisory("mystic-crypt"): {"state": "published"}}})
        result = self.check_body(f"see {advisory_url(THIRD_PARTY)}")
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn("an advisory id, unknown to the repository its URL names", result.stderr)
        self.assertEqual([f"api {third_party_advisory(THIRD_PARTY)}"], self.gh_calls(),
                         "no other endpoint rescues a URL that its repository answers 404 to")

    def test_a_url_whose_advisory_is_not_published_is_refused_with_the_reason_and_without_the_id(self):
        for state, reason in (("draft", "a draft"), ("triage", "in triage"), ("closed", "closed"),
                              ("something-new", "in the state something-new")):
            with self.subTest(state):
                self.answer({"found": self.third_party_advisory(state)})
                result = self.check_body(f"see {advisory_url(THIRD_PARTY)}")
                self.assertEqual(1, result.returncode, result.stderr)
                self.assertIn(f"{self.body} line 3: an advisory id, {reason}", result.stderr)
                self.assertNotIn(ADVISORY.lower(), result.stderr.lower(), "an unpublished id stays out")

    def test_a_url_whose_advisory_cannot_be_asked_is_refused(self):
        endpoint = third_party_advisory(THIRD_PARTY)
        for case, (answers, reason) in {
                "without a network": ({"offline": True}, "cannot be asked: GitHub did not answer"),
                "gh not logged in": ({"logged_out": True}, "cannot be asked: gh is not logged in"),
                "an HTTP error": ({"errors": {endpoint: 403}}, "cannot be asked: GitHub answered HTTP 403"),
                "a rate limit": ({"errors": {endpoint: 429}}, "cannot be asked: GitHub answered HTTP 429"),
        }.items():
            with self.subTest(case):
                self.answer(answers)
                result = self.check_body(f"see {advisory_url(THIRD_PARTY)}")
                self.assertEqual(1, result.returncode, result.stderr)
                self.assertIn(f"an advisory id, {reason}", result.stderr)
                self.assertNotIn(ADVISORY.lower(), result.stderr.lower())

    def test_a_malformed_url_is_refused_and_asks_github_nothing(self):
        published_everywhere = {"found": {global_advisory(): {"published_at": "2026-11-01T00:00:00Z"},
                                          repository_advisory("mystic-crypt"): {"state": "published"},
                                          third_party_advisory(THIRD_PARTY): {"state": "published"}}}
        tail = f"/security/advisories/{ADVISORY}"
        for case, url in {
                "an owner with an underscore": f"https://github.com/some_one/repo{tail}",
                "an owner with a dollar sign": f"https://github.com/some$one/repo{tail}",
                "an owner that starts with a hyphen": f"https://github.com/-someone/repo{tail}",
                "an owner that ends with a hyphen": f"https://github.com/someone-/repo{tail}",
                "an owner of 40 characters": f"https://github.com/{'a' * 40}/repo{tail}",
                "a repository with a dollar sign": f"https://github.com/someone/re$po{tail}",
                "a repository with an encoded slash": f"https://github.com/someone/a%2Fb{tail}",
                "a repository that is ..": f"https://github.com/someone/..{tail}",
                "a repository that is .": f"https://github.com/someone/.{tail}",
                "a repository of 101 characters": f"https://github.com/someone/{'r' * 101}{tail}",
                "no repository": f"https://github.com/someone{tail}",
                "an extra path segment": f"https://github.com/someone/repo/extra{tail}",
                "a query in the repository": f"https://github.com/someone/repo?x=1{tail}",
                "http instead of https": f"http://github.com/someone/repo{tail}",
        }.items():
            with self.subTest(case):
                self.answer(published_everywhere)
                result = self.check_body(f"see {url}")
                self.assertEqual(1, result.returncode, result.stderr)
                self.assertIn(f"{self.body} line 3: an advisory id, named by a malformed advisory URL",
                              result.stderr)
                self.assertNotIn(ADVISORY.lower(), result.stderr.lower())
                self.assertEqual([], self.gh_calls(), "a malformed URL is not asked, nor its id as a bare one")

    def test_a_url_of_another_host_is_no_advisory_url_and_its_id_is_checked_bare(self):
        self.answer({"found": self.third_party_advisory("published")})
        result = self.check_body(f"see https://example.org/someone/some-action/security/advisories/{ADVISORY}")
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertEqual([f"api {global_advisory()}"] + [f"api {repository_advisory(name)}" for name in FAMILY],
                         self.gh_calls())

    def test_an_id_named_bare_and_as_a_url_passes_only_when_both_do(self):
        published_url = self.third_party_advisory("published")
        bare_published = {global_advisory(): {"published_at": "2026-11-01T00:00:00Z"}}
        for case, found, expected in (
                ("the URL passes, the bare id is unknown", published_url, 1),
                ("the bare id passes, the URL's repository answers a draft",
                 {**bare_published, **self.third_party_advisory("draft")}, 1),
                ("the bare id passes, the URL's repository does not know the id", bare_published, 1),
                ("both pass", {**bare_published, **published_url}, 0)):
            for order in ("the bare id first", "the URL first"):
                with self.subTest(case=case, order=order):
                    mention = f"{ADVISORY} and {advisory_url(THIRD_PARTY)}"
                    if order == "the URL first":
                        mention = f"{advisory_url(THIRD_PARTY)} and {ADVISORY}"
                    self.answer({"found": found})
                    result = self.check_body(mention)
                    self.assertEqual(expected, result.returncode, result.stderr)
                    if not expected:
                        self.assertIn("1 advisory id named and published", result.stderr)

    def test_a_bare_id_on_another_line_is_checked_on_its_own(self):
        self.answer({"found": self.third_party_advisory("published")})
        result = self.check_body(f"see {advisory_url(THIRD_PARTY)}\nand later {ADVISORY}")
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn(f"{self.body} line 4: an advisory id, unknown", result.stderr)
        self.assertNotIn("line 3", result.stderr)

    def test_a_url_is_asked_once_per_repository_and_run_and_the_id_is_read_in_any_case(self):
        self.answer({"found": self.third_party_advisory("published")})
        result = self.check_body(f"{advisory_url(THIRD_PARTY)}\n{advisory_url(THIRD_PARTY, ADVISORY.upper())}\n"
                                 f"{advisory_url(THIRD_PARTY, ADVISORY.lower())}")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual([f"api {third_party_advisory(THIRD_PARTY)}"], self.gh_calls())

    def test_the_same_id_in_two_repositories_is_asked_of_each(self):
        other = "someone-else/other-action"
        self.answer({"found": {**self.third_party_advisory("published"),
                              **self.third_party_advisory("draft", other)}})
        result = self.check_body(f"{advisory_url(THIRD_PARTY)} and {advisory_url(other)}")
        self.assertEqual(1, result.returncode, result.stderr)
        self.assertIn("an advisory id, a draft", result.stderr)
        self.assertEqual([f"api {third_party_advisory(THIRD_PARTY)}", f"api {third_party_advisory(other)}"],
                         self.gh_calls())

    def script_module(self):
        """The script itself, imported, for what a run of the command line cannot show"""
        import importlib
        sys.path.insert(0, str(SCRIPT.parent))
        try:
            return importlib.import_module("private_references")
        finally:
            sys.path.remove(str(SCRIPT.parent))

    def environment_with_gh(self, script):
        """The environment whose gh is this script, a Python program written to a directory of its own"""
        directory = self.directory / "other-gh"
        directory.mkdir(exist_ok=True)
        gh = directory / "gh"
        gh.write_text(f"#!{sys.executable}\n{script}", encoding="utf-8")
        gh.chmod(0o755)
        environment = self.named()
        environment["PATH"] = str(directory)
        return environment

    def bare_calls(self):
        return [f"api {global_advisory()}"] + [f"api {repository_advisory(name)}" for name in FAMILY]

    def test_an_id_with_a_percent_escape_is_refused_and_asks_github_nothing(self):
        """An id with an escaped hyphen is no id to the patterns, so it went unseen: a text could name an advisory in that
        form, bare or inside a URL, in any case"""
        everywhere = {"found": {global_advisory(): {"published_at": "2026-11-01T00:00:00Z"},
                                third_party_advisory(THIRD_PARTY): {"state": "published"},
                                repository_advisory("mystic-crypt"): {"state": "published"}}}
        rest = ADVISORY[len("GHSA-"):]
        group = rest.split("-")
        for case, text in {
                "bare, the first hyphen escaped": f"GHSA{ESCAPED_HYPHEN}{rest}",
                "bare, in lower case": f"ghsa{ESCAPED_HYPHEN.lower()}{rest}",
                "bare, a later hyphen escaped": f"GHSA-{group[0]}{ESCAPED_HYPHEN}{group[1]}-{group[2]}",
                "bare, a letter escaped": f"GHSA-{group[0]}-{group[1]}-23%34{group[2][-1]}",
                "inside an advisory URL": f"https://github.com/someone/some-action/security/advisories/GHSA{ESCAPED_HYPHEN}{rest}",
                "inside an advisory URL, in lower case":
                    f"https://github.com/someone/some-action/security/advisories/ghsa{ESCAPED_HYPHEN.lower()}{rest}",
        }.items():
            with self.subTest(case):
                self.answer(everywhere)
                result = self.check_body(f"see {text}")
                self.assertEqual(1, result.returncode, result.stderr)
                self.assertIn(f"{self.body} line 3: an advisory id, written with a percent escape", result.stderr)
                self.assertNotIn(rest.lower(), result.stderr.lower())
                self.assertEqual([], self.gh_calls())

    def test_an_id_followed_by_a_percent_escape_is_still_an_id_and_passes_when_published(self):
        self.answer({"found": PUBLISHED["published in the global advisory database"]})
        result = self.check_body(f"see {ADVISORY}%20and more")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("1 advisory id named and published", result.stderr)

    def test_an_answer_whose_state_is_no_text_is_refused_without_a_traceback(self):
        for case, answers in {
                "a list as the URL's state": {third_party_advisory(THIRD_PARTY): {"state": ["published"]}},
                "a dict as the URL's state": {third_party_advisory(THIRD_PARTY): {"state": {"a": 1}}},
                "a list as a family repository's state": {repository_advisory("mystic-crypt-ui"): {"state": ["x"]}},
        }.items():
            with self.subTest(case):
                self.answer({"found": answers})
                text = advisory_url(THIRD_PARTY) if "URL" in case else ADVISORY
                result = self.check_body(f"see {text}")
                self.assertEqual(1, result.returncode, result.stderr)
                self.assertNotIn("Traceback", result.stderr)
                self.assertIn("an advisory id, cannot be asked", result.stderr)

    def test_a_gh_that_cannot_be_started_or_answers_too_deep_a_document_is_refused_without_a_traceback(self):
        not_executable = self.directory / "not-executable"
        not_executable.mkdir()
        (not_executable / "gh").write_text("#!/bin/sh\n", encoding="utf-8")
        (not_executable / "gh").chmod(0o644)
        denied = self.named()
        denied["PATH"] = str(not_executable)
        too_deep = self.environment_with_gh("import sys\nsys.stdout.write('[' * 200000)\n")
        for case, environment in (("a gh that may not be run", denied), ("a document nested too deep", too_deep)):
            with self.subTest(case):
                result = self.check(["--file", str(self.write("body.md", f"see {advisory_url(THIRD_PARTY)}\n"))],
                                    environment=environment)
                self.assertEqual(1, result.returncode, result.stderr)
                self.assertNotIn("Traceback", result.stderr)
                self.assertIn("an advisory id, cannot be asked", result.stderr)

    def test_an_unexpected_exception_blocks_with_a_static_message(self):
        """Exit 2 is the code that blocks a tool call; the uncaught exception's exit 1 does not"""
        from unittest import mock
        module = self.script_module()
        for mode in ("--tool-call", "--push", "--file"):
            with self.subTest(mode):
                out, err = io.StringIO(), io.StringIO()
                target = {"--tool-call": "check_tool_call", "--push": "check_push", "--file": "check_files"}[mode]
                with mock.patch.object(module, target, side_effect=RuntimeError(f"boom {ADVISORY}")):
                    try:
                        code = module.main(["private_references.py", mode], io.StringIO(""), out, err, {})
                    except RuntimeError:
                        self.fail("the exception escaped main")
                self.assertEqual(module.BLOCK, code)
                self.assertIn("failed unexpectedly", err.getvalue())
                self.assertNotIn("boom", err.getvalue())
                self.assertNotIn(ADVISORY, err.getvalue())

    def test_a_long_line_of_repeated_url_starts_is_read_in_linear_time(self):
        """The loose URL pattern scanned to the end of the line from every start, so 8000 starts took 4.9 s
        and 16000 about 20 s (measured on the first version); the bound is generous, the old cost 10 times it"""
        import time
        module = self.script_module()
        text = "https://github.com/" * 16000
        started = time.monotonic()
        references, refusals = module.advisory_references(text)
        elapsed = time.monotonic() - started
        self.assertEqual(([], []), (references, refusals))
        self.assertLess(elapsed, 2.0)

    def test_the_shapes_of_a_url_around_the_edges(self):
        third_party_published = self.third_party_advisory("published")
        url = advisory_url(THIRD_PARTY)
        long_owner, long_name = "o" * 39, "r" * 100
        for case, (text, found, code, calls) in {
                "a mixed-case scheme, host and path": (
                    f"HTTPS://GitHub.COM/Some/Repo/Security/Advisories/{ADVISORY}",
                    {third_party_advisory("Some/Repo"): {"state": "published"}}, 0,
                    [f"api {third_party_advisory('Some/Repo')}"]),
                "www.github.com is another host": (
                    f"https://www.github.com/{THIRD_PARTY}/security/advisories/{ADVISORY}",
                    third_party_published, 1, self.bare_calls()),
                "the api's advisory endpoint of a repository": (
                    f"https://api.github.com/repos/{THIRD_PARTY}/security-advisories/{ADVISORY}",
                    third_party_published, 1, self.bare_calls()),
                "the global advisory page": (
                    f"https://github.com/advisories/{ADVISORY}", third_party_published, 1, self.bare_calls()),
                "a URL split across two lines": (
                    f"https://github.com/{THIRD_PARTY}/security/advisories/\n{ADVISORY}",
                    third_party_published, 1, self.bare_calls()),
                "the same repository in two casings": (
                    f"{url} and {advisory_url('Someone/Some-Action')}", third_party_published, 0,
                    [f"api {third_party_advisory(THIRD_PARTY)}"]),
                "an owner of 39 characters and a repository of 100": (
                    advisory_url(f"{long_owner}/{long_name}"),
                    {third_party_advisory(f"{long_owner}/{long_name}"): {"state": "published"}}, 0,
                    [f"api {third_party_advisory(f'{long_owner}/{long_name}')}"]),
        }.items():
            with self.subTest(case):
                self.answer({"found": found})
                result = self.check_body(f"see {text}")
                self.assertEqual(code, result.returncode, result.stderr)
                self.assertEqual(calls, self.gh_calls())
        for case, wrapped in {
                "in parentheses with a full stop": f"({url}).",
                "as a markdown link": f"[the advisory]({url})",
                "in angle brackets": f"<{url}>",
                "in bold": f"**{url}**",
                "in backticks": f"`{url}`",
                "in quotes": f"\"{url}\"",
                "with a comma": f"{url}, and so on",
                "with a full stop": f"{url}.",
        }.items():
            with self.subTest(case):
                self.answer({"found": third_party_published})
                result = self.check_body(f"see {wrapped}")
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertEqual([f"api {third_party_advisory(THIRD_PARTY)}"], self.gh_calls())

    def test_each_id_is_asked_once_per_run(self):
        self.answer({"found": PUBLISHED["published in the global advisory database"]})
        result = self.check_body(f"{ADVISORY} once\n{ADVISORY} twice, {ADVISORY.lower()} thrice")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual([f"api {global_advisory()}"], self.gh_calls())

    def test_a_text_without_an_id_asks_github_nothing(self):
        result = self.check_body("GHSA alone, GHSA-abc-defg-2345 too short, XGHSA-abcd-efgh-2345 inside a word")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("no advisory id named", result.stderr)
        self.assertEqual([], self.gh_calls())


class ToolCallTest(Sandbox):
    """--tool-call: what a gh call or a GitHub MCP tool call would publish, as a PreToolUse hook sees it"""

    def setUp(self):
        super().setUp()
        self.dirty = self.write("body.md", "Summary\n\nsee /home/someone/dev/x\n")
        self.clean = self.write("clean.md", "Summary\n\nnothing private\n")

    def call(self, tool_name, tool_input, environment=None):
        payload = {"session_id": "test", "cwd": str(self.directory), "hook_event_name": "PreToolUse",
                   "tool_name": tool_name, "tool_input": tool_input}
        return self.check(["--tool-call"], json.dumps(payload), environment)

    def bash(self, command, environment=None):
        return self.call("Bash", {"command": command, "description": "a test"}, environment)

    def assertBlocked(self, result, *expected):
        self.assertEqual(2, result.returncode, f"exit 2 blocks the call in Claude Code\n{result.stderr}")
        for text in expected:
            self.assertIn(text, result.stderr)

    def assertSilent(self, result):
        self.assertEqual((0, "", ""), (result.returncode, result.stdout, result.stderr))

    def test_a_body_file_of_gh_that_names_the_private_notes_blocks_the_call(self):
        result = self.bash(f"gh pr create --base develop --title 'a title' --body-file {self.dirty}")
        self.assertBlocked(result, f"{self.dirty} line 3: pattern on line {HOME_LINE}")
        self.assertNotIn("/home/someone", result.stderr.replace(str(self.dirty), ""))

    def test_every_way_gh_takes_a_text_is_checked(self):
        dirty = self.dirty
        self.write("sub/only-here.md", "Summary\n\nas QX-917 says\n")
        for command in (f"gh issue comment 5 -F {dirty}",
                        f"gh issue create --title t --body-file={dirty}",
                        f"gh api -X PATCH repos/o/r/pulls/7 -F body=@{dirty}",
                        f"gh api repos/o/r/issues --input {dirty}",
                        f"gh pr create --title 'as QX-917 says' --body-file {self.clean}",
                        "gh pr edit 7 --body 'see private-scratchbook'",
                        "gh pr edit 7 --body='see private-scratchbook'",
                        "gh pr merge 7 --squash --subject 'see private-scratchbook'",
                        f"gh release create RELEASE-1 --notes-file {dirty}",
                        "gh pr comment 3 -F body.md",
                        f"bash -c 'cd {self.directory}/sub && gh issue comment 5 --body-file only-here.md'",
                        f"set -e\ngh pr comment 3 -F {dirty}",
                        "env GH_PAGER= gh api graphql -f query='mutation { addComment(input: {body: \"QX-917\"}) }'"):
            with self.subTest(command=command):
                # a finding, not a file that could not be read: the text was found and checked
                self.assertBlocked(self.bash(command), "blocked", "pattern on line")

    def test_a_text_on_standard_input_is_checked_where_its_file_is_named_and_blocks_where_not(self):
        self.assertBlocked(self.bash("gh pr comment 3 --body-file -"), "standard input")
        self.assertBlocked(self.bash(f"gh pr comment 3 --body-file - < {self.dirty}"), "line 3")
        self.assertEqual(0, self.bash(f"gh pr comment 3 --body-file - < {self.clean}").returncode)

    def test_a_body_file_that_cannot_be_read_blocks_the_call(self):
        self.assertBlocked(self.bash("gh pr create --title t --body-file missing.md"), "cannot be read")

    def test_a_text_read_from_a_file_by_the_shell_is_checked_as_that_file_not_as_its_path(self):
        # The family's way to give gh a title is --title "$(cat <file>)": the shell publishes the file's
        # content, so the content is checked, and the path, which may name a private place, is not.
        clean = self.write("private-scratchbook/title.txt", "fix: a clean title\n")
        dirty = self.write("title.txt", "fix: as QX-917 says\n")
        for command in (f'gh pr create --title "$(cat {clean})" --body-file {self.clean}',
                        f'gh pr create -t "$(< {clean})" --body-file {self.clean}',
                        'gh pr create --title "$(cat private-scratchbook/title.txt)" --body-file clean.md',
                        f'gh release create RELEASE-1 --title "$(cat {clean})" --notes-file {self.clean}',
                        f'gh api repos/o/r/issues -f title="$(cat {clean})" -F body=@{self.clean}'):
            with self.subTest(command=command):
                result = self.bash(command)
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertIn("2 texts of 4 lines checked", result.stdout)
        for command in (f'gh pr create --title "$(cat {dirty})" --body-file {self.clean}',
                        'gh pr create --title "$(< title.txt)" --body-file clean.md',
                        f'gh api repos/o/r/issues -f title="$(cat {dirty})" -F body=@{self.clean}'):
            with self.subTest(command=command):
                self.assertBlocked(self.bash(command), f"{dirty} line 1: pattern on line {RULE_LINE}")
        self.assertBlocked(self.bash('gh pr create --title "$(cat missing.txt)" --body-file clean.md'),
                           "cannot be read")

    def test_a_clean_gh_call_says_what_it_checked(self):
        result = self.bash(f"gh pr create --title 'a title' --body-file {self.clean}")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("2 texts of 4 lines checked against 3 patterns, none found", result.stdout)

    def test_calls_that_publish_nothing_are_not_checked(self):
        for command in ("gh pr view 7",
                        "gh run list --limit 5",
                        "gh workflow run gradle.yml --ref x -F force=true",
                        "gh api -X GET search/issues -f q=private-scratchbook",
                        "git commit -m 'a word: gh'",
                        "cat /home/someone/notes.md",
                        "echo 'it is unclosed"):
            with self.subTest(command=command):
                self.assertSilent(self.bash(command))

    def test_a_gh_call_that_cannot_be_split_into_words_blocks(self):
        self.assertBlocked(self.bash("gh pr comment 3 --body 'unclosed"), "cannot be split")

    def test_a_github_mcp_write_that_names_the_private_notes_is_blocked(self):
        result = self.call("mcp__github__create_pull_request",
                           {"owner": "o", "repo": "r", "title": "a title", "head": "x", "base": "develop",
                            "body": "a line\nsee private-scratchbook\n"})
        self.assertBlocked(result, f"body line 2: pattern on line {REPOSITORY_LINE}")

    def test_every_text_of_a_github_mcp_write_is_checked(self):
        for tool_name, tool_input, expected in (
                ("mcp__github__add_issue_comment",
                 {"owner": "o", "repo": "r", "issue_number": 5, "body": "QX-917"}, "body line 1"),
                ("mcp__github__issue_write",
                 {"method": "create", "owner": "o", "repo": "r", "title": "private-scratchbook"}, "title line 1"),
                ("mcp__github__merge_pull_request",
                 {"owner": "o", "repo": "r", "pullNumber": 7, "commit_message": "as QX-917 says"},
                 "commit_message line 1"),
                ("mcp__github__push_files",
                 {"owner": "o", "repo": "r", "branch": "b", "message": "m",
                  "files": [{"path": "a.md", "content": "x\n/home/someone/y\n"}]}, "files[0].content line 2")):
            with self.subTest(tool_name=tool_name):
                self.assertBlocked(self.call(tool_name, tool_input), expected)

    def test_a_github_mcp_read_is_not_checked(self):
        for tool_name, tool_input in (
                ("mcp__github__get_file_contents", {"owner": "o", "repo": "r", "path": "private-scratchbook.md"}),
                ("mcp__github__search_code", {"query": "private-scratchbook"}),
                ("mcp__github__issue_read", {"method": "get", "owner": "o", "repo": "r", "issue_number": 1})):
            with self.subTest(tool_name=tool_name):
                self.assertSilent(self.call(tool_name, tool_input))

    def test_a_write_into_the_repository_the_list_names_is_not_checked(self):
        result = self.call("mcp__github__create_or_update_file",
                           {"owner": "someone", "repo": "private-scratchbook", "path": "STATUS.md",
                            "content": "under /home/someone/x\n", "message": "m", "branch": "main"})
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("not checked", result.stdout)
        result = self.bash(f"gh issue create -R someone/private-scratchbook --title t --body-file {self.dirty}")
        self.assertEqual(0, result.returncode, result.stderr)

    def test_other_tools_are_not_checked(self):
        self.assertSilent(self.call("Read", {"file_path": "/home/someone/x"}))
        self.assertSilent(self.call("mcp__other__create_note", {"body": "private-scratchbook"}))

    def test_without_a_setting_a_publishing_call_is_blocked(self):
        result = self.bash(f"gh pr create --title t --body-file {self.clean}", self.environment)
        self.assertBlocked(result, "call blocked, no pattern list is named", VARIABLE, "none")

    def test_without_a_setting_a_call_that_publishes_nothing_stays_silent(self):
        for command in ("gh pr view 7", "ls -la", "git status"):
            with self.subTest(command=command):
                self.assertSilent(self.bash(command, self.environment))

    def test_none_lets_a_publishing_call_through_and_says_that_it_is_switched_off(self):
        result = self.bash(f"gh pr create --title t --body-file {self.dirty}", self.named("none"))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("not checked, switched off", result.stdout)

    def test_a_body_file_that_names_an_advisory_in_draft_blocks_the_call(self):
        self.answer(NOT_PUBLISHED["a draft"][0])
        body = self.write("advisory.md", f"Summary\n\nthe fix of {ADVISORY}\n")
        result = self.bash(f"gh pr create --title t --body-file {body}")
        self.assertBlocked(result, f"{body} line 3: an advisory id, a draft")
        self.assertNotIn(ADVISORY, result.stderr)

    def test_an_unpublished_advisory_passes_only_in_a_call_whose_target_is_a_private_repository(self):
        body = self.write("advisory.md", f"Summary\n\nthe fix of {ADVISORY}\n")
        refused = f"{body} line 3: an advisory id, a draft"
        for command, code, expected in (
                (f"gh issue create -R {PRIVATE_REPOSITORY} --title t --body-file {body}", 0, LET_THROUGH),
                (f"gh pr comment 3 --repo=github.com/{PRIVATE_REPOSITORY} --body-file {body}", 0, LET_THROUGH),
                (f"gh api -X POST repos/{PRIVATE_REPOSITORY}/issues -F body=@{body}", 0, LET_THROUGH),
                (f"gh issue create -R {PUBLIC_REPOSITORY} --title t --body-file {body}", 2, refused),
                (f"gh issue create -R someone/not-shown --title t --body-file {body}", 2,
                 f"{refused}; whether the target is private cannot be told: GitHub does not show it"),
                (f"gh issue create -R notgithub.com/{PRIVATE_REPOSITORY} --title t --body-file {body}", 2,
                 f"{refused}; whether the target is private cannot be told: the call names no single repository "
                 f"on github.com"),
                (f"gh api -X POST repos/{PRIVATE_REPOSITORY}/issues --hostname example.org -F body=@{body}", 2,
                 f"{refused}; whether the target is private cannot be told: the call names no single repository "
                 f"on github.com")):
            with self.subTest(command=command):
                self.answer({"found": {**DRAFT, **VISIBILITY}})
                result = self.bash(command)
                self.assertEqual(code, result.returncode, result.stderr)
                self.assertIn(expected, result.stdout + result.stderr)

    def test_a_call_without_a_target_of_its_own_gets_no_exception_and_asks_nothing_about_a_repository(self):
        self.answer({"found": {**DRAFT, **VISIBILITY}})
        body = self.write("advisory.md", f"Summary\n\nthe fix of {ADVISORY}\n")
        result = self.bash(f"gh pr create --title t --body-file {body}")
        self.assertBlocked(result, f"{body} line 3: an advisory id, a draft")
        self.assertNotIn("cannot be told", result.stderr)
        self.assertEqual([], [call for call in self.gh_calls() if "advisories" not in call])

    def test_a_github_mcp_write_into_a_private_repository_lets_an_unpublished_advisory_through(self):
        self.answer({"found": {**DRAFT, **VISIBILITY}})
        owner, name = PRIVATE_REPOSITORY.split("/")
        result = self.call("mcp__github__add_issue_comment",
                           {"owner": owner, "repo": name, "issue_number": 5, "body": f"the fix of {ADVISORY}"})
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn(LET_THROUGH, result.stdout)

    def test_a_title_that_names_a_published_advisory_goes_through(self):
        self.answer({"found": PUBLISHED["published in the global advisory database"]})
        result = self.bash(f"gh pr create --title 'the fix of {ADVISORY}' --body-file {self.clean}")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("1 advisory id named and published", result.stdout)

    def test_a_setting_whose_list_cannot_be_read_blocks_a_publishing_call(self):
        result = self.bash(f"gh pr create --title t --body-file {self.clean}",
                           self.named(self.directory / "missing.txt"))
        self.assertBlocked(result, "cannot be read")

    def test_hook_input_that_is_not_json_blocks_unless_the_check_is_switched_off(self):
        self.assertEqual(2, self.check(["--tool-call"], "not json").returncode)
        self.assertEqual(2, self.check(["--tool-call"], "not json", self.environment).returncode)
        self.assertEqual(0, self.check(["--tool-call"], "not json", self.named("none")).returncode)


class GitPushToolCallTest(Sandbox):
    """--tool-call on a git push: what the push would add, checked as the pre-push hook checks it, in whichever
    repository the push runs, since a repository without the pre-push hook gets no check of its own"""

    def setUp(self):
        super().setUp()
        self.repository = Repository(self)
        self.base = self.repository.commit({"README.md": "a project\n"})
        self.repository.publish()
        self.work = self.repository.work

    def bash(self, command, cwd=None):
        payload = {"session_id": "test", "cwd": str(cwd or self.directory), "hook_event_name": "PreToolUse",
                   "tool_name": "Bash", "tool_input": {"command": command, "description": "a test"}}
        return self.check(["--tool-call"], json.dumps(payload))

    def assertBlocked(self, result, *expected):
        self.assertEqual(2, result.returncode, f"exit 2 blocks the call in Claude Code\n{result.stderr}")
        for text in expected:
            self.assertIn(text, result.stderr)

    def remote_url(self, url):
        self.repository.git("remote", "set-url", "origin", url)

    def test_a_push_whose_commit_names_the_private_notes_blocks_the_call_in_every_way_it_is_written(self):
        head = self.repository.commit({"notes.md": "see private-scratchbook/x\n"})
        found = f"commit {head[:12]} notes.md line 1: pattern on line {REPOSITORY_LINE} of the list"
        for case, command, cwd in (
                ("after cd", f"cd {self.work} && git push -q origin HEAD:main", None),
                ("with -C and an option of git's own", f"git -C {self.work} -c push.default=simple push origin main",
                 None),
                ("in the directory of the call, without a refspec", "git push", self.work),
                ("with -u and a new branch", "git push -u origin HEAD:refs/heads/feature/x", self.work),
                ("inside bash -c, its output redirected", f"bash -c 'cd {self.work} && git push origin main 2>&1'",
                 None),
                ("behind an environment variable", f"cd {self.work} && GIT_TRACE=0 git push origin main", None),
                ("with a forced refspec", "git push origin +HEAD:main", self.work)):
            with self.subTest(case):
                result = self.bash(command, cwd)
                self.assertBlocked(result, found)
                self.assertNotIn("private-scratchbook", result.stderr)

    def test_a_push_of_a_tag_checks_the_commits_the_tag_brings(self):
        head = self.repository.commit({"notes.md": "under /home/someone/dev\n"})
        self.repository.git("tag", "RELEASE-1.0")
        result = self.bash("git push origin 'RELEASE-1.0^{}:refs/heads/master'", self.work)
        self.assertBlocked(result, f"commit {head[:12]} notes.md line 1: pattern on line {HOME_LINE}")
        self.assertBlocked(self.bash("git push origin RELEASE-1.0", self.work))

    def test_a_marked_line_passes_only_where_the_push_goes_to_a_private_repository(self):
        head = self.repository.commit({"RegressionTest.java": f"// {MARKER}\nclass RegressionTest {{}}\n"})
        self.answer({"found": VISIBILITY})
        self.remote_url(f"git@github.com:{PUBLIC_REPOSITORY}.git")
        self.assertBlocked(self.bash("git push origin HEAD:main", self.work),
                           f"commit {head[:12]} RegressionTest.java line 1: {MARKED}")
        self.remote_url(f"https://github.com/{PRIVATE_REPOSITORY}.git")
        result = self.bash("git push origin HEAD:main", self.work)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn(MARKED_LET_THROUGH, result.stdout)

    def test_a_push_that_adds_nothing_the_remote_lacks_passes_and_says_so(self):
        result = self.bash("git push origin main", self.work)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("nothing to check, the push adds no commit the remote does not have", result.stdout)

    def test_a_clean_push_says_what_it_checked(self):
        self.repository.commit({"a.md": "one\ntwo\n"})
        result = self.bash("git push origin main", self.work)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("2 added lines and 1 commit message checked against 3 patterns, none found", result.stdout)

    def test_a_deletion_has_nothing_to_check(self):
        self.repository.commit({"notes.md": "private-scratchbook\n"})
        for command in ("git push origin :refs/heads/feature/x", "git push --delete origin feature/x"):
            with self.subTest(command=command):
                result = self.bash(command, self.work)
                self.assertEqual(0, result.returncode, result.stderr)

    def test_a_push_to_a_repository_the_list_names_is_not_checked(self):
        self.repository.commit({"notes.md": "private-scratchbook\n"})
        self.remote_url("git@github.com:someone/private-scratchbook.git")
        result = self.bash("git push origin main", self.work)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("not checked, the push goes to a repository the pattern list names", result.stdout)

    def test_a_ref_git_does_not_know_blocks_the_call(self):
        self.assertBlocked(self.bash("git push origin no-such-branch", self.work), "a ref git does not know")

    def test_a_push_outside_a_repository_blocks_the_call(self):
        self.assertBlocked(self.bash("git push origin main", self.directory), "cannot be told")

    def test_git_commands_that_push_nothing_are_not_checked(self):
        self.repository.commit({"notes.md": "private-scratchbook\n"})
        for command in ("git status", "git log -1 --format=%s", "git commit -m 'push it later'",
                        "git config push.default simple", "git branch -a"):
            with self.subTest(command=command):
                self.assertEqual((0, "", ""), self.silent(self.bash(command, self.work)))

    @staticmethod
    def silent(result):
        return result.returncode, result.stdout, result.stderr


class ClaudeSettingsTest(Sandbox):
    """The tool hook as .claude/settings.json wires it, run the way Claude Code runs a command hook"""

    def setUp(self):
        super().setUp()
        self.settings = json.loads(SETTINGS.read_text(encoding="utf-8"))
        self.dirty = self.write("body.md", "Summary\n\nsee private-scratchbook\n")

    def hooks_for(self, tool_name):
        return [hook for group in self.settings.get("hooks", {}).get("PreToolUse", [])
                if matcher_matches(group.get("matcher", ""), tool_name) for hook in group["hooks"]]

    def test_the_committed_settings_carry_the_hook_and_nothing_personal(self):
        self.assertLessEqual(set(self.settings), {"$schema", "hooks"})

    def test_the_hook_runs_for_bash_and_the_github_mcp_tools_and_for_nothing_else(self):
        for tool_name in ("Bash", "mcp__github__create_pull_request", "mcp__github__add_issue_comment"):
            with self.subTest(tool_name=tool_name):
                self.assertEqual(1, len(self.hooks_for(tool_name)))
        for tool_name in ("Read", "Edit", "Write", "mcp__other__create_note"):
            with self.subTest(tool_name=tool_name):
                self.assertEqual([], self.hooks_for(tool_name))

    def test_a_hook_that_fails_blocks_the_call(self):
        for tool_name in ("Bash", "mcp__github__create_pull_request"):
            hook = self.hooks_for(tool_name)[0]
            self.assertEqual(("command", "block"), (hook.get("type"), hook.get("onFailure")))

    def test_the_committed_hook_blocks_a_call_that_names_the_private_notes(self):
        for tool_name, tool_input in (
                ("Bash", {"command": f"gh pr create --title t --body-file {self.dirty}"}),
                ("mcp__github__create_pull_request", {"owner": "o", "repo": "r", "title": "private-scratchbook"})):
            with self.subTest(tool_name=tool_name):
                environment = self.named()
                environment["CLAUDE_PROJECT_DIR"] = str(ROOT)
                payload = {"session_id": "test", "cwd": str(self.directory), "hook_event_name": "PreToolUse",
                           "tool_name": tool_name, "tool_input": tool_input}
                result = subprocess.run(["sh", "-c", self.hooks_for(tool_name)[0]["command"]],
                                        input=json.dumps(payload), capture_output=True, text=True,
                                        env=environment, cwd=str(self.directory))
                self.assertEqual(2, result.returncode, result.stderr)
                self.assertIn("blocked", result.stderr)


class PrePushHookTest(Sandbox):
    """.githooks/pre-push in a clone, through a real git push to a bare repository"""

    def setUp(self):
        super().setUp()
        self.repository = Repository(self)
        self.repository.commit({"README.md": "a project\n"})
        self.repository.publish()
        # the hook, the two scripts it runs and the list of advisory repositories one of them reads, where a
        # clone has them; untracked, so no push carries them
        for name in (".githooks/pre-push", "scripts/private_references.py", "scripts/pr_state_guard.py",
                     "scripts/advisory_repositories.py"):
            target = self.repository.work / name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(ROOT / name, target)
        (self.repository.work / ".git" / "info" / "exclude").write_text(".githooks/\nscripts/\n", encoding="utf-8")
        self.repository.git("config", "core.hooksPath", ".githooks")

    def push(self, branch, environment):
        return subprocess.run(["git", "push", "origin", f"HEAD:refs/heads/{branch}"], capture_output=True,
                              text=True, env=environment, cwd=str(self.repository.work))

    def test_a_push_that_names_the_private_notes_is_refused_before_it_reaches_the_remote(self):
        head = self.repository.commit({"notes.md": "see private-scratchbook\n"})
        result = self.push("feature/x", self.named())
        self.assertNotEqual(0, result.returncode, result.stderr)
        self.assertIn(f"commit {head[:12]} notes.md line 1", result.stderr)
        self.assertFalse(self.repository.on_remote("feature/x"))

    def test_a_clean_push_reaches_the_remote_and_says_what_was_checked(self):
        self.repository.commit({"notes.md": "nothing private\n"})
        result = self.push("feature/x", self.named())
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("1 added line and 1 commit message checked against 3 patterns, none found", result.stderr)
        self.assertTrue(self.repository.on_remote("feature/x"))

    def test_without_a_setting_the_push_is_refused_before_it_reaches_the_remote(self):
        self.repository.commit({"notes.md": "nothing private\n"})
        result = self.push("feature/x", self.environment)
        self.assertNotEqual(0, result.returncode, result.stderr)
        self.assertIn("no pattern list is named", result.stderr)
        self.assertFalse(self.repository.on_remote("feature/x"))

    def test_with_the_check_switched_off_the_push_reaches_the_remote_and_says_so(self):
        self.repository.commit({"notes.md": "see private-scratchbook\n"})
        result = self.push("feature/x", self.named("none"))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("not checked, switched off", result.stderr)
        self.assertTrue(self.repository.on_remote("feature/x"))


if __name__ == "__main__":
    unittest.main()
