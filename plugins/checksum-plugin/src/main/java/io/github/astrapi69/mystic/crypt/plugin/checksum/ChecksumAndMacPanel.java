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
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import java.awt.Font;
import java.io.File;
import java.text.MessageFormat;

import javax.swing.*;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMCheckBox;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMPasswordField;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * Tool panel for the two questions about integrity that are not the same question.
 * <p>
 * A checksum says whether something arrived unchanged, and anyone can compute one - including
 * whoever changed it. A message authentication code takes a key, so only someone holding that key
 * can produce one that checks out. Each has its own tab, both work on typed text or on a file, and
 * both can check a value that was pasted in rather than only produce one.
 * <p>
 * Every component is bound to {@link ChecksumAndMacPanelModel}, so a button reads what the user
 * entered from the model instead of out of the widgets.
 */
public class ChecksumAndMacPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** A label that belongs to a text area sits at the top of it, not in the middle */
	private static final String LABEL_OF_AN_AREA = "aligny top";

	/**
	 * The area the user types into, which takes the larger share of the height a window has spare
	 */
	private static final String INPUT_AREA = "grow, pushy 200";

	/** The area a computed value appears in, which takes the smaller share */
	private static final String OUTPUT_AREA = "grow, pushy 100";

	/** Something that belongs under the field above it rather than next to a label of its own */
	private static final String UNDER_THE_FIELD = "skip 1, growx";

	/** Everything this panel holds; every component below writes into it */
	private final ChecksumAndMacPanelModel modelObject = new ChecksumAndMacPanelModel();

	private final JMComboBox<String, ComboBoxModel<String>> cmbDigest = new JMComboBox<>(
		ChecksumSupport.DIGESTS.toArray(new String[0]));
	private final JMTextArea txtChecksumText = new JMTextArea(4, 52);
	private final JMTextField txtChecksumFile = new JMTextField(38);
	private final JMCheckBox chkChecksumUseFile = new JMCheckBox(ChecksumMessages
		.getString("checksum.and.mac.use.file", "use the file instead of the text"));
	private final JMTextArea txtChecksum = new JMTextArea(2, 52);
	private final JMTextField txtExpected = new JMTextField(52);

	/**
	 * Held as a field rather than built inline, because its enabled state follows the checkbox
	 * above it (#320)
	 */
	private final JButton btnSaveChecksum = ChecksumForms.button("btnSaveChecksum",
		ChecksumMessages.getString("checksum.and.mac.button.save.checksum", "Save checksum"),
		event -> onSaveChecksum(),
		ChecksumMessages.getString("checksum.and.mac.tooltip.checksum.save.button",
			"writes the computed checksum next to the file, in the form sha256sum -c reads"));

	private final JMComboBox<String, ComboBoxModel<String>> cmbMac = new JMComboBox<>(
		ChecksumSupport.MACS.toArray(new String[0]));
	private final JMTextArea txtMacText = new JMTextArea(4, 52);
	private final JMTextField txtMacFile = new JMTextField(38);
	private final JMCheckBox chkMacUseFile = new JMCheckBox(ChecksumMessages
		.getString("checksum.and.mac.use.file", "use the file instead of the text"));
	private final JMPasswordField pwdMacKey = new JMPasswordField(24);
	private final JMTextArea txtMac = new JMTextArea(2, 52);
	private final JMTextField txtMacExpected = new JMTextField(52);

	private final JLabel lblResult = TextAsWritten.label("");
	private final JTabbedPane tabs = new JTabbedPane();

	public ChecksumAndMacPanel()
	{
		// one layout for every tool window, so this one looks like the one next to it: labels in a
		// narrow right aligned column, fields taking the width, the tabs taking the height that is
		// left, the result line under them
		super(ToolForm.newLayout());

		lblResult.setName("lblResult");
		lblResult.setFont(lblResult.getFont().deriveFont(Font.BOLD));
		lblResult
			.setToolTipText(ChecksumMessages.getString("checksum.and.mac.tooltip.result.message",
				"what the last computation or comparison found"));
		showResult(modelObject.getResultMessage());
		tabs.setName("tabChecksum");
		// the model carries what the tool starts with into the two combo boxes when they bind
		modelObject.setDigest(ChecksumSettingsContribution.digest());
		modelObject.setMacAlgorithm(ChecksumSupport.MACS.get(0));
		tabs.addTab(ChecksumMessages.getString("checksum.and.mac.tab.checksum", "Checksum"),
			newChecksumTab());
		tabs.addTab(
			ChecksumMessages.getString("checksum.and.mac.tab.mac", "Message authentication code"),
			newMacTab());

		add(tabs, ToolForm.GROWING);
		add(lblResult, ToolForm.RESULT_LINE);
	}

	private JPanel newChecksumTab()
	{
		cmbDigest.setName("cmbDigest");
		cmbDigest.setToolTipText(ChecksumMessages.getString("checksum.and.mac.tooltip.digest",
			"the algorithm used to compute the checksum below"));
		ChecksumForms.configure(txtChecksumText, "txtChecksumText", ChecksumMessages.getString(
			"checksum.and.mac.tooltip.checksum.text",
			"the text to compute the checksum of, unless the checkbox below switches to the file"));
		ChecksumForms.configure(txtChecksumFile, "txtChecksumFile", ChecksumMessages.getString(
			"checksum.and.mac.tooltip.checksum.file",
			"the file to compute the checksum of, used instead of the text above once the checkbox below is ticked"));
		chkChecksumUseFile.setName("chkChecksumUseFile");
		chkChecksumUseFile
			.setToolTipText(ChecksumMessages.getString("checksum.and.mac.tooltip.checksum.use.file",
				"compute the checksum of the file above instead of the text"));
		ChecksumForms.configureReadOnly(txtChecksum, "txtChecksum",
			ChecksumMessages.getString("checksum.and.mac.tooltip.checksum.result",
				"the checksum computed for the text or file above, using the selected algorithm"));
		ChecksumForms.configure(txtExpected, "txtExpected", ChecksumMessages.getString(
			"checksum.and.mac.tooltip.checksum.expected",
			"the checksum to compare the computed one with - pasting one from elsewhere can select the matching algorithm above automatically, by its length"));
		bindChecksumComponents();

		JPanel panel = new JPanel(ToolForm.newLayout());
		panel.add(
			new JLabel(ChecksumMessages.getString("checksum.and.mac.label.digest", "Digest:")));
		panel.add(cmbDigest, ToolForm.FIELD);
		panel.add(new JLabel(ChecksumMessages.getString("checksum.and.mac.label.text", "Text:")),
			LABEL_OF_AN_AREA);
		panel.add(ToolForm.scrolled(txtChecksumText), INPUT_AREA);
		panel.add(new JLabel(ChecksumMessages.getString("checksum.and.mac.label.file", "File:")));
		panel.add(ChecksumForms.fileRow(txtChecksumFile, ChecksumForms.button(
			"btnBrowseChecksumFile", "...",
			event -> ChecksumForms.chooseFile(this, txtChecksumFile, modelObject.getChecksumFile(),
				ChecksumMessages.getString("checksum.and.mac.chooser.select", "Select")),
			ChecksumMessages.getString("checksum.and.mac.tooltip.browse.checksum.file",
				"choose the file to compute the checksum of"))),
			ToolForm.FIELD);
		panel.add(chkChecksumUseFile, UNDER_THE_FIELD);
		panel.add(
			new JLabel(ChecksumMessages.getString("checksum.and.mac.label.checksum", "Checksum:")),
			LABEL_OF_AN_AREA);
		panel.add(ToolForm.scrolled(txtChecksum), OUTPUT_AREA);
		panel.add(new JLabel(
			ChecksumMessages.getString("checksum.and.mac.label.compare.with", "Compare with:")));
		panel.add(txtExpected, ToolForm.FIELD);
		panel.add(ToolForm.buttons(
			ChecksumForms.button("btnChecksum",
				ChecksumMessages.getString("checksum.and.mac.button.compute", "Compute"),
				event -> onChecksum(),
				ChecksumMessages.getString("checksum.and.mac.tooltip.checksum.compute.button",
					"computes the checksum of the text or file above")),
			ChecksumForms.button("btnCompare",
				ChecksumMessages.getString("checksum.button.compare", "Compare"),
				event -> onCompare(),
				ChecksumMessages.getString("checksum.and.mac.tooltip.checksum.compare.button",
					"computes the checksum and compares it with the value above")),
			btnSaveChecksum), ToolForm.BUTTON_ROW);
		followTheUseFileCheckbox();
		return panel;
	}

	/**
	 * Switches "Save checksum" off while the panel is computing over typed text, and says in the
	 * tooltip what to do about it (#320).
	 * <p>
	 * The refusal existed and was correct; it was in the wrong place. It arrived after the user had
	 * pressed a button that was never going to work, in a result line they had to notice. A button
	 * that cannot work is off, and the tooltip is where the way out belongs.
	 */
	private void followTheUseFileCheckbox()
	{
		chkChecksumUseFile.addItemListener(event -> updateSaveChecksumButton());
		updateSaveChecksumButton();
	}

	private void updateSaveChecksumButton()
	{
		boolean impossible = ChecksumSaveDecision
			.savingIsImpossible(chkChecksumUseFile.isSelected());
		btnSaveChecksum.setEnabled(!impossible);
		btnSaveChecksum.setToolTipText(impossible
			? ChecksumMessages.getString("checksum.and.mac.tooltip.checksum.save.button.disabled",
				"a checksum file names the file it belongs to - tick 'use the file instead of the "
					+ "text' and compute, then this can be saved")
			: ChecksumMessages.getString("checksum.and.mac.tooltip.checksum.save.button",
				"writes the computed checksum next to the file, in the form sha256sum -c reads"));
	}

	private void bindChecksumComponents()
	{
		cmbDigest.setPropertyModel(LambdaModel.of(modelObject::getDigest, modelObject::setDigest));
		txtChecksumText.setPropertyModel(
			LambdaModel.of(modelObject::getChecksumText, modelObject::setChecksumText));
		txtChecksumFile.setPropertyModel(
			LambdaModel.of(modelObject::getChecksumFile, modelObject::setChecksumFile));
		chkChecksumUseFile.setPropertyModel(
			LambdaModel.of(modelObject::isChecksumOverFile, modelObject::setChecksumOverFile));
		txtChecksum
			.setPropertyModel(LambdaModel.of(modelObject::getChecksum, modelObject::setChecksum));
		txtExpected.setPropertyModel(
			LambdaModel.of(modelObject::getExpectedChecksum, modelObject::setExpectedChecksum));
	}

	private JPanel newMacTab()
	{
		cmbMac.setName("cmbMac");
		cmbMac.setToolTipText(ChecksumMessages.getString("checksum.and.mac.tooltip.mac.algorithm",
			"the message authentication code algorithm used below"));
		ChecksumForms.configure(txtMacText, "txtMacText",
			ChecksumMessages.getString("checksum.and.mac.tooltip.mac.text",
				"the text to compute the code of, unless the checkbox below switches to the file"));
		ChecksumForms.configure(txtMacFile, "txtMacFile", ChecksumMessages.getString(
			"checksum.and.mac.tooltip.mac.file",
			"the file to compute the code of, used instead of the text above once the checkbox below is ticked"));
		chkMacUseFile.setName("chkMacUseFile");
		chkMacUseFile
			.setToolTipText(ChecksumMessages.getString("checksum.and.mac.tooltip.mac.use.file",
				"compute the code of the file above instead of the text"));
		ChecksumForms.configure(pwdMacKey, "pwdMacKey", ChecksumMessages.getString(
			"checksum.and.mac.tooltip.mac.key",
			"the secret key the code is computed with - the same key is needed to verify it later"));
		ChecksumForms.configureReadOnly(txtMac, "txtMac", ChecksumMessages.getString(
			"checksum.and.mac.tooltip.mac.result",
			"the message authentication code computed for the text or file above, using the selected algorithm and key"));
		ChecksumForms.configure(txtMacExpected, "txtMacExpected", ChecksumMessages.getString(
			"checksum.and.mac.tooltip.mac.expected", "the code to compare the computed one with"));
		bindMacComponents();

		JPanel panel = new JPanel(ToolForm.newLayout());
		panel.add(new JLabel(
			ChecksumMessages.getString("checksum.and.mac.label.mac.algorithm", "Code:")));
		panel.add(cmbMac, ToolForm.FIELD);
		panel.add(new JLabel(ChecksumMessages.getString("checksum.and.mac.label.key", "Key:")));
		panel.add(pwdMacKey, ToolForm.FIELD);
		panel.add(new JLabel(ChecksumMessages.getString("checksum.and.mac.label.text", "Text:")),
			LABEL_OF_AN_AREA);
		panel.add(ToolForm.scrolled(txtMacText), INPUT_AREA);
		panel.add(new JLabel(ChecksumMessages.getString("checksum.and.mac.label.file", "File:")));
		panel.add(ChecksumForms.fileRow(txtMacFile,
			ChecksumForms.button("btnBrowseMacFile", "...",
				event -> ChecksumForms.chooseFile(this, txtMacFile, modelObject.getMacFile(),
					ChecksumMessages.getString("checksum.and.mac.chooser.select", "Select")),
				ChecksumMessages.getString("checksum.and.mac.tooltip.browse.mac.file",
					"choose the file to compute the code of"))),
			ToolForm.FIELD);
		panel.add(chkMacUseFile, UNDER_THE_FIELD);
		panel.add(new JLabel(ChecksumMessages.getString("checksum.and.mac.label.mac", "Code:")),
			LABEL_OF_AN_AREA);
		panel.add(ToolForm.scrolled(txtMac), OUTPUT_AREA);
		panel.add(new JLabel(
			ChecksumMessages.getString("checksum.and.mac.label.compare.with", "Compare with:")));
		panel.add(txtMacExpected, ToolForm.FIELD);
		panel.add(
			ToolForm.buttons(
				ChecksumForms.button("btnMac",
					ChecksumMessages.getString("checksum.and.mac.button.compute", "Compute"),
					event -> onMac(),
					ChecksumMessages.getString("checksum.and.mac.tooltip.mac.compute.button",
						"computes the message authentication code of the text or file above")),
				ChecksumForms.button("btnCompareMac",
					ChecksumMessages.getString("checksum.button.compare", "Compare"),
					event -> onCompareMac(),
					ChecksumMessages.getString("checksum.and.mac.tooltip.mac.compare.button",
						"computes the code and compares it with the value above"))),
			ToolForm.BUTTON_ROW);
		return panel;
	}

	private void bindMacComponents()
	{
		cmbMac.setPropertyModel(
			LambdaModel.of(modelObject::getMacAlgorithm, modelObject::setMacAlgorithm));
		pwdMacKey.setPropertyModel(LambdaModel.of(modelObject::getMacKey, modelObject::setMacKey));
		txtMacText
			.setPropertyModel(LambdaModel.of(modelObject::getMacText, modelObject::setMacText));
		txtMacFile
			.setPropertyModel(LambdaModel.of(modelObject::getMacFile, modelObject::setMacFile));
		chkMacUseFile.setPropertyModel(
			LambdaModel.of(modelObject::isMacOverFile, modelObject::setMacOverFile));
		txtMac.setPropertyModel(LambdaModel.of(modelObject::getMac, modelObject::setMac));
		txtMacExpected.setPropertyModel(
			LambdaModel.of(modelObject::getExpectedMac, modelObject::setExpectedMac));
	}

	private void onChecksum()
	{
		run(ChecksumMessages.getString("checksum.and.mac.result.not.computed", "not computed: {0}"),
			() -> {
				String digest = modelObject.getDigest();
				String checksum = modelObject.isChecksumOverFile()
					? ChecksumSupport.checksumOfFile(new File(modelObject.getChecksumFile().trim()),
						digest)
					: ChecksumSupport.checksumOfText(modelObject.getChecksumText(), digest);
				txtChecksum.setText(checksum);
				txtChecksum.setCaretPosition(0);
				return computedOver(digest, modelObject.isChecksumOverFile());
			});
	}

	/**
	 * Writes the computed checksum next to the file it belongs to.
	 * <p>
	 * Only for a checksum computed over a FILE: a checksum of typed text describes nothing that has
	 * a name, and a checksum file whose second column names no file cannot be checked by anything.
	 * That is a refusal with a reason rather than a disabled button, because the reason is what the
	 * user needs - the checkbox above is the thing to change.
	 */
	private void onSaveChecksum()
	{
		// the button is off in the state this first refuses, so no user reaches it. It stays for
		// the keyboard path and for a caller added later - the same argument as #269/#270
		String refusal = ChecksumSaveDecision.refusalFor(modelObject.isChecksumOverFile(),
			modelObject.getChecksum());
		if (refusal != null)
		{
			showResult(refusal);
			return;
		}
		File described = new File(modelObject.getChecksumFile().trim());
		File target = ChecksumSupport.checksumFileFor(described, modelObject.getDigest());
		if (target.exists() && !confirmOverwrite(target))
		{
			showResult(ChecksumMessages.getString("checksum.and.mac.save.cancelled",
				"nothing written - the existing checksum file was kept"));
			return;
		}
		run(ChecksumMessages.getString("checksum.and.mac.result.not.written", "not written: {0}"),
			() -> {
				File written = ChecksumSupport.writeChecksumFile(described, modelObject.getDigest(),
					modelObject.getChecksum());
				return MessageFormat.format(
					ChecksumMessages.getString("checksum.and.mac.result.written", "written: {0}"),
					written.getAbsolutePath());
			});
	}

	/**
	 * Asks before replacing a checksum file that is already there. Overwriting one silently would
	 * replace what a download was published with, and the old value is not recoverable afterwards
	 *
	 * @param target
	 *            the checksum file that already exists
	 * @return whether the user agreed to replace it
	 */
	private boolean confirmOverwrite(final File target)
	{
		int choice = OwnedDialogs.ask(this,
			ChecksumSaveDecision.overwriteQuestion(target.getName()),
			ChecksumMessages.getString("checksum.and.mac.save.overwrite.title",
				"Replace the checksum file?"),
			JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, null);
		return choice == JOptionPane.YES_OPTION;
	}

	private void onCompare()
	{
		String expected = modelObject.getExpectedChecksum();
		String suggestion = ChecksumSupport.digestByLength(expected);
		if (suggestion != null && !suggestion.equals(modelObject.getDigest()))
		{
			// a value pasted from a download page says by its length which digest made it
			cmbDigest.setSelectedItem(suggestion);
		}
		onChecksum();
		if (modelObject.getChecksum().isBlank())
		{
			return;
		}
		showResult(ChecksumSupport.matches(expected, modelObject.getChecksum())
			? ChecksumMessages.getString("checksum.and.mac.result.checksums.same",
				"the checksums are the same")
			: ChecksumMessages.getString("checksum.and.mac.result.checksums.differ",
				"the checksums are NOT the same"));
	}

	private void onMac()
	{
		run(ChecksumMessages.getString("checksum.and.mac.result.not.computed", "not computed: {0}"),
			() -> {
				String algorithm = modelObject.getMacAlgorithm();
				String key = new String(modelObject.getMacKey());
				String code = modelObject.isMacOverFile()
					? ChecksumSupport.macOfFile(new File(modelObject.getMacFile().trim()), key,
						algorithm)
					: ChecksumSupport.macOfText(modelObject.getMacText(), key, algorithm);
				txtMac.setText(code);
				txtMac.setCaretPosition(0);
				return computedOver(algorithm, modelObject.isMacOverFile());
			});
	}

	private static String computedOver(final String algorithm, final boolean overFile)
	{
		return MessageFormat.format(overFile
			? ChecksumMessages.getString("checksum.and.mac.result.over.file", "{0} over the file")
			: ChecksumMessages.getString("checksum.and.mac.result.over.text", "{0} over the text"),
			algorithm);
	}

	private void onCompareMac()
	{
		onMac();
		if (modelObject.getMac().isBlank())
		{
			return;
		}
		showResult(ChecksumSupport.matches(modelObject.getExpectedMac(), modelObject.getMac())
			? ChecksumMessages.getString("checksum.and.mac.result.codes.same",
				"the codes are the same")
			: ChecksumMessages.getString("checksum.and.mac.result.codes.differ",
				"the codes are NOT the same"));
	}

	/**
	 * The state of this panel: what is entered in both tabs, what was computed and what the panel
	 * last said about it
	 *
	 * @return the model every component of this panel is bound to
	 */
	public ChecksumAndMacPanelModel getModelObject()
	{
		return modelObject;
	}

	/** The message shown below the tabs */
	public String getResultText()
	{
		return lblResult.getText();
	}

	private void run(String refusal, ChecksumOperation operation)
	{
		try
		{
			showResult(operation.execute());
		}
		catch (Exception exception)
		{
			showResult(MessageFormat.format(refusal, ChecksumForms.message(exception)));
		}
	}

	/**
	 * Keeps the message in the model and shows it below the tabs
	 *
	 * @param resultMessage
	 *            what the panel has to say about what it did
	 */
	private void showResult(String resultMessage)
	{
		modelObject.setResultMessage(resultMessage);
		lblResult.setText(modelObject.getResultMessage());
	}

	@FunctionalInterface
	private interface ChecksumOperation
	{
		String execute() throws Exception;
	}

}
