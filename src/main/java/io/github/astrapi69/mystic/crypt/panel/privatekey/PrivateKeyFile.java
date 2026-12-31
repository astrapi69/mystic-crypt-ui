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
package io.github.astrapi69.mystic.crypt.panel.privatekey;

import java.io.File;
import java.security.PrivateKey;

import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.crypt.data.model.KeyModel;
import io.github.astrapi69.file.create.DirectoryFactory;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnersFile;

/**
 * Writes a generated private key as a PEM file
 */
final class PrivateKeyFile
{

	private PrivateKeyFile()
	{
	}

	/**
	 * Writes the key into a new file, in place of one that is there; whether that one may go was
	 * asked before. The key is restored first, so one that cannot be leaves the old file alone
	 *
	 * @param privateKeyInfo
	 *            the key to write
	 * @param file
	 *            the file, whose directory is created when it is missing
	 * @throws Exception
	 *             if the key cannot be restored or the file cannot be written
	 */
	static void write(final KeyModel privateKeyInfo, final File file) throws Exception
	{
		PrivateKey privateKey = KeyModelExtensions.toPrivateKey(privateKeyInfo);
		DirectoryFactory.mkParentDirs(file);
		OwnersFile.replace(file.toPath());
		PrivateKeyWriter.writeInPemFormat(privateKey, file);
	}
}
