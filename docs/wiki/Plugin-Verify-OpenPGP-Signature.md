# Verify OpenPGP Signature

## What it is for

Many downloads are published with a detached OpenPGP signature next to them: `release.zip` and
`release.zip.asc`, an installer and its `.sig`, the `KEYS` file of an Apache project. A checksum
next to a download only tells you whether the file arrived unchanged, and whoever can replace the
file can replace the checksum too. A signature tells you more: that the file was signed by the
holder of a particular key. This window checks such a signature, names the key that made it, and
compares that key with the fingerprint the signer published, so you can see whether it is the key
you expected.

It only checks; it signs nothing and needs no secret key. To sign files, or to work with the
signature families of the key store tools, see [[Plugin-Signatures]].

## Where to find it

Menu **Plugins**, submenu **Checksum**, item **Verify OpenPGP Signature**.

The **Plugins** menu exists once at least one plugin is installed, see [[install-a-plugin]]. Like
the other two items of the submenu, this one can be used without a database: before you sign in
and while the workspace is locked. The window opens inside the main window; if the application is
showing your database, it switches to its desktop view first.

## Using it

1. **File**: the file that was signed, for example the download.
2. **Signature**: the detached signature, armored (`.asc`) or binary (`.sig`). Leave it empty and
   the window takes the one beside the file: `<file>.asc`, else `<file>.sig`. After the check the
   field names the signature it took.
3. **Public key**: the signer's public key, or a file with several keys and text between them, as
   a `KEYS` file is. A secret key is refused: a check needs the public key only.
4. **Expected fingerprint** (optional): the fingerprint the signer published, on their web page, in
   their README or in a security policy. Type it as you find it: in groups of four or in one run,
   upper or lower case, with or without `0x`. It has to be a full fingerprint, 40 hexadecimal
   digits for a version 4 key or 64 for a version 6 key; a key ID of 8 or 16 digits is refused,
   because it is too short to name a key.
5. Press **Verify**. The check runs in the background; the result line says
   `checking the signature` until the answer is there.

Every field, button and answer has a tooltip that says what it is for.

## What the answer says

The result line under the form gives the verdict in one line:

| Result line | Meaning |
|---|---|
| `the signature is valid: the file is signed by the key below` | One of the given keys made the signature, and the file is the one it was made over. No fingerprint was given to compare with. |
| `the signature is valid and made by the key with the expected fingerprint` | As above, and the primary key or the signing subkey has the fingerprint you typed. |
| `the signature is valid, but the key that made it does NOT have the expected fingerprint` | The signature is valid for a key in the key file, but not for the key you expected. Treat the download as unverified. |
| `the signature is NOT valid: <reason>` | The file changed after it was signed, the signature belongs to another file, the key that made it is none of the given ones, or the key was expired or revoked when it signed. The reason comes from the check. |
| `not checked: <reason>` | Something was not chosen, a file could not be read, or a file holds no key or no signature. Nothing was checked. |

The **Signer** area lists what the check found, one fact a line:

- `Primary key:` the fingerprint of the signer's primary key, in groups of four as gpg shows it;
- `Signing subkey:` the fingerprint of the subkey that made the signature, when a subkey made it,
  as gpg does for a key it creates;
- `User ID:` each user ID of the key;
- `Made at:` the time the signature states;
- `Kind:` a binary signature, or a text signature, which does not cover line endings;
- `Expected fingerprint: matches` or `does NOT match`, when you gave one.

A key that is none of the given ones is not named: the window cannot know who it belongs to.

## Valid is not trusted

"Valid" means the file was signed by one of the keys in the key file you chose. It does not say
that the key belongs to the person or project its user ID names; anybody can make a key with any
name. That is what the expected fingerprint is for: compare it with the one the signer published
somewhere you trust independently of the download, ideally on more than one channel. The window
never uses the word "trusted", and it looks at no web of trust.

The time in `Made at:` is what the signature itself states. Whoever holds the secret key of an
expired key can date a signature into the time the key was still valid.

## Limits and pitfalls

- **User IDs are shown with `?` for invisible characters.** Control characters, direction
  overrides and line separators in a user ID are each shown as `?`, so a user ID cannot start a
  line that looks like one the window wrote or turn its text around.
- **A text signature does not cover line endings.** A file that differs from the signed one only
  in its line endings checks out against a text signature, as it does with gpg. `Kind:` says which
  kind you have.
- **Sizes.** A signature file larger than 1 MiB, a key file larger than 32 MiB, and a signature
  file with more than 32 signatures are refused by the check.
- **Old algorithms.** Signatures made with SHA-1, MD5 or RIPEMD-160, and keys that are DSA or RSA
  below 2000 bits, are not accepted.
- **Revocations by a designated revoker** (another key) are not taken into account.
- **The window does not remember your choices.** Closing it discards the paths and the answer.

## On the command line

The same check, with the same words, is `verify-openpgp` of the command line (see
[[The-Command-Line]]):

```bash
java -jar mystic-crypt-ui.jar --cli verify-openpgp --in release.zip --signature release.zip.asc --keys KEYS
```

It exits with 0 for a valid signature, 1 for one that is not valid and 2 when the check could not
be made, so a script can rely on it.

## Under the hood

The check is mystic-crypt's `OpenPgpSignatures`, which asks Bouncy Castle's OpenPGP implementation
and its default policy; the window adds the choice of the signature beside the file, the refusal
of a secret key, the comparison with the expected fingerprint and the words of the answer. It
reads the files you name and writes nothing.

## See also

- [[Plugin-Checksum-And-Mac]] - checksums and message authentication codes, and Verify Checksum
- [[Plugin-Signatures]] - signing and verifying with the key store's keys
- [[The-Command-Line]] - `verify-openpgp` and the other commands
- [[install-a-plugin]] - how the Plugins menu comes to exist
