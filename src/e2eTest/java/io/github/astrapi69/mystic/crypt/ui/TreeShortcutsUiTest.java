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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * End-to-end use case "work the tree from the keyboard", without ever touching the context menu: F2
 * opens the selected node for editing and renames it once confirmed, Delete asks before removing it
 * and removes it once confirmed, Insert adds a child to the selected node. Driven through the real
 * tree, because what a key does depends on the focus and the selection, which no headless test can
 * stand in for. The key is looked up in the tree's input map and its action run; the keys
 * themselves are pressed in {@link TheKeyboardWorksTheTreeAndTheSearchUiTest}.
 */
class TreeShortcutsUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	@Test
	@DisplayName("F2 opens the selected node for editing")
	void f2OpensTheSelectedNodeForEditing() throws IOException
	{
		File databaseFile = new File(tempHome, "tree-shortcuts-edit.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.addNodeToTreeRoot(frame, "NodeToRename");
		application.selectTreeNodeByNameAndFocus("NodeToRename");

		javax.swing.SwingUtilities.invokeLater(() -> application.pressOnTree(KeyEvent.VK_F2));

		DialogFixture editDialog = application.findDialogWithTitle("Edit node");
		assertEquals("NodeToRename",
			GuiActionRunner.execute(() -> editDialog.textBox().target().getText()),
			"the editing opened on a node other than the selected one");
		editDialog.close();
	}

	@Test
	@DisplayName("Delete asks before it removes the selected node")
	void deleteAsksBeforeItRemovesTheSelectedNode() throws IOException
	{
		File databaseFile = new File(tempHome, "tree-shortcuts-delete.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.addNodeToTreeRoot(frame, "NodeToDelete");
		application.selectTreeNodeByNameAndFocus("NodeToDelete");
		assertEquals("NodeToDelete", application.selectedTreeNodeName());

		javax.swing.SwingUtilities.invokeLater(() -> application.pressOnTree(KeyEvent.VK_DELETE));

		DialogFixture confirmation = application.findDialogWithTitle("Confirm deletion");
		confirmation.close();
		robot.waitForIdle();
		assertTrue(application.treeShowsARowNamed("NodeToDelete"),
			"cancelling the confirmation must leave the node where it was");
	}

	@Test
	@DisplayName("F2 renames the selected node once the new name is confirmed")
	void f2RenamesTheSelectedNode() throws IOException
	{
		File databaseFile = new File(tempHome, "tree-shortcuts-rename.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.addNodeToTreeRoot(frame, "OldName");
		application.selectTreeNodeByNameAndFocus("OldName");

		javax.swing.SwingUtilities.invokeLater(() -> application.pressOnTree(KeyEvent.VK_F2));

		DialogFixture editDialog = application.findDialogWithTitle("Edit node");
		GuiActionRunner.execute(() -> editDialog.textBox().target().setText("NewName"));
		robot.waitForIdle();
		clickOkOnSettledDialog(editDialog);

		assertTrue(application.treeShowsARowNamed("NewName"),
			"confirming the edit did not rename the node");
		assertFalse(application.treeShowsARowNamed("OldName"),
			"the old name is still in the tree after the rename");
	}

	@Test
	@DisplayName("Delete removes the selected node once the confirmation is answered with OK")
	void deleteRemovesTheSelectedNodeWhenConfirmed() throws IOException
	{
		File databaseFile = new File(tempHome, "tree-shortcuts-delete-confirmed.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.addNodeToTreeRoot(frame, "NodeToRemove");
		application.selectTreeNodeByNameAndFocus("NodeToRemove");

		javax.swing.SwingUtilities.invokeLater(() -> application.pressOnTree(KeyEvent.VK_DELETE));
		application.confirmOptionPaneDialog("Confirm deletion");
		robot.waitForIdle();

		assertFalse(application.treeShowsARowNamed("NodeToRemove"),
			"confirming the deletion left the node in the tree");
	}

	@Test
	@DisplayName("Insert adds a child to the selected node")
	void insertAddsAChildToTheSelectedNode() throws IOException
	{
		File databaseFile = new File(tempHome, "tree-shortcuts-insert.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.addNodeToTreeRoot(frame, "ParentNode");
		application.selectTreeNodeByNameAndFocus("ParentNode");

		javax.swing.SwingUtilities.invokeLater(() -> application.pressOnTree(KeyEvent.VK_INSERT));

		DialogFixture newNodeDialog = application.findDialogWithTitle("New node");
		GuiActionRunner.execute(() -> newNodeDialog.textBox().target().setText("ChildNode"));
		robot.waitForIdle();
		clickOkOnSettledDialog(newNodeDialog);

		assertTrue(application.treeChildNamesOf("ParentNode").contains("ChildNode"),
			"Insert did not add the typed node under the selected one");
		application.expandTreeRowNamed("ParentNode");
		assertTrue(application.treeShowsARowNamed("ChildNode"),
			"the new node is in the model but the tree does not show it");
	}

	/**
	 * Clicks OK on the dialog only once its bounds on screen have settled and waits until the click
	 * has closed it. The window manager of the test display places a new window at a transient
	 * position and then moves it, and a click computed against the transient bounds misses the
	 * button (#962, #1130, #1131); the release gate on 46f9f0ff showed the dialog still open with
	 * the event thread in its modal loop, which fits such a miss. Waiting for the dialog to be the
	 * active window was measured to fail and is not used: it timed out in 26 of 80 waits of run
	 * 45589362420 while the click on the unchanged test worked, because the active window stays the
	 * main frame ({@link WindowManagement#passTheTime} says why). The click is not repeated, which
	 * would hide the defect.
	 *
	 * @param dialog
	 *            the dialog to confirm
	 */
	private void clickOkOnSettledDialog(final DialogFixture dialog)
	{
		UiTestSpeed.awaitSettled(dialog.target());
		dialog.button(org.assertj.swing.core.matcher.JButtonMatcher.withText("OK")).click();
		UiTestSpeed.awaitClosed(dialog.target());
	}

}
