# Test plan: Key generator, plugins and the command line - PRIO 3

- **PRIO**: 3
- **Suites**: TS-0010, TS-0013, TS-0016
- **Issues**: #1006, #1050, #1257
- **Release smoke**: none

Part of the manual test plan: the rules for numbers, coverage and reporting, and the
prerequisite before every round, are in [the overview](../testplan-mystic-crypt-ui.md).

---

## TS-0010 Key generator, trying everything out

The window is built for trying out, so that is how it is tested.

- [ ] TC-0100 Generate once with every algorithm in the box. Both text areas fill, no empty
      display, no silent error. - automated by
      `KeygenEveryAlgorithmUiTest#everyAlgorithmTheBoxOffersGeneratesARealKeyPair` (walks the
      items of the box, checks the selection took, reads both keys back with the library
      readers and checks the algorithm the key names), `KeygenPqcPluginUiTest#generatesAPostQuantumKeyPairThroughTheAlgorithmDropdown`,
      `KeygenCurveUiTest#generatesAnEcKeyOnTheChosenCurveThroughTheUi`
- [ ] TC-0101 While doing so: **nothing in the window moves or shrinks**. - automated by
      `KeygenLayoutStaysPutUiTest#nothingInTheWindowMovesWhileItIsBeingTriedOut` (x and y of the
      four text panes, widths, the height of the two key panes, and the two encrypt panes never
      losing height from one state to the next, after picking every algorithm and key size and after
      generating with every algorithm and with RSA 1024 and 2048),
      `KeygenEveryAlgorithmUiTest#everyAlgorithmTheBoxOffersGeneratesARealKeyPair` (left edges
      after each generation); whether it LOOKS right manual only. Measured: the two encrypt panes
      grow from 148 to 168 pixels at the first generation, which is not a shrink
- [ ] TC-0102 Encrypt and decrypt again with RSA. - automated by
      `KeygenPluginUiTest#keyGenerationGeneratesAndRoundTripsEncryptionThroughTheUi` (RSA,
      through the running application); EC (ECIES) only at panel level,
      `KeyGenerationButtonsTest#anEcKeyPairDrivesTheDemo`
- [ ] TC-0103 With an algorithm that cannot encrypt (X25519, X448, ML-KEM-768, ML-DSA-65; RSA and
      EC can): the two buttons are not pressable and the tooltip says why. - automated by
      `KeygenEncryptUnavailableUiTest#encryptAndDecryptAreOutOfReachAndSayWhyForAnAlgorithmThatCannotEncrypt`
      (X25519, X448, ML-KEM-768, ML-DSA-65 alternating with RSA and EC, a new key on screen each
      time, both buttons, text in both areas, tooltip and reason label)
- [ ] TC-0104 Save private key, public key, certificate - each time type a name **without an
      extension** and check the file gets the fitting one. - automated by
      `KeygenSavesRealArtifactsUiTest#everyFileTheWindowSavesIsARealArtifact` (private key, key
      with a password, certificate), `KeygenSavePublicKeyUiTest#savesTheGeneratedPublicKeyToAFileThroughTheUi`
      (public key)
- [ ] TC-0105 Set the format to DER and do the same again: extension `.der`, binary
      content. - automated by
      `KeygenSavesRealArtifactsUiTest#everyFileTheWindowSavesIsARealArtifact` (private key and
      public key and certificate as DER, read back with `CertificateFactory`),
      `SaveFormatTest#aPrivateKeySavedAsPemIsTextAsDerItIsNot`,
      `SaveFormatTest#aPublicKeySavedAsPemIsTextAsDerItIsNot`,
      `SaveFormatTest#aCertificateSavedAsPemIsTextAsDerItIsBinary`. The key saved with a password
      is always DER, the one decided exception (#1050)
- [ ] TC-0106 Save the private key with a password and open the file again with that
      password (for example `openssl pkcs8 -inform DER`). - automated by
      `KeygenSavesRealArtifactsUiTest#everyFileTheWindowSavesIsARealArtifact` (the library's
      reader), `ProtectedKeyOpensElsewhereTest#theJdkAloneDecryptsTheFileWithThePasswordAndGetsTheGeneratedKey`
      (the JDK alone), `ProtectedKeyOpensElsewhereTest#opensslPkcs8OpensTheFileAndPrintsTheGeneratedKey`
      (`openssl pkcs8 -inform DER`, password on standard input, the printed key compared with the
      generated one; fails on CI when openssl is missing, skips locally); only a program other than these stays manual

## TS-0013 Plugins

The canonical inventory is the `plugins:` target in the Makefile.

- [ ] TC-0130 Open and close every tool window once without the application freezing. -
      opening is automated for one tool of each plugin, each in a session of its own, by
      `PluginLoadingUiTest#internalPluginsLoadFromZipAndContributeTheirMenuItems` (the entries
      exist), `ObfuscationPluginUiTest#simpleObfuscationObfuscatesAndDisentanglesThroughTheUi`,
      `ChecksumPluginUiTest#verifyChecksumComputesTheFileChecksumThroughTheUi`,
      `ConversionPluginUiTest#convertDerToPemWritesTheKeyAsPemThroughTheWizard`,
      `ConsolePluginUiTest#consoleCapturesStandardOutputThroughTheUi`,
      `KeygenPluginUiTest#keyGenerationGeneratesAndRoundTripsEncryptionThroughTheUi`,
      `CertificateWizardUiTest#certificateWizardOpensAndClosesWithoutKillingTheApp`,
      `PasswordHashPluginUiTest#hashesAndVerifiesAPasswordThroughTheUi`,
      `KemDemoPluginUiTest#runsAKeyEncapsulationExchangeThroughTheUi`,
      `KeyExchangeUiTest#carriesAMessageBetweenTheTwoSidesThroughTheUi`,
      `PqcSignaturePluginUiTest#signsAndVerifiesAndRejectsATamperedMessageThroughTheUi`,
      `KeyStorePluginUiTest#managesAKeyStoreThroughTheUi`,
      `FileCryptTextUiTest#encryptsAndDecryptsATextThroughTheUi`,
      `SecretSharingUiTest#splitsASecretAndRebuildsItFromEnoughSharesThroughTheUi`,
      `LethenonPluginUiTest#thePlugin_verifiesAChainFile` and
      `ReleaseKeyPluginUiTest#showsTheStateOfAKeyThatGpgWrote`; a close with a check after it is
      driven for the certificate wizard
      (`CertificateWizardUiTest#certificateWizardOpensAndClosesWithoutKillingTheApp`, a dispose by
      the test), the conversion wizard's Finish
      (`ConversionPluginUiTest#convertDerToPemWritesTheKeyAsPemThroughTheWizard`) and the
      lethenon window (`LethenonPluginUiTest#thePlugin_remembersTheChainAndTheWalletThatWorked`),
      the console
      (`ASecondConsoleBringsTheOpenOneToFrontUiTest#aSecondConsoleClick_leavesOneConsoleOpen`,
      `doDefaultCloseAction`, then `System.out` is the stream from before) and the key store
      wizard's Finish
      (`CreateKeyStoreWizardUiTest#finishWithoutAKeyPairCreatesAnEmptyReadableStore`, the wizard
      is no longer showing);
      the checksum and obfuscation windows are only closed as cleanup
      (`ApplicationSteps#closeInternalFrame` in `ChecksumFileWritingUiTest`,
      `ObfuscationRefusesWithoutAKeyUiTest` and `ObfuscationImportRefusesAForeignTypeUiTest`),
      with nothing checked after; the closing of the other tools and the whole round over every
      tool in one session manual only (the tools open in different ways, as dialogs, internal
      frames or a docked console, and no test walks them as one round; a first generic attempt
      found no common signal to wait for)
- [ ] TC-0131 The order of the plugin menu entries is the same after a reinstall. -
      automated by
      `PluginMenuOrderSurvivesPluginToggleUiTest#aSavedPluginsMenuOrder_isTheSameAfterAReinstallAndARestart`
      (the saved order, the plugin zips removed and installed again between two starts, the
      order after the start) and
      `PluginMenuOrderSurvivesPluginToggleUiTest#aSavedPluginsMenuOrderSurvivesDisablingAndReenablingAPlugin`
      (disable and enable twice in one session)
- [ ] TC-0132 Disable a plugin in the settings, restart: its menu item is gone. Enable it
      again: it is back. - automated by
      `SettingsEnablePluginUiTest#aDisabledPlugin_isGoneFromTheMenuAfterARestart_andBackOnceEnabled`
      (disable, the entries gone at once and after the restart, enable, back after the next
      restart) and `SettingsEnablePluginUiTest#aPluginCanBeDisabledThenEnabledAgain` (the state
      column of the plugins table)
- [ ] TC-0133 Set "Lock after idle minutes" to 1, wait until the workspace locks, unlock:
      every plugin entry is offered again, and a plugin tool opens from its entry (#1006). -
      automated by `EverySignInOffersThePluginEntriesUiTest#everyWayBackOffersThePluginEntriesAgain`
      (case "the application's own idle lock, then unlock": the setting changed to 1 minute
      while the application runs, the frame's own timer on the system clock, about 60 s of real
      time; and, over a test clock, the case "the automatic lock, then unlock"); the spinner of
      the setting in the settings dialog manual only: the test saves the value into the running
      application's settings file, as the dialog does
- [ ] TC-0134 With a database open, open a second one with File > Open Database...: every
      plugin entry is offered again, and a plugin tool opens from its entry (#1006). -
      automated by `EverySignInOffersThePluginEntriesUiTest#everyWayBackOffersThePluginEntriesAgain`
      (case "open a second database while one is open", through the File menu item)
- [ ] TC-0135 File > Close Database, then File > Open Database...: every plugin entry is
      offered again, and a plugin tool opens from its entry (#1006). - automated by
      `EverySignInOffersThePluginEntriesUiTest#everyWayBackOffersThePluginEntriesAgain`
      (case "close the database, then open it again", through the File menu items Close
      Database and Open Database...)
- [ ] TC-0136 Cancel the sign-in at the start, then File > Open Database...: every plugin
      entry is offered, and a plugin tool opens from its entry (#1006). - automated by
      `EverySignInOffersThePluginEntriesUiTest#aSignInAfterACancelledStartOffersThePluginEntries`
      (the sign-in cancelled in its dialog, then the File menu item Open Database...)
- [ ] TC-0184 Plugins > Checksum > Verify OpenPGP Signature against a real release (#1257):
      download the installer of 8.18 and its `.asc` from the GitHub release, and the release key
      from keys.openpgp.org (`gpg --export --armor 5B2FA6B11E298BC09287F423D8C403518C49CA75`
      after the `--recv-keys` of SECURITY.md); choose the installer and the key, leave
      Signature empty, type the fingerprint SECURITY.md publishes. Expected: Signature names the
      `.asc` beside the installer, the result line reads `the signature is valid and made by the
      key with the expected fingerprint`, Signer names the primary key `5B2F A6B1 1E29 8BC0 9287
      F423 D8C4 0351 8C49 CA75` and the signing subkey `6D67 F844 2A6F CC96 BD7C 1B5E 9FCF 7C97
      10E2 BD8D`. Then choose the `.sha256` file as the file: `the signature is NOT valid`. -
      the same flow with a key made at run time is automated by
      `SignatureCheckUiTest#aSignedReleaseChecksOutAndAChangedOneDoesNot`, and the published
      installer named by `signedRelease` in `gradle.properties` by
      `PublishedReleaseSignatureUiTest#aPublishedInstallerChecksOutAgainstTheReleaseKey`, with the release
      key this repository embeds and the fingerprint read from SECURITY.md; fetching the key from
      keys.openpgp.org with gpg is manual only
- [ ] TC-0187 Plugins > Release Key > Sign a file... in the installed application, with a real key
      (#1447): choose any file, leave GnuPG home as it opens, choose the signing subkey, press
      Sign and type the passphrase. Expected: Signing key names the subkey's fingerprint and
      expiry as `gpg --list-secret-keys --with-subkey-fingerprint` does; the result line reads
      `Signed, and the signature is valid:` with the `.asc` beside the file; `gpg --verify` of the
      `.asc` and the file prints `Good signature`; while the line reads `Signing, this takes a few
      seconds`, `ps -ef | grep sign-openpgp` shows the process and no passphrase. Then press Sign
      again, answer Yes and type a wrong passphrase: `Not signed`, Details name the
      passphrase, and the earlier `.asc` is still there and still good. - the same flow with a key
      gpg makes at run time is automated by `ReleaseKeyPluginUiTest#signsAFileThatGpgAccepts`, the
      wrong passphrase by `FileSigningTest#sign_saysWhyAWrongPassphraseSignsNothing` and
      `FileSigningTest#sign_leavesAnEarlierSignatureWhenItSignsNothing`; the installed
      application, a real key and the process list manual only

## TS-0016 The command line

- [ ] TC-0160 `--cli` answers with the library's root command help, no stack trace. -
      automated by `MysticCryptUiCliTest`
- [ ] TC-0161 One hash and one checksum command against a real file; verify the checksum
      against `sha256sum`. - manual only (another program checks the output)
