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

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.SignedTransaction;

/**
 * The transfers of a wallet that one reading of a chain file found (#921): the ones that wait for a
 * block and the ones the blocks of the chain carry, each in the order the file holds them
 *
 * @param waiting
 *            the wallet's transfers that wait for a block
 * @param inBlocks
 *            the wallet's transfers in the blocks of the chain
 */
record WalletTransfers(Set<SignedTransaction> waiting, Set<SignedTransaction> inBlocks) {

	/**
	 * Takes the transfers sent from the given accounts out of what a chain file holds
	 *
	 * @param waiting
	 *            every transfer waiting for the next block
	 * @param chain
	 *            the blocks of the chain
	 * @param accounts
	 *            the wallet's accounts; a transfer from any other account is left out
	 * @return the wallet's own transfers
	 */
	static WalletTransfers of(final Collection<SignedTransaction> waiting,
		final List<BlockBody> chain, final Collection<Bytes> accounts)
	{
		return new WalletTransfers(sentFrom(accounts, waiting.stream()),
			sentFrom(accounts, chain.stream().flatMap(block -> block.transactions().stream())));
	}

	private static Set<SignedTransaction> sentFrom(final Collection<Bytes> accounts,
		final Stream<SignedTransaction> transfers)
	{
		return transfers.filter(transfer -> accounts.contains(transfer.body().sender()))
			.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	/**
	 * Whether this reading found a transfer
	 *
	 * @param transfer
	 *            the transfer
	 * @return true when it waits or is in a block
	 */
	boolean holds(final SignedTransaction transfer)
	{
		return waiting.contains(transfer) || inBlocks.contains(transfer);
	}
}
