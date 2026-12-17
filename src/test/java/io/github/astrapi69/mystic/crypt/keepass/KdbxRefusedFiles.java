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
package io.github.astrapi69.mystic.crypt.keepass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.linguafranca.pwdb.format.KdbxCredentials;
import org.linguafranca.pwdb.format.KdbxHeader;
import org.linguafranca.pwdb.format.KdbxSerializer;
import org.linguafranca.pwdb.format.KdbxStreamFormat;
import org.linguafranca.pwdb.kdbx.jackson.KdbxDatabase;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * KeePass files the library refuses, each made at test runtime with a password made up per run
 * (#1005): a file written by the library, then changed in the one place the refusal is about
 */
final class KdbxRefusedFiles
{

	/** KeePassXC's Argon2id, which the library does not know */
	static final UUID ARGON2ID = UUID.fromString("9E298B19-56DB-4773-B23D-FC3EC6F0A1E6");

	/** The AES key derivation as KeePassXC writes it in KDBX 4, which the library does not know */
	static final UUID AES_KDF_KDBX4 = UUID.fromString("7C02BB82-79A7-4AC0-927D-114A00648238");

	/** Twofish, which the library does not know */
	static final UUID TWOFISH = UUID.fromString("AD68F29F-576F-4BB9-A36A-D47AF965346C");

	/** The key derivation the library writes into a KDBX 4 file */
	static final UUID ARGON2D = UUID.fromString("EF636DDF-8C29-444B-91F7-A9A403E30A0C");

	/** The cipher the library writes into a file */
	static final UUID AES256 = UUID.fromString("31C1F2E6-BF71-4350-BE58-05216AFC5AFF");

	private static final int KDBX_3 = 3;

	private static final int KDBX_4 = 4;

	private KdbxRefusedFiles()
	{
	}

	/** A file to import and the credentials it is imported with */
	record Attempt(File file, KdbxCredentials credentials) {
	}

	/** Makes one refused file in the given directory */
	interface Maker
	{
		Attempt make(Path directory) throws Exception;
	}

	static KdbxCredentials credentials(final String password) throws Exception
	{
		return KeePassCredentials.of(password.toCharArray(), null);
	}

	/** The file is KDBX 3.1 or 4, and the credentials are not the ones it was written with */
	static Attempt wrongPassword(final Path directory, final int version) throws Exception
	{
		File file = write(directory, version, TestPasswords.throwaway());
		return new Attempt(file, credentials(TestPasswords.throwaway()));
	}

	/** A KDBX file whose outer header names the given cipher, opened with its own password */
	static Attempt withCipher(final Path directory, final int version, final UUID cipher)
		throws Exception
	{
		return patched(directory, version, AES256, cipher);
	}

	/**
	 * A KDBX 4 file whose outer header names the given key derivation, opened with its own password
	 */
	static Attempt withKeyDerivation(final Path directory, final UUID keyDerivation)
		throws Exception
	{
		return patched(directory, KDBX_4, ARGON2D, keyDerivation);
	}

	/**
	 * A KDBX 3.1 file whose Meta holds an element of the given name that the library does not know,
	 * opened with its own password
	 */
	static Attempt withAnUnknownElement(final Path directory, final String element) throws Exception
	{
		String password = TestPasswords.throwaway();
		KdbxCredentials credentials = credentials(password);
		File written = write(directory, KDBX_3, password);
		KdbxHeader header = new KdbxHeader();
		String xml;
		try (InputStream in = new FileInputStream(written);
			InputStream plain = KdbxSerializer.createUnencryptedInputStream(credentials, header,
				in))
		{
			xml = new String(plain.readAllBytes(), StandardCharsets.UTF_8);
		}
		assertTrue(xml.contains("<Meta>"), "the library wrote a Meta element");
		File file = directory.resolve("unknown-element.kdbx").toFile();
		try (OutputStream out = new FileOutputStream(file);
			OutputStream encrypted = KdbxSerializer.createEncryptedOutputStream(credentials, header,
				out))
		{
			encrypted.write(xml.replace("<Meta>", "<Meta><" + element + ">1</" + element + ">")
				.getBytes(StandardCharsets.UTF_8));
		}
		return new Attempt(file, credentials);
	}

	/** What the library does with the file: the refusal it ends with */
	static Exception refusalOf(final Attempt attempt)
	{
		try (InputStream in = new FileInputStream(attempt.file()))
		{
			KdbxDatabase.read(attempt.credentials(), in);
		}
		catch (Exception refusal)
		{
			return refusal;
		}
		throw new AssertionError("the library read a file that it was to refuse");
	}

	static File write(final Path directory, final int version, final String password)
		throws Exception
	{
		KdbxDatabase database = new KdbxDatabase();
		database.setName("refused");
		database.getRootGroup().addEntry(database.newEntry("an entry"));
		File file = Files.createTempFile(directory, "refused-", ".kdbx").toFile();
		try (OutputStream out = new FileOutputStream(file))
		{
			database.write(new KdbxStreamFormat(new KdbxHeader(version)), credentials(password),
				out);
		}
		return file;
	}

	private static Attempt patched(final Path directory, final int version, final UUID written,
		final UUID replacement) throws Exception
	{
		String password = TestPasswords.throwaway();
		File file = write(directory, version, password);
		byte[] bytes = Files.readAllBytes(file.toPath());
		byte[] from = bytesOf(written);
		int at = indexOf(bytes, from);
		assertTrue(at >= 0, "the file names " + written + " in its outer header");
		System.arraycopy(bytesOf(replacement), 0, bytes, at, from.length);
		Files.write(file.toPath(), bytes);
		assertEquals(bytes.length, file.length());
		return new Attempt(file, credentials(password));
	}

	static byte[] bytesOf(final UUID uuid)
	{
		return ByteBuffer.allocate(16).putLong(uuid.getMostSignificantBits())
			.putLong(uuid.getLeastSignificantBits()).array();
	}

	private static int indexOf(final byte[] bytes, final byte[] pattern)
	{
		for (int start = 0; start <= bytes.length - pattern.length; start++)
		{
			if (java.util.Arrays.equals(bytes, start, start + pattern.length, pattern, 0,
				pattern.length))
			{
				return start;
			}
		}
		return -1;
	}
}
