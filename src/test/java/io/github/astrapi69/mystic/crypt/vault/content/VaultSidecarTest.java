/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.astrapi69.mystic.crypt.vault.content;

import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.uuid;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.BANK;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.BANKING;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.BEFORE;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.CARDS;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.CHANGE;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.CHANGE_CUT;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.MAIL;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.POST;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.SAVE;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.VISA;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.entry;
import static io.github.astrapi69.mystic.crypt.vault.content.SidecarVault.group;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * What a 9.0 document holds and today's objects have no place for, kept beside the model and
 * written back by the next save; what an edit leaves in it: tombstones, move times and modification
 * times (#866; docs/vault-content-9.0.md, 2.9).
 */
class VaultSidecarTest
{

	private final SidecarVault vault = new SidecarVault();

	private static Tombstone deleted(final String type, final int number)
	{
		return Tombstone.builder().objectType(type).objectId(uuid(number)).deletionTime(CHANGE_CUT)
			.build();
	}

	@Test
	@DisplayName("a document with a value in every member comes back byte for byte, attachments included")
	void toDocument_nothingChanged_isTheDocumentThatWasLoaded()
	{
		MappedDocument saved = vault.sidecar.toDocument(vault.model, vault.at(SAVE));

		assertEquals(vault.document, saved.document());
		assertArrayEquals(
			VaultContentWriter.toCanonicalUtf8(vault.document, VaultContentLimits.STARTING_VALUES),
			VaultContentWriter.toCanonicalUtf8(saved.document(),
				VaultContentLimits.STARTING_VALUES));
		assertEquals(List.copyOf(vault.blobs.keySet()), List.copyOf(saved.blobs().keySet()));
		saved.blobs().forEach((id, blob) -> assertArrayEquals(vault.blobs.get(id), blob, id));
		assertTrue(saved.report().isClean(), saved.report().toString());
	}

	@Test
	@DisplayName("the canonical example of the specification comes back, its entries in the order of the tree")
	void toDocument_canonicalExample_keepsEveryMember()
	{
		VaultDocument example = VaultContentReader.readUtf8(
			ContentFixtures.exampleText().getBytes(StandardCharsets.UTF_8),
			VaultContentLimits.STARTING_VALUES, ContentMinorVersion.SAME_OR_OLDER);
		SidecarVault loaded = new SidecarVault(example, Map
			.of(example.attachments().getFirst().id(), "hello".getBytes(StandardCharsets.UTF_8)));

		assertEquals(example.toBuilder().entries(example.entries().reversed()).build(),
			loaded.save());
	}

	@Test
	@DisplayName("following a model nobody changed dates nothing and deletes nothing")
	void follow_nothingChanged_leavesTheDocument()
	{
		vault.follow();

		assertEquals(vault.document, vault.save());
	}

	@Test
	@DisplayName("the sidecar holds no text of an entry: no title, no password, no value of a field")
	void known_entries_holdNoContents()
	{
		vault.follow();
		vault.save();

		VaultEntry bank = entry(vault.sidecar.known(), BANK);
		for (EntryContent outline : List.of(bank.content(), bank.history().get(0),
			bank.history().get(1)))
		{
			assertNull(outline.title());
			assertNull(outline.userName());
			assertNull(outline.password());
			assertNull(outline.url());
			assertNull(outline.notes());
			assertTrue(outline.customFields().stream().allMatch(field -> field.value().isEmpty()));
		}
	}

	@Test
	@DisplayName("a deleted entry gets a tombstone dated at the deletion, not at the save, and the older ones stay")
	void follow_deletedEntry_leavesATombstone()
	{
		vault.entriesOf(MAIL).clear();
		vault.follow();

		VaultDocument saved = vault.save();

		assertEquals(List.of(vault.document.tombstones().get(0), vault.document.tombstones().get(1),
			deleted(Tombstone.ENTRY, POST)), saved.tombstones());
		assertEquals(2, saved.entries().size());
		assertEquals(saved, vault.save(), "the next save writes no second tombstone");
	}

	@Test
	@DisplayName("a deleted group leaves a tombstone for itself and for every group and entry in it")
	void follow_deletedGroup_leavesTombstonesOfItsSubtree()
	{
		vault.detach(BANKING);
		vault.model.getRootTreeAsMap().remove((long)BANKING);
		vault.model.getRootTreeAsMap().remove((long)CARDS);
		vault.follow();

		List<Tombstone> tombstones = vault.save().tombstones();

		assertEquals(
			List.of(deleted(Tombstone.GROUP, BANKING), deleted(Tombstone.GROUP, CARDS),
				deleted(Tombstone.ENTRY, BANK), deleted(Tombstone.ENTRY, VISA)),
			tombstones.subList(2, tombstones.size()));
	}

	@Test
	@DisplayName("a deletion no path has marked is found by the save and dated there")
	void toDocument_unmarkedDeletion_isDatedAtTheSave()
	{
		vault.entriesOf(MAIL).clear();

		assertEquals(SAVE, vault.save().tombstones().getLast().deletionTime());
	}

	@Test
	@DisplayName("an entry or a group that is back has no tombstone any more")
	void follow_objectThatIsBack_losesItsTombstone()
	{
		vault.entriesOf(MAIL)
			.add(MysticCryptEntryModelBean.builder().id(UUID.fromString(uuid(50))).build());
		vault.element(MAIL).getProperties().put(VaultSidecar.GROUP_ID_PROPERTY, uuid(51));
		vault.follow();

		assertEquals(List.of(deleted(Tombstone.GROUP, MAIL)), vault.save().tombstones());
	}

	@Test
	@DisplayName("a group and an entry that come back after their deletion have moved at their return, later than the deletion a copy may still hold")
	void follow_objectsThatComeBack_haveMovedAtTheirReturn()
	{
		var cards = vault.model.getRootTreeAsMap().get((long)CARDS);
		vault.detach(CARDS);
		vault.model.getRootTreeAsMap().remove((long)CARDS);
		vault.follow();
		vault.model.getRootTreeAsMap().put((long)CARDS, cards);
		vault.model.getRootTreeAsMap().get((long)BANKING).getChildrenIds().add((long)CARDS);
		vault.sidecar.follow(vault.model, vault.at(SAVE));

		VaultDocument saved = vault.save();

		assertEquals(group(vault.document, CARDS).toBuilder().lastMoveTime(SAVE).build(),
			group(saved, CARDS));
		assertEquals(entry(vault.document, VISA).toBuilder().lastMoveTime(SAVE).build(),
			entry(saved, VISA));
		assertEquals(vault.document.tombstones(), saved.tombstones());
	}

	@Test
	@DisplayName("an entry the file names as deleted has moved when it comes back, whatever its creation time says")
	void follow_entryDeletedInTheFile_hasMovedAtItsReturn()
	{
		vault.entriesOf(MAIL)
			.add(MysticCryptEntryModelBean.builder().id(UUID.fromString(uuid(50)))
				.creationTime(OffsetDateTime.parse("2026-01-01T00:00:00Z"))
				.lastModificationTime(OffsetDateTime.parse("2026-01-02T00:00:00Z")).build());
		vault.element(MAIL).getProperties().put(VaultSidecar.GROUP_ID_PROPERTY, uuid(51));
		vault.follow();

		VaultDocument saved = vault.save();

		assertEquals(CHANGE_CUT, entry(saved, 50).lastMoveTime());
		assertEquals(CHANGE_CUT, group(saved, 51).lastMoveTime());
	}

	@Test
	@DisplayName("a file of an entry that was deleted, saved without and put back keeps its id and content type")
	void toDocument_entryPutBackAfterASave_keepsItsAttachment()
	{
		MysticCryptEntryModelBean post = vault.entriesOf(MAIL).removeFirst();
		VaultDocument without = vault.save();
		vault.entriesOf(MAIL).add(post);

		VaultDocument saved = vault.save();

		assertEquals(3, without.attachments().size());
		assertEquals(vault.document.attachments(), saved.attachments());
		assertEquals(entry(vault.document, POST).toBuilder().lastMoveTime(SAVE).build(),
			entry(saved, POST));
		assertEquals(saved, vault.save(), "and the next save writes the same");
	}

	@Test
	@DisplayName("a group under another parent has a new move time and keeps its modification time")
	void follow_groupWithAnotherParent_isMoved()
	{
		vault.move(CARDS, MAIL);
		vault.follow();

		VaultGroup cards = group(vault.save(), CARDS);

		assertEquals(group(vault.document, CARDS).toBuilder().parentId(uuid(MAIL))
			.lastMoveTime(CHANGE_CUT).build(), cards);
	}

	@Test
	@DisplayName("a group moved up or down among its siblings is no move: only the order changes")
	void follow_anotherOrderAmongSiblings_isNoMove()
	{
		vault.move(BANKING, 1);
		vault.follow();

		VaultDocument saved = vault.save();

		assertEquals(List.of("root", "Mail", "Banking", "Cards"),
			saved.groups().stream().map(VaultGroup::name).toList());
		assertEquals(java.util.Set.copyOf(vault.document.groups()),
			java.util.Set.copyOf(saved.groups()));
	}

	@Test
	@DisplayName("an entry in another group has a new move time and keeps the rest")
	void follow_entryInAnotherGroup_isMoved()
	{
		vault.entriesOf(MAIL).add(vault.entriesOf(CARDS).removeFirst());
		vault.follow();

		assertEquals(entry(vault.document, VISA).toBuilder().groupId(uuid(MAIL))
			.lastMoveTime(CHANGE_CUT).build(), entry(vault.save(), VISA));
	}

	static Stream<Arguments> choicesOfAGroup()
	{
		return Stream.of(
			Arguments.of("another name",
				(Consumer<SidecarVault>)vault -> vault.element(CARDS).setName("Credit cards")),
			Arguments.of("another icon",
				(Consumer<SidecarVault>)vault -> vault.element(CARDS).getProperties()
					.put(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY, 7)),
			Arguments.of("no icon",
				(Consumer<SidecarVault>)vault -> vault.element(CARDS).getProperties()
					.remove(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY)),
			Arguments.of("another \"Is leaf\" choice", (Consumer<SidecarVault>)vault -> vault.model
				.getRootTreeAsMap().get((long)CARDS).setLeaf(false)));
	}

	@ParameterizedTest(name = "a group with {0} has a new modification time and has not moved")
	@MethodSource("choicesOfAGroup")
	void follow_changedGroup_isDated(final String choice, final Consumer<SidecarVault> change)
	{
		change.accept(vault);
		vault.follow();

		VaultDocument saved = vault.save();

		assertEquals(CHANGE_CUT, group(saved, CARDS).lastModificationTime());
		assertEquals(group(vault.document, CARDS).lastMoveTime(),
			group(saved, CARDS).lastMoveTime());
		assertEquals(vault.document.groups().subList(0, 2), saved.groups().subList(0, 2),
			"the groups above it stay as they were");
	}

	@Test
	@DisplayName("a group whose change brings its own time, as an import does, keeps that time")
	void follow_changeWithItsOwnTime_keepsIt()
	{
		vault.element(MAIL).setName("Post");
		vault.element(MAIL).getProperties().put(
			KeePassTreeConverter.KEEPASS_LAST_MODIFICATION_TIME_PROPERTY,
			"2026-12-01T00:00:00.000Z");
		vault.follow();

		assertEquals("2026-12-01T00:00:00Z",
			group(vault.save(), MAIL).lastModificationTime().toString());
	}

	@Test
	@DisplayName("a new group and a new entry get an id and the time of the change, and keep both over the next saves")
	void follow_newObjects_getAnIdentityThatStays()
	{
		var tree = vault.model.getRootTreeAsMap();
		tree.put(5L, LegacyModels.node(5, 1L, "New", false, List.of(), List.of()));
		tree.get(1L).getChildrenIds().add(5L);
		vault.model.getRootTreeAsMap().get(5L).getValue().getDefaultContent()
			.add(MysticCryptEntryModelBean.builder().title("t".toCharArray()).build());
		vault.follow();

		VaultDocument first = vault.save();
		VaultGroup group = first.groups().getLast();
		VaultEntry entry = first.entries().getLast();

		assertEquals("New", group.name());
		assertEquals(CHANGE_CUT, group.lastModificationTime());
		assertEquals(CHANGE_CUT, group.lastMoveTime());
		assertEquals(group.id(), entry.groupId());
		assertEquals(CHANGE_CUT, entry.content().lastModificationTime());
		assertEquals(CHANGE_CUT, entry.lastMoveTime());
		assertEquals(first,
			vault.sidecar.toDocument(vault.model, vault.at(SAVE.plusSeconds(60))).document());
		assertEquals(2, first.tombstones().size());
	}

	@Test
	@DisplayName("a new entry that knows when it was created has not moved since")
	void follow_newEntryWithACreationTime_movedAtItsCreation()
	{
		vault.entriesOf(MAIL).add(MysticCryptEntryModelBean.builder()
			.creationTime(OffsetDateTime.parse("2026-12-24T18:00:00+01:00")).build());
		vault.follow();

		assertEquals("2026-12-24T17:00:00Z",
			vault.save().entries().getLast().lastMoveTime().toString());
	}

	@Test
	@DisplayName("an edited entry keeps what the model cannot hold, and so does the version the edit leaves behind")
	void toDocument_editedEntry_keepsExtensionsInBothVersions()
	{
		MysticCryptEntryModelBean bank = vault.bank();
		List<MysticCryptEntryModelBean> history = new ArrayList<>(bank.getHistory());
		history.add(bank.duplicate());
		bank.setHistory(history);
		bank.setTitle("Bank, edited".toCharArray());
		bank.setLastModificationTime(CHANGE.atOffset(ZoneOffset.UTC));
		vault.follow();

		VaultEntry before = entry(vault.document, BANK);
		VaultEntry saved = entry(vault.save(), BANK);

		List<CustomField> fields = before.content().customFields();
		assertEquals(before.content().toBuilder().title("Bank, edited".toCharArray())
			.customFields(List.of(fields.get(0), fields.get(1),
				fields.get(2).toBuilder().protectedValue(true).build()))
			.lastModificationTime(CHANGE_CUT).build(), saved.content());
		assertEquals(before.history(), saved.history().subList(0, 2));
		EntryContent left = saved.history().getLast();
		assertEquals(before.content(),
			left.toBuilder().attachmentIds(before.content().attachmentIds()).build());
	}

	@Test
	@DisplayName("a version an import brought gets nothing of the entry's own, though it has the entry's time")
	void toDocument_foreignVersionOfTheSameTime_getsNoExtensions()
	{
		MysticCryptEntryModelBean foreign = MysticCryptEntryModelBean.builder()
			.title("of the file".toCharArray())
			.lastModificationTime(BEFORE.atOffset(ZoneOffset.UTC)).build();
		List<MysticCryptEntryModelBean> history = new ArrayList<>(vault.bank().getHistory());
		history.add(foreign);
		vault.bank().setHistory(history);
		vault.follow();

		VaultEntry saved = entry(vault.save(), BANK);

		assertEquals(entry(vault.document, BANK).content(), saved.content());
		assertNull(saved.history().getLast().extensions());
		assertEquals(java.util.Map.of(), saved.history().getLast().additionalMembers());
	}

	@Test
	@DisplayName("a file that stands in the entry and in the version left behind has one id each, and its content type twice")
	void toDocument_fileInTwoVersions_hasAnIdInEach()
	{
		MysticCryptEntryModelBean bank = vault.bank();
		bank.setHistory(List.of(bank.duplicate()));
		bank.setLastModificationTime(CHANGE.atOffset(ZoneOffset.UTC));

		MappedDocument saved = vault.sidecar.toDocument(vault.model, vault.at(SAVE));

		VaultEntry entry = entry(saved.document(), BANK);
		assertEquals(List.of(uuid(21), uuid(22)), entry.content().attachmentIds());
		List<String> inTheVersion = entry.history().getFirst().attachmentIds();
		assertEquals(2, inTheVersion.size());
		assertFalse(inTheVersion.contains(uuid(21)));
		assertEquals(5, saved.document().attachments().size());
		assertEquals(5, saved.blobs().size());
		AttachmentInfo scan = saved.document().attachments().stream()
			.filter(attachment -> attachment.id().equals(inTheVersion.getLast())).findFirst()
			.orElseThrow();
		assertEquals("text/plain; n=22", scan.contentType());
		assertArrayEquals("scan".getBytes(StandardCharsets.UTF_8), saved.blobs().get(scan.id()));
		VaultContentWriter.toCanonicalUtf8(saved.document(), VaultContentLimits.STARTING_VALUES);
	}

	@Test
	@DisplayName("a file with another name or other bytes is another attachment; the untouched one keeps its id")
	void toDocument_otherFile_isAnotherAttachment()
	{
		vault.bank()
			.setResources(new ArrayList<>(
				List.of(LegacyModels.file("note.txt", "other".getBytes(StandardCharsets.UTF_8)),
					LegacyModels.file("renamed.txt", "scan".getBytes(StandardCharsets.UTF_8)),
					LegacyModels.file("scan.txt", "scan".getBytes(StandardCharsets.UTF_8)))));

		VaultDocument saved = vault.save();
		List<String> ids = entry(saved, BANK).content().attachmentIds();

		assertEquals(uuid(22), ids.get(2));
		assertNotEquals(uuid(21), ids.get(0));
		List<AttachmentInfo> attachments = saved.attachments().stream()
			.filter(attachment -> ids.contains(attachment.id())).toList();
		assertNull(attachments.get(0).contentType());
		assertNull(attachments.get(1).contentType());
		assertEquals(List.of("note.txt", "renamed.txt", "scan.txt"),
			attachments.stream().map(AttachmentInfo::name).toList());
		assertEquals(saved, vault.save(), "the ids of the new files stay");
	}

	@Test
	@DisplayName("a field keeps its unknown members when other fields are added, and every field of a name that has a protected one is protected")
	void toDocument_addedFields_keepMembersWithTheirField()
	{
		List<KeyValuePair<String, String>> properties = new ArrayList<>();
		properties.add(pair("new", "5"));
		vault.bank().getProperties()
			.forEach(property -> properties.add(pair(property.getKey(), property.getValue())));
		properties.add(pair("PIN", "6"));
		vault.bank().setProperties(properties);

		List<CustomField> fields = entry(vault.save(), BANK).content().customFields();

		assertEquals(CustomField.builder().name("new").value("5").build(), fields.get(0));
		List<CustomField> before = entry(vault.document, BANK).content().customFields();
		assertEquals(List.of(before.get(0), before.get(1),
			before.get(2).toBuilder().protectedValue(true).build()), fields.subList(1, 4));
		assertEquals(CustomField.builder().name("PIN").value("6").protectedValue(true).build(),
			fields.get(4), "a new field of a protected name is protected");
	}

	@Test
	@DisplayName("a name the user no longer protects is unprotected in every field, one they protect is protected")
	void toDocument_otherProtection_isTheUsersChoice()
	{
		vault.bank().setProtectedPropertyKeys(java.util.Set.of("customer"));

		assertEquals(List.of(false, true, false), entry(vault.save(), BANK).content().customFields()
			.stream().map(CustomField::protectedValue).toList());
	}

	static Stream<Arguments> editsOfTheUnprotectedField()
	{
		return Stream.of(Arguments.of("removed", List.of(pair("PIN", "2")), List.of(true)),
			Arguments.of("renamed", List.of(pair("old PIN", "4"), pair("PIN", "2")),
				List.of(false, true)),
			Arguments.of("removed and another one added",
				List.of(pair("PIN", "2"), pair("PIN", "7")), List.of(true, true)));
	}

	@ParameterizedTest(name = "of two fields of one name the unprotected one is {0}: the other stays protected")
	@MethodSource("editsOfTheUnprotectedField")
	void toDocument_editedFieldsOfOneName_neverLoseTheirProtection(final String edit,
		final List<KeyValuePair<String, String>> properties, final List<Boolean> expected)
	{
		SidecarVault mixed = withPins();
		mixed.bank().setProperties(new ArrayList<>(properties));
		mixed.bank().setLastModificationTime(CHANGE.atOffset(ZoneOffset.UTC));
		mixed.follow();

		assertEquals(expected, protectionOf(mixed.save()));
		assertEquals(expected, protectionOf(mixed.save()), "the next save writes the same");
	}

	@Test
	@DisplayName("a removed field nobody dated leaves the other field of its name protected too")
	void toDocument_removedFieldWithoutATime_leavesTheOtherProtected()
	{
		SidecarVault mixed = withPins();
		mixed.bank().setProperties(new ArrayList<>(List.of(pair("PIN", "2"))));

		assertEquals(List.of(true), protectionOf(mixed.save()));
	}

	/** The vault whose entry Bank has an unprotected PIN (4) before a protected one (2). */
	private static SidecarVault withPins()
	{
		SidecarVault filled = new SidecarVault();
		VaultEntry bank = entry(filled.document, BANK);
		List<CustomField> fields = bank.content().customFields();
		VaultEntry mixed = bank.toBuilder().content(
			bank.content().toBuilder().customFields(List.of(fields.get(2), fields.get(0))).build())
			.build();
		return new SidecarVault(filled.document.toBuilder().entries(
			filled.document.entries().stream().map(each -> each == bank ? mixed : each).toList())
			.build(), filled.blobs);
	}

	private static List<Boolean> protectionOf(final VaultDocument saved)
	{
		return entry(saved, BANK).content().customFields().stream().map(CustomField::protectedValue)
			.toList();
	}

	private static KeyValuePair<String, String> pair(final String name, final String value)
	{
		return KeyValuePair.<String, String> builder().key(name).value(value).build();
	}

	@Test
	@DisplayName("two entries with one id: the first keeps it, the other gets one that stays")
	void follow_entryIdUsedTwice_isRenewedOnce()
	{
		MysticCryptEntryModelBean copy = vault.bank().duplicate();
		vault.entriesOf(MAIL).add(copy);

		MappedDocument first = vault.sidecar.toDocument(vault.model, vault.at(SAVE));

		assertEquals(1, first.report().duplicateEntryIdsRenewed());
		assertEquals(uuid(BANK), vault.bank().getId().toString());
		assertEquals(copy.getId().toString(), first.document().entries().getLast().id());
		assertNull(first.document().entries().getLast().content().extensions());
		assertEquals(first.document(), vault.save());
	}

	@Test
	@DisplayName("of two entries with one id the one in its own group keeps it, wherever the other stands in the tree")
	void follow_entryIdUsedTwiceBeforeTheOriginal_staysWithTheOriginal()
	{
		MysticCryptEntryModelBean copy = vault.entriesOf(CARDS).getFirst().duplicate();
		vault.entriesOf(1).add(copy);

		VaultDocument saved = vault.save();

		assertEquals(entry(vault.document, VISA), entry(saved, VISA));
		assertNotEquals(uuid(VISA), copy.getId().toString());
		assertNull(saved.entries().getFirst().content().extensions());
	}

	@Test
	@DisplayName("one entry that stands in two groups becomes two, history included, and the next save writes the same")
	void follow_oneEntryInTwoGroups_becomesTwo()
	{
		vault.entriesOf(MAIL).add(vault.bank());

		VaultDocument first = vault.save();

		VaultEntry other = first.entries().getLast();
		assertNotEquals(uuid(BANK), other.id());
		assertEquals(2, other.history().size());
		assertEquals(entry(vault.document, BANK), entry(first, BANK));
		assertEquals(first, vault.save());
		assertEquals(vault.document.tombstones(), first.tombstones());
	}

	@Test
	@DisplayName("two groups with one id: the first in the tree keeps it, the other gets one of its own")
	void follow_groupIdUsedTwice_isRenewed()
	{
		vault.element(MAIL).getProperties().put(VaultSidecar.GROUP_ID_PROPERTY, uuid(BANKING));
		vault.follow();

		VaultDocument saved = vault.save();

		assertEquals("Banking", group(saved, BANKING).name());
		VaultGroup mail = saved.groups().getLast();
		assertEquals("Mail", mail.name());
		assertNull(mail.extensions());
		assertEquals(List.of(deleted(Tombstone.GROUP, MAIL)), saved.tombstones().subList(2, 3));
		assertEquals(mail.id(), entry(saved, POST).groupId());
	}

	@ParameterizedTest(name = "the group id {0} is none the document can carry: the group gets one of its own")
	@ValueSource(strings = { "no uuid", "00000000-0000-0000-0000-00000000000A", "1-1-1-1-1" })
	void follow_groupIdThatIsNoUuid_isReplaced(final String id)
	{
		vault.element(MAIL).getProperties().put(VaultSidecar.GROUP_ID_PROPERTY, id);

		MappedDocument saved = vault.sidecar.toDocument(vault.model, vault.at(SAVE));

		String own = saved.document().groups().getLast().id();
		assertEquals(UUID.fromString(own).toString(), own);
		assertEquals(own, vault.element(MAIL).getProperties().get(VaultSidecar.GROUP_ID_PROPERTY));
		VaultContentReader.readUtf8(
			VaultContentWriter.toCanonicalUtf8(saved.document(),
				VaultContentLimits.STARTING_VALUES),
			VaultContentLimits.STARTING_VALUES, ContentMinorVersion.SAME_OR_OLDER);
	}

	@Test
	@DisplayName("a closed vault, a model without a tree, is no deletion of everything")
	void follow_modelWithoutATree_changesNothing()
	{
		vault.sidecar.follow(ApplicationModelBean.builder().build(), vault.at(CHANGE));
		vault.sidecar.follow(LegacyModels.model(), vault.at(CHANGE));

		assertEquals(vault.document, vault.save());
	}

	@Test
	@DisplayName("a model without a tree is not written over a vault that has groups")
	void toDocument_modelWithoutATree_isRefused()
	{
		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> vault.sidecar.toDocument(ApplicationModelBean.builder().build(), vault.at(SAVE)));

		assertTrue(refusal.getMessage().contains("the vault has 4"), refusal.getMessage());
		assertEquals(vault.document, vault.save(), "the refusal leaves the sidecar as it was");
	}

	@Test
	@DisplayName("a legacy model gets a new vault id and the document the migration maps, and the next save writes the same")
	void forMigration_firstAndSecondSave_areOneIdentity()
	{
		MysticCryptEntryModelBean untimed = LegacyModels.entry(1, "untimed");
		untimed.setHistory(List.of(LegacyModels.entry(1, "untimed, before"),
			LegacyModels.entry(1, "timed, before").toBuilder()
				.lastModificationTime(OffsetDateTime.parse("2026-05-01T00:00:00Z")).build()));
		ApplicationModelBean legacy = LegacyModels.rootAndMykeys(List.of(untimed),
			List.of(LegacyModels.entry(2, "other")));
		legacy.setDataOfNodes(new LinkedHashMap<>(
			Map.of(2L, new ArrayList<>(List.of(LegacyModels.entry(3, "of an older build"))))));
		VaultDocument expected = VaultContentMapper.toDocument(legacy, LegacyModels.context())
			.document();

		VaultSidecar sidecar = VaultSidecar.forMigration(LegacyModels.context());
		VaultDocument first = sidecar.toDocument(legacy, LegacyModels.context()).document();
		VaultDocument second = sidecar.toDocument(legacy, vault.at(SAVE)).document();

		assertEquals(expected.groups().stream().map(VaultGroup::name).toList(),
			first.groups().stream().map(VaultGroup::name).toList());
		assertEquals(expected.lastModificationTime(), first.lastModificationTime());
		assertEquals(expected.entries().stream().map(VaultEntry::content).toList(),
			first.entries().stream().map(VaultEntry::content).toList());
		assertEquals(expected.entries().stream().map(VaultEntry::history).toList(),
			first.entries().stream().map(VaultEntry::history).toList());
		assertEquals(first, second);
	}

	@Test
	@DisplayName("the entries an older build kept beside the tree are their group's own after the first save, so deleting that group blocks no save")
	void forMigration_entriesOfAnOlderBuild_moveIntoTheirGroup()
	{
		MysticCryptEntryModelBean older = LegacyModels.entry(3, "of an older build");
		ApplicationModelBean legacy = LegacyModels.rootAndMykeys(List.of(),
			new ArrayList<>(List.of(LegacyModels.entry(2, "other"))));
		legacy.setDataOfNodes(new LinkedHashMap<>(Map.of(2L, new ArrayList<>(List.of(older)))));
		VaultSidecar sidecar = VaultSidecar.forMigration(vault.at(CHANGE));

		MappedDocument first = sidecar.toDocument(legacy, vault.at(CHANGE));

		assertEquals(1, first.report().dataOfNodesEntriesMoved());
		assertNull(legacy.getDataOfNodes());
		assertSame(older, LegacyModels.element(legacy, 2).getDefaultContent().getLast());
		legacy.getRootTreeAsMap().get(1L).getChildrenIds().remove(2L);
		legacy.getRootTreeAsMap().remove(2L);
		assertEquals(3, sidecar.toDocument(legacy, vault.at(SAVE)).document().tombstones().size());
	}

	@Test
	@DisplayName("entries an older build kept under a node that is no group are refused, and the model keeps them")
	void forMigration_entriesUnderNoGroup_areRefusedAndKept()
	{
		ApplicationModelBean legacy = LegacyModels.rootAndMykeys(List.of(),
			new ArrayList<>(List.of(LegacyModels.entry(2, "other"))));
		Map<Long, List<MysticCryptEntryModelBean>> beside = new LinkedHashMap<>(
			Map.of(2L, new ArrayList<>(List.of(LegacyModels.entry(3, "of an older build"))), 7L,
				new ArrayList<>(List.of(LegacyModels.entry(4, "under no group")))));
		legacy.setDataOfNodes(beside);
		VaultSidecar sidecar = VaultSidecar.forMigration(vault.at(CHANGE));

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> sidecar.follow(legacy, vault.at(CHANGE)));

		assertTrue(refusal.getMessage().contains("node 7"), refusal.getMessage());
		assertSame(beside, legacy.getDataOfNodes());
		assertEquals(1, LegacyModels.element(legacy, 2).getDefaultContent().size());
	}

	@Test
	@DisplayName("an entry with a modification time the document cannot hold is refused by its id")
	void follow_modificationTimeOutsideTheYears_isRefused()
	{
		MysticCryptEntryModelBean mail = vault.entriesOf(MAIL).getFirst();
		mail.setLastModificationTime(OffsetDateTime.of(10000, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC));

		VaultMappingException refusal = assertThrows(VaultMappingException.class, vault::follow);

		assertTrue(refusal.getMessage().contains("the entry " + mail.getId() + " "),
			refusal.getMessage());
	}

	@Test
	@DisplayName("a list that stands in the group and beside the tree is one list, not twice the entries")
	void forMigration_oneListInBothPlaces_isTakenOnce()
	{
		ApplicationModelBean legacy = LegacyModels.rootAndMykeys(List.of(),
			new ArrayList<>(List.of(LegacyModels.entry(2, "other"))));
		legacy.setDataOfNodes(
			new LinkedHashMap<>(Map.of(2L, LegacyModels.element(legacy, 2).getDefaultContent())));

		MappedDocument saved = VaultSidecar.forMigration(vault.at(CHANGE)).toDocument(legacy,
			vault.at(CHANGE));

		assertEquals(1, saved.document().entries().size());
		assertEquals(0, saved.report().dataOfNodesEntriesMoved());
	}

	@Test
	@DisplayName("a legacy model without a tree gets one root group, which the next save keeps")
	void forMigration_emptyTree_getsOneRootThatStays()
	{
		ApplicationModelBean legacy = ApplicationModelBean.builder().build();
		VaultSidecar sidecar = VaultSidecar.forMigration(vault.at(CHANGE));

		MappedDocument first = sidecar.toDocument(legacy, vault.at(SAVE));

		assertEquals(1, first.report().emptyTreeRepaired());
		assertEquals(List.of("root"),
			first.document().groups().stream().map(VaultGroup::name).toList());
		assertEquals(1L, legacy.getLastId());
		assertEquals(first.document(), sidecar.toDocument(legacy, vault.at(CHANGE)).document());
	}
}
