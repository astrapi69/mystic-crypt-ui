# Test plan: Installer and start - PRIO 1

- **PRIO**: 1
- **Suites**: TS-0015, TS-0018
- **Issues**: #1065, #1072, #1075
- **Release smoke**: TS-0015, TS-0018

Part of the manual test plan: the rules for numbers, coverage and reporting, and the
prerequisite before every round, are in [the overview](../testplan-mystic-crypt-ui.md).

---

## TS-0015 The installer (release rounds) (release smoke)

`make without-slot TARGET=verify-installer PREVIOUS=<last release>` runs the measurable checks; this is the rest.

- [ ] TC-0150 Install from the izpack jar on a machine or fresh directory without a
      development build, start from the installed launcher. - automated by
      `ReleaseSmokeTest#theInstalledReleaseStartsNamesItsVersionAndEnds` (scenario S0: the
      installer runs unattended into a throwaway home, the application starts with the `Exec`
      line of the desktop entry it wrote, and the sign-in dialog appears), against the latest
      published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag. The installer file itself,
      its checksums, its signature and the application jar inside it are checked by
      `make without-slot TARGET=verify-installer`, `scripts/verify-installer.sh`
- [ ] TC-0151 Help > Info (the menu entry is "Info", not "About") names the released version.
      - automated by `ApplicationInfoPanelTest#showsTheGivenApplicationNameVersionCopyrightAndLicense`
      (the panel shows the version it is given) and
      `HelpAboutUiTest#helpInfoOpensItsDialogWithTheApplicationNameAndAGithubLink` (Help > Info
      opens); the `Implementation-Version` of the application jar in the installer equals the
      release version by `make verify-installer`; that the installed application's own Help >
      Info window names the released version by
      `ReleaseSmokeTest#theInstalledReleaseStartsNamesItsVersionAndEnds` (scenario S1), against
      the latest published release; against the release candidate by `release-smoke.yml` on its draft, before the tag
- [ ] TC-0152 Open a real database created with the previous release. - automated half:
      `AnEarlierVaultKeepsItsChangeThroughTheWholeChainUiTest#theChange_survivesTheWholeChain_andNothingElseMoves`
      (the three cases of 8.14, an earlier release: its fixtures sign in through the dialog),
      `VaultOfEightFourteenOpensTest#aVaultOfEightFourteen_opens_withItsKeyValuePairProperty`
      and `WhatEightFourteenStoresOpensTest#anEntryEightFourteenImportedFromKeePass_opensAsEightFourteenReadsIt`
      (at model level); in the installed releases by
      `ReleaseSmokeUpgradeTest#aDatabaseOfThePreviousReleaseOpensInTheCandidate` (scenarios S6 and
      S7: the release before the latest is installed and writes a database through its own windows,
      a folder with two entries and a KeePass import, the latest release is installed over that
      installation and signs in to it in the same profile; read in both releases, the folders,
      the entries with title, user name, password, URL and notes, the custom fields as the
      "Properties" tab shows them, a protected one masked, and the names of the attachments are
      identical), against the latest published release and the one
      before it in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag, and a real database of the previous
      release manual only (it holds data and shapes no run writes; the fixtures of
      `compat/vaults` are written by fixed old releases, not by the previous one; they are where
      the bytes of an attachment, a protected value and the history are compared)

## TS-0018 The start (release smoke)

Added for 8.16. The start was reworked twice shortly before it: #1072 (a start died with
`ClassCastException: FlatLightLaf cannot be cast to NimbusLookAndFeel`, because the sign-in
dialog was built on the start thread while the persisted look was switched) and #1075 (the
sign-in dialog is now built and shown on the event thread, after the persisted look). The e2e
suite starts the application inside its own JVM on a throwaway home, so what it cannot see is
the real process on a real screen with a real configuration directory; these cases are that
check, run against the BUILT installer's installation, not `make run`.

If one of them breaks because of #1075 and the break cannot be fixed by 2026-11-24, it goes to
the maintainer with the option to revert #1075 (his fall-back limit of 2026-11-20, which
covers #1075 as it covers the other changes of 8.16).

- [ ] TC-0180 First start: end the application, move `~/.config/mystic-crypt-ui` aside (or use
      a fresh user), start. The sign-in dialog opens on the screen, with the default look
      (FlatLaf Light), no error window and no stack trace on the terminal; create a database
      through New..., set a master password, sign in: the main window opens in the same look, and
      the menu **Plugins** holds the tools of the release, since they lie in the installation and
      not in the folder moved aside (#1612). - automated half:
      `CreateNewDatabaseUiTest#createFirstDatabaseThroughNewFlowAndSignIn` (a throwaway home
      without a configuration directory, New..., sign in) and
      `SignInDialogBuiltOnTheEventThreadUiTest#theLookIsSwitchedOnTheEventThreadBeforeTheDialogExists`
      (the event thread builds the dialog) and
      `ShippedPluginsUiTest#deletedSettingsFolder_leavesTheShippedPlugins` (the plugins after the
      settings folder was deleted); in the installed release by
      `ReleaseSmokeTest#aFirstStartInAProfileThatDoesNotExistComesUpInTheDefaultLook` (scenario
      S8: a home whose `.config/mystic-crypt-ui` does not exist, the installed launcher, the
      sign-in dialog in `FlatLightLaf` with every UI class it reports drawn by FlatLaf, a database
      made through New..., the main window in the same look, the sign-in dialog and then the main
      window each the only window showing, no line with "Exception" in the application's
      output, and every plugin of the installation unpacked for the new user), against the latest
      published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag; that the dialog is on a
      real screen: manual only (Xvfb has no real screen)
- [ ] TC-0181 Start with a saved FlatLaf look: choose View > Look and Feel > FlatLaf Dark, end
      the application, start it again, and repeat with FlatLaf Light. The sign-in dialog and,
      after signing in, the main window come up in that look from the first paint; no window,
      menu or dialog shows another look, and nothing is logged as an error. - automated half:
      `SignInDialogLookAndFeelUiTest#thePersistedLookAndFeelIsAlreadyActiveOnTheSignInDialog`
      (FlatLaf Dark in the settings file, active at the sign-in dialog),
      `LookAndFeelMenuChoiceSurvivesRestartUiTest#theLookChosenInTheViewMenu_isTheLookTheNextStartApplies`
      (case "FlatLaf Dark", a start in a JVM of its own applies it) and
      `LookAndFeelSurvivesRestartUiTest#theLookChosenInTheSettingsIsStillActiveAfterARestart`;
      in the installed release by
      `ReleaseSmokeTest#aLookChosenInTheViewMenuIsTheLookOfTheNextStart` (scenario S8: one start
      per look, each chosen in View > Look and Feel and applied by the next start, FlatLaf Dark,
      FlatLaf Light, Nimbus and Metal in turn; at each start the sign-in dialog and the main
      window report the look and feel class and the UI classes of a button, the menu bar and the
      tree, which all have to come from the package of that look, each of the two is the only
      window showing at its time and the output holds no "Exception"; both windows are also read as
      painted, from the pixels of the test's display: the background of the look is the most
      frequent colour and covers more than half of the window, a dark look is dark and a light one
      light, and no component in them, the entries of the menus included, is one another look
      draws), against the latest
      published release in `e2e.yml`; against the release candidate by `release-smoke.yml` on its draft, before the tag. Manual only:
      the first paint (the test reads the window once it is painted, not a flash of another look
      before that), the dialogs opened from the main window, and a real screen
- [ ] TC-0182 Start with a saved JDK look: choose View > Look and Feel > Nimbus, end the
      application, start it again, and repeat with Metal. The sign-in dialog and the main
      window come up in that look, nothing mixes looks, no error. Nimbus is the case that
      died in #1072 (`NimbusStyle.validate`), so it is the one that matters. - automated half:
      `LookAndFeelMenuChoiceSurvivesRestartUiTest#theLookChosenInTheViewMenu_isTheLookTheNextStartApplies`
      (case "Nimbus": the forked JVM applies the class at the start, the window itself is not
      looked at) and `SignInDialogBuiltOnTheEventThreadUiTest#theLookIsSwitchedOnTheEventThreadBeforeTheDialogExists`
      (FlatLaf Dark only); the same installed-release test as TC-0181, which saves and restarts
      with Nimbus and with Metal and finds the sign-in dialog and the main window in each, every
      UI class from the package of the look and both windows painted in it, as described there; what
      stays manual there stays manual here. Of the two JDK looks that share a class, "Metal"
      (Steel, grey) and "Ocean" (blue), each comes back as it was picked: the settings keep the
      theme beside the look (#1065, automated: `MetalThemeIsSavedTest`)
- [ ] TC-0183 Start through the installer's menu entry: install the built installer (TC-0150),
      find "mystic-crypt-ui" in the desktop's application menu (the desktop entry
      `~/.local/share/applications/mystic-crypt-ui.desktop` the installer lays down, see
      `src/main/izpack/installation.html`), start it from there, not from a terminal. It starts
      the INSTALLED version (Help > Info names the released version), and the sign-in dialog
      opens in the look the settings hold. Run it once with the look of TC-0181 saved, so the
      menu entry's start is also a start with a saved look. - automated half, in the installed
      release: `ReleaseSmokeTest#theInstalledReleaseStartsNamesItsVersionAndEnds` (scenario S0: the
      application starts with the `Exec` line of the desktop entry the installer wrote, and Help >
      Info names the released version) and
      `ReleaseSmokeTest#aLookChosenInTheViewMenuIsTheLookOfTheNextStart` (scenario S8: the same
      start with a saved look), against the latest published release in `e2e.yml`; against the
      release candidate by `release-smoke.yml` on its draft, before the tag. Manual only: finding
      the entry, with its icon, in the application menu of a real desktop and starting it there
