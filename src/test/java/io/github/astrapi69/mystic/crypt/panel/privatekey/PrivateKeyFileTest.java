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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.PrivateKey;
import java.security.Security;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.crypt.data.key.reader.PrivateKeyReader;

/**
 * What {@link PrivateKeyFile} writes for the "New private key" dialog, read back from the disk
 */
class PrivateKeyFileTest
{

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	private static void assertAFileOfItsOwner(final File file) throws Exception
	{
		assumeTrue(file.toPath().getFileSystem().supportedFileAttributeViews().contains("posix"),
			"the file system knows no POSIX permissions");
		assertEquals("rw-------",
			PosixFilePermissions.toString(Files.getPosixFilePermissions(file.toPath())));
	}

	@Test
	@DisplayName("a key goes into a file of its owner, in a directory that is created for it")
	void write_createsAFileOfItsOwner_inADirectoryThatIsMissing(@TempDir final File directory)
		throws Exception
	{
		PrivateKey privateKey = KeyPairFactory.newKeyPair("RSA").getPrivate();
		File file = new File(new File(directory, "keys"), "private.pem");

		PrivateKeyFile.write(KeyModelExtensions.toKeyModel(privateKey), file);

		assertEquals(privateKey, PrivateKeyReader.readPemPrivateKey(file));
		assertAFileOfItsOwner(file);
	}

	@Test
	@DisplayName("a key takes the place of the file that was there, with a file of its owner")
	void write_replacesTheFileThatWasThere(@TempDir final File directory) throws Exception
	{
		PrivateKey privateKey = KeyPairFactory.newKeyPair("RSA").getPrivate();
		File file = new File(directory, "private.pem");
		Files.writeString(file.toPath(), "the previous key, longer than the new one ".repeat(200));

		PrivateKeyFile.write(KeyModelExtensions.toKeyModel(privateKey), file);

		assertEquals(privateKey, PrivateKeyReader.readPemPrivateKey(file));
		assertAFileOfItsOwner(file);
	}

	@Test
	@DisplayName("a key that cannot be restored leaves the file that was there alone")
	void write_leavesTheFileAlone_whenTheKeyCannotBeRestored(@TempDir final File directory)
		throws Exception
	{
		File file = new File(directory, "private.pem");
		Files.writeString(file.toPath(), "the previous key");

		assertThrows(Exception.class, () -> PrivateKeyFile.write(null, file));

		assertEquals("the previous key", Files.readString(file.toPath()));
	}
}
