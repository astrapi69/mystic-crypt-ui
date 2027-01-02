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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JToolBar;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.info.ApplicationInfo;
import io.github.astrapi69.mystic.crypt.panel.info.ApplicationInfoPanel;

/**
 * The menu bar, the toolbar, the search dialog and the Info panel in a German run (#150). The names
 * of the looks and themes stay as they are, they are names
 */
class TheMenusSpeakGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void signIn() throws Exception
	{
		File databaseFile = new File(tempHome, "german-menus.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		signInWithExistingDatabase(databaseFile, MASTER_PASSWORD).showMainFrame();
	}

	@Test
	@DisplayName("every menu, every entry and every tooltip of the toolbar has its German text")
	void theMenuBarAndTheToolbar_areShownInGerman()
	{
		assertEquals(
			List.of("Datei", "Neue Datenbank...", "Datenbank öffnen...", "Datenbankansicht zeigen",
				"Datenbank schließen", "Suchen...", "Speichern", "Speichern unter...",
				"Aus KeePass importieren...", "Nach KeePass exportieren...",
				"Arbeitsbereich sperren", "Geheimer Schlüssel", "Privaten Schlüssel öffnen",
				"Vollbild umschalten", "Einstellungen...", "Beenden", "Ansicht", "Erscheinungsbild",
				"GTK", "Metal", "Ocean", "Motif", "Nimbus", "System", "FlatLaf Light",
				"FlatLaf Dark", "FlatLaf IntelliJ", "FlatLaf Darcula", "Fenster", "Maximieren",
				"Minimieren", "Wiederherstellen", "Auf Bildschirm verschieben", theOnlyScreen(),
				"Hilfe", "Spenden", "Lizenz", "Info"),
			GuiActionRunner.execute(() -> textsOf(
				List.of(MysticCryptApplicationFrame.getInstance().getJMenuBar().getComponents()))));
		assertEquals(
			List.of("Neue Datenbank", "Speichern",
				"Datenbank durchsuchen: Tippen springt zum ersten Treffer, Enter zum nächsten"),
			GuiActionRunner
				.execute(() -> tooltipsIn(MysticCryptApplicationFrame.getInstance().getToolBar())));
	}

	@Test
	@DisplayName("the version and the links of the Info panel have their German texts")
	void theInfoPanel_isShownInGerman()
	{
		List<String> texts = GuiActionRunner.execute(() -> componentsIn(
			new ApplicationInfoPanel(ApplicationInfo.current("mystic-crypt-ui", "2016", "MIT")),
			component -> component instanceof JLabel || component instanceof JButton)
				.stream()
				.map(component -> component instanceof JLabel label
					? label.getText()
					: ((JButton)component).getText())
				.toList());

		assertTrue(texts.contains("<html><a href=''>Projekt auf GitHub</a></html>"),
			() -> "shown: " + texts);
	}

	@Test
	@DisplayName("the search dialog and its answer without a match have their German texts")
	void theSearchDialog_isShownInGerman()
	{
		ApplicationSteps application = new ApplicationSteps(robot);
		application.fireMenuItem(MenuId.SEARCH.propertiesKey());
		DialogFixture search = application.findDialogWithTitle("Suche");
		assertEquals(
			"Suche nach dem Namen eines Knotens oder nach Titel, Benutzername, URL oder Notizen "
				+ "eines Eintrags:",
			GuiActionRunner.execute(
				() -> ((JLabel)search.textBox("txtSearch").target().getParent().getComponent(0))
					.getText()));

		GuiActionRunner
			.execute(() -> search.textBox("txtSearch").target().setText("nirgends vorhanden"));
		search.button(JButtonMatcher.withText("OK")).click();

		DialogFixture noMatch = application.findDialogWithTitle("Kein Treffer");
		noMatch.label("OptionPane.label").requireText("Kein Treffer für \"nirgends vorhanden\".");
		noMatch.button(JButtonMatcher.withText("OK")).click();
	}

	/** The item of the one screen the display of the suite has, with the size it was given */
	private static String theOnlyScreen()
	{
		Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
			.getDefaultScreenDevice().getDefaultConfiguration().getBounds();
		return "Bildschirm 1 (" + screen.width + " x " + screen.height + ")";
	}

	private static List<String> textsOf(final List<Component> menuComponents)
	{
		List<String> texts = new ArrayList<>();
		for (Component component : menuComponents)
		{
			if (component instanceof JMenuItem item)
			{
				texts.add(item.getText());
			}
			if (component instanceof JMenu menu)
			{
				texts.addAll(textsOf(List.of(menu.getMenuComponents())));
			}
		}
		return texts;
	}

	private static List<String> tooltipsIn(final JToolBar toolBar)
	{
		return componentsIn(toolBar,
			component -> component instanceof JComponent shown && shown.getToolTipText() != null)
				.stream().map(component -> ((JComponent)component).getToolTipText()).toList();
	}

	private static List<Component> componentsIn(final Container container,
		final Predicate<Component> wanted)
	{
		List<Component> found = new ArrayList<>();
		for (Component component : container.getComponents())
		{
			if (wanted.test(component))
			{
				found.add(component);
			}
			if (component instanceof Container child)
			{
				found.addAll(componentsIn(child, wanted));
			}
		}
		return found;
	}
}
