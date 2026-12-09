#!/usr/bin/env python3
"""The weekly check that scripts/advisory_repositories.py names every public repository of astrapi69 with a
published advisory.

The private references check and the changelog assembly let an advisory id through only when one of the repositories
in that list says it is published; an advisory of a repository missing there is refused as unknown. A repository
that publishes its first advisory does not tell this one, so the workflow advisory-repositories.yml runs this check
every week: it lists the public repositories of the owner (`gh api --paginate users/<owner>/repos`), asks each for
its advisories (`gh api --paginate repos/<owner>/<name>/security-advisories`) and fails, naming the repository, for
each one with a published advisory that the list does not hold. A withdrawn advisory was published, so it counts
(PUBLIC_STATES, the states the other two scripts let pass); a draft, one in triage and a closed one do not, and a
token that is no security manager of a repository sees none of those anyway.

Exit 0 when none is missing, 1 when one is, 2 when the check could not ask (gh missing, a refused or unreadable
answer, no public repository at all): a check that cannot ask reports no green (quality-checks.md, gate principles).
Every result line says how many repositories it asked.

Run: python3 -I scripts/check_advisory_repositories.py
"""

import json
import subprocess
import sys
from pathlib import Path

sys.path.append(str(Path(__file__).resolve().parent))
from advisory_repositories import ADVISORY_OWNER, ADVISORY_REPOSITORIES, PUBLIC_STATES  # noqa: E402

PREFIX = "advisory repositories:"
LIST_FILE = "scripts/advisory_repositories.py"
GH_TIMEOUT = 60


class CannotAsk(Exception):
    """A question GitHub did not answer, so nothing can be said about the list"""


def pages(endpoint):
    """Every element of every page gh prints for a paginated JSON array"""
    try:
        result = subprocess.run(["gh", "api", "--paginate", endpoint], capture_output=True, text=True,
                                timeout=GH_TIMEOUT)
    except FileNotFoundError:
        raise CannotAsk("gh is not installed or not on PATH")
    except subprocess.TimeoutExpired:
        raise CannotAsk(f"gh api {endpoint} gave no answer within {GH_TIMEOUT} seconds")
    if result.returncode != 0:
        reason = (result.stderr.strip().splitlines() or ["no message"])[-1]
        raise CannotAsk(f"gh api {endpoint} failed: {reason}")
    elements, text, position, decoder = [], result.stdout, 0, json.JSONDecoder()
    while position < len(text.rstrip()):
        while text[position].isspace():
            position += 1
        try:
            page, position = decoder.raw_decode(text, position)
        except json.JSONDecodeError as failure:
            raise CannotAsk(f"gh api {endpoint} answered with something that is not JSON ({failure.msg})")
        if not isinstance(page, list):
            raise CannotAsk(f"gh api {endpoint} answered with something that is not a list")
        elements.extend(page)
    return elements


def public_repositories():
    """The names of the owner's public repositories"""
    endpoint = f"users/{ADVISORY_OWNER}/repos?per_page=100"
    names = [entry.get("name") for entry in pages(endpoint) if isinstance(entry, dict) and not entry.get("private")]
    if not names:
        raise CannotAsk(f"gh api {endpoint} lists no public repository, so there is nothing to compare the list with")
    return names


def has_published_advisory(name):
    """True when the repository has an advisory that is or was published"""
    endpoint = f"repos/{ADVISORY_OWNER}/{name}/security-advisories?per_page=100"
    return any(isinstance(entry, dict) and entry.get("state") in PUBLIC_STATES for entry in pages(endpoint))


def repositories(count):
    return f"{count} public {'repository' if count == 1 else 'repositories'} of {ADVISORY_OWNER} asked"


def main():
    try:
        names = public_repositories()
        with_advisory = [name for name in names if has_published_advisory(name)]
    except CannotAsk as failure:
        print(f"{PREFIX} {failure}; nothing is reported as checked", file=sys.stderr)
        return 2
    missing = [name for name in with_advisory if name not in ADVISORY_REPOSITORIES]
    for name in missing:
        print(f"{PREFIX} {name} has a published advisory and is missing from {LIST_FILE}")
    summary = f"{PREFIX} {repositories(len(names))}, {len(with_advisory)} with a published advisory"
    if missing:
        print(f"{summary}, {len(missing)} missing from {LIST_FILE}")
        return 1
    print(f"{summary}, none missing from {LIST_FILE}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
