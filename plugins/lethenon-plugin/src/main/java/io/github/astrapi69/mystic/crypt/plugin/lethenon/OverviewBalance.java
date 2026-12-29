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
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.ChainState;
import io.github.astrapi69.lethenon.PublishedAddress;
import io.github.astrapi69.lethenon.SignedTransaction;

/**
 * The balance the overview shows without the wallet password (#700, decision record "The balance in
 * the overview"): the chain is replayed and both accounts are read with the public keys the entry
 * records. Every block is checked by the replay; nothing here computes a balance itself.
 */
final class OverviewBalance
{

	private OverviewBalance()
	{
	}

	/**
	 * The balance of both accounts of a wallet. The waiting list is read before the chain and once
	 * more after it: a miner that writes a block in between takes the transfer out of the list, and
	 * a transfer found in neither would pass for one that vanished (#921). What is shown as waiting
	 * is the later list.
	 *
	 * @param chainFile
	 *            the chain to read
	 * @param wallet
	 *            the wallet as the overview lists it
	 * @return both accounts' balances
	 * @throws IOException
	 *             if the chain cannot be read
	 */
	static AccountsBalance of(final Path chainFile, final VaultWallet wallet) throws IOException
	{
		ChainFile file = new ChainFile(chainFile);
		List<SignedTransaction> waitingBefore = file.readPending();
		ChainReplaySupport.Replayed replayed = ChainReplaySupport.replayed(chainFile);
		List<SignedTransaction> waiting = file.readPending();
		ChainState state = replayed.replay().finalState();
		Bytes ed25519Account = PublishedAddress.parse(wallet.address()).spendKey();
		List<Bytes> accounts = wallet.mlDsaAccount().isEmpty()
			? List.of(ed25519Account)
			: List.of(ed25519Account, Bytes.ofHex(wallet.mlDsaAccount()));
		Amount ed25519 = state.balanceOf(ed25519Account);
		Amount mlDsa = accounts.size() == 1 ? Amount.ZERO : state.balanceOf(accounts.get(1));
		return new AccountsBalance(ed25519, mlDsa,
			Instant.ofEpochMilli(replayed.chain().getLast().timestamp()),
			WaitingTransfers.outgoing(waiting, accounts),
			WalletTransfers.of(Stream.concat(waitingBefore.stream(), waiting.stream()).toList(),
				replayed.chain(), accounts));
	}
}
