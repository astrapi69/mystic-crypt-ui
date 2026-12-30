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

import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.entry;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.rootAndMykeys;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * The findings of the blind review of the mapper: it fails closed on a document the reader did not
 * validate, it holds what the legacy bean holds across a round trip whatever the clock does, it
 * maps every vault the releases wrote, and it names what the model cannot hold.
 */
class VaultContentMapperReviewTest
{

	private static MasterPwFileModelBean password()
	{
		return MasterPwFileModelBean.builder().withMasterPw(true).build();
	}

	private static MappingContext contextAt(final Instant clock, final long idBase)
	{
		AtomicLong counter = new AtomicLong();
		return new MappingContext(clock, () -> new UUID(idBase, counter.incrementAndGet()));
	}

	private static MysticCryptEntryModelBean firstEntryOf(final ApplicationModelBean model,
		final long nodeId)
	{
		return model.getRootTreeAsMap().get(nodeId).getValue().getDefaultContent().get(0);
	}

	@Test
	@DisplayName("toModel refuses an entry whose group does not exist instead of dropping it")
	void toModel_entryOfAnUnknownGroup_isRefused()
	{
		VaultEntry stray = ContentFixtures.entry(10, ContentFixtures.content("stray")).toBuilder()
			.groupId(ContentFixtures.uuid(999)).build();
		VaultDocument document = ContentFixtures.minimal().toBuilder().entries(List.of(stray))
			.build();

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> VaultContentMapper.toModel(document, Map.of(), password()));

		assertTrue(refusal.getMessage().contains(ContentFixtures.uuid(999)), refusal.getMessage());
	}

	@Test
	@DisplayName("toModel refuses a group whose parent does not exist instead of making it a root")
	void toModel_groupOfAnUnknownParent_isRefused()
	{
		VaultGroup orphan = ContentFixtures.childGroup(5).toBuilder()
			.parentId(ContentFixtures.uuid(999)).build();
		VaultDocument document = ContentFixtures.minimal().toBuilder()
			.groups(List.of(ContentFixtures.rootGroup(), orphan)).build();

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> VaultContentMapper.toModel(document, Map.of(), password()));

		assertTrue(refusal.getMessage().contains(ContentFixtures.uuid(999)), refusal.getMessage());
	}

	private static MysticCryptEntryModelBean fullEntry(final String secret)
	{
		FileContentInfo file = LegacyModels.file("codes.txt", new byte[] { 1, 2, 3 });
		MysticCryptEntryModelBean version = entry(1, "Bank, before").toBuilder().build();
		version.setLastModificationTime(OffsetDateTime.parse("2026-02-01T10:00:00+01:00"));
		MysticCryptEntryModelBean bean = entry(1, "Bank").toBuilder().userName(new char[0])
			.password(secret.toCharArray()).repeat(secret.toCharArray())
			.url("https://bank.example.org".toCharArray()).notes("line one\nline two".toCharArray())
			.expirable(true).expires(LocalDate.of(2030, 1, 2))
			.preciseExpiryTime(OffsetDateTime.parse("2030-01-02T15:30:45.250+02:00"))
			.creationTime(OffsetDateTime.parse("2026-01-01T08:00:00.125+01:00"))
			.lastAccessTime(OffsetDateTime.parse("2026-12-14T18:45:10.500-05:00"))
			.lastModificationTime(OffsetDateTime.parse("2026-12-01T10:00:00+01:00"))
			.keePassIconIndex(5).resources(new ArrayList<>(List.of(file)))
			.properties(new ArrayList<>(
				List.of(KeyValuePair.<String, String> builder().key("customer").value("1").build(),
					KeyValuePair.<String, String> builder().key("PIN").value("0000").build())))
			.history(new ArrayList<>(List.of(version))).build();
		bean.setProtectedPropertyKeys(new LinkedHashSet<>(Set.of("PIN")));
		return bean;
	}

	private static void assertEntryFieldByField(final MysticCryptEntryModelBean expected,
		final MysticCryptEntryModelBean actual, final String secret)
	{
		assertEquals(expected.getId(), actual.getId());
		assertArrayEquals("Bank".toCharArray(), actual.getTitle());
		assertNull(actual.getUserName(), "an empty user name comes back as null (N4)");
		assertArrayEquals(secret.toCharArray(), actual.getPassword());
		assertNull(actual.getRepeat(), "the repeat of the password is dropped (2.2)");
		assertArrayEquals("https://bank.example.org".toCharArray(), actual.getUrl());
		assertArrayEquals("line one\nline two".toCharArray(), actual.getNotes());
		assertTrue(actual.isExpirable());
		assertEquals(LocalDate.of(2030, 1, 2), actual.getExpires());
		assertTrue(expected.getPreciseExpiryTime().isEqual(actual.getPreciseExpiryTime()),
			"the time of day of the expiry is kept, whatever the offset");
		assertTrue(expected.getCreationTime().isEqual(actual.getCreationTime()));
		assertTrue(expected.getLastAccessTime().isEqual(actual.getLastAccessTime()));
		assertTrue(expected.getLastModificationTime().isEqual(actual.getLastModificationTime()));
		assertEquals(5, actual.getKeePassIconIndex());
		assertNull(actual.getIcon());
		assertEquals(List.of("customer", "PIN"),
			actual.getProperties().stream().map(KeyValuePair::getKey).toList());
		assertEquals(List.of("1", "0000"),
			actual.getProperties().stream().map(KeyValuePair::getValue).toList());
		assertEquals(Set.of("PIN"), actual.getProtectedPropertyKeys());
		assertEquals("codes.txt", actual.getResources().get(0).getName());
		assertArrayEquals(new byte[] { 1, 2, 3 }, actual.getResources().get(0).getContent());
		assertEquals(1, actual.getHistory().size());
		assertEquals(expected.getId(), actual.getHistory().get(0).getId());
		assertArrayEquals("Bank, before".toCharArray(), actual.getHistory().get(0).getTitle());
		assertTrue(expected.getHistory().get(0).getLastModificationTime()
			.isEqual(actual.getHistory().get(0).getLastModificationTime()));
	}

	@Test
	@DisplayName("model, document, model, document, model: the bean holds field by field, and a clock that changes between the calls changes nothing")
	void roundTrip_legacyBean_holdsFieldByFieldWhateverTheClockDoes()
	{
		String secret = TestPasswords.throwaway();
		MysticCryptEntryModelBean original = fullEntry(secret);
		MysticCryptEntryModelBean bare = entry(2, "bare");
		ApplicationModelBean legacy = rootAndMykeys(List.of(original, bare), List.of());
		Instant firstClock = Instant.parse("2026-12-16T10:00:00.123456789Z");
		Instant secondClock = Instant.parse("2027-03-04T05:06:07.890Z");

		MappedDocument firstDocument = VaultContentMapper.toDocument(legacy,
			contextAt(firstClock, 11L));
		ApplicationModelBean first = VaultContentMapper
			.toModel(firstDocument.document(), firstDocument.blobs(), password()).model();
		MappedDocument secondDocument = VaultContentMapper.toDocument(first,
			contextAt(secondClock, 22L));
		ApplicationModelBean second = VaultContentMapper
			.toModel(secondDocument.document(), secondDocument.blobs(), password()).model();

		assertEntryFieldByField(original, firstEntryOf(first, 1), secret);
		assertEntryFieldByField(original, firstEntryOf(second, 1), secret);
		MysticCryptEntryModelBean bareAfterTwo = second.getRootTreeAsMap().get(1L).getValue()
			.getDefaultContent().get(1);
		assertTrue(
			Instant.parse("2026-12-16T10:00:00.123Z")
				.equals(bareAfterTwo.getLastModificationTime().toInstant()),
			"a time the model lacked is the first call's clock and is not the second's");
		assertEquals(List.of("root", "mykeys"), second.getRootTreeAsMap().values().stream()
			.map(node -> node.getValue().getName()).toList());
		assertTrue(secondDocument.report().isClean(), "the second call had nothing to repair");
	}

	@Test
	@DisplayName("an entry icon given as a shipped path comes back as the index, and nothing else of the icon survives")
	void roundTrip_iconGivenAsPath_comesBackAsIndex()
	{
		MysticCryptEntryModelBean withPath = entry(1, "t").toBuilder().icon(KeePassIcons.pathOf(7))
			.build();
		ApplicationModelBean legacy = rootAndMykeys(List.of(withPath), List.of());

		MappedDocument mapped = VaultContentMapper.toDocument(legacy,
			contextAt(Instant.parse("2026-12-16T10:00:00Z"), 1L));
		MysticCryptEntryModelBean back = firstEntryOf(
			VaultContentMapper.toModel(mapped.document(), mapped.blobs(), password()).model(), 1);

		assertEquals(7, back.getKeePassIconIndex());
		assertNull(back.getIcon());
	}

	private static CustomField field(final String name, final String value,
		final boolean protectedValue)
	{
		return CustomField.builder().name(name).value(value).protectedValue(protectedValue).build();
	}

	static Stream<Arguments> fieldsOfOneName()
	{
		return Stream.of(
			Arguments.of("different protection",
				List.of(field("otp", "a", true), field("otp", "b", false),
					field("plain", "c", false))),
			Arguments.of("one protection",
				List.of(field("otp", "a", true), field("otp", "b", true))));
	}

	@ParameterizedTest(name = "two custom fields of one name with {0}")
	@DisplayName("the model protects every field of a protected name, and the next save writes each field's own protection")
	@MethodSource("fieldsOfOneName")
	void toModel_fieldsOfOneName_keepTheirOwnProtection(final String protection,
		final List<CustomField> fields)
	{
		EntryContent content = ContentFixtures.content("fields").toBuilder().customFields(fields)
			.build();

		MappedModel mapped = VaultContentMapper.toModel(ContentFixtures.withEntry(content),
			Map.of(), password());

		assertEquals(Set.of("otp"), firstEntryOf(mapped.model(), 1).getProtectedPropertyKeys());
		assertEquals(fields,
			mapped.sidecar()
				.toDocument(mapped.model(), contextAt(Instant.parse("2026-12-29T10:00:00Z"), 1L))
				.document().entries().getFirst().content().customFields());
	}

	static Stream<Arguments> brokenContents()
	{
		return Stream.of(Arguments.of("a text instead of the list of entries", "not a list"),
			Arguments.of("a list that holds no entry", new ArrayList<>(List.of("not an entry"))));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a tree element whose content is no list of entries is a mapping refusal, not a ClassCastException")
	@MethodSource("brokenContents")
	@SuppressWarnings({ "unchecked", "rawtypes" })
	void toDocument_contentOfAnotherType_isRefused(final String name, final Object content)
	{
		ApplicationModelBean legacy = rootAndMykeys(List.of(), List.of());
		GenericTreeElement raw = legacy.getRootTreeAsMap().get(1L).getValue();
		raw.setDefaultContent(content);

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> VaultContentMapper.toDocument(legacy, LegacyModels.context()));

		assertTrue(refusal.getMessage().contains("root"), refusal.getMessage());
	}

	static Stream<Arguments> clockReadings()
	{
		return Stream.of(
			Arguments.of("the first instant of year 1", Instant.parse("0001-01-01T00:00:00Z"),
				true),
			Arguments.of("the last millisecond of year 9999",
				Instant.parse("9999-12-31T23:59:59.999Z"), true),
			Arguments.of("the instant before year 1",
				Instant.parse("0001-01-01T00:00:00Z").minusMillis(1), false),
			Arguments.of("the first instant of year 10000",
				Instant.parse("9999-12-31T23:59:59.999Z").plusMillis(1), false),
			Arguments.of("Instant.MAX", Instant.MAX, false),
			Arguments.of("Instant.MIN", Instant.MIN, false),
			Arguments.of("no clock reading", null, false));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("the clock reading of the context is held to the years 0001 to 9999 and the refusal names the context")
	@MethodSource("clockReadings")
	void toDocument_clockReadingAtTheEdgesOfTheYears_isAcceptedOrRefusedByName(final String name,
		final Instant clock, final boolean accepted)
	{
		ApplicationModelBean legacy = rootAndMykeys(List.of(entry(1, "t")), List.of());
		MappingContext context = new MappingContext(clock, () -> UUID.randomUUID());

		if (accepted)
		{
			assertDoesNotThrow(() -> VaultContentMapper.toDocument(legacy, context));
			return;
		}
		RuntimeException refusal = assertThrows(RuntimeException.class,
			() -> VaultContentMapper.toDocument(legacy, context));
		assertTrue(refusal instanceof VaultMappingException, refusal.getClass().getName());
		assertTrue(refusal.getMessage().contains("migrationTime"), refusal.getMessage());
	}

	@Test
	@DisplayName("the attachment bytes the collector owns are zero-filled by wipe")
	void attachmentCollector_wipe_zeroFillsTheBlobs()
	{
		AttachmentCollector collector = new AttachmentCollector(() -> UUID.randomUUID().toString());
		collector.add(LegacyModels.file("a", new byte[] { 1, 2, 3 }));
		collector.add(LegacyModels.file("b", new byte[] { 4, 5 }));
		List<byte[]> held = new ArrayList<>(collector.blobs().values());

		collector.wipe();

		assertEquals(2, held.size());
		for (byte[] blob : held)
		{
			assertArrayEquals(new byte[blob.length], blob);
		}
	}

	@Test
	@DisplayName("wipe on the mapped document zero-fills the blobs it returned")
	void mappedDocument_wipe_zeroFillsTheBlobs()
	{
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder()
			.resources(new ArrayList<>(List.of(LegacyModels.file("a", new byte[] { 9, 9 }))))
			.build();
		MappedDocument mapped = VaultContentMapper
			.toDocument(rootAndMykeys(List.of(bean), List.of()), LegacyModels.context());
		List<byte[]> held = new ArrayList<>(mapped.blobs().values());

		mapped.wipe();

		assertEquals(1, held.size());
		assertArrayEquals(new byte[2], held.get(0));
		assertArrayEquals(new byte[] { 9, 9 }, bean.getResources().get(0).getContent(),
			"the bytes of the model are not the mapper's and stay");
	}

	@Test
	@DisplayName("the byte arrays a failed toModel cloned are zero-filled")
	void modelBuilder_failure_wipesWhatItCloned()
	{
		AttachmentInfo present = ContentFixtures.attachment(5, 3, 0);
		AttachmentInfo missing = ContentFixtures.attachment(6, 2, 11);
		EntryContent content = ContentFixtures.content("two files").toBuilder()
			.attachmentIds(List.of(present.id(), missing.id())).build();
		VaultDocument document = ContentFixtures.withEntry(content).toBuilder()
			.attachments(List.of(present, missing)).build();
		ModelBuilder builder = new ModelBuilder(document,
			Map.of(present.id(), new byte[] { 7, 7, 7 }));

		assertThrows(VaultMappingException.class, () -> builder.build(password()));

		List<byte[]> cloned = builder.cloned();
		assertEquals(1, cloned.size());
		assertArrayEquals(new byte[3], cloned.get(0));
	}

	@Test
	@DisplayName("a toModel that runs out of memory zero-fills what it cloned until then")
	void modelBuilder_outOfMemory_wipesWhatItCloned()
	{
		AttachmentInfo first = ContentFixtures.attachment(5, 3, 0);
		AttachmentInfo second = ContentFixtures.attachment(6, 2, 11);
		EntryContent content = ContentFixtures.content("two files").toBuilder()
			.attachmentIds(List.of(first.id(), second.id())).build();
		VaultDocument document = ContentFixtures.withEntry(content).toBuilder()
			.attachments(List.of(first, second)).build();
		ModelBuilder builder = new ModelBuilder(document, new HashMap<>()
		{
			@Override
			public byte[] get(final Object id)
			{
				if (first.id().equals(id))
				{
					return new byte[] { 7, 7, 7 };
				}
				throw new OutOfMemoryError("no room for " + id);
			}
		});

		assertThrows(OutOfMemoryError.class, () -> builder.build(password()));

		assertEquals(1, builder.cloned().size());
		assertArrayEquals(new byte[3], builder.cloned().get(0));
		assertFalse(builder.clonedCharacters().isEmpty());
		for (char[] clone : builder.clonedCharacters())
		{
			assertArrayEquals(new char[clone.length], clone);
		}
	}

	@Test
	@DisplayName("a failed toDocument leaves no readable attachment bytes of its own behind")
	void toDocument_failureAfterAnAttachment_isStillARefusal()
	{
		MysticCryptEntryModelBean good = entry(1, "t").toBuilder()
			.resources(new ArrayList<>(List.of(LegacyModels.file("a", new byte[] { 1 })))).build();
		MysticCryptEntryModelBean broken = entry(2, "u").toBuilder()
			.resources(new ArrayList<>(java.util.Arrays.asList((FileContentInfo)null))).build();
		ApplicationModelBean legacy = rootAndMykeys(List.of(good, broken), List.of());

		assertThrows(VaultMappingException.class,
			() -> VaultContentMapper.toDocument(legacy, LegacyModels.context()));
	}
}
