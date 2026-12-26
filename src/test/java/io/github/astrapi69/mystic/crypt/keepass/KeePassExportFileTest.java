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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.Security;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.linguafranca.pwdb.format.KdbxCredentials;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The file {@link KeePassExportFile} writes, opened again and looked at on the disk
 */
class KeePassExportFileTest
{

	private static final byte[] THROWAWAY = TestPasswords.throwaway()
		.getBytes(StandardCharsets.UTF_8);

	@TempDir
	private Path directory;

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	private static KdbxDatabase databaseNamed(final String name)
	{
		KdbxDatabase database = new KdbxDatabase();
		database.setName(name);
		return database;
	}

	private static String nameIn(final File file) throws Exception
	{
		try (InputStream inputStream = new FileInputStream(file))
		{
			return KdbxDatabase.read(new KdbxCredentials(THROWAWAY), inputStream).getName();
		}
	}

	private static String permissionsOf(final Path file) throws Exception
	{
		assumeTrue(file.getFileSystem().supportedFileAttributeViews().contains("posix"),
			"the file system knows no POSIX permissions");
		return PosixFilePermissions.toString(Files.getPosixFilePermissions(file));
	}

	@Test
	@DisplayName("an export opens with its credentials and is a file of its owner")
	void write_createsAFileOfItsOwner() throws Exception
	{
		Path file = directory.resolve("export.kdbx");

		KeePassExportFile.write(databaseNamed("exported"), new KdbxCredentials(THROWAWAY),
			file.toFile());

		assertEquals("exported", nameIn(file.toFile()));
		assertEquals("rw-------", permissionsOf(file));
	}

	@Test
	@DisplayName("an export over a file that is there leaves its permissions as they are")
	void write_leavesThePermissionsOfAFileThatIsThere() throws Exception
	{
		Path file = Files.writeString(directory.resolve("export.kdbx"), "what was there");
		permissionsOf(file);
		Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-r-----"));

		KeePassExportFile.write(databaseNamed("exported again"), new KdbxCredentials(THROWAWAY),
			file.toFile());

		assertEquals("exported again", nameIn(file.toFile()));
		assertEquals("rw-r-----", permissionsOf(file));
	}
}
