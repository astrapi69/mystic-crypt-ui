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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

import javax.swing.JLabel;

import io.github.astrapi69.swing.tree.panel.node.NodePanel;

/**
 * The labels of the panel that asks for the name of a tree node, whether it is a leaf and which
 * icon it has. The panel comes from the tree library with fixed English labels.
 */
final class NodePanelLabels
{

	private NodePanelLabels()
	{
	}

	/**
	 * Gives the labels of the panel their words in the language the application runs in
	 *
	 * @param panel
	 *            the panel; one without an icon choice has no label for it
	 * @return the same panel
	 */
	static NodePanel inTheRunningLanguage(final NodePanel panel)
	{
		panel.getLblName().setText(DatabaseViewText.NODE_NAME.text());
		panel.getLblLeaf().setText(DatabaseViewText.NODE_LEAF.text());
		JLabel icon = panel.getLblIconPath();
		if (icon != null)
		{
			icon.setText(DatabaseViewText.NODE_ICON.text());
		}
		return panel;
	}
}
