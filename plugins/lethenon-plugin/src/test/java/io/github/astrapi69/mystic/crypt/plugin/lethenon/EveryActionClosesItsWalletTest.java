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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Wallet;

/**
 * An action opens a wallet for itself and closes it, which overwrites the wallet's entropy and its
 * seed (lethenon#311). A closed wallet refuses to give out its words, and that is how these tests
 * see it: the wallet each action opens is one the test holds
 */
class EveryActionClosesItsWalletTest
{

	private static final long NOW = 1_759_000_240_000L;

	/** An action of the plugin that opens a wallet */
	@FunctionalInterface
	interface Action
	{

		/** Runs the action on a chain file with the wallet the source opens */
		void run(Path chainFile, WalletSource source) throws IOException;
	}

	@TempDir
	Path directory;

	private Path chainFile;

	private Wallet wallet;

	@BeforeEach
	void writeAChainThatPaysTheWallet() throws Exception
	{
		wallet = Wallet.create();
		KeyPair payer = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		chainFile = directory.resolve("chain.lethenon");
		new ChainFile(chainFile).write(LethenonFixtures.aChainPayingTheWallet(payer, wallet));
	}

	static Stream<Arguments> actions()
	{
		return Stream.of(
			action("send", (chain, source) -> TransferSupport.send(transferOn(chain), source)),
			action("take payments over",
				(chain, source) -> SweepSupport.sweep(new SweepOrder(chain, null, "", "swept"),
					source)),
			action("read a balance",
				(chain, source) -> WalletBalanceSupport.balance(chain, source)),
			action("mine",
				(chain,
					source) -> MiningSupport.mine(new MiningOrder(chain, null,
						ChainKind.TEST_NETWORK, "a pun for the test", 10_000_000L), source, NOW)),
			action("run a node that mines", (chain, source) -> NodeSupport
				.startWith(new NodeOrder(chain, "0", "", true, null, "a pun for the test"), source)
				.close()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("actions")
	@DisplayName("the wallet an action opened is closed when the action is done")
	void theWallet_isClosed_whenTheActionIsDone(final String name, final Action action)
		throws IOException
	{
		action.run(chainFile, () -> wallet);

		assertClosed(wallet);
	}

	static Stream<Arguments> refusedActions()
	{
		return Stream.of(
			action("send more than the wallet has",
				(chain, source) -> TransferSupport
					.send(new TransferOrder(chain, null, SignatureSuite.ED25519,
						transferOn(chain).recipient(), "1000000", "0", "too much"), source)),
			action("take payments over from a chain file that is not there",
				(chain, source) -> SweepSupport.sweep(
					new SweepOrder(chain.resolveSibling("none.lethenon"), null, "", "swept"),
					source)),
			action("read a balance from a chain file that is not there",
				(chain, source) -> WalletBalanceSupport
					.balance(chain.resolveSibling("none.lethenon"), source)),
			action("mine without finding a block",
				(chain, source) -> MiningSupport.mine(
					new MiningOrder(chain, null, ChainKind.TEST_NETWORK, "a pun for the test", 0L),
					source, NOW)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("refusedActions")
	@DisplayName("the wallet is closed when the action is refused, too")
	void theWallet_isClosed_whenTheActionIsRefused(final String name, final Action action)
	{
		assertThrows(Exception.class, () -> action.run(chainFile, () -> wallet));

		assertClosed(wallet);
	}

	@Test
	@DisplayName("an open wallet does give out its words, so the check above says something")
	void anOpenWallet_givesOutItsWords()
	{
		assertEquals(24,
			assertDoesNotThrow(() -> new String(wallet.phraseChars())).split(" ").length);
	}

	private static void assertClosed(final Wallet opened)
	{
		assertThrows(IllegalStateException.class, opened::phraseChars,
			"the wallet still gives out its 24 words");
	}

	private static Arguments action(final String name, final Action action)
	{
		return Arguments.of(name, action);
	}

	private static TransferOrder transferOn(final Path chain)
	{
		String recipient = TransactionSigner
			.asBytes(TransactionSigner.newKeyPair(SignatureSuite.ED25519).getPublic()).toString();
		return new TransferOrder(chain, null, SignatureSuite.ED25519, recipient, "1", "0.1",
			"a test");
	}
}
