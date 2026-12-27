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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import javax.swing.JButton;
import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * Both windows of the obfuscation plugin, their menu items and what they refuse, in a German run
 * (#150)
 */
class TheObfuscationWindowsSpeakGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private ApplicationSteps application;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void signInWithThePlugin() throws Exception
	{
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		File databaseFile = new File(tempHome, "german-obfuscation.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
	}

	@Test
	@DisplayName("the simple window has German labels, buttons and columns that fit, and refuses in German")
	void theSimpleWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Einfache Verschleierung");
		JInternalFrame window = tool.target();

		assertEquals(List.of(),
			ShownTexts.missingIn(window, "Regel", "Ursprüngliches Zeichen", "Ersetzen durch",
				"Hinzufügen", "Regeln zum Verschleiern", "Bearbeiten", "Löschen", "Importieren",
				"Exportieren", "Zu verschlüsselnder Text", "Verschlüsselter Text", "Verschleiern >",
				"< Entschleiern"));

		assertRefusals(tool);
		assertRowsFit(window);
	}

	@Test
	@DisplayName("the operated window has German labels, buttons and columns that fit, and refuses in German")
	void theOperatedWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Verschleierung mit Operationen");
		JInternalFrame window = tool.target();

		assertEquals(List.of(),
			ShownTexts.missingIn(window, "Regel mit Operation", "Ursprüngliches Zeichen",
				"Ersetzen durch", "Positionen", "Operation", "Hinzufügen",
				"Regeln zum Verschleiern", "Bearbeiten", "Löschen", "Importieren", "Exportieren",
				"Verschleiern >", "< Entschleiern"));

		type(tool, "k", "l");
		GuiActionRunner.execute(() -> tool.textBox("txtIndexes").target().setText("99999999999"));
		assertTrue(whatIsSaidAfter(tool, "btnAddRule", "Keine Position in einem Text")
			.startsWith("99999999999 ist keine Position in einem Text."));
		GuiActionRunner.execute(() -> tool.textBox("txtIndexes").target().setText(""));

		assertRefusals(tool);
		assertRowsFit(window);
	}

	/** What both windows refuse: an empty table, an empty field and a character that is taken */
	private void assertRefusals(final JInternalFrameFixture tool)
	{
		GuiActionRunner.execute(() -> tool.textBox("txtToEncrypt").target().setText("Kaffeekanne"));
		assertTrue(whatIsSaidAfter(tool, "btnEncrypt", "Keine Regeln zum Verschleiern")
			.contains("Die Tabelle enthält keine Regel."));

		type(tool, "", "x");
		assertTrue(whatIsSaidAfter(tool, "btnAddRule", "Das ursprüngliche Zeichen fehlt")
			.contains("Bitte gib das ursprüngliche Zeichen ein."));
		type(tool, "a", "");
		assertTrue(whatIsSaidAfter(tool, "btnAddRule", "Das neue Zeichen fehlt")
			.contains("Bitte gib das Zeichen ein, durch das es ersetzt wird."));

		type(tool, "a", "x");
		GuiActionRunner.execute(() -> button(tool, "btnAddRule").doClick());
		type(tool, "a", "y");
		assertTrue(
			whatIsSaidAfter(tool, "btnAddRule", "Für dieses Zeichen gibt es schon eine Regel")
				.contains("Bitte wähle ein Zeichen, das noch nicht vorkommt."));
		type(tool, "b", "x");
		assertTrue(whatIsSaidAfter(tool, "btnAddRule", "Durch dieses Zeichen wird schon ersetzt")
			.contains("Bitte wähle ein Zeichen, das noch nicht vorkommt."));
	}

	/**
	 * The buttons in the rows are painted, not added, so the window's own check does not see them
	 */
	private void assertRowsFit(final JInternalFrame window)
	{
		JTable table = robot.finder().findByType(window, JTable.class);
		int last = GuiActionRunner.execute(table::getColumnCount) - 1;
		assertEquals(List.of("Bearbeiten", "Löschen"),
			GuiActionRunner.execute(
				() -> List.of(textWhilePressed(table, last - 1), textWhilePressed(table, last))),
			"what the buttons of a row say while they are pressed");
		assertEquals(List.of(), GuiActionRunner.execute(() -> tooNarrowCellsOf(table)),
			"cells of the first row that need more width than their column has");
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)));
	}

	private static List<String> tooNarrowCellsOf(final JTable table)
	{
		return IntStream.range(0, table.getColumnCount())
			.filter(column -> table.prepareRenderer(table.getCellRenderer(0, column), 0, column)
				.getPreferredSize().width > table.getColumnModel().getColumn(column).getWidth())
			.mapToObj(column -> table.getColumnName(column) + ": "
				+ table.prepareRenderer(table.getCellRenderer(0, column), 0, column)
					.getPreferredSize().width
				+ " px in " + table.getColumnModel().getColumn(column).getWidth())
			.toList();
	}

	private static String textWhilePressed(final JTable table, final int column)
	{
		return ((JButton)table.getCellEditor(0, column).getTableCellEditorComponent(table,
			table.getValueAt(0, column), true, 0, column)).getText();
	}

	private JInternalFrameFixture open(final String item)
	{
		return new JInternalFrameFixture(robot, application.openNewPluginTool(item, item));
	}

	private static void type(final JInternalFrameFixture tool, final String original,
		final String replacement)
	{
		GuiActionRunner.execute(() -> {
			tool.textBox("txtOriginalChar").target().setText(original);
			tool.textBox("txtRelpaceWith").target().setText(replacement);
		});
	}

	private JButton button(final JInternalFrameFixture tool, final String name)
	{
		return robot.finder().findByName(tool.target(), name, JButton.class);
	}

	/** Presses the button, reads the message of the dialog with the given title and closes it */
	private String whatIsSaidAfter(final JInternalFrameFixture tool, final String button,
		final String title)
	{
		JButton pressed = button(tool, button);
		// not waited for: the click blocks the event thread until the message is closed
		SwingUtilities.invokeLater(pressed::doClick);
		DialogFixture message = application.findDialogWithTitle(title);
		String said = GuiActionRunner.execute(() -> String
			.valueOf(robot.finder().findByType(message.target(), JOptionPane.class).getMessage()));
		assertEquals(List.of(), CutOffContent.onceLaidOut(message.target()));
		message.close();
		robot.waitForIdle();
		return said;
	}
}
