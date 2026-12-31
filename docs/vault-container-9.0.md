# The 9.0 container: the byte layout

The bytes of the container that holds a 9.0 vault's content, fixed before the first byte is written (#862). The
shape is decided in [the 9.0 decision record](decisions/vault-content-format-9.0-2026-11-10.md), section 1; the
conventions are the maintainer's decision of 2026-11-24 on #862 (option a, those of `MCRDB2`, see
[the database format](vault-format.md)):

- an ASCII magic with a version;
- big endian for every integer;
- major and minor as two unsigned 2-byte integers;
- the length of a blob as 8 bytes;
- offsets relative to the start of the blob area.

The container is the plaintext of whichever envelope the sign-in variant uses: the `MCRDB2` envelope for the
master password, the key-file envelope of #849 for the key file, and for both the `MCRDB2` envelope, which itself
lies in the key-file envelope. Nothing in it is encrypted on its own; the envelope encrypts and authenticates all of
it. The reader (`ContainerReader`) and the writer (`ContainerWriter`) are in
the package `io.github.astrapi69.mystic.crypt.vault.container` (#865). The application opens a database that holds a
container, read-only (#866, see [How the application opens it](#how-the-application-opens-it)); no save writes one yet.

## The layout

```
offset   length   field
-------  -------  ------------------------------------------------------------
      0        6  magic, the ASCII bytes "MCVLT1"
      6        2  major version, unsigned, big endian (9)
      8        2  minor version, unsigned, big endian (0)
     10        8  J, the length of the JSON in bytes, unsigned, big endian
-------  -------  header ends at 18
     18        J  the JSON document, UTF-8 without a byte order mark
   18+J      ...  the blob area, to the end of the container
```

The blob area is a sequence of attachments, nothing before, between or after them:

```
offset within the area   length   field
----------------------   -------  -----------------------------------------------
                     o         8  L, the length of the attachment's bytes, unsigned, big endian
                   o+8         L  the attachment's bytes
```

The first attachment starts at offset 0 of the area, every next one at `o + 8 + L` of the one before. A
container without attachments ends after the JSON. The fixed overhead is the 18 header bytes plus 8 bytes per
attachment.

## What the fields mean

- **The magic names the layout, the version fields name the content.** `MCVLT1` changes only when this table
  changes: another header field, another width, another order. The content format's version lives in the two
  version fields, so 9.1 or 10.0 is written with the same magic. The `1` follows the family's pattern of a
  version in the magic (`MCRDB2`, `MCFILE1`), as the decision asks; it is the layout's first version, not the
  application's.
- **The JSON length is 8 bytes** like an attachment's, so both length fields of the container read alike. It
  counts bytes, not characters.
- **An offset in the JSON index points at the attachment's length prefix**, relative to the start of the blob
  area, so the JSON's own length does not shift it: a writer can produce the index before it knows how long the
  JSON will be. A reader that seeks to one attachment reads its 8-byte length there and its bytes after it,
  without reading any other attachment. The index also records the length, and it must agree with the prefix.
- **Unsigned 8-byte values above 2^63 - 1** are refused as `JSON_PAST_THE_END` or `TRUNCATED_ATTACHMENT`:
  Java has no unsigned long to hold them, and no container that long can exist in memory, where 9.0 keeps
  attachments (decision record, section 1).

The names of the index's fields in the JSON (`attachments`, `id`, `length`, `name`, `offset`, `sha256`) are those of
[the content document](vault-content-9.0.md), section 2.4, and the vectors carry valid canonical documents of it, with
lowercase UUID attachment ids (decision 10). This table does not depend on them.

## What a reader refuses

In the order a reader meets them; the first that applies is the verdict:

| verdict | when |
|---|---|
| `TRUNCATED_HEADER` | the container is shorter than 18 bytes |
| `WRONG_MAGIC` | the first 6 bytes are not `MCVLT1` |
| `NEWER_MAJOR` | the major is above the reader's; the message names the version the file needs (decision record, section 5) |
| `UNKNOWN_MAJOR` | the major is below 9, which no container carries |
| `JSON_PAST_THE_END` | J is larger than what follows the header |
| `JSON_WITH_BOM` | the JSON starts with the bytes `ef bb bf` |
| `JSON_NOT_UTF8` | the JSON is not valid UTF-8 |
| `TRUNCATED_ATTACHMENT` | an attachment's length prefix or bytes run past the end of the container |
| `INDEX_MISMATCH` | the JSON index does not name exactly the attachments the area holds, with their offsets and lengths |
| `CHECKSUM_MISMATCH` | the SHA-256 of an attachment's bytes is not the one the index names (content spec 2.5, rule 3); compared in constant time |

One more verdict is no row of this table: `CONTENT_REFUSED`, the refusal of the JSON document by the content layer
(a rule of 2.5, a limit of 2.7) or by the byte limit of the JSON. It is decided by `VaultContentReader`, not by the
layout, so the layout walker of the tests does not decide it and no vector names it.

The reader's order is the table's, with the limit of the content specification, 2.7, placed where it can hold: the
byte limit of the JSON (`maxDocumentBytes`) comes right after `JSON_PAST_THE_END`, before the JSON is decoded in any
form, and so before the UTF-8 check, which decodes. Its refusal is `CONTENT_REFUSED`, which is no row, so it shadows
the rows `JSON_WITH_BOM` and `JSON_NOT_UTF8` (and every row after them): a JSON over the limit that also starts with a
byte order mark is refused as over the limit. After `JSON_NOT_UTF8` the blob area is walked over its length
prefixes alone, no attachment byte is read and nothing is allocated that grows with the area; then the content layer reads the JSON and refuses a `length` above
`maxAttachmentBytes` or a sum above `maxTotalAttachmentBytes` from the index; only then are the index and the area
compared in a second walk, position by position (`INDEX_MISMATCH`; an area that ends before the index does, or goes on
after it, is one too), each blob hashed in place (`CHECKSUM_MISMATCH`), and the blobs copied.

A newer minor of the same major is accepted read-only (decision record, section 5): the reader reads what it
knows and reports the container read-only, and the save path must refuse every write of it. `ContainerWriter` always
writes minor 0 and does not check the flag. Until a save path is wired to it, every vault that was read from a
container is read-only in the application, whatever its minor (`ReadOnlyVault`).

## How the application opens it

`ApplicationXmlFileReader` looks at what an authenticated envelope held, and takes it for a container when it starts
with the magic (`ContainerReader.isContainer`). The content of an earlier version is xml in the `MCRDB2` envelope and an
object stream in the key-file envelope, and neither starts with it. In the format before `MCRDB2`, and behind a key file
in the layers written before 8.19, which do not start with `MCKE`, a container is never looked for: no version wrote one
there.

| sign-in variant | where the container is |
|---|---|
| master password | the plaintext of the `MCRDB2` envelope |
| key file | the plaintext of the key-file envelope (`MCKE`), as it is and without Java serialization |
| both | the plaintext of an `MCRDB2` envelope, which is the plaintext of the key-file envelope (`MCKE`), as it is and without Java serialization |

The model names the version in `ApplicationModelBean.containerVersion`, and `ReadOnlyVault` refuses every change and
every save with it. A container of a newer major is refused by the version its header names, any other refusal by the
name of its verdict; both leave the file as it is.

A successful sign-in removes the `.bak` of the last save, except for a vault that is read-only for the version that
opens it: a newer version wrote that file, and the `.bak` beside it can be the last state this one can still write: it
is after the first save of the newer version. The same holds for an xml of a newer format.

The two key-file variants share one more rule: the key file opened the envelope, and the envelope authenticates what
it holds. So content that is none of the formats above, the marker of a later format among it, is refused as content
in no format this version reads (`VaultFormatUnknownException`), never as a file that is no database.

### Both factors

Decided by the maintainer on 2026-12-31 (#866). The two layers are the ones of the other two variants, byte for byte;
nothing of them is new:

- **The key file is outside.** Without it there is no password layer to try a password on.
- **The password layer is `MCRDB2`**, as for the master password alone: PBKDF2 at 600,000 iterations, AES-GCM,
  key-committing. The layer it replaces authenticates nothing: AES-CBC at 65,536 iterations, and in 8 and earlier
  `PBEWithMD5AndDES` with a fixed salt ([the format of 8.x](vault-format.md)).
- **The password goes into the key derivation in Unicode NFC**, as for the master password alone (next section). The
  layer it replaces does the same.
- Best practice would be one key made of both factors, as KeePass does it. That would be a cryptographic construction
  of our own, so it is not taken.

After the key envelope is opened, the marker of its content says what it is: `MCRDB2` is this password layer, and
the password that does not open it is a wrong password; nothing else is tried. An object stream is a database of an
earlier version, which is read as before. A password layer that opens and holds no container is refused, since no
version wrote one. A database of both that is opened with the key file alone is refused with the sentence that it
needs its master password (`VaultNeedsItsPasswordException`), and one opened with the password alone with the sentence
that it needs its key file (`VaultNeedsItsKeyFileException`). A database of the master password alone starts with
`MCRDB2` itself: opened with a key file, it is refused with the sentence that it opens without one
(`VaultOpensWithThePasswordAloneException`).

### The spelling of the master password

Decided by the maintainer on 2026-12-31 (#866). A letter with an accent has two spellings: `U+00E9`, or `e` followed by
`U+0301`. Which one reaches the application depends on the keyboard, the system and where the password was pasted from,
and both look the same.

- **Format 9.0 takes the master password in Unicode NFC** (RFC 8265, section 4.2.2), with and without a key file.
  What writes the format normalizes the password first and derives the key from its UTF-8 bytes.
- **NFC and nothing more.** What only NFKC would change stays as it is typed: a ligature, a full-width letter, a
  no-break space. RFC 8265 also maps every other space to the ordinary one; 9.0 does not. NFC itself does replace a few
  characters that look the same, the Angstrom sign by the letter with its ring for example.
- **No Unicode version is named.** The normalization of an assigned character never changes (Unicode's stability
  policy); a password with a character younger than the Unicode version of the writer is taken as it is.
- **Half a character is refused when a password is chosen.** A lone surrogate has no UTF-8 form, and the key derivation
  of the JDK takes it as `?`, so such a password would be the same as one with a question mark. A reader needs no rule
  for it.
- **An `MCRDB2` file of 8.x holds the password as it was typed.** Nothing outside the encryption says which version
  wrote a file, so `PasswordLayerOpening` tries the password as it was typed and, when that does not open the layer and
  NFC writes it differently, in NFC. A container that opens with the password as it was typed is taken, although only a
  writer that forgot NFC makes one that NFC does not open; another reader need not do that.
- **What NFC opens counts only when it is a container.** The xml of 8.x stays bound to the spelling it was encrypted
  with, and the other spelling is a wrong password there: 8.21 saves it with the password as it was typed, so opening
  it in the other spelling would give the database another password at the next save. A database of 8.x with both
  factors is no such file: its password layer has always taken NFC (`vault-format.md`), and it opens in both.
- A password of ASCII characters has one spelling, and is derived once.

## The test vectors

Under `src/test/resources/vault/container-vectors/`, one annotated hex file per case. A `# verdict:` line names
what a reader must reach (`accept`, `accept read-only`, or `refuse` and the verdict above), a `# blob offsets:`
line the offsets an accepted container's attachments start at, and the comment before each block says which
part of the layout it is. `ContainerLayoutVectorsTest` walks every vector by this table alone and checks the
verdict, so the table and the vectors cannot drift apart; it also requires a vector for every verdict of the table,
and its walker decides all of them, the checksum one with the JDK's SHA-256. `ContainerReaderVectorsTest` runs the real
reader over the same vectors and must reach the same verdicts and blob offsets. The JSON of every vector is a valid
canonical 9.0 document (one root group, one entry that names every attachment once, the SHA-256 of the blob bytes), so
the real reader gets as far as the vector's purpose; `refuse-json-not-utf8` is such a document with one byte of the
group name replaced by `ff`. The vectors are generated, not typed: the blobs are `hello` and `00 01 02`, and
`refuse-index-mismatch` and `refuse-checksum-mismatch` keep the index of `hello` over other bytes.

| vector | what it holds |
|---|---|
| `accept-no-attachments` | 9.0, the smallest container: header and JSON |
| `accept-one-attachment` | 9.0, one attachment of 5 bytes |
| `accept-two-attachments` | 9.0, two attachments, the second at offset 13 (8 + 5) |
| `accept-newer-minor` | 9.1, read-only |
| `refuse-truncated-header` | 10 of the 18 header bytes |
| `refuse-wrong-magic` | `MCRDB2` where `MCVLT1` belongs |
| `refuse-newer-major` | 10.0 |
| `refuse-older-major` | 8.0 |
| `refuse-json-past-the-end` | J names 4 bytes more than the file holds |
| `refuse-json-with-bom` | the JSON starts with a byte order mark |
| `refuse-json-not-utf8` | the JSON holds the byte `ff` |
| `refuse-truncated-attachment` | a length prefix names 5 bytes, 3 follow |
| `refuse-index-mismatch` | the index names 5 bytes, the area holds 4 |
| `refuse-checksum-mismatch` | offset and length agree with the area, the SHA-256 is that of `hello` and the bytes are `jello` |
