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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.id.generate.LongIdGenerator;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * Pins today's behaviour, which is wrong: the entries table follows a click on the tree and nothing
 * else.
 * <p>
 * The search and the arrow keys select a node without a click, so the table goes on showing the
 * entries it showed before - here the root's, which it shows from the start - while the actions on
 * its rows work on the selected node: deleting an entry removes the row and looks for the entry in
 * the selected node, so the entry stays in the vault; a new or duplicated entry goes into the
 * selected node while it shows among the other node's rows. Found by the test of a vault of 10,000
 * entries (#1112), whose toolbar search selected the right group and whose table had none of its
 * entries. The fix turns the assertion to the selected node's entries.
 */
class TheEntriesTableFollowsTheSelectedNodeTest
{

	private static final String SECOND_CHILD = "secondChild";

	private static final String ENTRY_OF_THE_ROOT = "an entry of the root";

	private static final String ENTRY_OF_THE_SECOND_CHILD = "an entry of the second child";

	/** The two ways a node is selected without a click on the tree */
	enum SelectionWithoutAClick
	{
		/** The search, from the toolbar or the dialog, through {@code selectTreeNode} */
		SEARCH((panel, secondChild) -> panel.selectTreeNode(treeNodeOf(secondChild))),

		/** The arrow key down, from the row above */
		ARROW_KEY((panel, secondChild) -> {
			JTree tree = panel.getTree();
			tree.setSelectionRow(tree.getRowForPath(new TreePath(secondChild.getPath())) - 1);
			press(tree, "DOWN");
		});

		private final BiConsumer<SecretKeyTreeWithContentPanel, DefaultMutableTreeNode> selection;

		SelectionWithoutAClick(
			final BiConsumer<SecretKeyTreeWithContentPanel, DefaultMutableTreeNode> selection)
		{
			this.selection = selection;
		}

		void select(final SecretKeyTreeWithContentPanel panel,
			final DefaultMutableTreeNode secondChild)
		{
			selection.accept(panel, secondChild);
		}
	}

	@ParameterizedTest(name = "selected by the {0}")
	@EnumSource(SelectionWithoutAClick.class)
	void theTableKeepsTheEntriesItShowed_whenANodeIsSelectedWithoutAClick(
		final SelectionWithoutAClick way)
	{
		SecretKeyTreeWithContentPanel panel = new SecretKeyTreeWithContentPanel(
			BaseModel.of(TestBaseTreeNodeFactory.initializeTestGenericTreeNodeElement(
				entriesTitled(ENTRY_OF_THE_ROOT), entriesTitled("an entry of the first child"),
				LongIdGenerator.of(0L))));
		DefaultMutableTreeNode secondChild = swingNodeNamed(panel.getTree(), SECOND_CHILD);
		treeNodeOf(secondChild).getValue()
			.setDefaultContent(entriesTitled(ENTRY_OF_THE_SECOND_CHILD));

		way.select(panel, secondChild);

		assertEquals(secondChild, panel.getTree().getLastSelectedPathComponent(),
			"this test needs the second child selected");
		assertEquals(List.of(ENTRY_OF_THE_ROOT), titlesInTheTable(panel),
			"today the table keeps what it showed; the fix makes it show the selected node's entries");
	}

	private static List<MysticCryptEntryModelBean> entriesTitled(final String title)
	{
		List<MysticCryptEntryModelBean> entries = new ArrayList<>();
		entries.add(MysticCryptEntryModelBean.builder().title(title.toCharArray()).build());
		return entries;
	}

	private static List<String> titlesInTheTable(final SecretKeyTreeWithContentPanel panel)
	{
		return panel.getTblTreeEntryTable().getGenericTableModel().getData().stream()
			.map(entry -> new String(entry.getTitle())).toList();
	}

	/** Runs the action the tree binds to the key, with the tree as the event's source */
	private static void press(final JTree tree, final String keyStroke)
	{
		Object actionKey = tree.getInputMap(JComponent.WHEN_FOCUSED)
			.get(KeyStroke.getKeyStroke(keyStroke));
		assertNotNull(actionKey, "the key '" + keyStroke + "' is not bound");
		Action action = tree.getActionMap().get(actionKey);
		assertNotNull(action, "the key '" + keyStroke + "' is bound to a missing action");
		action.actionPerformed(new ActionEvent(tree, ActionEvent.ACTION_PERFORMED, keyStroke));
	}

	@SuppressWarnings("unchecked")
	private static BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> treeNodeOf(
		final DefaultMutableTreeNode swingNode)
	{
		return (BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>)swingNode
			.getUserObject();
	}

	/** Walks the swing tree and hands back the node whose element carries the given name */
	private static DefaultMutableTreeNode swingNodeNamed(final JTree tree, final String name)
	{
		DefaultMutableTreeNode root = (DefaultMutableTreeNode)tree.getModel().getRoot();
		java.util.Enumeration<javax.swing.tree.TreeNode> nodes = root.preorderEnumeration();
		while (nodes.hasMoreElements())
		{
			DefaultMutableTreeNode node = (DefaultMutableTreeNode)nodes.nextElement();
			if (node.getUserObject()instanceof BaseTreeNode<?, ?> treeNode
				&& treeNode.getValue()instanceof GenericTreeElement<?> element
				&& name.equals(element.getName()))
			{
				return node;
			}
		}
		throw new IllegalStateException("no node named '" + name + "' in the tree");
	}
}
