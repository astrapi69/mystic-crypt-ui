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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import org.bouncycastle.openpgp.api.OpenPGPImplementation;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.OpenPGPKey.OpenPGPSecretKey;
import org.bouncycastle.openpgp.api.OpenPGPKeyReader;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPImplementation;

import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * What a file with secret keys holds, read without a passphrase: which keys, what they are for, and
 * which of them have their secret part in it. Nothing is decrypted here
 *
 * @param keys
 *            the keys, each primary key before its subkeys
 * @param message
 *            the line that says how many there are, or why none could be read
 */
public record SecretKeysInFile(List<SecretKeyInFile> keys, String message) {

	/** The most a key file is read with, as the library reads one */
	private static final long MAXIMUM_FILE_SIZE = 1024L * 1024L;

	private static final HexFormat UPPER_CASE_HEX = HexFormat.of().withUpperCase();

	/**
	 * Keeps a copy of the list
	 *
	 * @param keys
	 *            the keys
	 * @param message
	 *            the line about them
	 */
	public SecretKeysInFile {
		keys = List.copyOf(keys);
	}

	/**
	 * Reads the keys of a file
	 *
	 * @param fileAsTyped
	 *            the file as typed or chosen; blank reads nothing
	 * @return what to show
	 */
	static SecretKeysInFile in(final String fileAsTyped)
	{
		if (fileAsTyped.isBlank())
		{
			return new SecretKeysInFile(List.of(), ReleaseKeyMessages.getString(
				"releasekey.copy.keys.unnamed", "No file read yet: name a file with secret keys"));
		}
		String typed = fileAsTyped.trim();
		try
		{
			List<SecretKeyInFile> keys = keysOf(Path.of(typed));
			return new SecretKeysInFile(keys,
				String.format(
					ReleaseKeyMessages.getString("releasekey.copy.keys.found",
						"%d key(s) in the file, %d with the secret part"),
					keys.size(), keys.stream().filter(SecretKeyInFile::secretHere).count()));
		}
		catch (InvalidPathException noPath)
		{
			return unreadable(typed, noPath.getReason());
		}
		catch (IOException | RuntimeException failure)
		{
			// the parser meets bytes somebody else wrote and throws unchecked exceptions on some of
			// them; the file can then not be read, which is all there is to say
			return unreadable(typed, KeyAnswerText.reasonOf(failure));
		}
	}

	private static SecretKeysInFile unreadable(final String typed, final String reason)
	{
		return new SecretKeysInFile(List.of(),
			String.format(ReleaseKeyMessages.getString("releasekey.copy.keys.unreadable",
				"Could not read %s: %s"), PrintableText.neutralize(typed), reason));
	}

	private static List<SecretKeyInFile> keysOf(final Path file) throws IOException
	{
		if (!Files.isRegularFile(file))
		{
			throw new IOException(
				ReleaseKeyMessages.getString("releasekey.copy.keys.no.file", "it is no file"));
		}
		if (Files.size(file) > MAXIMUM_FILE_SIZE)
		{
			throw new IOException(ReleaseKeyMessages.getString("releasekey.copy.keys.too.large",
				"it is too large for a file of keys"));
		}
		OpenPGPImplementation implementation = new BcOpenPGPImplementation();
		List<SecretKeyInFile> keys = new OpenPGPKeyReader(implementation, implementation.policy())
			.parseKeysOrCertificates(Files.readAllBytes(file)).stream()
			.filter(OpenPGPKey.class::isInstance).map(OpenPGPKey.class::cast)
			.flatMap(key -> keysOf(key).stream()).toList();
		if (keys.isEmpty())
		{
			throw new IOException(ReleaseKeyMessages.getString("releasekey.copy.keys.none",
				"it holds no OpenPGP secret key"));
		}
		return keys;
	}

	private static List<SecretKeyInFile> keysOf(final OpenPGPKey key)
	{
		String primaryKey = UPPER_CASE_HEX.formatHex(key.getFingerprint());
		Date now = new Date();
		List<SecretKeyInFile> keys = new ArrayList<>();
		for (OpenPGPSecretKey secretKey : key.getSecretKeys().values())
		{
			keys.add(new SecretKeyInFile(
				UPPER_CASE_HEX.formatHex(secretKey.getPGPPublicKey().getFingerprint()), primaryKey,
				usageOf(secretKey, now), Optional.ofNullable(secretKey.getKeyExpirationDate())
					.map(Date::toInstant).orElse(null),
				!secretKey.getPGPSecretKey().isPrivateKeyEmpty()));
		}
		return keys;
	}

	/**
	 * In the letters and the order of gpg, and none for a key that has expired or is revoked: its
	 * flags still say what it was made for
	 */
	private static String usageOf(final OpenPGPSecretKey key, final Date now)
	{
		if (!key.isBoundAt(now))
		{
			return "";
		}
		return (key.isSigningKey(now) ? "S" : "") + (key.isCertificationKey(now) ? "C" : "")
			+ (key.isEncryptionKey(now) ? "E" : "");
	}
}
