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

import javax.swing.JLabel;
import javax.swing.JTree;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;
import io.github.astrapi69.swing.renderer.tree.renderer.state.NewGenericBaseTreeNodeCellRenderer;

/**
 * The tree's cell renderer: the one of the library, with the name of a node shown as it is written,
 * whatever characters it holds. The colours and the font of a label are the library's, which takes
 * them from the look and from the tree.
 *
 * @param <T>
 *            the type of the tree elements' content
 * @param <K>
 *            the type of the node ids
 */
public class NameAsWrittenTreeNodeCellRenderer<T, K>
	extends
		NewGenericBaseTreeNodeCellRenderer<T, K>
{

	/** What the library puts into the label instead of the name, which follows as it is written */
	private static final String NAMELESS = " ";

	/**
	 * {@inheritDoc}
	 * <p>
	 * The library makes a label of its own for every row and puts the name into it at once, so it
	 * gets a copy of the node without the name, and the name follows into a label that shows it as
	 * it is written. A node shown by its icon alone keeps its label without a text
	 */
	@Override
	protected JLabel initialize(final JTree tree, final BaseTreeNode<GenericTreeElement<T>, K> node,
		final boolean selected, final boolean expanded, final boolean leaf, final int row,
		final boolean hasFocus)
	{
		JLabel label = super.initialize(tree, node.toBuilder().displayValue(NAMELESS).build(),
			selected, expanded, leaf, row, hasFocus);
		if (NAMELESS.equals(label.getText()))
		{
			TextAsWritten.on(label).setText(node.getDisplayValue());
		}
		return label;
	}
}
