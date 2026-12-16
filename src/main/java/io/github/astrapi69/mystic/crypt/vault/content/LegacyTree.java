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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * Reads today's tree, {@code rootTreeAsMap}, into a list of groups in document order: the root
 * first, every parent before its children, siblings in the order of the parent's
 * {@code childrenIds} (decision 3). What the application's own paths can produce is accepted; a
 * tree no path builds is refused, because any choice would invent a tree
 * (docs/vault-content-9.0.md, 2.6): several nodes without a parent, a parent or child id that names
 * no node, a parent and child that disagree about each other, a node the root does not reach (an
 * orphan or a cycle).
 *
 * <p>
 * TODO(clarify): 2.6 names refusals for "a node whose parent or child id names no node"; it does
 * not say what to do when parent and child both exist and disagree (the child names a parent whose
 * {@code childrenIds} lacks it, or the reverse). Assumption: refuse, since either side's reading is
 * a guess.
 */
final class LegacyTree
{

	/** One group of today's tree. */
	record Group(Long nodeId, Long parentNodeId,
		GenericTreeElement<List<MysticCryptEntryModelBean>> element, boolean leaf,
		boolean hasChildren) {
	}

	private LegacyTree()
	{
	}

	static List<Group> groupsOf(
		final Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> nodes)
	{
		Long rootId = rootOf(nodes);
		checkLinks(nodes);
		List<Group> groups = new ArrayList<>(nodes.size());
		Set<Long> visited = new HashSet<>();
		Deque<Long> pending = new ArrayDeque<>();
		pending.push(rootId);
		while (!pending.isEmpty())
		{
			Long nodeId = pending.pop();
			if (!visited.add(nodeId))
			{
				throw new VaultMappingException(
					"the tree reaches the node " + nodeId + " twice; a cycle is refused");
			}
			TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node = nodes
				.get(nodeId);
			List<Long> children = childrenOf(node);
			groups.add(new Group(nodeId, node.getParentId(), node.getValue(), node.isLeaf(),
				!children.isEmpty()));
			for (int index = children.size() - 1; index >= 0; index--)
			{
				pending.push(children.get(index));
			}
		}
		if (groups.size() != nodes.size())
		{
			throw new VaultMappingException("the root node reaches " + groups.size() + " of the "
				+ nodes.size() + " nodes; an orphan or a cycle is refused");
		}
		return groups;
	}

	private static Long rootOf(
		final Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> nodes)
	{
		Long root = null;
		for (Map.Entry<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> entry : nodes
			.entrySet())
		{
			if (entry.getValue() == null || entry.getValue().getValue() == null)
			{
				throw new VaultMappingException(
					"the node " + entry.getKey() + " has no tree element; it is refused");
			}
			if (entry.getValue().getParentId() == null)
			{
				if (root != null)
				{
					throw new VaultMappingException("the tree has several nodes without a parent ("
						+ root + " and " + entry.getKey() + "); it is refused");
				}
				root = entry.getKey();
			}
		}
		if (root == null)
		{
			throw new VaultMappingException("the tree has no node without a parent; it is refused");
		}
		return root;
	}

	private static void checkLinks(
		final Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> nodes)
	{
		for (Map.Entry<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> entry : nodes
			.entrySet())
		{
			Long parentId = entry.getValue().getParentId();
			if (parentId != null && !nodes.containsKey(parentId))
			{
				throw new VaultMappingException("the parent " + parentId + " of the node "
					+ entry.getKey() + " names no node; it is refused");
			}
			for (Long childId : childrenOf(entry.getValue()))
			{
				if (!nodes.containsKey(childId))
				{
					throw new VaultMappingException("the child " + childId + " of the node "
						+ entry.getKey() + " names no node; it is refused");
				}
			}
		}
		for (Map.Entry<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> entry : nodes
			.entrySet())
		{
			checkAgreement(nodes, entry.getKey(), entry.getValue());
		}
	}

	private static void checkAgreement(
		final Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> nodes,
		final Long nodeId,
		final TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node)
	{
		Long parentId = node.getParentId();
		if (parentId != null && !childrenOf(nodes.get(parentId)).contains(nodeId))
		{
			throw new VaultMappingException("the node " + nodeId + " names the parent " + parentId
				+ ", which does not list it as a child");
		}
		for (Long childId : childrenOf(node))
		{
			if (!nodeId.equals(nodes.get(childId).getParentId()))
			{
				throw new VaultMappingException("the node " + nodeId + " lists the child " + childId
					+ ", which names another parent");
			}
		}
	}

	private static List<Long> childrenOf(
		final TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node)
	{
		return node.getChildrenIds() == null ? List.of() : new ArrayList<>(node.getChildrenIds());
	}
}
