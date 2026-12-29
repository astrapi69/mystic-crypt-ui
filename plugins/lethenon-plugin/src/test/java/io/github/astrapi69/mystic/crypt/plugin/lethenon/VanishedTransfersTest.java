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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.Destination;
import io.github.astrapi69.lethenon.Genesis;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.SignedTransaction;
import io.github.astrapi69.lethenon.TransactionBody;

/**
 * What the overview remembers of the transfers it saw waiting (#921): one that is gone from the
 * waiting list and in no block has vanished, any other has not
 */
class VanishedTransfersTest
{

	private static final Bytes ACCOUNT = key(1);

	private static final Bytes OTHER_ACCOUNT = key(2);

	private static final Path CHAIN = Path.of("chain.lethenon");

	private static final Path OTHER_CHAIN = Path.of("other.lethenon");

	private final UUID wallet = UUID.randomUUID();

	private final VanishedTransfers memory = new VanishedTransfers();

	private final SignedTransaction first = transfer(ACCOUNT, 0L);

	private final SignedTransaction second = transfer(ACCOUNT, 1L);

	@Test
	@DisplayName("a transfer that waits has not vanished")
	void aWaitingTransfer_hasNotVanished()
	{
		assertEquals(List.of(), memory.after(wallet, CHAIN, waiting(first)));
	}

	@Test
	@DisplayName("a transfer seen waiting that is in neither the waiting list nor a block has vanished, in every reading from then on")
	void aDroppedTransfer_hasVanished()
	{
		memory.after(wallet, CHAIN, waiting(first, second));

		assertEquals(List.of(first), memory.after(wallet, CHAIN, waiting(second)));
		assertEquals(List.of(first, second), memory.after(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("a transfer that reached a block has not vanished, and has once a longer fork leaves it out")
	void aMinedTransfer_vanishesOnlyWithItsBlock()
	{
		memory.after(wallet, CHAIN, waiting(first));

		assertEquals(List.of(), memory.after(wallet, CHAIN, mined(first)));
		assertEquals(List.of(first), memory.after(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("a transfer that waits again has not vanished")
	void aTransferThatWaitsAgain_hasNotVanished()
	{
		memory.after(wallet, CHAIN, waiting(first));
		memory.after(wallet, CHAIN, waiting());

		assertEquals(List.of(), memory.after(wallet, CHAIN, waiting(first)));
	}

	@Test
	@DisplayName("a transfer never seen waiting is not known, so it cannot vanish")
	void aTransferNeverSeen_isNotKnown()
	{
		assertEquals(List.of(), memory.after(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("another wallet and another chain file have a memory of their own")
	void anotherWalletOrChain_isApart()
	{
		memory.after(wallet, CHAIN, waiting(first));

		assertEquals(List.of(), memory.after(UUID.randomUUID(), CHAIN, waiting()));
		assertEquals(List.of(), memory.after(wallet, OTHER_CHAIN, waiting()));
		assertEquals(List.of(first), memory.after(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("what was understood is not named again, what vanishes later is")
	void whatWasUnderstood_isNotNamedAgain()
	{
		memory.after(wallet, CHAIN, waiting(first, second));

		memory.understood(wallet, CHAIN, List.of(first));

		assertEquals(List.of(second), memory.after(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("after forgetting nothing is known")
	void afterForgetting_nothingIsKnown()
	{
		memory.after(wallet, CHAIN, waiting(first));

		memory.forget();

		assertEquals(List.of(), memory.after(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("a reading takes the wallet's own transfers alone, from the waiting list and from every block")
	void aReading_takesTheWalletsOwnTransfers()
	{
		SignedTransaction foreign = transfer(OTHER_ACCOUNT, 0L);

		WalletTransfers read = WalletTransfers.of(List.of(first, foreign),
			List.of(block(0L, List.of()), block(1L, List.of(second, foreign))), List.of(ACCOUNT));

		assertEquals(new WalletTransfers(Set.of(first), Set.of(second)), read);
	}

	private static WalletTransfers waiting(final SignedTransaction... transfers)
	{
		return new WalletTransfers(new LinkedHashSet<>(List.of(transfers)), Set.of());
	}

	private static WalletTransfers mined(final SignedTransaction... transfers)
	{
		return new WalletTransfers(Set.of(), Set.of(transfers));
	}

	private static Bytes key(final int fill)
	{
		byte[] encoded = new byte[32];
		Arrays.fill(encoded, (byte)fill);
		return Bytes.of(encoded);
	}

	/** A transfer nobody signed: the memory compares transfers, it verifies none */
	private static SignedTransaction transfer(final Bytes sender, final long nonce)
	{
		return new SignedTransaction(
			new TransactionBody(Chain.TEST_IDENTIFIER, nonce, sender, Destination.direct(key(3)),
				Amount.ofLeth(1L), Amount.ZERO, ""),
			SignatureSuite.ED25519, Bytes.of(new byte[64]));
	}

	private static BlockBody block(final long height, final List<SignedTransaction> transactions)
	{
		return new BlockBody(Chain.TEST_IDENTIFIER, height, Bytes.of(new byte[32]), Genesis.NOBODY,
			new ArrayList<>(transactions), 1_759_000_000_000L + height, 1, "a pun");
	}
}
