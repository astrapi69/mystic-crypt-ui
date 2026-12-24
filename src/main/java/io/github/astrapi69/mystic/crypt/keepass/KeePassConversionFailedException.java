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

/**
 * The failure of this application's own conversion of a KeePass file that the library had already
 * read: it tells the dialog of a refused import that the file was read, so the refusal is not taken
 * for a wrong password or a format this version cannot read. The message is empty on purpose, since
 * the message of the cause can hold the text of a vault
 */
public final class KeePassConversionFailedException extends RuntimeException
{

	private static final long serialVersionUID = 1L;

	/**
	 * Wraps the failure of the conversion
	 *
	 * @param cause
	 *            what the conversion failed with
	 */
	public KeePassConversionFailedException(final Throwable cause)
	{
		super(null, cause);
	}

	/**
	 * Runs one step of the conversion and turns every failure of it into this exception
	 *
	 * @param step
	 *            the conversion
	 * @throws KeePassConversionFailedException
	 *             when the step throws a runtime exception
	 */
	public static void converting(final Runnable step)
	{
		try
		{
			step.run();
		}
		catch (RuntimeException failure)
		{
			throw new KeePassConversionFailedException(failure);
		}
	}
}
