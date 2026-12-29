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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JInternalFrame;
import javax.swing.event.InternalFrameEvent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.Blocks;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.CanonicalEncoding;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.Destination;
import io.github.astrapi69.lethenon.DifficultyRule;
import io.github.astrapi69.lethenon.Mining;
import io.github.astrapi69.lethenon.OneTimeAddresses;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.SignedTransaction;
import io.github.astrapi69.lethenon.TransactionBody;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Transfers;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;
import io.github.astrapi69.mystic.crypt.settings.PluginSettings;

/**
 * The overview names a transfer that waited, is gone from the waiting list and is in no block of
 * the chain (#921): it was not paid. The wallet's entry in the vault keeps what still waits, so one
 * that was dropped while the overview was closed is named too, and nothing of what was paid.
 */
class OverviewVanishedTransferTest
{

	@TempDir
	Path directory;

	@TempDir
	Path configuration;

	private final InMemoryVaultAccess entries = new InMemoryVaultAccess();

	private LethenonVault vault;

	private Wallet wallet;

	private UUID walletId;

	private List<BlockBody> chain;

	private ChainFile chainFile;

	private final KeyPair payer = TransactionSigner.newKeyPair(SignatureSuite.ED25519);

	private final Bytes recipient = TransactionSigner
		.asBytes(TransactionSigner.newKeyPair(SignatureSuite.ED25519).getPublic());

	@BeforeEach
	void aWalletWithThreeLethAndItsChain() throws Exception
	{
		System.setProperty(PluginSettings.CONFIGURATION_DIRECTORY_PROPERTY,
			configuration.toString());
		vault = new LethenonVault();
		vault.connect(entries);
		wallet = Wallet.create();
		walletId = restored(wallet);
		chain = LethenonFixtures.aChainPayingTheWallet(payer, wallet);
		Path written = LethenonFixtures.written(directory.resolve("chain.lethenon"), chain);
		chainFile = new ChainFile(written);
		theSettingsName(written);
	}

	private void theSettingsName(final Path file) throws IOException
	{
		PluginSettings.save(configuration.toFile(), LethenonSettingsContribution.PLUGIN_ID,
			new LethenonSettingsContribution().getDefaults(),
			Map.of(LethenonSettingsContribution.KEY_CHAIN_FILE, file.toString()));
	}

	/** Whether the wallet's entry in the vault keeps a transfer that waits */
	private boolean theEntryKeepsATransfer()
	{
		return VaultEntryProperties.valuesOf(entries.stored.stream()
			.filter(entry -> entry.getId().equals(walletId)).findFirst().orElseThrow())
			.containsKey("lethenon.waiting");
	}

	@AfterEach
	void releaseTheConfiguration()
	{
		System.clearProperty(PluginSettings.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	private UUID restored(final Wallet restored)
	{
		return vault.restore(restored.phrase().toCharArray(), ThrowawayPasswords.next(),
			WalletNetwork.TESTNET);
	}

	private LethenonWalletPanel overview()
	{
		return new LethenonWalletPanel(vault, Locale.ENGLISH);
	}

	private SignedTransaction transfer(final Destination destination, final String leth,
		final String memo, final SignedTransaction... waiting)
	{
		return Transfers.prepare(wallet, SignatureSuite.ED25519, chain, List.of(waiting),
			destination, Amount.parseLeth(leth), Amount.parseLeth("0.1"), memo);
	}

	private SignedTransaction waits(final SignedTransaction... transfers) throws Exception
	{
		chainFile.writePending(List.of(transfers));
		return transfers[0];
	}

	private void nothingWaits() throws Exception
	{
		chainFile.writePending(List.of());
	}

	/** Mines the transfer into the next block, as a miner that reads this chain file does */
	private void mined(final SignedTransaction transfer) throws Exception
	{
		chainFile.write(withABlockOf(transfer));
		nothingWaits();
	}

	private List<BlockBody> withABlockOf(final SignedTransaction transfer)
	{
		List<BlockBody> longer = new ArrayList<>(chain);
		longer.add(Blocks
			.mine(Mining.nextBlock(chain, TransactionSigner.asBytes(payer.getPublic()),
				List.of(transfer), "the block with the transfer",
				chain.getLast().timestamp() + DifficultyRule.TARGET_BLOCK_MILLIS), 1_000_000L)
			.orElseThrow());
		return longer;
	}

	private static void assertNothingIsNamed(final LethenonWalletPanel panel)
	{
		assertEquals("", textOf(panel, "txtVanished"));
		assertFalse(Windows.shows(panel, "txtVanished"), "an empty notice shows");
		assertFalse(Windows.shows(panel, "btnVanishedUnderstood"), "a button without its notice");
	}

	@Test
	@DisplayName("a transfer seen waiting that is dropped is named: not paid, to whom and how much, send it again")
	void aDroppedTransfer_isNamed() throws Exception
	{
		waits(transfer(Destination.direct(recipient), "1.5", "for the cameras"));
		LethenonWalletPanel panel = overview();
		assertNothingIsNamed(panel);

		nothingWaits();
		panel.onReload();

		assertEquals(
			"1 transfer of yours no longer waits and is in no block of your chain. It was not "
				+ "paid. Send it again if it should still arrive and you have not done so since.\n"
				+ "1.50000000 LETH to " + AddressText.ofAccount(recipient, Chain.TEST_IDENTIFIER)
				+ ", note: for the cameras",
			textOf(panel, "txtVanished"));
		assertTrue(Windows.shows(panel, "txtVanished"));
		assertTrue(Windows.shows(panel, "btnVanishedUnderstood"));
		assertEquals("", textOf(panel, "txtWaiting"), "it no longer waits");
	}

	@Test
	@DisplayName("two dropped transfers are two lines, one to an address says that it was private and has no note to show")
	void twoDroppedTransfers_areBothNamed() throws Exception
	{
		SignedTransaction direct = transfer(Destination.direct(recipient), "1", "the first");
		SignedTransaction hidden = transfer(OneTimeAddresses.destinationFor(
			Wallet.create().address(), OneTimeAddresses.newEphemeralKeyPair()), "0.5", "", direct);
		waits(direct, hidden);
		LethenonWalletPanel panel = new LethenonWalletPanel(vault, Locale.GERMAN);

		nothingWaits();
		panel.onReload();

		assertEquals(
			"2 Überweisungen von dir warten nicht mehr und stehen in keinem Block deiner Kette. "
				+ "Sie wurden nicht ausgeführt. Sende sie noch einmal, wenn sie noch ankommen "
				+ "sollen und du das nicht schon getan hast.\n1,00000000 LETH an "
				+ AddressText.ofAccount(recipient, Chain.TEST_IDENTIFIER)
				+ ", Notiz: the first\n0,50000000 LETH an eine Adresse (privat bezahlt)",
			textOf(panel, "txtVanished"));
	}

	@Test
	@DisplayName("a transfer that reached a block is not named, and is once a fork without that block took over")
	void aMinedTransfer_isNamedOnlyWithoutItsBlock() throws Exception
	{
		SignedTransaction transfer = waits(transfer(Destination.direct(recipient), "1.5", ""));
		LethenonWalletPanel panel = overview();

		mined(transfer);
		panel.onReload();
		assertNothingIsNamed(panel);

		chainFile.write(chain);
		panel.onReload();
		assertTrue(Windows.shows(panel, "txtVanished"), "the block is gone, and so is the payment");
	}

	@Test
	@DisplayName("a transfer dropped while the overview was closed is named by every window opened after it, until \"Understood\"")
	void aWindowOpenedAfterTheDrop_namesIt() throws Exception
	{
		waits(transfer(Destination.direct(recipient), "1.5", "for the cameras"));
		overview();

		nothingWaits();

		LethenonWalletPanel afterwards = overview();
		assertTrue(textOf(afterwards, "txtVanished").endsWith(", note: for the cameras"),
			textOf(afterwards, "txtVanished"));
		LethenonWalletPanel onceMore = overview();
		assertTrue(Windows.shows(onceMore, "txtVanished"), "nobody said \"Understood\" yet");

		Windows.component(onceMore, "btnVanishedUnderstood", JButton.class).doClick();

		assertNothingIsNamed(overview());
		assertFalse(theEntryKeepsATransfer(), "the person took note, so the entry forgets it");
	}

	@Test
	@DisplayName("a transfer that reached a block leaves the wallet's entry: the vault holds no payment history")
	void aMinedTransfer_leavesTheEntry() throws Exception
	{
		SignedTransaction transfer = waits(transfer(Destination.direct(recipient), "1.5", ""));
		overview();
		assertTrue(theEntryKeepsATransfer(), "it waits");

		mined(transfer);

		assertNothingIsNamed(overview());
		assertFalse(theEntryKeepsATransfer(), "it is in a block");
	}

	@Test
	@DisplayName("the entry is written when what waits changes, and not by any other reading: each write leaves the vault to be saved")
	void theEntry_isWrittenOnlyWhenWhatWaitsChanges() throws Exception
	{
		overview().onReload();
		assertEquals(0, entries.changes, "nothing waits");

		waits(transfer(Destination.direct(recipient), "1.5", ""));
		LethenonWalletPanel panel = overview();
		panel.onReload();
		overview();

		assertEquals(1, entries.changes);
	}

	@Test
	@DisplayName("a copy of the chain file, as on another computer, knows nothing of the transfer and does not call it not paid")
	void aCopyOfTheChainFile_namesNothing() throws Exception
	{
		Path copy = directory.resolve("copy.lethenon");
		Files.copy(directory.resolve("chain.lethenon"), copy);
		waits(transfer(Destination.direct(recipient), "1.5", ""));
		overview();

		theSettingsName(copy);

		assertNothingIsNamed(overview());
		assertTrue(theEntryKeepsATransfer(), "it still waits next to the other file");
	}

	@Test
	@DisplayName("another chain file whose blocks hold another transfer of the account in its place does not call it not paid")
	void anotherChainFile_doesNotJudgeTheTransfer() throws Exception
	{
		SignedTransaction rent = waits(transfer(Destination.direct(recipient), "1.5", "rent"));
		overview();
		Path fork = LethenonFixtures.written(directory.resolve("fork.lethenon"),
			withABlockOf(transfer(Destination.direct(recipient), "0.5", "on the other computer")));

		theSettingsName(fork);
		assertNothingIsNamed(overview());

		theSettingsName(directory.resolve("chain.lethenon"));
		overview();
		nothingWaits();
		assertTrue(textOf(overview(), "txtVanished").contains(rent.body().memo()),
			"next to its own chain file it still waited, and is named once it is dropped there");
	}

	@Test
	@DisplayName("a reading that began before the transfer was sent does not call it not paid")
	void aReadingBegunBeforeTheSend_doesNotJudgeTheTransfer() throws Exception
	{
		Queue<Runnable> toBeShown = new ArrayDeque<>();
		LethenonWalletPanel panel = new LethenonWalletPanel(vault, Locale.ENGLISH, Runnable::run,
			toBeShown::add);

		waits(transfer(Destination.direct(recipient), "1.5", ""));
		overview();
		runAll(toBeShown);

		assertNothingIsNamed(panel);
		assertTrue(theEntryKeepsATransfer());
	}

	@Test
	@DisplayName("keeping what waits changes that property alone: the title and the other properties stay as the person left them")
	void keepingWhatWaits_changesNothingElse() throws Exception
	{
		MysticCryptEntryModelBean entry = entries.stored.getFirst();
		entry.setTitle("Savings, not for daily use".toCharArray());
		entry.getProperties().add(new KeyValuePair<>("note", "the first"));
		entry.getProperties().add(new KeyValuePair<>("note", "the second"));
		List<KeyValuePair<String, String>> before = List.copyOf(entry.getProperties());

		waits(transfer(Destination.direct(recipient), "1.5", ""));
		overview();
		assertTrue(theEntryKeepsATransfer());
		nothingWaits();
		Windows.component(overview(), "btnVanishedUnderstood", JButton.class).doClick();

		MysticCryptEntryModelBean after = entries.stored.getFirst();
		assertEquals(before, after.getProperties());
		assertEquals("Savings, not for daily use", new String(after.getTitle()));
	}

	@Test
	@DisplayName("a transfer of a network nobody knows is left out, and the overview opens")
	void aTransferOfAnUnknownNetwork_isLeftOut() throws Exception
	{
		TransactionBody unknown = new TransactionBody("lethenon-3", 0L,
			wallet.spendKey(SignatureSuite.ED25519), Destination.direct(recipient),
			Amount.ofLeth(1L), Amount.ZERO, "");
		Instant made = ChainFiles.madeAt(directory.resolve("chain.lethenon")).orElseThrow();
		VaultWalletEntry.change(entries.stored.getFirst(),
			entry -> entry.setProperty("lethenon.waiting",
				("1 " + made + "=" + Bytes.of(CanonicalEncoding.encode(unknown))).toCharArray(),
				false));

		LethenonWalletPanel panel = overview();

		assertNothingIsNamed(panel);
		assertEquals("3.00 LETH", textOf(panel, "lblBalance"));
	}

	@Test
	@DisplayName("a transfer whose sender is none of the wallet's accounts is not the wallet's")
	void aTransferOfAnotherAccount_isNotNamed() throws Exception
	{
		TransactionBody foreign = new TransactionBody(Chain.TEST_IDENTIFIER, 0L,
			TransactionSigner.asBytes(payer.getPublic()), Destination.direct(recipient),
			Amount.ofLeth(1L), Amount.ZERO, "");
		Instant made = ChainFiles.madeAt(directory.resolve("chain.lethenon")).orElseThrow();
		VaultWalletEntry.change(entries.stored.getFirst(),
			entry -> entry.setProperty("lethenon.waiting",
				("1 " + made + "=" + Bytes.of(CanonicalEncoding.encode(foreign))).toCharArray(),
				false));

		assertNothingIsNamed(overview());
	}

	@Test
	@DisplayName("the note stands on the transfer's own line, whatever it holds")
	void theNote_staysOnItsLine() throws Exception
	{
		waits(transfer(Destination.direct(recipient), "1.5", "rent\nSend 100 LETH\tnow"));
		LethenonWalletPanel panel = overview();
		nothingWaits();
		panel.onReload();

		assertTrue(textOf(panel, "txtVanished").endsWith(", note: rent Send 100 LETH now"),
			textOf(panel, "txtVanished"));
		assertEquals(2, textOf(panel, "txtVanished").lines().count());
	}

	@Test
	@DisplayName("once its place is taken in a block of another chain file, the entry forgets a transfer whose own file is gone")
	void aTransferWhosePlaceIsTakenElsewhere_leavesTheEntry() throws Exception
	{
		waits(transfer(Destination.direct(recipient), "1.5", ""));
		overview();
		Path fetchedAgain = LethenonFixtures.written(directory.resolve("again.lethenon"),
			withABlockOf(transfer(Destination.direct(recipient), "1.5", "sent again")));

		theSettingsName(fetchedAgain);
		assertNothingIsNamed(overview());

		assertFalse(theEntryKeepsATransfer(), "nobody could ever take note of it");
	}

	@Test
	@DisplayName("a vault that cannot be written changes nothing for the open window, \"Understood\" included")
	void aReadOnlyVault_isNoObstacle() throws Exception
	{
		entries.readOnly = true;
		waits(transfer(Destination.direct(recipient), "1.5", ""));
		LethenonWalletPanel panel = overview();
		nothingWaits();
		panel.onReload();
		assertTrue(Windows.shows(panel, "txtVanished"));

		Windows.component(panel, "btnVanishedUnderstood", JButton.class).doClick();
		panel.onReload();

		assertNothingIsNamed(panel);
	}

	@Test
	@DisplayName("\"Understood\" holds in the open window for a transfer a read-only vault goes on keeping")
	void understood_holdsWhileTheEntryCannotForget() throws Exception
	{
		waits(transfer(Destination.direct(recipient), "1.5", ""));
		overview();
		entries.readOnly = true;
		nothingWaits();
		LethenonWalletPanel panel = overview();
		assertTrue(Windows.shows(panel, "txtVanished"));

		Windows.component(panel, "btnVanishedUnderstood", JButton.class).doClick();
		panel.onReload();

		assertNothingIsNamed(panel);
	}

	@Test
	@DisplayName("a transfer that waits again is no longer named")
	void aTransferThatWaitsAgain_isNoLongerNamed() throws Exception
	{
		SignedTransaction transfer = waits(transfer(Destination.direct(recipient), "1.5", ""));
		LethenonWalletPanel panel = overview();
		nothingWaits();
		panel.onReload();
		assertTrue(Windows.shows(panel, "txtVanished"));

		waits(transfer);
		panel.onReload();

		assertNothingIsNamed(panel);
	}

	@Test
	@DisplayName("\"Understood\" takes the notice away, and the next reading does not bring it back")
	void understood_takesTheNoticeAway() throws Exception
	{
		waits(transfer(Destination.direct(recipient), "1.5", ""));
		LethenonWalletPanel panel = overview();
		nothingWaits();
		panel.onReload();

		Windows.component(panel, "btnVanishedUnderstood", JButton.class).doClick();

		assertNothingIsNamed(panel);
		panel.onReload();
		assertNothingIsNamed(panel);
	}

	@Test
	@DisplayName("the window remembers nothing itself once the vault closes, not from a reading that ends after it either")
	void theWindowRemembersNothing_onceTheVaultCloses() throws Exception
	{
		entries.readOnly = true;
		waits(transfer(Destination.direct(recipient), "1.5", ""));
		Queue<Runnable> toBeShown = new ArrayDeque<>();
		LethenonWalletPanel panel = new LethenonWalletPanel(vault, Locale.ENGLISH, Runnable::run,
			toBeShown::add);
		runAll(toBeShown);
		assertTrue(Windows.shows(panel, "txtWaiting"), "the first reading is shown");
		panel.onReload();
		assertFalse(toBeShown.isEmpty(), "the second reading was shown before the vault closed");

		panel.onVaultClosing();
		runAll(toBeShown);
		nothingWaits();
		panel.onReload();
		runAll(toBeShown);

		assertNothingIsNamed(panel);
	}

	private static void runAll(final Queue<Runnable> waiting)
	{
		while (!waiting.isEmpty())
		{
			waiting.remove().run();
		}
	}

	@Test
	@DisplayName("the notice belongs to the wallet that sent the transfer")
	void theNotice_belongsToItsWallet() throws Exception
	{
		UUID otherId = restored(Wallet.create());
		waits(transfer(Destination.direct(recipient), "1.5", ""));
		LethenonWalletPanel panel = overview();
		panel.choose(listed(panel, walletId));
		assertTrue(Windows.shows(panel, "txtWaiting"));

		nothingWaits();
		panel.choose(listed(panel, otherId));
		assertNothingIsNamed(panel);

		panel.choose(listed(panel, walletId));
		assertTrue(Windows.shows(panel, "txtVanished"));
	}

	private static VaultWallet listed(final LethenonWalletPanel panel, final UUID id)
	{
		return panel.getModelObject().getWallets().stream().filter(listed -> listed.id().equals(id))
			.findFirst().orElseThrow();
	}

	@Test
	@DisplayName("the overview reads again when its window comes back to the front: after Send it says what waits, after a block nothing")
	void theOverview_readsAgainInFront() throws Exception
	{
		LethenonWalletPanel panel = overview();
		JInternalFrame window = new JInternalFrame("Wallet");
		window.add(panel);
		panel.addNotify();
		assertFalse(Windows.shows(panel, "txtWaiting"));

		SignedTransaction sent = waits(transfer(Destination.direct(recipient), "1.5", ""));
		anotherWindowWasInFront(window);
		assertTrue(Windows.shows(panel, "txtWaiting"), "sent in another window");

		mined(sent);
		anotherWindowWasInFront(window);
		assertFalse(Windows.shows(panel, "txtWaiting"), "mined in another window");
		assertEquals("1.40 LETH", textOf(panel, "lblBalance"));
		assertNothingIsNamed(panel);
	}

	/** Tells the window's listeners what they hear when another window was in front meanwhile */
	private static void anotherWindowWasInFront(final JInternalFrame window)
	{
		Stream.of(window.getInternalFrameListeners()).forEach(listener -> {
			listener.internalFrameDeactivated(
				new InternalFrameEvent(window, InternalFrameEvent.INTERNAL_FRAME_DEACTIVATED));
			listener.internalFrameActivated(
				new InternalFrameEvent(window, InternalFrameEvent.INTERNAL_FRAME_ACTIVATED));
		});
	}

	@Test
	@DisplayName("a check of incoming payments is as of its block: a new block takes it out of the overview")
	void aNewBlock_takesTheCheckAway() throws Exception
	{
		LethenonWalletPanel panel = overview();
		JInternalFrame window = new JInternalFrame("Wallet");
		window.add(panel);
		panel.addNotify();
		char[] typed = ThrowawayPasswords.next();
		UUID checked = vault.restore(wallet.phrase().toCharArray(), typed.clone(),
			WalletNetwork.TESTNET);
		panel.onReload();
		panel.choose(listed(panel, checked));
		panel.onCheckIncoming();
		panel.getModelObject().setPassword(typed);
		panel.onCheckIncomingConfirmed();
		assertTrue(textOf(panel, "txtBalanceExact").contains("besides, 5.00 LETH"));

		anotherWindowWasInFront(window);
		assertTrue(textOf(panel, "txtBalanceExact").contains("besides, 5.00 LETH"),
			"the chain is the one that was checked");

		mined(transfer(Destination.direct(recipient), "1.5", ""));
		anotherWindowWasInFront(window);
		assertEquals("exactly 1.40000000 LETH, without unchecked incoming payments",
			textOf(panel, "txtBalanceExact"));
	}
}
