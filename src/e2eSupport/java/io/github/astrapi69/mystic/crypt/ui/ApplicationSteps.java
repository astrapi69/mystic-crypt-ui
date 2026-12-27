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

import java.awt.Dialog;
import java.awt.Rectangle;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.swing.JMenuItem;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.action.NewSettingsFrameAction;
import io.github.astrapi69.mystic.crypt.action.SearchApplicationFileAction;
import io.github.astrapi69.mystic.crypt.keepass.KeePassDialogTexts;
import io.github.astrapi69.mystic.crypt.panel.dbtree.DatabaseViewText;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.base.BaseMenuId;
import io.github.astrapi69.swing.enumeration.FrameMode;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * Reusable steps for driving the signed-in application: menu actions (the main frame is never made
 * visible in tests, so menu items are triggered through their action, found by their stable
 * component name) and the KeePass import/export dialogs those actions open.
 * <p>
 * Same interaction conventions as {@link SignInDialogSteps}
 */
final class ApplicationSteps
{

	/** How long a dialog gets to appear after the action that opens it */
	private static final int DIALOG_TIMEOUT_SECONDS = 10;

	/** The title of the lethenon plugin's wallet window, which opens every other lethenon tool */
	private static final String LETHENON_WALLET = "Wallet";

	/**
	 * How long a KeePass import or export gets before its result dialog appears. The dialog follows
	 * a key derivation: the KeePassXC fixture's Argon2d took 4.4 to 4.9 seconds per load on a
	 * 16-core machine, and the 10 seconds any dialog gets timed out in CI, intermittently (#414)
	 */
	private static final int KEY_DERIVATION_TIMEOUT_SECONDS = 90;


	private final Robot robot;

	/**
	 * The wallet window this sign-in opened, null until {@link #openLethenonWallet()} opened one.
	 * The application's desktop pane is one for the whole JVM ({@code SingletonDesktopPane} of
	 * swing-base-components), so the windows of an earlier test of the same class are still on it:
	 * a wallet window found by its title alone can be theirs, out of sight and with a plugin
	 * installed for another test (#804 A1)
	 */
	private javax.swing.JInternalFrame lethenonWallet;

	ApplicationSteps(Robot robot)
	{
		this.robot = robot;
	}

	/**
	 * Waits until the application model reports a completed sign-in. A start that is still running
	 * is waited for first, through the signal the application gives when it has completed (#522);
	 * after a sign-in that is not a start, such as opening another database, nothing is running and
	 * only the model is checked.
	 */
	ApplicationSteps awaitSignedIn()
	{
		AwaitStartup.startCompleted();
		Pause.pause(new Condition("application model is signed in")
		{
			@Override
			public boolean test()
			{
				MysticCryptApplicationFrame applicationFrame = MysticCryptApplicationFrame
					.getInstance();
				return applicationFrame != null && applicationFrame.getModelObject() != null
					&& applicationFrame.getModelObject().isSignedIn()
					&& applicationFrame.getApplicationPanel() != null;
			}
		}, 15000);
		return this;
	}

	/**
	 * Opens the KeePass import dialog via the File menu, selects the given {@code .kdbx} file
	 * through the file chooser, enters the password, confirms with OK and closes the success
	 * message - the complete import use case as a user performs it
	 */
	ApplicationSteps importKeePassDatabase(File keePassFile, String password)
	{
		return importThroughTheDialog(keePassFile, password, null);
	}

	/**
	 * Drives the KeePass import dialog like {@link #importKeePassDatabase} but additionally
	 * supplies a key file: it enables the "Key File" checkbox and browses to the given key file, so
	 * the import builds a password + key-file {@code KdbxCredentials}.
	 *
	 * @param keePassFile
	 *            the {@code .kdbx} file to import
	 * @param password
	 *            the database password
	 * @param keyFile
	 *            the key file protecting the database
	 * @return this
	 */
	ApplicationSteps importKeePassDatabaseWithKeyFile(File keePassFile, String password,
		File keyFile)
	{
		return importThroughTheDialog(keePassFile, password, keyFile);
	}

	/**
	 * Drives the KeePass import dialog with a key file ALONE: the password box stays empty, the
	 * "Key File" checkbox is enabled and the key file picked, so the import builds a key-file-only
	 * {@code KdbxCredentials} (the branch of {@code ImportKeePassDatabaseAction} taken when the
	 * password is empty and a key file is chosen).
	 *
	 * @param keePassFile
	 *            the {@code .kdbx} file to import
	 * @param keyFile
	 *            the key file that is the database's only credential
	 * @return this
	 */
	ApplicationSteps importKeePassDatabaseWithKeyFileOnly(File keePassFile, File keyFile)
	{
		return importThroughTheDialog(keePassFile, null, keyFile);
	}

	/**
	 * The import dialog from the menu to the success message: the file picked, the password typed
	 * only when there is one, the key file enabled and picked only when there is one
	 */
	private ApplicationSteps importThroughTheDialog(File keePassFile, String passwordOrNull,
		File keyFileOrNull)
	{
		clickMenuItem(MenuId.IMPORT_KEEPASS.propertiesKey());

		DialogFixture importDialog = findDialogWithTitle(KeePassDialogTexts.importTitle());
		browseAndPickFile(importDialog, "btnFile", keePassFile);
		if (passwordOrNull != null)
		{
			GuiActionRunner.execute(
				() -> importDialog.textBox("txtPassword").target().setText(passwordOrNull));
		}
		if (keyFileOrNull != null)
		{
			// doClick (not setSelected) so the checkbox's listener fires and enables the key-file
			// browser
			GuiActionRunner.execute(() -> importDialog.checkBox("cbxKeyFile").target().doClick());
			robot.waitForIdle();
			browseAndPickFile(importDialog, "btnKeyFile", keyFileOrNull);
		}
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(importDialog, "OK");

		dismissMessageDialog(KeePassDialogTexts.importDoneTitle(), KEY_DERIVATION_TIMEOUT_SECONDS);
		return this;
	}

	/**
	 * Imports a KeePass file through the File menu, expects the "Import failed" dialog, and returns
	 * what it said before closing it - so that a test can tell one reason for a refusal from
	 * another, a wrong password from a file the library cannot read (#568)
	 *
	 * @param keePassFile
	 *            the KeePass file to import
	 * @param password
	 *            the password typed into the import dialog
	 * @return the message of the "Import failed" dialog
	 */
	String importKeePassDatabaseReadingTheRefusal(File keePassFile, String password)
	{
		clickMenuItem(MenuId.IMPORT_KEEPASS.propertiesKey());

		DialogFixture importDialog = findDialogWithTitle(KeePassDialogTexts.importTitle());
		browseAndPickFile(importDialog, "btnFile", keePassFile);
		GuiActionRunner
			.execute(() -> importDialog.textBox("txtPassword").target().setText(password));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(importDialog, "OK");

		DialogFixture refusal = findDialogWithTitle("Import failed");
		javax.swing.JOptionPane optionPane = (javax.swing.JOptionPane)robot.finder()
			.findByType(refusal.target(), javax.swing.JOptionPane.class);
		String message = GuiActionRunner.execute(() -> String.valueOf(optionPane.getMessage()));
		dismissMessageDialog("Import failed");
		return message;
	}

	/** Opens the KeePass import dialog via the File menu and leaves it open */
	DialogFixture openTheKeePassImport()
	{
		clickMenuItem(MenuId.IMPORT_KEEPASS.propertiesKey());
		return findDialogWithTitle(KeePassDialogTexts.importTitle());
	}

	/** Opens the KeePass import dialog via the File menu and cancels it - nothing is imported */
	ApplicationSteps importKeePassCancel()
	{
		clickMenuItem(MenuId.IMPORT_KEEPASS.propertiesKey());
		cancelOptionPaneDialog(KeePassDialogTexts.importTitle());
		return this;
	}

	/** Chooses the panel view in the settings and waits until the frame is in it */
	ApplicationSteps switchToPanelMode()
	{
		chooseViewMode(FrameMode.APPLICATION_PANEL);
		return this;
	}

	/** Chooses the desktop view in the settings and waits until the frame is in it */
	ApplicationSteps switchToDesktopMode()
	{
		chooseViewMode(FrameMode.DESKTOP_PANE);
		return this;
	}

	/**
	 * Picks the given view in the settings dialog and closes it, which is what saves the choice and
	 * puts the frame into that view
	 *
	 * @param viewMode
	 *            the view to choose
	 */
	ApplicationSteps chooseViewMode(final FrameMode viewMode)
	{
		DialogFixture settings = openSettingsDialog();
		selectSettingsTab(settings, "General");
		GuiActionRunner
			.execute(() -> settings.comboBox("cmbViewMode").target().setSelectedItem(viewMode));
		robot.waitForIdle();
		settings.button("btnCloseSettings").click();
		awaitFrameMode(viewMode);
		return this;
	}

	private void awaitFrameMode(FrameMode expected)
	{
		Pause.pause(new Condition("frame is in " + expected + " mode")
		{
			@Override
			public boolean test()
			{
				return MysticCryptApplicationFrame.getInstance().getFrameMode() == expected;
			}
		}, 10000);
		UiTestSpeed.step();
	}

	/**
	 * Opens the KeePass export dialog via the File menu, selects the given destination file through
	 * the file chooser, enters the password, confirms with OK and closes the success message - the
	 * complete export use case as a user performs it
	 */
	ApplicationSteps exportKeePassDatabase(File destinationFile, String password)
	{
		confirmTheKeePassExport(destinationFile, password);

		dismissMessageDialog(KeePassDialogTexts.exportDoneTitle(), KEY_DERIVATION_TIMEOUT_SECONDS);
		return this;
	}

	/**
	 * Exports the selected entries through the entry table's popup, "Export selected to
	 * KeePass...", with every field and without attachments, as the dialog offers it (#1118)
	 *
	 * @param frame
	 *            the main frame
	 * @param destinationFile
	 *            the KeePass file to write
	 * @param password
	 *            the password of the file
	 * @return these steps
	 */
	ApplicationSteps exportSelectedEntriesToKeePass(org.assertj.swing.fixture.FrameFixture frame,
		File destinationFile, String password)
	{
		chooseFromSelectedEntryPopup(frame, "Export selected to KeePass...");
		DialogFixture exportDialog = findDialogWithTitle("Export selected to KeePass");
		browseAndPickFile(exportDialog, "btnFile", destinationFile);
		GuiActionRunner
			.execute(() -> exportDialog.textBox("txtPassword").target().setText(password));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(exportDialog, "OK");
		dismissMessageDialog(KeePassDialogTexts.exportDoneTitle(), KEY_DERIVATION_TIMEOUT_SECONDS);
		return this;
	}

	/**
	 * Exports through the File menu as {@link #exportKeePassDatabase} does, to a file the export
	 * cannot write, and returns what the refusal said before closing it
	 *
	 * @param destinationFile
	 *            the KeePass file to write, which cannot be written
	 * @param password
	 *            the password of the file
	 * @param refusalTitle
	 *            the title of the refusal's dialog
	 * @return the message of the refusal, as the user reads it
	 */
	String exportKeePassDatabaseReadingTheRefusal(File destinationFile, String password,
		String refusalTitle)
	{
		confirmTheKeePassExport(destinationFile, password);

		return readAndDismissMessageDialog(refusalTitle);
	}

	/**
	 * Exports the selected entries as {@link #exportSelectedEntriesToKeePass} does, to a file the
	 * export cannot write, and returns what the refusal said before closing it
	 *
	 * @param frame
	 *            the main frame
	 * @param destinationFile
	 *            the KeePass file to write, which cannot be written
	 * @param password
	 *            the password of the file
	 * @param refusalTitle
	 *            the title of the refusal's dialog
	 * @return the message of the refusal, as the user reads it
	 */
	String exportSelectedEntriesToKeePassReadingTheRefusal(
		org.assertj.swing.fixture.FrameFixture frame, File destinationFile, String password,
		String refusalTitle)
	{
		chooseFromSelectedEntryPopup(frame, "Export selected to KeePass...");
		DialogFixture exportDialog = findDialogWithTitle("Export selected to KeePass");
		browseAndPickFile(exportDialog, "btnFile", destinationFile);
		GuiActionRunner
			.execute(() -> exportDialog.textBox("txtPassword").target().setText(password));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(exportDialog, "OK");
		Pause.pause(new Condition("the export dialog is closed")
		{
			@Override
			public boolean test()
			{
				return !exportDialog.target().isShowing();
			}
		}, 10000);

		return readAndDismissMessageDialog(refusalTitle);
	}

	/**
	 * Fills in the KeePass export of the File menu and presses OK
	 *
	 * @param destinationFile
	 *            the KeePass file to write
	 * @param password
	 *            the password of the file
	 */
	void confirmTheKeePassExport(File destinationFile, String password)
	{
		clickMenuItem(MenuId.EXPORT_KEEPASS.propertiesKey());

		DialogFixture exportDialog = findDialogWithTitle(KeePassDialogTexts.exportTitle());
		browseAndPickFile(exportDialog, "btnFile", destinationFile);
		GuiActionRunner
			.execute(() -> exportDialog.textBox("txtPassword").target().setText(password));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(exportDialog, "OK");
	}

	/**
	 * Waits for the question with the given title, answers it and waits until it is gone
	 *
	 * @param title
	 *            the title of the question
	 * @param button
	 *            the button to press
	 * @return the question, as the user reads it
	 */
	String answerTheQuestion(String title, String button)
	{
		DialogFixture question = findDialogWithTitle(title);
		javax.swing.JOptionPane optionPane = robot.finder().findByType(question.target(),
			javax.swing.JOptionPane.class);
		String message = GuiActionRunner.execute(() -> String.valueOf(optionPane.getMessage()));
		clickDialogButton(question, button);
		Pause.pause(new Condition("the question '" + title + "' is answered")
		{
			@Override
			public boolean test()
			{
				return !question.target().isShowing();
			}
		}, 10000);
		return message;
	}

	/** Opens the KeePass export dialog via the File menu and leaves it open */
	DialogFixture openTheKeePassExport()
	{
		clickMenuItem(MenuId.EXPORT_KEEPASS.propertiesKey());
		return findDialogWithTitle(KeePassDialogTexts.exportTitle());
	}

	/** Opens the KeePass export dialog via the File menu and cancels it - nothing is exported */
	ApplicationSteps exportKeePassCancel()
	{
		clickMenuItem(MenuId.EXPORT_KEEPASS.propertiesKey());
		cancelOptionPaneDialog(KeePassDialogTexts.exportTitle());
		return this;
	}

	/**
	 * Makes the main application frame visible and returns a fixture for it. Needed for use cases
	 * that require real mouse interaction with components inside the frame (e.g. the database
	 * tree's context menu) - pure menu-action use cases work without ever showing the frame
	 */
	org.assertj.swing.fixture.FrameFixture showMainFrame()
	{
		MysticCryptApplicationFrame applicationFrame = MysticCryptApplicationFrame.getInstance();
		GuiActionRunner.execute(() -> {
			applicationFrame.setSize(1200, 800);
			applicationFrame.setVisible(true);
			applicationFrame.toFront();
		});
		robot.waitForIdle();
		UiTestSpeed.windowManagerSettle();
		return new org.assertj.swing.fixture.FrameFixture(robot, applicationFrame);
	}

	/**
	 * Adds a child node to the tree's root through the real user flow: right-click the root row,
	 * choose "add node..." from the context menu, type the name into the "New node" dialog and
	 * confirm with OK.
	 * <p>
	 * The right-click is dispatched as a synthetic {@link java.awt.event.MouseEvent} straight to
	 * the tree (same listener path as a real click) - an OS-level robot right-click proved
	 * unreliable on this shared, live desktop display
	 */
	ApplicationSteps addNodeToTreeRoot(org.assertj.swing.fixture.FrameFixture frame, String name)
	{
		rightClickBelowTheTreeNodes(frame);
		chooseFromShowingPopup(DatabaseViewText.NODE_ADD.text());

		DialogFixture newNodeDialog = findDialogWithTitle(newNodeTitle());
		GuiActionRunner.execute(() -> newNodeDialog.textBox().target().setText(name));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(newNodeDialog, "OK");
		awaitDialogClosed(newNodeDialog, "new-node dialog");
		return this;
	}

	/** The title of the "New node" dialog in the language the application runs in */
	private static String newNodeTitle()
	{
		return Messages.getString("dialog.new.node.entry.title", "New node");
	}

	/** The title of the "Edit node" dialog in the language the application runs in */
	private static String editNodeTitle()
	{
		return Messages.getString("dialog.edit.node.entry.title", "Edit node");
	}

	/** The title of the "Name for duplicate" dialog in the language the application runs in */
	private static String duplicateNodeTitle()
	{
		return Messages.getString("dialog.duplicate.node.entry.title", "Name for duplicate");
	}

	/** The title of the "Move node" dialog in the language the application runs in */
	private static String moveNodeTitle()
	{
		return Messages.getString("dialog.move.node.title", "Move node");
	}

	/**
	 * Opens the "New node" dialog through the tree's context menu and leaves it open, for a test
	 * that looks at the dialog itself (#63)
	 */
	ApplicationSteps openNewNodeDialog(org.assertj.swing.fixture.FrameFixture frame)
	{
		rightClickBelowTheTreeNodes(frame);
		chooseFromShowingPopup(DatabaseViewText.NODE_ADD.text());
		return this;
	}

	/** Opens the "New node" dialog and closes it without confirming - no node is added */
	ApplicationSteps addNodeButCancel(org.assertj.swing.fixture.FrameFixture frame)
	{
		rightClickBelowTheTreeNodes(frame);
		chooseFromShowingPopup(DatabaseViewText.NODE_ADD.text());
		disposeDialog(newNodeTitle());
		return this;
	}

	/**
	 * Opens the "Edit node" dialog of the named node through its context menu, and leaves it open
	 */
	DialogFixture openEditNodeDialog(org.assertj.swing.fixture.FrameFixture frame, String nodeName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(DatabaseViewText.NODE_EDIT.text());
		return findDialogWithTitle(editNodeTitle());
	}

	/**
	 * Renames the tree node with the given display name through the real user flow: right-click,
	 * "Edit node...", change the name in the "Edit node" dialog, OK
	 */
	ApplicationSteps editNodeName(org.assertj.swing.fixture.FrameFixture frame, String nodeName,
		String newName)
	{
		DialogFixture editNodeDialog = openEditNodeDialog(frame, nodeName);
		GuiActionRunner.execute(() -> editNodeDialog.textBox().target().setText(newName));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(editNodeDialog, "OK");
		awaitDialogClosed(editNodeDialog, "edit-node dialog");
		return this;
	}

	/**
	 * Adds a node to the tree's root through the real user flow and gives it an icon in the "New
	 * node" dialog: the name is typed, the icon is picked from the dialog's icon field, OK (#1010)
	 *
	 * @param shippedPath
	 *            the resource path of one of the icons the dialog offers
	 */
	ApplicationSteps addNodeToTreeRootWithIcon(org.assertj.swing.fixture.FrameFixture frame,
		String name, String shippedPath)
	{
		rightClickBelowTheTreeNodes(frame);
		chooseFromShowingPopup(DatabaseViewText.NODE_ADD.text());

		DialogFixture newNodeDialog = findDialogWithTitle(newNodeTitle());
		GuiActionRunner.execute(() -> newNodeDialog.textBox().target().setText(name));
		selectNodeDialogIcon(newNodeDialog, shippedPath);
		clickDialogButton(newNodeDialog, "OK");
		awaitDialogClosed(newNodeDialog, "new-node dialog");
		return this;
	}

	/**
	 * Sets the icon field of the "Edit node" dialog of the named node and confirms with OK (#1010)
	 *
	 * @param shippedPath
	 *            the resource path of one of the icons the dialog offers, null for no icon
	 */
	ApplicationSteps editNodeIcon(org.assertj.swing.fixture.FrameFixture frame, String nodeName,
		String shippedPath)
	{
		chooseFromTreeNodePopup(frame, nodeName, DatabaseViewText.NODE_EDIT.text());

		DialogFixture editNodeDialog = findDialogWithTitle(editNodeTitle());
		selectNodeDialogIcon(editNodeDialog, shippedPath);
		clickDialogButton(editNodeDialog, "OK");
		awaitDialogClosed(editNodeDialog, "edit-node dialog");
		return this;
	}

	/** Opens the "Edit node" dialog of the named node and confirms with OK, touching nothing */
	ApplicationSteps editNodeAndConfirmUntouched(org.assertj.swing.fixture.FrameFixture frame,
		String nodeName)
	{
		chooseFromTreeNodePopup(frame, nodeName, DatabaseViewText.NODE_EDIT.text());

		DialogFixture editNodeDialog = findDialogWithTitle(editNodeTitle());
		clickDialogButton(editNodeDialog, "OK");
		awaitDialogClosed(editNodeDialog, "edit-node dialog");
		return this;
	}

	/**
	 * The icon item the icon field of the "Edit node" dialog of the named node shows, read with the
	 * dialog closed again without confirming
	 */
	Object iconFieldOfEditDialogShows(org.assertj.swing.fixture.FrameFixture frame, String nodeName)
	{
		chooseFromTreeNodePopup(frame, nodeName, DatabaseViewText.NODE_EDIT.text());
		DialogFixture editNodeDialog = findDialogWithTitle(editNodeTitle());
		Object shown = GuiActionRunner
			.execute(() -> editNodeDialog.comboBox().target().getSelectedItem());
		GuiActionRunner.execute(() -> editNodeDialog.target().dispose());
		awaitDialogClosed(editNodeDialog, "edit-node dialog");
		return shown;
	}

	private void selectNodeDialogIcon(DialogFixture nodeDialog, String shippedPath)
	{
		// item 0 of the icon field is "no icon", the shipped icons follow in the order of the offer
		int item = shippedPath == null
			? 0
			: 1 + io.github.astrapi69.mystic.crypt.panel.dbtree.EntryIcons.choices()
				.indexOf(shippedPath);
		GuiActionRunner.execute(() -> nodeDialog.comboBox().target().setSelectedIndex(item));
		robot.waitForIdle();
		UiTestSpeed.step();
	}

	/** The element of the tree node with exactly the given name */
	GenericTreeElement<List<MysticCryptEntryModelBean>> elementOfNode(String nodeName)
	{
		return nodeNamed(nodeName).getValue();
	}

	/**
	 * The icon index a KeePass export writes for the named node (0, KeePass's default, when no
	 * choice is stored): the node goes through the same converter the export uses
	 */
	Integer exportedKeePassIconIndexOfNode(String nodeName)
	{
		return GuiActionRunner.execute(() -> {
			org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase database = new org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase();
			org.linguafranca.pwdb.kdbx.jackson.KdbxGroup group = io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter
				.toJacksonGroup(database, nodeNamed(nodeName), database.getRootGroup());
			return group.getIcon() == null ? null : group.getIcon().getIndex();
		});
	}

	private BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> nodeNamed(
		String nodeName)
	{
		return GuiActionRunner.execute(() -> {
			BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = MysticCryptApplicationFrame
				.getInstance().getApplicationPanel().getSecretKeyTreeWithContentPanel()
				.getModelObject();
			return root.traverse().stream()
				.filter(candidate -> candidate.getValue() != null
					&& nodeName.equals(candidate.getValue().getName()))
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("no node named '" + nodeName + "'"));
		});
	}

	/**
	 * Moves the tree node with the given display name one position up among its siblings, through
	 * the real user flow: right-click, "Move up"
	 */
	ApplicationSteps moveNodeUp(org.assertj.swing.fixture.FrameFixture frame, String nodeName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(DatabaseViewText.NODE_MOVE_UP.text());
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/** Moves the tree node one position down among its siblings */
	ApplicationSteps moveNodeDown(org.assertj.swing.fixture.FrameFixture frame, String nodeName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(DatabaseViewText.NODE_MOVE_DOWN.text());
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Whether the context menu of the given node offers the entry with the given text, and whether
	 * it is enabled - the popup is closed again afterwards
	 */
	boolean treeContextMenuItemIsEnabled(org.assertj.swing.fixture.FrameFixture frame,
		String nodeName, String menuItemText)
	{
		rightClickTreeNodeByName(frame, nodeName);
		GenericTypeMatcher<JMenuItem> itemMatcher = new GenericTypeMatcher<JMenuItem>(
			JMenuItem.class, true)
		{
			@Override
			protected boolean isMatching(JMenuItem candidate)
			{
				return menuItemText.equals(candidate.getText());
			}
		};
		// the popup appears delayed, exactly like it does for chooseFromShowingPopup
		Pause.pause(new Condition("context menu with '" + menuItemText + "' is showing")
		{
			@Override
			public boolean test()
			{
				try
				{
					robot.finder().find(itemMatcher);
					return true;
				}
				catch (org.assertj.swing.exception.ComponentLookupException notYetShowing)
				{
					return false;
				}
			}
		}, 10000);
		JMenuItem menuItem = robot.finder().find(itemMatcher);
		boolean enabled = GuiActionRunner.execute(menuItem::isEnabled);
		// close the popup again, so the next right-click starts from a clean state
		GuiActionRunner.execute(() -> {
			java.awt.Container parent = menuItem.getParent();
			if (parent instanceof javax.swing.JPopupMenu popupMenu)
			{
				popupMenu.setVisible(false);
			}
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		return enabled;
	}

	/**
	 * Whether the context menu of the given node offers an entry with the given text at all - the
	 * popup is closed again afterwards
	 */
	boolean treeContextMenuHasItem(org.assertj.swing.fixture.FrameFixture frame, String nodeName,
		String menuItemText)
	{
		return treeNodePopupTexts(frame, nodeName).contains(menuItemText);
	}

	/** The texts of the context menu of the given node, in its order; the menu is closed again */
	List<String> treeNodePopupTexts(org.assertj.swing.fixture.FrameFixture frame, String nodeName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		return textsOfTheShowingPopup("context menu of '" + nodeName + "'");
	}

	/** The texts of the context menu below the tree nodes, in its order; it is closed again */
	List<String> treeRootPopupTexts(org.assertj.swing.fixture.FrameFixture frame)
	{
		rightClickBelowTheTreeNodes(frame);
		return textsOfTheShowingPopup("context menu below the nodes");
	}

	/** The texts of the context menu of the selected entry, in its order; it is closed again */
	List<String> selectedEntryPopupTexts(org.assertj.swing.fixture.FrameFixture frame)
	{
		rightClickSelectedTableRow(frame);
		return textsOfTheShowingPopup("context menu of the selected entry");
	}

	private List<String> textsOfTheShowingPopup(String description)
	{
		GenericTypeMatcher<javax.swing.JPopupMenu> anyPopup = new GenericTypeMatcher<javax.swing.JPopupMenu>(
			javax.swing.JPopupMenu.class, true)
		{
			@Override
			protected boolean isMatching(javax.swing.JPopupMenu candidate)
			{
				return true;
			}
		};
		// the popup itself is waited for, not one of its entries: those are what is asked about
		Pause.pause(new Condition(description + " is showing")
		{
			@Override
			public boolean test()
			{
				return !robot.finder().findAll(anyPopup).isEmpty();
			}
		}, 10000);
		List<String> texts = GuiActionRunner.execute(() -> robot.finder().findAll(anyPopup).stream()
			.flatMap(popup -> Arrays.stream(popup.getComponents()))
			.filter(JMenuItem.class::isInstance).map(item -> ((JMenuItem)item).getText()).toList());
		GuiActionRunner.execute(() -> robot.finder().findAll(anyPopup)
			.forEach(popupMenu -> popupMenu.setVisible(false)));
		robot.waitForIdle();
		UiTestSpeed.step();
		return texts;
	}

	/**
	 * Moves the tree node with the given display name under another node, through the real user
	 * flow: right-click, "Move to node...", pick the target whose path ends with the given name, OK
	 */
	ApplicationSteps moveNodeUnder(org.assertj.swing.fixture.FrameFixture frame, String nodeName,
		String targetNodeName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(DatabaseViewText.NODE_MOVE_TO.text());

		DialogFixture moveDialog = findDialogWithTitle(moveNodeTitle());
		GuiActionRunner.execute(() -> {
			javax.swing.JComboBox<?> chooser = moveDialog.comboBox("cmbMoveTarget").target();
			for (int index = 0; index < chooser.getItemCount(); index++)
			{
				Object item = chooser.getItemAt(index);
				if (String.valueOf(item).contains("displayValue=" + targetNodeName + ","))
				{
					chooser.setSelectedIndex(index);
					return;
				}
			}
			throw new IllegalStateException("no move target named '" + targetNodeName + "' among "
				+ chooser.getItemCount() + " targets");
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(moveDialog, "OK");
		awaitDialogClosed(moveDialog, "move-node dialog");
		return this;
	}

	/**
	 * Selects the tree row with the given display name and puts the keyboard focus on the tree, so
	 * that the next key press lands where the user would have put it
	 *
	 * @param name
	 *            the display name of the row
	 */
	ApplicationSteps selectTreeNodeByNameAndFocus(final String name)
	{
		GuiActionRunner.execute(() -> {
			javax.swing.JTree tree = MysticCryptApplicationFrame.getInstance().getApplicationPanel()
				.getSecretKeyTreeWithContentPanel().getTree();
			for (int row = 0; row < tree.getRowCount(); row++)
			{
				javax.swing.tree.TreePath path = tree.getPathForRow(row);
				if (path
					.getLastPathComponent()instanceof javax.swing.tree.DefaultMutableTreeNode node
					&& node.getUserObject()instanceof BaseTreeNode<?, ?> treeNode
					&& name.equals(String.valueOf(treeNode.getDisplayValue())))
				{
					tree.setSelectionPath(path);
					tree.requestFocusInWindow();
					return;
				}
			}
			throw new IllegalStateException("the tree shows no row named '" + name + "'");
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Presses the given key on the tree, the way a user does with the tree focused: the key is
	 * looked up in the tree's input map and its action run. Fails when no action is bound to the
	 * key. May be called on the event dispatch thread (then it does not wait for idle), which is
	 * what a test does when the action opens a modal dialog
	 *
	 * @param keyCode
	 *            the key to press
	 */
	ApplicationSteps pressOnTree(final int keyCode)
	{
		GuiActionRunner.execute(() -> {
			javax.swing.JTree tree = MysticCryptApplicationFrame.getInstance().getApplicationPanel()
				.getSecretKeyTreeWithContentPanel().getTree();
			Object actionKey = tree.getInputMap(javax.swing.JComponent.WHEN_FOCUSED)
				.get(javax.swing.KeyStroke.getKeyStroke(keyCode, 0));
			javax.swing.Action action = actionKey == null
				? null
				: tree.getActionMap().get(actionKey);
			if (action == null)
			{
				throw new AssertionError("the tree has no action bound to key code " + keyCode);
			}
			action.actionPerformed(null);
		});
		if (!javax.swing.SwingUtilities.isEventDispatchThread())
		{
			robot.waitForIdle();
		}
		return this;
	}

	/**
	 * Whether the vault is in front of the user, in whichever view mode the application is in. The
	 * panel that carries the tree and the entries is the same object in both: in panel mode it is
	 * the frame's main component, in desktop mode it sits in the "Key database" internal frame.
	 * {@link java.awt.Component#isShowing()} answers for both, because it is only true when every
	 * ancestor up to a showing window is visible - which is the property "on screen", rather than a
	 * mode-specific artefact like the internal frame's title (#250)
	 *
	 * @return true if the vault panel is on screen
	 */
	boolean vaultIsOnScreen()
	{
		return GuiActionRunner.execute(() -> {
			MysticCryptApplicationFrame applicationFrame = MysticCryptApplicationFrame
				.getInstance();
			return applicationFrame != null && applicationFrame.getApplicationPanel() != null
				&& applicationFrame.getApplicationPanel().isShowing();
		});
	}

	/** Expands the tree row with the given display name, so that its children show */
	ApplicationSteps expandTreeRowNamed(String name)
	{
		GuiActionRunner.execute(() -> {
			javax.swing.JTree tree = MysticCryptApplicationFrame.getInstance().getApplicationPanel()
				.getSecretKeyTreeWithContentPanel().getTree();
			for (int row = 0; row < tree.getRowCount(); row++)
			{
				if (tree.getPathForRow(row)
					.getLastPathComponent()instanceof javax.swing.tree.DefaultMutableTreeNode node
					&& String.valueOf(node.getUserObject()).contains("displayValue=" + name + ","))
				{
					tree.expandRow(row);
					return;
				}
			}
			throw new IllegalStateException("the tree shows no row named '" + name + "'");
		});
		robot.waitForIdle();
		return this;
	}

	/** Whether the tree shows a row with the given display name */
	boolean treeShowsARowNamed(String name)
	{
		return GuiActionRunner.execute(() -> {
			javax.swing.JTree tree = MysticCryptApplicationFrame.getInstance().getApplicationPanel()
				.getSecretKeyTreeWithContentPanel().getTree();
			for (int row = 0; row < tree.getRowCount(); row++)
			{
				Object last = tree.getPathForRow(row).getLastPathComponent();
				if (last instanceof javax.swing.tree.DefaultMutableTreeNode node
					&& String.valueOf(node.getUserObject()).contains("displayValue=" + name + ","))
				{
					return true;
				}
			}
			return false;
		});
	}

	/** The display names of the rows the tree shows on its top level */
	List<String> treeTopLevelNames()
	{
		return GuiActionRunner.execute(() -> {
			javax.swing.JTree tree = MysticCryptApplicationFrame.getInstance().getApplicationPanel()
				.getSecretKeyTreeWithContentPanel().getTree();
			javax.swing.tree.TreeModel model = tree.getModel();
			Object root = model.getRoot();
			List<String> names = new java.util.ArrayList<>();
			for (int index = 0; index < model.getChildCount(root); index++)
			{
				Object child = model.getChild(root, index);
				if (child instanceof javax.swing.tree.DefaultMutableTreeNode node
					&& node.getUserObject()instanceof BaseTreeNode<?, ?> treeNode)
				{
					names.add(String.valueOf(treeNode.getDisplayValue()));
				}
			}
			return names;
		});
	}

	/** The display names of the children of the tree root, in the order the tree shows them */
	List<String> treeRootChildNames()
	{
		return GuiActionRunner.execute(() -> MysticCryptApplicationFrame.getInstance()
			.getApplicationPanel().getSecretKeyTreeWithContentPanel().getModelObject().getChildren()
			.stream().map(child -> String.valueOf(child.getDisplayValue())).toList());
	}

	/** The display names of the children of the node with the given name */
	List<String> treeChildNamesOf(String nodeName)
	{
		return GuiActionRunner
			.execute(() -> MysticCryptApplicationFrame.getInstance().getApplicationPanel()
				.getSecretKeyTreeWithContentPanel().getModelObject().traverse().stream()
				.filter(node -> nodeName.equals(String.valueOf(node.getDisplayValue()))).findFirst()
				.map(node -> node.getChildren().stream()
					.map(child -> String.valueOf(child.getDisplayValue())).toList())
				.orElseThrow(() -> new IllegalStateException("no node named '" + nodeName + "'")));
	}

	/**
	 * Opens the "Edit node" dialog for the node and closes it without confirming - name unchanged
	 */
	ApplicationSteps editNodeButCancel(org.assertj.swing.fixture.FrameFixture frame,
		String nodeName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(DatabaseViewText.NODE_EDIT.text());
		disposeDialog(editNodeTitle());
		return this;
	}

	/**
	 * Adds a child under the named node through the real user flow: right-click the node, "add
	 * node...", type the name into the "New node" dialog, OK
	 */
	ApplicationSteps addChildNode(org.assertj.swing.fixture.FrameFixture frame, String parentName,
		String childName)
	{
		chooseFromTreeNodePopup(frame, parentName, DatabaseViewText.NODE_ADD.text());

		DialogFixture newNodeDialog = findDialogWithTitle(newNodeTitle());
		GuiActionRunner.execute(() -> newNodeDialog.textBox().target().setText(childName));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(newNodeDialog, "OK");
		awaitDialogClosed(newNodeDialog, "new-node dialog");
		return this;
	}

	/**
	 * Sets the "Is leaf" box of the "Edit node" dialog of the named node to the given value and
	 * confirms with OK. A message the edit answers with is the caller's to handle
	 */
	ApplicationSteps editNodeLeaf(org.assertj.swing.fixture.FrameFixture frame, String nodeName,
		boolean leaf)
	{
		chooseFromTreeNodePopup(frame, nodeName, DatabaseViewText.NODE_EDIT.text());

		DialogFixture editNodeDialog = findDialogWithTitle(editNodeTitle());
		GuiActionRunner.execute(() -> {
			javax.swing.JCheckBox leafBox = editNodeDialog.checkBox().target();
			if (leafBox.isSelected() != leaf)
			{
				leafBox.doClick();
			}
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(editNodeDialog, "OK");
		awaitDialogClosed(editNodeDialog, "edit-node dialog");
		return this;
	}

	/**
	 * Opens the "Edit node" dialog of the named node, reads whether its "Is leaf" box is ticked and
	 * closes the dialog without confirming
	 */
	boolean editDialogShowsLeafTicked(org.assertj.swing.fixture.FrameFixture frame, String nodeName)
	{
		chooseFromTreeNodePopup(frame, nodeName, DatabaseViewText.NODE_EDIT.text());
		DialogFixture editNodeDialog = findDialogWithTitle(editNodeTitle());
		boolean ticked = GuiActionRunner
			.execute(() -> editNodeDialog.checkBox().target().isSelected());
		GuiActionRunner.execute(() -> editNodeDialog.target().dispose());
		awaitDialogClosed(editNodeDialog, "edit-node dialog");
		return ticked;
	}

	/**
	 * Whether the tree node with the given name is a leaf, and whether its element is: the two must
	 * agree
	 *
	 * @return the leaf flag of the node, then the leaf flag of its element
	 */
	boolean[] leafStateOf(String nodeName)
	{
		return GuiActionRunner.execute(() -> {
			BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = MysticCryptApplicationFrame
				.getInstance().getApplicationPanel().getSecretKeyTreeWithContentPanel()
				.getModelObject();
			BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node = root
				.traverse().stream()
				.filter(candidate -> candidate.getValue() != null
					&& nodeName.equals(candidate.getValue().getName()))
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("no node named '" + nodeName + "'"));
			return new boolean[] { node.isLeaf(), node.getValue().isLeaf() };
		});
	}

	/**
	 * Duplicates the tree node with the given display name through the real user flow: right-click,
	 * "Duplicate node...", type the duplicate's name into the "Name for duplicate" dialog, OK
	 */
	ApplicationSteps duplicateNode(org.assertj.swing.fixture.FrameFixture frame, String nodeName,
		String duplicateName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(DatabaseViewText.NODE_DUPLICATE.text());

		DialogFixture duplicateDialog = findDialogWithTitle(duplicateNodeTitle());
		GuiActionRunner.execute(() -> duplicateDialog.textBox().target().setText(duplicateName));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(duplicateDialog, "OK");
		awaitDialogClosed(duplicateDialog, "duplicate-node dialog");
		return this;
	}

	/** Opens the "Name for duplicate" dialog and closes it without confirming - no duplicate */
	ApplicationSteps duplicateNodeButCancel(org.assertj.swing.fixture.FrameFixture frame,
		String nodeName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(DatabaseViewText.NODE_DUPLICATE.text());
		disposeDialog(duplicateNodeTitle());
		return this;
	}

	/**
	 * Deletes the tree node with the given display name through the real user flow: right-click,
	 * "delete", confirm the "Confirm deletion" dialog with OK
	 */
	ApplicationSteps deleteNode(org.assertj.swing.fixture.FrameFixture frame, String nodeName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(DatabaseViewText.DELETE.text());
		confirmOptionPaneDialog(DatabaseViewText.DELETE_TITLE.text());
		return this;
	}

	/**
	 * Starts deleting the tree node but cancels the "Confirm deletion" dialog - the node must
	 * survive
	 */
	ApplicationSteps deleteNodeButCancel(org.assertj.swing.fixture.FrameFixture frame,
		String nodeName)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(DatabaseViewText.DELETE.text());
		cancelOptionPaneDialog(DatabaseViewText.DELETE_TITLE.text());
		return this;
	}

	/**
	 * Adds a password entry to the currently selected tree node through the real user flow:
	 * right-click the entries table, "add...", fill title, user name and password (with repeat) in
	 * the "New Crypt Entry" dialog, OK
	 */
	ApplicationSteps addEntry(org.assertj.swing.fixture.FrameFixture frame, String title,
		String userName, String password)
	{
		return addEntry(frame, title, userName, password, null, null);
	}

	/**
	 * Adds a password entry like
	 * {@link #addEntry(org.assertj.swing.fixture.FrameFixture, String, String, String)} and also
	 * types the URL and the notes into the dialog when they are not null
	 */
	ApplicationSteps addEntry(org.assertj.swing.fixture.FrameFixture frame, String title,
		String userName, String password, String url, String notes)
	{
		return addEntry(frame, title, userName, password, url, notes, expiry -> {
		});
	}

	/**
	 * Adds a password entry like
	 * {@link #addEntry(org.assertj.swing.fixture.FrameFixture, String, String, String, String, String)}
	 * and hands the dialog's expiry to the caller before OK
	 */
	ApplicationSteps addEntry(org.assertj.swing.fixture.FrameFixture frame, String title,
		String userName, String password, String url, String notes,
		java.util.function.Consumer<ExpirySteps> expiry)
	{
		DialogFixture newEntryDialog = openTheNewEntryDialog(frame);
		GuiActionRunner.execute(() -> {
			newEntryDialog.textBox("txtEntryName").target().setText(title);
			newEntryDialog.textBox("txtUsername").target().setText(userName);
			newEntryDialog.textBox("txtPassword").target().setText(password);
			newEntryDialog.textBox("txtRepeat").target().setText(password);
			if (url != null)
			{
				newEntryDialog.textBox("txtUrl").target().setText(url);
			}
			if (notes != null)
			{
				newEntryDialog.textBox("txtNotes").target().setText(notes);
			}
		});
		expiry.accept(new ExpirySteps(robot, newEntryDialog));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(newEntryDialog, "OK");
		awaitDialogClosed(newEntryDialog, "new-crypt-entry dialog");
		return this;
	}

	/**
	 * Opens the "New Crypt Entry" dialog, types a title but closes without confirming - no entry
	 */
	ApplicationSteps addEntryButCancel(org.assertj.swing.fixture.FrameFixture frame, String title)
	{
		DialogFixture newEntryDialog = openTheNewEntryDialog(frame);
		GuiActionRunner
			.execute(() -> newEntryDialog.textBox("txtEntryName").target().setText(title));
		robot.waitForIdle();
		UiTestSpeed.step();
		disposeDialog("New Crypt Entry");
		return this;
	}

	/**
	 * Opens the "New Crypt Entry" dialog on the currently selected tree node: right-click the
	 * entries table, "add..."
	 *
	 * @param frame
	 *            the application frame
	 * @return the open dialog
	 */
	DialogFixture openTheNewEntryDialog(org.assertj.swing.fixture.FrameFixture frame)
	{
		javax.swing.JTable table = frame.table().target();
		dispatchRightClick(table, 20, 10);
		chooseFromShowingPopup(DatabaseViewText.ENTRY_ADD.text());
		return findDialogWithTitle(
			Messages.getString("dialog.new.crypt.entry.title", "New Crypt Entry"));
	}

	/** Selects the tree row (left click semantics) so entry operations target that node */
	ApplicationSteps selectTreeRow(org.assertj.swing.fixture.FrameFixture frame, int row)
	{
		javax.swing.JTree tree = frame.tree().target();
		GuiActionRunner.execute(() -> tree.setSelectionRow(row));
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/** Selects the visible tree node with the given display name so entry operations target it */
	ApplicationSteps selectTreeRowByName(org.assertj.swing.fixture.FrameFixture frame,
		String nodeName)
	{
		javax.swing.JTree tree = frame.tree().target();
		GuiActionRunner.execute(() -> {
			for (int row = 0; row < tree.getRowCount(); row++)
			{
				tree.expandRow(row);
			}
			javax.swing.tree.TreePath rowPath = findTreePathByName(tree, nodeName);
			tree.setSelectionPath(rowPath);
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	private static javax.swing.tree.TreePath findTreePathByName(javax.swing.JTree tree,
		String nodeName)
	{
		for (int row = 0; row < tree.getRowCount(); row++)
		{
			javax.swing.tree.TreePath rowPath = tree.getPathForRow(row);
			Object lastComponent = rowPath.getLastPathComponent();
			if (lastComponent instanceof javax.swing.tree.DefaultMutableTreeNode treeNode
				&& treeNode.getUserObject()instanceof BaseTreeNode<?, ?> baseTreeNode
				&& baseTreeNode.getValue()instanceof GenericTreeElement<?> treeElement
				&& nodeName.equals(treeElement.getName()))
			{
				return rowPath;
			}
		}
		throw new IllegalStateException("tree has no visible node named '" + nodeName + "'");
	}

	/**
	 * Selects the entries-table row whose title column matches the given title (the context-menu
	 * actions on entries operate on the selected rows, a right-click alone selects nothing)
	 */
	ApplicationSteps selectEntryRowByTitle(org.assertj.swing.fixture.FrameFixture frame,
		String title)
	{
		javax.swing.JTable table = frame.table().target();
		GuiActionRunner.execute(() -> {
			int row = findEntryRow(table, title);
			table.setRowSelectionInterval(row, row);
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Selects the entries-table rows whose titles are given, and only those, as a user selects
	 * several with the control key (#1118)
	 */
	ApplicationSteps selectEntryRowsByTitle(org.assertj.swing.fixture.FrameFixture frame,
		String... titles)
	{
		javax.swing.JTable table = frame.table().target();
		GuiActionRunner.execute(() -> {
			table.clearSelection();
			for (String title : titles)
			{
				int row = findEntryRow(table, title);
				table.addRowSelectionInterval(row, row);
			}
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Opens the "Edit Crypt Entry" dialog on the selected entry: right-click the selected row,
	 * "edit..."
	 *
	 * @param frame
	 *            the application frame
	 * @return the steps for the open dialog
	 */
	EditCryptEntrySteps openTheEditDialog(org.assertj.swing.fixture.FrameFixture frame)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.ENTRY_EDIT.text());
		return new EditCryptEntrySteps(this, robot, findDialogWithTitle("Edit Crypt Entry"));
	}

	/**
	 * Opens the edit dialog on the selected entry, types a new title into it and LEAVES IT OPEN -
	 * the state a user is in when they walk away mid-edit (#303)
	 *
	 * @param frame
	 *            the application frame
	 * @param newTitle
	 *            the title to type
	 * @return the still-open dialog, for the caller to confirm or cancel
	 */
	DialogFixture openTheEditDialogAndType(org.assertj.swing.fixture.FrameFixture frame,
		String newTitle)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.ENTRY_EDIT.text());

		DialogFixture editDialog = findDialogWithTitle("Edit Crypt Entry");
		GuiActionRunner
			.execute(() -> editDialog.textBox("txtEntryName").target().setText(newTitle));
		robot.waitForIdle();
		UiTestSpeed.step();
		return editDialog;
	}

	/**
	 * Edits the selected entry through the real user flow: right-click the selected row, "edit...",
	 * change the title in the "Edit Crypt Entry" dialog, OK
	 */
	ApplicationSteps editSelectedEntryTitle(org.assertj.swing.fixture.FrameFixture frame,
		String newTitle)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.ENTRY_EDIT.text());

		DialogFixture editDialog = findDialogWithTitle("Edit Crypt Entry");
		GuiActionRunner
			.execute(() -> editDialog.textBox("txtEntryName").target().setText(newTitle));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(editDialog, "OK");
		awaitDialogClosed(editDialog, "edit-crypt-entry dialog");
		return this;
	}

	/**
	 * Types the given text into the "Repeat" field of the selected entry through the real user
	 * flow: right-click, "edit...", the "Edit Crypt Entry" dialog, OK. An imported entry has no
	 * repeated password until somebody edits it; this is how it gets one
	 */
	ApplicationSteps editSelectedEntryRepeat(org.assertj.swing.fixture.FrameFixture frame,
		String repeat)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.ENTRY_EDIT.text());

		DialogFixture editDialog = findDialogWithTitle("Edit Crypt Entry");
		GuiActionRunner.execute(() -> editDialog.textBox("txtRepeat").target().setText(repeat));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(editDialog, "OK");
		awaitDialogClosed(editDialog, "edit-crypt-entry dialog");
		return this;
	}

	/**
	 * Chooses an icon for the selected entry through the real user flow: right-click, "edit...",
	 * pick the icon from the chooser's list in the "Edit Crypt Entry" dialog, OK (#1010)
	 *
	 * @param shippedPath
	 *            the resource path of one of the icons the chooser offers
	 */
	ApplicationSteps chooseIconOfSelectedEntry(org.assertj.swing.fixture.FrameFixture frame,
		String shippedPath)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.ENTRY_EDIT.text());

		DialogFixture editDialog = findDialogWithTitle("Edit Crypt Entry");
		// item 0 of the chooser is "no icon", the shipped icons follow in the order of the offer
		int item = 1 + io.github.astrapi69.mystic.crypt.panel.dbtree.EntryIcons.choices()
			.indexOf(shippedPath);
		editDialog.comboBox("cmbIcon").selectItem(item);
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(editDialog, "OK");
		awaitDialogClosed(editDialog, "edit-crypt-entry dialog");
		return this;
	}

	/** The {@code icon} path the entry with exactly the given title holds, null if it holds none */
	String iconPathOfEntryWithTitle(String title)
	{
		return GuiActionRunner.execute(() -> {
			BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = MysticCryptApplicationFrame
				.getInstance().getApplicationPanel().getSecretKeyTreeWithContentPanel()
				.getModelObject();
			return root.traverse().stream()
				.filter(
					node -> node.getValue() != null && node.getValue().getDefaultContent() != null)
				.flatMap(node -> node.getValue().getDefaultContent().stream())
				.filter(entry -> Arrays.equals(title.toCharArray(), entry.getTitle())).findFirst()
				.map(MysticCryptEntryModelBean::getIcon).orElse(null);
		});
	}

	/** The icon the entries table draws in its first column for the row with the given title */
	javax.swing.Icon tableIconOfEntryWithTitle(org.assertj.swing.fixture.FrameFixture frame,
		String title)
	{
		javax.swing.JTable table = frame.table().target();
		return GuiActionRunner
			.execute(() -> (javax.swing.Icon)table.getValueAt(findEntryRow(table, title), 0));
	}

	/**
	 * Duplicates the selected entry through the real user flow: right-click, "duplicate...", type
	 * the duplicate's title into the "New title for duplicate" dialog, OK
	 */
	ApplicationSteps duplicateSelectedEntry(org.assertj.swing.fixture.FrameFixture frame,
		String duplicateTitle)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.ENTRY_DUPLICATE.text());

		DialogFixture duplicateDialog = findDialogWithTitle("New title for duplicate");
		GuiActionRunner.execute(() -> duplicateDialog.textBox().target().setText(duplicateTitle));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(duplicateDialog, "OK");
		awaitDialogClosed(duplicateDialog, "duplicate-entry dialog");
		return this;
	}

	/**
	 * Deletes the selected entries through the real user flow: right-click, "delete", confirm the
	 * "Confirm deletion" dialog
	 */
	ApplicationSteps deleteSelectedEntry(org.assertj.swing.fixture.FrameFixture frame)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.DELETE.text());
		confirmOptionPaneDialog(DatabaseViewText.DELETE_TITLE.text());
		return this;
	}

	/**
	 * Starts deleting the selected entry but cancels the "Confirm deletion" dialog - the entry must
	 * survive
	 */
	ApplicationSteps deleteSelectedEntryButCancel(org.assertj.swing.fixture.FrameFixture frame)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.DELETE.text());
		cancelOptionPaneDialog(DatabaseViewText.DELETE_TITLE.text());
		return this;
	}

	/** Copies the selected entry's user name to the system clipboard via the context menu */
	ApplicationSteps copyUsernameOfSelectedEntry(org.assertj.swing.fixture.FrameFixture frame)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.ENTRY_COPY_USERNAME.text());
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/** Copies the selected entry's password to the system clipboard via the context menu */
	ApplicationSteps copyPasswordOfSelectedEntry(org.assertj.swing.fixture.FrameFixture frame)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(DatabaseViewText.ENTRY_COPY_PASSWORD.text());
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/** Reads the current plain-text content of the system clipboard */
	String clipboardText()
	{
		return GuiActionRunner.execute(() -> (String)java.awt.Toolkit.getDefaultToolkit()
			.getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor));
	}

	private void rightClickSelectedTableRow(org.assertj.swing.fixture.FrameFixture frame)
	{
		javax.swing.JTable table = frame.table().target();
		GuiActionRunner.execute(() -> {
			int row = table.getSelectedRow();
			if (row < 0)
			{
				throw new IllegalStateException("no table row is selected");
			}
			java.awt.Rectangle cellRect = table.getCellRect(row, 0, true);
			table.scrollRectToVisible(cellRect);
			dispatchRightClickEvents(table, cellRect.x + cellRect.width / 2,
				cellRect.y + cellRect.height / 2);
		});
		robot.waitForIdle();
	}

	@SuppressWarnings("unchecked")
	private static int findEntryRow(javax.swing.JTable table, String title)
	{
		io.github.astrapi69.swing.table.model.GenericTableModel<MysticCryptEntryModelBean> tableModel = (io.github.astrapi69.swing.table.model.GenericTableModel<MysticCryptEntryModelBean>)table
			.getModel();
		List<MysticCryptEntryModelBean> data = tableModel.getData();
		for (int index = 0; index < data.size(); index++)
		{
			if (Arrays.equals(title.toCharArray(), data.get(index).getTitle()))
			{
				return table.convertRowIndexToView(index);
			}
		}
		throw new IllegalStateException("entries table has no row with title '" + title + "'");
	}

	/** Confirms the option-pane dialog with the given title by setting OK_OPTION as its value */
	void confirmOptionPaneDialog(String title)
	{
		DialogFixture confirmDialog = findDialogWithTitle(title);
		// answer through the option pane's own API: a synthetic click on the OK button did not
		// translate into OK_OPTION here - setValue(OK_OPTION) is what the button's listener sets
		GuiActionRunner.execute(() -> {
			javax.swing.JOptionPane optionPane = (javax.swing.JOptionPane)robot.finder()
				.findByType(confirmDialog.target(), javax.swing.JOptionPane.class);
			optionPane.setValue(javax.swing.JOptionPane.OK_OPTION);
		});
		UiTestSpeed.step();
		awaitDialogClosed(confirmDialog, "'" + title + "' dialog");
	}

	/**
	 * Presses the Cancel button of the option-pane dialog with the given title. The button is found
	 * by the text Swing has for it in the running locale, "Abbrechen" in German
	 */
	private void cancelOptionPaneDialog(String title)
	{
		DialogFixture confirmDialog = findDialogWithTitle(title);
		clickDialogButton(confirmDialog, GuiActionRunner
			.execute(() -> javax.swing.UIManager.getString("OptionPane.cancelButtonText")));
		awaitDialogClosed(confirmDialog, "'" + title + "' dialog");
	}

	/** Debug helper: prints every node name in the model tree to stderr */
	void printTreeNames(String label)
	{
		GuiActionRunner.execute(() -> {
			BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = MysticCryptApplicationFrame
				.getInstance().getApplicationPanel().getSecretKeyTreeWithContentPanel()
				.getModelObject();
			root.traverse().forEach(node -> System.err.println("### " + label + " node: '"
				+ (node.getValue() != null ? node.getValue().getName() : null) + "'"));
		});
	}

	/** True if any tree node's entry list contains an entry with exactly the given title */
	boolean entryExistsWithTitle(String title)
	{
		return GuiActionRunner.execute(() -> {
			BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = MysticCryptApplicationFrame
				.getInstance().getApplicationPanel().getSecretKeyTreeWithContentPanel()
				.getModelObject();
			return root.traverse().stream().anyMatch(
				node -> node.getValue() != null && node.getValue().getDefaultContent() != null
					&& node.getValue().getDefaultContent().stream()
						.anyMatch(entry -> Arrays.equals(title.toCharArray(), entry.getTitle())));
		});
	}

	/**
	 * The titles of the rows the entries table shows, in the order of its model
	 *
	 * @param frame
	 *            the application frame
	 * @return the titles of the table's rows
	 */
	@SuppressWarnings("unchecked")
	List<String> entriesTableTitles(org.assertj.swing.fixture.FrameFixture frame)
	{
		javax.swing.JTable table = frame.table().target();
		return GuiActionRunner.execute(() -> titlesOf(
			((io.github.astrapi69.swing.table.model.GenericTableModel<MysticCryptEntryModelBean>)table
				.getModel()).getData()));
	}

	/**
	 * The titles of the entries the top group of the vault holds: the tree hides its root, and an
	 * entry added while no node is selected goes there
	 *
	 * @return the titles of the root's entries
	 */
	List<String> topGroupEntryTitles()
	{
		return GuiActionRunner.execute(() -> {
			List<MysticCryptEntryModelBean> entries = MysticCryptApplicationFrame.getInstance()
				.getApplicationPanel().getSecretKeyTreeWithContentPanel().getModelObject().getRoot()
				.getValue().getDefaultContent();
			return entries == null ? List.of() : titlesOf(entries);
		});
	}

	private static List<String> titlesOf(List<MysticCryptEntryModelBean> entries)
	{
		return entries.stream().map(entry -> new String(entry.getTitle())).toList();
	}

	/**
	 * Right-clicks the empty area below the nodes. The tree hides its root, so this is the place
	 * the application offers "add node..." for the top level
	 */
	private void rightClickBelowTheTreeNodes(org.assertj.swing.fixture.FrameFixture frame)
	{
		javax.swing.JTree tree = frame.tree().target();
		GuiActionRunner.execute(() -> {
			int belowLastRow = tree.getRowCount() == 0
				? 4
				: tree.getRowBounds(tree.getRowCount() - 1).y
					+ tree.getRowBounds(tree.getRowCount() - 1).height + 8;
			long now = System.currentTimeMillis();
			tree.dispatchEvent(
				new java.awt.event.MouseEvent(tree, java.awt.event.MouseEvent.MOUSE_CLICKED, now,
					java.awt.event.InputEvent.BUTTON3_DOWN_MASK, 8, belowLastRow, 1, true,
					java.awt.event.MouseEvent.BUTTON3));
		});
		robot.waitForIdle();
	}

	/**
	 * Finds the visible tree row whose node carries the given display name (expanding the root
	 * first) and dispatches a synthetic right-click on it - row indices are deliberately not part
	 * of the step API, since a fresh database already ships with default nodes
	 */
	private void rightClickTreeNodeByName(org.assertj.swing.fixture.FrameFixture frame,
		String nodeName)
	{
		javax.swing.JTree tree = frame.tree().target();
		GuiActionRunner.execute(() -> {
			for (int row = 0; row < tree.getRowCount(); row++)
			{
				tree.expandRow(row);
			}
			for (int row = 0; row < tree.getRowCount(); row++)
			{
				javax.swing.tree.TreePath rowPath = tree.getPathForRow(row);
				Object lastComponent = rowPath.getLastPathComponent();
				if (lastComponent instanceof javax.swing.tree.DefaultMutableTreeNode treeNode
					&& treeNode.getUserObject()instanceof BaseTreeNode<?, ?> baseTreeNode
					&& baseTreeNode.getValue()instanceof GenericTreeElement<?> treeElement
					&& nodeName.equals(treeElement.getName()))
				{
					rightClickTreePath(tree, rowPath);
					return;
				}
			}
			throw new IllegalStateException("tree has no visible node named '" + nodeName + "'");
		});
		robot.waitForIdle();
	}

	private static void rightClickTreePath(javax.swing.JTree tree,
		javax.swing.tree.TreePath rowPath)
	{
		tree.scrollPathToVisible(rowPath);
		java.awt.Rectangle rowBounds = tree.getPathBounds(rowPath);
		dispatchRightClickEvents(tree, rowBounds.x + rowBounds.width / 2,
			rowBounds.y + rowBounds.height / 2);
	}

	private void dispatchRightClick(javax.swing.JComponent component, int x, int y)
	{
		GuiActionRunner.execute(() -> dispatchRightClickEvents(component, x, y));
		robot.waitForIdle();
	}

	private static void dispatchRightClickEvents(java.awt.Component component, int x, int y)
	{
		long now = System.currentTimeMillis();
		component.dispatchEvent(
			new java.awt.event.MouseEvent(component, java.awt.event.MouseEvent.MOUSE_PRESSED, now,
				java.awt.event.InputEvent.BUTTON3_DOWN_MASK, x, y, 1, true,
				java.awt.event.MouseEvent.BUTTON3));
		component.dispatchEvent(
			new java.awt.event.MouseEvent(component, java.awt.event.MouseEvent.MOUSE_RELEASED, now,
				java.awt.event.InputEvent.BUTTON3_DOWN_MASK, x, y, 1, true,
				java.awt.event.MouseEvent.BUTTON3));
		component.dispatchEvent(
			new java.awt.event.MouseEvent(component, java.awt.event.MouseEvent.MOUSE_CLICKED, now,
				java.awt.event.InputEvent.BUTTON3_DOWN_MASK, x, y, 1, true,
				java.awt.event.MouseEvent.BUTTON3));
	}

	/**
	 * Waits for the context menu item with the given text (the click listeners defer single-click
	 * handling by the desktop's multi-click interval, so the popup appears delayed) and fires it
	 */
	void chooseFromShowingPopup(String menuItemText)
	{
		GenericTypeMatcher<JMenuItem> itemMatcher = new GenericTypeMatcher<JMenuItem>(
			JMenuItem.class, true)
		{
			@Override
			protected boolean isMatching(JMenuItem candidate)
			{
				return menuItemText.equals(candidate.getText());
			}
		};
		Pause.pause(new Condition("context menu with '" + menuItemText + "' is showing")
		{
			@Override
			public boolean test()
			{
				try
				{
					robot.finder().find(itemMatcher);
					return true;
				}
				catch (org.assertj.swing.exception.ComponentLookupException notYetShowing)
				{
					return false;
				}
			}
		}, 10000);
		JMenuItem menuItem = robot.finder().find(itemMatcher);
		UiTestSpeed.step();
		// a click closes the menu before the item's action runs (BasicMenuItemUI.doClick); the
		// action alone left the menu showing, and the next step took its item for a new menu
		// (#1097)
		SwingUtilities.invokeLater(() -> {
			javax.swing.MenuSelectionManager.defaultManager().clearSelectedPath();
			menuItem.doClick();
		});
	}

	private void awaitDialogClosed(DialogFixture dialog, String description)
	{
		Pause.pause(new Condition(description + " is closed")
		{
			@Override
			public boolean test()
			{
				return !dialog.target().isShowing();
			}
		}, 10000);
	}

	/** Closes the dialog with the given title without confirming it (disposes it) */
	private void disposeDialog(String title)
	{
		DialogFixture dialog = findDialogWithTitle(title);
		GuiActionRunner.execute(() -> dialog.target().dispose());
		awaitDialogClosed(dialog, "'" + title + "' dialog");
	}

	/** The number of nodes in the signed-in database tree (root included) */
	int treeNodeCount()
	{
		return GuiActionRunner
			.execute(() -> MysticCryptApplicationFrame.getInstance().getApplicationPanel()
				.getSecretKeyTreeWithContentPanel().getModelObject().traverse().size());
	}

	/** Saves the open database via the File menu and waits until the model is no longer dirty */
	/**
	 * Saves through the File menu and waits until the database file on disk has actually been
	 * rewritten.
	 * <p>
	 * Waiting for the dirty flag alone is not enough and used to make every save-based test race
	 * the writer: saving runs in a worker, and the flag flips before the bytes are on disk. A test
	 * that then reads the file back saw the previous content - sometimes. Measured on a test that
	 * failed and passed on identical code, with the file's size and modification time unchanged
	 * right after the wait returned.
	 * <p>
	 * A test asserting only on the model in memory never noticed, which is why this stood for so
	 * long.
	 */
	ApplicationSteps saveDatabase()
	{
		File databaseFile = applicationFileOnScreen();
		long lengthBeforeSaving = databaseFile == null ? -1L : databaseFile.length();
		long modifiedBeforeSaving = databaseFile == null ? -1L : databaseFile.lastModified();
		clickMenuItem(MenuId.SAVE_APPLICATION_FILE.propertiesKey());
		Pause.pause(new Condition("model is saved (no longer dirty)")
		{
			@Override
			public boolean test()
			{
				return !MysticCryptApplicationFrame.getInstance().getModelObject().isDirty();
			}
		}, 15000);
		if (databaseFile != null)
		{
			Pause.pause(new Condition("the database file was rewritten on disk")
			{
				@Override
				public boolean test()
				{
					return databaseFile.lastModified() != modifiedBeforeSaving
						|| databaseFile.length() != lengthBeforeSaving;
				}
			}, 15000);
		}
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Saves the open database to a new file via the File menu's "Save As": fires the menu item,
	 * picks the given target in the file chooser and waits until it has been written to disk
	 */
	ApplicationSteps saveAsDatabase(File target)
	{
		clickMenuItem(MenuId.SAVE_AS_APPLICATION_FILE.propertiesKey());
		javax.swing.JFileChooser fileChooser = org.assertj.swing.finder.JFileChooserFinder
			.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot).target();
		UiTestSpeed.step();
		SwingUtilities.invokeLater(() -> {
			fileChooser.setSelectedFile(target);
			fileChooser.approveSelection();
		});
		Pause.pause(new Condition("save-as target file '" + target.getName() + "' is written")
		{
			@Override
			public boolean test()
			{
				return target.exists() && target.length() > 0;
			}
		}, 15000);
		UiTestSpeed.step();
		return this;
	}

	/** Fires "Save As" via the File menu but cancels the file chooser - nothing is written */
	ApplicationSteps saveAsCancel()
	{
		clickMenuItem(MenuId.SAVE_AS_APPLICATION_FILE.propertiesKey());
		javax.swing.JFileChooser fileChooser = org.assertj.swing.finder.JFileChooserFinder
			.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot).target();
		UiTestSpeed.step();
		SwingUtilities.invokeLater(fileChooser::cancelSelection);
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/** Locks the workspace via the File menu and waits until the model is no longer signed in */
	ApplicationSteps lockWorkspace()
	{
		clickMenuItem(MenuId.LOCK_WORKSPACE.propertiesKey());
		Pause.pause(new Condition("workspace is locked (model no longer signed in)")
		{
			@Override
			public boolean test()
			{
				return !MysticCryptApplicationFrame.getInstance().getModelObject().isSignedIn();
			}
		}, 10000);
		// locking sets the signed-in flag before taking the database view off the desktop, so this
		// condition can be true while that is still pending - wait for the event dispatch thread to
		// finish before callers assert on what is on screen, the same way unlockWorkspace does
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * The File menu entry that locks the workspace, as the user finds it: whether it can be
	 * pressed, and what it says
	 *
	 * @return the entry
	 */
	JMenuItem lockEntry()
	{
		return robot.finder().findByName(MenuId.LOCK_WORKSPACE.propertiesKey(), JMenuItem.class,
			false);
	}

	/**
	 * Whether the lock entry can be pressed right now, read on the event thread
	 *
	 * @return true if it is enabled
	 */
	boolean lockEntryIsOffered()
	{
		JMenuItem entry = lockEntry();
		return GuiActionRunner.execute(entry::isEnabled);
	}

	/**
	 * Presses the lock entry while the workspace is locked, which brings the unlock prompt back;
	 * the caller answers it
	 */
	ApplicationSteps pressTheLockEntryAgain()
	{
		clickMenuItem(MenuId.LOCK_WORKSPACE.propertiesKey());
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Enters the given password into the "Unlock workspace" dialog, confirms and waits until the
	 * model is signed in again
	 */
	ApplicationSteps unlockWorkspace(String password)
	{
		DialogFixture unlockDialog = findDialogWithTitle("Unlock workspace");
		GuiActionRunner
			.execute(() -> unlockDialog.textBox("txtUnlockPassword").target().setText(password));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(unlockDialog, "OK");
		Pause.pause(new Condition("workspace is unlocked (model signed in)")
		{
			@Override
			public boolean test()
			{
				return MysticCryptApplicationFrame.getInstance().getModelObject().isSignedIn();
			}
		}, 10000);
		// the unlock sets the signed-in flag before switching the frame back to the application
		// panel - wait for the EDT to finish that switch before callers assert on the frame mode
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Enters a wrong password into the "Unlock workspace" dialog, confirms and closes the resulting
	 * "Unlock failed" error dialog - the workspace stays locked
	 */
	ApplicationSteps enterUnlockPasswordExpectingFailure(String wrongPassword)
	{
		DialogFixture unlockDialog = findDialogWithTitle("Unlock workspace");
		GuiActionRunner.execute(
			() -> unlockDialog.textBox("txtUnlockPassword").target().setText(wrongPassword));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(unlockDialog, "OK");
		dismissMessageDialog("Unlock failed");
		return this;
	}

	/** Cancels the "Unlock workspace" dialog - the workspace stays locked */
	ApplicationSteps cancelUnlock()
	{
		cancelOptionPaneDialog("Unlock workspace");
		return this;
	}

	/**
	 * Unlocks with the factors given (#880): types the master password when one is given, puts the
	 * key file's path into the key file field when one is given - the field is preset with the key
	 * file the database was opened with, so null leaves that path - and waits until signed in
	 *
	 * @param password
	 *            the master password, null for a database without one
	 * @param keyFile
	 *            the key file to choose, null to keep the preset one
	 * @return this, for the next step
	 */
	ApplicationSteps unlockWorkspaceWith(String password, File keyFile)
	{
		fillTheUnlockPrompt(password, keyFile);
		Pause.pause(new Condition("workspace is unlocked (model signed in)")
		{
			@Override
			public boolean test()
			{
				return MysticCryptApplicationFrame.getInstance().getModelObject().isSignedIn();
			}
		}, 10000);
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Unlocks like {@link #unlockWorkspaceWith(String, File)}, with the key file chosen through
	 * "Choose key file..." of the prompt instead of typed into its field
	 *
	 * @param password
	 *            the master password, null for a database without one
	 * @param keyFile
	 *            the key file to choose
	 * @return this, for the next step
	 */
	ApplicationSteps unlockWorkspaceWithTheKeyFileChosen(String password, File keyFile)
	{
		DialogFixture unlockDialog = findDialogWithTitle("Unlock workspace");
		browseAndPickFile(unlockDialog, "btnUnlockKeyFile", keyFile);
		Pause.pause(new Condition("the prompt shows the key file chosen")
		{
			@Override
			public boolean test()
			{
				return keyFile.getAbsolutePath().equals(unlockPromptKeyFile());
			}
		}, 10000);
		return unlockWorkspaceWith(password, null);
	}

	/**
	 * Fills the unlock prompt like {@link #unlockWorkspaceWith(String, File)}, expects it to be
	 * refused, and closes the "Unlock failed" message - the workspace stays locked and the prompt
	 * comes back
	 *
	 * @param password
	 *            the master password, null for a database without one
	 * @param keyFile
	 *            the key file to choose, null to keep the preset one
	 * @return the message the refusal gave
	 */
	String unlockExpectingRefusal(String password, File keyFile)
	{
		fillTheUnlockPrompt(password, keyFile);
		DialogFixture refusal = findDialogWithTitle("Unlock failed");
		javax.swing.JOptionPane optionPane = (javax.swing.JOptionPane)robot.finder()
			.findByType(refusal.target(), javax.swing.JOptionPane.class);
		String message = GuiActionRunner.execute(() -> String.valueOf(optionPane.getMessage()));
		dismissMessageDialog("Unlock failed");
		return message;
	}

	/**
	 * Whether the unlock prompt holds a component of the given name, such as
	 * {@code txtUnlockPassword} or {@code txtUnlockKeyFile}
	 *
	 * @param name
	 *            the component name
	 * @return true when the prompt asks for it
	 */
	boolean unlockPromptHas(String name)
	{
		DialogFixture unlockDialog = findDialogWithTitle("Unlock workspace");
		return GuiActionRunner.execute(() -> componentNamed(unlockDialog.target(), name) != null);
	}

	/**
	 * The path the unlock prompt's key file field holds
	 *
	 * @return the path, as the field shows it
	 */
	String unlockPromptKeyFile()
	{
		DialogFixture unlockDialog = findDialogWithTitle("Unlock workspace");
		return GuiActionRunner
			.execute(() -> unlockDialog.textBox("txtUnlockKeyFile").target().getText());
	}

	private void fillTheUnlockPrompt(String password, File keyFile)
	{
		DialogFixture unlockDialog = findDialogWithTitle("Unlock workspace");
		if (password != null)
		{
			GuiActionRunner.execute(
				() -> unlockDialog.textBox("txtUnlockPassword").target().setText(password));
		}
		if (keyFile != null)
		{
			GuiActionRunner.execute(() -> unlockDialog.textBox("txtUnlockKeyFile").target()
				.setText(keyFile.getAbsolutePath()));
		}
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(unlockDialog, "OK");
	}

	private static java.awt.Component componentNamed(java.awt.Container container, String name)
	{
		for (java.awt.Component component : container.getComponents())
		{
			if (name.equals(component.getName()))
			{
				return component;
			}
			if (component instanceof java.awt.Container child)
			{
				java.awt.Component found = componentNamed(child, name);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	/**
	 * Selects a tab of the settings dialog and waits until the dialog says it is selected (#962).
	 * <p>
	 * The click point is computed from the dialog's location on screen, and a window that has just
	 * been shown can still be moved by the window manager: the click then lands where the dialog
	 * was and the tab stays as it is. Measured on develop under two cores, 4 of 40 sign-in and
	 * open-Settings rounds failed with the Plugins tab still selected and the pointer outside the
	 * dialog. So the step first waits until the dialog is placed, clicks once, and a tab that is
	 * still not selected fails with the title of the one that is.
	 * <p>
	 * The click was lost once more in CI after that wait, and not again in 70 rounds here, so the
	 * failure also carries where the dialog was placed and a {@link TabClickScene} read right after
	 * the click and one read when the step gives up: the next lost click says what happened to it.
	 * The one it caught reached the dialog while no window was active, so the step makes the dialog
	 * the active window before it clicks ({@link UiTestSpeed#activate}).
	 * <p>
	 * After that no click was lost in the 65 runs of the UI tests on develop from 2026-11-26 to the
	 * start of the 8.17 release on 2026-12-01, 58 green and 7 red for other reasons, which closed
	 * #962. One was lost the same evening (run 46704671350): the pointer was on the tab, and the
	 * active window was a dialog the failure named only as {@code dialog0}. #962 is open again, and
	 * the failure now says whether the dialog was the active window before the click, what the
	 * active window is and which windows are showing ({@link TabClickScene#describe})
	 * <p>
	 * The one lost on 2026-12-11 (run 48754150222) hit the tab of a dialog that had not moved, with
	 * no window of the application active before or after the click. What took the press is then
	 * outside Java, so a tab not yet selected right after the click also gets the X server's view
	 * ({@link XServerScene}), and the failure carries it once more when the step gives up
	 *
	 * @param settings
	 *            the settings dialog
	 * @param title
	 *            the title of the tab to select
	 */
	void selectSettingsTab(final DialogFixture settings, final String title)
	{
		WindowManagement.Managed managed = WindowManagement.bringUnderTheWindowManager("Settings",
			settings.target());
		Rectangle placed = managed.placed();
		boolean activeBeforeTheClick = managed.active();
		String unmanaged = managed.repairedBecause();
		String managementBeforeTheClick = WindowManagement.diagnostics("Settings");
		JTabbedPane tabs = settings.tabbedPane("tabSettings").target();
		settings.tabbedPane("tabSettings").selectTab(title);
		TabClickScene afterTheClick = TabClickScene.read(tabs, title);
		String xServerAfterTheClick = title.equals(selectedSettingsTab(settings))
			? null
			: XServerScene.read();
		try
		{
			Pause.pause(new Condition("the settings tab '" + title + "' is selected")
			{
				@Override
				public boolean test()
				{
					return title.equals(selectedSettingsTab(settings));
				}
			}, TimeUnit.SECONDS.toMillis(DIALOG_TIMEOUT_SECONDS));
		}
		catch (org.assertj.swing.exception.WaitTimedOutError stillAnother)
		{
			throw new AssertionError("the settings tab '" + title
				+ "' was clicked and is not selected; the selected one is '"
				+ selectedSettingsTab(settings) + "' (#962). The dialog was placed at "
				+ TabClickScene.where(placed) + " before the click and "
				+ (activeBeforeTheClick ? "was" : "was not")
				+ " the active window then; right after the click: " + afterTheClick
				+ "; after waiting: " + TabClickScene.read(tabs, title)
				+ ".\nThe X server right after the click:\n"
				+ (xServerAfterTheClick == null
					? "not read, the tab was selected then"
					: xServerAfterTheClick)
				+ "\nThe X server after waiting:\n" + XServerScene.read()
				+ "\nThe window manager's state of the dialog, read before the click"
				+ (unmanaged == null ? "" : " and after the repair") + ":\n"
				+ managementBeforeTheClick + "\nRepairs in this JVM: "
				+ WindowManagement.repairReasons(), stillAnother);
		}
	}

	/** The title of the tab the settings dialog shows */
	private static String selectedSettingsTab(final DialogFixture settings)
	{
		javax.swing.JTabbedPane tabs = settings.tabbedPane("tabSettings").target();
		return GuiActionRunner.execute(
			() -> tabs.getSelectedIndex() < 0 ? "none" : tabs.getTitleAt(tabs.getSelectedIndex()));
	}

	/** Opens the settings dialog via the File menu and returns a fixture for it */
	DialogFixture openSettingsDialog()
	{
		clickMenuItem(MenuId.SETTINGS.propertiesKey());
		return findDialogWithTitle(NewSettingsFrameAction.dialogTitle());
	}

	/**
	 * Opens the certificate wizard via the certificate plugin's "Create Certificate..." menu item
	 * and returns a fixture for its dialog
	 */
	DialogFixture openCertificateWizard()
	{
		return openCertificateWizard("Create Certificate...", "Create Certificate");
	}

	/**
	 * Opens the certificate wizard via its menu item, matched by text like the other plugin tools,
	 * in whatever language the application runs
	 *
	 * @param menuItemText
	 *            the text of the menu item
	 * @param dialogTitle
	 *            the title of the wizard
	 * @return a fixture for the wizard's dialog
	 */
	DialogFixture openCertificateWizard(final String menuItemText, final String dialogTitle)
	{
		JMenuItem menuItem = robot.finder()
			.find(new GenericTypeMatcher<JMenuItem>(JMenuItem.class, false)
			{
				@Override
				protected boolean isMatching(JMenuItem candidate)
				{
					return !(candidate instanceof javax.swing.JMenu)
						&& menuItemText.equals(candidate.getText());
				}
			});
		SwingUtilities.invokeLater(menuItem::doClick);
		return findDialogWithTitle(dialogTitle);
	}

	/**
	 * Opens the conversion wizard via the conversion plugin's "Convert Key/Certificate..." menu
	 * item (matched by text, like the other plugin tools) and returns a fixture for its dialog
	 */
	DialogFixture openConversionWizard()
	{
		return openConversionWizard("Convert Key/Certificate...",
			"Convert Key or Certificate File");
	}

	/** Like {@link #openConversionWizard()}, for a run in another language */
	DialogFixture openConversionWizard(final String item, final String title)
	{
		JMenuItem menuItem = robot.finder()
			.find(new GenericTypeMatcher<JMenuItem>(JMenuItem.class, false)
			{
				@Override
				protected boolean isMatching(JMenuItem candidate)
				{
					return !(candidate instanceof javax.swing.JMenu)
						&& item.equals(candidate.getText());
				}
			});
		SwingUtilities.invokeLater(menuItem::doClick);
		return findDialogWithTitle(title);
	}

	/**
	 * Opens the key store creation wizard via the key store plugin's "Create Key Store..." menu
	 * item (matched by text, like the other plugin tools) and returns a fixture for its dialog
	 */
	DialogFixture openKeyStoreWizard()
	{
		return openKeyStoreWizard("Create Key Store...", "Create Key Store");
	}

	/** Like {@link #openKeyStoreWizard()}, for a run in another language */
	DialogFixture openKeyStoreWizard(final String item, final String title)
	{
		JMenuItem menuItem = robot.finder()
			.find(new GenericTypeMatcher<JMenuItem>(JMenuItem.class, false)
			{
				@Override
				protected boolean isMatching(JMenuItem candidate)
				{
					return !(candidate instanceof javax.swing.JMenu)
						&& item.equals(candidate.getText());
				}
			});
		SwingUtilities.invokeLater(menuItem::doClick);
		return findDialogWithTitle(title);
	}

	/** Clicks the Help menu's Donate item, which shows a popup of donation targets */
	void clickDonateMenuItem()
	{
		clickMenuItem(BaseMenuId.HELP_DONATE.propertiesKey());
	}

	/** Opens the Help menu's info/about dialog and returns a fixture for the shown dialog */
	DialogFixture openHelpInfoDialog()
	{
		clickMenuItem(BaseMenuId.HELP_INFO.propertiesKey());
		DialogFixture dialog = WindowFinder.findDialog(new GenericTypeMatcher<Dialog>(Dialog.class)
		{
			@Override
			protected boolean isMatching(Dialog candidate)
			{
				return candidate.isShowing();
			}
		}).withTimeout(10, TimeUnit.SECONDS).using(robot);
		UiTestSpeed.step();
		return dialog;
	}

	/** Opens the Search dialog via the File menu, enters the term and confirms with OK */
	ApplicationSteps searchFor(String term)
	{
		clickMenuItem(MenuId.SEARCH.propertiesKey());
		DialogFixture searchDialog = findDialogWithTitle(SearchApplicationFileAction.dialogTitle());
		GuiActionRunner.execute(() -> searchDialog.textBox("txtSearch").target().setText(term));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(searchDialog, "OK");
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Opens the Search dialog, enters a term that matches nothing and closes the resulting "No
	 * match" info dialog
	 */
	ApplicationSteps searchExpectingNoMatch(String term)
	{
		clickMenuItem(MenuId.SEARCH.propertiesKey());
		DialogFixture searchDialog = findDialogWithTitle(SearchApplicationFileAction.dialogTitle());
		GuiActionRunner.execute(() -> searchDialog.textBox("txtSearch").target().setText(term));
		robot.waitForIdle();
		UiTestSpeed.step();
		clickDialogButton(searchDialog, "OK");
		dismissMessageDialog("No match");
		return this;
	}

	/**
	 * The display name of the currently selected tree node, or {@code null} if nothing is selected
	 */
	String selectedTreeNodeName()
	{
		return GuiActionRunner.execute(() -> {
			javax.swing.JTree tree = MysticCryptApplicationFrame.getInstance().getApplicationPanel()
				.getSecretKeyTreeWithContentPanel().getTree();
			javax.swing.tree.TreePath path = tree.getSelectionPath();
			if (path == null)
			{
				return null;
			}
			Object lastComponent = path.getLastPathComponent();
			if (lastComponent instanceof javax.swing.tree.DefaultMutableTreeNode treeNode
				&& treeNode.getUserObject()instanceof BaseTreeNode<?, ?> baseTreeNode
				&& baseTreeNode.getValue()instanceof GenericTreeElement<?> treeElement)
			{
				return treeElement.getName();
			}
			return null;
		});
	}

	/** The file the signed-in application believes it has open, as its model holds it */
	File applicationFileOnScreen()
	{
		return GuiActionRunner.execute(() -> FileInfo.toFile(MysticCryptApplicationFrame
			.getInstance().getModelObject().getMasterPwFileModelBean().getApplicationFileInfo()));
	}

	/** True if the signed-in database tree contains a node whose name starts with the prefix */
	boolean treeContainsNodeStartingWith(String namePrefix)
	{
		return GuiActionRunner.execute(() -> {
			BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = MysticCryptApplicationFrame
				.getInstance().getApplicationPanel().getSecretKeyTreeWithContentPanel()
				.getModelObject();
			return root.traverse().stream()
				.anyMatch(node -> node.getValue() != null && node.getValue().getName() != null
					&& node.getValue().getName().startsWith(namePrefix));
		});
	}

	/** How many nodes of the tree carry exactly the given name */
	long treeNodesNamed(String name)
	{
		return GuiActionRunner.execute(() -> {
			BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = MysticCryptApplicationFrame
				.getInstance().getApplicationPanel().getSecretKeyTreeWithContentPanel()
				.getModelObject();
			return root.traverse().stream()
				.filter(node -> node.getValue() != null && name.equals(node.getValue().getName()))
				.count();
		});
	}

	/**
	 * Fires the menu item with the given stable name and waits for the internal frame with the
	 * given title to appear on the desktop pane
	 */
	ApplicationSteps openInternalFrameViaMenu(String menuItemName, String internalFrameTitle)
	{
		clickMenuItem(menuItemName);
		Pause.pause(new Condition("internal frame '" + internalFrameTitle + "' is open")
		{
			@Override
			public boolean test()
			{
				return findInternalFrameByTitle(internalFrameTitle) != null;
			}
		}, 10000);
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Fires the File menu's "Open private key" and picks the given file in its file chooser,
	 * without waiting for what comes of it
	 */
	ApplicationSteps pickThePrivateKeyToOpen(File privateKeyFile)
	{
		clickMenuItem(MenuId.OPEN_PRIVATE_KEY.propertiesKey());
		javax.swing.JFileChooser fileChooser = org.assertj.swing.finder.JFileChooserFinder
			.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot).target();
		UiTestSpeed.step();
		SwingUtilities.invokeLater(() -> {
			fileChooser.setSelectedFile(privateKeyFile);
			fileChooser.approveSelection();
		});
		return this;
	}

	/**
	 * Opens a private key through the File menu's "Open private key": the menu action directly
	 * shows a file chooser; picking the given PEM file opens the "Private key view" internal frame
	 */
	ApplicationSteps openPrivateKeyViaMenu(File privateKeyPemFile)
	{
		pickThePrivateKeyToOpen(privateKeyPemFile);
		Pause.pause(new Condition("internal frame 'Private key view' is open")
		{
			@Override
			public boolean test()
			{
				return findInternalFrameByTitle("Private key view") != null;
			}
		}, 15000);
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Fires the Plugins-menu item with the given text (plugin menu items have no stable name, so
	 * they are matched by text) and waits for the internal frame with the given title to appear -
	 * the entry point for a plugin's end-to-end test
	 */
	ApplicationSteps openPluginTool(String menuItemText, String internalFrameTitle)
	{
		firePluginMenuItem(menuItemText);
		Pause.pause(new Condition("plugin internal frame '" + internalFrameTitle + "' is open")
		{
			@Override
			public boolean test()
			{
				return findInternalFrameByTitle(internalFrameTitle) != null;
			}
		}, 10000);
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Opens a plugin tool from the Plugins menu like {@link #openPluginTool(String, String)} and
	 * gives the window it opened, never one an earlier test left on the desktop pane
	 *
	 * @param menuItemText
	 *            the text of the menu item
	 * @param internalFrameTitle
	 *            the title of the window
	 * @return the window that opened
	 */
	javax.swing.JInternalFrame openNewPluginTool(String menuItemText, String internalFrameTitle)
	{
		return newInternalFrame(internalFrameTitle, () -> firePluginMenuItem(menuItemText));
	}

	/**
	 * Fires the Plugins-menu item with the given text; plugin menu items have no stable name, so
	 * they are matched by text
	 *
	 * @param menuItemText
	 *            the item's text
	 */
	private void firePluginMenuItem(String menuItemText)
	{
		JMenuItem menuItem = robot.finder()
			.find(new GenericTypeMatcher<JMenuItem>(JMenuItem.class, false)
			{
				@Override
				protected boolean isMatching(JMenuItem candidate)
				{
					// exclude JMenu: a single-item plugin's submenu header can share the item's
					// text (e.g. "Console"), and only the leaf item opens the tool
					return !(candidate instanceof javax.swing.JMenu)
						&& menuItemText.equals(candidate.getText());
				}
			});
		SwingUtilities.invokeLater(menuItem::doClick);
	}

	/**
	 * Opens a new wallet window from the Plugins menu and keeps it as this sign-in's wallet window,
	 * the one {@link #openLethenonTool(String)} opens the tools from (#804 A1)
	 *
	 * @return these steps
	 */
	ApplicationSteps openLethenonWallet()
	{
		lethenonWallet = newInternalFrame(LETHENON_WALLET,
			() -> firePluginMenuItem(LETHENON_WALLET));
		UiTestSpeed.step();
		return this;
	}

	/**
	 * The wallet window this sign-in opened, opened first when it has none yet; never a wallet
	 * window an earlier test left on the desktop pane (#804 A1)
	 *
	 * @return the wallet window
	 */
	javax.swing.JInternalFrame lethenonWallet()
	{
		if (lethenonWallet == null)
		{
			openLethenonWallet();
		}
		return lethenonWallet;
	}

	/**
	 * Opens a lethenon tool the way a user does since A1 of #804: from the wallet window, whose
	 * "More ..." lists every tool the overview has no button of its own for. This sign-in's wallet
	 * window is opened first when it has none yet; then its showing "More ..." is pressed, the
	 * entry with the tool's title is chosen, and the tool's new window is waited for.
	 *
	 * @param toolTitle
	 *            the entry's text, which is also the title of the tool's window
	 * @return these steps
	 */
	ApplicationSteps openLethenonTool(String toolTitle)
	{
		javax.swing.JInternalFrame wallet = lethenonWallet();
		GenericTypeMatcher<javax.swing.JButton> more = new GenericTypeMatcher<javax.swing.JButton>(
			javax.swing.JButton.class, true)
		{
			@Override
			protected boolean isMatching(javax.swing.JButton candidate)
			{
				return "More ...".equals(candidate.getText());
			}
		};
		Pause.pause(new Condition("the wallet window shows \"More ...\"")
		{
			@Override
			public boolean test()
			{
				return !robot.finder().findAll(wallet, more).isEmpty();
			}
		}, 10000);
		javax.swing.JButton moreButton = robot.finder().find(wallet, more);
		newInternalFrame(toolTitle, () -> {
			SwingUtilities.invokeLater(moreButton::doClick);
			chooseFromShowingPopup(toolTitle);
		});
		UiTestSpeed.step();
		return this;
	}

	/**
	 * Runs the given opener and waits for a window with the given title that was not on the desktop
	 * pane before, which a window an earlier test left there cannot be (#804 A1); a window that
	 * never appears fails naming it (#575)
	 *
	 * @param title
	 *            the window's title
	 * @param opener
	 *            opens the window
	 * @return the new window
	 */
	private javax.swing.JInternalFrame newInternalFrame(String title, Runnable opener)
	{
		List<javax.swing.JInternalFrame> earlier = internalFrames(title);
		opener.run();
		try
		{
			Pause.pause(new Condition("a new internal frame '" + title + "' is on the desktop")
			{
				@Override
				public boolean test()
				{
					return firstNotIn(title, earlier) != null;
				}
			}, 10000);
		}
		catch (org.assertj.swing.exception.WaitTimedOutError neverAppeared)
		{
			throw new AssertionError("a new internal frame '" + title + "' never appeared (#575)",
				neverAppeared);
		}
		return firstNotIn(title, earlier);
	}

	/**
	 * The first window with the given title that is not one of the given ones, or null
	 */
	private static javax.swing.JInternalFrame firstNotIn(String title,
		List<javax.swing.JInternalFrame> earlier)
	{
		return internalFrames(title).stream().filter(candidate -> !earlier.contains(candidate))
			.findFirst().orElse(null);
	}

	/**
	 * Closes the internal frame with the given title (so equally titled frames stay unambiguous)
	 */
	ApplicationSteps closeInternalFrame(String internalFrameTitle)
	{
		GuiActionRunner.execute(() -> {
			javax.swing.JInternalFrame internalFrame = findInternalFrameByTitle(internalFrameTitle);
			if (internalFrame != null)
			{
				internalFrame.dispose();
			}
		});
		robot.waitForIdle();
		UiTestSpeed.step();
		return this;
	}

	/** True if an internal frame with the given title is currently open on the desktop pane */
	boolean isInternalFrameShowing(String title)
	{
		return GuiActionRunner.execute(() -> findInternalFrameByTitle(title) != null);
	}

	/**
	 * The internal frame with the given title, for a test that needs to inspect it directly (its
	 * bounds, for instance) rather than just knowing it is there
	 */
	javax.swing.JInternalFrame internalFrame(String title)
	{
		return GuiActionRunner.execute(() -> findInternalFrameByTitle(title));
	}

	/**
	 * The internal frame with the given title, waited for; a window that never appears fails NAMING
	 * the window. The #575 failure was a nameless NullPointerException out of the finder: a missing
	 * frame was handed on as a null search root, and the trace out of the pause executor did not
	 * say which window was missing.
	 *
	 * @param title
	 *            the internal frame's title
	 * @return the internal frame, once it is on the desktop
	 */
	javax.swing.JInternalFrame requireInternalFrame(String title)
	{
		return requireInternalFrame(title, 10000);
	}

	/**
	 * The internal frame with the given title, waited for up to the given time (#575)
	 *
	 * @param title
	 *            the internal frame's title
	 * @param timeoutMillis
	 *            how long the window has to appear
	 * @return the internal frame, once it is on the desktop
	 */
	javax.swing.JInternalFrame requireInternalFrame(String title, long timeoutMillis)
	{
		try
		{
			Pause.pause(new Condition("the internal frame '" + title + "' is on the desktop")
			{
				@Override
				public boolean test()
				{
					return internalFrame(title) != null;
				}
			}, timeoutMillis);
		}
		catch (org.assertj.swing.exception.WaitTimedOutError neverAppeared)
		{
			throw new AssertionError("the internal frame '" + title + "' never appeared (#575)",
				neverAppeared);
		}
		return internalFrame(title);
	}

	/**
	 * Finds the internal frame with the given title, safely from any thread (#364).
	 * <p>
	 * {@link javax.swing.JDesktopPane#getAllFrames()} walks Swing's own component array with no
	 * synchronization against the EDT mutating it while that happens - calling it off the EDT is
	 * exactly what its own contract warns against. Three callers here are {@code Pause.pause(new
	 * Condition() {...})} bodies, and AssertJ-Swing polls a
	 * {@link org.assertj.swing.timing.Condition} on a background executor, not the EDT - measured
	 * from a real failure: {@code ArrayIndexOutOfBoundsException: No such child: 1} inside
	 * {@code getAllFrames()}, called from {@code ThreadPoolExecutor$Worker.run}. Wrapping it here,
	 * once, covers every caller; {@link GuiActionRunner#execute} runs synchronously when already on
	 * the EDT, so the two callers that already wrap this externally are unaffected by the nesting.
	 */
	private static javax.swing.JInternalFrame findInternalFrameByTitle(String title)
	{
		return internalFrames(title).stream().findFirst().orElse(null);
	}

	/**
	 * Every visible internal frame with the given title, in the desktop pane's order, read on the
	 * EDT (#364, see {@link #findInternalFrameByTitle(String)})
	 *
	 * @param title
	 *            the internal frames' title
	 * @return the internal frames, empty when there are none
	 */
	private static List<javax.swing.JInternalFrame> internalFrames(String title)
	{
		return GuiActionRunner.execute(() -> {
			MysticCryptApplicationFrame applicationFrame = MysticCryptApplicationFrame
				.getInstance();
			if (applicationFrame == null || applicationFrame.getDesktopPanePanel() == null)
			{
				return List.<javax.swing.JInternalFrame> of();
			}
			return Arrays
				.stream(applicationFrame.getDesktopPanePanel().getDesktopPane().getAllFrames())
				.filter(internalFrame -> title.equals(internalFrame.getTitle())
					&& internalFrame.isVisible())
				.toList();
		});
	}

	/**
	 * Right-clicks the named tree node and chooses the given popup item, and nothing more: whatever
	 * the item opens is the caller's to handle
	 */
	ApplicationSteps chooseFromTreeNodePopup(org.assertj.swing.fixture.FrameFixture frame,
		String nodeName, String menuItemText)
	{
		rightClickTreeNodeByName(frame, nodeName);
		chooseFromShowingPopup(menuItemText);
		return this;
	}

	/**
	 * Right-clicks below the tree nodes and chooses the given item of the root popup, nothing more
	 */
	ApplicationSteps chooseFromTreeRootPopup(org.assertj.swing.fixture.FrameFixture frame,
		String menuItemText)
	{
		rightClickBelowTheTreeNodes(frame);
		chooseFromShowingPopup(menuItemText);
		return this;
	}

	/** Right-clicks the selected entry row and chooses the given popup item, nothing more */
	ApplicationSteps chooseFromSelectedEntryPopup(org.assertj.swing.fixture.FrameFixture frame,
		String menuItemText)
	{
		rightClickSelectedTableRow(frame);
		chooseFromShowingPopup(menuItemText);
		return this;
	}

	/** Fires the menu item with the given stable name, nothing more */
	ApplicationSteps fireMenuItem(String menuItemName)
	{
		clickMenuItem(menuItemName);
		return this;
	}

	/** Finds a menu item by its stable name and fires it (the menu bar is never shown in tests) */
	private void clickMenuItem(String menuItemName)
	{
		JMenuItem menuItem = robot.finder().findByName(menuItemName, JMenuItem.class, false);
		SwingUtilities.invokeLater(menuItem::doClick);
	}

	/** Clicks the named Browse button in the dialog and picks the given file in the chooser */
	private void browseAndPickFile(DialogFixture dialog, String browseButtonName, File file)
	{
		SwingUtilities.invokeLater(() -> dialog.button(browseButtonName).target().doClick());
		javax.swing.JFileChooser fileChooser = org.assertj.swing.finder.JFileChooserFinder
			.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot).target();
		UiTestSpeed.step();
		SwingUtilities.invokeLater(() -> {
			fileChooser.setSelectedFile(file);
			fileChooser.approveSelection();
		});
		robot.waitForIdle();
	}

	private void clickDialogButton(DialogFixture dialog, String buttonText)
	{
		SwingUtilities.invokeLater(
			() -> dialog.button(JButtonMatcher.withText(buttonText)).target().doClick());
		UiTestSpeed.step();
	}

	/** Waits for the modal message dialog with the given title and closes it via its OK button */
	void dismissMessageDialog(String title)
	{
		dismissMessageDialog(title, DIALOG_TIMEOUT_SECONDS);
	}

	/**
	 * Waits as long as given for the modal message dialog with the given title and closes it via
	 * its OK button - for a dialog that only appears once an operation with its own duration is
	 * done
	 */
	void dismissMessageDialog(String title, int timeoutSeconds)
	{
		DialogFixture messageDialog = findDialogWithTitle(title, timeoutSeconds);
		clickDialogButton(messageDialog, "OK");
		Pause.pause(new Condition("message dialog '" + title + "' is closed")
		{
			@Override
			public boolean test()
			{
				return !messageDialog.target().isShowing();
			}
		}, 10000);
	}

	/**
	 * Waits for the modal message dialog with the given title, returns the message it shows and
	 * closes it
	 *
	 * @param title
	 *            the title of the dialog
	 * @return the message of its option pane, as the user reads it
	 */
	String readAndDismissMessageDialog(String title)
	{
		DialogFixture messageDialog = findDialogWithTitle(title);
		javax.swing.JOptionPane optionPane = (javax.swing.JOptionPane)robot.finder()
			.findByType(messageDialog.target(), javax.swing.JOptionPane.class);
		String message = GuiActionRunner.execute(() -> String.valueOf(optionPane.getMessage()));
		dismissMessageDialog(title);
		return message;
	}

	DialogFixture findDialogWithTitle(String title)
	{
		return findDialogWithTitle(title, DIALOG_TIMEOUT_SECONDS);
	}

	DialogFixture findDialogWithTitle(String title, int timeoutSeconds)
	{
		DialogFixture dialog = WindowFinder.findDialog(new GenericTypeMatcher<Dialog>(Dialog.class)
		{
			@Override
			protected boolean isMatching(Dialog candidate)
			{
				return title.equals(candidate.getTitle()) && candidate.isShowing();
			}
		}).withTimeout(timeoutSeconds, TimeUnit.SECONDS).using(robot);
		UiTestSpeed.step();
		return dialog;
	}
}
