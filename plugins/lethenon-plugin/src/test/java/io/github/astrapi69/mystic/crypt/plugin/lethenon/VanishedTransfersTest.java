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
import java.security.KeyPair;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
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
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;

/**
 * What the overview remembers of the transfers it saw waiting (#921): one that is gone from the
 * waiting list and in no block has vanished, any other has not
 */
class VanishedTransfersTest
{

	private static final Bytes ACCOUNT = key(1);

	private static final Path CHAIN = Path.of("chain.lethenon");

	private static final Path OTHER_CHAIN = Path.of("other.lethenon");

	private static final Optional<Instant> MADE = Optional
		.of(Instant.parse("2026-12-29T22:39:11.694092066Z"));

	private final UUID wallet = UUID.randomUUID();

	/** Without a vault, so that this is the memory of the open window alone */
	private final VanishedTransfers memory = new VanishedTransfers(new LethenonVault());

	private final TransactionBody first = transfer(ACCOUNT, 0L);

	private final TransactionBody second = transfer(ACCOUNT, 1L);

	@Test
	@DisplayName("a transfer that waits has not vanished")
	void aWaitingTransfer_hasNotVanished()
	{
		assertEquals(List.of(), read(wallet, CHAIN, waiting(first)));
	}

	@Test
	@DisplayName("a transfer seen waiting that is in neither the waiting list nor a block has vanished, in every reading from then on")
	void aDroppedTransfer_hasVanished()
	{
		read(wallet, CHAIN, waiting(first, second));

		assertEquals(List.of(first), read(wallet, CHAIN, waiting(second)));
		assertEquals(List.of(first, second), read(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("a transfer that reached a block has not vanished, and has once a longer fork leaves it out")
	void aMinedTransfer_vanishesOnlyWithItsBlock()
	{
		read(wallet, CHAIN, waiting(first));

		assertEquals(List.of(), read(wallet, CHAIN, mined(first)));
		assertEquals(List.of(first), read(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("a transfer that waits again has not vanished")
	void aTransferThatWaitsAgain_hasNotVanished()
	{
		read(wallet, CHAIN, waiting(first));
		read(wallet, CHAIN, waiting());

		assertEquals(List.of(), read(wallet, CHAIN, waiting(first)));
	}

	@Test
	@DisplayName("a transfer never seen waiting is not known, so it cannot vanish")
	void aTransferNeverSeen_isNotKnown()
	{
		assertEquals(List.of(), read(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("another wallet and another chain file have a memory of their own")
	void anotherWalletOrChain_isApart()
	{
		read(wallet, CHAIN, waiting(first));

		assertEquals(List.of(), read(UUID.randomUUID(), CHAIN, waiting()));
		assertEquals(List.of(), read(wallet, OTHER_CHAIN, waiting()));
		assertEquals(List.of(first), read(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("what was understood is not named again, what vanishes later is")
	void whatWasUnderstood_isNotNamedAgain()
	{
		read(wallet, CHAIN, waiting(first, second));

		memory.understood(wallet, CHAIN, List.of(first));

		assertEquals(List.of(second), read(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("after forgetting nothing is known")
	void afterForgetting_nothingIsKnown()
	{
		read(wallet, CHAIN, waiting(first));

		memory.forget();

		assertEquals(List.of(), read(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("what was understood and waits again is named once more when it is dropped again")
	void whatWasUnderstoodAndWaitsAgain_isNamedWhenItIsDroppedAgain()
	{
		read(wallet, CHAIN, waiting(first));
		memory.understood(wallet, CHAIN, List.of(first));

		assertEquals(List.of(), read(wallet, CHAIN, waiting(first)));
		assertEquals(List.of(first), read(wallet, CHAIN, waiting()));
	}

	@Test
	@DisplayName("a chain file whose age the file system does not record is remembered by the open window, and the entry is left alone")
	void aFileWithoutAnAge_isRememberedByTheWindowAlone()
	{
		LethenonVault vault = new LethenonVault();
		InMemoryVaultAccess entries = new InMemoryVaultAccess();
		vault.connect(entries);
		UUID entry = vault.restore(Wallet.create().phrase().toCharArray(),
			ThrowawayPasswords.next(), WalletNetwork.TESTNET);
		VanishedTransfers window = new VanishedTransfers(vault);
		window.after(window.begin(entry, CHAIN), Optional.empty(), waiting(first));

		assertEquals(List.of(first),
			window.after(window.begin(entry, CHAIN), Optional.empty(), waiting()));
		assertEquals(0, entries.changes);
	}

	@Test
	@DisplayName("a transfer of an account the reading did not look for is not called not paid")
	void aTransferOfAnAccountNotRead_isNotNamed()
	{
		read(wallet, CHAIN, waiting(first));

		assertEquals(List.of(),
			read(wallet, CHAIN, new WalletTransfers(Set.of(key(2)), Set.of(), Set.of())));
	}

	@Test
	@DisplayName("what a later version of the plugin keeps in the entry is neither read nor written over")
	void whatALaterVersionKeeps_staysAsItIs()
	{
		LethenonVault vault = new LethenonVault();
		InMemoryVaultAccess entries = new InMemoryVaultAccess();
		vault.connect(entries);
		UUID entry = vault.restore(Wallet.create().phrase().toCharArray(),
			ThrowawayPasswords.next(), WalletNetwork.TESTNET);
		VaultWalletEntry.change(entries.stored.getFirst(), stored -> stored
			.setProperty(WalletEntry.WAITING, "2 something else".toCharArray(), false));

		VanishedTransfers window = new VanishedTransfers(vault);
		window.after(window.begin(entry, CHAIN), MADE, waiting(first));

		assertEquals(0, entries.changes);
		assertEquals("2 something else",
			VaultEntryProperties.valuesOf(entries.stored.getFirst()).get(WalletEntry.WAITING));
	}

	@Test
	@DisplayName("a reading takes the wallet's own transfers alone, from the waiting list and from every block")
	void aReading_takesTheWalletsOwnTransfers()
	{
		KeyPair own = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		KeyPair foreign = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		SignedTransaction ownWaiting = signed(own, 0L, own);
		SignedTransaction ownMined = signed(own, 1L, own);

		Bytes account = TransactionSigner.asBytes(own.getPublic());

		WalletTransfers read = WalletTransfers.of(List.of(ownWaiting, signed(foreign, 0L, foreign)),
			List.of(block(0L, List.of()),
				block(1L, List.of(ownMined, signed(foreign, 1L, foreign)))),
			List.of(account));

		assertEquals(new WalletTransfers(Set.of(account), Set.of(ownWaiting.body()),
			Set.of(ownMined.body())), read);
	}

	@Test
	@DisplayName("a waiting transfer that names the wallet's account and that another key signed is not the wallet's")
	void aTransferAnotherKeySigned_isNotTheWallets()
	{
		KeyPair own = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		KeyPair foreign = TransactionSigner.newKeyPair(SignatureSuite.ED25519);

		Bytes account = TransactionSigner.asBytes(own.getPublic());

		assertEquals(new WalletTransfers(Set.of(account), Set.of(), Set.of()),
			WalletTransfers.of(List.of(signed(own, 0L, foreign)), List.of(), List.of(account)));
	}

	/** One reading from its beginning to its end */
	private List<TransactionBody> read(final UUID reader, final Path chainFile,
		final WalletTransfers found)
	{
		return memory.after(memory.begin(reader, chainFile), MADE, found);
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

	private static Bytes key(final int fill)
	{
		byte[] encoded = new byte[32];
		Arrays.fill(encoded, (byte)fill);
		return Bytes.of(encoded);
	}

	/** A transfer nobody signed: the memory compares transfers, it verifies none */
	private static TransactionBody transfer(final Bytes sender, final long nonce)
	{
		return new TransactionBody(Chain.TEST_IDENTIFIER, nonce, sender, Destination.direct(key(3)),
			Amount.ofLeth(1L), Amount.ZERO, "");
	}

	private static SignedTransaction signed(final KeyPair sender, final long nonce,
		final KeyPair signer)
	{
		return TransactionSigner.sign(
			transfer(TransactionSigner.asBytes(sender.getPublic()), nonce), SignatureSuite.ED25519,
			signer.getPrivate());
	}

	private static BlockBody block(final long height, final List<SignedTransaction> transactions)
	{
		return new BlockBody(Chain.TEST_IDENTIFIER, height, Bytes.of(new byte[32]), Genesis.NOBODY,
			new ArrayList<>(transactions), 1_759_000_000_000L + height, 1, "a pun");
	}
}
