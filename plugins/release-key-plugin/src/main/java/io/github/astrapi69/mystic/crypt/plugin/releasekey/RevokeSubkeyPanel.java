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

import java.awt.Font;
import java.util.Optional;

import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.SubkeyRevoking.SubkeyRevoker;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that revokes a subkey of a release key another one has taken the place of (#642): the
 * primary key is read from its offline copy, and the public key with the revocation is written into
 * a file of its own. A protected process of the application works with the keys; the passphrase is
 * asked for at the click and stays in no field
 */
public class RevokeSubkeyPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** The label of a text area stands at its top */
	private static final String LABEL_OF_AN_AREA = "aligny top";

	/** Everything this window holds; every component below writes into it */
	private final transient RevokeSubkeyPanelModel modelObject = new RevokeSubkeyPanelModel();

	/** Revokes the subkey */
	private final transient SubkeyRevoker revoker;

	/** Asks for the passphrase */
	private final transient RevocationQuestions questions;

	/** Which release key the subkey belongs to */
	private final transient PrimaryKeyRows primaryKeyRows;

	private final JMComboBox<SigningKey, ComboBoxModel<SigningKey>> cmbReplacedSubkey = new JMComboBox<>();
	private final JLabel lblReplacedSubkeys = TextAsWritten.label(" ");
	private final JMTextField txtRevokedFile = new JMTextField(40);
	private final JLabel lblRevocationResult = TextAsWritten.label(" ");
	private final JMTextArea txtRevocationDetails = new JMTextArea(5, 40);

	/** Held as a field, because it is off while the subkey is revoked */
	private final JButton btnRevokeSubkey = ReleaseKeyForms.button("btnRevokeSubkey",
		ReleaseKeyMessages.getString("releasekey.revoke.button.revoke", "Revoke the Subkey"),
		event -> onRevoke(),
		ReleaseKeyMessages.getString("releasekey.revoke.tooltip.revoke",
			"asks for the passphrase of the primary key and writes the public key with the "
				+ "revocation"));

	/**
	 * Builds the window, which revokes the subkey in the hardened process of the application, and
	 * reads the configured home
	 */
	public RevokeSubkeyPanel()
	{
		this(HostKeyMaintenance.current()::revokeSubkey, new RevocationDialogs());
	}

	/**
	 * Builds the window and reads the configured home
	 *
	 * @param revoker
	 *            revokes the subkey
	 * @param questions
	 *            asks what the window has to know at the click
	 */
	RevokeSubkeyPanel(final SubkeyRevoker revoker, final RevocationQuestions questions)
	{
		super(ToolForm.newLayout());
		this.revoker = revoker;
		this.questions = questions;
		this.primaryKeyRows = new PrimaryKeyRows(this, modelObject, this::onReadSubkeys);
		describeComponents();
		bindComponents();
		layoutComponents();
		primaryKeyRows.read();
	}

	/**
	 * Gets what the window holds
	 *
	 * @return the model the components are bound to
	 */
	public RevokeSubkeyPanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		cmbReplacedSubkey.setName("cmbReplacedSubkey");
		cmbReplacedSubkey.setRenderer(TextAsWritten.on(new KeyChoiceRenderer()));
		cmbReplacedSubkey
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.revoke.tooltip.subkey",
				"the subkey another one has taken the place of; none is chosen for you"));
		lblReplacedSubkeys.setName("lblReplacedSubkeys");
		txtRevokedFile.setName("txtRevokedFile");
		txtRevokedFile
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.revoke.tooltip.new.file",
				"the new file for the public key with the revocation; a file that is there is "
					+ "never overwritten"));
		lblRevocationResult.setName("lblRevocationResult");
		lblRevocationResult.setFont(lblRevocationResult.getFont().deriveFont(Font.BOLD));
		txtRevocationDetails.setName("txtRevocationDetails");
		txtRevocationDetails.setEditable(false);
		txtRevocationDetails.setLineWrap(true);
		txtRevocationDetails.setWrapStyleWord(true);
		txtRevocationDetails
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.revoke.tooltip.details",
				"which subkey was revoked, or why none was, and what is to be done next"));
	}

	private void bindComponents()
	{
		cmbReplacedSubkey
			.setPropertyModel(LambdaModel.of(modelObject::getSubkey, modelObject::setSubkey));
		txtRevokedFile.setPropertyModel(
			LambdaModel.of(modelObject::getRevokedFile, modelObject::setRevokedFile));
		primaryKeyRows.proposeBesideThePrimaryKey(new ProposedFile(txtRevokedFile),
			SubkeyRevoking::proposedFileFor);
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtRevokedFile);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.revoke.intro",
			"Revokes a subkey another one has taken the place of. The public key with the "
				+ "revocation goes into a file of its own, which gpg --import and the key servers "
				+ "take; the file of the primary key and every GnuPG home stay as they are. A "
				+ "process of its own works with the keys, protected against other programs as "
				+ "far as the system allows.")),
			ToolForm.INTRO_ROW);
		primaryKeyRows.addToTheWindow();
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.revoke.label.subkey", "Replaced subkey:")));
		add(cmbReplacedSubkey, ToolForm.FIELD);
		add(lblReplacedSubkeys, ToolForm.RESULT_LINE);
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.new.file", "New file:")));
		add(txtRevokedFile, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowseRevokedFile", "...", event -> onBrowseRevokedFile(),
			ReleaseKeyMessages.getString("releasekey.revoke.tooltip.browse.new",
				"choose where the public key with the revocation is written")));
		add(ToolForm.buttons(btnRevokeSubkey), ToolForm.BUTTON_ROW);
		add(lblRevocationResult, ToolForm.RESULT_LINE);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.details", "Details:")),
			LABEL_OF_AN_AREA);
		add(ToolForm.scrolled(txtRevocationDetails), ToolForm.KEY_AREA);
	}

	private void onBrowseRevokedFile()
	{
		JFileChooser chooser = ReleaseKeyForms.fileChooser(modelObject.getRevokedFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.chooser.new", "New file"));
		if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			txtRevokedFile.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}

	/** Reads the subkeys of the chosen release key and chooses none of them */
	private void onReadSubkeys()
	{
		SigningSubkeys subkeys = SigningSubkeys.of(
			ReleaseKeySettingsContribution.homeOf(modelObject.getGnuPgHomePath()),
			modelObject.getPrimaryKey());
		modelObject.setSubkeys(subkeys);
		cmbReplacedSubkey
			.setModel(new DefaultComboBoxModel<>(subkeys.keys().toArray(SigningKey[]::new)));
		cmbReplacedSubkey.setSelectedItem(null);
		modelObject.setSubkey(null);
		lblReplacedSubkeys.setText(subkeys.message());
	}

	private void onRevoke()
	{
		RevocationTask task;
		try
		{
			task = SubkeyRevoking.taskFor(modelObject);
		}
		catch (IllegalArgumentException refusal)
		{
			show(SubkeyRevoking.notRevoked(refusal.getMessage()));
			return;
		}
		revoke(task);
	}

	private void revoke(final RevocationTask task)
	{
		Optional<char[]> passphrase = questions.passphrase(this, task);
		if (passphrase.isEmpty())
		{
			show(SubkeyRevoking.notRevoked(ReleaseKeyMessages.getString("releasekey.sign.cancelled",
				"no passphrase was given")));
			return;
		}
		KeyWork.start(btnRevokeSubkey,
			ReleaseKeyMessages.getString("releasekey.revoke.running",
				"Revoking the subkey, this takes a few seconds"),
			() -> SubkeyRevoking.revoke(task, passphrase.get(), revoker),
			SubkeyRevoking::notRevoked, this::show);
	}

	/** Keeps the report in the model and shows it below the form */
	private void show(final KeyReport report)
	{
		modelObject.setReport(report);
		lblRevocationResult.setText(report.message());
		txtRevocationDetails.setText(report.details());
		txtRevocationDetails.setCaretPosition(0);
	}
}
