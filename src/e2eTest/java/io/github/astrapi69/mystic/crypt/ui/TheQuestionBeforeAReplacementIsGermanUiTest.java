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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Window;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

import javax.swing.JOptionPane;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The question every save asks before it replaces a file, in a German run (#150), asked here by the
 * export to KeePass
 */
class TheQuestionBeforeAReplacementIsGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String QUESTION = "Die vorhandene Datei ersetzen?";

	private static final byte[] WHAT_WAS_THERE = "the KeePass database of somebody"
		.getBytes(StandardCharsets.UTF_8);

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@Test
	@DisplayName("the question has a German title, text and buttons that fit, and Nein leaves the file")
	void theQuestion_isAskedInGerman() throws Exception
	{
		File databaseFile = new File(tempHome, "german-export-over.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		File existing = new File(tempHome, "meine.kdbx");
		Files.write(existing.toPath(), WHAT_WAS_THERE);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);

		application.confirmTheKeePassExport(existing, TestPasswords.throwaway());

		Window question = application.findDialogWithTitle(QUESTION).target();
		assertEquals(
			"<html><body><div>Die Datei 'meine.kdbx' gibt es schon.</div>"
				+ "<div>Soll sie ersetzt werden?</div></body></html>",
			GuiActionRunner.execute(
				() -> robot.finder().findByType(question, JOptionPane.class).getMessage()));
		assertEquals(List.of(), ShownTexts.missingIn(question, "Ja", "Nein"),
			() -> "missing among " + ShownTexts.in(question));
		assertEquals(List.of(), CutOffContent.onceLaidOut(question));
		application.answerTheQuestion(QUESTION, "Nein");
		assertArrayEquals(WHAT_WAS_THERE, Files.readAllBytes(existing.toPath()));
	}
}
