# Test plan: KeePass with a real file - PRIO 2

- **PRIO**: 2
- **Suites**: TS-0006
- **Issues**: -
- **Release smoke**: none

Part of the manual test plan: the rules for numbers, coverage and reporting, and the
prerequisite before every round, are in [the overview](../testplan-mystic-crypt-ui.md).

---

## TS-0006 KeePass, with a real file

- [ ] TC-0060 Import a real `.kdbx` (password, key file, both). - automated by
      `KeePassImportUiTest#importKeePassDatabaseShowsEntriesInTree` (password),
      `KeePassImportKeyFileUiTest#importKeePassDatabaseProtectedByAKeyFileOnlyShowsEntriesInTree`
      (key file alone) and
      `KeePassImportKeyFileUiTest#importKeePassDatabaseProtectedByAKeyFileShowsEntriesInTree`
      (password and key file); the files are built by the library or are fixtures, so the real
      file of one's own with its real key file: manual only (its secrets belong in no test)
- [ ] TC-0061 Spot check: three entries match what KeePass shows. - automated by
      `KeePassImportMatchesWhatKeePassXcReportsUiTest#everyImportedEntryEqualsWhatKeePassXcReadsFromTheSameFile`
      (a KeePassXC-written file with three entries in three groups, compared with what
      keepassxc-cli reads from it); the look at KeePass's own window with the real file: manual only
- [ ] TC-0062 Export to a new `.kdbx`, open that file in **real KeePass**. - automated by
      `KdbxRoundTripKeepsEveryFieldUiTest#theTextFieldsSurvive`, `#customPropertiesSurviveIncludingTheProtectedOne`,
      `#theAttachmentSurvivesWithItsContent`, `#theGroupStructureIsUnchanged`, `#theHistoryIsCarriedThrough`,
      `#identifiersSurvive`, `#allFourTimestampsAndTheExpiryFlagSurvive`, `#groupTimesSurvive`,
      `#iconIndicesSurvive`, `#theExportedHeaderIsNotTheLibraryPlaceholder` and
      `#theBinaryPoolIsNoLongerWrittenTwice` (the exported file read by KeePassXC through
      keepassxc-cli), `KeePassExportUiTest#exportedKdbxFileIsReadableWithTheChosenPassword` (read back with
      KeePassJava2, this application's own library) and
      `KeePassRoundTripUiTest#exportedDatabaseCanBeReimported` (re-import here); the open in
      KeePass 2.x itself: manual only (a Windows program, not on the runner)
