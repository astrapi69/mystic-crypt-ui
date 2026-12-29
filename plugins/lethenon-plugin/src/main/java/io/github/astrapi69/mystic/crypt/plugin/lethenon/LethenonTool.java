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

import java.awt.Component;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The windows of the plugin, each with the text it is opened by and the content it shows: one list
 * for the menu and for the wallet window, which since A1 of #804 opens Send, Mine, Sweep, Show a
 * Balance and Show the History itself
 */
enum LethenonTool
{

	/** The wallet window, the way into the plugin (#680) */
	WALLET(LethenonMenuContribution.WALLET_KEY, "Wallet", LethenonWalletPanel::new, false),

	/** Checks a chain file from its first block to its last */
	VERIFY("lethenon.menu.item.verify", "Verify a Chain", LethenonChainPanel::new, true),

	/** Lists the blocks of a chain file */
	SHOW_CHAIN("lethenon.menu.item.show.chain", "Show a Chain", LethenonChainViewPanel::new, true),

	/** Reads what a wallet holds from a chain file */
	SHOW_BALANCE("lethenon.menu.item.show.balance", "Show a Balance", LethenonBalancePanel::new,
		true),

	/** Lists what moved in a wallet, from a chain file (lethenon#266) */
	SHOW_HISTORY("lethenon.menu.item.show.history", "Show the History", LethenonHistoryPanel::new,
		true),

	/** Signs a transfer */
	SEND("lethenon.menu.item.send", "Send LETH", LethenonSendPanel::new, true),

	/** Mines one block with the user's pun */
	MINE("lethenon.menu.item.mine", "Mine a Pun", LethenonMinePanel::new, true),

	/** Moves the payments to the wallet's address onto its account */
	SWEEP("lethenon.menu.item.sweep", "Sweep One-Time Payments", LethenonSweepPanel::new, true),

	/** Brings the chain file up to date from a node */
	SYNC("lethenon.menu.item.sync", "Synchronise with a Node", LethenonSyncPanel::new, true),

	/** Shares the chain file with other nodes, and mines if asked to */
	NODE("lethenon.menu.item.node", "Run a Node", LethenonNodePanel::new, true),

	/** The checklist "Before you start" for whoever starts the main chain in public (#540, #708) */
	FOR_OPERATORS(LethenonMenuContribution.FOR_OPERATORS_KEY, "For Operators",
		LethenonBeforeYouStartPanel::new, true);

	/**
	 * The tools that need no wallet, in the order every "More ..." lists them: the menu's, and the
	 * end of each one of the wallet window
	 */
	static final List<LethenonTool> WITHOUT_A_WALLET = List.of(VERIFY, SHOW_CHAIN, SYNC, NODE,
		FOR_OPERATORS);

	private final String key;

	private final String defaultTitle;

	private final Supplier<Component> content;

	private final boolean withBadge;

	LethenonTool(final String key, final String defaultTitle, final Supplier<Component> content,
		final boolean withBadge)
	{
		this.key = key;
		this.defaultTitle = defaultTitle;
		this.content = content;
		this.withBadge = withBadge;
	}

	/**
	 * The text the tool is opened by, which is also the title of its window
	 *
	 * @param locale
	 *            the language of the text
	 * @return the text
	 */
	String title(final Locale locale)
	{
		return LethenonMessages.getString(key, defaultTitle, locale);
	}

	/**
	 * Makes the content of a new window of the tool
	 *
	 * @return the content, new on every call
	 */
	Component newContent()
	{
		return content.get();
	}

	/**
	 * Whether the window gets the network badge above its content; the wallet window shows its own
	 * in the overview
	 *
	 * @return true for every tool but the wallet
	 */
	boolean withBadge()
	{
		return withBadge;
	}
}
