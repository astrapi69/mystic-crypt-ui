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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The tools that start from the wallet window since A1 of #804: the overview's buttons Send, Sync
 * the chain and Mine, its "More ..." with Show a Balance, Show the History, Sweep, the export of
 * the wallet file (A7) and the tools that need no wallet, and the "More ..." of the empty view,
 * which offers send, mine, balance, history and sweep for a wallet file (decided on 2026-12-10).
 * Each opens the window it opened from the menu before, beside the wallet window.
 */
class WalletWindowToolsTest
{

	/** What a "More ..." shows between the wallet's tools and the tools that need no wallet */
	private static final String SEPARATOR = "----";

	private static final List<String> WITHOUT_A_WALLET = List.of("Verify a Chain", "Show a Chain",
		"Synchronise with a Node", "Run a Node", "For Operators");

	private final List<LethenonTool> opened = new ArrayList<>();

	private LethenonVault vault;

	@BeforeEach
	void aConnectedVault()
	{
		vault = new LethenonVault();
		vault.connect(new InMemoryVaultAccess());
	}

	private LethenonWalletPanel window()
	{
		return new LethenonWalletPanel(vault, Locale.ENGLISH, Runnable::run, Runnable::run,
			opened::add);
	}

	static Stream<Arguments> overviewButtons()
	{
		return Stream.of(Arguments.of("btnSend", "Send", LethenonTool.SEND),
			Arguments.of("btnSyncChain", "Sync the chain", LethenonTool.SYNC),
			Arguments.of("btnMine", "Mine", LethenonTool.MINE));
	}

	@ParameterizedTest(name = "\"{1}\" opens {2}")
	@MethodSource("overviewButtons")
	@DisplayName("a button of the overview opens the window of its tool")
	void anOverviewButton_opensTheWindowOfItsTool(final String name, final String text,
		final LethenonTool tool)
	{
		JButton button = Windows.component(window(), name, JButton.class);

		button.doClick();

		assertEquals(text, button.getText());
		assertEquals(List.of(tool), opened);
	}

	@Test
	@DisplayName("the overview's \"More ...\" offers Show a Balance, Show the History, Sweep and the export of the wallet file, then the tools that need no wallet (A1, A7)")
	void theOverviewsMore_offersBalanceHistorySweepAndTheExport_thenTheToolsWithoutAWallet()
	{
		List<String> expected = new ArrayList<>(List.of("Show a Balance", "Show the History",
			"Sweep One-Time Payments", "Export the wallet file ...", SEPARATOR));
		expected.addAll(WITHOUT_A_WALLET);

		assertEquals(expected, entriesOf(more(window(), "btnMore")));
	}

	@Test
	@DisplayName("with no wallet in the vault, \"More ...\" offers send, mine, balance, history and sweep for a wallet file, then the tools that need no wallet")
	void theEmptyViewsMore_offersTheToolsForAWalletFile_thenTheToolsWithoutAWallet()
	{
		LethenonWalletPanel panel = window();
		List<String> expected = new ArrayList<>(List.of("Send LETH", "Mine a Pun", "Show a Balance",
			"Show the History", "Sweep One-Time Payments", SEPARATOR));
		expected.addAll(WITHOUT_A_WALLET);

		assertEquals(WalletView.EMPTY, panel.getModelObject().getView());
		assertEquals(expected, entriesOf(more(panel, "btnEmptyMore")));
	}

	static Stream<Arguments> moreItems()
	{
		Stream<Arguments> overview = Stream.of(LethenonTool.SHOW_BALANCE, LethenonTool.SHOW_HISTORY,
			LethenonTool.SWEEP, LethenonTool.VERIFY, LethenonTool.SHOW_CHAIN, LethenonTool.SYNC,
			LethenonTool.NODE, LethenonTool.FOR_OPERATORS)
			.map(tool -> Arguments.of("btnMore", tool));
		Stream<Arguments> empty = Stream.of(LethenonTool.SEND, LethenonTool.MINE,
			LethenonTool.SHOW_BALANCE, LethenonTool.SHOW_HISTORY, LethenonTool.SWEEP,
			LethenonTool.VERIFY, LethenonTool.SHOW_CHAIN, LethenonTool.SYNC, LethenonTool.NODE,
			LethenonTool.FOR_OPERATORS).map(tool -> Arguments.of("btnEmptyMore", tool));
		return Stream.concat(overview, empty);
	}

	@ParameterizedTest(name = "{0}: {1}")
	@MethodSource("moreItems")
	@DisplayName("an entry of a \"More ...\" opens the window of its tool")
	void anEntryOfMore_opensTheWindowOfItsTool(final String button, final LethenonTool tool)
	{
		JPopupMenu more = more(window(), button);
		JMenuItem entry = itemsOf(more).stream()
			.filter(item -> tool.title(Locale.ENGLISH).equals(item.getText())).findFirst()
			.orElseThrow(() -> new AssertionError(button + " offers no " + tool));

		entry.doClick();

		assertEquals(List.of(tool), opened);
	}

	private static JPopupMenu more(final LethenonWalletPanel panel, final String name)
	{
		JButton button = Windows.component(panel, name, JButton.class);
		assertEquals("More ...", button.getText());
		return button.getComponentPopupMenu();
	}

	private static List<JMenuItem> itemsOf(final JPopupMenu more)
	{
		return Stream.of(more.getComponents()).filter(JMenuItem.class::isInstance)
			.map(JMenuItem.class::cast).toList();
	}

	private static List<String> entriesOf(final JPopupMenu more)
	{
		return Stream.of(more.getComponents())
			.map(entry -> entry instanceof JMenuItem item ? item.getText() : SEPARATOR).toList();
	}
}
