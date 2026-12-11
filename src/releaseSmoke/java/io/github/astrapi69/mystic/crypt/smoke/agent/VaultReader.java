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

import java.awt.event.MouseEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import javax.swing.tree.TreePath;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;

/**
 * Reads the open database of the installed application the way a person looks at it (#1004): every
 * folder of the tree, every entry of every folder opened in the edit dialog, its five text fields,
 * its custom fields and its attachments, each as a line made by {@link RoundTripData}. The test
 * compares those lines with what was typed.
 * <p>
 * It also looks at an attachment the way TC-0015 asks: a double click shows what it holds, "Save
 * to" proposes its name and writes it out, to a file the test compares with the source.
 */
final class VaultReader
{

	private static final String CONTENT_AREA = "txtAttachmentContent";
	private static final int NAME_COLUMN = 0;
	private static final int VALUE_COLUMN = 1;

	private final Robot robot;
	private final VaultSteps vault;

	VaultReader(final Robot robot, final VaultSteps vault)
	{
		this.robot = robot;
		this.vault = vault;
	}

	/**
	 * Reads every folder and every entry of the open database
	 *
	 * @return the lines: a node line for each folder, then for each folder its entries, each with
	 *         the lines of its custom fields and its attachments, all in sorted order
	 */
	List<String> readEverything()
	{
		List<TreePath> folders = new ArrayList<>(vault.foldersBelowTheRoot());
		folders.sort(Comparator.comparing(VaultSteps::textOf));
		List<String> lines = new ArrayList<>();
		folders.forEach(folder -> lines.add(RoundTripData.nodeLine(VaultSteps.textOf(folder))));
		for (TreePath folder : folders)
		{
			vault.selectFolder(folder);
			List<String> titles = new ArrayList<>(vault.entryTitles());
			titles.sort(Comparator.naturalOrder());
			for (String title : titles)
			{
				lines.addAll(readEntry(VaultSteps.textOf(folder), title));
			}
		}
		return lines;
	}

	private List<String> readEntry(final String path, final String title)
	{
		DialogFixture edit = vault.openForEditing(title);
		List<String> lines = new ArrayList<>();
		lines.add(
			RoundTripData.entryLine(path, textOf(edit, "txtEntryName"), textOf(edit, "txtUsername"),
				textOf(edit, "txtPassword"), textOf(edit, "txtUrl"), textOf(edit, "txtNotes")));
		SwingSteps.showTab(robot, edit.target(), "Properties");
		JTable properties = vault.showingTable(edit);
		Map<String, String> fields = GuiActionRunner.execute(() -> {
			Map<String, String> found = new TreeMap<>();
			for (int row = 0; row < properties.getRowCount(); row++)
			{
				found.put(String.valueOf(properties.getValueAt(row, NAME_COLUMN)),
					String.valueOf(properties.getValueAt(row, VALUE_COLUMN)));
			}
			return found;
		});
		fields.forEach(
			(key, value) -> lines.add(RoundTripData.propertyLine(path, title, key, value)));
		List<String> names = new ArrayList<>(vault.attachmentNames(edit));
		names.sort(Comparator.naturalOrder());
		names.forEach(name -> lines.add(RoundTripData.attachmentLine(path, title, name)));
		cancel(edit);
		return lines;
	}

	/**
	 * Looks at the attachments of an entry and writes them out: for each, a double click shows it,
	 * and "Save to" proposes a name and writes the file into a directory
	 *
	 * @param folder
	 *            the folder the entry hangs in
	 * @param title
	 *            the entry's title
	 * @param names
	 *            the attachments' names
	 * @param writtenDirectory
	 *            where "Save to" writes them
	 * @return the lines: what the double click showed and the name "Save to" proposed
	 */
	List<String> lookAtAndWriteOut(final String folder, final String title,
		final List<String> names, final Path writtenDirectory)
	{
		vault.selectFolder(folder);
		DialogFixture edit = vault.openForEditing(title);
		SwingSteps.showTab(robot, edit.target(), "Attachments");
		JTable table = vault.showingTable(edit);
		List<String> lines = new ArrayList<>();
		for (String name : names)
		{
			select(table, name);
			doubleClick(table);
			DialogFixture shown = SwingSteps.awaitDialog(robot, name);
			JTextArea content = SwingSteps.named(robot, shown.target(), CONTENT_AREA,
				JTextArea.class);
			lines.add("shown " + RoundTripData.oneLine(name));
			if (RoundTripData.TEXT_NAME.equals(name))
			{
				lines.add("content " + RoundTripData.oneLine(name) + " "
					+ RoundTripData.oneLine(GuiActionRunner.execute(() -> content.getText())));
			}
			vault.ok(shown, "the content dialog of " + name);
			Path target = writtenDirectory.resolve(name);
			SwingSteps.clickLater(SwingSteps.buttonWithText(robot, edit.target(), "Save to"));
			String proposed = SwingSteps.approveInChooser(robot, target.toFile());
			SwingSteps.waitUntil("the attachment " + name + " is written to " + target,
				() -> Files.exists(target));
			robot.waitForIdle();
			lines.add("proposed " + RoundTripData.oneLine(name) + " "
				+ RoundTripData.oneLine(String.valueOf(proposed)));
		}
		cancel(edit);
		return lines;
	}

	private static void select(final JTable table, final String name)
	{
		GuiActionRunner.execute(() -> {
			for (int row = 0; row < table.getRowCount(); row++)
			{
				if (name.equals(String.valueOf(table.getValueAt(row, NAME_COLUMN))))
				{
					table.setRowSelectionInterval(row, row);
					return;
				}
			}
			throw new IllegalStateException("the attachments table has no row " + name);
		});
	}

	/** The table's own mouse listeners get the double click: a click on a row for the first time */
	private static void doubleClick(final JTable table)
	{
		SwingUtilities.invokeLater(() -> {
			for (var listener : table.getMouseListeners())
			{
				listener.mouseClicked(new MouseEvent(table, MouseEvent.MOUSE_CLICKED,
					System.currentTimeMillis(), 0, 5, 5, 2, false, MouseEvent.BUTTON1));
			}
		});
	}

	private String textOf(final DialogFixture dialog, final String name)
	{
		JTextComponent field = SwingSteps.named(robot, dialog.target(), name, JTextComponent.class);
		return GuiActionRunner.execute(() -> field instanceof JPasswordField password
			? new String(password.getPassword())
			: field.getText());
	}

	private void cancel(final DialogFixture edit)
	{
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, edit.target(), "Cancel"));
		SwingSteps.waitUntilClosed(edit.target(), "the dialog " + VaultSteps.EDIT_ENTRY_TITLE);
	}
}
