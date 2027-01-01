#!/usr/bin/env python3
"""The repositories of astrapi69 whose own advisories the scripts ask about, one list for all of them.

GitHub's global advisory database does not list the advisories a repository of this family publishes
(a 404 for those of this repository, measured 2026-12-07 with gh 2.46.0), so a script that has to
know whether an advisory id is published asks each repository here in turn
(`gh api repos/astrapi69/<name>/security-advisories/<id>`). An advisory of a repository missing here
counts as unknown and is refused: the private references check (private_references.py) and the
changelog assembly (assemble_changelog.py) both fail closed.

The list holds every public repository of astrapi69 that had an advisory, in any state, on
2026-12-08: 8 of 363, measured with `gh api users/astrapi69/repos --paginate` and
`gh api repos/astrapi69/<name>/security-advisories` for each, plus crypt-api, which the first list
named, and the two that published their first advisory later: lethenon on 2026-12-29 and xml-base on
2027-01-01. Only a public repository can publish an advisory. Ordered by how likely a text names one
of theirs: the first answer decides, and every repository asked before it costs a call.

PUBLIC_STATES are the states a repository reports for an advisory whose id may be named in public: a
published one, and a withdrawn one, which was published first and stays public (the maintainer's
decision of 2026-12-07). Every other state (draft, triage, closed) is refused.
"""

PUBLIC_STATES = frozenset({"published", "withdrawn"})

ADVISORY_OWNER = "astrapi69"

ADVISORY_REPOSITORIES = ("mystic-crypt-ui", "mystic-crypt", "crypt-data", "crypt-api", "randomizer",
                         "lethenon", "adaptive-learner", "bibliogon", "gson-extensions",
                         "xstream-extensions", "xml-base")
