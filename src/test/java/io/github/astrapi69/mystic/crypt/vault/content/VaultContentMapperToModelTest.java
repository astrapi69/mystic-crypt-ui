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

import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.context;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.entry;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.entryId;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.rootAndMykeys;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;

/**
 * The 9.0 document on its way into today's model, and the round trip of today's model through the
 * document (docs/vault-content-9.0.md, section 4, read both ways; decision 11 for the sign-in).
 */
class VaultContentMapperToModelTest
{

	private static MasterPwFileModelBean signIn(final boolean withMasterPw,
		final boolean withKeyFile)
	{
		MasterPwFileModelBean bean = new MasterPwFileModelBean();
		bean.setWithMasterPw(withMasterPw);
		bean.setWithKeyFile(withKeyFile);
		return bean;
	}

	private static MasterPwFileModelBean password()
	{
		return signIn(true, false);
	}

	static Stream<Arguments> signInVariants()
	{
		return Stream.of(Arguments.of("a master password", true, false),
			Arguments.of("a key file", false, true),
			Arguments.of("a master password and a key file", true, true));
	}

	@ParameterizedTest(name = "the model of a vault opened with {0} carries both flags as given")
	@MethodSource("signInVariants")
	void toModel_signInOfTheOpenCall_isSetAsGiven(final String variant, final boolean withMasterPw,
		final boolean withKeyFile)
	{
		MasterPwFileModelBean given = signIn(withMasterPw, withKeyFile);

		MappedModel mapped = VaultContentMapper.toModel(ContentFixtures.minimal(), Map.of(), given);

		assertSame(given, mapped.model().getMasterPwFileModelBean());
		assertEquals(withMasterPw, mapped.model().getMasterPwFileModelBean().isWithMasterPw());
		assertEquals(withKeyFile, mapped.model().getMasterPwFileModelBean().isWithKeyFile());
	}

	@Test
	@DisplayName("sign-in data that are missing or of the undefined variant are refused, since such a model saves nothing")
	void toModel_undefinedSignIn_isRefused()
	{
		VaultDocument document = ContentFixtures.minimal();

		assertThrows(IllegalArgumentException.class,
			() -> VaultContentMapper.toModel(document, Map.of(), null));
		assertThrows(IllegalArgumentException.class,
			() -> VaultContentMapper.toModel(document, Map.of(), signIn(false, false)));
	}

	@Test
	@DisplayName("groups become nodes numbered in document order, with parent and child ids and the user's order")
	void toModel_groups_becomeNodes()
	{
		VaultDocument document = ContentFixtures.minimal().toBuilder()
			.groups(List.of(ContentFixtures.rootGroup(), ContentFixtures.childGroup(7),
				ContentFixtures.childGroup(3), ContentFixtures.childGroup(5)))
			.build();

		ApplicationModelBean model = VaultContentMapper.toModel(document, Map.of(), password())
			.model();

		var nodes = model.getRootTreeAsMap();
		assertEquals(List.of(1L, 2L, 3L, 4L), List.copyOf(nodes.keySet()));
		assertNull(nodes.get(1L).getParentId());
		assertEquals(List.of(2L, 3L, 4L), List.copyOf(nodes.get(1L).getChildrenIds()));
		assertEquals(1L, nodes.get(3L).getParentId());
		assertEquals("group 7", nodes.get(2L).getDisplayValue());
		assertEquals("group 7", nodes.get(2L).getValue().getName());
		assertEquals(4L, model.getLastId());
		assertFalse(model.isDirty());
	}

	@Test
	@DisplayName("the KeePass members of a group become the properties the import writes")
	void toModel_keePassMembersOfAGroup_becomeProperties()
	{
		VaultGroup group = ContentFixtures.rootGroup().toBuilder()
			.keepassUuid("9b1e3d5f-7a92-4c04-b6d8-0f2a4c6e8b13").iconIndex(66).recycleBin(false)
			.creationTime(Instant.parse("2026-03-01T08:15:30.250Z")).expires(true)
			.expiryTime(Instant.parse("2027-01-01T00:00:00Z")).build();
		VaultDocument document = ContentFixtures.minimal().toBuilder().groups(List.of(group))
			.build();

		var element = VaultContentMapper.toModel(document, Map.of(), password()).model()
			.getRootTreeAsMap().get(1L).getValue();

		var properties = element.getProperties();
		assertEquals(UUID.fromString("9b1e3d5f-7a92-4c04-b6d8-0f2a4c6e8b13"),
			properties.get("keepass.uuid"));
		assertEquals(66, properties.get("keepass.iconIndex"));
		assertEquals(Boolean.FALSE, properties.get("keepass.recycleBin"));
		assertEquals("2026-03-01T08:15:30.250Z", properties.get("keepass.creationTime"));
		assertEquals(Boolean.TRUE, properties.get("keepass.expires"));
		assertEquals("2027-01-01T00:00:00Z", properties.get("keepass.expiryTime"));
		assertEquals("img/keepass/C66_Money.png", element.getIconPath());
	}

	@Test
	@DisplayName("an entry's members become the bean's: characters, expiry, times, icon, fields, protected keys")
	void toModel_entry_becomesABean()
	{
		String secret = TestPasswords.throwaway();
		EntryContent content = EntryContent.builder().title("Bank".toCharArray())
			.userName("holder".toCharArray()).password(secret.toCharArray())
			.url("https://bank.example.org".toCharArray()).notes("line one\nline two".toCharArray())
			.iconIndex(66).expires(true).expiryTime(Instant.parse("2027-06-30T00:00:00Z"))
			.creationTime(Instant.parse("2026-03-01T08:15:30.250Z"))
			.lastAccessTime(Instant.parse("2026-12-14T18:45:10.500Z"))
			.lastModificationTime(Instant.parse("2026-12-01T10:00:00Z"))
			.customFields(List.of(CustomField.builder().name("customer").value("1").build(),
				CustomField.builder().name("PIN").value("0000").protectedValue(true).build()))
			.build();
		VaultDocument document = ContentFixtures.minimal().toBuilder()
			.entries(List.of(ContentFixtures.entry(10, content))).build();

		MysticCryptEntryModelBean bean = VaultContentMapper.toModel(document, Map.of(), password())
			.model().getRootTreeAsMap().get(1L).getValue().getDefaultContent().get(0);

		assertEquals(ContentFixtures.uuid(10), bean.getId().toString());
		assertArrayEquals("Bank".toCharArray(), bean.getTitle());
		assertArrayEquals("holder".toCharArray(), bean.getUserName());
		assertArrayEquals(secret.toCharArray(), bean.getPassword());
		assertArrayEquals("line one\nline two".toCharArray(), bean.getNotes());
		assertTrue(bean.isExpirable());
		assertEquals(LocalDate.of(2027, 6, 30), bean.getExpires());
		assertEquals(OffsetDateTime.parse("2027-06-30T00:00:00Z"), bean.getPreciseExpiryTime());
		assertEquals(OffsetDateTime.parse("2026-03-01T08:15:30.250Z"), bean.getCreationTime());
		assertEquals(66, bean.getKeePassIconIndex());
		assertEquals(List.of("customer", "PIN"),
			bean.getProperties().stream().map(KeyValuePair::getKey).toList());
		assertEquals(Set.of("PIN"), bean.getProtectedPropertyKeys());
		assertNull(bean.getRepeat());
		assertFalse(bean.isShowPassword());
	}

	@Test
	@DisplayName("history versions carry the entry's id, attachments come with their bytes")
	void toModel_historyAndAttachments_reachTheBean()
	{
		AttachmentInfo info = ContentFixtures.attachment(5, 5, 0);
		EntryContent version = ContentFixtures.content("older");
		EntryContent content = ContentFixtures.content("now").toBuilder()
			.attachmentIds(List.of(info.id())).build();
		VaultEntry entry = ContentFixtures.entry(10, content).toBuilder().history(List.of(version))
			.build();
		VaultDocument document = ContentFixtures.minimal().toBuilder().entries(List.of(entry))
			.attachments(List.of(info)).build();
		byte[] hello = "hello".getBytes(StandardCharsets.UTF_8);

		MysticCryptEntryModelBean bean = VaultContentMapper
			.toModel(document, Map.of(info.id(), hello), password()).model().getRootTreeAsMap()
			.get(1L).getValue().getDefaultContent().get(0);

		assertEquals(1, bean.getHistory().size());
		assertEquals(bean.getId(), bean.getHistory().get(0).getId());
		assertArrayEquals("older".toCharArray(), bean.getHistory().get(0).getTitle());
		assertEquals("file 5", bean.getResources().get(0).getName());
		assertArrayEquals(hello, bean.getResources().get(0).getContent());
	}

	@Test
	@DisplayName("an attachment without its bytes is refused")
	void toModel_attachmentWithoutBytes_isRefused()
	{
		AttachmentInfo info = ContentFixtures.attachment(5, 5, 0);
		VaultDocument document = ContentFixtures.withAttachments(info);

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> VaultContentMapper.toModel(document, Map.of(), password()));

		assertTrue(refusal.getMessage().contains(info.id()), refusal.getMessage());
	}

	@Test
	@DisplayName("what today's objects have no place for is named, one fact per line")
	void toModel_whatTheModelCannotCarry_isNamed()
	{
		VaultDocument document = ContentFixtures.minimal().toBuilder()
			.tombstones(List.of(Tombstone.builder().objectType("entry")
				.objectId(ContentFixtures.uuid(50)).deletionTime(ContentFixtures.TIME).build()))
			.approvedPlugins(List.of(ApprovedPlugin.builder().pluginId("p").version("1")
				.zipSha256("0".repeat(64)).build()))
			.extensions(
				new io.github.astrapi69.mystic.crypt.vault.json.JsonValue.JsonObject(Map.of()))
			.build();

		List<String> notCarried = VaultContentMapper.toModel(document, Map.of(), password())
			.notCarried();

		assertTrue(notCarried.stream().anyMatch(fact -> fact.contains("vault id")),
			notCarried.toString());
		assertTrue(notCarried.contains("tombstones: 1"), notCarried.toString());
		assertTrue(notCarried.contains("approved plugins: 1"), notCarried.toString());
		assertTrue(notCarried.contains("extensions and unknown members: 1"), notCarried.toString());
	}

	@Test
	@DisplayName("a document read from the canonical example becomes a model with its entries and attachment")
	void toModel_canonicalExample_becomesAModel()
	{
		VaultDocument document = VaultContentReader.readUtf8(
			ContentFixtures.exampleText().getBytes(StandardCharsets.UTF_8),
			VaultContentLimits.STARTING_VALUES, ContentMinorVersion.SAME_OR_OLDER);
		String attachmentId = document.attachments().get(0).id();

		MappedModel mapped = VaultContentMapper.toModel(document,
			Map.of(attachmentId, "hello".getBytes(StandardCharsets.UTF_8)), password());

		var banking = mapped.model().getRootTreeAsMap().get(3L).getValue();
		assertEquals("Banking", banking.getName());
		assertEquals(1, banking.getDefaultContent().size());
		assertEquals(1, banking.getDefaultContent().get(0).getHistory().size());
		assertEquals(1, banking.getDefaultContent().get(0).getResources().size());
		assertTrue(mapped.notCarried().contains("tombstones: 1"), mapped.notCarried().toString());
	}

	@Test
	@DisplayName("today's model through the document and back and through the document again gives the same content")
	void roundTrip_modelDocumentModelDocument_keepsWhatTheModelHolds()
	{
		MysticCryptEntryModelBean bean = entry(1, "Bank").toBuilder()
			.userName("holder".toCharArray()).password(TestPasswords.throwawayChars())
			.url("https://bank.example.org".toCharArray()).notes("a\nb".toCharArray())
			.expirable(true).expires(LocalDate.of(2027, 1, 1))
			.preciseExpiryTime(OffsetDateTime.parse("2027-01-01T10:30:00Z"))
			.creationTime(OffsetDateTime.parse("2026-03-01T08:15:30.250Z"))
			.lastModificationTime(OffsetDateTime.parse("2026-12-01T10:00:00Z")).keePassIconIndex(12)
			.properties(new ArrayList<>(
				List.of(KeyValuePair.<String, String> builder().key("PIN").value("0000").build())))
			.history(List.of(entry(1, "Bank, before").toBuilder()
				.lastModificationTime(OffsetDateTime.parse("2026-05-01T00:00:00Z")).build()))
			.build();
		bean.setProtectedPropertyKeys(new LinkedHashSet<>(Set.of("PIN")));
		ApplicationModelBean legacy = rootAndMykeys(List.of(bean), List.of(entry(2, "other")));
		legacy.getRootTreeAsMap().get(2L).getValue().getProperties().put("keepass.iconIndex", 3);

		VaultDocument first = VaultContentMapper.toDocument(legacy, context()).document();
		ApplicationModelBean back = VaultContentMapper.toModel(first, Map.of(), password()).model();
		VaultDocument second = VaultContentMapper.toDocument(back, context()).document();

		assertEquals(withoutGroupIds(first.groups()), withoutGroupIds(second.groups()));
		assertEquals(withoutGroupId(first.entries()), withoutGroupId(second.entries()));
	}

	private static List<VaultGroup> withoutGroupIds(final List<VaultGroup> groups)
	{
		return groups.stream().map(group -> group.toBuilder().id(null).parentId(null).build())
			.toList();
	}

	private static List<VaultEntry> withoutGroupId(final List<VaultEntry> entries)
	{
		return entries.stream().map(entry -> entry.toBuilder().groupId(null).build()).toList();
	}

	@Test
	@DisplayName("an entry's id survives the round trip, since it has a place in the model")
	void roundTrip_entryId_isKept()
	{
		ApplicationModelBean legacy = rootAndMykeys(List.of(entry(1, "t")), List.of());

		VaultDocument first = VaultContentMapper.toDocument(legacy, context()).document();
		VaultDocument second = VaultContentMapper
			.toDocument(VaultContentMapper.toModel(first, Map.of(), password()).model(), context())
			.document();

		assertEquals(entryId(1).toString(), second.entries().get(0).id());
	}

	@Test
	@DisplayName("attachment bytes survive the round trip, under new ids")
	void roundTrip_attachmentBytes_areKept()
	{
		byte[] bytes = "hello".getBytes(StandardCharsets.UTF_8);
		MysticCryptEntryModelBean bean = entry(1, "t").toBuilder()
			.resources(new ArrayList<>(List.of(LegacyModels.file("note.txt", bytes)))).build();
		ApplicationModelBean legacy = rootAndMykeys(List.of(bean), List.of());

		MappedDocument first = VaultContentMapper.toDocument(legacy, context());
		ApplicationModelBean back = VaultContentMapper
			.toModel(first.document(), first.blobs(), password()).model();
		MappedDocument second = VaultContentMapper.toDocument(back, context());

		AttachmentInfo before = first.document().attachments().get(0);
		AttachmentInfo after = second.document().attachments().get(0);
		assertEquals(before.name(), after.name());
		assertEquals(before.sha256(), after.sha256());
		assertArrayEquals(bytes, second.blobs().get(after.id()));
	}
}
