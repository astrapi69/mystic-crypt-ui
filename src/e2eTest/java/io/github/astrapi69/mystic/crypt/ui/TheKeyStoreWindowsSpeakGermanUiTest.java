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

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * What the key store plugin says in a German run (#150): the window that manages a store, the
 * details of a certificate and the wizard that creates a store
 */
class TheKeyStoreWindowsSpeakGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String STORE_PASSWORD = TestPasswords.throwaway();

	private ApplicationSteps application;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void signIn() throws Exception
	{
		installPluginRequiringItBuilt(KEYSTORE_ZIP);
		File databaseFile = new File(tempHome, "german-key-store.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
	}

	@Test
	@DisplayName("the window has German texts that fit, and so has every answer it gives")
	void theWindow_speaksGerman()
	{
		JInternalFrame window = application.openNewPluginTool("Schlüsselspeicher verwalten",
			"Schlüsselspeicher verwalten");
		assertEquals(List.of(), ShownTexts.missingIn(window, "Schlüsselspeicher-Datei:", "Typ:",
			"Passwort des Speichers:", "Öffnen", "Anlegen", "Alias", "Art", "Algorithmus",
			"Antragsteller", "gültig bis", "SHA-256-Fingerabdruck", "Alias:", "Distinguished Name:",
			"Schlüsselalgorithmus:", "Schlüsselpaar hinzufügen", "Alias löschen",
			"Zertifikatsdatei:", "Datei des privaten Schlüssels:", "Zertifikat importieren",
			"Zertifikat als PEM exportieren", "Schlüssel + Zertifikat importieren",
			"Geheimen Schlüssel hinzufügen", "Details..."));
		assertEquals(List.of(), CutOffContent.of(window));

		assertEquals("nicht gelöscht: öffne zuerst einen Schlüsselspeicher oder lege einen an",
			answerOf(window, "btnDelete"));
		type(window, "txtKeyStoreFile", new File(tempHome, "german.p12").getAbsolutePath());
		type(window, "pwdStore", STORE_PASSWORD);
		assertEquals("german.p12 angelegt", answerOf(window, "btnCreate"));
		assertEquals("german.p12 geöffnet", answerOf(window, "btnOpen"));
		assertEquals("nicht hinzugefügt: gib einen Alias ein", answerOf(window, "btnAddSecretKey"));

		type(window, "txtAlias", "server");
		String added = answerOf(window, "btnAddKeyPair");
		assertTrue(added.matches("„server“ \\(.+\\) in \\d+ ms hinzugefügt"), added);
		type(window, "txtAlias", "geheim");
		assertEquals("AES-Schlüssel „geheim“ mit 256 Bit hinzugefügt",
			answerOf(window, "btnAddSecretKey"));
		assertEquals(
			"nicht hinzugefügt: „geheim“ gibt es in german.p12 schon; lösche den Eintrag zuerst"
				+ " oder wähle einen anderen Alias",
			answerOf(window, "btnAddSecretKey"));
		JTable entries = robot.finder().findByType(window, JTable.class);
		assertEquals(List.of("geheim: geheimer Schlüssel", "server: privater Schlüssel"),
			GuiActionRunner.execute(() -> List.of(0, 1).stream()
				.map(row -> entries.getValueAt(row, 0) + ": " + entries.getValueAt(row, 1)).sorted()
				.toList()));

		type(window, "txtAlias", "sever");
		assertEquals("nicht gelöscht: „sever“ gibt es in german.p12 nicht",
			answerOf(window, "btnDelete"));
		type(window, "txtAlias", "geheim");
		assertEquals("„geheim“ gelöscht", answerOf(window, "btnDelete"));

		detailsAreGerman(window);
	}

	/** The details of the certificate of the entry 'server' */
	private void detailsAreGerman(final JInternalFrame window)
	{
		type(window, "txtAlias", "server");
		// not waited for: the click blocks the event thread until the dialog is closed
		SwingUtilities.invokeLater(() -> ((AbstractButton)named(window, "btnDetails")).doClick());
		DialogFixture details = application.findDialogWithTitle("Zertifikat von „server“");
		assertEquals(List.of(),
			ShownTexts.missingIn(details.target(), "Ausgestellt für:", "Aussteller:", "Gültig ab:",
				"Gültig bis:", "Schlüssel:", "Signiert mit:", "Seriennummer:", "X.509-Version:",
				"SHA-256:"));
		assertEquals(List.of(), CutOffContent.onceLaidOut(details.target()));
		// what a field is named does not change with the language
		String issuedTo = GuiActionRunner.execute(
			() -> ((JTextComponent)named(details.target(), "txtDetailIssuedto")).getText());
		assertTrue(issuedTo.contains("CN=mystic-crypt"), issuedTo);
		details.close();
		robot.waitForIdle();
		assertEquals("Details von „server“ angezeigt", resultOf(window));
	}

	@Test
	@DisplayName("every step of the wizard has German texts that fit, and so have the summary and a refusal")
	void theWizard_speaksGerman() throws Exception
	{
		DialogFixture wizard = application.openKeyStoreWizard("Schlüsselspeicher anlegen...",
			"Schlüsselspeicher anlegen");
		assertStep(wizard, "Zurück", "Weiter", "Abbrechen", "Fertigstellen", "Speicher",
			"Schlüsselspeicher-Datei:", "Typ:", "Passwort des Speichers:", "Passwort wiederholen:");
		assertEquals(
			"Der Schlüsselspeicher konnte nicht angelegt werden: wähle eine Datei für den neuen"
				+ " Schlüsselspeicher",
			whatFinishSays(wizard));
		File taken = new File(tempHome, "taken.p12");
		Files.writeString(taken.toPath(), "already there");
		type(wizard.target(), "txtKeyStoreFile", taken.getAbsolutePath());
		type(wizard.target(), "pwdStorePassword", STORE_PASSWORD);
		type(wizard.target(), "pwdStorePasswordRepeated", STORE_PASSWORD);

		click(wizard, "Weiter");
		assertStep(wizard, "Eintrag", "Jetzt ein Schlüsselpaar hinzufügen", "Alias:",
			"Distinguished Name:", "Schlüsselalgorithmus:");
		GuiActionRunner.execute(
			() -> ((AbstractButton)named(wizard.target(), "chkAddKeyPairNow")).setSelected(false));

		click(wizard, "Weiter");
		assertStep(wizard, "Überprüfung");
		assertEquals(
			"Datei: " + taken.getAbsolutePath()
				+ "\nTyp: PKCS12\nkein Schlüsselpaar - es entsteht ein leerer Speicher",
			GuiActionRunner
				.execute(() -> ((JTextComponent)named(wizard.target(), "txtSummary")).getText()));
		assertEquals(
			"Der Schlüsselspeicher konnte nicht angelegt werden: „taken.p12“ gibt es schon;"
				+ " öffne die Datei oder wähle eine andere",
			whatFinishSays(wizard));
		assertEquals("already there", Files.readString(taken.toPath()));
		click(wizard, "Abbrechen");
	}

	private void assertStep(final DialogFixture wizard, final String... texts)
	{
		assertEquals(List.of(), ShownTexts.missingIn(wizard.target(), texts));
		assertEquals(List.of(), CutOffContent.onceLaidOut(wizard.target()));
	}

	/** Presses the wizard's finish button and closes the message it opens */
	private String whatFinishSays(final DialogFixture wizard)
	{
		// not waited for: the click blocks the event thread until the message is closed
		SwingUtilities.invokeLater(() -> button(wizard, "Fertigstellen").doClick());
		DialogFixture message = application.findDialogWithTitle("Schlüsselspeicher nicht angelegt");
		String said = GuiActionRunner.execute(() -> String
			.valueOf(robot.finder().findByType(message.target(), JOptionPane.class).getMessage()));
		message.close();
		robot.waitForIdle();
		return said;
	}

	/** Presses a button of the window and gives the line it answers with */
	private String answerOf(final JInternalFrame window, final String button)
	{
		GuiActionRunner.execute(() -> ((AbstractButton)named(window, button)).doClick());
		robot.waitForIdle();
		return resultOf(window);
	}

	private String resultOf(final JInternalFrame window)
	{
		return GuiActionRunner.execute(() -> ((JLabel)named(window, "lblResult")).getText());
	}

	private void type(final Container window, final String name, final String text)
	{
		GuiActionRunner.execute(() -> ((JTextComponent)named(window, name)).setText(text));
		robot.waitForIdle();
	}

	private void click(final DialogFixture wizard, final String text)
	{
		GuiActionRunner.execute(() -> button(wizard, text).doClick());
		robot.waitForIdle();
	}

	private AbstractButton button(final DialogFixture wizard, final String text)
	{
		return robot.finder().find(wizard.target(), JButtonMatcher.withText(text));
	}

	private Component named(final Container window, final String name)
	{
		return robot.finder().find(window, component -> name.equals(component.getName()));
	}
}
