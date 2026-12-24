# Changelog fragments

Every user-visible change brings its CHANGELOG entry along in the same pull request, as one file
here, so the entry lands in the same squash commit as the change (squash pilot, 2026-11-11).
CHANGELOG.md itself is never edited directly (DC-007), with the one exception at the end of this
file: the release pull request assembles these fragments under the new version with
`scripts/assemble_changelog.py X.Y.Z --write` and deletes them; without `--write` the script prints
the block and changes no file. From the first release after 8.18 the script also lists the
`build(deps)` commits of the release in a section of their own (see "Dependency updates" below).

- **Name**: `<pull request number>.<section>.md`, for example `899.fixed.md`. The sections are the
  ones CHANGELOG.md already uses: `security`, `added`, `changed`, `fixed`, `deprecated`, `removed`.
- **Content**: one bullet (starting with `- `), English (DC-001), written for a human reader in the
  style of the existing entries - what changed and what it means for the user, with the issue
  number, never the raw commit message (the one exception is the section DEPENDENCIES below).
  Continuation lines are indented two spaces, as in
  CHANGELOG.md.
- **Who needs one**: a pull request whose title is `feat`, `fix` or `perf`, and every breaking
  change (`!` in the title). `chore`, `test`, `refactor`, `ci`, `build` and `docs` need none.
  `make merge-pr` refuses a pull request that is missing a required fragment and names the
  expected file.
- **Dependency updates**: an exception to the family's CHANGELOG rule, decided by the maintainer on
  2026-12-10 in #1123. A pull request titled `build(deps): ...`, the self-hosted Renovate's among them,
  needs no fragment and may bring one. From the first release after 8.18, `assemble_changelog.py`
  collects the subjects of the commits that no `RELEASE-*` tag reaches and that start with
  `build(deps)` into a section DEPENDENCIES after the sections the fragments fill, one bullet per
  distinct subject with its pull request number; a KNOWN ISSUES section, written by hand in the release
  pull request, stays last. It collects every such subject, hand-made bumps as well as Renovate's (measured on
  2026-12-16: `RELEASE-8.18..HEAD` held #1292, #1308 and #1329 without a fragment), in the subject's
  own words and not rewritten. It skips a pull request that brought a fragment of its own, whose
  entry then stands in its own section, and a bump that a `Revert "build(deps): ..."` commit
  undid. A breaking `build(deps)!` pull request needs its fragment like every breaking change; the
  script refuses one without it. A release without fragments is assembled from these bullets alone;
  with neither, the script refuses. The script refuses to run, and changes no file, when git finds no
  `RELEASE-*` tag (a clone without tags or a shallow one included) or cannot list the commits. A
  `build(deps)` pull request merged after the assembly and before the tag gets its bullet by hand
  in the release pull request; no later run collects it.
- **Exception**: a fix for an unpublished security advisory brings no fragment that names the
  advisory or describes the hole (AG-032, AG-117). The release pull request that publishes the
  advisory carries one neutral line in the `security` section instead, for example "Fixes a
  security issue; its advisory follows after the release is published." `assemble_changelog.py`
  refuses a fragment or a `build(deps)` subject naming an advisory id that is not published. Once the advisory is
  published, a docs pull request adds only its id to that neutral line and changes nothing else;
  the description stays in the advisory (DC-007, #1021).
