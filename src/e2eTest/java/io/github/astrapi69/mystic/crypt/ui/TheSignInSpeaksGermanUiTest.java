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
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The first dialogs anybody sees - the sign-in, the one that creates a database and the one that
 * makes its key file - in a German run (#150)
 */
class TheSignInSpeaksGermanUiTest extends AbstractUiTest
{

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@Test
	@DisplayName("the sign-in dialog has German texts that fit, and its tooltips name its buttons")
	void theSignIn_isShownInGerman()
	{
		DialogFixture signIn = launchApplication().dialog();

		assertEquals("Anmeldedaten eingeben", signIn.target().getTitle());
		assertEquals(List.of(),
			ShownTexts.missingIn(signIn.target(), "Hauptschlüssel eingeben", "Datenbankdatei",
				"Durchsuchen...", "Neu...", "Master-Passwort:", "Schlüsseldatei:", "Hilfe", "OK",
				"Abbrechen"));
		assertEquals(List.of(), CutOffContent.onceLaidOut(signIn.target()));
		assertNames(signIn.comboBox("cmbApplicationFile").target().getToolTipText(), "Durchsuchen",
			"Neu...");
		assertNames(signIn.comboBox("cmbKeyFile").target().getToolTipText(), "Durchsuchen");
	}

	@Test
	@DisplayName("the chooser for the file of a new database says in German what it asks for")
	void theChooserOfANewDatabase_isGerman()
	{
		DialogFixture signIn = launchApplication().dialog();
		SwingUtilities.invokeLater(() -> signIn.button("btnNewApplicationFile").target().doClick());
		JFileChooser chooser = JFileChooserFinder.findFileChooser()
			.withTimeout(10, TimeUnit.SECONDS).using(robot).target();

		assertEquals("Datei für die neue Datenbank wählen",
			GuiActionRunner.execute(chooser::getDialogTitle));
		assertEquals("mystic-crypt-Datenbanken (*.mcrdb)",
			GuiActionRunner.execute(() -> chooser.getFileFilter().getDescription()));

		SwingUtilities.invokeLater(chooser::cancelSelection);
	}

	@Test
	@DisplayName("creating a database and its key file is German, and both dialogs hold their texts")
	void creatingADatabase_isShownInGerman()
	{
		CreateMasterKeySteps newDatabase = launchApplication()
			.startNewDatabase(new File(tempHome, "german.mcrdb"));
		DialogFixture dialog = newDatabase.dialog();

		assertEquals("Hauptschlüssel anlegen", dialog.target().getTitle());
		assertEquals(List.of(),
			ShownTexts.missingIn(dialog.target(), "Hauptschlüssel anlegen", "Datenbankdatei",
				"Durchsuchen...", "Master-Passwort:", "Passwort wiederholen:", "Erzeugen",
				"Schlüsseldatei:", "Schlüsseldatei erzeugen...", "Hilfe", "OK", "Abbrechen"));
		assertEquals(List.of(), CutOffContent.onceLaidOut(dialog.target()));
		assertNames(dialog.comboBox("cmbKeyFile").target().getToolTipText(), "Durchsuchen",
			"Schlüsseldatei erzeugen...");

		DialogFixture newKey = newDatabase.checkMasterPassword()
			.typeMasterPasswordWithRepeat(TestPasswords.throwaway()).checkKeyFile()
			.generateAKeyNamed("german.pem");

		assertEquals("Neuen privaten Schlüssel erzeugen", newKey.target().getTitle());
		assertEquals(List.of(),
			ShownTexts.missingIn(newKey.target(), "Schlüssellänge", "Privater Schlüssel",
				"Schlüssel erzeugen", "Schlüssel verwerfen", "Dateiname des privaten Schlüssels",
				"Ordner für den privaten Schlüssel", "Durchsuchen...", "Schlüssel speichern",
				"Abbrechen"));
		assertEquals(List.of(), CutOffContent.onceLaidOut(newKey.target()));
	}

	private static void assertNames(final String tooltip, final String... buttons)
	{
		for (String button : buttons)
		{
			assertTrue(tooltip.contains(button), button + " is not named in: " + tooltip);
		}
	}
}
