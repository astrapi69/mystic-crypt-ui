/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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

import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.component;
import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.textOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
import javax.swing.JComponent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.PublishedAddress;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * The address in the wallet overview, A3 of #804 after draft 01: shown short, with "Copy address"
 * and "Show the whole address", and no fields for the entry and the network, which the wallet
 * chooser and the network badge already show. It is written as lethenon 0.10.0 writes it, with its
 * network and a checksum, whichever form the entry records (#924).
 */
class WalletOverviewAddressTest
{

	private final Wallet wallet = Wallet.create();

	private final String address = AddressText.of(wallet.address(), Chain.TEST_IDENTIFIER);

	private InMemoryVaultAccess access;

	private LethenonVault vault;

	private LethenonWalletPanel panel;

	@BeforeEach
	void anOverviewOfOneWallet()
	{
		access = new InMemoryVaultAccess();
		vault = new LethenonVault();
		vault.connect(access);
		vault.restore(wallet.phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.TESTNET);
		panel = new LethenonWalletPanel(vault, Locale.ENGLISH);
	}

	@Test
	@DisplayName("the overview shows the address short: its beginning, its end and its length")
	void theAddress_isShownShort()
	{
		assertEquals(WalletView.OVERVIEW, panel.getModelObject().getView());
		assertEquals(LongValues.shortened(address, Locale.ENGLISH), textOf(panel, "txtAddress"));
		assertTrue(textOf(panel, "txtAddress").length() < 60, textOf(panel, "txtAddress"));
		assertEquals("Show the whole address", buttonText("btnShowWholeAddress"));
		assertFalse(panel.getModelObject().isWholeAddressShown());
	}

	@Test
	@DisplayName("\"Show the whole address\" shows it whole, and the same button shows it short again")
	void theWholeAddress_isShownOnRequest_andShortAgain()
	{
		component(panel, "btnShowWholeAddress", AbstractButton.class).doClick();

		assertTrue(panel.getModelObject().isWholeAddressShown());
		assertEquals(address, textOf(panel, "txtAddress"));
		assertEquals("Show the address short", buttonText("btnShowWholeAddress"));

		component(panel, "btnShowWholeAddress", AbstractButton.class).doClick();

		assertFalse(panel.getModelObject().isWholeAddressShown());
		assertEquals(LongValues.shortened(address, Locale.ENGLISH), textOf(panel, "txtAddress"));
	}

	@Test
	@DisplayName("\"Copy address\" copies the whole address while it is shown short")
	void copy_takesTheWholeAddress_whileItIsShownShort() throws Exception
	{
		component(panel, "btnCopyAddress", AbstractButton.class).doClick();

		assertEquals(address,
			Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor));
	}

	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("recordedAddresses")
	@DisplayName("the address is written for the network the entry names, whichever form the entry records (#924)")
	void theAddress_isWrittenForTheNetworkOfTheEntry(final String network, final String recorded,
		final String written) throws Exception
	{
		recordOnTheEntry(network, recorded);
		LethenonWalletPanel overview = new LethenonWalletPanel(vault, Locale.ENGLISH);

		component(overview, "btnShowWholeAddress", AbstractButton.class).doClick();
		component(overview, "btnCopyAddress", AbstractButton.class).doClick();

		assertEquals(written, textOf(overview, "txtAddress"));
		assertEquals(written,
			Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor));
		assertEquals(recorded, overview.getModelObject().getChosen().address(),
			"the entry keeps the form it records");
	}

	static Stream<Arguments> recordedAddresses()
	{
		PublishedAddress address = Wallet.create().address();
		String older = address.toText();
		String forTheTestNetwork = AddressText.of(address, Chain.TEST_IDENTIFIER);
		String forTheMainNetwork = AddressText.of(address, Chain.IDENTIFIER);
		String mistyped = forTheTestNetwork.substring(0, forTheTestNetwork.length() - 1)
			+ (forTheTestNetwork.endsWith("0") ? "1" : "0");
		return Stream.of(
			argumentSet("the older form on the test network", "testnet", older, forTheTestNetwork),
			argumentSet("the older form on the main network", "mainnet", older, forTheMainNetwork),
			argumentSet("the written form on its own network", "testnet", forTheTestNetwork,
				forTheTestNetwork),
			argumentSet("the main network's form on the test network", "testnet", forTheMainNetwork,
				forTheTestNetwork),
			argumentSet("the older form where the entry names no network", "", older, older),
			argumentSet("the written form with a wrong checksum", "testnet", mistyped, mistyped),
			argumentSet("text that is no address", "testnet", "not an address", "not an address"),
			argumentSet("no address at all", "testnet", "", ""));
	}

	private void recordOnTheEntry(final String network, final String recorded)
	{
		MysticCryptEntryModelBean entry = access.entries().get(0);
		WalletEntry walletEntry = VaultWalletEntry.read(entry);
		walletEntry.setProperty(WalletEntry.NETWORK, network.toCharArray(), false);
		walletEntry.setProperty(WalletEntry.ADDRESS, recorded.toCharArray(), false);
		VaultWalletEntry.write(walletEntry, entry);
		access.change(entry);
	}

	@Test
	@DisplayName("the overview has no fields Entry and Network: the chooser names the wallet, the badge its network")
	void entryAndNetwork_areNotRepeatedInFields()
	{
		List<String> names = Windows.named(panel).stream().map(JComponent::getName).toList();

		assertFalse(names.contains("txtWalletTitle"), names.toString());
		assertFalse(names.contains("txtNetwork"), names.toString());
		assertEquals("lethenon wallet (testnet)", panel.getModelObject().getChosen().title());
		assertEquals("TESTNET", textOf(panel, "lblNetworkBadge"));
	}

	@Test
	@DisplayName("every field and button of the overview still explains itself")
	void everyComponent_hasATooltip()
	{
		assertEquals(List.of(), Windows.withoutATooltip(panel));
	}

	private String buttonText(final String name)
	{
		return component(panel, name, AbstractButton.class).getText();
	}
}
