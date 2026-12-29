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
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;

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
import io.github.astrapi69.lethenon.ChainState;
import io.github.astrapi69.lethenon.Genesis;
import io.github.astrapi69.lethenon.Replay;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.lethenon.WalletFile;
import io.github.astrapi69.mystic.crypt.settings.PluginSettings;

/**
 * The mining window keeps its state in its model, mines through {@link MiningSupport}, and uses the
 * wallet's password once: it is dropped after the block was mined or refused, and it reaches no
 * text the window shows.
 */
class LethenonMinePanelBindingTest
{

	private static final String PASSWORD = String.valueOf(ThrowawayPasswords.next());

	@TempDir
	File configurationDirectory;

	@TempDir
	File directory;

	private Path chainFile;

	private Path walletFile;

	private Wallet wallet;

	@BeforeEach
	void writeAChainAndAWallet() throws Exception
	{
		System.setProperty(PluginSettings.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		wallet = Wallet.create();
		walletFile = new File(directory, "wallet.lethenon-wallet").toPath();
		WalletFile.write(walletFile, wallet, PASSWORD.toCharArray());
		KeyPair payer = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		chainFile = new File(directory, "chain.lethenon").toPath();
		LethenonFixtures.written(chainFile, LethenonFixtures.aChainPayingTheWallet(payer, wallet));
	}

	@AfterEach
	void releaseTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettings.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	@Test
	@DisplayName("the mining window starts with the configured chain file and lethenon's default pun")
	void thePanel_startsWithTheConfiguredChainFile() throws Exception
	{
		PluginSettings.save(configurationDirectory, LethenonSettingsContribution.PLUGIN_ID,
			new LethenonSettingsContribution().getDefaults(),
			Map.of(LethenonSettingsContribution.KEY_CHAIN_FILE, "/tmp/configured.lethenon"));

		LethenonMinePanel panel = new LethenonMinePanel();

		assertEquals("/tmp/configured.lethenon", panel.getModelObject().getChainFile());
		assertEquals("watching is not protecting", panel.getModelObject().getPun());
	}

	@Test
	@DisplayName("mining answers first, in words, with the block and what it paid, then one field per value (#604)")
	void mining_answersInFields() throws Exception
	{
		LethenonMinePanel panel = filledPanel(PASSWORD);
		panel.getModelObject().setPun("a pun against the cameras");
		Amount before = stateOf(chainFile).balanceOf(wallet.spendKey(SignatureSuite.ED25519));

		panel.onMine();

		List<BlockBody> chain = new ChainFile(chainFile).require();
		assertEquals(4, chain.size());
		Amount paid = stateOf(chainFile).balanceOf(wallet.spendKey(SignatureSuite.ED25519))
			.minus(before);
		String paidText = LethAmounts.format(paid, Locale.ENGLISH);
		assertEquals("Block 3 is yours: it paid you " + paidText + ".", textOf(panel, "txtAnswer"));
		assertEquals("3", textOf(panel, "txtBlock"));
		assertEquals(paidText, textOf(panel, "txtPaid"));
		assertEquals("none", textOf(panel, "txtCarried"));
		assertEquals(chain.getLast().pun(), textOf(panel, "txtMinedPun"));
		assertEquals(Chain.TEST_IDENTIFIER, textOf(panel, "txtChain"));
		assertEquals(
			AddressText.ofAccount(wallet.spendKey(SignatureSuite.ED25519), Chain.TEST_IDENTIFIER),
			textOf(panel, "txtPaidTo"));
		assertEquals("4 blocks, 2 transfers, 2 signatures", textOf(panel, "txtChainChecked"));
		assertEquals(LethAmounts.format(stateOf(chainFile).supply(), Locale.ENGLISH),
			textOf(panel, "txtSupply"));
		assertEquals("the block was mined and written to the chain file",
			panel.getModelObject().getResultText());
		assertTrue(Windows.showsItsAnswer(panel),
			"the answer stays hidden behind the sentence in its place (#820)");
	}

	@Test
	@DisplayName("what only a specialist reads - the chain, the account paid, what was checked - is behind \"Show details\", closed at first (#604)")
	void theDetails_areClosedAtFirst_andOpenOnAClick() throws Exception
	{
		LethenonMinePanel panel = filledPanel(PASSWORD);
		panel.onMine();
		JPanel details = component(panel, "pnlDetails", JPanel.class);
		JButton toggle = component(panel, "btnDetails", JButton.class);

		assertFalse(details.isVisible(), "the details are closed at first");
		assertEquals("Show details", toggle.getText());

		panel.onDetails();

		assertTrue(details.isVisible());
		assertEquals("Hide details", toggle.getText());
		assertTrue(panel.getModelObject().isDetailsShown());
	}

	@Test
	@DisplayName("a block that carries transfers says how many (#604)")
	void mining_aBlockWithATransfer_saysSo() throws Exception
	{
		TransferSupport.send(new TransferOrder(chainFile, walletFile, SignatureSuite.ED25519,
			RecipientKind.ACCOUNT_KEY,
			TransactionSigner
				.asBytes(TransactionSigner.newKeyPair(SignatureSuite.ED25519).getPublic())
				.toString(),
			"1", "0", "carried"), PASSWORD.toCharArray());
		LethenonMinePanel panel = filledPanel(PASSWORD);

		panel.onMine();

		assertEquals("1 transfer", textOf(panel, "txtCarried"));
	}

	@Test
	@DisplayName("every field, button and choice of the window has a tooltip in plain words (#604)")
	void everyFieldAndButton_hasATooltip() throws Exception
	{
		LethenonMinePanel panel = filledPanel(PASSWORD);
		panel.onMine();

		assertEquals(List.of(), Windows.withoutATooltip(panel),
			"fields, buttons and choices without a tooltip");
	}

	@Test
	@DisplayName("the password typed at the click is overwritten once the block was mined, and was in no text")
	void mining_overwritesThePassword() throws Exception
	{
		LethenonMinePanel panel = filledPanel(PASSWORD);

		panel.onMine();

		assertTrue(typed.everyAnswerOverwritten(),
			"the password typed at the click is overwritten");
		assertFalse(textsOf(panel).stream().anyMatch(text -> text.contains(PASSWORD)));
		assertFalse(panel.getModelObject().getResultText().contains(PASSWORD));
	}

	@Test
	@DisplayName("a wrong password after a mined block empties every field, says what to do, writes no block and does not repeat the password")
	void mining_withAWrongPassword_saysWhatToDo() throws Exception
	{
		LethenonMinePanel panel = filledPanel(PASSWORD);
		panel.onMine();
		byte[] chainBefore = Files.readAllBytes(chainFile);
		typesAtTheClick(panel, "not the password at all");

		panel.onMine();

		for (String field : List.of("txtAnswer", "txtBlock", "txtPaid", "txtCarried", "txtMinedPun",
			"txtChain", "txtPaidTo", "txtChainChecked", "txtSupply"))
		{
			assertEquals("", textOf(panel, field), field + " keeps nothing of the block before");
		}
		String result = panel.getModelObject().getResultText();
		assertTrue(result.startsWith("no block was mined"), result);
		assertTrue(
			result.contains("this password does not open wallet.lethenon-wallet; type it again"),
			result);
		assertFalse(result.contains("not the password at all"), result);
		assertArrayEquals(chainBefore, Files.readAllBytes(chainFile));
		assertTrue(typed.everyAnswerOverwritten(),
			"the password typed at the click is overwritten");
	}

	@Test
	@DisplayName("a new chain is a test chain unless the main chain is chosen")
	void thePanel_startsATestChainByDefault()
	{
		assertEquals(ChainKind.TEST_NETWORK,
			new LethenonMinePanel().getModelObject().getChainKind());
	}

	@Test
	@DisplayName("mining where there is no chain file starts a test chain, and the answer says the next block is the first that pays")
	void mining_withoutAChainFile_startsATestChain() throws Exception
	{
		Files.delete(chainFile);
		LethenonMinePanel panel = filledPanel(PASSWORD);

		panel.onMine();

		List<BlockBody> chain = new ChainFile(chainFile).require();
		assertEquals(Chain.TEST_IDENTIFIER, chain.getFirst().chainIdentifier());
		assertEquals(
			"You started a new chain. Its first block belongs to nobody, so the next block "
				+ "you mine is the first that pays you.",
			textOf(panel, "txtAnswer"));
		assertEquals("0", textOf(panel, "txtBlock"));
		assertEquals("nothing - the first block of a chain pays nobody", textOf(panel, "txtPaid"));
		assertEquals(Chain.TEST_IDENTIFIER, textOf(panel, "txtChain"));
		assertEquals(AddressText.ofAccount(Genesis.NOBODY, Chain.TEST_IDENTIFIER),
			textOf(panel, "txtPaidTo"));
		assertFalse(component(panel, "cbxChainKind", JComboBox.class).isEnabled(),
			"once the genesis block is written, it decides");
	}

	@Test
	@DisplayName("choosing the main chain where there is no chain file is refused with the library's reason, and no file is written (#535)")
	void mining_withoutAChainFile_refusesTheMainChain() throws Exception
	{
		Files.delete(chainFile);
		LethenonMinePanel panel = filledPanel(PASSWORD);
		panel.getModelObject().setChainKind(ChainKind.MAIN_CHAIN);

		panel.onMine();

		assertFalse(Files.exists(chainFile), "no main chain file is written");
		String result = panel.getModelObject().getResultText();
		assertTrue(result.startsWith("no block was mined"), result);
		assertTrue(result.contains(Genesis.NO_MAIN_CHAIN_WITHOUT_ITS_ANCHOR), result);
		assertEquals("", textOf(panel, "txtAnswer"));
	}

	@Test
	@DisplayName("while the library has no anchor for it, the main chain is offered as starting with lethenon 1.0.0 (#535)")
	void theMainChain_isOfferedAsStartingWithOnePointZero() throws Exception
	{
		LethenonMinePanel panel = new LethenonMinePanel();
		JComboBox<?> kinds = component(panel, "cbxChainKind", JComboBox.class);
		@SuppressWarnings("unchecked")
		javax.swing.ListCellRenderer<Object> renderer = (javax.swing.ListCellRenderer<Object>)kinds
			.getRenderer();

		String main = ((javax.swing.JLabel)renderer.getListCellRendererComponent(
			new javax.swing.JList<>(), ChainKind.MAIN_CHAIN, 1, false, false)).getText();
		String test = ((javax.swing.JLabel)renderer.getListCellRendererComponent(
			new javax.swing.JList<>(), ChainKind.TEST_NETWORK, 0, false, false)).getText();

		assertFalse(ChainKind.MAIN_CHAIN.canStart(),
			"lethenon 0.4.0 has no anchor for the main chain");
		assertTrue(main.contains("1.0.0"), main);
		assertTrue(ChainKind.TEST_NETWORK.canStart());
		assertFalse(test.contains("1.0.0"), test);
	}

	@Test
	@DisplayName("the kind of chain can be chosen only while the chain file does not exist")
	void theChoice_isOpenOnlyWithoutAChainFile() throws Exception
	{
		LethenonMinePanel panel = new LethenonMinePanel();
		JComboBox<?> kinds = component(panel, "cbxChainKind", JComboBox.class);
		JTextField chainFileField = component(panel, "txtChainFile", JTextField.class);

		chainFileField.setText(chainFile.toString());
		assertFalse(kinds.isEnabled(), "an existing chain's genesis block decides");

		chainFileField.setText(directory.toPath().resolve("new.lethenon").toString());
		assertTrue(kinds.isEnabled(), "a chain file that does not exist yet is a new chain");
	}

	@Test
	@DisplayName("the view \"Before you start\" stands before the choice of chain, and shows while that choice is open")
	void theStartView_standsBeforeTheChoice_whileItIsOpen() throws Exception
	{
		LethenonMinePanel panel = new LethenonMinePanel();
		LethenonBeforeYouStartPanel view = component(panel, "pnlBeforeYouStart",
			LethenonBeforeYouStartPanel.class);
		JComboBox<?> kinds = component(panel, "cbxChainKind", JComboBox.class);
		JTextField chainFileField = component(panel, "txtChainFile", JTextField.class);
		List<Component> order = List.of(panel.getComponents());

		assertTrue(order.contains(view), "the mining window carries the view itself");
		assertTrue(order.indexOf(view) < order.indexOf(kinds), "the view comes before the choice");

		chainFileField.setText(directory.toPath().resolve("new.lethenon").toString());
		assertTrue(view.isVisible(), "a genesis block is about to be mined: the view is shown");

		chainFileField.setText(chainFile.toString());
		assertFalse(view.isVisible(),
			"an existing chain's genesis block decides: no choice, no view");
	}

	@Test
	@DisplayName("declining to convert a chain file of 0.5.0 mines nothing, leaves the file as it was and asks for no password (#581)")
	void mining_onAnOldChainFile_thePersonDeclines_minesNothing() throws Exception
	{
		Path old = new File(directory, "old.lethenon").toPath();
		byte[] before = CanonicalEncoding.encodeChain(new ChainFile(chainFile).read());
		Files.write(old, before);
		LethenonMinePanel panel = new LethenonMinePanel((parent, file) -> false);
		panel.getModelObject().setChainFile(old.toString());
		panel.getModelObject().setWalletFile(walletFile.toString());
		TypedPassword question = TypedPassword.typing(PASSWORD.toCharArray());
		panel.askThePasswordWith(question);

		panel.onMine();

		assertEquals("no block was mined: " + ChainConversion.notConverted(),
			panel.getModelObject().getResultText());
		assertArrayEquals(before, Files.readAllBytes(old), "the file stays as it was");
		assertFalse(Files.exists(ChainFiles.legacyOf(old)), "nothing was converted");
		assertEquals(List.of(), question.purposes(), "a chain file left as it was needs no wallet");
	}

	private static ChainState stateOf(final Path file) throws Exception
	{
		return Replay.verify(new ChainFile(file).require()).finalState();
	}

	/** The answer to the password question at the window's next click (A2.2 of #804) */
	private TypedPassword typed;

	private void typesAtTheClick(final LethenonMinePanel panel, final String walletPassword)
	{
		typed = TypedPassword.typing(walletPassword.toCharArray());
		panel.askThePasswordWith(typed);
	}

	private LethenonMinePanel filledPanel(final String password)
	{
		LethenonMinePanel panel = new LethenonMinePanel();
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.getModelObject().setWalletFile(walletFile.toString());
		typesAtTheClick(panel, password);
		return panel;
	}
}
