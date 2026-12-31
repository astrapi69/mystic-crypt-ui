# Test plan: The lethenon wallet - PRIO 2

- **PRIO**: 2
- **Suites**: TS-0008
- **Issues**: #802, #804, #818, #821, #827, #831
- **Release smoke**: none

Part of the manual test plan: the rules for numbers, coverage and reporting, and the
prerequisite before every round, are in [the overview](../testplan-mystic-crypt-ui.md).

---

## TS-0008 The lethenon wallet (real chain where named)

- [ ] TC-0080 Create a wallet: step 1 says where the wallet is and that the vault has to be
      saved (#818). - automated by
      `LethenonBackupPanelBindingTest#afterCreate_stepOneSaysWhereTheWalletIs` (the text, at
      panel level in the plugin) and `LethenonWalletUiTest#aCreatedWallet_isAnEntryOfTheVault`
      (the create flow through the running app: the text of step 1, the entry and the dirty
      vault)
- [ ] TC-0081 Restore: the 24 words go into 24 numbered fields; a phrase pasted into any
      field fills all 24, numbers of a backup sheet (`1.`, `1)`, `01`, `1:`) read away
      (#804, #802). - automated by
      `WordGridTest#theFields_areNumberedInTheOrderOfTheBackupSheet` (24 numbered fields),
      `WordGridTest#aPastedPhrase_fillsAllTwentyFourFields` (the cases "pasted into field 1",
      "pasted into field 13" and "pasted into field 24", all 24 fields checked),
      `WordGridTest#aNumberedPaste_fillsTheFieldsWithTheWordsAlone` (the cases "numbered with a
      dot, as the backup sheet shows them", "numbered with a bracket", "numbered bare and
      zero-padded", "numbered with a colon", pasted into field 1, all 24 fields checked),
      `WalletInputTest#aNumberedPhrase_isAccepted` (the same four cases at parser level) and
      `LethenonWalletUiTest#aPhrasePastedWithNumbers_restoresTheWallet` (format `1.` pasted into
      field 13 through the running app, all 24 fields checked)
- [ ] TC-0082 After the paste the words are off the clipboard: paste into another program
      gives nothing (#804). Something copied afterwards stays. - automated by
      `WordGridClipboardTest#aPhrasePastedFromTheClipboard_isGoneFromIt`,
      `WordGridClipboardTest#aWordPastedFromTheClipboard_isGoneFromIt` (plugin),
      `LethenonWalletUiTest#aPhrasePastedWithNumbers_restoresTheWallet` (through the running
      app: another program, a process of its own on the same display, gets the words from the
      clipboard before the paste and nothing after it),
      `WordGridClipboardTest#aPasteNotFromTheClipboard_leavesTheClipboardAlone` and
      `ClipboardSecretTest#clearIfStillThere_leavesTheClipboard_whenItHoldsSomethingElse`
      (something else on the clipboard stays); an address copied after the paste is on the
      clipboard in `LethenonWalletUiTest#aPhrasePastedWithNumbers_restoresTheWallet` too. Manual
      only: a desktop with a clipboard manager, which keeps a history of its own, and Wayland
- [ ] TC-0083 Backup check with one wrong word: "One is wrong or two are swapped", the date
      of the last successful check stays (#804). - automated by
      `LethenonBackupPanelBindingTest#aCheckThatDoesNotMatch_saysWhatToLookFor` (the cases "en" and "de":
      the whole sentence; the words of another wallet),
      `LethenonBackupPanelBindingTest#aCheckWithOneWrongWord_keepsTheDateOfTheLastSuccessfulOne`
      (one wrong word of the own wallet after a successful check, the sentence and the unchanged
      date; the words set in the panel's model),
      `LethenonWalletUiTest#aBackupCheckWithOneWrongWord_saysSo_andKeepsTheDayOfTheLastSuccess`
      (the case as written, in the window: "Check my backup", the 24 fields, "Check", the sentence
      and the unchanged day, then the right words, which record today),
      `BackupAssistantTest#aSuccessfulCheckRecordsItsDateAndAFailedOneChangesNothing` (one wrong
      word, the date of the last success stays; at backup level, no panel) and
      `LethenonVaultBackupTest#aCheck_recordsItsDayOnlyWhenItMatches` (vault level: another
      wallet's words record nothing, the right ones record the day)
- [ ] TC-0084 Words kept in the vault are removed from the overview after a confirmation
      (#821). - automated by
      `LethenonWalletUiTest#wordsStoredInTheBackup_areRemovedFromTheOverview` (through the
      running app) and `RemoveWordsTest#cancelling_keepsTheWords` (Cancel, plugin)
- [ ] TC-0085 Overview without a chain: "No chain yet" with "Fetch the chain" and the node
      of the settings (#827). With a chain: it says when it was last synced and how old the
      last block is (#831). - automated by
      `FetchTheChainTest#withoutAChain_theOverviewShowsTheEmptyStateOfDraft06` and
      `FetchTheChainTest#theEmptyState_namesTheNodeOfTheSettings` (plugin),
      `LethenonWalletUiTest#aCreatedWallet_isAnEntryOfTheVault` (through the running app: the label
      "No chain yet", the button "Fetch the chain", the line with the node of the settings) and
      `LethenonWalletUiTest#afterASync_theOverviewSaysHowCurrentItIs_andTakesTheIncomingPaymentOver`
      (synced, age of the last block; a local node); against a real node manual only (a public
      node is an external service)
- [ ] TC-0196 The address book: a recipient saved from the send window is an entry of the vault, the
      next send window offers it by its name, and it gets paid; the KeePass export says how many
      recipients the file names; a recipient whose entry changed or is gone has to be chosen again
      (#1281). - automated by
      `LethenonWalletUiTest#aSavedRecipient_isOfferedAgainAndPaid_andNamedByTheExport` and
      `#aRecipientChangedInTheVault_hasToBeChosenAgain` (through the running app, on a test chain),
      `AddressBookTest` (what is taken, refused and offered, the networks kept apart, the line before
      an export) and `AddressBookInTheSendWindowTest` (the list and the line follow the field, and
      the window follows the vault), plugin
