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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Dialog;
import java.io.File;
import java.util.concurrent.TimeUnit;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The File menu creates a new database, as the toolbar button does.
 * <p>
 * Measured on develop {@code d2fcb4edd}: "New database" existed only as a toolbar button, the File
 * menu offered Open, Show, Close, Search, Save and Save As but no way to create one. The menu item
 * runs the same {@code NewApplicationFileAction} as the button, so the file chooser, the "Create
 * your master key" dialog and the overwrite question are the ones the button gives.
 */
class NewDatabaseInTheFileMenuUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** The title of the dialog in which a new database gets its master key */
	private static final String CREATE_MASTER_KEY = "Create your master key";

	@Test
	@DisplayName("New Database... is the first item of the File menu")
	void newDatabaseIsTheFirstItemOfTheFileMenu()
	{
		SignInDialogSteps signIn = launchApplication();
		signIn.requireOkDisabled().cancel();
		awaitApplicationInitialized();

		String firstItemName = GuiActionRunner.execute(() -> {
			JMenu fileMenu = robot.finder().findByName("global.menu.file", JMenu.class, false);
			Component first = fileMenu.getMenuComponent(0);
			return first.getName();
		});

		assertEquals(MenuId.NEW_DATABASE.propertiesKey(), firstItemName,
			"creating a database is the first thing the File menu offers");
		assertEquals("New Database...", GuiActionRunner.execute(() -> menuItem().getText()),
			"and it says what it does");
		assertTrue(GuiActionRunner.execute(() -> menuItem().isEnabled()),
			"with nothing open it is the way to a first database, as the toolbar button is");
	}

	@Test
	@DisplayName("the toolbar button calls the same command New application")
	void theToolbarButtonHasTheNameOfTheMenuItem()
	{
		SignInDialogSteps signIn = launchApplication();
		signIn.requireOkDisabled().cancel();
		awaitApplicationInitialized();

		assertEquals("New application",
			GuiActionRunner.execute(() -> robot.finder()
				.findByName(MenuId.NEW_DATABASE_TOOL_BAR.propertiesKey(), JButton.class, false)
				.getToolTipText()));
	}

	@Test
	@DisplayName("New Database... in the File menu creates a database at the chosen path, as the toolbar does")
	void theMenuItemCreatesTheDatabase() throws Exception
	{
		File chosen = new File(tempHome, "created-by-the-menu.mcrdb");
		SignInDialogSteps signIn = launchApplication();
		signIn.requireOkDisabled().cancel();
		awaitApplicationInitialized();

		JMenuItem newDatabaseItem = menuItem();
		// invokeLater: the action opens a modal file chooser, which would block a synchronous call
		SwingUtilities.invokeLater(newDatabaseItem::doClick);
		JFileChooser fileChooser = JFileChooserFinder.findFileChooser()
			.withTimeout(15, TimeUnit.SECONDS).using(robot).target();
		SwingUtilities.invokeLater(() -> {
			fileChooser.setSelectedFile(chosen);
			fileChooser.approveSelection();
		});
		CreateMasterKeySteps createMasterKey = awaitCreateMasterKey();
		assertFalse(chosen.exists(), "choosing the path creates nothing yet (#952)");
		createMasterKey.checkMasterPassword().typeMasterPasswordWithRepeat(MASTER_PASSWORD)
			.requireOkEnabled().okAndAwaitClose();

		assertTrue(chosen.length() > 0, "OK writes the database to the file chosen: " + chosen);
	}

	private JMenuItem menuItem()
	{
		return robot.finder().findByName(MenuId.NEW_DATABASE.propertiesKey(), JMenuItem.class,
			false);
	}

	private CreateMasterKeySteps awaitCreateMasterKey()
	{
		DialogFixture createMasterKeyDialog = WindowFinder
			.findDialog(new GenericTypeMatcher<Dialog>(Dialog.class)
			{
				@Override
				protected boolean isMatching(final Dialog candidate)
				{
					return CREATE_MASTER_KEY.equals(candidate.getTitle()) && candidate.isShowing();
				}
			}).withTimeout(10, TimeUnit.SECONDS).using(robot);
		return new CreateMasterKeySteps(robot, createMasterKeyDialog);
	}
}
