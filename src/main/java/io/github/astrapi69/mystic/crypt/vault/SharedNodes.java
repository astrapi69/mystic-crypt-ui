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

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.id.generate.LongIdGenerator;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.NodeDuplication;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * Separates the nodes an old "Duplicate node" left entangled in a vault's tree.
 * <p>
 * The releases 7.2 to 8 copied only the node itself. The duplicate shared its element with the
 * original, so renaming one renamed both and an entry added to one appeared in both, and the two
 * nodes listed the same children. The vault keeps the sharing. A later release still shows the
 * children below both, but each child names one parent only, so a vault in which that parent was
 * deleted could not be opened any more.
 * <p>
 * The person asked for a second node with the same content and has seen one ever since. That is
 * what each node gets here: an element with entries of its own and children of its own, copied the
 * way "Duplicate node" copies them today ({@link NodeDuplication}). The node with the lowest number
 * is taken for the original, since a duplicate was numbered above every node there was. Once the
 * node above both was duplicated too, everything below that was numbered anew, and the duplicate
 * can have the lower number. The file does not say which of the two it was: then the duplicate
 * keeps the identifiers of the entries and the earlier versions, and the original gets the copies.
 * The names are right either way, since each node keeps its own.
 */
final class SharedNodes
{

	private final Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> nodes;

	/** The copies of children, kept apart until the end so that no copy is looked at for sharing */
	private final Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> copies = new LinkedHashMap<>();

	private final LongIdGenerator idGenerator;

	private boolean entriesCopied;

	private SharedNodes(final ApplicationModelBean applicationModelBean)
	{
		this.nodes = applicationModelBean.getRootTreeAsMap();
		this.idGenerator = NodeNumbers.generatorFor(applicationModelBean);
	}

	/**
	 * Gives every node of the tree an element, entries and children of its own, and a place in the
	 * tree. A tree in which every node has them is left as it is
	 *
	 * @param applicationModelBean
	 *            the freshly read model
	 * @return true if entries were copied, so there are identifiers that only the next save keeps
	 */
	static boolean separate(final ApplicationModelBean applicationModelBean)
	{
		if (applicationModelBean.getRootTreeAsMap() == null)
		{
			return false;
		}
		SharedNodes sharedNodes = new SharedNodes(applicationModelBean);
		sharedNodes.separateElements();
		sharedNodes.giveEveryChildOneParent();
		sharedNodes.hangBelowTheRootWhatNoNodeLists();
		sharedNodes.copyChildrenOfAnotherNode();
		sharedNodes.nodes.putAll(sharedNodes.copies);
		if (!sharedNodes.copies.isEmpty())
		{
			applicationModelBean.setLastId(NodeNumbers.highestOf(applicationModelBean));
		}
		return sharedNodes.entriesCopied;
	}

	private void separateElements()
	{
		Map<GenericTreeElement<List<MysticCryptEntryModelBean>>, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> originals = new IdentityHashMap<>();
		for (Long number : numbersFromTheLowest())
		{
			TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node = nodes
				.get(number);
			TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> original = originals
				.putIfAbsent(node.getValue(), node);
			if (original != null && node.getValue() != null)
			{
				node.setValue(copyOf(node.getValue()));
				nameAsShown(node);
				nameAsShown(original);
			}
		}
	}

	/**
	 * The name of a shared element is the one given last, to whichever node. What the tree shows is
	 * kept in the node itself and was never shared
	 */
	private static void nameAsShown(
		final TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node)
	{
		if (node.getDisplayValue() != null)
		{
			node.getValue().setName(node.getDisplayValue());
		}
	}

	/**
	 * A child names one parent. Where that one is gone, or does not list the child any more, the
	 * child belongs to the first node that does
	 */
	private void giveEveryChildOneParent()
	{
		for (Long number : numbersFromTheLowest())
		{
			for (Long childNumber : nodes.get(number).getChildrenIds())
			{
				TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> child = nodes
					.get(childNumber);
				if (child != null && !isListedByItsParent(child))
				{
					child.setParentId(number);
				}
			}
		}
	}

	private boolean isListedByItsParent(
		final TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node)
	{
		TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> parent = nodes
			.get(node.getParentId());
		return parent != null && parent.getChildrenIds().contains(node.getId());
	}

	/**
	 * A node that no node lists is shown nowhere, and the next save would drop it. The releases up
	 * to 8 wrote such nodes: they could give a new node the number of another one, the first node
	 * added after an open for example, and of two nodes with one number the file kept one. The
	 * children of the other one name the node that took its number, not the one they stood below,
	 * so they do not go there
	 */
	private void hangBelowTheRootWhatNoNodeLists()
	{
		Set<Long> listed = nodes.values().stream().flatMap(node -> node.getChildrenIds().stream())
			.collect(Collectors.toSet());
		rootAmongTheNodesNotIn(listed).ifPresent(root -> numbersFromTheLowest().stream()
			.filter(number -> !listed.contains(number) && !number.equals(root.getId()))
			.forEach(number -> hangBelow(root, number)));
	}

	/**
	 * Several nodes can name no parent. The root is the last one in the file, since every release
	 * writes the children of a node before the node
	 */
	private Optional<TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> rootAmongTheNodesNotIn(
		final Set<Long> listed)
	{
		return nodes.values().stream()
			.filter(node -> node.getParentId() == null && !listed.contains(node.getId()))
			.reduce((earlier, later) -> later);
	}

	private void hangBelow(
		final TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> parent,
		final Long number)
	{
		Set<Long> children = new LinkedHashSet<>(parent.getChildrenIds());
		children.add(number);
		parent.setChildrenIds(children);
		nodes.get(number).setParentId(parent.getId());
	}

	private void copyChildrenOfAnotherNode()
	{
		Map<Long, Set<Long>> ownChildren = new LinkedHashMap<>();
		for (Long number : numbersFromTheLowest())
		{
			Set<Long> children = nodes.get(number).getChildrenIds();
			if (children.stream().anyMatch(child -> isChildOfAnotherNode(child, number)))
			{
				Set<Long> own = new LinkedHashSet<>();
				children.forEach(child -> own.add(isChildOfAnotherNode(child, number)
					? copyBelow(child, number, new LinkedHashSet<>())
					: child));
				ownChildren.put(number, own);
			}
		}
		ownChildren.forEach((number, own) -> nodes.get(number).setChildrenIds(own));
	}

	private boolean isChildOfAnotherNode(final Long childNumber, final Long number)
	{
		return nodes.containsKey(childNumber)
			&& !number.equals(nodes.get(childNumber).getParentId());
	}

	/**
	 * Copies a node with everything below it
	 *
	 * @param number
	 *            the number of the node to copy
	 * @param parentNumber
	 *            the number of the node the copy hangs below
	 * @param above
	 *            the nodes being copied above this one. None of them is copied below itself
	 * @return the number of the copy
	 */
	private Long copyBelow(final Long number, final Long parentNumber, final Set<Long> above)
	{
		TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> source = nodes
			.get(number);
		Long numberOfTheCopy = idGenerator.getNextId();
		above.add(number);
		Set<Long> children = new LinkedHashSet<>();
		source.getChildrenIds().stream()
			.filter(child -> nodes.containsKey(child) && !above.contains(child))
			.forEach(child -> children.add(copyBelow(child, numberOfTheCopy, above)));
		above.remove(number);
		copies.put(numberOfTheCopy,
			TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
				.id(numberOfTheCopy).parentId(parentNumber).childrenIds(children)
				.displayValue(source.getDisplayValue()).leaf(source.isLeaf())
				.value(source.getValue() == null ? null : copyOf(source.getValue())).build());
		return numberOfTheCopy;
	}

	private GenericTreeElement<List<MysticCryptEntryModelBean>> copyOf(
		final GenericTreeElement<List<MysticCryptEntryModelBean>> element)
	{
		entriesCopied = true;
		return NodeDuplication.copyOf(element);
	}

	private Set<Long> numbersFromTheLowest()
	{
		return new TreeSet<>(nodes.keySet());
	}
}
