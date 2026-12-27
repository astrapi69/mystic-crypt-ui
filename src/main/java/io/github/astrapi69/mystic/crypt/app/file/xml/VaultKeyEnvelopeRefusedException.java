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

/**
 * The key envelope a database saved with a key file starts with was refused: it is damaged or cut
 * off, or it is of a newer version than this application reads. Neither the key file nor the
 * password is wrong, and the file is a database, so the sign-in says which of the two it is (#849).
 * <p>
 * Its message is fixed. The cause is the failure as a {@link ReaderFailureTrace}, told by its
 * types.
 */
public class VaultKeyEnvelopeRefusedException extends IllegalArgumentException
{

	private static final long serialVersionUID = 1L;

	private final boolean ofANewerVersion;

	private VaultKeyEnvelopeRefusedException(final String message, final boolean ofANewerVersion,
		final Exception cause)
	{
		super(message, ReaderFailureTrace.of(cause));
		this.ofANewerVersion = ofANewerVersion;
	}

	/**
	 * The refusal of an envelope that is damaged or cut off
	 *
	 * @param cause
	 *            what the library refused it with
	 * @return the refusal
	 */
	static VaultKeyEnvelopeRefusedException damaged(final Exception cause)
	{
		return new VaultKeyEnvelopeRefusedException(
			"The key envelope of the database is damaged or incomplete.", false, cause);
	}

	/**
	 * The refusal of an envelope that names a newer version than this application reads
	 *
	 * @param cause
	 *            what the library refused it with
	 * @return the refusal
	 */
	static VaultKeyEnvelopeRefusedException newerThanThisVersionReads(final Exception cause)
	{
		return new VaultKeyEnvelopeRefusedException(
			"The key envelope of the database is of a newer version than this application reads.",
			true, cause);
	}

	/**
	 * Whether the envelope names a newer version, rather than being damaged or cut off
	 *
	 * @return true for a newer version
	 */
	public boolean isOfANewerVersion()
	{
		return ofANewerVersion;
	}
}
