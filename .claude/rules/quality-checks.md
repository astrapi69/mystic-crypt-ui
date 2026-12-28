# Quality Checks and Test Strategy

## Test pyramid

```
        /  E2E   \      Swing UI tests (AssertJ-Swing shape), few, critical flows
       / Integration\   whole features through real files/keystores (tmp dirs)
      /  Unit Tests  \  JUnit 5, business logic in isolation
     / Mutation (PIT) \ verifies tests actually catch bugs
```

- Everyday gate: `make test`. Must stay green after every change.
- E2E: `make test-e2e` - needs Xvfb + fluxbox + JDK 25 + forkEvery=1; every test task of every
  build runs on an Xvfb of its own, never on the desktop's display unless asked to
  (see lessons-learned.md, #504, #505). In CI they run in `e2e.yml` after every merge and every night, not on a
  pull request into develop: a change to the UI or a UI test starts them on its branch
  (`gh workflow run e2e.yml --ref <branch> -f force=false`). A red run on develop is fixed first or its pull
  request reverted, and the release gate runs them all.
- Mutation testing runs in CI only, never locally: `mutation.yml` runs `./gradlew pitest` every week, by hand,
  which is how it is run before a release, and on a pull request into `develop`, `master` or a hotfix branch that
  touches the measured packages, `gradle/mutation-testing.gradle` or the workflow. A pull request whose head has a
  mutation run is merged only once that run is green; auto-merge does not wait for it. The run also holds the
  detected mutants to `mutation-baseline.txt` (mutation-ratchet, strict): a pull request that changes them takes
  the file from the run's artifact `mutation-baseline` into the same pull request (`docs/development.md`).
  Surviving mutants in critical code (crypto, vault format, key handling): add tests
  immediately. In trivial code (formatting, logging): ignore or document.
- Three heavy workflows stay on pull requests behind their path filters (the maintainer's decision of 2026-12-10,
  AG-093): `mutation.yml`; `reproducible-build.yml`, which otherwise runs in the release gate and by hand; and
  `lethenon-plugin-platforms.yml`, which also runs after a merge that touches the same paths.
  `windows-launchers.yml` is path-filtered too and takes under a minute. A pull request into a hotfix branch starts
  all four behind the same filters, which is narrower than AG-093's every suite (`lethenon-plugin-platforms.yml`
  did already, the other three by his decision of 2026-12-10); a hotfix branch runs the workflow files of the
  release it was cut from, so this holds from the first release after 8.18. `host-platforms.yml`, the unit suite on
  Windows and macOS, runs on no pull request, a hotfix's included (the maintainer's decision of 2026-12-11: "never on
  a pull request", #1111), but every night on develop (his decision of 2026-12-28), in the release gate and by hand.
  No other heavy suite runs on a pull request into `develop`, and no agent widens or removes these filters: both are
  the maintainer's decision. CodeQL runs on every pull request into `develop`, `master` or a hotfix branch and on
  every push to one of them, as a security scan.

## Coverage targets per module type

| Module type | Target |
|---|---|
| Crypto/vault format code (`crypto/`, `PasswordVaultFormat`, `*Support`) | HIGH (>= 80%), mutation-hardened |
| Plugin logic | HIGH (>= 80%) |
| Workers/actions (thin delegation) | MEDIUM (>= 60%) |
| Swing panels | via e2e flows, not line coverage |
| Data-critical flows (vault save/load, migration, export) | MUST-HAVE e2e |

100% is not the goal; meaningful coverage is. Tests assert real behavior properties;
regression pins for known bug classes count more than line count.

## Round-trip acceptance for vault/format changes (MANDATORY)

Any change to the vault format (`PasswordVaultFormat`, MCRDB2, migration paths) or to
file encryption is proven by a REAL round-trip, not only unit tests: create/encrypt with
real data, reopen/decrypt, verify content — through the real app path (e2e test or manual
run), including the legacy-migration path when touched. Origin (adopted from
adaptive-learner's BACKUP-AKZEPTANZTEST): five consecutive "fixed" backup releases had
green unit tests and no working round-trip; synthetic fixtures miss schema drift and
serialization edge cases. Also verified locally here: the 2026-08-25 migration bug
(reads legacy.mcrdb, saves source.mcrdb) survived green unit tests.

## An assertion checks content, not absence

`assertNull(...)` after a wipe proves a reference was dropped, not that a buffer was
overwritten - and dropping is what a garbage collector may or may not get around to.
Where the property is "this was erased", hold the buffer across the operation and assert
it is zero-filled; where it is "this was written", read the file back. Measured twice in
one week: the #237 lock tests asserted reachability instead of the screen, and #242 was
closed on null checks while four of six fields were still plain Strings. A stand-in
assertion is worse than no test, because it makes the gap look covered.

## A statement in an evidence document carries the command that measured it

Issues, commit messages, PR descriptions, fixture READMEs and decision records state what
is, and each statement carries the command that showed it. One without is a presumption
and says so. Three cases in two days, all caught, all believable: a card count in an
adaptive-learner document written from memory; "6405 to 7123 bytes" in the #373 commit,
measured 6938; the #380 fixture README describing a history version from a dump cut at 30
characters, whose notes were in fact identical (#390). A document that reads as measured
is believed, which is what makes a wrong one worse than none - the assertion rule above,
applied to prose.

## Test naming

`methodUnderTest_expectedOutcome_whenCondition` or JUnit 5 `@DisplayName` — the name
describes the behavior, not the implementation. Test through the real interface: build
real temp files/keystores in `@TempDir`, invoke tools the way the app invokes them;
mocks only for genuinely external things.

## Passwords in tests are made up, never literals

A test password guards only what the test builds, but a literal reads as a credential to readers and
to the secret scanner, which also reports a removed literal line (#671). Make it per run:
`TestPasswords.throwaway()` in the host, a small helper of the plugin's own in a plugin. The one
exception is a checked-in fixture's password, kept in `TestPasswords` with its reason.
`PasswordLiteralInventoryTest` fails on a new literal; the existing ones are listed there and
replaced when their file is touched.

## Gate principles (adopted, tooling not yet ported)

1. **A gate that cannot check must never report green** (fail closed): missing config,
   crashed helper, empty file set — none of these are "nothing to find".
2. **A check that warns instead of failing enforces nothing.** Disabling a check is
   allowed only declared, with a reason visible in the diff — never silently.
3. **A gate reports WHAT it measured** (set sizes); "0 findings" and "0 files scanned"
   must not print the same green.
4. **Wired is not working**: a new CI workflow, hook, or scheduled job is triggered at
   least once end-to-end in the same session it is wired, and the first run's result is
   recorded. Untriggered infrastructure is a hypothesis, not a feature.

## Rule corpus has a cost

Every file under `.claude/rules/` is injected into every prompt of every session. A new
rule section is a trade, not an addition: condense or delete something first, or justify
the growth in the commit message.

## Coverage audits

After a major feature phase or before a release, run a focused coverage/gap audit over
the changed area (`make jacoco-report` for numbers); on request, a full one.
