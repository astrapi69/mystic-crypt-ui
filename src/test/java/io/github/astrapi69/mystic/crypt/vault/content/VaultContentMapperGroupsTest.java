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
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.element;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.entry;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.group;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.model;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.node;
import static io.github.astrapi69.mystic.crypt.vault.content.LegacyModels.rootAndMykeys;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * The tree of today's model on its way into the 9.0 document (docs/vault-content-9.0.md, 2.6, 4.2
 * and 4.3): what is mapped, what the mapper repairs and counts, and what it refuses.
 */
class VaultContentMapperGroupsTest
{

	private static MappedDocument map(final ApplicationModelBean model)
	{
		return VaultContentMapper.toDocument(model, context());
	}

	@Test
	@DisplayName("a tree becomes flat groups with parent references, the root first")
	void toDocument_rootAndChild_becomesGroupsWithAParentReference()
	{
		MappedDocument mapped = map(
			rootAndMykeys(List.of(entry(1, "in root")), List.of(entry(2, "in mykeys"))));

		VaultDocument document = mapped.document();
		VaultGroup root = group(document, "root");
		VaultGroup mykeys = group(document, "mykeys");
		assertEquals(List.of(root, mykeys), document.groups());
		assertNull(root.parentId());
		assertEquals(root.id(), mykeys.parentId());
		assertFalse(root.leaf());
		assertTrue(mykeys.leaf());
		assertEquals(List.of(root.id(), mykeys.id()),
			document.entries().stream().map(VaultEntry::groupId).toList());
		assertTrue(mapped.report().isClean());
	}

	@Test
	@DisplayName("the document the mapper makes is one the writer emits and the reader accepts")
	void toDocument_result_passesTheWriterAndTheReader()
	{
		VaultDocument document = map(
			rootAndMykeys(List.of(entry(1, "in root")), List.of(entry(2, "in mykeys")))).document();

		byte[] bytes = VaultContentWriter.toCanonicalUtf8(document,
			VaultContentLimits.STARTING_VALUES);

		assertEquals(document, VaultContentReader.readUtf8(bytes,
			VaultContentLimits.STARTING_VALUES, ContentMinorVersion.SAME_OR_OLDER));
	}

	@Test
	@DisplayName("siblings keep the order of the parent's childrenIds, each group gets a new id")
	void toDocument_siblings_keepTheOrderOfTheParent()
	{
		ApplicationModelBean model = model(
			node(1, null, "root", false, List.of(5L, 3L, 4L), List.of()),
			node(3, 1L, "third", true, List.of(), List.of()),
			node(4, 1L, "fourth", true, List.of(), List.of()),
			node(5, 1L, "fifth", true, List.of(), List.of()));

		VaultDocument document = map(model).document();

		assertEquals(List.of("root", "fifth", "third", "fourth"),
			document.groups().stream().map(VaultGroup::name).toList());
		assertEquals(4, document.groups().stream().map(VaultGroup::id).distinct().count());
	}

	@Test
	@DisplayName("a model without a tree gets one root group named root, counted")
	void toDocument_noTree_getsOneRootGroup()
	{
		MappedDocument mapped = map(ApplicationModelBean.builder().build());

		assertEquals(1, mapped.document().groups().size());
		assertEquals("root", mapped.document().groups().get(0).name());
		assertNull(mapped.document().groups().get(0).parentId());
		assertEquals(1, mapped.report().emptyTreeRepaired());
	}

	@Test
	@DisplayName("a node marked leaf that has children is cleared, counted, and the node's copy wins")
	void toDocument_leafWithChildren_isClearedAndCounted()
	{
		ApplicationModelBean model = rootAndMykeys(List.of(), List.of());
		model.getRootTreeAsMap().get(1L).setLeaf(true);
		element(model, 2).setLeaf(false);

		MappedDocument mapped = map(model);

		assertFalse(group(mapped.document(), "root").leaf());
		assertTrue(group(mapped.document(), "mykeys").leaf());
		assertEquals(1, mapped.report().leafFlagsCleared());
	}

	@Test
	@DisplayName("a group without KeePass times gets the migration time, cut to milliseconds")
	void toDocument_groupWithoutTimes_getsTheMigrationTime()
	{
		VaultGroup root = group(map(rootAndMykeys(List.of(), List.of())).document(), "root");

		assertEquals(MIGRATION_CUT, root.lastModificationTime());
		assertEquals(MIGRATION_CUT, root.lastMoveTime());
		assertNull(root.creationTime());
	}

	@Test
	@DisplayName("the KeePass properties of a group become members, and the creation time is the move time")
	void toDocument_keePassPropertiesOfAGroup_becomeMembers()
	{
		ApplicationModelBean model = rootAndMykeys(List.of(), List.of());
		UUID keepassUuid = UUID.fromString("9b1e3d5f-7a92-4c04-b6d8-0f2a4c6e8b13");
		var properties = element(model, 2).getProperties();
		properties.put("keepass.uuid", keepassUuid);
		properties.put("keepass.iconIndex", 66);
		properties.put("keepass.recycleBin", Boolean.FALSE);
		properties.put("keepass.creationTime", "2026-03-01T08:15:30.250Z");
		properties.put("keepass.lastModificationTime", "2026-12-01T10:00:00Z");
		properties.put("keepass.lastAccessTime", "2026-12-02T10:00:00Z");
		properties.put("keepass.expiryTime", "2027-01-01T00:00:00Z");
		properties.put("keepass.expires", Boolean.TRUE);

		VaultGroup mykeys = group(map(model).document(), "mykeys");

		assertEquals(keepassUuid.toString(), mykeys.keepassUuid());
		assertEquals(66, mykeys.iconIndex());
		assertEquals(Boolean.FALSE, mykeys.recycleBin());
		assertEquals(Instant.parse("2026-03-01T08:15:30.250Z"), mykeys.creationTime());
		assertEquals(Instant.parse("2026-03-01T08:15:30.250Z"), mykeys.lastMoveTime());
		assertEquals(Instant.parse("2026-12-01T10:00:00Z"), mykeys.lastModificationTime());
		assertEquals(Instant.parse("2026-12-02T10:00:00Z"), mykeys.lastAccessTime());
		assertEquals(Instant.parse("2027-01-01T00:00:00Z"), mykeys.expiryTime());
		assertEquals(Boolean.TRUE, mykeys.expires());
	}

	@Test
	@DisplayName("a group icon outside 0 to 68 becomes no icon, counted")
	void toDocument_groupIconIndexOutOfRange_isDroppedAndCounted()
	{
		ApplicationModelBean model = rootAndMykeys(List.of(), List.of());
		element(model, 2).getProperties().put("keepass.iconIndex", 69);

		MappedDocument mapped = map(model);

		assertNull(group(mapped.document(), "mykeys").iconIndex());
		assertEquals(1, mapped.report().iconsDropped());
	}

	@Test
	@DisplayName("a node's display value and its element's icon and flags are not stored")
	void toDocument_derivedValuesOfTheElement_areNotStored()
	{
		ApplicationModelBean model = rootAndMykeys(List.of(), List.of());
		element(model, 1).setIconPath("io/github/astrapi69/silk/icons/book.png");
		element(model, 1).setWithText(true);
		model.getRootTreeAsMap().get(1L).setDisplayValue("a stale copy of the name");

		VaultGroup root = group(map(model).document(), "root");

		assertNull(root.iconIndex());
		assertEquals("root", root.name());
	}

	static Stream<Arguments> refusedTrees()
	{
		return Stream.of(
			Arguments.of("two nodes without a parent",
				(Consumer<ApplicationModelBean>)model -> model.getRootTreeAsMap().put(9L,
					node(9, null, "second root", true, List.of(), List.of())),
				"several nodes without a parent"),
			Arguments.of("a node whose parent names no node",
				(Consumer<ApplicationModelBean>)model -> model.getRootTreeAsMap().get(2L)
					.setParentId(77L),
				"names no node"),
			Arguments.of("a child id that names no node",
				(Consumer<ApplicationModelBean>)model -> model.getRootTreeAsMap().get(1L)
					.getChildrenIds().add(77L),
				"names no node"),
			Arguments.of("a child that names another parent",
				(Consumer<ApplicationModelBean>)model -> {
					model.getRootTreeAsMap().put(3L,
						node(3, 1L, "third", true, List.of(), List.of()));
					model.getRootTreeAsMap().get(2L).getChildrenIds().add(3L);
				}, "names another parent"),
			Arguments.of("a node its parent does not list",
				(Consumer<ApplicationModelBean>)model -> model.getRootTreeAsMap().put(3L,
					node(3, 1L, "orphan", true, List.of(), List.of())),
				"does not list it as a child"),
			Arguments.of("a cycle the root does not reach",
				(Consumer<ApplicationModelBean>)model -> {
					model.getRootTreeAsMap().put(3L,
						node(3, 4L, "a", false, List.of(4L), List.of()));
					model.getRootTreeAsMap().put(4L,
						node(4, 3L, "b", false, List.of(3L), List.of()));
				}, "orphan or a cycle"),
			Arguments.of("a node without a tree element",
				(Consumer<ApplicationModelBean>)model -> model.getRootTreeAsMap().get(2L)
					.setValue(null),
				"no tree element"),
			Arguments.of("a property key no code writes",
				(Consumer<ApplicationModelBean>)model -> element(model, 2).getProperties()
					.put("custom.key", "x"),
				"custom.key"),
			Arguments.of("a time property that is no text",
				(Consumer<ApplicationModelBean>)model -> element(model, 2).getProperties()
					.put("keepass.creationTime", 5),
				"not as text"),
			Arguments.of("a time property that is no time",
				(Consumer<ApplicationModelBean>)model -> element(model, 2).getProperties()
					.put("keepass.creationTime", "yesterday"),
				"no time"),
			Arguments.of("a time outside the years 0001 to 9999",
				(Consumer<ApplicationModelBean>)model -> element(model, 2).getProperties()
					.put("keepass.creationTime", "+10000-01-01T00:00:00Z"),
				"outside the years"),
			Arguments.of("a flag property that is no boolean",
				(Consumer<ApplicationModelBean>)model -> element(model, 2).getProperties()
					.put("keepass.recycleBin", "no"),
				"not as a boolean"),
			Arguments.of("a UUID property that is no UUID",
				(Consumer<ApplicationModelBean>)model -> element(model, 2).getProperties()
					.put("keepass.uuid", "not-a-uuid"),
				"no UUID"));
	}

	@ParameterizedTest(name = "{0} is refused")
	@MethodSource("refusedTrees")
	void toDocument_treeNoApplicationPathBuilds_isRefusedNamingTheProblem(final String name,
		final Consumer<ApplicationModelBean> damage, final String fragment)
	{
		ApplicationModelBean model = rootAndMykeys(List.of(), List.of());
		damage.accept(model);

		VaultMappingException refusal = assertThrows(VaultMappingException.class, () -> map(model));

		assertTrue(refusal.getMessage().contains(fragment),
			"the message should contain \"" + fragment + "\" but is: " + refusal.getMessage());
	}

	@Test
	@DisplayName("the same model and the same context give the same document")
	void toDocument_twice_givesTheSameDocument()
	{
		ApplicationModelBean model = rootAndMykeys(List.of(entry(1, "in root")),
			List.of(entry(2, "in mykeys")));

		assertEquals(map(model).document(), map(model).document());
	}

	@Test
	@DisplayName("the model is left as it was")
	void toDocument_model_isNotChanged()
	{
		ApplicationModelBean model = rootAndMykeys(List.of(entry(1, "in root")), List.of());
		model.getRootTreeAsMap().get(1L).setLeaf(true);
		TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = model
			.getRootTreeAsMap().get(1L);

		map(model);

		assertTrue(root.isLeaf());
		assertEquals(1, element(model, 1).getDefaultContent().size());
	}
}
