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

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The window of an entry - its three tabs, their labels, buttons and columns - and the password
 * generator it opens, in a German run (#150)
 */
class TheEntryWindowSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private DialogFixture entryWindow;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void openTheWindowOfANewEntry() throws Exception
	{
		File databaseFile = new File(tempHome, "german-entry.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		entryWindow = application.openTheNewEntryDialog(application.showMainFrame());
	}

	@Test
	@DisplayName("the tabs of an entry, their labels, buttons and columns have German texts that fit")
	void theWindowOfAnEntry_isShownInGerman()
	{
		JTabbedPane tabs = entryWindow.tabbedPane().target();

		assertEquals(List.of("Allgemein", "Anhänge", "Eigenschaften"), GuiActionRunner
			.execute(() -> List.of(tabs.getTitleAt(0), tabs.getTitleAt(1), tabs.getTitleAt(2))));
		assertEquals(List.of(), missingIn(tabs.getComponentAt(0), "Titel", "Benutzername",
			"Passwort", "Wiederholung", "URL", "Notizen", "Symbol", "Läuft ab", "Erzeugen"));
		assertEquals(List.of(), missingIn(tabs.getComponentAt(1), "Datei hinzufügen", "Entfernen",
			"Speichern unter", "Name", "Pfad", "Prüfsumme"));
		assertEquals(List.of(),
			missingIn(tabs.getComponentAt(2), "Eigenschaft hinzufügen", "Entfernen", "Bearbeiten"));
		assertEquals(List.of(),
			GuiActionRunner.execute(() -> CutOffContent.of(entryWindow.target())));
	}

	@Test
	@DisplayName("the password generator has German texts that fit")
	void thePasswordGenerator_isShownInGerman()
	{
		JButton generate = entryWindow.button(JButtonMatcher.withText("Erzeugen")).target();
		javax.swing.SwingUtilities.invokeLater(generate::doClick);
		DialogFixture generator = new ApplicationSteps(robot)
			.findDialogWithTitle("Passwort erzeugen");

		assertEquals(List.of(),
			missingIn(generator.target(), "Passwort aus diesen Zeichen erzeugen",
				"Länge des Passworts", "Kleinbuchstaben (abc...)", "Großbuchstaben (ABC...)",
				"Ziffern (123...)", "Unterstrich (_)", "Sonderzeichen (#@$%^&*?!)",
				"Weitere (°§=~.:,;µ|€²³^)", "Klammern ({}[]()...)", "Leerzeichen", "Minus (-)",
				"Plus (+)", "Passwort erzeugen", "Abbrechen"));
		assertEquals(List.of(),
			GuiActionRunner.execute(() -> CutOffContent.of(generator.target())));
	}

	private static List<String> missingIn(final Component shown, final String... texts)
	{
		List<String> found = GuiActionRunner.execute(() -> textsIn(shown));
		return List.of(texts).stream().filter(text -> !found.contains(text)).toList();
	}

	private static List<String> textsIn(final Component component)
	{
		List<String> texts = new ArrayList<>();
		if (component instanceof JLabel label)
		{
			texts.add(label.getText());
		}
		if (component instanceof AbstractButton button)
		{
			texts.add(button.getText());
		}
		if (component instanceof JTable table)
		{
			for (int column = 0; column < table.getColumnCount(); column++)
			{
				texts.add(table.getColumnName(column));
			}
		}
		if (component instanceof Container container)
		{
			for (Component child : container.getComponents())
			{
				texts.addAll(textsIn(child));
			}
		}
		return texts;
	}
}
