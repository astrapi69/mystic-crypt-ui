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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.CanonicalEncoding;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.ChainRejected;
import io.github.astrapi69.lethenon.ChainState;
import io.github.astrapi69.lethenon.Destination;
import io.github.astrapi69.lethenon.Replay;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.SignedTransaction;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Transfers;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.lethenon.WalletHistory.Direction;
import io.github.astrapi69.lethenon.WalletHistory.Kind;

/**
 * The history of a wallet as this plugin reads it (lethenon#266): what the library finds, the
 * newest first, with the account on the other side as text, and with what waits for a block
 */
class WalletHistorySupportTest
{

	@TempDir
	Path directory;

	private KeyPair payer;

	private Wallet wallet;

	private Path chainFile;

	private List<BlockBody> chain;

	@BeforeEach
	void aChainWithAHistory() throws IOException
	{
		payer = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		wallet = Wallet.create();
		chain = LethenonFixtures.aChainWithAHistory(payer, wallet);
		chainFile = LethenonFixtures.written(directory.resolve("chain.lethenon"), chain);
	}

	/** The same wallet again, since the reading closes the one it opens */
	private Wallet opened()
	{
		return Wallet.fromPhrase(wallet.phrase());
	}

	private SignedTransaction toItsOtherAccount(final List<BlockBody> onChain)
	{
		return Transfers.prepare(wallet, SignatureSuite.ED25519, onChain, List.of(),
			Destination.direct(wallet.spendKey(SignatureSuite.ML_DSA_65)), Amount.ofLeth(1L),
			Amount.parseLeth("0.1"), "to the other account");
	}

	@Test
	@DisplayName("every movement is listed, the newest first, with what waits for a block above the blocks")
	void history_listsEveryMovement_theNewestFirst() throws IOException
	{
		new ChainFile(chainFile).writePending(List.of(toItsOtherAccount(chain)));

		HistoryReading history = WalletHistorySupport.history(chainFile, this::opened);

		assertEquals(
			List.of("-1 WITHIN TRANSFER to the other account", "3 IN BLOCK_REWARD ",
				"3 WITHIN SWEEP swept", "3 OUT ONE_TIME_PAYMENT a present",
				"3 OUT TRANSFER the rent", "2 IN ONE_TIME_PAYMENT five, to a one-time destination",
				"2 IN TRANSFER three, to the account"),
			history
				.rows().stream().map(HistoryRow::movement).map(movement -> movement.height() + " "
					+ movement.direction() + " " + movement.kind() + " " + movement.memo())
				.toList());
		assertEquals(1, history.waiting());
		assertEquals(6, history.inBlocks());
		assertEquals(4, history.replay().blocks());
	}

	@Test
	@DisplayName("only an account somebody can be paid at is named on the other side")
	void history_namesTheAccountOnTheOtherSide() throws IOException
	{
		String payersAccount = AddressText.ofAccount(TransactionSigner.asBytes(payer.getPublic()),
			Chain.TEST_IDENTIFIER);

		List<HistoryRow> rows = WalletHistorySupport.history(chainFile, this::opened).rows();

		for (HistoryRow row : rows)
		{
			boolean fromOrToAnAccount = row.movement().direction() == Direction.IN
				&& row.movement().kind() != Kind.BLOCK_REWARD
				|| row.movement().direction() == Direction.OUT
					&& row.movement().kind() == Kind.TRANSFER;
			assertEquals(fromOrToAnAccount ? payersAccount : "", row.otherAccount(),
				row.movement().toString());
		}
		assertEquals(3,
			rows.stream().filter(row -> payersAccount.equals(row.otherAccount())).count(),
			"two payments from the payer and one to it");
	}

	@Test
	@DisplayName("what came in less what went out is what the replay says the wallet holds")
	void history_addsUpToTheBalance() throws IOException
	{
		ChainState state = Replay.verify(chain).finalState();

		HistoryReading history = WalletHistorySupport.history(chainFile, this::opened);

		assertEquals(state.balanceOf(wallet.spendKey(SignatureSuite.ED25519)),
			history.received().minus(history.spent()),
			"everything is on the account, the one-time payment was swept");
	}

	@Test
	@DisplayName("a transfer that is in the waiting list and in a block already is listed once, with its block")
	void aTransferInBoth_isListedOnce_withItsBlock() throws IOException
	{
		SignedTransaction rent = chain.getLast().transactions().stream()
			.filter(transfer -> "the rent".equals(transfer.body().memo())).findFirst()
			.orElseThrow();
		new ChainFile(chainFile).writePending(List.of(rent));

		HistoryReading history = WalletHistorySupport.history(chainFile, this::opened);

		assertEquals(List.of(3L),
			history.rows().stream().map(HistoryRow::movement)
				.filter(movement -> "the rent".equals(movement.memo()))
				.map(movement -> movement.height()).toList());
		assertEquals(0, history.waiting());
	}

	@Test
	@DisplayName("a wallet nothing ever moved for has an empty history, and the chain was read all the same")
	void anotherWallet_hasNoHistory() throws IOException
	{
		HistoryReading history = WalletHistorySupport.history(chainFile, Wallet::create);

		assertEquals(List.of(), history.rows());
		assertEquals(Amount.ZERO, history.received());
		assertEquals(Amount.ZERO, history.spent());
		assertEquals(4, history.replay().blocks());
	}

	@Test
	@DisplayName("a chain that does not verify has no history at all")
	void aBrokenChain_hasNoHistory() throws IOException
	{
		List<BlockBody> tampered = new ArrayList<>(chain);
		BlockBody last = tampered.removeLast();
		tampered.add(new BlockBody(last.chainIdentifier(), last.height(), Bytes.of(new byte[32]),
			last.beneficiary(), last.transactions(), last.timestamp(), last.difficulty(),
			last.pun()));
		Path broken = Files.write(directory.resolve("tampered.lethenon"),
			CanonicalEncoding.encodeChain(tampered));

		assertThrows(ChainRejected.class, () -> WalletHistorySupport.history(broken, this::opened));
	}

	@Test
	@DisplayName("a chain file of the old format is not converted by reading its history (#581)")
	void aChainFileOfTheOldFormat_isNotConverted() throws IOException
	{
		Path oldFormat = directory.resolve("old.lethenon");
		byte[] content = CanonicalEncoding.encodeChain(chain);
		Files.write(oldFormat, content);

		assertThrows(UnconvertedChainFile.class,
			() -> WalletHistorySupport.history(oldFormat, this::opened));

		assertArrayEquals(content, Files.readAllBytes(oldFormat));
	}
}
