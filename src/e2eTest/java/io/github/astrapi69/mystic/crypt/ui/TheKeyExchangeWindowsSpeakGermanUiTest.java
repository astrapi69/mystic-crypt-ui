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
import java.io.File;
import java.util.List;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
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
 * Both windows of the key exchange plugin, their menu items and the line that says what a button
 * did, in a German run (#150)
 */
class TheKeyExchangeWindowsSpeakGermanUiTest extends AbstractUiTest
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
		installPluginRequiringItBuilt(KEM_DEMO_ZIP);
		File databaseFile = new File(tempHome, "german-key-exchange.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
	}

	@Test
	@DisplayName("the key exchange has German tabs, labels and buttons that fit, and says in German what a button did or what is missing")
	void theKeyExchange_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Schlüsselaustausch");
		JInternalFrame window = tool.target();
		JTabbedPane tabs = tool.tabbedPane("tabKeyExchange").target();

		assertEquals(List.of("Empfangen", "Senden"),
			GuiActionRunner.execute(() -> List.of(tabs.getTitleAt(0), tabs.getTitleAt(1))));
		assertEquals(List.of(),
			ShownTexts.missingIn(window, "Algorithmus:", "Neues Schlüsselpaar",
				"Meinen Schlüssel speichern...", "Meinen Schlüssel laden...",
				"1. Gib diesen öffentlichen Schlüssel der Gegenseite:",
				"Öffentlichen Schlüssel speichern...", "Kopieren",
				"2. Füge den Handshake ein, der zurückkam:", "Laden...", "Geheimnis ableiten",
				"Mein Geheimnis:", "(beide Seiten müssen dasselbe ablesen)",
				"3. Eine Nachricht, die mitkam:", "Lesen",
				"1. Füge den öffentlichen Schlüssel ein, den du bekommen hast:",
				"Gemeinsames Geheimnis erzeugen", "Gemeinsames Geheimnis:",
				"2. Schick diesen Handshake zurück:", "Speichern...",
				"3. Eine Nachricht, die du mitschickst:", "Verschlüsseln"));

		assertWhatIsMissingIsNamed(tool);
		assertAnExchangeIsReported(tool, tabs);
		assertThePrivateHalfIsAskedFor(tool);
		assertBothTabsFit(window, tabs);
	}

	@Test
	@DisplayName("the demo has German labels and buttons that fit and says in German that both sides agree")
	void theDemo_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Demo der Schlüsselkapselung");

		assertEquals(List.of(),
			ShownTexts.missingIn(tool.target(), "Algorithmus:", "Schlüsselaustausch ausführen",
				"Chiffrat (Absender an Empfänger):", "Geheimnis beim Absender:",
				"Geheimnis beim Empfänger:", "Kopieren"));
		assertEquals("beide Seiten haben dasselbe Geheimnis", lineAfter(tool, "btnRun"));
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(tool.target())));
	}

	/** Each button that needs a step before it names that step */
	private void assertWhatIsMissingIsNamed(final JInternalFrameFixture tool)
	{
		assertEquals("nicht abgeleitet: erzeuge oder lade zuerst ein Schlüsselpaar",
			lineAfter(tool, "btnDecapsulate"));
		assertEquals("nicht gelesen: leite zuerst das gemeinsame Geheimnis ab",
			lineAfter(tool, "btnDecryptMessage"));
		assertEquals("nicht verschlüsselt: erzeuge zuerst ein gemeinsames Geheimnis",
			lineAfter(tool, "btnEncryptMessage"));
		assertEquals("nicht gespeichert: erzeuge zuerst ein Schlüsselpaar",
			lineAfter(tool, "btnSaveMyKey"));
		assertEquals("nicht gespeichert: es gibt noch keinen öffentlichen Schlüssel zum Speichern",
			lineAfter(tool, "btnSaveMyPublicKey"));
		assertEquals("nicht gespeichert: es gibt noch keinen Handshake zum Speichern",
			lineAfter(tool, "btnSaveHandshake"));
		assertEquals("nicht gespeichert: es gibt noch keine Nachricht zum Speichern",
			lineAfter(tool, "btnSaveEncrypted"));
	}

	/** Both sides in one window: every step says what it did */
	private void assertAnExchangeIsReported(final JInternalFrameFixture tool,
		final JTabbedPane tabs)
	{
		assertEquals("Schlüsselpaar für ML-KEM-768 erzeugt", lineAfter(tool, "btnNewKeyPair"));
		carry(tool, "txtMyPublicKey", "txtTheirPublicKey");
		GuiActionRunner.execute(() -> tabs.setSelectedIndex(1));
		assertEquals("gemeinsames Geheimnis für ML-KEM-768 erzeugt",
			lineAfter(tool, "btnEncapsulate"));
		GuiActionRunner
			.execute(() -> tool.textBox("txtMessageToSend").target().setText("um acht am Tor"));
		assertEquals("14 Zeichen verschlüsselt", lineAfter(tool, "btnEncryptMessage"));

		carry(tool, "txtHandshakeOut", "txtHandshakeIn");
		carry(tool, "txtEncryptedOut", "txtEncryptedIn");
		GuiActionRunner.execute(() -> tabs.setSelectedIndex(0));
		assertEquals("gemeinsames Geheimnis abgeleitet", lineAfter(tool, "btnDecapsulate"));
		assertEquals("14 Zeichen gelesen", lineAfter(tool, "btnDecryptMessage"));
	}

	/** The question before the private half is written, answered with a closed window */
	private void assertThePrivateHalfIsAskedFor(final JInternalFrameFixture tool)
	{
		JButton save = button(tool, "btnSaveMyKey");
		// not waited for: the click blocks the event thread until the question is answered
		SwingUtilities.invokeLater(save::doClick);
		DialogFixture question = application.findDialogWithTitle("Privaten Schlüssel speichern");
		assertEquals(
			"Diese Datei enthält die private Hälfte. Wer sie hat, kann alles lesen,\n"
				+ "was je an diesen Schlüssel geschickt wird. Speichern?",
			GuiActionRunner.execute(() -> robot.finder()
				.findByType(question.target(), JOptionPane.class).getMessage()));
		assertEquals(List.of(), CutOffContent.onceLaidOut(question.target()));
		question.close();
		robot.waitForIdle();
	}

	private static void assertBothTabsFit(final JInternalFrame window, final JTabbedPane tabs)
	{
		for (int tab = 0; tab < 2; tab++)
		{
			int shown = tab;
			GuiActionRunner.execute(() -> tabs.setSelectedIndex(shown));
			assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)),
				"cut off in tab " + tab);
		}
	}

	private JInternalFrameFixture open(final String item)
	{
		return new JInternalFrameFixture(robot, application.openNewPluginTool(item, item));
	}

	/** Puts the text of one area into another, as a person carries it from side to side */
	private void carry(final JInternalFrameFixture tool, final String from, final String to)
	{
		JTextArea source = named(tool, from, JTextArea.class);
		JTextArea target = named(tool, to, JTextArea.class);
		GuiActionRunner.execute(() -> target.setText(source.getText()));
	}

	/** Presses the button and reads the line at the bottom of the window */
	private String lineAfter(final JInternalFrameFixture tool, final String button)
	{
		JButton pressed = button(tool, button);
		return GuiActionRunner.execute(() -> {
			pressed.doClick();
			return tool.label("lblResult").target().getText();
		});
	}

	private JButton button(final JInternalFrameFixture tool, final String name)
	{
		return named(tool, name, JButton.class);
	}

	/** Also found in the tab that is not shown */
	private <T extends Component> T named(final JInternalFrameFixture tool, final String name,
		final Class<T> type)
	{
		return robot.finder().findByName(tool.target(), name, type, false);
	}
}
