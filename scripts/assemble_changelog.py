#!/usr/bin/env python3
"""Assembles changelog.d/ fragments into CHANGELOG.md for a release, then deletes them.

The release pull request runs it once (squash pilot, 2026-11-11): the fragments become the
new version's block, in the section order and shape CHANGELOG.md already uses; nothing else
in the file is touched, and the intro sentence under the version heading stays the release
pull request's manual work. The subjects of the `build(deps)` commits that no release tag reaches
(the pull requests of the self-hosted Renovate and hand-made bumps alike, #1123) become a section
DEPENDENCIES after the fragments' sections; a pull request that brought a fragment of its own is skipped
there, its fragment stands in its own section. Standard library only - towncrier would bring a package, a
pyproject and a template for a file shape this script reproduces in a few lines (AG-103).

Usage: scripts/assemble_changelog.py <version> [--write | --dry-run]
  Without --write it prints the assembled block and changes no file; --dry-run names that default.
  --write inserts the block into CHANGELOG.md and deletes the fragments.
  --help, an unknown option and a first argument that is no release version change no file (#1267).
"""

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

from advisory_repositories import ADVISORY_OWNER, ADVISORY_REPOSITORIES, PUBLIC_STATES

ADVISORY_ID = re.compile(r"GHSA-[0-9a-z]{4}-[0-9a-z]{4}-[0-9a-z]{4}", re.IGNORECASE)

SECTION_ORDER = ("security", "added", "changed", "fixed", "deprecated", "removed")

RELEASE_VERSION = re.compile(r"[0-9]+\.[0-9]+(\.[0-9]+)?")

RELEASE_TAG_PATTERN = "RELEASE-*"

DEPENDENCY_SUBJECT = re.compile(
    r"build\(deps\)(?P<breaking>!)?: (?P<text>.+?)(?: \(#(?P<number>[0-9]+)\))?")

REVERT_SUBJECT = re.compile(r'Revert "(?P<original>build\(deps\)!?: .+)"(?: \(#[0-9]+\))?')


def fragment_files(directory):
    """Every fragment in the directory, README aside, sorted by number then section."""
    return sorted(path for path in directory.glob("*.md") if path.name != "README.md")


def parse_name(path):
    """<number>.<section>.md -> (number, section); refuses another shape loudly."""
    parts = path.name.split(".")
    if len(parts) != 3 or parts[2] != "md" or parts[1] not in SECTION_ORDER \
            or not parts[0].isdigit():
        raise SystemExit(f"assemble-changelog: {path} is not <pull request number>.<section>.md"
                         f" with a section of {', '.join(SECTION_ORDER)}")
    return parts[0], parts[1]


def unmerged_fragments(fragments, state_of):
    """The fragments whose pull request is not merged: a fragment travels in its pull
    request, so one lying here while the pull request is open (or closed unmerged) is a
    mistake the release must not swallow (decided 2026-11-11). ``state_of`` maps a pull
    request number to its state."""
    return [path for path in fragments if state_of(parse_name(path)[0]) != "MERGED"]


def pull_request_state(number, run=subprocess.run):
    """MERGED, or the state GitHub's REST interface reports for the pull request (OPEN, CLOSED). Not
    `gh pr view`: that asks the GraphQL interface, which not every session may use, while `gh api` works
    wherever merge_pr.py does. A call that fails is refused with gh's reason: it says nothing about the
    pull request, so its fragment is not called unmerged. ``run`` is subprocess.run, a parameter so that
    a test can answer for gh."""
    completed = run(["gh", "api", f"repos/{{owner}}/{{repo}}/pulls/{number}"], capture_output=True, text=True)
    if completed.returncode != 0:
        raise SystemExit(f"assemble-changelog: gh cannot say whether pull request #{number} is merged:"
                         f" {completed.stderr.strip()}")
    pull = json.loads(completed.stdout)
    return "MERGED" if pull["merged"] else pull["state"].upper()


def gh_advisory(path, run=subprocess.run):
    """The state and the publication date gh api reports for the advisory at the path, or an
    empty dict when the call fails. On a 404 gh prints its error body on standard output and
    exits 1, so the exit code decides, never the output."""
    completed = run(["gh", "api", path, "--jq", "{state, published_at}"],
                    capture_output=True, text=True)
    return json.loads(completed.stdout) if completed.returncode == 0 else {}


def advisory_published(advisory_id, run=subprocess.run):
    """True when the advisory is published: the global advisory database lists it with a
    publication date (it holds no drafts, and not every published repository advisory: neither the
    family's nor every third party's, a 404 for the advisory gradle/actions published on 2026-10-28,
    measured 2026-12-11 with gh 2.46.0), or one of ADVISORY_REPOSITORIES reports its own advisory in
    one of PUBLIC_STATES (published, or withdrawn after it was published). A draft, an unknown id and a failed call answer False, and so does an advisory
    that only a repository not asked reports as published: the check fails closed. ``run`` is subprocess.run, a parameter so that a test can answer for gh."""
    if gh_advisory(f"advisories/{advisory_id}", run).get("published_at"):
        return True
    return any(gh_advisory(f"repos/{ADVISORY_OWNER}/{repository}/security-advisories/{advisory_id}",
                           run).get("state") in PUBLIC_STATES
               for repository in ADVISORY_REPOSITORIES)


def unpublished_advisory_ids(text, is_published):
    """The advisory ids in the text whose advisory is not published yet (AG-117)."""
    return sorted({found for found in ADVISORY_ID.findall(text) if not is_published(found)})


def dependency_bullets(subjects, fragment_numbers):
    """The bullets of the section DEPENDENCIES: one per distinct `build(deps)` subject, in the order
    given, the prefix dropped and the pull request number kept. A pull request whose number is in
    ``fragment_numbers`` brought a fragment of its own and is skipped, and so is a bump that a
    `Revert "build(deps): ..."` subject undoes. Every `build(deps)` subject counts, a hand-made bump
    as much as one of Renovate's (#1123). A `build(deps)!` subject without a fragment is refused: a
    breaking change is called out and brings a fragment like every breaking change."""
    reverted = {match.group("original") for match in
                (REVERT_SUBJECT.fullmatch(subject.strip()) for subject in subjects) if match}
    bullets = []
    for subject in subjects:
        subject = subject.strip()
        match = DEPENDENCY_SUBJECT.fullmatch(subject)
        if match is None or subject in reverted:
            continue
        number = match.group("number")
        if number in fragment_numbers:
            continue
        if match.group("breaking"):
            raise SystemExit(f"assemble-changelog: '{subject}' is a breaking change without a fragment"
                             " in changelog.d/ - a breaking change brings its fragment like every other")
        bullet = "- " + match.group("text") + (f" (#{number})" if number else "")
        if bullet not in bullets:
            bullets.append(bullet)
    return bullets


def subjects_since_last_tag(run=subprocess.run, cwd=None):
    """The subjects of the commits that no release tag reaches, oldest first: those of the release in
    the making. Not `<nearest tag>..HEAD`: a hotfix tagged on a side branch and merged after the next
    release would be listed again. No release tag (a clone without tags or a shallow one included) and
    a failing git are refused: a release block that silently misses its dependency updates would be
    worse than none (gate principle: a check that cannot check never reports green). ``run`` is
    subprocess.run, a parameter so that a test can answer for git."""
    listed = run(["git", "tag", "--list", RELEASE_TAG_PATTERN], capture_output=True, text=True, cwd=cwd)
    tags = listed.stdout.split() if listed.returncode == 0 else []
    if not tags:
        raise SystemExit("assemble-changelog: git finds no release tag (RELEASE-*), so the commits of"
                         " this release cannot be listed - not touching anything")
    log = run(["git", "log", "--reverse", "--format=%s", "HEAD", "--not", *tags, "--"],
              capture_output=True, text=True, cwd=cwd)
    if log.returncode != 0:
        raise SystemExit(f"assemble-changelog: git log of the commits no release tag reaches failed:"
                         f" {log.stderr.strip()}")
    return log.stdout.splitlines()


def assemble(version, fragments, is_published=lambda advisory_id: False, dependencies=()):
    """The new version's block, fragments grouped in the file's section order. A fragment that
    names an advisory not yet published is refused: the release pull request carries the neutral
    SECURITY line instead (AG-117, release-workflow.md step 3, #1021). The refusal names the
    fragment and not the id, as the private references check does: the id of an advisory that is
    not published is repeated nowhere. ``is_published`` maps an advisory id to whether it is
    published; the default refuses every id. ``dependencies`` are the bullets of the section
    DEPENDENCIES, which comes after the fragments' sections; none, no section."""
    by_section = {}
    for path in fragments:
        _, section = parse_name(path)
        bullet = path.read_text(encoding="utf-8").strip()
        if unpublished_advisory_ids(bullet, is_published):
            raise SystemExit(f"assemble-changelog: {path} names an advisory id whose advisory is not"
                             " published - the release pull request carries the neutral SECURITY line"
                             " without an id (AG-117)")
        if not bullet.startswith("- "):
            raise SystemExit(f"assemble-changelog: {path} does not start with a bullet ('- ')")
        by_section.setdefault(section, []).append(bullet)
    for bullet in dependencies:
        if unpublished_advisory_ids(bullet, is_published):
            number = re.search(r"\(#([0-9]+)\)\s*$", bullet)
            raise SystemExit("assemble-changelog: the build(deps) subject"
                             + (f" of #{number.group(1)}" if number else "")
                             + " names an advisory id whose advisory is not published - the release pull"
                             " request carries the neutral SECURITY line without an id (AG-117)")
    lines = [f"Version {version}", "-------------", ""]
    for section in SECTION_ORDER:
        if section not in by_section:
            continue
        lines.append(section.upper() + ":")
        lines.extend(by_section[section])
        lines.append("")
    if dependencies:
        lines.append("DEPENDENCIES:")
        lines.extend(dependencies)
        lines.append("")
    return "\n".join(lines)


def insert(changelog_text, block):
    """The block goes under the file heading, above the previous version."""
    heading = "## Change log\n----------------------\n\n"
    if not changelog_text.startswith(heading):
        raise SystemExit("assemble-changelog: CHANGELOG.md does not start with the known heading"
                         " - not touching it")
    return heading + block + "\n" + changelog_text[len(heading):]


def release_version(text):
    """The version of a release as the command line gives it, 8.18 or 8.17.1. Anything else is
    refused, so that an option or a word typed where the version belongs is never taken for one:
    --help once became "Version --help" in CHANGELOG.md (#1267)."""
    if not RELEASE_VERSION.fullmatch(text):
        raise argparse.ArgumentTypeError(f"'{text}' is no release version such as 8.18 or 8.17.1")
    return text


def parse_arguments(argv):
    """The version and whether to write. argparse answers --help with the usage and exit code 0, and
    an unknown option, a second version or a missing one with the usage on standard error and exit
    code 2, in each case before anything is read or written; abbreviations of the options are off,
    so --wri is unknown and not --write."""
    parser = argparse.ArgumentParser(
        prog="scripts/assemble_changelog.py", allow_abbrev=False,
        description="Assembles the changelog.d/ fragments into the block of a release in"
                    " CHANGELOG.md. Without --write it prints the block and changes no file.")
    parser.add_argument("version", type=release_version,
                        help="the version of the release, for example 8.18 or 8.17.1")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--write", action="store_true",
                      help="insert the block into CHANGELOG.md and delete the fragments")
    mode.add_argument("--dry-run", action="store_true",
                      help="print the block and change no file (the default)")
    return parser.parse_args(argv)


def main(argv):
    options = parse_arguments(argv)
    version = options.version
    repository = Path(__file__).resolve().parent.parent
    directory = repository / "changelog.d"
    fragments = fragment_files(directory)
    fragment_numbers = {parse_name(path)[0] for path in fragments}
    dependencies = dependency_bullets(subjects_since_last_tag(cwd=repository), fragment_numbers)
    if not fragments and not dependencies:
        raise SystemExit("assemble-changelog: no fragments in changelog.d/ and no build(deps) commits"
                         " in this release - a release without user-visible changes states"
                         " that by hand, this script has nothing to do")
    strays = unmerged_fragments(fragments, pull_request_state)
    if strays:
        raise SystemExit("assemble-changelog: fragments of unmerged pull requests - a fragment"
                         " travels in its pull request, move these back or merge first: "
                         + ", ".join(path.name for path in strays))
    block = assemble(version, fragments, advisory_published, dependencies)
    if not options.write:
        print(block)
        print(f"(dry run: {len(fragments)} fragment(s) and {len(dependencies)} dependency update(s) read,"
              " nothing written, nothing deleted; --write writes)")
        return
    changelog = repository / "CHANGELOG.md"
    changelog.write_text(insert(changelog.read_text(encoding="utf-8"), block), encoding="utf-8")
    for path in fragments:
        path.unlink()
    updates = f" and {len(dependencies)} dependency update(s)" if dependencies else ""
    print(f"CHANGELOG.md carries Version {version} from {len(fragments)} fragment(s){updates};"
          " the fragments are deleted - commit both in the release pull request")


if __name__ == "__main__":
    main(sys.argv[1:])
