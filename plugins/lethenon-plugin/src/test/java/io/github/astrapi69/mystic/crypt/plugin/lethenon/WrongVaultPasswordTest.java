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

import java.nio.file.Path;
import java.security.KeyPair;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import java.util.stream.Stream;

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
 * A password that does not open the vault's wallet ends the click in the failure pattern of draft
 * 07 (#710), "The wallet password is not right.", with the wallet named under the details. Send
 * LETH, Mine a Pun, Sweep One-Time Payments and Show a Balance caught the refusals of a wallet file
 * only, so the library's {@link SecurityException} left the click without an answer since the
 * vault's wallet came to these windows (#706). An empty password is asked for, not tried, as for a
 * wallet file.
 */
class WrongVaultPasswordTest
{

	private static final String WRONG = "this password does not open lethenon wallet (testnet) "
		+ "from the vault; type it again, the password of the wallet, not of the vault";

	@TempDir
	Path configuration;

	@TempDir
	Path directory;

	private LethenonVault vault;

	private Path chainFile;

	private String recipient;

	@BeforeEach
	void aVaultWalletAndAChainPayingIt() throws Exception
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configuration.toString());
		vault = new LethenonVault();
		vault.connect(new InMemoryVaultAccess());
		Wallet wallet = Wallet.create();
		KeyPair payer = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		chainFile = LethenonFixtures.written(directory.resolve("chain.lethenon"),
			LethenonFixtures.aChainPayingTheWallet(payer, wallet));
		vault.restore(wallet.phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.TESTNET);
		vault.choose(vault.wallets().get(0));
		recipient = TransactionSigner
			.asBytes(TransactionSigner.newKeyPair(SignatureSuite.ED25519).getPublic()).toString();
	}

	@AfterEach
	void releaseTheConfiguration()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	/**
	 * The click of a window that opens the vault's wallet once
	 *
	 * @param name
	 *            the window's title
	 * @param click
	 *            builds the window over the test's vault and chain, types the given password,
	 *            clicks, and gives the window back
	 */
	record Click(String name, BiFunction<WrongVaultPasswordTest, char[], JPanel> click) {
		@Override
		public String toString()
		{
			return name;
		}
	}

	static Stream<Click> theFiveClicks()
	{
		return Stream.of(new Click("Send LETH", WrongVaultPasswordTest::send),
			new Click("Mine a Pun", WrongVaultPasswordTest::mine),
			new Click("Sweep One-Time Payments", WrongVaultPasswordTest::sweep),
			new Click("Show a Balance", WrongVaultPasswordTest::balance),
			new Click("Show the History", WrongVaultPasswordTest::history));
	}

	@ParameterizedTest(name = "a wrong password in {0} says the wallet password is not right, names the wallet and changes nothing")
	@MethodSource("theFiveClicks")
	void aWrongPassword_saysSo(final Click click) throws Exception
	{
		JPanel panel = click.click().apply(this, ThrowawayPasswords.next());

		assertEquals("The wallet password is not right.", textOf(panel, "txtFailureCause"));
		assertEquals(WRONG, textOf(panel, "txtFailureDetails"));
		assertEquals(3, new ChainFile(chainFile).require().size(), "no block was added");
		assertEquals(List.of(), new ChainFile(chainFile).readPending(), "nothing was signed");
	}

	@ParameterizedTest(name = "an empty password in {0} is asked for, not tried")
	@MethodSource("theFiveClicks")
	void anEmptyPassword_isAskedFor(final Click click)
	{
		JPanel panel = click.click().apply(this, new char[0]);

		assertEquals("type the password of lethenon wallet (testnet) first",
			textOf(panel, "txtFailureDetails"));
	}

	@Test
	@DisplayName("a wrong password for a mining node says the wallet password is not right and names the wallet")
	void aWrongPassword_ofAMiningNode_saysSo() throws Exception
	{
		LethenonNodePanel panel = new LethenonNodePanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.getModelObject().setPort("0");
		panel.getModelObject().setMine(true);
		panel.askThePasswordWith(TypedPassword.typing(ThrowawayPasswords.next()));

		panel.onStart();
		long deadline = System.currentTimeMillis() + 30_000;
		while (panel.getModelObject().isStarting() && System.currentTimeMillis() < deadline)
		{
			Thread.sleep(20);
		}

		assertFalse(panel.getModelObject().isRunning(), "no node runs");
		assertEquals("The wallet password is not right.", textOf(panel, "txtFailureCause"));
		assertEquals(WRONG, textOf(panel, "txtFailureDetails"));
	}

	private JPanel send(final char[] password)
	{
		LethenonSendPanel panel = new LethenonSendPanel(ChainConversionConsent.ASK, vault,
			new NoSendQuestion(), Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.getModelObject().setRecipient(recipient);
		panel.getModelObject().setAmount("1");
		panel.getModelObject().setFee("0.01");
		panel.askThePasswordWith(TypedPassword.typing(password));
		panel.onSend();
		return panel;
	}

	private JPanel mine(final char[] password)
	{
		LethenonMinePanel panel = new LethenonMinePanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.askThePasswordWith(TypedPassword.typing(password));
		panel.onMine();
		return panel;
	}

	private JPanel sweep(final char[] password)
	{
		LethenonSweepPanel panel = new LethenonSweepPanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.getModelObject().setFee("0.1");
		panel.askThePasswordWith(TypedPassword.typing(password));
		panel.onSweep();
		return panel;
	}

	private JPanel balance(final char[] password)
	{
		LethenonBalancePanel panel = new LethenonBalancePanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.askThePasswordWith(TypedPassword.typing(password));
		panel.onShow();
		return panel;
	}

	private JPanel history(final char[] password)
	{
		LethenonHistoryPanel panel = new LethenonHistoryPanel(ChainConversionConsent.ASK, vault,
			Locale.ENGLISH);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.askThePasswordWith(TypedPassword.typing(password));
		panel.onShow();
		return panel;
	}
}
