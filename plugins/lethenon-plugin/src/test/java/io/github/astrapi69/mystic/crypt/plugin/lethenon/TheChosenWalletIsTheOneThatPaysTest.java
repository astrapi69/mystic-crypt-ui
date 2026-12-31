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

import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.shows;
import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.textOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import javax.swing.JComboBox;
import javax.swing.JPanel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * A person who chooses another wallet in the list of the overview sends from it, mines for it and
 * reads its balance: the other windows use the wallet the overview shows
 */
class TheChosenWalletIsTheOneThatPaysTest
{

	@TempDir
	Path directory;

	@TempDir
	Path configuration;

	private final Wallet first = Wallet.create();

	private final char[] password = ThrowawayPasswords.next();

	private final InMemoryVaultAccess entries = new InMemoryVaultAccess();

	private LethenonVault vault;

	private LethenonWalletPanel overview;

	@BeforeEach
	void anOverviewOfTwoWallets() throws Exception
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configuration.toString());
		LethenonSettingsContribution
			.remember(Map.of(LethenonSettingsContribution.KEY_CHAIN_FILE,
				LethenonFixtures
					.written(directory.resolve("chain.lethenon"),
						LethenonFixtures.aChainPayingTheWallet(
							TransactionSigner.newKeyPair(SignatureSuite.ED25519), first))
					.toString()));
		vault = new LethenonVault();
		vault.connect(entries);
		vault.restore(first.phrase().toCharArray(), password.clone(), WalletNetwork.TESTNET);
		vault.restore(Wallet.create().phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.MAINNET);
		overview = new LethenonWalletPanel(vault, Locale.ENGLISH);
	}

	@AfterEach
	void releaseTheConfiguration()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	private VaultWallet listed(final int index)
	{
		return overview.getModelObject().getWallets().get(index);
	}

	private void chooseInTheList(final int index)
	{
		Windows.component(overview, "cbxWallet", JComboBox.class).setSelectedIndex(index);
	}

	@Test
	@DisplayName("a wallet chosen in the list of the overview is the one \"Send\" pays from, on the network its badge names")
	void aWalletChosenInTheList_paysFromNowOn()
	{
		LethenonSendPanel send = new LethenonSendPanel(ChainConversionConsent.ASK, vault,
			SendConfirmation.ASK, Locale.ENGLISH);
		JPanel window = NetworkHeader.around(send, vault, Locale.ENGLISH);
		assertEquals("lethenon wallet (testnet), from the vault", textOf(send, "txtFromWallet"));

		chooseInTheList(1);

		assertEquals(listed(1), vault.chosen().orElseThrow());
		assertEquals("lethenon wallet (mainnet), from the vault", textOf(send, "txtFromWallet"));
		assertEquals("MAIN NETWORK", textOf(window, "lblNetworkBadge"));
	}

	@Test
	@DisplayName("a letter typed in the list chooses the wallet whose name begins with it")
	void aLetterTypedInTheList_choosesTheWalletOfThatName()
	{
		entries.stored.get(0).setTitle("Savings".toCharArray());
		entries.stored.get(1).setTitle("Voyage".toCharArray());
		overview = new LethenonWalletPanel(vault, Locale.ENGLISH);
		chooseInTheList(1);

		Windows.component(overview, "cbxWallet", JComboBox.class).selectWithKeyChar('s');

		assertEquals("Savings", vault.chosen().orElseThrow().title());
	}

	@Test
	@DisplayName("payments found for one wallet are not shown for the wallet chosen in the list after it")
	void paymentsFoundForOneWallet_areNotShownForTheNext()
	{
		overview.onCheckIncoming();
		overview.getModelObject().setPassword(password.clone());
		overview.onCheckIncomingConfirmed();
		assertTrue(shows(overview, "btnTakeOverIncoming"), "the check found no payment");

		chooseInTheList(1);

		assertEquals("exactly 0.00000000 LETH, without unchecked incoming payments",
			textOf(overview, "txtBalanceExact"));
		assertFalse(shows(overview, "btnTakeOverIncoming"),
			"the payments of the other wallet are offered");
	}

	@Test
	@DisplayName("a list that is filled again keeps the wallet and tells the windows no other one")
	void aListFilledAgain_keepsTheWallet()
	{
		chooseInTheList(1);
		VaultWallet shown = listed(1);
		List<Optional<VaultWallet>> told = new ArrayList<>();
		vault.whenTheWalletChanges(told::add);

		overview.onRemoveWordsConfirmed();

		assertEquals(shown.id(), vault.chosen().orElseThrow().id());
		assertEquals(List.of(shown.id()),
			told.stream().map(wallet -> wallet.orElseThrow().id()).distinct().toList());
	}

	@Test
	@DisplayName("a vault that closes leaves no wallet to pay from")
	void aClosedVault_leavesNoWallet()
	{
		chooseInTheList(1);

		vault.vaultClosing();

		assertTrue(vault.chosen().isEmpty(), "a wallet is still chosen: " + vault.chosen());
	}
}
