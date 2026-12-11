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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JMenu;
import javax.swing.JMenuItem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The plugin's menu: the wallet is the way in (#708, README decision 3), and since A1 of #804 the
 * menu holds only it and "More ...", with what needs no wallet. Send, Mine, Sweep and Show a
 * Balance start from the wallet window.
 */
class LethenonMenuTest
{

	@Test
	@DisplayName("the menu holds \"Wallet\" and \"More ...\", nothing else")
	void theMenu_holdsTheWalletAndMore()
	{
		List<JMenuItem> items = new LethenonMenuContribution().getMenuItems();

		assertEquals(List.of("Wallet", "More ..."), textsOf(items));
		assertInstanceOf(JMenu.class, items.get(1));
	}

	@Test
	@DisplayName("\"More ...\" holds the tools that need no wallet, the checklist for operators last")
	void more_holdsTheToolsThatNeedNoWallet()
	{
		JMenu more = (JMenu)new LethenonMenuContribution().getMenuItems().get(1);

		assertEquals(List.of("Verify a Chain", "Show a Chain", "Synchronise with a Node",
			"Run a Node", "For Operators"), textsOf(itemsOf(more)));
	}

	private static List<JMenuItem> itemsOf(final JMenu menu)
	{
		List<JMenuItem> items = new ArrayList<>();
		for (int index = 0; index < menu.getItemCount(); index++)
		{
			items.add(menu.getItem(index));
		}
		return items;
	}

	private static List<String> textsOf(final List<JMenuItem> items)
	{
		return items.stream().map(JMenuItem::getText).toList();
	}
}
