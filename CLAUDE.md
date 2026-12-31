# mystic-crypt-ui

Java 25 Swing desktop password manager and crypto toolbox, built on the astrapi69
library family (mystic-crypt, crypt-data, crypt-api) and BouncyCastle. Gradle build
(wrapper), Spotless formatting, JUnit 5, PIT mutation testing, izpack installer.

## Architecture in short

Swing UI delegates to support/worker classes; all crypto primitives come from the
libraries, never hand-rolled. Features live in internal plugins under `plugins/`
(canonical inventory: the `plugins:` target in the Makefile), each with its own submenu
and settings; what they may use of the host is the subproject `plugin-api/`, an artifact of its own, and the certificate wizard two of them bundle is the subproject `certificate-wizard/` (#1092). `--cli` delegates to the mystic-crypt library's picocli root command;
new CLI capability is built in the library first. Vault format: versioned
`PasswordVaultFormat` (MCRDB2, AEAD + PBKDF2) with legacy migration.

## Make targets

`make` (= `make help`) lists every target with its description, which lives on the target's rule
line in the Makefile (#911); `docs/development.md` says which to run for what.

- `make build` / `make build-full` - build (full = with all checks)
- A target that starts Gradle runs only inside the build slot (`GRADLE_SLOT`); without one it refuses:
  run it through the slot, or with `make without-slot TARGET=<target>`
- `make test` - the everyday gate; must stay green after every change
- `make test-e2e` - Swing e2e suite; every test task of every build runs on an Xvfb of its own,
  never on the desktop's display (#505, rules/lessons-learned.md)
- `make plugins` / `make plugins-install` - build/install internal plugins
- `make bump-check` - the pre-check before any crypt-data or mystic-crypt bump: host suites
  plus every plugin (the plugins depend on crypt-data directly, #480)
- `make build-with-plugins` (alias `make bwp`) - `build` + `plugins-install` together
- `make run` (= `make run-isolated`) - builds the internal plugin zips (without their tests) and the
  host jar and starts the development build in a profile of its own (`ISOLATED_HOME`, default
  `~/mystic-crypt-ui-dev`), never touching the installed release (#498, #501); `make start` starts
  the last build there without building anything (#909)
- `make spotless-java` - format before committing
- `make measure-vault-limits VAULT=<file> [KEYFILE=<file>]` - the maintainer's own measurement of a vault against the
  9.0 limits, numbers only, from a terminal (`docs/development.md`, #1394)
- `make install-hooks` - point git at `.githooks` (run once per clone/worktree): pre-commit Spotless,
  pre-push the private references check and the pull request check; the same references check runs as
  the tool hook of `.claude/settings.json` (`docs/development.md`, #1103)
- `make izpack-installer` - installer
- `make jacoco-report` - coverage report; mutation testing runs in CI only (`mutation.yml`)
- `make dependency-updates` - dependency currency check
- `make gradle-update` - raises the Gradle wrapper to the newest stable Gradle, checked against the published
  checksums; before `make version-catalog-update`, each in a pull request of its own
- `make dependency-analysis` - reports unused dependencies in the host and every plugin build (CI runs it; it fails
  on one only once the removals of 2026-11-18 are done)

## Workflow

Gitflow: `develop` active, `master` = releases. A finding is fixed in its own PR, with an
issue first only where the family rule NW-016 asks for one; PR for every pushed
change (see `.claude/rules/ai-workflow/`). Conventional commits. TDD for logic changes
(`.claude/rules/tdd.md`).

## Family rules

The rules every agent session in this family follows are public at
<https://github.com/astrapi69/astrapi69/tree/main/rules>. Read them before any work: the entry point
`rules/index.md` and the core under `rules/core/`, which `index.md` loads into every session. The
rules in this repository add only what is specific to it.

## Rules

Binding rules live in `.claude/rules/`: vibe-coding (priorities, freeze),
coding-standards (Java/git), tdd, quality-checks (pyramid, gates, round-trip duty for
vault changes), architecture (plugin-first, layers), i18n (properties over hardcoded
text, host vs. per-plugin bundles), release-workflow, lessons-learned,
ai-workflow/ (issue-, PR-policy, implementation, documentation).

Session history and discussed-but-not-yet-built ideas: `.claude/JOURNAL.md`.
