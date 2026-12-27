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

import java.awt.Window;
import java.io.File;
import java.util.List;
import java.util.Locale;

import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The window of the key generation plugin, its menu item, its dialogs and what it answers, in a
 * German run (#150)
 */
class TheKeyGenerationWindowSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private ApplicationSteps application;

	private JInternalFrameFixture tool;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void openTheTool() throws Exception
	{
		installPluginRequiringItBuilt(KEYGEN_ZIP);
		File databaseFile = new File(tempHome, "german-keygen.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
		tool = new JInternalFrameFixture(robot,
			application.openNewPluginTool("Schlüsselerzeugung", "Demo zur Schlüsselerzeugung"));
	}

	@Test
	@DisplayName("the window has German labels and buttons that fit")
	void theWindow_isShownInGerman()
	{
		JInternalFrame window = tool.target();

		assertEquals(List.of(),
			ShownTexts.missingIn(window, "Algorithmus", "Kurve (EC):",
				"Dateiformat des privaten Schlüssels:", "Speichern als:", "Schlüssellänge",
				"Privater Schlüssel", "Öffentlicher Schlüssel", "Schlüssel erzeugen",
				"Schlüssel entfernen", "Privaten Schlüssel speichern",
				"Privaten Schlüssel mit Passwort speichern", "Öffentlichen Schlüssel speichern",
				"Zertifikat speichern...", "Zu verschlüsselnder Text", "Verschlüsseln >",
				"< Entschlüsseln", "Verschlüsselter Text"),
			() -> "missing among " + ShownTexts.in(window));
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(window)));
	}

	@Test
	@DisplayName("what an algorithm cannot do and why a text was not decrypted is said in German")
	void whatFails_isSaidInGerman()
	{
		generate(KeyPairGeneratorAlgorithm.ML_DSA_65);
		assertEquals(
			"Die Hex-Demo zum Verschlüsseln und Entschlüsseln braucht ein RSA- oder"
				+ " EC-Schlüsselpaar. Wähle einen der beiden Algorithmen und erzeuge eines.",
			GuiActionRunner.execute(() -> tool.label("lblReason").target().getText()));
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(tool.target())));

		generate(KeyPairGeneratorAlgorithm.EC);
		GuiActionRunner.execute(() -> tool.textBox("txtEncrypted").target().setText("a1b2c3"));
		DialogFixture message = opened("< Entschlüsseln", "Entschlüsseln fehlgeschlagen");
		String said = GuiActionRunner.execute(() -> String
			.valueOf(robot.finder().findByType(message.target(), JOptionPane.class).getMessage()));
		assertTrue(
			said.startsWith("Der Text konnte nicht entschlüsselt werden: ")
				&& said.endsWith("der mit dem Schlüsselpaar dieses Fensters verschlüsselt wurde."),
			said);
		close(message);
	}

	@Test
	@DisplayName("the dialog that asks for the password of the private key is German")
	void thePasswordDialog_isGerman()
	{
		generate(KeyPairGeneratorAlgorithm.EC);

		assertGermanAndClose(
			opened("Privaten Schlüssel mit Passwort speichern", "Passwort eingeben"), "Passwort",
			"Passwort wiederholen", "Passwort setzen", "Abbrechen");
	}

	@Test
	@DisplayName("the dialog that asks what the certificate says is German")
	void theCertificateDialog_isGerman()
	{
		generate(KeyPairGeneratorAlgorithm.EC);

		assertGermanAndClose(opened("Zertifikat speichern...", "Zertifikat erstellen"), "Version:",
			"Seriennummer:", "Erzeugen", "Aussteller:", "Aussteller...", "Antragsteller:",
			"Antragsteller...", "Gültig ab:", "Gültig bis:", "Öffentlicher Schlüssel:",
			"Signaturalgorithmus:", "Erweiterungen:", "Schlüssel", "Wert", "Hinzufügen");
	}

	private void assertGermanAndClose(final DialogFixture dialog, final String... texts)
	{
		Window window = dialog.target();
		assertEquals(List.of(), ShownTexts.missingIn(window, texts),
			() -> "missing among " + ShownTexts.in(window));
		assertEquals(List.of(), CutOffContent.onceLaidOut(window));
		close(dialog);
	}

	private void generate(final KeyPairGeneratorAlgorithm algorithm)
	{
		GuiActionRunner
			.execute(() -> tool.comboBox("cmbAlgorithm").target().setSelectedItem(algorithm));
		GuiActionRunner.execute(() -> tool.button("btnGenerate").target().doClick());
		robot.waitForIdle();
	}

	private DialogFixture opened(final String button, final String title)
	{
		// not waited for: the click blocks the event thread until the dialog it opens is closed
		SwingUtilities
			.invokeLater(() -> tool.button(JButtonMatcher.withText(button)).target().doClick());
		return application.findDialogWithTitle(title);
	}

	private void close(final DialogFixture dialog)
	{
		GuiActionRunner.execute(() -> dialog.target().dispose());
		robot.waitForIdle();
	}
}
