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
package io.github.astrapi69.mystic.crypt.panel.signin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The folder a file dialog starts in when a database is known (#1613).
 */
class DatabaseFileChoiceTest
{

	private static final File DOCUMENTS = new File("documents");

	@TempDir
	Path databases;

	@Test
	@DisplayName("the dialog starts beside the database, whether the file is still there or not")
	void folderOf_isTheFolderOfTheDatabase()
	{
		String database = databases.resolve("gone.mcrdb").toString();

		assertEquals(databases.toFile(), DatabaseFileChoice.folderOf(database, DOCUMENTS));
	}

	@Test
	@DisplayName("a folder that is gone is not suggested")
	void folderOf_isTheOtherFolder_whenItsFolderIsGone()
	{
		String database = databases.resolve("gone/gone.mcrdb").toString();

		assertEquals(DOCUMENTS, DatabaseFileChoice.folderOf(database, DOCUMENTS));
	}

	@ParameterizedTest(name = "\"{0}\"")
	@NullSource
	@ValueSource(strings = { "", " ", "/" })
	@DisplayName("without a database it is the other folder")
	void folderOf_isTheOtherFolder_withoutADatabase(final String databasePath)
	{
		assertEquals(DOCUMENTS, DatabaseFileChoice.folderOf(databasePath, DOCUMENTS));
	}
}
