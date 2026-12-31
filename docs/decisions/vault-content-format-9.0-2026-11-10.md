# The vault content format of 9.0

Status: **accepted**. A record of the decisions the maintainer took on 2026-11-08 and 2026-11-10, after an
options document (A to F), an external review and a fact-checked measurement pass over the code; not a
rule. Revised on 2026-11-10, the day it was merged: the acceptance's own wording replaces the first
version's choices - preservation of `extensions` moved from raw byte-equal fragments to canonical JSON
(RFC 8785), the vault UUID and the RFC 3339 timestamp rule were added, three sync tickets were added
(#858, #859, #860) with #855 narrowed to the rules for merging groups, and the legacy-id measurement was
taken. The content layer and the container (model, reader, writer, mapper) are built in #865, the frozen legacy reader of section 6 in #866, and of them the application uses the container's reader, which opens a 9.0 vault read-only; nothing writes one yet; the binding short form is the code of the 9.0 initiative, whose
issues the last section names. The measured figures below are of 2026-11-08, against `develop` at
`1eca866f`, and were checked by a second pass against the same commit; the legacy-id measurement of
section 6 is of 2026-11-10, against `c1b930c`, checked the same way.

## 1. What is decided, in one paragraph

The vault content leaves XStream for a **versioned container** (option F): a header with a magic and the
format version as major.minor, one JSON document with the logical model, and attachments as binary blobs
beside the JSON, each with a stable id, its length and a SHA-256 checksum, referenced from the JSON by id.
The container lives inside the unchanged `MCRDB2` envelope (PBKDF2 at 600,000 iterations, AES-GCM,
key-committing, header authenticated), so the crypto is untouched; only the inner bytes change. The file
carries no Java type identity, and an explicit, hand-written mapper connects the JSON tree and the
application's objects - no reflective binding, no polymorphic typing. The target is version **9.0**, a
deliberate major break: released 7.x and 8.x cannot read the new format.

Every 9.0 vault carries a **random vault UUID, stored as the field `vaultId` in the JSON root** - the
binary header carries only the magic and the version, so no binary encoding or position is needed for the
id. The remaining byte-level choices (the magic bytes, byte order, the width of version and length
fields, what the index's offsets refer to) are fixed in [the container's byte layout](../vault-container-9.0.md),
with test vectors (#862), before the first byte is written. Encodings, the maintainer's wording:
"Attachment checksums use SHA-256. Metadata JSON is UTF-8 without BOM. Timestamps are stored as RFC 3339
strings in UTC with millisecond precision, for example 2026-11-10T14:02:00.000Z. No other representation
is allowed. Other 64-bit integers are stored as strings."  9.0 holds attachments **in memory, with a size limit** whose number is set at
implementation time and refused with a message that names it; the container is laid out so streaming can
come later without a format break - every blob is length-prefixed, and the JSON carries an index with each
blob's offset into the blob area, so a later reader can seek to one attachment without parsing the others.

## 2. Why XStream leaves

Three recorded problems are symptoms of one design property - the file carries Java class names and the
reader constructs from them:

- a 7.x vault named `io.github.astrapi69.swing.tree.GenericTreeElement`; the class moved package in 8.x
  and the vault stopped opening, reported as a wrong password (#624, fixed by an alias table);
- silly-bean is archived and its `KeyValuePair`/`KeySetPair` sit in the format, so the replacement must
  read the old names exactly as #624 does (#775, open);
- both CWE-502 advisories came from type-driven construction: the reader once built every type of the
  libraries (GHSA-w87j-p568-fr6v, fixed 8.12 with a six-type allow-list), and the key-file path fed Java
  serialization unfiltered (GHSA-xp4c-rpcx-hw5c, fixed 8.13 with an exact-type filter); the breadth is
  also what once let a property path reach commons-beanutils (GHSA-9m97-3xjj-4gwm, fixed 8.11).

A format with stable string field names and no embedded type identity removes the class of problem rather
than patching each instance. #18 (2023) tried JAXB and was abandoned unfinished, not rejected on merit.

## 3. The logical model: cleaned, not transcribed

Measured today: entries live in `rootTreeAsMap -> TreeIdNode -> GenericTreeElement.properties
["default_content"]`; `dataOfNodes` is vestigial, null in every app-written vault (#757); the KDBX group
times ride as ISO text in string properties. The 9.0 model instead:

- **flat entries with a group reference** (the entry names its group's id), **groups with a parent
  reference**; no map level, no tree-node wrapper types, no `dataOfNodes`;
- **real fields where the type is known**: times as RFC 3339 strings per the rule in section 1, never
  stringly-typed properties for values the host understands; **groups carry a modification time and a
  last-move time exactly as entries do**, and deletions of both land in the tombstone list (section 8);
- one hand-written **mapper class** between the JSON tree and the objects, the only place that knows both
  sides, as `VaultXmlCodec` is that one place today.

**The format part of #775 is solved by this as a side effect**: no silly-bean type is part of the 9.0
format. #775 keeps its other parts - the frozen legacy reader still resolves `KeyValuePair` and
`KeySetPair`, through frozen copies of both classes (the maintainer, 2026-11-28, #866), and the obfuscation plugin's rule tables and the panels are its own chapters. The vestigial
`dataOfNodes` that #757 found (closed by #763 before this record) does not exist in the format.

## 4. Unknown fields and plugin data: canonical JSON

Every entity (vault, group, entry, attachment metadata) carries one optional **`extensions` object the
host never interprets**. Plugin data lives in namespaced keys inside it (the lethenon wallet stays an
attachment plus marker values, under the plugin's namespace).

Preservation is specified in the maintainer's wording: "Preservation means semantic equality of JSON
values, not byte equality. The writer emits canonical JSON according to RFC 8785. Round-trip tests
compare parsed JSON values and verify that repeated writes produce identical canonical output. Because
RFC 8785 serializes numbers as IEEE 754 doubles, the format admits JSON numbers only within the safe
integer range (|n| <= 2^53 - 1); any larger integer, anywhere in the document including extensions, is
written as a string. Plugins that need byte-exact data use attachments, not extensions." The first merged
version of this record chose raw byte-equal fragments instead; the acceptance replaced that.

In code (#865, `io.github.astrapi69.mystic.crypt.vault.json`): the reader admits integer literals only, so a number
written with a fraction or an exponent (`1.0`, `1e3`) is refused although its value is an integer, since the writer
never emits one; `-0` reads as the integer 0. A duplicate object key is refused (RFC 7493 section 2.3). RFC 7493
section 2.1's noncharacters (U+FFFF and the like) are not refused, so a note that holds one can still be saved.

A newer minor version's additions land in `extensions` or in new optional fields, which an older 9.x
reader keeps through the same mechanism - that is what makes the minor rule below safe.

## 5. The version rule

- **A newer major version is not readable.** The reader refuses it with a message naming the version the
  file needs - never "wrong password".
- **A newer minor version opens read-only.** The reader reads what it knows, keeps the rest (section 4),
  and refuses every write, as #402 decided for the XStream format: a save would silently drop what this
  build cannot read. Same major, same or older minor: read and write.

## 6. Migration

**The legacy readers stay for good.** A vault migrates when it is opened and saved, and a user may first
open a 7.2 vault years from now. So `PasswordVaultFormat.decryptLegacy`, the `MCRDB2` reader, the key-file
legacy paths and `VaultXmlCodec` with its alias table stay in the tree permanently as read-only legacy
paths; the alias table is **frozen**, because nothing new is ever written in the XStream format. The write
path writes 9.0 only. XStream therefore stays a dependency for reading; #848 (the types that reader
admits) applies to the legacy path and is wanted independently of 9.0.

**The legacy reader reads into frozen copies, never into the live model** (the maintainer, 2026-12-22, on
#866). Every type an old vault names gets a frozen copy: this repository's `ApplicationModelBean` and
`MysticCryptEntryModelBean`, and the library types `TreeIdNode`, `GenericTreeElement`, `KeyValuePair`,
`KeySetPair` and `FileContentInfo`. The reader maps each old qualified name to its copy through an XStream
alias, and a converter turns the copies into the application's model. This extends the 2026-11-28
decision for `KeyValuePair` and `KeySetPair` (section 3) to every type. It does two things:

- The live model can leave the UI packages and change shape for what 9.0 carries (#1436).
- A library that moves a class no longer reaches the legacy path. #624 was exactly that.

The alias table's names stay frozen; only their targets change, from the live classes to the copies.

Built and not yet wired (#866): the copies, their reader and the converter are the package
`io.github.astrapi69.mystic.crypt.vault.frozen`, and `FrozenVaultReader` is the way in. `MasterPwFileModelBean`
and `FileInfo` have a copy too, because the root holds them. `VaultXmlCodec` stays the reader of the application
until the 9.0 write path arrives. Until then a field the application starts to store goes into its copy as well;
`FrozenCopiesHoldEveryStoredFieldTest` fails on one that is missing.

**Before the first conversion of a vault, the previous file is kept as a backup and the user is told
so** - in addition to the general save backup of #847, because this one crosses a format boundary the old
release could still read.

Migration identity, the maintainer's wording ("its header" is the `vaultId` field of the JSON root,
section 1): "Every 9.0 vault carries a random vault UUID in its
header. Sync merges only copies of the same 9.0 vault. Legacy copies migrated independently are distinct
vaults: merging them is refused and import is offered instead. If a legacy object already carries a
stable unique id, migration reuses it; otherwise it receives a new random UUID." The modification time is
the migration time unless a better value exists (an entry's history, or the KDBX times where present).

Measured for that rule on 2026-11-10 (develop at `c1b930c`): **an entry's id is already a random UUID** -
`MysticCryptEntryModelBean.id` is `java.util.UUID`, given by `EntryIdentitySupport` to every entry that
lacks one when a vault is opened (#287, #272), in every release since 8.5 (8.5 marked the vault changed
for it; since 8.6 the ids travel with the next real save). It is **not guaranteed unique inside a vault**:
"Duplicate node" copies every entry of the group with its id unchanged, so migration **reuses an entry id
only where it is unique in the vault** and mints new ones for duplicates. Since #1221 "Duplicate node" gives
every entry it copies an id of its own, as "Duplicate entry" does; a vault saved before keeps the duplicates
it already holds, so the rule stays. **A group made in this
application has no UUID**: the tree key is a per-vault sequential `Long` (`rootTreeAsMap`, `lastId` with
`LongIdGenerator`), so groups **receive new random UUIDs**. A group imported from KDBX carries its KeePass
group UUID in `properties["keepass.uuid"]` (since 8.1.1), which stays a property but is no stable unique
id either - "Duplicate node" and a second import repeat it - so it does not take part in the reuse rule.
An entry of a vault never saved by 8.5 or later gets its UUID at open, before any migration, so two
devices opening the same old file independently still mint different entry ids. The limits and what could
soften them are #856.

The key-file envelope is its own piece: #849 replaces the Java-serialized `AesRsaCryptModel` with a fixed
binary header, versioned and refusable, independent of the content format; the 9.0 container goes inside
whichever envelope the sign-in variant uses, exactly as the XML does today for the master password alone and for the
key file alone. For both together the password layer inside the key-file envelope changes with the content (the
maintainer, 2026-12-31, #866): it is the `MCRDB2` envelope of the master password alone, in place of the AES-CBC layer
at 65,536 iterations, which authenticates nothing ([both factors](../vault-container-9.0.md#both-factors)).

## 7. Fixtures first: the proof gate

Before any building starts, the fixture set is completed. It is since #864: all 12 release x variant
combinations have a checked-in fixture and a test that opens it in the current build, four from #624 and
#650 (7.2 password, 7.3 password, 8 key-file, 8 password+key-file) and the other eight written in GitHub
Actions by `write-vaults-of-old-releases.yml`, as the fixtures' README records:

- fixtures for **all 12 combinations** (7.2, 7.3, 8, 8.1.1 x password, key file, both), written by the
  published release jars through their own save paths, as `scripts/fixtures/WriteWithAnOldRelease.java`
  does it;
- the release jars come **from the GitHub release pages, checked against fixed sha256 sums** recorded in
  the fixtures' README; none of 7.2, 7.3, 8 and 8.1.1 publishes a checksum file (8.2 is the first that
  does), so for all four the sums measured on 2026-11-05 and recorded in
  `src/testSupport/resources/compat/vaults/README.md` are the pin; **no Docker**:
  `scripts/fetch-release-jar.sh` fetches and unpacks the jar, and the fixture writers run it with plain
  `java -cp` (`scripts/fixtures/WriteWithAnOldRelease.java`);
- the migration proof is the round-trip rule of `quality-checks.md` per fixture: open in 9.0, save,
  reopen, compare content, attachments by their SHA-256, through the running application for the critical
  paths, as `LegacyDatabaseMigrationUiTest` does now.

## 8. Sync between devices: the format carries it from 9.0

Syncing is planned as **merging two files, like KeePass's "Synchronize", without a server**. The merge
function is a later release; 9.0 only makes it possible. The format carries, for **entries and groups
alike** (groups are renamed, moved and deleted too):

- a **random stable id (UUID)** per entry and per group;
- a **modification time** per entry and per group, UTC with millisecond precision;
- a **list of deleted objects** (tombstones), covering entries and groups; a tombstone holds the
  **object type, the object id and the deletion time**;
- the **time of the last move** per entry and per group;
- the **history** of each entry: its earlier versions, each with its own modification time;
- one **modification time of the vault root**, for its own settings and `extensions`.

Today's classes have no place for the ids of the groups, the move times and the tombstones, nor for
`extensions`, unknown members and the ids of the attachments. Decided by the maintainer on 29 December
2026 (#866): while a vault is open they are kept in a **structure of its own beside the model**, the last
loaded or written document without the contents of its entries, and are found again by UUID; an entry
carries its own, a group has it as a property of its tree element. Today's classes get no new fields, and
no edit path has to know the structure: the model is compared with it wherever the vault is marked as
changed, which dates a deletion, a move and a rename at the click, and once more at the save, which
catches a path that marked nothing. **Only a new parent is a move**; another place among the siblings is
none. What was deleted is remembered until the vault is closed: an object that comes back, by an import or
a plugin, has its `extensions` and attachment ids again and has **moved at its return**, later than the
deletion a copy of the vault may still hold. Where a document has two custom fields of one name and only
one is protected, an edit of the entry protects both, because the model protects by name and cannot say
which of them is left. Built and not yet wired: `VaultSidecar` in the package `vault.content`.

**Limit, decided:** the merge's base is a **shared 9.0 vault**, recognised by the vault UUID of section
1 - one migration, then the copies. Legacy copies migrated independently are distinct vaults: merging
them is refused and import is offered instead (#856); migration identity is decided by this record (section 6
and this limit), and #856 was closed on 2026-11-10. The design of the merge is decided too (the maintainer,
2026-11-28), before the merge function is built:

- **Granularity, per entry (#860).** The version with the newer modification time wins as a whole and the
  other becomes a history item of that entry, as KeePass's Synchronize and KeePassXC's merge do; no field is
  taken from two copies, so a user name and its password always come from the same version. The format
  carries no time per field.
- **Tombstones are kept (#858).** Every tombstone is kept; one goes only when the merge keeps its object, as
  in KeePass and KeePassXC; the user can forget the deletions by hand, with a warning.
- **Clock skew (#859).** Times are taken as they are. When the other file's newest time lies more than five
  minutes ahead of this device's clock, the merge asks the user before it goes on. The format carries no
  last-save time.
- **Groups (#855)**, the rules KeePass and KeePassXC share: the newer modification time wins a rename, the
  newer move time wins a move, a move into the group's own subtree is skipped, moves come before deletions,
  and a deleted group goes only when it is empty and unchanged since the deletion, otherwise it stays and
  its tombstone goes. The user sees the list of changes before the merged vault is saved.

## 9. Attachments

An attachment is **id, name, length, offset, SHA-256 checksum and bytes**, plus an **optional
`contentType`**, never required and empty for everything migrated (nothing today records one:
`FileContentInfo` has none, KDBX binaries carry none). A viewer and the KDBX export can use it when
present.

## 10. Alternatives considered

- **A, XStream as today**: the cause of section 2; stays as the frozen legacy reader only.
- **B, JAXB/XSD**: buys formal XML validation nothing requires; #18 remains the unfinished attempt.
- **C, plain JSON DTOs**: F without the blob container; Base64 attachments grow the file and block
  streaming. F contains C.
- **D, CBOR/Protobuf**: binary evolution and size that nothing measured requires, poorer to audit;
  Protobuf adds code generation (BouncyCastle ships a low-level CBOR codec, but no data binding).
- **E, KDBX as the main format**: collides with the `MCRDB2` envelope (double crypto, or handing the key
  derivation and container crypto to a third-party library), cannot hold the app's version rule and ids
  natively, and binds the vault to a dependency with a single maintainer and a spec this project does not
  own. KDBX stays import and export.

## 11. Open points

None of the merge design is open any more: granularity (#860), tombstones (#858), clock skew (#859) and the
rules for groups (#855) are decided in section 8, migration identity (#856) in section 6. 9.0 carries the
fields; the merge function itself follows in a later release.

## Standards referenced

- Canonical JSON: RFC 8785 (JSON Canonicalization Scheme), https://www.rfc-editor.org/rfc/rfc8785
- Timestamps: RFC 3339 (Date and Time on the Internet), https://www.rfc-editor.org/rfc/rfc3339
- Checksums: SHA-256 per FIPS 180-4 (Secure Hash Standard), https://csrc.nist.gov/pubs/fips/180-4/upd1/final
- The safe integer range: |n| <= 2^53 - 1, IEEE 754 double precision as ECMA-262 defines it for JSON
  numbers (`Number.MAX_SAFE_INTEGER`), https://tc39.es/ecma262/#sec-number.max_safe_integer

## Issues of this initiative

#775 (its format part solved by the model; #757's dataOfNodes question answered), #847 (save backup, merged), #848 (the legacy reader's admitted types - an independent hardening, wanted with or without 9.0 and outside its scope),
#849 (key-file envelope), #855, #856, #858, #859, #860 (the sync design tickets of section 11), #862 (the binary layout, with test vectors: `docs/vault-container-9.0.md`), and the implementation issues to
be cut from this record. The options document this record replaces, with the full comparison and its
evidence, is in the maintainer's private notes.
