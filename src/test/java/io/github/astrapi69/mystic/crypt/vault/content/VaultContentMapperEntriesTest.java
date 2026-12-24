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

import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.MIGRATION_CUT;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.context;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.entry;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.entryId;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.rootAndMykeys;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.collection.pair.KeySetPair;
import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * The entries of today's model on their way into the 9.0 document (docs/vault-content-9.0.md, 2.6
 * and 4.4): what is mapped under which name, the expiry rule of decision 4, the icon rule of
 * decision 5, the times a migration has to give, and what is dropped.
 */
class VaultContentMapperEntriesTest
{

	private static MappedDocument mapOne(final MysticCryptEntryModelBean entry)
	{
		return VaultContentMapper.toDocument(rootAndMykeys(List.of(entry), List.of()), context());
	}

	private static EntryContent contentOf(final MysticCryptEntryModelBean entry)
	{
		return mapOne(entry).document().entries().get(0).content();
	}

	@Test
	@DisplayName("the five text members and the expiry flag reach the entry, an empty user name does not")
	void toDocument_textMembers_areMapped()
	{
		String secret = TestPasswords.throwaway();
		MysticCryptEntryModelBean bean = entry(1, "Example Bank").toBuilder().userName(new char[0])
			.password(secret.toCharArray()).url("https://bank.example.org".toCharArray())
			.notes("line one\nline two".toCharArray()).build();

		EntryContent content = contentOf(bean);

		assertArrayEquals("Example Bank".toCharArray(), content.title());
		assertNull(content.userName());
		assertArrayEquals(secret.toCharArray(), content.password());
		assertArrayEquals("https://bank.example.org".toCharArray(), content.url());
		assertArrayEquals("line one\nline two".toCharArray(), content.notes());
		assertNull(content.expires());
	}

	@Test
	@DisplayName("an empty password and empty notes stay real empty strings, an unset one stays absent")
	void toDocument_emptyAndUnsetText_areKeptApart()
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder().password(new char[0]).notes(null)
			.build();

		EntryContent content = contentOf(bean);

		assertArrayEquals(new char[0], content.password());
		assertNull(content.notes());
	}

	@Test
	@DisplayName("the repeat of the password and the show-password flag are not stored")
	void toDocument_repeatAndShowPassword_areDropped()
	{
		String secret = TestPasswords.throwaway();
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder().repeat(secret.toCharArray())
			.showPassword(true).build();

		VaultDocument document = mapOne(bean).document();

		String json = new String(
			VaultContentWriter.toCanonicalUtf8(document, VaultContentLimits.STARTING_VALUES),
			StandardCharsets.UTF_8);
		assertFalse(json.contains(secret), "the repeat of a password must not reach the document");
		assertFalse(json.contains("showPassword"), json);
	}

	static Stream<Arguments> expiries()
	{
		LocalDate feb = LocalDate.of(2027, 2, 1);
		OffsetDateTime jan = OffsetDateTime.parse("2027-01-01T10:00:00Z");
		OffsetDateTime febWithTime = OffsetDateTime.parse("2027-02-01T10:30:15Z");
		return Stream.of(
			Arguments.of("a date the user set after an import wins over the stale precise time",
				true, feb, jan, Boolean.TRUE, Instant.parse("2027-02-01T00:00:00Z")),
			Arguments.of("a precise time on the same day keeps its time of day", true, feb,
				febWithTime, Boolean.TRUE, Instant.parse("2027-02-01T10:30:15Z")),
			Arguments.of("a precise time whose UTC day differs loses, though its local day matches",
				true, feb, OffsetDateTime.parse("2027-02-01T01:00:00+05:00"), Boolean.TRUE,
				Instant.parse("2027-02-01T00:00:00Z")),
			Arguments.of("a date alone is midnight UTC", true, feb, null, Boolean.TRUE,
				Instant.parse("2027-02-01T00:00:00Z")),
			Arguments.of("a precise time alone is kept", true, null, jan, Boolean.TRUE,
				Instant.parse("2027-01-01T10:00:00Z")),
			Arguments.of("an entry that expires without a date has no time", true, null, null,
				Boolean.TRUE, null),
			Arguments.of("an entry that does not expire has no date, however many it holds", false,
				feb, jan, null, null));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("expiries")
	void toDocument_expiry_followsDecision4(final String name, final boolean expirable,
		final LocalDate day, final OffsetDateTime precise, final Boolean expectedExpires,
		final Instant expectedTime)
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder().expirable(expirable).expires(day)
			.preciseExpiryTime(precise).build();

		EntryContent content = contentOf(bean);

		assertEquals(expectedExpires, content.expires());
		assertEquals(expectedTime, content.expiryTime());
	}

	@Test
	@DisplayName("a date held by an entry that does not expire is dropped, counted")
	void toDocument_dateWithoutExpiry_isCounted()
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder().expires(LocalDate.of(2027, 2, 1))
			.build();

		assertEquals(1, mapOne(bean).report().expiryDatesDropped());
	}

	static Stream<Arguments> icons()
	{
		return Stream.of(Arguments.of("a shipped path", null, "img/keepass/C66_Money.png", 66, 0),
			Arguments.of("an index", 12, null, 12, 0),
			Arguments.of("an index and a path that disagree, the index wins", 3,
				"img/keepass/C66_Money.png", 3, 0),
			Arguments.of("the highest index", 68, null, 68, 0),
			Arguments.of("an index above the highest", 69, null, null, 1),
			Arguments.of("a negative index", -1, null, null, 1),
			Arguments.of("a path that is not shipped", null, "somewhere/else.png", null, 1),
			Arguments.of("no icon at all", null, null, null, 0));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("icons")
	void toDocument_icon_becomesAnIndexOrNone(final String name, final Integer index,
		final String path, final Integer expected, final int dropped)
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder().keePassIconIndex(index)
			.icon(path).build();

		MappedDocument mapped = mapOne(bean);

		assertEquals(expected, mapped.document().entries().get(0).content().iconIndex());
		assertEquals(dropped, mapped.report().iconsDropped());
	}

	@Test
	@DisplayName("a modification time is the entry's own, else the newest of its history, else its creation, else the migration time")
	void toDocument_modificationTime_followsTheRuleOf26()
	{
		OffsetDateTime created = OffsetDateTime.parse("2026-03-01T08:15:30.250Z");
		OffsetDateTime own = OffsetDateTime.parse("2026-12-01T10:00:00Z");
		MysticCryptEntryModelBean older = entry(1, "v1").toBuilder()
			.lastModificationTime(OffsetDateTime.parse("2026-05-01T00:00:00Z")).build();
		MysticCryptEntryModelBean newer = entry(1, "v2").toBuilder()
			.lastModificationTime(OffsetDateTime.parse("2026-06-01T00:00:00Z")).build();

		EntryContent ownTime = contentOf(
			entry(1, "t").toBuilder().lastModificationTime(own).creationTime(created).build());
		EntryContent fromHistory = contentOf(
			entry(1, "t").toBuilder().creationTime(created).history(List.of(newer, older)).build());
		EntryContent fromCreation = contentOf(
			entry(1, "t").toBuilder().creationTime(created).build());
		EntryContent nothing = contentOf(entry(1, "t"));

		assertEquals(own.toInstant(), ownTime.lastModificationTime());
		assertEquals(Instant.parse("2026-06-01T00:00:00Z"), fromHistory.lastModificationTime());
		assertEquals(created.toInstant(), fromCreation.lastModificationTime());
		assertEquals(MIGRATION_CUT, nothing.lastModificationTime());
	}

	@Test
	@DisplayName("the access time is not used as a modification time")
	void toDocument_accessTime_isNotAModificationTime()
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder()
			.lastAccessTime(OffsetDateTime.parse("2026-12-14T18:45:10.500Z")).build();

		EntryContent content = contentOf(bean);

		assertEquals(Instant.parse("2026-12-14T18:45:10.500Z"), content.lastAccessTime());
		assertEquals(MIGRATION_CUT, content.lastModificationTime());
	}

	@Test
	@DisplayName("the move time is the creation time, else the migration time; times are cut to milliseconds, in UTC")
	void toDocument_moveTimeAndPrecision_followTheRuleOf26()
	{
		OffsetDateTime created = OffsetDateTime.parse("2026-03-01T09:15:30.250999999+01:00");

		VaultEntry created1 = mapOne(entry(1, "t").toBuilder().creationTime(created).build())
			.document().entries().get(0);
		VaultEntry none = mapOne(entry(1, "t")).document().entries().get(0);

		assertEquals(Instant.parse("2026-03-01T08:15:30.250Z"), created1.lastMoveTime());
		assertEquals(Instant.parse("2026-03-01T08:15:30.250Z"), created1.content().creationTime());
		assertEquals(MIGRATION_CUT, none.lastMoveTime());
		assertNull(none.content().creationTime());
	}

	@Test
	@DisplayName("a time outside the years 0001 to 9999 is refused, naming the member")
	void toDocument_timeOutsideTheYears_isRefused()
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder()
			.creationTime(OffsetDateTime.of(10000, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC)).build();

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> mapOne(bean));

		assertTrue(refusal.getMessage().contains("creationTime"), refusal.getMessage());
	}

	@Test
	@DisplayName("custom fields keep their order and duplicate names, and the protected keys become flags")
	void toDocument_properties_becomeCustomFields()
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder()
			.properties(new ArrayList<>(
				List.of(pair("PIN", "0000"), pair("customer", "1"), pair("customer", "2"))))
			.build();
		bean.setProtectedPropertyKeys(new LinkedHashSet<>(Set.of("PIN")));

		List<CustomField> fields = contentOf(bean).customFields();

		assertEquals(List.of("PIN", "customer", "customer"),
			fields.stream().map(CustomField::name).toList());
		assertEquals(List.of("0000", "1", "2"), fields.stream().map(CustomField::value).toList());
		assertEquals(List.of(true, false, false),
			fields.stream().map(CustomField::protectedValue).toList());
	}

	private static KeyValuePair<String, String> pair(final String key, final String value)
	{
		return KeyValuePair.<String, String> builder().key(key).value(value).build();
	}

	@Test
	@DisplayName("an entry id is kept where it is unique; a second use gets a new id, counted")
	void toDocument_entryIds_areUniqueAfterTheMapping()
	{
		MysticCryptEntryModelBean first = entry(1, "first");
		MysticCryptEntryModelBean second = entry(1, "second");
		MysticCryptEntryModelBean unset = entry(2, "unset").toBuilder().id(null).build();

		MappedDocument mapped = VaultContentMapper
			.toDocument(rootAndMykeys(List.of(first, second, unset), List.of()), context());

		List<String> ids = mapped.document().entries().stream().map(VaultEntry::id).toList();
		assertEquals(entryId(1).toString(), ids.get(0));
		assertNotEquals(ids.get(0), ids.get(1));
		assertEquals(3, ids.stream().distinct().count());
		assertEquals(1, mapped.report().duplicateEntryIdsRenewed());
	}

	@Test
	@DisplayName("a history version becomes a version of the entry, without an identity of its own")
	void toDocument_history_becomesVersions()
	{
		MysticCryptEntryModelBean version = entry(1, "older").toBuilder()
			.lastModificationTime(OffsetDateTime.parse("2026-05-01T00:00:00Z")).build();
		MysticCryptEntryModelBean bean = entry(1, "now").toBuilder()
			.history(List.of(version, entry(1, "oldest"))).build();

		VaultEntry mapped = mapOne(bean).document().entries().get(0);

		assertEquals(List.of("older", "oldest"),
			mapped.history().stream().map(past -> new String(past.title())).toList());
		assertEquals(Instant.parse("2026-05-01T00:00:00Z"),
			mapped.history().get(0).lastModificationTime());
		assertEquals(MIGRATION_CUT, mapped.history().get(1).lastModificationTime());
	}

	@Test
	@DisplayName("an entry that holds dateTimesOfModification is refused, not dropped")
	void toDocument_dateTimesOfModification_areRefused()
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder()
			.dateTimesOfModification(new KeySetPair<>("key", Set.of())).build();

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> mapOne(bean));

		assertTrue(refusal.getMessage().contains("dateTimesOfModification"), refusal.getMessage());
	}

	@Test
	@DisplayName("entries of an older build's dataOfNodes are appended to their group, counted")
	void toDocument_dataOfNodes_isAppendedToTheGroup()
	{
		ApplicationModelBean model = rootAndMykeys(List.of(entry(1, "own")), List.of());
		model.setDataOfNodes(Map.of(2L, List.of(entry(2, "moved"))));

		MappedDocument mapped = VaultContentMapper.toDocument(model, context());

		VaultGroup mykeys = LegacyModels.group(mapped.document(), "mykeys");
		assertEquals(List.of("own", "moved"), mapped.document().entries().stream()
			.map(entry -> new String(entry.content().title())).toList());
		assertEquals(mykeys.id(), mapped.document().entries().get(1).groupId());
		assertEquals(1, mapped.report().dataOfNodesEntriesMoved());
	}

	@Test
	@DisplayName("dataOfNodes entries under a node that does not exist are refused")
	void toDocument_dataOfNodesUnderNoNode_isRefused()
	{
		ApplicationModelBean model = rootAndMykeys(List.of(), List.of());
		model.setDataOfNodes(Map.of(99L, List.of(entry(2, "lost"))));

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> VaultContentMapper.toDocument(model, context()));

		assertTrue(refusal.getMessage().contains("99"), refusal.getMessage());
	}

	@Test
	@DisplayName("an attachment gets a new id, a SHA-256 computed from its bytes and its own blob; the MD5 checksum and the path are not copied")
	void toDocument_attachment_isIndexedAndItsBytesAreKept()
	{
		byte[] hello = "hello".getBytes(StandardCharsets.UTF_8);
		FileContentInfo file = LegacyModels.file("note.txt", hello);
		file.setChecksum("5d41402abc4b2a76b9719d911017c592");
		file.setPath("/home/someone/note.txt");
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder()
			.resources(new ArrayList<>(List.of(file))).build();

		MappedDocument mapped = mapOne(bean);

		AttachmentInfo info = mapped.document().attachments().get(0);
		assertEquals("note.txt", info.name());
		assertEquals(5, info.length());
		assertEquals(0, info.offset());
		assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
			info.sha256());
		assertNull(info.contentType());
		assertEquals(List.of(info.id()),
			mapped.document().entries().get(0).content().attachmentIds());
		assertArrayEquals(hello, mapped.blobs().get(info.id()));
	}

	@Test
	@DisplayName("attachments are never shared: each one has its own blob, offsets follow the container's layout")
	void toDocument_severalAttachments_haveOwnBlobsAndLayoutOffsets()
	{
		FileContentInfo first = LegacyModels.file("a", "hello".getBytes(StandardCharsets.UTF_8));
		FileContentInfo same = LegacyModels.file("b", "hello".getBytes(StandardCharsets.UTF_8));
		FileContentInfo empty = LegacyModels.file("c", null);
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder()
			.resources(new ArrayList<>(List.of(first, same, empty)))
			.history(List.of(entry(1, "v").toBuilder()
				.resources(new ArrayList<>(List.of(LegacyModels.file("d", new byte[] { 1, 2 }))))
				.build()))
			.build();

		MappedDocument mapped = mapOne(bean);

		List<AttachmentInfo> attachments = mapped.document().attachments();
		assertEquals(4, attachments.size());
		assertEquals(4, mapped.blobs().size());
		long expectedOffset = 0;
		for (AttachmentInfo attachment : attachments)
		{
			assertEquals(expectedOffset, attachment.offset());
			expectedOffset += 8 + attachment.length();
		}
		assertEquals(4, attachments.stream().map(AttachmentInfo::id).distinct().count());
		assertEquals(0, attachments.stream().filter(info -> info.name().equals("c")).findFirst()
			.orElseThrow().length());
	}

	@Test
	@DisplayName("the document made from an entry with attachments and history passes the writer and the reader")
	void toDocument_entryWithEverything_passesTheWriterAndTheReader()
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder()
			.resources(new ArrayList<>(List.of(LegacyModels.file("a", new byte[] { 1 }))))
			.history(List.of(entry(1, "v").toBuilder()
				.resources(new ArrayList<>(List.of(LegacyModels.file("b", new byte[] { 2 }))))
				.build()))
			.build();

		VaultDocument document = mapOne(bean).document();

		byte[] bytes = VaultContentWriter.toCanonicalUtf8(document,
			VaultContentLimits.STARTING_VALUES);
		assertEquals(document, VaultContentReader.readUtf8(bytes,
			VaultContentLimits.STARTING_VALUES, ContentMinorVersion.SAME_OR_OLDER));
	}
}
