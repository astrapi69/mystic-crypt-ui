# The lethenon plugin keeps recipients as entries of the vault

A record of the decision taken in [#1281](https://github.com/astrapi69/mystic-crypt-ui/issues/1281), not a rule. The maintainer
decided on 2026-12-29 to build the small address book the issue recommends (its option 4), after the plugin interface has become
an artifact of its own (#1092). The points below are the issue's where it settles them; the ones it left open name their reason.

## The decision

1. **A recipient is an ordinary entry of the vault, marked `lethenon.contact`.** No file of its own and no change to the vault
   format. The title of the entry is the name, and three custom properties, none of them protected, hold the rest:
   - `lethenon.contact` = `1`, the version of the entry's format. This is the marker. An entry of another version is not offered;
   - `lethenon.network` = `testnet` or `mainnet`;
   - `lethenon.address` = the published address in the form lethenon 0.10.0 writes it, with its network and a checksum.

   The last two are the property names the wallet's entry uses (`lethenon-wallet-in-vault-2026-10-30.md`); the marker tells the two
   kinds apart.
2. **Only a published address with its network and its checksum is saved.** An account and the older form of an address without a
   checksum are refused: nobody would notice a typing mistake in the older form, and a mistake in the book would last. The network is
   read from the address, never asked, so the two cannot disagree when the recipient is saved.
3. **The address is checked three times:** when it is saved, every time the book is read, and by `TransferSupport` when it is
   paid. An entry without a title, one whose address does not fit its checksum, and one whose network is not the one the address
   names are left out of the list; they stay entries of the vault.
4. **A wallet is offered the recipients of its own network only**, the network the window names for it. A wallet whose entry
   records no network, and a wallet file, are offered nobody, since either could be on the main network.
5. **One name and one address appear once on a network.** A second recipient of the same name, in capitals or not, and an
   address that is already saved are refused with the reason. Two entries the person makes alike in the vault are both offered: the
   list shows the end of each address beside the name.
6. **The vault is where a recipient is renamed or deleted.** The plugin only adds. The book keeps nothing of its own. The send
   window reads the entries again whenever something is typed or chosen, when the list opens, when the window comes back to the
   front, and at the click on **Send**. **An address the window named somebody for is taken out of the field when the entry has
   another address or another name by then or is gone**, and the window says that the recipient has to be chosen again: an outdated
   address under a familiar name is the one mistake a person cannot see. It does not matter whether the address was chosen in the
   list, pasted or saved from this window, since the name stands beside it all the same. A new name counts as well, because two
   entries may have swapped their names, and a click on **Send** in a window behind another one shows the new name too late. An
   address nobody is named for stays. When the vault closes or is locked, the list and the names go, and with them the addresses
   under a name and the last line the window said.
7. **A line before an export.** The list says whom the wallets of this vault pay, which the chain does not say of a published
   address. So the dialog of a KeePass export says how many recipients the file names, and the export of chosen entries counts
   those among them that still carry the address in the file (point 7 of `plugin-vault-access-2026-10-31.md`). Saving an attachment
   says nothing about a recipient, since the book keeps nothing in one.
8. **The field decides, the list and the line follow it.** Choosing a recipient fills in the whole address. Pasting an address
   that is saved chooses its recipient, and the line says `saved as ...` before what kind of address it is. The line also names a
   recipient of the other network, whom the list does not offer; the transfer to such an address is refused as before. Of two
   entries with one address the chosen one is named. The transfer goes to what the field holds, as before.

## What it does not protect against

Whoever can change the open vault can change a saved address, or save one under a familiar name, and it is then chosen again and
again. The encryption of the vault guards the entries, and the end of the address stands beside each name; comparing it with what
the recipient gave you is still up to the person who pays.

## Rejected

- **A file of the plugin's own**: a list of recipients outside the vault would be readable without its password.
- **Entries without a marker** that the user copies from: the plugin cannot read them, so the send window could not offer them.
- **Recent recipients from the history**: a payment to a published address leaves only a one-time destination in the chain, so
  the usual payments would be missing.
- **Import and export of its own**: the KeePass export of chosen entries exists, and nobody asked for more.
- **Several markers per contribution**: a change of the plugin interface that is not needed, because a plugin can bring several
  contributions (point 9 of `plugin-vault-access-2026-10-31.md`).
