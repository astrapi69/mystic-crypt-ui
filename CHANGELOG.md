## Change log
----------------------

Version 8.20.1
-------------

A patch release of 8.20 with nine fixes and nothing else. **Two of the faults could cost a whole database when it was
saved:** any database on a disk that filled up in the middle of the save, and one with a password and a key file whose
key file had been moved. The releases from 8.2 to 8.20 have both, and an older release is no way out, since up to 8.1.1 a
save wrote straight into the database file. **Update before you save again.** The format of the database and the
libraries are those of 8.20. Built with Temurin 25.0.5.1+2 (`.sdkmanrc`).

FIXED:
- **A save on a disk that fills up in the middle no longer counts as done.** The part that had fitted replaced the
  database, which then did not open any more. Now such a save is refused with the reason, and the previous database
  stays as it is. If it happened to you: from 8.15 on, the previous database lies beside the damaged one as
  `<name>.mcrdb.bak`. Copy that file somewhere else before you do anything more, because the next save overwrote it
  with the damaged database (#1636).
- **A database with a password and a key file is saved with the key file that opened it.** A database keeps the path
  its key file had at the last save, and the next save took the key from there. When the key file had been moved
  since, the changes could not be saved; when another key lay at the old place by then, the database was encrypted
  with that one and no longer opened with its own key file. If it happened to you: sign in with the same password and
  the key file at the old place, and keep that key file, since only it opens the database (#1622).
- **A new database with a key file can be unlocked again.** A database made with "New Database..." and a key file that was
  there already refused that key file at the unlock prompt after the first lock, and changes that were not saved by then
  could not be reached any more. The database file was not affected: after a restart it opens with the same key file.
  8.15 to 8.20 have this; up to 8.14 a database with a key file alone could not be unlocked at all. A save of a database
  with a password and a key file is now also refused, with the reason, when the key file at its path has been replaced
  by one with another key since the database was opened or created. Up to 8.20 such a save wrote the database for the
  other key, and the key file that had opened it no longer did (#1675).
- After a "Save As..." that failed, for example onto a stick without room, the open database went on with the file
  that could not be written: the next "Save" went there again, and an empty file was left there. Now the database
  stays the file it was, and no empty file is left (#1637).
- A save for which the application did not have enough memory, for example with a large attachment, ended without a
  word, and the changes were not in the file. Now a message says so and what helps; the changes stay open and the file
  on the disk stays as it was (#1638).
- **A wallet chosen in the list of the Lethenon overview is the one that pays.** With more than one wallet in the
  database, choosing another one under "Wallet:" changed the overview only. "Send LETH", "Mine a Pun" and the other
  windows went on with the wallet before it, whose name they show and whose password they ask for, and payments found
  for that wallet were shown for the chosen one (#1651).
- **A Lethenon window that was minimised names the wallet it acts with.** "Send LETH", "Mine a Pun", "Sweep One-Time
  Payments", "Show a Balance", "Show the History" and "Run a Node" went on naming the wallet chosen before they were
  minimised, while the action used the one chosen since (#1653).
- Closing the wallet window before the 24 words of a new wallet are confirmed discards that wallet at once, as
  **Cancel** does. It is kept once you have clicked "I have written them down" and entered the three words asked for.
  From 8.14 to 8.20 it stayed in the list and could be used until the vault was next locked or closed, which removed
  it (#1655).
- The search finds a Greek name in capitals that ends in a sigma, and on a Turkish system a name with a capital I, by
  the text as it is written and by its small letters (#1647).

KNOWN ISSUES:
- The order of the nodes can still be lost when the database is saved, as in 8.20: always after **Move up** and **Move
  down**, in a large tree also without them. No node and no entry is lost. The correction needs a new major version of
  the library that holds the tree, so it is not in this patch and comes with 8.21 (#1597).
- **View > Window > Restore** can leave the window maximized on a desktop that maximizes new windows by itself, such
  as GNOME, and the first button of the toolbar is called "New application", though it does the same as **File > New
  Database...**. Both are corrected in 8.21 (#1610, #1611).

Version 8.20
-------------

The release that saves every node the tree shows: **from 8.1.1 to 8.19 a node added after "Duplicate node" could be lost
without a word**, and a database whose duplicated nodes 7.2, 7.3 or 8 left entangled is put in order when it is opened.
The Lethenon plugin uses lethenon 0.10.0, lists the history of a wallet and names a transfer that was dropped (#921);
CHANGED says what to know about the chain file before the update. Built with Temurin 25.0.5.1+2 (`.sdkmanrc`).

ADDED:
- The wallet window of the Lethenon plugin names a transfer of yours that was dropped, one that no longer waits and is
  in no block of your chain: it was not paid, and you can send it again if it should still arrive and you have not done
  so since. Until now it just disappeared from "waits for a block". The wallet's entry in your database keeps the
  transfers that still wait, so one that was dropped while the database was closed is named too, provided you saved the
  database after Send. A transfer in a block leaves the entry, and a dropped one does so with "Understood": your
  database holds no list of your payments. The window also reads the chain file again when you come back to it, so
  after Send or Mine it shows what became of the transfer (#921).
- The wallet window of the Lethenon plugin shows the history of a wallet: "More ... > Show the History" lists what came
  in and what went out, the newest first, with the block, the amount, the fee, the other side and the note, and says
  how many blocks lie on top of it. What waits for a block stands above the blocks. Nothing of it is stored (#921).

CHANGED:
- **The Lethenon plugin uses lethenon 0.10.0, and a chain file it has written to opens in no earlier version.** The
  first transfer, sweep, mined block, sync or start of a node gives the chain file the format of 0.10.0;
  mystic-crypt-ui 8.19 and earlier and lethenon 0.9.0 and earlier then refuse it. Copy the chain file first if you may
  want to go back.
- "Synchronise with a Node" with an empty field "Node (optional)" and no Tor proxy asks for the host and port of a node
  you trust, since the test network has no seed node that is reached without Tor at present. "Fetch the chain" in the
  wallet window says the same.
- The Lethenon wallet shows, copies and encodes its address as lethenon 0.10.0 writes it, `tleth1:...` on the test
  network and `leth1:...` on the main network, with a checksum; the balance, sweep and mine windows and the chain view
  write accounts the same way. **mystic-crypt-ui 8.19 and earlier do not take this form, so whoever pays you has to
  update too**, or you give them the older one, which the wallet's entry in the database keeps. Sending to a recipient
  without a checksum says that a typing mistake in it would not have been noticed.
- Send LETH no longer asks whether the recipient is an account or an address: it reads that from what you paste, and a
  line under the field says which of the two it is, or that it is neither so far. It takes both as lethenon 0.10.0
  writes them and refuses a mistyped one and one of the other network before anything is signed; the older form without
  `tleth1:` or `leth1:` is taken on the test network only.
- **The installer no longer names the directory it was built in** (#920): IzPack records the absolute path of every
  packed file, and the installer left the path of the build directory on the user's machine, in
  `.installationinformation`. The paths are relative to the project now, and `make verify-installer` fails on an
  installer that has an absolute one.
- The notice "Plugins not loaded" names each refused plugin once, and again when its archive changed. It came at every
  start before. Settings > Plugins still lists every refused plugin with its reason, and the check itself is unchanged.

FIXED:
- **A node you add after duplicating a node, saving and opening the database again is now saved.** From 8.1.1 to 8.19
  it got the number of the duplicate, so neither it nor any later change of the tree reached the database, and nothing
  said so. A database in which this happened numbers its next node right in this version; what was shown and never
  saved is not in it.
- **A database with nodes that "Duplicate node" of 7.2, 7.3 or 8 made is put in order when it is opened.** Such a node
  shared its entries, its child nodes and its stored name, the one the edit dialog and an export to KeePass use, with
  the original, and a database in which an original with nodes below it was deleted since could not be opened; the two
  are separate now, and it opens again. The releases up to 8 could also give two nodes one number. The file kept one of
  the two, and the nodes below the other had no place in the tree: such a database could not be opened, or it opened
  without these nodes, and a later save dropped them. It opens with them now, below the root; the node whose number was
  taken, and the entries in it, are not in the file and do not come back.
- An entry that a plugin changes keeps its earlier versions. An entry imported from KeePass brings them along, and an
  export to KeePass writes them back; until now the first change by a plugin, such as storing or checking the words of
  a wallet, removed them from the database.
- A wallet in the database keeps the title you gave its entry. Storing, removing or checking the words in the Lethenon
  plugin set it back to "lethenon wallet (testnet)", and two wallets of one network had the same name again.
- Locking also finishes when a window or a plugin fails while it is closed: the failure is written to the log and the
  lock goes on, so the entries leave the screen, the clipboard is emptied and the unlock prompt appears; before, the
  lock ended at the failure.
- Synchronise with a Node takes over a node's fork with more work also when it has no more blocks than your chain file,
  and says how many of your blocks were replaced by how many. Until now the chain file kept its own blocks in that
  case, and with as many blocks the window said "already up to date".
- "Show a Chain" in the Lethenon plugin scrolls to every block of a chain that is longer than the window. It had no
  scroll bar until you changed the size of the window.
- The Lethenon plugin no longer puts the 24 words into one text when it creates, restores, checks or shows a wallet,
  but handles them as characters it overwrites, and it closes a wallet as soon as the action it was opened for is done
  (astrapi69/lethenon#311). Words you let the database keep and a phrase you paste are still one text in memory.

DEPENDENCIES:
- jettison 1.5.7 -> 1.5.8 (#1577)
- xstream-extensions 1.1 -> 2.0 (#1585)
- flatlaf 3.8 -> 3.8.1 (#1606)

KNOWN ISSUES:
- The order chosen with **Move up** and **Move down** is lost when the database is saved. Opened again, the nodes stand
  in an order that follows their internal numbers: in a small tree the one they were made in, in a tree of more than
  about 15 nodes not always that. No node and no entry is lost. The cause is in the library that holds the tree and is
  corrected there; the correction comes with its next release (#1597).

Version 8.19
-------------

The release that checks where a plugin comes from before it loads it (#1093), signs files with OpenPGP in a hardened
process of its own (#1447), verifies an OpenPGP signature over a file (#1257), is German throughout when it runs in
German and lets you choose the language (#150), gives entries and groups an icon (#1010) and comes with a software bill
of materials (#1110). It fixes three security issues whose advisories follow after it is published. **It takes
mystic-crypt 14.0, and a database saved with a key file by this version opens in no earlier one**; CHANGED says what to
do before. Built with Temurin 25.0.5.1+2 (`.sdkmanrc`).

SECURITY:
- Fixes three security issues; their advisories follow after the release is published (GHSA-43rq-gqp2-2xwp,
  GHSA-qg44-54rf-54v6, GHSA-xqwc-wffv-3r2x).

ADDED:
- The checksum plugin verifies a detached OpenPGP signature over a file (#1257): "Plugins > Checksum > Verify OpenPGP
  Signature" takes the file, its `.asc` or `.sig` (found beside the file when left empty) and the public key of the
  signer or a KEYS file, and says whether the signature is valid, which primary key and subkey made it, the user ID and
  the time the signature states. An expected fingerprint, when given, is compared with the key that signed, so a
  release can be checked against the fingerprint its project publishes. A file that holds a secret key is refused,
  since a check needs only the public key, and the window only reads: nothing is imported into a key ring.
- The Lethenon wallet window exports the wallet file on its own (A7 of #804): "More ..." in the overview offers
  "Export the wallet file ...", which goes straight to the sealed file of the chosen wallet, proposes the name
  `lethenon-<network>.lethwf` and writes nothing before "Understood, write the file" is ticked. "Back up" stays the
  way to the full backup.
- The entry editor has an Icon chooser: an entry can be given one of the 69 icons the application ships, and the entries
  table shows it. An imported KeePass entry keeps its icon and the chooser starts on it (#1010).
- Every release carries a software bill of materials, `mystic-crypt-ui-<version>-sbom.cdx.json`, in CycloneDX JSON with a
  detached signature by the release key. It names each library the installer ships, with its version and licence: the
  application's own and those the Lethenon and Wi-Fi QR plugins bring. A scanner or a user can tell from it whether a
  release is affected by an advisory without unpacking it, and the checks of the release refuse an SBOM that names more
  or fewer libraries than the installer carries (#1110).
- An icon chosen in the entry editor reaches a KeePass export, for an entry made by hand as for an imported one: the
  choice also sets the entry's KeePass icon, which is what the export writes (#1010).
- A plugin zip is loaded only when a trusted key signed it (a detached `<zip>.asc` beside it) or when you accepted exactly
  that zip. A zip that is neither is not unpacked or loaded, and Settings > Plugins and the command line say why. A folder
  that was unpacked from a zip and changed since is unpacked again from the verified zip, and a folder without a verified
  zip, like a jar in the plugins folder, is not loaded (#1093).
- Install from Zip judges the zip the way the start does: a zip a trusted key signed installs, and any other zip installs
  only after you accept it in a dialog that shows its file name, SHA-256 and signer, with No as the default. A plugin is
  loaded only after that check passed (#1093).
  Installing an older version over a loaded plugin asks first, naming both versions, and an acceptance you gave for an
  install that then failed is taken back.
- A folder or a leaf can be given an icon (#1010): the dialogs "New node." and "Edit node." have an icon field with the
  KeePass icons the entry editor offers, "no icon" clears it, and the choice is stored as the KeePass icon index, so a
  KeePass export carries it. The two default groups keep their own icons unless you pick another.
- The Windows installer makes a start menu entry and, if you leave the box checked, a shortcut on the desktop, both with
  the application icon, and a start menu entry that uninstalls the application. The installer on Linux is unchanged and
  keeps its desktop entry.
- The installer speaks German beside English: it opens with a language selection, and the information page it shows
  for German is written in German. The licence stays in English.
- The trusted key for plugin zips is the plugin signing subkey of the release key, built into the application: the zips the
  installer lays down are signed with it, and SECURITY.md publishes its fingerprint, so `gpg --verify` can check a plugin
  zip by hand too. A signature by any other key, the release key's other subkeys included, does not make a zip trusted
  (#1093).
- Signing with OpenPGP can run in a hardened child process: the command line's hardened mode
  (`-Dmystic.crypt.ui.cli.hardened=true`) refuses with exit code 3, before it reads the
  passphrase, unless the attach mechanism and crash core dumps are off and no agent is loaded,
  and on Linux it also sets the core file size to zero, makes itself not dumpable and tries to
  lock its memory. The passphrase reaches the child on its standard input only (#1447).
- The Release Key plugin signs files: **Plugins > Release Key > Sign a file...** writes a detached
  OpenPGP signature (`<file>.asc`) with a key of a GnuPG home. The passphrase is asked for at the
  click and used in a hardened process of its own, which signs nothing when a required protection
  is missing; the signature is checked before it is reported, and what could not be protected is
  named with the result (#1447).
- The hardened child that signs with OpenPGP ends together with the application, which then also
  deletes its work directory, and gets more time the larger the file is. A signature that was
  written is reported as written whatever the child put into its error output, and the child
  starts without `LD_PRELOAD`, `LD_AUDIT` and `DYLD_INSERT_LIBRARIES` (#1447).
- The language of the application can be chosen in the General tab of the settings: the system's language, English or
  Deutsch (#150). The choice takes effect at the next start. A `de` stored up to 8.14, when the choice was kept but
  not applied, counts as Deutsch; everybody else keeps the system's language, as before.
- **A published installer can be compared with a rebuild of its tag** (#920): "Comparing a release with a rebuild"
  in `docs/build-and-release.md` gives the commands, and `scripts/compare-release.py` says whether the application
  jar, every plugin zip and every other packed file are what the tag builds, the signature aside. The installers of
  8.17, 8.18, 8.18.1 and 8.18.2 pass.

CHANGED:
- mystic-crypt 14.0. **A database saved with a key file, alone or together with a password, opens only in 8.19 and
  later.** The library writes the layer of the key file in a binary format of its own instead of a serialized Java
  object. A database of an earlier version still opens and changes to the new format on the next save, so update every
  machine that uses it first. The same holds for a rule table the obfuscation plugin exports. A database with a
  password alone is not affected.
- The commands behind `--cli` take no secret as an argument any more: `--password` of `hash`, `verify` and `keystore`,
  `--key` of `checksum`, `--passphrase` of `encrypt` and `decrypt`, and `--secret` of `share split` are gone, as
  announced since 8.14. The options that read it from standard input or from a file stay, and so does the hidden prompt.
- The Lethenon tools start from the wallet window (A1 of #804): "Plugins > Lethenon" holds "Wallet" and "More ...", which
  lists the tools that need no wallet (Verify a Chain, Show a Chain, Synchronise with a Node, Run a Node, For
  Operators). The wallet overview has buttons for Send, Sync the chain and Mine beside Back up, and its own "More ..."
  with Show a Balance, Sweep One-Time Payments and the tools that need no wallet. Without a wallet in the vault, the
  window's "More ..." offers Send LETH, Mine a Pun, Show a Balance and Sweep One-Time Payments, which work with a
  wallet file, and the same tools. Each tool still opens in a window of its own beside the wallet window.
- The Lethenon tool windows name the two accounts without their signature scheme (A3 of #804): Send LETH pays from
  "your account" or "your quantum-safe account" and sends to "an account (seen on the chain)" or "an address (paid
  privately)", Show a Balance labels "Your account:" and "Your quantum-safe account:", and the tooltips of Mine a Pun,
  Sweep One-Time Payments and Run a Node say "your account" instead of "your Ed25519 account". The German texts
  change with them.
- The Lethenon tools take the chain file the plugin's settings name and show it as text (A2 of #804): Send LETH, Mine
  a Pun, Sweep One-Time Payments, Show a Balance and Run a Node show the chain file field and its "..." button only
  while the settings name no chain file, or one that is not there. Another chain is chosen in the plugin's settings.
- Show a Balance reads the wallet in the vault (A2.3 of #804): while the Lethenon wallet window shows a wallet of the
  vault, the balance window names it and reads its balance with it, and the wallet file field appears only while the
  window shows none, as in Send LETH, Mine a Pun, Sweep One-Time Payments and Run a Node.
- The Lethenon tools ask for the wallet's password at the click (A2.2 of #804): Send LETH, Mine a Pun, Sweep One-Time
  Payments, Show a Balance and Run a Node have no password field any more. The click on the action asks for it in a
  dialog, for that action only, and overwrites it once the action has ended; Cancel leaves the action undone and says
  so. A node that does not mine asks for nothing.
- The installer has a flatter look: the Radiance Nebula theme replaces the old Kunststoff one on every system, and
  the heading of each page shows the application icon.
- The German texts address the user with "du" throughout: the help texts of the sign-in dialog, the KeePass import
  refusal texts, two settings texts, the node dialog and the installer's German information page said "Sie" until now,
  the plugins and the other texts already said "du".
- When a password or a key file is refused and a backup of the last save lies beside the database, the message now
  says so: a damaged database looks the same as a wrong password, and the backup with the extension `.bak` is the way
  back. The wiki page on the database file says how to use it.
- The file encryption window writes the format of the command line's `encrypt`, `MCFILE`, instead of
  one of its own (#983). It still opens every file and text it wrote before, and the ones of
  `encrypt`. A file written with this version opens in the window from 8.15 on and with `--cli
  decrypt` from 8.7 on, not in earlier versions.

FIXED:
- What you change or delete in an entry that a plugin has written to is kept. The entries table went on showing the
  entry as it was before the plugin's change, for example a lethenon wallet after its words were removed from the
  vault, and an edit or a deletion of that row was lost without a message. A new wallet's entry now also shows in the
  table at once, not only after another node was selected.
- **A new database that is protected by a key file alone opens with the key file you chose.** When a
  key file had been created in "Create your master key" and another one was chosen after it, the
  database was written with the created key, and the next start refused the chosen file. A database
  this happened to opens with the key file created first, by default in the application's
  configuration directory. If that key was never saved, because the question about replacing a file was
  cancelled, nothing opens the database once the application has ended: while it still runs, take the
  entries out with **File > Export to KeePass...**.
- **Closing the question about replacing a key file no longer replaces it.** "Create new private key"
  took the closed window for a yes. Without a **Yes** the file now stays, and the dialog stays open so
  the key can be saved under another name.
- A key file chosen at a new place with "Choose key file..." while unlocking is from then on the one of the open
  database. Before, 8.15 to 8.18.2 unlocked with it, but the next save of a database with a master password and
  a key file still read the old path and ended with "The database could not be saved".
- Saving or creating a vault whose sign-in names neither a password nor a key file is now refused with a message, and the
  changes stay marked as unsaved. Before, nothing was written and the vault was reported as saved or created.
- **A locked database no longer closes under a new entry you are typing.** After the time set with
  **Close a locked database after minutes** a database without unsaved changes is closed. An entry
  being edited kept it open, but a new entry, a new or renamed node and the name of a duplicate did
  not, and what you had typed was lost. They count as unsaved changes now: the database stays locked,
  and after the unlock you go on where you were.
- Seven saves replaced a file that was already there without a word. They ask now, as the vault and the other saves do:
  the KeePass export, **Save to** of an attachment, the export of a certificate from a key store, a saved signature, the
  saves of the key exchange, its private half among them, and **Export** of both obfuscation windows. **No** leaves the
  file as it is (#300).
- A KeePass export now carries the expiry date you set. Before, an entry imported from KeePass whose expiry date you
  changed was exported with the date it was imported with, so the change was lost in the exported file.
- A KeePass export no longer lets a custom property or an attachment overwrite another field of an entry. A property
  named `Password`, `Title`, `UserName`, `URL` or `Notes` used to replace the entry's own field in the exported file, and
  of two properties or attachments with one name only one was written. The "New Property" dialog now refuses an empty
  name, one of those five names and a name the entry already has (the same for renaming a property), and the
  attachment tab refuses a second attachment of one name. A vault that already holds such a name is not changed; its
  export is refused with a message that names the entry by title and path and the field by its name, before any file
  is written (#865).
- **The application is German throughout when it runs in German** (#150): its menus, windows and dialogs, and the 15
  plugins the installer brings, each with its menu, its windows, what it answers and its page in the settings. Before,
  many of these texts were English, and the menu bar was a mix of both languages. Log lines, the output of the command
  line and the names of algorithms and formats stay English.
- `--cli encrypt`, `decrypt`, `sign`, `verify-signature`, `convert`, `share split`, `share combine`, `keyx send` and
  `keyx receive` refuse an input larger than the Java heap allows before reading it, with exit code 2 and one line
  naming the size and the limit, instead of ending in an `OutOfMemoryError`; `--cli checksum` reads its file in blocks
  and takes a file of any size; `--cli cert --critical` refuses a name that is none of `basic-constraints`, `key-usage`
  and `san` instead of ignoring it, and `cert --help` shows again that both options take a list; `--cli release-key
  status` reads a secret key file of a GnuPG home written in the canonical S-expression form instead of reporting
  `UNKNOWN` (mystic-crypt 13.15, #1305).
- A password that does not open the vault's Lethenon wallet no longer ends Send LETH, Mine a Pun, Sweep One-Time
  Payments or Show a Balance without an answer: the window says the wallet password is not right and names the wallet,
  an empty password is asked for instead of tried, and Run a Node names the wallet as well.
- The entries table shows the entries of the group a search or an arrow key selects, not only of one that was
  clicked. Before, it went on showing the previous group's entries, and an entry deleted there stayed in the vault.
- With no group selected, for example after the shown group was deleted, the entries table shows the entries of the
  top group, which is where a new entry then goes. Before, it went on showing the previous group's entries, and a new
  entry landed in the top group among them.
- Editing a node: the "Is leaf" choice now takes effect for the node and is shown again when the dialog is reopened. A node
  that has children can no longer be made a leaf; the choice is refused and the message says why. Before, the choice was
  lost and a node with children could be marked as a leaf.
- The installer's information page lists the Wi-Fi QR code among the plugins it installs; it named only 14 of the 15.
  The installer window can now be resized, and its last page offers to save the installation script
  (`auto-install.xml`: the installation path and the chosen packs), so the same installation can be repeated unattended.
- A refused KeePass import now says why. A wrong password or key file is told as such. A file that uses a key
  derivation function or cipher this version cannot read (Argon2id, Twofish) names it and the way out in the words
  of KeePassXC: under Database > Database Settings... > Security > Encryption Settings > Advanced, choose Argon2d
  or AES-KDF (KDBX 4) as the key derivation function, or AES 256-bit or ChaCha20 256-bit as the encryption
  algorithm, save, and import again. A file with an element this version cannot read names the element, and a failure of the application's
  own conversion after the file was read says so and asks for a report. Before, every cause showed the same
  text, and nothing was written to the log.
- A database that needs its key file, opened with the master password alone, is refused with "This database is
  protected with a key file. Choose its key file as well." (in German: "Diese Datenbank ist mit einer Schlüsseldatei
  geschützt. Wähle zusätzlich ihre Schlüsseldatei.") and no longer as "not a database this application can open"
  (#1188, #1005). A file that is no database at all keeps that message. The vault limits tool adds a hint to use
  `KEYFILE=<file>` in this case. A database whose length happened to be a multiple of 8 bytes was answered with "Wrong
  master password"; it gets the same message now.
- The installer's page of packs describes the application pack in English as it does in German: the application with
  its start scripts, the icon and the licence texts, where it said only "The executables".
- The first column of the entry table, which holds the entry icon, has a header (Icon, German Symbol) and is only as wide
  as its icon; the other three headers (Title, Username, URL) come from the language files too (#1418).
- The View menu has a Window submenu with Maximize, Minimize and Restore. Before, a window maximized on a second screen
  could not be made smaller again, because the application opens as a normal window as big as its screen; Restore now
  gives such a window a smaller size, centred on the screen it is on.
- The File menu has "New Database..." (Ctrl+N) as its first item. Creating a database was possible only with the
  toolbar button before; the menu item does exactly what the button does, and is unavailable while the workspace is
  locked, as the button is.
- The database tree's labels follow the look: the selected node was always blue and the others black, which was
  nearly unreadable in FlatLaf Dark, FlatLaf Darcula and Nimbus. They now use the look's own tree colours.
- The calendar of the Expires field in the entry dialog follows the look: it was always a light grey panel, which stood
  out inside the dark dialog of FlatLaf Dark and Darcula. Its panels, dates, buttons and labels now use the look's colours.
- On a Wayland desktop with more than one screen, the sign-in dialog at the start opens on the screen the mouse
  pointer is on, as it already did on X11: the application leaves its place to the desktop, since it cannot read the
  pointer there before it has a window of its own (#1443).
- In "Key Generation" the sentence that says why encrypting is not offered for X25519, X448, ML-KEM and
  ML-DSA keys is readable in full. It was cut to the width of the two buttons, 167 of the 694 pixels it
  needs. It now has a row of its own under both text fields, and those no longer change their height when
  it appears (#1427).
- A tool window that needs more room than the desktop has opens in the size of the desktop and scrolls to
  the rest. On a screen of 1366x768 seven windows were larger than the desktop, and "Encrypt" and "Decrypt"
  of "Key Generation" lay below its edge. The tab key scrolls to the control it reaches (#1427).
- "Key Generation" is lower: the encrypt and decrypt half takes the height it needs instead of half the
  window (#1427).
- **A new database no longer gets an empty backup file.** Its first save left an empty
  `<name>.mcrdb.bak` beside it until the next sign-in, which looked like a backup and was none. An
  empty file is not copied any more, so it cannot replace a backup that holds an earlier state either.
- **Signatures:** **Verify** says why a check could not run: no key chosen, a key or a file that
  is not there, a file without a key, or a key that cannot check signatures. All of these were
  answered with `signature is not valid`, the answer to a forged signature.
- **Convert Key/Certificate:** the wizard no longer offers **to PEM** for an OpenPGP file. It named the
  file as one it does not convert, offered the conversion and refused it at Finish.
- **Create Key Store...:** **Finish** creates the store that was asked for or nothing. Pressed before the
  last step it compared nothing, so a mistyped password locked the new store and the key in it; now it
  says what is missing. A **Distinguished name:** that is none no longer leaves an empty store behind
  that stops the corrected **Finish**.
- **Manage Key Store:** a symmetric key is listed as `secret key`. The table called it `private key`, unlike
  `mystic-crypt keystore list`.
- **Manage Key Store:** **Delete alias** works for a JCEKS key store, where it always failed with `Invalid keystore
  format`. An alias the store does not hold is refused; it was reported as deleted.
- The key generation window says why Generate, Encrypt or Decrypt failed; the reason used to reach the log only. After a
  failed Generate the save buttons no longer write the key pair generated before, and the **Keysize** box no longer
  offers `-1`, with which nothing was generated.
- The `***` button beside the master password stays usable once a database file is chosen, in the sign-in
  dialog and in **Create your master key**. It followed the **Key File:** checkbox from then on, so a password
  typed without a key file could not be shown any more.
- **Open private key** in the menu **Secret key** says why a key did not open: the password does not open it, the file
  does not start with a private key, or it cannot be read. Before, nothing appeared and only the log knew. The window
  of an opened key says the same when a text cannot be encrypted or decrypted.
- **Clear keys** in the key generation window puts back the key size from the settings instead of 1024 bits, so the
  next RSA key is as long as configured. A new window offers the **Keysize** and **Key format** boxes only where the
  configured algorithm takes them, as it does after another algorithm is chosen.
- The obfuscation windows say what they could not do: an index that is no position in a text, an import that failed
  and an export that could not be written are named in a dialog, and **Operated Obfuscation** no longer copies a
  text unchanged when it has no rule. The indexes may be separated by semicolons as well as by commas.
- **Create your master key**, **Create new private key** and **Generate Password** open as large as their content
  needs. The frame of the window used to be part of their size, and where the desktop draws a wide one, German texts at
  the right edge could be cut off (#1535).
- A wallet's entry that records the key of a quantum-safe account its wallet does not have is no longer passed over
  in silence: opening the wallet says that the overview counts that account instead of the wallet's own, and offers
  to write the wallet's key on the entry (#700). **Close** changes nothing.
- The General tab of the settings shows the two views by name, "Single panel" and "Desktop with windows", in German
  "Eine Fläche" and "Desktop mit Fenstern", instead of the names the code has for them (#150).
- The settings dialog is as wide as its texts need. In the General tab a label was cut off in English and two in
  German, and in German the button "Aktualisieren" of the Plugins tab lay outside the window.
- A database saved with a key file that is damaged or cut off is refused with "This database is damaged or
  incomplete.", followed by a sentence on the backup when one lies beside it, and one in a newer format than the
  installed version reads with the advice to open it with a newer version (#849). Before, the dialog said that the file
  is not a database this application can open, or that its content is in no format this version reads.

DEPENDENCIES:
- Spotless 8.12.0 and the dependency-analysis plugin 3.21.0 (#1292)
- crypt-data 13.4 (#1308)
- swing-base-components 5.3.1 (#1329)
- swing-tree-component 3.3 -> 4.0, and randomizer is held off the runtime (#1384)
- mutation-ratchet 1.2.1 -> 1.3.0 (#1389)
- mystic-crypt 13.15 -> 13.16 (#1450)
- jackson-databind 2.23.1 (#1480)
- mystic-crypt 13.16 -> 13.17 (#1492)
- pitest 1.30.2 -> 1.31.1 and version-catalog-update 1.1.2 -> 1.1.3 (#1553)
- miglayout 11.5.2 -> 11.5.3 and swing-renderer 3.2 -> 3.3 (#1552)

Version 8.18.2
-------------

A patch release of 8.18.1 with one security fix: the starters turn off the part of the Base64 decoder of Java 25 that
CVE-2026-114938 is about, and tell the user of a Java 25 older than 25.0.5.1 to update it (#1440). Nothing else changes;
the libraries and the vault format are those of 8.18.1. Built with Temurin 25.0.5.1+2 (`.sdkmanrc`).

SECURITY:
- The starters protect against CVE-2026-114938, a security hole in the Base64 decoder of Java 25 before 25.0.5.1
  (JDK-8393212). All four (`start.sh`, `mystic-crypt`, `start.bat`, `mystic-crypt.bat`) start Java with
  `-XX:-UseBASE64Intrinsics`, which turns off the affected part of the decoder on every Java version. When the Java they
  find is a Java 25 older than 25.0.5.1, they say so and name the version to update to, on standard error and, for the
  desktop start, in a dialog, and start the application anyway. Update Java to 25.0.5.1 or newer: the application brings
  no Java of its own, and the flag only applies when it is started through these starters.

Version 8.18.1
-------------

A patch release of 8.18 with one fix: the KeePass import takes a database again in which an older version of an entry
carries an attachment (#1406). Nothing else changes; the libraries and the vault format are those of 8.18. Built with
Temurin 25.0.5.1+2 (`.sdkmanrc`).

FIXED:
- A KeePass or KeePassXC database in which an older version of an entry (its history) carries an attachment is imported
  again; 8.18 refused such a file with "Import failed", although password and key file were right. The attachments of
  the older versions arrive with the entry.

Version 8.18
-------------

The release that fixes two security issues whose advisories follow after it is published, shows a Wi-Fi entry as a QR
code a phone scans (#1120), shows the Lethenon wallet's address as a QR code and short in the overview (#874, #804),
lets the release key plugin show what an offline medium holds (#642), merges a KeePass import into the entry with the
same UUID (#1119), puts a plugin's icon on its menu (#1192), and publishes the installer with an OpenPGP signature made
with the release key (#1108). It takes mystic-crypt 13.14. The vault format does not change. Built with Temurin
25.0.5.1+2 (`.sdkmanrc`).

SECURITY:
- Fixes two security issues; their advisories follow after the release is published (GHSA-cjh2-rf7h-rxx9,
  GHSA-x644-g47q-mm4j).
- mystic-crypt-ui takes mystic-crypt 13.14, which carries the fix 13.13 made for GHSA-qmg9-6hvp-3942 in `--cli`: the
  error line rendered picocli markup, and text from file names, key stores, key rings, exception messages and key
  exchange messages was printed with its control characters unchanged, so such text could restyle, overwrite or add
  lines to what the terminal showed, the fingerprint line of `keyx receive` among it. 13.13 renders no markup in that
  text and prints `?` in place of each control or format character and line or paragraph separator (#1280).

ADDED:
- The overview of the Lethenon wallet shows the address as a QR code, for a phone to read it off the screen (#874).
- A new internal plugin shows a Wi-Fi entry as a QR code a phone scans to join the network, from the context menu of
  the entry table (#1120).
- A KeePass import merges an entry whose UUID the vault already holds instead of adding it a second time: the entry
  stays in its group in the vault, the version modified later becomes current and the other goes into the entry's
  history; with equal modification times, or the same content, the vault's version stays and no history is written
  (#1119).
- The release key plugin shows what an offline medium holds of a key (#642, stage 1b): "Plugins > Release Key > Offline
  Media" reads the folder of a mounted medium and says, per key, whether the secret copy holds the primary key itself or
  only a stub, whether the public copy and a revocation certificate that verifies are there, and when the key expires.
  It also names the working folders of the release-key steps that are still in your home directory. It only reads:
  nothing is written onto the medium, nothing is decrypted and no passphrase is asked for; the command line's
  `release-key status --medium` reads a medium the same way.
- `--cli verify-openpgp` checks a detached OpenPGP signature over a file against a public key or a KEYS file and says
  which key signed; exit code 0 means valid, 1 not valid, 2 that the check could not be made. Whether to trust the key
  stays the caller's choice of the key file (mystic-crypt 13.13, #1280).
- The installer of a release comes with a detached OpenPGP signature (`.asc`) made with the release key, beside its
  checksums. README and SECURITY.md publish the release key's fingerprint and the SHA-256 fingerprint of the
  certificate that signs the application jar, with the commands to check both (#1108).

CHANGED:
- A plugin's icon stands on its menu under "Plugins" instead of on every item in that menu, so the menu says once whose
  items they are (#1192). For authors of plugins: `PluginMenuContribution` has a new method `getMenuIcon()` for it, a
  default method that returns no icon, so a plugin built before this release keeps working, with a menu without an icon
  and with whatever icons it set on its own items.
- The lethenon wallet overview shows the address short, its beginning, its end and its length, with "Show the whole
  address" beside "Copy address" to see it whole and compare it character by character (#804). "Copy address" still
  copies the whole address. The fields "Entry" and "Network" are gone from the overview: the wallet chooser names the
  wallet and the badge its network.
- `--cli obfuscate` and `--cli disentangle` split each `--rule` at its first `=` with the library's own code instead of
  picocli's; a rule that names no single character before the `=` is still refused with exit code 2, and the error
  line now says `a rule names one character before '=', as in a=x, but named '...'` (mystic-crypt 13.14, #1280).
- `--cli` reads no argument files any more: an argument that starts with `@` is taken as it is written. Pass the
  arguments themselves, for example through `xargs`. A parse error is answered as the `mystic-crypt` command line
  answers it, with exit code 2 as before (mystic-crypt 13.14, #1282).

FIXED:
- Operated Obfuscation: a rule table that holds a rule added through the form of the window is imported again. Since
  8.15 the import refused such a file with "This file names the type java.util.SortedSet, which no rule table
  holds", so a table a user had filled and exported could not be read back; the exported files themselves were
  intact and are read now (#1266)
- `--cli cert --key-usage ,` (commas only) names no key usage in its confirmation; it named an empty one, `()`
  (mystic-crypt 13.14, #1280).

KNOWN ISSUES:
- A UI test of the settings dialog lost its click on a settings tab in two CI runs, the last on 2026-12-01. The cause
  is not found yet; since #1273 the failure names the window that took the click, and no run has lost one since.
  #962 stays open for it.

Version 8.17
-------------

The release that fixes a security issue whose advisory follows after it is published, keeps the sign-in and the file
encryption window answering while a key is derived, with a way to cancel (#1053), exports chosen entries into a KeePass
file of their own (#1118), gives the settings an Apply button (#1002), makes `mystic-crypt` a command in any terminal
after an installation on Linux or macOS (#1190), gives the application and every plugin an icon of its own (#815,
#1192), and no longer writes stack traces to standard error at the start (#1245). It takes mystic-crypt 13.12,
swing-base-components 5.3 and swing-model-components 1.4. The vault format does not change. Built with Temurin 25.0.5
(`.sdkmanrc`).

SECURITY:
- Fixes a security issue; its advisory follows after the release is published (GHSA-f793-vmpw-j4h6).

ADDED:
- The property dialog of an entry's "Properties" tab has a "Protected value" switch: it marks a custom field as
  protected or takes the mark away. A protected value is masked in the tab and marked as protected in a KeePass
  export. Until now only an import or a plugin could set the mark, so a field whose mark was lost could not get it back
  (#1017)
- The unlock prompt says when the lock emptied the clipboard: "Locking emptied the clipboard. Copy the password again
  to paste it." A password copied before the lock no longer seems to fail to paste without a reason (#1001)
- Switching "Remember key files" off offers to delete the copies of the remembered sign-in and KeePass paths that were
  kept aside as unreadable, which keep their key file paths: "Delete these files" asks once more, naming them, deletes
  only those copies and says what it deleted and what it could not, with the reason (#1124)
- KeePass export of chosen entries: "Export selected to KeePass..." in the entry table's popup writes only the selected
  entries into a KeePass file with a password of its own, of each only the fields the user chooses, without history
  and with attachments only on request. Protected fields stay protected, every entry keeps its identifier, and an entry
  that was never edited is dated by its creation, so the recipient merges a later export (KeePassXC: Merge From
  Database, KeePass: Synchronize) instead of getting every entry twice. A vault whose identifiers were given when it
  was opened is saved first, after asking. Plugins name what of their entries goes into the file (#1118)
- Settings: an Apply button next to Close takes the changes in and keeps the dialog open, so a look and feel or a lock
  time can be tried and changed again. Close applies and closes as before, and switching "Remember key files" off,
  applying and closing removes the paths, and warns about what stays, once (#1002)
- Every plugin shows an icon of its own on its menu items, drawn in the style of the application
  icon and sharp on a scaled screen too: each plugin brings it in 16 and 32 px (#1192).
- The 24 word fields of the Lethenon wallet offer the words of the word list that begin with what is typed; Enter or a click takes one and moves on to the next field (#804).
- The overview of the Lethenon wallet says how many of your transfers wait for a block, what they take with their fees, and what stays spendable after them (#921).

CHANGED:
- File encryption: the window derives the key from the passphrase off the event dispatch thread, so it keeps
  answering while it works, says that it works and offers Cancel. A cancelled file operation writes nothing, a
  cancelled text operation shows nothing. Until now the window froze for as long as the derivation took, with no way
  out (#1053)
- Sign-in: the database is read off the event dispatch thread, so the dialog keeps answering while the key is derived
  from the password, says that it opens the database and takes no second OK. Cancel during the read leaves the dialog
  open with nothing read, ready for the next attempt. Until now the dialog froze for as long as the derivation took,
  with no way out (#1053)
- Command line: after an installation on Linux or macOS, `mystic-crypt <command>` works in a terminal from any
  directory. The installer links the starter as `~/.local/bin/mystic-crypt` (creating the directory, never replacing a
  file of that name that is not its own link) and the uninstaller removes the link again; where `~/.local/bin` is not
  on the PATH, add it. The starter now runs the application's command line, the one `java -jar mystic-crypt-ui.jar
  --cli` runs, so it loads the installed plugins and offers the commands they contribute besides the library's. On
  Windows, `mystic-crypt.bat` is still called in the installation directory (#1190)
- The application has an icon of its own, a key monogram, on every window: the main window
  carries it in 16, 32, 48 and 256 px so the desktop picks the size it needs, and dialogs without
  a parent, the dialogs of the sign-in, and every internal frame, the plugins' included, now show
  it instead of the default icon. The splash screen, Help > Info, the installer and the start menu
  entry show it too (#815).
- A plugin can encrypt a file of its own with the key file of the signed-in database without ever seeing the key: the
  host does the encryption for it (`VaultKeyCryptContribution`). The obfuscation plugin's rule table export and import
  use it and no longer read the application's model; files exported before are read as they were (#678)
- The Swing libraries are swing-base-components 5.3 and swing-model-components 1.4, which keep the identity of their
  components; the application's two workarounds for the start's stack traces and the sign-in dialog's layout
  exception are gone with them (#1245)
- The command line is built on mystic-crypt 13.12: `--cli release-key status --medium DIR` reads the offline media of
  a release key, read only and never with a passphrase (#1194)

FIXED:
- View > Look and Feel: "Metal" (the Steel theme) comes back as Metal at the next start. Metal and Ocean are one look
  of the runtime in two themes, and the settings kept only the look, so a saved "Metal" came back as Ocean. settings.json
  now keeps the theme beside the look in an optional field `metalTheme`; a file written before has none and loads as it
  did (#1065)
- Command line: the `mystic-crypt` starter takes its Java the way the desktop start does, the one the installer ran on
  first, then the PATH's, 25 or newer, with the same JVM flags, and says on standard error which Java it tried when none
  fits. It used to run whatever `java` came first on the PATH, without looking at its version or at the installer's
  Java. It also resolves its own path now, so a symlink to it works from any directory; `mystic-crypt.bat` carries the
  same JVM flags (#1187)
- Command line: a command that fails while it runs now ends with exit code 2 and one `error:` line through
  `java -jar mystic-crypt-ui.jar --cli`, as it does through the library, instead of exit code 1 and a Java stack trace.
  Exit code 1 stays what it is in this command line, a domain answer such as an invalid signature (`verify-signature`)
  or a wrong passphrase (`decrypt`); a script that took 1 for any failure on the `--cli` path now gets 2 (#1189)
- Windows: `start.bat` and `mystic-crypt.bat` take their Java the way the Linux and macOS starters do, the one the
  installer ran on first, then the PATH's, 25 or newer, with the same JVM flags. They used to run whatever `java` came
  first on the PATH, so an older default Java broke them, and `start.bat` without a word. When no Java fits,
  `start.bat` now shows the reason in a dialog and `mystic-crypt.bat` writes it to standard error; both exit with 1
  (#1195)
- Command line: the `mystic-crypt` starter finds its installation through a symlink on systems whose `readlink` has no
  `-f` option, as macOS before 12.3 and BSD systems. It used to take the path of the link for its own directory and
  stop with "find-java.sh is missing" (#1198)
- Sign-in: a wrong password on a database last saved by 8.2 or earlier, or on the password of a database with a key
  file, no longer reads as "This database was decrypted, but its content could not be read". Neither of the two
  authenticates its content, so now and then a wrong password got past the cipher, and the sign-in then called the
  database decrypted. It now says that the password, or the password or the key file, is wrong, as it does for every
  other wrong password; a database that holds what this version cannot read still says so (#1188)
- Sign-in: every database last saved by 8 with a password and a key file opens with its password again. Some of
  them were refused at every sign-in with "The master password or the key file is wrong", although both were right:
  the format this version writes happened to decrypt the password layer to text that is no database, and the sign-in
  stopped there instead of also reading the layer the way 8 wrote it. It now reads it that way as well and opens the
  database when that reads; a wrong password is still called wrong (#1209)
- KeePass import and export: the dialogs that refuse an import or an export of the whole tree while no vault is open,
  or when OK is pressed without a file, show their title and their words in the language of the application, German
  included, as the other refusals of both do; they were in English whatever the language (#1213)
- KeePass import: an import refused after part of the file was converted leaves the open database as it was. The
  groups converted before the refusal could stay in the tree without the database being marked as changed, and the
  next change to the tree took them into what is saved. The file is now converted completely before any of it goes
  into the tree. No file is known that the import refuses this way (#1208)
- Duplicate node: every entry in the copy, in its sub-nodes too, gets an identifier of its own, as a duplicated entry
  already did. The copies kept the identifiers of the entries they were copied from, so two different entries shared
  one identifier in the database and in a KeePass export, and an import that matches entries by identifier would
  have taken them for one. Entries duplicated this way before keep the identifier they have (#856)
- The password generator, "Create your master key" and "Create new private key" open centred: over the main window,
  or on the screen while signing in, before the main window is shown. They used to open with their upper left corner
  on the middle of the screen, so the generator of an entry stood off to the lower right of the window it was opened
  from (#1228)
- Duplicate node: a duplicated group gets a KeePass group UUID of its own. The copy kept the UUID of the group it was
  copied from, so the group and its copy shared one UUID in a KeePass export, and an import that matches groups by
  UUID would have taken them for one. Groups duplicated this way before keep the UUID they have (#856)
- Duplicate node: a copy confirmed under exactly the name of its original, a group without entries, is kept. It was
  dropped from the vault's model while the tree on screen still showed it, so it was gone after the next save or
  reopen. The copy now gets its node ids before it is hung in
- Texts: a text of the application that the bundle does not hold, and that the code gives an empty default, shows that
  empty default again. It showed a warning sentence naming the missing key, which the library returns when the default is
  empty. No text of the shipped bundles was affected, since none of them is looked up with an empty default today
- Texts: the dialogs of File > Import from KeePass and File > Export to KeePass (their titles and the messages that tell
  a finished import or export) and the refusal of the search without an open vault are in German now when the
  application runs in German; they were English whatever the language. The words in English are the same as before
- The sign-in dialog no longer throws a `NullPointerException` at every layout after the first keystroke into the password field: its password field is lost as a key of the layout when the text changes, and it now keeps its place (#1245).
- A start sets the persisted look and feel once, before the window's components exist, instead of three times, and no longer makes the JDK's keyboard manager write 14 stack traces to standard error (#1245).
- Rearranging the menu bar at the start no longer makes the JDK's keyboard manager write four stack traces to standard error: the main window is now found again as the key of its menus' keystrokes (#1245).
- Sign-in: the offline help that opens when the wiki cannot be reached opens centred over the application window, as the
  other dialogs do, instead of with its corner on the middle of the screen, which on a second monitor was the wrong screen

Version 8.16
-------------

The release that brings the fix of GHSA-m42j-97pf-6mc7 to users through mystic-crypt 13.11.1, opens every dialog over
the application window instead of on the first screen (#63), offers the key file of the database chosen at the sign-in
and lets "Remember key files" be switched off (#997), saves the look and feel chosen in the View menu (#1064), ships
the license texts of the bundled libraries that come without one (#1014), and no longer ships swing-components,
JavaHelp, iText 5, xml-extensions, the Tango and Remix icons and SwingX, which nothing in it used. It takes
file-worker 21.1, gson-extensions 4.2 and swing-table-components 4.0, three major releases, crypt-data 13.3.2, and
Bouncy Castle 1.87, which fixes twelve CVEs. The vault format does not change. Built with Temurin 25.0.5
(`.sdkmanrc`).

SECURITY:
- mystic-crypt-ui takes mystic-crypt 13.11.1, which fixes GHSA-m42j-97pf-6mc7: opening a file sealed with a
  passphrase spent as much key derivation work as the file's header asked for, up to two billion iterations, so a
  crafted database could keep the application busy for minutes. The library now refuses a header whose iteration
  count is outside 1 to 2 000 000, and a vault whose header names such a count is refused as not a database this
  application can open, at once (#1078).
- Fixes a security issue; its advisory follows after the release is published (GHSA-vhv7-jgq9-736j).
- the application ships Bouncy Castle 1.87, which fixes twelve CVEs, in place of 1.86 (#1154). Among its fixes,
  two are in the OpenPGP certificate API that Release Key > Key Status reads the expiry and usage of each key with:
  an appended invalid self-signature could revive an expired key or unbind a subkey, and an appended invalid
  revocation could leave a key with no usable subkeys. bcpg, the OpenPGP part, which mystic-crypt brings along at
  1.86, is held at 1.87 with the rest.

ADDED:
- View > Look and Feel now saves the choice, for the FlatLaf themes and the JDK looks alike: the
  application starts in the look that was picked last, where it used to start in the saved look of
  the Settings dialog again. The menu's "Metal" and "Ocean" both come back as Metal with the
  runtime's default theme, which is Ocean (#1059, #1065).
- A setting "Remember key files" (on by default, as before): when off, no key file path is written to
  the remembered sign-in or the remembered KeePass paths in the configuration directory, and the
  paths already kept there are removed when you switch it off. Not changed: the vault, which keeps
  the key file paths it was opened with, and a copy kept aside as `.unreadable-*` because the file
  could not be read, which you can delete; the notice shown when you switch the setting off lists such copies with
  their paths (#997).

CHANGED:
- the application ships file-worker 21.1 and gson-extensions 4.2, both major releases (#1030, #1153). With them
  commons-beanutils and commons-logging are no longer part of the installation, and `RuntimeDependenciesTest` holds
  both off the class path
- the application ships swing-table-components 4.0, a major release (#1047): its table rows are `Map.Entry` pairs
  now, and the properties table of an entry adapts the entry's key-value pairs to them, so what the table shows, edits
  and saves stays as it was

FIXED:
- Installing a zip through Settings > Plugins > Install from Zip... no longer destroys an installed
  plugin: a file that is no plugin zip, a zip without a plugin descriptor or the zip of another
  plugin under the file name of a loaded plugin is refused with the reason, and the installed
  plugin and its zip stay as they are (#1060). A changed zip of a loaded plugin, under the file
  name it was installed with, is put beside it and reported as installed for the next start, which
  unpacks it before any plugin loads, instead of being unpacked under the running plugin and
  reported as a failed install; the same zip again says that nothing changed (#1045).
- Signing in with a wrong password or key file, or with a file that is not a database this
  application can open (cut off before its content, or not in a format it reads), now shows a
  message in the application's own words instead of the cipher's error text ("Padding error in
  decryption", "pad block corrupted"); the wrong-credential message is the unlock prompt's, in
  English and German. A database whose content was cut or altered still reads as a wrong password,
  because the cipher cannot tell the two apart (#1005).
- The Settings dialog now opens on the look and feel the screen shows. After a choice in
  View > Look and Feel it showed the previously saved look and wrote that one back when it was
  closed (#1058).
- The key generator's "Save certificate..." now follows the save format box: with DER chosen the
  certificate is written as DER into a file with the DER ending, instead of PEM text in a `.pem`
  file, as the box's tooltip promises for every file the window saves. A private key saved with a
  password is still always DER, and the tooltip now says so (#1050).
- The help window the sign-in and create-database dialogs show when the wiki cannot be reached
  now takes its text from the message files, so it follows the language setting, and the create
  dialog is titled for creating a database instead of "Help for sign in to the your database".
- `make merge-pr` now prints the command and gh's own answer when a GitHub call fails, instead of only "returned non-zero exit status 1".
- a remembered sign-in, settings, the KeePass memo, a PEM file or a checksum file that is not UTF-8 is read again:
  since file-worker 21 such a file stopped the start before the sign-in dialog, or was taken for defaults that the
  next save wrote over it. Releases 6 to 8 wrote the remembered sign-in in the platform charset, Windows-1252 on a
  Western Windows with Java 11 to 17; such a file is now read as ISO-8859-1 and written back in UTF-8 (#1081)
- a settings file, a KeePass memo or a remembered sign-in that cannot be read, cut short by a crash or edited by
  hand, is no longer written over by the next save: it is kept beside the new file as
  `<name>.unreadable-<date and time>`, and a warning names both files. A remembered sign-in that cannot be read no
  longer stops the start before the sign-in dialog (#1082)
- the dialogs of the database tree and of an entry's properties open over the application window instead of
  in the middle of the first screen: New node, Edit node, Move node, the two names for a duplicate, both
  confirmations of a deletion, New and Edit Crypt Entry, New and Edit Property Value (#63)
- The password dialog of the key generator ("save the private key with a password") and its message about two different passwords now belong to the key generator's window and open over it, instead of belonging to no window and opening over the screen centre (#63).
- the sign-in dialog now belongs to the application window and opens in the middle of the screen at the start, where its upper left corner used to sit; "File > Open Database..." opens it centred over the application window (#63)
- The application menu start no longer runs whatever `java` comes first on the session's PATH, which
  failed without a word when that was older than 25. The desktop entry now runs the installed
  `start.sh`, which uses the Java the installer ran on, then the PATH's, needs 25 or newer, and
  otherwise says why it cannot start (on standard error, and in a dialog or notification where
  `zenity` or `notify-send` exists). `start.bat` carries both JVM flags (#1009).
- Help > Licence now says that NOTICE.txt holds the credits and the license texts of the bundled
  third-party works, instead of showing the MIT text alone (#1014).
- The 21 libraries of the application that shipped without a license file now come with theirs, read
  from upstream, under `legal/third-party/` in the application jar and in the installation
  directory, named in NOTICE.txt. A test checks the
  runtime class path of every build, so a library added later without a license file fails it
  (#1014).
- The sign-in dialog offers the key file and the factors of the database you choose, not those of the
  database signed in to last: the remembered sign-in now keeps an entry per database (#997).
- a settings file that cannot be read no longer lets the application remember key files: until it can be
  read again, no key file path is written, the settings show "Remember key files" off, and a notice
  says why (#997)
- a database created with "New..." in the sign-in dialog no longer makes the dialog forget the databases it
  remembered before; they are offered again at the next start
- the licence dialog (Help > Licence) also names the folder legal/third-party of the installation directory, which
  holds the license texts of the bundled libraries that ship without one, beside NOTICE.txt (#1014)
- `make merge-pr` for a hotfix branch waits only for the checks of develop that run on a hotfix pull request; it
  waited for two that never report there and then refused the merge (#1134)
- the last dialogs that opened on the first screen instead of over the application's window open over it now: the
  "Move not possible" warnings of the database tree, the KeePass export and import, the unlock prompt, the questions
  before closing a database and Search (#63)
- Lethenon: a send from a wallet file asks which network the wallet is on before it signs anything, as a send from a
  vault entry without a network already did: Cancel signs nothing, TESTNET signs, MAIN NETWORK leads to the
  confirmation that names amount, fee and recipient. Until now a send from a file was signed without either question,
  also on the main network (#978)

REMOVED:
- the application no longer ships swing-components and JavaHelp, which nothing in it used, and with
  them iText 5 under the AGPL-3, the Batik SVG library, xmlgraphics-commons, imgscalr and xml-apis:
  25 libraries fewer, and the application jar shrinks from 44.7 to 37.3 MB (#1013). A test now reads
  the licence of every shipped library from its POM and fails on one that comes only under the AGPL
  or the GPL without the classpath exception, or whose licence its POM does not name (#1014). For
  plugin authors: the host no longer provides these libraries at runtime; a plugin that uses one of
  them has to carry it in its zip
- the application no longer ships xml-extensions, which nothing in it used, and the eleven
  libraries only it brought, JAXB (jakarta.xml.bind and its runtime), jakarta.activation and
  xmlbeans among them: 12 libraries fewer, and the application jar shrinks from 37.3 to 33.8 MB
  (#1044). The vault format does not change. For plugin authors: the host no longer provides these
  libraries at runtime; a plugin that uses one of them has to carry it in its zip
- the application no longer ships the Tango and Remix icon libraries, which nothing in it used: the
  application jar shrinks from 33.8 to 30.8 MB (#1054). The silk icons the tree and the toolbar
  show stay. For plugin authors: the host no longer provides tango-icon-theme and jremix-icon at
  runtime; a plugin that uses one of them has to carry it in its zip

KNOWN ISSUES:
- View > Look and Feel: of the Metal themes, Steel and Ocean both come back as Ocean after a restart. The fix is ready
  for 8.17; #1065 stays open for it.
- A UI test of the settings dialog lost its click on the General tab in one CI run. The cause is not found yet; the
  test now says where the dialog, the tab and the pointer were when it happens again. #962 stays open for it.

Version 8.15
-------------

The release that closes three security advisories - the unlock prompt and the key file (GHSA-px49-m539-22h8), the
Properties tab and protected values (GHSA-7qfp-94gw-vp62), the database and rule table readers' allowed types
(GHSA-f4g8-6wjr-5hch) - lets the file encryption window and `--cli decrypt` open each other's files (#877), unpacks
every plugin again whose zip changed, so an update over 8.14 runs the new plugin code (#998), offers every plugin
again after an unlock or a reopened database (#1006), credits the silk icons and the Apache-2.0 libraries it ships in
NOTICE.txt (#1007), keeps the previous database as a `.bak` file until a save opened once, and runs on mystic-crypt
13.11 and lethenon 0.9.0. The vault format does not change. Built with Temurin 25.0.5 (`.sdkmanrc`).

SECURITY:
- Unlocking a locked workspace asked only for the master password, also for a database opened with a master
  password and a key file: the key file was neither asked for nor read, so it protected an open database only until
  its first lock. Unlocking now asks for the same factors as opening, the master password, the key file read from
  the disk again, or both, and refuses a missing or different key file. A database opened with a key file only can
  be unlocked again; it could not be unlocked at all before (#880, GHSA-px49-m539-22h8).
- The "Properties" tab of an entry showed every value in clear, also one marked as protected: the 24 words of a
  lethenon wallet kept in the vault (since 8.14) and a custom field KeePass protected (the mark is kept since 8.6).
  It now shows a protected value as `********`, the same for every value; the edit dialog opens it masked, and its
  `***` button shows it on request, as for the password of an entry. Renaming a protected property in the dialog
  dropped its protection, so it was then also exported unprotected; the protection now follows the new name
  (GHSA-7qfp-94gw-vp62).
- Opening a database, and importing an obfuscation rule table, admitted on top of the application's own types the
  standard types of the XML library underneath (XStream), which no such file holds: files, URLs, classes, reflection
  members, exceptions and collections and maps beyond the ones these files use. Both readers now start from nothing
  and admit exactly the types their files hold; a file naming any other type is refused before that type is built,
  with the type's name in the message, and stays as it was. The databases the published releases wrote, which the
  compatibility tests open, still open with the same content (#848, GHSA-f4g8-6wjr-5hch).

ADDED:
- the lethenon wallet's restore and its backup check take the 24 words in 24 numbered fields, in the order of the
  backup sheet, instead of one text area. A phrase pasted into any field fills all 24, the numbers of a backup sheet
  read away; a word that is not in the word list is marked and named as soon as its field is left, not only when the
  form is sent (#804)

CHANGED:
- build only: `make verify-installer PREVIOUS=<last release>` checks the installer after its checksums are written, as
  release-workflow.md step 5 asks. It checks size, archive and checksums, then the application jar out of the pack
  and its version, the signature and a signer equal to the previous release's, the class major, the mystic-crypt
  classes against Maven Central, the plugins, the jar tests, and a start. Each check says ok or FAILED, one that cannot
  run is FAILED, and any failure fails the run. `INSTALLER=<file>` checks the file downloaded from the release. The
  extraction from the installer's pack is shared with `scripts/fetch-release-jar.sh` (#793)
- build only: Temurin 25.0.5 is the JDK the repository builds with (`.sdkmanrc`, #764). The sdkman broker answered 404
  for its identifier on 2026-11-07, so a machine without it installed builds with its own `JAVA_HOME`; CI takes JDK 25
  from setup-java
- build and tests only: the unit tests' working-tree files - `.sdkmanrc`, the `Makefile`, `src/main/izpack`, the build
  files, the end-to-end sources - are inputs of the `test` task (#797). A change to one of them alone came back from
  the cache green, on CI and in the release gate's first phase, and only the gate's forced run showed the failure
- the lethenon wallet says what to look for when 24 words do not fit: the backup check reads "The words do not match
  this wallet. One is wrong or two are swapped. The date of the last successful check stays.", and a restore whose
  words fail the checksum reads "These 24 words do not give a wallet: one is wrong or two are swapped. Compare them
  with your note, in order." The German texts say the same (#804)
- words pasted into the word fields of the lethenon wallet's restore or backup check are taken off the clipboard
  once they are in the fields, so the 24 words do not stay where every other program can read them. Only what was
  pasted is cleared: something copied to the clipboard since is left alone, and a drop does not touch it (#804)
- build only: pull requests land on develop as one squash commit each, subject = pull request title with its
  number; a user-visible change brings its CHANGELOG entry as a fragment under changelog.d/ in the same pull
  request, and the release assembles the fragments with scripts/assemble_changelog.py. The squash pilot of
  2026-11-11, limited to this repository until the maintainer decides for the family
- mystic-crypt 13.10 and crypt-data 13.3: the command line gains `--passphrase-file` and answers
  every unhandled failure with one `error:` line and exit 2, bcrypt refuses a password of more
  than 72 UTF-8 bytes instead of silently hashing only the first 72, inverting plain obfuscation
  rules works again, the libraries' artifacts build reproducibly, and the runtime class path
  carries no pre-release any more: the jaxb-api 2.4.0-b180830.0359 build left with
  crypt-data 13.3 (#841)
- lethenon 0.9.0: the library can offer the words of the list that begin with what is typed, which
  the wallet window does not use yet (#804); the command line distribution of the chain ships no
  pre-release any more, and its archives build reproducibly; no chain format change
- The application's jars no longer name the machine they were built on: the manifest carries
  `Build-Jdk-Spec: 25` instead of the JDK's vendor build, the operating system with its kernel version
  and, in a release, the moment of the build, so two builds of the same commit can be compared byte
  for byte (#920)

FIXED:
- the checksum plugin loads a `.sha512` file (#796). It loaded checksum files only up to 128 bytes, the length of a
  SHA-512 hash alone, so a `.sha512` file as `sha512sum` writes it, with the file name after the hash, was refused as
  "Given checksum file is invalid", the one published with each release of this application among them; a `.sha256`
  file was refused the same way once the file name had more than 61 characters. It now takes up to 8192 bytes, one
  line in the coreutils or the BSD form with a name as long as a path may be
- the 24 words of a wallet restore and of the backup check are read as people paste them from the backup
  sheet: numbered (`1.`, `1)`, `01`, `1:`), with commas or non-breaking spaces, in any case (#802); 8.14
  refused the numbered paste as 48 words. The plugin ships lethenon 0.8.1, whose `SeedPhrase.parse` reads
  these forms (lethenon#286), and an answer of the backup check pasted with its number is the word it names
- a save keeps the previous database as a sibling `.bak` file until the new file was opened successfully once,
  so a new file that turns out unreadable later no longer takes the previous state with it; a failed open leaves
  the backup as the way back (#847). The save itself stays atomic, as #38 made it
- creating a new database no longer writes over an existing file without asking: **New...** in the sign-in
  dialog and **Browse...** in "Create your master key" ask first, as the toolbar's **New application** has since
  #300, and No leaves the file as it was (#878). Until now OK in "Create your master key" wrote an
  empty database over a vault picked there, and the sign-in that followed removed its backup
- "Create your master key" compares Repeat Password with the master password: OK stays disabled while the two
  differ, and the repeat field is marked with "The two passwords differ" once it is as long as the password or is
  left. Until now the repeat was never read, so a typo in a new master password went into the database unnoticed,
  and the database could not be opened at the next start (#879)
- **Cancel** in "Edit Crypt Entry" leaves the entry as it was (#881). The dialog changed the entry while the user
  typed, so Cancel kept the typed title, password, user name, URL, notes, attachments and properties, and the next
  save of any other change wrote them into the database; a password cleared and cancelled was saved as cleared. The
  dialog now works on a copy, OK takes it onto the entry, and Cancel overwrites what was typed
- the key generation window no longer empties a file it fails to write (#882). **Save private key** pressed
  before **Generate keys** left the chosen file at 0 bytes without a word, and every save button replaced an
  existing file without asking, so an existing private key could be lost. The save buttons now wait for a key
  pair, every key is encoded before its file is opened, and an existing file is replaced only after the question
  "Replace this key file?" for a private key, "Replace the existing file?" for a public key or a certificate
- after the workspace is unlocked, **Save** is offered again when changes from before the lock are still unsaved
  (#913). The menu entry and the toolbar button stayed disabled until the next edit, although the unlock prompt
  said that unsaved changes were waiting; only the question at Close or Exit could save them
- after **Cancel** in the unlock prompt, **File > Unlock workspace...** opens the prompt again (#889). The lock
  entry was disabled while the workspace was locked and nothing else brought the prompt back, so after one Cancel,
  also in front of the automatic lock, changes made before the lock could only be discarded
- Repeat Password in "Create your master key" and the unlock prompt compare the typed secrets in constant time,
  without copies, as #879 asked; they compared with `Arrays.equals`, whose time depended on where the two differ
  (#916). The answers are the same as before
- the installer no longer ships org.json 20231013, which is open to a denial of service through
  unbounded numeric strings in `JSONTokener` (GHSA-ghc9-756g-vrcv): a dependency constraint raises
  it to the patched 20260719 until json-extensions brings the fix itself, and the dependency floor
  tests hold the line (#907)
- the password-hash window's bcrypt length rule comes from the library alone: mystic-crypt 13.10
  refuses a password of more than 72 UTF-8 bytes in hashing and verifying itself, the window adds
  only the way out (Argon2id or scrypt) to the message, and the removed own guard can no longer
  drift apart from the library's (#903)
- Operated Obfuscation: the "< Disentangle" button turns an obfuscated text back again. It went
  through a deprecated library path that threw with 13.9 and answered a wrong text with 13.10; it
  now uses the same method the command line's disentangle uses, so window and command line give
  the same answer (#884)
- Certificate wizard: the extensions entered in their step reach the certificate. Add, Edit and
  Delete write the table into the model, so a key usage, a subject alternative name or basic
  constraints entered there are in the certificate Finish writes, with their critical flag, instead
  of being silently left out (#887)
- Sign-in, New...: when the file is changed with Browse... in "Create your master key", the
  sign-in dialog shows and opens the file the database was written to, instead of selecting the
  first, empty pick whose sign-in fails (#890)
- lethenon plugin, build check only: the zip test reads a SNAPSHOT jar name correctly instead of
  failing on a correct NOTICE.txt (#926)
- the broken make target that installed development plugins into the real profile and then failed
  is gone; the development build starts with its own profile, and the installed release keeps its
  plugins to itself (#918)
- the merge script reaches GitHub through the REST API alone, so a cloud session can merge a pull
  request the same way a desktop does; before, its GraphQL calls were answered with 403 there
  (#872)
- build checks only: the three lethenon node tests wait until the test node answers a genesis
  request before asking it, so a starved machine no longer fails them on the protocol read
  timeout (#657)
- build checks only: a UI test that waits for a window that never appears fails naming the window,
  instead of a nameless NullPointerException out of the component finder (#575)
- A key file that is not there (moved, deleted, on a drive that is not connected) is named when opening,
  saving and unlocking, and nothing is created at its path any more: an empty file and its directory used to
  appear there, which kept the real key file from being put back. A save keeps the changes open until the key
  file is back. Unlocking reads the key file the way opening does, so a DER key file that opens a database
  with its key file alone also unlocks it (#937)
- the help buttons of the sign-in dialogs open the wiki pages that exist; they pointed at pages
  renamed in 2023, and a build check now keeps every wiki link in the sources against the pages the
  wiki mirror publishes (#868)
- A database with a master password and a key file reads its key file as PEM only, and the dialogs that create
  and open one now say so: a DER key file chosen there is named and not taken, and OK waits for a PEM one. Before,
  OK went ahead and the creation failed without a word, the sign-in with a message about the password. A
  database with its key file alone keeps taking PEM and DER (#943)
- the Help buttons of released versions 8.1.1 through 8.14 land on redirect pages again instead of
  the "create this page" editor: the wiki keeps Help:-create-new-mystic-crypt-database and
  Help:-open-existing-mystic-crypt-database, and the mirror maps their Windows-safe source names
  (#950)
- A new database whose first write fails in "Create your master key" is reported with the file and the
  reason, the dialog stays open for the corrected input, and no empty database file is left where the
  new one was to be written. A file with content is never removed (#944).
- Obfuscate > and < Disentangle in the Simple Obfuscation window say that the rule table is empty
  and what to do, instead of doing nothing (#891)
- The **Plugin settings** tab shows what a plugin says about each of its settings: resting the mouse on a
  row shows the plugin's own explanation of that setting as its tool tip. The explanations were written
  by every plugin and never shown (#886).
- asking for the Console while one is open brings the open console to the front; a second console
  no longer takes over the captured standard streams, so closing hands System.out and System.err
  back correctly (#892)
- The key generator's setting `default.algorithm` takes only the six algorithms its window offers, and
  any other value starts the window on RSA. A stored name such as `DSA` used to open the window on an
  entry its dropdown does not list. The setting's description now names EC as well (#894).
- The tooltip of the disabled **Save checksum** button comes from the checksum plugin's own bundle. The
  key was missing there, so the text could not be translated (#896).
- the General tab no longer offers a Language choice that nothing reads; the value stored up to
  8.14 stays in the settings file and returns with the i18n work (#885, #150)
- a --cli run no longer prints the three "No SLF4J providers" warnings, and the verbose switch
  finally works: -Dmystic.crypt.ui.cli.verbose=true turns the debug lines on (to standard error,
  piped output stays clean), without it only warnings and errors come (#893)
- Choosing the file of a new database (**New...** in the sign-in dialog, **Browse...** in "Create your
  master key", **New** in the menu) no longer creates it empty at once. The file is written by **OK**,
  and **Cancel** leaves the disk as it was instead of an empty file a later sign-in offered as a
  database (#952).
- the merge script judges each check by its newest run on the pull request's head, as branch
  protection does; a check that ran again green after a corrected pull request text no longer
  blocks the merge with its older red run (#970)
- a GitHub call that fails while the merge script waits for the checks no longer ends the merge:
  the script names the failure and looks again, and at its time limit it still refuses rather than
  merges (#971)
- after a merge, the merge script asks about the merged branch again before it says the branch is
  still there; GitHub answers for a deleted branch for a moment, and the note sent whoever merged to
  delete by hand a branch that was already gone (#974)
- build only: make merge-pr judges a check by its newest run of the same app AND name, so a run
  another app posts under a required check name can no longer hide the real result (#976)
- The file encryption window and `--cli decrypt` open each other's files (#877). The window now
  also opens what `mystic-crypt encrypt` writes, as a file or as a text, and the older layout it
  wrote first; `--cli decrypt` opens a file or a text from the window. What each side writes is
  unchanged. Before, the window refused a file from the command line with "the marker is
  missing", and `decrypt` either refused a window file or spent minutes on it before it reported
  a wrong passphrase.
- A successful `--cli` run writes nothing to standard error any more (#986). With the plugins
  installed it wrote two lines for every plugin starting and stopping, 56 for the shipped ones;
  without them pf4j's warning that the plugins directory was missing. `-Dmystic.crypt.ui.cli.verbose=true`
  brings the plugins' messages back. Warnings and errors about the call, and what a command reports
  on standard error itself, such as `encrypted 29 bytes to notes.txt.enc`, still show.
- The command line (`--cli`) runs on mystic-crypt 13.11: `sign` reads a DER private key of every
  family, Ed25519, ML-DSA and SLH-DSA included, where it ended with exit code 2; `convert` reads an
  RSA private key in PKCS#1 DER, the form `openssl pkey -outform DER` writes; and `encrypt` refuses
  an empty passphrase instead of sealing a file that opens for anybody (#993).
- after an update every plugin runs the code of the new release: a plugin directory unpacked by the release before
  kept that release's classes whenever it was younger than the new zip, because the zip carries its build time and
  only a newer zip was unpacked. The application now unpacks a plugin zip again whenever its content differs from
  what its directory was unpacked from, and once more for every directory 8.14 or earlier left (#998).
- after an unlock, also after the automatic lock, after opening a second database, after closing and
  opening one again and after a sign-in cancelled at the start, the Plugins menu offers every plugin
  that needs a vault again; until now its entries stayed greyed out until the application was
  restarted (#1006)
- the silk icons the application ships are credited as their license asks: NOTICE.txt in the
  installation directory names Mark James, the icon set, its page and its license (Creative Commons
  Attribution 2.5), and Help > Info shows the credit with links to the page and the license. The
  notice also names the Apache-2.0 libraries the application jar carries without a license file of
  their own, and carries the license text (#1007)

KNOWN ISSUES:
- lethenon plugin: **Send LETH** asks for the main network's confirmation only for the wallet of the vault, not for a
  wallet file chosen in its place. No LETH of real value exists before the main chain starts, and this is to be done
  before it does; #978 stays open for it.
- The sign-in dialog remembers one key file for all databases: choosing another database there leaves the key file
  of the database signed in last, so the sign-in is refused until the right key file is chosen. 8.14 behaves the
  same; #997 stays open for it.
- Locking the workspace empties the clipboard, so that a password copied before the lock does not outlive it
  (since 8.14). A password copied before locking can therefore not be pasted into the unlock prompt: copy it again
  after locking, then Ctrl+V works. The prompt does not say so yet; #1001 stays open for that.
- The bundled library iText 5.5.13.6 is licensed under the AGPL-3 and is not used. It is removed in 8.16; #1013 stays
  open for it.

Version 8.14
-------------

The release that opens again what 7.x wrote and what 8 wrote with a key file (#624, #650), keeps a Lethenon wallet in
the vault (#671), gives plugins a narrow access to the open vault (#675), and measures the vault format across every
release since 7.2 with the entries where the application keeps them (#757). The vault format does not change. Built with
Temurin 25.0.4 (`.sdkmanrc`).

SECURITY:
- "Generate password" and the serial number of a new certificate draw from `SecureRandom` directly instead of through
  randomizer, a library for test data (#658, GHSA-qxx5-r8qx-vj98). The password keeps its character sets and its length.
  A serial number now has 159 random bits, positive and at most 20 octets, as RFC 5280 asks. randomizer is no longer a
  dependency of the application. A constraint holds the copy that roboter and swing-components still bring at 10.7
  (#755) instead of their 10.1, whose generator is seeded with the current time, and a test holds that floor
- the tests run with assertj-core 3.27.7 instead of the 3.17.2 that assertj-swing brings, which has an XXE
  (GHSA-rqfh-9r24-8c9r, #692); nothing of it ships
- the installer carries jsoup 1.23.2 instead of 1.22.2 (#688, two advisories), which IzPack 5.2.7 puts into it. The tool
  that builds the installer no longer pulls tika-parsers and bouncycastle, which it does not need for this installer,
  and takes fixed versions of tika-core and commons-lang3: 61 Dependabot alerts on the build's side gone, the installer
  otherwise the same
- randomizer 10.1 is asked for by nothing any more (#682): swing-components 10 brings no randomizer, and
  swing-tree-component 3.3 brings roboter 3 with randomizer 10.7. The application ships 10.7; the constraint and the
  floor stay as a second guard
- jettison 1.5.7 instead of 1.5.1 in the installer (#684): xml-extensions 8.2 brings it through xstream-extensions 1.1,
  and 1.5.1 has four high advisories (GHSA-x27m-9w8j-5vcw, GHSA-grr4-wv38-f68w, GHSA-7rf3-mqpx-h7xg,
  GHSA-q6g2-g7f3-rr83). No code of the application reaches jettison; a constraint holds it until xstream-extensions
  brings a fixed version (astrapi69/xstream-extensions#15), and a test holds the floor 1.5.4

ADDED:
- a release key plugin (#644, the first stage of #642): with a vault open, "Plugins > Release Key > Key Status" shows
  what a GnuPG home holds - every key with its use, algorithm, creation and expiry, whether its secret part is in the
  home or offline, and whether gpg keeps a revocation certificate that really revokes the primary key. It reads
  `~/.gnupg` (or `GNUPGHOME`, or the home named in its settings) through mystic-crypt's `GnuPgHome`, which reads with
  Bouncy Castle's OpenPGP readers, never runs gpg and never writes a byte there; the command line's `release-key status`
  reads the same way. Set the release key's fingerprint in its settings and it shows that certificate alone. The plugin
  brings no library of its own: Bouncy Castle's OpenPGP module comes with mystic-crypt
- plugins reach the open vault through a narrow access of their own (#675). A plugin that declares a
  `VaultAccessContribution` gets a `VaultAccess` bound to a marker in its own namespace: it reads only the entries that
  carry that marker, as copies that share no array or attachment with the vault, adds, changes and removes only such
  entries, and refuses by itself while no vault is open, while it is locked and while it is read-only. Plugins hear that
  the vault is closing before it is locked or closed. The Lethenon plugin's wallets are the first to use it (#680)
- the host hands a plugin an entry's custom properties together with the names of the protected ones
  (`VaultEntryProperties`, `bf90dd46`), so a plugin can keep a value protected as a KeePass import keeps one (#389). The
  Lethenon plugin keeps a wallet's words in such a property, and a test holds that they stay protected through a KDBX
  export and back
- a Lethenon wallet lives in the vault (#671, `docs/decisions/lethenon-wallet-in-vault-2026-10-30.md`): the wallet,
  sealed with its own wallet password, is an attachment of a vault entry, marked `lethenon.wallet`, with its network and
  its public address beside it. The plugin creates one, takes over a wallet file (the file is only read, deleting it is
  left to you), restores one from its 24 words, exports the sealed file to a place you pick (never over an existing
  file, with its SHA-256) and unseals it in memory for one action at a time; nothing of an unsealed wallet is kept. The
  24 words are shown once and never stored, unless you choose to keep them in the vault as a protected field. A plugin
  reaches only the entries marked as its own (#675), and a KDBX export keeps the attachment byte for byte
- the wallet window, the way into the Lethenon plugin (#680): "Plugins > Lethenon > Wallet" shows the wallets of the
  open vault; with none yet, the three ways in - create, take over a wallet file, restore from 24 words, where a word
  that is not in the list is named with its position. The overview shows the wallet's network and its whole address,
  with a button that copies it. When the vault locks or closes, the window overwrites the words and passwords it shows
- a backup assistant in the wallet window (#690): the 24 words once, then three of them asked at random positions, then
  the sealed wallet file to a place you pick. "Check my backup" takes all 24 words from your note and says whether they
  are this wallet's; the day of a check that passed is recorded, and the overview reminds you while no check is recorded
  or the last one is older than 180 days
- a network badge in every Lethenon window (#697): TESTNET, MAIN NETWORK or NETWORK UNKNOWN, top right, for the wallet
  the overview shows, and in the overview a note on what the network means: on the main network LETH has real value and
  a transfer cannot be taken back
- the balance in the wallet overview (#700), read from the chain file without the wallet password: the entry carries the
  public key of the wallet's ML-DSA-65 account beside its address, so both accounts are read; an older entry gets it the
  next time it is unsealed. Payments to the wallet's one-time destinations need the password to be found: "Check
  incoming payments" asks for it, keeps nothing, and until then the balance says it is without them
- "Send LETH" sends from the wallet in the vault (#704). On the main network it first asks, naming the amount, the fee,
  the whole recipient and that the transfer cannot be taken back, with "Cancel" as the default; for an entry that names
  no network it asks which network the wallet is on
- "Mine a Pun", "Sweep One-Time Payments" and "Run a Node" take the wallet in the vault as well (#706), through one
  shared wallet row; "Before you start" moved under "More ... / For Operators", and the plugin's menu has German names
  (#708)
- one way to show a failure in every Lethenon window (#710, #712): the cause in one sentence, what to do in one
  sentence, and the technical reason under "Show details", closed at first; the answer is hidden while a failure shows,
  and the window wraps instead of widening. A wrong wallet password, a chain that is not in order and a missing chain
  file have their own sentences. A declined chain conversion or a transfer cancelled before signing is your decision,
  not a failure, and stays in the status line
- a warning when a wallet entry's address is not the address of the wallet in its attachment (#716), on every unseal:
  both addresses, what a payment to the recorded one means, and that nothing was changed, with "Close" as the default;
  "Use the wallet's address" replaces it only after a second question that names the old and the new address. The action
  goes on with the wallet the password opened
- the wallet file field of the signing windows stays for use without a vault wallet and says so (#718): while no wallet
  of the vault is chosen in "Wallet", a note under it says the wallet comes from this file; with one chosen, both are
  gone

CHANGED:
- the runtime dependencies at their newest patch and minor release (#755): pf4j 3.16.1, flatlaf 3.8, gson 2.15.0 and
  guava 33.8.0-jre. The catalog now also names what the application already shipped through other libraries: crypt-api
  10.3, crypt-data 13.2, jackson-databind 2.22.4, randomizer 10.7 (the constraint of #658) and batik 1.20
- the application ships commons-collections4 4.6.0 instead of 4.5.0-M2, a milestone, which 8.12 and 8.13 carry (#751):
  silly-collection 28.3 and swing-base-components 5.2.1 bring the release, and a floor in `RuntimeDependenciesTest`
  holds it, on the class path and in an application jar under test
- the application ships silly-io 4.0 and file-worker 20.0 (#720), with their data-loss fixes: a dot in a directory name
  such as `~/.cache` or `~/.config` is no longer taken for an extension, so a renamed file keeps its directory
  (astrapi69/silly-io#9, astrapi69/file-worker#37), binary files are copied byte for byte, and a copy onto the file
  itself is refused (astrapi69/file-worker#45, #73). The application calls none of these methods itself; floors in
  `RuntimeDependenciesTest` hold the versions, and tests run the vault and the configuration directory below a directory
  with a dot in its name
- the installer's information page is a page of its own, written for installing (#640): the Java it needs, what is
  installed where (the application, the desktop entry, the command-line tool, the plugins), what to do before an update,
  and where to read more. It used to show the project's README as raw Markdown. The page is also what goes into the
  installation directory, as `installation.html`, in place of `README.md`
- Spotless writes and checks the license header on every Java source of the build, instead of the license plugin, whose
  checks were disabled and which brought plexus-utils 2.0.6 and spring-core 3.1.3 into the build classpath, the source
  of 11 Dependabot alerts (#686). 18 sources get the header they lacked; headers in another wrapping, and NetBeans
  template remarks below them, take the one form
- lethenon 0.8.0 (#671), for the wallet in the vault: a wallet as bytes, which the vault entry's attachment holds
  (astrapi69/lethenon#258), and the check whether a word is in the BIP-39 list (astrapi69/lethenon#261), which names an
  unknown word with its position when you restore or check a backup
- mystic-crypt 13.9 (#664). Its salts, GCM nonces, IVs and generated passwords come from `SecureRandom` directly, and it
  no longer brings randomizer along at runtime. It overwrites every working copy of secret material it makes, among them
  the ones the vault, lock and sign-in paths go through. A secret passed to `--cli` as an argument now prints a warning;
  the `-stdin` option beside each one is the way to pass it. The vault format does not change
- build only: Gradle 9.8.2 (#722), its wrapper jar checked against the published `gradle-9.8.2-wrapper.jar.sha256`.
  `--warning-mode all` names one deprecation, `Configuration.setVisible(boolean)` from the IzPack plugin 3.2, its latest
  release, which stays until a release of it fixes that
- build only: IzPack builds the installer with tika-core 4.2.0 and puts jsoup 1.24.1 into it (#756, both held by the
  constraints of #688); the build plugins Spotless 8.11.0, versions 0.67.0, Lombok 9.8.3 and version-catalog-update
  1.1.2. Spotless formats nothing differently, and the installer carries the same files as before apart from jsoup's
  classes
- build and tests only: every test task of the host and of each plugin build gets its display, and the check that every
  test class left a result, from the Gradle plugins `io.github.astrapi69.own-display` and
  `io.github.astrapi69.test-results-complete` 1.0 (astrapi69/own-display-gradle-plugin, on Maven Central) instead of
  from this repository's copies, which are gone: `gradle/own-display.gradle`, `gradle/test-results-complete.gradle`,
  `scripts/e2e-harness.sh` and `scripts/hold-display.sh` (#741, #599). `make test-e2e` and `make test-e2e-demo` call
  Gradle directly; the demo still runs on the current display, through `E2E_USE_CURRENT_DISPLAY=1`
- build and tests only: every UI test waits until the application's start has reached a step - begun, sign-in dialog
  shown, completed - instead of for a window to appear within some seconds (#522), and a component lookup that finds
  nothing says so instead of failing inside AssertJ Swing's printer (#484). The steps are counted by `StartupSignal`,
  the one part of this in the application: in memory, and only while the system property
  `mystic.crypt.ui.startup.signal` is `true`, which only the test support sets. In normal operation it counts nothing,
  and it opens no port, writes no file and reads no environment variable: its class calls nothing but
  `Boolean.getBoolean` and `AtomicInteger` (`javap -c -p`)
- build and tests only: the format measurement's writer calls an old release through the overload its arguments fit
  (#788). It took the first method of the name and the parameter count, in the order `Class.getMethods()` does not
  promise, and the application jar of 8 has three of `initializeTreeNodeWithTreeElement` with three parameters: the
  vault 8 writes with a password was "not written" in 3 of 12 runs on JDK 25.0.4, and so in one run of the
  measurement of 8.14. With the fix, 24 of 24

FIXED:
- an entry's `toString` no longer prints its attachments (#740). It carried the content of every attached file byte for
  byte, since 6.1, against the rule that no model bean prints a secret (#388). No path is known that hands it outside
  the application; a test now holds the rule for attachments too
- "Generate password" draws spaces when "White space" is chosen (#670). The space was dropped whenever neither "Minus"
  nor "Plus" was chosen too, and "White space" alone failed. With no set chosen at all, the generator now says so and
  stays open
- a vault that 7.x wrote opens again (#624). Since 8.1.1 it did not: it names the class of its groups and the class of
  its attachments by the packages they had before, and the sign-in said "Password is not valid". Both names are read as
  today's classes - a name each, no new type, the types a vault may hold stay those of 8.12 (GHSA-w87j-p568-fr6v) - and
  the next save writes today's names. Measured with vaults that the 7.2 and 7.3 application jars wrote through their own
  save path, opened through the sign-in with every group, entry, attachment and property, and saved again. The same
  mapping opens a vault that 8 wrote with a password and an attachment, which 8.12 and 8.13 refuse for the class of the
  attachment ("CannotResolveClassException: io.github.astrapi69.file.create.FileContentInfo", measured by
  `scripts/compat/measure-vault-format.sh`)
- a database that decrypts but whose content cannot be read is no longer reported as a wrong password or a wrong key
  file (#624): the sign-in says "Database not opened" and names the reason, such as a type this version does not know
- a vault that 8 wrote with a key file opens again (#650), with the key file alone and with a password and the key file.
  Since 8.1.1 it did not, and the sign-in called the right key file not valid: 8 encrypted the content behind the key
  with plain AES and the password layer with `PBEWithMD5AndDES` and a fixed salt (mystic-crypt 9), and 8.1.1 read only
  AES-GCM and a salted PBE. Both are read again, and the next save writes the current format. A wrong key file is still
  called not valid; a key file that opens the key of a database whose content is in no known format no longer is: the
  sign-in says "Database not opened" and names the reason. Measured with vaults the application jar of 8 wrote through
  its own save paths, opened through the sign-in with every group, entry, attachment and property, and saved again; the
  same holds for vaults that 7.2 and 7.3 wrote with a key file, measured by `scripts/compat/measure-vault-format.sh` and
  not kept as fixtures
- the checks of the vault format across releases compare the entries where the application keeps them, in their groups
  (#757). They kept the entries in a field no code of the application fills, so a version that lost a user's entries
  while opening another release's vault would have passed them. Measured by a counter-run: with this build made to drop
  every group's entries on opening, the old checks stayed green and the new ones failed
- the application jar names the version of every library it carries, one line `group:artifact=version` in
  `META-INF/mystic-crypt-ui/runtime-versions.txt` (#769), written from the same resolved artifacts the jar is packed
  from. The check of what an installer ships reads a library's version there, and where the jar also holds the library's
  `pom.properties`, both must agree. The family's libraries carry no `pom.properties`, so on the first 8.14 installer
  the check could not read randomizer, silly-io and file-worker at all; compared class by class with Maven Central, they
  were 10.7, 4.0 and 20.0
- the application jar carries no module descriptor any more (#771). Packed from 145 jars, 69 of them with a
  `module-info.class`, it kept the first one, swing-tree-component's, and said it was the module
  `swing.tree.component.main`, and pf4j's under `META-INF/versions/9`. It is started with `-jar` and `-cp`, where a
  descriptor is ignored, so nothing changes when it runs
- one copy of every class of the family's libraries (#774): visitor 6 and state 6, the artifacts visitor-pattern and
  state-pattern were renamed from, are no longer on the class path beside them. Both pairs carried the same classes with
  other bytes, and the class path order decided which ran: visitor 6's four, older than what gen-tree is built against,
  and state-pattern 7.1's seventeen. The application declares visitor-pattern 7, which gen-tree's API needs
  (astrapi69/gen-tree#22), and leaves out state 6, which swing-components 10 still asks for
  (astrapi69/swing-components#50). Nothing calls a member only the dropped copies had, measured in the bytecode of the
  application, its plugins and every library
- the `LICENSE.txt` in the application jar is the application's own again (#773). The libraries are packed first and
  the first copy of a path stays, so the one that stood there was swing-components', its template with the year and
  the name still unfilled. The jar also no longer carries `license-header.txt` (#777), a build file of the family's
  libraries
- the application jar carries the licence and notice files of every library it is packed from (#779), each under
  `META-INF/third-party/<group>/<artifact>/` as the library carries it: 161 files of 134 libraries. The libraries share
  these paths, 27 of them carry a `META-INF/NOTICE` in eight different texts, and the jar kept one copy of each path,
  the first library's, so the notices of Jackson, Batik, Apache Commons and others were not in what the installer ships
- the service files in the application jar name the providers of every library (#776), merged one file per service.
  The jar kept the first library's copy, so a `ServiceLoader` on it found jackson-dataformat-xml's `XmlFactory` as the
  only `JsonFactory` and `XmlMapper` as the only `ObjectCodec`; now it finds jackson-core's, jackson-dataformat-yaml's
  and jackson-dataformat-xml's of both. Nothing of the application or its libraries loads either service today, so
  nothing changes when it runs
- the manifest of the application jar says `Manifest-Version: 1.0`, the version of the manifest format, where it gave
  the application's version, and no longer carries a `Name` in its main section, where it belongs to no entry (#783).
  The application's version stays in `Implementation-Version`, which the info dialog reads
- the application jar says `Multi-Release: true` (#785). No installer had it since 7.2, the first that ships the
  all-dependencies jar (`1dd5b9c1`), measured in the application jars of 7.2 to 8.13. So the JVM never read the
  `META-INF/versions` classes of its libraries: 107 of them since 8.7, with no class of their name outside it. The
  libraries ran their Java 8 code, where the tests, with each library a jar of its own, run the other. BouncyCastle
  offered no `javax.crypto.KEM` or `javax.crypto.KDF` and made Ed25519 keys that are no `EdECPublicKey`, and FlatLaf had
  no multi-resolution images. No function of the application failed:
  - no code of the application, its plugins or its libraries names a provider for these or calls `javax.crypto.KDF`
    (their bytecode); BouncyCastle is added after the JDK's providers, and with the jar with or without the attribute
    the JDK serves ML-KEM (SunJCE) and Ed25519, Ed448 and X25519 (SunEC)
  - with the 8.14 jar without the attribute as the whole class path, the end-to-end suites passed, 221, 38 and 17
    tests, the same as with it: among them the ML-KEM and hybrid exchanges (`KemDemoPluginUiTest`,
    `KemHybridPluginUiTest`), the certificate wizard, whose Ed25519 branch asks for an `EdECKey`
    (`CertificateWizardUiTest`), and lethenon's one-time addresses, which blind an `EdECPublicKey`
    (`LethenonPluginUiTest`). Of the unit suite 821 of 830 passed both ways; the nine others look for each library as a
    jar of its own
  - no test covers FlatLaf's images on a HiDPI screen. At a UI scale of 2 the sign-in dialog is the same to the pixel
    with or without the attribute; the icons FlatLaf scales, of disabled components and of its own title bar, are not
    in it

FORMAT:
- the vault format does not change. Every vault that 7.2, 7.3, 8 and 8.1.1 to 8.13 wrote, with a password, with a key
  file or with both, opens in 8.14 with every group and entry as written, 51 of 51, and a vault 8.14 writes, any of the
  three ways, opens in 8.12 and in 8.13 the same. Each vault was written by that release's own save path, with its
  entries in their groups, and what was read was compared field by field with what was written: the text fields, the
  expiry date, the custom property with its value, the attachment by the sha256 of its content
  (`scripts/compat/measure-vault-format.sh <empty directory>`, #757, run on the release commit with its
  `withAllDependendiesJar`; the jars from the installers on the release pages, checked against their published sha256;
  7.2, 7.3, 8 and 8.1.1 publish none and were taken unchecked)
- the FORMAT statements of 8.12 and 8.13 hold, now measured with the entries: they had been measured with the entries in
  a field the application does not read (#757). Measured again by the same script: the vaults of 8.1.1 to 8.11 open in
  8.12 with every entry as written, the vault 8.12 writes opens in 8.6 to 8.11, and the vaults 8.1.1 to 8.12 wrote with
  a key file open in 8.13 with every entry as written
- what 8.12 and 8.13 refuse and 8.14 opens: a vault that 7.2 or 7.3 wrote with a password, for the class of its groups,
  and one that 8 wrote with a password and an attachment, for the class of the attachment (CannotResolveClassException,
  #624); every vault that 7.2, 7.3 or 8 wrote with a key file, alone or with a password, for its content
  ("AEADBadTagException: Tag mismatch", #650)
- `./gradlew test --tests '*TheEnvelopeMoveKeepsTheVaultFormatTest'` with `-PenvelopeMoveRelease=8.12` and `=8.13`: in
  both directions every entry as written, in the groups

Version 8.13
-------------

The release that reads a vault opened with a key file only as the types such a file holds (GHSA-xp4c-rpcx-hw5c), through
mystic-crypt 13.8 (GHSA-87j9-xjf5-f387). **Update to 8.13.** It also removes resource-viewmodels and the Spring Boot Web stack
that came with it (#639). The vault format does not change. Built with Temurin 25.0.4 (`.sdkmanrc`).

SECURITY:
- **Update to 8.13.** Opening a vault with a key file read the file with Java serialization, without a filter, before
  anything was decrypted. A crafted or replaced vault file chose which classes of the application were built while it
  was opened (GHSA-xp4c-rpcx-hw5c).
  - 8.13 ships mystic-crypt 13.8, which reads such a file through an allow-list of exactly the types it holds, with
    limits for depth, references, array length and size. A file that names any other type is refused before that type
    is built.
  - There is no separate fix for 6.x or 7.x; users of these versions update to 8.13, which requires JDK 25.

CHANGED:
- mystic-crypt 13.8 (GHSA-87j9-xjf5-f387). It brings Bouncy Castle's OpenPGP module, bcpg 1.86, for the GnuPG home
  reader that the release key plugin will use (#642). Bouncy Castle itself stays at 1.86.
- resource-viewmodels is gone (#639). Declared since 2022 and used by nothing, it brought Spring Boot Web along: Spring,
  an embedded Tomcat 9.0.63 and logback 1.2.11 sat in the application, never started, and carried 87 of the open
  Dependabot alerts on what the application ships. It took the runtime class path from 171 libraries to 145; with bcpg,
  8.13 ships 146. Logging does not change: the application logs through java.util.logging as before, and the
  libraries' Log4j API and commons-logging calls take the route they took, now through log4j-to-slf4j 2.26.1, declared
  on its own (log4j-api 2.18.0 to 2.26.1, slf4j-api 2.0.6 to 2.0.17).
- jackson-databind stays at 2.22.4, as in 8.11 and 8.12.

FORMAT:
- The vault format does not change. Vaults that 8.1.1 to 8.12 wrote with a key file open in 8.13. This was measured with
  a vault written by the application jars of 8.1.1, 8.5, 8.10 and 8.12, taken from their installers.
- Two older kinds of vault open neither in 8.12 nor in 8.13, for reasons that predate this release:
  - a vault that 8 wrote with a key file, because 8.1.1 changed the encryption of the content; it gets an issue of its
    own after this release;
  - a vault that 7.x wrote (#624, which moves to the next release).

Version 8.12
-------------

The release that narrows what opening a vault and importing an obfuscation rule table build from their files: each
reader builds only the types its file holds (GHSA-w87j-p568-fr6v, the advisory the notes of 8.11 announced).
**Update to 8.12.** Also in it: the dependency updates 8.11 did not take (#622). The vault format does not change.
Built with Temurin 25.0.4 (`.sdkmanrc`).

SECURITY:
- **Update to 8.12.** Opening a vault and importing an obfuscation rule table read XML with XStream, which up to 8.11
  built every type of this project's libraries, not only the few a vault or a rule table holds
  (GHSA-w87j-p568-fr6v). Each reader now builds exactly the types its file holds, besides XStream's own standard
  types, and refuses every other type before it is built: for a vault six types, measured by recording every type
  the reader resolves over all test suites, with every plugin installed and the KeePass import; for a rule table its
  rules and their pairs. A vault that names another type is not opened, and the sign-in says "Database not opened"
  and names the type instead of calling the password wrong; a rule file that names one is not imported, and a
  dialog says why

FORMAT:
- the vault format does not change: a vault that opens in 8.11 opens in 8.12 with the same content. Measured with the
  application jars of the published installers, for 8.2 and later checked against their published sha256 (8.1.1
  publishes none): vaults 8.1.1, 8.2, 8.3, 8.4, 8.5 and 8.5.1 wrote through their own save path open in 8.12 with the
  same entries and groups as in 8.11, and 8.6, 8.7, 8.8, 8.9, 8.10 and 8.11 each write a vault 8.12 opens and open the
  vaults 8.12 writes (`TheEnvelopeMoveKeepsTheVaultFormatTest` with `-PenvelopeMoveRelease=` each of them). A vault
  7.x wrote opens in neither 8.11 nor 8.12: a class name changed in 8.1.1 (#624, planned for 8.13)

CHANGED:
- the dependency updates 8.11 did not take (#622): miglayout-swing 11.5.2, pf4j 3.16.0, izpack-ant 5.2.7, pitest
  1.30.1, the Gradle plugins io.freefair.lombok 9.8.2 and io.github.ben-manes.versions 0.66.0, and file-worker 19.1,
  jobj-copy 4.3 and randomizer 10.6 declared as what already ran through mystic-crypt 13.7
- SECURITY.md: a library the installer ships is in scope, the dependency guard is described, and #617 is the second
  defect found internally

Version 8.11
-------------

The release that takes commons-beanutils 1.9.4 out of the installer: every installer from 7 to 8.10 carries it, and it
is affected by CVE-2025-48734 (#617). **Update to 8.11.** Also in it: the windows of the Lethenon plugin answer in
fields a child can read and remember what worked (#604, #605), on lethenon 0.7.0 and mystic-crypt 13.7. The vault
format does not change. Built with Temurin 25.0.4 (`.sdkmanrc`).

SECURITY:
- **Update to 8.11.** Every published installer from 7 to 8.10 carries commons-beanutils 1.9.4 inside the
  application jar, measured on each installer downloaded from its GitHub release (#617). That version is affected
  by CVE-2025-48734, fixed in 1.11.0. 8.11 ships commons-beanutils 1.11.0 and jackson 2.22.4,
  through mystic-crypt 13.7; lethenon 0.7.0 for the Lethenon plugin is built on 13.7 as well. The installers of 8.6
  and earlier also carry jackson versions with published advisories (8.6: 2.18.2; 8.1.1 to 8.5.1: 2.16.0-rc1; 8:
  2.17.1; 7 to 7.3: 2.14.2 to 2.15.2); 8.7 to 8.10 carry 2.22.3, which has none
- mystic-crypt-ui calls commons-beanutils nowhere itself, and no code of the application or its plugins calls the
  two classes of jobj-compare that do. That a property path from a vault or from an obfuscation rule table the user
  opens reaches it through the XML reader could not be ruled out; a security advisory with the details follows this
  release. Until the update: open only vaults you created yourself, and import rule tables only from a source you
  trust
- `RuntimeDependenciesTest` fails a build whose class path carries commons-beanutils below 1.11.0 or jackson below
  2.22.4, and with `-PapplicationJarUnderTest=<jar>` it reads the same versions out of the application jar
  `scripts/fetch-release-jar.sh` takes from a published installer

FORMAT:
- the Lethenon plugin moves to lethenon 0.7.0, whose chain database is the one of 0.6.x that 8.10 writes: 0.6.1 and
  0.7.0 read each other's chains, measured in both directions in lethenon's release run for 0.7.0
  (`docs/launch/compatibility-0.7.0/` in lethenon). Wallets do not change
- the vault format does not change: a vault the published 8.10 wrote, through its own save path, opens in 8.11 with
  every entry as written, and a vault 8.11 writes opens in 8.10, with and without an entry's history and the names of
  protected properties, and with a group's KeePass times. Measured with the application jar taken from the published
  8.10 installer and checked against its sha256 (`TheEnvelopeMoveKeepsTheVaultFormatTest` and
  `VaultOpensInTheLastReleaseTest`, with `-PenvelopeMoveRelease=8.10` and `-PformatCompatibilityRelease=8.10`)

ADDED:
- the Lethenon plugin remembers the chain file, the wallet file, the node and the SOCKS proxy once they have worked,
  so they are typed once (#605): a window that read or wrote the chain remembers the chain file, one that opened the
  wallet with its password remembers the wallet file, a sync remembers the node it took the chain from and the proxy
  it went through, and a transfer handed to a node remembers that node. A failure leaves what worked before. Every
  window starts with these values, and Settings -> Lethenon shows all four, where clearing one forgets it. A password
  is never remembered: only these four keys can be written, and a test reads every file the settings write

CHANGED:
- "Show a Balance" in the Lethenon plugin answers in fields a child can read (#604, the pilot for the other six
  windows): first one sentence in a larger font, "You hold 3.00000000 LETH, and 5.00000000 LETH came to your address
  and waits for a sweep."; then one labelled, read-only field per value - the address, every account and what it
  holds, what waits for a sweep - with a Copy button for the address and the accounts. A value too long to read is
  shown by its beginning, its end and its length ("308207b2300b...bfb098ae (3,904 characters)"), and Copy copies
  all of it. What the replay checked and all the money on the chain are behind "Show details", closed at first.
  Amounts read in the language of the window, thousands grouped and every decimal kept: `2,369,457.85346351 LETH`,
  `2.369.457,85346351 LETH`. Every field and button has a tooltip in plain words, and the window is in English and
  German
- the password messages of every Lethenon window say what to do: an empty password is asked for instead of tried
  ("type the password of home.wallet first"), and a wrong one reads "this password does not open home.wallet; type
  it again, and check that it is the wallet you meant (<path>)", in English and German, never repeating the password
- "Mine a Pun" answers in fields the same way (#604): "Block 3 is yours: it paid you 1,000.00000000 LETH.", or for the
  first block of a new chain that the next block is the first that pays; then the block's number, what it paid,
  the transfers it carries and the pun as it went into the block. The chain, the account paid, what the replay
  checked and all the money there is are behind "Show details". What a block paid is read from the replay - what
  left the mining pool, what the tail minted and the fees it carries - and a test holds it to what the miner's
  account grew by. Every field, button and choice has a tooltip in plain words, English and German
- "Send" answers in fields the same way (#604): "Sent: 12.50000000 LETH to the account you named. It counts once the
  next block is mined.", or that the named node puts it into one of its next blocks; then the amount, the fee, the
  recipient as it was typed and where the transfer waits. The transfer's number and how many transfers wait are
  behind "Show details". A published address is still named as typed, never the one-time destination it gave. The
  inputs speak plainly ("Pay from: your Ed25519 account", "Note", "Node (optional)"), in English and German
- "Sweep One-Time Payments" answers in fields the same way (#604): "Swept: 4.90000000 LETH from 1 payment onto your
  account. It counts once the next block is mined.", or that there was nothing to sweep and why; then what moved,
  how many payments, the account and where the transfers wait. What a sweep costs stays on the screen before
  signing, now as one plain sentence ("Careful: after a sweep, anyone who reads the chain can see that these
  payments belong to you."), with the whole statement as its tooltip and again behind "Show details"
- "Synchronise with a Node" answers in fields the same way (#604): "Your chain file is up to date now: it took 3 new
  blocks and ends at block 2.", or that it was already up to date; then the new blocks, the last block and the node
  they came from. The chain and whether its first block was taken as it is, which an empty file cannot check, are
  behind "Show details". The button says what it does ("Bring my chain up to date"), and node and proxy are marked
  optional, in English and German
- "Verify a Chain" answers in fields the same way (#604): "Your chain is in order: every block, transfer and
  signature in it checked out.", or that it is not and nothing in it can be trusted, with the reason below; then
  the blocks, transfers and signatures checked and all the money there is. The chain library's own sentence is
  behind "Show details"
- "Run a Node" answers in fields the same way (#604), every second while the node runs: "Your node runs on port
  18480: its chain ends at block 1,200. It has found 3 blocks for you so far."; then the port, the last block, the
  other nodes connected, the transfers waiting and the blocks found. Why connections were refused is behind "Show
  details". With this, every Lethenon window that answered in a text block answers in fields, in English and German
- build and tests only: a red CI run prints the report of what was on screen when a UI test failed into its log
  (#575). The report was written all along, but into the result XML, where a reader of the log did not find it

Version 8.10
-------------

The release in which the Lethenon plugin moves to lethenon 0.6.0, which keeps the chain in an SQLite database. A
chain file of 8.9 and earlier is converted the first time a window reads it, and only once the person agreed; 8.9
cannot read it afterwards, and the file as it was stays beside it (FORMAT, below). Before the release, a round trip
chain file -> database -> chain file -> database was measured on four chains without a deviation. The vault format
does not change. Built with Temurin 25.0.4, which the repository now names once, in `.sdkmanrc` (#586).

FORMAT:
- Lethenon chain files change: lethenon 0.6.0 keeps the chain in an SQLite database, and a chain file of 0.5.0 is
  converted into one once the person agreed to it. 8.9 and earlier cannot read a chain file after that: lethenon
  0.5.0 refuses it with "this build reads block encoding version 2 and the bytes carry version 83", measured in
  lethenon's compatibility run for 0.6.0 (`docs/launch/compatibility-0.6.0/measure.sh` in lethenon). The old file,
  kept as `<file>.legacy`, is what 8.9 still reads. Wallets do not change
- measured before this release, a round trip chain file -> database -> chain file -> database: lethenon 0.6.0
  migrated the chain, lethenon 0.5.0's own chain writer, from the jar published on Maven Central, wrote the database's
  blocks and waiting transfers back as a chain file, since 0.6.0 has no export into the old format, and 0.6.0
  migrated that file again. Four chains: the test network's chain as 0.5.0 left it (733 blocks), a synthetic one with
  transfers, ML-DSA-65 accounts and a payment to a published address with its sweep, one with three transfers
  waiting, and a chain file 8.9's own plugin code wrote, with a transfer waiting, converted in this release's plugin
  after "Convert". In all four, the file written back is the original byte for byte, and so is its pending file; the
  second database is the first row for row; every account has the same balance and next nonce, and the supply is the
  same, in all four stages; and the waiting transfers are there at every step. The way back exists only for this
  measurement; nothing of it is in the release
- the vault format does not change: a vault 8.9 wrote opens in 8.10 with every entry as written, and a vault 8.10
  writes opens in 8.9, with and without an entry's history and the names of protected properties, and with a group's
  KeePass times. Measured with the published 8.9 application jar, taken from its installer and checked against the
  release's sha256

CHANGED:
- the libraries: lethenon 0.5.0 to 0.6.0 (#581), which keeps the chain in an SQLite database instead of one
  encoded file (lethenon ADR 0006). The Lethenon plugin carries the SQLite driver in its zip, sqlite-jdbc
  3.53.4.0 - the version lethenon declares - with its native library for Linux, macOS and Windows, each on x86_64
  and aarch64. The application does not carry it. A test starts the plugin from its zip in a JVM that has neither
  lethenon nor sqlite-jdbc on its class path, the way the installed application runs it, and writes and reads a
  chain there; a workflow runs it on every platform the installer serves
- the Lethenon plugin converts a chain file of lethenon 0.5.0 and earlier - every chain file 8.8 and 8.9 wrote - into
  the database only once the person agreed to it. Every window that reads a chain file verifies such a file as it is
  first, then asks: the question names the file, says that it is converted once, that the file as it is stays beside
  it as `<file>.legacy`, and that 8.9 and earlier cannot read the converted file but can read the `.legacy` one, in
  English and German. "Cancel", the default, leaves the file as it was and the window does nothing; "Convert"
  converts it and the window goes on. A chain that does not verify, such as one of a retired test network, is
  refused with the file's path and the reason before anyone is asked, and is left as it was. Measured with a chain
  file 8.8's own code wrote, taken from the 8.8 installer (`src/e2eTest/resources/lethenon/README.md`): after
  "Convert" the database holds its three blocks and the `.legacy` file is the one 8.8 wrote, byte for byte (#581)
- the Lethenon plugin's zip carries the licences of the libraries it bundles under `legal/`, and the installer installs
  them to `legal/lethenon-plugin` in the installation directory: sqlite-jdbc's Apache License 2.0 and the Zentus
  licence of the code it contains, which asks for its notice in every binary distribution, and lethenon's MIT
  License, each taken unchanged from its jar, with a `NOTICE.txt` that names every library and says that SQLite
  itself is in the public domain. A test fails when the zip bundles a library its notice does not name (#581)
- the plugin registers the SQLite driver itself when it starts: lethenon asks `DriverManager` for its database
  connection, and `DriverManager` does not see a driver inside a plugin's zip (lethenon#223)
- the application jar enables native access (`Enable-Native-Access: ALL-UNNAMED`), so that JDK 25 loads the SQLite
  driver's native library without a warning and a later JDK still loads it (#581)
- build and tests only: a test task that runs headless gets no display at all - no Xvfb, and no `DISPLAY` from the
  shell either - so it reaches no screen and runs where there is no X server, on macOS and Windows (#581, #505)
- build and tests only: the release gate is `make release-gate`, on one JDK, and it stops the Gradle daemons before each
  phase only once none of them is building. Every Gradle call of the Makefile takes `GRADLE_FLAGS`, the plugin builds
  ask for the host's daemon, an idle daemon ends after 30 minutes, and a test that starts a Gradle build of its own
  leaves no daemon behind. Measured over the whole gate: the Java peak went from 3,613 MB at 8.9 to 2,736 MB (#580)
- development only: the release signature's two passwords come from the desktop's keyring, handed only to the one
  command that signs, through `scripts/with-signing-passwords.sh`, and no longer from a plain-text file. An installer
  build without them stops with "not signed" instead of continuing (#579). The lookup reads the GNOME keyring also when
  make runs from a snap such as VS Code, whose variables made libsecret read a file store of its own (#595)
- build and tests only: mutation testing names its mutator set instead of leaving it to PIT - the eleven mutators every
  run so far measured, which is not PIT's group `DEFAULTS` - and every run writes `mutation-context.json` next to its report - tool and version, mutators, scope, the breakdown, score and
  test strength, commit and date - in the form awesome-well-tested specifies, checked against its JSON Schema (#589)
- development only: the JDK a build runs on is named once, in `.sdkmanrc` - Temurin 25.0.4 - which `sdk env` sets the
  shell to and the Makefile pins, instead of the Makefile's own pin on JDK 25 as released in 2025. A newer patch
  release is taken on deliberately, in a pull request of its own with the gate, and the release text names the JDK
  a release was built with (#586)
- development only: a pre-commit hook refuses a commit whose files Spotless would format, names them and the command
  that formats them; a commit that touches nothing Spotless checks costs no Gradle run (#592)
- build and tests only: the display a test run gets is measured instead of assumed. The harness accepts a display only
  when the kernel names its own Xvfb as the listener on the display's socket - on a Wayland desktop Xwayland serves
  `:1` as well as `:0` - and a harness under another one, as in `make test-e2e`, checks the display it inherits
  against that harness's Xvfb. While the tests run, it reads the `DISPLAY` every test JVM was started with from
  `/proc`: a JVM on another display, or on none without being headless, is killed, the run stops, and every later
  test task of the build refuses to start, naming the reason, also while the harness is still taking the display
  down (#597, #600)

Version 8.9
-------------

The release in which the Lethenon plugin finds the test network by itself: "Synchronise with a Node" needs no
address any more, because lethenon 0.5.0 knows the network's seed nodes (#573, #572). It also refuses a KDBX 3.1
file with protected attachments in words a person can act on (#568), runs the KeePass import and export on
KeePassJava2 3.1.0 (#510, #473), and brings two checks that develop's branch protection requires: a release freeze
and closing references (#516, #555).

ADDED:
- the Lethenon plugin's "Synchronise with a Node" works without a typed address (#573): with the node
  field left empty, it takes the chain from the test network's seed nodes, which lethenon 0.5.0 names
  (`TestNetworkSeeds`, lethenon#197). Through a SOCKS proxy it asks their onion addresses, so that a
  sync through Tor stays inside Tor; otherwise their IP addresses, each in turn until one answers.
  The report names the node the chain came from, "a seed node of the test network". A chain of one's
  own is refused before any seed node is dialled, with the reason; the seed nodes would refuse it
  anyway. The field's tooltip says what empty means, in English and German

CHANGED:
- build and tests only: the plugin builds take every dependency version from the application's version catalog, as the application does, instead of 228 versions written into their own build files. Nine of those had drifted from the catalog, so the plugins were tested against other libraries than the application ships: Bouncy Castle 1.85.2 and 1.85 instead of 1.86, JUnit 5.11.4 instead of 6.1.3, pf4j 3.15.0 instead of 3.15.1, and six more. Moving them showed one test that JUnit 6 reads differently: a CSV source in the Lethenon plugin that JUnit 5 let through and JUnit 6 refuses, now written so that both read it the same. A test in the build now fails as soon as a plugin build names a version of its own, or does not read the catalog at all, as the console plugin did not (#547)
- build and tests only: the display a test run gets is no longer the lowest free one, which a build that had just ended was still giving up - builds that followed each other, such as the fourteen plugin builds, failed at random with "Couldn't connect to XServer". The harness takes a random free number from 100 to 999, accepts the display only when it is its own, starts again on another number when it does not come up, and on the way out waits until the number is free again (#528)
- build and tests only: two checks that develop's branch protection requires. `release-freeze` is red on every other pull request into develop while a pull request from a `release/*` branch is open, so a merge during a freeze is refused in the browser and through auto-merge too; the release pull request itself and one labelled `release-content` pass (#516). `closing-references` is red on a pull request that would close an issue no line names on its own as `Closes #NN`, so a release pull request listing "KNOWN AND NOT FIXED: #NN" no longer closes that issue, as 8.7 and 8.8 did (#555)
- build and tests only: when a UI test fails, the report of what was on screen is taken at the failure and no longer after the teardown, which had disposed every window and made the report say that none was showing, whatever was. It now also carries the stacks of the start thread, the event threads and every blocked thread, and what the start thread died of, so that a rare failure of the start after sign-in names its cause the next time it happens (#522)
- the libraries: mystic-crypt 13.5 to 13.6, whose releases are signed by the release key's signing subkey from now on, and commons-codec 1.22.1 to 1.23.0 (#521)
- the KeePass import and export run on KeePassJava2 3.1.0 instead of 3.0.0: the library's times are `java.time.Instant` now, as the application's own already were, so the conversions through `java.util.Date` are gone, and files are read and written with `read` and `write`, which leave the stream to whoever opened it. A group's times are read through the library's `Group` interface on import, no longer by reflection; only the export still reaches the library's fields that way, until the library has setters for them. The KDBX round trip against a file KeePassXC wrote keeps every field as before (#510, #473)
- build and tests only: what the KeePass import does with a KDBX 3.1 file whose attachment is protected is measured, no longer presumed: it refuses the file with "Import failed" and adds nothing, because KeePassJava2 3.1.0 cannot read the attachment's protection. A test keeps that so, with a fixture whose attachment KeePassXC reads back byte for byte, and tells when the library reads such files (#568)
- the KeePass import refuses a KDBX 3.1 file with protected attachments in words a person can act on, instead of the library's message about an unrecognized field: it says what the file is, that nothing was imported, and that the file can be imported once KeePassXC has saved it as KDBX 4 - measured, attachment byte for byte. The message is in English and German, and so are the title and the general message of a refused import ("Import failed" / "Import fehlgeschlagen"): the application's first German texts outside the plugins, shown on a JVM whose language is German; everything else stays English (#568)
- build and tests only: the report of a failed UI test follows every lock a printed thread waits on to the thread that holds it, and prints that thread with its stack. On CI the event thread waited for a lock of the thread that talks to the X server, which the report did not show (#522)
- the libraries: lethenon 0.4.0 to 0.5.0 (#572), which knows the test network's seed nodes
  (lethenon#197), learns and passes on no loopback or private address (lethenon#194), dials a
  configured peer again (lethenon#128) and changes no format: chain files and wallets of 0.4.0 and
  0.5.0 are the same
- development only: `make merge-pr` reports the merge correctly when the target branch is checked out in another worktree (#543); the rules say that menu-action 5.1 is not blocked (#542) and that the release gate checks the license headers itself, since the license plugin's check is disabled (#553)

FIXED:
- the Lethenon plugin's send window said that a payment to a published address goes to a one-time destination "nobody but its holder can connect to it". The sender, who derives that destination, can as well, and the sender and the amount are on the chain whichever recipient is chosen; the tooltip now says both. Every other statement of the plugin's texts about privacy was checked against what lethenon does and holds (#550, lethenon#167)

FORMAT:
- the vault format does not change: a vault 8.8 wrote opens in 8.9 with every entry as written, and a vault 8.9
  writes opens in 8.8, with and without an entry's history and the names of protected properties, and with a
  group's KeePass times. Measured with the published 8.8 application jar, taken from its installer and checked
  against the release's sha256 (`scripts/fetch-release-jar.sh 8.8`), through the tests that pin a release in both
  directions (`./gradlew test --rerun --tests '*TheEnvelopeMoveKeepsTheVaultFormatTest' --tests
  '*VaultOpensInTheLastReleaseTest' -PformatCompatibilityRelease=8.8 -PenvelopeMoveRelease=8.8`): the five that
  apply to 8.8 pass. The other two assert that the release refuses an entry's history and protected property
  names, which holds for 8.5.1, the release the build pins (#402), and not for 8.8, which reads both. No commit
  since 8.8 touches the vault's classes (`git log RELEASE-8.8..HEAD -- src/main/java/io/github/astrapi69/mystic/crypt/app/file`
  is empty)
- Lethenon chain files and wallets do not change: lethenon 0.4.0 and 0.5.0 read each other's chains and wallets,
  measured in both directions in lethenon's release entry for 0.5.0 (astrapi69/lethenon#204)

KNOWN AND NOT FIXED:
- the Lethenon plugin cannot start the main chain: lethenon 0.5.0 still carries no genesis block for it, which
  comes with lethenon 1.0.0 (#535 stays open)
- build and tests only: two rare failures of UI tests on CI, each with an issue of its own that stays open - the
  start after sign-in that does not finish (#522), whose report now names the thread holding the lock, and a
  NullPointerException inside AssertJ Swing's finder in the checksum plugin's test (#575), green three times in a
  row locally

Version 8.8
-------------

The release in which the Lethenon plugin joins the nodes of the test network - it synchronises with one, hands it transfers and runs one - and moves to lethenon 0.4.0, which refuses every chain an earlier version wrote. It also says what a public start of the main chain runs into, and the main chain itself waits for lethenon 1.0.0.

ADDED:
- the Lethenon plugin says what a public start of lethenon's main chain runs into: "Before You Start" shows, in short, what needs an authorisation under MiCA and what does not, each line with its article, the notice that this is not legal advice, and a button for each of lethenon's five launch documents, which carry the provisions in full with their sources. The mine window shows the same view before the choice between the test network and the main chain, while that choice is open. The view is the plugin's first text in German as well as English; on a JVM whose language is German it shows in German, the rest of the plugin stays English. The end-to-end suites now run in English whatever the desktop's language, since they look for English text (#540)
- the Lethenon plugin synchronises a chain file with a node: "Synchronise with a Node" takes the host and port of a running lethenon node, and for Tor its SOCKS proxy, and brings the chain file up to that node's tip through the chain library's own sync. The node is asked for blocks only, never for a balance; every block is verified here by the library's replay, and the file is written once, at the end, only when the chain grew - a sync that fails leaves it as it was. A file that does not exist yet starts from the node's genesis block, taken on first use, and the window says so. Nodes run on the test network only, so a main chain file is refused before anything is sent. The sync runs in the background and the application stays usable meanwhile, since through Tor it can take minutes (#530 step 4)
- the Lethenon plugin hands a transfer to a node: with a node named in the send window, the signed transfer goes to that running node, which serves the chain file, instead of waiting next to the file - what lethenon's `send --node` does. Afterwards the window reads the node's pool, which the node keeps next to the chain file, because only the pool says whether the node admitted the transfer; a node that cannot be reached leaves nothing waiting anywhere, and one that serves another chain file is named with where to look (#530 step 3)
- the Lethenon plugin runs a node: "Run a Node" starts a node of the chain library on a chain file of the test network, listening on a port and connected to the peers named by host and port, and, with mining ticked, mining on its tip and pool for the Ed25519 account of a wallet. Every second the window shows the height, the connected peers, the transfers waiting, the blocks mined and why connections were refused; stopping waits for the mining round in progress and says where the node stopped. Closing the window stops the node too, so no node keeps listening without a window. The node keeps the chain file and the pool next to it, so the other tools of the plugin see what it adopted (#530 step 2)

CHANGED:
- the Lethenon plugin starts a test chain: where the chain file does not exist yet, the mine window asks which chain the genesis block starts, and the test network (`lethenon-test-2`) is the default, since lethenon puts every new scheme on the test chain first (its ADR 0001). The main chain is in the list, and cannot be started before lethenon 1.0.0 (below). Once the chain file exists its genesis block decides and the choice is closed; the report names the chain the block was written to (#518, step 1 of #530)
- the Lethenon plugin builds on lethenon 0.4.0, the consensus break of lethenon#137, by way of 0.3.0. **A chain started before - from this plugin in 8.7, or from the lethenon command line 0.1.0 to 0.3.0 - is refused as a whole, by its identifier: the main chain is `lethenon-2` now and the test network `lethenon-test-2`, and a chain under `lethenon-1` or `lethenon-test-1` was started under the earlier rules.** Start a new test chain from the mine window. A new chain's genesis block pays its reward, 1,984 LETH, to the burn account, which nobody can spend, and the next block pays the wallet that mines it (lethenon#111, lethenon#148); the block reward declines to a tail of 66 LETH (lethenon#133). **The main chain cannot be started before lethenon 1.0.0**: it starts only from the genesis block the library fixes in its code, and 0.4.0 has none. The mine window offers it as starting with 1.0.0 and refuses it with the library's reason, and every tool of the plugin refuses a `lethenon-2` chain however it was made (lethenon#161, #544). Every refusal of a chain names its file: a file the library cannot read with its size and the library's reason (#532), a chain it refuses with the library's reason (#535, #549)
- the libraries, against 8.7: lethenon 0.2.0 to 0.4.0 (#532, #544), resourcebundle-core 6.0 to 6.1 (#533), mystic-crypt 13.4 to 13.5, Guava 33.7.2, Commons Lang 3.21.0 and MigLayout 11.5.1 (#546). KeePassJava2 3.1.0, pf4j 3.16.0 and izpack-ant 5.2.7 are not in it and wait for sessions of their own: the first changes the KDBX API, the second how plugins are found, the third the installer (#546)
- build and tests only: the UI tests delete the temporary home directory each of them creates; the rules say a red test's result is copied away before anything reruns, after an hour at the 8.7 gate went into reproducing what one file would have said (#522); Mockito 5.24.0 and the build plugins Spotless 8.10.4, Lombok 9.8.0 and Gradle Versions 0.65.0 (#546)

FIXED:
- texts with an apostrophe lost it on the way to the screen - "the certificate's" showed as "the certificates", 34 of them across the application and six plugins - and the question before a checksum file is replaced said "null already exists" instead of naming the file. The message lookup with a default ran each text through MessageFormat, twice, with nothing to format it with (resourcebundle-core#21). resourcebundle-core 6.1 returns such a text as written, and formats one with parameters once; every plugin takes the library's version from the application's version catalog now, so it is named in one place (#533)

FORMAT:
- a Lethenon chain file 8.7 wrote is refused by 8.8, as a whole, in every window of the plugin that reads a chain file - Verify a Chain, Show a Chain, Show a Balance, Send LETH, Mine a Pun, Sweep One-Time Payments, Synchronise with a Node and Run a Node - and the refusal names the file: "<the file's absolute path>: block 0: chain 'lethenon-1' was started under the rules before lethenon 0.4.0; under the rules from 0.4.0 on the main chain is 'lethenon-2'", and the same for a test chain under `lethenon-test-1`. Nothing is written, the file stays as it was; start a new test chain from the mine window. In the other direction, 8.7 refuses a chain file 8.8 writes at its genesis block. Measured between the chain libraries the two releases carry, 0.2.0 and 0.4.0, by lethenon's compatibility measurement for 0.4.0 in both directions (`docs/launch/compatibility-0.4.0/measure.sh` in lethenon, lethenon#160), and here by `ChainReplaySupportTest`, `MiningSupportTest` and `SyncSupportTest` on a chain under `lethenon-1`; the other windows read the file through the same `ChainReplaySupport` as the first of these (#535, #549)
- the main chain, `lethenon-2`, can be started only with lethenon 1.0.0, which carries its genesis block in its code. Until then 8.8 offers it in the mine window as starting with lethenon 1.0.0, refuses to start it with the library's reason, and refuses every `lethenon-2` chain file, however it was made (lethenon#161, #544). A chain 8.8 starts is a test chain, `lethenon-test-2`, whose genesis block pays the burn account
- wallet files do not change: lethenon 0.4.0 opens the wallets of 0.1.0 to 0.3.0, and 0.2.0, the library of 8.7, opens a wallet of 0.4.0, measured by the same lethenon measurement. The plugin creates no wallet file
- the vault format does not change: a vault 8.7 wrote opens in 8.8 with every entry as written, and a vault 8.8 writes opens in 8.7, with and without an entry's history and the names of protected properties. Measured with the published 8.7 application jar, its installer checked against the sha256 of the release, through the tests that pin a release in both directions (`./gradlew test --rerun --tests '*TheEnvelopeMoveKeepsTheVaultFormatTest' --tests '*VaultOpensInTheLastReleaseTest' -PformatCompatibilityRelease=8.7 -PenvelopeMoveRelease=8.7`): the five that apply to 8.7 pass. The other two assert that the release refuses an entry's history and protected property names, which holds for 8.5.1, the release the build pins (#402), and not for 8.7, which reads both. No commit since 8.7 touches the vault's classes, and mystic-crypt 13.5 changes only the exceptions its envelope declares (#546)

KNOWN AND NOT FIXED:
- the Lethenon plugin cannot start the main chain: lethenon 0.4.0 carries no genesis block for it, which comes with lethenon 1.0.0. The mine window lists the main chain as starting with 1.0.0 and refuses it; every other part of #535 is done (#535)

Version 8.7
-------------

The release the Lethenon plugin arrives in, the one in which the vault's envelope and the key file reader move into the libraries without the format moving, and the one after which no test run touches the desktop it is started from.

ADDED:
- a Lethenon plugin: the protest chain lethenon as a plugin with its own submenu and one setting, the chain file. Its first tool replays a chain file through the chain library and reports what it verified - every block hash, every signature, every state transition and the supply - or the reason it refused the chain (#450)
- the Lethenon plugin shows the blocks of a chain: height, the pun each block was mined with, whom it paid, its transfers, its time and its difficulty. The whole chain is replayed before a single block is listed, so a refused chain shows no blocks, only the reason (#450)
- the Lethenon plugin shows what a wallet holds in a chain: its two direct accounts, which it can spend from, and apart from them the payments to its one-time destinations, kept apart and never added to the spendable amount: they reach the account through a sweep. The window also shows the wallet's published address, which is what a payer needs. The balance comes from replaying the chain file, never from a server. The wallet's password is used once, wiped and cleared from the field, and appears in no text the window shows (#450)
- the Lethenon plugin sends LETH with a memo to an account key: from the wallet's Ed25519 or ML-DSA-65 account, with an optional fee. The transfer is signed and waits next to the chain file until the next block carries it, in the chain library's own pending format, so the command line sees it too. The nonce and the balance come from the replayed chain and the transfers already waiting, so a second transfer before the next block gets the next nonce and cannot spend the same money twice; a transfer the account cannot cover is refused before anything is written. The wallet's password is used once and wiped (#450)
- the Lethenon plugin mines a pun: the next block of the chain file, carrying the transfers that wait next to it and paying the wallet's Ed25519 account. Where there is no chain file yet, the block is its genesis. The extended chain is replayed before anything is written, so a chain that does not verify, a waiting transfer the chain would refuse, or a pun that runs out of attempts leaves the chain file and the waiting transfers exactly as they were (#450)
- the Lethenon plugin pays a published address: the send window takes an account key or a published address, chosen rather than guessed from the text, and pays an address at a one-time destination derived for that payment alone, so two payments to one address land on keys with nothing in common. The report names the address and never the destination: the sender's own screen is a place where that link would be written down (#450)
- the Lethenon plugin sweeps one-time payments onto the wallet's own account, one transfer per destination with that destination's own nonce, through the chain library's own sweep - the plugin has no sweeping loop of its own. The window says what that costs before anything is signed and again afterwards: the chain then shows those destinations and the account together. Receiving is unlinkable; spending is the moment that ends. A sweep that finds nothing writes nothing (#450)
- the password hashing tool can be used without a vault, and while the workspace is locked: it reads typed input, keeps its result in its own window and writes nothing. Everything a plugin offers while locked is now clicked by an end-to-end test, menu item by menu item and button by button, which fails if any of it lifts the lock, shows the vault or an entry of it, or writes the vault's file. A file chooser is cancelled in that test, never approved, and the test says so (#301)

CHANGED:
- the vault's passphrase construction and the key file reader come from the libraries now: PassphraseEnvelope in mystic-crypt 13.4 and AnyKeyFileReader in crypt-data 13.1 replace this application's own PassphraseBox and KeyFiles, which moved there. The file format does not change, and that is measured rather than assumed: a vault the published 8.6 writes opens in this build, and one this build writes opens in 8.6, each direction pinned by its own test against the release jar. crypt-data is declared directly from now on, for the host and the plugins alike (#490)
- the buffers that erase a decrypted vault, written here for #294, come from mystic-crypt 13.3 as SecretBuffers and WipingCharWriter, unchanged in behaviour; the tests that exist because of #294 still prove the erasing (#480)
- generating a key in PKCS#1 for an algorithm without a traditional form - X25519, X448, ML-KEM, ML-DSA - is refused rather than answered with PKCS#8: the command line (`--cli keygen`, `convert`) ends with exit 2 and writes nothing, and the generate-keys window, which already closed its key format box to PKCS#8 for those algorithms, now says why, in the same words as the command line (#435, #480)
- the Lethenon plugin builds on lethenon 0.2.0: it replays test chains (`lethenon-test-1`) the command line starts with `mine --testnet`, which 0.1.0 refused at their genesis block, and opens wallets the 0.2.0 command line creates in its new envelope as well as those 0.1.0 created. A chain started from the plugin is still a main chain; choosing the test chain there is #518 (#517)
- KeePassJava2 moves from 2.2.6 to 3.0.0: one KDBX implementation instead of four, the Jackson classes renamed (JacksonDatabase to KdbxDatabase and so on), no generics on Database, Group and Entry, the credentials now org.linguafranca.pwdb.format.KdbxCredentials, and the artifact org.linguafranca.pwdb:KeePassJava2.kdbx.database. 18 files, renames and two casts where the de-generified containers hand back the interface type. The reflection capsule survives unchanged: measured on the 3.0.0 jar, the field names uuid, times and history are the same on KdbxEntry and KdbxGroup, and its guard test resolves all of them. Group times are now readable through the Group interface (jorabin/KeePassJava2#99), which #473 harvests separately (#467)
- the libraries, against 8.6: mystic-crypt 12.2 to 13.4, crypt-data 13.1 (declared directly), Bouncy Castle 1.85.2/1.85 to 1.86 (#434), KeePassJava2 2.2.4 to 3.0.0, swing-base-components 5.1 to 5.2, and lethenon 0.2.0 for the new plugin
- build and tests only: every test task of every build - the host's suites and each plugin build, whatever starts them - runs on an Xvfb the build starts itself, never on the display of the shell it was started from; on a desktop that display is the person's real screen, and the robot used to click and type there (#504, #505). `make run` starts the development build in a profile of its own and never touches the installed release (#498, #501). `make bump-check` checks a crypt-data or mystic-crypt bump in the host and every plugin, also against a candidate that is only published locally (#482, #508). `make merge-pr` waits for every required check, including those that have not reported yet, and leaves the checkout alone (#493, #496). A commit authored or committed as an AI tool is refused by the hook and by CI (#444). The build takes nothing from the local Maven repository unless asked with `-PuseMavenLocal`, and resolves snapshots from the Central Portal (#464, #475); the remote publishing repository is gone - it named the shut-down OSSRH staging endpoint, this application has never been on Maven Central (measured 404), and the only publish left is `make publish-local`, which the plugin builds use (#453). A failing UI test reports what was on screen (#484), and the tests provoke failed writes by the shape of the path rather than by permissions, which root ignores (#458, #506). The KDBX round trip runs once per class instead of once per test (#416); the release probe declares its own output encoding (#456); the locked-state tests assert the plugins granted, not only those offered (#469, #476); a new build script under `gradle/` is no longer ignored by git (#448). Documentation: the anchor javadoc of the plugin interface sits on its method (#376), and the funding milestone page says how the work is produced (#420)

FIXED:
- a remembered sign-in whose key file path is empty no longer ends the application before the sign-in dialog appears, on Java 24 and later: an empty path is no key file, and only a file is one. Before, the way out was deleting `memoizedSignin.json` by hand; the application does not write that value itself, a hand edit or another tool does (#499)
- a save that failed because the vault's file could not be created - its folder gone or replaced, for example - is reported again. Naming the file for the message created it, failed the same way as the save, and no message appeared; the changes stayed unsaved and ending still asked. The message now names the file without touching the disk (#512)
- the signature tool no longer offers to generate a key it cannot generate: with RSA, ECDSA or DSA chosen, Generate key pair is off and the panel says why before it is pressed - the key has to come from a file. Those algorithms stay in the list, because a key loaded from a file signs and verifies with them; choosing Ed25519, ML-DSA or SLH-DSA turns the button back on (#488)
- a KeePass export with text outside ASCII - "ü", "é", "中文" - written by a Java whose default encoding is not UTF-8 produced a file that the library itself then refused to load. KeePassJava2 2.2.6 writes the XML in UTF-8 whatever the default, measured in a child JVM with `-Dfile.encoding=ISO-8859-1`, and a test guards it (jorabin/KeePassJava2#104)
- an exported KeePass file carried its attachments twice, in the inner header and again in the XML, and KeePassXC warned about it on every read. KeePassJava2 2.2.5 writes them once; measured with keepassxc-cli 2.7.10, no warning, and the attachment reads back byte for byte (#379)
- the combo boxes over a fixed list of choices - the key size of a new private key, the view mode in the settings, the checksum algorithm, the recipient kind of a Lethenon transfer - listed their values in an order that could change from one start to the next. They list them in their declared order now (swing-base-components 5.2), pinned by a test
- the installer's plugin pack named the menu designer among what it installs. The menu designer is development tooling and is not shipped; nothing was installed wrongly, the sentence was, and a test now checks the sentence against what the pack installs (#436)

FORMAT:
- the vault format does not change: a vault the published 8.6 writes opens in 8.7, and one 8.7 writes opens in 8.6, each direction pinned by its own test against the release jar (#490)
- the Lethenon plugin is new in 8.7; 8.6 has no part that reads anything of lethenon's. The plugin creates no wallet file: it opens the wallet files lethenon's command line writes with `wallet create` and `wallet restore` - those of lethenon 0.2.0, sealed in the envelope `LETHWF`, and those of 0.1.0, which keep opening and are never rewritten. lethenon 0.1.0 cannot open a `LETHWF` wallet. A chain the plugin starts is a main chain (`lethenon-1`), which lethenon 0.1.0 replays and mines on as well (#517)

KNOWN AND NOT FIXED:
- the Lethenon plugin cannot start a test chain: its mine window has no choice of chain, so a chain started there is always a main chain. A test chain started on the command line can be followed and extended in the plugin (#518)

Version 8.6
-------------

The release the KeePass bridge and the vault format version land in: a KDBX file written here is the one that was read, a vault says which format wrote it, and five places where the application kept data where the user could not see it are closed.

SECURITY:
- the protection of a KeePass custom property was lost on import and on export. A property marked protected in KeePass - a TOTP seed, a recovery code - came into the vault without that mark, and every export wrote it back unprotected, so KeePass and KeePassXC showed it unmasked and did not protect it in memory. Both directions keep it now. A vault that ever imported a protected property does not carry the mark any more, and cannot get it back from the file it came from: after exporting, set the protection again in the target (#389)
- a generated master password was put on the system clipboard without being asked for. Pressing Generate while creating a database filled both password fields and also copied the password - the credential that opens the whole database, in a surface every other program of the same user can read, before its owner had read it and before it protected anything. Nobody clears that clipboard either, because the reason it is there is that they are about to paste it. It is now shown and not copied: the two fields are filled, nothing touches the clipboard, and whoever wants it elsewhere copies it themselves - at which point the timer below applies and the path there was their own decision (#367)
- the private key that opens a key-file database was written inside it. `masterPw`, `repeatPw` and `lockVerifier` are kept out of the payload deliberately; `privateKeyInfo` was not, so the encoded key was serialized into the vault on every save. For a key-only database that is not an escalation on its own - whoever decrypts the payload holds the key already - but a key file usually protects more than this one database, and copying it inside spreads a credential the user keeps deliberately separate into a file they may sync, back up or hand to someone for support. The sharper case is a database opened with a key and later saved with a password: the key then rested on the strength of a passphrase it was chosen to be independent of. The key is now left out of the file and taken from the key file picked at sign-in, on both key paths. A database written before this still opens, and the key stays in it until the next save overwrites the file (#350)
- locking forgets the key material, and closing takes the rest. Locking wiped the master password and left the repeat of it and the private key of a key-file vault in memory, where a core dump, a swap file or a hibernation image reaches them hours after the user walked away; for a key-only vault the key is the only way in, so forgetting the password and keeping the key forgot the wrong door. The decrypted content stays on purpose, so that a short lock does not cost 600,000 iterations again, and the idle watchdog closes the vault and takes it. Closing now erases what it had been leaving: the attachments, the key, and the clipboard (#242)
- an entry no longer prints the values of its own custom properties. A custom property is where a KeePass user keeps a TOTP seed, a recovery code or a PIN; the rule that keeps secrets out of what an object prints covered the six fields and the history, and was measured still printing `properties=[KeyValuePair(key=TOTP seed, value=...)]` on the released 8.5.1 jar. Every property value drops out now, not only the protected ones (#404)
- the output console survived locking with everything it had ever shown. Measured after a lock: the window still on the desktop, 452 lines, 39410 characters, the vault's full path twice in it out of the stack trace of a save that failed. Locking closes every window on the desktop now, and the console gives the standard streams back and erases its buffer when it goes. The buffer also keeps at most a configured number of lines, 2000 by default, instead of growing for the whole session (#375)
- opening a database in the old format wrote the whole decrypted database to disk next to it and deleted it afterwards. Deleting is not erasing; the blocks stay on the medium until something reuses them, and a password database should never have been there unencrypted. That path decrypts in memory now, like every other one (#353)
- replacing the master password in memory compared references, so a replacement with equal content wiped an array the caller was still using, and a replacement that only looked different left the old one behind. It compares content now, and the array a field replaces is erased (#351)

ADDED:
- a copied password clears itself again. "Copy Password" and "Copy Username" put a secret into a surface every other program of the same user can read, and until now only locking or closing the database took it out again - so on a machine left unlocked it stayed there for as long as the user kept working. It is now cleared after twenty seconds, configurable in the general settings, 0 turns it off. The clear looks before it writes: if the clipboard no longer holds what was copied, because the user copied something else in the meantime, it is left alone - a clear that eats the user's own copy is how a security feature gets switched off (#352)
- the conversion wizard's Target step says which file it is converting. A target path can look exactly like a source path, and nothing on the screen said which one was which; the file being converted now stands above the operations, read-only, because it is chosen in the step before. The per-operation default target no longer overwrites a path the user typed or picked (#297)

CHANGED:
- "Autotype" is gone, with the Selenium dependency it needed. It was a shipped context-menu item on every entry with a URL, its field selectors matched almost no real login form, and it turned the entry's password into a Java String on the way into the browser - the class of leak the rest of this release spends its effort closing (#347)

FIXED:
- a KeePass round trip was not one. The import filed the database under a node renamed "Imported from" and the file's name, and the export hung everything under a new root of its own, so each round trip added a level and lost the root's name (#377); every exported file called itself "New Database created by KeePassJava2" (#378); and every export gave each entry and group a new identifier, stamped all timestamps - an entry's and a group's - with the moment of the export, and dropped the entry history. Measured against a database written by KeePassXC 2.7.10 and read back with keepassxc-cli: structure, names, identifiers, all four timestamps with the expiry flag of every entry and every group (#413), icon indices, custom properties with their protection, attachments and history now come back as they went in (#384). An exported database is named after the vault and described as exported from mystic-crypt-ui
- a duplicated entry no longer shares its protected property names or its history with the original, and carries no history of its own: it is a new entry, not a later version of the old one (#384)
- a save that could not be written said nothing and marked the database as saved. A full disk, a directory the user cannot write or a share that went away left the application showing a saved vault, the previous version on disk, and the unsaved changes discarded without a question by the next ending. The failure is reported with the file and the reason, the changes stay unsaved, and ending asks (#424)
- the obfuscation panels crashed instead of refusing when no key was available. Both encrypt an exported rule table with the key of the signed-in database; without one they threw where a refusal belonged (#357)
- the checksum panel's "Save checksum" button was offered when it cannot work. A checksum over typed text names no file to write beside, and the refusal arrived after the press, in a line the user had to notice; the button is off in that state and its tooltip says why (#320)
- an OpenPGP key file is named instead of reported as malformed. OpenPGP armour and PEM share the same BEGIN line, so the reader got as far as the base64 and told the user their perfectly good key was "malformed PEM data"; the armour header is read first now and the answer names the family, including signatures and private key blocks. Converting OpenPGP is still out of scope (#321)

FORMAT:
- a vault says which format wrote it: `formatVersion="2"`, an attribute of its root element. 8.5 and 8.5.1 pass over that attribute - measured with both release jars, each of which opens a vault carrying it and refuses one carrying an unknown element instead - so a vault 8.6 writes still opens in them as long as it holds nothing they have no field for. An entry's KeePass history and the names of its protected properties are such things. The KeePass import fills them since the converter moved to KeePassJava2's Jackson model (#384): a vault that carries an imported history or protected property names needs 8.6 (#402)
- an element a build does not know is skipped rather than refusing the vault. 8.5 refuses the whole vault for one and tells the user the password is wrong; this holds from 8.6 on, on all three ways a vault is protected - the two key-file paths read and wrote through a second serializer that knew neither the version nor how to skip, and now go through the same one as the password path (#402)
- 8.5.1 and older do not import a KDBX file exported by 8.6: their reader requires an empty `DefaultUserName` element the KDBX format does not call for, and the export no longer writes one. KeePass and KeePassXC read the file (#384)
- a vault in a newer format than the build knows opens read-only: the content is shown, opening it names the format version it needs, and it takes no changes and no save - reading it skipped what this build does not know, and a write would remove that from the file without anybody noticing (#402)

Version 8.5.1
-------------

A patch for 8.5, built from the release it patches rather than from the development branch, so that it carries these three fixes and nothing else. All three were found by measurement in the running 8.5, not reported by a user, and all three concern what the application does with data the user has not asked it to touch.

SECURITY:

- Ctrl+C on a node of the database tree put every password of that node on the system clipboard. The tree copied the node's internal text representation, which listed each entry with its title, user name and password - 857 characters for a single entry, measured - and the clipboard is a surface every other program of the same user can read. The tree now copies the node's name and nothing else, and no model object of this application prints a password, a key or a master password in its text representation any more, which is checked for every such object by a test. A password leaves the vault through "Copy Password" and no other way (#388)

FIXED:

- "Exit" in the File menu ended the application without asking about unsaved changes. Every other way of ending asked; this one, wired since 2020 to a library action whose whole body ends the process, did not, and a user who chose it expecting the question lost every change since the last save. There is now one way to end - the question, the vault closed, then the exit - and both the menu item and the window's close button go through it (#386)
- ending the application never overwrote the decrypted vault. Closing a vault erases its content from memory since 8.5; ending the application did not, on either path, so the one moment the vault's life in memory was supposed to end was the moment its content was left exactly as it was, for a core dump, a swap file or a hibernation image. Measured with the entry's password held across the ending: intact before, zero-filled now. Ending goes through the same close as the menu item, so what closing erases and what ending erases cannot drift apart (#387)

FORMAT:

- unchanged. A vault written by 8.5.1 opens in 8.5 and one written by 8.5 opens in 8.5.1; nothing the vault file stores was added, removed or renamed

Version 8.5
-------------

The bracket around this release: the application does not decide about the user's data. Three ways it did are closed, and all three were reachable without an attacker, in ordinary use.

FIXED:

- an edit typed into an entry dialog was lost to the automatic lock. The dialog writes onto the entry that lives in the tree, but nothing set the "unsaved" flag, and every decision downstream read that flag alone: the lock saved nothing and the close that follows fifteen minutes later wiped the model. A user who typed, left the dialog open and walked away came back to a vault without the change. An open editor now counts as work in flight, so the close leaves the vault alone (#303)
- the automatic lock wrote to the file without being asked, and the automatic close could discard. Locking now keeps the changes in memory and writes nothing; "save when locking" is a setting, off by default, for whoever wants the old behaviour knowingly; the automatic close only closes a clean model, and a dirty one stays locked until somebody unlocks it and decides. Unlocking says in one line that unsaved changes are waiting, and ending the application from a locked workspace asks before discarding instead of offering a save it cannot honour - the master password is not in memory while locked (#304)
- "Save As" and "New database" replaced an existing database without asking. Save As retargeted the open model to whatever the file chooser returned and stored it there, and the writer replaces: picking another vault in that chooser destroyed it, encrypted the open one over it with the open one's master password, and said nothing. "New database" onto an existing file had the same shape - its existence check only decided whether to create an empty file first. Both now ask, naming the file, and the question says that nothing can produce a database again (#300)
- the action that puts the vault window back on screen asked nothing about the lock. Not reachable from the user interface, where the menu item is disabled, but it was the second line that was missing (#285)
- cancelling the save-before-close question closed the application anyway, so Cancel meant the same as No and every change since the last save was gone before the user could react (#288)
- creating a vault while one was already open kept the open vault's content and only changed where saving went: the new database received the other one's entries under its own master password, and a change made to the open one never reached its file (#279)
- after cancelling the sign-in there was no way into a vault without restarting (#266)
- the decrypted database lived in objects that cannot be overwritten, so locking could drop references but not erase. Measured on a heap dump taken after a save and a close: an entry's title was lying in the heap six times over and the master password three times, and what is left of either now is one copy of the database inside a library buffer this application cannot reach - nothing of it is referenced any more (#294)
- the master password and the decrypted database no longer become Java Strings on the way to and from the file. The whole database was serialized into one String on every save and read back out of one on every load, and the master password was converted at the moment of use; none of the four could be overwritten. Every buffer on that path is characters or bytes now, and is overwritten once it has been used. Two paths keep one String each and say so: a database protected by a password AND a key file, and reading a database written before version 8.3, both of which go through library interfaces that take a String (#294)
- "make license-format" stamped the project's licence header onto resources - help files, launchers, a third party's licence text and Spotless's own import-order configuration, after which the build could no longer configure itself. The header goes on Java sources and on nothing else (#282)

ADDED:

- a database can be closed while the application runs. That state did not exist: the save-if-dirty question lived inside the window-closing listener, so ending the application was the only way to reach it. Closing now empties the model and overwrites what it held, and three callers use the one path - a "Close Database" entry, opening another database, and creating one (#281)
- the workspace locks itself after fifteen idle minutes, configurable, 0 turns it off - locking used to be a deliberate user action and nothing else, so an open vault stayed open for as long as the application ran. A locked vault is closed after another fifteen so its decrypted content leaves memory (#241, #242)
- entries get an identifier when they are created, and entries in a vault written before identifiers existed get one when it is opened. Loading does not mark the vault as changed: nothing is written that the user did not ask to write. An identifier is stable once the vault has been saved after that migration (#272)
- the modification timestamp is kept up to date when an entry is edited, and stays empty until a real edit - filling it on load would invent a fact that reads later as measured (#273)
- the checksum tool writes the checksum file, not only reads one: the coreutils form that `sha256sum -c` reads, next to the file it describes. An existing one is replaced only after a question (#296)

CHANGED:

- the lock now has an invariant rather than one regression test per door: every action in the application's action package is fired with a vault locked, and three properties are asserted for each - the locked state holds, the vault stays off screen, the vault file is not written. Exactly one exception, unlocking with the master password. A new action joins it by existing (#284)
- `master` carries the release again, as a numbered step in the release process rather than a habit (#248)
- dependency currency: Spotless 8.10.2, JaCoCo 0.8.15 (pinned rather than left to the Gradle default), pf4j 3.15.1, Lombok 1.18.48, PIT 1.30.0 (#277)

KNOWN AND NOT FIXED IN THIS RELEASE:

- thirteen places still write over an existing file without asking: exported PEM and signature files, generated keys, the persisted menu layout, plugin settings. None of them is a database. They are named one by one in `SilentOverwriteInventoryTest`, and a fourteenth arriving unnoticed fails that test (#300)
- the decrypted vault does not leave memory completely while locked: entry custom properties, attachment bytes, private key bytes and the Swing password fields' copies are dropped rather than overwritten (#242)

Version 8.4
-------------

SECURITY:

- creating a new database while the workspace was locked signed the application back in without the master password. The flow set the signed-in state and rebuilt the menu, and nothing in it asked whether the workspace it landed in was locked, so the application treated the workspace as signed in and offered the complete signed-in menu; what that made reachable differs between the affected versions and is described in the advisory. Executed on 8.1.1, 8.2 and 8.3 - 8.3 is affected although it carries the lock fix from GHSA-6c69-wmrw-76vg, so updating to 8.3 was not enough. Creating a vault is now refused while another one is locked, with a message that says so, and the refusal is asked in the action rather than only at the button, so a keyboard shortcut or a persisted menu layout cannot walk around it (#270, advisory GHSA-jjf2-7wrm-2gp5)
- the master password is no longer kept while the workspace is locked: locking replaces it with a verifier - a salt of 16 bytes drawn fresh for it, and what PBKDF2-HMAC-SHA256 derives from the password over 600000 iterations - which can only answer whether an entered password matches, compared in constant time, and the entered characters are cleared after the comparison. This covers the master password only: the decrypted vault contents still stay in memory while the workspace is locked, which is the part of #242 that stays open (#242)

ADDED:

- what the application offers without a sign-in is decided by a list of what is public, not by a list of what is hidden - an entry is private until it is named. The plugins tab in the settings asks the same decision (#232)
- the conversion wizard says what each step is for, before its first field (#261)

FIXED:

- changing the checksum algorithm kept the checksum file and the checksum that belonged to the algorithm just left (#259)
- the sign-in dialog closed after a wrong password instead of letting the password be typed again (#251)
- "make izpack-installer" failed confusingly when run on its own and left a 0-byte installer behind (#245)

CHANGED:

- the toolbar asks the same decision as the menu instead of carrying its own list, and the one item whose admissibility depends on the state asks a predicate rather than a list of names (#269)
- the lock decision is a display-free predicate outside the Swing frame, so it can be mutation tested (#252)
- the lock and sign-in tests assert the property their names claim - a real screen, a real file, the real clipboard - instead of a stand-in flag (#250, #263)
- the repository opens the next development cycle right after a tag, so develop never carries a released version number (#247)

Version 8.3
-------------

SECURITY:

- locking the workspace left the decrypted vault on screen and fully operable. "Lock workspace" switched the frame into its neutral view and disabled the signed-in menus and the toolbar, which made the state look locked, but the vault window stayed on the desktop with the entry table in it - and the entry context menu is built on that table, so it was never covered by the menu bar walk. Executed on the released 8.2 after locking: title and user name readable, "Copy Password" put the entry's real password on the system clipboard, "Copy Username" the user name, "edit..." changed the entry and "delete" removed it, none of it asking for the master password. Locking now closes the vault window, decides what to show from the sign-in state instead of from whether a vault object exists, and clears the system clipboard, so a password copied before the lock does not survive it. 8.1.1 was affected as well, but only where the vault had been opened as the "Key database" window in the desktop view; in the panel view the vault was gone after locking. Versions before 8.1.1 have no working lock action at all and are not affected (#237, advisory GHSA-6c69-wmrw-76vg)
- the security policy no longer sends a finder to the public issue tracker: vulnerabilities are reported through GitHub's private vulnerability reporting, and the policy now also states how a defect found by the maintainer is handled - public issue, advisory after the fixed release. The supported-versions table names minor lines rather than releases, so a patch release cannot make it stale again (#239)

ADDED:

- the checksum tool follows the algorithm: switching the algorithm looks for the checksum file that belongs to it next to the download, instead of keeping the one found for the previous algorithm (#233)

FIXED:

- comparing a checksum against a checksum file compared the whole line, so a file in the usual "<hash>  <name>" form never matched even when the hash did. The hash is now read out of the file, in the coreutils, BSD and bare-hash forms (#230)

CHANGED:

- every release now publishes a .sha256 and a .sha512 file next to the installer, so a download can be checked against something other than trust (#236)
- releases are tagged with git itself instead of the grgit plugin, which wrote the tag from a task that had to run even when the build had failed (#235)
- "make build-full" keeps the test report it produced instead of wiping it with the packaging step that runs afterwards (#234)
- the lock regression test fires the entry action through the real context menu instead of asserting that the table is merely reachable, and a second test pins that locking clears the clipboard (#243)

Version 8.2
-------------

ADDED:

- four new internal plugins, bringing the count to thirteen (the Makefile "plugins:" target is the canonical list): a key store manager, a file and text encryptor, a post-quantum signature tool, and a secret splitter based on Shamir secret sharing
- new command line: `--cli` hands over to the mystic-crypt library's picocli root command, and every plugin may contribute its own commands to it
- per-plugin settings: each plugin declares its own configuration with defaults and descriptions, editable in the settings dialog, stored one properties file per plugin
- key store manager: create, open and fill PKCS12, JKS and JCEKS stores, import keys and certificates the tool did not make itself, and read what a store holds
- file and text encryptor: a passphrase encrypts a file or a piece of text, asked for twice when encrypting so that a typo cannot silently cost the content
- post-quantum signature tool: sign and verify with ML-DSA and SLH-DSA, and with the classical RSA, ECDSA and Ed25519, using key files that already exist rather than only freshly generated ones
- secret splitter: split a secret into shares of which a chosen number are needed to put it back together
- password hashing gained bcrypt and scrypt next to Argon2id and PBKDF2, with the algorithm detected from the stored hash when verifying
- checksums gained message authentication: a keyed HMAC answers whether a file was changed by someone without the key, next to the digest that answers whether it was changed at all
- key conversion tool: a key or certificate file is examined, told what it is, and offered the conversions that make sense for it (PEM, DER, PKCS#1, PKCS#8, X.509)
- key generation says which curve a key is on and which format it is written in
- the certificate wizard's extensions do what they say: basic constraints, key usage and subject alternative names are built from readable text and land in the certificate
- mutation testing (PIT) with a workflow, and the tests the first run showed were missing
- key exchange and key encapsulation demo: both panels explain what they simulate before the first field, and every key, handshake, ciphertext or secret text area has a copy button next to it
- file and text encryptor: explains what it does, that a lost passphrase cannot be recovered, and which tab to use, before the first field
- key store manager gained a guided "Create Key Store..." wizard next to "Manage Key Store": file, type and a twice-asked password, an optional first key pair, then a review before Finish - refuses to overwrite an existing file the same way the certificate and conversion wizards do, and hands off to "Manage Key Store" on success
- every password field gets FlatLaf's built-in reveal button, so a typo is no longer only found out after the password already failed
- imported KeePass entries show the timestamps they carry: created, last accessed, last modified, and the exact expiry time of day the day-precision expiry date cannot show
- imported KeePass entries and groups show the icon their owner picked in KeePass, instead of this application's generic one
- the hex encrypt/decrypt demo next to a generated key pair works with EC keys as well, through ECIES, and no longer only with RSA

CHANGED:

- every panel holds its state in a model object with its components bound to it, so a panel's state is readable at any moment instead of living scattered across the widgets
- the tree hides the root when only one root may exist, so an imported KeePass database no longer appears as a subtree under a node the user cannot remove
- tree nodes can be moved: up, down, and into another node, with the moves that would break the tree refused rather than half-performed
- the installer registers a desktop entry that works, and the install instructions name the Java 25 requirement
- the conversion plugin now offers one guided wizard (Source, Target, Review) instead of two separate tools; the "Convert DER to PEM" and "Convert key file..." menu items are gone, replaced by a single "Convert Key/Certificate..." entry that walks through picking the file, choosing the conversion and confirming the destination, and refuses to overwrite an existing file the same way the certificate wizard does
- key generation demo: "Save certificate..." now enables for EC keys too, not RSA only; a disabled certificate or encrypt/decrypt control now says why, visibly, not only on hover

FIXED:

- the key generation window's encrypt and decrypt form no longer shifts when the reason for those buttons being unavailable is a long one. The reason label shared a layout column with the two buttons, and such a column is as wide as its widest member wants to be, so the longer wording that came with EC support pushed the right half of the form nearly four hundred pixels across. The label now takes its width from the buttons beside it rather than from its own text, and the full reason stays reachable from its tooltip as well as from the ones on both buttons
- the key store command is taken from the library instead of being duplicated in the application
- signing with an existing key file failed for keys on named elliptic curves, because the JDK provider refused what Bouncy Castle had generated; classical signing and key reading now go through Bouncy Castle throughout
- a self-signed certificate written by the key store tool used SHA256withRSA where RFC 4055 requires SHA256withRSAandMGF1
- the sign-in dialog always rendered with Nimbus instead of the configured look and feel (not even the application's own FlatLaf Light default), because it applied a hardcoded choice before the persisted one was loaded
- the intro text on the key exchange, key encapsulation demo and file/text encryptor panels ran off in one unwrapped line instead of wrapping, and now reads as a framed note
- an invalid distinguished name when adding a key pair to a key store used to surface BouncyCastle's raw internal parsing error ("badly formatted directory string") - it now names the expected format instead
- the console tool opened packed down to its content's tiny preferred size on its very first frame instead of the configured docked height - it self-healed a moment later on a lucky coincidental resize, which is why it looked fine in earlier testing despite never actually being fixed
- converting a key to PKCS#1 silently produced a PKCS#8 file for the algorithms that have no traditional form of their own (the edwards and montgomery families, Diffie-Hellman and the post-quantum families): the conversion reported success and wrote a file whose shape was not the one asked for, and it now refuses before writing, naming the algorithm

SECURITY:

- a database protected by a password alone was encrypted with PBEWithMD5AndDES using a salt built into the source and 19 iterations - a 56-bit cipher with no per-file salt, which a modern machine takes apart. It is now AES-GCM with a 256-bit key derived by PBKDF2-HMAC-SHA256 over 600,000 iterations and a random 16-byte salt per file, marked "MCRDB2" so the format is recognisable. Databases in the old format are still read and are written back in the new one, so opening and saving an existing database migrates it

ADDED:

- new "Key Exchange" tool for an exchange between two people, where each side holds only its own half: one side hands out a public key, the other encapsulates against it and sends back a handshake, and both arrive at the same shared secret without either private key ever travelling
- the shared secret encrypts a message, and both sides can compare an eight character fingerprint to check they hold the same one
- supported algorithms: ML-KEM 512, 768 and 1024, X25519, and the hybrid of X25519 with ML-KEM-768, which stays secure as long as either half does
- new command line side of the exchange with `--cli keyx new|send|receive`, one run per step, so the two sides can be two machines
- new setting for the algorithm the exchange starts with, separate from the one the demo uses

Version 8.1.1
-------------

CHANGED:

- the released artifacts are signed with a certificate that identifies the project (CN=Asterios Raptis, O=mystic-crypt-ui, 4096-bit RSA, SHA384withRSA) instead of the previous placeholder certificate CN=Test subject

Version 8.1
-------------

ADDED:

- new plugin system based on pf4j: nine internal plugins that contribute their tools to the "Plugins" menu
- new internal plugin for simple and operated obfuscation
- new internal plugin for verifying checksums
- new internal plugin for converting der files to pem
- new internal plugin for the output console
- new internal plugin for key generation, extended with the modern algorithms X25519, X448, ML-KEM-768 and ML-DSA-65
- new internal plugin for creating X.509 certificates through the certificate wizard
- new internal plugin for hashing and verifying passwords with Argon2id or PBKDF2
- new internal plugin demonstrating ML-KEM and hybrid X25519+ML-KEM key encapsulation
- new internal plugin "Menu Designer" for viewing, editing, applying and saving the application menu as xml
- new user defined menu layout: a menubar.xml in the configuration directory is applied on start
- new settings dialog with a plugins tab (enable, disable, install from zip) and a general tab for the look and feel
- new feature Search, Lock Workspace and Save As, which were unwired stubs before
- new command line interface shipped with the installer as an optional pack

CHANGED:

- the certificate wizard creates and saves a certificate now instead of exiting the application
- menu layout follows the common conventions: Look and Feel and View Mode moved under a new View menu, Help stays last
- the sign-in dialog submits on Enter in the master password field
- each plugin groups its items under its own submenu of the "Plugins" menu
- update of mystic-crypt dependency to new major version 11.0.0, which carries the command line interface
- update of crypt-api dependency to new major version 10.1
- update of crypt-data dependency to new major version 11.1
- update of menu-action dependency to new major version 5.1
- update of model-data dependency to new version 3.2.1
- update of swing-tree-component dependency to new version 3.2
- update of gen-tree dependency to new major version 11.1
- unified all Bouncy Castle artifacts on the jdk18on family, replacing the jdk15on ones
- removed the unused dependencies swingx-all, sqlite-jdbc, jackson-databind, imgscalr-lib, batik-codec, batik-transcoder, jxlayer, swing-layout, swing-worker and bcprov-ext

FIXED:

- fixed a ConcurrentModificationException when closing the application with plugins started
- fixed needless look-and-feel churn on start

Version 8
-------------

ADDED:

- new format of database file not compatible with version 7.x

CHANGED:

- update of gradle to new version 8.8

Version 7.3
-------------

ADDED:

- new feature for an auto type from the mystic crypt entry
- new feature for save before close
- new feature for duplicate mystic crypt entry in table

CHANGED:

- update of gradle to new patch version 8.2.1
- update of gradle plugin dependency io.freefair.gradle:lombok-plugin to new minor version 8.1.0
- update of dependency commons-codec to new minor version 1.16.0
- update of mystic-crypt dependency to new minor version to 8.1
- update of crypt-api dependency to new minor version to 8.6
- update of crypt-data dependency to new minor version to 8.5

Version 7.2
-------------

ADDED:

- new popup menu for duplicate an existing tree node

CHANGED:

- removed spring-boot dependencies

Version 7.1
-------------

ADDED:

- new button for show the password in the mystic entry dialog
- new button for generate a new password in the mystic entry dialog

CHANGED:

- the new dialog is synchronized now with the sign in dialog

Version 7
-------------

ADDED:

- new dependency tree-api in minor version 1.2
- new tab for save properties in the mystic entry entity

CHANGED:

- update of gradle plugin dependency com.github.ben-manes.versions.gradle.plugin to new version 0.46.0
- update of dependency gen-tree to new minor version 7.4

Version 6.1
-------------

ADDED:

- new tab in the mystic crypt entry for adding file attachments

CHANGED:

- update of izpack version from 4.x to new 5.x
- update of dependency spring-boot to new version 2.7.4
- update of io.spring.gradle:dependency-management-plugin to new version 1.0.14.RELEASE

Version 6
-------------

ADDED:

- new dependency 'io.github.astrapi69:state' in version 6

CHANGED:

- update of gradle to new version 7.5.1
- update of dependency spring-boot to new version 2.7.3
- update of dependency lombok to new version 1.18.24
- update of com.github.ben-manes.versions.gradle.plugin to new version 0.42.0
- update of io.spring.gradle:dependency-management-plugin to new version 1.0.11.RELEASE
- update of com.bmuschko:gradle-izpack-plugin to new version 3.2
- update of mystic-crypt dependency version to 8
- update of crypt-api dependency version to 8.3
- update of crypt-data dependency version to 8.2

Version 5.4
-------------

ADDED:

- gradle as build system
- simple checksum feature added
- izpack installer introduced for create installer from application

CHANGED:

- update to new group package name io.github.astrapi69
- update of model-object version to 1.8
- update of model-type-safe version to 1.8
- extracted project properties to gradle.properties

Version 5.3
-------------

ADDED:

- simple obfuscation feature added
- integration of spring-boot
- new look and feel menu items


CHANGED:

- update of parent version to 2.1.4
- update of mystic-crypt version to 5.8
- update of guava version to 27.0-jre

Version 5.2.1
-------------

ADDED:

- obfuscation entry can be delete now

Version 5.2
-------------

ADDED:

- obfuscation entry can be edited now

CHANGED:

- update of mystic-crypt version to 5.5

Version 5.1
-------------

ADDED:

- new obfuscation internal frame created to obfuscate with upper- lowercase operation with indexes

CHANGED:

- removed unneeded .0 at the end of version
- removed old obfuscation internal frame


Notable links:
[keep a changelog](http://keepachangelog.com/en/1.0.0/) Don’t let your friends dump git logs into changelogs
