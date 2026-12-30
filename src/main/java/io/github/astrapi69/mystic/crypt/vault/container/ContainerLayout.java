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
package io.github.astrapi69.mystic.crypt.vault.container;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * The constants of the byte table in docs/vault-container-9.0.md and the SHA-256 both the reader
 * and the writer use.
 */
final class ContainerLayout
{

	static final byte[] MAGIC = "MCVLT1".getBytes(StandardCharsets.US_ASCII);

	static final int HEADER_LENGTH = 18;

	static final int MAJOR_OFFSET = 6;

	static final int MINOR_OFFSET = 8;

	static final int LENGTH_PREFIX = Long.BYTES;

	static final int MAJOR = 9;

	static final int MINOR = 0;

	private ContainerLayout()
	{
	}

	static MessageDigest sha256()
	{
		try
		{
			return MessageDigest.getInstance("SHA-256");
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new IllegalStateException("the JDK has no SHA-256", e);
		}
	}

	/**
	 * Tells whether the SHA-256 of the bytes is the one the index names, compared in constant time
	 * on the decoded bytes. The digest is reset by the call.
	 *
	 * @param digest
	 *            a SHA-256 digest, see {@link #sha256()}
	 * @param bytes
	 *            the array that holds the bytes
	 * @param from
	 *            where they start
	 * @param length
	 *            how many there are
	 * @param sha256Hex
	 *            64 lowercase hexadecimal characters, which the content layer has proven
	 * @return true if the digest of the bytes is the named one
	 */
	static boolean digestMatches(final MessageDigest digest, final byte[] bytes, final int from,
		final int length, final String sha256Hex)
	{
		digest.update(bytes, from, length);
		return MessageDigest.isEqual(digest.digest(), HexFormat.of().parseHex(sha256Hex));
	}
}
