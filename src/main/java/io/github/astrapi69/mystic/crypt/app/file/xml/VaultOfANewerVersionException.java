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
 * The vault was decrypted, and its container names a major version this application does not read
 * (#866). Neither the password nor the key file is wrong, and nothing is damaged, so the sign-in
 * says which version the vault is in.
 * <p>
 * The version is a number of the container's header and none of the vault's content. The cause is
 * the refusal as a {@link ReaderFailureTrace}, told by its types.
 */
public class VaultOfANewerVersionException extends IllegalArgumentException
{

	private static final long serialVersionUID = 1L;

	private final String version;

	/**
	 * The refusal of a container of a newer major version
	 *
	 * @param version
	 *            the version its header names
	 * @param cause
	 *            what the container reader refused it with
	 */
	VaultOfANewerVersionException(final String version, final Exception cause)
	{
		super(
			"The database is in format version " + version
				+ ", which this version of the application does not read.",
			ReaderFailureTrace.of(cause));
		this.version = version;
	}

	/**
	 * The version the vault is in
	 *
	 * @return the major and the minor version, as in {@code 10.0}
	 */
	public String getVersion()
	{
		return version;
	}
}
