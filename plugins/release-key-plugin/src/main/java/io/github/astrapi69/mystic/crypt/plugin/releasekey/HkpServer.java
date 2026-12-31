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
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import io.github.astrapi69.mystic.crypt.plugin.releasekey.KeyServerConnection.Answer;

/**
 * A key server that speaks HKP, the protocol of keyserver.ubuntu.com and of gpg. It hands out a key
 * with its user IDs at once and asks nobody whether the addresses in them are right
 */
final class HkpServer implements KeyServer
{

	private final KeyServerConnection connection;

	/**
	 * The server at an address
	 *
	 * @param address
	 *            the address, without a path
	 */
	HkpServer(final URI address)
	{
		this.connection = new KeyServerConnection(address);
	}

	@Override
	public String address()
	{
		return connection.address();
	}

	@Override
	public Publication publish(final String armoredKey) throws IOException
	{
		Answer answer = connection.post("/pks/add", "application/x-www-form-urlencoded",
			"keytext=" + URLEncoder.encode(armoredKey, StandardCharsets.UTF_8));
		if (!answer.isOk())
		{
			throw connection.refused(answer.status(), "");
		}
		return Publication.complete();
	}

	@Override
	public Optional<byte[]> find(final String fingerprint) throws IOException
	{
		return connection.keyAt("/pks/lookup?op=get&options=mr&search=0x" + fingerprint);
	}
}
