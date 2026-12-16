# Changelog fragments

Every user-visible change brings its CHANGELOG entry along in the same pull request, as one file
here, so the entry lands in the same squash commit as the change (squash pilot, 2026-11-11).
CHANGELOG.md itself is never edited directly (DC-007), with the one exception at the end of this
file: the release pull request assembles these fragments under the new version with
`scripts/assemble_changelog.py X.Y.Z --write` and deletes them; without `--write` the script prints
the block and changes no file.

- **Name**: `<pull request number>.<section>.md`, for example `899.fixed.md`. The sections are the
  ones CHANGELOG.md already uses: `security`, `added`, `changed`, `fixed`, `deprecated`, `removed`.
- **Content**: one bullet (starting with `- `), English (DC-001), written for a human reader in the
  style of the existing entries - what changed and what it means for the user, with the issue
  number, never the raw commit message. Continuation lines are indented two spaces, as in
  CHANGELOG.md.
- **Who needs one**: a pull request whose title is `feat`, `fix` or `perf`, and every breaking
  change (`!` in the title). `chore`, `test`, `refactor`, `ci`, `build` and `docs` need none.
  `make merge-pr` refuses a pull request that is missing a required fragment and names the
  expected file.
- **Dependency updates**: a pull request of the self-hosted Renovate is `build(deps): ...` and brings
  no fragment (#1123). `assemble_changelog.py` collects the `build(deps)` subjects of the commits
  since the last `RELEASE-*` tag into a section DEPENDENCIES at the end of the version block, one
  bullet per distinct subject with its pull request number, and skips a pull request that brought a
  fragment of its own, whose entry then stands in its own section. A release with no such commits
  has no such section; a release with nothing but such commits is assembled from them alone. The
  script refuses to run in a repository without a release tag, since it could not tell which
  commits belong to the release.
- **Exception**: a fix for an unpublished security advisory brings no fragment that names the
  advisory or describes the hole (AG-032, AG-117). The release pull request that publishes the
  advisory carries one neutral line in the `security` section instead, for example "Fixes a
  security issue; its advisory follows after the release is published." `assemble_changelog.py`
  refuses a fragment naming an advisory id that is not published. Once the advisory is
  published, a docs pull request adds only its id to that neutral line and changes nothing else;
  the description stays in the advisory (DC-007, #1021).
