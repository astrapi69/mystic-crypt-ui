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
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

import javax.swing.JPanel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * Minimising a window takes its panel off the screen, which Swing tells it with
 * {@code removeNotify}, and restoring puts it back with {@code addNotify}. A window that was
 * minimised once names the wallet it acts with like one that never was
 */
class ARestoredWindowFollowsTheWalletTest
{

	@TempDir
	Path configuration;

	private LethenonVault vault;

	@BeforeEach
	void aVaultWithTwoWallets()
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configuration.toString());
		vault = new LethenonVault();
		vault.connect(new InMemoryVaultAccess());
		vault.restore(Wallet.create().phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.TESTNET);
		vault.restore(Wallet.create().phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.MAINNET);
		vault.choose(vault.wallets().get(0));
	}

	@AfterEach
	void releaseTheConfiguration()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	static Stream<Arguments> windowsThatNameTheirWallet()
	{
		return Stream.of(
			window("Send",
				vault -> new LethenonSendPanel(ChainConversionConsent.ASK, vault,
					SendConfirmation.ASK, Locale.ENGLISH)),
			window("Mine",
				vault -> new LethenonMinePanel(ChainConversionConsent.ASK, vault, Locale.ENGLISH)),
			window("Sweep",
				vault -> new LethenonSweepPanel(ChainConversionConsent.ASK, vault, Locale.ENGLISH)),
			window("Show a Balance",
				vault -> new LethenonBalancePanel(ChainConversionConsent.ASK, vault,
					Locale.ENGLISH)),
			window("Show the History",
				vault -> new LethenonHistoryPanel(ChainConversionConsent.ASK, vault,
					Locale.ENGLISH)),
			window("Run a Node",
				vault -> new LethenonNodePanel(ChainConversionConsent.ASK, vault, Locale.ENGLISH)));
	}

	private static Arguments window(final String name, final Function<LethenonVault, JPanel> opened)
	{
		return Arguments.of(name, opened);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("windowsThatNameTheirWallet")
	@DisplayName("a window that was minimised and restored names the wallet chosen since")
	void aRestoredWindow_namesTheWalletChosenSince(final String name,
		final Function<LethenonVault, JPanel> opened)
	{
		JPanel window = opened.apply(vault);
		window.addNotify();
		assertEquals("lethenon wallet (testnet), from the vault", textOf(window, "txtFromWallet"));

		window.removeNotify();
		vault.choose(vault.wallets().get(1));
		window.addNotify();
		assertEquals("lethenon wallet (mainnet), from the vault", textOf(window, "txtFromWallet"),
			"chosen while the window was minimised");

		vault.choose(vault.wallets().get(0));
		assertEquals("lethenon wallet (testnet), from the vault", textOf(window, "txtFromWallet"),
			"chosen after the window was restored");

		vault.choose(null);
		assertFalse(shows(window, "txtFromWallet"), "a wallet is named, and none is chosen");
		assertTrue(shows(window, "txtWalletFile"), "nothing says where the wallet comes from");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("windowsThatNameTheirWallet")
	@DisplayName("a closed window follows the wallet no longer")
	void aClosedWindow_followsTheWalletNoLonger(final String name,
		final Function<LethenonVault, JPanel> opened)
	{
		JPanel window = opened.apply(vault);
		window.addNotify();
		window.removeNotify();

		vault.choose(vault.wallets().get(1));

		assertEquals("lethenon wallet (testnet), from the vault", textOf(window, "txtFromWallet"));
	}

	@Test
	@DisplayName("the overview that was minimised and restored shows an address replaced since")
	void aRestoredOverview_showsAnAddressReplacedSince()
	{
		LethenonWalletPanel overview = new LethenonWalletPanel(vault, Locale.ENGLISH);
		overview.addNotify();
		overview.removeNotify();
		String whileMinimised = replaceTheAddress();
		overview.addNotify();

		assertEquals(whileMinimised, overview.getModelObject().getChosen().address(),
			"replaced while the window was minimised");
		assertEquals(replaceTheAddress(), overview.getModelObject().getChosen().address(),
			"replaced after the window was restored");
	}

	/** Records another address on the chosen wallet's entry, as after the warning of #716 */
	private String replaceTheAddress()
	{
		VaultWallet chosen = vault.chosen().orElseThrow();
		String other = Wallet.create().address().toText();
		vault.useTheWalletsAddress(chosen.id(),
			new AddressMismatch(chosen.address(), other, chosen.network()));
		return other;
	}
}
