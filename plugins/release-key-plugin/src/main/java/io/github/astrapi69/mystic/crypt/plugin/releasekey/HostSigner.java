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

import java.io.IOException;
import java.util.Arrays;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigner;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningRequest;

/**
 * The signer the host connected this plugin with (#1092): it signs in a protected process of the
 * application. Until the host connects it, as in a panel test without a running application,
 * nothing can be signed.
 */
final class HostSigner implements OpenPgpSigner
{

	private static final HostSigner CURRENT = new HostSigner();

	private volatile OpenPgpSigner signer;

	HostSigner()
	{
	}

	/**
	 * The signer of this plugin
	 *
	 * @return the one the host connects
	 */
	static HostSigner current()
	{
		return CURRENT;
	}

	/**
	 * Takes the signer the host hands over
	 *
	 * @param signer
	 *            the signer
	 */
	void connect(final OpenPgpSigner signer)
	{
		this.signer = signer;
	}

	@Override
	public OpenPgpSigningAnswer sign(final OpenPgpSigningRequest request, final char[] passphrase)
		throws IOException
	{
		OpenPgpSigner connected = signer;
		if (connected == null)
		{
			Arrays.fill(passphrase, '\0');
			throw new IOException(ReleaseKeyMessages.getString("releasekey.sign.not.connected",
				"the application did not hand this plugin the signing"));
		}
		return connected.sign(request, passphrase);
	}
}
