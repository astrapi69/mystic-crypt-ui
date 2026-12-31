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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.awt.Component;
import java.awt.Font;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;

import javax.swing.ComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.SubkeyMaking.SubkeyMaker;
import io.github.astrapi69.swing.model.combobox.EnumComboBoxModel;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that makes a new signing subkey for a release key (#642, step 3 of the release-key
 * steps): the primary key is read from its offline copy, and the subkey is written into a file of
 * its own. A protected process of the application works with the keys; the passphrase is asked for
 * at the click and stays in no field
 */
public class NewSubkeyPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** The label of a text area stands at its top */
	private static final String LABEL_OF_AN_AREA = "aligny top";

	/** Everything this window holds; every component below writes into it */
	private final transient NewSubkeyPanelModel modelObject = new NewSubkeyPanelModel();

	/** Makes the subkey */
	private final transient SubkeyMaker maker;

	/** Asks for the passphrase */
	private final transient SubkeyQuestions questions;

	/** Which release key gets the subkey */
	private final transient PrimaryKeyRows primaryKeyRows;

	private final JMComboBox<Algorithm, ComboBoxModel<Algorithm>> cmbSubkeyAlgorithm = new JMComboBox<>();
	private final JMTextField txtSubkeyExpires = new JMTextField(12);
	private final JMTextField txtSubkeyFile = new JMTextField(40);
	private final JLabel lblSubkeyResult = TextAsWritten.label(" ");
	private final JMTextArea txtSubkeyDetails = new JMTextArea(5, 40);

	/** Held as a field, because it is off while the subkey is made */
	private final JButton btnMakeSubkey = ReleaseKeyForms.button("btnMakeSubkey",
		ReleaseKeyMessages.getString("releasekey.subkey.button.make", "Make the Subkey"),
		event -> onMake(), ReleaseKeyMessages.getString("releasekey.subkey.tooltip.make",
			"asks for the passphrase of the primary key and writes the new subkey"));

	/**
	 * Builds the window, which makes the subkey in the hardened process of the application, and
	 * reads the configured home
	 */
	public NewSubkeyPanel()
	{
		this(HostKeyMaintenance.current()::makeSigningSubkey, new SubkeyDialogs());
	}

	/**
	 * Builds the window and reads the configured home
	 *
	 * @param maker
	 *            makes the subkey
	 * @param questions
	 *            asks what the window has to know at the click
	 */
	NewSubkeyPanel(final SubkeyMaker maker, final SubkeyQuestions questions)
	{
		super(ToolForm.newLayout());
		this.maker = maker;
		this.questions = questions;
		this.primaryKeyRows = new PrimaryKeyRows(this, modelObject, () -> {
		});
		modelObject.setExpires(today().plusYears(SubkeyMaking.YEARS_VALID).toString());
		describeComponents();
		bindComponents();
		layoutComponents();
		primaryKeyRows.read();
	}

	private static LocalDate today()
	{
		return LocalDate.now(ZoneOffset.UTC);
	}

	/**
	 * Gets what the window holds
	 *
	 * @return the model the components are bound to
	 */
	public NewSubkeyPanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		describeTheSubkey();
		describeTheAnswer();
	}

	private void describeTheSubkey()
	{
		cmbSubkeyAlgorithm.setName("cmbSubkeyAlgorithm");
		cmbSubkeyAlgorithm.setModel(new EnumComboBoxModel<>(Algorithm.class, Algorithm.RSA4096));
		cmbSubkeyAlgorithm.setRenderer(new AlgorithmRenderer());
		cmbSubkeyAlgorithm
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.algorithm",
				"rsa4096 is read by every OpenPGP program; ed25519 makes short signatures"));
		txtSubkeyExpires.setName("txtSubkeyExpires");
		txtSubkeyExpires
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.expires",
				"the day the subkey expires, at 00:00 UTC, as year-month-day"));
		txtSubkeyFile.setName("txtSubkeyFile");
		txtSubkeyFile
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.new.file",
				"the new file for the subkey, readable for you alone; a file that is there is "
					+ "never overwritten"));
	}

	private void describeTheAnswer()
	{
		lblSubkeyResult.setName("lblSubkeyResult");
		lblSubkeyResult.setFont(lblSubkeyResult.getFont().deriveFont(Font.BOLD));
		txtSubkeyDetails.setName("txtSubkeyDetails");
		txtSubkeyDetails.setEditable(false);
		txtSubkeyDetails.setLineWrap(true);
		txtSubkeyDetails.setWrapStyleWord(true);
		txtSubkeyDetails
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.details",
				"which subkey was made, or why none was, and what you should know beside it"));
	}

	private void bindComponents()
	{
		cmbSubkeyAlgorithm
			.setPropertyModel(LambdaModel.of(modelObject::getAlgorithm, modelObject::setAlgorithm));
		txtSubkeyExpires
			.setPropertyModel(LambdaModel.of(modelObject::getExpires, modelObject::setExpires));
		txtSubkeyFile.setPropertyModel(
			LambdaModel.of(modelObject::getSubkeyFile, modelObject::setSubkeyFile));
		primaryKeyRows.proposeBesideThePrimaryKey(new ProposedFile(txtSubkeyFile),
			SubkeyMaking::proposedFileFor);
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtSubkeyExpires);
		ToolForm.sized(txtSubkeyFile);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.subkey.intro",
			"Makes a new subkey that signs and binds it to the primary key. The subkey goes into a "
				+ "file of its own, which gpg --import takes; the file of the primary key and "
				+ "every GnuPG home stay as they are. A process of its own works with the keys, "
				+ "protected against other programs as far as the system allows.")),
			ToolForm.INTRO_ROW);
		primaryKeyRows.addToTheWindow();
		layoutTheSubkey();
		add(ToolForm.buttons(btnMakeSubkey), ToolForm.BUTTON_ROW);
		add(lblSubkeyResult, ToolForm.RESULT_LINE);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.details", "Details:")),
			LABEL_OF_AN_AREA);
		add(ToolForm.scrolled(txtSubkeyDetails), ToolForm.KEY_AREA);
	}

	private void layoutTheSubkey()
	{
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.algorithm", "Algorithm:")));
		add(cmbSubkeyAlgorithm, ToolForm.FIELD);
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.expires", "Expires:")));
		add(txtSubkeyExpires, ToolForm.FIELD);
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.new.file", "New file:")));
		add(txtSubkeyFile, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowseSubkeyFile", "...", event -> onBrowseSubkeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.tooltip.browse.new",
				"choose where the subkey is written")));
	}

	private void onBrowseSubkeyFile()
	{
		JFileChooser chooser = ReleaseKeyForms.fileChooser(modelObject.getSubkeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.chooser.new", "New file"));
		if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			txtSubkeyFile.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}

	private void onMake()
	{
		OpenPgpSubkeyRequest request;
		try
		{
			request = SubkeyMaking.requestFor(modelObject, today());
		}
		catch (IllegalArgumentException refusal)
		{
			show(SubkeyMaking.notMade(refusal.getMessage()));
			return;
		}
		make(request);
	}

	private void make(final OpenPgpSubkeyRequest request)
	{
		Optional<char[]> passphrase = questions.passphrase(this, request);
		if (passphrase.isEmpty())
		{
			show(SubkeyMaking.notMade(ReleaseKeyMessages.getString("releasekey.sign.cancelled",
				"no passphrase was given")));
			return;
		}
		KeyWork.start(btnMakeSubkey,
			ReleaseKeyMessages.getString("releasekey.subkey.running",
				"Making the subkey, this takes a few seconds"),
			() -> SubkeyMaking.make(request, passphrase.get(), maker), SubkeyMaking::notMade,
			this::show);
	}

	/** Keeps the report in the model and shows it below the form */
	private void show(final KeyReport report)
	{
		modelObject.setReport(report);
		lblSubkeyResult.setText(report.message());
		txtSubkeyDetails.setText(report.details());
		txtSubkeyDetails.setCaretPosition(0);
	}

	/** Shows an algorithm in the words of gpg and of the command line */
	private static final class AlgorithmRenderer extends DefaultListCellRenderer
	{

		private static final long serialVersionUID = 1L;

		@Override
		public Component getListCellRendererComponent(final JList<?> list, final Object algorithm,
			final int index, final boolean selected, final boolean focused)
		{
			return super.getListCellRendererComponent(list,
				String.valueOf(algorithm).toLowerCase(Locale.ROOT), index, selected, focused);
		}
	}
}
