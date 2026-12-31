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
import java.awt.Font;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.ComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.ChainRejected;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.combobox.EnumComboBoxModel;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * Sends LETH with a memo to an account key or to a published address (lethenon#2, milestone 5) -
 * what lethenon's {@code send --to} and {@code send --to-address} do on the command line.
 * <p>
 * Which of the two the recipient is, the text itself says, and a line under the field names it
 * before anything is sent (A3 of #804, decided on 2026-12-10); nobody chooses it, so nobody chooses
 * it wrong. A published address is paid at a one-time destination, and the report names the ADDRESS
 * it was derived from, never the destination: the sender's own screen is a place where that link
 * would be written down.
 * <p>
 * The transfer is signed by {@link TransferSupport} and waits next to the chain file until a miner
 * that reads this file mines a block, or is handed to a running node that serves the chain file and
 * keeps it in its pool (#530 step 3): the node named, or, when none is, the node started in this
 * program for that file. A node outside this program that serves the file does not see a transfer
 * written into it and deletes it at its next block, which the window says next to the node field
 * before anything is sent (#814); this window writes no block. A local node answers at once, so the
 * handover runs in the window like the signing. The password is asked in a dialog at the click on
 * Send, after the questions about the network (A2.2 of #804), and is overwritten afterwards,
 * whether the transfer was signed or refused.
 * <p>
 * It answers in fields a child can read (#604): first one sentence in a larger font, "Sent:
 * 12.50000000 LETH to the account you named. It waits next to the chain file until a miner that
 * reads this file mines a block.", then the amount, the fee, the recipient and where the transfer
 * waits. The transfer's number from the account and how many transfers wait are behind "Show
 * details", closed at first. The answer shows only once a transfer was signed: before the first
 * send, after a failure and after a status without a transfer the window shows no empty answer
 * fields (#816).
 */
public class LethenonSendPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	private static final Logger LOGGER = Logger.getLogger(LethenonSendPanel.class.getName());

	/** Something that keeps its own width instead of growing with the cell */
	private static final String OWN_WIDTH = "alignx left, width pref!";

	private final LethenonSendPanelModel modelObject = new LethenonSendPanelModel();

	/** Whom to ask before a chain file of lethenon 0.5.0 or earlier is converted (#581) */
	private final ChainConversionConsent consent;

	/** Whom to ask for the wallet's password at the click (A2.2 of #804) */
	private transient PasswordQuestion passwordQuestion = PasswordQuestion.ASK;

	private final JMTextField txtChainFile = new JMTextField(34);

	private final JMTextField txtWalletFile = new JMTextField(34);

	private final JMComboBox<SignatureSuite, ComboBoxModel<SignatureSuite>> cbxSuite = new JMComboBox<>(
		new EnumComboBoxModel<>(SignatureSuite.class, SignatureSuite.ED25519, Set.of()));

	private final JMTextField txtRecipient = new JMTextField(34);

	private final JMTextField txtAmount = new JMTextField(12);

	private final JMTextField txtFee = new JMTextField(12);

	private final JMTextField txtMemo = new JMTextField(34);

	private final JMTextField txtNode = new JMTextField(34);

	/**
	 * The language of the window; the field initializers below read it, so it has its value before
	 * the constructor sets the one it was given
	 */
	private Locale locale = Locale.getDefault();

	/**
	 * The plugin's view of the vault, whose wallet the window sends from when there is one (#704)
	 */
	private final transient LethenonVault vault;

	/** Whom to ask before a send on the main network or on an unknown network (#704) */
	private final transient SendConfirmation confirmation;

	/** The wallet the window signs with: the vault's, or a wallet file (#706) */
	private final transient WalletRow walletRow;

	/** Whom the window pays: a recipient of the address book, or what the field holds (#1281) */
	private final transient RecipientRow recipientRow;

	/** The chain file the window works on: the settings', or the field (#804, A2) */
	private final transient ChainFileRow chainFileRow;

	private final JMTextArea txtAnswer = AnswerFields
		.answerArea(text("lethenon.send.tooltip.answer",
			"what happened to your transfer, in one sentence; the details are below"));

	private final JMTextField txtSentAmount = AnswerFields.readOnly("txtSentAmount",
		text("lethenon.send.tooltip.sent.amount", "what the recipient gets"));

	private final JMTextField txtSentFee = AnswerFields.readOnly("txtSentFee",
		text("lethenon.send.tooltip.sent.fee",
			"what you pay on top, to whoever mines the block that carries your transfer"));

	private final JMTextField txtSentTo = AnswerFields.readOnly("txtSentTo",
		text("lethenon.send.tooltip.sent.to",
			"whom you paid, as you typed it; for an address the chain shows a one-time "
				+ "destination instead, which only you and the recipient can connect to it"));

	private final JMTextField txtWhereItWaits = AnswerFields.readOnly("txtWhereItWaits",
		text("lethenon.send.tooltip.where.it.waits",
			"a transfer counts once a block carries it; until then it waits here"));

	private final JButton btnDetails;

	private final JPanel pnlDetails = new JPanel(ToolForm.newLayout());

	private final JMTextField txtNonce = AnswerFields.readOnly("txtNonce",
		text("lethenon.send.tooltip.nonce",
			"your account numbers its transfers 0, 1, 2 and so on; the chain takes them in this "
				+ "order and never one number twice"));

	private final JMTextField txtWaiting = AnswerFields.readOnly("txtWaiting",
		text("lethenon.send.tooltip.waiting",
			"how many transfers wait now where yours waits, yours included"));

	/** What happens to a transfer without a node, before anything is sent (#814) */
	private final JTextArea txtNodeNotice = LethenonWalletPanel.message("txtNodeNotice", false);

	private final JLabel lblResult = TextAsWritten.label(" ");

	/** Where a failure shows, in the pattern of draft 07 (#710, #712) */
	private final transient FailureView failureView;

	/** The answer and the sentence in its place, shown only once a transfer was signed (#816) */
	private final transient AnswerArea answerArea;

	/**
	 * Instantiates a new {@link LethenonSendPanel}, prefilled with the chain file from the plugin's
	 * settings
	 */
	public LethenonSendPanel()
	{
		this(ChainConversionConsent.ASK);
	}

	/**
	 * Instantiates a new {@link LethenonSendPanel} that asks through the given consent before it
	 * converts a chain file of lethenon 0.5.0 or earlier (#581)
	 *
	 * @param consent
	 *            whom to ask
	 */
	LethenonSendPanel(final ChainConversionConsent consent)
	{
		this(consent, LethenonVault.current(), AddressBook.current(), SendConfirmation.ASK,
			Locale.getDefault(), SwingUtilities::invokeLater);
	}

	/**
	 * Instantiates a new {@link LethenonSendPanel} over the given vault
	 *
	 * @param consent
	 *            whom to ask before a chain file is converted
	 * @param vault
	 *            the plugin's view of the vault; its wallet is the one sent from
	 * @param confirmation
	 *            whom to ask before a send on the main network or an unknown one
	 * @param locale
	 *            the language of the window
	 */
	LethenonSendPanel(final ChainConversionConsent consent, final LethenonVault vault,
		final SendConfirmation confirmation, final Locale locale)
	{
		this(consent, vault, AddressBook.current(), confirmation, locale);
	}

	/**
	 * Instantiates a new {@link LethenonSendPanel} over the given vault and address book
	 *
	 * @param consent
	 *            whom to ask before a chain file is converted
	 * @param vault
	 *            the plugin's view of the vault; its wallet is the one sent from
	 * @param book
	 *            the saved recipients of the open vault
	 * @param confirmation
	 *            whom to ask before a send on the main network or an unknown one
	 * @param locale
	 *            the language of the window
	 */
	LethenonSendPanel(final ChainConversionConsent consent, final LethenonVault vault,
		final AddressBook book, final SendConfirmation confirmation, final Locale locale)
	{
		this(consent, vault, book, confirmation, locale, Runnable::run);
	}

	/**
	 * Instantiates a new {@link LethenonSendPanel} that reads the address book again where it is
	 * told to
	 *
	 * @param consent
	 *            whom to ask before a chain file is converted
	 * @param vault
	 *            the plugin's view of the vault; its wallet is the one sent from
	 * @param book
	 *            the saved recipients of the open vault
	 * @param confirmation
	 *            whom to ask before a send on the main network or an unknown one
	 * @param locale
	 *            the language of the window
	 * @param ui
	 *            runs what follows a change of the wallet once the change is over
	 */
	LethenonSendPanel(final ChainConversionConsent consent, final LethenonVault vault,
		final AddressBook book, final SendConfirmation confirmation, final Locale locale,
		final Executor ui)
	{
		super(ToolForm.newLayout());
		this.consent = consent;
		this.vault = vault;
		this.confirmation = confirmation;
		this.locale = locale;
		walletRow = new WalletRow(vault, locale, txtWalletFile, () -> LethenonSwing
			.chooseFile(this, modelObject.getWalletFile()).ifPresent(txtWalletFile::setText));
		chainFileRow = new ChainFileRow(locale, txtChainFile, () -> LethenonSwing
			.chooseFile(this, modelObject.getChainFile()).ifPresent(txtChainFile::setText));
		recipientRow = new RecipientRow(book, vault, locale, txtRecipient,
			LambdaModel.of(modelObject::getContact, modelObject::setContact), this::setResult, ui);
		btnDetails = LethenonSwing.button("btnDetails",
			AnswerFields.detailsButtonText(false, locale), event -> onDetails(),
			text("lethenon.send.tooltip.details",
				"show the number of your transfer and how many transfers wait"));
		nameTheComponents();
		explainTheComponents();
		bindToTheModel();
		layOutTheInputs();
		int answerStarts = getComponentCount();
		layOutTheAnswer();
		answerArea = AnswerArea.of(this, answerStarts, pnlDetails);
		failureView = FailureView.below(this, answerArea.components(), locale);
		add(lblResult, ToolForm.RESULT_LINE);
		pnlDetails.setVisible(false);
		showTheAnswerOnlyWithAnAnswer();
		txtChainFile.setText(LethenonSettingsContribution.chainFile());
		txtWalletFile.setText(LethenonSettingsContribution.walletFile());
		txtNode.setText(LethenonSettingsContribution.node());
	}

	@Override
	public void addNotify()
	{
		super.addNotify();
		recipientRow.followTheWindow();
	}

	/**
	 * Gets the panel's state, which is what a test reads instead of the widgets
	 *
	 * @return the model object every component of this panel is bound to
	 */
	public LethenonSendPanelModel getModelObject()
	{
		return modelObject;
	}

	/**
	 * Asks for the wallet's password through the given question instead of the dialog; a test
	 * answers it itself
	 *
	 * @param question
	 *            whom to ask at the click
	 */
	void askThePasswordWith(final PasswordQuestion question)
	{
		passwordQuestion = question;
	}

	/**
	 * Asks for the name of a recipient that is saved through the given question instead of the
	 * dialog; a test answers it itself
	 *
	 * @param question
	 *            whom to ask at the click
	 */
	void askTheNameWith(final ContactNameQuestion question)
	{
		recipientRow.askTheNameWith(question);
	}

	/**
	 * Signs the transfer. The password is asked at the click and used once: it is overwritten
	 * afterwards, whether the transfer was signed or not. A failure leaves no value of an earlier
	 * transfer on the screen.
	 */
	void onSend()
	{
		String failure = text("lethenon.send.result.failed", "the transfer was not signed");
		try
		{
			Optional<String> outdated = recipientRow.whyToChooseAgain();
			if (outdated.isPresent())
			{
				showStatus(failure + ": " + outdated.get());
				return;
			}
			TransferOrder order = orderFromTheModel();
			if (!ChainConversion.convertedIfAgreed(this, consent, order.chainFile()))
			{
				showStatus(failure + ": " + ChainConversion.notConverted());
				return;
			}
			if (!confirmedForItsNetwork(order))
			{
				showStatus(failure + ": " + text("lethenon.send.result.cancelled",
					"you cancelled before anything was signed"));
				return;
			}
			Optional<SentTransfer> signed = walletRow.withAskedPassword(passwordQuestion, this,
				text("lethenon.password.purpose.send", "to sign the transfer"), order.walletFile(),
				source -> TransferSupport.send(order, source));
			if (signed.isEmpty())
			{
				showStatus(failure + ": " + PasswordQuestion.cancelled(locale));
				return;
			}
			SentTransfer sent = signed.get();
			rememberWhatWorked(order);
			showTheAnswer(sent);
			setResult(sent.node().isEmpty()
				? text("lethenon.send.result.signed",
					"the transfer was signed and waits next to the chain file")
				: text("lethenon.send.result.handed",
					"the transfer was signed and handed to the node"));
			keepWhatWaits(order.chainFile());
		}
		catch (ChainRejected | IllegalArgumentException | IllegalStateException refused)
		{
			showFailure(failure + ": " + refused.getMessage(), refused);
		}
		catch (IOException unwritable)
		{
			showFailure(failure + ": " + unwritable.getMessage(), unwritable);
		}
	}

	/**
	 * Lets the wallet's entry keep the transfer at once, since the overview, which does it at every
	 * reading, may be closed (#921). The transfer waits whatever becomes of this, so a failure is
	 * logged and is not the answer to the click, which would invite a second send
	 */
	private void keepWhatWaits(final Path chainFile)
	{
		try
		{
			Optional<VaultWallet> sender = vault.chosen();
			if (sender.isPresent())
			{
				vault.keepWhatWaits(sender.get().id(), chainFile);
			}
		}
		catch (final IOException | RuntimeException notKept)
		{
			LOGGER.log(Level.WARNING, "the vault does not know yet that the transfer waits",
				notKept);
		}
	}

	/**
	 * The question before a send: none on the test network, T5 on the main network, and on an
	 * unknown network first which network it is (draft 02). A wallet file records no network, so a
	 * send from one always starts with that question (#978)
	 *
	 * @return whether the send may go on
	 */
	private boolean confirmedForItsNetwork(final TransferOrder order)
	{
		Optional<VaultWallet> chosen = vault.chosen();
		NetworkKind network = chosen.map(wallet -> NetworkKind.of(wallet.network()))
			.orElse(NetworkKind.UNKNOWN);
		if (network == NetworkKind.UNKNOWN)
		{
			Optional<NetworkKind> answered = confirmation.askNetwork(this);
			if (answered.isEmpty())
			{
				return false;
			}
			network = answered.get();
		}
		return network != NetworkKind.MAIN
			|| confirmation.confirmMainNetwork(this, mainNetworkTransfer(order));
	}

	private MainNetworkTransfer mainNetworkTransfer(final TransferOrder order)
	{
		Amount amount = Amount.parseLeth(order.amount().trim());
		Amount fee = order.fee().isBlank() ? Amount.ZERO : Amount.parseLeth(order.fee().trim());
		return new MainNetworkTransfer(LethAmounts.format(amount, locale),
			LethAmounts.format(fee, locale), LethAmounts.format(amount.plus(fee), locale),
			order.recipient().trim());
	}

	/** Opens or closes "Show details" */
	void onDetails()
	{
		modelObject.setDetailsShown(!modelObject.isDetailsShown());
		pnlDetails.setVisible(modelObject.isDetailsShown());
		WindowFit.growToShow(this);
		btnDetails.setText(AnswerFields.detailsButtonText(modelObject.isDetailsShown(), locale));
		revalidate();
		repaint();
	}

	/**
	 * The sentence that answers what the window was opened for (#604, rule 1): what was sent, to
	 * which kind of recipient, and when it counts. It names neither the recipient nor, for a
	 * published address, the one-time destination: the recipient is in its own field, and the
	 * destination nowhere on this screen. A recipient without a checksum gets a sentence of its
	 * own, as lethenon's command line says it (#924)
	 *
	 * @param sent
	 *            the transfer
	 * @param locale
	 *            the language of the window
	 * @return the sentence
	 */
	static String answerFor(final SentTransfer sent, final Locale locale)
	{
		String amount = LethAmounts.format(sent.amount(), locale);
		String key = sent.recipientKind() == RecipientKind.PUBLISHED_ADDRESS
			? "lethenon.send.answer.address"
			: "lethenon.send.answer.account";
		String defaultValue = sent.recipientKind() == RecipientKind.PUBLISHED_ADDRESS
			? "Sent: {0} to the address you named."
			: "Sent: {0} to the account you named.";
		String what = LethenonMessages.format(key, defaultValue, locale, amount);
		String when = sent.node().isEmpty()
			? LethenonMessages.getString("lethenon.send.answer.waits",
				"It waits next to the chain file until a miner that reads this file mines a block.",
				locale)
			: LethenonMessages.format("lethenon.send.answer.handed",
				"The node at {0} puts it into one of its next blocks.", locale, sent.node());
		return what + " " + when + noChecksumNotice(sent.recipient(), locale);
	}

	private static String noChecksumNotice(final String recipient, final Locale locale)
	{
		return AddressText.hasNoChecksum(recipient)
			? " " + LethenonMessages.format("lethenon.send.answer.no.checksum",
				"The recipient you named has no checksum, so a typing mistake in it would not have "
					+ "been noticed; ask for the form that starts with {0} next time.",
				locale, AddressText.prefixFor(Chain.TEST_IDENTIFIER) + AddressText.SEPARATOR)
			: "";
	}

	private void showTheAnswer(final SentTransfer sent)
	{
		modelObject.clearAnswer();
		modelObject.setAnswer(answerFor(sent, locale));
		modelObject.setSentAmount(LethAmounts.format(sent.amount(), locale));
		modelObject.setSentFee(LethAmounts.format(sent.fee(), locale));
		modelObject.setSentTo(sent.recipient());
		modelObject.setWhereItWaits(sent.node().isEmpty()
			? text("lethenon.send.waits.here",
				"next to the chain file, until a miner that reads this file mines a block")
			: LethenonMessages.format("lethenon.send.waits.node", "in the pool of the node at {0}",
				locale, sent.node()));
		modelObject.setNonce(LethenonMessages.format("lethenon.send.nonce", "{0,number,integer}",
			locale, sent.nonce()));
		modelObject.setWaiting(LethenonMessages.format("lethenon.send.waiting.count",
			"{0,choice,0#none|1#1 transfer|1<{0,number,integer} transfers}", locale,
			sent.waiting()));
		showTheModel();
	}

	/**
	 * Shows a failure in the pattern of draft 07 (#712): the cause and what to do, the reason under
	 * the details, the answer hidden; the status line does not repeat it, the model keeps the whole
	 * line for whoever reads the state
	 */
	private void showFailure(final String result, final Throwable thrown)
	{
		modelObject.clearAnswer();
		showTheModel();
		modelObject.setResultText(result);
		lblResult.setText(" ");
		failureView.show(
			Failures.of(thrown, new Refusal("lethenon.send.failure", "Nothing was sent."), locale));
	}

	/**
	 * Shows what the person decided or what is under way: no failure, so the status line says it
	 */
	private void showStatus(final String result)
	{
		modelObject.clearAnswer();
		showTheModel();
		setResult(result);
	}

	/** Puts what the model holds into the read-only fields, shortening what is too long to read */
	private void showTheModel()
	{
		txtAnswer.setText(modelObject.getAnswer());
		AnswerFields.setText(txtSentAmount, modelObject.getSentAmount());
		AnswerFields.setText(txtSentFee, modelObject.getSentFee());
		AnswerFields.setText(txtSentTo, LongValues.shortened(modelObject.getSentTo(), locale));
		AnswerFields.setText(txtWhereItWaits, modelObject.getWhereItWaits());
		AnswerFields.setText(txtNonce, modelObject.getNonce());
		AnswerFields.setText(txtWaiting, modelObject.getWaiting());
	}

	/**
	 * Remembers what a signed transfer used (#605): the chain file, the wallet, and the node it was
	 * handed to; a transfer left waiting beside the chain names no node, so none is remembered
	 */
	private static void rememberWhatWorked(final TransferOrder order)
	{
		Map<String, String> worked = new java.util.LinkedHashMap<>();
		worked.put(LethenonSettingsContribution.KEY_CHAIN_FILE, order.chainFile().toString());
		worked.put(LethenonSettingsContribution.KEY_WALLET_FILE, order.walletFile().toString());
		if (order.node() != null && !order.node().isBlank())
		{
			worked.put(LethenonSettingsContribution.KEY_NODE, order.node().trim());
		}
		LethenonSettingsContribution.remember(worked);
	}

	private TransferOrder orderFromTheModel()
	{
		return new TransferOrder(Path.of(modelObject.getChainFile().trim()),
			Path.of(modelObject.getWalletFile() == null ? "" : modelObject.getWalletFile().trim()),
			modelObject.getSuite(), modelObject.getRecipient(), modelObject.getAmount(),
			modelObject.getFee(), modelObject.getMemo(), modelObject.getNode());
	}

	private void nameTheComponents()
	{
		txtChainFile.setName("txtChainFile");
		txtWalletFile.setName("txtWalletFile");
		cbxSuite.setName("cbxSuite");
		txtRecipient.setName("txtRecipient");
		txtAmount.setName("txtAmount");
		txtFee.setName("txtFee");
		txtMemo.setName("txtMemo");
		txtNode.setName("txtNode");
		pnlDetails.setName("pnlDetails");
		lblResult.setName("lblResult");
		lblResult.setFont(lblResult.getFont().deriveFont(Font.BOLD));
		cbxSuite.setRenderer(new DefaultListCellRenderer()
		{
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value,
				final int index, final boolean selected, final boolean focused)
			{
				Object shown = value instanceof SignatureSuite suite ? payingAccount(suite) : value;
				return super.getListCellRendererComponent(list, shown, index, selected, focused);
			}
		});
	}

	/**
	 * The paying account as a person reads it, without its signature scheme (A3 of #804): "your
	 * account" for Ed25519, "your quantum-safe account" for ML-DSA-65
	 *
	 * @param suite
	 *            the suite of the paying account
	 * @return its name in the window
	 */
	private String payingAccount(final SignatureSuite suite)
	{
		return switch (suite)
		{
			case ED25519 -> text("lethenon.send.suite", "your account");
			case ML_DSA_65 -> text("lethenon.send.suite.quantum.safe", "your quantum-safe account");
		};
	}

	private void explainTheComponents()
	{
		txtChainFile.setToolTipText(text("lethenon.send.tooltip.chain.file",
			"the file that holds the chain; your transfer waits next to it until a miner that "
				+ "reads this file mines a block"));
		txtWalletFile.setToolTipText(text("lethenon.send.tooltip.wallet.file",
			"your wallet file; the money is paid from one of its accounts"));
		cbxSuite.setToolTipText(text("lethenon.send.tooltip.suite",
			"which of your accounts pays: your wallet has one for each kind of signature"));
		txtRecipient.setToolTipText(text("lethenon.send.tooltip.recipient",
			"paste what the recipient gave you, an account or an address: on the test network it "
				+ "starts with tleth1:, on the main network with leth1:; the older form without "
				+ "that beginning is taken on the test network only"));
		txtAmount.setToolTipText(text("lethenon.send.tooltip.amount",
			"how much the recipient gets, in LETH, for example 12.5"));
		txtFee.setToolTipText(text("lethenon.send.tooltip.fee",
			"what you pay on top to whoever mines the block that carries your transfer; 0 is "
				+ "allowed"));
		txtMemo.setToolTipText(text("lethenon.send.tooltip.memo",
			"a note that goes with the transfer; everyone who reads the chain can read it too, so "
				+ "write nothing private"));
		txtNode.setToolTipText(text("lethenon.send.tooltip.node",
			"leave it empty to keep the transfer next to your chain file, or to hand it to the node "
				+ "you started in this program for that file; or type the host:port of a running "
				+ "node, which then puts it into one of its next blocks"));
		txtNodeNotice.setText(text("lethenon.send.node.notice",
			"A node outside this program that serves this chain file does not see a transfer "
				+ "written into the file, and removes it at its next block: name that node here."));
		txtNodeNotice.setToolTipText(text("lethenon.send.tooltip.node.notice",
			"why a node that serves your chain file has to be named"));
	}

	private void layOutTheInputs()
	{
		chainFileRow.addTo(this);
		walletRow.addTo(this);
		add(new JLabel(text("lethenon.send.label.suite", "Pay from:")));
		add(cbxSuite, OWN_WIDTH);
		recipientRow.addTo(this);
		add(new JLabel(text("lethenon.send.label.amount", "Amount (LETH):")));
		add(txtAmount, OWN_WIDTH);
		add(new JLabel(text("lethenon.send.label.fee", "Fee (LETH):")));
		add(txtFee, OWN_WIDTH);
		add(new JLabel(text("lethenon.send.label.memo", "Note:")));
		add(txtMemo, ToolForm.FIELD);
		add(new JLabel(text("lethenon.send.label.node", "Node (optional):")));
		add(txtNode, ToolForm.FIELD);
		add(txtNodeNotice, ToolForm.WIDE + ", wmin 0");
		add(ToolForm.buttons(LethenonSwing.button("btnSend",
			text("lethenon.send.button.send", "Send"), event -> onSend(),
			text("lethenon.send.tooltip.send",
				"sign the transfer with your password and leave it next to the chain file; "
					+ "nothing is sent anywhere unless you named a node or started one in this "
					+ "program for that file"))),
			ToolForm.BUTTON_ROW);
	}

	private void layOutTheAnswer()
	{
		add(AnswerArea.toCome(
			text("lethenon.send.answer.to.come",
				"After sending, this shows what went out and what still waits."),
			text("lethenon.send.tooltip.answer.to.come",
				"the answer appears here once a transfer was signed")),
			ToolForm.WIDE + ", wmin 0");
		add(txtAnswer, ToolForm.WIDE + ", wmin 0");
		add(new JLabel(text("lethenon.send.label.sent.amount", "Amount:")));
		add(txtSentAmount, ToolForm.FIELD);
		add(new JLabel(text("lethenon.send.label.sent.fee", "Fee:")));
		add(txtSentFee, ToolForm.FIELD);
		add(new JLabel(text("lethenon.send.label.sent.to", "Paid to:")));
		add(txtSentTo, ToolForm.FIELD);
		add(new JLabel(text("lethenon.send.label.where.it.waits", "Waits:")));
		add(txtWhereItWaits, ToolForm.FIELD);
		add(ToolForm.buttons(btnDetails), ToolForm.BUTTON_ROW);
		pnlDetails.add(new JLabel(text("lethenon.send.label.nonce", "Number of this transfer:")));
		pnlDetails.add(txtNonce, ToolForm.FIELD);
		pnlDetails.add(new JLabel(text("lethenon.send.label.waiting", "Waiting now:")));
		pnlDetails.add(txtWaiting, ToolForm.FIELD);
		add(pnlDetails, ToolForm.WIDE + ", hidemode 3");
	}

	private void bindToTheModel()
	{
		txtChainFile
			.setPropertyModel(LambdaModel.of(modelObject::getChainFile, modelObject::setChainFile));
		txtWalletFile.setPropertyModel(
			LambdaModel.of(modelObject::getWalletFile, modelObject::setWalletFile));
		cbxSuite.setPropertyModel(LambdaModel.of(modelObject::getSuite, modelObject::setSuite));
		txtRecipient
			.setPropertyModel(LambdaModel.of(modelObject::getRecipient, modelObject::setRecipient));
		txtAmount.setPropertyModel(LambdaModel.of(modelObject::getAmount, modelObject::setAmount));
		txtFee.setPropertyModel(LambdaModel.of(modelObject::getFee, modelObject::setFee));
		txtFee.setText(modelObject.getFee());
		txtMemo.setPropertyModel(LambdaModel.of(modelObject::getMemo, modelObject::setMemo));
		txtNode.setPropertyModel(LambdaModel.of(modelObject::getNode, modelObject::setNode));
		AnswerFields.show(txtAnswer, modelObject::getAnswer);
		AnswerFields.show(txtSentAmount, modelObject::getSentAmount);
		AnswerFields.show(txtSentFee, modelObject::getSentFee);
		AnswerFields.show(txtSentTo, () -> LongValues.shortened(modelObject.getSentTo(), locale));
		AnswerFields.show(txtWhereItWaits, modelObject::getWhereItWaits);
		AnswerFields.show(txtNonce, modelObject::getNonce);
		AnswerFields.show(txtWaiting, modelObject::getWaiting);
	}

	private String text(final String key, final String defaultValue)
	{
		return LethenonMessages.getString(key, defaultValue, locale);
	}

	private void setResult(final String text)
	{
		failureView.clear();
		modelObject.setResultText(text);
		lblResult.setText(text);
		showTheAnswerOnlyWithAnAnswer();
	}

	/**
	 * Shows the answer only while the window holds one, a transfer that was signed; before the
	 * first send and after a status without a transfer a sentence says what will show there instead
	 * of empty fields (G3, draft 06, #816). The details stay as they were opened or closed. Runs
	 * after the failure view gave the answer back, which restores what showed before the failure
	 */
	private void showTheAnswerOnlyWithAnAnswer()
	{
		answerArea.show(!modelObject.getAnswer().isBlank(), modelObject.isDetailsShown());
		revalidate();
	}
}
