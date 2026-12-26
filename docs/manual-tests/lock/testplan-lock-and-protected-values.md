# Test plan: Lock, unlock and protected values - PRIO 1

- **PRIO**: 1
- **Suites**: TS-0004, TS-0005
- **Issues**: #915, #946
- **Release smoke**: TS-0004, TS-0005

Part of the manual test plan: the rules for numbers, coverage and reporting, and the
prerequisite before every round, are in [the overview](../testplan-mystic-crypt-ui.md).

---

## TS-0004 Lock and unlock (the factors of the open database) (release smoke)

The unlock prompt asks for the factors the database was opened with, and the key file is
read from the disk again at unlock (8.15, GHSA-px49-m539-22h8).

- [ ] TC-0040 Database opened with a master password only: lock, unlock with the password.
      A wrong password is refused. - automated by
      `LockWorkspaceUiTest#lockHidesContentAndUnlockRestoresItWithTheMasterPassword` (lock,
      unlock) and
      `LockWorkspaceUiTest#wrongUnlockPasswordKeepsWorkspaceLockedThenCorrectOneUnlocks` (wrong
      password refused)
- [ ] TC-0041 Database opened with password AND key file: lock. The unlock prompt asks for
      BOTH; the key file field is preset with the path the database was opened with. -
      automated by
      `UnlockAsksForTheFactorsOfOpeningUiTest#aCombinedDatabase_needsItsKeyFileOnTheDisk` (both
      fields, the key file preset) and
      `UnlockAsksForTheFactorsOfOpeningUiTest#aCombinedDatabase_refusesEveryWrongFactorAlike`
      (both are needed)
- [ ] TC-0042 Same lock: move the key file away before unlocking. The unlock names the
      missing file and refuses; it does NOT create a file at the key file's path. Put the
      file back, unlock works. Or choose it at its new place with "Choose key file...": unlock
      works, a change made afterwards is saved, and the next prompt is preset with the new path. -
      automated by
      `UnlockAsksForTheFactorsOfOpeningUiTest#aCombinedDatabase_needsItsKeyFileOnTheDisk`
      (the key file gone before the lock) and
      `UnlockAsksForTheFactorsOfOpeningUiTest#aCombinedDatabase_whoseKeyFileGoesWhileLocked_staysLockedUntilItIsBack`
      (gone while locked) and
      `UnlockAsksForTheFactorsOfOpeningUiTest#aKeyFileInAnotherPlace_isChosenInThePrompt_andTheNextSaveGoesByIt`
      (chosen at its new place with the button of the prompt, with a master password and without
      one); in the installed release by
      `ReleaseSmokeTest#aLockedDatabaseNamesAMovedKeyFileAndRefusesForeignKeys` (scenario S4:
      a database created with "New..." with a master password and a key file made by "Create
      key file...", locked; the key file moved away while the prompt is up; the master password
      typed with xdotool; the refusal is the missing-file message naming the path, nothing exists
      at the path afterwards, the workspace stays locked; the file is put back and the same
      factors unlock, the tree is as it was before the lock), against the latest published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag
- [ ] TC-0043 Same lock: point the prompt at a different key (same format). Refused. -
      automated by `UnlockAsksForTheFactorsOfOpeningUiTest#aCombinedDatabase_refusesEveryWrongFactorAlike`;
      in the installed release by
      `ReleaseSmokeTest#aLockedDatabaseNamesAMovedKeyFileAndRefusesForeignKeys` (scenario S4: the
      right master password with a foreign key made at run time, once as PEM PKCS#1, the format
      "Create key file..." writes, once as PEM PKCS#8: both refused with "The master password or the
      key file is wrong.", the workspace stays locked, and the database's own key file unlocks it), against the latest published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag
- [ ] TC-0044 Database opened with a key file only: lock, unlock with the key file. -
      automated by
      `UnlockAsksForTheFactorsOfOpeningUiTest#aKeyFileOnlyDatabase_unlocksWithItsKeyFile` and
      `UnlockTakesTheKeyFileThatOpenedTheDatabaseUiTest#unlocksWithTheKeyFileThatOpenedIt`
      (cases "key file alone, PEM as Create key file writes it", "key file alone, PEM PKCS#8",
      "key file alone, PEM PKCS#1", "key file alone, DER PKCS#8", "key file alone, DER as the
      key generator writes PKCS#1")
- [ ] TC-0045 Cancel in the unlock prompt: the workspace stays locked, and
      "Unlock workspace..." brings the prompt back (#915). - automated by
      `LockCancelUnlockUiTest#cancellingUnlockKeepsWorkspaceLocked` (the Cancel button of the
      prompt pressed, stays locked) and
      `LockCancelUnlockUiTest#afterCancel_unlockWorkspaceBringsThePromptBack` (the entry brings
      the prompt back)
- [ ] TC-0046 Locked and waited past "Close a locked database after minutes": the database
      is closed, opening again needs all factors. - automated by
      `LockedVaultClosesItselfUiTest#theFramesOwnWatchdogClosesALockedVaultAfterTheSettingsMinutes`
      (the application's own watchdog, the setting changed to 1 minute while the application
      runs, the real timer, and the reopening of a password plus key file database: the
      password alone is refused, the key file alone is refused, both factors open it);
      `LockedVaultClosesItselfUiTest#aLockedVaultIsClosedOnceItHasBeenLockedLongEnough`
      (what the close empties, over a test clock) and
      `LockedVaultClosesItselfUiTest#lockingKeepsPendingChanges_soTheTimedCloseLeavesThemAlone`
      (a dirty vault is left alone); the first of the three saves the value into the running
      application's settings file, as the settings dialog does; the spinner in the dialog itself
      is driven in the installed release by
      `ReleaseSmokeTest#aLockedDatabaseIsClosedAfterTheMinutesOfTheSettingAndOpensWithBothFactors`
      (scenario S5: the spinner of the settings dialog, tab General, set to 1 and the dialog
      closed, so the settings file holds it; the database locked and the prompt cancelled; still
      open after 30 seconds, closed after 60 to 150 seconds as the lock entry of the File menu
      shows; "Open Database..." offers the master password and the key file of the database,
      refuses the master password alone and the key file alone, and opens with both), against the latest published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag
- [ ] TC-0047 The same with "New Crypt Entry", "New node" or "Edit node" open and something typed:
      the database stays locked and open, and after the unlock OK takes what was typed. - automated
      by `TypedWorkSurvivesTheTimedCloseUiTest`; for "Edit Crypt Entry" by
      `OpenEditorSurvivesTheIdleLockUiTest`

## TS-0005 Protected values in the "Properties" tab (#946) (release smoke)

- [ ] TC-0050 Open a vault entry with properties the entry marks as protected (a lethenon
      wallet's words, or a KeePass entry with a protected custom field): the table shows
      `********`, the same mask whatever the length. - automated by
      `AProtectedPropertyOfAnImportedEntryIsMaskedInTheEditDialogUiTest#theTableOfTheEditDialogMasksTheProtectedValue`
      (a KeePassXC entry opened in the real Edit Crypt Entry dialog, which works on
      `EntryEditing.copyOf`) and `PropertiesPanelProtectedValuesTest#theMaskIsTheSameWhateverTheLength`
      (the cases "an empty value", "one character", "the words of a wallet", "ten thousand
      characters"; the lethenon wallet is built in memory there); a wallet of the installed lethenon
      plugin by `LethenonWalletUiTest#wordsStoredInTheBackup_areMaskedInTheEditDialog` (its stored
      words masked in the table, in a copy of the row and in the property's dialog until "Show");
      in the installed release by
      `ReleaseSmokeUpgradeTest#aProtectedValueIsMaskedInTheCandidate` (scenario S7: the KeePassXC
      entry the previous release imported through File > Import, read in the candidate installed
      over it; the Properties table of the real Edit Crypt Entry dialog shows `********` for the
      protected field and `bar` for the plain one), against the latest published release in
      `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag
- [ ] TC-0051 Select and copy the masked row: what arrives on the clipboard is the mask, not
      the value. - automated by `PropertiesPanelProtectedValuesTest#theCopyOfAMaskedRow_putsTheMaskOnTheClipboard`
      (the table's own transfer handler into a clipboard of the test's own) and
      `AProtectedPropertyOfAnImportedEntryIsMaskedInTheEditDialogUiTest#theTableOfTheEditDialogMasksTheProtectedValue` (the real dialog's table
      copied through its transfer handler into a clipboard of the test's own); in the installed
      release by `ReleaseSmokeUpgradeTest#copyingTheMaskedRowCopiesTheMask` (scenario S7: the row
      selected, Ctrl+C pressed through `xdotool` on the build's display, the clipboard of the
      application's JVM read: the name, a tab and `********`), against the latest published release
      in `e2e.yml` and against the release candidate by `release-smoke.yml` on its draft, before the
      tag; manual only: Ctrl+C on the desktop's own clipboard (Wayland, the desktop's clipboard
      manager), which Xvfb does not have
- [ ] TC-0052 Open the property in the edit dialog: it opens masked and shows the value only
      on request. - automated by
      `AProtectedPropertyOfAnImportedEntryIsMaskedInTheEditDialogUiTest#thePropertyDialogOpensTheProtectedValueMaskedAndShowsItOnRequest`
      (through the real Edit Crypt Entry dialog) and
      `PropertiesPanelProtectedValuesTest#theDialogOfAProtectedProperty_opensMaskedAndShowsTheValueOnRequest`
      (the property panel alone)
- [ ] TC-0053 Rename the protected property: the table keeps the new name masked. -
      automated by `AProtectedPropertyOfAnImportedEntryIsMaskedInTheEditDialogUiTest#aRenamedProtectedPropertyStaysMasked`
      (through the real dialog, then OK, save and reopen) and
      `PropertiesPanelProtectedValuesTest#renamingAProtectedProperty_movesTheMarkToTheNewName`
      (the panel alone)
