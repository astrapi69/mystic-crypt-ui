# The 9.0 vault content document: the fields

Status: **decided by the maintainer on 2026-12-15; the model, the reader, the writer, the mapper and the container's reader and writer are built; the application opens a 9.0 vault read-only (#866) and writes none yet** (#865, "9.0 format: the model, the mapper and the container"). This
document specifies the JSON document that sits inside [the 9.0 container](vault-container-9.0.md), field by field, so
that #865 can start once the model is specified. It specifies and builds nothing itself; the status line says what has been built from it. Where [the decision record](decisions/vault-content-format-9.0-2026-11-10.md)
decides, this document follows it and says so; where the record is silent, the maintainer's decisions of 2026-12-15 are in
[Decisions of the maintainer](#decisions-of-the-maintainer), numbered 1 to 22, and the tables and the example follow them.

Evidence rules of this page. **Measured** = read in the code at the named commit, or taken from a command named here.
**Inferred** = concluded from measured facts, and says from what. Every statement about today's code names class and
line on `develop` at commit `6936f6ef5` (2026-12-15); a line number of a library class is not given, since those
sources are not in this repository: their fields were listed with `javap -p` on the jars the build pins
(`gradle/libs.versions.toml`: gen-tree 11.1.2, swing-renderer 3.2, file-worker 21.1).

Revised on 2026-12-15 after an adversarial review of the first draft; each correction names the code that shows it.
Three defects of today's code came out of that review, and this document describes the code as it is on `develop`:
a save with an undefined sign-in variant that writes nothing and clears `dirty` (4.1a), a `leaf` flag whose second
copy an edit never reaches (4.3), and a stale `preciseExpiryTime` that the KDBX export prefers over the date the user
set (4.4). Each is being fixed in the code separately; the 9.0 rules below hold for the fixed code as well.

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

What it does **not** enforce (measured, same files): no limit on the size of the document, the length of a string or
the number of members of an array or object. `StrictJsonReader.parse(String)` (line 113) takes the whole document as one
`String` and builds a tree of it; the only bound is `MAX_NESTING` (line 65). The limits are decision 19, and 2.7 says
where they apply.

## 2. The document's tree

Conventions of the tables: **req.** = the member must be present; "opt." = absent means unset, and the writer omits it.
`UUID` = the text form of decision 10 (lowercase, hyphenated, 36 characters). `time` = the RFC 3339 form above, which must
match the regular expression `^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}\.[0-9]{3}Z$` **and** parse as a real
instant (the next paragraph). `sha256` = 64 lowercase hexadecimal characters (decision 10). A **known member never holds JSON `null`** (decision 9); `null` is
admitted only inside an `extensions` object, which is arbitrary JSON. Names are camelCase; the time names are those of
decision 1.

**What a `time` is (inferred from RFC 3339 section 5.6 and the `java.time` types; measured for the write side only in
that `markAsModified` reads `OffsetDateTime.now()`, `EntryIdentitySupport.java:176-183`, which carries nanoseconds).** The
expression alone accepts month 13 and hour 99, so a reader also refuses a value that is not a calendar date and clock
time: month 01 to 12, a day that exists in that month (Gregorian leap years), hour 00 to 23, minute 00 to 59, second 00 to
59, year 0001 to 9999. Second 60 is refused: RFC 3339 allows it for a leap second, and the format has no use for a value
that `java.time.Instant` cannot hold. A writer converts any offset time to UTC first, then cuts it to milliseconds by
**truncation** (`truncatedTo(ChronoUnit.MILLIS)`, toward the earlier instant), never by rounding up, because a rounded-up
modification time could lie after the moment it was taken. The same cut applies to the `Instant` of a KDBX import. A
value that is not expressible (year outside 0001 to 9999) is never clamped silently: the mapper refuses it with a
message naming the member (2.6, decision 21). An unset time stays unset; only the required members get a value, by
the rule of 2.6. Two values are equal when their texts are equal, since the form has one spelling per instant.

### 2.1 Root object

| Member | JSON type | req. | Range or format | Implements |
|---|---|---|---|---|
| `vaultId` | string | req. | UUID, random, never changes for the life of a vault | record 1, 6, 8 |
| `lastModificationTime` | string | req. | time; changes when a root setting or the root `extensions` change | record 8 (last bullet) |
| `groups` | array of Group | req. | at least one; exactly one without `parentId` (decision 2); order among siblings is array order (decision 3); what the mapper does with a legacy tree that has none, several or a broken one: 2.6 | record 3 |
| `entries` | array of Entry | req. | may be empty; order within a group is array order | record 3 |
| `attachments` | array of Attachment | req. | may be empty; the index of the blob area, one object per blob | record 1, 9; container |
| `tombstones` | array of Tombstone | req. | may be empty | record 8 |
| `approvedPlugins` | array of ApprovedPlugin | opt. | reserved by the 2026-12-10 decision; shape is decision 16, how far a foreign vault's list is trusted is decision 22; the count is limited (decision 19) | #1093, #865 |
| `extensions` | object | opt. | arbitrary JSON; keys namespaced (decision 14) | record 4 |

### 2.2 Group

| Member | JSON type | req. | Range or format | Implements |
|---|---|---|---|---|
| `id` | string | req. | UUID, unique among groups | record 3, 6 |
| `parentId` | string | opt. | the `id` of another group; absent only on the one root group; the parent chain must reach the root without a cycle | record 3 |
| `name` | string | req. | any text, may be empty | - |
| `leaf` | boolean | req. | the user's "Is leaf" choice: a leaf group has no child group (cross-field rule 5 of 2.5; decision 17) | - |
| `iconIndex` | integer | opt. | 0 to 68 (`KeePassIcons.HIGHEST_INDEX`, `KeePassIcons.java:54`); the table only ever grows by appending (`KeePassIcons.java` comment on `FILE_NAMES`) | decision 5 |
| `lastModificationTime` | string | req. | time | record 3, 8 |
| `lastMoveTime` | string | req. | time; equals the creation or migration time until the group gets another parent; another place among its siblings is no move | record 3, 8 |
| `creationTime` | string | opt. | time; KDBX import only today | decision 12 |
| `lastAccessTime` | string | opt. | time; KDBX import only today | decision 12 |
| `expires` | boolean | opt. | KDBX import only today | decision 12 |
| `expiryTime` | string | opt. | time | decision 12 |
| `recycleBin` | boolean | opt. | KDBX import only today | decision 12 |
| `keepassUuid` | string | opt. | UUID of the KeePass group, kept for the export; **not** an identity and not unique (record 6) | decision 12 |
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
| `iconIndex` | integer | opt. | 0 to 68; carries the KeePass index and the application's own choice (decision 5) | #1010, #1346 |
| `expires` | boolean | opt. | absent = false | decision 4 |
| `expiryTime` | string | opt. | time; present only with `expires` true (cross-field rule 6 of 2.5) | decision 4 |
| `creationTime` | string | opt. | time | - |
| `lastAccessTime` | string | opt. | time | - |
| `lastModificationTime` | string | req. | time; the value a migration gives an entry that has none is 2.6's rule | record 3, 8 |
| `lastMoveTime` | string | req. | time; equals the creation or migration time until the entry is put into another group; another place in the list of its group is no move | record 3, 8 |
| `customFields` | array of CustomField | opt. | omitted when empty; order and duplicate names are kept (decision 6) | - |
| `attachmentIds` | array of string | opt. | each the `id` of an element of the root `attachments`, and each attachment is named exactly once in the whole document (cross-field rule 2 of 2.5); order kept | record 9 |
| `history` | array of Version | opt. | omitted when empty; oldest first (decision 8) | record 8 |
| `extensions` | object | opt. | arbitrary JSON | record 4 |

### 2.4 CustomField, Version, Attachment, Tombstone, ApprovedPlugin

| Object | Member | JSON type | req. | Range or format |
|---|---|---|---|---|
| CustomField | `name` | string | req. | any text; duplicates allowed (decision 6) |
| | `value` | string | req. | any text, may be empty |
| | `protected` | boolean | req. | the user marked the value as protected; a display and export flag, not encryption (the vault is encrypted as a whole) |
| Version | all members of Entry except `id`, `groupId`, `lastMoveTime`, `history` | | | `lastModificationTime` is req. in a version; every other member as in Entry (decision 8) |
| Attachment | `id` | string | req. | UUID |
| | `name` | string | req. | file name as shown, any text; it is a name, not a path, and a consumer sanitizes it (2.8) |
| | `length` | integer | req. | 0 to 2^53 - 1; agrees with the blob's length prefix (container verdict `INDEX_MISMATCH`) |
| | `offset` | integer | req. | offset of the blob's length prefix in the blob area ([container](vault-container-9.0.md), "What the fields mean") |
| | `sha256` | string | req. | sha256 of the blob's bytes; a reader that finds another value refuses the vault |
| | `contentType` | string | opt. | a media type; never written for a migrated attachment (record 9) |
| | `extensions` | object | opt. | arbitrary JSON |
| Tombstone | `objectType` | string | req. | `"entry"` or `"group"`; any other value is refused when the container's minor is the reader's or older, and kept and ignored when it is newer (record 5; cross-field rule 8 of 2.5) |
| | `objectId` | string | req. | UUID of the deleted object |
| | `deletionTime` | string | req. | time |
| | `extensions` | object | opt. | arbitrary JSON |
| ApprovedPlugin | `pluginId`, `version` | string | req. | non-empty text; the pair is unique within the list (cross-field rule 9 of 2.5); the three values are those the allow-list of #1093 section 2.7 names (decision 16) |
| | `zipSha256` | string | req. | the `sha256` form (64 lowercase hexadecimal characters), so that two spellings of one hash never compare differently |

### 2.5 Cross-field rules a reader enforces

Each is a refusal with a message naming the member and its path, as the JSON layer does. The list is inferred from the
record and from the review of 2026-12-15; where a row of 2.1 to 2.4 already states a form, that is not repeated.

1. Every `groupId` and `parentId` names a group; there is exactly one root group (no `parentId`) and no cycle.
2. Every `attachmentIds` element, of an entry or of a history version, names an element of `attachments`, and **every
   element of `attachments` is named exactly once in the whole document**. A deleted attachment's bytes therefore cannot
   stay in the blob area and keep a deleted secret; a blob shared by two references is refused (decision 7).
3. `offset` and `length` agree with the blob area; `sha256` matches the bytes (`INDEX_MISMATCH` and the checksum refusal).
4. Ids are unique per object type; a tombstone's `objectId` is not the id of a live object of that type (a deleted object
   that came back is a live object, not a tombstone); a tombstone `objectId` is unique per `objectType`.
5. A group with `leaf` true is the `parentId` of no group.
6. An entry or a history version has `expiryTime` only when `expires` is true. A group is exempt: KeePass keeps the date of
   a group while its flag is off (`KeePassTreeConverter.java:308-312` stores both unconditionally).
7. A time that is not valid by the definition of `time` in the conventions above is refused. **Not a rule**, though proposed in the review: that
   `lastMoveTime` or a version's time must not be earlier than `creationTime`. KDBX files written by KeePass can break it
   (inferred: KeePass does not enforce it), the merge takes times as they are (record 8, clock skew), and a rule here would
   refuse a vault a user can import today.
8. `objectType` of a tombstone: an unknown value is invalid for a reader whose minor is at least the container's, and kept
   and ignored for a container with a newer minor, which opens read-only anyway (record 5).
9. Each (`pluginId`, `version`) of `approvedPlugins` appears once.
10. The limits of 2.7.

### 2.6 What the mapper does with today's model that the rules above refuse

The mapper (today's model to the 9.0 document) is the only code that meets a legacy tree, so the rules are here, one
place. "Repair" = the mapper corrects it and the migration report counts it; "refuse" = nothing is written, the user keeps
the old file and the message names the object; the split is decision 21, which this table follows. Measured sources are named; the rest is inferred.

| Input in today's model | Mapper | Source |
|---|---|---|
| `rootTreeAsMap` null or empty | repair: one root group named `root`, as `ApplicationPanel` builds it at open | `ApplicationPanel.java:70-87`: a loaded model can have no group |
| several nodes without a parent, a node whose parent or child id names no node, a cycle | refuse | inferred: no application path builds them, and any choice invents a tree |
| `dataOfNodes` null or empty | nothing to map | #757 says the application never fills it (inferred: no current vault has it) |
| `dataOfNodes` not empty (a map node id -> entry list, `ApplicationModelBean.java:67`) | repair: each list is appended to the entries of the group whose node id is the key, counted in the report; refuse when a key names no node | `EntryIdentitySupport.java:185-200` and `KeePassEntryMerge.java:103-107` still read it; `VaultFormatIsUnchangedTest` holds a vault "captured from that build's output" (the build before #294) whose entries live only there, so the application did write such a vault once |
| a node's `leaf` true while it has child nodes | repair: `leaf` false (the node's copy wins, 4.3) | `SecretKeyTreeWithContentPanel.java:1035-1060` |
| an element's `leaf` differing from its node's | the node's copy | same |
| a group property key other than the ten of 4.3 | refuse (its value is a typed Java object with no JSON form: `KeePassTreeConverter.java:166-183` puts a `UUID`, an `Integer` and a `Boolean` there) | none written on this commit (4.3) |
| entry `icon` not a shipped path, or `keePassIconIndex` / group icon index outside 0 to 68 | repair: no icon, counted in the report | `EntryIcons.java:128-134` accepts only shipped paths today, but an older vault can hold any string and `KeePassIcons.indexOfPath` gives null; `KeePassEntryConverter.java:94` stores the KDBX index unchecked |
| `dateTimesOfModification` not empty | refuse | 4.4 |
| a time outside year 0001 to 9999 | refuse | the conventions of section 2 |
| duplicate custom field names, duplicate attachment names in one entry | kept as they are (decision 6) | `PropertiesPanel.java:132-142` and `AttachmentPanel.java:165-173` add without a check |
| an entry id used twice | the first keeps it, the others get new UUIDs | record 6 |

Times a migration has to give (the required members): an entry's `lastModificationTime` is today's value; where it is
unset, the newest `lastModificationTime` of its history versions, else its `creationTime`, else the migration time. A group's
is `keepass.lastModificationTime` where present, else the migration time. `lastMoveTime` is the object's `creationTime`
where there is one, else the migration time. All "migration time" values of one run are one clock reading, truncated
(conventions of section 2). `lastAccessTime` is **not** used as a modification time: reading is not a change. Record 6 says "the migration time
unless a better value exists (an entry's history, or the KDBX times where present)"; this is that sentence made exact.
Consequence of the format: `EntryIdentitySupport.markAsModified` says an unset time must stay unset because
a filled one "would invent a fact that is read later as measured" (#273); the format requires the two members, so a
migrated entry that never had a time shows the migration time. Two independent migrations of one legacy vault are distinct
vaults (record 6, record 8) and mint different ids and times; nothing in this document makes them mergeable.

### 2.7 Limits

The JSON layer has none (section 1); a vault file whose key an attacker holds, such as a shared or imported one, could make
the reader allocate without bound before any rule above runs. The record says only that attachments are held in memory with
a size limit "whose number is set at implementation time" (record 1). Decision 19 holds the starting values, which are fixed only after a measurement. The **order of
checks** is fixed here: first the container's check that the JSON lies inside it (`JSON_PAST_THE_END`), then the
limit on the JSON byte count **before** anything of the JSON is decoded, in any form: it therefore stands before the
container's byte order mark and UTF-8 checks, since the UTF-8 check decodes, and before the walk of the blob area
(`TRUNCATED_ATTACHMENT`), whose rows follow in the order of [the container table](vault-container-9.0.md); then the limits on string length and member counts **while**
the tree is built (a limit is checked when a member is read, not after the document is complete), then the structural rules
of 2.5. A refusal names the limit and the value. A `length` above the attachment limit is refused from the index, before a
single blob byte is read.

### 2.8 Names are text, not paths

An attachment's `name` (and a custom field's `name`) may hold any text, including `/`, `\`, `..` and control characters:
refusing them at read would lock a user out of a vault that a KDBX import or a Linux file name legitimately produced (the
review's proposal to refuse them at read is not taken, for that reason). The rule is on the consumer: a name that becomes
a file name (`AttachmentPanel.proposedTargetFor`, `AttachmentPanel.java:196-199`, builds `new File(name)` as the default
target of "Save to") is cut to its last path segment after `/` and `\`, control characters and bidirectional override
characters are replaced, and an empty result becomes `attachment` (what the method already returns for an empty name).
Measured: the target is the user's choice in a file chooser; the risk is a hostile name that reaches the dialog.

## 3. One canonical example

Small on purpose: a root group, a child group, a nested group, two entries (one with a protected field, an
attachment, a history version and an `extensions` object), one tombstone, one allow-list item, `extensions` on the
root and on a group. The ids and the password are made up. The text below is the document as the writer would
emit it: one line, no whitespace, keys in RFC 8785 order (UTF-16 code unit order, so `lastMoveTime` comes after
`lastModificationTime` because `d` < `v`), strings escaped as RFC 8785 section 3.2.2.2 says (`\n`, `\"`, `\t`).

**This example was not produced by the 9.0 writer or by any code of this repository; it was written before that code existed.** It was
composed as a data structure outside the repository and serialized with Python's `json.dumps(sort_keys=True,
separators=(",",":"), ensure_ascii=False)`, whose key order (code point) and escapes agree with RFC 8785 for this
all-ASCII content; the attachment's `sha256` is that of the five bytes `hello`. Measured on 2026-12-15: 2669 bytes
of UTF-8; SHA-256 of the whole document `04e3423c7aa183cd08f8e1ca95054b5913feed99adeb61fa5570affd153c040f`. The
tests that read this text, write it back and compare byte for byte are `VaultContentRoundTripTest` (the content layer
alone) and `ContainerRoundTripTest.canonicalExample_insideAContainer_roundTrips` (inside a container); if `CanonicalJsonWriter` and this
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

**What this example does not cover, and what a test must add.** All of its text is ASCII, so ordering keys by code point
(what the Python above did) and by UTF-16 code unit (what RFC 8785 section 3.2.3 says) give the same bytes here, and the
sentence "if `CanonicalJsonWriter` and this text disagree, one is wrong" cannot catch a writer that sorts by code point
or escapes a control character wrongly. The review asked for a second example with the expected bytes computed by an
RFC 8785 implementation. **None was available to compute it on the machine of this revision** (no RFC 8785
implementation is installed there, and a package was not fetched unreviewed), so no such bytes are given here rather than
bytes from `json.dumps`, which is not RFC 8785 for these cases. The test that closes the gap must add, to an
`extensions` object, and take its expected bytes from an independent RFC 8785 implementation or from the vectors in
RFC 8785 itself: the keys `""`, `"a"`, U+FF21 and U+1F600 (a non-BMP key, which UTF-16 order puts *before* U+FF21 while
code point order puts it after; inferred from RFC 8785 section 3.2.3); a string with `\b`, `\f`, U+001F (written
`\u001f`, lowercase hex), DEL (written raw), U+2028 (written raw), `"` and `\`; a negative integer; the integer `0`
read from `-0`; and a lone surrogate, which must be refused.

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
| `masterPwFileModelBean` | 61 | nothing as a whole; its persisted fields are rows 4.1a | dropped | the sign-in model is machine state, see 4.1a and decision 11 |
| `rootTreeAsMap` | 62 | `groups` and `entries` | mapped | the tree becomes flat groups and entries (record 3) |
| `dataOfNodes` | 67 | the entries of the group whose node id is the key | dropped | vestigial: #757 says the application never fills it, but a build before #294 did and `VaultFormatIsUnchangedTest` pins such a vault, so a non-empty map is carried into the groups by 2.6 and the field itself is not in 9.0 |
| `showSplash` | 68 | - | dropped | no code sets it (grep `showSplash` over `src/main`: only the getter at `MysticCryptApplicationFrame.java:261`), so it is always false |
| `signedIn` | 69 | - | dropped | runtime state, set at sign-in and lock (`MasterPwWithApplicationFilePanel.java:882`, `LockWorkspaceAction.java:109`) |
| `dirty` | 71 | - | dropped | runtime state, "the application model changed" |
| `lastId` | 83 | - | dropped | seed of the `Long` node-id generator (`MysticCryptApplicationFrame.java:187`); groups are identified by UUID |
| `formatVersion` | 93 | container header major.minor | mapped | an XML attribute today (`VaultXmlCodec.java:291`), the header's version fields in 9.0 |

### 4.1a `MasterPwFileModelBean`, its persisted fields (`MasterPwFileModelBean.java`)

The reader takes this bean out of the file and overwrites only `applicationFileInfo`, `selectedApplicationFilePath` and
`masterPw` from the credentials of the open call (`ApplicationXmlFileReader.openedFrom`, 125-150); **the two flags and the
key-file members are not copied, they stay as the file said** (measured). So today the file does record the variant: the
writer reads `withKeyFile` and `withMasterPw` of the model to choose the file shape (`SignInType.toSignInType`, and
`ApplicationXmlFileStoreWorker.storeApplicationFile`, 63-87), and `signInDataOf` (161-169) throws
`VaultContentUnreadableException.withoutItsSignInData()` for a model that holds no sign-in bean. With neither flag set the
variant is `UNDEFINED`, `storeApplicationFile` has no branch for it, writes nothing and then clears `dirty`
(`ApplicationXmlFileStoreWorker.java:63-87`): a save that silently saves nothing. Today no model reaches it, since the file's
own flags are set; a model built by the 9.0 mapper would, which is why decision 11 states what the mapper must do. That
writer defect is being fixed separately (the writer is to fail closed on `UNDEFINED`).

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
| `withKeyFile` | 215 | - | dropped | today decides the file shape at save; in 9.0 the mapper sets it from the open call; **decision 11** |
| `newApplicationFile` | 218 | - | dropped | "a new file will be created": dialog state |
| `withMasterPw` | 221 | - | dropped | as `withKeyFile`; the model of a 9.0 vault is given both flags and the key-file info by the open path, never the defaults; **decision 11** |

### 4.2 The tree: `TreeIdNode` (gen-tree 11.1.2, fields by `javap -p`)

| Field | Goes to | Status | Reason |
|---|---|---|---|
| `id` (Long) | group `id` (a new random UUID, record 6) | mapped | the `Long` is a per-vault counter; the mapper keeps a `Long` per group only in memory |
| `parentId` | group `parentId` | mapped | `Long` -> UUID of the parent |
| `childrenIds` | array order of `groups` | mapped | a `LinkedHashSet` whose order the user changes (`SecretKeyTreeWithContentPanel.java:743`); decision 3 |
| `displayValue` | - | dropped | a copy of the group's name (set from the name at `SecretKeyTreeWithContentPanel.java:1002`, `NodeDuplication.java:101`) |
| `value` | the `GenericTreeElement` rows of 4.3 | mapped | |
| `leaf` | group `leaf` | mapped | decision 17 |

### 4.3 `GenericTreeElement` (swing-renderer 3.2, fields by `javap -p`)

| Field or property key | Source of the value | Goes to | Status | Reason |
|---|---|---|---|---|
| `name` | `NodePanel`; `KeePassTreeConverter.java:165` | group `name` | mapped | |
| `leaf` | `SecretKeyTreeWithContentPanel.java:996`; `KeePassTreeConverter.java:127` | group `leaf`, **the node's copy wins** | mapped | a second copy of `TreeIdNode.leaf` that can differ from the node's: the edit-node handler sets the node's copy unconditionally and never changes the element's (`SecretKeyTreeWithContentPanel.java:1035-1060`: the guarded `setLeaf(!leaf)` runs only when the element's value already equals `!leaf`), so a group with children can be marked leaf and the copies then disagree (a defect of today's code, being fixed separately). The node's copy drives the UI (`allowsChildren`, `:422`); the mapper takes it and clears it for a group that has child groups (2.6); one member in 9.0 |
| `withText` | `ApplicationPanel.java:75, 80`; `KeePassTreeConverter.java:179` | - | dropped | a renderer flag ("keeps its name while it carries an icon", #206); derived at load |
| `iconPath` | `ApplicationPanel.java:75, 80` (silk icons for the two default groups); `KeePassTreeConverter.java:178` | derived from `iconIndex` | dropped | decision 5: only the KeePass set is a stored choice |
| `selectedIconPath` | no writer found in `src/main` (grep `selectedIconPath`/`setSelectedIconPath`: only the copy in `NodeDuplication.java:78`) | - | dropped | always null |
| property `default_content` | entries of the node | `entries[*].groupId` | mapped | the list's order becomes the order in `entries` |
| property `keepass.uuid` | `KeePassTreeConverter.java:167` | group `keepassUuid` | mapped | decision 12 |
| property `keepass.iconIndex` | `KeePassTreeConverter.java:168-171` | group `iconIndex` | mapped | |
| property `keepass.recycleBin` | `KeePassTreeConverter.java:182` | group `recycleBin` | mapped | |
| property `keepass.creationTime` | `:361` via `keepTheTimes` 304-313 (ISO text of an `Instant`) | group `creationTime` | mapped | text -> RFC 3339 millis, UTC |
| property `keepass.lastModificationTime` | `:308-309` | group `lastModificationTime` | mapped | absent -> migration time (record 6) |
| property `keepass.lastAccessTime` | `:310` | group `lastAccessTime` | mapped | |
| property `keepass.expiryTime` | `:311` | group `expiryTime` | mapped | |
| property `keepass.expires` | `:312` | group `expires` | mapped | |
| property `vault.groupId` | `VaultSidecar.GROUP_ID_PROPERTY`, set when a 9.0 document is read and before a vault's first 9.0 save; no release writes it yet | group `id` | mapped | by it the open vault finds a group again in what it keeps beside the model (record 8); "Duplicate node" leaves it behind, since the copy is another group |
| any other property key | none written on this commit (grep `getProperties().put` over `src/main` and the plugins: `KeePassTreeConverter`, and the copy in `NodeDuplication.java:84`) | nothing: the migration refuses (2.6) | dropped | the value of a property is a typed Java object (a `UUID`, an `Integer`, a `Boolean`, text: `KeePassTreeConverter.java:166-183`) with no JSON form in this schema, so a key met here cannot be carried without inventing one; no key is expected, and decision 21 covers the refusal. |

### 4.4 `MysticCryptEntryModelBean` (`MysticCryptEntryModelBean.java`)

| Field | Line | Goes to | Status | Reason |
|---|---|---|---|---|
| `id` | 56 | `id` | mapped | reused only where unique in the vault, else a new UUID (record 6) |
| `title` | 73 | `title` | mapped | `char[]` -> string; null -> absent; how the reader keeps it wipeable: decision 18 |
| `userName` | 75 | `userName` | mapped | null or empty -> absent (`KeePassEntryConverter.unlessUnset`, 193-196) |
| `password` | 78 | `password` | mapped | |
| `repeat` | 81 | - | dropped | the dialog's repeat of the password; a second copy of a secret that is persisted today (not `transient`; wiped at close, `VaultCloseSupport.java:185`) |
| `url` | 83 | `url` | mapped | |
| `notes` | 85 | `notes` | mapped | |
| `expirable` | 86 | `expires` | mapped | decision 4 |
| `expires` (LocalDate) | 87 | `expiryTime` | mapped | midnight UTC, as the KDBX export already does (`KeePassEntryConverter.expiryTimeOf`, 262-273) |
| `icon` | 88 | `iconIndex` | mapped | classpath path -> index through `KeePassIcons.indexOfPath` (`KeePassIcons.java`); a path that is not shipped gives null and the icon is absent, counted in the migration report (2.6); decision 5 |
| `preciseExpiryTime` | 95 | `expiryTime` | mapped | wins over `expires` only when its UTC date equals `expires`; when they differ `expires` wins, as midnight UTC (decision 4). Today's export lets the precise value win always (`expiryTimeOf`, 262-273), the edit copy carries it unchanged (`EntryEditing.java:97-99`) and the date picker writes `expires` only (`SecretKeyTreeWithContentPanel.java:1436-1440`; `MysticCryptEntryPanel.java:213` shows the precise value as text only), so after a KDBX import a date the user sets is ignored by the export: a defect of today's code, being fixed separately. The offset is dropped, since the time is UTC (record 1) |
| `creationTime` | 98 | `creationTime` | mapped | no setter outside the import and the edit copy found (grep `setCreationTime` over `src/main`), so null for entries made here |
| `lastAccessTime` | 101 | `lastAccessTime` | mapped | |
| `lastModificationTime` | 104 | `lastModificationTime` | mapped | stamped at edit (`EntryIdentitySupport.markAsModified`, 176-183, called at `SecretKeyTreeWithContentPanel.java:1598` and `MarkedEntryAccess.java:105`); null -> migration time (record 6) |
| `keePassIconIndex` | 110 | `iconIndex` | mapped | decision 5 |
| `showPassword` | 113 | - | dropped | UI state ("displayed in plain text"); **decision 15** |
| `resources` | 123 | `attachmentIds` and root `attachments` | mapped | see 4.4a |
| `properties` | 133 | `customFields` | mapped | see 4.4b |
| `dateTimesOfModification` | 137 | - | dropped | empty in the one vault the tests pin (`VaultFormatIsUnchangedTest.java:101`, a fixture built from a model, so not a measurement of an application-written vault); the only writer is the copy at `EntryEditing.java:107`; its type `KeySetPair` is not in `VAULT_TYPES` (`VaultXmlCodec.java:120-124`), so a vault holding one would not read today (inferred from that list; wrong, since `VaultContentMapperCompatVaultsTest` opens the fixtures of 8 and later, which hold one). A non-empty value makes the migration refuse (2.6) rather than drop it. The fixtures of 8 and later do hold two values under a key there, and that is the fixture writer: `scripts/fixtures/WriteWithAnOldRelease.java:374-381` fills the field on purpose (`sed -n 374,381p`; the lines come from d807a4551, `git log -S dateTimesOfModification -- scripts/fixtures/WriteWithAnOldRelease.java`), and no release code writes it besides the empty default and the copy at `EntryEditing.java:107` (`git grep -n dateTimesOfModification <tag> -- src/main` over all 26 RELEASE-* tags, measured 2026-12-16), so the refusal stands and decision 21 does not change |
| `history` | 151 | `history` | mapped | filled by import, merge and export today and "never shown" (field Javadoc); each version -> a Version |
| `protectedPropertyKeys` | 161 | `customFields[*].protected` | mapped | a set of names becomes a flag per field |

### 4.4a `FileContentInfo` (file-worker 21.1), the attachments of `resources`

| Field | Goes to | Status | Reason |
|---|---|---|---|
| `name` | `attachments[*].name` | mapped | |
| `content` | the blob in the blob area | mapped | `length` and `offset` are computed by the writer |
| `checksum` | `attachments[*].sha256` | mapped | **the value is not copied**: `sha256` is computed from `content` at migration. The field is an **MD5** hex for a file attached in the application (`AttachmentPanel.onAdd`, 165-173, calls `FileContentInfo.toFileContentInfo(File)`, whose lambda calls `FileChecksumExtensions.getChecksum(file, ChecksumAlgorithm.MD5)`, read in file-worker 21.1 with `javap -p -c`) and unset for a KDBX import (`KeePassEntryConverter.java:115-118`). `AttachmentPanel.sha256Of` (295-301) is used only to show the hash of a file written by "Save to" (`:232`) |
| `path` | - | dropped | the path of the source file on the attaching machine, shown in the table (`AttachmentTableModel.java:77`); **decision 15** |
| `directory` | - | dropped | no directory is ever attached (`FileInfo.directory`, file-worker 21.1) |

### 4.4b `KeyValuePair<String,String>` (silly-bean; type admitted at `VaultXmlCodec.java:122`), the elements of `properties`

| Field | Goes to | Status | Reason |
|---|---|---|---|
| `key` | `customFields[*].name` | mapped | |
| `value` | `customFields[*].value` | mapped | |

The format part of #775 is solved here: no silly-bean type is in the 9.0 document (record 3).

### 4.5 Not persisted today, so not mapped (`transient`)

`ApplicationModelBean.identifiersAwaitASave` (82) and `containerVersion` (added with #866: the version of the container
the vault was read from); `MasterPwFileModelBean.privateKeyInfo` (95), `masterPw` (124), `repeatPw`
(129), `lockVerifier` (187), `keyFileLockVerifier` (197), `choicesByDatabase` (206). They stay out of 9.0 for the reason
the field comments give: a vault does not carry the credentials that open it.

### 4.6 Counts, from the tables above

Measured on 2026-12-15 over the rows of 4.1 to 4.4b whose status cell is `mapped` or `dropped` (`awk` over this
file): **68 rows, 41 mapped, 27 dropped**. By table: 4.1 has 8 rows, 4.1a 11, 4.2 6, 4.3 15, 4.4 21, 4.4a 5, 4.4b 2.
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
| history | `history` (`:120`, `historyOf` 198-211); each version takes the id the file gave it (`:81`, applied per version) | `:168-178`; each version is written with `setUuid` of its entry's id (`:176-181`) |
| group UUID, icon, recycle-bin flag, four times (creation, modification, access, expiry) and the expires flag | `keepassUuid`, `iconIndex`, `recycleBin`, `creationTime`, `lastModificationTime`, `lastAccessTime`, `expiryTime` and `expires` (`KeePassTreeConverter.java:166-183, 304-313`) | `fillGroup` 258-295, `giveBackTheTimes` 319-353 |

Not read by the import code at this commit (measured by reading `KeePassEntryConverter` and `KeePassTreeConverter`
in full, and by `grep -rn "DeletedObject\|LocationChanged" src/main`, which finds nothing, 2026-12-15): entry tags,
colours, auto-type data, override URL, custom icons, usage count, the last-move time (`LocationChanged`), the database's
`DeletedObjects`, group notes and search flags, and the database's own metadata. The KeePassJava2 3.1.0 sources in the
Gradle cache show what the library offers: `Times` has `LocationChanged` (`Times.java:57-60`, accessors 110-116) and
`UsageCount` (54), `KeePassFile` has `HistoryMaxItems` and `HistoryMaxSize` (`KeePassFile.java:203-207`) and the root's
`DeletedObjects` (`KeePassFile.java:68`) as `protected Object deletedObject`, with no typed access (inferred from the
declaration; the KeePass help page does not mention `LocationChanged`, the library source does). 9.0 adds the
entry's and the group's `lastMoveTime` and the tombstones (record 8); what the KDBX side does with them is decision 20.
The other values are listed here as not carried today, and not proposed for 9.0.

**Rule for the exporter, whatever decision 20 says (inferred from the code above and the KeePass convention that a
history item is a copy of its entry).** A history version has no `id` in the document (decision 8), and
`KeePassEntryConverter.toJacksonEntry` gives a version without an id a random one through `database.newEntry()`. The 9.0
exporter therefore sets each version's UUID from its entry's `id`, which is what today's import-then-export does by keeping
the id the file gave (`:81`, `:176-181`); otherwise the inverse #377 established would end with a random UUID per version.
A KDBX fixture with a history must pin it. The exporter also never lets two properties of one name collapse: see open
choice 6.

### 4.8 Plugin data and the lethenon data (measured)

Plugins keep their data in an entry, found by a **marker custom property in the plugin's own namespace**
(`plugin-vault-access-2026-10-31.md`, decision 1 and 2; `MarkedEntryAccess.isMarked`, line 119-122, reads
`VaultEntryProperties.valuesOf(entry).containsKey(marker)`). The lethenon plugin writes `lethenon.wallet`
(`WalletVault.java:53`), `lethenon.network` (`WalletEntry.java:39`), `lethenon.address` (`:44`),
`lethenon.account.ml-dsa-65` (`:50`), `lethenon.backupVerified` (`BackupReminder.java:39`), while a transfer waits
`lethenon.waiting` (`WalletEntry.WAITING`, added after this measurement with #921) and, only when the user chooses, the
protected `lethenon.mnemonic` (`WalletInVault.java:37`, line 59), plus the attachment `wallet.lethwf`
(`WalletVault.java:59`). All of them are today's `properties` and `resources`, so they map as 4.4a and 4.4b; decision
13 is whether they stay there. No plugin stores data at vault level today (the plugin interface reaches entries only:
`VaultState.entryLists()` and `rootEntries()`, `ModelVaultState.java:100-129`).

### 4.9 Vault-level settings stored in the vault (measured)

None survive the mapping above, except the allow-list that is new. The only vault-level values in today's file are
the dropped rows of 4.1 and 4.1a (`showSplash`, `signedIn`, `dirty`, `lastId`, the sign-in model). Plugin settings live
in the configuration directory (`PluginSettingsStore.java`), not in the vault.

## Decisions of the maintainer

All 22 items below were decided by the maintainer on 2026-12-15, each as the option this document had recommended (the
decisions are recorded in the discussion of #865). Each item states the rule of the format, a short reason and its source,
and names what was considered and not taken. A source that is a rule of this repository or a record is named by file; an
RFC by number and section; a statement of what the code does by class and line. The tables and the example follow these
rules.

**1. Member names, in particular the time members.** Rule: `creationTime`, `lastModificationTime`, `lastAccessTime`,
`expiryTime`, `expires`, and for the new members `lastMoveTime` and `deletionTime`. Reason: the entry bean and the KeePass
library's `Times` use the same words, and the record's phrases are "modification time", "last-move time" and "deletion
time". Source: `MysticCryptEntryModelBean.java:98-104`, `KeePassEntryConverter.java:238-260`, KeePassJava2 3.1.0
`Times.java:57-60` (`LocationChanged`, the counterpart of `lastMoveTime`), record sections 1 and 8. Considered and not taken:
a suffix style (`createdAt`, `modifiedAt`).

**2. The root group.** Rule: one real root group; exactly one group has no `parentId`, every entry has a `groupId`. A legacy
model with no group at all (`rootTreeAsMap` null or empty) gets one generated root group; several roots or a broken tree are
refused (2.6, decision 21). Reason: it is today's shape, so migration is the identity on the tree, and no member has a second
meaning when absent. Source: `ApplicationPanel.java:70-87`. Considered and not taken: an implicit root.

**3. Order of siblings.** Rule: the order of the elements in the `groups` and `entries` arrays. Reason: canonical JSON keeps
array order (RFC 8785 sorts object members only, section 3.2.3), KDBX has no position field either, and a `position` would
have to be renumbered by every move. A merge defines an order for objects it adds; that is the merge's rule (record 8, #855).
Considered and not taken: an integer `position` per object.

**4. Expiry of an entry.** Rule: `expires` (boolean) and `expiryTime` (one time); a date picked in the application is
stored as midnight UTC and read back as the UTC date. When `expires` and the UTC date of `preciseExpiryTime` name different
days, **`expires` wins** (midnight UTC); the precise value, with its time of day, is kept only when the two dates agree.
`expiryTime` is present only with `expires` true (2.5, rule 6). Reason: the edit copy carries `preciseExpiryTime` unchanged
(`EntryEditing.java:97-99`), the date picker writes only `expires` (`SecretKeyTreeWithContentPanel.java:1436-1440`) and the
entry panel shows the precise value as text only (`MysticCryptEntryPanel.java:213`), so after a KDBX import a date the user
sets would otherwise stay ignored; today's export lets the precise value win (`KeePassEntryConverter.expiryTimeOf`, 262-273),
a defect being fixed separately. The first test of the mapper imports an entry expiring 2027-01-01T10:00, sets `expires` to
2027-02-01 and expects `expiryTime` 2027-02-01T00:00:00.000Z. Known cost: a user west of UTC sees the UTC date after a round
trip through another zone, as in today's export. Source: RFC 3339 section 5.6. Considered and not taken: a date-only member
`expiryDate`; the precise value always winning.

**5. The icon of an entry and of a group.** Rule: one member `iconIndex` (integer 0 to 68) on entries and groups; a path is
derived at load and never stored. If an entry carries both an index and a path that disagree, the index wins. A path that is
not shipped, or an index outside 0 to 68, becomes an absent icon and is counted in the migration report, never a refusal of
the vault and never an unchecked write. The groups' silk defaults are not a stored choice: the UI shows its default for a
group with no index. Reason: a resource path couples the file to the application's jar layout, while an index is stable by
the append-only rule of `KeePassIcons`; the table shows the index first (`EntryIcons.iconOf`, 95-96); an index above 68
would make the writer emit a document its own reader refuses. Source: `KeePassIcons.java:54`, `EntryIcons.java:95-96,
128-140`, `KeePassEntryConverter.java:94`. A group icon from outside the KeePass set needs a new member then, a minor-version
addition (record 5). Considered and not taken: storing the path as well, or the path only. Today's `EntryIcons.choose` sets
the index only when the entry already carries one (`EntryIcons.java:136-140`); the maintainer decided separately that a choice
sets the index for every entry (#1358).

**6. Custom fields and their names.** Rule of the format: an array of objects `{name, value, protected}`; order and
duplicate names are kept, so the 9.0 document maps what a vault holds, duplicates included. Rule of the application, decided
together with this and carried by a separate code change, not by this document: the "New property" dialog refuses an empty
name, one of the five standard names (`Title`, `UserName`, `Password`, `URL`, `Notes`, case sensitive) and a duplicate, and
the KDBX export refuses an entry whose names would collide, with a message naming it; once that change lands, new
collisions can no longer be created through the dialog. Facts: today `setProperty` appends without checking
(`MysticCryptEntryModelBean.java:216-219`) and the dialog adds whatever key the user types (`PropertiesPanel.java:132-142`),
and `AttachmentPanel.onAdd` (165-173) adds a file by its name with no check (read, not run); the export writes custom fields
and attachments by name (`KeePassEntryConverter.java:136-162`), so a field named `Password` overwrites the entry's password
and of two fields of one name only the last survives, silently; the import skips the standard names (98-100). Reason: the
document records what the user has, KDBX is the lossy side, and a refusal naming the field beats a silent overwrite and beats
renaming names plugins find entries by (`MarkedEntryAccess.isMarked`, 119-122). Lookups by name are a scan, as today
(`getProperty`, 211-214). Considered and not taken: an exporter that renames, a format that forbids duplicates, an object
name -> value plus `protectedNames` (it loses the user's order, RFC 8785 section 3.2.3).

**7. Where attachment metadata live, and whether blobs are shared.** Rule: the root `attachments` index carries `id`,
`offset`, `length`, `name`, `sha256`, `contentType`, `extensions`; entries and versions reference it by `attachmentIds`;
**one blob per reference, never shared, and every attachment is named exactly once** (2.5, rule 2), inside the limits of
decision 19. Reason: it is today's behaviour (every `FileContentInfo` owns its bytes; the import copies the bytes per version,
`KeePassEntryConverter.java:112-120`), a reader needs no reference counting, and a blob nobody names is refused, so a
deleted secret cannot stay in the blob area. The cost is real: a 20 MB attachment in an entry with 10 versions occupies
200 MB in memory and in the file (arithmetic), where KDBX 4 keeps one pool of binaries in the inner header (inferred; the
page keepass.info/help/kb/kdbx_4.html, read on 2026-12-15, says attachments sit there as items beside the XML and says
nothing about deduplication; not re-fetched). `attachmentIds` permits sharing, so adopting it later changes rule 2 and the
writer, no member. Considered and not taken: sharing one blob among the versions of an entry.

**8. A history version.** Rule: the members of an entry except `id`, `groupId`, `lastMoveTime` and `history`, with
`lastModificationTime` required, oldest first; a version has no identity of its own. The 9.0 exporter sets each version's
KDBX UUID from its entry's `id` (4.7). Reason: a version is what the entry was, not a second object. In a KDBX file a history
item carries a UUID, and today's import takes each version's id from the file (`KeePassEntryConverter.java:81`, called on each
version) and the export writes it back (`:176-181`); KeePass keeps a history item as a copy of its entry (inferred; a fixture
with a history must pin it), so without this rule the inverse of #377 would end with a random UUID per version. Today's
order is the order the merge builds (`KeePassEntryMerge.merge`, 164-187); it is not sorted. The application creates no
versions when a user edits (no caller of `setHistory` outside `KeePassEntryConverter`, `KeePassEntryMerge`, `EntryEditing`'s
copy and `VaultCloseSupport`), so today's `history` comes from KDBX files; the format carries versions because the model and
the KDBX round trip do (record 8). The length of `history` is limited (decision 19). Considered and not taken: a full entry
object with `id` and `groupId`.

**9. Absent, empty, `null`, and empty collections.** Rule: for text members, absent means unset, `""` is a real empty
string and a known member never holds `null`; root collections are always present, entity-level optional collections are
omitted when empty. Reason: one representation per value keeps "repeated writes produce identical canonical output"
(record 4) a property of the data; no old reader of the XML constrains 9.0. A reader accepts an empty array where the writer
would omit it, so re-writing then differs from the input once, which is allowed since the record asks for equality of
values. Source: `KeePassEntryConverter.unlessUnset`, 193-196; `MysticCryptEntryModelBean.java:171-174`. Considered and not
taken: `null` allowed; collections always present.

**10. Text forms of identifiers and digests.** Rule: a UUID is lowercase, hyphenated, 36 characters, and the reader refuses
any other case; a SHA-256 is 64 lowercase hexadecimal characters; an attachment id is a UUID. The version and variant bits
are not checked, since a KeePass UUID is not necessarily an RFC 9562 version 4 value. Reason: RFC 9562 section 4 allows
hexadecimal letters in any case, so the format must pick one for equal ids to be equal strings; lowercase is what
`java.util.UUID.toString` and `java.util.HexFormat.of()` write and what `sha256sum` prints (inferred). The
`FileContentInfo.checksum` of an attachment added in the application is an MD5 (4.4a), so it is neither copied nor trusted:
`sha256` is computed from the bytes at migration. A document-local counter is not stable across a merge of two copies. The
container's test vectors carry attachment ids of this form (they named `a1` and `a2` before the container's reader and writer were built). Considered and
not taken: any case accepted; Base64; a counter as attachment id.

**11. Sign-in data inside the vault.** Rule: the document stores nothing of the sign-in. The model of a 9.0 vault is built
from the open call, and the mapper **sets** `withMasterPw`, `withKeyFile` and the key-file info from the credentials it was
given, never the defaults. Three obligations belong to the rule: `ApplicationXmlFileReader.openedFrom` and `signInDataOf`
(161-169, which throws `withoutItsSignInData` for a model without a sign-in bean, as every 9.0 model would be) build the
sign-in data from the credentials; the mapper's tests assert both flags after an open with each of the three variants; and
the writer fails closed on `UNDEFINED` (throws, keeps `dirty`), which a separate fix to today's writer already covers.
Reason: today the file does record the variant and the writer uses it (4.1a), but a stored flag can disagree with the
envelope actually used to open the file, and a vault that travels (record 8) should not carry a machine's sign-in choice; a
model built without the flags saves nothing and clears `dirty` (measured, 4.1a). Source:
`ApplicationXmlFileReader.java:125-169`, `ApplicationXmlFileStoreWorker.java:63-87`, `vault-format.md` ("There is more than
one format"). Considered and not taken: an optional `signIn` object in the root.

**12. KeePass group metadata.** Rule: typed optional members on the group, as in 2.2: `keepassUuid`, `recycleBin`,
`creationTime`, `lastAccessTime`, `expires`, `expiryTime`; the fourth time, `lastModificationTime`, is a required member.
Today the import keeps the UUID, the recycle-bin flag, four times (creation, modification, access, expiry) and the expires
flag as typed Java objects in a map (a `UUID`, a `Boolean`, the times as text). Reason: the record says values the host
understands are real fields, never stringly-typed properties (section 3), and the host's KDBX export reads them
(`fillGroup`, 258-295); the name `keepassUuid` says it is not an identity (record 6). Source: `KeePassTreeConverter.java:
166-183, 304-313`. Considered and not taken: the same inside the group's `extensions` (the host would read its own data out
of a bag it promises never to interpret, record 4); keeping only modification and move time (it breaks the import/export
inverse of #377).

**13. Where the lethenon markers live.** Rule: the markers stay custom fields with the `lethenon.` prefix, the attachment
stays an attachment; `extensions` stay available for what a plugin keeps beyond a marker. Reason: plugin access finds an
entry by a marker custom property in the plugin's namespace (`MarkedEntryAccess.isMarked`, 119-122), so moving the markers
would change the plugin mechanism, which `architecture.md` says to ask about; the wallet record relies on the markers
surviving a KDBX round trip as custom strings, which `extensions` do not (`lethenon-wallet-in-vault-2026-10-30.md`, decision
3, `KdbxRoundTripKeepsEveryFieldUiTest`); migration is the identity. The record's sentence reads as this rule: the
`lethenon.` prefix is the namespace. Considered and not taken: moving the markers into the entry's `extensions`.

**14. What a reader keeps of members it does not know.** Rule: a reader keeps every unknown member of every object (in
memory as a `JsonValue` beside the known fields) and writes it back; the model does not interpret it and `equals` includes
it. Key namespacing inside `extensions` (reverse-DNS or plugin id plus a dot) is a convention for plugins, not checked by the
host. Reason: the record names "new optional fields" explicitly, and a newer minor opens read-only (section 5), so a kept
member is for display and for the day the file is opened by its own minor. Considered and not taken: keeping only
`extensions` and allowing a minor to add members only there.

**15. Per-entry display state and the attachment source path.** Rule: `showPassword` and the attachment's source `path` are
not stored. Reason: a per-entry "show the password" that reopens unmasked is a default the user did not choose for the next
session, and the source path is a path of the machine that attached the file (decision 11's reason). Visible changes: an
entry that was shown unmasked reopens masked, and the attachment table loses its path column or shows the name twice. Source:
`MysticCryptEntryModelBean.java:113`, `AttachmentTableModel.java:77`. Considered and not taken: keeping either as an
optional member.

**16. The plugin allow-list member.** Rule: a root array `approvedPlugins` of `{pluginId, version, zipSha256}`; `zipSha256`
has the `sha256` form, (`pluginId`, `version`) is unique (2.5, rule 9), the count is limited (decision 19). Reason: nothing
else is planned for a `plugins` object (no plugin stores vault-level data today, 4.9), and a later need is a
minor-version addition. The member is optional and unspecified in behaviour until the signature check of #1093 is built;
this document fixes the shape, and decision 22 fixes how far the list is trusted. Considered and not taken: a root object
`plugins` with the array under `allowList`.

**17. The `leaf` flag of a group.** Rule: `leaf` stays a required boolean. At migration the node's copy wins and the mapper
clears the flag for a group that has child groups, counted in the migration report (2.6); the 9.0 reader refuses `leaf` true
on a group that is some group's parent (2.5, rule 5). Reason: it is a stored user choice with a visible effect (a node that
may not get children), and dropping it would let an empty folder accept children it was told not to. Today two copies exist,
`TreeIdNode.leaf` and `GenericTreeElement.leaf`, and the edit path never changes the element's
(`SecretKeyTreeWithContentPanel.java:1035-1060`), so a group with children can be marked leaf (a defect being fixed
separately); the mapper repairs because the application can write such a vault today and refusing it would lock the user out,
the reader refuses because a 9.0 file with it was written by something else. Source: `SecretKeyTreeWithContentPanel.java:993,
1035-1060, 1045, 422`, `KeePassTreeConverter.java:127`. Considered and not taken: dropping the flag and treating a group as a
leaf when it has no child group.

**18. How the reader keeps secrets wipeable.** Rule: 9.0 keeps the guarantee of #294 for what has it today, the six
character members of an entry (`password`, `repeat`, `title`, `userName`, `url`, `notes`; `repeat` is dropped, 4.4, so the 9.0 model holds five) and the attachment bytes. A small
tokenizer of the project's own decodes those members from the container's byte array straight into `char[]` (and the
attachment bytes into `byte[]`) and every temporary buffer, including the byte array, is overwritten; the rest of the tree is
read by the Gson `JsonReader`, as decided on 2026-12-10. Facts: today a vault closes by overwriting those members and the
attachment bytes (`VaultCloseSupport.wipe`, 183-200; the custom properties are Strings and are only cleared), and the writer
produces `char[]` (`VaultXmlCodec.toXml`, 138); the read side is mixed, a wipeable `char[]` on the password path
(`ApplicationXmlFileReader.java:449-474`) and one `String` of the whole xml on others (`:750-768`). The slice-1 reader reads
into `String`s throughout: `StrictJsonReader.parseUtf8` decodes the container JSON into a `String` (88-103), and Gson's
`JsonReader.nextString()` returns a `String` (read with `javap` on gson 2.13.1; the build pins 2.15.0, not read), hence the
own tokenizer for these members. Reason: no step back from a shipped, tested promise; changing what the model holds is an
architecture change (`architecture.md`). Cost: a second reader path beside Gson's for five members, tested against the same
vectors. Custom field values and `extensions` stay Strings, as today; extending the guarantee to them is a later change of
its own. State once built (#865, this holds from the merge of the pull request that adds `SecretScanner`): the own tokenizer is a scan pass beside Gson's, not a replacement of it. `SecretScanner` walks the bytes of the document, decodes each string at `$.entries[]` and `$.entries[].history[]` for `title`, `userName`, `password`, `url` and `notes` straight into a `char[]` in two passes (count, then fill, so no buffer is larger than its text), and hands Gson a copy of the bytes in which each of them is an empty string; the reader then takes the `char[]` by path, so `EntryContent` holds `char[]` and the model owns them, with `wipe()`, content-based `equals` and `hashCode`, and a `toString` that names lengths only. The writer encodes the `char[]` into a `Utf8Sink` that overwrites every buffer it leaves behind. The redacted copy is overwritten after the read, the characters on a failed read as well; the caller's input array stays the caller's, who overwrites it. The attachment bytes were already `byte[]` (`AttachmentCollector`, `MappedDocument.wipe`). `repeat` is dropped (4.4) and has no member. Custom field values and `extensions` stay Strings, as decided. Not measured: that no `String` of a secret exists anywhere in the JVM, which a heap dump would show and no test here does.
Source: `VaultCloseSupport.java:183-200`, `VaultXmlCodec.java:40-60`, `lessons-learned.md` ("A guard that works by
accident..."). Considered and not taken: giving the guarantee up for the document's content; extending it now to custom field
values and `extensions`.

**19. Limits.** Rule: the format states ceilings that every writer keeps and every reader may refuse above, and **the values
are fixed only after a measurement on the maintainer's real vaults** (the largest attachment, the entry and group counts, the
longest note). Until then the values below are starting values, **not yet measured and not part of the format**, all inferred:
JSON document 64 MiB (a two-entry example with every member is 2669 bytes, section 3, so about 1.3 KB per entry and some
50,000 entries); one string 16 MiB; groups, entries and tombstones 200,000 each; `history` 100 versions per entry;
`customFields` and `attachmentIds` 1,000 per entry; `approvedPlugins` 256; one attachment 256 MiB and all attachments
together 1 GiB (they are held in memory, record 1); every `length` also below 2^31 - 1, since a Java array cannot hold more
although the member allows 2^53 - 1 (the container page names the same reason). A refusal names the limit and the value; the
order of checks is 2.7. Reason: a format that states its ceilings lets two implementations and the merge agree on what is a
valid vault, and nothing bounds a document today (section 1); the record leaves the attachment number to implementation time
(record 1). Source: `StrictJsonReader.java:65, 113`, `vault-container-9.0.md` ("What a reader refuses"). Considered and not
taken: limits as a reader policy outside the format; only the attachment limit.

**20. KDBX counterparts of the sync members.** Rule: `lastMoveTime` is mapped to and from KDBX `LocationChanged`; the
tombstones are **not** carried to or from KDBX `DeletedObjects`, and the exporter says so in its report; `UsageCount`,
`HistoryMaxItems` and `HistoryMaxSize` stay not carried, as today. Reason: `Times.java:57-60, 110-116` types
`LocationChanged`, so the mapping costs one line each way and keeps the move time a KeePass user set; `KeePassFile.java:68`
declares `DeletedObjects` as `protected Object deletedObject` with no typed access, so mapping it needs a change in the
library, which belongs in the library's repository (`architecture.md`: a gap there is reported, as `mystic-crypt#149` and
`crypt-data#51` were). Cost: a deletion made in KeePass does not become a tombstone, and a deletion made here does not reach
a KeePass file. Source: KeePassJava2 3.1.0 sources; `grep` of `src/main` for both names finds nothing. Considered and not
taken: mapping both; mapping neither.

**21. Malformed or unrepresentable legacy input at migration.** Rule: the mapper repairs what the application's own paths can
produce and refuses the rest (2.6). Repaired and counted in the report: an empty tree, `leaf` with children, an unshipped
icon, a duplicate entry id, a non-empty `dataOfNodes` of an older build. Refused: several roots, an orphan, a cycle, a group
property key nobody writes, a non-empty `dateTimesOfModification`, a time outside year 0001 to 9999. A refusal writes nothing
and keeps the old file; the record already keeps a backup before the first conversion (record 6). Reason: a vault the
application wrote must migrate, while inventing structure for a file it did not write may move secrets under a group the user
never chose; it is the fail-closed principle of this repository's gate rules (`quality-checks.md`, "Gate principles", 1). The
refused cases are inferred to be unreachable from the application; the first migration test on real vaults measures that.
Source: record 6; `ApplicationPanel.java:70-87`, `VaultFormatIsUnchangedTest`. Considered and not taken: repairing everything;
refusing everything that is not exactly today's shape.

**22. How far a vault's plugin allow-list is trusted.** Rule: the list can only authorise what the signature policy leaves
to the user's consent and never weakens a signature check; the list of a vault this machine has not opened before (its
`vaultId` is unknown here) is not applied until the user confirms it once. Reason: it is the weakest rule that keeps the
property the idea was for (a replaced zip meets an answer the attacker cannot write) and costs one dialog for a vault seen
for the first time; the plugin record's threat table rates a vault made before the list or imported as only partly defended
("seeded means trust on first use") and rollback of the list as not defended. Source: `plugin-api-and-zip-trust-2026-11-20.md`,
2.7 point 7 and its table. Considered and not taken: trusting the list as written; reserving only the name until #1093's check
is built.

## Things I could not find

- A specification of the KDBX 4 `LocationChanged` element or of the UUID of a history item in the public KeePass help page
  (the page read on 2026-12-15 mentions neither): choices 1, 8 and 20 cite the KeePassJava2 3.1.0 sources the code uses,
  not a KeePass specification.
- An RFC 8785 implementation on the machine of this revision, so section 3 gives no bytes for the cases it does not cover.
- Whether an XML written by any release holds a group property other than `default_content` and the eight `keepass.*`
  keys: the 12 compat fixtures are encrypted, and I did not decrypt them; the statement of 4.3 rests on a grep of the
  writers.
- The lethenon line numbers of 4.8, the `NodeDuplication.java` and `ModelVaultState.java` lines, #1010 and #1346, the
  2026-12-15 confirmation and the RFC section numbers were not re-read in the revision of 2026-12-15 (inferred from the first
  draft's reading).
- Whether the user interface prevents a custom field named like a standard field: `PropertiesPanel.onAdd` does not check
  (read, not run).

Nothing in this document has been run: no test, no build, no 9.0 code exists. The one example was serialized as
section 3 says.
