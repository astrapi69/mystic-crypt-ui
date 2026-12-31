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

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;

import io.github.astrapi69.crypt.api.algorithm.SunJCEAlgorithm;
import io.github.astrapi69.crypt.api.algorithm.compound.CompoundAlgorithm;
import io.github.astrapi69.crypt.data.model.CryptModel;
import io.github.astrapi69.mystic.crypt.file.PBEFileDecryptor;
import io.github.astrapi69.mystic.crypt.pw.PassphraseEnvelope;
import io.github.astrapi69.mystic.crypt.secret.SecretBuffers;

/**
 * The on-disk format of a database that is protected by a master password alone, without a key
 * file, and from format 9.0 on also the password layer inside the envelope of a key file (#866).
 * <p>
 * A file written today looks like this:
 *
 * <pre>
 * "MCRDB2"      6 bytes   the marker that says which format follows
 * salt         16 bytes   drawn fresh for every single save
 * iterations    4 bytes   how much work the key derivation costs, big endian
 * payload                 AES-GCM, key-committing, over the xml or the container of format 9.0
 * </pre>
 *
 * The key is derived from the master password with PBKDF2-HMAC-SHA256 over that salt and that many
 * iterations. Marker, salt and iteration count are fed to the cipher as associated data, so none of
 * them can be changed without the file failing to open.
 * <p>
 * Three things follow from this. A wrong password fails as a wrong password, immediately and
 * always, because AES-GCM checks its tag - it can no longer hand out plausible looking rubbish. A
 * file that was tampered with fails to open instead of opening with changed content. And the cost
 * of the key derivation is written into the file, so it can be raised later without making today's
 * files unreadable.
 * <p>
 * <b>Why this exists.</b> Until now this file was encrypted with {@code PBEWithMD5AndDES}, with
 * {@link CompoundAlgorithm#SALT} as its salt and {@link CompoundAlgorithm#ITERATIONCOUNT}, which is
 * 19, as its iteration count. That salt is a constant inside a library published on Maven Central,
 * so it was the same eight bytes on every installation in the world - which is exactly what a salt
 * must never be, because one precomputation then works against everybody's file. Together with a 56
 * bit cipher and 19 iterations there was very little standing between the file and whoever holds
 * it, and because that cipher authenticates nothing, a wrong password produced rubbish rather than
 * an error.
 * <p>
 * Files in the old format are still read, and the next save writes them in the new one, so a
 * database migrates by being used. There is deliberately no way to write the old format again.
 */
public final class PasswordVaultFormat
{

	/** The marker at the start of a file in the current format */
	public static final byte[] MAGIC = "MCRDB2".getBytes(StandardCharsets.US_ASCII);

	/** The length of the salt that goes into the key derivation */
	public static final int SALT_LENGTH = PassphraseEnvelope.SALT_LENGTH;

	/** How many rounds the key derivation costs for a file written today */
	public static final int ITERATIONS = PassphraseEnvelope.ITERATIONS;

	private PasswordVaultFormat()
	{
	}

	/**
	 * Whether the given file content is in the current format
	 *
	 * @param fileContent
	 *            the bytes of the file
	 * @return true if the marker is there
	 */
	public static boolean isCurrentFormat(final byte[] fileContent)
	{
		return PassphraseEnvelope.hasMagic(fileContent, MAGIC);
	}

	/**
	 * Whether the given file is in the current format, which its first bytes say
	 *
	 * @param applicationFile
	 *            the database file
	 * @return true if the marker is there
	 * @throws IOException
	 *             if the file cannot be read
	 */
	static boolean isInCurrentFormat(final File applicationFile) throws IOException
	{
		try (InputStream content = Files.newInputStream(applicationFile.toPath()))
		{
			return isCurrentFormat(content.readNBytes(MAGIC.length));
		}
	}

	/**
	 * Derives the key a file is encrypted with
	 *
	 * @param password
	 *            the master password
	 * @param salt
	 *            the salt of that file
	 * @param iterations
	 *            the iteration count of that file
	 * @return the derived key
	 * @throws Exception
	 *             if the key cannot be derived
	 */
	public static SecretKey deriveKey(final String password, final byte[] salt,
		final int iterations) throws Exception
	{
		return PassphraseEnvelope.deriveKey(password, salt, iterations);
	}

	/**
	 * Encrypts the given xml with the master password
	 *
	 * @param xml
	 *            the xml of the database
	 * @param password
	 *            the master password
	 * @return the bytes to write, header included
	 * @throws Exception
	 *             if encrypting fails
	 */
	public static byte[] encrypt(final String xml, final String password) throws Exception
	{
		return PassphraseEnvelope.encrypt(MAGIC, xml.getBytes(StandardCharsets.UTF_8), password);
	}

	/**
	 * Encrypts the given xml with the master password, with neither of the two held as a
	 * {@link String} (#294). Both arrays are read, not modified, and both stay the caller's to
	 * overwrite; what this method allocates in between it overwrites itself
	 *
	 * @param xml
	 *            the xml of the database
	 * @param password
	 *            the master password
	 * @return the bytes to write, header included
	 * @throws Exception
	 *             if encrypting fails
	 */
	public static byte[] encrypt(final char[] xml, final char[] password) throws Exception
	{
		byte[] plaintext = SecretBuffers.toUtf8(xml);
		try
		{
			return PassphraseEnvelope.encrypt(MAGIC, plaintext, password);
		}
		finally
		{
			SecretBuffers.wipe(plaintext);
		}
	}

	/**
	 * Reads a database file that is protected by a master password, in whichever of the two formats
	 * it happens to be in
	 *
	 * @param applicationFile
	 *            the database file
	 * @param password
	 *            the master password
	 * @return the xml of the database
	 * @throws Exception
	 *             if the password is wrong, the file was tampered with, or it cannot be read
	 */
	public static String decrypt(final File applicationFile, final String password) throws Exception
	{
		byte[] fileContent = Files.readAllBytes(applicationFile.toPath());
		if (!isCurrentFormat(fileContent))
		{
			return decryptLegacy(applicationFile, password);
		}
		return new String(PassphraseEnvelope.decrypt(MAGIC, fileContent, password),
			StandardCharsets.UTF_8);
	}

	/**
	 * Reads a database file that is protected by a master password, with neither the password nor
	 * the xml held as a {@link String} (#294)
	 *
	 * @param applicationFile
	 *            the database file
	 * @param password
	 *            the master password; read, not modified
	 * @return the xml of the database, in an array the caller owns and is expected to overwrite
	 * @throws Exception
	 *             if the password is wrong, the file was tampered with, or it cannot be read
	 */
	public static char[] decrypt(final File applicationFile, final char[] password) throws Exception
	{
		if (!isInCurrentFormat(applicationFile))
		{
			return decryptLegacy(applicationFile, password);
		}
		byte[] plaintext = decryptContent(applicationFile, password);
		try
		{
			return SecretBuffers.fromUtf8(plaintext);
		}
		finally
		{
			SecretBuffers.wipe(plaintext);
		}
	}

	/**
	 * Decrypts a file in the current format to the bytes it holds: the xml of the database, or the
	 * container of format 9.0 (#866)
	 *
	 * @param applicationFile
	 *            the database file, which starts with the marker
	 * @param password
	 *            the master password; read, not modified
	 * @return the content, in an array the caller owns and is expected to overwrite
	 * @throws IOException
	 *             if the file cannot be read
	 * @throws GeneralSecurityException
	 *             if the password is wrong or the file was tampered with
	 */
	static byte[] decryptContent(final File applicationFile, final char[] password)
		throws IOException, GeneralSecurityException
	{
		return decryptContent(Files.readAllBytes(applicationFile.toPath()), password);
	}

	/**
	 * Decrypts bytes in the current format to what they hold: those of a file, or the password
	 * layer that a database of format 9.0 with a password and a key file has inside the envelope of
	 * the key file (#866)
	 *
	 * @param encryptedBytes
	 *            the bytes, which start with the marker
	 * @param password
	 *            the master password; read, not modified
	 * @return the content, in an array the caller owns and is expected to overwrite
	 * @throws GeneralSecurityException
	 *             if the password is wrong or the bytes were tampered with
	 */
	static byte[] decryptContent(final byte[] encryptedBytes, final char[] password)
		throws GeneralSecurityException
	{
		return PassphraseEnvelope.decrypt(MAGIC, encryptedBytes, password);
	}

	/**
	 * Reads a file written before the format carried a marker, for a caller holding the password as
	 * characters.
	 * <p>
	 * This path keeps one {@link String} of the password and one of the xml, and cannot do
	 * otherwise from here: the decryptor is keyed by a {@code CryptModel<Cipher, String, String>}
	 * and both it and the reader are library types (#294, architecture.md). It is walked at most
	 * once per database - the next save writes the current format - which is the reason it is
	 * accepted rather than worked around
	 *
	 * @param applicationFile
	 *            the database file
	 * @param password
	 *            the master password; read, not modified
	 * @return the xml of the database, in an array the caller owns and is expected to overwrite
	 * @throws Exception
	 *             if the file cannot be read
	 */
	public static char[] decryptLegacy(final File applicationFile, final char[] password)
		throws Exception
	{
		return decryptLegacy(applicationFile, new String(password)).toCharArray();
	}

	/**
	 * Reads a file written before the format carried a marker: {@code PBEWithMD5AndDES} with the
	 * fixed salt and iteration count that every installation shared
	 *
	 * @param applicationFile
	 *            the database file
	 * @param password
	 *            the master password
	 * @return the xml of the database
	 * @throws Exception
	 *             if the file cannot be read
	 */
	public static String decryptLegacy(final File applicationFile, final String password)
		throws Exception
	{
		return decryptLegacy(Files.readAllBytes(applicationFile.toPath()), password);
	}

	/**
	 * Decrypts bytes in the format before the marker: {@code PBEWithMD5AndDES} with the fixed salt
	 * and iteration count that every installation shared. Besides the files of that time, 8 wrote
	 * the password layer of a database with a password and a key file this way (#650)
	 *
	 * @param encryptedBytes
	 *            the encrypted bytes
	 * @param password
	 *            the master password
	 * @return the decrypted text
	 * @throws Exception
	 *             if the bytes cannot be decrypted
	 */
	public static String decryptLegacy(final byte[] encryptedBytes, final String password)
		throws Exception
	{
		// salt and iteration count MUST be pinned exactly as they were when the file was written:
		// without them the decryptor draws its own random salt, which can never match
		CryptModel<Cipher, String, String> legacyModel = CryptModel
			.<Cipher, String, String> builder().key(password)
			.algorithm(SunJCEAlgorithm.PBEWithMD5AndDES).salt(CompoundAlgorithm.SALT)
			.iterationCount(CompoundAlgorithm.ITERATIONCOUNT).build();
		// PBEFileDecryptor is file-in/file-out by design - what is actually used here is its
		// constructor's side effect: AbstractCryptor.onInitialize derives the key from the model
		// above and calls newCipher(...), which sets a fully initialized, DECRYPT_MODE Cipher back
		// onto legacyModel. This constructs it purely for that, and never calls decrypt(File) on
		// it - the previous version did, and that call writes the WHOLE decrypted database next to
		// the encrypted one under a ".decrypted" name before deleting it again. Deleting is not
		// wiping: the blocks stay on the medium until something else reuses them, and a password
		// database is not a file that should ever have touched the disk unencrypted (#353)
		new PBEFileDecryptor(legacyModel);
		byte[] decryptedBytes = legacyModel.getCipher().doFinal(encryptedBytes);
		return new String(decryptedBytes, StandardCharsets.UTF_8);
	}
}
