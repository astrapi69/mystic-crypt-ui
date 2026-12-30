/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.gen.tree.convert.BaseTreeNodeTransformer;
import io.github.astrapi69.gen.tree.visitor.ReindexTreeNodeVisitor;
import io.github.astrapi69.id.generate.LongIdGenerator;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * "Duplicate node" of the releases 7.2 to 8 copied only the node itself: the duplicate shared its
 * element, and with it its name and its entries, with the original, and both listed the same
 * children. The vault keeps that sharing. Opened today, every node gets what is its own
 */
class SharedNodesOfAnOldVaultTest
{

	private static final String ORIGINAL = "Bank";
	private static final String DUPLICATE = "Bank-Copy";
	private static final String CHILD = "Cards";
	private static final String GRANDCHILD = "Expired";

	private final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = node(
		0, "root", null);
	private final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> original = node(
		1, ORIGINAL, root);
	private final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> child = node(
		2, CHILD, original);

	SharedNodesOfAnOldVaultTest()
	{
		node(3, GRANDCHILD, child);
	}

	@Test
	@DisplayName("the original has its own name back and the duplicate keeps the one it was given")
	void eachNodeHasItsOwnName()
	{
		duplicateAsRelease8(original, DUPLICATE);

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));

		assertEquals(List.of(ORIGINAL, DUPLICATE),
			childrenOf(vault, "root").stream().map(node -> node.getValue().getName()).toList());
	}

	@Test
	@DisplayName("an entry added to the duplicate does not appear in the original")
	void eachNodeHasItsOwnEntries()
	{
		duplicateAsRelease8(original, DUPLICATE);

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));
		entriesOf(vault, DUPLICATE).add(entry("only here"));

		assertEquals(List.of("entry of Bank"), titles(entriesOf(vault, ORIGINAL)));
		assertEquals(List.of("entry of Bank", "only here"), titles(entriesOf(vault, DUPLICATE)));
	}

	@Test
	@DisplayName("the duplicate's entries are entries of their own, the original's keep their identifiers")
	void theCopiedEntriesAreNewEntries()
	{
		duplicateAsRelease8(original, DUPLICATE);
		List<UUID> before = identifiers(original.getValue().getDefaultContent());

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));

		assertEquals(before, identifiers(entriesOf(vault, ORIGINAL)));
		assertEveryEntryHasItsOwnIdentifier(vault);
	}

	@Test
	@DisplayName("both nodes keep the children they showed, each its own")
	void eachNodeHasItsOwnChildren()
	{
		duplicateAsRelease8(original, DUPLICATE);

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));

		assertEquals(List.of("root", ORIGINAL, CHILD, GRANDCHILD, DUPLICATE, CHILD, GRANDCHILD),
			namesFromTheRoot(vault));
		assertEveryNodeStandsInOnePlace(vault);
	}

	@Test
	@DisplayName("a node that was duplicated twice, and one inside a duplicated node, are separated too")
	void everySharedNodeIsSeparated()
	{
		duplicateAsRelease8(child, "Cards-Copy");
		duplicateAsRelease8(original, DUPLICATE);
		duplicateAsRelease8(original, "Bank-Copy-2");

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));

		assertEquals(List.of("root", //
			ORIGINAL, CHILD, GRANDCHILD, "Cards-Copy", GRANDCHILD, //
			DUPLICATE, CHILD, GRANDCHILD, "Cards-Copy", GRANDCHILD, //
			"Bank-Copy-2", CHILD, GRANDCHILD, "Cards-Copy", GRANDCHILD), namesFromTheRoot(vault));
		assertEveryNodeStandsInOnePlace(vault);
		assertEveryEntryHasItsOwnIdentifier(vault);
	}

	@Test
	@DisplayName("a vault whose original was deleted afterwards opens, the children stay with the duplicate")
	void theOriginalWasDeleted()
	{
		duplicateAsRelease8(original, DUPLICATE);
		delete(original);

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));

		assertEquals(List.of("root", DUPLICATE, CHILD, GRANDCHILD), namesFromTheRoot(vault));
		assertEveryNodeStandsInOnePlace(vault);
	}

	@Test
	@DisplayName("a vault in which a shared child was deleted below one of the two opens, the other keeps it")
	void aSharedChildWasDeleted()
	{
		duplicateAsRelease8(original, DUPLICATE);
		root.getChildren()
			.forEach(node -> node.setChildren(new LinkedHashSet<>(node.getChildren())));
		delete(child);

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));

		assertEquals(List.of("root", ORIGINAL, DUPLICATE, CHILD, GRANDCHILD),
			namesFromTheRoot(vault));
		assertEveryNodeStandsInOnePlace(vault);
	}

	@Test
	@DisplayName("a rename of the original, which had renamed both, stays with the original")
	void theOriginalWasRenamedAfterwards()
	{
		duplicateAsRelease8(original, DUPLICATE);
		original.getValue().setName("Savings bank");
		original.setDisplayValue("Savings bank");

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));

		assertEquals(List.of("Savings bank", DUPLICATE),
			childrenOf(vault, "root").stream().map(node -> node.getValue().getName()).toList());
	}

	@Test
	@DisplayName("a child that only the duplicate lists is the duplicate's, whatever parent it names")
	void onlyTheDuplicateListsTheChild()
	{
		duplicateAsRelease8(original, DUPLICATE);
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> read = BaseTreeNodeTransformer
			.toKeyMap(root);
		TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> readChild = read
			.values().stream().filter(node -> CHILD.equals(node.getDisplayValue())).findFirst()
			.orElseThrow();
		readChild.setParentId(original.getId());
		read.get(original.getId()).setChildrenIds(new LinkedHashSet<>());

		ApplicationModelBean vault = opened(read);

		assertEquals(List.of("root", ORIGINAL, DUPLICATE, CHILD, GRANDCHILD),
			namesFromTheRoot(vault));
		assertEveryNodeStandsInOnePlace(vault);
	}

	@Test
	@DisplayName("the numbers of the copied children are recorded, so an earlier release numbers above them")
	void theLastNumberIsRecorded()
	{
		duplicateAsRelease8(original, DUPLICATE);

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));

		assertEquals(vault.getRootTreeAsMap().keySet().stream().max(Long::compare).orElseThrow(),
			vault.getLastId());
	}

	@Test
	@DisplayName("a vault with shared nodes is no changed vault, and its new identifiers wait for a save")
	void openingIsNoEdit()
	{
		duplicateAsRelease8(original, DUPLICATE);

		ApplicationModelBean vault = opened(BaseTreeNodeTransformer.toKeyMap(root));

		assertFalse(vault.isDirty());
		assertTrue(vault.isIdentifiersAwaitASave());
	}

	@Test
	@DisplayName("a vault without shared nodes keeps every node as it was read")
	void aVaultWithoutSharedNodesIsNotTouched()
	{
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> read = BaseTreeNodeTransformer
			.toKeyMap(root);
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> before = new LinkedHashMap<>(
			read);

		ApplicationModelBean vault = opened(read);

		assertSame(read, vault.getRootTreeAsMap());
		assertEquals(before.keySet(), read.keySet());
		before.forEach((number, node) -> assertSame(node, read.get(number)));
		assertFalse(vault.isIdentifiersAwaitASave());
	}

	/**
	 * The releases up to 8 gave the first node added after an open the number of the last one
	 * again. Of two nodes with one number the file kept one, and the children of the other were
	 * listed by no node
	 */
	@ParameterizedTest(name = "{0}")
	@MethodSource("vaultsWithANodeNoNodeLists")
	@DisplayName("a node that no node lists stands below the root and is stored again")
	void aNodeThatNoNodeListsIsKept(final String situation, final List<StoredNode> stored,
		final List<String> shown)
	{
		ApplicationModelBean vault = opened(read(stored));

		assertEquals(shown, namesFromTheRoot(vault));
		assertEveryNodeStandsInOnePlace(vault);
		assertFalse(vault.isIdentifiersAwaitASave(), "nothing was copied");
	}

	static Stream<Arguments> vaultsWithANodeNoNodeLists()
	{
		StoredNode root = new StoredNode(0, "root", null, 1);
		return Stream.of(
			arguments("the node with the parent's number is its own parent",
				List.of(new StoredNode(2, "Shop", 1L), new StoredNode(1, ORIGINAL, 1L), root),
				List.of("root", ORIGINAL, "Shop")),
			arguments("the node with the parent's number stands below the root",
				List.of(new StoredNode(1, ORIGINAL, 0L), new StoredNode(2, "Shop", 1L), root),
				List.of("root", ORIGINAL, "Shop")),
			arguments("no node has the parent's number",
				List.of(new StoredNode(2, "Shop", 7L), new StoredNode(1, ORIGINAL, 0L), root),
				List.of("root", ORIGINAL, "Shop")),
			arguments("it names no parent",
				List.of(new StoredNode(2, "Shop", null), new StoredNode(1, ORIGINAL, 0L), root),
				List.of("root", ORIGINAL, "Shop")),
			arguments(
				"it names no parent and has a lower number than the root, which is written last",
				List.of(new StoredNode(11, ORIGINAL, 14L), new StoredNode(12, "Shop", null),
					new StoredNode(14, "root", null, 11)),
				List.of("root", ORIGINAL, "Shop")),
			arguments("it has a child, and there is a second one",
				List.of(new StoredNode(4, "Club", 1L), new StoredNode(3, CHILD, 2L),
					new StoredNode(2, "Shop", 1L, 3), new StoredNode(1, ORIGINAL, 1L), root),
				List.of("root", ORIGINAL, "Shop", CHILD, "Club")));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("vaultsWithoutAPlaceForANode")
	@DisplayName("a vault in which a node has no way to the root is still refused, and nothing of it is dropped")
	void aVaultWithoutAPlaceForANodeIsRefused(final String situation, final List<StoredNode> stored)
	{
		ApplicationModelBean vault = opened(read(stored));

		assertThrows(IllegalStateException.class, () -> treeOf(vault));
		assertEquals(stored.size(), vault.getRootTreeAsMap().size());
	}

	static Stream<Arguments> vaultsWithoutAPlaceForANode()
	{
		return Stream.of(arguments("the root is gone", List.of(new StoredNode(3, ORIGINAL, 3L))),
			arguments("two nodes list each other",
				List.of(new StoredNode(0, "root", null), new StoredNode(1, ORIGINAL, 2L, 2),
					new StoredNode(2, CHILD, 1L, 1), new StoredNode(3, "Shop", 1L))));
	}

	/** A node as the file holds it: its number, its name, the parent it names, what it lists */
	private record StoredNode(long number, String name, Long parent, long... listed) {
	}

	private static Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> read(
		final List<StoredNode> stored)
	{
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> read = new LinkedHashMap<>();
		stored.forEach(node -> read.put(node.number(),
			TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
				.id(node.number()).parentId(node.parent())
				.childrenIds(LongStream.of(node.listed()).boxed().collect(Collectors.toSet()))
				.displayValue(node.name()).value(node(node.number(), node.name(), null).getValue())
				.build()));
		return read;
	}

	/**
	 * What "Duplicate node" did in the releases 7.2 to 8: a shallow clone of the node, so element
	 * and children are the original's, then the name, the place next to the original and new
	 * numbers for everything below the clone, which are the original's children as well
	 */
	private void duplicateAsRelease8(
		final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> selected,
		final String name)
	{
		BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> clone = BaseTreeNode
			.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
			.id(selected.getId()).value(selected.getValue()).leaf(selected.isLeaf()).build();
		clone.setChildren(selected.getChildren());
		clone.getValue().setName(name);
		clone.setDisplayValue(name);
		clone.setParent(selected.getParent());
		selected.getParent().addChild(clone);
		long highest = root.traverse().stream().mapToLong(BaseTreeNode::getId).max().orElseThrow();
		clone.accept(new ReindexTreeNodeVisitor<>(LongIdGenerator.of(highest + 1)));
	}

	/** What deleting a node does to the tree in the window */
	private static void delete(
		final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node)
	{
		node.getParent().getChildren().removeIf(sibling -> sibling == node);
		node.setParent(null);
	}

	private static ApplicationModelBean opened(
		final Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> read)
	{
		ApplicationModelBean vault = ApplicationModelBean.builder().build();
		vault.setRootTreeAsMap(read);
		EntryIdentitySupport.migrateOnLoad(vault);
		return vault;
	}

	private static BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node(
		final long id, final String name,
		final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> parent)
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = GenericTreeElement
			.<List<MysticCryptEntryModelBean>> builder().name(name).build();
		element.setDefaultContent(new ArrayList<>(List.of(entry("entry of " + name))));
		BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node = BaseTreeNode
			.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder().id(id)
			.value(element).displayValue(name).leaf(false).parent(parent).build();
		if (parent != null)
		{
			parent.addChild(node);
		}
		return node;
	}

	private static MysticCryptEntryModelBean entry(final String title)
	{
		return MysticCryptEntryModelBean.builder().id(UUID.randomUUID()).title(title.toCharArray())
			.build();
	}

	private static BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> treeOf(
		final ApplicationModelBean vault)
	{
		return BaseTreeNodeTransformer.getRoot(vault.getRootTreeAsMap());
	}

	private static Collection<BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> childrenOf(
		final ApplicationModelBean vault, final String name)
	{
		return treeOf(vault).traverse().stream().filter(node -> name.equals(node.getDisplayValue()))
			.findFirst().orElseThrow().getChildren();
	}

	private static List<MysticCryptEntryModelBean> entriesOf(final ApplicationModelBean vault,
		final String name)
	{
		return vault.getRootTreeAsMap().values().stream()
			.filter(node -> name.equals(node.getDisplayValue())).findFirst().orElseThrow()
			.getValue().getDefaultContent();
	}

	private static List<String> titles(final List<MysticCryptEntryModelBean> entries)
	{
		return entries.stream().map(entry -> String.valueOf(entry.getTitle())).toList();
	}

	private static List<UUID> identifiers(final List<MysticCryptEntryModelBean> entries)
	{
		return entries.stream().map(MysticCryptEntryModelBean::getId).toList();
	}

	/**
	 * The names as the window's tree shows them from the top, each node followed by what is below
	 */
	private static List<String> namesFromTheRoot(final ApplicationModelBean vault)
	{
		List<String> names = new ArrayList<>();
		collectNames(treeOf(vault), names);
		return names;
	}

	private static void collectNames(
		final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node,
		final List<String> names)
	{
		names.add(node.getDisplayValue());
		node.getChildren().forEach(below -> collectNames(below, names));
	}

	private static void assertEveryNodeStandsInOnePlace(final ApplicationModelBean vault)
	{
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> nodes = vault
			.getRootTreeAsMap();
		Set<Long> listed = new HashSet<>();
		nodes.forEach((number, node) -> {
			assertEquals(number, node.getId());
			node.getChildrenIds().forEach(below -> {
				assertTrue(listed.add(below), "node " + below + " is listed twice");
				assertEquals(number, nodes.get(below).getParentId());
			});
		});
		assertEquals(nodes.size() - 1, listed.size(), "every node but the root is listed");
		List<GenericTreeElement<List<MysticCryptEntryModelBean>>> elements = nodes.values().stream()
			.map(TreeIdNode::getValue).collect(Collectors.toList());
		for (int first = 0; first < elements.size(); first++)
		{
			for (int second = first + 1; second < elements.size(); second++)
			{
				assertNotSame(elements.get(first), elements.get(second));
			}
		}
		assertEquals(nodes.keySet(), BaseTreeNodeTransformer.toKeyMap(treeOf(vault)).keySet(),
			"the tree in the window can be stored as it is");
	}

	private static void assertEveryEntryHasItsOwnIdentifier(final ApplicationModelBean vault)
	{
		List<UUID> identifiers = vault.getRootTreeAsMap().values().stream()
			.flatMap(node -> node.getValue().getDefaultContent().stream())
			.map(MysticCryptEntryModelBean::getId).toList();
		assertEquals(identifiers.size(), new HashSet<>(identifiers).size());
	}
}
