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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import io.github.astrapi69.lethenon.AddressText;

/**
 * The address of a wallet as it is shown, copied and put into the QR code: written by lethenon for
 * the network the wallet is on, with a checksum (#924). The vault entry keeps the form it records,
 * which every version of this plugin reads; only what a person passes on is written anew.
 */
final class WrittenAddress
{

	private WrittenAddress()
	{
	}

	/**
	 * Writes the address an entry records for the network the entry names
	 *
	 * @param recorded
	 *            the address the entry records, in lethenon's older or its present form
	 * @param network
	 *            the entry's hint {@code lethenon.network}
	 * @return the address in lethenon's present form; as the entry records it where the network is
	 *         unknown, or where it is no address or its checksum does not match
	 */
	static String of(final String recorded, final String network)
	{
		return NetworkKind.of(network).chainIdentifier()
			.map(chainIdentifier -> writtenFor(chainIdentifier, recorded)).orElse(recorded);
	}

	private static String writtenFor(final String chainIdentifier, final String recorded)
	{
		try
		{
			return AddressText.of(AddressText.recorded(recorded), chainIdentifier);
		}
		catch (final IllegalArgumentException notAnAddress)
		{
			// nothing to write anew: shown as recorded, and a wallet that is opened says that the
			// entry's address is not its own (#716)
			return recorded;
		}
	}
}
