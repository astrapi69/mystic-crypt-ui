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

import java.util.Arrays;
import java.util.Optional;

/**
 * The two passphrases of a copy as they were typed. Whoever asked for them overwrites them
 *
 * @param opening
 *            the passphrase that opens the keys
 * @param ofTheCopy
 *            the passphrase that protects the copy
 */
record CopyPassphrases(char[] opening, char[] ofTheCopy) {

	/**
	 * Why the passphrases cannot be used for a copy
	 *
	 * @param purpose
	 *            what the copy is for
	 * @param repeated
	 *            the passphrase of the copy as it was typed the second time
	 * @return the reason, or empty when they can be used
	 */
	Optional<String> refusalFor(final CopyPurpose purpose, final char[] repeated)
	{
		if (ofTheCopy.length == 0)
		{
			return Optional
				.of(ReleaseKeyMessages.getString("releasekey.copy.passphrase.refusal.empty",
					"The copy needs a passphrase, no secret key is written without one."));
		}
		if (!Arrays.equals(ofTheCopy, repeated))
		{
			return Optional
				.of(ReleaseKeyMessages.getString("releasekey.copy.passphrase.refusal.different",
					"The two entries of the passphrase of the copy are not the same."));
		}
		if (purpose == CopyPurpose.BUILD_SERVER && Arrays.equals(ofTheCopy, opening))
		{
			return Optional
				.of(ReleaseKeyMessages.getString("releasekey.copy.passphrase.refusal.server",
					"The copy of a build server needs a passphrase of its own, not the one of the "
						+ "key."));
		}
		return Optional.empty();
	}

	/** Overwrites both passphrases with zeros */
	void overwrite()
	{
		Arrays.fill(opening, '\0');
		Arrays.fill(ofTheCopy, '\0');
	}
}
