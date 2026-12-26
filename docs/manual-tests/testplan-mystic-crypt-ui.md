# Manual Test Plan - mystic-crypt-ui

Status: 2026-11-13 (written for the 8.15 release, #948); split into topic files on 2026-12-18
Tester: Aster

This plan has the same shape as adaptive-learner's
`docs/manual-tests/testplan-adaptive-learner-en.md`, the model the maintainer named: this file
is the overview, and the cases live in one file per topic, each in a folder of its own, so a
tester can work through one topic on its own.

- **PART A** is what only a human can check, in the topic files listed below, sorted by priority.
- **PART B** is what runs automatically, as a reference - so what is NOT covered is visible.

**The acceptance test of a release** is the release smoke, which runs automatically, plus the hand part
the maintainer runs before the tag. Both are described under "Release smoke" below. The rest of the
plan is the catalogue they are taken from, not a round run in full for every release.

Every manual case is answered with OK or BUG. On BUG: screenshot, what was done, what was
expected, and the case number (`TC-nnnn`) - that becomes a GitHub issue.

**The numbers are stable.** A `TS-` or `TC-` number is never reassigned and never moved: a
new case takes the next free number, and a case that falls away stays in place, marked
`withdrawn`, with one line saying why. A number is defined in exactly one place, the line of
its case or the heading of its suite in a topic file; the overview names numbers only as
references, apart from the two withdrawn cases of the prerequisite below, which were written
there. The next free number is the one after the highest in any file of this folder:

```bash
grep -rhoE 'TC-[0-9]{4}' docs/manual-tests | sort -u | tail -n 1
grep -rhoE 'TS-[0-9]{4}' docs/manual-tests | sort -u | tail -n 1
```

**No case names an advisory id or describes the defect of a fix under an unpublished advisory**
(AG-117): such a case enters the plan once the advisory is published. TS-0004 names
GHSA-px49-m539-22h8, published on 2026-11-18, and may stay.

**Every case says how it is covered**: `automated by` names the test method that drives the
same path, written `Class#method`, and for a parameterized test the method and the case
(`Class#method` with the case named in parentheses); `manual only` says no machine does, with
the reason. A part of a case that no test drives is named as manual in the same line. No test counts in this document - the counts
come from the build output and age here (DC-010).

## The topic files

| File | PRIO | Suites | Content |
|------|------|--------|---------|
| [database/testplan-database.md](database/testplan-database.md) | 1 | TS-0001, TS-0002, TS-0003, TS-0007, TS-0017 | Database round-trip (data-loss gate), the backup file, moving the database, creating a database does not overwrite, a vault of an earlier version |
| [lock/testplan-lock-and-protected-values.md](lock/testplan-lock-and-protected-values.md) | 1 | TS-0004, TS-0005 | Lock and unlock with the factors of the open database, protected values in the "Properties" tab |
| [installer/testplan-installer-and-start.md](installer/testplan-installer-and-start.md) | 1 | TS-0015, TS-0018 | The installer round, the start |
| [keepass/testplan-keepass.md](keepass/testplan-keepass.md) | 2 | TS-0006 | KeePass import and export with a real file |
| [lethenon/testplan-lethenon-wallet.md](lethenon/testplan-lethenon-wallet.md) | 2 | TS-0008 | The lethenon wallet |
| [tools/testplan-keygen-plugins-cli.md](tools/testplan-keygen-plugins-cli.md) | 3 | TS-0010, TS-0013, TS-0016 | Key generator, plugins, the command line |
| [ui/testplan-screens-settings-keyboard-help.md](ui/testplan-screens-settings-keyboard-help.md) | 4 | TS-0009, TS-0011, TS-0012, TS-0014 | Multiple screens, settings, keyboard, help buttons and the wiki |
| [templates/testplan-template.md](templates/testplan-template.md) | - | - | The shape of a new topic file |

PRIO 1 holds the files with a suite of the release smoke, PRIO 2 the other paths that carry real
data or keys, PRIO 3 the tools, PRIO 4 the comfort of the window. Within a file the suites stand in
the order of their numbers. A new topic file is added to this table in the same change.

## Release smoke (the subset for a release candidate)

Since #1004 the release smoke runs in GitHub Actions, against the signed installer of the release
candidate: `release-smoke.yml`, started with the release's tag, takes the installer from the release's
draft, which is made before the tag, and drives the installed application from inside its JVM
(release-workflow.md step 5). **TS-0001** (database round-trip), **TS-0004** (lock and unlock
factors), **TS-0005** (protected values), **TS-0015** (the installer round), **TS-0017** (a vault of an
earlier version) and **TS-0018** (the start) carry the marker `(release smoke)`; every case of them
that says `ReleaseSmokeTest` or `ReleaseSmokeUpgradeTest` in its `automated by` is covered by that run,
and the same suite runs against the latest published release in `e2e.yml` after every merge and every
night. They stand in [database](database/testplan-database.md) (TS-0001, TS-0017),
[lock](lock/testplan-lock-and-protected-values.md) (TS-0004, TS-0005) and
[installer](installer/testplan-installer-and-start.md) (TS-0015, TS-0018). Three single cases of
[screens and keyboard](ui/testplan-screens-settings-keyboard-help.md) run there too, without the marker:
TC-0111 and TC-0112 (the view and the look after a real restart) and TC-0120 (the sign-in with the
keyboard alone).

What the maintainer does by hand before the tag, against the BUILT installer (release-workflow.md
step 5): **one look at the window** (layout, fonts, the rendering on the real desktop, which Xvfb
cannot show), **TC-0183** (the start through the installer's menu entry) and **one case with his real
data**: he opens his real database of the previous release with the installed candidate, saves and
reopens it (the real-data half of TC-0152 and TC-0170, which no run can write). In the same sitting he
looks at the other cases that need a real desktop, each short: **TC-0051** and **TC-0082** (copying with the
desktop's own clipboard), **TC-0123** (the keyboard in a dialog under the desktop's window manager),
**TC-0180** (the first start), **TC-0185** (the title-bar buttons, the return from the task bar) and
**TC-0186** (two screens under Wayland). No separate machine runs them (the maintainer's decision of
2026-12-26, #1427): it would need its own upkeep for seven short looks. The other cases in the
topic files that name themselves `manual only` for a part (the look as painted, KeePass 2) stay
outside the automated run, each with its reason,
and are not part of the release smoke by hand unless the maintainer takes one up. The earlier estimate of 25 minutes for the whole subset by hand, and the 10
minutes for TS-0018, no longer apply; the first release round with the automated run replaces them
with the measured time of the hand part.

## Prerequisite before every round: really start the current build

This has cost days more than once, so it stands at the top. For a release smoke the
installer's launcher replaces `make run`.

```bash
make run   # builds every plugin zip and the jar, then starts them in ~/mystic-crypt-ui-dev
```

`make run` is `make run-isolated`: it builds the plugin zips (without their tests) and the
runnable jar before every start, replaces the plugins of its own profile
(`~/mystic-crypt-ui-dev`, `scripts/run-isolated.sh`) and never reads the installed release's
profile `~/.config/mystic-crypt-ui`. `make plugins-install` therefore does not belong in front
of it: it copies into that real profile, which `make run` does not read. `make start` starts
the last build without building anything, so after a code change it starts the OLD code.

- [ ] TC-0001 withdrawn: it checked that `make plugins-install` leaves only zips in the real
      profile, and `make run` no longer reads that profile. It replaces the plugins of its own
      profile on every start (`scripts/run-isolated.sh`), and a changed zip is unpacked again
      before the plugins load (#998). The risk it guarded, an old unpacked directory serving
      old code, is automated by
      `PluginArchivesTest#aDirectoryYoungerThanAChangedZip_getsTheNewContent`.
- [ ] TC-0002 withdrawn: it states a build fact, not a behaviour of the application. `make run`
      builds every plugin zip before each start (`Makefile`, target `run-isolated`); only
      `make start` starts the last build without building (see the prerequisite above).

---

# PART B: WHAT RUNS AUTOMATICALLY

The end-to-end suites drive the real application (AssertJ-Swing) on the build's own Xvfb;
the plugins bring their own test classes. Run with `./gradlew build`; the suite inventory
and counts come from the build output (`executed in this build` lines) - this document
points there instead of carrying numbers that age.

- `src/e2eTest` (task `e2eTest`) - sign-in, tree, KeePass, key generator, key store and
  certificates, encrypt/checksum/secret plugins, windows and settings (the `*UiTest`
  classes; read the list with `ls src/e2eTest/java/io/github/astrapi69/mystic/crypt/ui/`).
- `src/e2eLock` (task `e2eLockTest`) - lock and unlock, including the factor cases of
  TS-0004 with made key files in every format the open dialog takes.
- `src/e2eKdbx` (task `e2eKdbxTest`) - the KDBX round trips measured against what KeePassXC
  wrote and what `keepassxc-cli` reads back (`KdbxRoundTripKeepsEveryFieldUiTest` and its
  neighbours, with their fixtures). The KeePass import and export UI tests with fixture files
  (`KeePassImportUiTest`, `KeePassImportKeyFileUiTest`, `KeePassExportUiTest`,
  `KeePassRoundTripUiTest`) are in `src/e2eTest`, not here.
- `src/test` (task `test`) - the unit suites, including `WikiLinksTest` (TS-0014's
  automated half), `VaultFileWriterTest` (TS-0002) and the vault format round trips.
- `src/releaseSmoke` (task `releaseSmokeTest`, `release-smoke.yml` and `e2e.yml`) - a published or
  drafted installer installed unattended into a throwaway home and driven from inside the installed
  application's JVM; the cases name their scenario in `automated by`.
- `make without-slot TARGET=verify-installer PREVIOUS=<release>` - archive, checksums, the
  OpenPGP signature, the jar's signer, class major, mystic-crypt against Central, plugins, the jar
  tests, a start.

## What PART B cannot do

- Anything with the user's **real** data: your own `.kdbx`, your own database, a move
  across machines.
- **Two screens on Wayland** (TC-0186), and screens of different scale; two screens side by side on
  X11 run in `TheSecondScreenUiTest`.
- Whether a font size, a contrast or a window split is **comfortable**.
- Whether KeePass itself, a browser (for a certificate) or a real lethenon node accepts what is
  written; `openssl`, `gpg`, `sha256sum` and `keepassxc-cli` are run by the suites.
- The menu entry of a real desktop (TC-0183), and the look of the
  installed application as painted on a real screen; the installer, the launcher, a real restart and
  the upgrade over the previous release run in the release smoke (`src/releaseSmoke`, TS-0001,
  TS-0004, TS-0005, TS-0015, TS-0017 and TS-0018).
