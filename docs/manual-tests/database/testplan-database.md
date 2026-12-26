# Test plan: Database and data safety - PRIO 1

- **PRIO**: 1
- **Suites**: TS-0001, TS-0002, TS-0003, TS-0007, TS-0017
- **Issues**: #288, #847, #917
- **Release smoke**: TS-0001, TS-0017

Part of the manual test plan: the rules for numbers, coverage and reporting, and the
prerequisite before every round, are in [the overview](../testplan-mystic-crypt-ui.md).

---

## TS-0001 Database round-trip (data-loss gate) (release smoke)

Real data, no test fixture. Nothing else is released while this does not hold.

- [ ] TC-0010 Create a new database, set a master password, sign in. - automated by
      `CreateNewDatabaseUiTest#createFirstDatabaseThroughNewFlowAndSignIn` (New..., the
      password and its repeat typed in the dialog, the file written, the sign-in with it)
- [ ] TC-0011 Build a tree: several folders, in each one entries with title, user name,
      password, URL, notes. - automated by
      `DatabaseRoundTripUiTest#aFullTreeComesBackAfterSaveEndAndRestart` (three folders,
      two entries each, title, user name, password with its repeat, URL and notes typed in the
      dialog; "Expires" ticked and a day of the next month clicked in the calendar, once in a new
      entry and once in the edit of an existing one); in the installed release
      by `ReleaseSmokeTest#aDatabaseBuiltByHandComesBackAfterARealRestart` (scenario S2: a new
      database through "New...", the same three folders with two entries each, title, user name,
      URL and notes set through their fields, password and repeat typed with xdotool, and the
      tree and every entry read back through the edit dialogs before the save; the expiry date
      is not driven there), against the latest published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag
- [ ] TC-0012 Give one entry custom fields and attach a file. - automated by
      `EditEntryCancelUiTest#ok_takesCustomFieldsAndAnAttachedFile_andAReopenGivesThemBack`
      (two custom fields, a UTF-8 text file and a file of all 256 byte values through "Add
      File" and the file chooser, OK, save, restart, names and SHA-256 compared); in the
      installed release by `ReleaseSmokeTest#aDatabaseBuiltByHandComesBackAfterARealRestart`
      (scenario S2: two custom fields on "Bank entry 1", their values typed with xdotool, and
      the two files attached through "Add File"; scenario S3: both back after the restart,
      the attachments' bytes by TC-0015), against the latest published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag
- [ ] TC-0013 Save, close the application, restart, sign in. - automated by
      `DatabaseRoundTripUiTest#aFullTreeComesBackAfterSaveEndAndRestart` (save, the
      application's own end path with the exit injected, an in-JVM restart through
      `AbstractUiTest#shutdownApplication`, sign-in), `SaveAndReopenDatabaseUiTest#importedDataIsStillThereAfterSaveAndReopen`
      and `AddEntryUiTest#addedEntryShowsUpAndSurvivesReopen` (same in-JVM restart);
      `EndingTheApplicationErasesTheVaultUiTest#endingACleanVaultOverwritesItWithoutAsking`
      runs the end path alone, and `CloseAndReopenDatabaseUiTest#aClosedVaultOpensAgainWithItsContent`
      closes the database, not the application, and opens it again in the same run; the
      end of the real process and a real new start in the installed release by
      `ReleaseSmokeTest#aDatabaseBuiltByHandComesBackAfterARealRestart` (the first process saves
      and ends through File > Exit with exit code 0, a second process signs in with the master
      password typed with xdotool; a test of the e2e suites cannot end its own JVM and observe a
      successor, #288), against the latest published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag
- [ ] TC-0014 Everything is back: tree structure, every field, the custom field, the
      attachment. - automated by
      `DatabaseRoundTripUiTest#aFullTreeComesBackAfterSaveEndAndRestart` (folders by where they hang,
      entries with title, user name, password, URL and notes, both custom fields, both
      attachments by name and SHA-256, both expiry dates, compared with what was typed; the edit
      dialog shows each date in its calendar, and an entry without one has "Expires" not
      ticked), and in the MCRDB2 file after an import and a save
      `KdbxRoundTripKeepsEveryFieldUiTest#theGroupStructureIsUnchanged`, `#theTextFieldsSurvive`,
      `#customPropertiesSurviveIncludingTheProtectedOne` and `#theAttachmentSurvivesWithItsContent`;
      after a real restart of the installed release by
      `ReleaseSmokeTest#aDatabaseBuiltByHandComesBackAfterARealRestart` (scenario S3: the tree,
      every entry's five text fields with the password by its SHA-256, both custom fields and the
      attachments' names equal what S2 read before the save and what was typed; the attachments'
      bytes by TC-0015; the expiry date is not read there), against the latest published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag
- [ ] TC-0015 View the attachment with a double click, then write it out with "Save to" and
      open the file outside the application - content identical. - automated by
      `DatabaseRoundTripUiTest#theAttachmentIsShownAndWrittenOutByteForByte` (after a save
      and a restart: the double click shows the text, "Save to" proposes the attachment's
      name, the written text and binary files equal their sources byte for byte); at panel
      level `AttachmentPanelSaveToTest#saveTo_writesTheAttachmentAsItIs` and
      `TableDoubleClickTest#aDoubleClickOnAnAttachmentShowsWhatIsInIt`; opening the written
      file in another program and whether the display reads well to a human: manual only; in
      the installed release after a real restart by
      `ReleaseSmokeTest#aDatabaseBuiltByHandComesBackAfterARealRestart` (scenario S3: the double
      click shows the text and opens a dialog for the binary file, "Save to" proposes the
      attachment's name and writes both files, compared byte for byte with their sources), against the latest published release in `e2e.yml` after every merge and every night; against the release candidate by `release-smoke.yml` on its draft, before the tag

## TS-0002 The backup file (#847)

- [ ] TC-0020 Save an opened database: a sibling `.bak` file appears next to it. - automated
      by `BackupFileUiTest#aSaveOfAPasswordDatabaseKeepsThePreviousStateAsTheSiblingBackup`
      (password database) and
      `BackupFileUiTest#aSaveOfAKeyFileDatabaseKeepsThePreviousStateAsTheSiblingBackup`
      (key file database) and
      `BackupFileUiTest#aSaveOfAPasswordAndKeyFileDatabaseKeepsThePreviousStateAsTheSiblingBackup`
      (password and key file database); all three check that the `.bak` holds the previous
      bytes and that nothing else lies next to the database; the writer itself is pinned by
      `VaultFileWriterTest#aReplacedDatabaseKeepsItsBackup`
- [ ] TC-0021 Close and reopen the database successfully: the `.bak` is gone. - automated by
      the second half of the same three `BackupFileUiTest` methods (an in-JVM restart through
      `AbstractUiTest#shutdownApplication`, then sign in again through the dialog: the `.bak` is
      gone and the saved node is in the tree); the reader's removal is pinned by
      `VaultFileWriterTest#aSuccessfulOpenRemovesTheBackup`; in one run of the application,
      through the menu items File > Close Database and File > Open Database..., by
      `CloseAndReopenDatabaseUiTest#aClosedVaultKeepsItsBackupUntilItIsOpenedAgain` (the `.bak`
      still holds the previous bytes after the close and is gone after the reopen)
- [ ] TC-0022 Make the saved file unreadable by hand (truncate a copy of the scenario, not
      your real database), open: the open fails and the `.bak` still holds the previous
      state and opens. - automated by
      `VaultFileWriterTest#aTruncatedDatabaseFailsToOpenAndTheBackupStillOpensWithThePreviousState`
      (a database saved twice and cut to half its length in code, opened through the reader the
      sign-in uses, then the `.bak` copied over it and opened through the same reader) and,
      through the sign-in dialog, by
      `BackupFileUiTest#aTruncatedDatabaseIsRefused_andItsBackupOpensWithThePreviousState` (the
      dialog refuses the cut file with "Wrong master password." and names the `.bak` beside it,
      since a cut file and a wrong password fail the same authentication, and stays open; the `.bak` is untouched and, copied
      over the database, opens in the same dialog with the state before the last save)

## TS-0003 Moving the database

- [ ] TC-0030 With the application closed, move the database file to another directory, open
      it from there, change something, save. - automated by
      `MovedDatabaseUiTest#aDatabaseThatWasMovedIsSavedWhereItNowIs` (case "moved into another
      directory"; the case "renamed in the same directory" covers a rename in place)
- [ ] TC-0031 Check that the **new** file was written and the old one does not reappear. -
      automated by `MovedDatabaseUiTest#aDatabaseThatWasMovedIsSavedWhereItNowIs` (both
      cases: the moved file changes, the old path does not exist, the change is there after
      a reopen)

## TS-0007 Creating a database does not overwrite (#917)

- [ ] TC-0070 **New...** in the sign-in dialog, pick an existing file: the application asks
      before writing over it; No leaves the file untouched. - automated by
      `NoSilentVaultOverwriteUiTest#newInTheSignInDialogOntoAnExistingVault`
- [ ] TC-0071 **Browse...** in "Create your master key", same check. - automated by
      `NoSilentVaultOverwriteUiTest#browseInCreateYourMasterKeyOntoAnExistingVault`
- [ ] TC-0072 **Create key file...** in "Create your master key", save under the name of a key
      file that is there: the application asks before replacing it, and without a **Yes** (No, or
      the question's window closed) the file is untouched and the dialog stays open. The database
      opens after a restart with the key file chosen last, whatever was created before it. -
      automated by `TheChosenKeyFileIsTheKeyUiTest`

## TS-0017 A vault of an earlier version (release smoke)

On a COPY of a real vault created with an earlier release, never the original.

- [ ] TC-0170 Open the copy, change an entry, save, lock, unlock, close, reopen: the change
      is there and nothing else moved. - automated by
      `AnEarlierVaultKeepsItsChangeThroughTheWholeChainUiTest#theChange_survivesTheWholeChain_andNothingElseMoves`
      (cases "8.14", "8.14-keepass-import", "8.14-lethenon-wallet" and "7.3": sign in through the
      dialog, change title and password of one entry, save, lock, unlock, close, reopen; a SHA-256
      per entry over all fields, the times, attachments, properties, which of them are protected,
      and the history, after the unlock and after the reopen); opening and migrating
      other fixture vaults: `VaultsOfEightWithAKeyFileSignInUiTest#aVaultOfEight_withAKeyFile_signsIn_andIsSavedInThisVersionsFormat`
      and `LegacyDatabaseMigrationUiTest#anOldDatabaseOpensAndMigratesWhenItIsSaved`; in the
      installed candidate on the database the previous release wrote by
      `ReleaseSmokeUpgradeTest#aChangeSurvivesSaveLockUnlockAndAReopen` (scenario S7: title and
      password of one entry changed, File > Save, File > Lock workspace and the unlock, then
      the application ended and a new process signed in; the reader's dump of every folder and
      entry after the unlock and after the reopen equals the dump before with that one entry's
      line replaced), against the latest published release and the one before it in `e2e.yml`;
      against the release candidate by `release-smoke.yml` on its draft, before the tag; the
      chain on a real vault manual only
