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

import java.time.Instant;

/**
 * A key a secret key file holds, a primary key or a subkey
 *
 * @param fingerprint
 *            the full fingerprint, upper case hex without spaces
 * @param primaryKeyFingerprint
 *            the full fingerprint of the primary key it belongs to, its own when it is one
 * @param usage
 *            what it can be used for now in the letters of gpg, empty when it has expired or is
 *            revoked
 * @param expires
 *            when it expires, null when it does not
 * @param secretHere
 *            whether the file holds its secret part, and not only a stub
 */
public record SecretKeyInFile(String fingerprint, String primaryKeyFingerprint, String usage,
	Instant expires, boolean secretHere) {

	/** The letter of a key that signs */
	private static final String SIGNS = "S";

	/**
	 * Whether it is the primary key
	 *
	 * @return true for the primary key, false for a subkey
	 */
	boolean primary()
	{
		return fingerprint.equals(primaryKeyFingerprint);
	}

	/**
	 * Whether it can sign now
	 *
	 * @return true when it can sign
	 */
	boolean signs()
	{
		return usage.contains(SIGNS);
	}
}
