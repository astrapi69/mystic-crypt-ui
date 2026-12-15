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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;

import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import javax.swing.tree.TreePath;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;

/**
 * S6 and S7 of the release smoke, the upgrade path of #998 (TC-0050, TC-0051, TC-0152 and TC-0170,
 * #1004). The PREVIOUS release writes a database with a master password: a folder with two entries
 * by hand and a KeePass file imported through File &gt; Import, which brings an entry with a
 * protected custom field. Then the candidate is installed over that installation and opens the
 * database in the same profile: it reads everything, copies the masked row of the protected field,
 * changes an entry, saves, locks and unlocks; a new process of the candidate opens it once more.
 * Each step writes what the reader found, and the test compares those lines.
 */
final class UpgradeScenario
{

	private static final String WRITE = "S6";
	private static final String OPEN = "S7";
	private static final String IMPORT_ITEM = "global.menu.file.import.keepass";
	private static final String IMPORT_TITLE = "Import from KeePass";
	private static final String IMPORT_DONE_TITLE = "Import successful";
	private static final String BEFORE_THE_COPY = "release-smoke: nothing copied yet";
	private static final long COPY_SECONDS = 30;
	private static final int NAME_COLUMN = 0;
	private static final int VALUE_COLUMN = 1;

	private final Robot robot;
	private final SmokeReport report;
	private final SmokePlan plan;

	UpgradeScenario(final Robot robot, final SmokeReport report, final SmokePlan plan)
	{
		this.robot = robot;
		this.report = report;
		this.plan = plan;
	}

	/** S6, in the previous release: build the database, import the KeePass file, read, save */
	void writeWithThePreviousRelease()
	{
		SignInSteps signIn = new SignInSteps(robot);
		signIn.createAndSignIn(signIn.await(), plan.database(), plan.masterPassword());
		VaultSteps vault = new VaultSteps(robot);
		vault.addFolder(UpgradeData.FOLDER);
		vault.selectFolder(UpgradeData.FOLDER);
		for (String title : UpgradeData.TITLES)
		{
			vault.addEntry(title, UpgradeData.userName(title), plan.entryPassword(title),
				UpgradeData.url(title), UpgradeData.notes(title));
		}
		importTheKeePassFile();
		readTheDatabase(WRITE, "");
		SaveSteps.save(robot, plan.database());
		report.seen(WRITE, "saved " + plan.database().getFileName());
	}

	/**
	 * S7, in the candidate: open what the previous release wrote, read it, copy the masked row,
	 * change an entry, save, lock, unlock, read again
	 */
	void openWhatThePreviousReleaseWrote()
	{
		SignInSteps signIn = new SignInSteps(robot);
		signIn.signIn(signIn.await(), plan.database(), plan.masterPassword());
		readTheDatabase(OPEN, "before ");
		copyTheMaskedRow();
		changeTheSecondEntry();
		SaveSteps.save(robot, plan.database());
		report.seen(OPEN, "saved " + plan.database().getFileName());
		lockAndUnlock();
		readTheDatabase(OPEN, "after the unlock ");
	}

	/** S7, in a new process of the candidate: open the database once more and read it */
	void openAgainAfterTheRestart()
	{
		SignInSteps signIn = new SignInSteps(robot);
		signIn.signIn(signIn.await(), plan.database(), plan.masterPassword());
		readTheDatabase(OPEN, "after the reopen ");
	}

	private void readTheDatabase(final String scenario, final String when)
	{
		new VaultReader(robot, new VaultSteps(robot)).readEverything()
			.forEach(line -> report.seen(scenario, when + line));
	}

	/** File &gt; Import from KeePass: the file, its password typed, OK, and the success message */
	private void importTheKeePassFile()
	{
		JMenuItem item = SwingSteps.enabledMenuItem(robot, IMPORT_ITEM);
		SwingUtilities.invokeLater(item::doClick);
		DialogFixture dialog = SwingSteps.awaitDialog(robot, IMPORT_TITLE);
		SwingSteps.clickLater(SwingSteps.named(robot, dialog.target(), "btnFile", JButton.class));
		SwingSteps.approveInChooser(robot, plan.keepassFile().toFile());
		RealKeyboard.type(robot,
			SwingSteps.named(robot, dialog.target(), "txtPassword", JTextComponent.class),
			plan.keepassPassword());
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, dialog.target(), VaultSteps.OK));
		DialogFixture done = SwingSteps.awaitDialog(robot, IMPORT_DONE_TITLE);
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, done.target(), VaultSteps.OK));
		SwingSteps.waitUntilClosed(done.target(), "the dialog " + IMPORT_DONE_TITLE);
		SwingSteps.waitUntilClosed(dialog.target(), "the dialog " + IMPORT_TITLE);
		report.seen(WRITE, "imported " + plan.keepassFile().getFileName());
	}

	/**
	 * TC-0051: the entry with the protected field in the edit dialog, its row selected, copied with
	 * Ctrl+C through the X server, and what lands on the clipboard read
	 */
	private void copyTheMaskedRow()
	{
		VaultSteps vault = new VaultSteps(robot);
		vault.selectFolder(folderOf(vault, UpgradeData.KEEPASS_TITLE));
		DialogFixture edit = vault.openForEditing(UpgradeData.KEEPASS_TITLE);
		SwingSteps.showTab(robot, edit.target(), "Properties");
		JTable table = vault.showingTable(edit);
		int row = GuiActionRunner.execute(() -> rowOf(table, UpgradeData.PROTECTED_NAME));
		report.seen(OPEN, "row " + UpgradeData.PROTECTED_NAME + " shows "
			+ GuiActionRunner.execute(() -> String.valueOf(table.getValueAt(row, VALUE_COLUMN))));
		Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
		clipboard.setContents(new StringSelection(BEFORE_THE_COPY), null);
		GuiActionRunner.execute(() -> {
			table.setRowSelectionInterval(row, row);
		});
		RealKeyboard.press(robot, table, "ctrl+c");
		SwingSteps.waitUntil("Ctrl+C put the row on the clipboard", COPY_SECONDS,
			() -> !BEFORE_THE_COPY.equals(textOf(clipboard)));
		report.seen(OPEN, "copied " + textOf(clipboard).replace("\t", "\\t").replace("\n", "\\n"));
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, edit.target(), "Cancel"));
		SwingSteps.waitUntilClosed(edit.target(), "the dialog " + VaultSteps.EDIT_ENTRY_TITLE);
	}

	private static int rowOf(final JTable table, final String name)
	{
		for (int row = 0; row < table.getRowCount(); row++)
		{
			if (name.equals(String.valueOf(table.getValueAt(row, NAME_COLUMN))))
			{
				return row;
			}
		}
		throw new IllegalStateException("the Properties table has no row " + name);
	}

	/** The text on the clipboard, or an empty text while it holds none */
	private static String textOf(final Clipboard clipboard)
	{
		try
		{
			return String.valueOf(clipboard.getData(DataFlavor.stringFlavor));
		}
		catch (UnsupportedFlavorException | IOException | IllegalStateException notReadable)
		{
			return "";
		}
	}

	/** The folder of the tree that holds the entry */
	private static TreePath folderOf(final VaultSteps vault, final String title)
	{
		for (TreePath folder : vault.foldersBelowTheRoot())
		{
			vault.selectFolder(folder);
			if (vault.entryTitles().contains(title))
			{
				return folder;
			}
		}
		throw new IllegalStateException("no folder of the tree holds the entry " + title);
	}

	private void changeTheSecondEntry()
	{
		VaultSteps vault = new VaultSteps(robot);
		vault.selectFolder(UpgradeData.FOLDER);
		DialogFixture edit = vault.openForEditing(UpgradeData.SECOND);
		vault.changeTitleAndPassword(edit, UpgradeData.SECOND_CHANGED,
			plan.entryPassword(UpgradeData.SECOND_CHANGED));
		vault.ok(edit, "the dialog " + VaultSteps.EDIT_ENTRY_TITLE);
		report.seen(OPEN, "changed " + UpgradeData.SECOND + " to " + UpgradeData.SECOND_CHANGED);
	}

	private void lockAndUnlock()
	{
		LockSteps lock = new LockSteps(robot);
		String whenOpen = lock.lockEntryText();
		DialogFixture prompt = lock.lock();
		report.seen(OPEN, "locked, lock entry " + lock.lockEntryText());
		lock.typePassword(prompt, plan.masterPassword());
		lock.pressOkToUnlock(prompt, whenOpen);
		report.seen(OPEN, "unlocked, lock entry " + lock.lockEntryText());
	}
}
