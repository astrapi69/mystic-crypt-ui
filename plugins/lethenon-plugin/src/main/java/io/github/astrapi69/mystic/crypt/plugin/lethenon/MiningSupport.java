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
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.Blocks;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.ChainState;
import io.github.astrapi69.lethenon.DifficultyRule;
import io.github.astrapi69.lethenon.Genesis;
import io.github.astrapi69.lethenon.Mining;
import io.github.astrapi69.lethenon.Replay;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.SignedTransaction;

/**
 * Mines the next block with a pun and writes it to the chain file, carrying the transfers that wait
 * next to it - what lethenon's {@code mine} does on the command line (lethenon#2, milestone 5).
 * <p>
 * No chain logic of its own: {@link Mining#nextBlock} sets the difficulty the rule requires and a
 * timestamp the median-time rule accepts, {@link Blocks#mine} varies the pun until the block meets
 * the difficulty, and the extended chain is replayed with {@link Replay#verify} BEFORE anything is
 * written. A chain that does not verify, a waiting transfer the chain would refuse, or a pun that
 * runs out of attempts leaves both files exactly as they were. Where there is no chain file yet,
 * the block is its genesis block from {@link Genesis#start}, as on the command line: for the test
 * network a mined block paying the burn account (lethenon#148), the next block paying the miner;
 * for the main chain the block fixed in the library's code, which lethenon carries from 1.0.0 on -
 * until then the main chain is refused with the library's reason, and nothing is written (#535).
 * <p>
 * The block pays the wallet's Ed25519 account, as on the command line. The password is a
 * {@code char[]} and is wiped before this method returns, whatever happens; it appears in no
 * message.
 */
public final class MiningSupport
{

	private MiningSupport()
	{
	}

	/**
	 * Mines the next block and writes it, emptying the waiting transfers into it
	 *
	 * @param order
	 *            what to mine
	 * @param password
	 *            the wallet file's password; overwritten with zeros before this method returns
	 * @param now
	 *            the current time, milliseconds since the epoch
	 * @return the mined block
	 * @throws IOException
	 *             when a file cannot be read or written
	 * @throws IllegalArgumentException
	 *             when the wallet file is missing or the password does not open it
	 * @throws IllegalStateException
	 *             when no variation of the pun met the difficulty within the attempts
	 * @throws io.github.astrapi69.lethenon.ChainRejected
	 *             when the chain, or the chain with the new block, does not verify
	 */
	public static MinedBlock mine(final MiningOrder order, final char[] password, final long now)
		throws IOException
	{
		try
		{
			return mine(order, () -> LethenonWallets.open(order.walletFile(), password), now);
		}
		finally
		{
			Arrays.fill(password, '\0');
		}
	}

	/**
	 * Mines with the wallet a source opens, for the reward (#706)
	 *
	 * @param order
	 *            what to mine; its wallet file is not read
	 * @param source
	 *            where the wallet that gets the reward comes from
	 * @param now
	 *            the time of the block
	 * @return the mined block
	 * @throws IOException
	 *             if the chain or the wallet cannot be read
	 */
	static MinedBlock mine(final MiningOrder order, final WalletSource source, final long now)
		throws IOException
	{
		Bytes beneficiary = source.open().spendKey(SignatureSuite.ED25519);
		ChainFile chainFile = new ChainFile(order.chainFile());
		// an existing file goes through the plugin's one way in: a chain of the old format is
		// refused until the person agreed to convert it, and for good when it does not verify
		// (#581)
		List<BlockBody> chain = Files.isRegularFile(order.chainFile())
			&& Files.size(order.chainFile()) > 0
				? ChainFiles.read(order.chainFile())
				: chainFile.read();
		List<SignedTransaction> waiting = chain.isEmpty() ? List.of() : chainFile.readPending();
		Replay before = chain.isEmpty()
			? null
			: ChainReplaySupport.replay(order.chainFile(), chain);
		BlockBody mined = chain.isEmpty()
			? Genesis.start(order.newChain().identifier(), order.pun(), now)
			: Blocks
				.mine(Mining.nextBlock(chain, beneficiary, waiting, order.pun(), now),
					order.attempts())
				.orElseThrow(() -> new IllegalStateException("no variation of the pun reached "
					+ "difficulty " + DifficultyRule.requiredFor(chain) + " within "
					+ order.attempts() + " attempts; mine again, or with other words"));
		List<BlockBody> extended = new ArrayList<>(chain);
		extended.add(mined);
		Replay replay = ChainReplaySupport.replay(order.chainFile(), extended);
		chainFile.write(extended);
		chainFile.writePending(List.of());
		return new MinedBlock(mined.chainIdentifier(), mined.height(), mined.pun(),
			mined.transactions().size(),
			AddressText.ofAccount(mined.beneficiary(), mined.chainIdentifier()),
			rewardOf(mined, before, replay), ChainReplaySupport.report(replay));
	}

	/**
	 * What a block paid whom it pays, read from the two replays rather than from the emission rule:
	 * what left the mining pool, what the tail emission minted, and the fees of the transfers it
	 * carries. A genesis block has no chain before it, and what it paid is what its beneficiary
	 * holds after it.
	 *
	 * @param mined
	 *            the block
	 * @param before
	 *            the replay of the chain without it, or null where it is a genesis block
	 * @param after
	 *            the replay of the chain with it
	 * @return what it paid
	 */
	static Amount rewardOf(final BlockBody mined, final Replay before, final Replay after)
	{
		ChainState afterwards = after.finalState();
		if (before == null)
		{
			return afterwards.balanceOf(mined.beneficiary());
		}
		ChainState previously = before.finalState();
		Amount paid = previously.balanceOf(ChainState.POOL)
			.minus(afterwards.balanceOf(ChainState.POOL))
			.plus(afterwards.minted().minus(previously.minted()));
		for (SignedTransaction transfer : mined.transactions())
		{
			paid = paid.plus(transfer.body().fee());
		}
		return paid;
	}
}
