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

import java.util.ArrayList;
import java.util.Objects;

import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;
import io.github.astrapi69.swing.tree.panel.node.IconNodeModel;

/**
 * The icon of a tree node and the choice the dialogs "New node." and "Edit node." offer for it
 * (#1010).
 * <p>
 * The choice is the KeePass icon, the same list the entry editor offers ({@link EntryIcons}): it is
 * stored as the element's property {@link KeePassTreeConverter#KEEPASS_ICON_INDEX_PROPERTY}
 * (decision 5 of the 9.0 vault content, which the KeePass export writes), and the path is derived
 * from it for the tree renderer, which also needs the text flag for a node to keep its name (#206).
 * "No icon" clears all of it. An icon outside the set, the silk icons of the two default groups, is
 * not a stored choice: a node that keeps it keeps it unless the user picks another.
 */
public final class NodeIcons
{

	private NodeIcons()
	{
	}

	/**
	 * The model of a dialog for a new node: no name, no icon, the shipped icons on offer
	 *
	 * @return the new model
	 */
	public static IconNodeModel newModel()
	{
		IconNodeModel model = new IconNodeModel();
		model.setIconPathChoices(new ArrayList<>(EntryIcons.choices()));
		return model;
	}

	/**
	 * The model of the dialog that edits the given node
	 *
	 * @param element
	 *            the element of the node
	 * @return the model with the node's name, leaf flag and icon path, the shipped icons on offer
	 */
	public static IconNodeModel modelOf(final GenericTreeElement<?> element)
	{
		IconNodeModel model = newModel();
		model.setName(element.getName());
		model.setLeaf(element.isLeaf());
		model.setIconPath(element.getIconPath());
		return model;
	}

	/**
	 * Applies the icon the dialog ended with to the element: the path the element already has
	 * changes nothing, none clears the icon, a shipped path sets the index, the path and the text
	 * flag
	 *
	 * @param element
	 *            the element of the node
	 * @param chosenPath
	 *            the icon path the dialog ended with, {@code null} or empty for no icon
	 * @throws IllegalArgumentException
	 *             if the path is neither the node's current one nor a shipped one
	 */
	public static void apply(final GenericTreeElement<?> element, final String chosenPath)
	{
		String path = chosenPath == null || chosenPath.isEmpty() ? null : chosenPath;
		if (Objects.equals(path, element.getIconPath()))
		{
			return;
		}
		if (path == null)
		{
			element.getProperties().remove(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY);
			element.setIconPath(null);
			element.setSelectedIconPath(null);
			element.setWithText(false);
			return;
		}
		Integer index = KeePassIcons.indexOfPath(path);
		if (index == null)
		{
			throw new IllegalArgumentException(
				"the icon " + path + " is not one of the icons the application ships");
		}
		element.getProperties().put(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY, index);
		element.setIconPath(path);
		element.setSelectedIconPath(null);
		element.setWithText(true);
	}
}
