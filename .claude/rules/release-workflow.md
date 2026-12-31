# Release Workflow

Prompt triggers: "release new version", "new release".

## Ground rules

- A release is built with the JDK `.sdkmanrc` names, which the Makefile pins and `sdk env` sets the
  shell to. A newer patch release of it is taken on deliberately, in a small pull request of its own
  that passes the gate, never automatically (#586).
- Version source: `gradle.properties` (`projectVersion`), the ONLY hand-edited version
  field. Nothing else carries an independent version literal; if one appears, fix the
  derivation, not the literal. The plugin API (`pluginApiVersion`, the line below it) and every plugin
  (`plugin.version`) have versions of their own (`docs/plugin-development.md`, section 16).
- Tests must be green: red tests block the release, no exceptions, no "disable the test
  for this release".
- Every release is a logical boundary; do not release mid-feature.
- SemVer: `feat:` = minor, `fix:`/`refactor:` = patch, breaking change = major (called
  out prominently in the CHANGELOG).
- Gitflow: release is prepared from `develop`, tagged, and `master` carries releases.
  Never hand-tag mid-state.
- **A hotfix is a patch release built from the release it patches, not from `develop`.**
  When `develop` already carries a `feat` since the last release, a release from it is a minor
  by SemVer, and a patch that has to go out carries only fixes: branch `hotfix/X.Y.Z` from
  `RELEASE-X.Y`, pull requests against that branch (`make merge-pr PR=n TARGET=hotfix/X.Y.Z`;
  CI runs on `hotfix/**`), the steps below run on the branch, the tag names its head and
  `master` moves onto the tag. Afterwards the WHOLE branch is merged into `develop` - never
  cherry-picked - with the conflicts resolved there under the full gate, and the branch is
  deleted. Nothing on a hotfix branch changes the build, the release path or a persisted
  format: those go to `develop` and wait for the minor. First case: 8.5.1 (#395), where
  `develop` held three `feat` commits and the three P1 fixes had to reach 8.5 users alone.

## Steps

1. **Capture state**: `git tag --sort=-creatordate | head -5`, commits since last tag
   (`git log $(git describe --tags --abbrev=0)..HEAD --oneline --no-merges`). Show the
   summary and wait for confirmation.
2. **Pick the version** per SemVer, propose with rationale, wait for OK.
3. **Dependency currency check, then CHANGELOG.md.** The check runs in GitHub Actions (AG-021):
   `gh workflow run gradle.yml --ref develop -f dependency-updates=true`; the log counts the updates,
   the artifact `dependency-updates-report` lists them. Patch and minor bumps go into the release,
   and so do major bumps of test and build dependencies, which reach no consumer and no published
   POM; a major bump of a runtime dependency gets its own session, never bundled in (#749). A change
   to the build or the release path itself is NOT bundled into a security release. A plugin whose zip
   changed since the last release, by a bump of a library it carries too, gets a higher
   `plugin.version` (`docs/plugin-development.md`, "The version of a plugin", #1614). The bump pull
   requests, and the fragments those that need one bring, land before the release pull request, so a release
   needs one gate (the maintainer's decision of 2026-11-24).
   Since the squash pilot (2026-11-11) the entries live as fragments in
   `changelog.d/`, one per pull request, brought along by the change itself (see
   `changelog.d/README.md`). The release pull request runs
   `python3 scripts/assemble_changelog.py X.Y.Z --write`, which inserts the grouped version block in
   the file's own shape and deletes the fragments (without `--write` it only prints the block, #1267). Commit CHANGELOG.md and the deleted fragments with
   `git commit -F ../_work/changelog-commit.txt`, the file written with the file tool and holding
   `docs: changelog for vX.Y.Z`. Write the intro sentence under the version heading by hand.
   **Dependencies** (an exception to the family's CHANGELOG rule, decided by the maintainer on 2026-12-10
   in #1123): from the first release after 8.18 the script also collects the subjects of the
   `build(deps)` commits that no `RELEASE-*` tag reaches, the pull requests of the self-hosted Renovate and
   hand-made bumps alike, into a section DEPENDENCIES after the sections the fragments fill, in the
   subject's own words; a KNOWN ISSUES section, written by hand, stays last.
   It skips a pull request that brought a fragment of its own and a bump that a revert undid, and refuses a
   `build(deps)!` subject without a fragment, a fragment or a `build(deps)` subject that names an
   unpublished advisory id, and a repository without a `RELEASE-*` tag. A `build(deps)` pull request merged
   after the assembly and before the tag gets its bullet by hand in the release pull request.
   For an advisory published with
   this release the release pull request carries one neutral SECURITY line, without the
   advisory's id and without a description of the defect (AG-032, AG-117); the script refuses a
   fragment or a `build(deps)` subject that names an advisory not yet published. The ids and the descriptions appear first
   in the advisories, published after the tag. Once an advisory is published, a docs pull
   request adds only its id to that neutral line in the version block of the release that fixed
   it and changes nothing else; the description stays in the advisory (DC-007, #1021). Nothing
   is collected privately for this repository any more, and CHANGELOG.md is never edited outside
   the release pull request and that docs pull request. The old failure this replaces: a
   hand-kept draft and the cut-time entry carried the same version twice (#356).
4. **Bump** `projectVersion` in `gradle.properties`.
   **The bump is a CI-visible change, not a local one.** Dropping `-SNAPSHOT` flips every
   release switch at once, and since #333 CI publishes the host locally to build the plugins:
   on a release version that pulled in `signMavenJavaPublication`, which has no key on a runner
   (the signing keys are on the maintainer's machine by decision, which is why signing is local,
   AG-021). The 8.6 bump died there before the first test ran, and the repair had to go in
   ahead of the release: a LOCAL publish without a key signs nothing and says so (#431); there
   is no remote publish since #453. So a bump that reddens CI in a signing, publishing or packaging task is
   this switch, not the release being wrong.
5. **Full gate**, once, on the merged state that will be tagged (ALL mandatory; a red result
   aborts the release, except for the one re-run Troubleshooting allows).
   - **the gate runs in GitHub Actions**, never on the maintainer's machine (AG-021, RL-072, #1156):
     `gh workflow run gradle.yml --ref <ref> -f force=true` and the same for `e2e.yml`, `<ref>` the
     branch to tag; both runs' `headSha` must be the commit to be tagged. Forced, gradle.yml
     builds every plugin with its tests and the script test suites, packages the runnable jar
     unsigned (`createAllDependendiesJar`; the installer refuses to be built unsigned), runs
     `test --rerun` and Spotless (license header since #686, plugin builds since #666); e2e.yml
     runs `-PreleaseGate e2eTest --rerun e2eLockTest --rerun e2eKdbxTest --rerun`, the property
     taking in the vault of 10,000 entries in the window, which no other run starts, and fails when
     that test left no result (#1112). Forced, gradle.yml also builds the SBOM once (`make sbom`, the
     artifact `sbom`, #1110) and checks it against the runnable jar and the plugin zips (`make check-sbom`),
     so an SBOM that does not name exactly what is shipped fails the gate (8.19's first one passed it and
     failed in verify-installer, below, which checks it against the installer), and fails when a
     plugin's zip changed since the release before and its version did not go up (`make check-plugin-versions`,
     #1614; the summary says how many were compared). The plugins are in the gate
     since #333: `./gradlew build` never built them, so the 54 end-to-end tests that
     install one skipped while the gate read green. Since #319 the four suites are DISJOINT source
     sets, each with its own cache key. Of the tasks the plain `./gradlew build` of the former local
     gate ran, only `jacocoTestReport` (a report without a floor) runs in neither forced run; javadoc
     runs in both, through the `publishToMavenLocal` every plugin build needs.
   - the gate reports what it measured (#306): one line per suite,
     `<suite>: N classes, M tests, F failures, E errors, S skipped`, and
     `<suite>: executed in this build`, ABSENT when the task only restored its results; then
     `scripts/check-forced-run-results.sh` prints `<suite>: N result files, all from the forced run`
     and fails on a missing or an older file (#630: the final `build` of the former local gate once
     restored an older run's results over the forced ones while the gate read green). Read these
     lines in the logs, and the XML in the artifacts `test-reports` and `e2e-test-reports` when a
     number is in doubt; kept 14 days, they go with the release's evidence.
     An empty result set is not a green gate.
   - force the TEST TASKS only, each by name with its own `--rerun` (RL-123): the option binds to
     the task named right before it, and written once at the end it forced only the last task,
     measured in the #409 gate as `> Task :test UP-TO-DATE` (#410). Re-running the unit suite and
     letting the UI suites come back from the cache inverts the reason for the step (#330). Not
     `--rerun-tasks` either, which also throws away the compile, the jar, the javadoc, spotless and
     the packaging, none of which has an input Gradle cannot see. The UI suite does: a display and
     a window manager are in no cache key, and both produced a green-looking result that said
     nothing about the machine it ran on (8.5). A run on a push or pull request builds without
     `--rerun`, so an unchanged suite comes back from the cache there (#319).
   - **the double build is part of the gate** (the maintainer's decision of 2026-12-10, AG-093):
     `gh workflow run reproducible-build.yml --ref <ref>`, the same `<ref>` and no `-f commit`, which
     would build another commit than the run's `headSha`; that `headSha` must be the commit to be
     tagged too. It builds the host jars, the jar of the plugin API and every plugin zip twice from that commit, the second
     time in another language, time zone and directory, and compares them by SHA-256. Green is
     `N artifacts, all identical` in the job summary, whose first line names the built commit, N
     being the two host jars, the jar of the plugin API and one zip per directory under `plugins/`; an artifact that differs
     or that only one build has, none compared, or a failed build is red. The summary goes with
     the release's evidence. Not compared (#920): the installer and the signed jars in it; on a
     release version the run signs with a throwaway key and compares the unsigned jars.
   - **the unit suite on Windows and macOS is part of the gate** from the first release after 8.18
     (the maintainer's decision of 2026-12-11, #1111; a hotfix of 8.18 carries no such workflow):
     `gh workflow run host-platforms.yml --ref <ref>`, the same `<ref>`; its `headSha` must be the
     commit to be tagged too. It runs `test --rerun` headless on windows-latest and macos-latest.
     Green is both `host-tests` jobs green, each job summary naming the built commit and
     `test: N classes, M tests, 0 failures, 0 errors, S skipped`, and the same for `certificate-wizard`, the
     second project with a unit suite; a red unit suite, or one that wrote no result, is red. N, M and S differ from
     Linux's and between the two: a test whose annotation or assumption excludes the platform or a headless JVM is skipped there, every test that needs a
     display (`@NeedsADisplay`) among them. The selected end-to-end tests the workflow starts after
     the suite COUNT (the maintainer's decision of 2026-12-11, "Go für 1.1, dann zählen"): since
     own-display 1.1 they run on the runner's display, which the step names with
     `OWN_DISPLAY_USE_THE_RUNNERS_DISPLAY=1`. Green therefore also needs, in each job summary,
     `e2eTest: N classes, M tests, 0 failures, 0 errors, S skipped` and
     `e2eLockTest: N classes, M tests, 0 failures, 0 errors, S skipped`, and the step's conclusion
     success; a red end-to-end step, or one that wrote no result, is red (measured 2026-12-15 on both
     runners, run 49594010503 on `e9821a5a`: 1 class, 1 test and 2 classes, 10 tests, 0 skipped). The
     step checks that each suite wrote a result, not how many tests ran, so a selection that shrinks
     still reads green. On Linux the same tests count in
     the e2e.yml run above.
   - **package from the state that will be tagged.** The release PR is merged FIRST; the installer
     and its checksums are built from exactly the commit the gate found green, and the tag names
     that commit. Building beforehand from the release branch ties the release to a commit the tag
     never names, unless the merge happens to be a fast-forward, which is luck, not a property
     (2026-09-09: it was, so 8.4 kept its installer).
   - **the maintainer signs the plugin zips before the installer is built**, with the plugin signing
     subkey (#1093); only he does, no agent touches the key. In the clean worktree of the next bullet, on
     the gated commit, on the signing machine, from a normal terminal:
     `make without-slot TARGET=sign-plugin-zips PLUGIN_TESTS= PLUGIN_ZIP_TESTS= SCRIPT_TESTS=no`.
     It builds every internal plugin (`make plugins`, the menu designer too, which the installer does not
     ship) without the tests the gate ran there, and the application's runnable jar, unsigned. The
     application then writes a `<zip>.asc`, an existing one overwritten, beside each zip `install.xml`
     names (#1447): its `sign-openpgp` in the hardened mode, started once, asks for the passphrase of the
     plugin signing subkey once in the terminal and reads the key from the GnuPG home without gpg or
     gpg-agent. The fingerprint is
     `plugin_subkey` in `scripts/verify-installer.sh`, the one place the release steps pin it (never
     retyped); the application pins the same subkey as `PluginTrust.PLUGIN_SIGNING_SUBKEY`, beside the
     certificate it embeds (`src/main/resources/plugin-trust/release-key.asc`, byte for byte from
     keys.openpgp.org). It signs with exactly that subkey, never with another key of the release key.
     The subkey was made on 2026-12-23 and expires on 2028-12-22. An installed release judges a zip by
     the certificate it embeds, so whatever changes the subkey reaches users only with a host release:
     extending its expiry keeps the fingerprint, but the renewed certificate has to be embedded and
     released before the first zip is signed after 2028-12-22; a new plugin subkey changes
     `plugin_subkey`, `PluginTrust.PLUGIN_SIGNING_SUBKEY`, the embedded certificate, the fingerprint and
     date in SECURITY.md and the decision record, and the dates in `EmbeddedPluginTrustTest`, which
     fails until they are changed, all in the change that publishes it. Should `plugin_subkey`
     be the all-zero placeholder, the target refuses before it builds anything. The plugin subkey has to be on
     keys.openpgp.org, on the release key, before the installer is packed: the check below fetches the key
     from there. verify-installer checks the zips against the certificate the application jar embeds
     instead, since that is what the installed application trusts. `make izpack-installer` and
     `make izpack-installer-signed` then build no plugin zip: they pack the signed ones as they are, and
     stop first (`make check-plugin-zip-signatures`) unless every shipped zip has a `.asc` that is a good
     signature by exactly that subkey of the release key, as `scripts/release-signature.py --subkey`
     checks it with the key from keys.openpgp.org (`KEY_FILE=<public key>` names a file instead, for the
     packing check offline only). The list of zips is a pattern over the names in `install.xml`, so
     both targets also refuse when `install.xml` names a plugin zip the list does not match. A plugin
     zip built again after it was signed is signed again, since the signature covers its bytes; the
     check, not the build, catches a zip that changed. From `sign-plugin-zips` to the draft release no
     other target that builds plugins runs in that worktree (`plugins`, `plugins-install`, `build-full`,
     `test-e2e`, `bump-check`, `build-with-plugins`, `run`, `run-isolated`): each would rebuild the
     zips under their signatures, and the packing would then refuse. verify-installer checks the same on the zips
     inside the installer ("plugin signatures", against the embedded certificate), together with "release
     version" and "development code".
   - **signing, packaging and verify-installer stay local** (AG-021), in a clean worktree whose
     `git rev-parse HEAD` is the `headSha` of the four gate runs above (gradle.yml, e2e.yml, reproducible-build.yml and host-platforms.yml; the smoke run of the draft follows and checks the same commit), without the tests the gate ran
     there, from a normal terminal:
     `make without-slot TARGET=izpack-installer`
     (the plugin set in `install.xml` must match the Makefile `plugins:` list; the plugin zips are the
     ones of the bullet above, signed). It ends with
     `make sbom` (#1110), which writes the CycloneDX SBOM of what the installer ships,
     `build/distributions/mystic-crypt-ui-X.Y.Z-sbom.cdx.json`, next to the installer: the host's
     runtime modules and, of the plugin builds that bundle jars, the modules of the jars their zips
     carry, joined by `scripts/sbom.py`. Every `.jar` entry of a plugin zip, wherever it lies (not only
     under `lib/`), needs a component of that name and version whose SHA-256 is the jar's; a jar without
     one, a component that names no SHA-256 and a module described with two different hashes make it refuse.
   - **the maintainer signs the installer after the checksums are written**, with the release key
     (#1108); only he does, no agent touches the key:
     `gpg --armor --detach-sign --local-user '6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D!' build/distributions/mystic-crypt-ui-X.Y.Z-installer.jar`
     writes the `.asc` next to it, on the signing machine, which holds the release key's secret subkeys
     and only a stub of its primary key `5B2F A6B1 1E29 8BC0 9287 F423 D8C4 0351 8C49 CA75`. The
     fingerprint is the release signing subkey's, followed by `!`, which makes gpg sign with exactly that
     subkey (GnuPG manual, "How to specify a user ID"). Without `!` gpg chooses the key itself: given the
     primary key's fingerprint, it signs with the newest signing subkey whose secret part it holds and
     which is neither expired nor revoked, and once the plugin signing subkey (#1093) is in that keyring,
     that is the plugin subkey. The primary key's fingerprint with `!` is refused there for want of the
     secret primary key; on a machine that holds it, gpg signs with the primary key itself, which is why
     the release is signed only on the signing machine. `ReleaseSigningCommandTest` in
     `scripts/release_signature_test.py` measures the three commands on a throwaway key of this shape,
     with GnuPG 2.4.8 (run 49576714692, 2026-12-15). Extending the subkey's expiry keeps its
     fingerprint; a new release subkey changes it in the same change that publishes that subkey, in the
     two signing commands, the expected `Subkey fingerprint` and the check of the tag (step 6) here, in `release_subkey` of
     `scripts/verify-installer.sh`, in `release-smoke.yml`, in SECURITY.md and in `releaseKeyFingerprint` of `gradle.properties`
     (`EverySignatureOfAReleaseNamesOneSubkeyTest` compares them, not the two places of prose here). At once
     `gpg --verify build/distributions/mystic-crypt-ui-X.Y.Z-installer.jar.asc build/distributions/mystic-crypt-ui-X.Y.Z-installer.jar`
     prints `Good signature from` the release key's user id, `Primary key fingerprint: 5B2F A6B1 1E29
     8BC0 9287  F423 D8C4 0351 8C49 CA75` and `Subkey fingerprint: 6D67 F844 2A6F CC96 BD7C  1B5E 9FCF
     7C97 10E2 BD8D`; anything else stops the release. verify-installer checks the same: it accepts only
     a good signature by this subkey and refuses one by the primary key or by any other subkey, the plugin
     subkey included (`--subkey` of `scripts/release-signature.py`). Any later build of the installer writes a new
     file (next point): it needs a new signature, and verify-installer fails until it has one.
   - **the maintainer signs the SBOM after the installer**, with the same key and the same command
     shape (#1110); only he does, no agent touches the key:
     `gpg --armor --detach-sign --local-user '6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D!' build/distributions/mystic-crypt-ui-X.Y.Z-sbom.cdx.json`
     writes `mystic-crypt-ui-X.Y.Z-sbom.cdx.json.asc` next to it, and at once
     `gpg --verify build/distributions/mystic-crypt-ui-X.Y.Z-sbom.cdx.json.asc build/distributions/mystic-crypt-ui-X.Y.Z-sbom.cdx.json`
     prints the same `Good signature from`, `Primary key fingerprint` and `Subkey fingerprint` as for the
     installer; anything else stops the release. Every run of `make sbom` writes a new file, with a new
     serial number and a new timestamp, so the SBOM is signed after the last run of `make izpack-installer`
     or `make sbom`, and the signature of an earlier file is none for the new one.
   - **verify the installer AFTER the checksums are written**, against the file the checksums
     describe: it opens as an archive, `sha256sum -c` / `sha512sum -c` pass and the `.asc` is a good
     signature by the release signing subkey. The SBOM beside it has no checksum files: its `.asc` is the only thing
     that protects it (#1110). verify-installer checks that the file is there, that its `.asc` is a good
     signature by the release signing subkey, that its main component is `mystic-crypt-ui` of the version being
     checked, and that it names exactly the modules (group, artifact, version) the application jar lists
     in its `runtime-versions.txt`, the jars of the plugin zips in the installer (by file name and
     SHA-256) and those plugins, no more and no fewer. What it does not check: the application jar is one
     jar into which the host's libraries are merged, so their names and versions are compared with the
     list the build wrote, never their bytes, and the SBOM's hashes of them are taken as the plugin wrote
     them; a non-jar binary in a plugin zip and the contents of a jar inside another jar are not looked at;
     the licences in the SBOM are the CycloneDX plugin's reading of the POMs, not checked here. Verifying before the checksums verifies a file that is
     then replaced: `checksumInstaller` depends on `izPackCreateInstaller`, which re-runs and
     rewrites the jar (measured 2026-09-07: 81743356 bytes verified, 81743359 bytes shipped).
     `make without-slot TARGET=verify-installer PREVIOUS=<last release>` runs these checks and the
     ones 8.14 added (signer as the previous release's, class major, mystic-crypt against Central,
     plugins, the jar tests, a start); run it again on the installer downloaded from the draft release
     (step 8, #793).
   - First release this way: 8.16, gate runs 45600604264 (gradle.yml) and 45600609197 (e2e.yml) on
     `0031c500`, which `RELEASE-8.16` names. The double build joined the gate on 2026-12-10, after
     8.18, and the unit suite on Windows and macOS on 2026-12-11.
   - **the draft release, made before the tag, carries the signed files to Actions** (#1004, the
     maintainer's decision of 2026-12-10). After verify-installer passed, in the worktree of the gated
     commit, with the title and the notes written with the file tool into `../_work/` from the CHANGELOG
     entry of step 3:
     `gh release create RELEASE-X.Y.Z --draft --target <the full 40-character headSha of the gate runs> --title "$(cat ../_work/release-title.txt)" --notes-file ../_work/release-notes.md <installer> <installer>.sha256 <installer>.sha512 <installer>.asc <sbom> <sbom>.asc`
     (the six files step 8 lists). A draft creates no tag, and no workflow of this repository starts on a
     tag. `--verify-tag` cannot be used here, since the tag does not exist yet. `--target` the gated
     commit only matters while the tag is missing: GitHub then creates it there when the draft is
     published. Once the tag exists the target binds nothing (measured 2026-12-16: the published
     RELEASE-8.16, 8.17 and 8.18 report `targetCommitish` `develop`, while their tags name `0031c5007`,
     `7fd57077f` and `a1a36c53b`). What binds the release to the gated commit is the check of step 8
     that the tag on GitHub names the gate's commit. Signing stays local and no key reaches Actions: the
     draft is how the signed bytes get there. The signed, not yet published installer is also a workflow
     artifact of the smoke run, which anyone with read access to this public repository can download while
     it exists: it is kept one day and deleted by the run's last job (the maintainer's decision of
     2026-12-16). The agent creates the draft and starts the smoke only inside a release the maintainer
     approved (RL-054). For a release that carries a security fix the candidate is a downloadable artifact
     for at most the run's duration, and by then its fix is already public as the squash commit on
     `develop` (AG-117), so the artifact adds little.
   - **the automated release smoke runs against that draft**, in GitHub Actions (AG-021):
     `gh workflow run release-smoke.yml --ref <ref> -f tag=RELEASE-X.Y.Z -f commit=<headSha>`, `<ref>` the
     branch of the gate runs, `<headSha>` the full commit of the gate runs, which is the commit to be tagged;
     the input `commit` is required, and the run fails when its checkout is another commit. The release it
     installs first is `previous`, by default the latest published release other than the tag: for a hotfix
     of an older line, or a re-run after the candidate itself was published, that is not the release before
     the candidate, so pass `-f previous=<release>` explicitly there. The release key for the `.asc` check
     comes from keys.openpgp.org by its fingerprint (`scripts/release-signature.py`), a keyserver and no
     package or artifact repository: a failure there is not one of the three reasons of RL-055, so it stops
     the release and the maintainer decides. Its job `fetch` (the only one with `contents: write`,
     which reading a draft needs, and with no project code in it) downloads the installer, `.sha256`,
     `.sha512` and `.asc` of the draft, passes `sha256sum -c` and `sha512sum -c` and hands them on as an
     artifact kept one day; its job `smoke` (`contents: read`) checks the `.asc` against the release signing subkey
     with `scripts/release-signature.py`, as verify-installer does, installs the previous published
     release and the candidate over it unattended and runs `releaseSmokeTest`, the suite `e2e.yml` runs
     against the latest published release after every merge; its job `cleanup` (`actions: write` only, no
     project code) then deletes the artifact and logs what it deleted. Green is the job summary's
     `releaseSmokeTest: N classes, M tests, 0 failures, 0 errors, S skipped` with M above 0, the job
     `smoke` green, its line "the built commit is the commit to be tagged", and the installer's sha256 in
     its summary equal to the local installer's. A red smoke run is a gate run (Troubleshooting). A rebuilt
     installer needs all six files replaced with `gh release upload RELEASE-X.Y.Z --clobber`, since
     `make izpack-installer` also writes a new SBOM, which is signed again, as are the installer's checksums
     and signature; then verify-installer, the smoke and the hand look run again on the new files. A rebuilt
     installer packs the same signed plugin zips; a plugin zip that was rebuilt needs `sign-plugin-zips`
     again, then a new installer, checksums, signatures and SBOM. The summary and the run id go with the release's evidence.
   - **a hotfix of a release without this workflow** (8.18 and earlier: `git ls-tree -r RELEASE-8.18 --
     .github/workflows/release-smoke.yml gradle/release-smoke.gradle` lists neither, measured 2026-12-16)
     has no automated smoke, since a hotfix branch runs the workflow files of the release it was cut from.
     It runs the hand smoke as that release's own test plan carries it (the `release smoke` subset of
     `docs/manual-tests/testplan-mystic-crypt-ui.md` at that release's tag), against the BUILT installer;
     the draft is made as above and step 8 is unchanged.
   - **the maintainer runs what stays by hand**, against the BUILT installer, after the smoke is green,
     on the very file whose SHA-256 the smoke's summary records (`sha256sum` of the local installer
     first; a different file is not the one the smoke ran against):
     the one look at the window (layout, fonts and the rendering on the real desktop, Wayland, the
     application menu and the icon, which Xvfb cannot show), TC-0183 (the start through the
     installer's menu entry) and one case with his real data: he opens his real database of the previous
     release with the installed candidate, saves it and reopens it (the real-data half of TC-0152 and
     TC-0170; the maintainer's decision of 2026-12-16, since no run can write such a database), and in the same sitting the
     six other real-desktop cases the plan names under "Release smoke" (#1427). They are the cases of the test plan
     (`docs/manual-tests/testplan-mystic-crypt-ui.md` and the topic files it lists) that name
     themselves manual only for the release candidate. The tag waits for his go after this hand test
     (#948).
6. **Tag + push**: `make without-slot TARGET=tag-release` (the target starts Gradle, so outside
   CI it runs through the slot script or deliberately without one), which is where the tag's
   SHAPE is decided - `gradle/tagging.gradle` builds it as `RELEASE-${projectVersion}`, so a
   release is `RELEASE-8.4` and never `v8.4`, with the message `New release in version X.Y.Z`.
   The tag is always made with the target, never by hand: a shape retyped from prose is a shape that
   drifts, and this line said `vX.Y.Z` through three releases while every tag in the repository said
   otherwise (#291). **The target signs the tag** with the release signing subkey of step 5
   (`releaseKeyFingerprint` in `gradle.properties`), so only the maintainer runs it, on the signing
   machine, from a normal terminal; no agent touches the key. Without that subkey there is no tag.
   A hotfix of 8.20 or earlier has the older target, which signs nothing, and keeps it: a hotfix never
   changes the release path.
   **Before the tag is pushed**, `git verify-tag --raw RELEASE-X.Y.Z` has to print `VALIDSIG` followed by
   the subkey's fingerprint, `6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D`; `Good signature` alone does not
   say which subkey signed. Only such a hotfix skips this check, since its tag has no signature.
   Also before the push, `git rev-parse RELEASE-X.Y.Z^{commit}` has to print the `headSha` of the
   gate runs: `tagRelease` tags the HEAD of the tree it runs in and checks nothing else. A mismatch stops
   here, before the push, since a pushed tag is never deleted or moved (RL-056), and step 7 pushes the tag's
   commit onto `master` unchecked. The `ls-remote` check of step 8 is the second look.
   **A pushed tag is never deleted or moved.** No workflow of this repository starts on a tag
   (`git grep -n 'tags:' .github/workflows`: none); if one is added and fails, the fix goes on the
   branch and the workflow is re-run on the SAME tag. A deleted
   or moved tag rewrites what a version means for everyone who already fetched it, to
   repair a run that can simply be repeated. Before a release depends on a publishing
   workflow that has changed, run it once manually against a snapshot target: a workflow
   that has never executed is a hypothesis (crypt-api lost a first tag run to exactly
   this).
7. **Move `master` onto the release.** Push the tagged COMMIT onto `master`:
   `git push origin RELEASE-X.Y.Z^{}:master`. The `^{}` is not decoration - it dereferences the
   annotated tag to the commit it points at, and without it the push is rejected, because a branch
   must point at a commit and `RELEASE-X.Y.Z` is a tag object (measured at 8.5, where the rule said
   "the tagged commit" and the hand typed the tag). `master` holds releases - that rule was written down and then not followed for
   8.1.1, 8.2, 8.3 and 8.4, so master stood at the 2024-06 release while claiming to be the
   release branch, and a reader could not tell which release it corresponded to without checking
   the tags (#248). It is a numbered step here rather than a habit for exactly that reason. Never
   the other direction: master carries nothing develop does not.
8. **Publish the draft of step 5, once every station is green** (RL-083). The release was created as a
   draft before the tag, with its title, its notes and its six files: the installer, the checksum files
   `make izpack-installer` writes next to it, the signature of step 5, and the SBOM with its signature
   (#1110). Checksums on the same page do not reveal a replaced installer, since whoever can replace it
   can replace them too; the signature does, once its key is compared with the fingerprint SECURITY.md
   publishes (#1108). Read the notes once more against the CHANGELOG entry and edit them with
   `gh release edit RELEASE-X.Y.Z --notes-file ../_work/release-notes.md` if the entry changed. The draft
   was made without `--verify-tag`, so nothing in `gh` stops a tag that is missing or names another
   commit: a missing tag would be created by GitHub at the draft's target, and a tag pushed to another
   commit would ship files that were never smoked. So, first, the tag on GitHub names the gate's commit:
   `git ls-remote origin 'refs/tags/RELEASE-X.Y.Z^{}'` prints the 40-character `headSha` of the gate runs
   (the `^{}` reads the commit the annotated tag points at; the REST ref
   `git/ref/tags/RELEASE-X.Y.Z` returns the tag object, measured on RELEASE-8.18: `593639b1c`, where the
   commit is `a1a36c53b`), and `gh release view RELEASE-X.Y.Z --json isDraft` still says the release is a
   draft (steps 6 and 7).
   The draft is published (`gh release edit RELEASE-X.Y.Z --draft=false`) only when
   - the tag names the gate's commit, and the run of `release-smoke.yml` of step 5 was green on this very draft;
   - every run of the tagged commit has concluded with success, at the latest in the one re-run
     Troubleshooting allows (`gh run list --commit <sha> --json workflowName,status,conclusion`):
     at 8.16 the release was published at 12:58:54 UTC while three runs of the push to `master` were
     still running, the last until 13:06:20 UTC;
   - `gh release download RELEASE-X.Y.Z -D <a new empty directory>` gives exactly the six files,
     each identical to the local one (`cmp`), so the set is the expected one and not a rebuild; of
     these, the installer, `.sha256`, `.sha512` and `.asc` are the files the smoke ran against, and their
     SHA-256 are in the summary of the job `fetch` of the run (the installer's also in `smoke`): they equal
     the local files' (`sha256sum`). The SBOM and its `.asc` are not touched by the smoke;
   - `make without-slot TARGET=verify-installer PREVIOUS=<last release>
     INSTALLER=<that directory>/mystic-crypt-ui-X.Y.Z-installer.jar` passed (the second run of step 5).
   `gh` 2.46.0 finds a draft by its tag for `view`, `download` and `edit`, and a draft creates no
   tag (measured 2026-11-26 on a throwaway draft in a private repository). The release text names
   the JDK it was built with, as `java -version` of the Makefile's JAVA_HOME prints it (#586).
   The release text names an advisory id only once that advisory is published (AG-117); until then it
   carries the neutral SECURITY line of step 3.
9. **Open the next cycle**: set `projectVersion` to the next version with a `-SNAPSHOT`
   suffix (`8.3` released -> `8.4-SNAPSHOT`), in the same session as the tag. Without it
   the repository carries the released number while being something else, and every
   local build produces artifacts that name themselves after a release they are not.
   The `releaseVersion` flag in `gradle/packaging.gradle` reads exactly this suffix, so
   a develop that permanently looks like a release version also signs and packages in
   release mode on every developer build.
10. **Post-release**: CHANGELOG link check, CLAUDE.md update if architecture changed,
   lessons-learned.md entry if anything noteworthy happened during the release.

## Troubleshooting

Tests fail right before release: abort, fix in its own commit, restart from step 1.
Checklist items touching safety (tests green, build successful, correct version) are
never skipped, not even on instruction; postpone rather than ship broken.

A gate run, or a run of the tagged commit that step 8 waits for, that went red because of one of
three reasons outside the commit, as its log shows, may be re-run once with `gh run rerun <run-id>`,
which keeps its commit and inputs, and the reason and both attempts go with the release's evidence
(the maintainer's decisions of 2026-12-10, RL-055). The reasons: a repository server answered HTTP
429 or 5xx; the runner was lost; the step that installs packages on the runner failed before the
build, and no line of its package refresh read the distribution's archive (a package that no archive
carries is no such case). A failed test, an artifact that differs, any other red result and a second
red attempt abort the release whatever else the log names; after step 6 that means the draft stays a
draft, the tag stays (RL-056) and the maintainer decides what ships.
The `release-smoke.yml` run of step 5 is a gate run: the one re-run for the three reasons applies to it as
to every gate run, with its reason and both attempts in the release's evidence. It is re-run as a whole,
`gh run rerun <run-id>`, never with `--failed`: `cleanup` has deleted the artifact in the first attempt, so
a re-run of only `smoke` finds nothing to download, and the upload of the artifact overwrites a name left
by an attempt (`overwrite: true`, an input of actions/upload-artifact, in the `action.yml` of the pinned
commit `cf430e03`). If only `cleanup` failed, the artifact is still there and expires after one day: delete
it by hand with the call the job makes (`gh api -X DELETE repos/astrapi69/mystic-crypt-ui/actions/artifacts/<id>`,
the id from `gh api repos/astrapi69/mystic-crypt-ui/actions/runs/<run-id>/artifacts`), or re-run the whole run. A red smoke run of another
cause stops the release before the tag: the draft of step 5 stays a draft and the fix goes in its own
commit, then the release restarts.
