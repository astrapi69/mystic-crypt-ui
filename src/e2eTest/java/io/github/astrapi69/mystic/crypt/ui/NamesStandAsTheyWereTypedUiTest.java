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
import static org.junit.jupiter.api.Assertions.assertNull;

import java.awt.Component;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.plaf.basic.BasicHTML;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.fixture.JFileChooserFixture;
import org.assertj.swing.fixture.JListFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The names of nodes and entries stand on the screen as they were typed, also when they hold
 * characters that mean something in markup. A component that took its text as markup keeps the view
 * of it at the property {@link BasicHTML#propertyKey}
 */
class NamesStandAsTheyWereTypedUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String NODE_NAME = "<html><b>node</b> & more";

	private static final String ENTRY_TITLE = "<html><i>entry</i> & more";

	/** A file name holds no slash, so nothing in it is closed */
	private static final String FILE_NAME = "<html><b>file & more";

	@Test
	@DisplayName("the tree and the table show a name as it was typed")
	void aNameStandsAsItWasTyped() throws Exception
	{
		File databaseFile = new File(tempHome, "names.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();

		application.addNodeToTreeRoot(frame, NODE_NAME);
		application.selectTreeRow(frame, 0);
		application.addEntry(frame, ENTRY_TITLE, "the-user", TestPasswords.throwaway());

		assertAsTyped(NODE_NAME, GuiActionRunner.execute(() -> rowsOfTheTree().toList()));
		assertAsTyped(ENTRY_TITLE,
			GuiActionRunner.execute(() -> cellsOf(frame.table().target()).toList()));
	}

	@Test
	@DisplayName("a file dialog shows a file under its name, and the file clicked is the file chosen")
	void aFileDialogShowsAFileUnderItsName() throws Exception
	{
		File keyFile = Files.writeString(tempHome.toPath().resolve(FILE_NAME), "a key file")
			.toFile();
		File databaseFile = new File(tempHome, "names.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
		DialogFixture export = application.openTheKeePassExport();
		export.checkBox("cbxKeyFile").check();
		export.button("btnKeyFile").click();

		JFileChooserFixture chooser = JFileChooserFinder.findFileChooser().using(robot);
		JListFixture files = new JListFixture(robot,
			robot.finder().findByType(chooser.target(), JList.class, true));
		Pause.pause(new Condition("the file is listed")
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner.execute(() -> rowOf(keyFile, files.target())) >= 0;
			}
		});
		int row = GuiActionRunner.execute(() -> rowOf(keyFile, files.target()));

		assertEquals(" " + FILE_NAME, GuiActionRunner.execute(() -> textOf(files.target(), row)));

		files.clickItem(row);
		chooser.approve();

		export.textBox("txtKeyFile").requireText(Pattern.compile(Pattern.quote(keyFile.getPath())));
		export.close();
	}

	private static int rowOf(final File file, final JList<?> files)
	{
		return IntStream.range(0, files.getModel().getSize())
			.filter(index -> file.equals(files.getModel().getElementAt(index))).findFirst()
			.orElse(-1);
	}

	@SuppressWarnings("unchecked")
	private static String textOf(final JList<?> files, final int row)
	{
		JList<Object> list = (JList<Object>)files;
		return ((JLabel)list.getCellRenderer().getListCellRendererComponent(list,
			list.getModel().getElementAt(row), row, false, false)).getText();
	}

	private static Stream<Component> rowsOfTheTree()
	{
		JTree tree = MysticCryptApplicationFrame.getInstance().getApplicationPanel()
			.getSecretKeyTreeWithContentPanel().getTree();
		return IntStream.range(0, tree.getRowCount())
			.mapToObj(row -> tree.getCellRenderer().getTreeCellRendererComponent(tree,
				tree.getPathForRow(row).getLastPathComponent(), false, false, true, row, false));
	}

	private static Stream<Component> cellsOf(final JTable table)
	{
		return IntStream.range(0, table.getRowCount())
			.mapToObj(row -> IntStream.range(0, table.getColumnCount())
				.mapToObj(column -> asALabelOfItsOwn(
					table.prepareRenderer(table.getCellRenderer(row, column), row, column))))
			.flatMap(cells -> cells).filter(Objects::nonNull);
	}

	/** A table draws every cell with one component, so what it says is kept cell by cell */
	private static Component asALabelOfItsOwn(final Component drawn)
	{
		if (!(drawn instanceof JLabel cell))
		{
			return null;
		}
		JLabel kept = new JLabel();
		kept.putClientProperty("html.disable", Boolean.TRUE);
		kept.setText(cell.getText());
		kept.putClientProperty(BasicHTML.propertyKey,
			cell.getClientProperty(BasicHTML.propertyKey));
		return kept;
	}

	private static void assertAsTyped(final String name, final List<Component> shown)
	{
		List<Component> withTheName = shown.stream()
			.filter(component -> name.equals(((JLabel)component).getText())).toList();
		assertEquals(1, withTheName.size(), "shown once: " + name);
		assertNull(((JComponent)withTheName.getFirst()).getClientProperty(BasicHTML.propertyKey),
			"taken as markup: " + name);
	}
}
