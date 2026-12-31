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

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;

import io.github.astrapi69.mystic.crypt.plugin.api.PrintableText;

/**
 * The address of a key server as it is configured. It has to be an encrypted one: whoever can
 * change what goes over the line could hand out another key as the published one. Only a server on
 * this computer is reached without encryption
 */
final class KeyServerAddress
{

	/** The names of this computer. No other name counts, whatever it resolves to */
	private static final Set<String> THIS_COMPUTER = Set.of("localhost", "127.0.0.1", "[::1]");

	private KeyServerAddress()
	{
	}

	/**
	 * Reads an address
	 *
	 * @param typed
	 *            the address as configured
	 * @return the address, without a path
	 * @throws IllegalArgumentException
	 *             when it is none a key server is reached at, with a message that says so
	 */
	static URI of(final String typed)
	{
		try
		{
			URI address = new URI(typed.trim());
			if (isEncryptedOrHere(address) && isNothingButAServer(address))
			{
				return new URI(address.getScheme(), address.getAuthority(), null, null, null);
			}
		}
		catch (URISyntaxException noAddress)
		{
			throw refusal(typed, noAddress);
		}
		throw refusal(typed, null);
	}

	private static boolean isEncryptedOrHere(final URI address)
	{
		return address.getHost() != null && ("https".equalsIgnoreCase(address.getScheme())
			|| "http".equalsIgnoreCase(address.getScheme())
				&& THIS_COMPUTER.contains(address.getHost()));
	}

	private static boolean isNothingButAServer(final URI address)
	{
		return address.getUserInfo() == null && address.getQuery() == null
			&& address.getFragment() == null
			&& (address.getPath().isEmpty() || "/".equals(address.getPath()));
	}

	private static IllegalArgumentException refusal(final String typed,
		final URISyntaxException cause)
	{
		return new IllegalArgumentException(String.format(
			ReleaseKeyMessages.getString("releasekey.server.refusal.address",
				"%s is not the address of a key server, which looks like %s"),
			PrintableText.neutralize(typed), "https://keys.openpgp.org"), cause);
	}
}
