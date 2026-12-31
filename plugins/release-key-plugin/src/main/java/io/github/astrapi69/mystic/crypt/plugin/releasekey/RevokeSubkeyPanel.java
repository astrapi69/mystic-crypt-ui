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

import java.util.Optional;

import javax.swing.ComboBoxModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.SubkeyRevoking.SubkeyRevoker;
import io.github.astrapi69.swing.model.combobox.EnumComboBoxModel;
import io.github.astrapi69.swing.model.component.JMComboBox;

/**
 * The window that revokes a subkey of a release key, because another one has taken its place or
 * because somebody else may have it (#642): the primary key is read from its offline copy, and the
 * public key with the revocation is written into a file of its own. A protected process of the
 * application works with the keys; the passphrase is asked for at the click and stays in no field
 */
public class RevokeSubkeyPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** Everything this window holds; every component below writes into it */
	private final transient RevokeSubkeyPanelModel modelObject = new RevokeSubkeyPanelModel();

	/** Revokes the subkey */
	private final transient SubkeyRevoker revoker;

	/** Asks for the passphrase */
	private final transient RevocationQuestions questions;

	/** Which release key the subkey belongs to */
	private final transient PrimaryKeyRows primaryKeyRows;

	private final JMComboBox<RevocationReason, ComboBoxModel<RevocationReason>> cmbRevocationReason = new JMComboBox<>();
	private final transient SubkeyRow subkeyRow = new SubkeyRow(this,
		LambdaModel.of(modelObject::getSubkey, modelObject::setSubkey), "RevokedSubkey",
		ReleaseKeyMessages.getString("releasekey.revoke.tooltip.subkey",
			"the subkey to revoke; none is chosen for you"));
	private final transient NewFileRow newFileRow = new NewFileRow(this,
		LambdaModel.of(modelObject::getRevokedFile, modelObject::setRevokedFile), "RevokedFile",
		SubkeyRevoking.PROPOSED_NAME,
		ReleaseKeyMessages.getString("releasekey.revoke.tooltip.new.file",
			"the new file for the public key with the revocation; a file that is there is never "
				+ "overwritten"));
	private final transient AnswerRows answerRows = new AnswerRows(this, "Revocation", 5,
		ReleaseKeyMessages.getString("releasekey.revoke.tooltip.details",
			"which subkey was revoked, or why none was, and what is to be done next"));

	/** Held as a field, because it is off while the subkey is revoked */
	private final JButton btnRevokeSubkey = ReleaseKeyForms.button("btnRevokeSubkey",
		ReleaseKeyMessages.getString("releasekey.revoke.button.revoke", "Revoke the Subkey"),
		event -> onRevoke(),
		ReleaseKeyMessages.getString("releasekey.revoke.tooltip.revoke",
			"asks for the passphrase of the primary key and writes the public key with the "
				+ "revocation"));

	/**
	 * Builds the window for a subkey another one has taken the place of, which revokes it in the
	 * hardened process of the application, and reads the configured home
	 */
	public RevokeSubkeyPanel()
	{
		this(RevocationReason.REPLACED);
	}

	/**
	 * Builds the window for one of the reasons, which can be changed in it
	 *
	 * @param reason
	 *            the reason it starts with
	 */
	RevokeSubkeyPanel(final RevocationReason reason)
	{
		this(HostKeyMaintenance.current()::revokeSubkey, new RevocationDialogs());
		cmbRevocationReason.setSelectedItem(reason);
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
		newFileRow.followThePrimaryKey(primaryKeyRows, SubkeyRevoking::proposedFileFor);
		offerTheReasons();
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

	private void offerTheReasons()
	{
		cmbRevocationReason.setName("cmbRevocationReason");
		cmbRevocationReason
			.setModel(new EnumComboBoxModel<>(RevocationReason.class, modelObject.getReason()));
		cmbRevocationReason
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.revoke.tooltip.reason",
				"decides whether what the subkey signed before still counts"));
		cmbRevocationReason
			.setPropertyModel(LambdaModel.of(modelObject::getReason, modelObject::setReason));
		cmbRevocationReason.addActionListener(event -> onReason());
	}

	private void layoutComponents()
	{
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.revoke.intro",
			"Revokes a subkey another one has taken the place of, or one somebody else may have. "
				+ "The public key with the revocation goes into a file of its own, which gpg "
				+ "--import and the key servers take; the file of the primary key and every GnuPG "
				+ "home stay as they are. A process of its own works with the keys, protected "
				+ "against other programs as far as the system allows.")),
			ToolForm.INTRO_ROW);
		primaryKeyRows.addToTheWindow();
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.revoke.label.reason", "What happened:")));
		add(cmbRevocationReason, ToolForm.FIELD);
		subkeyRow.addToTheWindow(
			ReleaseKeyMessages.getString("releasekey.revoke.label.subkey", "Subkey to revoke:"));
		newFileRow
			.addToTheWindow(ReleaseKeyMessages.getString("releasekey.revoke.tooltip.browse.new",
				"choose where the public key with the revocation is written"));
		add(ToolForm.buttons(btnRevokeSubkey), ToolForm.BUTTON_ROW);
		answerRows.addToTheWindow();
	}

	/** Reads the subkeys of the chosen release key and chooses none of them */
	private void onReadSubkeys()
	{
		offerTheSubkeys(null);
	}

	/** Reads the subkeys that can be revoked for the reason, and keeps the chosen one among them */
	private void onReason()
	{
		offerTheSubkeys(modelObject.getSubkey());
	}

	private void offerTheSubkeys(final SigningKey chosen)
	{
		SigningSubkeys subkeys = SigningSubkeys.of(
			ReleaseKeySettingsContribution.homeOf(modelObject.getGnuPgHomePath()),
			modelObject.getPrimaryKey(), modelObject.getReason());
		modelObject.setSubkeys(subkeys);
		subkeyRow.offer(subkeys.keys(), subkeys.keys().stream()
			.filter(subkey -> subkey.equals(chosen)).findFirst().orElse(null), subkeys.message());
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
		answerRows.show(report);
	}
}
