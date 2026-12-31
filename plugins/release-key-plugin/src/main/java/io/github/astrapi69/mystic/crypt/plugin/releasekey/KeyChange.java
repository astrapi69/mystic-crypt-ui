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

import io.github.astrapi69.mystic.crypt.gnupg.KeyState;

/**
 * What is different about a key of a GnuPG home once gpg took a file
 *
 * @param key
 *            the key as it is afterwards
 * @param added
 *            whether the home did not know it before
 * @param secretAdded
 *            whether its secret part was not there before
 * @param revokedNow
 *            whether it is revoked and was not before
 * @param nothingCountsNow
 *            whether nothing it signed counts any more and something did before; one that was
 *            revoked as replaced can turn out to be in other hands
 * @param expiryChanged
 *            whether the home knew it with another expiry before
 */
record KeyChange(KeyState key, boolean added, boolean secretAdded, boolean revokedNow,
	boolean nothingCountsNow, boolean expiryChanged) {

	/**
	 * Whether anything is different
	 *
	 * @return false for a key that is as it was
	 */
	boolean changed()
	{
		return added || secretAdded || revokedNow || nothingCountsNow || expiryChanged;
	}

	/**
	 * Whether the secret part of a primary key comes to a computer that did not have it
	 *
	 * @return true when it does
	 */
	boolean bringsAPrimaryKey()
	{
		return key.primary() && secretAdded;
	}

	/**
	 * Whether a primary key is over with it, and every subkey of it
	 *
	 * @return true when the primary key is revoked and was not before, or when now nothing it
	 *         signed counts any more
	 */
	boolean endsAPrimaryKey()
	{
		return key.primary() && (revokedNow || nothingCountsNow);
	}
}
