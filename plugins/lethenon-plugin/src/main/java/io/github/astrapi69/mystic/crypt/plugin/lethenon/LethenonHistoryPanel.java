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

import java.awt.Dimension;
import java.awt.Font;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

import io.github.astrapi69.lethenon.ChainRejected;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * Shows what has moved in a wallet (lethenon#266): one line for every transfer, payment to its
 * address, sweep and mined block, the newest first, and what waits for a block above them.
 * <p>
 * The answer comes first, in one sentence: what came in and what went out. Below the table stand
 * the account on the other side of the chosen line, which its Copy button copies whole, and the
 * note signed with it, which a column is too narrow for.
 * <p>
 * The movements are found by {@link WalletHistorySupport} in the replayed chain, never asked of
 * anybody. Payments to the wallet's address are found only with its private view key, so the window
 * asks for the wallet's password at the click, as every window that opens a wallet does (A2.2 of
 * #804); the wallet is the one in the vault the overview shows, or a wallet file while it shows
 * none. Nothing of the history is stored.
 */
public class LethenonHistoryPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** A field that shares its cell with the button beside it */
	private static final String WITH_BUTTON = "growx, split 2";

	/** Something that keeps its own width instead of growing with the cell */
	private static final String OWN_WIDTH = "alignx left, width pref!";

	/** How many lines the table shows before it scrolls */
	private static final int LINES_SHOWN = 10;

	/** How wide each column starts, in the order of {@link HistoryTableModel} */
	private static final int[] COLUMN_WIDTHS = { 155, 50, 205, 150, 130, 160, 100 };

	private final LethenonHistoryPanelModel modelObject = new LethenonHistoryPanelModel();

	/** Whom to ask before a chain file of lethenon 0.5.0 or earlier is converted (#581) */
	private final ChainConversionConsent consent;

	/** Whom to ask for the wallet's password at the click (A2.2 of #804) */
	private transient PasswordQuestion passwordQuestion = PasswordQuestion.ASK;

	private final Locale locale;

	private final HistoryTableModel tableModel;

	private final JTable tblHistory;

	private final JMTextField txtChainFile = new JMTextField(34);

	private final JMTextField txtWalletFile = new JMTextField(34);

	private final JMTextArea txtAnswer;

	private final JMTextField txtOtherSide;

	private final JMTextField txtNote;

	private final JMTextField txtDepth;

	private final JButton btnCopyOtherSide;

	private final JButton btnDetails;

	private final JPanel pnlDetails = new JPanel(ToolForm.newLayout());

	private final JMTextField txtChainChecked;

	private final JLabel lblResult = TextAsWritten.label(" ");

	/** Where a failure shows, in the pattern of draft 07 (#710) */
	private final transient FailureView failureView;

	/** The answer and the sentence in its place (#820) */
	private final transient AnswerArea answerArea;

	/** The chain file the window works on: the settings', or the field (#804, A2) */
	private final transient ChainFileRow chainFileRow;

	/** The wallet whose history is read: the vault's, or the file (A2.3 of #804) */
	private final transient WalletRow walletRow;

	/**
	 * Instantiates a new {@link LethenonHistoryPanel}, prefilled with the chain file from the
	 * plugin's settings
	 */
	public LethenonHistoryPanel()
	{
		this(ChainConversionConsent.ASK, LethenonVault.current(), Locale.getDefault());
	}

	/**
	 * Instantiates a new {@link LethenonHistoryPanel} over the given vault
	 *
	 * @param consent
	 *            whom to ask before a chain file is converted
	 * @param vault
	 *            the plugin's view of the vault; its wallet is the one whose history is read
	 * @param locale
	 *            the language of the window
	 */
	LethenonHistoryPanel(final ChainConversionConsent consent, final LethenonVault vault,
		final Locale locale)
	{
		super(ToolForm.newLayout());
		this.consent = consent;
		this.locale = locale;
		tableModel = new HistoryTableModel(locale, Clock.systemDefaultZone());
		tblHistory = TextAsWritten.inTheCellsOf(new JTable(tableModel));
		txtAnswer = AnswerFields.answerArea(text("lethenon.history.tooltip.answer",
			"what the blocks of your chain say about your wallet, read just now"));
		txtOtherSide = AnswerFields.readOnly("txtOtherSide",
			text("lethenon.history.tooltip.other.side",
				"who sent it or who got it, for the line chosen in the table; a payment to an "
					+ "address does not show whose address it was"));
		txtNote = AnswerFields.readOnly("txtNote", text("lethenon.history.tooltip.note",
			"the note that went with it, for the line chosen in the table"));
		txtDepth = AnswerFields.readOnly("txtDepth", text("lethenon.history.tooltip.depth",
			"the block the chosen line is in and how many lie on top of it; the more there are, "
				+ "the harder it is for another chain with more work to take it back"));
		txtChainChecked = AnswerFields.readOnly("txtChainChecked",
			AnswerFields.chainCheckedTooltip(locale));
		btnCopyOtherSide = AnswerFields.copyButton("btnCopyOtherSide", this::otherAccount,
			text("lethenon.history.tooltip.copy.other.side",
				"copy the whole account, the part that is not shown included"),
			locale);
		btnDetails = LethenonSwing.button("btnDetails", detailsButtonText(), event -> onDetails(),
			text("lethenon.history.tooltip.details",
				"show what was checked to get this answer: the blocks, transfers and signatures of "
					+ "the chain"));
		walletRow = new WalletRow(vault, locale, txtWalletFile, () -> LethenonSwing
			.chooseFile(this, modelObject.getWalletFile()).ifPresent(txtWalletFile::setText));
		chainFileRow = new ChainFileRow(locale, txtChainFile, () -> LethenonSwing
			.chooseFile(this, modelObject.getChainFile()).ifPresent(txtChainFile::setText));
		nameAndExplainTheInputs();
		prepareTheTable();
		bindToTheModel();
		layOutTheInputs();
		int answerStarts = getComponentCount();
		layOutTheAnswer();
		answerArea = AnswerArea.of(this, answerStarts, pnlDetails);
		failureView = FailureView.below(this, answerArea.components(), locale);
		add(lblResult, ToolForm.RESULT_LINE);
		pnlDetails.setVisible(false);
		showTheModel();
		showTheAnswerOnlyWithAnAnswer();
		txtChainFile.setText(LethenonSettingsContribution.chainFile());
		txtWalletFile.setText(LethenonSettingsContribution.walletFile());
	}

	/**
	 * Gets the panel's state, which is what a test reads instead of the widgets
	 *
	 * @return the model object every component of this panel is bound to
	 */
	public LethenonHistoryPanelModel getModelObject()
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
	 * Reads the history. The password is asked at the click and used once: it is overwritten
	 * afterwards, whether the wallet opened or not. A failure leaves no line of an earlier answer
	 * on the screen.
	 */
	void onShow()
	{
		String failure = text("lethenon.history.result.failed", "the history could not be read");
		try
		{
			Path chainFile = Path.of(modelObject.getChainFile().trim());
			if (!ChainConversion.convertedIfAgreed(this, consent, chainFile))
			{
				showStatus(failure + ": " + ChainConversion.notConverted());
				return;
			}
			Optional<HistoryReading> history = walletRow.withAskedPassword(passwordQuestion, this,
				text("lethenon.password.purpose.history", "to read its history"),
				Path.of(modelObject.getWalletFile().trim()),
				source -> WalletHistorySupport.history(chainFile, source));
			if (history.isEmpty())
			{
				showStatus(failure + ": " + PasswordQuestion.cancelled(locale));
				return;
			}
			showTheAnswer(history.get());
			LethenonSettingsContribution.remember(Map.of(
				LethenonSettingsContribution.KEY_CHAIN_FILE, chainFile.toString(),
				LethenonSettingsContribution.KEY_WALLET_FILE, modelObject.getWalletFile().trim()));
			setResult(text("lethenon.history.result.read",
				"the history was read from the replayed chain"));
		}
		catch (ChainRejected | IllegalArgumentException refused)
		{
			showFailure(failure + ": " + refused.getMessage(), refused);
		}
		catch (IOException unreadable)
		{
			showFailure(failure + ": " + unreadable.getMessage(), unreadable);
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

	private void showTheAnswer(final HistoryReading history)
	{
		modelObject.clearAnswer();
		modelObject.setAnswer(HistoryWords.answer(history, locale));
		modelObject.setRows(history.rows());
		modelObject.setChainChecked(AnswerFields.chainChecked(history.replay(), locale));
		showTheModel();
		if (!history.rows().isEmpty())
		{
			tblHistory.setRowSelectionInterval(0, 0);
		}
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
			new Refusal("lethenon.history.failure", "The history was not read."), locale));
	}

	/** Puts what the model holds into the table and the read-only fields */
	private void showTheModel()
	{
		txtAnswer.setText(modelObject.getAnswer());
		tableModel.replaceWith(modelObject.getRows());
		AnswerFields.setText(txtChainChecked, modelObject.getChainChecked());
		showTheChosenLine();
	}

	private void chooseTheLine()
	{
		int line = tblHistory.getSelectedRow();
		modelObject
			.setChosen(line < 0 || line >= tableModel.getRowCount() ? null : tableModel.get(line));
		showTheChosenLine();
	}

	private void showTheChosenLine()
	{
		AnswerFields.setText(txtOtherSide, otherSide());
		AnswerFields.setText(txtNote, note());
		AnswerFields.setText(txtDepth, depth());
		btnCopyOtherSide.setEnabled(!otherAccount().isEmpty());
	}

	private String otherAccount()
	{
		return modelObject.getChosen().map(HistoryRow::otherAccount).orElse("");
	}

	private String otherSide()
	{
		return modelObject.getChosen().map(row -> HistoryWords.otherSide(row, locale)).orElse("");
	}

	private String note()
	{
		return modelObject.getChosen().map(row -> HistoryWords.note(row.movement())).orElse("");
	}

	private String depth()
	{
		return modelObject.getChosen().map(row -> HistoryWords.depth(row, locale)).orElse("");
	}

	private void nameAndExplainTheInputs()
	{
		txtChainFile.setName("txtChainFile");
		txtWalletFile.setName("txtWalletFile");
		lblResult.setName("lblResult");
		pnlDetails.setName("pnlDetails");
		lblResult.setFont(lblResult.getFont().deriveFont(Font.BOLD));
		txtChainFile.setToolTipText(text("lethenon.history.tooltip.chain.file",
			"the file that holds the chain; what moved in your wallet is read from it here, "
				+ "without asking anybody"));
		txtWalletFile.setToolTipText(text("lethenon.history.tooltip.wallet.file",
			"the file with your keys, made when you created your wallet"));
	}

	private void prepareTheTable()
	{
		tblHistory.setName("tblHistory");
		tblHistory.setAutoCreateRowSorter(false);
		tblHistory.setFillsViewportHeight(true);
		tblHistory.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		tblHistory.setToolTipText(text("lethenon.history.tooltip.table",
			"everything that moved in your wallet, the newest first; choose a line to see who is "
				+ "on the other side and the whole note"));
		int width = 0;
		for (int column = 0; column < COLUMN_WIDTHS.length; column++)
		{
			tblHistory.getColumnModel().getColumn(column).setPreferredWidth(COLUMN_WIDTHS[column]);
			width += COLUMN_WIDTHS[column];
		}
		for (int number : new int[] { HistoryTableModel.BLOCK, HistoryTableModel.AMOUNT,
				HistoryTableModel.FEE })
		{
			DefaultTableCellRenderer toTheRight = TextAsWritten.on(new DefaultTableCellRenderer());
			toTheRight.setHorizontalAlignment(SwingConstants.RIGHT);
			tblHistory.getColumnModel().getColumn(number).setCellRenderer(toTheRight);
		}
		tblHistory.setPreferredScrollableViewportSize(
			new Dimension(width, LINES_SHOWN * tblHistory.getRowHeight()));
		tblHistory.getSelectionModel().addListSelectionListener(event -> chooseTheLine());
	}

	private void layOutTheInputs()
	{
		chainFileRow.addTo(this);
		walletRow.addTo(this);
		add(ToolForm.buttons(LethenonSwing.button("btnShowHistory",
			text("lethenon.history.button.show", "Show my history"), event -> onShow(),
			text("lethenon.history.tooltip.show",
				"read the chain and list what moved in your wallet; nobody is asked, everything is "
					+ "checked here"))),
			ToolForm.BUTTON_ROW);
	}

	private void layOutTheAnswer()
	{
		add(AnswerArea.toCome(
			text("lethenon.history.answer.to.come", "Your history shows here once you ask for it."),
			text("lethenon.history.tooltip.answer.to.come",
				"the answer appears here once the history was read")),
			ToolForm.WIDE + ", wmin 0");
		add(txtAnswer, ToolForm.WIDE + ", wmin 0");
		add(new JScrollPane(tblHistory), ToolForm.GROWING);
		add(new JLabel(text("lethenon.history.label.other.side", "Other side:")));
		add(txtOtherSide, WITH_BUTTON);
		add(btnCopyOtherSide, OWN_WIDTH);
		add(new JLabel(text("lethenon.history.label.note", "Note:")));
		add(txtNote, ToolForm.FIELD);
		add(new JLabel(text("lethenon.history.label.depth", "Block:")));
		add(txtDepth, ToolForm.FIELD);
		add(ToolForm.buttons(btnDetails), ToolForm.BUTTON_ROW);
		pnlDetails.add(AnswerFields.chainCheckedLabel(locale));
		pnlDetails.add(txtChainChecked, ToolForm.FIELD);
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
		AnswerFields.show(txtAnswer, modelObject::getAnswer);
		AnswerFields.show(txtOtherSide, this::otherSide);
		AnswerFields.show(txtNote, this::note);
		AnswerFields.show(txtDepth, this::depth);
		AnswerFields.show(txtChainChecked, modelObject::getChainChecked);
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
