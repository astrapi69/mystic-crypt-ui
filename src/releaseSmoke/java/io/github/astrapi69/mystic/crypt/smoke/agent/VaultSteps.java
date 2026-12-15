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

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.exception.ComponentLookupException;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.timing.Pause;

/**
 * What a person does to the open database of the installed application, step by step (#1004): add a
 * folder to the tree, add an entry to it, open an entry for editing, give it custom fields and
 * attachments. Every step goes through the dialogs and context menus the application shows, found
 * by their titles, texts and names; the password fields are typed with {@link RealKeyboard}, every
 * other field is set through its own API.
 * <p>
 * The tree's nodes are read through reflection by method name ({@code getValue().getName()}), since
 * the agent does not use the application's classes. Right clicks are dispatched to the tree and the
 * table as mouse events, the way the end-to-end suites do them.
 */
final class VaultSteps
{

	static final String NEW_NODE_TITLE = "New node";
	static final String NEW_ENTRY_TITLE = "New Crypt Entry";
	static final String EDIT_ENTRY_TITLE = "Edit Crypt Entry";
	static final String NEW_PROPERTY_TITLE = "New Property Value";
	static final String OK = "OK";

	/** the entries table lists the title in its second column, after the icon */
	static final int TITLE_COLUMN = 1;

	/**
	 * the tree's click listener defers single-click handling by the multi-click interval before it
	 * refreshes the entries table
	 */
	private static final long TABLE_REFRESH_MILLIS = 700;

	private final Robot robot;

	VaultSteps(final Robot robot)
	{
		this.robot = robot;
	}

	/**
	 * The tree of the open database
	 *
	 * @return the one showing tree
	 */
	JTree tree()
	{
		return SwingSteps.theOneShowing(robot, JTree.class, "tree of the database");
	}

	/**
	 * The table that lists the entries of the selected folder
	 *
	 * @return the one showing table, as long as no dialog with a table is open
	 */
	JTable entriesTable()
	{
		return SwingSteps.theOneShowing(robot, JTable.class, "table of the entries");
	}

	/**
	 * Adds a folder to the root of the tree: right click below the last row, "add node...", the
	 * name in the "New node" dialog, OK
	 *
	 * @param name
	 *            the folder's name
	 */
	void addFolder(final String name)
	{
		JTree tree = tree();
		GuiActionRunner.execute(() -> {
			Rectangle last = tree.getRowCount() == 0
				? null
				: tree.getRowBounds(tree.getRowCount() - 1);
			int below = last == null ? 4 : last.y + last.height + 8;
			tree.dispatchEvent(rightClick(tree, MouseEvent.MOUSE_CLICKED, 8, below));
		});
		chooseFromPopup("add node...");
		DialogFixture dialog = SwingSteps.awaitDialog(robot, NEW_NODE_TITLE);
		SwingSteps.setText(robot.finder().findByType(dialog.target(), JTextField.class, false),
			name);
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, dialog.target(), OK));
		SwingSteps.waitUntilClosed(dialog.target(), "the dialog " + NEW_NODE_TITLE);
	}

	/**
	 * Selects a folder, the way a click does it, so that the table shows its entries
	 *
	 * @param path
	 *            the folder's path in the tree
	 */
	void selectFolder(final TreePath path)
	{
		JTree tree = tree();
		GuiActionRunner.execute(() -> {
			tree.setSelectionPath(path);
			Rectangle bounds = tree.getPathBounds(path);
			int x = bounds.x + bounds.width / 2;
			int y = bounds.y + bounds.height / 2;
			long now = System.currentTimeMillis();
			for (int kind : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED,
					MouseEvent.MOUSE_CLICKED })
			{
				tree.dispatchEvent(new MouseEvent(tree, kind, now, InputEvent.BUTTON1_DOWN_MASK, x,
					y, 1, false, MouseEvent.BUTTON1));
			}
		});
		robot.waitForIdle();
		Pause.pause(TABLE_REFRESH_MILLIS);
	}

	/**
	 * Selects the folder with the given name below the root
	 *
	 * @param name
	 *            the folder's name
	 */
	void selectFolder(final String name)
	{
		selectFolder(pathOf(name));
	}

	/**
	 * The paths of every folder below the root, with the tree expanded, in the order of the tree
	 *
	 * @return the paths
	 */
	List<TreePath> foldersBelowTheRoot()
	{
		JTree tree = tree();
		return GuiActionRunner.execute(() -> {
			for (int row = 0; row < tree.getRowCount(); row++)
			{
				tree.expandRow(row);
			}
			List<TreePath> paths = new ArrayList<>();
			for (int row = 0; row < tree.getRowCount(); row++)
			{
				TreePath path = tree.getPathForRow(row);
				if (path.getPathCount() > 1)
				{
					paths.add(path);
				}
			}
			return paths;
		});
	}

	/**
	 * The text of a folder's path: the names from the root's child down, joined with a slash
	 *
	 * @param path
	 *            the folder's path in the tree
	 * @return the text
	 */
	static String textOf(final TreePath path)
	{
		List<String> names = new ArrayList<>();
		Object[] nodes = path.getPath();
		for (int index = 1; index < nodes.length; index++)
		{
			names.add(nameOf(nodes[index]));
		}
		return String.join("/", names);
	}

	private TreePath pathOf(final String name)
	{
		return foldersBelowTheRoot().stream().filter(path -> name.equals(textOf(path))).findFirst()
			.orElseThrow(() -> new IllegalStateException("the tree has no folder " + name));
	}

	private static String nameOf(final Object node)
	{
		try
		{
			Object treeNode = ((DefaultMutableTreeNode)node).getUserObject();
			Object element = treeNode.getClass().getMethod("getValue").invoke(treeNode);
			return (String)element.getClass().getMethod("getName").invoke(element);
		}
		catch (ReflectiveOperationException | ClassCastException failed)
		{
			Throwable cause = failed instanceof InvocationTargetException invocation
				? invocation.getCause()
				: failed;
			throw new IllegalStateException("the name of a tree node could not be read", cause);
		}
	}

	/**
	 * Adds an entry to the selected folder: right click on the table, "add...", the fields of the
	 * "New Crypt Entry" dialog, OK
	 *
	 * @param title
	 *            the entry's title
	 * @param userName
	 *            its user name
	 * @param password
	 *            its password, typed with the keyboard into "Password" and "Repeat"
	 * @param url
	 *            its URL
	 * @param notes
	 *            its notes
	 */
	void addEntry(final String title, final String userName, final String password,
		final String url, final String notes)
	{
		JTable table = entriesTable();
		GuiActionRunner.execute(() -> {
			rightClickEvents(table, 20, 10);
		});
		chooseFromPopup("add...");
		DialogFixture dialog = SwingSteps.awaitDialog(robot, NEW_ENTRY_TITLE);
		field(dialog, "txtEntryName", title);
		field(dialog, "txtUsername", userName);
		field(dialog, "txtUrl", url);
		field(dialog, "txtNotes", notes);
		RealKeyboard.type(robot,
			SwingSteps.named(robot, dialog.target(), "txtPassword", JTextComponent.class),
			password);
		RealKeyboard.type(robot,
			SwingSteps.named(robot, dialog.target(), "txtRepeat", JTextComponent.class), password);
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, dialog.target(), OK));
		SwingSteps.waitUntilClosed(dialog.target(), "the dialog " + NEW_ENTRY_TITLE);
	}

	private void field(final DialogFixture dialog, final String name, final String text)
	{
		SwingSteps.setText(SwingSteps.named(robot, dialog.target(), name, JTextComponent.class),
			text);
	}

	/**
	 * The titles of the entries the table lists
	 *
	 * @return the titles, in the table's order
	 */
	List<String> entryTitles()
	{
		JTable table = entriesTable();
		return GuiActionRunner.execute(() -> {
			List<String> titles = new ArrayList<>();
			for (int row = 0; row < table.getRowCount(); row++)
			{
				titles.add(String.valueOf(table.getValueAt(row, TITLE_COLUMN)));
			}
			return titles;
		});
	}

	/**
	 * Opens an entry of the selected folder for editing: its row selected, right click on it,
	 * "edit..."
	 *
	 * @param title
	 *            the entry's title
	 * @return the open "Edit Crypt Entry" dialog
	 */
	DialogFixture openForEditing(final String title)
	{
		JTable table = entriesTable();
		GuiActionRunner.execute(() -> {
			int row = rowOf(table, title);
			table.setRowSelectionInterval(row, row);
			Rectangle cell = table.getCellRect(row, 0, true);
			table.scrollRectToVisible(cell);
			rightClickEvents(table, cell.x + cell.width / 2, cell.y + cell.height / 2);
		});
		chooseFromPopup("edit...");
		return SwingSteps.awaitDialog(robot, EDIT_ENTRY_TITLE);
	}

	/**
	 * Changes the title and the password of the entry an edit dialog shows: the title set through
	 * its field, the password and its repeat cleared and typed with the keyboard
	 *
	 * @param edit
	 *            the open edit dialog
	 * @param title
	 *            the new title
	 * @param password
	 *            the new password
	 */
	void changeTitleAndPassword(final DialogFixture edit, final String title, final String password)
	{
		field(edit, "txtEntryName", title);
		for (String name : new String[] { "txtPassword", "txtRepeat" })
		{
			JTextComponent field = SwingSteps.named(robot, edit.target(), name,
				JTextComponent.class);
			SwingSteps.setText(field, "");
			RealKeyboard.type(robot, field, password);
		}
	}

	private static int rowOf(final JTable table, final String title)
	{
		for (int row = 0; row < table.getRowCount(); row++)
		{
			if (title.equals(String.valueOf(table.getValueAt(row, TITLE_COLUMN))))
			{
				return row;
			}
		}
		throw new IllegalStateException("the table has no entry titled " + title);
	}

	/**
	 * Adds a custom field on the "Properties" tab: "Add Property", the name, the value typed with
	 * the keyboard into its password field, OK
	 *
	 * @param edit
	 *            the open edit dialog
	 * @param key
	 *            the field's name
	 * @param value
	 *            the field's value
	 */
	void addProperty(final DialogFixture edit, final String key, final String value)
	{
		SwingSteps.showTab(robot, edit.target(), "Properties");
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, edit.target(), "Add Property"));
		DialogFixture dialog = SwingSteps.awaitDialog(robot, NEW_PROPERTY_TITLE);
		SwingSteps.setText(plainField(dialog), key);
		RealKeyboard.type(robot,
			robot.finder().findByType(dialog.target(), JPasswordField.class, false), value);
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, dialog.target(), OK));
		SwingSteps.waitUntilClosed(dialog.target(), "the dialog " + NEW_PROPERTY_TITLE);
	}

	/**
	 * The one text field of a dialog that is not a password field
	 *
	 * @param dialog
	 *            the dialog
	 * @return the field
	 */
	JTextField plainField(final DialogFixture dialog)
	{
		return robot.finder().find(dialog.target(), new GenericTypeMatcher<>(JTextField.class)
		{
			@Override
			protected boolean isMatching(final JTextField candidate)
			{
				return !(candidate instanceof JPasswordField);
			}
		});
	}

	/**
	 * Attaches a file on the "Attachments" tab: "Add File", the file in the chooser
	 *
	 * @param edit
	 *            the open edit dialog
	 * @param file
	 *            the file to attach
	 */
	void addAttachment(final DialogFixture edit, final File file)
	{
		SwingSteps.showTab(robot, edit.target(), "Attachments");
		SwingSteps.clickLater(SwingSteps.buttonWithText(robot, edit.target(), "Add File"));
		SwingSteps.approveInChooser(robot, file);
		SwingSteps.waitUntil("the attachment " + file.getName() + " is in the table",
			() -> attachmentNames(edit).contains(file.getName()));
	}

	/**
	 * The names the "Attachments" tab lists
	 *
	 * @param edit
	 *            the open edit dialog
	 * @return the names, in the table's order
	 */
	List<String> attachmentNames(final DialogFixture edit)
	{
		SwingSteps.showTab(robot, edit.target(), "Attachments");
		JTable table = showingTable(edit);
		return GuiActionRunner.execute(() -> columnOf(table, 0));
	}

	/**
	 * The table of the tab that is showing in an edit dialog
	 *
	 * @param edit
	 *            the open edit dialog
	 * @return the table
	 */
	JTable showingTable(final DialogFixture edit)
	{
		return robot.finder().find(edit.target(), new GenericTypeMatcher<>(JTable.class)
		{
			@Override
			protected boolean isMatching(final JTable candidate)
			{
				return candidate.isShowing();
			}
		});
	}

	/**
	 * What a column of a table shows, row by row, as text
	 *
	 * @param table
	 *            the table
	 * @param column
	 *            the column's index
	 * @return the cells' texts
	 */
	static List<String> columnOf(final JTable table, final int column)
	{
		List<String> cells = new ArrayList<>();
		for (int row = 0; row < table.getRowCount(); row++)
		{
			cells.add(String.valueOf(table.getValueAt(row, column)));
		}
		return cells;
	}

	/**
	 * Waits for a context menu item by its text and fires it. The click closes the menu before the
	 * item's action runs, which the item's own {@code doClick} does as well
	 *
	 * @param text
	 *            the item's text
	 */
	void chooseFromPopup(final String text)
	{
		GenericTypeMatcher<JMenuItem> item = new GenericTypeMatcher<>(JMenuItem.class, true)
		{
			@Override
			protected boolean isMatching(final JMenuItem candidate)
			{
				return text.equals(candidate.getText());
			}
		};
		SwingSteps.waitUntil("the context menu with '" + text + "' is showing", () -> {
			try
			{
				robot.finder().find(item);
				return true;
			}
			catch (ComponentLookupException notYet)
			{
				return false;
			}
		});
		JMenuItem menuItem = robot.finder().find(item);
		SwingUtilities.invokeLater(() -> {
			MenuSelectionManager.defaultManager().clearSelectedPath();
			menuItem.doClick();
		});
	}

	private static MouseEvent rightClick(final Component source, final int kind, final int x,
		final int y)
	{
		return new MouseEvent(source, kind, System.currentTimeMillis(),
			InputEvent.BUTTON3_DOWN_MASK, x, y, 1, true, MouseEvent.BUTTON3);
	}

	private static void rightClickEvents(final Component source, final int x, final int y)
	{
		for (int kind : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED,
				MouseEvent.MOUSE_CLICKED })
		{
			source.dispatchEvent(rightClick(source, kind, x, y));
		}
	}

	/**
	 * Closes a dialog with its OK button and waits until it is gone
	 *
	 * @param dialog
	 *            the dialog
	 * @param description
	 *            what it is, for the message of a timeout
	 */
	void ok(final DialogFixture dialog, final String description)
	{
		JButton ok = SwingSteps.buttonWithText(robot, dialog.target(), OK);
		SwingSteps.clickLater(ok);
		SwingSteps.waitUntilClosed(dialog.target(), description);
	}
}
