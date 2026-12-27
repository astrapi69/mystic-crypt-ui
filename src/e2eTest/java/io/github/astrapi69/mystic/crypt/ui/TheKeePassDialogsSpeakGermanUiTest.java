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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The dialogs that ask for a KeePass file, to import from and to export to, and the file choosers
 * they open, in a German run (#150)
 */
class TheKeePassDialogsSpeakGermanUiTest extends AbstractUiTest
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
	void signIn() throws Exception
	{
		File databaseFile = new File(tempHome, "german-keepass.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
	}

	@Test
	@DisplayName("the import dialog has German texts that fit, and so have its file choosers")
	void theImport_isShownInGerman()
	{
		DialogFixture dialog = application.openTheKeePassImport();

		assertItsTextsAreGerman(dialog);
		assertChooserOf(dialog, "btnFile", "KeePass-Datenbank zum Importieren wählen",
			"KeePass-Dateien (*.kdbx)");
		assertKeyFileChooserOf(dialog);
	}

	@Test
	@DisplayName("the export dialog has German texts that fit, and so have its file choosers")
	void theExport_isShownInGerman()
	{
		DialogFixture dialog = application.openTheKeePassExport();

		assertItsTextsAreGerman(dialog);
		assertChooserOf(dialog, "btnFile", "Datei für den KeePass-Export wählen",
			"KeePass-Dateien (*.kdbx)");
		assertKeyFileChooserOf(dialog);
	}

	private void assertItsTextsAreGerman(final DialogFixture dialog)
	{
		assertEquals(List.of(), ShownTexts.missingIn(dialog.target(), "KeePass-Datei:", "Passwort:",
			"Schlüsseldatei:", "Durchsuchen...", "Abbrechen"));
		assertEquals(List.of("Durchsuchen...", "Durchsuchen..."),
			List.of(dialog.button("btnFile").text(), dialog.button("btnKeyFile").text()));
		assertEquals(List.of(), CutOffContent.onceLaidOut(dialog.target()));
	}

	private void assertKeyFileChooserOf(final DialogFixture dialog)
	{
		GuiActionRunner.execute(() -> dialog.checkBox("cbxKeyFile").target().doClick());
		JFileChooser chooser = chooserOf(dialog, "btnKeyFile");

		assertEquals("Schlüsseldatei der KeePass-Datenbank wählen",
			GuiActionRunner.execute(chooser::getDialogTitle));
		close(chooser);
	}

	private void assertChooserOf(final DialogFixture dialog, final String button,
		final String title, final String filter)
	{
		JFileChooser chooser = chooserOf(dialog, button);

		assertEquals(List.of(title, filter), GuiActionRunner.execute(
			() -> List.of(chooser.getDialogTitle(), chooser.getFileFilter().getDescription())));
		close(chooser);
	}

	private JFileChooser chooserOf(final DialogFixture dialog, final String button)
	{
		SwingUtilities.invokeLater(() -> dialog.button(button).target().doClick());
		return JFileChooserFinder.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot)
			.target();
	}

	private void close(final JFileChooser chooser)
	{
		GuiActionRunner.execute(chooser::cancelSelection);
		robot.waitForIdle();
	}
}
