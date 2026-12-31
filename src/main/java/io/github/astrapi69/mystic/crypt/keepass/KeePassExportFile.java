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
package io.github.astrapi69.mystic.crypt.keepass;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

import org.linguafranca.pwdb.format.KdbxCredentials;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;

import io.github.astrapi69.mystic.crypt.plugin.api.OwnersFile;

/**
 * Writes a KeePass file, for the export of the whole database and for the one of chosen entries
 */
public final class KeePassExportFile
{

	private KeePassExportFile()
	{
	}

	/**
	 * Writes the database into the file. A file that is there gets the new content and keeps its
	 * permissions; whether it may be overwritten was asked before
	 *
	 * @param database
	 *            the database to write
	 * @param credentials
	 *            what opens the file later
	 * @param file
	 *            the file
	 * @throws IOException
	 *             if the file cannot be created or written
	 */
	public static void write(final KdbxDatabase database, final KdbxCredentials credentials,
		final File file) throws IOException
	{
		OwnersFile.createIfAbsent(file.toPath());
		try (OutputStream outputStream = new FileOutputStream(file))
		{
			database.write(credentials, outputStream);
		}
	}
}
