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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The two checksum windows of the checksum plugin, their menu items and what they answer, in a
 * German run (#150). Its third window, the signature check, has been German since #1257
 */
class TheChecksumWindowsSpeakGermanUiTest extends AbstractUiTest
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
		installPluginRequiringItBuilt(CHECKSUM_ZIP);
		File databaseFile = new File(tempHome, "german-checksum.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
	}

	@Test
	@DisplayName("the window that verifies a checksum has German labels and buttons that fit, and answers in German")
	void verifyingAChecksum_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Prüfsumme prüfen");
		JInternalFrame window = tool.target();

		assertShown(window, "Zu prüfende Datei öffnen", "Leeren", "Berechnete Prüfsumme",
			"Kopieren", "Prüfsumme des Herausgebers", "Prüfsummendatei öffnen",
			"Prüfsummenalgorithmus", "Vergleichen", "Ergebnis des Vergleichs");
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)));

		type(tool, "txtOwnersChecksum", "0123456789abcdef0123456789abcdef");
		GuiActionRunner.execute(() -> button(window, "Vergleichen").doClick());
		robot.waitForIdle();
		assertShown(window, "Stimmt nicht überein");
	}

	@Test
	@DisplayName("the window for checksums and codes has German labels and buttons that fit, and answers in German")
	void checksumAndMac_isShownInGerman() throws Exception
	{
		JInternalFrameFixture tool = open("Prüfsumme und MAC");
		JInternalFrame window = tool.target();
		JTabbedPane tabs = tool.tabbedPane("tabChecksum").target();

		assertEquals(List.of("Prüfsumme", "Nachrichten-Authentifizierungscode"),
			GuiActionRunner.execute(() -> List.of(tabs.getTitleAt(0), tabs.getTitleAt(1))));
		assertShown(window, "Algorithmus:", "Text:", "Datei:",
			"die Datei statt des Textes verwenden", "Prüfsumme:", "Vergleichen mit:", "Berechnen",
			"Vergleichen", "Prüfsumme speichern", "Schlüssel:", "Code:");
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)));

		type(tool, "txtChecksumText", "abc");
		click(tool, "btnChecksum");
		assertEquals("SHA-256 über den Text", answer(tool));
		type(tool, "txtExpected", "0123");
		click(tool, "btnCompare");
		assertEquals("die Prüfsummen sind NICHT gleich", answer(tool));

		File described = new File(tempHome, "beschrieben.txt");
		Files.writeString(described.toPath(), "abc", StandardCharsets.UTF_8);
		type(tool, "txtChecksumFile", described.getAbsolutePath());
		click(tool, "chkChecksumUseFile");
		click(tool, "btnChecksum");
		assertEquals("SHA-256 über die Datei", answer(tool));
		click(tool, "btnSaveChecksum");
		assertEquals("geschrieben: " + described.getAbsolutePath() + ".sha256", answer(tool));

		GuiActionRunner.execute(() -> tabs.setSelectedIndex(1));
		robot.waitForIdle();
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)));
		click(tool, "btnMac");
		assertEquals(
			"nicht berechnet: ein Nachrichten-Authentifizierungscode braucht einen Schlüssel, "
				+ "erst der macht ihn dazu",
			answer(tool));
	}

	private JInternalFrameFixture open(final String item)
	{
		return new JInternalFrameFixture(robot, application.openNewPluginTool(item, item));
	}

	private void click(final JInternalFrameFixture tool, final String name)
	{
		GuiActionRunner.execute(() -> ((AbstractButton)robot.finder().find(tool.target(),
			component -> name.equals(component.getName()))).doClick());
		robot.waitForIdle();
	}

	private void type(final JInternalFrameFixture tool, final String field, final String text)
	{
		GuiActionRunner.execute(() -> tool.textBox(field).target().setText(text));
	}

	private String answer(final JInternalFrameFixture tool)
	{
		return GuiActionRunner.execute(() -> tool.label("lblResult").target().getText());
	}

	private static AbstractButton button(final Container container, final String text)
	{
		return componentsOf(container).stream().filter(AbstractButton.class::isInstance)
			.map(AbstractButton.class::cast).filter(button -> text.equals(button.getText()))
			.findFirst().orElseThrow(() -> new AssertionError("no button '" + text + "'"));
	}

	private static void assertShown(final Container container, final String... expected)
	{
		List<String> shown = GuiActionRunner.execute(() -> componentsOf(container).stream()
			.map(TheChecksumWindowsSpeakGermanUiTest::textOf).toList());
		assertEquals(List.of(),
			List.of(expected).stream().filter(text -> !shown.contains(text)).toList(),
			"missing among " + shown);
	}

	private static String textOf(final Component component)
	{
		return switch (component)
		{
			case JLabel label -> String.valueOf(label.getText());
			case AbstractButton button -> String.valueOf(button.getText());
			case JTextField field -> String.valueOf(field.getText());
			default -> "";
		};
	}

	private static List<Component> componentsOf(final Container container)
	{
		List<Component> components = new ArrayList<>();
		for (Component child : container.getComponents())
		{
			components.add(child);
			if (child instanceof Container inner)
			{
				components.addAll(componentsOf(inner));
			}
		}
		return components;
	}
}
