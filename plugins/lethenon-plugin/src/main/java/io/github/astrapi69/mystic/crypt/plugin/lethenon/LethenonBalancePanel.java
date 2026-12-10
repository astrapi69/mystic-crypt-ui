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

import java.awt.Font;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.ChainRejected;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.ui.form.ToolForm;
import io.github.astrapi69.swing.model.component.JMPasswordField;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * Shows what a wallet holds in a chain file (lethenon#2, milestone 5), in fields a child can read
 * (#604).
 * <p>
 * The answer comes first, in one sentence in a larger font: "You hold 3.00000000 LETH." Below it,
 * one labelled, read-only field per value: the address to give to people who pay, every account and
 * what it holds, and the payments that wait for a sweep. What a person passes on has a Copy button,
 * and a value too long to read is shortened on the screen while Copy copies all of it. What only a
 * specialist reads, the replay's counts and all the money on the chain, is behind "Show details",
 * closed at first. Amounts read in the language of the window, every decimal kept.
 * <p>
 * The balance is computed by {@link WalletBalanceSupport} from the replayed chain - never asked of
 * anybody - and comes in two parts that this window keeps apart: the wallet's direct accounts,
 * which it can spend from, and the payments to its one-time destinations, which reach those
 * accounts through a sweep. The second part is named as such and never added to the first.
 * <p>
 * The wallet is the one in the vault the overview shows, named and never a file, or, while the
 * overview shows none, the wallet file (A2.3 of #804, through the {@link WalletRow} every window
 * that opens a wallet shares).
 * <p>
 * The password goes from the field into the model as a {@code char[]}, opens the wallet for this
 * read only, and is overwritten and cleared from the field afterwards. It appears in no text this
 * window shows and in no log.
 */
public class LethenonBalancePanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** A field that shares its cell with the button beside it */
	private static final String WITH_BUTTON = "growx, split 2";

	/** Something that keeps its own width instead of growing with the cell */
	private static final String OWN_WIDTH = "alignx left, width pref!";

	private final LethenonBalancePanelModel modelObject = new LethenonBalancePanelModel();

	/** Whom to ask before a chain file of lethenon 0.5.0 or earlier is converted (#581) */
	private final ChainConversionConsent consent;

	private Locale locale = Locale.getDefault();

	private final JMTextField txtChainFile = new JMTextField(34);

	private final JMTextField txtWalletFile = new JMTextField(34);

	private final JMPasswordField txtPassword = new JMPasswordField(34);

	private final JMTextArea txtAnswer = AnswerFields.answerArea(text(
		"lethenon.balance.tooltip.answer", "what your wallet holds, read from the chain just now"));

	private final JMTextField txtAddress = AnswerFields.readOnly("txtAddress",
		text("lethenon.balance.tooltip.address",
			"give this address to anyone who wants to pay you; it never changes, and the chain "
				+ "does not show who paid it"));

	private final Map<String, JMTextField> txtAccounts = new LinkedHashMap<>();

	private final Map<String, JMTextField> txtHolds = new LinkedHashMap<>();

	private final JMTextField txtWaitingForSweep = AnswerFields.readOnly("txtWaitingForSweep",
		text("lethenon.balance.tooltip.waiting",
			"payments that came to your address; to spend them, sweep them onto your account in "
				+ "the window Sweep"));

	private final JButton btnDetails;

	private final JPanel pnlDetails = new JPanel(ToolForm.newLayout());

	private final JMTextField txtChainChecked = AnswerFields.readOnly("txtChainChecked",
		AnswerFields.chainCheckedTooltip(locale));

	private final JMTextField txtSupply = AnswerFields.readOnly("txtSupply",
		AnswerFields.supplyTooltip(locale));

	private final JLabel lblResult = new JLabel(" ");

	/** Where a failure shows, in the pattern of draft 07 (#710) */
	private final transient FailureView failureView;

	/** The answer and the sentence in its place (#820) */
	private final transient AnswerArea answerArea;

	/** The chain file the window works on: the settings', or the field (#804, A2) */
	private final transient ChainFileRow chainFileRow;

	/** The wallet the balance is read for: the vault's, or the file (A2.3 of #804) */
	private final transient WalletRow walletRow;

	/**
	 * Instantiates a new {@link LethenonBalancePanel}, prefilled with the chain file from the
	 * plugin's settings
	 */
	public LethenonBalancePanel()
	{
		this(ChainConversionConsent.ASK);
	}

	/**
	 * Instantiates a new {@link LethenonBalancePanel} that asks through the given consent before it
	 * converts a chain file of lethenon 0.5.0 or earlier (#581)
	 *
	 * @param consent
	 *            whom to ask
	 */
	LethenonBalancePanel(final ChainConversionConsent consent)
	{
		this(consent, LethenonVault.current(), Locale.getDefault());
	}

	/**
	 * Instantiates a new {@link LethenonBalancePanel} over the given vault
	 *
	 * @param consent
	 *            whom to ask before a chain file is converted
	 * @param vault
	 *            the plugin's view of the vault; its wallet is the one whose balance is read
	 * @param locale
	 *            the language of the window
	 */
	LethenonBalancePanel(final ChainConversionConsent consent, final LethenonVault vault,
		final Locale locale)
	{
		super(ToolForm.newLayout());
		this.consent = consent;
		this.locale = locale;
		walletRow = new WalletRow(vault, locale, txtWalletFile, () -> LethenonSwing
			.chooseFile(this, modelObject.getWalletFile()).ifPresent(txtWalletFile::setText));
		String account = text("lethenon.balance.tooltip.account",
			"one of your accounts; somebody can pay you here directly, but your address keeps "
				+ "payments private, so give the address");
		String holds = text("lethenon.balance.tooltip.holds",
			"what this account holds; you can spend it");
		for (SignatureSuite suite : SignatureSuite.values())
		{
			txtAccounts.put(suite.identifier(),
				AnswerFields.readOnly("txtAccount_" + suite.identifier(), account));
			txtHolds.put(suite.identifier(),
				AnswerFields.readOnly("txtHolds_" + suite.identifier(), holds));
		}
		btnDetails = LethenonSwing.button("btnDetails", detailsButtonText(), event -> onDetails(),
			text("lethenon.balance.tooltip.details",
				"show what was checked to get this answer: the blocks, transfers and signatures of "
					+ "the chain, and all the money there is"));
		chainFileRow = new ChainFileRow(locale, txtChainFile, () -> LethenonSwing
			.chooseFile(this, modelObject.getChainFile()).ifPresent(txtChainFile::setText));
		nameAndExplainTheInputs();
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
	}

	/**
	 * Gets the panel's state, which is what a test reads instead of the widgets
	 *
	 * @return the model object every component of this panel is bound to
	 */
	public LethenonBalancePanelModel getModelObject()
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
	}

	/**
	 * The sentence that answers what the window was opened for (#604, rule 1): what the accounts
	 * hold together, and what waits for a sweep named apart and never added to it
	 *
	 * @param balance
	 *            the balance
	 * @param locale
	 *            the language of the window
	 * @return the sentence
	 */
	static String answerFor(final WalletBalance balance, final Locale locale)
	{
		Amount held = Amount.ZERO;
		for (AccountBalance account : balance.accounts())
		{
			held = held.plus(account.spendable());
		}
		if (balance.oneTimePayments() == 0)
		{
			return LethenonMessages.format("lethenon.balance.answer", "You hold {0}.", locale,
				LethAmounts.format(held, locale));
		}
		return LethenonMessages.format("lethenon.balance.answer.waiting",
			"You hold {0}, and {1} came to your address and waits for a sweep.", locale,
			LethAmounts.format(held, locale), LethAmounts.format(balance.oneTimeAmount(), locale));
	}

	/**
	 * Reads the balance. The password is used once: the support class wipes the array it gets, and
	 * the field and the model are cleared afterwards, whether the wallet opened or not. A failure
	 * leaves no value of an earlier answer on the screen.
	 */
	void onShow()
	{
		String failure = text("lethenon.balance.result.failed", "the balance could not be read");
		try
		{
			Path chainFile = Path.of(modelObject.getChainFile().trim());
			if (!ChainConversion.convertedIfAgreed(this, consent, chainFile))
			{
				showStatus(failure + ": " + ChainConversion.notConverted());
				return;
			}
			WalletBalance balance = balanceFromTheSource(chainFile);
			showTheAnswer(balance);
			LethenonSettingsContribution.remember(Map.of(
				LethenonSettingsContribution.KEY_CHAIN_FILE, chainFile.toString(),
				LethenonSettingsContribution.KEY_WALLET_FILE, modelObject.getWalletFile().trim()));
			setResult(text("lethenon.balance.result.read",
				"the balance was read from the replayed chain"));
		}
		catch (ChainRejected | IllegalArgumentException refused)
		{
			showFailure(failure + ": " + refused.getMessage(), refused);
		}
		catch (IOException unreadable)
		{
			showFailure(failure + ": " + unreadable.getMessage(), unreadable);
		}
		finally
		{
			modelObject.setPassword(null);
			txtPassword.setText("");
		}
	}

	/**
	 * Reads the balance of the vault's wallet, unsealed for this read only, or of the wallet file
	 */
	private WalletBalance balanceFromTheSource(final Path chainFile) throws IOException
	{
		char[] password = modelObject.getPassword();
		try
		{
			return WalletBalanceSupport.balance(chainFile,
				walletRow.source(password, Path.of(modelObject.getWalletFile().trim())));
		}
		finally
		{
			Arrays.fill(password, '\0');
		}
	}

	/** Opens or closes "Show details" */
	void onDetails()
	{
		modelObject.setDetailsShown(!modelObject.isDetailsShown());
		pnlDetails.setVisible(modelObject.isDetailsShown());
		WindowFit.growToShow(this);
		btnDetails.setText(detailsButtonText());
		revalidate();
		repaint();
	}

	private void showTheAnswer(final WalletBalance balance)
	{
		modelObject.clearAnswer();
		modelObject.setAnswer(answerFor(balance, locale));
		modelObject.setAddress(balance.address());
		for (AccountBalance account : balance.accounts())
		{
			modelObject.setAccount(account.suite(), account.account());
			modelObject.setHolds(account.suite(), LethAmounts.format(account.spendable(), locale));
		}
		modelObject.setWaitingForSweep(balance.oneTimePayments() == 0
			? text("lethenon.balance.waiting.none", "nothing")
			: LethenonMessages.format("lethenon.balance.waiting",
				"{0,choice,1#1 payment|1<{0,number,integer} payments}, {1}", locale,
				balance.oneTimePayments(), LethAmounts.format(balance.oneTimeAmount(), locale)));
		modelObject.setChainChecked(AnswerFields.chainChecked(balance.replay(), locale));
		modelObject.setSupply(LethAmounts.format(balance.replay().supply(), locale));
		showTheModel();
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

	/**
	 * Shows a failure in the pattern of draft 07 (#710): the cause and what to do, the reason under
	 * the details, the answer hidden; the status line does not repeat it, the model keeps the whole
	 * line for whoever reads the state
	 */
	private void showFailure(final String result, final Throwable thrown)
	{
		modelObject.clearAnswer();
		showTheModel();
		modelObject.setResultText(result);
		lblResult.setText(" ");
		failureView.show(Failures.of(thrown,
			new Refusal("lethenon.balance.failure", "The balance was not read."), locale));
	}

	/** Puts what the model holds into the read-only fields, shortening what is too long to read */
	private void showTheModel()
	{
		txtAnswer.setText(modelObject.getAnswer());
		AnswerFields.setText(txtAddress, LongValues.shortened(modelObject.getAddress(), locale));
		txtAccounts.forEach((suite, field) -> AnswerFields.setText(field,
			LongValues.shortened(modelObject.getAccount(suite), locale)));
		txtHolds
			.forEach((suite, field) -> AnswerFields.setText(field, modelObject.getHolds(suite)));
		AnswerFields.setText(txtWaitingForSweep, modelObject.getWaitingForSweep());
		AnswerFields.setText(txtChainChecked, modelObject.getChainChecked());
		AnswerFields.setText(txtSupply, modelObject.getSupply());
	}

	private void nameAndExplainTheInputs()
	{
		txtChainFile.setName("txtChainFile");
		txtWalletFile.setName("txtWalletFile");
		txtPassword.setName("txtPassword");
		lblResult.setName("lblResult");
		pnlDetails.setName("pnlDetails");
		lblResult.setFont(lblResult.getFont().deriveFont(Font.BOLD));
		txtChainFile.setToolTipText(text("lethenon.balance.tooltip.chain.file",
			"the file that holds the chain; what your wallet holds is read from it here, without "
				+ "asking anybody"));
		txtWalletFile.setToolTipText(text("lethenon.balance.tooltip.wallet.file",
			"the file with your keys, made when you created your wallet"));
		txtPassword.setToolTipText(text("lethenon.input.tooltip.password",
			"the password of your wallet file; it is used once and then forgotten"));
	}

	private void layOutTheInputs()
	{
		chainFileRow.addTo(this);
		walletRow.addTo(this);
		add(new JLabel(text("lethenon.input.label.password", "Password:")));
		add(txtPassword, ToolForm.FIELD);
		add(ToolForm.buttons(LethenonSwing.button("btnShowBalance",
			text("lethenon.balance.button.show", "Show my balance"), event -> onShow(),
			text("lethenon.balance.tooltip.show",
				"read the chain and show what your wallet holds; nobody is asked, everything is "
					+ "checked here"))),
			ToolForm.BUTTON_ROW);
	}

	private void layOutTheAnswer()
	{
		add(AnswerArea.toCome(
			text("lethenon.balance.answer.to.come", "Your balance shows here once you ask for it."),
			text("lethenon.balance.tooltip.answer.to.come",
				"the answer appears here once the balance was read")),
			ToolForm.WIDE + ", wmin 0");
		add(txtAnswer, ToolForm.WIDE + ", wmin 0");
		add(new JLabel(text("lethenon.balance.label.address", "Your address:")));
		add(txtAddress, WITH_BUTTON);
		add(AnswerFields.copyButton("btnCopyAddress", modelObject::getAddress,
			text("lethenon.balance.tooltip.copy.address",
				"copy your whole address, to paste it into a message"),
			locale), OWN_WIDTH);
		String copyAccount = text("lethenon.balance.tooltip.copy.account",
			"copy the whole account, the part that is not shown included");
		for (SignatureSuite suite : SignatureSuite.values())
		{
			String id = suite.identifier();
			add(new JLabel(LethenonMessages.format("lethenon.balance.label.account",
				"Your {0} account:", locale, AnswerFields.suiteName(suite))));
			add(txtAccounts.get(id), WITH_BUTTON);
			add(AnswerFields.copyButton("btnCopyAccount_" + id, () -> modelObject.getAccount(id),
				copyAccount, locale), OWN_WIDTH);
			add(new JLabel(text("lethenon.balance.label.holds", "It holds:")));
			add(txtHolds.get(id), ToolForm.FIELD);
		}
		add(new JLabel(text("lethenon.balance.label.waiting", "Waiting for a sweep:")));
		add(txtWaitingForSweep, ToolForm.FIELD);
		add(ToolForm.buttons(btnDetails), ToolForm.BUTTON_ROW);
		pnlDetails.add(AnswerFields.chainCheckedLabel(locale));
		pnlDetails.add(txtChainChecked, ToolForm.FIELD);
		pnlDetails.add(AnswerFields.supplyLabel(locale));
		pnlDetails.add(txtSupply, ToolForm.FIELD);
		add(pnlDetails, ToolForm.WIDE + ", hidemode 3");
	}

	private String detailsButtonText()
	{
		return AnswerFields.detailsButtonText(modelObject.isDetailsShown(), locale);
	}

	private void bindToTheModel()
	{
		txtChainFile
			.setPropertyModel(LambdaModel.of(modelObject::getChainFile, modelObject::setChainFile));
		txtWalletFile.setPropertyModel(
			LambdaModel.of(modelObject::getWalletFile, modelObject::setWalletFile));
		txtPassword
			.setPropertyModel(LambdaModel.of(modelObject::getPassword, modelObject::setPassword));
		AnswerFields.show(txtAddress, () -> LongValues.shortened(modelObject.getAddress(), locale));
		txtAccounts.forEach((suite, field) -> AnswerFields.show(field,
			() -> LongValues.shortened(modelObject.getAccount(suite), locale)));
		txtHolds
			.forEach((suite, field) -> AnswerFields.show(field, () -> modelObject.getHolds(suite)));
		AnswerFields.show(txtWaitingForSweep, modelObject::getWaitingForSweep);
		AnswerFields.show(txtChainChecked, modelObject::getChainChecked);
		AnswerFields.show(txtAnswer, modelObject::getAnswer);
		AnswerFields.show(txtSupply, modelObject::getSupply);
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
	 * Shows the answer only while the window holds one, and until then the sentence in its place
	 * (rule G3, draft 06, #820). Runs after the failure view gave back what showed before a failure
	 */
	private void showTheAnswerOnlyWithAnAnswer()
	{
		answerArea.show(!modelObject.getAnswer().isBlank(), modelObject.isDetailsShown());
		revalidate();
	}

	@Override
	public void removeNotify()
	{
		walletRow.stop();
		super.removeNotify();
	}
}
