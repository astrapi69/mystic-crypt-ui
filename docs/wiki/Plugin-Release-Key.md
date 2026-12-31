# Release Key Status

This tool shows what a GnuPG home holds: every OpenPGP key in it, what each key is for, when it
expires, whether its secret part is on this computer or kept offline, and whether gpg keeps a
revocation certificate for it. It is meant for whoever signs releases with an OpenPGP key and wants
to see, before a release, that the signing subkey is here, the primary key is not, nothing has
expired and a revocation certificate is at hand. It is just as useful for any other OpenPGP key you
keep with gpg.

It only reads. Nothing is written to the GnuPG home, nothing is decrypted, no passphrase is asked
for, gpg itself is never run and nothing goes over the network. One window of the same plugin talks to
key servers, and only when you press its buttons: it publishes the public key, see
[Publish the public key](#publish-the-public-key). Six others ask for a passphrase: one
signs a file with such a key, see [Sign a file](#sign-a-file), one makes the certificate that can revoke it
one day, see [Make a revocation certificate](#make-a-revocation-certificate), one makes a new signing subkey for it,
see [New signing subkey](#new-signing-subkey), one gives a subkey a later expiry, see
[Extend the expiry of a subkey](#extend-the-expiry-of-a-subkey), one copies its secret keys, see
[Copy secret keys](#copy-secret-keys), and one revokes a subkey that was replaced or that somebody else may have,
see [Revoke a subkey](#revoke-a-subkey). And one hands a file to gpg, after you read what it
holds: see [Import a file into GnuPG](#import-a-file-into-gnupg).

Not sure where to start, because the signing subkey expires soon or you need a new one? One window lists the steps
in their order and opens the right window for each: see [The steps in their order](#the-steps-in-their-order).

If you name your release key in the settings, the application also tells you when one of its keys is about
to expire, without being asked: see [The warning before a key expires](#the-warning-before-a-key-expires).

## Where to find it

**Plugins** menu, submenu **Release Key**, item **Key Status**.

The item only appears once the release key plugin is installed and enabled; the installer ships it.
If the **Plugins** menu is missing entirely, no plugin is installed yet; see [[install-a-plugin]].
The item is enabled while a database is open; before you sign in, and while the workspace is
locked, it is greyed out. Locking the workspace closes an open **Release Key Status** window.

A second item of the same submenu, **Offline Media**, shows what an offline medium holds of a key;
it is described [below](#offline-media). The third, **The steps in their order...**, leads through the
others ([below](#the-steps-in-their-order)). These are the others:

- **Sign a file...** writes a detached signature for a file ([below](#sign-a-file)).
- **Make a revocation certificate...** prepares for the day the key is lost
  ([below](#make-a-revocation-certificate)).
- **New signing subkey...** makes a new subkey for a release key ([below](#new-signing-subkey)).
- **Extend the expiry of a subkey...** lets one that is there expire later
  ([below](#extend-the-expiry-of-a-subkey)).
- **Copy secret keys...** copies secret keys for the offline media, for a build server or for this computer
  ([below](#copy-secret-keys)).
- **Import a file into GnuPG...** lets gpg take what the others made ([below](#import-a-file-into-gnupg)).
- **Revoke a subkey...** revokes a subkey once another one signs in its place, or at once when somebody else may
  have it ([below](#revoke-a-subkey)).
- **Publish the public key...** puts the public key on the key servers and compares what they hand out with
  yours ([below](#publish-the-public-key)).

The windows speak German when the system does. This page quotes the English texts.

## Using it

The window opens inside the main frame and reads the configured GnuPG home at once (see
[Settings](#settings)), so it usually shows something before you touch anything.

1. **GnuPG home:** is the directory to read. It starts with the home from the settings; when that is
   blank, with the one gpg itself uses: the directory `GNUPGHOME` names, else `~/.gnupg`. The
   **...** button opens a directory chooser that also shows hidden directories, so `~/.gnupg` can be
   picked.
2. **Release key:** narrows the table to one certificate. Type the fingerprint or the long key id of
   its primary key; left blank, every certificate of the home is shown.
3. **Read** reads the home again with what the two fields say now.

The table has one row per key, the primary key of each certificate first and its subkeys below it.
The bold line under the table says what was read, or why nothing could be:

| Line | Meaning |
|---|---|
| `3 certificate(s) in /home/you/.gnupg` | No release key named; every certificate of the home is in the table. |
| `The release key, read from /home/you/.gnupg` | The named key was found; the table shows its certificate only. |
| `The release key 0123... is not in /home/you/.gnupg` | No certificate of the home has that primary key. The table is empty. |
| `Could not read the GnuPG home ...: ...` | The directory is missing, or its keyring cannot be read; the reason follows the colon. The table is empty. |

An empty table with `0 certificate(s)` means the home has no keybox, or a keybox without keys. An
empty table after an error is never an empty keyring: the line says which of the two it is.

### Naming the release key

The release key is found by its primary key, not by a subkey. Any of these forms works, and they all
find the same certificate:

```
0123456789ABCDEF0123456789ABCDEF01234567
0123 4567 89AB CDEF 0123  4567 89AB CDEF 0123 4567
0x89ABCDEF01234567
89abcdef01234567
```

Upper or lower case, spaces, and a leading `0x` do not matter. The shortest accepted name is the long
key id, the last 16 hexadecimal characters of the fingerprint. A short key id of 8 characters is
not accepted, because it is too easy to collide with: it gives "is not in", whatever the home holds.

### What the columns mean

| Column | What it shows |
|---|---|
| **key** | `primary` for the certificate's primary key, `subkey` for each of its subkeys. |
| **fingerprint** | The key's full fingerprint in groups of four characters, the way gpg prints it, so it can be compared by eye. |
| **use** | What the key may do, in gpg's letters: `S` sign, `C` certify, `E` encrypt, `A` authenticate, for example `[SC]` or `[E]`. `[]` when the key carries no flags. |
| **algorithm** | The key's algorithm in the names gpg uses: `rsa4096` (with the key size), `ed25519`, `cv25519`, `nistp256`, `nistp384`, `nistp521`, another curve by its name, or `algorithm` with OpenPGP's number for anything else. |
| **created** | The day the key was made, in UTC. |
| **expires** | `never`, a day, or `expired` followed by the day it expired, compared with today in UTC. For a revoked key `revoked` with the day of the revocation, followed by `nothing it signed counts` when that holds for its older signatures too (see [Revoke a subkey](#revoke-a-subkey)). |
| **secret part** | `here`, `offline` or `unknown`, see below. |
| **revocation certificate** | Primary keys only: `valid`, `absent` or `not valid`, see below. |
| **user ID** | Primary keys only: the certificate's first user ID, for example `Your Name <you@example.org>`. |

**secret part** answers where the key's secret half is, as far as this one home can tell:

- `here`: the home's `private-keys-v1.d` holds it. gpg can sign or decrypt with this key on this
  computer. For a signing subkey that is what you want.
- `offline`: the home has no secret part for this key. For a primary key you keep on an offline
  medium, with only a stub in the daily keyring, this is the wanted state.
- `unknown`: it cannot be told. Either the key's algorithm is one the tool does not match (it
  matches RSA and elliptic curve keys, so a DSA or ElGamal key gives `unknown`), or a file in
  `private-keys-v1.d` could not be read. "offline" would then be an answer that can be wrong, so the
  tool does not give it.

The match is made without decrypting anything: every key file in `private-keys-v1.d` carries the
public half of its key in the clear, and that is compared with the keys of the keyring.

**revocation certificate** is about the file gpg writes into `openpgp-revocs.d` when it creates a
primary key, named after the key's fingerprint with `.rev` appended:

- `valid`: the file is there and holds a key revocation signature that verifies against this
  primary key. Imported when needed, it would revoke the key.
- `absent`: there is no such file. If you moved the certificate somewhere safer, off this computer,
  this is what you see, and it says nothing about that copy.
- `not valid`: a file is there, but it holds no key revocation signature that verifies against this
  primary key: it is unreadable, belongs to another key, or is a signature of another kind. It would
  not revoke the key when you need it to.

## Offline media

**Plugins** menu, submenu **Release Key**, item **Offline Media**. The window **Release Key Offline
Media** shows what the folder of a mounted offline medium holds of a key, in the layout the
release-key steps of the lethenon project write (`docs/launch/release-key.md` in its repository):
per key `<keyid>-secret.asc`, `<keyid>-public.asc` and `<keyid>-revoke.asc`, the key id being the
long id of the primary key, and `ownertrust.txt` beside them. `release-key` may stand in the place of
the key id, also with a word on what the copy is for, as in `release-key-signing-secret.asc`. It
answers the question those steps
ask before the primary key leaves the computer: does this medium hold the primary key itself, or
only a stub of it?

Like the status window it only reads. Nothing is written onto the medium, nothing is decrypted and
no passphrase is asked for: the secret copy is read for the public data it carries in the clear and
for the form of its secret part.

1. **Medium folder:** is the folder on the mounted medium that holds the copies. It starts blank,
   and nothing is read until a folder is named. The **...** button opens a directory chooser.
2. **Read** reads that folder, and looks for the working folders on this computer (see below).

The table has one row per key that has a copy in the folder:

| Column | What it shows |
|---|---|
| **key id** | The long key id the file names start with, or that of the key in a `release-key` copy, in upper case. |
| **fingerprint** | The primary key's fingerprint in groups of four characters, read from the secret copy, else from the public copy; `(unreadable)` when neither could be read. |
| **secret copy** | What `<keyid>-secret.asc` holds for the primary key, see below; of several secret copies of a key the one that holds the most counts. |
| **public copy** | `present` or `missing`: whether `<keyid>-public.asc` is there. |
| **revocation certificate** | `valid`, `absent` or `not valid` for `<keyid>-revoke.asc`, judged against the primary key the same way as in the status window. |
| **expires** | When the primary key expires: `never`, a day, or `expired` followed by the day; `unknown` when no copy of the key could be read. |

**secret copy** is the column the release-key steps care about:

- `primary key`: the copy holds the primary key's secret part. This medium can certify and renew.
- `stub only`: the copy holds only a stub, which is what gpg exports from a home whose primary key
  was already taken offline. It cannot stand in for the offline primary key. `gpg --show-keys`
  prints `sec` for such a file too, so this is easy to miss by eye.
- `no copy`: there is no `<keyid>-secret.asc` in the folder.
- `unreadable`: the file is there, but it is not an OpenPGP secret key ring of this key. A copy
  larger than 1 MiB is not read and counts as unreadable; no exported key of a person comes near
  that.

The bold line under the table says what was read, or why nothing could be:

| Line | Meaning |
|---|---|
| `No medium read yet: name the folder of a mounted offline medium` | No folder is named, so nothing was read. |
| `1 key(s) in /media/you/stick/release-key-offline, owner trust present` | The folder was read. `owner trust present` or `missing` says whether `ownertrust.txt` is there. `0 key(s)` means the folder holds no copy named like the ones above. |
| `Could not read the offline medium ...: ...` | The folder is not there, or it cannot be listed; the reason follows the colon. The table is empty. |

The line below that one is about this computer, not about the medium. The release-key steps work
in three folders in your home directory, `release-key-offline`, `release-key-ci` and
`release-key-step9`. They hold secret key material that is protected by passphrases only, and step 9
removes them once the primary key is offline. `Still on this machine, for step 9 of the release-key
steps to remove: ...` names the ones that are still there; `No working folder of the release-key
steps is in ...` says that none is. Only whether the folders exist is looked at, never what is in
them.

## The steps in their order

**Plugins** menu, submenu **Release Key**, item **The steps in their order...**. The window **Release Key Steps**
leads through what has to be done with a release key every few years. The order is what matters: gpg on this
computer learns first what was made, everybody else before anything is signed with it, and a subkey is revoked
last. That way every signature can be checked all the time. Only for a subkey somebody else may have is it the other
way round: its revocation comes first. The window reads your GnuPG home and changes nothing;
each step is done in its own window.

1. **Release key:** shows the release key of the [settings](#settings), or the only key of the home, and below it
   every subkey that signs with the day it expires. With several keys and none named in the settings it asks you to
   name one there. **Read Again** reads the home and the settings once more, after an import for one.
2. **What happens:** is what the steps are taken for:

   | Choice | Steps |
   |---|---|
   | `The signing subkey expires soon and goes on` | [extend the expiry](#extend-the-expiry-of-a-subkey), [import the file](#import-a-file-into-gnupg), [publish the public key](#publish-the-public-key), [copy the secret keys onto both offline media](#copy-secret-keys), [look at the media](#offline-media) |
   | `A new signing subkey, the first one or in place of another` | [make a revocation certificate](#make-a-revocation-certificate) unless you have one, [make the subkey](#new-signing-subkey), import the file, publish the public key, copy the subkey onto both offline media, copy it [for the build server](#copy-secret-keys), [revoke the old one](#revoke-a-subkey), import that file, publish again, look at the media |
   | `Somebody else has the signing subkey or may have it` | [revoke the subkey](#revoke-a-subkey), import that file, publish the public key at once, then make a new subkey, import the file, publish again, copy the new subkey onto both offline media and for the build server, sign again what still has to count, look at the media |

3. The table lists the steps from the first to the last. Choose one, and **Details:** below say why it is taken and
   what to look out for.
4. **Open the Window** opens the window of the chosen step. The one that copies keys is set to what the step is for,
   the offline media or the build server, and the one that revokes a subkey to the reason.

The window does not tick off what is done: what a medium holds or whether a release was accepted cannot be seen from
here. What can be seen, the subkeys your GnuPG home knows and the day each one expires, stands at the top.

Which of the three? Extend the subkey while nobody else can have it: nothing changes for a build server that signs
with it. Make a new one when you want another algorithm, or a new key every few years. Take the third as soon as
somebody else might have the subkey, for example after a break-in on the build server, even if you are not sure.

## Sign a file

**Plugins** menu, submenu **Release Key**, item **Sign a file...**. The window **Sign a File** signs
a file with a key of a GnuPG home and writes an armored detached signature beside it, `<file>.asc`:
the form a release is published with and `gpg --verify` checks. The file and the GnuPG home are
read, never changed.

1. **File:** is the file to sign. The **...** button opens a file chooser.
2. **Signature:** shows where the signature goes. It follows the file and cannot be edited.
3. **GnuPG home:** is the home with the key that signs. It starts with the home from the settings,
   like the status window; **Read** reads the keys of another home.
4. **Signing key:** offers the keys of the home that are marked for signing (`S`) and whose secret
   part is there, each with its fingerprint, its algorithm, whether it is a primary key or a
   subkey, when it expires, and its user ID. The only key of a home is chosen at once; of several,
   you choose. The line below says how many there are, and how many are `Not offered` because their
   secret part was not found although it is not known to be offline: a key on a smartcard, one of an
   algorithm the reader does not match, or one whose file could not be read.
5. **Sign** checks that a file and a key are chosen, asks before it replaces a signature that is
   already there, and then asks for the passphrase of the key. A signature that appears while you
   type is asked about as well. The passphrase is used for this one signature and not kept: the
   window has no field for it, the dialog is emptied, and the process that got it ends with the
   signature. A key without a passphrase signs whatever is typed.

The signing takes a few seconds, because it starts a process of its own, and longer for a large
file. The process is given two minutes and one second more for every 5 MiB; one that takes longer is
ended. The bold line says how it ended, and **Details:** below it says more:

| Line | Meaning |
|---|---|
| `Signed, and the signature is valid: /path/file.zip.asc` | The signature was written, read back and checked against the file and the key's certificate. Details name the key that signed and the time. |
| `Not signed` | No signature was written; an earlier one is still there as it was. Details say why: nothing chosen, a wrong passphrase, an expired key, a process that is not protected, or a file that changed while it was signed. In that last case Details say that the secret part does not belong to its certificate, because the signature does not verify. |
| `The signature is not valid, do not use it` | A signature was written, but it does not match the file, for example because the file changed after it was signed. Delete it and sign again. |
| `The signature could not be checked, do not use it` | A signature was written, but it or the key's certificate could not be read afterwards; Details say why. Check it with `gpg --verify` or sign again. |

### How the passphrase is protected

The application does not sign in its own process. It starts itself a second time in the hardened
mode of the command line ([[The-Command-Line]], "The hardened mode") and sends the passphrase to
that process on its standard input, never as an argument. Before that, the process reports how it
is protected:

- **Required:** no other process can attach to its JVM, no agent is loaded into it, a crash writes no
  core dump, and on Linux it is not dumpable, so another program of the same user cannot read its
  memory. If one of these is missing, the passphrase is not sent, nothing is signed and Details name
  the protection that is missing.
- **As far as the system allows:** on Linux the memory is locked, so it cannot be swapped out to
  disk. Many systems limit how much memory a process may lock; the file is then signed all the same
  and Details add a note that the memory could not be locked.
- **On Windows and macOS** only the switches of the JVM apply. The file is signed, and Details say
  so.

This protects the passphrase in the process that signs. The window you type it into is part of the
application, which has no such protection.

Locking the workspace, by hand or after the idle time, closes the window and with it the passphrase
dialog: what was typed is discarded and nothing is signed. A signing that already runs is finished.
Closing the application ends it, and the process with it; only an application that is killed leaves
its process to finish the signature.

## Make a revocation certificate

**Plugins** menu, submenu **Release Key**, item **Make a revocation certificate...**. The window **Make a
Revocation Certificate** prepares for the day the secret part of the primary key is lost, or somebody else has
it. On that day nobody can revoke the key with a key that is gone; the certificate can, without any key and
without a passphrase. Make it while the primary key is at hand, best together with the key itself.

**The key is not revoked by this.** The window writes a file and nothing else. The file of the primary key is
read and never changed, and nothing is written into a GnuPG home. Whoever imports the file and publishes the key
revokes it, for good: that is what it is for, and why it is kept where nobody comes across it.

1. **GnuPG home:** is the home that knows the release key. It is only read, to offer its keys by name. **Read**
   reads the keys of another home.
2. **Release key:** offers the primary keys of the home, wherever their secret part is.
3. **File of the primary key:** is the file with the primary key's secret part, on the mounted offline medium.
4. **New file:** is where the certificate goes. Nothing is proposed, because the place beside the primary key is
   the wrong one: whoever loses that medium would lose both. The **...** button starts with the name
   `release-key-revoke.asc`, which the **Offline Media** window knows. A file that is already there is never
   overwritten.
5. **Make the Certificate** checks what is filled in, asks for the passphrase of the primary key and writes the
   certificate.

The bold line says how it ended, and **Details:** below it says more:

| Line | Meaning |
|---|---|
| `The revocation certificate is in /media/you/third-place/release-key-revoke.asc` | The file was written. Details name the key and say where the file belongs. When it lies beside the primary key, they say to move it. |
| `No revocation certificate was made` | Nothing was written. Details say why: something not filled in, a wrong passphrase, a file that holds only a stub of the primary key, a new file that is already there, or a process that is not protected. |

**Where it belongs:** apart from the key and from its copies, for example printed on paper and on a medium in a
third place. It is short enough to be typed in again. It is no secret in the sense of a key, nobody can sign with
it, but whoever has it can end your key.

**On the day you need it:** the file says itself what to do. A colon stands in front of its `-----BEGIN` line, so
that nobody imports it by accident; gpg writes its own certificates the same way. Remove the colon with a text
editor, import the file, and [publish the public key](#publish-the-public-key) so that others learn of it:

```
gpg --import release-key-revoke.asc
```

The certificate names no reason. Others then have to assume the worst, so no signature of the key counts any more,
the old ones included. When only a subkey has to go, that is too much, whether a new one has replaced it or somebody
else may have it: use [Revoke a subkey](#revoke-a-subkey).

The passphrase goes to a process of its own, protected in the same way as the one that signs: see
[How the passphrase is protected](#how-the-passphrase-is-protected). Locking the workspace closes the window and the
dialog, and nothing is made; a certificate that is already being written is finished.

## New signing subkey

**Plugins** menu, submenu **Release Key**, item **New signing subkey...**. The window **New Signing
Subkey** makes a new subkey that signs, for a release key whose primary key is offline: the step that
replaces a signing subkey before it expires. It writes the subkey into a new file of its own. The
file of the primary key is read and never changed, and nothing is written into a GnuPG home: gpg
gets the subkey when you import that file.

1. **GnuPG home:** is the home that knows the release key. It is only read, to offer its keys by name.
   **Read** reads the keys of another home.
2. **Release key:** offers the primary keys of the home, wherever their secret part is. The one named
   in the settings is chosen at once, or the only key of the home when the settings name none.
3. **File of the primary key:** is the file with the primary key's secret part, on the mounted offline
   medium: `<keyid>-secret.asc` of the release-key steps, or what `gpg --armor --export-secret-keys`
   wrote while the primary key was still in the home.
4. **Algorithm:** `rsa4096`, which every OpenPGP program reads, or `ed25519`, which makes short
   signatures.
5. **Expires:** is the day the subkey expires, at 00:00 UTC, written as year-month-day. It starts with
   the day in two years.
6. **New file:** is proposed as `release-key-signing-secret.asc` beside the file of the primary key, so
   the new secret stays on the medium. The proposal follows the file of the primary key until you
   type or choose a name yourself. A file that is already there is never overwritten.
7. **Make the Subkey** checks what is filled in, asks for the passphrase of the primary key and makes
   the subkey. The subkey gets the same passphrase as the primary key.

The bold line says how it ended, and **Details:** below it says more:

| Line | Meaning |
|---|---|
| `The new signing subkey is in /media/you/stick/release-key-signing-secret.asc` | The file was written. Details name the subkey's fingerprint, its algorithm, the primary key it belongs to and the two days, and below that a note for everything you should know, for example that other accounts of this computer can read the file of the primary key, with the command that changes it. |
| `No subkey was made` | Nothing was written. Details say why: something not filled in, a wrong passphrase, a file that holds only a stub of the primary key, a new file that is already there, or a process that is not protected. |

The new file holds the subkey and only a stub of the primary key, the form
`gpg --export-secret-subkeys` writes too. To sign with the subkey on this computer, let gpg take the file, with
[Import a file into GnuPG](#import-a-file-into-gnupg) or in a terminal:

```
gpg --import /media/you/stick/release-key-signing-secret.asc
```

gpg then knows the subkey and its secret part, and the primary key stays offline. **Key Status** shows
the new row with the secret part `here`. Others can check its signatures only once they have the
public key with the new subkey in it, so [publish the public key](#publish-the-public-key) again before
the first release you sign with it.

The passphrase goes to a process of its own, protected in the same way as the one that signs: see
[How the passphrase is protected](#how-the-passphrase-is-protected). Locking the workspace closes the
window and the passphrase dialog, and nothing is made; a subkey that is already being made is
finished.

## Extend the expiry of a subkey

**Plugins** menu, submenu **Release Key**, item **Extend the expiry of a subkey...**. The window **Extend
the Expiry of a Subkey** lets a subkey of a release key expire later. It is the other way to get past the
day a subkey expires: [a new signing subkey](#new-signing-subkey) takes its place, or the subkey itself
goes on. The subkey stays the same key, with the same secret part and the same fingerprint, so a build
server that signs with it needs no new copy.

The window writes the public key with the new expiry into a new file of its own. The file of the primary
key is read and never changed, and nothing is written into a GnuPG home.

**Do not extend a subkey somebody else may have.** [Revoke it](#revoke-a-subkey) instead, and make a new one.

1. **GnuPG home:** is the home that knows the release key. Its public key is the one that gets the new
   expiry. It is only read. **Read** reads the keys of another home.
2. **Release key:** offers the primary keys of the home, wherever their secret part is.
3. **File of the primary key:** is the file with the primary key's secret part, on the mounted offline
   medium. Only the primary key can say when a subkey expires.
4. **Subkey:** offers the subkeys that expire and are not revoked, with the day each one expires now. One
   that has expired already is offered too, and so is one that encrypts. The only one there is comes
   chosen; of several, you choose. The line below says how many there are.
5. **New expiry:** is the day the subkey expires from now on, at 00:00 UTC, written as year-month-day. It
   starts with the day in two years, and it has to be later than the day the subkey expires now.
6. **New file:** is proposed as `release-key-extended-public.asc` beside the file of the primary key, a
   name the **Offline Media** window knows. A file that is already there is never overwritten.
7. **Extend the Expiry** checks what is filled in and asks for the passphrase of the primary key. The
   dialog names the subkey and both days.

The bold line says how it ended, and **Details:** below it says more:

| Line | Meaning |
|---|---|
| `The public key with the new expiry is in /media/you/stick/release-key-extended-public.asc` | The file was written. Details name the subkey, the key it belongs to and both days. |
| `No expiry was extended` | Nothing was written. Details say why: something not filled in, a day that is not later, a wrong passphrase, a file that holds only a stub of the primary key, a new file that is already there, or a process that is not protected. |

The new expiry counts for nobody until others have the file. Take it into your own home, with
[Import a file into GnuPG](#import-a-file-into-gnupg) or in a terminal, and then
[publish the public key](#publish-the-public-key):

```
gpg --import /media/you/stick/release-key-extended-public.asc
```

**The copies of the secret key do not learn of it.** What a copy on an offline medium says about the subkey
is from the day the copy was made, so it goes on naming the old expiry, and with that copy alone the subkey
counts as expired once that day has passed. So once your own home has the new public key, copy the secret keys
for the offline media again, with [Copy secret keys](#copy-secret-keys) and the copy you have: the new one
names the new day.

The passphrase goes to a process of its own, protected in the same way as the one that signs: see
[How the passphrase is protected](#how-the-passphrase-is-protected). Locking the workspace closes the
window and the dialog, and nothing is extended; an extension that is already being written is finished.

## Copy secret keys

**Plugins** menu, submenu **Release Key**, item **Copy secret keys...**. The window **Copy Secret Keys**
copies secret keys of a release key into a file of their own, for one of three purposes: the backup on
two offline media, the one signing subkey a build server signs with, or the subkeys this computer works
with while the primary key stays offline. The file the keys are read from is never changed, and every copy
is tried before you are told that it is one.

1. **File with the keys:** is a file with secret keys, for example `<keyid>-secret.asc` on an offline
   medium, or what `gpg --armor --export-secret-keys` wrote. **Read** lists its keys. No passphrase is
   needed for that, since a key file carries its public half in the clear. The file says of the keys what was
   true when it was written; when the GnuPG home of the [settings](#settings) knows them too, the line under the
   table reads `Use and expiry are as ... has them now`, and the copy says what the home says as well: a later
   expiry, or a revocation. A key the home does not know is copied as the file has it.
2. The table has one row per key, the primary key first. A tick in **copy** takes the key into the copy.
   **secret part** says whether the file has it: a key that is `not in the file` is only a stub, and there
   is nothing to copy. A primary key you do not tick is in the copy as a stub, without its secret part.
3. **The copy is for:** decides what is ticked at first and what is asked:

   | Choice | Ticked at first | New file | Passphrase |
   |---|---|---|---|
   | `Offline media: the chosen keys, on two media` | every key whose secret part is in the file | you name one on each medium | the one of the keys, or another one |
   | `Build server: one signing subkey alone` | the newest subkey that signs | `~/release-key-ci/ci-subkey.asc`, the place the release-key steps name | always one of its own |
   | `This computer: the subkeys, without the primary key` | every subkey whose secret part is in the file | `~/release-key-step9/daily-subkeys.asc`, the place the release-key steps name | one of its own, or the one of the keys |

   A build server never gets the primary key: a copy for it with the primary key, with two keys or with a
   key that cannot sign is refused. This computer never gets it either: a copy for it with the primary key
   is refused.
4. **New file:** and **On the second medium:** are the files that are written, readable for you alone. A
   file that is already there is never overwritten. Leave the second one blank when that medium is not at
   hand; the window then reminds you that one copy is not enough. A name like `release-key-secret.asc` is
   known to the **Offline Media** window, and the **...** button proposes one.
5. **Copy the Keys** checks what is filled in and then asks for the passphrases in one dialog: the one that
   opens the keys, and the one of the copy twice. For the offline media the tick **Protect the copy with
   the same passphrase** is set, so the first one is enough. For this computer the tick is there but not
   set: with a passphrase of its own, whoever learns the one you type every day still cannot open the
   offline copy. Passphrases that cannot be used are asked for again with the reason, and none is kept.

A copy for this computer is a file, and gpg does not know it yet. Import it, with
[Import a file into GnuPG](#import-a-file-into-gnupg) or with
`gpg --import ~/release-key-step9/daily-subkeys.asc`, then delete the folder: the **Offline Media**
window names it as long as it is there. gpg keeps the secret part of a key it already has, and with it the
old passphrase, so the new passphrase counts only where the keys were not in the home before.

The bold line says how it ended, and **Details:** below it says more:

| Line | Meaning |
|---|---|
| `Copied into /media/you/one/release-key-secret.asc, /media/you/two/release-key-secret.asc` | The copy is written and passed its trial. Details name the keys and what the trial gave. |
| `Only the first copy was written` | The first copy passed its trial, but the second file could not be written; Details say why. |
| `The copy was written, but it did not pass its trial, do not rely on it` | The file is there, but a key of it did not sign, or gpg did not take it as it should; Details say which. Delete it and find the reason first. |
| `No key was copied` | Nothing was written. Details say why: something not filled in, a wrong passphrase, a file that is already there, or a process that is not protected. |

### The trial of a copy

A backup nobody tried is found to be none on the day it is needed. So every copy is tried at once:

- **Every key of it that can sign signs a probe**, a few bytes made up for it, with the passphrase of the
  copy. That shows that the passphrase you typed opens the copy. The probe and its signature are thrown
  away.
- **gpg imports the copy into an empty keyring** made for the trial, and the window looks whether exactly
  the copied keys have their secret part there. gpg is never given a passphrase, your own GnuPG home is not
  touched, and the keyring is deleted again. Without gpg on the computer Details say that this was not
  tried.

The second medium gets the same bytes as the first and is compared with it, so one trial speaks for both.
A copy for a build server is also easy to try by hand, in a directory made for it:

```
mkdir -m 700 /tmp/build-server-trial
gpg --homedir /tmp/build-server-trial --import ~/release-key-ci/ci-subkey.asc
gpg --homedir /tmp/build-server-trial --list-secret-keys
```

The primary key is then listed as `sec#`, without its secret part, and the subkey as `ssb`.

The passphrases go to a process of its own, protected in the same way as the one that signs: see
[How the passphrase is protected](#how-the-passphrase-is-protected). Locking the workspace closes the
window and the dialog, and nothing is copied; a copying that already runs is finished.

## Import a file into GnuPG

**Plugins** menu, submenu **Release Key**, item **Import a file into GnuPG...**. The window **Import a File
into GnuPG** hands a file with keys to gpg: the new subkey you made with [New signing subkey](#new-signing-subkey),
the public key with a later expiry from [Extend the expiry of a subkey](#extend-the-expiry-of-a-subkey) or
with a revocation from [Revoke a subkey](#revoke-a-subkey), or any other
file `gpg --import` takes. gpg itself writes into its home, the application never does, and only after you
have read what the file holds.

1. **GnuPG home:** is the home the file goes into. It starts with the home from the settings, or with the
   one gpg uses.
2. **File to import:** is the file with the keys. It is read and stays as it is.
3. **Import...** lets gpg take the file into an empty keyring made for the purpose, which is deleted again,
   and then shows in a dialog what came out: the user IDs and each key, with what is different about it for
   your home, for example `subkey 0123 ... [S]: new, with its secret part` or `... [S]: revoked`. When a second revocation says
   more than the one your home knows, the line reads `... [S]: nothing it signed counts any more`. A key your
   home has as it is reads `there already`.
4. **Import the File** in that dialog lets gpg take the file into the home. Enter and **Cancel** do not, and
   the home is then exactly as it was.

The dialog warns of two things: a file with the secret part of the **primary key**, which you may be keeping
offline on purpose, and a file that **revokes the primary key**, since neither this window nor gpg takes that
back.

The bold line says how it ended, and **Details:** below it says more:

| Line | Meaning |
|---|---|
| `gpg took the file into /home/you/.gnupg` | gpg took it. Details name each key that is different now, found by reading the home before and afterwards, not by believing gpg's words. When no key changed they say so: gpg does not replace a secret part it has, not even by one with another passphrase. |
| `gpg did not take the whole file` | gpg ended with an error. Details name what changed nevertheless, and what gpg said. |
| `Nothing was imported` | gpg did not get the file. Details say why: something not filled in, a file without a key, a home that is not there, no gpg on this computer, or you cancelled. |

A **revocation certificate** alone is refused, with or without the colon in front of it: it ends the whole key,
and that belongs into a terminal, on the day it is needed (see
[Make a revocation certificate](#make-a-revocation-certificate)). An older copy of a public key does no harm:
gpg keeps the newer expiry it has, so the dialog may name a day of expiry that Details do not repeat.

No passphrase is asked for, since gpg imports a protected secret key as it is. **Key Status** shows the result
after **Read**.

## Revoke a subkey

**Plugins** menu, submenu **Release Key**, item **Revoke a subkey...**. The window **Revoke a Subkey** says in the
public key that a subkey is no longer used, and why. It writes the public key with that revocation into a new file
of its own. The file of the primary key is read and never changed, and nothing is written into a GnuPG home.

**What happened decides what the revocation means**, so the window asks for it first:

| What happened | What it means | When to do it |
|---|---|---|
| `It was replaced: what it signed before still counts` | Signatures from before the revocation go on being valid, later ones are not. | Last: first [make the new subkey](#new-signing-subkey), publish the public key with it, and let every place that signs, a build server too, use the new one. |
| `Somebody else has it or may have it: nothing it ever signed counts any more` | No signature of the subkey is valid any more, your own older ones included. | At once, and publish it the same day. Then make a new subkey and sign again what still has to count. |

Whoever has a subkey can write any date into a signature, a day long before the revocation too. That is why the
second reason takes the older signatures with it, and why the first one is wrong for a subkey that was stolen. In
OpenPGP the two are called "superseded" and "compromised". [The steps in their order](#the-steps-in-their-order) lead
through both.

**The first reason can be corrected, the second cannot.** The window starts with `It was replaced`. When it turns out
later that somebody else may have had the subkey, revoke it once more with the second reason: the window offers it
again for that. The clock of the computer has to be right then, since gpg takes a second revocation only when it is
dated later than the first; the window refuses to write one that is not. The other way round nothing can be done once others have the file.

If somebody else may have the **primary key** as well, revoking a subkey is not enough, since whoever has the primary
key makes new subkeys. Then the whole key has to go, with its
[revocation certificate](#make-a-revocation-certificate).

1. **GnuPG home:** is the home that knows the release key, with the subkey to revoke and the new one.
   Its public key is the one that gets the revocation. It is only read. **Read** reads the keys of
   another home.
2. **Release key:** offers the primary keys of the home, wherever their secret part is.
3. **File of the primary key:** is the file with the primary key's secret part, on the mounted offline
   medium. Only the primary key can revoke a subkey.
4. **What happened:** is one of the two reasons above.
5. **Subkey to revoke:** offers the subkeys that sign and are not revoked yet, an expired one too. For the second
   reason it also offers those that are revoked and whose older signatures still count. None is chosen for you. The
   line below says how many there are.
6. **New file:** is proposed as `release-key-revoked-public.asc` beside the file of the primary key, a
   name the **Offline Media** window knows. A file that is already there is never overwritten.
7. **Revoke the Subkey** checks what is filled in and asks for the passphrase of the primary key. The
   dialog names the subkey and says what the revocation means. When no other subkey of the key could
   sign afterwards, it says that too: make a new one first when the subkey was only replaced, and right
   afterwards when somebody else may have it.

The bold line says how it ended, and **Details:** below it says more:

| Line | Meaning |
|---|---|
| `The public key with the revocation is in /media/you/stick/release-key-revoked-public.asc` | The file was written. Details name the subkey, the key it belongs to and the time of the revocation. |
| `No subkey was revoked` | Nothing was written. Details say why: something not filled in, a wrong passphrase, a file that holds only a stub of the primary key, a new file that is already there, or a process that is not protected. |

The revocation counts for nobody until others have the file. Until then you can still throw it away;
afterwards it cannot be taken back. Take it into your own home, with
[Import a file into GnuPG](#import-a-file-into-gnupg) or in a terminal:

```
gpg --import /media/you/stick/release-key-revoked-public.asc
```

`gpg --list-keys` then marks the subkey with `revoked`, and
[**Publish the public key...**](#publish-the-public-key) gives it to everybody else. The passphrase goes to a process of its own, protected in the same way as the one that
signs: see [How the passphrase is protected](#how-the-passphrase-is-protected). Locking the workspace
closes the window and the dialog, and nothing is revoked; a revocation that is already being written is
finished.

## Publish the public key

**Plugins** menu, submenu **Release Key**, item **Publish the public key...**. The window **Publish the
Public Key** gives others the key they check your signatures with. A new subkey, another expiry and a
revocation count for them only once they have the public key that says so.

The key is read from the GnuPG home, without any secret part, so no passphrase is asked for. It is the
only window of this plugin that uses the network, and nothing goes out before you press one of its
buttons.

1. **GnuPG home:** is the home that knows the key. **Read** reads the keys of another home.
2. **Release key:** offers the primary keys of the home. When the settings name a release key, it is
   chosen already.
3. **New file:** is needed only for **Write the File**. **...** proposes `release-key-public.asc`, a name
   the **Offline Media** window knows.

| Button | What it does |
|---|---|
| **Write the File** | Writes the public key into the new file, as `gpg --armor --export` does. A file that is already there is never overwritten. Nothing goes over the network. |
| **Compare with the Key Servers** | Asks each key server for the key and says what its copy lacks. Only the fingerprint is sent. |
| **Publish on the Key Servers** | Shows which key goes to which servers and the user IDs everybody can then read, and sends it only after **Publish the Key**. Then it compares what each server hands out. |

**A key server does not forget a key.** What you once published cannot be taken back, the mail addresses in
its user IDs included. Look at them in the dialog before you confirm.

The bold line says how it ended, and **Details:** below it says for each server what it did, what its copy
lacks, and what you have to do next:

| Line | Meaning |
|---|---|
| `The public key is in /media/you/stick/release-key-public.asc` | The file was written. |
| `The key servers took the public key` | Every server took it. Details name what its copy still lacks, for example a user ID that waits for its mail. |
| `Not every key server took the public key` | At least one took it, and Details say which one did not and why. Publish again later; a server that has the key already takes it again. |
| `The public key was not published` | No server took it. Details say why. |
| `The key servers hand out the key as it is here` | Everybody gets the key you have, with every subkey, expiry and revocation. |
| `Not every key server hands out the key as it is here` | Details name each difference: a subkey that is not published, another expiry, a revocation only one side knows or that says more on one side, or a server that does not have the key. |
| `Nothing was done` | Something was not filled in, the settings name no key server, or you did not confirm. |

### The two key servers

They treat a key differently, which is why the settings name one of each kind:

- **keyserver.ubuntu.com** hands out a key at once, with its user IDs.
- **keys.openpgp.org** hands out the key at once too, but without a user ID until the owner of its mail address
  has agreed: it sends a mail to every address, with a link to open. Details say to which addresses a mail
  went. Until the link is opened, gpg cannot take the key from there, because gpg takes no key without a user
  ID. An address you confirmed once stays confirmed.

When a server holds back a user ID, Details say so. That is no difference in the key itself: as long as the
server hands out at least one user ID, its copy counts as the key you have.

### What the window checks

- Only addresses that begin with `https` are accepted, so nobody on the way can hand out another key. The one
  exception is a server on this computer.
- What a server answers is read only up to a size no public key reaches, and a server that does not answer in
  time is given up.
- The copy is compared by the key's full fingerprint. A subkey somebody else appended to your key on a server
  is not one of yours, and is not reported as one.

## The warning before a key expires

A signing subkey that expires unnoticed is found on the day of a release. So once a release key is named in
the [settings](#settings), the application looks at it after you open a database and after you unlock
the workspace. While the primary key or a subkey of it is within 60 days of its last day, a strip at the
lower edge of the main window says so:

| Line | Meaning |
|---|---|
| `The release key: the subkey 0123 4567 ... expires on 2028-10-09` | That key expires soon. A signing subkey can go on with a later day, or a new one takes its place: [the steps in their order](#the-steps-in-their-order) lead through both. |
| `The release key: the subkey 0123 4567 ... expired on 2028-10-09` | Its last day has passed. It is named for as many days after that day as before it, and then no more: a subkey that expired long ago was replaced. |
| `The release key: 2 of its keys expire soon or have expired, the first on 2028-10-09` | More than one key is meant; the window the button opens shows which. |
| `The release key 0123... is not in /home/you/.gnupg` or `Could not read the GnuPG home ...` | The key could not be looked at, so nothing is known about its expiry. Correct the settings. |

**Show the Steps** opens [the steps in their order](#the-steps-in-their-order). When the primary key is about
to expire, which these steps do not renew, or when the key could not be read, the button is **Show the Key** and
opens the **Release Key Status** window. **Dismiss** takes the line away until the application is started again or
the line says something else. The strip never takes the focus, and it is gone while the workspace is locked.

The warning only reads, like the status window. Without a release key in the settings, no GnuPG home is
read for it. A key that was replaced before its last day is named around that day until it is
[revoked](#revoke-a-subkey); a revoked key is not named.

## Settings

Edited under **File > Settings...**, tab **Plugin settings**, entry **Release Key** in the list on the
left. Change the value cell in the table and press **Apply**. A window that is already open keeps
what it started with; the next **Key Status**, **Sign a File**, **Make a Revocation Certificate**, **New
Signing Subkey**, **Extend the Expiry of a Subkey**, **Revoke a Subkey** or **Publish the Public Key** window starts with the new values. The key servers are read
each time a button of the publishing window is pressed.

| Key | Default | What it changes |
|---|---|---|
| `gnupg.home` | blank | The GnuPG home the window starts with. Blank means the one gpg uses: `GNUPGHOME`, else `~/.gnupg`. |
| `release.key` | blank | The fingerprint or long key id of the release key the window starts with, and of the one the [warning](#the-warning-before-a-key-expires) looks at. Blank shows every certificate of the home, and nothing is warned about; for a revocation certificate, a new signing subkey, a later expiry, a revocation and for publishing you then choose the key yourself when the home has several. |
| `expiry.warning.days` | `60` | How many days before the last day of a key the [warning](#the-warning-before-a-key-expires) names it, and how many days after it. `0` turns the warning off; anything that is not a number from 0 to 99999 counts as 60. |
| `keyserver.hkp` | `https://keyserver.ubuntu.com` | The key server that hands out a published key at once. Blank publishes on none of this kind. |
| `keyserver.vks` | `https://keys.openpgp.org` | The key server that sends a mail to each address of a key first. Any server with the interface of keys.openpgp.org will do. Blank publishes on none of this kind. |

## On the command line

Signing is the command `sign-openpgp` of the mystic-crypt library, making a revocation certificate is its
`release-key revocation-certificate`, making a subkey is its `release-key add-subkey`, giving one a later expiry is its `release-key extend-subkey`,
copying keys is its `release-key copy-secret`, and revoking a subkey is its `release-key revoke-subkey`, with
`--reason compromised` when somebody else may have it. The windows run exactly these; see [[The-Command-Line]]. The trial of a copy belongs to the window: the command writes the copy
and nothing more. The public key is written by `release-key export-public`, and `release-key check-public`
compares it with a copy you fetched into a file. No command talks to a key server; that is the window's part.

Reading the state of a key is a command of the same library, `release-key status`. It is there
whether or not the plugin is installed, and it needs no open database. Reach it through the
`mystic-crypt` command (see [[The-Command-Line]]):

```
mystic-crypt release-key status
mystic-crypt release-key status --home /media/offline/gnupg --key 0x89ABCDEF01234567
mystic-crypt release-key status --json
mystic-crypt release-key status --medium /media/you/stick/release-key-offline
```

`--home` is the GnuPG home (default `GNUPGHOME`, else `~/.gnupg`), `--key` the one certificate to
show, `--json` prints the same facts for a script. `--medium` reads the folder of an offline medium
as well and prints what the **Offline Media** window shows of it, after the home; it may be given
more than once. Exit code 0 means the home was read (and the key named with `--key` is in it), 1
that the named key is not in the home, 2 that the home or a medium cannot be read. The plugin's
settings do not reach the command line: name the home and the key there explicitly. The line about
the working folders has no counterpart there; `ls -d ~/release-key-*` shows the same.

## Limits and pitfalls

- **Only the keybox of GnuPG 2.1 and later is read**, `pubring.kbx`. A home that still holds only the
  old `pubring.gpg` is refused with a message that says so, instead of being shown as empty. Let a
  current gpg migrate it first.
- **A keybox larger than 64 MiB is not read.** No keybox of a person's keys comes near that; a larger
  file is refused rather than parsed.
- **The window reads files, it does not ask gpg.** gpg's agent and a smartcard are never asked, so
  what the window says about a secret part is what the files of the home say.
- **A revocation certificate kept elsewhere is not seen.** The status window looks only at
  `openpgp-revocs.d` of the home, so it says `absent` for a certificate you made with the window of this
  plugin and keep apart, which is where it belongs. The **Offline Media** window judges a certificate on the
  medium you name.
- **A key on a smartcard is not offered for signing.** Signing needs the secret part in the home's
  `private-keys-v1.d`; neither gpg's agent nor a card is asked.
- **The application writes into no GnuPG home.** A new subkey, a later expiry and a revocation are files until
  gpg takes them, which you allow in [Import a file into GnuPG](#import-a-file-into-gnupg). Extending the expiry
  of a primary key or revoking the whole key is done with gpg in a terminal.
  Reading the home again with **Read** shows the result.
- **A medium is read by its file names.** Only `<keyid>-secret.asc`, `<keyid>-public.asc`,
  `<keyid>-revoke.asc` and `ownertrust.txt` directly in the named folder are looked at, the key id
  being 16 hexadecimal characters or the word `release-key` (see [Offline media](#offline-media)). Copies under other names, such as the `-secret-before.asc` of the
  release-key steps' first safety copy, and files in subfolders are passed over.
- **The medium folder is not remembered.** The window starts blank every time; there is no setting
  for it.

## Under the hood

The reading is done by the mystic-crypt library (`io.github.astrapi69.mystic.crypt.gnupg`), with
Bouncy Castle's OpenPGP readers; the plugin only shows what the library returns, for a GnuPG home
(`GnuPgHome`) and for an offline medium (`OfflineMedium`) alike. The signature is made by the
library's `sign-openpgp` and checked with its `OpenPgpSignatures`, a revocation certificate is made by its
`release-key revocation-certificate`, a signing subkey is made by its
`release-key add-subkey`, a later expiry by its `release-key extend-subkey`, keys are copied by its
`release-key copy-secret`, and a subkey is
revoked by its `release-key revoke-subkey`. The public key is written and compared by the library's
`PublicKeys`; the plugin itself talks to the key servers, through the JDK's HTTP client, one with the HKP
interface and one with the interface of keys.openpgp.org. gpg itself is run for one thing only, `gpg --import`:
into the empty keyring of a trial, and into the home you name once you allowed it. That is the line
the decision of 2026-10-29 draws for release keys: gpg's store is read for display, never written,
and OpenPGP is done through Bouncy Castle rather than by driving gpg. The record of that decision,
and the stages that are planned, is
`docs/decisions/release-key-openpgp-2026-10-29.md` in the repository.

## See also

- [[The-Command-Line]] - `release-key` and `sign-openpgp` with their options and exit codes
- [[Plugin-Verify-OpenPGP-Signature]] - checking the OpenPGP signature of a file somebody else signed
- [[Plugin-Signatures]] - signing and verifying files with keys of your own
- [[Settings-And-Plugins]] - where the plugin settings are edited
- [[install-a-plugin]] - getting the **Plugins** menu to appear in the first place
