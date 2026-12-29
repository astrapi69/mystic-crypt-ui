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

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import io.github.astrapi69.lethenon.AddressScheme;
import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Destination;
import io.github.astrapi69.lethenon.SignedTransaction;
import io.github.astrapi69.lethenon.TransactionBody;

/**
 * What the overview says about transfers that vanished (#921): that they were not paid, and for
 * each how much it was, to whom, and its note, so that it can be sent again
 */
final class VanishedNotice
{

	private VanishedNotice()
	{
	}

	/**
	 * The notice
	 *
	 * @param vanished
	 *            the transfers that vanished
	 * @param locale
	 *            the language of the window
	 * @return one sentence for all and one line for each, empty when none vanished
	 */
	static String of(final List<SignedTransaction> vanished, final Locale locale)
	{
		if (vanished.isEmpty())
		{
			return "";
		}
		String notPaid = LethenonMessages.format("lethenon.wallet.vanished",
			"{0,choice,1#1 transfer of yours no longer waits and is|1<{0,number,integer} transfers of yours no longer wait and are} "
				+ "in no block of your chain. {0,choice,1#It was|1<They were} not paid: send "
				+ "{0,choice,1#it|1<them} again if {0,choice,1#it|1<they} should still arrive.",
			locale, vanished.size());
		return Stream
			.concat(Stream.of(notPaid),
				vanished.stream().map(transfer -> line(transfer.body(), locale)))
			.collect(Collectors.joining("\n"));
	}

	private static String line(final TransactionBody transfer, final Locale locale)
	{
		String amount = LethAmounts.format(transfer.amount(), locale);
		String recipient = recipient(transfer, locale);
		return transfer.memo().isBlank()
			? LethenonMessages.format("lethenon.wallet.vanished.transfer", "{0} to {1}", locale,
				amount, recipient)
			: LethenonMessages.format("lethenon.wallet.vanished.transfer.memo",
				"{0} to {1}, note: {2}", locale, amount, recipient, transfer.memo());
	}

	/**
	 * The account, or that it was an address: the transfer names a destination derived for this
	 * payment alone, which tells nobody whose address it was
	 */
	private static String recipient(final TransactionBody transfer, final Locale locale)
	{
		Destination destination = transfer.recipient();
		return destination.scheme() == AddressScheme.DIRECT
			? LongValues.shortened(
				AddressText.ofAccount(destination.key(), transfer.chainIdentifier()), locale)
			: RecipientKind.PUBLISHED_ADDRESS.description(locale);
	}
}
