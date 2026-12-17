#!/usr/bin/env python3
"""Tests for develop_watch.py, which keeps one issue open per workflow while its newest push or scheduled run on
develop is red.

The watch is driven as a program, the way .github/workflows/develop-watch.yml runs it. GitHub is never asked: every
test puts a fake gh first on PATH, which answers a read from a file the test writes and records every call, a write
with the JSON it was given on standard input. A read it does not know it answers with "gh: Not Found (HTTP 404)" on
standard error and exit 1, so a test that asks GitHub something unexpected fails visibly.

Run: python3 scripts/develop_watch_test.py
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
SCRIPT = ROOT / "scripts" / "develop_watch.py"

# made up: a repository, a workflow and runs that do not exist on GitHub
REPOSITORY = "example-owner/example-project"
FORK = "someone-else/example-project"
WORKFLOW_ID = 4711
WORKFLOW = "UI tests"
TITLE = f"develop is red: {WORKFLOW}"
LABEL = "develop-red"

FAKE_GH = '''
import json, os, sys
arguments = sys.argv[1:]
method = arguments[arguments.index("-X") + 1] if "-X" in arguments else "GET"
endpoint = arguments[-1]
given = json.loads(sys.stdin.read()) if "--input" in arguments else None
with open(os.environ["FAKE_GH_CALLS"], "a", encoding="utf-8") as calls:
    calls.write(json.dumps({"method": method, "endpoint": endpoint, "given": given}) + "\\n")
with open(os.environ["FAKE_GH_ANSWERS"], encoding="utf-8") as handle:
    answers = json.load(handle)
key = endpoint if method == "GET" else method + " " + endpoint
if key in answers.get("errors", {}):
    print(f"gh: Refused (HTTP {answers['errors'][key]})", file=sys.stderr)
    sys.exit(1)
if method != "GET":
    print(json.dumps({"number": 77, "html_url": "https://github.com/" + endpoint + "/77"}))
    sys.exit(0)
if key in answers.get("pages", {}):
    for page in answers["pages"][key]:
        sys.stdout.write(json.dumps(page))
    sys.exit(0)
if key in answers.get("reads", {}):
    print(json.dumps(answers["reads"][key]))
    sys.exit(0)
print(json.dumps({"message": "Not Found", "status": "404"}))
print("gh: Not Found (HTTP 404)", file=sys.stderr)
sys.exit(1)
'''


def run(number, conclusion, run_id=None, event="push", branch="develop", repository=REPOSITORY, attempt=1,
        status="completed"):
    """A workflow run as GitHub describes it, reduced to what the watch reads"""
    run_id = run_id or 900000 + number
    sha = f"{number:040x}"
    return {"id": run_id, "name": WORKFLOW, "workflow_id": WORKFLOW_ID, "run_number": number, "run_attempt": attempt,
            "event": event, "head_branch": branch, "head_sha": sha, "status": status, "conclusion": conclusion,
            "html_url": f"https://github.com/{REPOSITORY}/actions/runs/{run_id}",
            "head_repository": {"full_name": repository},
            "head_commit": {"id": sha, "message": f"fix: change number {number} | with a bar (#{number})\n\nbody"}}


def job(name, conclusion):
    return {"name": name, "status": "completed", "conclusion": conclusion}


def issue(number, title=TITLE, body="", pull_request=False):
    found = {"number": number, "title": title, "body": body,
             "html_url": f"https://github.com/{REPOSITORY}/issues/{number}"}
    if pull_request:
        found["pull_request"] = {"url": "made up"}
    return found


def run_endpoint(given):
    return f"repos/{REPOSITORY}/actions/runs/{given['id']}"


def jobs_endpoint(given):
    return f"repos/{REPOSITORY}/actions/runs/{given['id']}/attempts/{given['run_attempt']}/jobs?per_page=100"


# without status=completed: that filter left out the newest completed push run of gradle.yml on develop
# (48829284839, run 2547) on 2026-12-15, while the listing without it named that run first
RUNS = f"repos/{REPOSITORY}/actions/workflows/{WORKFLOW_ID}/runs?branch=develop&per_page=30"
WORKFLOW_ENDPOINT = f"repos/{REPOSITORY}/actions/workflows/{WORKFLOW_ID}"
ISSUES = f"repos/{REPOSITORY}/issues?state=open&labels={LABEL}&per_page=100"
LABEL_ENDPOINT = f"repos/{REPOSITORY}/labels/{LABEL}"


def comments_endpoint(number):
    return f"repos/{REPOSITORY}/issues/{number}/comments?per_page=100"


class WatchTest(unittest.TestCase):
    """A temporary directory with a fake gh, and the watch run against what it answers"""

    def setUp(self):
        self.directory = Path(tempfile.mkdtemp(prefix="develop-watch-test-"))
        self.addCleanup(shutil.rmtree, self.directory, ignore_errors=True)
        self.answers = self.directory / "gh-answers.json"
        self.calls = self.directory / "gh-calls.jsonl"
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

    def answer(self, woke, newer=(), jobs=(), issues=(), comments=None, label=True, errors=None):
        """The fake gh knows the run that woke the watch, the newest completed runs on develop, the jobs of every
        run, the open issues with the label and their comments, and whether the label exists"""
        reads = {run_endpoint(woke): woke, WORKFLOW_ENDPOINT: {"id": WORKFLOW_ID, "name": WORKFLOW},
                 RUNS: {"total_count": len(newer) + 1,
                        "workflow_runs": sorted([woke, *newer], key=lambda r: -r["run_number"])},
                 ISSUES: list(issues)}
        for described in (woke, *newer):
            reads[jobs_endpoint(described)] = {"total_count": len(jobs), "jobs": list(jobs)}
        if label:
            reads[LABEL_ENDPOINT] = {"name": LABEL}
        pages = {comments_endpoint(number): [found] for number, found in (comments or {}).items()}
        for found in issues:
            pages.setdefault(comments_endpoint(found["number"]), [[]])
        self.answers.write_text(json.dumps({"reads": reads, "pages": pages, "errors": errors or {}}),
                                encoding="utf-8")

    def watch(self, given, *options, environment=None):
        return subprocess.run([sys.executable, "-I", str(SCRIPT), REPOSITORY, str(given["id"]), *options],
                              capture_output=True, text=True, cwd=str(self.directory),
                              env=self.environment if environment is None else environment)

    def called(self):
        if not self.calls.exists():
            return []
        return [json.loads(line) for line in self.calls.read_text(encoding="utf-8").splitlines()]

    def writes(self):
        return [call for call in self.called() if call["method"] != "GET"]

    def write(self, method, endpoint):
        found = [call for call in self.writes() if call["method"] == method and call["endpoint"] == endpoint]
        self.assertEqual(1, len(found), f"one {method} {endpoint} expected, written: {self.writes()}")
        return found[0]["given"]

    def assert_ok(self, result):
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)

    def test_a_red_run_without_an_open_issue_opens_one_naming_the_jobs_that_did_not_pass(self):
        red = run(528, "failure")
        self.answer(red, jobs=[job("e2e", "failure"), job("build", "success"), job("report", "skipped"),
                               job("windows", "cancelled")])
        result = self.watch(red)
        self.assert_ok(result)
        opened = self.write("POST", f"repos/{REPOSITORY}/issues")
        self.assertEqual(TITLE, opened["title"])
        self.assertEqual([LABEL], opened["labels"])
        self.assertIn(red["html_url"], opened["body"])
        self.assertIn(f"[{red['head_sha'][:7]}](https://github.com/{REPOSITORY}/commit/{red['head_sha']})",
                      opened["body"])
        self.assertIn("fix: change number 528 \\| with a bar (#528)", opened["body"])
        self.assertIn("e2e (failure), windows (cancelled)", opened["body"])
        self.assertNotIn("build (success)", opened["body"])
        self.assertNotIn("report", opened["body"])
        self.assertNotIn("body", opened["body"].split("with a bar")[1].split("\n")[0])
        self.assertEqual(1, len(self.writes()), self.writes())
        self.assertIn(f"{WORKFLOW}, run 528 on {red['head_sha'][:7]} (push): failure; opened", result.stdout)

    def test_the_label_is_created_first_when_the_repository_lacks_it(self):
        red = run(528, "failure")
        self.answer(red, jobs=[job("e2e", "failure")], label=False)
        self.assert_ok(self.watch(red))
        created = self.write("POST", f"repos/{REPOSITORY}/labels")
        self.assertEqual(LABEL, created["name"])
        self.assertEqual("b60205", created["color"])
        self.assertIn("develop", created["description"])
        self.assertEqual(["POST labels", "POST issues"],
                         [f"{call['method']} {call['endpoint'].rsplit('/', 1)[1]}" for call in self.writes()])

    def test_a_label_another_watch_run_created_meanwhile_is_used(self):
        red = run(528, "failure")
        self.answer(red, jobs=[job("e2e", "failure")], label=False,
                    errors={f"POST repos/{REPOSITORY}/labels": 422})
        self.assert_ok(self.watch(red))
        self.assertEqual([LABEL], self.write("POST", f"repos/{REPOSITORY}/issues")["labels"])

    def test_a_new_red_run_with_the_issue_open_is_added_as_a_comment(self):
        earlier, red = run(527, "failure"), run(528, "failure")
        self.answer(red, jobs=[job("e2e", "failure")], issues=[issue(12, body=f"run | {earlier['html_url']}")])
        result = self.watch(red)
        self.assert_ok(result)
        comment = self.write("POST", f"repos/{REPOSITORY}/issues/12/comments")
        self.assertIn("Red again", comment["body"])
        self.assertIn(red["html_url"], comment["body"])
        self.assertIn("e2e (failure)", comment["body"])
        self.assertEqual(1, len(self.writes()), self.writes())
        self.assertIn("added to #12", result.stdout)

    def test_a_red_run_the_issue_already_names_is_not_reported_again(self):
        red = run(528, "failure")
        for place in ("body", "comment"):
            with self.subTest(place):
                self.calls.unlink(missing_ok=True)
                body = f"run | {red['html_url']} (attempt 1)" if place == "body" else "opened"
                comments = {12: [{"body": f"Red again: {red['html_url']}"}]} if place == "comment" else None
                self.answer(red, jobs=[job("e2e", "failure")], issues=[issue(12, body=body)], comments=comments)
                result = self.watch(red)
                self.assert_ok(result)
                self.assertEqual([], self.writes())
                self.assertIn("#12 already names this run", result.stdout)

    def test_a_green_run_closes_the_open_issue(self):
        green = run(529, "success")
        self.answer(green, issues=[issue(12, body="run | made up")])
        result = self.watch(green)
        self.assert_ok(result)
        comment = self.write("POST", f"repos/{REPOSITORY}/issues/12/comments")
        self.assertIn("Green again", comment["body"])
        self.assertIn(green["html_url"], comment["body"])
        self.assertEqual({"state": "closed", "state_reason": "completed"},
                         self.write("PATCH", f"repos/{REPOSITORY}/issues/12"))
        self.assertEqual(["POST", "PATCH"], [call["method"] for call in self.writes()])
        self.assertIn("closed #12", result.stdout)

    def test_a_green_run_without_an_open_issue_writes_nothing(self):
        green = run(529, "success")
        self.answer(green)
        result = self.watch(green)
        self.assert_ok(result)
        self.assertEqual([], self.writes())
        self.assertIn(f"{WORKFLOW}, run 529 on {green['head_sha'][:7]} (push): success; no open issue", result.stdout)

    def test_the_newest_completed_run_decides_not_the_one_that_woke_the_watch(self):
        cases = {
            "an older red run completing late opens nothing": (run(9, "failure"), [run(10, "success")], [], 0),
            "an older red run completing late does not stop a newer green one closing": (
                run(9, "failure"), [run(10, "success")], [issue(12)], 2),
            "an older green run completing late does not close the issue of a newer red one": (
                run(9, "success"), [run(10, "failure")], [issue(12, body=run(10, "failure")["html_url"])], 0),
        }
        for name, (woke, newer, issues, write_count) in cases.items():
            with self.subTest(name):
                self.calls.unlink(missing_ok=True)
                self.answer(woke, newer=newer, jobs=[job("e2e", "failure")], issues=issues)
                result = self.watch(woke)
                self.assert_ok(result)
                self.assertEqual(write_count, len(self.writes()), self.writes())
                self.assertIn(f"run 10 on {newer[0]['head_sha'][:7]}", result.stdout)

    def test_only_completed_push_and_scheduled_runs_on_develop_of_this_repository_count_as_newer(self):
        woke = run(10, "success")
        ignored = [run(11, "failure", event="workflow_dispatch"), run(12, "failure", repository=FORK),
                   run(13, "failure", event="pull_request"), run(14, "failure", branch="release/9.0"),
                   run(15, None, status="in_progress"), run(16, None, status="queued")]
        self.answer(woke, newer=ignored, jobs=[job("e2e", "failure")])
        result = self.watch(woke)
        self.assert_ok(result)
        self.assertEqual([], self.writes())
        self.assertIn("run 10 on", result.stdout)

    def test_a_green_run_closes_nothing_while_a_newer_run_on_develop_has_not_completed(self):
        """#1387: run 619 failed, was started again, and run 618 of the older commit passed while the second attempt
        ran; its green closed the issue, and develop counted as green until run 619 completed"""
        still_red = run(619, "failure")
        cases = {"a newer run in its second attempt": run(619, None, status="in_progress", attempt=2),
                 "a newer run that is queued": run(619, None, status="queued"),
                 "a newer run waiting for an approval": run(619, None, status="waiting")}
        for name, unfinished in cases.items():
            with self.subTest(name):
                self.calls.unlink(missing_ok=True)
                green = run(618, "success")
                self.answer(green, newer=[unfinished], issues=[issue(12, body=f"run | {still_red['html_url']}")])
                result = self.watch(green)
                self.assert_ok(result)
                self.assertEqual([], self.writes())
                self.assertIn(f"run 618 on {green['head_sha'][:7]} (push): success; run 619 on "
                              f"{unfinished['head_sha'][:7]} is newer and has not completed ({unfinished['status']}), "
                              "it decides once it has; nothing reported", result.stdout)

    def test_an_unfinished_run_that_is_older_or_not_counted_holds_back_no_green_run(self):
        cases = {"an older run still running": (run(619, "success"), run(618, None, status="in_progress")),
                 "a newer run of a pull request": (
                     run(618, "success"), run(619, None, status="in_progress", event="pull_request")),
                 "a newer run dispatched by hand": (
                     run(618, "success"), run(619, None, status="in_progress", event="workflow_dispatch")),
                 "a newer run of a fork": (run(618, "success"), run(619, None, status="in_progress", repository=FORK))}
        for name, (green, unfinished) in cases.items():
            with self.subTest(name):
                self.calls.unlink(missing_ok=True)
                self.answer(green, newer=[unfinished], issues=[issue(12)])
                result = self.watch(green)
                self.assert_ok(result)
                self.assertEqual(["POST", "PATCH"], [call["method"] for call in self.writes()])
                self.assertIn(f"run {green['run_number']} on {green['head_sha'][:7]} (push): success; closed #12",
                              result.stdout)

    def test_a_red_run_reports_at_once_while_a_newer_run_has_not_completed(self):
        red = run(618, "failure")
        self.answer(red, newer=[run(619, None, status="in_progress")], jobs=[job("e2e", "failure")])
        result = self.watch(red)
        self.assert_ok(result)
        self.assertIn(red["html_url"], self.write("POST", f"repos/{REPOSITORY}/issues")["body"])
        self.assertIn(f"run 618 on {red['head_sha'][:7]} (push): failure; opened", result.stdout)

    def test_a_scheduled_run_counts_like_a_push(self):
        red = run(528, "failure", event="schedule")
        self.answer(red, jobs=[job("e2e", "failure")])
        result = self.watch(red)
        self.assert_ok(result)
        self.assertIn("| event | schedule |", self.write("POST", f"repos/{REPOSITORY}/issues")["body"])

    def test_timed_out_and_startup_failure_are_red(self):
        for conclusion in ("timed_out", "startup_failure"):
            with self.subTest(conclusion):
                self.calls.unlink(missing_ok=True)
                red = run(528, conclusion)
                self.answer(red)
                self.assert_ok(self.watch(red))
                self.assertIn(f"| conclusion | {conclusion} |",
                              self.write("POST", f"repos/{REPOSITORY}/issues")["body"])

    def test_a_run_that_is_neither_red_nor_green_reports_nothing(self):
        for conclusion in ("cancelled", "skipped", "neutral", "stale", None):
            with self.subTest(str(conclusion)):
                self.calls.unlink(missing_ok=True)
                given = run(528, conclusion)
                self.answer(given, issues=[issue(12)])
                result = self.watch(given)
                self.assert_ok(result)
                self.assertEqual([], self.writes())
                self.assertIn("neither red nor green, nothing reported", result.stdout)

    def test_the_issue_of_another_workflow_or_a_pull_request_is_not_this_workflows_issue(self):
        red = run(528, "failure")
        self.answer(red, jobs=[job("e2e", "failure")],
                    issues=[issue(12, title="develop is red: CodeQL"), issue(13, pull_request=True),
                            issue(14, title=f"{TITLE} again")])
        self.assert_ok(self.watch(red))
        self.assertEqual(TITLE, self.write("POST", f"repos/{REPOSITORY}/issues")["title"])

    def test_replay_reports_the_given_run_even_when_a_newer_one_passed(self):
        red = run(528, "failure")
        self.answer(red, newer=[run(529, "success")], jobs=[job("e2e", "failure")])
        result = self.watch(red, "--replay")
        self.assert_ok(result)
        body = self.write("POST", f"repos/{REPOSITORY}/issues")["body"]
        self.assertIn("Replayed by hand", body)
        self.assertIn(red["html_url"], body)
        self.assertNotIn(RUNS, [call["endpoint"] for call in self.called()])

    def test_replay_of_a_green_run_closes_the_issue_and_says_it_was_replayed(self):
        green = run(529, "success")
        self.answer(green, issues=[issue(12)])
        self.assert_ok(self.watch(green, "--replay"))
        self.assertIn("Replayed by hand", self.write("POST", f"repos/{REPOSITORY}/issues/12/comments")["body"])
        self.write("PATCH", f"repos/{REPOSITORY}/issues/12")

    def test_a_run_that_is_not_a_push_or_scheduled_run_on_develop_of_this_repository_is_refused(self):
        cases = {"dispatched by hand": run(528, "failure", event="workflow_dispatch"),
                 "from a fork": run(528, "failure", repository=FORK),
                 "of a pull request": run(528, "failure", event="pull_request"),
                 "on another branch": run(528, "failure", branch="hotfix/9.0.1")}
        for name, given in cases.items():
            for options in ((), ("--replay",)):
                with self.subTest(f"{name} {' '.join(options)}"):
                    self.calls.unlink(missing_ok=True)
                    self.answer(given, jobs=[job("e2e", "failure")])
                    result = self.watch(given, *options)
                    self.assertEqual(2, result.returncode, result.stdout + result.stderr)
                    self.assertEqual([], self.writes())
                    self.assertIn("is no push or scheduled run on develop of", result.stderr)

    def test_dry_run_writes_nothing_and_prints_what_it_would_write(self):
        red = run(528, "failure")
        self.answer(red, jobs=[job("e2e", "failure")], label=False)
        result = self.watch(red, "--dry-run")
        self.assert_ok(result)
        self.assertEqual([], self.writes())
        self.assertIn(f"would POST repos/{REPOSITORY}/labels", result.stdout)
        self.assertIn(f"would POST repos/{REPOSITORY}/issues", result.stdout)
        self.assertIn(TITLE, result.stdout)

    def test_a_question_github_does_not_answer_ends_with_exit_2_and_writes_nothing(self):
        red = run(528, "failure")
        cases = {"the run": run_endpoint(red), "the open issues": ISSUES, "the jobs": jobs_endpoint(red),
                 "the newest runs": RUNS}
        for name, endpoint in cases.items():
            with self.subTest(name):
                self.calls.unlink(missing_ok=True)
                self.answer(red, jobs=[job("e2e", "failure")], errors={endpoint: 403})
                result = self.watch(red)
                self.assertEqual(2, result.returncode, result.stdout + result.stderr)
                self.assertEqual([], self.writes())
                self.assertIn("HTTP 403", result.stderr)
                self.assertIn("nothing reported", result.stderr)

    def test_a_refused_write_ends_with_exit_2(self):
        red = run(528, "failure")
        self.answer(red, jobs=[job("e2e", "failure")], errors={f"POST repos/{REPOSITORY}/issues": 403})
        result = self.watch(red)
        self.assertEqual(2, result.returncode, result.stdout + result.stderr)
        self.assertIn("HTTP 403", result.stderr)

    def test_without_gh_the_watch_ends_with_exit_2(self):
        red = run(528, "failure")
        self.answer(red)
        environment = dict(self.environment)
        environment["PATH"] = str(self.directory / "no-such-directory")
        result = self.watch(red, environment=environment)
        self.assertEqual(2, result.returncode, result.stdout + result.stderr)
        self.assertIn("gh is not installed or not on PATH", result.stderr)

    def test_a_run_id_that_is_not_a_number_is_refused_before_github_is_asked(self):
        for given in ("abc", "12; echo", "-5", ""):
            with self.subTest(given):
                self.calls.unlink(missing_ok=True)
                result = subprocess.run([sys.executable, "-I", str(SCRIPT), REPOSITORY, given],
                                        capture_output=True, text=True, env=self.environment,
                                        cwd=str(self.directory))
                self.assertEqual(2, result.returncode, result.stdout + result.stderr)
                self.assertIn("develop watch: usage: develop_watch.py <owner/name> <run id>", result.stderr)
                self.assertEqual([], self.called())


if __name__ == "__main__":
    unittest.main()
