# The 9.0 vault content document: the fields

Status: **draft for the maintainer's decision** (#865, "9.0 format: the model, the mapper and the container"). This
document specifies the JSON document that sits inside [the 9.0 container](vault-container-9.0.md), field by field, so
that #865 can start once the model is specified. It builds nothing. Where [the decision record](decisions/vault-content-format-9.0-2026-11-10.md)
decides, this document follows it and says so; where the record is silent, the choice is listed in
[Open for the maintainer](#open-for-the-maintainer), with a recommendation, and the tables and the example use that
recommendation, marked **(rec.)**. A recommendation that is not accepted changes the rows it names and nothing else.

Evidence rules of this page. **Measured** = read in the code at the named commit, or taken from a command named here.
**Inferred** = concluded from measured facts, and says from what. Every statement about today's code names class and
line on `develop` at commit `6936f6ef5` (2026-12-15); a line number of a library class is not given, since those
sources are not in this repository: their fields were listed with `javap -p` on the jars the build pins
(`gradle/libs.versions.toml`: gen-tree 11.1.2, swing-renderer 3.2, file-worker 21.1).

## 1. What the record already decides (not open)

| Decided | Where in the record |
|---|---|
| Entries are flat and name their group; groups name their parent; no map level, no tree-node types, no `dataOfNodes` | section 3 |
| A random UUID per entry and per group; one `vaultId` in the JSON root | sections 1, 6, 8 |
| Modification time and last-move time on entries and groups; deletions of both in a tombstone list; one modification time of the root | sections 3, 8 |
| Times: RFC 3339, UTC, millisecond precision, `Z`, nothing else, e.g. `2026-11-10T14:02:00.000Z` | section 1 |
| A tombstone holds object type, object id and deletion time | section 8 |
| An entry keeps its history: earlier versions, each with its own modification time | section 8 |
| An attachment is id, name, length, offset, SHA-256, bytes, plus an optional `contentType` (empty for everything migrated) | section 9 |
| One optional `extensions` object per entity (vault, group, entry, attachment metadata), never interpreted by the host | section 4 |
| Canonical JSON (RFC 8785); integers only in the safe range (|n| <= 2^53 - 1), anything larger as a string; UTF-8 without BOM | sections 1, 4 |
| No Java type identity, no reflective binding; one hand-written mapper | sections 1, 3 |
| The format version lives in the container header (major.minor), not in the JSON | section 1; [container](vault-container-9.0.md) |
| An optional plugin allow-list is a field of its own (maintainer, 2026-12-10, #1093 and #865) | [plugin trust record](decisions/plugin-api-and-zip-trust-2026-11-20.md), State of Part 2, item 5 |
| Gson `JsonReader` reads, a hand-written writer emits (maintainer, 2026-12-10) | #865 comment |

What the JSON layer of slice 1 enforces on every document, whatever this schema says (measured, `CanonicalJsonWriter.java`
and `StrictJsonReader.java` on `develop`): no duplicate object key; integers only, no fraction or exponent, `-0` reads
as `0`; nesting at most 255 (`StrictJsonReader.MAX_NESTING`); a number outside the safe range is refused by the writer
(`CanonicalJsonWriter.MAX_SAFE_INTEGER`); no lone surrogate; keys sorted by UTF-16 code units on write
(`JsonValue.JsonObject` keeps a `TreeMap`).

## 2. The document's tree

Conventions of the tables: **req.** = the member must be present; "opt." = absent means unset, and the writer omits it.
`UUID` = the text form of open choice 10 (lowercase, hyphenated, 36 characters). `time` = the RFC 3339 form above, with
the regular expression `^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}\.[0-9]{3}Z$`. `sha256` = 64 lowercase
hexadecimal characters (open choice 10). A **known member never holds JSON `null`** (open choice 9); `null` is
admitted only inside an `extensions` object, which is arbitrary JSON. Names are camelCase; the time names are those of
open choice 1 **(rec.)**.

### 2.1 Root object

| Member | JSON type | req. | Range or format | Implements |
|---|---|---|---|---|
| `vaultId` | string | req. | UUID, random, never changes for the life of a vault | record 1, 6, 8 |
| `lastModificationTime` | string | req. | time; changes when a root setting or the root `extensions` change | record 8 (last bullet) |
| `groups` | array of Group | req. | at least one; exactly one without `parentId` (open choice 2); order among siblings is array order (open choice 3) | record 3 |
| `entries` | array of Entry | req. | may be empty; order within a group is array order | record 3 |
| `attachments` | array of Attachment | req. | may be empty; the index of the blob area, one object per blob | record 1, 9; container |
| `tombstones` | array of Tombstone | req. | may be empty | record 8 |
| `approvedPlugins` | array of ApprovedPlugin | opt. | reserved by the 2026-12-10 decision; shape is open choice 16 | #1093, #865 |
| `extensions` | object | opt. | arbitrary JSON; keys namespaced (open choice 14) | record 4 |

### 2.2 Group

| Member | JSON type | req. | Range or format | Implements |
|---|---|---|---|---|
| `id` | string | req. | UUID, unique among groups | record 3, 6 |
| `parentId` | string | opt. | the `id` of another group; absent only on the one root group; the parent chain must reach the root without a cycle | record 3 |
| `name` | string | req. | any text, may be empty | - |
| `leaf` | boolean | req. | the user's "Is leaf" choice: a leaf node allows no child groups (open choice 17) | - |
| `iconIndex` | integer | opt. | 0 to 68 (`KeePassIcons.HIGHEST_INDEX`, `KeePassIcons.java:54`); the table only ever grows by appending (`KeePassIcons.java` comment on `FILE_NAMES`) | open choice 5 |
| `lastModificationTime` | string | req. | time | record 3, 8 |
| `lastMoveTime` | string | req. | time; equals the creation or migration time until the group is moved | record 3, 8 |
| `creationTime` | string | opt. | time; KDBX import only today | open choice 12 |
| `lastAccessTime` | string | opt. | time; KDBX import only today | open choice 12 |
| `expires` | boolean | opt. | KDBX import only today | open choice 12 |
| `expiryTime` | string | opt. | time | open choice 12 |
| `recycleBin` | boolean | opt. | KDBX import only today | open choice 12 |
| `keepassUuid` | string | opt. | UUID of the KeePass group, kept for the export; **not** an identity and not unique (record 6) | open choice 12 |
| `extensions` | object | opt. | arbitrary JSON | record 4 |

### 2.3 Entry

| Member | JSON type | req. | Range or format | Implements |
|---|---|---|---|---|
| `id` | string | req. | UUID, unique among entries (migration reuses today's id only where it is unique in the vault, record 6) | record 3, 6 |
| `groupId` | string | req. | the `id` of a group | record 3 |
| `title` | string | opt. | any text | - |
| `userName` | string | opt. | any text | - |
| `password` | string | opt. | any text | - |
| `url` | string | opt. | any text | - |
| `notes` | string | opt. | any text, may hold line breaks | - |
| `iconIndex` | integer | opt. | 0 to 68; carries the KeePass index and the application's own choice (open choice 5) | #1010, #1346 |
| `expires` | boolean | opt. | absent = false | open choice 4 |
| `expiryTime` | string | opt. | time; meaningful only with `expires` true | open choice 4 |
| `creationTime` | string | opt. | time | - |
| `lastAccessTime` | string | opt. | time | - |
| `lastModificationTime` | string | req. | time | record 3, 8 |
| `lastMoveTime` | string | req. | time; equals the creation or migration time until the entry is moved | record 3, 8 |
| `customFields` | array of CustomField | opt. | omitted when empty; order and duplicate names are kept (open choice 6) | - |
| `attachmentIds` | array of string | opt. | each the `id` of an element of the root `attachments`; order kept | record 9 |
| `history` | array of Version | opt. | omitted when empty; oldest first (open choice 8) | record 8 |
| `extensions` | object | opt. | arbitrary JSON | record 4 |

### 2.4 CustomField, Version, Attachment, Tombstone, ApprovedPlugin

| Object | Member | JSON type | req. | Range or format |
|---|---|---|---|---|
| CustomField | `name` | string | req. | any text; duplicates allowed (open choice 6) |
| | `value` | string | req. | any text, may be empty |
| | `protected` | boolean | req. | the user marked the value as protected; a display and export flag, not encryption (the vault is encrypted as a whole) |
| Version | all members of Entry except `id`, `groupId`, `lastMoveTime`, `history` | | | `lastModificationTime` is req. in a version; every other member as in Entry (open choice 8) |
| Attachment | `id` | string | req. | UUID |
| | `name` | string | req. | file name as shown, any text |
| | `length` | integer | req. | 0 to 2^53 - 1; agrees with the blob's length prefix (container verdict `INDEX_MISMATCH`) |
| | `offset` | integer | req. | offset of the blob's length prefix in the blob area ([container](vault-container-9.0.md), "What the fields mean") |
| | `sha256` | string | req. | sha256 of the blob's bytes; a reader that finds another value refuses the vault |
| | `contentType` | string | opt. | a media type; never written for a migrated attachment (record 9) |
| | `extensions` | object | opt. | arbitrary JSON |
| Tombstone | `objectType` | string | req. | `"entry"` or `"group"`; any other value is kept and ignored by a reader of this minor (record 5) |
| | `objectId` | string | req. | UUID of the deleted object |
| | `deletionTime` | string | req. | time |
| | `extensions` | object | opt. | arbitrary JSON |
| ApprovedPlugin | `pluginId`, `version`, `zipSha256` | string | req. | the three values the allow-list of #1093 section 2.7 names (open choice 16) |

Cross-field rules a reader enforces (inferred from the record; each is a refusal with a message naming the member and
its path, as the JSON layer does): every `groupId` and `parentId` names a group; there is exactly one root group and no
cycle; every `attachmentIds` element and every `history` version's attachment id names an element of `attachments`;
`offset` and `length` agree with the blob area; `sha256` matches the bytes; ids are unique per object type; a
tombstone's `objectId` is not the id of a live object of that type (a deleted object that came back is a live object,
not a tombstone).

## 3. One canonical example

Small on purpose: a root group, a child group, a nested group, two entries (one with a protected field, an
attachment, a history version and an `extensions` object), one tombstone, one allow-list item, `extensions` on the
root and on a group. The ids and the password are made up. The text below is the document as the writer would
emit it: one line, no whitespace, keys in RFC 8785 order (UTF-16 code unit order, so `lastMoveTime` comes after
`lastModificationTime` because `d` < `v`), strings escaped as RFC 8785 section 3.2.2.2 says (`\n`, `\"`, `\t`).

**This example was not produced by the 9.0 writer or by any code of this repository, since none exists yet.** It was
composed as a data structure outside the repository and serialized with Python's `json.dumps(sort_keys=True,
separators=(",",":"), ensure_ascii=False)`, whose key order (code point) and escapes agree with RFC 8785 for this
all-ASCII content; the attachment's `sha256` is that of the five bytes `hello`. Measured on 2026-12-15: 2669 bytes
of UTF-8; SHA-256 of the whole document `04e3423c7aa183cd08f8e1ca95054b5913feed99adeb61fa5570affd153c040f`. The
first test of #865 should read this text, write it back and compare byte for byte; if `CanonicalJsonWriter` and this
text disagree, one of the two is wrong and the disagreement is the finding.

The blob area that goes with it holds one attachment, the 5 bytes `68 65 6c 6c 6f`, at offset 0.

```json
{"approvedPlugins":[{"pluginId":"lethenon","version":"1.4","zipSha256":"4a70fe9aa6436e02c2dea340fbd1e352e4ef2d8ce6ca52ad25d4b95471fc8bf2"}],"attachments":[{"contentType":"text/plain","id":"f1e3d5c7-b9a1-4382-a4c6-e8d0b2a4c686","length":5,"name":"note.txt","offset":0,"sha256":"2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824"}],"entries":[{"attachmentIds":["f1e3d5c7-b9a1-4382-a4c6-e8d0b2a4c686"],"creationTime":"2026-03-01T08:15:30.250Z","customFields":[{"name":"customer number","protected":false,"value":"000000"},{"name":"PIN","protected":true,"value":"0000"}],"expires":true,"expiryTime":"2027-06-30T00:00:00.000Z","extensions":{"lethenon.example":{"flag":true,"names":["a","b"],"nothing":null}},"groupId":"5d9a0c37-b2e6-4a81-8f43-1b7e6d2a9c05","history":[{"creationTime":"2026-03-01T08:15:30.250Z","lastModificationTime":"2026-03-01T08:15:30.250Z","password":"older-placeholder","title":"Example Bank","url":"https://bank.example.org","userName":"account-holder"}],"iconIndex":66,"id":"e2f4a6c8-0b1d-4e3f-a5c7-9d1b3f5a7c20","lastAccessTime":"2026-12-14T18:45:10.500Z","lastModificationTime":"2026-12-01T10:00:00.000Z","lastMoveTime":"2026-12-01T10:00:00.000Z","notes":"line one\nline two with \"quotes\" and a tab\t","password":"placeholder-password","title":"Example Bank","url":"https://bank.example.org","userName":"account-holder"},{"creationTime":"2026-11-10T14:02:00.000Z","groupId":"a47e2b90-1c3d-4f58-b6a2-9e0d7c15f3b8","id":"7a3c5e91-d4b8-4026-9f1e-3a5c7e9b1d42","lastModificationTime":"2026-11-10T14:02:00.000Z","lastMoveTime":"2026-11-10T14:02:00.000Z","title":"Second entry"}],"extensions":{"example.vault":{"theme":"dark"}},"groups":[{"id":"3c1d8a52-7e04-4b69-9a1f-2d5e8b7c4a10","lastModificationTime":"2026-11-10T14:02:00.000Z","lastMoveTime":"2026-11-10T14:02:00.000Z","leaf":false,"name":"root"},{"id":"a47e2b90-1c3d-4f58-b6a2-9e0d7c15f3b8","lastModificationTime":"2026-11-10T14:02:00.000Z","lastMoveTime":"2026-11-10T14:02:00.000Z","leaf":false,"name":"mykeys","parentId":"3c1d8a52-7e04-4b69-9a1f-2d5e8b7c4a10"},{"creationTime":"2026-03-01T08:15:30.250Z","extensions":{"example.sync":{"rank":3}},"iconIndex":66,"id":"5d9a0c37-b2e6-4a81-8f43-1b7e6d2a9c05","keepassUuid":"9b1e3d5f-7a92-4c04-b6d8-0f2a4c6e8b13","lastModificationTime":"2026-12-01T10:00:00.000Z","lastMoveTime":"2026-12-01T10:00:00.000Z","leaf":true,"name":"Banking","parentId":"a47e2b90-1c3d-4f58-b6a2-9e0d7c15f3b8","recycleBin":false}],"lastModificationTime":"2026-12-15T09:30:00.000Z","tombstones":[{"deletionTime":"2026-12-10T12:00:00.000Z","objectId":"c8d0e2f4-a6b8-4c1d-8e3f-5a7c9e1b3d64","objectType":"entry"}],"vaultId":"0b9f6c1e-3a52-4d7b-8e14-5c2a9d7f1b30"}
```

How to read it: the group `root` has no `parentId`; `mykeys` hangs under it; `Banking` (index 66, "Money") hangs
under `mykeys` and keeps the KeePass group UUID it was imported with. The entry "Example Bank" is in `Banking`,
carries two custom fields (the second protected), one attachment by id, one earlier version, and a namespaced
`extensions` object whose `null` is allowed because `extensions` is arbitrary JSON. The entry "Second entry" is in
`mykeys` and shows the smallest legal entry: `id`, `groupId`, `lastModificationTime`, `lastMoveTime` (here also a
title and a creation time). The tombstone records a deleted entry.

## 4. Today's model -> 9.0

Base: `develop` at `6936f6ef5`. "Mapped" = the value reaches the 9.0 document (possibly under another name or form);
"dropped" = it does not, with the reason. A field that is `transient` today never reaches the file and is listed
separately (4.5). Source lines are of this repository; the library classes (4.2, 4.3, 4.4) are named by class and the
version the build pins.

What the persisted model holds today, measured: the root of the XML is `ApplicationModelBean`; the types the reader
admits are exactly `VaultXmlCodec.VAULT_TYPES` (`VaultXmlCodec.java:120-124`); entries live in the groups' property
`default_content` (`GenericTreeElement.DEFAULT_CONTENT_KEY`, swing-renderer 3.2; used at `KeePassTreeConverter.java:166`
and `ModelVaultState.java:112-114`).

### 4.1 `ApplicationModelBean` (`ApplicationModelBean.java`)

| Field | Line | Goes to | Status | Reason |
|---|---|---|---|---|
| `masterPwFileModelBean` | 61 | nothing as a whole; its persisted fields are rows 4.1a | dropped | the sign-in model is machine state, see 4.1a and open choice 11 |
| `rootTreeAsMap` | 62 | `groups` and `entries` | mapped | the tree becomes flat groups and entries (record 3) |
| `dataOfNodes` | 67 | - | dropped | vestigial: null in every app-written vault (record 3, #757) |
| `showSplash` | 68 | - | dropped | no code sets it (grep `showSplash` over `src/main`: only the getter at `MysticCryptApplicationFrame.java:261`), so it is always false |
| `signedIn` | 69 | - | dropped | runtime state, set at sign-in and lock (`MasterPwWithApplicationFilePanel.java:882`, `LockWorkspaceAction.java:109`) |
| `dirty` | 71 | - | dropped | runtime state, "the application model changed" |
| `lastId` | 83 | - | dropped | seed of the `Long` node-id generator (`MysticCryptApplicationFrame.java:187`); groups are identified by UUID |
| `formatVersion` | 93 | container header major.minor | mapped | an XML attribute today (`VaultXmlCodec.java:291`), the header's version fields in 9.0 |

### 4.1a `MasterPwFileModelBean`, its persisted fields (`MasterPwFileModelBean.java`)

The reader takes this bean out of the file and overwrites only the opened file's path and the password
(`ApplicationXmlFileReader.openedFrom`, lines 135-148; `signInDataOf`, 161-169), so what stays is stale paths of the
machine that last saved.

| Field | Line | Goes to | Status | Reason |
|---|---|---|---|---|
| `applicationFileInfo` | 68 | - | dropped | the vault's own path, overwritten at open (`ApplicationXmlFileReader.java:143-144`); a path of one machine in a file that travels |
| `selectedApplicationFilePath` | 71 | - | dropped | same |
| `applicationFilePaths` | 79 | - | dropped | the sign-in combo box's remembered paths; the remembered sign-in is a local file (#997) |
| `keyFileInfo` | 98 | - | dropped | path of a key file on the machine |
| `selectedKeyFilePath` | 101 | - | dropped | same |
| `keyFilePaths` | 112 | - | dropped | remembered key-file paths |
| `minPasswordLength` | 209 | - | dropped | sign-in dialog setting |
| `showMasterPw` | 212 | - | dropped | UI state |
| `withKeyFile` | 215 | - | dropped | the variant comes from how the vault was opened; **open choice 11** |
| `newApplicationFile` | 218 | - | dropped | "a new file will be created": dialog state |
| `withMasterPw` | 221 | - | dropped | as `withKeyFile`; **open choice 11** |

### 4.2 The tree: `TreeIdNode` (gen-tree 11.1.2, fields by `javap -p`)

| Field | Goes to | Status | Reason |
|---|---|---|---|
| `id` (Long) | group `id` (a new random UUID, record 6) | mapped | the `Long` is a per-vault counter; the mapper keeps a `Long` per group only in memory |
| `parentId` | group `parentId` | mapped | `Long` -> UUID of the parent |
| `childrenIds` | array order of `groups` | mapped | a `LinkedHashSet` whose order the user changes (`SecretKeyTreeWithContentPanel.java:743`); open choice 3 |
| `displayValue` | - | dropped | a copy of the group's name (set from the name at `SecretKeyTreeWithContentPanel.java:1002`, `NodeDuplication.java:101`) |
| `value` | the `GenericTreeElement` rows of 4.3 | mapped | |
| `leaf` | group `leaf` | mapped | open choice 17 |

### 4.3 `GenericTreeElement` (swing-renderer 3.2, fields by `javap -p`)

| Field or property key | Source of the value | Goes to | Status | Reason |
|---|---|---|---|---|
| `name` | `NodePanel`; `KeePassTreeConverter.java:165` | group `name` | mapped | |
| `leaf` | `SecretKeyTreeWithContentPanel.java:996`; `KeePassTreeConverter.java:127` | group `leaf` (same value as the node's) | mapped | a second copy of `TreeIdNode.leaf`; one member in 9.0 |
| `withText` | `ApplicationPanel.java:75, 80`; `KeePassTreeConverter.java:179` | - | dropped | a renderer flag ("keeps its name while it carries an icon", #206); derived at load |
| `iconPath` | `ApplicationPanel.java:75, 80` (silk icons for the two default groups); `KeePassTreeConverter.java:178` | derived from `iconIndex` | dropped | open choice 5: only the KeePass set is a stored choice |
| `selectedIconPath` | no writer found in `src/main` (grep `selectedIconPath`/`setSelectedIconPath`: only the copy in `NodeDuplication.java:78`) | - | dropped | always null |
| property `default_content` | entries of the node | `entries[*].groupId` | mapped | the list's order becomes the order in `entries` |
| property `keepass.uuid` | `KeePassTreeConverter.java:167` | group `keepassUuid` | mapped | open choice 12 |
| property `keepass.iconIndex` | `KeePassTreeConverter.java:168-171` | group `iconIndex` | mapped | |
| property `keepass.recycleBin` | `KeePassTreeConverter.java:182` | group `recycleBin` | mapped | |
| property `keepass.creationTime` | `:361` via `keepTheTimes` 304-313 (ISO text of an `Instant`) | group `creationTime` | mapped | text -> RFC 3339 millis, UTC |
| property `keepass.lastModificationTime` | `:308-309` | group `lastModificationTime` | mapped | absent -> migration time (record 6) |
| property `keepass.lastAccessTime` | `:310` | group `lastAccessTime` | mapped | |
| property `keepass.expiryTime` | `:311` | group `expiryTime` | mapped | |
| property `keepass.expires` | `:312` | group `expires` | mapped | |
| any other property key | none written on this commit (grep `getProperties().put` over `src/main` and the plugins: `KeePassTreeConverter`, and the copy in `NodeDuplication.java:84`) | group `extensions` under the key `legacy.properties` if one is met | mapped | **assumption, `TODO(clarify)`**: no key is expected; fail-closed would also do. Not an open choice, since none is expected |

### 4.4 `MysticCryptEntryModelBean` (`MysticCryptEntryModelBean.java`)

| Field | Line | Goes to | Status | Reason |
|---|---|---|---|---|
| `id` | 56 | `id` | mapped | reused only where unique in the vault, else a new UUID (record 6) |
| `title` | 73 | `title` | mapped | `char[]` -> string; null -> absent |
| `userName` | 75 | `userName` | mapped | null or empty -> absent (`KeePassEntryConverter.unlessUnset`, 193-196) |
| `password` | 78 | `password` | mapped | |
| `repeat` | 81 | - | dropped | the dialog's repeat of the password; a second copy of a secret that is persisted today (not `transient`; wiped at close, `VaultCloseSupport.java:185`) |
| `url` | 83 | `url` | mapped | |
| `notes` | 85 | `notes` | mapped | |
| `expirable` | 86 | `expires` | mapped | open choice 4 |
| `expires` (LocalDate) | 87 | `expiryTime` | mapped | midnight UTC, as the KDBX export already does (`KeePassEntryConverter.expiryTimeOf`, 262-273) |
| `icon` | 88 | `iconIndex` | mapped | classpath path -> index through `KeePassIcons.indexOfPath` (`KeePassIcons.java`); open choice 5 |
| `preciseExpiryTime` | 95 | `expiryTime` | mapped | wins over `expires` when both exist (`expiryTimeOf`, 264-267); the offset is dropped, since the time is UTC (record 1) |
| `creationTime` | 98 | `creationTime` | mapped | no setter outside the import and the edit copy found (grep `setCreationTime` over `src/main`), so null for entries made here |
| `lastAccessTime` | 101 | `lastAccessTime` | mapped | |
| `lastModificationTime` | 104 | `lastModificationTime` | mapped | stamped at edit (`EntryIdentitySupport.markAsModified`, 176-183, called at `SecretKeyTreeWithContentPanel.java:1598` and `MarkedEntryAccess.java:105`); null -> migration time (record 6) |
| `keePassIconIndex` | 110 | `iconIndex` | mapped | open choice 5 |
| `showPassword` | 113 | - | dropped | UI state ("displayed in plain text"); **open choice 15** |
| `resources` | 123 | `attachmentIds` and root `attachments` | mapped | see 4.4a |
| `properties` | 133 | `customFields` | mapped | see 4.4b |
| `dateTimesOfModification` | 137 | - | dropped | empty in every vault: the XML pins `<dateTimesOfModification/>` (`VaultFormatIsUnchangedTest.java:101`), the only writer is the copy at `EntryEditing.java:107`, and its type `KeySetPair` is not in `VAULT_TYPES` (`VaultXmlCodec.java:120-124`), so a filled one would be refused on read |
| `history` | 151 | `history` | mapped | filled by import, merge and export today and "never shown" (field Javadoc); each version -> a Version |
| `protectedPropertyKeys` | 161 | `customFields[*].protected` | mapped | a set of names becomes a flag per field |

### 4.4a `FileContentInfo` (file-worker 21.1), the attachments of `resources`

| Field | Goes to | Status | Reason |
|---|---|---|---|
| `name` | `attachments[*].name` | mapped | |
| `content` | the blob in the blob area | mapped | `length` and `offset` are computed by the writer |
| `checksum` | `attachments[*].sha256` | mapped | recomputed by the writer, never taken on trust: the field is a hex SHA-256 when the file was attached here (`AttachmentPanel.sha256Of`, 295-301) and unset for a KDBX import (`KeePassEntryConverter.java:115-116`) |
| `path` | - | dropped | the path of the source file on the attaching machine, shown in the table (`AttachmentTableModel.java:77`); **open choice 15** |
| `directory` | - | dropped | no directory is ever attached (`FileInfo.directory`, file-worker 21.1) |

### 4.4b `KeyValuePair<String,String>` (silly-bean; type admitted at `VaultXmlCodec.java:122`), the elements of `properties`

| Field | Goes to | Status | Reason |
|---|---|---|---|
| `key` | `customFields[*].name` | mapped | |
| `value` | `customFields[*].value` | mapped | |

The format part of #775 is solved here: no silly-bean type is in the 9.0 document (record 3).

### 4.5 Not persisted today, so not mapped (`transient`)

`ApplicationModelBean.identifiersAwaitASave` (82); `MasterPwFileModelBean.privateKeyInfo` (95), `masterPw` (124), `repeatPw`
(129), `lockVerifier` (187), `keyFileLockVerifier` (197), `choicesByDatabase` (206). They stay out of 9.0 for the reason
the field comments give: a vault does not carry the credentials that open it.

### 4.6 Counts, from the tables above

Measured on 2026-12-15 over the rows of 4.1 to 4.4b whose status cell is `mapped` or `dropped` (`awk` over this
file): **68 rows, 42 mapped, 26 dropped**. By table: 4.1 has 8 rows, 4.1a 11, 4.2 6, 4.3 15, 4.4 21, 4.4a 5, 4.4b 2.
A row is a persisted field or, for the property map of a group, one key; the parent row `masterPwFileModelBean` and
its 11 persisted fields are counted both, and `rootTreeAsMap`, `TreeIdNode.value` and the `default_content` key are
structural rows that map to whole sections. The count is a pointer to the tables, which win.

### 4.7 KDBX import and export: what lands where (measured)

| KeePass field | Import (to) | Export (from) |
|---|---|---|
| entry UUID | `id` (`KeePassEntryConverter.java:81`) | `id` (`:179-181`) |
| Title, UserName, Password, URL, Notes | `title`, `userName`, `password`, `url`, `notes` (`:82-87`) | same (`:140-146`); protection of these five follows the database policy (`database.shouldProtect`, `:225-226`), not a stored flag |
| other strings | `customFields`, with `protected` from the KeePass flag (`:96-110`) | `customFields` (`:148-154`) |
| binaries | `attachments` (`:112-118`) | `attachments` (`:156-162`) |
| icon index | entry `iconIndex` (`:94`) | entry `iconIndex` (`:164-167`) |
| times: creation, last access, last modification, expiry, expires | `creationTime`, `lastAccessTime`, `lastModificationTime`, `expiryTime`, `expires` (`:88-93`) | `timesOf` (`:238-260`) |
| history | `history` (`:120`, `historyOf` 198-211) | `:168-178` |
| group UUID, icon, recycle-bin flag, five times | `keepassUuid`, `iconIndex`, `recycleBin`, five time members (`KeePassTreeConverter.java:166-183, 304-313`) | `fillGroup` 258-295, `giveBackTheTimes` 319-353 |

Not read by the import code at this commit (measured by reading `KeePassEntryConverter` and `KeePassTreeConverter`
in full; nothing else in `src/main/.../keepass/` converts entries): entry tags, colours, auto-type data, override URL,
custom icons, usage count, the last-move time (`LocationChanged`), group notes and search flags, and the database's own
metadata. 9.0 adds nothing for them; the entry and group `lastMoveTime` is new (record 8) and starts at the creation or
migration time. This is a statement about what is carried today, not a proposal to carry them.

### 4.8 Plugin data and the lethenon data (measured)

Plugins keep their data in an entry, found by a **marker custom property in the plugin's own namespace**
(`plugin-vault-access-2026-10-31.md`, decision 1 and 2; `MarkedEntryAccess.isMarked`, line 119-122, reads
`VaultEntryProperties.valuesOf(entry).containsKey(marker)`). The lethenon plugin writes `lethenon.wallet`
(`WalletVault.java:53`), `lethenon.network` (`WalletEntry.java:39`), `lethenon.address` (`:44`),
`lethenon.account.ml-dsa-65` (`:50`), `lethenon.backupVerified` (`BackupReminder.java:39`) and, only when the user
chooses, the protected `lethenon.mnemonic` (`WalletInVault.java:37`, line 59), plus the attachment `wallet.lethwf`
(`WalletVault.java:59`). All of them are today's `properties` and `resources`, so they map as 4.4a and 4.4b; open choice
13 is whether they stay there. No plugin stores data at vault level today (the plugin interface reaches entries only:
`VaultState.entryLists()` and `rootEntries()`, `ModelVaultState.java:100-129`).

### 4.9 Vault-level settings stored in the vault (measured)

None survive the mapping above, except the allow-list that is new. The only vault-level values in today's file are
the dropped rows of 4.1 and 4.1a (`showSplash`, `signedIn`, `dirty`, `lastId`, the sign-in model). Plugin settings live
in the configuration directory (`PluginSettings.java`), not in the vault.

## Open for the maintainer

Each item gives options, a recommendation with its reason, and a source. The example and the tables use the
recommendations. Items where only one option is consistent with the record are not here (section 1). A source that
is a rule of this repository or a record is named by file; an RFC by number and section; a statement of what the code
does by class and line.

**1. Member names, in particular the time members.**
Options: (a) the names the entry bean has today and the KeePass library's `Times` uses: `creationTime`,
`lastModificationTime`, `lastAccessTime`, `expiryTime`, `expires`, and for the new members `lastMoveTime` and
`deletionTime`; (b) a suffix style: `createdAt`, `modifiedAt`, `accessedAt`, `movedAt`, `expiresAt`, `deletedAt`.
Recommendation: (a). The mapper reads and writes the same word on both sides for three of the six, the record's own
phrases are "modification time", "last-move time" and "deletion time", and the format's other camelCase names
(`vaultId`, `contentType`) say nothing for or against a suffix. Source: `MysticCryptEntryModelBean.java:98-104`,
`KeePassEntryConverter.java:238-260` (the `Times` capsule), record sections 1 and 8.

**2. The root group.** Today there is one real root node ("root", `ApplicationPanel.java:70-82`) that may hold entries
(`ModelVaultState.rootEntries`, 121-129; a new plugin entry goes to it, plugin-vault-access record, 6).
Options: (a) one real root group: exactly one group has no `parentId`, every entry has a `groupId`; (b) an implicit
root: a missing `parentId` means "top level", a missing `groupId` means "in the root".
Recommendation: (a). It is today's shape, so migration is the identity on the tree, and no member has a second
meaning when absent. (b) saves one group object and adds a rule to every reader. Source: `ApplicationPanel.java:70-87`.

**3. Order of siblings.** Groups under one parent and entries in one group are ordered today, and the user changes
the order (`SecretKeyTreeWithContentPanel.java:736-750`, a `LinkedHashSet`; `default_content` is a list).
Options: (a) the order of the elements in the `groups` and `entries` arrays; (b) an integer `position` per object.
Recommendation: (a). Canonical JSON keeps array order (RFC 8785 sorts object members only, section 3.2.3), KDBX keeps
no position field either, and a `position` would have to be renumbered by every move and invented by every merge,
for a merge whose rules do not mention order (record 8, #855). Cost of (a): a merge must define an order for objects
it adds, which is the merge's rule, not the format's.

**4. Expiry of an entry.** Today three fields: `expirable` (boolean), `expires` (a `LocalDate` the date picker sets,
`SecretKeyTreeWithContentPanel.java:1436-1440`) and `preciseExpiryTime` (an `OffsetDateTime`, import only).
Options: (a) `expires` (boolean) and `expiryTime` (one time); a date picked in the application is stored as midnight
UTC and read back as the UTC date; (b) additionally a date-only member `expiryDate` (RFC 3339 `full-date`) for what the
user picked.
Recommendation: (a). It is what the export does already (`KeePassEntryConverter.expiryTimeOf`, 262-273), and the
record allows no other time representation (section 1). The known cost: a user in a zone west of UTC who picks a date
sees the UTC date after a round trip through another zone; that is today's behaviour of the export too. Source: RFC
3339 section 5.6 (`full-date` and `date-time` are separate productions).

**5. The icon of an entry and of a group.** Today an entry has `icon` (a classpath path of a shipped icon,
`EntryIcons.isShipped`, `EntryIcons.java:68-71`) and `keePassIconIndex`; the path is a function of the index
(`KeePassIcons.pathOf`, `KeePassIcons.indexOfPath`), and `choose` only accepts shipped paths (`EntryIcons.java:128-140`).
A group has `iconPath`, `selectedIconPath` and the property `keepass.iconIndex`; its two default icons are library
(silk) paths (`ApplicationPanel.java:75, 80`), and the node icon chooser is still open (#1010).
Options: (a) one member `iconIndex` (integer 0 to 68) on entries and groups; a path is derived at load; (b) `iconIndex`
and a `iconPath` string on entries and groups; (c) the path only.
Recommendation: (a). A resource path in a persisted file couples the file to the application's jar layout, and an
unknown path (a later release renames an icon file) breaks the display, while an index is stable by the
append-only rule of `KeePassIcons`. The groups' silk defaults are not a stored choice: the UI shows its default for a
group with no index. Cost: a group icon set by a future node chooser from outside the KeePass set needs a new member
then; that is a minor-version addition (record 5).
Two sub-points. (i) At migration an entry may carry both and they may disagree (the merge sets the index only,
`KeePassEntryMerge.java:255`). The table shows the index first (`EntryIcons.iconOf`, 95-96), the chooser opens on the
path first (`chosenPathOf`, 109-113). Options: index wins (what the table shows) or path wins (the user's explicit
choice here). Recommendation: index wins, since it preserves what the user sees today. (ii) **Possible discrepancy
with the confirmation of 2026-12-15 on #1010** ("choosing an icon also sets the index, and no icon clears both"):
`EntryIcons.choose` sets the index only when the entry already carries one (`EntryIcons.java:136-140`). With (a) this
disappears in 9.0, since there is one member, but the behaviour on `develop` is worth a look.

**6. Custom fields.** Today a list of pairs plus a set of protected names; `setProperty` appends without checking
the name (`MysticCryptEntryModelBean.java:216-219`), so duplicate names exist.
Options: (a) an array of objects `{name, value, protected}`, order and duplicates kept; (b) an object name -> value
plus a list `protectedNames`.
Recommendation: (a). RFC 8785 sorts object members (section 3.2.3), so (b) loses the user's order by design, and
(b) cannot hold two fields of one name; the protection flag of a rename-following name set
(`VaultEntryProperties.renamed`, 92-107) is simpler as a flag per field. Cost: lookups by name are a scan, as they are
today (`getProperty`, 211-214).

**7. Where attachment metadata live, and whether blobs are shared.** The container's vectors already use a root
`attachments` index of `id`, `offset`, `length` ([container](vault-container-9.0.md)); this document extends it with
`name`, `sha256`, `contentType`, `extensions`, and lets entries and versions reference it by `attachmentIds`.
Options for sharing: (a) one blob per reference, never shared: an entry's version that still has the same file holds
its own copy, as `history` copies do today; (b) a blob may be referenced by several versions of one entry (the writer
deduplicates by SHA-256 inside one entry).
Recommendation: (a) for 9.0. It is today's behaviour (every `FileContentInfo` owns its bytes) and a reader needs no
reference counting; a deleted attachment can never leave a history version without bytes. (b) is a minor-version
optimisation: `attachmentIds` already allows it, so adopting it later changes no member. Source: the `history` copy
in `MysticCryptEntryModelBean.duplicate` (201-209), `KeePassEntryConverter.java:112-118`; the KDBX 4 help page puts
attachments in the inner header, as items beside the XML (keepass.info/help/kb/kdbx_4.html, read 2026-12-15; the page
says nothing about deduplication).

**8. A history version.**
Options: (a) the members of an entry except `id`, `groupId`, `lastMoveTime` and `history`, with
`lastModificationTime` required, oldest first; (b) a full entry object including `id` and `groupId`.
Recommendation: (a). A version is what the entry was, not a second object: it has no identity of its own to merge
and no group to be in; today's version beans carry the entry's id by accident of KDBX (a version has no own id,
`KeePassEntryConverter.java:81` is called on each version). The order of today's list is the order the merge builds
(`KeePassEntryMerge.merge`, 164-187); the doc takes it as given and does not sort. Note: the application does not
create versions when a user edits an entry (no caller of `setHistory` outside `KeePassEntryConverter`,
`KeePassEntryMerge`, `EntryEditing`'s copy and `VaultCloseSupport`; grep over `src/main`), so what is in `history`
today comes from KDBX files. **I could not find the decision #921 that the issue brief names ("vault with history"); issue
#921 on this repository is a lethenon overview issue. The format carries versions regardless (record 8).**

**9. Absent, empty, `null`, and empty collections.** Today null and empty are mixed (`unlessUnset`,
`KeePassEntryConverter.java:193-196`; empty history stored as null for old readers, `MysticCryptEntryModelBean.java:171-174`).
Options for text members: (a) absent means unset, `""` is a real empty string, a known member never holds `null`;
(b) `null` allowed. Options for collections: (a) root collections always present, entity-level optional collections
omitted when empty; (b) always present.
Recommendation: (a) for both. One representation per value keeps "repeated writes produce identical canonical output"
(record 4) a property of the data and not only of the writer; and no old reader of the XML constrains 9.0.
Cost: a reader must accept an empty array where the writer would omit it, and re-writing then differs from the input
once; that is allowed, since the record asks for equality of values, not of bytes of foreign input.

**10. Text forms of identifiers and digests.** UUID: (a) lowercase, hyphenated, 36 characters; the reader refuses any
other case; (b) any case accepted. SHA-256: (a) lowercase hexadecimal; (b) Base64. Attachment id: UUID like the rest, or
the document-local counter the container's vectors use as placeholders (`a1`, `a2`).
Recommendation: UUID (a), SHA-256 (a), attachment id a UUID. RFC 9562 section 4 allows hexadecimal letters in any
case, so the format must pick one for equal ids to be equal strings and for the writer's output to be a function of
the value; lowercase is also what `java.util.UUID.toString` writes. Hex is what the application records today
(`AttachmentPanel.sha256Of`, 295-301, "the checksum in hex"; I did not measure its letter case) and what the checksum files of a
release use. A counter is not stable across a merge of two copies, which is what record 8 is for. The version and
variant bits are not checked: a KeePass UUID is not necessarily an RFC 9562 version 4 value.
Cost: the container's test vectors name attachments `a1`, `a2` and change with this choice (the container page
already says so).

**11. Sign-in data inside the vault.** Today the vault stores the sign-in model, and the writer chooses the file shape
from its two flags (`SignInType.toSignInType(modelObject)`, `ApplicationXmlFileStoreWorker.java:70-76`), while the
reader overwrites the path and the password only (`ApplicationXmlFileReader.java:135-148`).
Options: (a) store nothing: the mapper is given the sign-in model of the open call and the model keeps the flags the
user signed in with; (b) store `withMasterPw` and `withKeyFile` as an optional `signIn` object in the root.
Recommendation: (a). The file does not record the variant today either, the envelope decides it (`vault-format.md`,
"There is more than one format"), and a stored flag can disagree with the envelope that was actually used. Cost: the
open path must hand the credentials to the mapper; it does already (`openedFrom(model, file, credentials)`).

**12. KeePass group metadata.** The import keeps for each group the KeePass UUID, the recycle-bin flag and four times
plus the expiry flag (`KeePassTreeConverter.java:166-183, 304-313`), as text in a map today.
Options: (a) typed optional members on the group (`keepassUuid`, `recycleBin`, `creationTime`, `lastAccessTime`,
`expires`, `expiryTime`) as in 2.2; (b) the same inside the group's `extensions` under a namespace; (c) keep only what
the record requires (modification and move time) and drop the rest.
Recommendation: (a). The record says values the host understands are real fields, never stringly-typed properties
(section 3), and the host's KDBX export reads them (`fillGroup`, 258-295). (c) breaks the import/export inverse that
#377 established (class Javadoc of `KeePassTreeConverter`). (b) makes the host read its own data out of a bag it
promises never to interpret (record 4). Cost of (a): KeePass-named members in the format; the name `keepassUuid` says
that it is not an identity (record 6).

**13. Where the lethenon markers live.** Today custom fields named `lethenon.*` plus an attachment (4.8). The record
says plugin data lives in namespaced keys inside `extensions` and that the wallet "stays an attachment plus marker
values, under the plugin's namespace" (section 4).
Options: (a) the markers stay custom fields with the `lethenon.` prefix, the attachment stays an attachment;
(b) they move into the entry's `extensions` under `"lethenon"`.
Recommendation: (a), until the plugin interface is changed on purpose. The plugin access of the 2026-10-31 decision
finds an entry by a marker custom property in the plugin's namespace (`MarkedEntryAccess.isMarked`, 119-122), so (b)
changes the plugin mechanism, which `architecture.md` says to ask about; the wallet record relies on the markers
surviving a KDBX round trip as custom strings, which `extensions` do not (`lethenon-wallet-in-vault-2026-10-30.md`,
decision 3, `KdbxRoundTripKeepsEveryFieldUiTest`); and migration is the identity. `extensions` stay available for
what a plugin keeps beyond a marker. The record's sentence can be read as (a): the `lethenon.` prefix is the
namespace.

**14. What a reader keeps of members it does not know.** The record says a newer minor's additions land in
`extensions` or in new optional fields, "which an older 9.x reader keeps through the same mechanism" (section 4).
Options: (a) a reader keeps every unknown member of every object (in memory as a `JsonValue` beside the known
fields) and writes it back; (b) only `extensions` is kept, and a minor may add a member only inside `extensions`, so
a new top-level member is not allowed in a minor.
Recommendation: (a). The record names "new optional fields" explicitly, and a newer minor opens read-only
(section 5), so a kept member is for display and for the day the file is opened by its own minor; (b) would make
every addition an `extensions` key and give the format a second class of fields. Cost: the mapper's objects need a bag
for the unknown members, which the model must not interpret and `equals` must include. Key namespacing inside
`extensions` (reverse-DNS or plugin id plus a dot, as the markers) is a convention for plugins, not checked by the host.

**15. Per-entry display state and the attachment source path, which today are persisted.** `showPassword`
(`MysticCryptEntryModelBean.java:113`) and the `path` of an attachment (`AttachmentTableModel.java:77`) are written
into the vault today.
Options: (a) drop both (as the tables do); (b) keep `showPassword` as an optional boolean; (c) keep the attachment
path as an optional string.
Recommendation: (a). A per-entry "show the password" that reopens unmasked is a default the user did not choose for
the next session, and an attachment's source path is a path of the machine that attached the file (open choice 11's
reason). Cost: a user who relied on an entry showing its password after reopening sees it masked, and the attachment
table loses its path column or shows the name twice; both are visible changes to confirm.

**16. The plugin allow-list member.** Decided in principle (section 1); the name and shape are not. The list's items are
the three values of the 2.7 option: plugin id, version, SHA-256 of the zip.
Options: (a) a root array `approvedPlugins` of `{pluginId, version, zipSha256}`; (b) a root object `plugins` with the
array under `allowList`, leaving room for other per-vault plugin settings.
Recommendation: (a). Nothing else is planned for a `plugins` object (no plugin stores vault-level data today, 4.9), and
a later need is a minor-version addition. The member is optional and stays unspecified in behaviour until #1093's
signature check is built; this document fixes only the shape so that a vault written meanwhile can carry it.

**17. The `leaf` flag of a group.** It is the user's choice ("Is leaf" in the node dialog, `SecretKeyTreeWithContentPanel.java:993,
1045`) and it sets `allowsChildren` of the Swing node (`:422`); the KDBX import sets it to "has no sub-group"
(`KeePassTreeConverter.java:127`).
Options: (a) keep it as a boolean; (b) drop it and treat a group as a leaf when it has no child group.
Recommendation: (a). It is a stored user choice with a visible effect (a node that may not get children), (b) would
silently let an empty folder accept children it was told not to. Cost: a document can say `leaf: true` for a group
that has children; the reader refuses it (a cross-field rule of 2.4) or the mapper clears the flag; I recommend refusing,
because such a file was not written by this application.

## Things I could not find

- The decision "#921, vault with history" that the issue brief names: not in `docs/`, `.claude/`, `CLAUDE.md`, or the
  comments of #921 (measured: `grep` over those, and `gh api .../issues/921/comments`); #921 is a lethenon issue. Open
  choice 8 says what the code does with history today.
- A specification of the KDBX 4 `LocationChanged` element in the public KeePass help page (the page read on 2026-12-15
  does not mention it); open choice 1 therefore cites the KeePassJava2 `Times` capsule the code uses, not a KeePass
  specification.
- The letter case of the SHA-256 hex string `FileChecksumExtensions.getChecksum` returns (library class, not read).
- Whether an XML written by any release holds a group property other than `default_content` and the eight `keepass.*`
  keys: the 12 compat fixtures are encrypted, and I did not decrypt them; the statement of 4.3 rests on a grep of the
  writers.

Nothing in this document has been run: no test, no build, no 9.0 code exists. The one example was serialized as
section 3 says.
