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
package io.github.astrapi69.mystic.crypt.panel.privatekey;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import javax.crypto.EncryptedPrivateKeyInfo;

import org.bouncycastle.openssl.EncryptionException;
import org.bouncycastle.openssl.PEMException;
import org.bouncycastle.operator.OperatorCreationException;
import org.bouncycastle.pkcs.PKCSException;
import org.bouncycastle.util.io.pem.PemHeader;
import org.bouncycastle.util.io.pem.PemObject;

import io.github.astrapi69.crypt.api.key.PemType;
import io.github.astrapi69.crypt.data.key.PrivateKeyExtensions;
import io.github.astrapi69.crypt.data.key.reader.EncryptedPrivateKeyReader;
import io.github.astrapi69.crypt.data.key.reader.PemObjectReader;
import io.github.astrapi69.crypt.data.key.reader.PrivateKeyReader;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.app.file.TextFiles;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;

/**
 * Reads a private key from a PEM or DER file, with or without a password, and says why when it
 * cannot
 */
public final class PrivateKeyFiles
{

	private static final String ENCRYPTED = "ENCRYPTED";

	private static final String PROC_TYPE = "Proc-Type";

	private PrivateKeyFiles()
	{
	}

	/**
	 * Whether the file holds a private key that only a password opens. Asked before the user is, so
	 * that nobody types a password for a file without a key
	 *
	 * @param file
	 *            the file
	 * @return true if the key is encrypted, false if it is not or if the file holds no key that is
	 * @throws PrivateKeyNotOpenedException
	 *             if the file starts with something else than a private key or cannot be read
	 */
	public static boolean needsPassword(final File file) throws PrivateKeyNotOpenedException
	{
		SecurityProviderSupport.ensureBouncyCastle();
		try
		{
			if (!PrivateKeyReader.isPemFormat(file))
			{
				return isEncryptedKey(Files.readAllBytes(file.toPath()));
			}
			PemObject first = PemObjectReader.getPemObject(file);
			if (!first.getType().endsWith(PemType.PRIVATE_KEY_NAME))
			{
				throw noPrivateKey(file);
			}
			return first.getType().startsWith(ENCRYPTED) || namesEncryption(first.getHeaders());
		}
		catch (IOException unreadable)
		{
			throw unreadable(file, unreadable);
		}
	}

	private static boolean isEncryptedKey(final byte[] der)
	{
		try
		{
			return new EncryptedPrivateKeyInfo(der).getAlgName() != null;
		}
		catch (IOException isSomethingElse)
		{
			return false;
		}
	}

	private static boolean namesEncryption(final List<?> headers)
	{
		return headers.stream().map(PemHeader.class::cast).anyMatch(
			header -> PROC_TYPE.equals(header.getName()) && header.getValue().contains(ENCRYPTED));
	}

	/**
	 * Reads a private key that needs no password
	 *
	 * @param file
	 *            the file, in the PEM or the DER format
	 * @return the private key
	 * @throws PrivateKeyNotOpenedException
	 *             if the file holds no private key or it cannot be read
	 */
	public static PrivateKey read(final File file) throws PrivateKeyNotOpenedException
	{
		SecurityProviderSupport.ensureBouncyCastle();
		PrivateKey privateKey;
		try
		{
			privateKey = PrivateKeyReader.readPrivateKey(file);
		}
		catch (IOException | GeneralSecurityException | RuntimeException unreadable)
		{
			throw unreadable(file, unreadable);
		}
		if (privateKey == null)
		{
			throw noPrivateKey(file);
		}
		return privateKey;
	}

	/**
	 * Reads a private key, and asks for its password only when it has one
	 *
	 * @param file
	 *            the file, in the PEM or the DER format
	 * @param askForThePassword
	 *            asks for the password; what it gives is overwritten once the key was read, or was
	 *            not, and it gives nothing when the question was cancelled
	 * @return the private key, empty when the question was cancelled
	 * @throws PrivateKeyNotOpenedException
	 *             if the file holds no private key, the password does not open it or it cannot be
	 *             read
	 */
	public static Optional<PrivateKey> read(final File file,
		final Supplier<Optional<char[]>> askForThePassword) throws PrivateKeyNotOpenedException
	{
		if (!needsPassword(file))
		{
			return Optional.of(read(file));
		}
		Optional<char[]> password = askForThePassword.get();
		if (password.isEmpty())
		{
			return Optional.empty();
		}
		try
		{
			return Optional.of(read(file, password.get()));
		}
		finally
		{
			Arrays.fill(password.get(), '\0');
		}
	}

	/**
	 * Reads a private key that a password protects
	 *
	 * @param file
	 *            the file, in the PEM or the DER format
	 * @param password
	 *            the password, which stays the caller's: it is read and not overwritten here
	 * @return the private key
	 * @throws PrivateKeyNotOpenedException
	 *             if the password does not open the key or it cannot be read
	 */
	public static PrivateKey read(final File file, final char[] password)
		throws PrivateKeyNotOpenedException
	{
		SecurityProviderSupport.ensureBouncyCastle();
		if (password.length == 0)
		{
			throw wrongPassword(file, null);
		}
		try
		{
			return EncryptedPrivateKeyReader.readPasswordProtectedPrivateKey(file, password);
		}
		catch (PKCSException | EncryptionException | InvalidKeySpecException wrongPassword)
		{
			throw wrongPassword(file, wrongPassword);
		}
		catch (PEMException isNoKey)
		{
			throw namesItsEncryption(file)
				? wrongPassword(file, isNoKey)
				: unreadable(file, isNoKey);
		}
		catch (IOException | GeneralSecurityException | OperatorCreationException
			| RuntimeException unreadable)
		{
			throw unreadable(file, unreadable);
		}
	}

	/**
	 * Whether the file is in the old format of OpenSSL, whose header names the encryption. Nothing
	 * in that format tells a wrong password for sure: about one in 256 decrypts to something with a
	 * valid padding, and then only reading it as a key fails
	 */
	private static boolean namesItsEncryption(final File file) throws PrivateKeyNotOpenedException
	{
		try
		{
			return namesEncryption(PemObjectReader.getPemObject(file).getHeaders());
		}
		catch (IOException unreadable)
		{
			throw unreadable(file, unreadable);
		}
	}

	/**
	 * The public key that belongs to a private key
	 *
	 * @param privateKey
	 *            the private key
	 * @param file
	 *            the file it was read from, for the message
	 * @return the public key
	 * @throws PrivateKeyNotOpenedException
	 *             if it cannot be computed
	 */
	public static PublicKey publicKeyOf(final PrivateKey privateKey, final File file)
		throws PrivateKeyNotOpenedException
	{
		try
		{
			return PrivateKeyExtensions.generatePublicKey(privateKey);
		}
		catch (GeneralSecurityException | RuntimeException notComputed)
		{
			throw unreadable(file, notComputed);
		}
	}

	/**
	 * The text the window shows for a private key: the PEM file as it is, with whatever stands
	 * around the key, or the key in the PEM format when the file is in another one
	 *
	 * @param privateKey
	 *            the private key
	 * @param file
	 *            the file it was read from
	 * @return the text
	 * @throws PrivateKeyNotOpenedException
	 *             if the file cannot be read again
	 */
	public static String textOf(final PrivateKey privateKey, final File file)
		throws PrivateKeyNotOpenedException
	{
		try
		{
			return PrivateKeyReader.isPemFormat(file)
				? TextFiles.readUtf8OrLatin1(file)
				: PrivateKeyExtensions.toPemFormat(privateKey);
		}
		catch (IOException unreadable)
		{
			throw unreadable(file, unreadable);
		}
	}

	/**
	 * What a failure has to say: its message, or the name of its type when it has none
	 *
	 * @param failure
	 *            what went wrong
	 * @return the reason, never empty
	 */
	static String reasonOf(final Throwable failure)
	{
		String message = failure.getMessage();
		return message == null || message.isBlank() ? failure.getClass().getSimpleName() : message;
	}

	private static PrivateKeyNotOpenedException noPrivateKey(final File file)
	{
		return new PrivateKeyNotOpenedException(
			String.format(Messages.getString("private.key.open.no.key.message",
				"This file does not start with a private key: %1$s"), file),
			null);
	}

	private static PrivateKeyNotOpenedException wrongPassword(final File file,
		final Exception cause)
	{
		return new PrivateKeyNotOpenedException(
			String.format(Messages.getString("private.key.open.wrong.password.message",
				"The password does not open this private key: %1$s"), file),
			cause);
	}

	private static PrivateKeyNotOpenedException unreadable(final File file, final Exception cause)
	{
		return new PrivateKeyNotOpenedException(
			String.format(Messages.getString("private.key.open.unreadable.message",
				"The private key could not be read: %1$s\n\n%2$s"), file, reasonOf(cause)),
			cause);
	}
}
