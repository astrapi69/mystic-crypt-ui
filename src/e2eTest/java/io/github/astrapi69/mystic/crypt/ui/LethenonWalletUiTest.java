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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.text.JTextComponent;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.PublishedAddress;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.lethenon.WalletFile;
import io.github.astrapi69.lethenon.transport.Node;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.properties.ProtectedPropertiesTableModel;
import io.github.astrapi69.mystic.crypt.plugin.api.EntryProperty;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;
import io.github.astrapi69.mystic.crypt.plugin.vault.MarkedEntryAccess;
import io.github.astrapi69.mystic.crypt.plugin.vault.ModelVaultState;

/**
 * The wallet window of the lethenon plugin through the running application (#680): the plugin
 * installs from its zip, the host connects it to the vault (#677), "Wallet" opens on "No wallet in
 * the vault yet", and a wallet created there is an entry of the vault. Locking while the 24 words
 * are on screen takes the unconfirmed wallet back, which shows that the plugin hears the lock while
 * the vault can still be written.
 */
class LethenonWalletUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String WALLET_MARKER = "lethenon.wallet";

	/** The property that marks a recipient of the address book (#1281) */
	private static final String CONTACT_MARKER = "lethenon.contact";

	/** The property of the wallet's entry that holds the 24 words, when they are stored */
	private static final String WORDS = "lethenon.mnemonic";

	/** The property of the wallet's entry that holds the address */
	private static final String ADDRESS = "lethenon.address";

	/** The property of the wallet's entry that holds the public key of its quantum-safe account */
	private static final String ACCOUNT_KEY = "lethenon.account.ml-dsa-65";

	/** The property of the wallet's entry that holds the day of the last successful check */
	private static final String CHECKED_ON = "lethenon.backupVerified";

	@Test
	@DisplayName("a wallet created in the wallet window goes through the three backup steps, is an entry of the vault shown with its address, and every window shows its network")
	void aCreatedWallet_isAnEntryOfTheVault() throws Exception
	{
		String node = "127.0.0.1:18480";
		setTheNodeOfTheSettings(node);
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet.mcrdb");
		assertEquals("No wallet in the vault yet", labelOf(tool, "lblEmptyTitle"));

		createAWalletUpToTheWords(tool);
		assertEquals(
			"The wallet is now the entry \"" + new String(walletsOfTheVault().get(0).getTitle())
				+ "\" of the vault, with the sealed file wallet.lethwf attached. Save the vault to "
				+ "keep it: until then it exists only in the vault that is open.",
			shownTextOf(tool, "txtWalletPlace"),
			"step 1 says where the wallet is and that the vault has to be saved (#818)");
		List<String> words = wordsOnScreen(tool);
		click(tool, "btnWrittenDown");
		answerTheThreeWords(tool, words);
		click(tool, "btnQuestionConfirmed");
		Pause.pause(stepThreeShown(tool), 10000);
		assertTrue(labelOf(tool, "lblWord1").isEmpty(), "no word is left in the window");
		click(tool, "btnDone");
		Pause.pause(shown(tool, "txtAddress"), 10000);

		assertEquals(1, walletsOfTheVault().size());
		click(tool, "btnShowWholeAddress");
		assertEquals(written(onTheEntry("lethenon.address")), textOf(tool, "txtAddress"),
			"the overview shows the address the entry records, whole on request (A3 of #804) and "
				+ "written for the test network (#924)");
		assertTrue(MysticCryptApplicationFrame.getInstance().getModelObject().isDirty(),
			"the new entry is a change of the vault, to be saved");
		assertTrue(textOf(tool, "txtBackupNotice").startsWith("Your backup is not checked yet"),
			"the overview says the backup is not checked: " + textOf(tool, "txtBackupNotice"));
		assertEquals("TESTNET", labelOf(tool, "lblNetworkBadge"));
		assertEquals("No chain yet", labelOf(tool, "lblNoChainTitle"),
			"without a chain file the overview says so instead of a balance (#700, #827)");
		assertTrue(tool.button("btnFetchChain").target().isShowing(),
			"the overview offers to fetch the chain (#827)");
		assertEquals("Fetch the chain", tool.button("btnFetchChain").text());
		assertEquals("Node from the settings: " + node, shownTextOf(tool, "txtFetchNode"),
			"the overview names the node it would fetch the chain from (#827)");

		click(tool, "btnSend");
		JInternalFrameFixture send = new JInternalFrameFixture(robot,
			application.requireInternalFrame("Send LETH"));
		assertTrue(application.internalFrame("Wallet") != null,
			"the overview's Send opens the send window beside the wallet window (A1 of #804)");
		assertEquals("TESTNET", labelOf(send, "lblNetworkBadge"),
			"a tool window shows the network of the wallet the overview shows (#697)");
		assertEquals("lethenon wallet (testnet), from the vault", textOf(send, "txtFromWallet"),
			"the send window sends from the wallet in the vault, not from a file (#704)");
		assertFalse(
			GuiActionRunner
				.execute(
					() -> robot.finder()
						.findByName(send.target(), "txtWalletFileNote", java.awt.Component.class,
							false)
						.isVisible()),
			"no note about a file while the vault's wallet is used (#718)");

		application.openLethenonTool("Show a Balance");
		assertTrue(application.internalFrame("Show a Balance") != null,
			"the overview's \"More ...\" opens the tools without a button of their own (A1 of #804)");
		JInternalFrameFixture balance = new JInternalFrameFixture(robot,
			application.requireInternalFrame("Show a Balance"));
		assertEquals("lethenon wallet (testnet), from the vault", textOf(balance, "txtFromWallet"),
			"the balance window reads the wallet in the vault, not a file (A2.3 of #804)");
		assertFalse(
			GuiActionRunner
				.execute(
					() -> robot.finder()
						.findByName(balance.target(), "txtWalletFile", java.awt.Component.class,
							false)
						.isVisible()),
			"no wallet file field while the vault holds the wallet (A2.3 of #804)");
	}

	/**
	 * The words pasted as people paste them from the backup sheet, numbered "1. word 2. word ...",
	 * restore the wallet (#802): lethenon 0.8.1 reads the numbering away (lethenon#286). 8.14
	 * refused this paste as "you typed 48". Since #804 the restore has 24 fields, and the paste
	 * goes through the system clipboard into field 13, not the first: a phrase fills all 24
	 * whichever field it lands in. The paste is the field's own paste action, the one Ctrl+V runs,
	 * started on the event thread the way this class presses its buttons rather than through the
	 * robot
	 */
	@Test
	@DisplayName("a wallet is restored from the 24 words pasted from the clipboard into any of its 24 fields, with the numbers of the backup sheet (#802, #804)")
	void aPhrasePastedWithNumbers_restoresTheWallet() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-restore.mcrdb");
		assertEquals("No wallet in the vault yet", labelOf(tool, "lblEmptyTitle"));

		Wallet wallet = Wallet.create();
		List<String> words = List.of(wallet.phrase().split(" "));
		StringBuilder numbered = new StringBuilder();
		for (int position = 1; position <= words.size(); position++)
		{
			numbered.append(position).append(". ").append(words.get(position - 1)).append(' ');
		}
		String walletPassword = TestPasswords.throwaway();
		click(tool, "btnRestore");
		GuiActionRunner.execute(() -> {
			Toolkit.getDefaultToolkit().getSystemClipboard()
				.setContents(new StringSelection(numbered.toString().strip()), null);
			tool.textBox("txtRestorePassword").target().setText(walletPassword);
			tool.textBox("txtRestorePasswordRepeated").target().setText(walletPassword);
		});
		assertEquals(numbered.toString().strip(), AnotherProgram.pastes(tempHome.toPath()),
			"before the paste another program gets the words, so it does see the clipboard");
		GuiActionRunner.execute(() -> tool.textBox("txtWords13").target().paste());
		UiTestSpeed.step();
		for (int position = 1; position <= words.size(); position++)
		{
			assertEquals(words.get(position - 1), textOf(tool, "txtWords" + position),
				"the paste starts at field 1 and fills all 24, field " + position);
		}
		assertEquals("", AnotherProgram.pastes(tempHome.toPath()),
			"a paste into another program gives nothing (#804)");
		assertEquals("",
			GuiActionRunner.execute(() -> (String)Toolkit.getDefaultToolkit().getSystemClipboard()
				.getData(DataFlavor.stringFlavor)),
			"the pasted words are no longer on the clipboard (#804)");
		click(tool, "btnRestoreConfirmed");
		Pause.pause(shown(tool, "txtAddress"), 10000);

		String whole = written(wallet.address().toText());
		String shown = textOf(tool, "txtAddress");
		assertTrue(shown.length() < 60 && shown.endsWith("(" + whole.length() + " characters)"),
			"the overview shows the address short, its beginning, its end and its length "
				+ "(A3 of #804): " + shown);
		assertTrue(shown.startsWith(whole.substring(0, 12)), shown);
		click(tool, "btnShowWholeAddress");
		assertEquals(whole, textOf(tool, "txtAddress"),
			"\"Show the whole address\" shows the restored wallet's address whole");
		click(tool, "btnCopyAddress");
		assertEquals(
			whole, GuiActionRunner.execute(() -> (String)Toolkit.getDefaultToolkit()
				.getSystemClipboard().getData(DataFlavor.stringFlavor)),
			"\"Copy address\" copies the whole address");
		assertEquals(1, walletsOfTheVault().size(), "the restored wallet is an entry of the vault");
		assertTrue(GuiActionRunner.execute(() -> {
			JLabel qr = tool.label("lblAddressQr").target();
			return qr.isShowing() && qr.getIcon() != null;
		}), "the overview shows the address as a QR code (#874)");
	}

	/**
	 * While a word is typed into a field of the restore, the field offers the words of the word
	 * list that begin with it, and Enter takes the chosen one and moves on to the next field
	 * (#804). The text goes into the field on the event thread and Enter is dispatched to it, the
	 * way this class fills its fields: the robot could not obtain the position of the field to type
	 * into (measured locally on Xvfb, 2026-11-28)
	 */
	@Test
	@DisplayName("the start of a word typed into the restore offers the words of the list, and Enter takes one and moves on to the next field (#804)")
	void theStartOfATypedWord_offersTheWords_andEnterTakesOne() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-suggestions.mcrdb");
		click(tool, "btnRestore");

		GuiActionRunner.execute(() -> {
			JTextComponent first = tool.textBox("txtWords1").target();
			first.requestFocusInWindow();
			first.setText("acto");
		});
		Pause.pause(new Condition("the list below field 1 offers a word")
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner.execute(() -> robot.finder()
					.findAll(component -> component instanceof JMenuItem item
						&& "mnuWordsSuggestion1".equals(item.getName()) && item.isShowing())
					.size() == 1);
			}
		}, 10000);
		JMenuItem offered = (JMenuItem)robot.finder().findByName("mnuWordsSuggestion1", true);
		assertEquals("actor", GuiActionRunner.execute(offered::getText));

		GuiActionRunner.execute(() -> {
			JTextComponent first = tool.textBox("txtWords1").target();
			first.dispatchEvent(new KeyEvent(first, KeyEvent.KEY_PRESSED,
				System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, KeyEvent.CHAR_UNDEFINED));
		});
		UiTestSpeed.step();

		assertEquals("actor", textOf(tool, "txtWords1"), "Enter takes the offered word");
		assertFalse(GuiActionRunner.execute(offered::isShowing), "the list is closed");
		Pause.pause(new Condition("the next field has the focus")
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner
					.execute(() -> tool.textBox("txtWords2").target().isFocusOwner());
			}
		}, 5000);
	}

	/**
	 * A5 of #804 through the installed plugin (#845): a sync through the plugin is what the
	 * overview's line names, with the age of the chain's last block beside it (#840), and the
	 * payment that came to the published address is taken over from the overview with the wallet of
	 * the vault (#834). No node of this program serves the chain file, so the sweep waits next to
	 * it
	 */
	@Test
	@DisplayName("after a sync through the plugin the overview says when it was synced and how old the last block is, and \"Take over\" sweeps what came to the published address (#831)")
	void afterASync_theOverviewSaysHowCurrentItIs_andTakesTheIncomingPaymentOver() throws Exception
	{
		installPluginRequiringItBuilt(LETHENON_ZIP);
		Wallet wallet = Wallet.create();
		List<BlockBody> served = new ChainFile(
			LethenonTestChains.payingTheWallet(wallet, tempHome).toPath()).require();
		File chainFile = new File(tempHome, "synced.lethenon");
		File databaseFile = new File(tempHome, "lethenon-wallet-take-over.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		try (Node node = Node.on(served))
		{
			int port = node.listen(0);
			application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
			application.showMainFrame();
			syncThroughThePlugin(chainFile, port);
			application.openPluginTool("Wallet", "Wallet");
			JInternalFrameFixture tool = new JInternalFrameFixture(robot,
				application.internalFrame("Wallet"));
			String walletPassword = restore(tool, wallet);

			Pause.pause(shown(tool, "txtChainState"), 20000);
			assertTrue(
				textOf(tool, "txtChainState")
					.matches("Synced: today \\d\\d:\\d\\d, last block: \\d+ days ago"),
				"the line names the sync this program did and the age of the last block: "
					+ textOf(tool, "txtChainState"));

			click(tool, "btnCheckIncoming");
			GuiActionRunner.execute(
				() -> tool.textBox("txtIncomingPassword").target().setText(walletPassword));
			click(tool, "btnCheckIncomingConfirmed");
			Pause.pause(containing(tool, "txtBalanceExact", "is not yet taken over"), 20000);
			assertTrue(
				GuiActionRunner
					.execute(() -> tool.button("btnTakeOverIncoming").target().isShowing()),
				"the payment to the published address can be taken over from the overview");

			click(tool, "btnTakeOverIncoming");
			GuiActionRunner.execute(
				() -> tool.textBox("txtSweepIncomingPassword").target().setText(walletPassword));
			click(tool, "btnTakeOverIncomingConfirmed");
			Pause.pause(containing(tool, "txtNotice", "Swept:"), 20000);

			assertEquals(
				"Swept: 5.00000000 LETH from 1 payment onto your account. It waits next "
					+ "to the chain file until a miner that reads this file mines a block.",
				textOf(tool, "txtNotice"));
			assertEquals(1, new ChainFile(chainFile.toPath()).readPending().size(),
				"the sweep waits in the synced chain file");
			Pause.pause(containing(tool, "txtBalanceExact", "without unchecked incoming payments"),
				20000);
			assertEquals("exactly 3.00000000 LETH, without unchecked incoming payments",
				textOf(tool, "txtBalanceExact"));
			assertFalse(GuiActionRunner.execute(() -> robot.finder()
				.findByName(tool.target(), "txtWaiting", JTextComponent.class, false).isShowing()),
				"the waiting sweep comes from the one-time address, not from an account of the "
					+ "wallet, so nothing of the wallet's own waits for a block (#921)");
		}
	}

	/**
	 * What becomes of a transfer is read where it was started, in the overview: after "Send" it
	 * waits there, and once "Mine" put it into a block it no longer does. Each window is brought to
	 * the front, nothing is reloaded by hand (#804 A1, #921)
	 */
	@Test
	@DisplayName("a transfer sent from the overview waits there until \"Mine\" puts it into a block (#921)")
	void aSentTransfer_waitsInTheOverviewUntilItIsMined() throws Exception
	{
		Wallet wallet = Wallet.create();
		File chainFile = LethenonTestChains.payingTheWallet(wallet, tempHome);
		setTheChainFileOfTheSettings(chainFile);
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-sent.mcrdb");
		String walletPassword = restore(tool, wallet);
		Pause.pause(containing(tool, "txtBalanceExact", "exactly 3.00000000 LETH"), 20000);

		sendFromTheOverview(tool, walletPassword, "1.25");
		toTheFront(tool);

		Pause.pause(containing(tool, "txtWaiting", "waits for a block"), 20000);
		assertEquals("1 transfer of yours waits for a block: 1.25000000 LETH, fees included. After "
			+ "it, 1.75000000 LETH is spendable.", shownTextOf(tool, "txtWaiting"));

		mineFromTheOverview(tool, walletPassword);
		toTheFront(tool);

		Pause.pause(new Condition("nothing waits any more")
		{
			@Override
			public boolean test()
			{
				return textOf(tool, "txtWaiting").isEmpty()
					&& textOf(tool, "txtBalanceExact").startsWith("exactly");
			}
		}, 20000);
		assertEquals(4, new ChainFile(chainFile.toPath()).require().size(),
			"the block with the transfer is in the chain file");
		assertEquals("", textOf(tool, "txtVanished"),
			"a transfer that got into a block did not vanish");
	}

	/**
	 * The wallet restored last is the one the overview shows; the person goes back to the first one
	 * in the list and sends
	 */
	@Test
	@DisplayName("with two wallets in the vault, \"Send\" pays from the one chosen in the list of the overview")
	void aWalletChosenInTheList_isTheOneThatPays() throws Exception
	{
		Wallet wallet = Wallet.create();
		File chainFile = LethenonTestChains.payingTheWallet(wallet, tempHome);
		setTheChainFileOfTheSettings(chainFile);
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-two.mcrdb");
		String walletPassword = restore(tool, wallet);
		Pause.pause(containing(tool, "txtBalanceExact", "exactly 3.00000000 LETH"), 20000);
		restore(tool, Wallet.create(), "btnAnotherRestore");
		Pause.pause(containing(tool, "txtBalanceExact", "exactly 0.00000000 LETH"), 20000);

		tool.comboBox("cbxWallet").selectItem(0);
		Pause.pause(containing(tool, "txtBalanceExact", "exactly 3.00000000 LETH"), 20000);
		sendFromTheOverview(tool, walletPassword, "1.25");
		toTheFront(tool);

		Pause.pause(containing(tool, "txtWaiting", "waits for a block"), 20000);
		assertEquals("1 transfer of yours waits for a block: 1.25000000 LETH, fees included. After "
			+ "it, 1.75000000 LETH is spendable.", shownTextOf(tool, "txtWaiting"));
	}

	/**
	 * Both wallets have the name every new wallet gets, so its first letter goes from one to the
	 * other
	 */
	@Test
	@DisplayName("the first letter of a wallet's name, typed in the list of the overview, chooses that wallet")
	void aLetterTypedInTheWalletList_choosesTheWalletOfThatName() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-typed.mcrdb");
		restore(tool, Wallet.create());
		restoreOnTheMainNetwork(tool, Wallet.create());
		JComboBox<?> wallets = tool.comboBox("cbxWallet").target();
		assertEquals(1, GuiActionRunner.execute(wallets::getSelectedIndex));

		robot.focusAndWaitForFocusGain(wallets);
		robot.pressAndReleaseKey(KeyEvent.VK_L);
		robot.waitForIdle();

		assertEquals(0, GuiActionRunner.execute(wallets::getSelectedIndex));
	}

	/**
	 * Minimising a window takes its content off the screen, and restoring puts it back. The row
	 * that says which wallet is sent from goes on following the wallet of the overview
	 */
	@Test
	@DisplayName("a send window that was minimised names the wallet chosen since, once it is restored")
	void aMinimisedSendWindow_namesTheWalletChosenSince() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-minimised.mcrdb");
		restore(tool, Wallet.create());
		click(tool, "btnSend");
		JInternalFrameFixture send = new JInternalFrameFixture(robot,
			application.requireInternalFrame("Send LETH"));
		assertEquals("lethenon wallet (testnet), from the vault",
			shownTextOf(send, "txtFromWallet"));

		send.iconify();
		restoreOnTheMainNetwork(tool, Wallet.create());
		send.deiconify();
		robot.waitForIdle();
		assertEquals("lethenon wallet (mainnet), from the vault",
			shownTextOf(send, "txtFromWallet"));

		tool.comboBox("cbxWallet").selectItem(0);
		robot.waitForIdle();
		assertEquals("lethenon wallet (testnet), from the vault",
			shownTextOf(send, "txtFromWallet"));
	}

	/**
	 * The address book from end to end: the plugin declares its second kind of entries, the host
	 * connects it, and a recipient saved in one send window is chosen in the next (#1281)
	 */
	@Test
	@DisplayName("a recipient saved from the send window is an entry of the vault, is offered when the window opens again and gets paid, and the KeePass export names it (#1281)")
	void aSavedRecipient_isOfferedAgainAndPaid_andNamedByTheExport() throws Exception
	{
		Wallet wallet = Wallet.create();
		File chainFile = LethenonTestChains.payingTheWallet(wallet, tempHome);
		setTheChainFileOfTheSettings(chainFile);
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-address-book.mcrdb");
		String walletPassword = restore(tool, wallet);
		String address = AddressText.of(Wallet.create().address(), Chain.TEST_IDENTIFIER);

		JInternalFrameFixture first = openTheSendWindow(tool);
		assertFalse(offersSavedRecipients(first), "nobody is saved yet");
		saveTheRecipient(first, address, "Anna");

		List<PluginEntry> contacts = entriesOfTheVault(CONTACT_MARKER);
		assertEquals(1, contacts.size());
		assertEquals("Anna", new String(contacts.getFirst().getTitle()));
		assertEquals(address, contacts.getFirst().getProperty(ADDRESS).orElseThrow().value());
		GuiActionRunner.execute(() -> first.target().doDefaultCloseAction());

		JInternalFrameFixture second = openTheSendWindow(tool);
		second.comboBox("cbxContact").selectItem(1);
		assertEquals(address, textOf(second, "txtRecipient"));
		assertEquals("saved as Anna: an address (paid privately)",
			labelOf(second, "lblRecipientKind"));
		payFrom(second, walletPassword, "1.25");
		assertEquals(1, new ChainFile(chainFile.toPath()).readPending().size(),
			"the transfer to the saved recipient waits next to the chain file");

		DialogFixture export = application.openTheKeePassExport();
		String notices = export.textBox("txtExportNotices").text();
		assertTrue(
			notices.contains("The file names 1 recipient of your lethenon address book: whoever "
				+ "can open it sees whom you pay."),
			notices);
	}

	@Test
	@DisplayName("a recipient saved from the send window whose entry changes in the vault while it is open is not paid at the old address, and an empty list closes without a failure (#1281)")
	void aRecipientChangedInTheVault_hasToBeChosenAgain() throws Exception
	{
		Wallet wallet = Wallet.create();
		File chainFile = LethenonTestChains.payingTheWallet(wallet, tempHome);
		setTheChainFileOfTheSettings(chainFile);
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-changed-recipient.mcrdb");
		restore(tool, wallet);
		JInternalFrameFixture send = openTheSendWindow(tool);
		saveTheRecipient(send, AddressText.of(Wallet.create().address(), Chain.TEST_IDENTIFIER),
			"Anna");
		assertEquals("saved as Anna: an address (paid privately)",
			labelOf(send, "lblRecipientKind"));
		String other = AddressText.of(Wallet.create().address(), Chain.TEST_IDENTIFIER);
		PluginEntry anna = entriesOfTheVault(CONTACT_MARKER).getFirst();
		anna.setProperty(new EntryProperty(ADDRESS, other, false));
		GuiActionRunner.execute(() -> accessTo(CONTACT_MARKER).change(anna));

		GuiActionRunner.execute(() -> send.textBox("txtAmount").target().setText("1.25"));
		click(send, "btnSend");
		assertTrue(
			labelOf(send, "lblResult").endsWith(
				"Anna has another address in your address book now: choose the recipient again"),
			labelOf(send, "lblResult"));
		assertEquals("", textOf(send, "txtRecipient"));
		assertEquals(0, new ChainFile(chainFile.toPath()).readPending().size(), "nothing was sent");

		send.comboBox("cbxContact").selectItem(1);
		assertEquals(other, textOf(send, "txtRecipient"));
		GuiActionRunner.execute(() -> accessTo(CONTACT_MARKER).remove(anna.getId()));
		GuiActionRunner.execute(() -> send.comboBox("cbxContact").target().showPopup());
		robot.waitForIdle();
		assertFalse(offersSavedRecipients(send), "nobody is saved any more");
		assertEquals("Anna is no longer in your address book: choose the recipient again",
			labelOf(send, "lblRecipientKind"));
	}

	/** Whether the send window shows the list of saved recipients */
	private boolean offersSavedRecipients(final JInternalFrameFixture send)
	{
		return GuiActionRunner.execute(() -> robot.finder()
			.findByName(send.target(), "cbxContact", JComboBox.class, false).isShowing());
	}

	private void saveTheRecipient(final JInternalFrameFixture send, final String address,
		final String name)
	{
		GuiActionRunner.execute(() -> send.textBox("txtRecipient").target().setText(address));
		click(send, "btnSaveRecipient");
		JOptionPaneFixture question = awaitOptionPane();
		question.requireTitle("Save the recipient");
		GuiActionRunner.execute(() -> robot.finder()
			.findByName(question.target(), "txtContactName", JTextComponent.class, false)
			.setText(name));
		question.buttonWithText("Save").click();
		Pause.pause(new Condition("the recipient is saved")
		{
			@Override
			public boolean test()
			{
				return labelOf(send, "lblResult")
					.startsWith(name + " is in your address book now.");
			}
		}, 10000);
	}

	/**
	 * A node outside this program that serves the same chain file takes a transfer it does not know
	 * out of the waiting list with its next block. Nothing but the overview tells the person
	 */
	@Test
	@DisplayName("a transfer sent from the overview that leaves the waiting list without a block is named as not paid, until \"Understood\" (#921)")
	void aTransferThatVanished_isNamedInTheOverview() throws Exception
	{
		Wallet wallet = Wallet.create();
		File chainFile = LethenonTestChains.payingTheWallet(wallet, tempHome);
		setTheChainFileOfTheSettings(chainFile);
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-vanished.mcrdb");
		String walletPassword = restore(tool, wallet);
		Pause.pause(containing(tool, "txtBalanceExact", "exactly 3.00000000 LETH"), 20000);
		String recipient = sendFromTheOverview(tool, walletPassword, "1.25");
		toTheFront(tool);
		Pause.pause(containing(tool, "txtWaiting", "waits for a block"), 20000);

		new ChainFile(chainFile.toPath()).writePending(List.of());
		application.openLethenonTool("Show a Balance");
		toTheFront(tool);

		Pause.pause(containing(tool, "txtVanished", "not paid"), 20000);
		assertEquals(
			"1 transfer of yours no longer waits and is in no block of your chain. It was not "
				+ "paid. Send it again if it should still arrive and you have not done so since.\n"
				+ "1.25000000 LETH to " + recipient + ", note: watching is not protecting",
			shownTextOf(tool, "txtVanished"));
		click(tool, "btnVanishedUnderstood");
		assertFalse(
			GuiActionRunner.execute(() -> robot.finder()
				.findByName(tool.target(), "txtVanished", JTextComponent.class, false).isShowing()),
			"\"Understood\" takes the notice away");
	}

	/**
	 * What still waits is kept in the wallet's entry of the vault, through the file: the vault is
	 * saved and closed while the transfer waits, and the transfer is dropped before it is opened
	 * again. "Understood" is saved the same way, so the entry then keeps nothing any more
	 */
	@Test
	@DisplayName("a transfer that was dropped while the vault was closed is named when it is opened again, and not once more after \"Understood\" was saved (#921)")
	void aTransferDroppedWhileTheVaultWasClosed_isNamedAfterwards() throws Exception
	{
		Wallet wallet = Wallet.create();
		File chainFile = LethenonTestChains.payingTheWallet(wallet, tempHome);
		setTheChainFileOfTheSettings(chainFile);
		String database = "lethenon-wallet-kept.mcrdb";
		JInternalFrameFixture tool = openTheWalletWindow(database);
		String walletPassword = restore(tool, wallet);
		Pause.pause(containing(tool, "txtBalanceExact", "exactly 3.00000000 LETH"), 20000);
		sendFromTheOverview(tool, walletPassword, "1.25");
		application.saveDatabase();
		shutdownApplication();
		new ChainFile(chainFile.toPath()).writePending(List.of());

		JInternalFrameFixture afterwards = reopenTheWalletWindow(database);
		Pause.pause(containing(afterwards, "txtVanished", "not paid"), 20000);
		assertTrue(shownTextOf(afterwards, "txtVanished").contains("\n1.25000000 LETH to "),
			shownTextOf(afterwards, "txtVanished"));
		assertFalse(onTheEntry("lethenon.waiting").isEmpty(),
			"the entry goes on keeping it until the person took note");
		click(afterwards, "btnVanishedUnderstood");
		application.saveDatabase();
		shutdownApplication();

		JInternalFrameFixture onceMore = reopenTheWalletWindow(database);
		Pause.pause(containing(onceMore, "txtBalanceExact", "exactly 3.00000000 LETH"), 20000);
		assertEquals("", textOf(onceMore, "txtVanished"));
		assertNull(onTheEntry("lethenon.waiting"), "the entry keeps nothing any more");
	}

	/**
	 * The history through the installed plugin: what came in, what was sent and still waits, and
	 * the same transfer with its block once "Mine" put it into one
	 */
	@Test
	@DisplayName("\"Show the History\" lists what came in and what was sent from the overview, first waiting and then with its block")
	void theHistory_listsWhatCameInAndWhatWasSent() throws Exception
	{
		Wallet wallet = Wallet.create();
		File chainFile = LethenonTestChains.payingTheWallet(wallet, tempHome);
		setTheChainFileOfTheSettings(chainFile);
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-history.mcrdb");
		String walletPassword = restore(tool, wallet);
		Pause.pause(containing(tool, "txtBalanceExact", "exactly 3.00000000 LETH"), 20000);
		String recipient = sendFromTheOverview(tool, walletPassword, "1.25");

		application.openLethenonTool("Show the History");
		JInternalFrameFixture history = new JInternalFrameFixture(robot,
			application.requireInternalFrame("Show the History"));
		assertEquals("lethenon wallet (testnet), from the vault", textOf(history, "txtFromWallet"),
			"the history is that of the wallet in the vault, not of a file");
		click(history, "btnShowHistory");
		typeTheWalletPassword(walletPassword);
		Pause.pause(containing(history, "txtAnswer", "came in"), 30000);

		assertEquals(
			"8.00000000 LETH came in and 0.00000000 LETH went out, in 2 movements. 1 transfer "
				+ "waits for a block.",
			textOf(history, "txtAnswer"));
		assertEquals(
			List.of("waits for a block||sent to an account|-1.25000000 LETH",
				"2|received at your address|+5.00000000 LETH",
				"2|received on your account|+3.00000000 LETH"),
			linesOf(history), "the newest first, what waits above the blocks");
		assertEquals(recipient, shownTextOf(history, "txtOtherSide"),
			"the chosen line names who the transfer goes to");
		assertEquals("watching is not protecting", shownTextOf(history, "txtNote"));
		assertEquals("waits for a block", textOf(history, "txtDepth"));

		toTheFront(tool);
		mineFromTheOverview(tool, walletPassword);
		toTheFront(history);
		click(history, "btnShowHistory");
		typeTheWalletPassword(walletPassword);
		Pause.pause(containing(history, "txtAnswer", "4 movements"), 30000);

		assertEquals(List.of("3|block mined|", "3|sent to an account|-1.25000000 LETH"),
			linesOf(history).subList(0, 2).stream()
				.map(line -> line.startsWith("3|block mined|") ? "3|block mined|" : line).toList(),
			"the transfer has its block, and the block it is in pays the wallet");
		assertEquals("block 3, the last one of your chain", textOf(history, "txtDepth"));
	}

	/** The lines of the history: the block (or that it waits), what it was and the amount */
	private List<String> linesOf(final JInternalFrameFixture history)
	{
		return GuiActionRunner.execute(() -> {
			JTable table = history.table("tblHistory").target();
			List<String> lines = new ArrayList<>();
			for (int row = 0; row < table.getRowCount(); row++)
			{
				String waits = String.valueOf(table.getValueAt(row, 0));
				lines.add(("waits for a block".equals(waits) ? waits + "|" : "")
					+ table.getValueAt(row, 1) + "|" + table.getValueAt(row, 2) + "|"
					+ table.getValueAt(row, 3));
			}
			return lines;
		});
	}

	/** Mines one block for the wallet the overview shows, through the window its "Mine" opens */
	private void mineFromTheOverview(final JInternalFrameFixture tool, final String walletPassword)
	{
		click(tool, "btnMine");
		JInternalFrameFixture mine = new JInternalFrameFixture(robot,
			application.requireInternalFrame("Mine a Pun"));
		GuiActionRunner
			.execute(() -> mine.textBox("txtPun").target().setText("a pun against the cameras"));
		click(mine, "btnMine");
		typeTheWalletPassword(walletPassword);
		Pause.pause(containing(mine, "txtAnswer", "is yours"), 30000);
	}

	/**
	 * Sends from the wallet the overview shows, through the window its "Send" opens
	 *
	 * @return the account the transfer goes to, as it was typed
	 */
	private String sendFromTheOverview(final JInternalFrameFixture tool,
		final String walletPassword, final String amount)
	{
		String recipient = AddressText.ofAccount(
			TransactionSigner
				.asBytes(TransactionSigner.newKeyPair(SignatureSuite.ED25519).getPublic()),
			Chain.TEST_IDENTIFIER);
		JInternalFrameFixture send = openTheSendWindow(tool);
		GuiActionRunner.execute(() -> send.textBox("txtRecipient").target().setText(recipient));
		payFrom(send, walletPassword, amount);
		return recipient;
	}

	private JInternalFrameFixture openTheSendWindow(final JInternalFrameFixture tool)
	{
		click(tool, "btnSend");
		return new JInternalFrameFixture(robot, application.requireInternalFrame("Send LETH"));
	}

	/** Pays the recipient the send window holds */
	private void payFrom(final JInternalFrameFixture send, final String walletPassword,
		final String amount)
	{
		GuiActionRunner.execute(() -> {
			send.textBox("txtAmount").target().setText(amount);
			send.textBox("txtMemo").target().setText("watching is not protecting");
		});
		click(send, "btnSend");
		typeTheWalletPassword(walletPassword);
		Pause.pause(containing(send, "txtAnswer", "Sent:"), 30000);
	}

	/** Answers the dialog that asks for the wallet password at the click (A2.2 of #804) */
	private void typeTheWalletPassword(final String walletPassword)
	{
		JOptionPaneFixture question = awaitOptionPane();
		question.requireTitle("Wallet password");
		GuiActionRunner.execute(() -> robot.finder()
			.findByName(question.target(), "txtAskedPassword", JTextComponent.class, false)
			.setText(walletPassword));
		question.buttonWithText("Open the wallet").click();
	}

	/** Brings the window to the front of the others, as a click on it does */
	private void toTheFront(final JInternalFrameFixture tool)
	{
		assertFalse(GuiActionRunner.execute(() -> tool.target().isSelected()),
			"another window is in front");
		GuiActionRunner.execute(() -> {
			tool.target().moveToFront();
			tool.target().setSelected(true);
		});
		robot.waitForIdle();
		UiTestSpeed.step();
	}

	/**
	 * A9 of #804 through the installed plugin (#821): words stored in step 2 of the backup are
	 * removed again from the overview, after a confirmation, and only the property goes
	 */
	@Test
	@DisplayName("words stored in step 2 of the backup are removed from the overview after a confirmation, and nothing else of the entry goes (#821)")
	void wordsStoredInTheBackup_areRemovedFromTheOverview() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-remove-words.mcrdb");
		List<String> words = createAWalletWithItsWordsStored(tool);
		assertEquals(String.join(" ", words), onTheEntry(WORDS),
			"the words are stored, as ticked in step 2");
		Map<String, String> before = propertiesOfTheWallet();

		click(tool, "btnRemoveWords");
		assertTrue(
			textOf(tool, "txtRemoveWordsEffect")
				.contains("After the vault is saved, the words are not written to the vault file."),
			textOf(tool, "txtRemoveWordsEffect"));
		click(tool, "btnRemoveWordsConfirmed");
		Pause.pause(containing(tool, "txtNotice", "Save the vault"), 10000);

		Map<String, String> expected = new LinkedHashMap<>(before);
		expected.remove(WORDS);
		assertEquals(expected, propertiesOfTheWallet(),
			"the entry lost more or less than the words");
		assertFalse(GuiActionRunner.execute(() -> robot.finder()
			.findByName(tool.target(), "btnRemoveWords", java.awt.Component.class, false)
			.isVisible()), "the action stays after the words are gone");
		assertTrue(MysticCryptApplicationFrame.getInstance().getModelObject().isDirty(),
			"the removal is a change of the vault, to be saved");
	}

	/**
	 * The words stored in the vault are a protected property of the wallet's entry (#946), so the
	 * application's own edit dialog masks them: in the table, in a copy of the row and in the
	 * dialog of the property, which shows them only on request
	 */
	@Test
	@DisplayName("the words of a wallet stored in the vault are masked in the edit dialog of its entry and shown only on request (#946)")
	void wordsStoredInTheBackup_areMaskedInTheEditDialog() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-masked-words.mcrdb");
		List<String> words = createAWalletWithItsWordsStored(tool);
		String title = new String(walletsOfTheVault().get(0).getTitle());
		// back to the database view, whose tree and entries table are looked for in the frame
		FrameFixture frame = application.switchToPanelMode().showMainFrame();

		// the wallet's entry hangs at the root, whose entries the table shows with no node selected
		application.selectTreeRow(frame, 0);
		GuiActionRunner.execute(() -> frame.tree().target().clearSelection());
		application.selectEntryRowByTitle(frame, title);
		EditCryptEntrySteps editor = application.openTheEditDialog(frame);

		assertEquals(ProtectedPropertiesTableModel.MASK, editor.valueShownInTheTable(WORDS));
		assertEquals(WORDS + "\t" + ProtectedPropertiesTableModel.MASK,
			editor.copiedFromTheRow(WORDS), "a copy of the row is its name and the mask");
		EditCryptEntrySteps.PropertyDialogSteps property = editor.openPropertyForEditing(WORDS);
		assertTrue(property.valueIsMasked(), "the dialog opens the words in clear");
		property.pressShow();
		assertFalse(property.valueIsMasked(), "the show button did not show the words");
		assertEquals(String.join(" ", words), property.value());
		property.cancel();
		editor.cancel();
	}

	@Test
	@DisplayName("\"Export the wallet file ...\" in the overview's \"More ...\" writes the wallet's sealed file under the proposed name once the box is ticked, and \"Done\" goes back to the overview (A7 of #804)")
	void theExportFromTheOverview_writesTheSealedFile() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-export.mcrdb");
		String walletPassword = createAWalletUpToTheWords(tool);
		List<String> words = wordsOnScreen(tool);
		click(tool, "btnWrittenDown");
		answerTheThreeWords(tool, words);
		click(tool, "btnQuestionConfirmed");
		Pause.pause(stepThreeShown(tool), 10000);
		click(tool, "btnDone");
		Pause.pause(shown(tool, "txtAddress"), 10000);

		SwingUtilities.invokeLater(() -> tool.button("btnMore").target().doClick());
		application.chooseFromShowingPopup("Export the wallet file ...");
		Pause.pause(stepThreeShown(tool), 10000);
		assertEquals("Export the wallet file", labelOf(tool, "lblExportTitle"),
			"the export of its own has a title of its own, not the backup's step 3");
		SwingUtilities.invokeLater(() -> tool.checkBox("chkExportUnderstood").target().doClick());
		robot.waitForIdle();
		SwingUtilities.invokeLater(() -> tool.button("btnChooseExportFile").target().doClick());
		JFileChooser chooser = JFileChooserFinder.findFileChooser()
			.withTimeout(10, TimeUnit.SECONDS).using(robot).target();
		File proposed = GuiActionRunner.execute(chooser::getSelectedFile);
		assertEquals("lethenon-testnet.lethwf", proposed.getName(),
			"the save dialog proposes the name with the wallet's network");
		SwingUtilities.invokeLater(chooser::approveSelection);
		robot.waitForIdle();
		Pause.pause(shown(tool, "txtChecksum"), 10000);

		assertEquals(onTheEntry(ADDRESS),
			WalletFile.read(proposed.toPath(), walletPassword.toCharArray()).address().toText(),
			"the file is the wallet of the overview, sealed with its password");
		click(tool, "btnDone");
		Pause.pause(new Condition("the overview is shown again")
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner.execute(() -> tool.button("btnMore").target().isShowing());
			}
		}, 10000);
		assertEquals(1, walletsOfTheVault().size(), "the export added or removed no entry");
	}

	/** Brings a new chain file up to the node's tip through the plugin's sync window */
	private void syncThroughThePlugin(final File chainFile, final int port)
	{
		application.openPluginTool("Synchronise with a Node", "Synchronise with a Node");
		JInternalFrameFixture sync = new JInternalFrameFixture(robot,
			application.internalFrame("Synchronise with a Node"));
		GuiActionRunner.execute(() -> {
			sync.textBox("txtChainFile").target().setText(chainFile.getAbsolutePath());
			sync.textBox("txtNode").target().setText("127.0.0.1:" + port);
		});
		UiTestSpeed.step();
		click(sync, "btnSync");
		Pause.pause(containing(sync, "txtAnswer", "up to date"), 20000);
	}

	/**
	 * Restores the wallet from its 24 words into the vault
	 *
	 * @return the password the wallet is sealed with
	 */
	private String restore(final JInternalFrameFixture tool, final Wallet wallet)
	{
		return restore(tool, wallet, "btnRestore");
	}

	private String restore(final JInternalFrameFixture tool, final Wallet wallet,
		final String button)
	{
		click(tool, button);
		return typeTheWordsAndRestore(tool, wallet);
	}

	private void restoreOnTheMainNetwork(final JInternalFrameFixture tool, final Wallet wallet)
	{
		click(tool, "btnAnotherRestore");
		tool.comboBox("cbxRestoreNetwork").selectItem(1);
		typeTheWordsAndRestore(tool, wallet);
	}

	private String typeTheWordsAndRestore(final JInternalFrameFixture tool, final Wallet wallet)
	{
		String walletPassword = TestPasswords.throwaway();
		GuiActionRunner.execute(() -> {
			JTextComponent first = tool.textBox("txtWords1").target();
			first.getTransferHandler().importData(
				new TransferHandler.TransferSupport(first, new StringSelection(wallet.phrase())));
			tool.textBox("txtRestorePassword").target().setText(walletPassword);
			tool.textBox("txtRestorePasswordRepeated").target().setText(walletPassword);
		});
		UiTestSpeed.step();
		click(tool, "btnRestoreConfirmed");
		Pause.pause(shown(tool, "txtAddress"), 10000);
		return walletPassword;
	}

	@Test
	@DisplayName("an entry whose address is not its wallet's warns with both addresses when the wallet is opened; Close changes nothing, a confirmed replacement writes the wallet's address (#716)")
	void anEntryWithAForeignAddress_warnsAndReplacesOnlyWhenConfirmed() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-mismatch.mcrdb");
		String walletPassword = createAWalletUpToTheWords(tool);
		List<String> words = wordsOnScreen(tool);
		String actual = Wallet.fromPhrase(String.join(" ", words)).address().toText();
		click(tool, "btnWrittenDown");
		answerTheThreeWords(tool, words);
		click(tool, "btnQuestionConfirmed");
		Pause.pause(stepThreeShown(tool), 10000);
		click(tool, "btnDone");
		Pause.pause(shown(tool, "txtAddress"), 10000);
		String foreign = Wallet.create().address().toText();
		recordOnTheEntry(ADDRESS, foreign);

		JOptionPaneFixture warning = openTheWords(tool, walletPassword);
		assertEquals("The address in this entry does not belong to its wallet",
			GuiActionRunner
				.execute(() -> ((java.awt.Dialog)SwingUtilities.getWindowAncestor(warning.target()))
					.getTitle()));
		String message = GuiActionRunner
			.execute(() -> String.valueOf(warning.target().getMessage()));
		assertTrue(message.contains(written(foreign)) && message.contains(written(actual)),
			message);
		assertTrue(message.contains("Nothing was changed."), message);
		assertEquals("Close",
			GuiActionRunner.execute(() -> String.valueOf(warning.target().getInitialValue())),
			"Close is the default");
		warning.buttonWithText("Close").click();
		robot.waitForIdle();
		assertEquals(foreign, onTheEntry(ADDRESS), "Close changes nothing");

		// after Close the words show, as asked for; leaving them keeps the wallet
		Pause.pause(theWordsShown(tool), 10000);
		click(tool, "btnWordsCancelled");
		Pause.pause(shown(tool, "txtAddress"), 10000);
		JOptionPaneFixture again = openTheWords(tool, walletPassword);
		// the confirmation is modal too: a robot click would wait for it inside the first dialog
		javax.swing.JButton use = again.buttonWithText("Use the wallet's address").target();
		SwingUtilities.invokeLater(use::doClick);
		Pause.pause(new Condition("the confirmation T6a shows")
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner
					.execute(
						() -> java.util.Arrays.stream(java.awt.Window.getWindows())
							.anyMatch(window -> window.isShowing()
								&& window instanceof java.awt.Dialog dialog
								&& "Replace the address in the entry?".equals(dialog.getTitle())));
			}
		}, 20000);
		JOptionPaneFixture confirmation = awaitOptionPane();
		String confirmText = GuiActionRunner
			.execute(() -> String.valueOf(confirmation.target().getMessage()));
		assertTrue(confirmText.contains("Old: " + written(foreign))
			&& confirmText.contains(written(actual)), confirmText);
		assertEquals("Cancel",
			GuiActionRunner.execute(() -> String.valueOf(confirmation.target().getInitialValue())),
			"Cancel is the default");
		confirmation.buttonWithText("Replace").click();
		robot.waitForIdle();

		assertEquals(actual, onTheEntry(ADDRESS),
			"the confirmed replacement wrote the wallet's address");
	}

	@Test
	@DisplayName("an entry with the key of a quantum-safe account its wallet does not have says so when the wallet is opened; Close changes nothing, \"Use the wallet's key\" writes the wallet's own (#700)")
	void anEntryWithAForeignAccountKey_saysSo_andTakesTheWalletsKeyOnRequest() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-account-key.mcrdb");
		Wallet wallet = Wallet.create();
		String walletPassword = restore(tool, wallet);
		String own = accountKeyOf(wallet);
		assertEquals(own, onTheEntry(ACCOUNT_KEY), "the entry records the wallet's own key");
		String foreign = accountKeyOf(Wallet.create());
		recordOnTheEntry(ACCOUNT_KEY, foreign);

		JOptionPaneFixture warning = openTheWords(tool, walletPassword);
		assertEquals("The quantum-safe account in this entry does not belong to its wallet",
			GuiActionRunner
				.execute(() -> ((java.awt.Dialog)SwingUtilities.getWindowAncestor(warning.target()))
					.getTitle()));
		String message = GuiActionRunner
			.execute(() -> String.valueOf(warning.target().getMessage()));
		assertTrue(message.contains("The balance in the overview counts that account"), message);
		assertTrue(message.contains("Nothing was changed."), message);
		assertEquals("Close",
			GuiActionRunner.execute(() -> String.valueOf(warning.target().getInitialValue())),
			"Close is the default");
		warning.buttonWithText("Close").click();
		robot.waitForIdle();
		assertEquals(foreign, onTheEntry(ACCOUNT_KEY), "Close changes nothing");

		Pause.pause(theWordsShown(tool), 10000);
		click(tool, "btnWordsCancelled");
		Pause.pause(shown(tool, "txtAddress"), 10000);
		openTheWords(tool, walletPassword).buttonWithText("Use the wallet's key").click();
		Pause.pause(theWordsShown(tool), 10000);
		assertEquals(own, onTheEntry(ACCOUNT_KEY), "the entry has the wallet's own key again");
	}

	/** An address as lethenon 0.10.0 writes it for the test network (#924) */
	private static String written(final String recorded)
	{
		return AddressText.of(PublishedAddress.parse(recorded), Chain.TEST_IDENTIFIER);
	}

	private static String accountKeyOf(final Wallet wallet)
	{
		return wallet.spendKey(SignatureSuite.ML_DSA_65).toString();
	}

	/** The words show after a question about the entry is answered, as they were asked for */
	private Condition theWordsShown(final JInternalFrameFixture tool)
	{
		return new Condition("the words are shown")
		{
			@Override
			public boolean test()
			{
				return !labelOf(tool, "lblWord24").isEmpty();
			}
		};
	}

	/** Asks for the words on request, which unseals the wallet, and waits for the warning */
	private JOptionPaneFixture openTheWords(final JInternalFrameFixture tool,
		final String walletPassword)
	{
		click(tool, "btnBackup");
		GuiActionRunner
			.execute(() -> tool.textBox("txtUnsealPassword").target().setText(walletPassword));
		SwingUtilities.invokeLater(() -> tool.button("btnUnsealConfirmed").target().doClick());
		return awaitOptionPane();
	}

	/** Writes a value on the wallet's entry, through the plugin's own vault access */
	private static void recordOnTheEntry(final String property, final String recorded)
	{
		GuiActionRunner.execute(() -> {
			MarkedEntryAccess access = new MarkedEntryAccess(WALLET_MARKER,
				new ModelVaultState(MysticCryptApplicationFrame.getInstance().getModelObject()));
			PluginEntry entry = access.entries().get(0);
			entry.setProperty(new EntryProperty(property, recorded, false));
			access.change(entry);
		});
	}

	private static String onTheEntry(final String property)
	{
		return propertiesOfTheWallet().get(property);
	}

	private static Map<String, String> propertiesOfTheWallet()
	{
		Map<String, String> values = new LinkedHashMap<>();
		walletsOfTheVault().get(0).getProperties()
			.forEach(property -> values.put(property.name(), property.value()));
		return values;
	}

	/** Types the words step 2 asks for, read from the positions its labels name */
	private void answerTheThreeWords(final JInternalFrameFixture tool, final List<String> words)
	{
		for (int answer = 1; answer <= 3; answer++)
		{
			int position = Integer
				.parseInt(labelOf(tool, "lblAnswer" + answer).replaceAll("\\D", ""));
			String field = "txtAnswer" + answer;
			String word = words.get(position - 1);
			GuiActionRunner.execute(() -> tool.textBox(field).target().setText(word));
		}
		UiTestSpeed.step();
	}

	/** The test plan's TC-0083 through the window: the 24 fields, the button and the sentence */
	@Test
	@DisplayName("a backup check with one wrong word says so and leaves the day of the last successful check, the right words record today")
	void aBackupCheckWithOneWrongWord_saysSo_andKeepsTheDayOfTheLastSuccess() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-backup-check.mcrdb");
		Wallet wallet = Wallet.create();
		restore(tool, wallet);
		String lastSuccess = LocalDate.now().minusDays(3).toString();
		recordOnTheEntry(CHECKED_ON, lastSuccess);
		List<String> words = List.of(wallet.phrase().split(" "));
		List<String> oneWrong = new ArrayList<>(words);
		oneWrong.set(6, "abandon".equals(words.get(6)) ? "ability" : "abandon");

		click(tool, "btnBackupCheck");
		checkTheWords(tool, oneWrong);

		Pause.pause(containing(tool, "txtCheckResult", "One is wrong or two are swapped."), 20000);
		assertEquals(
			"The words do not match this wallet. One is wrong or two are swapped. The date "
				+ "of the last successful check stays.",
			shownTextOf(tool, "txtCheckResult"));
		assertEquals(lastSuccess, onTheEntry(CHECKED_ON));

		checkTheWords(tool, words);

		Pause.pause(containing(tool, "txtCheckResult", "These words match your wallet."), 20000);
		assertEquals(LocalDate.now().toString(), onTheEntry(CHECKED_ON));
	}

	private void checkTheWords(final JInternalFrameFixture tool, final List<String> words)
	{
		GuiActionRunner.execute(() -> {
			for (int position = 1; position <= words.size(); position++)
			{
				tool.textBox("txtCheckWords" + position).target().setText(words.get(position - 1));
			}
		});
		UiTestSpeed.step();
		click(tool, "btnCheckConfirmed");
	}

	@Test
	@DisplayName("locking while the 24 words are shown takes the unconfirmed wallet back out of the vault")
	void lockingWhileTheWordsAreShown_takesTheWalletBack() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-lock.mcrdb");
		createAWalletUpToTheWords(tool);
		assertEquals(1, walletsOfTheVault().size(),
			"the wallet is in the vault while its words show");

		application.lockWorkspace();
		application.unlockWorkspace(MASTER_PASSWORD);

		assertEquals(List.of(), walletsOfTheVault(),
			"the wallet whose words were never confirmed is gone after the lock");
	}

	/**
	 * A wallet left behind in the vault would be offered again, could be paid, and would be taken
	 * out at the next lock
	 */
	@Test
	@DisplayName("closing the window while the 24 words are shown takes the unconfirmed wallet back out of the vault at once")
	void closingTheWindowOnTheWords_takesTheWalletBack() throws Exception
	{
		JInternalFrameFixture tool = openTheWalletWindow("lethenon-wallet-closed.mcrdb");
		createAWalletUpToTheWords(tool);
		assertEquals(1, walletsOfTheVault().size(),
			"the wallet is in the vault while its words show");

		tool.close();
		robot.waitForIdle();

		assertEquals(List.of(), walletsOfTheVault());
	}

	private ApplicationSteps application;

	private JInternalFrameFixture openTheWalletWindow(final String databaseName) throws Exception
	{
		installPluginRequiringItBuilt(LETHENON_ZIP);
		File databaseFile = new File(tempHome, databaseName);
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		return reopenTheWalletWindow(databaseName);
	}

	/** Signs in to a database that is there and opens the overview, the plugin being installed */
	private JInternalFrameFixture reopenTheWalletWindow(final String databaseName) throws Exception
	{
		application = signInWithExistingDatabase(new File(tempHome, databaseName), MASTER_PASSWORD);
		application.showMainFrame();
		application.openLethenonWallet();
		return new JInternalFrameFixture(robot, application.lethenonWallet());
	}

	/** Stores the node in the file the settings dialog keeps the plugin's settings in */
	private static void setTheNodeOfTheSettings(final String node) throws IOException
	{
		storeTheSetting("node", node);
	}

	/** Stores the chain file where the settings dialog does */
	private static void setTheChainFileOfTheSettings(final File chainFile) throws IOException
	{
		storeTheSetting("chain.file", chainFile.getAbsolutePath());
	}

	private static void storeTheSetting(final String key, final String value) throws IOException
	{
		Map<String, String> setting = Map.of(key, value);
		PluginSettingsStore.save(PluginSettingsStore.configurationDirectory(), "lethenon-plugin",
			setting, setting);
	}

	private String createAWalletUpToTheWords(final JInternalFrameFixture tool)
	{
		String walletPassword = TestPasswords.throwaway();
		click(tool, "btnCreate");
		GuiActionRunner.execute(() -> {
			tool.textBox("txtCreatePassword").target().setText(walletPassword);
			tool.textBox("txtCreatePasswordRepeated").target().setText(walletPassword);
		});
		UiTestSpeed.step();
		click(tool, "btnCreateConfirmed");
		Pause.pause(new Condition("the 24 words are shown")
		{
			@Override
			public boolean test()
			{
				return !labelOf(tool, "lblWord24").isEmpty();
			}
		}, 20000);
		return walletPassword;
	}

	/** Goes through the backup with the box "store the words" ticked, to the overview */
	private List<String> createAWalletWithItsWordsStored(final JInternalFrameFixture tool)
	{
		createAWalletUpToTheWords(tool);
		List<String> words = wordsOnScreen(tool);
		click(tool, "btnWrittenDown");
		answerTheThreeWords(tool, words);
		SwingUtilities.invokeLater(() -> tool.checkBox("chkStoreWords").target().doClick());
		robot.waitForIdle();
		click(tool, "btnQuestionConfirmed");
		Pause.pause(stepThreeShown(tool), 10000);
		click(tool, "btnDone");
		Pause.pause(shown(tool, "txtAddress"), 10000);
		return words;
	}

	private static List<PluginEntry> walletsOfTheVault()
	{
		return entriesOfTheVault(WALLET_MARKER);
	}

	private static List<PluginEntry> entriesOfTheVault(final String marker)
	{
		return GuiActionRunner.execute(() -> accessTo(marker).entries());
	}

	private static MarkedEntryAccess accessTo(final String marker)
	{
		return new MarkedEntryAccess(marker,
			new ModelVaultState(MysticCryptApplicationFrame.getInstance().getModelObject()));
	}

	private void click(final JInternalFrameFixture tool, final String button)
	{
		SwingUtilities.invokeLater(() -> tool.button(button).target().doClick());
		robot.waitForIdle();
		UiTestSpeed.step();
	}

	/** The 24 words step 1 shows, without the numbers in front of them */
	private List<String> wordsOnScreen(final JInternalFrameFixture tool)
	{
		List<String> words = new ArrayList<>();
		for (int position = 1; position <= 24; position++)
		{
			words.add(labelOf(tool, "lblWord" + position).replaceFirst("^\\d+\\. ", ""));
		}
		return words;
	}

	/** Step 3 of the backup, the sealed file, is on screen: its "Done" shows */
	private static Condition stepThreeShown(final JInternalFrameFixture tool)
	{
		return new Condition("step 3, the export, is shown")
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner.execute(() -> tool.button("btnDone").target().isShowing());
			}
		};
	}

	private static Condition shown(final JInternalFrameFixture tool, final String field)
	{
		return new Condition(field + " shows a value")
		{
			@Override
			public boolean test()
			{
				return !textOf(tool, field).isEmpty();
			}
		};
	}

	private static Condition containing(final JInternalFrameFixture tool, final String field,
		final String expected)
	{
		return new Condition(field + " contains \"" + expected + "\"")
		{
			@Override
			public boolean test()
			{
				return textOf(tool, field).contains(expected);
			}
		};
	}

	/**
	 * What a text field holds, also while it is not on screen, so a condition can wait on a field
	 * that shows only once its answer is there
	 */
	private static String textOf(final JInternalFrameFixture tool, final String componentName)
	{
		return GuiActionRunner.execute(() -> tool.robot().finder()
			.findByName(tool.target(), componentName, JTextComponent.class, false).getText());
	}

	/** What a text on screen says; a text that is not on screen fails the test */
	private static String shownTextOf(final JInternalFrameFixture tool, final String componentName)
	{
		return GuiActionRunner.execute(() -> tool.robot().finder()
			.findByName(tool.target(), componentName, JTextComponent.class, true).getText());
	}

	/**
	 * What a label shows, also while its view is not on screen: the words' labels are read after
	 * the window has left the view that shows them
	 */
	private String labelOf(final JInternalFrameFixture tool, final String componentName)
	{
		return GuiActionRunner.execute(() -> robot.finder()
			.findByName(tool.target(), componentName, JLabel.class, false).getText());
	}
}
