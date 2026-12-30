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

import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.component;
import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.textOf;
import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.textsOf;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.plaf.basic.BasicHTML;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.CanonicalEncoding;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.Destination;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Transfers;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.lethenon.WalletFile;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * "Show the History" (lethenon#266): one sentence, one line per movement, the chosen line's other
 * side and note in fields of their own, and nothing of it left after a failure
 */
class LethenonHistoryPanelBindingTest
{

	private final char[] password = ThrowawayPasswords.next();

	@TempDir
	Path configuration;

	@TempDir
	Path directory;

	private KeyPair payer;

	private Wallet wallet;

	private List<BlockBody> chain;

	private Path chainFile;

	private Path walletFile;

	private LethenonVault vault;

	private TypedPassword typed;

	@BeforeEach
	void aChainWithAHistoryAndItsWallet() throws Exception
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configuration.toString());
		payer = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		wallet = Wallet.create();
		chain = LethenonFixtures.aChainWithAHistory(payer, wallet);
		chainFile = LethenonFixtures.written(directory.resolve("chain.lethenon"), chain);
		walletFile = directory.resolve("wallet.lethenon-wallet");
		WalletFile.write(walletFile, wallet, password.clone());
		vault = new LethenonVault();
		vault.connect(new InMemoryVaultAccess());
	}

	@AfterEach
	void releaseTheConfiguration()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	private LethenonHistoryPanel panel(final Locale locale)
	{
		LethenonHistoryPanel panel = new LethenonHistoryPanel(ChainConversionConsent.ASK, vault,
			locale);
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.getModelObject().setWalletFile(walletFile.toString());
		types(panel, password);
		return panel;
	}

	private void types(final LethenonHistoryPanel panel, final char[] answer)
	{
		typed = TypedPassword.typing(answer);
		panel.askThePasswordWith(typed);
	}

	private static List<String> column(final LethenonHistoryPanel panel, final int column)
	{
		JTable table = component(panel, "tblHistory", JTable.class);
		return IntStream.range(0, table.getRowCount())
			.mapToObj(row -> String.valueOf(table.getValueAt(row, column))).toList();
	}

	private String payersAccount()
	{
		return AddressText.ofAccount(TransactionSigner.asBytes(payer.getPublic()),
			Chain.TEST_IDENTIFIER);
	}

	@Test
	@DisplayName("the window answers in one sentence and lists every movement, the newest first")
	void showing_answersAndListsEveryMovement()
	{
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);

		panel.onShow();

		String answer = textOf(panel, "txtAnswer");
		assertTrue(answer.endsWith(" LETH came in and 1.80000000 LETH went out, in 6 movements."),
			answer);
		assertEquals(
			List.of("block mined", "swept onto your account", "sent to an address",
				"sent to an account", "received at your address", "received on your account"),
			column(panel, HistoryTableModel.WHAT));
		assertEquals(List.of("3", "3", "3", "3", "2", "2"), column(panel, HistoryTableModel.BLOCK));
		assertEquals("the history was read from the replayed chain", textOf(panel, "lblResult"));
		assertTrue(Windows.showsItsAnswer(panel));
	}

	@Test
	@DisplayName("a transfer that waits stands above the blocks and is not counted as gone")
	void aWaitingTransfer_standsAboveTheBlocks() throws Exception
	{
		new ChainFile(chainFile)
			.writePending(List.of(Transfers.prepare(wallet, SignatureSuite.ED25519, chain,
				List.of(), Destination.direct(TransactionSigner.asBytes(payer.getPublic())),
				Amount.ofLeth(1L), Amount.ZERO, "not yet")));
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);

		panel.onShow();

		assertTrue(
			textOf(panel, "txtAnswer").endsWith(
				"1.80000000 LETH went out, in 6 movements. 1 transfer waits for a block."),
			textOf(panel, "txtAnswer"));
		assertEquals("waits for a block", column(panel, HistoryTableModel.WHEN).getFirst());
		assertEquals("not yet", column(panel, HistoryTableModel.NOTE).getFirst());
	}

	@Test
	@DisplayName("the first line is chosen, and the fields follow the line chosen in the table")
	void theFields_followTheChosenLine()
	{
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);

		panel.onShow();

		assertEquals("the mining pool", textOf(panel, "txtOtherSide"));
		assertEquals("", textOf(panel, "txtNote"));
		assertEquals("block 3, the last one of your chain", textOf(panel, "txtDepth"));
		assertFalse(component(panel, "btnCopyOtherSide", AbstractButton.class).isEnabled(),
			"there is no account to copy");

		component(panel, "tblHistory", JTable.class).setRowSelectionInterval(3, 3);

		assertEquals(LongValues.shortened(payersAccount(), Locale.ENGLISH),
			textOf(panel, "txtOtherSide"));
		assertEquals("the rent", textOf(panel, "txtNote"));
		assertTrue(component(panel, "btnCopyOtherSide", AbstractButton.class).isEnabled());

		component(panel, "tblHistory", JTable.class).setRowSelectionInterval(2, 2);

		assertEquals("a private address", textOf(panel, "txtOtherSide"));
		assertEquals("a present", textOf(panel, "txtNote"));
		assertFalse(component(panel, "btnCopyOtherSide", AbstractButton.class).isEnabled());

		component(panel, "tblHistory", JTable.class).setRowSelectionInterval(5, 5);

		assertEquals("block 2, 1 block lies on top of it", textOf(panel, "txtDepth"));
	}

	@Test
	@DisplayName("read a second time, the first line is chosen again and the fields say what it is")
	void readASecondTime_theFieldsFollowTheFirstLineAgain()
	{
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);
		panel.onShow();
		types(panel, password);

		panel.onShow();

		assertEquals(0, component(panel, "tblHistory", JTable.class).getSelectedRow());
		assertEquals("the mining pool", textOf(panel, "txtOtherSide"));
		assertEquals("block 3, the last one of your chain", textOf(panel, "txtDepth"));
	}

	@Test
	@DisplayName("Copy copies the whole account of the chosen line")
	void copy_copiesTheWholeAccount() throws Exception
	{
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);
		panel.onShow();
		component(panel, "tblHistory", JTable.class).setRowSelectionInterval(5, 5);

		component(panel, "btnCopyOtherSide", AbstractButton.class).doClick();

		assertEquals(payersAccount(),
			Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor));
	}

	@Test
	@DisplayName("a note written as HTML is shown as it was written")
	void aNoteWrittenAsHtml_isShownAsWritten() throws Exception
	{
		String note = "<html><b>paid</b>";
		new ChainFile(chainFile)
			.writePending(List.of(Transfers.prepare(wallet, SignatureSuite.ED25519, chain,
				List.of(), Destination.direct(TransactionSigner.asBytes(payer.getPublic())),
				Amount.ofLeth(1L), Amount.ZERO, note)));
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);

		panel.onShow();

		JTable table = component(panel, "tblHistory", JTable.class);
		Component cell = table.prepareRenderer(table.getCellRenderer(0, HistoryTableModel.NOTE), 0,
			HistoryTableModel.NOTE);
		assertEquals(note, ((JLabel)cell).getText());
		assertEquals(null, ((JLabel)cell).getClientProperty(BasicHTML.propertyKey),
			"the note is not rendered as HTML");
		assertEquals(note, textOf(panel, "txtNote"));
	}

	@Test
	@DisplayName("in German the sentence, the lines and the fields are German")
	void inGerman_everythingIsGerman()
	{
		LethenonHistoryPanel panel = panel(Locale.GERMAN);

		panel.onShow();

		assertTrue(
			textOf(panel, "txtAnswer")
				.endsWith(" LETH kamen herein und 1,80000000 LETH gingen hinaus, in 6 Bewegungen."),
			textOf(panel, "txtAnswer"));
		assertEquals("Block geschürft", column(panel, HistoryTableModel.WHAT).getFirst());
		assertEquals("der Topf für das Schürfen", textOf(panel, "txtOtherSide"));
		assertEquals("der Verlauf wurde aus der geprüften Kette gelesen",
			textOf(panel, "lblResult"));
	}

	@Test
	@DisplayName("with a wallet in the vault its history is read, not the wallet file's")
	void withAWalletInTheVault_itsHistoryIsRead() throws Exception
	{
		vault.restore(wallet.phrase().toCharArray(), password.clone(), WalletNetwork.TESTNET);
		vault.choose(vault.wallets().getFirst());
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);
		panel.getModelObject().setWalletFile(directory.resolve("no-wallet-here").toString());

		panel.onShow();

		assertEquals(6, component(panel, "tblHistory", JTable.class).getRowCount(),
			panel.getModelObject().getResultText());
		assertEquals(List.of("to read its history"), typed.purposes());
	}

	@Test
	@DisplayName("a wrong password leaves no line of the answer before")
	void aWrongPassword_leavesNothingOfTheAnswerBefore()
	{
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);
		panel.onShow();
		types(panel, ThrowawayPasswords.next());

		panel.onShow();

		assertEquals("The wallet password is not right.", textOf(panel, "txtFailureCause"));
		assertEquals(0, component(panel, "tblHistory", JTable.class).getRowCount());
		assertEquals("", textOf(panel, "txtOtherSide"));
		assertEquals("", textOf(panel, "txtNote"));
		assertEquals("", textOf(panel, "txtDepth"));
		assertFalse(component(panel, "btnCopyOtherSide", AbstractButton.class).isEnabled());
		assertTrue(panel.getModelObject().getChosen().isEmpty());
	}

	@Test
	@DisplayName("the password is asked once, overwritten afterwards and in no text of the window")
	void thePassword_isOverwritten()
	{
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);

		panel.onShow();

		assertTrue(typed.everyAnswerOverwritten());
		assertEquals(1, typed.purposes().size());
		assertFalse(
			textsOf(panel).stream().anyMatch(text -> text.contains(String.valueOf(password))));
	}

	@Test
	@DisplayName("a chain file of the old format is converted only once the person agreed")
	void aChainFileOfTheOldFormat_isConvertedOnlyWithConsent() throws Exception
	{
		Path oldFormat = directory.resolve("old.lethenon");
		byte[] content = CanonicalEncoding.encodeChain(chain);
		Files.write(oldFormat, content);
		LethenonHistoryPanel refused = new LethenonHistoryPanel((parent, file) -> false, vault,
			Locale.ENGLISH);
		refused.getModelObject().setChainFile(oldFormat.toString());
		refused.getModelObject().setWalletFile(walletFile.toString());
		types(refused, password);

		refused.onShow();

		assertEquals(List.of(), typed.purposes(), "no password is asked for a chain not read");
		assertArrayEquals(content, Files.readAllBytes(oldFormat));

		LethenonHistoryPanel agreed = new LethenonHistoryPanel((parent, file) -> true, vault,
			Locale.ENGLISH);
		agreed.getModelObject().setChainFile(oldFormat.toString());
		agreed.getModelObject().setWalletFile(walletFile.toString());
		types(agreed, password);

		agreed.onShow();

		assertEquals(6, component(agreed, "tblHistory", JTable.class).getRowCount(),
			agreed.getModelObject().getResultText());
	}

	@Test
	@DisplayName("what was checked is behind \"Show details\", closed at first")
	void whatWasChecked_isBehindDetails()
	{
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);
		panel.onShow();

		assertFalse(Windows.shows(panel, "txtChainChecked"));

		component(panel, "btnDetails", AbstractButton.class).doClick();

		assertTrue(Windows.shows(panel, "txtChainChecked"));
		assertEquals("4 blocks, 5 transfers, 5 signatures", textOf(panel, "txtChainChecked"));
	}

	@Test
	@DisplayName("every field, button and choice of the window has a tooltip in plain words")
	void everyFieldAndButton_hasATooltip()
	{
		LethenonHistoryPanel panel = panel(Locale.ENGLISH);
		panel.onShow();

		assertEquals(List.of(), Windows.withoutATooltip(panel),
			"fields and buttons without a tooltip");
	}
}
