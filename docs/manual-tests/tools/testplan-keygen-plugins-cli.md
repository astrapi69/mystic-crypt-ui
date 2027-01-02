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
- [ ] TC-0101 While doing so: **nothing in the window moves or shrinks, and nothing is cut off**. -
      automated by
      `KeygenLayoutStaysPutUiTest#nothingInTheWindowMovesWhileItIsBeingTriedOut` (x, y and height
      of the four text panes, widths, and in every state no text without the room it needs, no
      component outside the one that holds it and no two on top of each other, after picking every
      algorithm and key size and after generating with every algorithm and with RSA 1024 and 2048),
      `KeygenEveryAlgorithmUiTest#everyAlgorithmTheBoxOffersGeneratesARealKeyPair` (left edges
      after each generation); the painted picture, fonts and colours on the real desktop, is part
      of the maintainer's one look at the window before a release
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
      automated by
      `EveryPluginToolOpensAndClosesUiTest#everyToolOpensAWindowAndClosesIt_inOneSession` (every
      shipped plugin installed, every entry of the Plugins menu clicked in menu order in one
      session, then the four tools only the Lethenon wallet window opens; each opens one window,
      which its close button closes with nothing left behind, the application answers after the
      open and after the close, no tool throws, and the Plugins menu and the open database are
      as before the round). The QR window of the Wi-Fi entry, which opens from an entry of the
      database, by `WifiQrPluginUiTest#theAction_showsTheNetworkAsAQrCode`. What a tool does in its
      window is driven by the plugin's own tests
- [ ] TC-0131 The order of the plugin menu entries is the same after a reinstall. -
      automated by
      `PluginMenuOrderSurvivesPluginToggleUiTest#aSavedPluginsMenuOrder_isTheSameAfterAReinstallAndARestart`
      (the saved order, the plugin zips removed and installed again between two starts, the
      order after the start),
      `PluginMenuOrderTest#withNoAnchorDeclaredPluginsAreShownAlphabetically` (without a saved
      order: alphabetical, whatever order the plugins load in) and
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
      (case "the application's own idle lock, then unlock": the spinner in the settings dialog
      set to 1 minute while the application runs and the dialog closed, the frame's own timer on
      the system clock, about 60 s of real time; and, over a test clock, the case "the
      automatic lock, then unlock")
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
      passphrase, and the earlier `.asc` is still there and still good. - with a key gpg makes at
      run time automated by `ReleaseKeyPluginUiTest#signsAFileThatGpgAccepts` (the window: the
      home typed in, the file signed, `gpg --verify`, the second Sign answered No),
      `SigningDialogsTest#mayReplace_whenTheUserSaysSo` (Yes),
      `SignFilePanelTest#signing_writesASignatureGpgAccepts` and
      `SignFilePanelTest#failing_isShownAndTheButtonComesBack` (the result line, `Not signed` with
      its Details), `SigningKeysTest#label_startsWithTheFingerprint` (the line of the key),
      `FileSigningTest#sign_saysWhyAWrongPassphraseSignsNothing` and
      `FileSigningTest#sign_leavesAnEarlierSignatureWhenItSignsNothing` (the wrong passphrase).
      Manual only: the installed application, a real key, the comparison with the list of gpg, a
      wrong passphrase typed into the window, and the process list
- [ ] TC-0190 Plugins > Release Key > New signing subkey... in the installed application, with an
      offline medium and a key made for this case, never the real release key (#642): make a key
      with `gpg --homedir <new directory> --quick-gen-key`, export its secret part to a stick with
      `--armor --export-secret-keys`, choose that directory as GnuPG home and the file on the stick
      as the file of the primary key, press Make the Subkey and type the passphrase. Expected: New
      file proposes `release-key-signing-secret.asc` on the stick; the result line reads `The new
      signing subkey is in` with that file; Details name its fingerprint and the day it expires, in
      two years; `gpg --homedir <the directory> --import` takes the file, and
      `--list-secret-keys --with-subkey-fingerprint` lists the new subkey with that day; while the
      line reads `Making the subkey`, `ps -ef | grep add-subkey` shows the process and no passphrase.
      Then press Make the Subkey again: `No subkey was made`, Details say that the file is there
      already, and no passphrase is asked for. - the window with a medium gpg wrote at run time is
      automated by `ReleaseKeyPluginUiTest#makesASigningSubkeyThatGpgSignsWith` (the proposal, the
      subkey, the import, a signature by it), `NewSubkeyPanelTest` (the choice of the key, the
      proposal, what is refused before the passphrase), `SubkeyMakingTest` (every refusal, the
      report) and `MakingASigningSubkeyTest` (the file, the expiry, a wrong passphrase, a file that
      is there). Manual only: the installed application, a real removable medium and the process
      list
- [ ] TC-0191 Plugins > Release Key > Copy secret keys... in the installed application, with two
      removable media and a key made for this case, never the real release key (#642): make a key
      with a signing subkey (`gpg --homedir <new directory> --quick-gen-key`, then
      `--quick-add-key <fingerprint> ed25519 sign`), export its secret part with
      `--armor --export-secret-keys`, choose that file and press Read, name a new file on each
      medium, press Copy the Keys and type the passphrase once. Expected: both rows are ticked; the
      result line reads `Copied into` with both files; Details say that both keys signed a probe and
      that gpg took the copy with the secret part of 2 keys; `cmp` of the two files prints nothing;
      while the line reads `Copying the keys`, `ps -ef | grep copy-secret` shows the process and no
      passphrase; afterwards `ls -d /tmp/release-key-*` finds nothing and no `gpg-agent` of the trial
      is left (`ps -ef | grep release-key-trial`). Then choose Build server: only the subkey stays
      ticked and the new file is `~/release-key-ci/ci-subkey.asc`; press Copy the Keys and type the
      passphrase of the key for the copy as well: the dialog comes back and asks for one of its own;
      with one, the copy is written. Then choose This computer: every subkey is ticked, the primary
      key is not, and the new file is `~/release-key-step9/daily-subkeys.asc`; press Copy the Keys:
      the tick for the same passphrase is there and not set; the last line of Details says to import
      the file and delete it. Delete `~/release-key-ci` and `~/release-key-step9` afterwards. Last,
      give the subkey a later expiry in that directory
      (`gpg --homedir <the directory> --quick-set-expire <fingerprint> 3y <fingerprint of the subkey>`),
      name the directory as the GnuPG home in the settings of the plugin and read the exported file
      again: the row of the subkey shows the new day, though the file does not name it, and a copy
      names it too (`gpg --show-keys <the copy>`). - with keys gpg makes at run time automated by
      `ReleaseKeyPluginUiTest#copiesTheKeyOntoTwoMediaThatGpgTakes`,
      `ReleaseKeyPluginUiTest#copiesTheSubkeyAloneForABuildServer`,
      `ReleaseKeyPluginUiTest#copiesTheSubkeysForThisComputer` (the three copies, their import, a
      signature by the subkey) and
      `ReleaseKeyPluginUiTest#copiesWhatTheGnuPgHomeSaysOfTheKeysSince` (the new day),
      `SecretKeysInFileTest` (what a file and a home say together), `KeyCopyPanelTest` (the ticks, the proposed file, what is refused
      before the passphrase), `CopyDialogsTest` (the dialog that comes back), `KeyCopyingTest` (every
      refusal, both media, the report), `CopyTrialTest` (what fails a copy, and that its keyring is
      deleted) and `CopyingSecretKeysTest` (a wrong passphrase, a file that is there). Manual only:
      the installed application, two real removable media and the process list
- [ ] TC-0192 Plugins > Release Key > Revoke a subkey... in the installed application, with a
      key made for this case, never the real release key (#642): make a key with two signing subkeys
      (`gpg --homedir <new directory> --quick-gen-key`, then twice
      `--quick-add-key <fingerprint> ed25519 sign`), export its secret part with
      `--armor --export-secret-keys`, name that directory as the GnuPG home and press Read, choose the
      exported file, leave What happened as it is, and choose the first of the two subkeys. Expected: What happened
      reads `It was replaced: what it signed before still counts`; before the choice no subkey is chosen and the line below reads `2 subkey(s) that sign and are not revoked`; Revoke the Subkey
      opens a dialog that names the subkey and says that the revocation cannot be taken back once it is
      published; with the passphrase the result line reads `The public key with the revocation is in`
      with the new file; while the line reads `Revoking the subkey`, `ps -ef | grep revoke-subkey` shows
      the process and no passphrase; `gpg --homedir <the directory> --list-keys` shows the subkey
      unchanged until the file is imported and `revoked` afterwards. Then press Read and revoke the
      second one into another new file: the dialog now says that no other subkey can sign. Cancel it,
      and the line reads `No subkey was revoked`. - with keys gpg makes at run time automated by
      `ReleaseKeyPluginUiTest#revokesAReplacedSubkeyAndGpgReadsTheRevocation` (the window, the new file,
      what gpg says after the import), `RevokeSubkeyPanelTest` (nothing chosen, the proposed file, what
      is refused before the passphrase), `RevocationDialogsTest` (what the dialog says), `SigningSubkeysTest`
      (which subkeys are offered), `SubkeyRevokingTest` (every refusal, the report) and
      `RevokingASubkeyTest` (a wrong passphrase, a file that is there). Manual only: the installed
      application and the process list
- [ ] TC-0193 Plugins > Release Key > Publish the public key... in the installed application, with the
      release key of your own GnuPG home and the two key servers the settings name by default (#642).
      Only its fingerprint goes out in this case, and nothing is published. Press Compare with the Key
      Servers. Expected: the line reads `Asking the key servers, this can take a minute` and then says
      whether both hand out the key as it is here; Details name `https://keyserver.ubuntu.com` and
      `https://keys.openpgp.org`, each with what differs, and that agrees with the web page of either
      server for the fingerprint. Then press Publish on the Key Servers: the dialog names the
      fingerprint, both servers and every user ID of the key, and Cancel is the default button. Cancel
      it, and the line reads `Nothing was done`. - against key servers of the test's own automated by
      `ReleaseKeyPluginUiTest#publishesThePublicKeyAndSaysWhatTheServersHandOut` (the window, the file,
      the question, both uploads, gpg takes the published key, a subkey that is not published yet),
      `PublicKeyPublishingTest` and `PublicKeyComparisonTextTest` (every report), `HkpServerTest`,
      `VksServerTest` and `KeyServerConnectionTest` (what is sent, refusals, a server that is too slow or
      sends too much), `KeyServerAddressTest` (which addresses are taken) and `PublishingDialogsTest`
      (what the dialog says). Manual only: the installed application and the two real servers. No test and
      no manual case uploads a throwaway key to a real server, which would keep it for good
- [ ] TC-0194 Plugins > Release Key > Make a revocation certificate... in the installed application, with a
      key made for this case, never the real release key (#642): make a key
      (`gpg --homedir <new directory> --quick-gen-key`), export its secret part with
      `--armor --export-secret-keys` into another new directory, name the first directory as the GnuPG home
      and press Read, and choose the exported file. Expected: the new file stays blank, and Make the
      Certificate asks for it before it asks for a passphrase; ... beside it proposes
      `release-key-revoke.asc`. Save it beside the exported key and make it: the dialog names the
      fingerprint and says that this does not revoke the key, and with the passphrase the result line
      reads `The revocation certificate is in` with the new file, while Details say to move it to another
      place. While the line reads `Making the certificate, this takes a few seconds`,
      `ps -ef | grep revocation-certificate` shows the process and no passphrase. Open the file in a text
      editor: it names the fingerprint, says what it is for, and a colon stands in front of
      `-----BEGIN PGP PUBLIC KEY BLOCK-----`. `gpg --homedir <the directory> --list-keys` shows the key
      unchanged; after the colon is removed and the file imported it shows the key as `revoked`. Then make a
      second one into a third directory: Details now say to keep it apart from the key. - with keys gpg makes
      at run time automated by `ReleaseKeyPluginUiTest#makesARevocationCertificateGpgRevokesTheKeyWith` (the
      window, the new file, the untouched home and medium, what gpg says after the import),
      `RevocationCertificatePanelTest` (nothing proposed, what is refused before the passphrase),
      `RevocationCertificateDialogsTest` (what the dialog says), `RevocationCertificateMakingTest` (every
      refusal, both reports) and `MakingARevocationCertificateTest` (a wrong passphrase, a file that is
      there). Manual only: the installed application and the process list
- [ ] TC-0197 The warning before a key expires, in the installed application, with a key made for this
      case, never the real release key (#642): make a key with a subkey of 30 days
      (`gpg --homedir <new directory> --quick-gen-key`, then
      `--quick-add-key <fingerprint> ed25519 sign 30d`), enter the directory as `gnupg.home` and the
      fingerprint as `release.key` under File > Settings..., Plugin settings, Release Key, close the
      database and open it again. Expected: a strip at the lower edge of the main window names the
      subkey and its last day, the whole line readable, and the cursor stays where it was; Show the
      Steps opens Release Key Steps, which names the subkey too; File > Lock workspace takes the strip
      away and unlocking brings it back; Dismiss takes it away, and it stays away after the next lock and
      unlock. Blank `release.key` afterwards: after opening the database again no strip comes. - with keys
      gpg makes at run time automated by `ReleaseKeyPluginUiTest#saysThatTheReleaseKeyIsAboutToExpire` (the
      line, the lock, the button, the dismissal), `ExpiryWarningTest` (the days before and after,
      several keys, a revoked key, which window the button opens), `ReleaseKeyNoticeContributionTest`
      (what the settings turn off, a subkey that is revoked afterwards),
      `PluginNoticesTest` (a dismissed notice stays away, a plugin that fails is left out) and
      `NoticeStripTest`. Manual only: the installed application and the look of the strip

- [ ] TC-0195 Plugins > Release Key > Import a file into GnuPG... in the installed application, with keys made for
      this case, never the real release key (#642): make a key with a subkey that signs
      (`gpg --homedir <new directory> --quick-gen-key`, then `--quick-add-key`), export its secret part with
      `--armor --export-secret-keys`, and make a second, empty directory with the rights 700. Name the second
      directory as the GnuPG home and the exported file, and press Import.... Expected: the dialog names the
      user ID and both keys, each `new, with its secret part`, and warns that the file holds the secret part of
      the primary key; Enter closes it and the line reads `Nothing was imported`, and the second directory is
      still empty. Press Import... again and choose Import the File: the line reads `gpg took the file into` with
      the directory, and `gpg --homedir <the second directory> --list-secret-keys` shows both keys. Import the
      same file once more: Details say that no key changed. Then import the certificate from
      `openpgp-revocs.d` of the first directory: it is refused without a question, and
      `gpg --homedir <the second directory> --list-keys` does not show the key as revoked. - with keys gpg makes
      at run time automated by `ReleaseKeyPluginUiTest#letsGpgTakeAFileOnceTheUserReadWhatItHolds` (the window,
      the dialog and its warning, the untouched home after Cancel, what gpg lists after the import),
      `GnuPgImportingTest` (a subkey alone, a revoked subkey and primary key, a second import, a revocation
      certificate, no gpg, a home gpg cannot write), `ImportDialogsTest` (what the dialog says, Enter) and
      `GnuPgImportPanelTest`. Manual only: the installed application on the real desktop
- [ ] TC-0201 Plugins > Release Key > Extend the expiry of a subkey... in the installed application, with a key made
      for this case, never the real release key (#642): make a key with a signing subkey that expires in a month
      (`gpg --homedir <new directory> --quick-gen-key`, then `--quick-add-key <fingerprint> ed25519 sign 1m`), export
      its secret part with `--armor --export-secret-keys`, name that directory as the GnuPG home and press Read, and
      choose the exported file. Expected: the subkey is chosen already, with the day it expires now; New expiry names
      the day in two years; Extend the Expiry opens a dialog that names the subkey and both days; with the passphrase
      the result line reads `The public key with the new expiry is in` with the new file; while the line reads
      `Extending the expiry`, `ps -ef | grep extend-subkey` shows the process and no passphrase;
      `gpg --homedir <the directory> --list-keys` names the old day until the file is imported and the new one
      afterwards. Then press Read and Extend the Expiry again, without changing the day: the line reads `No expiry was
      extended`, Details say that the subkey expires on that day already, and no passphrase is asked for. - with keys
      gpg makes at run time automated by `ReleaseKeyPluginUiTest#extendsTheExpiryOfASubkeyAndGpgReadsTheNewDay` (the
      window, the new file, what gpg says after the import), `ExtendSubkeyPanelTest` (what is chosen, the proposed
      file, what is refused before the passphrase), `ExtensionDialogsTest` (what the dialog says),
      `ExtendableSubkeysTest` (which subkeys are offered), `SubkeyExtendingTest` (every refusal, the report) and
      `ExtendingASubkeyTest` (a wrong passphrase, a file that is there). Manual only: the installed application and
      the process list
- [ ] TC-0199 Plugins > Release Key > The steps in their order... in the installed application, with a key made for
      this case, never the real release key (#642): name the directory of the key of TC-0198 as the GnuPG home in the
      settings of the plugin and open the window. Expected: it names the key and its subkey that signs with the day it
      expires; the table lists five steps, the first one is chosen, and Details say why it is taken; with `A new
      signing subkey, the first one or in place of another` it lists ten. Then take the five steps for a later expiry
      one after the other, each with Open the Window, and publish on no real key server: compare only, or leave that
      step out. Expected: each button opens the window the table names, and after the import Read Again names the new
      day. - with a key gpg makes at run time automated by
      `ReleaseKeyPluginUiTest#leadsThroughTheStepsAndOpensTheWindowOfOne` (the key, both lists, one window opened),
      `KeyStepsPanelTest` (every step of both lists opens its window), `KeyOccasionTest` (the order) and
      `ReleaseKeySituationTest` (what is said of the key). Manual only: the whole way in the installed application
- [ ] TC-0200 Plugins > Release Key > The steps in their order..., with `Somebody else has the signing subkey or may
      have it`, in the installed application, with the key of TC-0192 and never the real release key (#642): sign a
      file with its first subkey, which TC-0192 revoked, by a signature made before that revocation
      (`gpg --homedir <the directory> --local-user <fingerprint of the subkey>! --armor --detach-sign <file>`), and
      check it with Plugins > Verify OpenPGP Signature against the exported public key: it is valid. Then open the
      window of the first step. Expected: What happened reads `Somebody else has it or may have it: nothing it ever
      signed counts any more`, and the revoked subkey is offered again, with `revoked` and the day in its line; the
      dialog says that nothing it ever signed counts any more, the releases among them; with the passphrase the
      result line names the new file, and Details say to import and publish it now. Import the file with the second
      step: the dialog says `nothing it signed counts any more` of that subkey, Key Status shows the same after Read,
      and the signature is not valid any more against the public key in the new file. - with keys gpg makes at run
      time automated by
      `ReleaseKeyPluginUiTest#revokesASubkeySomebodyElseMayHaveAndNothingItSignedCounts` (the window, the reason gpg
      reads, the signature from before), `ReleaseKeyPluginUiTest#leadsThroughTheStepsAndOpensTheWindowOfOne` (the step
      opens the window with that reason), `SigningSubkeysTest` (a replaced subkey is offered again),
      `RevocationDialogsTest` (what the dialog says), `GnuPgImportingTest` and `KeyRowsTest` (what the import and the
      state say), `KeyOccasionTest` (the order) and `RevokingASubkeyTest` (both reasons through the process that revokes). Manual only: the
      whole way in the installed application

## TS-0016 The command line

- [ ] TC-0160 `--cli` answers with the library's root command help, no stack trace. -
      automated by
      `CommandLineStandardErrorTest#withoutACommand_theCommandLineAnswersWithTheHelpOfTheRootCommand`
      (`--cli` with nothing after it, in a JVM of its own, without plugins and with the shipped
      ones: the help the `help` command prints, exit code 0, nothing on standard error)
- [ ] TC-0161 One hash and one checksum command against a real file; verify the checksum
      against `sha256sum`. - automated by
      `CommandLineHashAndChecksumTest#theChecksumOfAFile_isTheOneTheCoreutilsProgramComputes`
      (`sha256sum --check` and `sha512sum --check` accept the printed checksum of a file and
      refuse it once the file changed) and
      `CommandLineHashAndChecksumTest#theHashOfAPassword_matchesThatPasswordAndNoOther_inARunOfItsOwn`
      (the printed hash handed to `verify` in a second run), every run a JVM of its own started
      with `--cli`
