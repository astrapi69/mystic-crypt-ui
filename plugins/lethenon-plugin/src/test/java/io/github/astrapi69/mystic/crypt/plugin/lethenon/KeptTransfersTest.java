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
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.Destination;
import io.github.astrapi69.lethenon.OneTimeAddresses;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.TransactionBody;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Wallet;

/**
 * What a wallet's entry keeps of the transfers that wait (#921): how it is written, what a reading
 * of a chain file changes in it, and which of them that reading can judge
 */
class KeptTransfersTest
{

	private static final Bytes ACCOUNT = key(1);

	private static final Instant FILE = Instant.parse("2026-12-29T22:39:11.694092066Z");

	private static final Instant OTHER_FILE = Instant.parse("2026-12-30T08:00:00Z");

	private final TransactionBody first = transfer(0L, "the first");

	private final TransactionBody second = transfer(1L, "");

	@ParameterizedTest(name = "a transfer of an {0} account")
	@EnumSource(value = SignatureSuite.class)
	@DisplayName("what is written is read back, amounts, recipients and notes included")
	void whatIsWritten_isReadBack(final SignatureSuite suite)
	{
		Bytes account = TransactionSigner.asBytes(TransactionSigner.newKeyPair(suite).getPublic());
		TransactionBody direct = new TransactionBody(Chain.TEST_IDENTIFIER, 7L, account,
			Destination.direct(key(3)), Amount.parseLeth("1.5"), Amount.parseLeth("0.1"),
			"für die Kameras = 1 2 3");
		TransactionBody hidden = new TransactionBody(
			Chain.TEST_IDENTIFIER, 8L, account, OneTimeAddresses
				.destinationFor(Wallet.create().address(), OneTimeAddresses.newEphemeralKeyPair()),
			Amount.ofLethe(1L), Amount.ZERO, "");
		KeptTransfers kept = KeptTransfers.none().after(FILE, waiting(direct)).after(OTHER_FILE,
			waiting(hidden));

		assertEquals(Optional.of(kept), KeptTransfers.parse(kept.text()));
	}

	@Test
	@DisplayName("the value is one line, so that a field that holds one line does not change it")
	void theValue_isOneLine()
	{
		String text = KeptTransfers.none().after(FILE, waiting(first, second)).text();

		assertEquals(3, text.split(" ").length, text);
		assertFalse(text.contains("\n"), text);
	}

	@Test
	@DisplayName("nothing kept is an empty value, and an empty value is nothing kept")
	void nothingKept_isAnEmptyValue()
	{
		assertEquals("", KeptTransfers.none().text());
		assertEquals(Optional.of(KeptTransfers.none()), KeptTransfers.parse(""));
	}

	@Test
	@DisplayName("a value of a later version is not read, so that it can be left as it is")
	void aLaterVersion_isNotRead()
	{
		assertEquals(Optional.empty(), KeptTransfers.parse("2 something else"));
	}

	@ParameterizedTest(name = "\"{0}\"")
	@ValueSource(strings = { "nonsense", "=", "2026-12-29T22:39:11Z=", "2026-12-29T22:39:11Z=00",
			"2026-12-29T22:39:11Z=xy", "yesterday=0100" })
	@DisplayName("a transfer that cannot be read is left out, and the others are still known")
	void anUnreadableTransfer_isLeftOut(final String unreadable)
	{
		KeptTransfers kept = KeptTransfers.none().after(FILE, waiting(first));

		assertEquals(Optional.of(kept), KeptTransfers.parse(kept.text() + " " + unreadable));
	}

	@Test
	@DisplayName("a transfer that waits is kept once, however often it is read")
	void aWaitingTransfer_isKeptOnce()
	{
		KeptTransfers once = KeptTransfers.none().after(FILE, waiting(first));

		assertEquals(Set.of(new KeptTransfers.Kept(FILE, first)), once.all());
		assertEquals(once, once.after(FILE, waiting(first)));
	}

	@Test
	@DisplayName("a transfer in a block leaves, whichever chain file it waited next to")
	void aMinedTransfer_leaves()
	{
		KeptTransfers kept = KeptTransfers.none().after(FILE, waiting(first, second));

		assertEquals(Set.of(new KeptTransfers.Kept(FILE, second)),
			kept.after(OTHER_FILE, mined(first)).all());
	}

	@Test
	@DisplayName("a transfer a miner took between the two looks at the waiting list is in a block, so it is not kept")
	void aTransferMinedDuringTheReading_isNotKept()
	{
		assertEquals(KeptTransfers.none(), KeptTransfers.none().after(FILE,
			new WalletTransfers(Set.of(ACCOUNT), Set.of(first), Set.of(first))));
	}

	@Test
	@DisplayName("a transfer found nowhere stays until the person took note")
	void aDroppedTransfer_staysUntilTheNoticeWasRead()
	{
		KeptTransfers kept = KeptTransfers.none().after(FILE, waiting(first, second));

		assertEquals(kept, kept.after(FILE, waiting()));
		assertEquals(Set.of(new KeptTransfers.Kept(FILE, second)),
			kept.without(FILE, List.of(first)).all());
	}

	@Test
	@DisplayName("only the chain file a transfer waits next to can call it not paid")
	void aTransfer_isJudgedByItsOwnChainFile()
	{
		KeptTransfers kept = KeptTransfers.none().after(FILE, waiting(first));

		assertEquals(Set.of(first), kept.nextTo(FILE));
		assertEquals(Set.of(), kept.nextTo(OTHER_FILE));
	}

	@Test
	@DisplayName("a transfer that waits next to two chain files is kept for each, and taking note of it next to one leaves the other")
	void takingNote_isForOneChainFile()
	{
		KeptTransfers kept = KeptTransfers.none().after(FILE, waiting(first)).after(OTHER_FILE,
			waiting(first));

		assertEquals(Set.of(new KeptTransfers.Kept(OTHER_FILE, first)),
			kept.without(FILE, List.of(first)).all());
	}

	static Stream<Arguments> transfersInABlock()
	{
		return Stream.of(
			Arguments.of("the next one of the account", transfer(1L, "a later one"), true),
			Arguments.of("one of another account in the same place",
				new TransactionBody(Chain.TEST_IDENTIFIER, 0L, key(2), Destination.direct(key(3)),
					Amount.ofLeth(1L), Amount.ZERO, ""),
				true),
			Arguments.of("one of another chain in the same place",
				new TransactionBody("another-chain", 0L, ACCOUNT, Destination.direct(key(3)),
					Amount.ofLeth(1L), Amount.ZERO, ""),
				true),
			Arguments.of("another one in the same place", transfer(0L, "sent instead"), false));
	}

	@ParameterizedTest(name = "{0}: kept {2}")
	@MethodSource("transfersInABlock")
	@DisplayName("a transfer that waits next to another chain file leaves when a block holds another one in its place, so that it cannot stay for ever")
	void anotherTransferInItsPlace_endsTheKeeping(final String description,
		final TransactionBody inABlock, final boolean kept)
	{
		KeptTransfers before = KeptTransfers.none().after(FILE, waiting(first));

		assertEquals(kept ? before : KeptTransfers.none(),
			before.after(OTHER_FILE, mined(inABlock)));
		assertEquals(before, before.after(FILE, mined(inABlock)),
			"next to its own file it is named first");
	}

	private static WalletTransfers waiting(final TransactionBody... transfers)
	{
		return new WalletTransfers(Set.of(ACCOUNT), new LinkedHashSet<>(List.of(transfers)),
			Set.of());
	}

	private static WalletTransfers mined(final TransactionBody... transfers)
	{
		return new WalletTransfers(Set.of(ACCOUNT), Set.of(), Set.of(transfers));
	}

	private static TransactionBody transfer(final long nonce, final String memo)
	{
		return new TransactionBody(Chain.TEST_IDENTIFIER, nonce, ACCOUNT,
			Destination.direct(key(3)), Amount.ofLeth(1L), Amount.ZERO, memo);
	}

	private static Bytes key(final int fill)
	{
		byte[] encoded = new byte[32];
		Arrays.fill(encoded, (byte)fill);
		return Bytes.of(encoded);
	}
}
