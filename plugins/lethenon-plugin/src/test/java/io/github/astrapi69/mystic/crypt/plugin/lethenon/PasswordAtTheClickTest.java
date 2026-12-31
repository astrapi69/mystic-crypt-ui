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

import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.textOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.security.KeyPair;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;

import javax.swing.JComponent;
import javax.swing.JPanel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * The password of the wallet is asked at the click, for that action only, and overwritten
 * afterwards (A2.2 of #804): the five windows that open a wallet have no password field, Cancel in
 * the question leaves the action undone and says so, and a node asks only when it mines.
 */
class PasswordAtTheClickTest
{

	private static final String CANCELLED = "you cancelled before the wallet was opened";

	@TempDir
	Path configuration;

	@TempDir
	Path directory;

	private LethenonVault vault;

	private Wallet wallet;

	private char[] password;

	private Path chainFile;

	@BeforeEach
	void aVaultWalletAndAChainPayingIt() throws Exception
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configuration.toString());
		vault = new LethenonVault();
		vault.connect(new InMemoryVaultAccess());
		wallet = Wallet.create();
		password = ThrowawayPasswords.next();
		KeyPair payer = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		chainFile = LethenonFixtures.written(directory.resolve("chain.lethenon"),
			LethenonFixtures.aChainPayingTheWallet(payer, wallet));
		vault.restore(wallet.phrase().toCharArray(), password.clone(), WalletNetwork.TESTNET);
		vault.choose(vault.wallets().get(0));
	}

	@AfterEach
	void releaseTheConfiguration()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	/**
	 * A window that opens a wallet, built over a vault
	 *
	 * @param name
	 *            the window's title
	 * @param build
	 *            how the window is built over the vault
	 */
	record WalletWindow(String name, Function<LethenonVault, JPanel> build) {
		@Override
		public String toString()
		{
			return name;
		}
	}

	/**
	 * The click of a window that opens the vault's wallet once
	 *
	 * @param name
	 *            the window's title
	 * @param purpose
	 *            what the window asks the password for
	 * @param notDone
	 *            how the window's result line begins when the action did not happen
	 * @param click
	 *            builds the window over the test's vault and chain, answers its password question
	 *            with the given one, clicks, and gives the window back
	 */
	record Click(String name, String purpose, String notDone,
		BiFunction<PasswordAtTheClickTest, PasswordQuestion, JPanel> click) {
		@Override
		public String toString()
		{
			return name;
		}
	}

	static Stream<WalletWindow> theSixWindows()
	{
		return Stream.of(
			new WalletWindow("Send LETH",
				vault -> new LethenonSendPanel(ChainConversionConsent.ASK, vault,
					new NoNetworkQuestion(), Locale.ENGLISH)),
			new WalletWindow("Mine a Pun",
				vault -> new LethenonMinePanel(ChainConversionConsent.ASK, vault, Locale.ENGLISH)),
			new WalletWindow("Sweep One-Time Payments",
				vault -> new LethenonSweepPanel(ChainConversionConsent.ASK, vault, Locale.ENGLISH)),
			new WalletWindow("Show a Balance",
				vault -> new LethenonBalancePanel(ChainConversionConsent.ASK, vault,
					Locale.ENGLISH)),
			new WalletWindow("Show the History",
				vault -> new LethenonHistoryPanel(ChainConversionConsent.ASK, vault,
					Locale.ENGLISH)),
			new WalletWindow("Run a Node",
				vault -> new LethenonNodePanel(ChainConversionConsent.ASK, vault, Locale.ENGLISH)));
	}

	static Stream<Click> theFiveClicks()
	{
		return Stream.of(
			new Click("Send LETH", "to sign the transfer", "the transfer was not signed",
				PasswordAtTheClickTest::send),
			new Click("Mine a Pun", "to mine a block for it", "no block was mined",
				PasswordAtTheClickTest::mine),
			new Click("Sweep One-Time Payments", "to sweep its one-time payments",
				"nothing was swept", PasswordAtTheClickTest::sweep),
			new Click("Show a Balance", "to read its balance", "the balance could not be read",
				PasswordAtTheClickTest::balance),
			new Click("Show the History", "to read its history", "the history could not be read",
				PasswordAtTheClickTest::history));
	}

	@ParameterizedTest(name = "{0} has no password field")
	@MethodSource("theSixWindows")
	void theWindow_hasNoPasswordField(final WalletWindow window)
	{
		JPanel panel = window.build().apply(vault);

		assertEquals(List.of(), Windows.named(panel).stream().map(JComponent::getName)
			.filter("txtPassword"::equals).toList(), "the password is asked at the click");
	}

	@ParameterizedTest(name = "Cancel in the password question of {0} leaves the chain as it was and says so")
	@MethodSource("theFiveClicks")
	void cancel_leavesTheActionUndone(final Click click) throws Exception
	{
		TypedPassword question = TypedPassword.cancelling();

		JPanel panel = click.click().apply(this, question);

		assertEquals(List.of(click.purpose()), question.purposes(),
			"asked once, at the click, for this action");
		assertEquals(click.notDone() + ": " + CANCELLED, textOf(panel, "lblResult"));
		assertEquals(3, new ChainFile(chainFile).require().size(), "no block was added");
		assertEquals(List.of(), new ChainFile(chainFile).readPending(), "nothing was signed");
	}

	@Test
	@DisplayName("the password asked at the click reads the balance, once, and is overwritten afterwards")
	void theAskedPassword_readsTheBalance_andIsOverwritten()
	{
		TypedPassword question = TypedPassword.typing(password);

		JPanel panel = balance(question);

		assertEquals("You hold 3.00000000 LETH, and 5.00000000 LETH came to your address and "
			+ "waits for a sweep.", textOf(panel, "txtAnswer"), textOf(panel, "lblResult"));
		assertEquals(List.of("to read its balance"), question.purposes());
		assertTrue(question.everyAnswerOverwritten(), "the password is overwritten after the read");
	}

	@Test
	@DisplayName("Cancel in the password question of a mining node starts no node and says so")
	void cancel_ofAMiningNode_startsNoNode()
	{
		LethenonNodePanel panel = new LethenonNodePanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.getModelObject().setMine(true);
		TypedPassword question = TypedPassword.cancelling();
		panel.askThePasswordWith(question);

		panel.onStart();

		assertFalse(panel.getModelObject().isStarting(), "no node is starting");
		assertEquals(List.of("to mine with it while the node runs"), question.purposes());
		assertEquals("the node was not started: " + CANCELLED, textOf(panel, "lblResult"));
	}

	@Test
	@DisplayName("a node that does not mine asks no password")
	void aNodeThatDoesNotMine_asksNoPassword() throws Exception
	{
		LethenonNodePanel panel = new LethenonNodePanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(directory.resolve("not-there.lethenon").toString());
		panel.getModelObject().setMine(false);
		TypedPassword question = TypedPassword.typing(password);
		panel.askThePasswordWith(question);

		panel.onStart();
		long deadline = System.currentTimeMillis() + 30_000;
		while (panel.getModelObject().isStarting() && System.currentTimeMillis() < deadline)
		{
			Thread.sleep(20);
		}

		assertFalse(panel.getModelObject().isStarting(), "the start has ended");
		assertEquals(List.of(), question.purposes(), "a node that does not mine opens no wallet");
	}

	private JPanel send(final PasswordQuestion question)
	{
		LethenonSendPanel panel = new LethenonSendPanel(ChainConversionConsent.ASK, vault,
			new NoNetworkQuestion(), Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.getModelObject().setRecipient(TransactionSigner
			.asBytes(TransactionSigner.newKeyPair(SignatureSuite.ED25519).getPublic()).toString());
		panel.getModelObject().setAmount("1");
		panel.getModelObject().setFee("0.01");
		panel.askThePasswordWith(question);
		panel.onSend();
		return panel;
	}

	private JPanel mine(final PasswordQuestion question)
	{
		LethenonMinePanel panel = new LethenonMinePanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.askThePasswordWith(question);
		panel.onMine();
		return panel;
	}

	private JPanel sweep(final PasswordQuestion question)
	{
		LethenonSweepPanel panel = new LethenonSweepPanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.getModelObject().setFee("0.1");
		panel.askThePasswordWith(question);
		panel.onSweep();
		return panel;
	}

	private JPanel balance(final PasswordQuestion question)
	{
		LethenonBalancePanel panel = new LethenonBalancePanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.askThePasswordWith(question);
		panel.onShow();
		return panel;
	}

	private JPanel history(final PasswordQuestion question)
	{
		LethenonHistoryPanel panel = new LethenonHistoryPanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.askThePasswordWith(question);
		panel.onShow();
		return panel;
	}

	/**
	 * The vault's wallet is on the test network, so a send asks no network question; one that does
	 * fails the test instead of waiting for a dialog
	 */
	private static final class NoNetworkQuestion implements SendConfirmation
	{
		@Override
		public boolean confirmMainNetwork(final JComponent parent,
			final MainNetworkTransfer transfer)
		{
			throw new AssertionError("a send from a test network wallet asks no question");
		}

		@Override
		public Optional<NetworkKind> askNetwork(final JComponent parent)
		{
			throw new AssertionError("a send from a test network wallet asks no question");
		}
	}
}
