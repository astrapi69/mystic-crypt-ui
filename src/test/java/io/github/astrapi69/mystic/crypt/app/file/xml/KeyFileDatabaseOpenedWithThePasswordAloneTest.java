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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

import javax.crypto.IllegalBlockSizeException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * A database that needs its key file, opened with the master password alone, through the sign-in's
 * password path (#1188, #1005). The fixtures are the ones 7.2, 7.3, 8 and 8.1.1 wrote with a key
 * file, alone and with a password; their outer layer is the key file's, a serialized envelope whose
 * length is no multiple of the cipher's block size, so the password path meets the block size
 * before anything else.
 */
class KeyFileDatabaseOpenedWithThePasswordAloneTest
{

	private static final String NOT_A_DATABASE = "This file is not a database this application can open. It was not opened, and the file is unchanged.";

	@ParameterizedTest(name = "{0}, opened with a password alone: refused as the sign-in refuses it today")
	@ValueSource(strings = { "7.2-key-file", "7.2-password-and-key-file", "7.3-key-file",
			"7.3-password-and-key-file", "8-key-file", "8-password-and-key-file", "8.1.1-key-file",
			"8.1.1-password-and-key-file" })
	@DisplayName("a database that needs its key file, opened with the password alone, is refused")
	void aKeyFileDatabase_openedWithThePasswordAlone_isRefused(final String fixture,
		@TempDir final File directory) throws IOException
	{
		File vault = copyOf(fixture, directory);

		SignInRefusedException refused = SampleVaults.refusalOf(vault,
			TestPasswords.throwaway().toCharArray());

		assertNotNull(refused.getCause());
		assertTrue(refused.getMessage().endsWith("<p>" + NOT_A_DATABASE), refused.getMessage());
		assertTrue(hasInItsChain(refused, IllegalBlockSizeException.class),
			"the password path meets the block size first: " + refused.getCause());
	}

	private static boolean hasInItsChain(final Throwable failure, final Class<?> type)
	{
		for (Throwable cause = failure; cause != null; cause = cause.getCause())
		{
			if (type.isInstance(cause))
			{
				return true;
			}
		}
		return false;
	}

	private static File copyOf(final String fixture, final File directory) throws IOException
	{
		File copy = new File(directory, "vault-" + fixture + ".mcrdb");
		try (InputStream in = KeyFileDatabaseOpenedWithThePasswordAloneTest.class
			.getResourceAsStream("/compat/vaults/vault-" + fixture + ".mcrdb"))
		{
			assertTrue(in != null, "the fixture " + fixture + " is on the class path");
			Files.copy(in, copy.toPath());
		}
		return copy;
	}
}
