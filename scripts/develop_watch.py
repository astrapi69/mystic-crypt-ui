#!/usr/bin/env python3
"""The develop watch: one issue open per workflow while its newest push or scheduled run on develop is red.

The required checks guard pull requests only; what develop becomes after a merge or in the night nobody was told.
After #1333 the UI tests on develop stayed red for two hours and two pull requests were merged onto it. The workflow
develop-watch.yml starts this script whenever a run of a watched workflow on develop completes, with that run's id:

    python3 -I scripts/develop_watch.py <owner/name> <run id> [--replay] [--dry-run]

The newest completed push or scheduled run of the same workflow on develop of the same repository decides, not
necessarily the run that woke the watch: runs complete out of order, and an older red run that completes late must
not reopen what a newer green one settled. A green run says nothing while a newer such run has not completed, a
second attempt included: that run decides once it has, and until then develop is not known to be green (#1387 was
closed by run 618 of an older commit while run 619, red in its first attempt, ran its second). A red run reports at
once, whatever is still running: a red said early is taken back by the next green, a green said early hides a red
develop. A run dispatched by hand, one of a pull request and one from a fork never count. With --replay the given
run itself decides; that is for starting the watch by hand on a past run, and what it writes says it was replayed.

- red (failure, timed_out, startup_failure) and no open issue: opens "develop is red: <workflow>" with the label
  develop-red, creating the label first where the repository lacks it; the issue names the run, the commit and the
  jobs that did not pass, never a log line, so it says no more than the run's own page
- red and the issue open: adds the run as a comment, unless the issue already names it
- green (success), no newer run still running and the issue open: says so in a comment and closes the issue
- anything else (cancelled, skipped, ...): nothing; the run that replaced it reports for itself

--dry-run asks GitHub everything and writes nothing, printing each write it would make.

Exit 0 when the watch reported or had nothing to report, 2 when it could not (gh missing, a refused or unreadable
answer, a run that is no push or scheduled run on develop of the repository, a run id that is no number): a watch
that cannot ask reports no green (quality-checks.md, gate principles). Every line names the run that decided.
"""

import json
import re
import subprocess
import sys

PREFIX = "develop watch:"
BRANCH = "develop"
COUNTED_EVENTS = ("push", "schedule")
RED = ("failure", "timed_out", "startup_failure")
GREEN = ("success",)
PASSED_JOBS = ("success", "skipped")
LABEL = {"name": "develop-red", "color": "b60205",
         "description": "The newest push or scheduled run of a workflow on develop is red"}
NEWEST_RUNS = 30
GH_TIMEOUT = 60
SOURCE = "`.github/workflows/develop-watch.yml` (`scripts/develop_watch.py`)"
REPLAYED = ("Replayed by hand: the run was given to the watch by workflow_dispatch, so this is that run's result, "
            "not necessarily the state of develop now.")


class CannotReport(Exception):
    """A question GitHub did not answer, a write it refused or a run the watch does not report"""


class GitHub:
    """gh api for one repository; with dry_run every write is printed instead of made"""

    def __init__(self, repository, dry_run):
        self.repository = repository
        self.dry_run = dry_run

    def call(self, arguments, payload=None):
        try:
            completed = subprocess.run(["gh", "api", *arguments], capture_output=True, text=True,
                                       timeout=GH_TIMEOUT, input=None if payload is None else json.dumps(payload))
        except FileNotFoundError:
            raise CannotReport("gh is not installed or not on PATH")
        except subprocess.TimeoutExpired:
            raise CannotReport(f"gh api {arguments[-1]} gave no answer within {GH_TIMEOUT} seconds")
        return completed

    def read(self, endpoint, missing_is_none=False):
        completed = self.call([f"repos/{self.repository}/{endpoint}"])
        if completed.returncode != 0:
            if missing_is_none and "(HTTP 404)" in completed.stderr:
                return None
            raise CannotReport(f"gh api repos/{self.repository}/{endpoint} failed: {last_line(completed.stderr)}")
        try:
            return json.loads(completed.stdout)
        except json.JSONDecodeError as failure:
            raise CannotReport(f"gh api repos/{self.repository}/{endpoint} answered with no JSON ({failure.msg})")

    def read_pages(self, endpoint):
        """Every element of every page of a paginated JSON array"""
        completed = self.call(["--paginate", f"repos/{self.repository}/{endpoint}"])
        if completed.returncode != 0:
            raise CannotReport(f"gh api repos/{self.repository}/{endpoint} failed: {last_line(completed.stderr)}")
        elements, text, position, decoder = [], completed.stdout, 0, json.JSONDecoder()
        while position < len(text.rstrip()):
            while text[position].isspace():
                position += 1
            try:
                page, position = decoder.raw_decode(text, position)
            except json.JSONDecodeError as failure:
                raise CannotReport(f"gh api repos/{self.repository}/{endpoint} answered with no JSON ({failure.msg})")
            elements.extend(page)
        return elements

    def write(self, method, endpoint, payload, conflict_is_done=False):
        target = f"repos/{self.repository}/{endpoint}"
        if self.dry_run:
            print(f"{PREFIX} would {method} {target}: {json.dumps(payload, indent=2)}")
            return None
        completed = self.call(["-X", method, "--input", "-", target], payload)
        if completed.returncode != 0:
            if conflict_is_done and "(HTTP 422)" in completed.stderr:
                return None
            raise CannotReport(f"gh api -X {method} {target} failed: {last_line(completed.stderr)}")
        return json.loads(completed.stdout) if completed.stdout.strip() else None


def last_line(text):
    return (text.strip().splitlines() or ["no message"])[-1]


def counted(run, repository):
    """A push or scheduled run on develop of this repository, the only runs the watch reports"""
    return (run.get("head_branch") == BRANCH and run.get("event") in COUNTED_EVENTS
            and (run.get("head_repository") or {}).get("full_name") == repository)


def deciding_run(github, woke, replay):
    """The run whose conclusion is reported, and the newest counted run newer than it that has not completed, or None"""
    if not counted(woke, github.repository):
        raise CannotReport(f"run {woke.get('id')} is a {woke.get('event')} run on {woke.get('head_branch')} of "
                           f"{(woke.get('head_repository') or {}).get('full_name')}, which is no push or scheduled "
                           f"run on {BRANCH} of {github.repository}")
    if replay:
        return woke, None
    # status=completed is not asked: on 2026-12-15 that filter left out the newest completed push run of gradle.yml
    # on develop (48829284839, run 2547), which the listing without it named first
    listed = github.read(f"actions/workflows/{woke['workflow_id']}/runs?branch={BRANCH}&per_page={NEWEST_RUNS}")
    runs = [run for run in listed.get("workflow_runs", []) if counted(run, github.repository)]
    deciding = max([woke, *[run for run in runs if run.get("status") == "completed"]],
                   key=lambda run: run["run_number"])
    unfinished = [run for run in runs
                  if run.get("status") != "completed" and run["run_number"] > deciding["run_number"]]
    return deciding, max(unfinished, key=lambda run: run["run_number"], default=None)


def open_issue(github, title):
    issues = github.read(f"issues?state=open&labels={LABEL['name']}&per_page=100")
    matching = [found for found in issues if found.get("title") == title and "pull_request" not in found]
    return min(matching, key=lambda found: found["number"]) if matching else None


def names_run(github, issue, run):
    marker = f"/actions/runs/{run['id']}"
    if marker in (issue.get("body") or ""):
        return True
    comments = github.read_pages(f"issues/{issue['number']}/comments?per_page=100")
    return any(marker in (comment.get("body") or "") for comment in comments)


def failed_jobs(github, run):
    jobs = github.read(f"actions/runs/{run['id']}/attempts/{run['run_attempt']}/jobs?per_page=100")
    return [f"{job['name']} ({job.get('conclusion') or job.get('status')})" for job in jobs.get("jobs", [])
            if job.get("conclusion") not in PASSED_JOBS]


def cell(text):
    return text.replace("|", "\\|")


def commit_line(github, run):
    sha = run["head_sha"]
    subject = ((run.get("head_commit") or {}).get("message") or "").split("\n")[0]
    return f"[{sha[:7]}](https://github.com/{github.repository}/commit/{sha}) {cell(subject)}".rstrip()


def jobs_line(jobs):
    return ", ".join(cell(job) for job in jobs) or "none named (no job ran)"


def issue_body(github, workflow, run, jobs, replay):
    lines = [f'The workflow "{workflow}" did not pass on {BRANCH}.', "",
             "| | |", "|---|---|",
             f"| run | {run['html_url']} (attempt {run['run_attempt']}) |",
             f"| event | {run['event']} |",
             f"| commit | {commit_line(github, run)} |",
             f"| conclusion | {run['conclusion']} |",
             f"| jobs that did not pass | {jobs_line(jobs)} |", "",
             "A red run on develop is fixed before anything else, or the pull request that caused it is reverted "
             "(AG-077). The watch adds each further red run of the workflow on develop here and closes this issue "
             "when the next push or scheduled run passes."]
    if replay:
        lines += ["", REPLAYED]
    return "\n".join(lines + ["", f"Opened by {SOURCE}."])


def comment_body(heading, github, run, jobs, replay):
    lines = [f"{heading}: {run['html_url']} (attempt {run['run_attempt']}, {run['event']}) on "
             f"{commit_line(github, run)}."]
    if jobs is not None:
        lines.append(f"Jobs that did not pass: {jobs_line(jobs)}.")
    if replay:
        lines.append(REPLAYED)
    return "\n\n".join(lines)


def ensure_label(github):
    if github.read(f"labels/{LABEL['name']}", missing_is_none=True) is None:
        github.write("POST", "labels", LABEL, conflict_is_done=True)


def report_red(github, workflow, run, issue, replay):
    if issue is not None and names_run(github, issue, run):
        return f"#{issue['number']} already names this run, nothing written"
    jobs = failed_jobs(github, run)
    if issue is not None:
        github.write("POST", f"issues/{issue['number']}/comments",
                     {"body": comment_body("Red again", github, run, jobs, replay)})
        return f"added to #{issue['number']}"
    ensure_label(github)
    opened = github.write("POST", "issues", {"title": f"develop is red: {workflow}", "labels": [LABEL["name"]],
                                             "body": issue_body(github, workflow, run, jobs, replay)})
    return f"opened {opened['html_url']}" if opened else "would open an issue"


def report_green(github, run, issue, replay):
    if issue is None:
        return "no open issue, nothing written"
    github.write("POST", f"issues/{issue['number']}/comments",
                 {"body": comment_body("Green again", github, run, None, replay)})
    github.write("PATCH", f"issues/{issue['number']}", {"state": "closed", "state_reason": "completed"})
    return f"closed #{issue['number']}"


def watch(github, run_id, replay):
    woke = github.read(f"actions/runs/{run_id}")
    run, unfinished = deciding_run(github, woke, replay)
    workflow = github.read(f"actions/workflows/{run['workflow_id']}")["name"]
    state = f"{workflow}, run {run['run_number']} on {run['head_sha'][:7]} ({run['event']}): {run['conclusion']}"
    if run["conclusion"] not in RED + GREEN:
        return f"{state}; neither red nor green, nothing reported"
    if run["conclusion"] in GREEN and unfinished is not None:
        return (f"{state}; run {unfinished['run_number']} on {unfinished['head_sha'][:7]} is newer and has not "
                f"completed ({unfinished['status']}), it decides once it has; nothing reported")
    issue = open_issue(github, f"develop is red: {workflow}")
    if run["conclusion"] in RED:
        return f"{state}; {report_red(github, workflow, run, issue, replay)}"
    return f"{state}; {report_green(github, run, issue, replay)}"


def main(arguments):
    options = [argument for argument in arguments if argument.startswith("--")]
    positional = [argument for argument in arguments if not argument.startswith("--")]
    unknown = sorted(set(options) - {"--replay", "--dry-run"})
    if unknown or len(positional) != 2 or not re.fullmatch(r"[0-9]+", positional[1]):
        print(f"{PREFIX} usage: develop_watch.py <owner/name> <run id> [--replay] [--dry-run]; given: {arguments}",
              file=sys.stderr)
        return 2
    github = GitHub(positional[0], "--dry-run" in options)
    try:
        print(f"{PREFIX} {watch(github, positional[1], '--replay' in options)}")
    except CannotReport as failure:
        print(f"{PREFIX} {failure}; nothing reported", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
