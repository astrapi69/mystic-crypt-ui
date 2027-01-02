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

import java.nio.CharBuffer;
import java.security.GeneralSecurityException;
import java.text.Normalizer;

import io.github.astrapi69.mystic.crypt.secret.SecretBuffers;
import io.github.astrapi69.mystic.crypt.vault.container.ContainerReader;

/**
 * Opens the layer of the master password in the spelling somebody typed and, for a database of
 * format 9.0, in Unicode NFC as well (#866).
 * <p>
 * A letter with an accent reaches the application as one character or as the letter followed by the
 * accent, depending on the keyboard, the system and where a password was pasted from. Format 9.0
 * takes the password in NFC (RFC 8265, section 4.2.2), so both spellings open its databases. The
 * releases before it take the password of a database without a key file as it was typed. Nothing
 * outside the encryption says which of the two a file is, so the typed spelling is tried first.
 */
final class PasswordLayerOpening
{

	/**
	 * The first character that NFC may write differently, the first accent that stands behind its
	 * letter. Whatever comes before it is in NFC already
	 */
	private static final char FIRST_ACCENT = '\u0300';

	private PasswordLayerOpening()
	{
	}

	/**
	 * Decrypts the layer of the master password
	 *
	 * @param passwordLayer
	 *            the layer, which starts with the marker of the current format; read, not modified
	 * @param password
	 *            the master password as it was typed; read, not modified
	 * @return the content, in an array the caller owns and is expected to overwrite
	 * @throws GeneralSecurityException
	 *             if the key cannot be derived
	 * @throws SecurityException
	 *             if the password opens the layer in neither spelling
	 */
	static byte[] contentOf(final byte[] passwordLayer, final char[] password)
		throws GeneralSecurityException
	{
		try
		{
			return PasswordVaultFormat.decryptContent(passwordLayer, password);
		}
		catch (SecurityException refusedAsTyped)
		{
			if (isInNfc(CharBuffer.wrap(password)))
			{
				throw refusedAsTyped;
			}
			return containerOpenedInNfc(passwordLayer, password, refusedAsTyped);
		}
	}

	/**
	 * What the password in NFC opens, if that is a container of format 9.0. The xml of 8.x stays
	 * bound to the spelling it was encrypted with: 8.21 saves it with the password as it was typed,
	 * so opening it here would give the database another password at the next save
	 */
	private static byte[] containerOpenedInNfc(final byte[] passwordLayer, final char[] password,
		final SecurityException refusedAsTyped) throws GeneralSecurityException
	{
		char[] inNfc = inNfc(password);
		byte[] content;
		try
		{
			content = PasswordVaultFormat.decryptContent(passwordLayer, inNfc);
		}
		catch (SecurityException refusedInNfcToo)
		{
			throw refusedAsTyped;
		}
		finally
		{
			SecretBuffers.wipe(inNfc);
		}
		if (!ContainerReader.isContainer(content))
		{
			SecretBuffers.wipe(content);
			throw refusedAsTyped;
		}
		return content;
	}

	/**
	 * Whether the password is written the same in NFC. The JDK's normalizer makes a {@link String}
	 * of what it is asked about, which nobody can overwrite, so it is asked only about a password
	 * with a character that NFC may write differently
	 */
	static boolean isInNfc(final CharSequence password)
	{
		return password.chars().allMatch(character -> character < FIRST_ACCENT)
			|| Normalizer.isNormalized(password, Normalizer.Form.NFC);
	}

	/**
	 * The password in NFC. The JDK's normalizer hands out a {@link String} here as well, so it is
	 * asked only for a password that is written differently in NFC
	 */
	private static char[] inNfc(final char[] password)
	{
		return Normalizer.normalize(CharBuffer.wrap(password), Normalizer.Form.NFC).toCharArray();
	}
}
