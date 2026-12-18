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
      (the create flow through the running app, the entry and the dirty vault); the text of step
      1 through the installed plugin manual only, until ccw adds the check to
      `LethenonWalletUiTest#aCreatedWallet_isAnEntryOfTheVault`
- [ ] TC-0081 Restore: the 24 words go into 24 numbered fields; a phrase pasted into any
      field fills all 24, numbers of a backup sheet (`1.`, `1)`, `01`, `1:`) read away
      (#804, #802). - automated by
      `WordGridTest#theFields_areNumberedInTheOrderOfTheBackupSheet` (24 numbered fields),
      `WordGridTest#aPastedPhrase_fillsAllTwentyFourFields` (the cases "pasted into field 1",
      "pasted into field 13" and "pasted into field 24", all 24 fields checked),
      `WordGridTest#aNumberedPaste_fillsTheFieldsWithTheWordsAlone` (format `1.` only, pasted
      into field 1), `WalletInputTest#aNumberedPhrase_isAccepted` (the cases "numbered with a
      dot, as the backup sheet shows them", "numbered with a bracket", "numbered bare and
      zero-padded", "numbered with a colon"; at parser level, not through the grid) and `LethenonWalletUiTest#aPhrasePastedWithNumbers_restoresTheWallet` (format `1.`
      through the running app, checks fields 1 and 24); the formats `1)`, `01`, `1:` pasted
      into the grid manual only, until ccw adds them as cases of
      `WordGridTest#aNumberedPaste_fillsTheFieldsWithTheWordsAlone`; all 24 fields through the
      running app manual only, until ccw extends
      `LethenonWalletUiTest#aPhrasePastedWithNumbers_restoresTheWallet`
- [ ] TC-0082 After the paste the words are off the clipboard: paste into another program
      gives nothing (#804). Something copied afterwards stays. - automated by
      `WordGridClipboardTest#aPhrasePastedFromTheClipboard_isGoneFromIt`,
      `WordGridClipboardTest#aWordPastedFromTheClipboard_isGoneFromIt` (plugin),
      `LethenonWalletUiTest#aPhrasePastedWithNumbers_restoresTheWallet` (the clipboard reads
      empty after the paste, through the running app),
      `WordGridClipboardTest#aPasteNotFromTheClipboard_leavesTheClipboardAlone` and
      `ClipboardClearWatchdogTest#clearNowIfStillHolding_leavesTheClipboard_whenItHoldsSomethingElse`
      (something else on the clipboard stays); the paste into another program manual only
      (no test reads the clipboard as a second program)
- [ ] TC-0083 Backup check with one wrong word: "One is wrong or two are swapped", the date
      of the last successful check stays (#804). - automated by
      `LethenonBackupPanelBindingTest#aCheckThatDoesNotMatch_saysWhatToLookFor` (the cases "en" and "de":
      the whole sentence; the words of another wallet),
      `BackupAssistantTest#aSuccessfulCheckRecordsItsDateAndAFailedOneChangesNothing` (one wrong
      word, the date of the last success stays; at backup level, no panel) and
      `LethenonVaultBackupTest#aCheck_recordsItsDayOnlyWhenItMatches` (vault level: another
      wallet's words record nothing, the right ones record the day); the case as written through
      the panel (one wrong word of the own wallet after a successful check, the sentence and the
      unchanged date) manual only, until ccw adds it to `LethenonBackupPanelBindingTest`
- [ ] TC-0084 Words kept in the vault are removed from the overview after a confirmation
      (#821). - automated by
      `LethenonWalletUiTest#wordsStoredInTheBackup_areRemovedFromTheOverview` (through the
      running app) and `RemoveWordsTest#cancelling_keepsTheWords` (Cancel, plugin)
- [ ] TC-0085 Overview without a chain: "No chain yet" with "Fetch the chain" and the node
      of the settings (#827). With a chain: it says when it was last synced and how old the
      last block is (#831). - automated by
      `FetchTheChainTest#withoutAChain_theOverviewShowsTheEmptyStateOfDraft06` and
      `FetchTheChainTest#theEmptyState_namesTheNodeOfTheSettings` (plugin),
      `LethenonWalletUiTest#aCreatedWallet_isAnEntryOfTheVault` (the label "No chain yet", the
      fetch button shown; the button's text "Fetch the chain" manual only), `LethenonWalletUiTest#afterASync_theOverviewSaysHowCurrentItIs_andTakesTheIncomingPaymentOver`
      (synced, age of the last block; a local node); the node line of the settings through the
      running app manual only, until ccw adds it to
      `LethenonWalletUiTest#aCreatedWallet_isAnEntryOfTheVault`; against a real node manual only
      (a public node is an external service)
