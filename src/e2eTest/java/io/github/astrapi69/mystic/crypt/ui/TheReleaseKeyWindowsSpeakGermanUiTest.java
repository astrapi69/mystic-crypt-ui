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

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.text.JTextComponent;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The three windows of the release key plugin, their menu items and what they answer, in a German
 * run (#150). None of the cases needs gpg: an empty directory is a GnuPG home without a key.
 */
class TheReleaseKeyWindowsSpeakGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private ApplicationSteps application;

	private Path emptyHome;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void signInWithThePlugin() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		emptyHome = Files.createDirectories(tempHome.toPath().resolve("empty-gnupg-home"));
		File databaseFile = new File(tempHome, "german-release-key.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
	}

	@Test
	@DisplayName("the status of a GnuPG home is shown in German")
	void theStatusWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Schlüsselstatus", "Status des Release-Schlüssels");

		assertEquals(List.of(),
			missingIn(tool, "GnuPG-Verzeichnis:", "Release-Schlüssel:", "Lesen", "Schlüssel",
				"Fingerabdruck", "Verwendung", "läuft ab", "geheimer Teil", "Widerrufszertifikat",
				"Benutzerkennung"));
		type(tool, "txtGnuPgHome", emptyHome.toString());
		click(tool, "btnRead");
		assertEquals("0 Zertifikat(e) in " + emptyHome, label(tool, "lblResult"));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("what an offline medium holds is shown in German")
	void theOfflineMediaWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Offline-Medien",
			"Offline-Medien des Release-Schlüssels");

		assertEquals(List.of(), missingIn(tool, "Ordner des Mediums:", "Lesen", "Schlüssel-ID",
			"geheime Kopie", "öffentliche Kopie"));
		assertEquals(
			"Noch kein Medium gelesen: Nenne den Ordner eines eingehängten Offline-Mediums",
			label(tool, "lblMediumResult"));
		type(tool, "txtMediumFolder", emptyHome.toString());
		click(tool, "btnReadMedium");
		assertEquals("0 Schlüssel in " + emptyHome + ", Ownertrust fehlt",
			label(tool, "lblMediumResult"));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("signing a file is offered and refused in German")
	void theSigningWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Datei signieren...", "Datei signieren");

		assertEquals(List.of(), missingIn(tool, "Datei:", "Signatur:", "Signierschlüssel:",
			"Einzelheiten:", "Signieren", "Lesen"));
		type(tool, "txtSigningHome", emptyHome.toString());
		click(tool, "btnReadSigningKeys");
		assertEquals(
			"Kein Schlüssel in " + emptyHome
				+ " ist zum Signieren vorgesehen und hat dort seinen geheimen Teil",
			label(tool, "lblSigningKeys"));
		click(tool, "btnSign");
		assertEquals("Nicht signiert", label(tool, "lblSigningResult"));
		assertEquals("wähle die Datei, die signiert wird",
			GuiActionRunner.execute(() -> tool.textBox("txtSigningDetails").target().getText()));
		assertNothingIsCutOff(tool);
	}

	/** Each window has a title of its own, so one an earlier case left open is never found here */
	private JInternalFrameFixture open(final String menuItem, final String title)
	{
		application.openPluginTool(menuItem, title);
		JInternalFrame window = application.internalFrame(title);
		return new JInternalFrameFixture(robot, window);
	}

	private void click(final JInternalFrameFixture tool, final String button)
	{
		GuiActionRunner.execute(() -> tool.button(button).target().doClick());
		robot.waitForIdle();
	}

	private void type(final JInternalFrameFixture tool, final String field, final String text)
	{
		GuiActionRunner.execute(() -> tool.textBox(field).target().setText(text));
	}

	private static String label(final JInternalFrameFixture tool, final String name)
	{
		return GuiActionRunner.execute(() -> tool.label(name).target().getText());
	}

	private static void assertNothingIsCutOff(final JInternalFrameFixture tool)
	{
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(tool.target())));
	}

	private static List<String> missingIn(final JInternalFrameFixture tool, final String... texts)
	{
		List<String> shown = GuiActionRunner.execute(() -> textsIn(tool.target()));
		return List.of(texts).stream().filter(text -> !shown.contains(text)).toList();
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
		if (component instanceof JTextComponent text)
		{
			texts.add(text.getText());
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
