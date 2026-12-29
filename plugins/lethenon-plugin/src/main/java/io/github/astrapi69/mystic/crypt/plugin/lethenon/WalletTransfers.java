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
import io.github.astrapi69.lethenon.TransactionBody;
import io.github.astrapi69.lethenon.TransactionSigner;

/**
 * The transfers of a wallet that one reading of a chain file found (#921): the ones that wait for a
 * block and the ones the blocks of the chain carry, each in the order the file holds them. They are
 * compared without their signatures: the account, its place in the account's sequence, the
 * recipient and the amount make the payment, whoever signed it when
 *
 * @param accounts
 *            the accounts whose transfers were looked for
 * @param waiting
 *            the wallet's transfers that wait for a block
 * @param inBlocks
 *            the wallet's transfers in the blocks of the chain
 */
record WalletTransfers(Set<Bytes> accounts, Set<TransactionBody> waiting,
	Set<TransactionBody> inBlocks) {

	/**
	 * Takes the transfers sent from the given accounts out of what a chain file holds. A waiting
	 * transfer counts only when the account signed it: whoever can write the file can put any
	 * transfer into its list, while the blocks were checked with the chain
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
		return new WalletTransfers(Set.copyOf(accounts),
			sentFrom(accounts, waiting.stream().distinct().filter(TransactionSigner::verify)),
			sentFrom(accounts, chain.stream().flatMap(block -> block.transactions().stream())));
	}

	private static Set<TransactionBody> sentFrom(final Collection<Bytes> accounts,
		final Stream<SignedTransaction> transfers)
	{
		return transfers.filter(transfer -> accounts.contains(transfer.body().sender()))
			.map(SignedTransaction::body).collect(Collectors.toCollection(LinkedHashSet::new));
	}

	/**
	 * Whether this reading looked for a transfer and found it nowhere
	 *
	 * @param transfer
	 *            the transfer
	 * @return true when it neither waits nor is in a block; false for a transfer of an account that
	 *         was not looked for
	 */
	boolean misses(final TransactionBody transfer)
	{
		return accounts.contains(transfer.sender()) && !waiting.contains(transfer)
			&& !inBlocks.contains(transfer);
	}
}
