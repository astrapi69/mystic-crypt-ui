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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;
import io.github.astrapi69.swing.tree.panel.node.IconNodeModel;

/**
 * The icon of a node, chosen in the dialogs "New node." and "Edit node." (#1010): the choice is the
 * KeePass icon, stored as its index with the path derived (decision 5 of the 9.0 vault content),
 * and a node whose icon is not in that set keeps it unless the user changes it. Proven without a
 * display
 */
class NodeIconsTest
{

	private static final String SILK_FOLDER = "io/github/astrapi69/silk/icons/folder.png";
	private static final String SILK_BOOK = "io/github/astrapi69/silk/icons/book.png";

	private static GenericTreeElement<List<MysticCryptEntryModelBean>> element(final String name)
	{
		return GenericTreeElement.<List<MysticCryptEntryModelBean>> builder().name(name).build();
	}

	@Test
	@DisplayName("a new node's dialog has no icon chosen and offers the shipped KeePass set")
	void aNewNodeOffersTheShippedSet()
	{
		IconNodeModel model = NodeIcons.newModel();

		assertNull(model.getIconPath());
		assertTrue(model.offersIcons());
		assertEquals(EntryIcons.choices(), model.getIconPathChoices());
	}

	@Test
	@DisplayName("the edit dialog opens on the node's name, leaf flag and shipped icon")
	void theEditDialogOpensOnTheNode()
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = element("Bank");
		element.setLeaf(true);
		NodeIcons.apply(element, KeePassIcons.pathOf(48));

		IconNodeModel model = NodeIcons.modelOf(element);

		assertEquals("Bank", model.getName());
		assertTrue(model.isLeaf());
		assertEquals(KeePassIcons.pathOf(48), model.getIconPath());
		assertEquals(EntryIcons.choices(), model.getIconPathChoices());
	}

	@ParameterizedTest(name = "the KeePass icon {0} sets the index, the path and the text flag")
	@ValueSource(ints = { 0, 1, 48, 68 })
	void aChoiceSetsIndexAndPathForEveryNode(final int index)
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = element("Bank");
		element.setSelectedIconPath("img/old-selected.png");

		NodeIcons.apply(element, KeePassIcons.pathOf(index));

		assertEquals(index,
			element.getProperties().get(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY));
		assertEquals(KeePassIcons.pathOf(index), element.getIconPath());
		assertTrue(element.isWithText(),
			"the renderer blanks the name of a node without this flag");
		assertNull(element.getSelectedIconPath(),
			"a stale selected path would override the choice in the renderer");
	}

	@ParameterizedTest(name = "\"{0}\" as the choice clears index, path and text flag")
	@NullAndEmptySource
	void noIconClearsEverything(final String none)
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = element("Bank");
		NodeIcons.apply(element, KeePassIcons.pathOf(48));

		NodeIcons.apply(element, none);

		assertFalse(
			element.getProperties().containsKey(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY));
		assertNull(element.getIconPath());
		assertFalse(element.isWithText());
	}

	@Test
	@DisplayName("a silk default left alone keeps its path, text flag and (absent) index")
	void aSilkDefaultSurvivesAnEditThatDoesNotTouchTheIcon()
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = element("Root");
		element.setIconPath(SILK_BOOK);
		element.setWithText(true);

		IconNodeModel model = NodeIcons.modelOf(element);
		assertEquals(SILK_BOOK, model.getIconPath());
		NodeIcons.apply(element, model.getIconPath());

		assertEquals(SILK_BOOK, element.getIconPath());
		assertTrue(element.isWithText());
		assertFalse(
			element.getProperties().containsKey(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY));
	}

	@Test
	@DisplayName("an imported group of an index beyond the shipped set keeps its index when the icon is left alone")
	void anIndexBeyondTheShippedSetIsKept()
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = element("Imported");
		element.getProperties().put(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY, 200);

		NodeIcons.apply(element, NodeIcons.modelOf(element).getIconPath());

		assertEquals(200,
			element.getProperties().get(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY));
		assertNull(element.getIconPath());
	}

	@Test
	@DisplayName("a silk default can be replaced by a KeePass choice and cleared")
	void aSilkDefaultCanBeReplacedAndCleared()
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = element("Folder");
		element.setIconPath(SILK_FOLDER);
		element.setWithText(true);

		NodeIcons.apply(element, KeePassIcons.pathOf(3));
		assertEquals(KeePassIcons.pathOf(3), element.getIconPath());
		assertEquals(3,
			element.getProperties().get(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY));

		element.setIconPath(SILK_FOLDER);
		NodeIcons.apply(element, null);
		assertNull(element.getIconPath());
		assertFalse(element.isWithText());
	}

	@ParameterizedTest(name = "the path \"{0}\" is not shipped and is refused")
	@ValueSource(strings = { "img/nowhere.png", "../../etc/passwd", "img/keepass/C99_Missing.png" })
	void aPathThatIsNeitherCurrentNorShippedIsRefused(final String path)
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = element("Bank");

		assertThrows(IllegalArgumentException.class, () -> NodeIcons.apply(element, path));
		assertNull(element.getIconPath());
	}
}
