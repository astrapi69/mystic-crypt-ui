# A lethenon wallet lives in the vault

A decision record, taken on 2026-10-30 by the maintainer on the draft that proposed three options and
recommended the first. The code this describes is built after the tests for it are written and red.

## The decision

1. **The wallet is stored as an attachment, sealed.** The wallet file (the `LETHWF` bytes, as lethenon
   writes them, under the wallet password) is the attachment `wallet.lethwf` of one vault entry. The
   wallet password is **not** stored in the vault. The 24 words are the offline backup: the plugin
   shows them once, at creation, and says plainly that they must be kept offline. They are never stored
   in the vault and never exported.
2. **The wallet format has no network field.** A wallet is the 32 bytes of entropy and nothing else, as
   lethenon has always written it. The network (testnet or mainnet) is a hint on the vault entry, not
   part of the wallet.
3. **No new entry type and no change to the vault format.** A wallet is an ordinary entry, marked by its
   own custom properties, which the vault model carries per entry (`MysticCryptEntryModelBean`,
   `properties` and `protectedPropertyKeys`):
   - `lethenon.wallet` = `1`, the wallet format version. This is the marker. An entry is a wallet only
     when this property is present and the attachment `wallet.lethwf` is there as well; any other shape
     is an ordinary entry.
   - `lethenon.network` = `testnet` or `mainnet`, optional, a hint for the user. It is not part of the
     wallet and carries no secret.
   - `lethenon.address` = the wallet's published address, in the text form of `PublishedAddress.toText()`,
     **not protected** (decided by the maintainer on 31 October 2026). The address is public: it is what
     the user hands out to be paid. Keeping it on the entry lets the wallet overview and the backup check
     work without the wallet password; without it, both would have to unseal the attachment first. It is
     a copy, so it can disagree with the attachment: every time the attachment is unsealed, the plugin
     derives the address from the unsealed wallet and compares it with this property. When they differ,
     the plugin shows a clear warning that names both addresses and says that the entry's address does
     not belong to its wallet, and it does not silently overwrite either one. The warning (text T6) is
     asked on every unseal through the vault, with "Close" as the default; "Use the wallet's address"
     replaces the recorded address only after a second question that names the old and the new one
     (T6a), and only while the entry still records the address that was shown (#716).
     The overview, the copy button, the QR code and both questions write the address for the network
     the entry names, in the form lethenon 0.10.0 writes it, with its network and a checksum (#924).
     The property itself keeps the text form above: lethenon 0.9.0, which mystic-crypt-ui 8.19 ships,
     does not read the newer form and would warn of an address that is not the wallet's. An entry that
     records the newer form is read too.
   - `lethenon.account.ml-dsa-65` = the public key of the wallet's ML-DSA-65 account, in the text form
     of lethenon's `Bytes`, **not protected** (decided by the maintainer on 31 October 2026, #700). The
     balance of a wallet is the sum of its two accounts and of the one-time payments to its address.
     The Ed25519 account's key is the address's spend key (`PublishedAddress.spendKey()`, measured
     against lethenon 0.8.0), so the address already gives it; the ML-DSA-65 account's key is not in
     the address. With this property the overview reads both accounts' balances from the chain without
     the wallet password. It is public data of the same kind as the address: whoever opens the vault
     can follow both accounts in the chain, as the address already lets them follow the first. It is
     written when a wallet is created, taken over or restored, and added to an older entry the next
     time its attachment is unsealed. Like the address it is a copy: every unseal derives the key from
     the wallet and compares it with the property. When they differ, a dialog says that the overview
     counts an account the wallet does not have, with "Close" as the default, which changes nothing;
     only "Use the wallet's key" writes the wallet's own key on the entry.
   - `lethenon.waiting` = the transfers sent from the wallet's two accounts that still wait for a block,
     **not protected** (decided by the maintainer on 29 December 2026, #921; see "A transfer that was
     dropped" below). There only while a transfer waits, or was dropped and the person has not taken
     note. One line: `1`, the version of the value, then for each transfer a space, when the chain file
     it waits next to was made (`Instant.toString()`), `=` and the transfer in hex, as lethenon's
     `CanonicalEncoding` encodes it, without its signature. A value that starts with another version is
     neither read nor written over. A transfer in it that cannot be read is left out, and is gone with
     the next write.
   The title reads `lethenon wallet (testnet)` or `lethenon wallet (mainnet)` for people; the plugin
   reads the property, not the title.

   Why a property and not the URL field: the vault model carries custom properties with their protection
   flag, and they survive a KDBX round trip through KeePassXC 2.7.6 (`KdbxRoundTripKeepsEveryFieldUiTest`,
   11 tests, all green, including "custom properties survive, including the protected one"). The URL is
   a field the user sees and edits as an address, so a marker there is one accidental edit away from
   gone.
4. **Export.** Wallet attachments are exported like every other attachment, still sealed. The export
   dialog shows one short line before the export starts: the file contains sealed lethenon wallets; the
   wallet password is needed to use them; the 24 words are not in the file.
5. **Unsealing happens in memory only.** Opening the wallet from the vault reads the attachment bytes and
   unseals them with the wallet password, which the user types at the moment of the action. Nothing is
   written to disk. The library provides the byte API for this (see below), not a temporary file.
6. **Wiping.** Until mystic-crypt 13.9 is released, the unsealed secret is held as character arrays and
   zeroed when the vault locks or closes, the pattern of #294. After that release the same secrets move
   to `SecretCopies` (mystic-crypt#227).
7. **The words in the vault are the user's choice.** Off by default. Option 2 is allowed as an explicit
   user choice, with the risk named (section "The words in the vault, as the user's choice").
8. **Locking.** The lock invariant stays. With no open vault no wallet action is offered; locking clears
   every buffer that holds an unsealed wallet.

## The balance in the overview (added 31 October 2026, #700)

The overview shows the balance without asking for the wallet password (draft 01): the two accounts'
balances, read from the configured chain with the keys the entry carries (the address and
`lethenon.account.ml-dsa-65`). One-time payments to the address can only be found with the private
view key, which is sealed in the attachment. They are therefore checked on request: "Check incoming
payments" asks the wallet password, unseals the wallet in memory, scans the chain, shows the result,
and keeps nothing. Until they are checked, the overview says under the balance that the number is
without unchecked incoming payments, so it is not read as the whole sum. Holding the view key for the
session was rejected: it would keep a part of the unsealed wallet in memory, against decision 5.

## A transfer that was dropped (added 29 December 2026, #921)

A transfer can leave the waiting list without getting into a block, and nothing told the person. The
overview remembers the transfers of the wallet it saw waiting, and names one that no longer waits and
is in no block of the chain. The first step, decided by the maintainer on 10 December 2026, kept them
in memory alone, so a transfer dropped while the window was closed was not seen.

Decided by the maintainer on 29 December 2026: the wallet's entry keeps the transfers that still wait,
in the property `lethenon.waiting`, and only those. One that is in a block leaves the entry. What was
paid is read from the chain, as the history window does, so the vault holds no payment history. A
change by the plugin writes no version into the entry's history. An import of an earlier KDBX export of
the vault can bring an old list into it.

- A transfer that was dropped stays in the entry until "Understood", or it would be named only once,
  in a window that may close before anybody read it.
- The entry is kept at a click on "Send" and at every reading of the overview, and it is written only
  when what waits changed, since every write leaves the vault to be saved. This write changes the one
  property and nothing else in the entry. A vault that cannot be written keeps what it has; the open
  window then remembers alone, as in the first step.
- Only the chain file a transfer waits next to can call it not paid. A vault that is synchronised to
  another computer meets a chain file that knows nothing of the transfer, and a second chain file may
  have grown apart from the first and hold another transfer of the account in its place, while the first
  still takes the one that waits. Such a file is asked only whether the transfer is in one of its
  blocks. When another transfer has its place there, the entry forgets it without a word, since its own
  chain file may be gone and nothing else would ever remove it; if it does still wait next to its own,
  the next reading of that file puts it back.
- A chain file is recognised by when it was made, which names neither the computer nor a folder. That
  stays when the file is written or renamed, and a copy made with `cp` has another one (measured on ext4
  with JDK 25). A file that was copied by a program that sets the time of the original, or restored in
  place from a backup, counts as the same file. Where the file system does not record when a file was
  made, the entry keeps nothing.
- A reading judges only what the entry kept when it began. A transfer sent while the chain file was
  being read is not in what was read, and still waits.
- Whoever can write the chain file can write any transfer into its waiting list, so one counts as the
  wallet's only when the wallet's account signed it. The entry keeps no signature: whoever can write the
  vault can replace the recorded account as well, and a signature of ML-DSA-65 takes 3309 bytes for each
  transfer. A transfer in the entry whose sender is not one of the wallet's accounts, or whose network
  this plugin does not know, is not named.
- The entry's own dialog shows the property like any other. When it was opened before a transfer was
  sent, its "OK" writes the older list back; the next reading of the overview puts right what still
  waits.
- A transfer whose block a longer chain leaves out is named only by a window that was open meanwhile:
  the entry forgot it with the block.
- A payment from a one-time address, as "Sweep" sends it, does not come from one of the two accounts
  and is not kept.

A false "not paid" would invite paying twice, so the overview takes a transfer for dropped only when
it was in the waiting list neither before nor after the chain was read and is in none of its blocks.
The notice can now come in a later session, so it asks to send again only "if you have not done so
since".

## The history of a wallet (added 29 December 2026, #921, astrapi69/lethenon#266)

"Show the History" lists what the replayed chain says about a wallet, and how deep each movement lies
in it. It opens the wallet with its password for one reading, since payments to the address are found
only with the private view key, and stores nothing: no history, no view key, no list of what was sent.
So it does not show a transfer that was dropped before it got into a block; the overview names that one
(previous section). The maintainer decided on 29 December 2026 that the vault keeps no list of what was
sent, only what still waits.

## The windows and the wallet file (added 31 October 2026, #718)

The tool windows that sign (Send, Mine, Sweep, Run a Node) take the wallet the overview shows, from the
vault, whenever one is chosen; their wallet file field is then hidden. The field stays for use without
a vault wallet, which the tools allow since #232, and while it shows, a sentence under it says that the
wallet comes from the file because no wallet of the vault is chosen in "Wallet". Decided by the
maintainer on 31 October 2026 (option A); the rejected options were removing the field, with wallet
files left to the command line, and keeping it only in "Show a Balance".

## What lethenon needs (library first)

`WalletFile` gets a byte API next to the path API, with the same format and the same checks:

- `static Wallet read(byte[] sealed, char[] password)` - opens a wallet from its bytes;
- `static byte[] toBytes(Wallet wallet, char[] password)` - seals a wallet to bytes.

The path API is written in terms of these. No change to the on-disk format, so existing wallet files
open unchanged. Nothing here is a temporary file in the plugin.

## Tests first (red before the code)

In lethenon:
- a wallet sealed with `toBytes` opens with `read` and yields the same entropy;
- a wrong password is refused, with the same message the path API gives;
- a file written by the path API opens through the byte API, and the reverse.

In mystic-crypt-ui, the lethenon plugin:
- create in the vault: the wallet attachment exists, the entry carries the marker, the 24 words are shown
  once and are not in the vault;
- take over an existing wallet file: it opens, the original file is left untouched, the user decides
  whether to delete it;
- export a wallet to a file: only after confirmation, with the warning that the file lies outside the
  vault;
- restore from 24 words directly into the vault;
- no decrypted wallet on disk: the test directory is listed before and after each action;
- after lock, no buffer the test holds still contains secret bytes;
- a locked vault offers no wallet action;
- a KDBX export carries the sealed attachment and not the words;
- unsealing checks the address: when `lethenon.address` equals the address of the unsealed wallet, no
  warning; when it differs, a warning that names both addresses, and neither the property nor the
  attachment is changed.

## Backup assistant (added 30 October 2026)

Part of "wallet in the vault". The assistant makes the 24 words and the wallet file survive a lost
vault and a lost computer, and tells the user whether it has checked that they do.

### What it does

1. **Words, once.** At creation, and later on request, the plugin shows the 24 words once, with the
   request to write them down on paper or on an offline medium. It then asks for three words chosen at
   random, for example the 4th, the 11th and the 19th, to confirm they were written down. A wrong answer
   is refused and the question repeats. The words are never stored: not in the vault, not on disk.
   After they are shown, the buffers holding them are overwritten.
2. **Wallet file, to a place the user picks.** The sealed `LETHWF` file is written to a location the
   user chooses, for example a USB stick. After writing, the plugin reads the file back and shows its
   SHA-256 checksum, so the user can compare it with the copy on the stick.
3. **Backup check.** The user types the 24 words. The plugin derives the address from them and compares
   it with the address of the wallet in the vault. The result is one clear line: matches, or does not
   match. No file is written by this step. A word that is not in the BIP-39 list is not a mismatch but a
   typing error: the check refuses it and names the word and its position, asking lethenon's
   `SeedPhrase.isKnownWord` rather than reading the text of an exception (decided by the maintainer on
   31 October 2026; the method comes with lethenon 0.8.0, lethenon#261). A word of the list in the wrong
   place, or two swapped, fail the phrase's checksum or give another address: that is the mismatch.
4. **State shown.** After a successful check, the vault entry gets the property `lethenon.backupVerified`
   with the date of the check (ISO 8601). The wallet overview shows a clear notice while the property is
   absent, and a gentle reminder once the last check is older than the interval set below.
5. **Plain explanations.** The texts say, in simple words: the 24 words restore the wallet on any
   computer; the wallet file is the wallet's data, sealed; the wallet password opens the file. The words
   are not put into the vault, because a vault that holds them is a vault that gives the whole wallet
   to whoever opens it.

### Limits, stated

- Java strings cannot be overwritten. The words are handled as character arrays, as in #294: since
  astrapi69/lethenon#311 the plugin makes no String of the whole phrase to hand to lethenon or to take
  from it, and it overwrites the arrays it copies the words into once the action they were made for is
  done. A wallet is closed when the action it was unsealed for is done, which overwrites its entropy and
  its seed; the key pairs made from it are objects of the JDK and are left to the garbage collector. A
  single word is still a String where a text field, a label or the model of the 24 fields holds
  it, and a pasted phrase comes from the clipboard as one. The string copies that Swing components hold,
  as recorded in `locking-keeps-the-content`, cannot be cleared from here; the words are not put into
  text components where avoidable. The host keeps every custom property of an entry as a String
  (`MysticCryptEntryModelBean.properties`, part of the vault format), so the stored words are a String in
  the opened vault as well; making them `char[]` would be a change of the format and a decision of its
  own (#852).
- The check compares addresses, so it proves that the typed words produce the wallet's address. It does
  not prove that the words are the only copy written down.

### The interval for the reminder

- **180 days**, decided by the maintainer on 31 October 2026. The reminder appears once the date in
  `lethenon.backupVerified` is more than 180 days before today; a successful check resets it.

### Tests (before the code, red first)

- asking the three words: a wrong word is refused; the right three pass; the positions are random per
  request (two requests in a row do not ask the same positions in the same order, to be checked over 50 runs in the test; not measured yet)
- the check: the right 24 words match the vault's wallet; one word wrong does not match; a shorter or
  unknown list is refused with a reason that names the count or the word
- the property: after a successful check `lethenon.backupVerified` holds today's date; after a failed
  check it does not change
- no words on disk: the test directory is listed before and after the show, the ask and the check, and
  no file holds a word of the phrase
- no decrypted wallet on disk: the same directory test, for each step
- after each step, every buffer the test holds that was filled with words or entropy is zeroed
- the export: the sealed file is written to the chosen location, reads back with the same checksum, and
  the printed checksum equals the SHA-256 of the file
- the export shows the sealed file only; no decrypted copy is written in between
- the reminder: none on day 180 after the last check, one on day 181; none while the property is absent
  (that case shows the notice instead); none again after a new successful check

## The words in the vault, as the user's choice (option 2, added 30 October 2026)

The default stays option 1: the words are not in the vault. The user may choose otherwise, deliberately:

- Off by default. At creation and in the backup assistant the plugin offers "Store the words in the
  vault as well", with the plain warning: whoever can open the vault then has the whole wallet, also
  without the wallet password. For wallets of real value, an offline paper copy is recommended in
  addition.
- Stored as a protected custom property `lethenon.mnemonic` on the wallet entry. It is written only
  after that explicit choice.
- Exported to KDBX with the protection flag, like every protected property. The export warning from
  decision 4 applies, and it names the words.
- Still checked: a user who stores the words goes through the three-word question and the backup check
  as well, the same as everyone.
- Removable at any time, with "Remove words from vault" in the overview and a confirmation of its own
  (#821, #854). Removing deletes the property from the entry and overwrites the buffers the plugin owns.
  The opened vault may keep an immutable String copy in memory until it is garbage collected or the
  program exits; after the vault is saved, the words are not written to the vault file (#852).

Risk, named: a stolen unlocked or opened vault, or a vault file copied and opened with the master
password, gives the attacker the full wallet with no second factor. This is the reason for the default.

Tests (red first): storing happens only after an explicit choice; a KDBX round trip keeps the property
protected; after removal the property is gone and no buffer the test holds contains the words.

## Rejected

- **Both** (option 3): two copies of the same full key, and no gain in recovery.
- **A new entry type**: a format change to the vault, which needs its own decision.
- **The URL field as marker** (first draft of this record): visible and editable as an address; the
  property above survives the same round trip and is not shown as one.
- **A network field in the wallet format**: a change to lethenon's format, for a fact the title already
  carries.
