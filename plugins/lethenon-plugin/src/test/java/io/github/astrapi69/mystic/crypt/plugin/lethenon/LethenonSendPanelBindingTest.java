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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.SignedTransaction;
import io.github.astrapi69.lethenon.TransactionSigner;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.lethenon.WalletFile;
import io.github.astrapi69.lethenon.transport.Node;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * The send window keeps its state in its model, sends through {@link TransferSupport}, and uses the
 * wallet's password once: it is dropped after the transfer was signed or refused, and it reaches no
 * text the window shows.
 */
class LethenonSendPanelBindingTest
{

	private final String password = String.valueOf(ThrowawayPasswords.next());

	@TempDir
	File configurationDirectory;

	@TempDir
	File directory;

	private Path chainFile;

	private Path walletFile;

	private Bytes recipient;

	private Wallet wallet;

	@BeforeEach
	void writeAChainAndAWallet() throws Exception
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		wallet = Wallet.create();
		walletFile = new File(directory, "wallet.lethenon-wallet").toPath();
		WalletFile.write(walletFile, wallet, password.toCharArray());
		KeyPair payer = TransactionSigner.newKeyPair(SignatureSuite.ED25519);
		chainFile = new File(directory, "chain.lethenon").toPath();
		LethenonFixtures.written(chainFile, LethenonFixtures.aChainPayingTheWallet(payer, wallet));
		recipient = TransactionSigner
			.asBytes(TransactionSigner.newKeyPair(SignatureSuite.ED25519).getPublic());
	}

	@AfterEach
	void releaseTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	@Test
	@DisplayName("the line under the recipient says what a one-time destination hides and what stays on the chain")
	void theRecognisedKind_saysWhatStaysOnTheChain()
	{
		LethenonSendPanel panel = new LethenonSendPanel();

		String tooltip = namedIn(panel, "lblRecipientKind").getToolTipText();

		assertTrue(tooltip.contains("the sender and the amount are on the chain"),
			"no text of the plugin may let a payment to a published address look hidden as a "
				+ "whole (lethenon#167, #550): " + tooltip);
		assertFalse(tooltip.contains("nobody but its holder"),
			"the sender derived the one-time destination and knows it: " + tooltip);
	}

	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("whatIsTyped")
	@DisplayName("the line under the recipient says what was recognised in the text, and nobody chooses it (A3 of #804)")
	void theLineUnderTheRecipient_saysWhatWasRecognised(final String typedIn, final String english,
		final String german)
	{
		for (Locale language : List.of(Locale.ENGLISH, Locale.GERMAN))
		{
			LethenonSendPanel panel = new LethenonSendPanel(ChainConversionConsent.ASK,
				LethenonVault.current(), SendConfirmation.ASK, language);

			((JTextComponent)namedIn(panel, "txtRecipient")).setText(typedIn);

			assertEquals(language == Locale.GERMAN ? german : english,
				((JLabel)namedIn(panel, "lblRecipientKind")).getText());
			assertNull(searchIn(panel, "cbxRecipientKind"), "the text answers the question");
		}
	}

	static Stream<Arguments> whatIsTyped()
	{
		Wallet payee = Wallet.create();
		Bytes account = payee.spendKey(SignatureSuite.ED25519);
		String anAccount = "an account (seen on the chain)";
		String einKonto = "ein Konto (in der Kette sichtbar)";
		String anAddress = "an address (paid privately)";
		String eineAdresse = "eine Adresse (privat bezahlt)";
		String unread = "neither an account nor an address so far: compare it with what the "
			+ "recipient gave you";
		String ungelesen = "noch kein Konto und keine Adresse: vergleiche mit dem, was du "
			+ "vom Empfänger hast";
		String address = AddressText.of(payee.address(), Chain.TEST_IDENTIFIER);
		return Stream.of(argumentSet("nothing", "", " ", " "),
			argumentSet("spaces only", "   ", " ", " "),
			argumentSet("an account in the older form", account.toString(), anAccount, einKonto),
			argumentSet("a quantum-safe account in the older form",
				payee.spendKey(SignatureSuite.ML_DSA_65).toString(), anAccount, einKonto),
			argumentSet("an address in the older form", payee.address().toText(), anAddress,
				eineAdresse),
			argumentSet("an account of the test network",
				AddressText.ofAccount(account, Chain.TEST_IDENTIFIER), anAccount, einKonto),
			argumentSet("an address of the test network", address, anAddress, eineAdresse),
			argumentSet("an account of the main network",
				AddressText.ofAccount(account, Chain.IDENTIFIER), anAccount, einKonto),
			argumentSet("an address of the main network",
				AddressText.of(payee.address(), Chain.IDENTIFIER), anAddress, eineAdresse),
			argumentSet("an address with spaces around it", "  " + address + " ", anAddress,
				eineAdresse),
			argumentSet("an address cut short by one character",
				address.substring(0, address.length() - 1), unread, ungelesen),
			argumentSet("an address without its checksum",
				address.substring(0, address.lastIndexOf(':')), unread, ungelesen),
			argumentSet("a word", "somebody", unread, ungelesen),
			argumentSet("a character no address holds", "tleth1:\u00e4", unread, ungelesen));
	}

	@Test
	@DisplayName("the line follows the text: emptied, it says nothing any more")
	void theLineUnderTheRecipient_followsTheText()
	{
		LethenonSendPanel panel = new LethenonSendPanel(ChainConversionConsent.ASK,
			LethenonVault.current(), SendConfirmation.ASK, Locale.ENGLISH);
		JTextComponent field = (JTextComponent)namedIn(panel, "txtRecipient");
		JLabel line = (JLabel)namedIn(panel, "lblRecipientKind");

		field.setText(recipient.toString());
		assertEquals("an account (seen on the chain)", line.getText());
		field.setText(wallet.address().toText());
		assertEquals("an address (paid privately)", line.getText());
		field.setText("");

		assertEquals(" ", line.getText(), "the row keeps its height");
	}

	private static JComponent namedIn(Container container, String name)
	{
		JComponent found = searchIn(container, name);
		if (found == null)
		{
			throw new IllegalStateException("no component named " + name);
		}
		return found;
	}

	private static JComponent searchIn(Container container, String name)
	{
		for (Component component : container.getComponents())
		{
			if (name.equals(component.getName()) && component instanceof JComponent named)
			{
				return named;
			}
			if (component instanceof Container child)
			{
				JComponent found = searchIn(child, name);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	@Test
	@DisplayName("the send window starts with the configured chain file, the Ed25519 account and no fee")
	void thePanel_startsWithTheConfiguredChainFile() throws Exception
	{
		PluginSettingsStore.save(configurationDirectory, LethenonSettingsContribution.PLUGIN_ID,
			new LethenonSettingsContribution().getDefaults(),
			Map.of(LethenonSettingsContribution.KEY_CHAIN_FILE, "/tmp/configured.lethenon"));

		LethenonSendPanel panel = new LethenonSendPanel();

		assertEquals("/tmp/configured.lethenon", panel.getModelObject().getChainFile());
		assertEquals(SignatureSuite.ED25519, panel.getModelObject().getSuite());
		assertEquals("0", panel.getModelObject().getFee());
	}

	@Test
	@DisplayName("sending leaves the signed transfer with its memo waiting next to the chain file")
	void sending_writesTheTransferToThePendingFile() throws Exception
	{
		LethenonSendPanel panel = filledPanel(password, "1.25");

		panel.onSend();

		List<SignedTransaction> pending = new ChainFile(chainFile).readPending();
		assertEquals(1, pending.size());
		assertEquals("watching is not protecting", pending.getFirst().body().memo());
		assertEquals(
			"Sent: 1.25000000 LETH to the account you named. It waits next to the chain "
				+ "file until a miner that reads this file mines a block.",
			textOf(panel, "txtAnswer"));
		assertEquals("1.25000000 LETH", textOf(panel, "txtSentAmount"));
		assertEquals("0.00000000 LETH", textOf(panel, "txtSentFee"));
		assertEquals(AddressText.ofAccount(recipient, Chain.TEST_IDENTIFIER),
			textOf(panel, "txtSentTo"));
		assertEquals("next to the chain file, until a miner that reads this file mines a block",
			textOf(panel, "txtWhereItWaits"));
		assertEquals("0", textOf(panel, "txtNonce"));
		assertEquals("1 transfer", textOf(panel, "txtWaiting"));
		assertEquals("the transfer was signed and waits next to the chain file",
			panel.getModelObject().getResultText());
	}

	@Test
	@DisplayName("before sending, the window says that a node outside this program that serves the chain file removes the transfer (#814)")
	void beforeSending_theWindowWarnsOfANodeThatServesTheFile()
	{
		LethenonSendPanel panel = new LethenonSendPanel();

		assertTrue(Windows.shows(panel, "txtNodeNotice"), "the notice shows before the first send");
		assertEquals("A node outside this program that serves this chain file does not see a "
			+ "transfer written into the file, and removes it at its next block: name that node "
			+ "here.", textOf(panel, "txtNodeNotice"));
	}

	@Test
	@DisplayName("without a node named, a node started in this program for the chain file gets the transfer, and is not remembered as the node (#814)")
	void sending_withoutANode_handsTheTransferToTheNodeOfThisProgram() throws Exception
	{
		Path testChain = new File(directory, "served.lethenon").toPath();
		new ChainFile(testChain).write(LethenonFixtures.aChainOf(Chain.TEST_IDENTIFIER, 2,
			wallet.spendKey(SignatureSuite.ED25519)));
		try (RunningNode running = NodeSupport
			.startWith(new NodeOrder(testChain, "0", "", false, walletFile, ""), () -> {
				throw new AssertionError("a node that does not mine opens no wallet");
			}))
		{
			String address = "127.0.0.1:" + running.port();
			LethenonSendPanel panel = filledPanel(password, "2");
			panel.getModelObject().setChainFile(testChain.toString());
			panel.getModelObject().setNode("");

			panel.onSend();

			assertEquals(1, running.status().waiting(), panel.getModelObject().getResultText());
			assertEquals("Sent: 2.00000000 LETH to the account you named. The node at " + address
				+ " puts it into one of its next blocks.", textOf(panel, "txtAnswer"));
			assertEquals("the transfer was signed and handed to the node",
				panel.getModelObject().getResultText());
			assertEquals("", LethenonSettingsContribution.node(),
				"the node of this program is found at each send, not remembered");
		}
	}

	@Test
	@DisplayName("what only a specialist reads - the transfer's number and what else waits - is behind \"Show details\", closed at first (#604)")
	void theDetails_areClosedAtFirst_andOpenOnAClick() throws Exception
	{
		LethenonSendPanel panel = filledPanel(password, "1");
		panel.onSend();
		JPanel details = component(panel, "pnlDetails", JPanel.class);

		assertFalse(details.isVisible(), "the details are closed at first");

		panel.onDetails();

		assertTrue(details.isVisible());
		assertEquals("Hide details", component(panel, "btnDetails", JButton.class).getText());
	}

	@Test
	@DisplayName("every field, button and choice of the window has a tooltip in plain words (#604)")
	void everyFieldAndButton_hasATooltip() throws Exception
	{
		LethenonSendPanel panel = filledPanel(password, "1");
		panel.onSend();

		assertEquals(List.of(), Windows.withoutATooltip(panel),
			"fields, buttons and choices without a tooltip");
	}

	@Test
	@DisplayName("sending through a node reports the node, and the transfer waits in its pool")
	void sending_throughANode_reportsTheNodeAndItsPool() throws Exception
	{
		Path testChain = new File(directory, "test-chain.lethenon").toPath();
		new ChainFile(testChain).write(LethenonFixtures.aChainOf(Chain.TEST_IDENTIFIER, 2,
			wallet.spendKey(SignatureSuite.ED25519)));
		try (Node node = Node.serving(new ChainFile(testChain)))
		{
			String address = "127.0.0.1:" + node.listen(0);
			LethenonSendPanel panel = filledPanel(password, "2");
			panel.getModelObject().setChainFile(testChain.toString());
			panel.getModelObject().setNode(address);

			panel.onSend();

			assertEquals(1, node.pending().size(), panel.getModelObject().getResultText());
			assertEquals("Sent: 2.00000000 LETH to the account you named. The node at " + address
				+ " puts it into one of its next blocks.", textOf(panel, "txtAnswer"));
			assertEquals("in the pool of the node at " + address, textOf(panel, "txtWhereItWaits"));
			assertEquals("1 transfer", textOf(panel, "txtWaiting"));
			assertEquals("the transfer was signed and handed to the node",
				panel.getModelObject().getResultText());
		}
	}

	@Test
	@DisplayName("sending to a published address reports the address, never the one-time destination it derived")
	void sending_toAPublishedAddress_reportsTheAddressOnly() throws Exception
	{
		String address = Wallet.create().address().toText();
		LethenonSendPanel panel = filledPanel(password, "1");
		panel.getModelObject().setRecipient(address);

		panel.onSend();

		assertTrue(textOf(panel, "txtAnswer").contains("to the address you named"),
			textOf(panel, "txtAnswer"));
		assertEquals(LongValues.shortened(address, Locale.ENGLISH), textOf(panel, "txtSentTo"));
		assertEquals(address, panel.getModelObject().getSentTo(), "the model keeps it whole");
		Bytes oneTimeKey = new ChainFile(chainFile).readPending().getFirst().body().recipient()
			.key();
		assertFalse(textsOf(panel).stream().anyMatch(text -> text.contains(oneTimeKey.toString())),
			"the sender's own screen is a place where that link would be written down");
		assertFalse(panel.getModelObject().getResultText().contains(oneTimeKey.toString()));
	}

	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("recipientsOfBothForms")
	@DisplayName("a recipient without a checksum is paid on the test network, and the answer says that a typing mistake in it would not have been noticed (#924)")
	void sending_toARecipientWithoutAChecksum_saysSo(final String what, final String typedIn,
		final boolean saidSo) throws Exception
	{
		LethenonSendPanel panel = filledPanel(password, "1");
		panel.getModelObject().setRecipient(typedIn);

		panel.onSend();

		assertEquals(1, new ChainFile(chainFile).readPending().size(),
			panel.getModelObject().getResultText());
		String answer = textOf(panel, "txtAnswer");
		assertTrue(answer.startsWith("Sent: 1.00000000 LETH to the " + what + " you named."),
			"the text alone says which of the two is paid: " + answer);
		assertEquals(saidSo,
			answer.endsWith(" mines a block. The recipient you named has no checksum, so a typing "
				+ "mistake in it would not have been noticed; ask for the form that starts with "
				+ "tleth1: next time."),
			answer);
		assertEquals(saidSo, answer.contains("checksum"), answer);
	}

	static Stream<Arguments> recipientsOfBothForms()
	{
		Wallet payee = Wallet.create();
		Bytes account = payee.spendKey(SignatureSuite.ED25519);
		return Stream.of(
			argumentSet("an account in the older form", "account", account.toString(), true),
			argumentSet("an address in the older form", "address", payee.address().toText(), true),
			argumentSet("an account with its checksum", "account",
				AddressText.ofAccount(account, Chain.TEST_IDENTIFIER), false),
			argumentSet("an address with its checksum", "address",
				AddressText.of(payee.address(), Chain.TEST_IDENTIFIER), false));
	}

	@Test
	@DisplayName("the password typed at the click is overwritten once the transfer was signed, and was in no text")
	void sending_overwritesThePassword() throws Exception
	{
		LethenonSendPanel panel = filledPanel(password, "1");

		panel.onSend();

		assertTrue(typed.everyAnswerOverwritten(),
			"the password typed at the click is overwritten");
		assertFalse(textsOf(panel).stream().anyMatch(text -> text.contains(password)));
		assertFalse(panel.getModelObject().getResultText().contains(password));
	}

	/** The components of the answer, which show only once a transfer was signed (G3, #816) */
	private static final List<String> ANSWER = List.of("txtAnswer", "txtSentAmount", "txtSentFee",
		"txtSentTo", "txtWhereItWaits", "btnDetails");

	private static boolean anyAnswerShows(final LethenonSendPanel panel)
	{
		return ANSWER.stream().anyMatch(name -> component(panel, name, Component.class).isVisible()
			&& component(panel, name, Component.class).getParent().isVisible());
	}

	private static boolean theAnswerToComeShows(final LethenonSendPanel panel)
	{
		return component(panel, "txtAnswerToCome", Component.class).isVisible();
	}

	@Test
	@DisplayName("before the first send no answer shows, and a sentence says what will show there (#816, draft 06)")
	void beforeTheFirstSend_noAnswerShows()
	{
		LethenonSendPanel panel = new LethenonSendPanel();

		assertFalse(anyAnswerShows(panel), "empty answer fields show before the first send");
		assertTrue(theAnswerToComeShows(panel), "nothing says what will show");
		assertEquals("After sending, this shows what went out and what still waits.",
			textOf(panel, "txtAnswerToCome"));
	}

	@Test
	@DisplayName("a failure, then a signed transfer: the answer shows (#816)")
	void aFailureThenASignedTransfer_showsTheAnswer() throws Exception
	{
		LethenonSendPanel panel = filledPanel("not the password at all", "1");
		panel.onSend();
		assertFalse(anyAnswerShows(panel), "an answer shows after the failure");
		typesAtTheClick(panel, password);

		panel.onSend();

		assertTrue(anyAnswerShows(panel), "the signed transfer shows no answer after a failure");
		assertFalse(component(panel, "pnlDetails", JPanel.class).isVisible(),
			"the details opened on their own");
	}

	@Test
	@DisplayName("a signed transfer, then a failure: no answer shows (#816)")
	void aSignedTransferThenAFailure_showsNoAnswer() throws Exception
	{
		LethenonSendPanel panel = filledPanel(password, "1");
		panel.onSend();
		panel.getModelObject().setAmount("300");
		typesAtTheClick(panel, password);

		panel.onSend();

		assertFalse(anyAnswerShows(panel), "the earlier answer shows next to the failure");
		assertFalse(theAnswerToComeShows(panel), "the sentence shows next to the failure");
	}

	@Test
	@DisplayName("after a transfer was signed the answer shows")
	void afterASignedTransfer_theAnswerShows() throws Exception
	{
		LethenonSendPanel panel = filledPanel(password, "1");

		panel.onSend();

		assertTrue(anyAnswerShows(panel), "a signed transfer shows no answer");
		assertFalse(theAnswerToComeShows(panel), "the sentence stays next to the answer");
	}

	@Test
	@DisplayName("a transfer the account cannot cover after one that was signed empties every field and leaves no further transfer")
	void sending_tooMuch_reportsTheReasonOnly() throws Exception
	{
		LethenonSendPanel panel = filledPanel(password, "1");
		panel.onSend();
		new ChainFile(chainFile).writePending(List.of());
		panel.getModelObject().setAmount("300");
		typesAtTheClick(panel, password);

		panel.onSend();

		for (String field : List.of("txtAnswer", "txtSentAmount", "txtSentFee", "txtSentTo",
			"txtWhereItWaits", "txtNonce", "txtWaiting"))
		{
			assertEquals("", textOf(panel, field), field + " keeps nothing of the transfer before");
		}
		String result = panel.getModelObject().getResultText();
		assertTrue(result.startsWith("the transfer was not signed"), result);
		assertTrue(result.contains("holds 3.00000000"), result);
		assertEquals(List.of(), new ChainFile(chainFile).readPending(), "no transfer waits");
		assertTrue(typed.everyAnswerOverwritten(),
			"the password typed at the click is overwritten");
	}

	@Test
	@DisplayName("a wrong password says what to do, leaves no answer and does not repeat the password")
	void sending_withAWrongPassword_reportsTheReasonOnly() throws Exception
	{
		LethenonSendPanel panel = filledPanel("not the password at all", "1");

		panel.onSend();

		assertEquals("", textOf(panel, "txtAnswer"));
		String result = panel.getModelObject().getResultText();
		assertTrue(
			result.contains("this password does not open wallet.lethenon-wallet; type it again"),
			result);
		assertFalse(result.contains("not the password at all"), result);
		assertTrue(typed.everyAnswerOverwritten(),
			"the password typed at the click is overwritten");
	}

	/** The answer to the password question at the window's next click (A2.2 of #804) */
	private TypedPassword typed;

	private void typesAtTheClick(final LethenonSendPanel panel, final String walletPassword)
	{
		typed = TypedPassword.typing(walletPassword.toCharArray());
		panel.askThePasswordWith(typed);
	}

	private LethenonSendPanel filledPanel(final String walletPassword, final String amount)
	{
		LethenonSendPanel panel = OnTheTestNetwork.sendPanel();
		panel.getModelObject().setChainFile(chainFile.toString());
		panel.getModelObject().setWalletFile(walletFile.toString());
		typesAtTheClick(panel, walletPassword);
		panel.getModelObject()
			.setRecipient(AddressText.ofAccount(recipient, Chain.TEST_IDENTIFIER));
		panel.getModelObject().setAmount(amount);
		panel.getModelObject().setMemo("watching is not protecting");
		return panel;
	}
}
