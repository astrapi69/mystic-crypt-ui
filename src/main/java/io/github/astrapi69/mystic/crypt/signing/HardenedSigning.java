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
package io.github.astrapi69.mystic.crypt.signing;

import java.io.IOException;

/**
 * Signs a file with OpenPGP in a hardened child process, so the passphrase never lives in this
 * process's arguments and only briefly in its memory (mystic-crypt-ui#1447)
 */
public final class HardenedSigning
{

	private HardenedSigning()
	{
	}

	/**
	 * Signs as the request says
	 *
	 * @param request
	 *            what to sign with which key
	 * @param passphrase
	 *            the passphrase of the key, overwritten with zeros before this returns
	 * @return how it ended
	 * @throws IOException
	 *             if the child could not be started or talked to
	 */
	public static SigningAnswer sign(final SigningRequest request, final char[] passphrase)
		throws IOException
	{
		throw new UnsupportedOperationException("not built yet (#1447)");
	}
}
