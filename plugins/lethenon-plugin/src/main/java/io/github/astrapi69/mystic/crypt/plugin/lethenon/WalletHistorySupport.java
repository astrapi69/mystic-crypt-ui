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

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.SignedTransaction;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.lethenon.WalletHistory;

/**
 * The history of a wallet in a chain file: what came in, what went out, and what waits for a block.
 * <p>
 * No chain logic of its own: {@link WalletHistory} finds the movements, and the chain goes through
 * the same read-and-replay path as in every other tool of this plugin. What this class adds is the
 * order a person reads in, the newest first, and the account on the other side as text.
 */
final class WalletHistorySupport
{

	private WalletHistorySupport()
	{
	}

	/**
	 * Reads the history of the wallet a source opens. The wallet is closed once its movements are
	 * found, and the caller overwrites the password the source was made with.
	 * <p>
	 * The waiting list is read before the chain: a transfer a miner puts into a block in between is
	 * then in both, and is listed with its block
	 *
	 * @param chainFile
	 *            the chain file
	 * @param source
	 *            where the wallet comes from
	 * @return the history
	 * @throws IOException
	 *             if a file cannot be read
	 * @throws io.github.astrapi69.lethenon.ChainRejected
	 *             if the chain does not verify, in which case there is no history at all
	 */
	static HistoryReading history(final Path chainFile, final WalletSource source)
		throws IOException
	{
		try (Wallet wallet = source.open())
		{
			List<SignedTransaction> waiting = ChainFiles.waiting(chainFile);
			ChainReplaySupport.Replayed replayed = ChainReplaySupport.replayed(chainFile);
			WalletHistory history = WalletHistory.of(replayed.chain(),
				inNoBlock(waiting, replayed.chain()), accountsOf(wallet), wallet.address(),
				wallet.viewKeyPair().getPrivate());
			String chainIdentifier = replayed.chain().getFirst().chainIdentifier();
			long lastBlock = replayed.chain().getLast().height();
			return new HistoryReading(history.movements().reversed().stream()
				.map(movement -> new HistoryRow(movement, otherAccount(movement, chainIdentifier),
					movement.waiting() ? 0L : lastBlock - movement.height()))
				.toList(), history.received(), history.spent(),
				ChainReplaySupport.report(replayed.replay()));
		}
	}

	private static List<Bytes> accountsOf(final Wallet wallet)
	{
		return Arrays.stream(SignatureSuite.values()).map(wallet::spendKey).toList();
	}

	private static List<SignedTransaction> inNoBlock(final List<SignedTransaction> waiting,
		final List<BlockBody> chain)
	{
		Set<SignedTransaction> inBlocks = new HashSet<>();
		chain.forEach(block -> inBlocks.addAll(block.transactions()));
		return waiting.stream().filter(transfer -> !inBlocks.contains(transfer)).toList();
	}

	private static String otherAccount(final WalletHistory.Movement movement,
		final String chainIdentifier)
	{
		boolean unnamed = switch (movement.direction())
		{
			case IN -> movement.kind() == WalletHistory.Kind.BLOCK_REWARD;
			case OUT -> movement.kind() == WalletHistory.Kind.ONE_TIME_PAYMENT;
			case WITHIN -> true;
		};
		return unnamed ? "" : AddressText.ofAccount(movement.counterparty(), chainIdentifier);
	}
}
