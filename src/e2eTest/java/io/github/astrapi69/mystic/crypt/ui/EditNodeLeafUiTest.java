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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;

import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The "Is leaf" choice of the "Edit node" dialog reaches the element, and a node with children is
 * never made a leaf
 */
class EditNodeLeafUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	@Test
	void leafChoiceOfAChildlessNode_reachesTheElement() throws IOException
	{
		FrameFixture frame = signedInWithNode("leaf.mcrdb", "Childless");

		application.editNodeLeaf(frame, "Childless", true);

		assertArrayEquals(new boolean[] { true, true }, application.leafStateOf("Childless"),
			"the node and its element agree that the node is a leaf");
		assertTrue(application.editDialogShowsLeafTicked(frame, "Childless"),
			"the dialog reopens with the choice that was made");
	}

	@Test
	void leafChoiceOfANodeWithChildren_isRefusedAndExplained() throws IOException
	{
		FrameFixture frame = signedInWithNode("leaf-children.mcrdb", "Parent");
		application.addChildNode(frame, "Parent", "Child");

		application.editNodeLeaf(frame, "Parent", true);
		application.dismissMessageDialog("Node has children");

		assertArrayEquals(new boolean[] { false, false }, application.leafStateOf("Parent"),
			"a node with a child stays a folder, in the node and in its element");
		assertEquals(1, application.treeChildNamesOf("Parent").size(), "the child is still there");
		assertTrue(application.treeChildNamesOf("Parent").contains("Child"));
	}

	private ApplicationSteps application;

	private FrameFixture signedInWithNode(String databaseName, String nodeName) throws IOException
	{
		File databaseFile = new File(tempHome, databaseName);
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.addNodeToTreeRoot(frame, nodeName);
		return frame;
	}
}
