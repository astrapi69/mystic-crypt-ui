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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.List;
import java.util.function.BooleanSupplier;

import javax.swing.JMenuItem;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import javax.swing.tree.DefaultMutableTreeNode;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.MouseButton;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The keys themselves, pressed on the display the way a hand presses them (TC-0121, TC-0122 and
 * TC-0123): they arrive only where the keyboard focus is, so these tests also say that the focus is
 * where a person expects it. What each action does in detail is with {@link TreeShortcutsUiTest}
 * and {@link ToolbarSearchUiTest}, which call it without a key press.
 */
class TheKeyboardWorksTheTreeAndTheSearchUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final long WAIT_MILLIS = 10_000;

	@Test
	@DisplayName("TC-0121: F2 renames, Insert creates and Delete deletes the node a click selected")
	void theKeysOfTheTree_workOnTheNodeAClickSelected() throws Exception
	{
		ApplicationSteps application = signedIn("keys-of-the-tree.mcrdb");
		FrameFixture frame = application.showMainFrame();
		application.addNodeToTreeRoot(frame, "OldName");
		clickTheTreeRow("OldName");

		pressTheKeyThatOpensADialog(KeyEvent.VK_F2);
		DialogFixture editDialog = application.findDialogWithTitle("Edit node");
		JTextComponent nameToEdit = awaitTheKeyboardInATextFieldOf(editDialog.target());
		assertEquals("OldName", textOf(nameToEdit));
		robot.pressKey(KeyEvent.VK_CONTROL);
		robot.pressAndReleaseKeys(KeyEvent.VK_A);
		robot.releaseKey(KeyEvent.VK_CONTROL);
		robot.enterText("newname");
		robot.pressAndReleaseKeys(KeyEvent.VK_ENTER);
		UiTestSpeed.awaitClosed(editDialog.target());
		assertAll(() -> assertTrue(application.treeShowsARowNamed("newname"), "renamed"),
			() -> assertFalse(application.treeShowsARowNamed("OldName"), "the old name is gone"));

		clickTheTreeRow("newname");
		pressTheKeyThatOpensADialog(KeyEvent.VK_INSERT);
		typeTheNewNode(application, "child");
		assertEquals(List.of("child"), application.treeChildNamesOf("newname"));

		clickTheTreeRow("newname");
		pressTheKeyThatOpensADialog(KeyEvent.VK_DELETE);
		DialogFixture question = application.findDialogWithTitle("Confirm deletion");
		awaitCondition("the question has the keyboard", () -> focusOwner() != null
			&& SwingUtilities.isDescendingFrom(focusOwner(), question.target()));
		robot.pressAndReleaseKeys(KeyEvent.VK_ENTER);
		UiTestSpeed.awaitClosed(question.target());
		awaitCondition("the node is gone from the tree",
			() -> !application.treeShowsARowNamed("newname"));
	}

	@Test
	@DisplayName("TC-0122: what is typed into the search field of the toolbar jumps to the first match, Enter to the next")
	void typingInTheSearchField_jumpsToTheFirstMatch_andEnterToTheNext() throws Exception
	{
		ApplicationSteps application = signedIn("keys-of-the-search.mcrdb");
		FrameFixture frame = application.showMainFrame();
		application.addNodeToTreeRoot(frame, "FindMeFirst");
		application.addNodeToTreeRoot(frame, "FindMeSecond");
		JTextComponent searchField = frame.textBox("global.toolbar.menu.file.search.database")
			.target();

		robot.click(searchField);
		awaitTheKeyboardIn(searchField);
		robot.enterText("findme");
		awaitCondition("the first match is selected",
			() -> "FindMeFirst".equals(application.selectedTreeNodeName()));
		robot.pressAndReleaseKeys(KeyEvent.VK_ENTER);

		awaitCondition("the next match is selected",
			() -> "FindMeSecond".equals(application.selectedTreeNodeName()));
	}

	@Test
	@DisplayName("TC-0123: after the sign-in at the start the \"New node\" dialog has the keyboard at once, and Enter adds the node")
	void theNewNodeDialog_hasTheKeyboardAtOnce_afterTheSignInAtTheStart() throws Exception
	{
		ApplicationSteps application = signedIn("keyboard-after-the-start.mcrdb");
		application.showMainFrame();

		chooseAddNodeWithTheMouse();
		typeTheNewNode(application, "typed");

		assertTrue(application.treeShowsARowNamed("typed"));
	}

	@Test
	@DisplayName("TC-0123: after a sign-in through File > Open Database while the main window shows, the \"New node\" dialog has the keyboard at once as well")
	void theNewNodeDialog_hasTheKeyboardAtOnce_afterASignInFromTheMainWindow() throws Exception
	{
		File databaseFile = new File(tempHome, "keyboard-after-open-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		launchApplication().requireOkDisabled().cancel();
		awaitApplicationInitialized();
		ApplicationSteps application = new ApplicationSteps(robot);
		application.showMainFrame();
		application.fireMenuItem(MenuId.OPEN_DATABASE_FILE.propertiesKey());
		awaitSignInDialog().checkMasterPassword().typeMasterPassword(MASTER_PASSWORD)
			.browseApplicationFile(databaseFile).requireOkEnabled().okAndAwaitSignIn();
		application.awaitSignedIn();
		robot.waitForIdle();

		chooseAddNodeWithTheMouse();
		typeTheNewNode(application, "typed");

		assertTrue(application.treeShowsARowNamed("typed"));
	}

	/** A right click on the free area of the tree and a click on "add node...", as a hand does */
	private void chooseAddNodeWithTheMouse()
	{
		JTree tree = tree();
		Point belowTheNodes = GuiActionRunner.execute(() -> {
			Rectangle lastRow = tree.getRowBounds(tree.getRowCount() - 1);
			return new Point(30, lastRow == null ? 30 : lastRow.y + lastRow.height + 30);
		});
		robot.click(tree, belowTheNodes, MouseButton.RIGHT_BUTTON, 1);
		JMenuItem addNode = showingMenuItem("add node...");
		WindowManagement.passTheTime();
		robot.click(addNode);
	}

	private void pressTheKeyThatOpensADialog(final int keyCode)
	{
		WindowManagement.passTheTime();
		robot.pressAndReleaseKeys(keyCode);
	}

	private JMenuItem showingMenuItem(final String text)
	{
		GenericTypeMatcher<JMenuItem> showing = new GenericTypeMatcher<>(JMenuItem.class, true)
		{
			@Override
			protected boolean isMatching(final JMenuItem item)
			{
				return text.equals(item.getText());
			}
		};
		awaitCondition("the menu offers " + text, () -> !robot.finder().findAll(showing).isEmpty());
		return robot.finder().find(showing);
	}

	private static JTree tree()
	{
		return MysticCryptApplicationFrame.getInstance().getApplicationPanel()
			.getSecretKeyTreeWithContentPanel().getTree();
	}

	/** Types a name into the "New node" dialog without a click and confirms with Enter */
	private void typeTheNewNode(final ApplicationSteps application, final String name)
	{
		DialogFixture newNode = application.findDialogWithTitle("New node");
		JTextComponent nameField = awaitTheKeyboardInATextFieldOf(newNode.target());
		robot.enterText(name);
		assertEquals(name, textOf(nameField), "what is typed lands in the name field");
		robot.pressAndReleaseKeys(KeyEvent.VK_ENTER);
		UiTestSpeed.awaitClosed(newNode.target());
	}

	private ApplicationSteps signedIn(final String databaseName) throws Exception
	{
		File databaseFile = new File(tempHome, databaseName);
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		return signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
	}

	private void clickTheTreeRow(final String name)
	{
		JTree tree = tree();
		Point middleOfTheRow = GuiActionRunner.execute(() -> {
			for (int row = 0; row < tree.getRowCount(); row++)
			{
				if (tree.getPathForRow(row)
					.getLastPathComponent()instanceof DefaultMutableTreeNode node
					&& node.getUserObject()instanceof BaseTreeNode<?, ?> treeNode
					&& name.equals(treeNode.getDisplayValue()))
				{
					Rectangle bounds = tree.getRowBounds(row);
					return new Point(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
				}
			}
			throw new IllegalStateException("the tree shows no row named '" + name + "'");
		});
		robot.click(tree, middleOfTheRow, MouseButton.LEFT_BUTTON, 1);
		awaitTheKeyboardIn(tree);
	}

	private static JTextComponent awaitTheKeyboardInATextFieldOf(final Window window)
	{
		awaitCondition("a text field of the dialog has the keyboard",
			() -> focusOwner()instanceof JTextComponent field
				&& SwingUtilities.isDescendingFrom(field, window));
		return (JTextComponent)focusOwner();
	}

	private static void awaitTheKeyboardIn(final Component component)
	{
		awaitCondition(component.getClass().getSimpleName() + " has the keyboard",
			() -> focusOwner() == component);
	}

	private static Component focusOwner()
	{
		return GuiActionRunner
			.execute(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
	}

	private static String textOf(final JTextComponent field)
	{
		return GuiActionRunner.execute(() -> field.getText());
	}

	private static void awaitCondition(final String description, final BooleanSupplier supplier)
	{
		Pause.pause(new Condition(description)
		{
			@Override
			public boolean test()
			{
				return supplier.getAsBoolean();
			}
		}, WAIT_MILLIS);
	}
}
