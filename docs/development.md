# Developing mystic-crypt-ui

How to build, start and test the application from a checkout. Every target is described where it is
defined, on its rule line in the `Makefile`; `make` or `make help` lists them all, grouped. This page
says which of them to use for what. Releasing is in [build-and-release.md](build-and-release.md) and
`.claude/rules/release-workflow.md`.

## Before the first build

- **The JDK** that `.sdkmanrc` names: `sdk env` sets the shell to it. The `Makefile` uses it from
  `~/.sdkman/candidates/java/` when it is there and falls back to the shell's `JAVA_HOME` otherwise.
  `gradle.yml` and `e2e.yml` run `scripts/check_jdk_build.py` right after setting up Java: a run on another
  version, build or vendor than `.sdkmanrc` names is red there, since actions/setup-java reads only the first three
  numbers of its version (#920).
- **For any test run**: `Xvfb`, `fluxbox`, `wmctrl`, `xdpyinfo` and `xprop`. Every test task starts an X server
  and a window manager of its own with them and never uses the display of your desktop. The end-to-end suite
  (`e2eTest`) and the release smoke (`releaseSmokeTest`) also need **`xdotool`**: the release smoke's agent types the
  password fields with it, on that display (#1004), and the X server scene a lost click reports reads the window under
  the pointer with it (#962). The end-to-end suite needs **`xrandr`** as well (package `x11-xserver-utils`), which splits
  the display into two screens for the tests of the second screen (#1427). The release smoke runs in GitHub Actions, in `e2e.yml` against the latest published
  release and in `release-smoke.yml` against a release candidate's draft
  (`gh workflow run release-smoke.yml --ref <ref> -f tag=RELEASE-X.Y.Z -f commit=<headSha>`).
- **`python3`** for the script test suites that `make plugins` runs (its rule in the `Makefile` lists
  them), and **`gpg`** for the tests of the release key plugin.
- **`make install-hooks`**, once per clone and once per worktree: the pre-commit hook then refuses a
  commit that Spotless would reformat, and the pre-push hook a push whose commits name the private
  notes ([below](#references-to-the-private-notes)) and a push to the branch of a pull request that
  is merged or closed (AG-061), asking GitHub through `gh`. When GitHub cannot be asked, that hook
  refuses the push as well; `git push --no-verify`, which skips both checks, is used only on the
  maintainer's instruction, and only for that case.

## References to the private notes

The maintainer's private notes hold names, paths and rule ids that this public repository must not
carry, and which strings those are is private too (#1103). So the repository holds only the check,
`scripts/private_references.py`, and the patterns are in a list outside it, which a local setting
names:

```bash
git config --global mysticcrypt.privateReferences <path to the list>
export MYSTIC_CRYPT_PRIVATE_REFERENCES=<path to the list>    # wins over the key
git config --local mysticcrypt.privateReferences none          # a clone without the notes: the check is off
```

The list holds one Python regular expression per line, searched in every line of a text; a line that
starts with `#` is a comment. Besides the list, every GitHub advisory id in a text (`GHSA` and three
groups of four letters or digits) passes when its advisory is public, published or withdrawn after it
was published, which `gh` is asked: the global advisory database, then the repositories of
`scripts/advisory_repositories.py`, every public repository of astrapi69 that has advisories, which the
changelog assembly asks too, letting the same states pass; the workflow `advisory-repositories.yml` checks
every week that the list misses no repository with a published advisory, and names the one it misses. A
draft, an advisory in triage, a closed one, an unknown id and an id
whose state cannot be asked (no `gh`, no login, no network) are not published, and pass only into a
private repository: the remote of a push, or the repository a call names itself (`gh --repo`, a
`repos/OWNER/REPO` endpoint of `gh api`, the owner and repo of an MCP write). `gh api repos/OWNER/REPO`
is asked whether it is private; where that cannot be told, or the call names no repository, the id is a
finding, and so it always is for `--file`. A made-up id, in a test or an example, is an unknown id: a
test builds it at run time, and a text describes its shape instead. A third party's advisory the global
database does not hold is an unknown id too, even when its repository published it: a text names it without
its id, or links the list `https://github.com/OWNER/REPO/security/advisories`, not the advisory's own page,
whose address carries the id. One of the family's own advisories that is not published is neither named nor
hinted at. The exception is the advisory's own URL with its repository,
`https://github.com/OWNER/REPO/security/advisories/GHSA-...` (#1304): the check asks exactly that repository
(`repos/OWNER/REPO/security-advisories/GHSA-...`), nothing else, and lets the id pass when its state is
published or withdrawn, a third party's advisory included. A 404, a draft or other state, a failed call and
a URL that is not exactly that shape (`http`, an extra path segment, an owner or repository name with
characters GitHub does not allow, `.` or `..` as the repository) are refused, and a malformed URL is not
asked at all. Only the state is read, never the content. An id named bare and as a URL passes only when
both do, since the bare one is checked against the endpoints above. An id written with a percent escape
(the id with a hyphen written as a percent escape), bare or in a URL, is refused and asked of nobody, and an unexpected exception of the check
ends in exit 2, which is what blocks a tool call.

A file that has to stay private until its advisory is published, the regression test of a security fix
before the advisory for one, carries the marker as a comment line of its own: `// private-until-advisory`
in Java, `# private-until-advisory` in a script, behind `//`, `#`, `*`, `/*`, `<!--` or `--`, in any case,
with a reason after it if wanted. A marked line passes where an unpublished advisory id passes, into a
private repository only, and is a finding everywhere else, `--file` included. A sentence that names the
marker, as this one does, is none: the marker counts only as the first word of a comment line (the
maintainer's decision of 2026-12-26). The marker is removed in the pull request that brings such a file
into the public repository after its advisory.

Two places run the check:

- **The pre-push hook** checks the added lines and the message of every commit a push adds, the
  commits the remote already has left out, and names the commit, the file and the line of a finding.
- **The tool hook** in `.claude/settings.json` runs before every `Bash` call and every tool of the
  GitHub MCP server. It blocks a `gh` call whose title, body, body file or `gh api` field names the
  private notes, and an MCP write whose text does. A value the shell reads from a file,
  `--title "$(cat <file>)"`, is checked as that file, like a body file. A write into a repository the list itself names is
  not checked, since that is the private notes. It also checks a `git push` in the call (after `cd`, with
  `-C`, inside `bash -c`) as the pre-push hook would, in whichever repository the push runs: the commits
  its refs bring that no remote-tracking branch of the remote has. That is the check of a repository
  without this pre-push hook, mystic-crypt and the other libraries among them, whenever an agent of
  this project pushes there. A push to a remote whose URL the list names is not checked, since that is
  the private notes.

Without a setting the push is refused and a call that would publish a text is blocked, and the message
says how to name the list or switch the check off; `none` switches it off, declared, and both say so
("not checked, switched off"). A call that publishes nothing is never held up. A setting whose list
cannot be read refuses the push or blocks the call. A finding names where it is and the line of the list,
or why an advisory id cannot pass, never the pattern, the text or the id. A text can be checked by hand
before it is sent: `python3 scripts/private_references.py --file <file>`.

`.claude/settings.json` holds this hook and nothing else. Personal settings for this project, plugins
for example, belong in `.claude/settings.local.json`, which Claude Code applies over the committed file
and keeps out of git (its documentation, "Settings files and who they affect"). A cloud session reads
the committed file only when it works on this one repository outside a project's threads ("Settings in
cloud sessions" there), and the list has to be at the path the variable names in that session.

## What to run

| To | Run |
|---|---|
| see every target and what it does | `make` (the same as `make help`) |
| start the application from the last build, without building | `make start` |
| build the plugin zips (without their tests) and the jar, then start | `make run` |
| build the runnable jar only, no tests | `make build` |
| run the unit tests | `make test` |
| run the end-to-end suites | `make test-e2e` |
| watch the end-to-end suites on your own display | `make test-e2e-demo` |
| build one plugin with its tests | `make plugin-<name>`, for example `make plugin-keygen` |
| build every plugin with its tests | `make plugins` |
| run everything CI runs, and Spotless | `make build-full` |
| check what the plugins use of the host outside the plugin API, after `make plugins` | `make check-plugin-boundary` |
| check that no declared dependency is unused, in the host and every plugin build | `make dependency-analysis` |
| format the Java sources before a commit | `make spotless-java` |
| measure one vault against the limits of decision 19 (the maintainer, on his own vault) | `GRADLE_SLOT_RUNNER=<slot script> make measure-vault-limits VAULT=<file> [KEYFILE=<file>]` |
| check a crypt-data or mystic-crypt candidate before it is released | `make bump-check GRADLE_FLAGS=-PuseMavenLocal` |
| merge a pull request | `make merge-pr PR=<number>` |

`GRADLE_FLAGS` passes extra Gradle options to every target, for example
`make test GRADLE_FLAGS=--info`.

`make merge-pr` waits until every check of the pull request has reported, for at most
`MERGE_PR_WAIT_SECONDS` seconds (default 2400). At that limit it refuses with `not merging`, merges
nothing and can be started again. A pull request into a hotfix branch runs the end-to-end suites as one
of its checks, and a full run of them takes longer than the default (`gh run list --workflow e2e.yml`
shows the durations): give that merge more time, for example
`MERGE_PR_WAIT_SECONDS=4200 make merge-pr PR=<number> TARGET=hotfix/X.Y.Z`.

A target that starts Gradle, directly or through another target or a script, runs only inside the build
slot: the slot script that queues the builds of a shared machine sets `GRADLE_SLOT`, and without it the
target refuses and names itself. Run such a target through the slot, or deliberately without one with
`make without-slot TARGET=<target>`. CI runners have no slot and pass.
`scripts/gradle_slot_guard_test.py` checks which targets start Gradle against the list in the `Makefile`.

The pre-commit hook follows the same rule, because its formatting check starts Gradle when a commit stages
a file Spotless covers: inside the slot it runs Gradle itself, with `GRADLE_SLOT_RUNNER` set to the slot
script (called as `<runner> <tree> <log file> <gradle arguments...>`) it queues through that, and otherwise
it refuses the commit before Gradle starts. `GRADLE_SLOT=none git commit ...` commits deliberately without
a slot. `scripts/double-build.sh` takes its slot script from the same `GRADLE_SLOT_RUNNER`.

The check covers the host's build and every plugin build, since each plugin build formats its Java sources
with the host's formatter and license header: a staged `plugins/<name>/src/**/*.java` is checked in that
plugin's build, with one Gradle run for each build the commit touches, and a refusal names the command that
formats that build, `./gradlew -p plugins/<name> spotlessApply`.

## Measuring a vault against the limits of decision 19

`GRADLE_SLOT_RUNNER=<slot script> make measure-vault-limits VAULT=<file> [KEYFILE=<file>] [XMX=4g]` is for one
purpose: the ceilings of decision 19 in `docs/vault-content-9.0.md` (`VaultContentLimits.STARTING_VALUES`) are
starting values, fixed only after a measurement on the maintainer's real vaults (#1394). It opens the vault the way
the application does, for every way of signing in and every format the application reads, maps it with
`VaultContentMapper` and prints, next to each starting value, the canonical 9.0 JSON in bytes, the longest string in
characters and the kind of member it sits in (for example `entries[].notes`), the counts of groups, entries,
tombstones and approved plugins, the most history versions, custom fields and attachment ids of one entry, and the
largest attachment and all attachments together in bytes. The longest string covers group names, the entry's title,
user name, password, URL and notes (also of history versions), custom field names and values, and attachment names
and content types; the report says so in a line of its own.

- **Only the maintainer runs it, on his own vaults, on his own machine.** No agent opens a real vault, and a real
  vault does not go to GitHub Actions. CI proves the tool on the checked-in fixture vaults and on documents built in
  the tests, never on a real vault.
- **How to start it**: from a terminal, with the slot script of the machine in `GRADLE_SLOT_RUNNER` (the same variable
  the pre-commit hook reads). The Gradle step, which builds the class path of the tool, goes through that runner and
  so waits for a slot like every Gradle build; `java` then runs in the foreground, outside the slot, on your
  terminal, which the password prompt needs. Do not start it through `gradle-slot.sh --make`: that runs the whole of
  make with its output in a log file, and the tool refuses without a terminal. Without a runner,
  `make without-slot TARGET=measure-vault-limits VAULT=<file>` builds without a slot. The target is not in
  `GRADLE_TARGETS` for this reason: `scripts/measure-vault-limits.sh` keeps the guard's purpose itself (no Gradle
  outside the slot) and `scripts/measure_vault_limits_test.py` pins it.
- **The prompt needs a terminal on input and output.** Piping the output (`| tee`) or redirecting it takes the
  terminal away, and the tool refuses (exit 3) rather than read the password from a pipe. To keep the table, copy it
  from the terminal. There is no output file option: a file would put numbers next to a vault by default, and where
  it goes is the maintainer's choice.
- **Post the table only.** The recipe is silent and the tool prints no path of its arguments (a test checks the
  tool's output and the script's), so the terminal holds the table and the prompt. Post nothing above or below it.
  A `$` in a path is written `$$` on the make command line.
- **It prints numbers and member kind names only**: no title, name, user name, password, URL, note, custom field name
  or value, attachment name or content, and no path. When the mapper refuses the vault (a value that decision 21 or
  2.6 refuses), it prints the kind of refusal from a fixed list, never the mapper's message, which can name a group
  or a property key, and exits with 1: that is a finding to post. A vault that cannot be opened is reported by the
  types of the failure only, exit 2, and by one fixed hint when it was opened with a factor too many or too few.
- **Exit codes**: 0 measured, 1 refused by the mapper or the writer, 2 not opened or failed, 3 not started (wrong
  arguments, no terminal, no slot), 4 the JVM ran out of memory or stack (no finding about the vault), 5 the Gradle
  step failed. GNU make reports 2 for every failed recipe, so the script prints the tool's code in a line of its own
  ("exit code N"), above make's `Error` line.
- **Memory**: the mapper clones every attachment and the document is built in memory, so a vault with attachments of
  several hundred megabytes needs more than the default heap (a quarter of the memory). `XMX=4g` passes `-Xmx4g` to
  the JVM; by default nothing is passed. An `OutOfMemoryError` is reported as "not measured" with exit 4.
- **The password is asked for on the terminal** with `System.console().readPassword`, never taken from an argument,
  an environment variable or a pipe: without a terminal it refuses (exit 3). With `KEYFILE`, an empty password at the
  prompt, and a Ctrl-D, open a vault of its key file alone; a vault without a key file needs its password. `KEYFILE`
  is a path, which is no secret. The vault and the key file reach the script as exported variables and the JVM as one
  argument each, so no character in a name is read again by a shell.
- **It writes nothing**, and it overwrites what it decoded once it has counted: the characters of every entry, the
  attachments, the canonical JSON and the model. It opens through the reader methods the sign-in calls, not through
  `ApplicationXmlFileReader.read`, which also deletes the `.bak` a save keeps beside the vault. What cannot be
  overwritten stays in memory until the JVM ends: the copy of the password that the library path for a password
  together with a key file makes into a `String`, the strings of the JSON tree the writer builds to prove its output
  with its reader, and the private key of a key file, which the application's reader keeps in the model.
- **Where it lives**: in the source set `vaultLimits` (`src/vaultLimits`, `gradle/vault-limits.gradle`), which is
  neither in the application jar nor in the installer; the unit tests see it, like the release smoke's harness.
  The script builds that source set through Gradle and then starts the main with `java` directly, since a Gradle
  `JavaExec` has no console.

Post the table it prints, as it is, on #1394. The values are set from it in the follow-up of that issue, not before.

## Where the development build runs

`make run` and `make start` start the build with `user.home` pointed at `ISOLATED_HOME`, by default
`~/mystic-crypt-ui-dev`: its settings, the sign-in memory and the plugins you install by hand live
under `~/mystic-crypt-ui-dev/.config/mystic-crypt-ui/`, never in the profile of an installed release.
The plugin zips of the checkout are copied into `~/mystic-crypt-ui-dev/shipped-plugins` on every start,
replacing what an earlier start left, and the system property `mystic.crypt.ui.shipped.plugins.dir` names
that folder, so the build finds them as an installation finds its own (#1612). A database is opened
where it lies; the profile only remembers where.

```bash
make run ISOLATED_HOME=/tmp/mcu-profile
```

From the check of plugin zips on (#1093), `make run` also signs the copied zips with a key it makes for that start and
writes its public part to `development-plugin-trust.txt` in the profile's settings folder. Only a development build, whose jar
holds the `development` source set (a version ending in `SNAPSHOT`), reads that file; a release jar does not.

The run configuration `StartMysticCryptApplication` of IntelliJ IDEA starts the classes of the checkout in the same
default profile, with the plugin zips the last `make run` or `make start` put there. So run `make run` once before the first
start from the IDE, and again after a change in a plugin; a change in the host needs neither. Without the zips the
application starts with no plugins. The configuration names the module `mystic-crypt-ui.development`: the classes that
trust the zips signed by `make run` are in that source set, not in `main`.

`make start` refuses with a message when `build/libs` has no jar of the checkout's version or there is no plugin zip under
`plugins/*/build/plugin-dist`; `make run` builds both first.

`make plugins-install` copies the zips but the menu designer's into `~/.config/mystic-crypt-ui/plugins`, the real profile,
which an installed release reads too - deliberate only when installing for real use (#918 removed
the broken bootRun target, which did it as a side effect). An installed release from 8.21 on loads the plugins of its own
installation in place of these copies (#1612).

## With or without tests

- `make run`, `make start` and `make build` run no tests.
- `make test` runs the unit tests of the host, `make test-e2e` builds every plugin with its tests and
  then runs the three end-to-end suites `e2eTest`, `e2eLockTest` and `e2eKdbxTest`.
- `make plugins` and `make plugin-<name>` run each plugin's tests before they package it.
- Gradle keeps the results of a test task whose inputs did not change, so a second run of an
  unchanged suite takes seconds; a SNAPSHOT jar carries no build timestamp, so it does not count as
  changed (#909).

A single test, or a single end-to-end class:

```bash
./gradlew test --tests '*PublicAccessTest*'
```

```bash
./gradlew e2eLockTest --tests '*LockCancelUnlockUiTest*'
```

An end-to-end test that installs a plugin needs that plugin's zip; a test whose zip is missing fails
and names it. `make plugins`, or the one `make plugin-<name>`, builds it. A plugin's own tests run in
its own Gradle build, against the host published to `~/.m2`:

```bash
make publish-local
```

```bash
./gradlew -p plugins/keygen-plugin test --tests '*SaveFormatTest*'
```

## What CI runs

`.github/workflows/gradle.yml` on every push and pull request, the required check `build`: `make plugins`,
`make release-jar`, then the compile (the end-to-end sources included), the unit tests and Spotless.
`.github/workflows/e2e.yml` runs the three end-to-end suites after every merge into develop or a hotfix branch,
every night, on a pull request into a hotfix branch and by hand; no merge into develop waits for it, and since
2026-12-10 no pull request into develop runs it. A pull request that changes the user interface or a UI test
starts it on its branch before it merges: `gh workflow run e2e.yml --ref <branch> -f force=false`.
`make build-full` runs both locally.
`.github/workflows/host-platforms.yml` runs the unit tests on Windows and macOS every night on develop and by hand,
never on a pull request. To see a change there before it merges, start it on the branch:
`gh workflow run host-platforms.yml --ref <branch>`.

`.github/workflows/develop-watch.yml` watches what those runs and the other workflows in its list leave on develop,
since no required check looks there: while the newest push or scheduled run of a watched workflow on develop is red,
the issue `develop is red: <workflow>` with the label `develop-red` stays open, each further red run is added to it,
and the next green run closes it once no newer run of the workflow on develop is still running. The watch itself is
the action `develop-watch/` of astrapi69/astrapi69, which mystic-crypt and lethenon call as well; its script and
tests live there, and the workflow pins its commit. A workflow that is added or renamed and runs on develop joins the
list in the same change. `gh workflow run develop-watch.yml -f run-id=<id>` reports one run by hand, and what it
writes says it was replayed.

## The mutation ratchet

`.github/workflows/mutation.yml` checks after PIT that the mutants it detected are exactly the lines of
`mutation-baseline.txt` (astrapi69/mutation-ratchet, strict: a mutant no longer detected, one gone from the report and a
new detected one each fail). To accept a new state, never run PIT locally: take the file from the artifact
`mutation-baseline` of the failed run, which holds it as the run would write it, put it at the repository root in the
same pull request and read its diff; every changed line is a mutant gained or lost. By hand,
`gh workflow run mutation.yml --ref <branch> -f ratchet-mode=update` writes the file from a run of that branch and keeps
it as the same artifact. Every check also writes `mutation-ratchet.html`, a page with every changed mutant and its kind
of change, into the artifact `pitest-report`, and its counts with a table of the changes into the job summary. Exit code
2 in the log means the ratchet could not work (no report, no file), not a difference: such a run uploads no artifact
`mutation-baseline`, writes no section into the job summary, and an error annotation of the run names the code.

## Dependency verification

`gradle/verification-metadata.xml` names how every artifact the host build downloads is verified: the libraries with
their POM and module files, the Gradle plugins, the installer compiler, the formatter Spotless brings, the POMs
the CycloneDX plugin reads the licences from and the dependency graph plugin of `dependency-submission.yml`. An artifact
its publisher signed is verified by its signature: the file trusts the publisher's key for the group, or for the one
module or version, the key signed, and `gradle/verification-keyring.keys` holds the public keys. Every other artifact is
verified by its SHA-256, one its publisher did not sign with the reason "Artifact is not signed". Gradle checks every
download against the file and stops the build at an artifact that is not in it, whose checksum differs or whose
signature does not verify with a trusted key (#1109). The file disables key servers, so a build never asks one: a key
that is not in the keyring fails the build. Every plugin build is a Gradle build of its own and has its own two files in
`plugins/<name>/gradle/`; a new plugin build gets them too, with the `<configuration>` of the others, or the workflow
below refuses to run.

Gradle writes the files, on a runner and from an empty Gradle home, never a hand and never a developer's machine:

```bash
gh workflow run verification-metadata.yml --ref <branch>
```

The run writes the host's file, publishes the host to the local Maven repository as `make plugins` does, writes the
file of every plugin build, each in an empty Gradle home of its own, and uploads all of them as the artifact
`verification-metadata`, each in its place in the repository. Gradle records only what it downloads: a plugin file
written in a home the host build had filled lacked metadata files that the same plugin build reads in an empty home,
and the UI tests and the double build refused it. `gh run download <run id> -n verification-metadata -D <a new empty directory>` fetches them, and they
replace the files in a commit of the same pull request. Their entries are written from nothing each time, so a file
holds what its build resolves today and no version it once used. Read the diff before the commit: a changed checksum
of an artifact whose version did not change means that the repository serves other bytes for it than it did, and that
is what the file exists to show. A new trusted key, or a known group trusted to another key, means a new signer:
compare its fingerprint with the one its project publishes before the commit. The run's second artifact,
`verification-keys`, lists every trusted key with its user ids and what it is trusted for, every artifact kept by
checksum with the reason, and where each key was fetched from. The workflow fetches the keys by their full
fingerprint from the key servers itself and writes in up to five passes until no key is left to fetch, because
Gradle's own download on a runner left out a different set of keys from one run to the next; a later pass reads every
module's metadata again (`--refresh-dependencies`), since from the first pass's cache Gradle left out the BOMs that
metadata imports. Last, the run builds every build from an empty Gradle home with the files it wrote: a file that
lacks an entry fails the run there, and not the first machine without a cache.

The `<configuration>` at the top of the file is the part a hand writes, and the workflow keeps it. It says what is
verified, and it names two file name patterns that are trusted without a check: `-sources.jar` and `-javadoc.jar`.
No build downloads those, so the file has no entry for them, and an IDE that fetches them on import can fail on
them (Gradle's manual, "Securing Dependencies", "Skipping Javadocs and Sources"). The price is the one the manual
names: a sources or javadoc jar could be replaced without Gradle noticing. Neither is on a class path of a build.
The file of a plugin build trusts one module more, the host `io.github.astrapi69:mystic-crypt-ui` by group and name:
a plugin build compiles against the host this repository has just built and published to the local Maven
repository, whose checksum changes with every build and whose version is the one of `gradle.properties`, a release
version included.

A pull request that changes what the build downloads writes the file again: a version in
`gradle/libs.versions.toml`, a new dependency or Gradle plugin, and a new version of `gradle/actions`, whose
`setup-gradle` chooses the version of the dependency graph plugin. Until it does, the required check `build` fails
at the first artifact the file does not know and names it. A task that downloads only when it runs, as
`spotlessCheck` and `cyclonedxDirectBom` do, is named in the workflow's invocation, because the file is written from
what that invocation resolves; a new task of that kind is added there. The SBOM task of a release,
`cyclonedxDirectBom`, is one, and it runs in the host's build and in the plugin builds that bundle jars
(`SBOM_PLUGINS` in the `Makefile`), whose files are written with `-I gradle/sbom.init.gradle`, which applies the
CycloneDX Gradle plugin to them: these files hold the plugin, what it needs and the POMs it reads the licences from,
and no other plugin build's file does.

A verified build needs the POM and module files themselves, where a build without the file is content with what
Gradle remembers of them. A job whose restored Gradle cache no longer holds them downloads them again, so a
repository that does not answer can fail a build that would otherwise not have asked it; such a run is started
again.

A candidate of a family library that is published only to `~/.m2` is not in the file. `make bump-check` with
`-PuseMavenLocal` therefore takes Gradle's option that reports a mismatch without stopping the build
(`--dependency-verification lenient`, Gradle's manual, "Securing Dependencies"):

```bash
make bump-check GRADLE_FLAGS="-PuseMavenLocal --dependency-verification lenient"
```

## Screenshots of the installer

To compare the installer before and after a change to it, a run in GitHub Actions takes a screenshot of every page
the IzPack installer shows on Linux. It runs only when started by hand:

```bash
gh workflow run installer-screenshots.yml --ref <branch> -f installer=build
```

`installer=build` builds the installer from the commit of `<branch>` with a keystore made for the run (nothing of
the release keystore is used) and with files in the place of the plugin zips' signatures
(`scripts/stand-in-signatures.sh`), so no plugin of it would load; `-f installer=<version>`, for example `8.18`,
photographs the published installer of that release, checked against its published checksum, and is best started
with the ref of that release's tag, since the pages the run expects come from `src/main/izpack/install.xml` of the
checked-out commit in both cases. The run needs no display of yours: `installerScreenshotTest`
(`gradle/installer-screenshots.gradle`) is a test task and gets its own Xvfb with a window manager like every other
(`lessons-learned.md`).

The installer is started in its graphical mode in a throwaway home, and a java agent in its JVM walks it through the
language dialog (only where `install.xml` has more than one language pack, as IzPack shows it then), every panel
`install.xml` declares for Linux, and the dialog that announces that the target directory will be created. It
photographs each page with the window manager's frame, accepts the licence, installs into the throwaway home and ends
the installer on its last page. The artifact `installer-screenshots` (kept 14 days) holds `NN-<page>.png`,
`pages.txt` (what was captured), `plan.txt` (what was expected) and `installer.log`; the job summary names the
commit or release, the installer's SHA-256 and the pages.

The input `language` (`eng`, the default, or `deu`) says which language the walk selects in the language dialog:

```bash
gh workflow run installer-screenshots.yml --ref <branch> -f installer=build -f language=deu
```

With `eng` the preselected English stays, the files are named `NN-<page>.png` and nothing is checked beyond what
every run checks. With `deu` the agent selects `deu` in the language dialog (photographed with German selected), and
the files are named `deu-NN-<page>.png` in the same order. The run then fails closed unless every page shows German:
its title among the labels (the titles of IzPack 5.2.7's `langpacks/installer/deu.xml`, kept in `ScreenLanguage`), the
button text `Weiter` (`Fertig` on the last page), and on the info page a word of `installation_de.html`. A page for
which no German title is known fails the run too, so a new panel is added to `ScreenLanguage` with its title.

The run fails when a page did not appear, when fewer pages were captured than `install.xml` lists, or when a picture
is missing, empty, under 100 pixels on a side or blank. Pages that only Windows shows (a shortcut panel limited to Windows with an `os`
element) are not in the list and cannot be captured on Linux; a panel with a `condition` makes the run refuse to
start, since its outcome on Linux is not decided here. The pure parts, the reading of `install.xml` and the checks
of the pictures, have unit tests in `src/test/java/.../installerscreens/`.

### The Windows shortcuts

The ShortcutPanel only exists on Windows, so no Linux page shows it. To see that the Windows installer makes its
shortcuts, start the same workflow with the input `windows`:

```bash
gh workflow run installer-screenshots.yml --ref <branch> -f installer=build -f windows=true
```

The Linux job then hands the installer it built (or fetched) to the job `windows shortcuts` as the artifact
`installer-for-windows`, kept one day. That job runs on `windows-latest` with the JDK of `.sdkmanrc` and installs
unattended into a directory under the runner's temporary space: `java -jar <installer> <record>`, the record being an
`auto-install.xml` the step writes for the run (IzPack 5.2.7 `Installer.start`: a bare file argument selects the
automated installer, which runs `ShortcutPanelAutomationHelper.runAutomated`; `-options`, which the release smoke
uses, creates no shortcut). The record names the panels by the ids `target`, `install` and `shortcuts` that
`install.xml` gives them, since IzPack matches the record's `id` attribute, and a test keeps those ids. The job then
fails unless the start menu entry of the application, the uninstaller entry, the desktop shortcut, `start.bat` and the
`.ico` are there, and unless each shortcut, read with `WScript.Shell`, points at the installed `start.bat` and the
`.ico` (the uninstaller entry at the installing JVM's `javaw.exe`, with the arguments naming `Uninstaller\uninstaller.jar`). The job summary lists what it found. Without
`windows` nothing of this runs. What it cannot show: the look of the ShortcutPanel page, which is not a page of the
unattended run, and whether the console of `start.bat` stays in front.

## Screenshots of the application

To judge a change to the window's layout by looking at it (a column's width, a clipped icon, a text that does not fit,
a colour that cannot be read on its background), a run in GitHub Actions takes a screenshot of the application's main
window, its settings dialog and its edit-entry dialog in every look it offers. It runs only when started by hand:

```bash
gh workflow run application-screenshots.yml --ref <branch>
gh workflow run application-screenshots.yml --ref <branch> -f language=deu -f look="FlatLaf Dark"
```

`applicationScreenshotTest` (`gradle/application-screenshots.gradle`) is a test task and gets its own Xvfb with a
window manager like every other. Its test, `ApplicationScreenshotsUiTest` in `src/e2eTest`, is tagged
`application-screenshots`, which every end-to-end suite leaves out (`gradle/testing.gradle`), so only this task runs it.
It makes a vault without the window, two groups with eleven entries whose KeePass icons differ, and starts the
development build once per look: the look is written into the settings of a throwaway home and picked up by a fresh
start, which is what a user gets, not a look switched in a running window. In each start it selects a group and an
entry and photographs the main window, then the settings dialog, then the edit-entry dialog, with `java.awt.Robot` on
the screen bounds the window has once they have stopped moving (`UiTestSpeed.awaitSettled`): that is what the display
shows, window manager frame included, which painting the component into an image would leave out.

The input `language` (`eng` or `deu`) is the JVM's locale of the run and so the language of the application; `look` is
`all`, the default, or the name of one look as the settings dialog lists it (the JDK's looks and FlatLaf's four). The
artifact `application-screenshots` (kept 14 days) holds `<language>-<look>-NN-<window>.png` and `report.txt`, which
lists the pictures with their sizes and, per look, the width of the entry table's icon column and the row height. The
run fails when a look cannot be applied, a window does not appear, a picture is blank or under 100 pixels on a side,
or fewer pictures were taken than looks times three.

## The SBOM of a release

Every release carries `mystic-crypt-ui-<version>-sbom.cdx.json`, one CycloneDX document of what its installer ships
(#1110), with a detached `.asc` by the release key. `make sbom`, which `make izpack-installer` runs at its end, writes
it into `build/distributions/` and needs the plugin zips (`make plugins`):

1. The CycloneDX Gradle plugin 3.6.1 (`org.cyclonedx.bom`) writes the host's document over `runtimeClasspath`, the
   modules the runnable jar is packed from, and one for each plugin build with a `bundled` configuration,
   `SBOM_PLUGINS` in the `Makefile`. The host build applies it through the version catalog and configures the
   task in `gradle/sbom.gradle` (`./gradlew cyclonedxDirectBom`), because its `test` task depends on the task:
   `ShippedLicencesTest` reads the licences of every shipped module from this document and fails on a module
   without one or one that is copyleft only (it replaced the build's own `runtimeLicences` task, which read the
   POMs itself and could not run with the configuration cache). The plugin API is a subproject and has no POM the task
   could read, so `gradle/sbom.gradle` writes its licence, MIT, into the document. The plugin builds get it from outside, from
   `gradle/sbom.init.gradle` with the same settings (`./gradlew -I $PWD/gradle/sbom.init.gradle -p plugins/<name>
   cyclonedxDirectBom`), so it is no dependency of their build files; the plugin is a build tool of the host and
   nothing of it reaches the installer or a plugin zip.
2. `scripts/sbom.py join` makes one document of them. `bundled` resolves transitively and names more than a zip carries,
   in other versions too (Bouncy Castle 1.86 where the installer ships 1.87), so of a plugin's document it keeps only
   the components whose jar the zip holds: a jar `<name>-<version>.jar` (or with a classifier) is the one of the
   component of that name and version, and the component must name a SHA-256 that the jar's bytes have. Every shipped
   plugin is a component of its own with the modules it carries among its dependencies. Of the host's document it leaves
   out a platform, a POM that only names versions and has no jar (`jackson-bom`), and names it on its output. The join
   refuses, naming the file, a jar no component accounts for, a zip with jars and no SBOM, a missing input and a
   CycloneDX version it does not know (1.6 and 1.7 are known).
3. `scripts/verify-installer.sh` checks the result against the installer: the SBOM and its `.asc` are there, the `.asc`
   is a good signature by the release key's signing subkey, and the SBOM names exactly the modules in the application jar's
   `META-INF/mystic-crypt-ui/runtime-versions.txt` and the jars of the plugin zips in the installer, and the same plugins
   (`scripts/sbom.py check`), and that its main component is the version being checked. A jar of a plugin zip is the
   one of a component only when the component names its SHA-256. The host's libraries are merged into the one application
   jar, so they are compared by name and version only, never by bytes.

Two documents of one commit differ in `serialNumber` and `metadata.timestamp`; the timestamp is one of the minimum
elements of an SBOM (NTIA, 2021) and stays. Nothing compares the SBOM with another build's, since it is no part of a jar
the double build compares. A forced `gradle.yml` run builds it once (`make sbom`, artifact `sbom`) and checks it against
the runnable jar and the plugin zips (`make check-sbom`), so a broken SBOM shows in the release gate. A new plugin build
with a `bundled` configuration is added to `SBOM_PLUGINS` in the `Makefile` and to `sbom_tasks` in
`verification-metadata.yml`; until then the join refuses its zip. The tests are `scripts/sbom_test.py` and
`scripts/installer_pack_test.py`.

## The Lethenon plugin

The plugin lives in `plugins/lethenon-plugin` and depends on the lethenon library
(`io.github.astrapi69:lethenon`, version in `gradle/libs.versions.toml`).

- `make plugin-lethenon` runs its tests, then `zipTest`, which starts the plugin from its zip in a JVM
  that has neither lethenon nor sqlite-jdbc on its class path and no display, then builds the zip.
  The zip carries both libraries under `lib/`, because the host ships neither.
- `.github/workflows/lethenon-plugin-platforms.yml` publishes the host locally and runs that `zipTest`
  on ARM Linux, macOS and Windows, where the native sqlite library has to load as well.
- Its windows are tested in the host's end-to-end suite: `LethenonPluginUiTest`,
  `LethenonWalletUiTest` and `LethenonChainFileOf88UiTest` in `src/e2eTest`, which install the zip.
- A lethenon candidate that is only published locally: publish it to `~/.m2` from the lethenon
  checkout, then `make plugin-lethenon GRADLE_FLAGS=-PuseMavenLocal`. Without the flag a plugin build
  takes nothing from `~/.m2` but the artifacts of this repository, the host, the plugin API and the certificate
  wizard (`gradle/plugin-repositories.gradle`, #508).
