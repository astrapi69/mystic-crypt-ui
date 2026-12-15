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
`String` and builds a tree of it; the only bound is `MAX_NESTING` (line 65). The limits are open choice 19, and 2.7 says
where they apply.

## 2. The document's tree

Conventions of the tables: **req.** = the member must be present; "opt." = absent means unset, and the writer omits it.
`UUID` = the text form of open choice 10 (lowercase, hyphenated, 36 characters). `time` = the RFC 3339 form above, which must
match the regular expression `^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}\.[0-9]{3}Z$` **and** parse as a real
instant (the next paragraph). `sha256` = 64 lowercase hexadecimal characters (open choice 10). A **known member never holds JSON `null`** (open choice 9); `null` is
admitted only inside an `extensions` object, which is arbitrary JSON. Names are camelCase; the time names are those of
open choice 1 **(rec.)**.

**What a `time` is (inferred from RFC 3339 section 5.6 and the `java.time` types; measured for the write side only in
that `markAsModified` reads `OffsetDateTime.now()`, `EntryIdentitySupport.java:176-183`, which carries nanoseconds).** The
expression alone accepts month 13 and hour 99, so a reader also refuses a value that is not a calendar date and clock
time: month 01 to 12, a day that exists in that month (Gregorian leap years), hour 00 to 23, minute 00 to 59, second 00 to
59, year 0001 to 9999. Second 60 is refused: RFC 3339 allows it for a leap second, and the format has no use for a value
that `java.time.Instant` cannot hold. A writer converts any offset time to UTC first, then cuts it to milliseconds by
**truncation** (`truncatedTo(ChronoUnit.MILLIS)`, toward the earlier instant), never by rounding up, because a rounded-up
modification time could lie after the moment it was taken. The same cut applies to the `Instant` of a KDBX import. A
value that is not expressible (year outside 0001 to 9999) is never clamped silently: the mapper refuses it with a
message naming the member (2.6, open choice 21). An unset time stays unset; only the required members get a value, by
the rule of 2.6. Two values are equal when their texts are equal, since the form has one spelling per instant.

### 2.1 Root object

| Member | JSON type | req. | Range or format | Implements |
|---|---|---|---|---|
| `vaultId` | string | req. | UUID, random, never changes for the life of a vault | record 1, 6, 8 |
| `lastModificationTime` | string | req. | time; changes when a root setting or the root `extensions` change | record 8 (last bullet) |
| `groups` | array of Group | req. | at least one; exactly one without `parentId` (open choice 2); order among siblings is array order (open choice 3); what the mapper does with a legacy tree that has none, several or a broken one: 2.6 | record 3 |
| `entries` | array of Entry | req. | may be empty; order within a group is array order | record 3 |
| `attachments` | array of Attachment | req. | may be empty; the index of the blob area, one object per blob | record 1, 9; container |
| `tombstones` | array of Tombstone | req. | may be empty | record 8 |
| `approvedPlugins` | array of ApprovedPlugin | opt. | reserved by the 2026-12-10 decision; shape is open choice 16, how far a foreign vault's list is trusted is open choice 22; the count is limited (open choice 19) | #1093, #865 |
| `extensions` | object | opt. | arbitrary JSON; keys namespaced (open choice 14) | record 4 |

### 2.2 Group

| Member | JSON type | req. | Range or format | Implements |
|---|---|---|---|---|
| `id` | string | req. | UUID, unique among groups | record 3, 6 |
| `parentId` | string | opt. | the `id` of another group; absent only on the one root group; the parent chain must reach the root without a cycle | record 3 |
| `name` | string | req. | any text, may be empty | - |
| `leaf` | boolean | req. | the user's "Is leaf" choice: a leaf group has no child group (cross-field rule 5 of 2.5; open choice 17) | - |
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
| `expiryTime` | string | opt. | time; present only with `expires` true (cross-field rule 6 of 2.5) | open choice 4 |
| `creationTime` | string | opt. | time | - |
| `lastAccessTime` | string | opt. | time | - |
| `lastModificationTime` | string | req. | time; the value a migration gives an entry that has none is 2.6's rule | record 3, 8 |
| `lastMoveTime` | string | req. | time; equals the creation or migration time until the entry is moved | record 3, 8 |
| `customFields` | array of CustomField | opt. | omitted when empty; order and duplicate names are kept (open choice 6) | - |
| `attachmentIds` | array of string | opt. | each the `id` of an element of the root `attachments`, and each attachment is named exactly once in the whole document (cross-field rule 2 of 2.5); order kept | record 9 |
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
| ApprovedPlugin | `pluginId`, `version` | string | req. | non-empty text; the pair is unique within the list (cross-field rule 9 of 2.5); the three values are those the allow-list of #1093 section 2.7 names (open choice 16) |
| | `zipSha256` | string | req. | the `sha256` form (64 lowercase hexadecimal characters), so that two spellings of one hash never compare differently |

### 2.5 Cross-field rules a reader enforces

Each is a refusal with a message naming the member and its path, as the JSON layer does. The list is inferred from the
record and from the review of 2026-12-15; where a row of 2.1 to 2.4 already states a form, that is not repeated.

1. Every `groupId` and `parentId` names a group; there is exactly one root group (no `parentId`) and no cycle.
2. Every `attachmentIds` element, of an entry or of a history version, names an element of `attachments`, and **every
   element of `attachments` is named exactly once in the whole document**. A deleted attachment's bytes therefore cannot
   stay in the blob area and keep a deleted secret; a blob shared by two references is refused (open choice 7, option (b)
   would relax "exactly once" to "at least once").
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
the old file and the message names the object; the split is open choice 21, the recommendation of which this table
follows. Measured sources are named; the rest is inferred.

| Input in today's model | Mapper | Source |
|---|---|---|
| `rootTreeAsMap` null or empty | repair: one root group named `root`, as `ApplicationPanel` builds it at open | `ApplicationPanel.java:70-87`: a loaded model can have no group |
| several nodes without a parent, a node whose parent or child id names no node, a cycle | refuse | inferred: no application path builds them, and any choice invents a tree |
| `dataOfNodes` null or empty | nothing to map | #757 says the application never fills it (inferred: no current vault has it) |
| `dataOfNodes` not empty (a map node id -> entry list, `ApplicationModelBean.java:67`) | repair: each list is appended to the entries of the group whose node id is the key, counted in the report; refuse when a key names no node | `EntryIdentitySupport.java:185-200` and `KeePassEntryMerge.java:103-107` still read it; `VaultFormatIsUnchangedTest` holds a vault "captured from that build's output" (the build before #294) whose entries live only there, so the application did write such a vault once |
| a node's `leaf` true while it has child nodes | repair: `leaf` false (the node's copy wins, 4.3) | `SecretKeyTreeWithContentPanel.java:1035-1060` |
| an element's `leaf` differing from its node's | the node's copy | same |
| a group property key other than the nine of 4.3 | refuse (its value is a typed Java object with no JSON form: `KeePassTreeConverter.java:166-183` puts a `UUID`, an `Integer` and a `Boolean` there) | none written on this commit (4.3) |
| entry `icon` not a shipped path, or `keePassIconIndex` / group icon index outside 0 to 68 | repair: no icon, counted in the report | `EntryIcons.java:128-134` accepts only shipped paths today, but an older vault can hold any string and `KeePassIcons.indexOfPath` gives null; `KeePassEntryConverter.java:94` stores the KDBX index unchecked |
| `dateTimesOfModification` not empty | refuse | 4.4 |
| a time outside year 0001 to 9999 | refuse | the conventions of section 2 |
| duplicate custom field names, duplicate attachment names in one entry | kept as they are (open choice 6) | `PropertiesPanel.java:132-142` and `AttachmentPanel.java:165-173` add without a check |
| an entry id used twice | the first keeps it, the others get new UUIDs | record 6 |

Times a migration has to give (the required members): an entry's `lastModificationTime` is today's value; where it is
unset, the newest `lastModificationTime` of its history versions, else its `creationTime`, else the migration time. A group's
is `keepass.lastModificationTime` where present, else the migration time. `lastMoveTime` is the object's `creationTime`
where there is one, else the migration time. All "migration time" values of one run are one clock reading, truncated
(conventions of section 2). `lastAccessTime` is **not** used as a modification time: reading is not a change. Record 6 says "the migration time
unless a better value exists (an entry's history, or the KDBX times where present)"; this is that sentence made exact.
Consequence the maintainer should know: `EntryIdentitySupport.markAsModified` says an unset time must stay unset because
a filled one "would invent a fact that is read later as measured" (#273); the format requires the two members, so a
migrated entry that never had a time shows the migration time. Two independent migrations of one legacy vault are distinct
vaults (record 6, record 8) and mint different ids and times; nothing in this document makes them mergeable.

### 2.7 Limits

The JSON layer has none (section 1); a vault file whose key an attacker holds, such as a shared or imported one, could make
the reader allocate without bound before any rule above runs. The record says only that attachments are held in memory with
a size limit "whose number is set at implementation time" (record 1). Open choice 19 proposes the numbers. The **order of
checks** is fixed here: first the container's own size checks (`JSON_PAST_THE_END`, `TRUNCATED_ATTACHMENT`), then the
limit on the JSON byte count **before** the JSON is decoded, then the limits on string length and member counts **while**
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
| `masterPwFileModelBean` | 61 | nothing as a whole; its persisted fields are rows 4.1a | dropped | the sign-in model is machine state, see 4.1a and open choice 11 |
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
own flags are set; a model built by the 9.0 mapper would, which is why open choice 11 states what the mapper must do. That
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
| `withKeyFile` | 215 | - | dropped | today decides the file shape at save; in 9.0 the mapper sets it from the open call; **open choice 11** |
| `newApplicationFile` | 218 | - | dropped | "a new file will be created": dialog state |
| `withMasterPw` | 221 | - | dropped | as `withKeyFile`; the model of a 9.0 vault is given both flags and the key-file info by the open path, never the defaults; **open choice 11** |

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
| `leaf` | `SecretKeyTreeWithContentPanel.java:996`; `KeePassTreeConverter.java:127` | group `leaf`, **the node's copy wins** | mapped | a second copy of `TreeIdNode.leaf` that can differ from the node's: the edit-node handler sets the node's copy unconditionally and never changes the element's (`SecretKeyTreeWithContentPanel.java:1035-1060`: the guarded `setLeaf(!leaf)` runs only when the element's value already equals `!leaf`), so a group with children can be marked leaf and the copies then disagree (a defect of today's code, being fixed separately). The node's copy drives the UI (`allowsChildren`, `:422`); the mapper takes it and clears it for a group that has child groups (2.6); one member in 9.0 |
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
| any other property key | none written on this commit (grep `getProperties().put` over `src/main` and the plugins: `KeePassTreeConverter`, and the copy in `NodeDuplication.java:84`) | nothing: the migration refuses (2.6) | dropped | the value of a property is a typed Java object (a `UUID`, an `Integer`, a `Boolean`, text: `KeePassTreeConverter.java:166-183`) with no JSON form in this schema, so a key met here cannot be carried without inventing one; no key is expected, and open choice 21 covers the refusal. This replaces the first draft's `legacy.properties` |

### 4.4 `MysticCryptEntryModelBean` (`MysticCryptEntryModelBean.java`)

| Field | Line | Goes to | Status | Reason |
|---|---|---|---|---|
| `id` | 56 | `id` | mapped | reused only where unique in the vault, else a new UUID (record 6) |
| `title` | 73 | `title` | mapped | `char[]` -> string; null -> absent; how the reader keeps it wipeable: open choice 18 |
| `userName` | 75 | `userName` | mapped | null or empty -> absent (`KeePassEntryConverter.unlessUnset`, 193-196) |
| `password` | 78 | `password` | mapped | |
| `repeat` | 81 | - | dropped | the dialog's repeat of the password; a second copy of a secret that is persisted today (not `transient`; wiped at close, `VaultCloseSupport.java:185`) |
| `url` | 83 | `url` | mapped | |
| `notes` | 85 | `notes` | mapped | |
| `expirable` | 86 | `expires` | mapped | open choice 4 |
| `expires` (LocalDate) | 87 | `expiryTime` | mapped | midnight UTC, as the KDBX export already does (`KeePassEntryConverter.expiryTimeOf`, 262-273) |
| `icon` | 88 | `iconIndex` | mapped | classpath path -> index through `KeePassIcons.indexOfPath` (`KeePassIcons.java`); a path that is not shipped gives null and the icon is absent, counted in the migration report (2.6); open choice 5 |
| `preciseExpiryTime` | 95 | `expiryTime` | mapped | wins over `expires` only when its UTC date equals `expires`; when they differ `expires` wins, as midnight UTC (open choice 4). Today's export lets the precise value win always (`expiryTimeOf`, 262-273), the edit copy carries it unchanged (`EntryEditing.java:97-99`) and the date picker writes `expires` only (`SecretKeyTreeWithContentPanel.java:1436-1440`; `MysticCryptEntryPanel.java:213` shows the precise value as text only), so after a KDBX import a date the user sets is ignored by the export: a defect of today's code, being fixed separately. The offset is dropped, since the time is UTC (record 1) |
| `creationTime` | 98 | `creationTime` | mapped | no setter outside the import and the edit copy found (grep `setCreationTime` over `src/main`), so null for entries made here |
| `lastAccessTime` | 101 | `lastAccessTime` | mapped | |
| `lastModificationTime` | 104 | `lastModificationTime` | mapped | stamped at edit (`EntryIdentitySupport.markAsModified`, 176-183, called at `SecretKeyTreeWithContentPanel.java:1598` and `MarkedEntryAccess.java:105`); null -> migration time (record 6) |
| `keePassIconIndex` | 110 | `iconIndex` | mapped | open choice 5 |
| `showPassword` | 113 | - | dropped | UI state ("displayed in plain text"); **open choice 15** |
| `resources` | 123 | `attachmentIds` and root `attachments` | mapped | see 4.4a |
| `properties` | 133 | `customFields` | mapped | see 4.4b |
| `dateTimesOfModification` | 137 | - | dropped | empty in the one vault the tests pin (`VaultFormatIsUnchangedTest.java:101`, a fixture built from a model, so not a measurement of an application-written vault); the only writer is the copy at `EntryEditing.java:107`; its type `KeySetPair` is not in `VAULT_TYPES` (`VaultXmlCodec.java:120-124`), so a vault holding one would not read today (inferred from that list, not run). A non-empty value makes the migration refuse (2.6) rather than drop it |
| `history` | 151 | `history` | mapped | filled by import, merge and export today and "never shown" (field Javadoc); each version -> a Version |
| `protectedPropertyKeys` | 161 | `customFields[*].protected` | mapped | a set of names becomes a flag per field |

### 4.4a `FileContentInfo` (file-worker 21.1), the attachments of `resources`

| Field | Goes to | Status | Reason |
|---|---|---|---|
| `name` | `attachments[*].name` | mapped | |
| `content` | the blob in the blob area | mapped | `length` and `offset` are computed by the writer |
| `checksum` | `attachments[*].sha256` | mapped | **the value is not copied**: `sha256` is computed from `content` at migration. The field is an **MD5** hex for a file attached in the application (`AttachmentPanel.onAdd`, 165-173, calls `FileContentInfo.toFileContentInfo(File)`, whose lambda calls `FileChecksumExtensions.getChecksum(file, ChecksumAlgorithm.MD5)`, read in file-worker 21.1 with `javap -p -c`) and unset for a KDBX import (`KeePassEntryConverter.java:115-118`). `AttachmentPanel.sha256Of` (295-301) is used only to show the hash of a file written by "Save to" (`:232`) |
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
declaration; the first draft said `LocationChanged` could not be found, the library source answers that). 9.0 adds the
entry's and the group's `lastMoveTime` and the tombstones (record 8); what the KDBX side does with them is open choice 20.
The other values are listed here as not carried today, and not proposed for 9.0.

**Rule for the exporter, whatever open choice 20 says (inferred from the code above and the KeePass convention that a
history item is a copy of its entry).** A history version has no `id` in the document (open choice 8), and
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
`KeePassEntryConverter.java:238-260` (the `Times` capsule), KeePassJava2 3.1.0 `Times.java:57-60`
(`LocationChanged`, the counterpart of `lastMoveTime`), record sections 1 and 8.

**2. The root group.** Today there is one real root node ("root", `ApplicationPanel.java:70-82`) that may hold entries
(`ModelVaultState.rootEntries`, 121-129; a new plugin entry goes to it, plugin-vault-access record, 6).
Options: (a) one real root group: exactly one group has no `parentId`, every entry has a `groupId`; (b) an implicit
root: a missing `parentId` means "top level", a missing `groupId` means "in the root".
Recommendation: (a). It is today's shape, so migration is the identity on the tree, and no member has a second
meaning when absent. (b) saves one group object and adds a rule to every reader. Source: `ApplicationPanel.java:70-87`. A legacy model with no group at all (`rootTreeAsMap` null or empty, `:70-82`) gets one
generated root group; several roots or a broken tree are refused (2.6, open choice 21).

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
*Sub-point (changed by the review): which value wins when both exist and name different dates.* Options: (i) the precise
value always wins (today's export); (ii) `expires` wins when its date differs from the UTC date of `preciseExpiryTime`,
and the precise value, with its time of day, is kept only when the two dates agree. Recommendation: (ii). Measured: the
edit copy carries `preciseExpiryTime` unchanged (`EntryEditing.java:97-99`), the date picker writes only `expires`
(`SecretKeyTreeWithContentPanel.java:1436-1440`) and the entry panel shows the precise value as text only
(`MysticCryptEntryPanel.java:213`), so after a KDBX import a date the user sets is ignored by (i); inferred: that is the
last value the user wrote, and (i) would store the stale one in 9.0 for good. (The same defect in today's export is being
fixed separately.) The first test of the mapper must import a KDBX entry expiring 2027-01-01T10:00, set `expires` to
2027-02-01 and expect `expiryTime` 2027-02-01T00:00:00.000Z. Rule 6 of 2.5 follows: `expiryTime` only with `expires`.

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
disappears in 9.0, since there is one member, but the behaviour on `develop` is worth a look. (iii) **A path that is not
shipped, or an index outside 0 to 68.** `choose` accepts only shipped paths today (`EntryIcons.java:128-134`), but an older
vault can hold any `icon` string and `indexOfPath` gives null for it; the KDBX import stores `entry.getIcon().getIndex()`
unchecked (`KeePassEntryConverter.java:94`), so an index above 68 would make the writer emit a document its own reader
refuses. Rule: such an icon becomes absent and is counted in the migration report (2.6), never a refusal of the vault and
never an unchecked write.

**6. Custom fields and their names.** Today a list of pairs plus a set of protected names. `setProperty` appends without
checking the name (`MysticCryptEntryModelBean.java:216-219`), and the "New property" dialog adds whatever key the user types
(`PropertiesPanel.java:132-142`, key from `PropertiesNewEntryPanel`), so duplicate names and a name equal to one of the five
standard fields (`Title`, `UserName`, `Password`, `URL`, `Notes`) are reachable in the application today (measured by
reading the code, not run; the import skips the standard names and the lethenon plugin uses names of its own, but the
dialog does not). Attachments are the same: `AttachmentPanel.onAdd` (165-173) adds a file by its name with no
check. The KDBX export writes the five standard properties first, then every custom field with `setPropertyValue(name, ...)`
and every attachment with `setBinaryProperty(name, ...)` (`KeePassEntryConverter.java:136-162`), both keyed by name: a custom
field named `Password` overwrites the entry's password, and of two fields of one name only the last survives, **silently**.
The import skips the standard names (`STANDARD_PROPERTY_NAMES`, 98-100).
Options: (a) an array of objects `{name, value, protected}`, order and duplicates kept in the document; the exporter
refuses to export an entry whose names would collide, with a message naming the entry and the name, and loses nothing
silently; (b) as (a), but the exporter renames the second field (`name (2)`) and lists it in a report; (c) the format itself
forbids duplicates among an entry's custom fields and among its attachment names, and forbids the five standard names (case
sensitive), and the migration renames; (d) an object name -> value plus a list `protectedNames`.
Recommendation: (a). The document should record what the user has, and KDBX is the lossy side; a refusal that names the
field beats a silent overwrite (measured today) and beats a rename of a user's field names, which plugins find entries by
(`MarkedEntryAccess.isMarked`, 119-122). (d) loses the user's order by design, since RFC 8785 sorts object members (section
3.2.3), and cannot hold two fields of one name. (c) turns a vault the application let the user build into one the
migration has to change. Cost of (a): an export of such an entry fails until the user renames the field, and the exporter
(not the format) carries that rule; the protection flag of a rename-following name set (`VaultEntryProperties.renamed`,
92-107) is simpler as a flag per field; lookups by name are a scan, as today (`getProperty`, 211-214).

**7. Where attachment metadata live, and whether blobs are shared.** The container's vectors already use a root
`attachments` index of `id`, `offset`, `length` ([container](vault-container-9.0.md)); this document extends it with
`name`, `sha256`, `contentType`, `extensions`, and lets entries and versions reference it by `attachmentIds`.
Options for sharing: (a) one blob per reference, never shared, and every attachment named exactly once (rule 2 of 2.5): an
entry's version that still has the same file holds its own copy, as `history` copies do today; (b) a blob may be referenced
by several versions of one entry (the writer deduplicates by SHA-256 inside one entry) and rule 2 reads "at least once".
Recommendation: (a) for 9.0, **together with the limits of open choice 19**, which are what keeps its cost bounded. It is
today's behaviour: every `FileContentInfo` owns its bytes, and the import copies the bytes per version
(`KeePassEntryConverter.java:112-118`, applied by `toEntryModelBean` to each version, `:120`); a reader needs no reference
counting; and "exactly once" is what lets a reader find the bytes of a deleted attachment (a blob nobody names is refused,
2.5 rule 2), so a deleted secret cannot stay in the blob area. The cost is real and was understated in the first draft:
a 20 MB attachment in an entry with 10 versions occupies 200 MB, in memory and in the file (arithmetic), where KDBX 4 keeps one
pool of binaries in the inner header and references it by index, so its history is cheap (inferred from the format; the page
keepass.info/help/kb/kdbx_4.html, read on 2026-12-15, puts attachments in the inner header as items beside the XML and says
nothing about deduplication; not re-fetched in this revision). Option (b) removes the multiplication
and needs `attachmentIds` only, which already permits it, so adopting it later changes no member but rule 2 and the
writer. Choose (b) now only if the maintainer's vaults hold large attachments with history (not measured).

**8. A history version.**
Options: (a) the members of an entry except `id`, `groupId`, `lastMoveTime` and `history`, with
`lastModificationTime` required, oldest first; (b) a full entry object including `id` and `groupId`.
Recommendation: (a). A version is what the entry was, not a second object: it has no identity of its own to merge
and no group to be in. In a KDBX file a history item carries a UUID, and today's import takes each version's id from the
file (`KeePassEntryConverter.java:81`, called on each version) and the export writes it back (`:176-181`); the first draft
called that an accident of KDBX, which was wrong, since KeePass keeps a history item as a copy of its entry (inferred; a
fixture with a history must pin it). With (a) a version has no id, so the 9.0 exporter sets each version's UUID from its
entry's `id` (4.7), or the inverse of #377 breaks. The order of today's list is the order the merge builds
(`KeePassEntryMerge.merge`, 164-187); the doc takes it as given and does not sort. Note: the application does not
create versions when a user edits an entry (no caller of `setHistory` outside `KeePassEntryConverter`,
`KeePassEntryMerge`, `EntryEditing`'s copy and `VaultCloseSupport`; grep over `src/main`), so what is in `history`
today comes from KDBX files. The format carries versions because today's model and the KDBX round trip carry them
(record 8); no decision asks for more. The length of `history` is limited (open choice 19): nothing caps it today, and every
version may hold attachment copies (open choice 7).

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
the value; lowercase is also what `java.util.UUID.toString` writes. Lowercase hex is what `java.util.HexFormat.of()` writes and what `sha256sum` prints, and the checksum files
of a release use it (inferred). The first draft said the application records a SHA-256 today; it does not: the
`FileContentInfo.checksum` of an attachment added in the application is an MD5 (4.4a), so the field is neither copied nor
trusted, and `sha256` is computed from the bytes at migration. A counter is not stable across a merge of two copies, which is what record 8 is for. The version and
variant bits are not checked: a KeePass UUID is not necessarily an RFC 9562 version 4 value.
Cost: the container's test vectors name attachments `a1`, `a2` and change with this choice (the container page
already says so).

**11. Sign-in data inside the vault.** Today the vault stores the sign-in model, and the writer chooses the file shape
from its two flags (`SignInType.toSignInType(modelObject)`, `ApplicationXmlFileStoreWorker.java:70-76`). The reader
overwrites only the path and the password with those of the open call and **keeps the flags the file carried**
(`ApplicationXmlFileReader.openedFrom`, 125-150, measured), so today the file does record the variant and the writer uses it;
the first draft said otherwise and was wrong.
Options: (a) store nothing: the model of a 9.0 vault is built from the open call, and the mapper **must** set `withMasterPw`,
`withKeyFile` and the key-file info from the credentials it was given, never leave the defaults; (b) store `withMasterPw` and
`withKeyFile` as an optional `signIn` object in the root.
Recommendation: (a), with three obligations that are part of the choice: `openedFrom` and `signInDataOf` (161-169, which
throws `withoutItsSignInData` for a model without a sign-in bean, as every 9.0 model would be) are changed to build the
sign-in data from the credentials; the 9.0 mapper's tests assert both flags after an open with each of the three variants;
and the writer fails closed on `UNDEFINED` (throws, keeps `dirty`), which a separate fix to today's writer already does.
Reason: a stored flag can disagree with the envelope that was actually used to open the file, and a vault that travels
(record 8) should not carry a machine's sign-in choice (4.1a); the credentials of the open call are the truth. Cost: more
code on the open path than "nothing", and a model that the mapper builds without those flags saves nothing and clears `dirty`
(measured, 4.1a), which is why the tests and the guard are part of (a). Source: `ApplicationXmlFileStoreWorker.java:63-87`,
`vault-format.md` ("There is more than one format").

**12. KeePass group metadata.** The import keeps for each group the KeePass UUID, the recycle-bin flag, four
times (creation, modification, access, expiry) and the expires flag (`KeePassTreeConverter.java:166-183, 304-313`), as
typed Java objects in a map today (a `UUID`, a `Boolean`, the times as text).
Options: (a) typed optional members on the group (`keepassUuid`, `recycleBin`, `creationTime`, `lastAccessTime`,
`expires`, `expiryTime`; the fourth time, `lastModificationTime`, is a required member) as in 2.2; (b) the same inside the group's `extensions` under a namespace; (c) keep only what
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
signature check is built; this document fixes only the shape so that a vault written meanwhile can carry it. The review
added to the shape (2.4, 2.5 rule 9): `zipSha256` has the `sha256` form, so "ABC..." and "abc..." never compare differently,
(`pluginId`, `version`) is unique, and the count is limited (open choice 19). How far the list is trusted is open choice 22.

**17. The `leaf` flag of a group.** It is the user's choice ("Is leaf" in the node dialog, `SecretKeyTreeWithContentPanel.java:993,
1045`) and it sets `allowsChildren` of the Swing node (`:422`); the KDBX import sets it to "has no sub-group"
(`KeePassTreeConverter.java:127`). Two copies exist today, `TreeIdNode.leaf` and `GenericTreeElement.leaf`, and the edit
path never changes the element's (`SecretKeyTreeWithContentPanel.java:1035-1060`), so they can differ and a group with
children can be marked leaf by the user (a defect of today's code, being fixed separately).
Options: (a) keep it as a boolean, the node's copy wins at migration, the mapper clears it for a group that has child
groups, and the 9.0 reader refuses `leaf` true on a group that is some group's parent (rule 5 of 2.5); (b) drop it and treat
a group as a leaf when it has no child group.
Recommendation: (a). It is a stored user choice with a visible effect (a node that may not get children), (b) would silently
let an empty folder accept children it was told not to. The mapper repairs and the reader refuses because the two sides see
different files: a vault the application can write today may carry the contradiction and must migrate (refusing it would lock
a user out), while a 9.0 file with it was written by something else. Cost: a repair that changes what the user marked, counted
in the migration report (2.6).

**18. How the reader keeps secrets wipeable (new, from the review).** Today a vault closes by overwriting the six character
members of every entry (`password`, `repeat`, `title`, `userName`, `url`, `notes`) and the bytes of every attachment
(`VaultCloseSupport.wipe`, 183-200; the custom properties are Strings and are only cleared, see its Javadoc), a guarantee
that #294 introduced and `VaultXmlCodec`'s Javadoc (40-60) explains; and the writer produces `char[]`
(`VaultXmlCodec.toXml`, 138). The read side is mixed: the password path decrypts into a wipeable `char[]` (`ApplicationXmlFileReader.java:449-474`), others keep one
`String` of the whole xml, "the one copy these paths already kept" (`:750-768`). The 9.0 reader as built in slice 1 reads
into `String`s throughout: `StrictJsonReader.parseUtf8` decodes the container JSON into a `String` (88-103), the Gson
`JsonReader` returns a `String` from `nextString()` (read with `javap` on gson 2.13.1; the build pins 2.15.0, not read), and
`JsonValue.JsonString` holds one, so every value, including unknown members and `extensions`, lives as an immutable `String`
for as long as the model does (inferred from those types). Changing what the model holds is an architecture change
(`architecture.md`) and the 2026-12-10 decision names Gson's `JsonReader` as the reader.
Options: (a) 9.0 keeps the guarantee for what has it today: the six members and the attachment bytes are decoded from the
container's byte array straight into `char[]` by a small tokenizer of the project's own for those members (Gson cannot give a
`char[]`), the byte array and every temporary buffer are wiped, and the rest of the tree is built as now; (b) 9.0 gives the
guarantee up for the content of the document (the model's own members stay `char[]` and are wiped at close, the reader's
copies are not), and says so in the format's security notes; (c) as (a), and extend it to the custom field values and to
`extensions`, which today are Strings (the lethenon mnemonic is a custom field value).
Recommendation: (a). It loses nothing that exists today, it needs no new guarantee, and (b) is a regression of a
shipped, tested promise (#294) that `architecture.md` says is the maintainer's to change; (c) is a larger change that can come
later as its own pull request. Cost of (a): a second reader path beside Gson's for six members, which must be tested against
the same vectors, and a deviation from "Gson `JsonReader` reads" that the maintainer should confirm. Source:
`VaultCloseSupport.java:183-200`, `VaultXmlCodec.java:40-60`, `lessons-learned.md` ("A guard that works by accident...").

**19. Limits (new, from the review).** Nothing bounds a document today (section 1), and the record leaves the attachment
number to implementation time (record 1). A hostile or corrupted file whose key is known must be refused before it is
allocated. Options: (a) limits written into the format as ceilings every writer keeps and every reader may refuse above, with
the starting values below; (b) limits as a reader policy only, not in the format; (c) only the attachment limit the record
asks for, nothing else.
Starting values for (a), all **inferred** and to be checked against the maintainer's own vaults (the largest attachment, the
entry and group counts, the longest note) before any is fixed, since nothing here was measured on a real vault: JSON document
64 MiB (a two-entry example with every member is 2669 bytes, section 3, so about 1.3 KB per entry and some 50,000 entries); one
string 16 MiB; groups, entries and tombstones 200,000 each; `history` 100 versions per entry; `customFields` and
`attachmentIds` 1,000 per entry; `approvedPlugins` 256; one attachment 256 MiB and all attachments together 1 GiB (they are
held in memory, record 1); every `length` also below 2^31 - 1, since a Java array cannot hold more although the member allows
2^53 - 1 (the container page names the same reason). The verdict names the limit and the value; the order of checks is 2.7.
Recommendation: (a). A format that states its ceilings lets two implementations and the merge agree on what is a valid vault,
and (b) leaves the same file valid on one device and refused on another; (c) leaves the memory exhaustion open. Source:
`StrictJsonReader.java:65, 113` (what exists), `vault-container-9.0.md` ("What a reader refuses"), the record, section 1.

**20. KDBX counterparts of the sync members (new, from the review).** Two members that 9.0 adds have a KDBX counterpart
that today's import and export do not read (4.7): `lastMoveTime` and `LocationChanged`; tombstones and `DeletedObjects`.
Options: (a) map both ways, each in both directions; (b) map `lastMoveTime` <-> `LocationChanged` (typed in KeePassJava2's
`Times`) and list the tombstones as not carried to or from KDBX, until the library gives typed access to `DeletedObjects`;
(c) map neither, both are listed as dropped and `lastMoveTime` of an imported object starts at its creation or migration time.
Recommendation: (b). `Times.java:57-60, 110-116` types `LocationChanged`, so the mapping costs one line each way and keeps
the move time a KeePass user set; `KeePassFile.java:68` declares `DeletedObjects` as `protected Object deletedObject`, so (a)
needs a change in the library, which belongs in the library's repository (`architecture.md`: a gap there is reported, as
`mystic-crypt#149` and `crypt-data#51` were), not here. Cost of (b): a deletion made in KeePass does not become a tombstone,
and a deletion made here does not reach a KeePass file; the exporter says so in its report. `UsageCount`, `HistoryMaxItems`
and `HistoryMaxSize` stay not carried, as today. Source: KeePassJava2 3.1.0 sources, the file and lines above; `grep` of
`src/main` for both names finds nothing.

**21. Malformed or unrepresentable legacy input at migration (new, from the review).** 2.6 lists what the mapper does when
today's model is broken or holds something the schema refuses. Options: (a) repair everything and count it in the report
(an orphan goes under the root, extra roots under a generated one, an out-of-range time is clamped); (b) refuse everything
that is not exactly the shape the application writes today; (c) repair what the application's own paths can produce (an empty
tree, `leaf` with children, an unshipped icon, a duplicate entry id, a non-empty `dataOfNodes` of an older build) and refuse
the rest (several roots, an orphan, a cycle, a group property key nobody writes, a non-empty `dateTimesOfModification`, a time
outside year 0001 to 9999).
Recommendation: (c). A vault the application wrote must migrate, so (b) would lock users out of vaults the dialog let them
build (`leaf` with children, `PropertiesPanel`), while (a) invents structure for files the application did not write and may
move secrets under a group the user never chose. A refusal writes nothing and keeps the old file, and the record already
keeps a backup before the first conversion (record 6). It is the fail-closed principle of this repository's gate rules
(`quality-checks.md`, "Gate principles", 1). The cases that are refused are inferred to be unreachable from the application
(none of the application's paths builds them); the first migration test on the maintainer's real vaults is what measures it.

**22. How far a vault's plugin allow-list is trusted (new, from the review).** The list is a field of the document
(section 1), and a vault that someone else wrote or that arrives by import carries its own list. The plugin record's threat
table (`plugin-api-and-zip-trust-2026-11-20.md`, 2.7 point 7) already rates "a vault that was made before the list, or
imported" as only partly defended ("seeded means trust on first use") and rollback of the list as not defended.
Options: (a) the list can only authorise what the signature policy leaves to the user's consent, never weaken a signature
check, and the list of a vault that this machine has not opened before (its `vaultId` is unknown here) is not applied until
the user confirms it once; (b) the list is trusted as written whenever the vault opens; (c) the member is not specified until
#1093's check is built, and 9.0 reserves the name only.
Recommendation: (a). It is the weakest rule that keeps the property the idea was for (a replaced zip meets an answer the
attacker cannot write), and it costs one dialog for a vault seen for the first time; (b) lets whoever has written a vault
(a shared copy, an import) pre-approve a zip hash, which 2.7's own table says it does not defend; (c) is consistent with the
record but leaves the field with no meaning in the first 9.x. Source: the plugin record, 2.7 points 6 and 7 and its table.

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
