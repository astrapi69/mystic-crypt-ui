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
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/** The wizard that converts a key or certificate file speaks German in a German run (#150) */
class TheConversionWizardSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String TITLE = "Schlüssel- oder Zertifikatsdatei umwandeln";

	private ApplicationSteps application;

	private DialogFixture wizard;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void openTheWizard() throws Exception
	{
		installPluginRequiringItBuilt(CONVERSION_ZIP);
		File databaseFile = new File(tempHome, "german-conversion.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
		wizard = application.openConversionWizard("Schlüssel/Zertifikat umwandeln...", TITLE);
	}

	@Test
	@DisplayName("every step has German texts that fit, and the summary is German")
	void everyStep_isGermanAndFits() throws Exception
	{
		File source = new File(tempHome, "openssl-key.pem");
		PrivateKeyWriter.writeInPemFormat(KeyPairFactory.newKeyPair("RSA").getPrivate(), source);
		File target = new File(tempHome, "openssl-key-pkcs8.pem");

		assertStep("Zurück", "Weiter", "Abbrechen", "Fertigstellen", "Quelle", "Datei:", "Inhalt:");
		assertIntro("Wähle die Schlüssel- oder Zertifikatsdatei, die du umwandeln möchtest.");
		type("txtSourceFile", source.getAbsolutePath());
		assertEquals("ein privater RSA-Schlüssel, PKCS#1", text("lblWhatItHolds"));

		click("Weiter");
		assertStep("Ziel", "Aus Datei:", "Inhalt:", "Schreiben nach:", "nach DER", "nach PEM",
			"nach PKCS#8 (Java)", "nach PKCS#1 (openssl)");
		assertIntro("Wähle, worin die Datei umgewandelt und wohin das Ergebnis geschrieben wird.");
		GuiActionRunner.execute(() -> ((AbstractButton)named("rdoToPkcs8")).doClick());

		click("Weiter");
		assertStep("Überprüfung");
		assertIntro("Bis jetzt wurde nichts geschrieben.");
		assertEquals(String.join("\n", "Quelle: " + source.getAbsolutePath(),
			"Inhalt: ein privater RSA-Schlüssel, PKCS#1", "Umwandlung: nach PKCS#8 (Java)",
			"Schreiben nach: " + target.getAbsolutePath()), text("txtSummary"));
	}

	@Test
	@DisplayName("what is missing and a file that exists already are said in German")
	void aRefusal_isGerman() throws Exception
	{
		assertEquals("Die Datei konnte nicht umgewandelt werden: wähle eine Datei zum Umwandeln",
			whatFinishSays());

		File source = new File(tempHome, "server.key");
		PrivateKeyWriter.writeInPemFormat(KeyPairFactory.newKeyPair("RSA").getPrivate(), source);
		File taken = new File(tempHome, "server.der");
		Files.writeString(taken.toPath(), "already there");
		type("txtSourceFile", source.getAbsolutePath());
		click("Weiter");
		GuiActionRunner.execute(() -> ((AbstractButton)named("rdoPemToDer")).doClick());

		assertEquals(
			"Die Datei konnte nicht umgewandelt werden: „" + taken.getAbsolutePath()
				+ "“ gibt es schon - nimm einen anderen Namen oder entferne die Datei zuerst",
			whatFinishSays());
		assertEquals("already there", Files.readString(taken.toPath()));
	}

	@AfterEach
	void closeTheWizard()
	{
		GuiActionRunner.execute(() -> wizard.target().dispose());
		robot.waitForIdle();
	}

	private void assertStep(final String... texts)
	{
		assertEquals(List.of(), ShownTexts.missingIn(wizard.target(), texts));
		assertEquals(List.of(), CutOffContent.onceLaidOut(wizard.target()));
	}

	/** One of the shown texts starts with this sentence, whatever markup lets it wrap */
	private void assertIntro(final String firstSentence)
	{
		List<String> shown = ShownTexts.in(wizard.target());
		assertTrue(shown.stream().anyMatch(text -> text != null && text.contains(firstSentence)),
			firstSentence + " is not in " + shown);
	}

	/** Presses the finish button and closes the message it opens */
	private String whatFinishSays()
	{
		// not waited for: the click blocks the event thread until the message is closed
		SwingUtilities.invokeLater(() -> button("Fertigstellen").doClick());
		DialogFixture message = application.findDialogWithTitle("Umwandlung fehlgeschlagen");
		String said = GuiActionRunner.execute(() -> String
			.valueOf(robot.finder().findByType(message.target(), JOptionPane.class).getMessage()));
		message.close();
		robot.waitForIdle();
		assertTrue(wizard.target().isShowing(), "the wizard stays open after a refusal");
		return said;
	}

	private void type(final String name, final String text)
	{
		GuiActionRunner.execute(() -> ((JTextComponent)named(name)).setText(text));
		robot.waitForIdle();
	}

	private String text(final String name)
	{
		return GuiActionRunner.execute(() -> ((JTextComponent)named(name)).getText());
	}

	private void click(final String text)
	{
		GuiActionRunner.execute(() -> button(text).doClick());
		robot.waitForIdle();
	}

	private AbstractButton button(final String text)
	{
		return (AbstractButton)robot.finder().find(wizard.target(), JButtonMatcher.withText(text));
	}

	private Component named(final String name)
	{
		return robot.finder().find(wizard.target(), component -> name.equals(component.getName()));
	}
}
