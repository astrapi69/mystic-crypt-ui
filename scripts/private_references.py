#!/usr/bin/env python3
"""Refuses a push, and blocks a pull request, issue or comment text, that names the private notes (#1103).

The maintainer's private notes hold what this public repository must not carry: their own name and
the paths inside them, absolute paths of his machines, the ids of the private part of the rules.
Which strings those are is private too, so this repository holds only the check. The patterns live
in a list outside it, which a local setting names:

  1. the environment variable MYSTIC_CRYPT_PRIVATE_REFERENCES, which wins, or else
  2. the git config key mysticcrypt.privateReferences (read with --type=path, so ~ works).

The list holds one Python regular expression per line, searched in every line of a text. A line
whose first character that is not a blank is # is a comment, blank lines are skipped, and the
whitespace around a pattern is not part of it.

- Without a setting the check refuses: a push, a file, and a call that would publish a text. The
  message says how to name the list, or to switch the check off (the maintainer's decision of
  2026-12-07; until then it passed with "not checked", and every push from his machine went unchecked
  that way, since no list was ever named there).
- The setting none switches the check off, declared: nothing is checked, GitHub is not asked, and the
  check says so ("not checked, switched off"). A clone that is not the maintainer's sets it.
- A setting whose list cannot be read, holds no pattern or holds one that is no regular expression
  refuses: a check that cannot check does not report green.
- Every GitHub advisory id in a text (GHSA and three groups of four letters or digits, each after a
  hyphen, in any case) passes when its advisory is public: published, or published and withdrawn
  since (the maintainer's decision of 2026-12-07), which gh is asked once per id and run. A made-up
  id, in a test or an example, is an id GitHub does not know: build it at run time, or describe its
  shape, as this paragraph does. A draft, an advisory in triage, a closed one, an id nobody asked
  knows, and an id whose state cannot be asked (no gh, no login, no network, an HTTP error) are not
  published. gh asks the global advisory database first, which does not hold every published
  repository advisory: not the family's own (a 404 for the advisories this repository published,
  measured 2026-12-07 with gh 2.46.0), and not every third party's either (a 404 for the advisory
  gradle/actions published on 2026-10-28, whose repository answers "published", measured 2026-12-11
  with gh 2.46.0; why the database lacks it is not known). Then it asks the repositories of
  ADVISORY_REPOSITORIES in turn, each of which knows the state of its own advisories: every public
  repository of astrapi69 that has advisories, listed once in advisory_repositories.py for this script
  and assemble_changelog.py. A third party's advisory none of these places knows is refused as unknown,
  as any id nobody asked knows: it could be one of the family's own that is not published (the
  maintainer's decision of 2026-12-11). The refusal says to name a third party's advisory without its
  id, or to link its repository's list of advisories (https://github.com/OWNER/REPO/security/advisories,
  which carries no id, unlike the advisory's own page), and that one of the family's own that is not
  published is neither named nor hinted at.
- An id named by the full advisory URL, https://github.com/OWNER/REPO/security/advisories/ID, is asked of
  that one repository only (repos/OWNER/REPO/security-advisories/ID), since the URL names the one
  repository that can know the advisory: it passes when the answer's state is published or withdrawn,
  a third party's included (issue #1304). Nothing else is asked for it, and it is refused for a 404, a
  draft or any other state, a failed call, and a URL that is not exactly that shape with an owner and a
  repository name as GitHub allows them (http, an extra path segment, a name with other characters, a
  repository of . or ..); such a malformed URL is not asked at all, and its id is not asked bare either.
  Only the state is read, never the advisory's content. A bare id keeps the endpoints above. An id named
  bare and as a URL, or by the URLs of two repositories, passes only when every one of them passes.
- An id written with a percent escape (a hyphen of the id written as a percent escape), bare or inside a URL, in any case, is refused with a
  static message and asked of nobody: the patterns above do not see it, and decoding first would only
  add a path to get wrong. An answer whose state is no text, a gh that cannot be started and a document
  nested too deep are not answers either; and any exception the check does not expect ends in exit 2,
  which blocks a tool call, with a message that names its type only, since exit 1 would not block.
- An id that is not published passes where the text goes to a private repository, and only there (the
  maintainer's decision of 2026-12-07): for a push the repository of the remote URL, for a call the
  repository it names itself (gh --repo, a repos/OWNER/REPO endpoint of gh api, the owner and repo of
  a GitHub MCP write). gh api repos/OWNER/REPO is asked whether it is private, once per run and only
  when such an id is found. Everywhere else the id is a finding with its reason: a public target, a
  call that names no repository, and --file, which has no target. Where whether the target is private
  cannot be told (a remote that is no GitHub repository, a repository GitHub does not show, an HTTP
  error, no network) the finding says so too.
- A file that stays private until its advisory is published, a regression test of a security fix for one,
  carries a marker: a comment line whose first word is private, until and advisory joined by hyphens (after
  //, #, *, /*, <!-- or --, in any case, a reason after it allowed). A marked line passes where an unpublished
  advisory id passes, to a private repository only (the maintainer's decision of 2026-12-26); anywhere else
  it is a finding. A sentence that names the marker, as this one does, is none.
- A clean run says what it checked, so "none found" and "nothing checked" never read the same.
- A finding is named by where it is and the line of the list that found it, or the reason an advisory
  id cannot pass, never by the pattern, the text it matched or the id: the message can end up in a
  transcript or a report. For the same reason gh's own error text, which carries the URL and with it
  the id, is not passed on.

Three entry points:

  --push [<remote> <url>]  the pre-push hook (.githooks/pre-push): git's ref lines on standard
                           input. Checks the added lines and the message of every commit the push
                           adds, a commit the remote already has excluded. Exit 1 refuses the push.
  --file <path>...         checks files, for example a body file before gh. Exit 1 on a finding.
  --tool-call              the PreToolUse hook of .claude/settings.json: Claude Code's hook input
                           on standard input. Checks what a gh call (a title, a body, a body file,
                           the file of a value "$(cat <file>)") or a write tool of the GitHub MCP server would publish. Exit 2 blocks the
                           call, which is Claude Code's exit code for that; a write into a repository
                           the list itself names is not checked, since that is the private notes.
                           A git push in the call (after cd, with -C, inside bash -c) is checked as
                           --push checks it, in the repository it runs in, so that a repository
                           without this pre-push hook is checked too: the commits its refs bring
                           that no remote-tracking branch of the remote has, a push to a remote whose
                           URL the list names left unchecked.
"""

import json
import os
import re
import shlex
import subprocess
import sys

# run as python3 -I, which leaves the script's own directory off the path; appended, not prepended,
# so that nothing here shadows the standard library
sys.path.append(os.path.dirname(os.path.abspath(__file__)))
from advisory_repositories import ADVISORY_OWNER, ADVISORY_REPOSITORIES, PUBLIC_STATES  # noqa: E402
from pr_state_guard import repository_of  # noqa: E402

NAME = "private references"
VARIABLE = "MYSTIC_CRYPT_PRIVATE_REFERENCES"
GIT_KEY = "mysticcrypt.privateReferences"
SWITCHED_OFF = "none"
ZERO = "0" * 40
NOT_NAMED = (f"no pattern list is named (the variable {VARIABLE} or the git config key {GIT_KEY}): name the "
             f"list, or set either to {SWITCHED_OFF} to switch the check off")
BLOCK = 2

ADVISORY_ID = re.compile(r"\bGHSA(?:-[0-9a-z]{4}){3}\b", re.IGNORECASE)
ADVISORY_STATES = {"draft": "a draft", "triage": "in triage", "closed": "closed"}
# longer than an owner of 39, a slash and a repository of 100 with room to spare, so that a line of repeated
# URL starts is read in linear time
MAX_URL_PATH = 300
# an advisory's own page, read loosely so that a malformed one is found and refused rather than missed
ADVISORY_URL = re.compile(r"\b(?P<scheme>https?)://github\.com/(?P<path>\S{0,%d}?)/security/advisories/"
                          r"(?P<id>GHSA(?:-[0-9a-z]{4}){3})\b" % MAX_URL_PATH, re.IGNORECASE)
# an id with a percent escape in it (a hyphen of the id written as a percent escape), which neither pattern above sees: at most 14 characters of an
# id's 15 after GHSA come before the escape, so a valid id followed by an escape (GHSA-...%20) is not this
ENCODED_ID = re.compile(r"\bGHSA[-0-9a-z]{0,14}%[0-9a-f]{2}", re.IGNORECASE)
ENCODED_ID_REFUSAL = "written with a percent escape: write the id plainly, or leave it out"
# the names GitHub allows: an owner of 1 to 39 letters, digits and inner hyphens, a repository of 1 to 100
# letters, digits, hyphens, underscores and dots
REPOSITORY_PATH = re.compile(r"(?P<owner>[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?)/"
                             r"(?P<name>[A-Za-z0-9._-]{1,100})")
MALFORMED_URL = ("named by a malformed advisory URL: it must be https://github.com/OWNER/REPO/security/advisories/ID "
                 "with an owner and a repository name as GitHub allows them")
HTTP_STATUS = re.compile(r"\(HTTP (\d{3})\)")
GH_LOGGED_OUT = 4
GH_TIMEOUT = 20
GITHUB = "github.com"
API_REPOSITORY = re.compile(r"^/?repos/([^/?#]+)/([^/?#]+)")
NO_SINGLE_REPOSITORY = "the call names no single repository on github.com"

# the marker of a file that stays private until its advisory is published: the first word of a comment line (after
# //, #, *, /*, <!-- or --), in any case, a reason after it allowed. Joined from its words, so that this file holds no
# line that carries it; a sentence that names it, as a document does, is no marker
MARKER = "-".join(("private", "until", "advisory"))
MARKER_LINE = re.compile(r"^\s*(?://+|#+|/?\*+|<!--|--)\s*" + re.escape(MARKER) + r"(?![\w-])", re.IGNORECASE)
MARKED = "the marker of a file kept private until its advisory is published"

HUNK = re.compile(r"^(@@+) (?:-\d+(?:,\d+)? )+\+(\d+)(?:,\d+)? @@")
PUNCTUATION = set("();<>|&\n")
SHELLS = {"bash", "sh", "zsh", "dash"}
GH_TEXT_GROUPS = {"pr", "issue", "release"}
GH_TEXT_OPTIONS = {"--title", "-t", "--body", "-b", "--notes", "-n", "--subject"}
GH_FILE_OPTIONS = {"--body-file", "-F", "--notes-file"}
READ_BY_THE_SHELL = re.compile(r"\$\(\s*(?:cat\s+|<\s*)([^\s()]+)\s*\)")
GH_REPOSITORY_OPTIONS = {"--repo", "-R"}
API_FIELD_OPTIONS = {"-f": False, "--raw-field": False, "-F": True, "--field": True}
API_VALUE_OPTIONS = {"-X", "--method", "-H", "--header", "-q", "--jq", "-t", "--template", "--hostname",
                     "-p", "--preview", "--cache", "--input"}
# a command that may hold a git push; only such a command is split into words for one
GIT_PUSH = re.compile(r"\bgit\b.*\bpush\b", re.DOTALL)
# git's own options before the command that take a value of their own (git(1)), -C handled apart
GIT_VALUE_OPTIONS = {"-c", "--git-dir", "--work-tree", "--namespace", "--config-env", "--exec-path"}
# the options of git push that take the next word as their value (git-push(1))
PUSH_VALUE_OPTIONS = {"--repo", "--receive-pack", "--exec", "-o", "--push-option"}
PUSH_DELETES = {"-d", "--delete"}
PUSH_ALL_BRANCHES = {"--all", "--branches", "--mirror"}
MCP_GITHUB = "mcp__github__"
MCP_READ = re.compile(r"^mcp__github__(?:(?:get|list|search)_.*|.*_(?:read|get|list))$")


class Refusal(Exception):
    """The check cannot check: the list, a text or what a push adds cannot be read"""


def counted(number, word):
    return f"{number} {word}" + ("" if number == 1 else "s")


def located_setting(environ, cwd):
    """(what names the list, the path it names), or None where nothing names one"""
    if VARIABLE in environ:
        return f"the variable {VARIABLE}", os.path.expanduser(environ[VARIABLE])
    try:
        result = subprocess.run(["git", "config", "--type=path", "--get", GIT_KEY], capture_output=True,
                                text=True, cwd=cwd)
    except FileNotFoundError:
        return None
    if result.returncode == 1:
        return None
    if result.returncode:
        raise Refusal(f"the git config key {GIT_KEY} cannot be read: {result.stderr.strip()[:300]}")
    return f"the git config key {GIT_KEY}", result.stdout.rstrip("\n")


def load_patterns(source, path):
    """[(line of the list, compiled pattern)] of the list the setting names"""
    try:
        with open(path, encoding="utf-8") as handle:
            lines = handle.read().splitlines()
    except OSError as failure:
        raise Refusal(f"the pattern list that {source} names cannot be read ({reason(failure)})")
    except UnicodeDecodeError:
        raise Refusal(f"the pattern list that {source} names cannot be read (it is not UTF-8)")
    compiled = []
    for number, line in enumerate(lines, 1):
        pattern = line.strip()
        if not pattern or pattern.startswith("#"):
            continue
        try:
            compiled.append((number, re.compile(pattern)))
        except re.error as failure:
            raise Refusal(f"line {number} of the pattern list that {source} names is no regular expression "
                          f"({failure.msg})")
    if not compiled:
        raise Refusal(f"the pattern list that {source} names holds no pattern")
    return compiled


def configured_patterns(environ, cwd):
    """(what names the list, its patterns), the patterns None where the setting switches the check off;
    refuses where nothing names a list, since a check that is not set up cannot check"""
    setting = located_setting(environ, cwd)
    if setting is None:
        raise Refusal(NOT_NAMED)
    source, value = setting
    if value.strip() == SWITCHED_OFF:
        return source, None
    return source, load_patterns(source, value)


def switched_off(source):
    return f"{NAME}: not checked, switched off: {source} is {SWITCHED_OFF}"


class Unanswered(Exception):
    """gh gave no answer about an advisory or a repository; final where asking the next endpoint cannot
    answer either"""

    def __init__(self, reason, final=False):
        super().__init__(reason)
        self.final = final


def gh_get(endpoint):
    """The JSON object gh api answers for the endpoint (an advisory, a repository), or None for a 404.
    gh's own error text is never passed on: it carries the URL, and with it the advisory id"""
    try:
        result = subprocess.run(["gh", "api", endpoint], capture_output=True, text=True, timeout=GH_TIMEOUT)
    except FileNotFoundError:
        raise Unanswered("gh is not installed", final=True)
    except OSError:
        raise Unanswered("gh could not be started", final=True)
    except subprocess.TimeoutExpired:
        raise Unanswered(f"GitHub did not answer within {GH_TIMEOUT} seconds", final=True)
    if result.returncode == 0:
        try:
            advisory = json.loads(result.stdout)
        except (ValueError, RecursionError):
            advisory = None
        if not isinstance(advisory, dict):
            raise Unanswered("gh answered with something that is no JSON object")
        return advisory
    if result.returncode == GH_LOGGED_OUT:
        raise Unanswered("gh is not logged in", final=True)
    status = HTTP_STATUS.search(result.stderr)
    if status is None:
        raise Unanswered(f"GitHub did not answer (gh exited {result.returncode})", final=True)
    if status.group(1) == "404":
        return None
    raise Unanswered(f"GitHub answered HTTP {status.group(1)}")


def advisory_endpoints(advisory_id):
    """(endpoint, whether it is the global database) in the order they are asked"""
    yield f"advisories/{advisory_id}", True
    for repository in ADVISORY_REPOSITORIES:
        yield f"repos/{ADVISORY_OWNER}/{repository}/security-advisories/{advisory_id}", False


def state_refusal(advisory, global_database):
    """None for an advisory that was published, withdrawn ones included since they stay public (the
    maintainer's decision of 2026-12-07), else why its id cannot pass. The global database lists
    published advisories only"""
    if global_database:
        return None
    state = advisory.get("state")
    if not isinstance(state, str):
        return "cannot be asked: GitHub answered a state that is no text"
    if state in PUBLIC_STATES:
        return None
    return ADVISORY_STATES.get(state, f"in the state {state}")


class Advisories:
    """Why each advisory id may not be published, None where it may, asked of gh once per id and run, and
    once per repository for an id named by an advisory URL"""

    def __init__(self):
        self.refusals = {}

    def __len__(self):
        return len({advisory_id for _, advisory_id in self.refusals})

    def refusal(self, advisory_id, repository=None):
        """repository is the owner/name of the advisory URL that names the id, None for a bare id"""
        key = (repository.lower() if repository else None, canonical(advisory_id))
        if key not in self.refusals:
            self.refusals[key] = asked(key[1]) if repository is None else asked_in(repository, key[1])
        return self.refusals[key]


def canonical(advisory_id):
    """GHSA in capitals and the rest in small letters, the way GitHub writes an advisory id"""
    return "GHSA" + advisory_id[4:].lower()


def asked(advisory_id):
    """The first answer decides: an advisory is in exactly one repository. Where no endpoint knows the id
    and one could not be asked, that one might have known it, so the id cannot pass either way"""
    failure = None
    for endpoint, global_database in advisory_endpoints(advisory_id):
        try:
            advisory = gh_get(endpoint)
        except Unanswered as unanswered:
            failure = failure or str(unanswered)
            if unanswered.final:
                break
            continue
        if advisory is not None:
            return state_refusal(advisory, global_database)
    if failure:
        return f"cannot be asked: {failure}"
    return ("unknown to GitHub's advisory database and to the family's repositories; a third party's advisory "
            "the global database does not hold is unknown here too: name it without its id, or link the list "
            "https://github.com/OWNER/REPO/security/advisories rather than the advisory's own page, whose address "
            "carries the id; one of the family's own that is not published is neither named nor hinted at")


def asked_in(repository, advisory_id):
    """Why an advisory named by the URL of its repository cannot pass, None where it may. Only that repository
    is asked, since the URL names the one repository that can know the advisory, and nothing else rescues an
    id it does not know: a 404, an error and a state other than published or withdrawn all refuse"""
    try:
        advisory = gh_get(f"repos/{repository}/security-advisories/{advisory_id}")
    except Unanswered as unanswered:
        return f"cannot be asked: {unanswered}"
    if advisory is None:
        return "unknown to the repository its URL names"
    return state_refusal(advisory, False)


def advisory_references(text):
    """(references, refusals) of a text: references are (owner/name or None, canonical id) of every advisory
    id in it, None for a bare id; refusals are the static reasons a text cannot pass whatever GitHub says: an
    advisory URL that names no valid repository, and an id written with a percent escape. An id inside a URL
    is read from the URL only, so a malformed URL is refused and not rescued by asking for its id bare, while
    an id that also stands bare elsewhere in the text is a reference of its own"""
    references = {}
    refusals = []
    if ENCODED_ID.search(text):
        refusals.append(ENCODED_ID_REFUSAL)
    inside = []
    for match in ADVISORY_URL.finditer(text):
        inside.append(match.span("id"))
        repository = advisory_url_repository(match)
        if repository is None:
            if MALFORMED_URL not in refusals:
                refusals.append(MALFORMED_URL)
        else:
            references[(repository, canonical(match.group("id")))] = None
    for match in ADVISORY_ID.finditer(text):
        if match.span() not in inside:
            references[(None, canonical(match.group()))] = None
    return list(references), refusals


def advisory_url_repository(match):
    """owner/name of the repository a matched advisory URL names, None where the URL is not exactly
    https://github.com/OWNER/REPO/security/advisories/ID with names GitHub allows"""
    if match.group("scheme").lower() != "https":
        return None
    path = REPOSITORY_PATH.fullmatch(match.group("path"))
    if path is None or path.group("name") in (".", ".."):
        return None
    return f"{path.group('owner')}/{path.group('name')}"


def named_repository(spec):
    """owner/name of the repository on github.com a gh --repo value names (a URL, HOST/OWNER/REPO or
    OWNER/REPO), else None; read by the parser of remote URLs, which takes github.com exactly"""
    for url in (spec, f"https://{spec}", f"https://{GITHUB}/{spec}"):
        repository = repository_of(url)
        if repository:
            return repository
    return None


class Target:
    """The repository a text goes to, and whether it is private, which gh is asked only when an advisory
    id that is not published needs it, and then once. A repository of None cannot be told, for the
    reason the target carries"""

    def __init__(self, repository, unknown=None):
        self.repository = repository
        self.unknown = unknown
        self.answer = None

    def private(self):
        """(True, None) for a private repository, (False, None) for a public one, (None, why) where it
        cannot be told"""
        if self.answer is None:
            self.answer = self.asked()
        return self.answer

    def asked(self):
        if self.repository is None:
            return None, self.unknown
        try:
            repository = gh_get(f"repos/{self.repository}")
        except Unanswered as unanswered:
            return None, str(unanswered)
        if repository is None:
            return None, "GitHub does not show it"
        private = repository.get("private")
        if not isinstance(private, bool):
            return None, "GitHub did not say whether it is private"
        return private, None


def named_target(specs):
    """The target of a call that names its repository (gh --repo, an MCP owner and repo), None for a call
    that names none"""
    if not specs:
        return None
    repositories = {named_repository(spec) for spec in specs}
    if len(repositories) != 1 or None in repositories:
        return Target(None, NO_SINGLE_REPOSITORY)
    return Target(repositories.pop())


def endpoint_target(endpoint, hostname):
    """The target of a gh api call whose endpoint is a repository's (repos/OWNER/REPO/...), None for any
    other endpoint"""
    match = API_REPOSITORY.match(endpoint or "")
    if not match:
        return None
    if hostname and hostname.lower() != GITHUB:
        return Target(None, NO_SINGLE_REPOSITORY)
    repository = named_repository("/".join(match.groups()))
    return Target(repository) if repository else Target(None, NO_SINGLE_REPOSITORY)


class Checker:
    """What one run checks every line against: the patterns of the list, the state of every advisory id,
    which a finding names by its reason only, and the marker of a file kept private until its advisory is
    published. An id that is not published and a marked line pass where the target is a private repository
    (the maintainer's decisions of 2026-12-07 and 2026-12-26); without a target, as for --file and for a call
    that names no repository, they do not"""

    def __init__(self, patterns, target=None):
        self.patterns = patterns
        self.advisories = Advisories()
        self.target = target
        self.let_through = set()
        self.marked = 0

    def line(self, where, number, text):
        findings = [f"{where} line {number}: pattern on line {list_line} of the list"
                    for list_line, pattern in self.patterns if pattern.search(text)]
        references, refusals = advisory_references(text)
        for refusal in refusals:
            findings.append(f"{where} line {number}: an advisory id, {refusal}")
        for repository, advisory_id in references:
            reason = self.advisories.refusal(advisory_id, repository)
            if reason:
                reason = self.unpublished(advisory_id, reason)
            if reason:
                findings.append(f"{where} line {number}: an advisory id, {reason}")
        if MARKER_LINE.search(text):
            reason = self.held_back(MARKED)
            if reason:
                findings.append(f"{where} line {number}: {reason}")
            else:
                self.marked += 1
        return findings

    def unpublished(self, advisory_id, reason):
        """Why an id that is not published cannot pass here, or None where the target is private"""
        reason = self.held_back(reason)
        if reason is None:
            self.let_through.add(advisory_id)
        return reason

    def held_back(self, reason):
        """Why what may go only to a private repository cannot go here, or None where the target is private"""
        if self.target is None:
            return reason
        private, unknown = self.target.private()
        if private:
            return None
        if private is None:
            return f"{reason}; whether the target is private cannot be told: {unknown}"
        return reason

    def text(self, where, text):
        """(findings, number of lines) of one text"""
        lines = text.splitlines()
        findings = []
        for number, line in enumerate(lines, 1):
            findings.extend(self.line(where, number, line))
        return findings, len(lines)

    def summary(self):
        """What a clean run says about the advisory ids and the marked lines, after what it says about the
        patterns"""
        named = len(self.advisories)
        if named == 0:
            said = ", no advisory id named"
        elif not self.let_through:
            said = f", {counted(named, 'advisory id')} named and published"
        else:
            said = (f", {counted(named, 'advisory id')} named, {len(self.let_through)} not published and let "
                    f"through: the target is a private repository")
        if self.marked:
            said += f", {counted(self.marked, 'marked line')} let through: the target is a private repository"
        return said


def reason(failure):
    """Why a file could not be opened, without its path: the path of the list is private too"""
    return failure.strerror or type(failure).__name__


def read_text(path, what):
    try:
        with open(path, encoding="utf-8", errors="replace") as handle:
            return handle.read()
    except OSError as failure:
        raise Refusal(f"{what} cannot be read ({reason(failure)})")


# --push


def git(*arguments):
    result = subprocess.run(["git", "-c", "core.quotePath=false", *arguments], capture_output=True, text=True,
                            errors="replace")
    if result.returncode:
        raise Refusal(f"git {arguments[0]} failed, so what the push adds cannot be told: "
                      f"{(result.stderr or result.stdout).strip()[:300]}")
    return result.stdout


def pushed_refs(stdin):
    """(local sha, remote sha or None for a new ref) of every ref the push writes, deletions left out"""
    for line in stdin:
        parts = line.split()
        if len(parts) != 4 or parts[1] == ZERO:
            continue
        yield parts[1], None if parts[3] == ZERO else parts[3]


def known_commit(sha):
    return subprocess.run(["git", "cat-file", "-e", f"{sha}^{{commit}}"], capture_output=True).returncode == 0


def remote_branches(remote_name):
    """The remote-tracking branches that stand for what the remote has: those of the remote when git
    knows it by that name, all of them when the push names a URL instead"""
    return f"--remotes={remote_name}" if remote_name in git("remote").split() else "--remotes"


def commits_added(local, remote, remote_branches_option):
    """The commits of local that neither the remote ref nor a remote-tracking branch of the remote has"""
    excluded = [remote] if remote and known_commit(remote) else []
    return git("rev-list", "--reverse", local, "--not", *excluded, remote_branches_option).split()


def added_lines(sha):
    """(path, line number, text) of every line the commit adds; of a merge, only what it adds beyond all
    of its parents (the combined diff), since what a parent brings is checked as that parent's commit"""
    parents = len(git("show", "-s", "--format=%P", sha).split())
    arguments = ["diff-tree", "-r", "-p", "-U0", "-M", "--no-color", "--no-ext-diff", "--no-commit-id", "--root"]
    if parents > 1:
        arguments.append("--cc")
    width, path, number, in_header = 1, None, 0, False
    for line in git(*arguments, sha).splitlines():
        if line.startswith("diff "):
            in_header, path = True, None
            continue
        hunk = HUNK.match(line)
        if hunk:
            in_header = False
            width, number = len(hunk.group(1)) - 1, int(hunk.group(2))
            continue
        if in_header:
            if line.startswith("+++ "):
                target = line[4:]
                path = None if target == "/dev/null" else target[2:] if target.startswith("b/") else target
            continue
        prefix = line[:width]
        if path is None or line.startswith("\\") or "-" in prefix:
            continue
        if set(prefix) == {"+"}:
            yield path, number, line[width:]
        number += 1


def push_target(arguments):
    """The repository the push goes to, from the URL git hands the hook"""
    if len(arguments) < 2:
        return Target(None, "the push names no remote URL")
    return Target(repository_of(arguments[1]), "the remote is no GitHub repository")


def pushed_commits(arguments, ref_lines):
    """Every commit the push adds, in order, each once"""
    remote_option = remote_branches(arguments[0] if arguments else None)
    commits = []
    for local, remote in pushed_refs(ref_lines):
        for sha in commits_added(local, remote, remote_option):
            if sha not in commits:
                commits.append(sha)
    return commits


def checked_commits(checker, commits):
    """(findings, added lines) of the added lines and the message of every commit"""
    findings, lines = [], 0
    for sha in commits:
        for path, number, text in added_lines(sha):
            lines += 1
            findings.extend(checker.line(f"commit {sha[:12]} {path}", number, text))
        found, _ = checker.text(f"commit {sha[:12]} message", git("show", "-s", "--format=%B", sha))
        findings.extend(found)
    return findings, lines


NOTHING_PUSHED = "nothing to check, the push adds no commit the remote does not have"
REWRITE = ("  None of these commits is pushed yet: rewrite them so that no commit carries what was found "
           "(a new commit on top leaves it readable), then push again.")


def push_summary(lines, commits, patterns, checker):
    return (f"{counted(lines, 'added line')} and {counted(len(commits), 'commit message')} checked against "
            f"{counted(len(patterns), 'pattern')}, none found{checker.summary()}")


def check_push(arguments, stdin, out, environ):
    # read to the end first, so the hook that writes the lines never writes into a closed pipe
    ref_lines = stdin.read().splitlines()
    try:
        source, patterns = configured_patterns(environ, None)
        if patterns is None:
            print(switched_off(source), file=out)
            return 0
        checker = Checker(patterns, push_target(arguments))
        commits = pushed_commits(arguments, ref_lines)
        findings, lines = checked_commits(checker, commits)
    except Refusal as failure:
        print(f"{NAME}: push refused, {failure}", file=out)
        return 1
    if not commits:
        print(f"{NAME}: {NOTHING_PUSHED}", file=out)
        return 0
    if findings:
        print(f"{NAME}: push refused, {counted(len(findings), 'finding')}:", file=out)
        for finding in findings:
            print(f"  {finding}", file=out)
        print(REWRITE, file=out)
        return 1
    print(f"{NAME}: {push_summary(lines, commits, patterns, checker)}", file=out)
    return 0


# --file


def check_files(paths, out, environ):
    try:
        source, patterns = configured_patterns(environ, None)
        if patterns is None:
            print(switched_off(source), file=out)
            return 0
        if not paths:
            raise Refusal("no file was named")
        checker = Checker(patterns)
        findings, lines = [], 0
        for path in paths:
            found, count = checker.text(path, read_text(path, path))
            findings.extend(found)
            lines += count
    except Refusal as failure:
        print(f"{NAME}: refused, {failure}", file=out)
        return 1
    if findings:
        print(f"{NAME}: {counted(len(findings), 'finding')}:", file=out)
        for finding in findings:
            print(f"  {finding}", file=out)
        return 1
    print(f"{NAME}: {counted(len(paths), 'file')} of {counted(lines, 'line')} checked against "
          f"{counted(len(patterns), 'pattern')}, none found{checker.summary()}", file=out)
    return 0


# --tool-call


class Invocation:
    """One call that publishes texts: where they go (as the call names it, and as the Target of the
    repository it names, None where it names none), and the texts as (label, kind, value), kind being
    "text" (the value is the text), "file" (the value is a path) or "stdin" (a text nobody can see)"""

    def __init__(self, targets, items, target=None):
        self.targets = targets
        self.items = items
        self.target = target


def words_of(command):
    lexer = shlex.shlex(command, posix=True, punctuation_chars="".join(sorted(PUNCTUATION)))
    lexer.whitespace = " \t\r"
    lexer.whitespace_split = True
    lexer.commenters = ""
    return list(lexer)


def is_operator(word):
    return bool(word) and set(word) <= PUNCTUATION


def is_separator(word):
    return is_operator(word) and not set(word) & set("<>")


class PushInvocation:
    """One git push: the directory it runs in, its positional arguments (the repository, then the refspecs)
    and its options"""

    def __init__(self, cwd, positionals, options):
        self.cwd = cwd
        self.positionals = positionals
        self.options = options


def gh_invocations(command, cwd, depth=0):
    """Every gh call in a shell command that publishes a text, and every git push, a bash -c inside it
    included"""
    if not re.search(r"\bgh\b", command) and not GIT_PUSH.search(command):
        return []
    try:
        words = words_of(command)
    except ValueError as failure:
        raise Refusal(f"the command cannot be split into words ({failure}), so the gh call or git push in it "
                      f"cannot be checked; give gh its text in a file of its own, and run git push on its own")
    invocations = []
    index = 0
    while index < len(words):
        if is_separator(words[index]):
            index += 1
            continue
        end = index
        while end < len(words) and not is_separator(words[end]):
            end += 1
        segment = words[index:end]
        if segment[0] == "cd" and len(segment) > 1:
            cwd = resolved(cwd, segment[1])
        else:
            invocations.extend(segment_invocations(segment, cwd, depth))
        index = end
    return invocations


def segment_invocations(segment, cwd, depth):
    """The gh call or git push of one simple command, also behind env, sudo, time and the like, or those of
    the script a shell runs with -c"""
    for position, word in enumerate(segment):
        if word == "gh" or word.endswith("/gh"):
            invocation = gh_invocation(segment[position + 1:], cwd)
            return [invocation] if invocation else []
        if word == "git" or word.endswith("/git"):
            invocation = git_push_invocation(segment[position + 1:], cwd)
            return [invocation] if invocation else []
        if os.path.basename(word) in SHELLS and depth < 5:
            script = shell_script(segment[position + 1:])
            if script is not None:
                return gh_invocations(script, cwd, depth + 1)
    return []


def git_push_invocation(words, cwd):
    """The git push of the words after git, None for any other git command"""
    index = 0
    while index < len(words) and words[index].startswith("-"):
        if words[index] == "-C" and index + 1 < len(words):
            cwd = resolved(cwd, words[index + 1])
            index += 2
        else:
            index += 2 if words[index] in GIT_VALUE_OPTIONS else 1
    if index >= len(words) or words[index] != "push":
        return None
    arguments = words[index + 1:]
    positionals, options, repository = [], set(), None
    position = 0
    while position < len(arguments):
        word = arguments[position]
        if is_operator(word):
            # a redirection and its target, as in 2>&1 or > log
            position += 2
            continue
        if word.isdigit() and position + 1 < len(arguments) and is_operator(arguments[position + 1]):
            # the file descriptor of a redirection
            position += 1
            continue
        if word in PUSH_VALUE_OPTIONS:
            if word == "--repo" and position + 1 < len(arguments):
                repository = arguments[position + 1]
            position += 2
            continue
        if word.startswith("--repo="):
            repository = word.split("=", 1)[1]
        elif word.startswith("-"):
            options.add(word.split("=", 1)[0])
        else:
            positionals.append(word)
        position += 1
    if repository is not None and not positionals:
        positionals = [repository]
    return PushInvocation(cwd, positionals, options)


def shell_script(arguments):
    """The command string of a shell started with -c (also within -lc, -ec and the like), or None"""
    for position, argument in enumerate(arguments[:-1]):
        if argument.startswith("-") and not argument.startswith("--") and "c" in argument[1:]:
            return arguments[position + 1]
    return None


def option_value(words, index, options):
    """(option, value, next index) when words[index] is one of the options with its value, else None"""
    word = words[index]
    if word.startswith("--") and "=" in word:
        option, value = word.split("=", 1)
        return (option, value, index + 1) if option in options else None
    if word in options:
        return (word, words[index + 1], index + 2) if index + 1 < len(words) else None
    if not word.startswith("--") and word[:2] in options and len(word) > 2:
        return word[:2], word[2:], index + 1
    return None


def resolved(cwd, path):
    return os.path.normpath(os.path.join(cwd, os.path.expanduser(os.path.expandvars(path))))


def gh_invocation(words, cwd):
    """The texts one gh call publishes: a pr, issue or release command's title, body and notes, and the
    fields and input of gh api; None for a call that publishes nothing"""
    stdin_file = None
    for index, word in enumerate(words[:-1]):
        if word == "<":
            stdin_file = resolved(cwd, words[index + 1])
    positionals = [word for word in words if not word.startswith("-") and not is_operator(word)]
    group = positionals[0] if positionals else None
    if group == "api":
        return api_invocation(words, cwd, stdin_file)
    if group not in GH_TEXT_GROUPS:
        return None
    targets, items = [], []
    index = 0
    while index < len(words):
        found = option_value(words, index, GH_TEXT_OPTIONS | GH_FILE_OPTIONS | GH_REPOSITORY_OPTIONS)
        if not found:
            index += 1
            continue
        option, value, index = found
        if option in GH_REPOSITORY_OPTIONS:
            targets.append(value)
        elif option in GH_TEXT_OPTIONS:
            items.append(text_item(option, value, cwd, stdin_file))
        else:
            items.append(file_item(option, value, cwd, stdin_file))
    return Invocation(targets, items, named_target(targets)) if items else None


def file_item(option, value, cwd, stdin_file):
    if value == "-":
        return (option, "file", stdin_file) if stdin_file else (option, "stdin", None)
    return option, "file", resolved(cwd, value)


def text_item(label, value, cwd, stdin_file):
    """A text written out, or, for a value that is exactly $(cat <file>) or $(< <file>), the file the shell
    reads it from: the shell publishes that file's content, and its path is never published"""
    read = READ_BY_THE_SHELL.fullmatch(value.strip())
    return file_item(label, read.group(1), cwd, stdin_file) if read else (label, "text", value)


def api_invocation(words, cwd, stdin_file):
    method, endpoint, hostname, items = None, None, None, []
    index = words.index("api") + 1
    while index < len(words):
        word = words[index]
        found = option_value(words, index, set(API_FIELD_OPTIONS) | API_VALUE_OPTIONS)
        if found:
            option, value, index = found
            if option in ("-X", "--method"):
                method = value.upper()
            elif option == "--hostname":
                hostname = value
            elif option == "--input":
                items.append(file_item(option, value, cwd, stdin_file))
            elif option in API_FIELD_OPTIONS:
                key, _, field = value.partition("=")
                if API_FIELD_OPTIONS[option] and field.startswith("@"):
                    items.append(file_item(f"{option} {key}", field[1:], cwd, stdin_file))
                else:
                    items.append(text_item(f"{option} {key}", field, cwd, stdin_file))
            continue
        if endpoint is None and not word.startswith("-") and not is_operator(word):
            endpoint = word
        index += 1
    if method == "GET" or not items:
        return None
    return Invocation([endpoint] if endpoint else [], items, endpoint_target(endpoint, hostname))


def strings_of(value, label=""):
    """(label, string) of every string in a JSON value, labelled by where it sits"""
    if isinstance(value, str):
        yield label, value
    elif isinstance(value, dict):
        for key, item in value.items():
            yield from strings_of(item, f"{label}.{key}" if label else str(key))
    elif isinstance(value, list):
        for position, item in enumerate(value):
            yield from strings_of(item, f"{label}[{position}]")


def mcp_invocation(tool_name, tool_input):
    """Every text a write tool of the GitHub MCP server carries; None for a read tool"""
    if MCP_READ.match(tool_name):
        return None
    owner, repository = tool_input.get("owner"), tool_input.get("repo")
    targets = []
    if isinstance(repository, str):
        targets.append(f"{owner}/{repository}" if isinstance(owner, str) else repository)
    items = [(label, "text", text) for label, text in strings_of(tool_input)]
    return Invocation(targets, items, named_target(targets)) if items else None


def invocations_of(raw):
    """What the call a PreToolUse hook input describes would publish, as invocations"""
    call = json.loads(raw)
    if not isinstance(call, dict) or not isinstance(call.get("tool_input"), dict):
        raise ValueError("the hook input is no JSON object with a tool_input object")
    tool_name, tool_input = call.get("tool_name"), call["tool_input"]
    if tool_name == "Bash":
        command = tool_input.get("command")
        if not isinstance(command, str):
            raise ValueError("the Bash call carries no command")
        cwd = call.get("cwd") if isinstance(call.get("cwd"), str) else os.getcwd()
        return gh_invocations(command, cwd)
    if isinstance(tool_name, str) and tool_name.startswith(MCP_GITHUB):
        invocation = mcp_invocation(tool_name, tool_input)
        return [invocation] if invocation else []
    return []


def check_texts(invocations, checker):
    """(findings, texts, lines, skipped) over every invocation a pattern list does not name as its target"""
    findings, texts, lines, skipped = [], 0, 0, 0
    for invocation in invocations:
        if any(pattern.search(target) for target in invocation.targets for _, pattern in checker.patterns):
            skipped += 1
            continue
        checker.target = invocation.target
        for label, kind, value in invocation.items:
            if kind == "stdin":
                raise Refusal(f"{label} takes its text from standard input, which this check cannot see; give it a "
                              f"file instead")
            if kind == "file":
                label = f"{label} {value}"
                value = read_text(value, f"the file of {label}")
            found, count = checker.text(label, value)
            findings.extend(found)
            texts += 1
            lines += count
    return findings, texts, lines, skipped


def config_value(key):
    result = subprocess.run(["git", "config", "--get", key], capture_output=True, text=True, errors="replace")
    value = result.stdout.strip()
    return value if result.returncode == 0 and value else None


def default_push_remote():
    """The remote a git push without a repository goes to: the branch's pushRemote, remote.pushDefault, the
    branch's remote, else origin (git-push(1), git-config(1))"""
    branch = subprocess.run(["git", "symbolic-ref", "--short", "-q", "HEAD"], capture_output=True, text=True,
                            errors="replace").stdout.strip()
    keys = [f"branch.{branch}.pushRemote", "remote.pushDefault", f"branch.{branch}.remote"] if branch \
        else ["remote.pushDefault"]
    for key in keys:
        value = config_value(key)
        if value:
            return value
    return "origin"


def push_sources(refspecs, options):
    """The local side of every ref the push writes: the source of each refspec, the branches or tags its
    options name, and HEAD where it names neither; a deletion writes none"""
    if options & PUSH_DELETES:
        return []
    sources = []
    if options & PUSH_ALL_BRANCHES:
        sources += git("for-each-ref", "--format=%(refname)", "refs/heads").split()
    if options & {"--mirror", "--tags"}:
        sources += git("for-each-ref", "--format=%(refname)", "refs/tags").split()
    words = list(refspecs)
    while words:
        spec = words.pop(0)
        if spec == "tag" and words:
            sources.append(f"refs/tags/{words.pop(0)}")
            continue
        source = spec.lstrip("+").split(":", 1)[0]
        if source:
            sources.append(source)
    if not refspecs and not options & (PUSH_ALL_BRANCHES | {"--tags"}):
        sources.append("HEAD")
    return sources


def ref_line(source):
    """The line git hands a pre-push hook for a ref the push writes, as for a ref the remote does not have"""
    result = subprocess.run(["git", "rev-parse", "--verify", "-q", source], capture_output=True, text=True,
                            errors="replace")
    if result.returncode:
        raise Refusal("the push names a ref git does not know, so what it adds cannot be told")
    return f"{source} {result.stdout.strip()} refs/pushed {ZERO}"


def checked_push(invocation, patterns):
    """(findings, what a clean check says) of one git push, read in the repository it runs in"""
    started_in = os.getcwd()
    try:
        try:
            os.chdir(invocation.cwd)
        except OSError:
            raise Refusal("the push runs in a directory that cannot be entered, so what it adds cannot be told")
        git("rev-parse", "--show-toplevel")
        repository = invocation.positionals[0] if invocation.positionals else default_push_remote()
        url = (git("remote", "get-url", "--push", repository).strip() if repository in git("remote").split()
               else repository)
        if any(pattern.search(url) for _, pattern in patterns):
            return [], "not checked, the push goes to a repository the pattern list names"
        arguments = [repository, url]
        ref_lines = [ref_line(source) for source in push_sources(invocation.positionals[1:], invocation.options)]
        checker = Checker(patterns, push_target(arguments))
        commits = pushed_commits(arguments, ref_lines)
        findings, lines = checked_commits(checker, commits)
        if not commits:
            return [], NOTHING_PUSHED
        return findings, push_summary(lines, commits, patterns, checker)
    finally:
        os.chdir(started_in)


def project_directory(environ):
    """The checkout the hook belongs to, whose git config may name the list; Claude Code sets it"""
    directory = environ.get("CLAUDE_PROJECT_DIR")
    return directory if directory and os.path.isdir(directory) else None


def check_tool_call(stdin, out, err, environ):
    try:
        invocations, unreadable = [], None
        try:
            invocations = invocations_of(stdin.read())
        except (ValueError, Refusal) as failure:
            unreadable = failure
        if unreadable is None and not invocations:
            return 0
        source, patterns = configured_patterns(environ, project_directory(environ))
        if patterns is None:
            print(switched_off(source), file=out)
            return 0
        if unreadable is not None:
            raise Refusal(f"the call cannot be read, so what it would publish cannot be checked: {unreadable}")
        pushes = [invocation for invocation in invocations if isinstance(invocation, PushInvocation)]
        calls = [invocation for invocation in invocations if not isinstance(invocation, PushInvocation)]
        checker = Checker(patterns)
        findings, texts, lines, skipped = check_texts(calls, checker)
        pushed_findings, pushes_said = [], []
        for push in pushes:
            found, said = checked_push(push, patterns)
            pushed_findings.extend(found)
            pushes_said.append(said)
    except Refusal as failure:
        print(f"{NAME}: call blocked, {failure}", file=err)
        return BLOCK
    if findings or pushed_findings:
        print(f"{NAME}: call blocked, what it would publish names the private notes, an advisory that is not "
              f"published or a file kept private until its advisory is "
              f"({counted(len(findings) + len(pushed_findings), 'finding')}):", file=err)
        for finding in findings + pushed_findings:
            print(f"  {finding}", file=err)
        if findings:
            print("  Write the text without it and call again.", file=err)
        if pushed_findings:
            print(REWRITE, file=err)
        return BLOCK
    if calls:
        if texts == 0 and skipped:
            print(f"{NAME}: not checked, the call writes into a repository the pattern list names", file=out)
        else:
            print(f"{NAME}: {counted(texts, 'text')} of {counted(lines, 'line')} checked against "
                  f"{counted(len(patterns), 'pattern')}, none found{checker.summary()}", file=out)
    for said in pushes_said:
        print(f"{NAME}: {said}", file=out)
    return 0


USAGE = "usage: private_references.py --push [<remote> <url>] | --file <path>... | --tool-call"


def main(argv, stdin, out, err, environ):
    try:
        return run(argv, stdin, out, err, environ)
    except Exception as unexpected:
        # exit 1, which an uncaught exception ends in, does not block a tool call; only 2 does. The message is
        # static but for the type: the text of the exception can carry what was being checked
        print(f"{NAME}: call blocked, the check failed unexpectedly ({type(unexpected).__name__}), so what it "
              f"would publish cannot be checked", file=err)
        return BLOCK


def run(argv, stdin, out, err, environ):
    mode = argv[1] if len(argv) > 1 else None
    if mode == "--push":
        return check_push(argv[2:], stdin, err, environ)
    if mode == "--file":
        return check_files(argv[2:], err, environ)
    if mode == "--tool-call":
        return check_tool_call(stdin, out, err, environ)
    print(USAGE, file=err)
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv, sys.stdin, sys.stdout, sys.stderr, os.environ))
