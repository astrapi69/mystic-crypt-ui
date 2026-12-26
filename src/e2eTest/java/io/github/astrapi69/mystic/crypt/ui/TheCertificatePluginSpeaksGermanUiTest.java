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

import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * What the certificate plugin itself says in a German run (#150): its menu item, the title of the
 * wizard, the summary on the last step and the refusal of a file that is already there. The steps
 * of the wizard are panels of the application, not of the plugin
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

	@Test
	@DisplayName("the menu item, the title, the summary and a refused file name are German")
	void theCertificatePlugin_speaksGerman() throws Exception
	{
		installPluginRequiringItBuilt(CERTIFICATE_ZIP);
		File databaseFile = new File(tempHome, "german-certificate.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();

		DialogFixture wizard = application.openCertificateWizard("Zertifikat erstellen...",
			"Zertifikat erstellen");
		for (int step = 0; step < STEPS_BEFORE_THE_REVIEW; step++)
		{
			GuiActionRunner.execute(() -> button(wizard, "Next").doClick());
			robot.waitForIdle();
		}

		String preview = text(wizard, "txtPreview");
		assertEquals(List.of(), List
			.of("Antragsteller: ", "Aussteller: ", "Seriennummer: ", "Gültig ab: ", "Gültig bis: ",
				"Signaturalgorithmus: ", "Algorithmus des öffentlichen Schlüssels: ")
			.stream().filter(label -> !preview.contains(label)).toList(), "missing in " + preview);

		File taken = new File(text(wizard, "txtSaveDirectory"), text(wizard, "txtFileName"));
		Files.writeString(taken.toPath(), "already there", StandardCharsets.UTF_8);
		// not waited for: the click blocks the event thread until the dialog it opens is answered
		SwingUtilities.invokeLater(() -> button(wizard, "Finish").doClick());
		DialogFixture refusal = application.findDialogWithTitle("Zertifikat nicht erstellt");
		String said = GuiActionRunner.execute(() -> String
			.valueOf(robot.finder().findByType(refusal.target(), JOptionPane.class).getMessage()));
		assertTrue(said.contains(
			"Das Zertifikat konnte nicht erstellt werden: „" + taken.getName() + "“ gibt es schon"),
			said);

		refusal.close();
		robot.waitForIdle();
		GuiActionRunner.execute(() -> wizard.target().dispose());
		robot.waitForIdle();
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
