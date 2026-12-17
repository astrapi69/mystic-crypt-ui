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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;

import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * The icon field of the node dialogs (#1010): a node is given a KeePass icon through the real
 * dialogs, the index and the path are there after save and a new sign-in, a KeePass export carries
 * the index, and a node with a silk default keeps it when its dialog is confirmed untouched
 */
class ANodeIsGivenAShippedIconUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();
	private static final String NODE = "Banking";
	private static final String SILK_DEFAULT_NODE = "mykeys";
	private static final String SILK_FOLDER = "io/github/astrapi69/silk/icons/folder.png";

	private static void assertHoldsIcon(
		final GenericTreeElement<List<MysticCryptEntryModelBean>> element, final int index)
	{
		assertEquals(KeePassIcons.pathOf(index), element.getIconPath());
		assertEquals(index,
			element.getProperties().get(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY));
		assertTrue(element.isWithText(), "the node keeps its name beside the icon");
	}

	@Test
	void aNodeKeepsTheIconChosenInTheDialogsAndExportsItsIndex() throws Exception
	{
		File databaseFile = new File(tempHome, "node-icon-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);

		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();

		application.addNodeToTreeRootWithIcon(frame, NODE, KeePassIcons.pathOf(66));
		assertHoldsIcon(application.elementOfNode(NODE), 66);
		assertEquals(66, application.exportedKeePassIconIndexOfNode(NODE));

		application.editNodeIcon(frame, NODE, KeePassIcons.pathOf(48));
		assertHoldsIcon(application.elementOfNode(NODE), 48);

		application.saveDatabase();
		shutdownApplication();

		ApplicationSteps reopened = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture reopenedFrame = reopened.showMainFrame();
		assertHoldsIcon(reopened.elementOfNode(NODE), 48);
		assertEquals(48, reopened.exportedKeePassIconIndexOfNode(NODE));
		assertEquals(KeePassIcons.pathOf(48),
			reopened.iconFieldOfEditDialogShows(reopenedFrame, NODE));

		reopened.editNodeIcon(reopenedFrame, NODE, null);
		GenericTreeElement<List<MysticCryptEntryModelBean>> cleared = reopened.elementOfNode(NODE);
		assertNull(cleared.getIconPath());
		assertFalse(cleared.isWithText());
		assertFalse(
			cleared.getProperties().containsKey(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY));
		assertEquals(0, reopened.exportedKeePassIconIndexOfNode(NODE),
			"a node without a stored choice reaches KeePass with its default icon, index 0");
	}

	@Test
	void aSilkDefaultSurvivesAnEditThatDoesNotTouchTheIcon() throws Exception
	{
		File databaseFile = new File(tempHome, "node-silk-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);

		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		assertEquals(SILK_FOLDER, application.elementOfNode(SILK_DEFAULT_NODE).getIconPath());

		application.editNodeAndConfirmUntouched(frame, SILK_DEFAULT_NODE);

		GenericTreeElement<List<MysticCryptEntryModelBean>> element = application
			.elementOfNode(SILK_DEFAULT_NODE);
		assertEquals(SILK_FOLDER, element.getIconPath(),
			"confirming the dialog without touching the icon must leave the silk icon");
		assertTrue(element.isWithText());
		assertFalse(
			element.getProperties().containsKey(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY));
	}
}
