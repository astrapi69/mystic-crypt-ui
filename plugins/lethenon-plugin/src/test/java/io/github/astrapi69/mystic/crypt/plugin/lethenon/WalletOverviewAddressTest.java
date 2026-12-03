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

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JComponent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.lethenon.Wallet;

/**
 * The address in the wallet overview, A3 of #804 after draft 01: shown short, with "Copy address"
 * and "Show the whole address", and no fields for the entry and the network, which the wallet
 * chooser and the network badge already show.
 */
class WalletOverviewAddressTest
{

	private final Wallet wallet = Wallet.create();

	private final String address = wallet.address().toText();

	private LethenonWalletPanel panel;

	@BeforeEach
	void anOverviewOfOneWallet()
	{
		InMemoryVaultAccess access = new InMemoryVaultAccess();
		LethenonVault vault = new LethenonVault();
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
