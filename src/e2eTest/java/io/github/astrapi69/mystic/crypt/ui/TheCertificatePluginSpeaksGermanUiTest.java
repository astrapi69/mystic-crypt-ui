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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import javax.swing.JButton;
import javax.swing.JComboBox;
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

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * What the certificate plugin says in a German run (#150): its menu item, the title of the wizard,
 * each of its steps, the summary on the last one, an extension that cannot be built and the refusal
 * of a file that is already there
 */
class TheCertificatePluginSpeaksGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final int STEPS_BEFORE_THE_REVIEW = 4;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	private ApplicationSteps application;

	private DialogFixture wizard;

	@BeforeEach
	void openTheWizard() throws Exception
	{
		installPluginRequiringItBuilt(CERTIFICATE_ZIP);
		File databaseFile = new File(tempHome, "german-certificate.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
		wizard = application.openCertificateWizard("Zertifikat erstellen...",
			"Zertifikat erstellen");
	}

	@Test
	@DisplayName("every step of the wizard has German texts that fit")
	void everyStep_isGermanAndFits()
	{
		String[] distinguishedName = { "Common Name:", "Organisation:", "Organisationseinheit:",
				"Ländercode:", "Bundesland:", "Ort:" };
		assertStep("Zurück", "Weiter", "Abbrechen", "Fertigstellen");
		assertStep(distinguishedName);
		assertStep("Aussteller");
		next();
		assertStep(distinguishedName);
		assertStep("Antragsteller");
		next();
		assertStep("Zertifikatsdaten", "Version:", "Seriennummer:", "Erzeugen", "Gültig ab:",
			"Gültig bis:", "Signaturalgorithmus:");
		next();
		assertStep("Erweiterungen", "Erweiterung:", "Objekt-ID:", "Kritisch:", "Kritisch", "Wert:",
			"Objekt-ID", "Wert", "Hinzufügen", "Ändern", "Entfernen",
			"CA:true oder CA:true,pathlen:1 oder CA:false");
		next();
		assertStep("Überprüfung", "Dateiname:", "Speichern in:", "Durchsuchen...");
	}

	@Test
	@DisplayName("the kinds of extensions, their hints and the refusal of a value are German")
	void anExtensionThatCannotBeBuilt_isRefusedInGerman()
	{
		next();
		next();
		next();
		JComboBox<?> kinds = robot.finder().findByName(wizard.target(), "cmbExtensionKind",
			JComboBox.class);
		assertEquals(
			List.of("Basiseinschränkungen", "Schlüsselverwendung",
				"Alternativer Name des Antragstellers", "Andere (Objekt-ID)"),
			GuiActionRunner.execute(() -> IntStream.range(0, kinds.getItemCount())
				.mapToObj(kinds::getItemAt).toList()));
		GuiActionRunner.execute(() -> kinds.setSelectedIndex(kinds.getItemCount() - 1));
		assertStep("der DER-Wert als Hex, zum Beispiel 30030101ff");

		GuiActionRunner.execute(() -> kinds.setSelectedIndex(1));
		type("txtExtensionValue", "nonsense");
		SwingUtilities.invokeLater(() -> button(wizard, "Hinzufügen").doClick());
		assertEquals(
			"<html><body width='420'>„nonsense“ ist kein brauchbarer Wert für Schlüsselverwendung"
				+ " - erwartet wird digitalSignature,keyCertSign,cRLSign</body></html>",
			whatIsSaidAndClosed("Diese Erweiterung lässt sich nicht erstellen"));

		type("txtExtensionId", "");
		SwingUtilities.invokeLater(() -> button(wizard, "Hinzufügen").doClick());
		assertEquals(
			"<html><body width='420'>eine Erweiterung braucht eine Objekt-ID</body></html>",
			whatIsSaidAndClosed("Diese Erweiterung lässt sich nicht erstellen"));
	}

	@Test
	@DisplayName("the menu item, the title, the summary and a refused file name are German")
	void theCertificatePlugin_speaksGerman() throws Exception
	{
		for (int step = 0; step < STEPS_BEFORE_THE_REVIEW; step++)
		{
			next();
		}

		String preview = text(wizard, "txtPreview");
		assertEquals(List.of(), List
			.of("Antragsteller: ", "Aussteller: ", "Seriennummer: ", "Gültig ab: ", "Gültig bis: ",
				"Signaturalgorithmus: ", "Algorithmus des öffentlichen Schlüssels: ")
			.stream().filter(label -> !preview.contains(label)).toList(), "missing in " + preview);

		File taken = new File(text(wizard, "txtSaveDirectory"), text(wizard, "txtFileName"));
		Files.writeString(taken.toPath(), "already there", StandardCharsets.UTF_8);
		// not waited for: the click blocks the event thread until the dialog it opens is answered
		SwingUtilities.invokeLater(() -> button(wizard, "Fertigstellen").doClick());
		String said = whatIsSaidAndClosed("Zertifikat nicht erstellt");
		assertTrue(said.contains(
			"Das Zertifikat konnte nicht erstellt werden: „" + taken.getName() + "“ gibt es schon"),
			said);
	}

	@AfterEach
	void closeTheWizard()
	{
		GuiActionRunner.execute(() -> wizard.target().dispose());
		robot.waitForIdle();
	}

	private void next()
	{
		GuiActionRunner.execute(() -> button(wizard, "Weiter").doClick());
		robot.waitForIdle();
	}

	private void assertStep(final String... texts)
	{
		assertEquals(List.of(), ShownTexts.missingIn(wizard.target(), texts));
		assertEquals(List.of(), CutOffContent.onceLaidOut(wizard.target()));
	}

	private void type(final String name, final String text)
	{
		GuiActionRunner.execute(() -> robot.finder()
			.findByName(wizard.target(), name, JTextComponent.class).setText(text));
	}

	/** What the message with this title says, which is closed afterwards */
	private String whatIsSaidAndClosed(final String title)
	{
		DialogFixture message = application.findDialogWithTitle(title);
		String said = GuiActionRunner.execute(() -> String
			.valueOf(robot.finder().findByType(message.target(), JOptionPane.class).getMessage()));
		message.close();
		robot.waitForIdle();
		return said;
	}

	private JButton button(final DialogFixture wizard, final String text)
	{
		return (JButton)robot.finder().find(wizard.target(), JButtonMatcher.withText(text));
	}

	private String text(final DialogFixture wizard, final String name)
	{
		return GuiActionRunner.execute(() -> ((JTextComponent)robot.finder().find(wizard.target(),
			component -> name.equals(component.getName()))).getText());
	}
}
