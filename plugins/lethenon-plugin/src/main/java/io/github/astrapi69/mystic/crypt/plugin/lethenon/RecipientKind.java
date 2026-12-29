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

import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Chain;

/**
 * What the recipient of a transfer was given as: an account key, which the chain shows as it is, or
 * a published address, from which a one-time destination is derived for this payment alone. The
 * text says which of the two it is, so nobody chooses it and nobody chooses it wrong (A3 of #804):
 * a published address carries two keys and an account one, in the written form of lethenon 0.10.0
 * as in the older one
 */
public enum RecipientKind
{

	/** an account key; the chain names it as the recipient */
	ACCOUNT_KEY("an account (seen on the chain)"),

	/**
	 * a published address, a view key and a spend key; the chain names a one-time destination
	 * nobody but the recipient can connect to it
	 */
	PUBLISHED_ADDRESS("an address (paid privately)");

	/** The separators of an address with a network and a checksum: network, two keys, checksum */
	private static final long SEPARATORS_OF_AN_ADDRESS = 3;

	/** The separators of an address in the older form: two keys */
	private static final long SEPARATORS_OF_AN_OLD_ADDRESS = 1;

	private final String description;

	RecipientKind(final String description)
	{
		this.description = description;
	}

	/**
	 * What a text is by its form, whether it can be read or not: the number of its parts, as
	 * {@link AddressText} tells the two apart. Reading it is what finds a mistake in it, and gives
	 * the reason
	 *
	 * @param recipient
	 *            the recipient as typed
	 * @return the kind to read the text as
	 */
	static RecipientKind of(final String recipient)
	{
		long separators = recipient.codePoints()
			.filter(codePoint -> codePoint == AddressText.SEPARATOR.charAt(0)).count();
		return separators == (AddressText.hasNoChecksum(recipient)
			? SEPARATORS_OF_AN_OLD_ADDRESS
			: SEPARATORS_OF_AN_ADDRESS) ? PUBLISHED_ADDRESS : ACCOUNT_KEY;
	}

	/**
	 * What can be read in a text, for either network: which one the transfer is on is known only
	 * once its chain is read
	 *
	 * @param recipient
	 *            the recipient as typed
	 * @return the kind, or empty while the text is neither an account nor an address
	 */
	static Optional<RecipientKind> recognisedIn(final String recipient)
	{
		RecipientKind kind = of(recipient);
		return Stream.of(Chain.TEST_IDENTIFIER, Chain.IDENTIFIER)
			.anyMatch(chain -> kind.reads(recipient, chain)) ? Optional.of(kind) : Optional.empty();
	}

	private boolean reads(final String recipient, final String chainIdentifier)
	{
		try
		{
			switch (this)
			{
				case ACCOUNT_KEY -> AddressText.account(recipient, chainIdentifier);
				case PUBLISHED_ADDRESS -> AddressText.published(recipient, chainIdentifier);
			}
			return true;
		}
		catch (IllegalArgumentException notTaken)
		{
			return false;
		}
	}

	/**
	 * What this kind is called in the send window
	 *
	 * @param locale
	 *            the language of the window
	 * @return the description, e.g. "an address (paid privately)"
	 */
	String description(final Locale locale)
	{
		return LethenonMessages.getString("lethenon.recipient.kind." + name(), description, locale);
	}
}
