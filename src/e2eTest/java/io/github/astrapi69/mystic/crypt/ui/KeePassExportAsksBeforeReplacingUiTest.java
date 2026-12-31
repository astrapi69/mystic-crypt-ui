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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.linguafranca.pwdb.format.KdbxCredentials;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.keepass.KeePassDialogTexts;

/**
 * File, Export to KeePass asks before it replaces a file, as the export of selected entries does
 * (#300): the file there may be the KeePass database of the same person
 */
class KeePassExportAsksBeforeReplacingUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String EXPORT_PASSWORD = TestPasswords.throwaway();

	private static final String QUESTION = "Replace the existing file?";

	private static final byte[] WHAT_WAS_THERE = "the KeePass database of somebody"
		.getBytes(StandardCharsets.UTF_8);

	@Test
	@DisplayName("No leaves the file that is there, Yes writes the export in its place")
	void anExistingFile_isReplacedOnlyAfterYes() throws Exception
	{
		File databaseFile = new File(tempHome, "export-over.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		File existing = new File(tempHome, "mine.kdbx");
		Files.write(existing.toPath(), WHAT_WAS_THERE);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);

		application.confirmTheKeePassExport(existing, EXPORT_PASSWORD);
		String question = application.answerTheQuestion(QUESTION, "No");
		assertTrue(question.contains("mine.kdbx"), "the question names the file: " + question);
		assertArrayEquals(WHAT_WAS_THERE, Files.readAllBytes(existing.toPath()),
			"No leaves the file as it was");

		application.confirmTheKeePassExport(existing, EXPORT_PASSWORD);
		application.answerTheQuestion(QUESTION, "Yes");
		application.dismissMessageDialog(KeePassDialogTexts.exportDoneTitle(), 90);
		try (InputStream written = new FileInputStream(existing))
		{
			assertNotNull(KdbxDatabase
				.read(new KdbxCredentials(EXPORT_PASSWORD.getBytes(StandardCharsets.UTF_8)),
					written)
				.getRootGroup(), "Yes writes the export");
		}
	}
}
