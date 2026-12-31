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

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.SubkeyExtending.SubkeyExtender;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that gives a subkey of a release key a later expiry (#642): the primary key is read
 * from its offline copy, and the public key with the new expiry is written into a file of its own.
 * A protected process of the application works with the keys; the passphrase is asked for at the
 * click and stays in no field
 */
public class ExtendSubkeyPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** Everything this window holds; every component below writes into it */
	private final transient ExtendSubkeyPanelModel modelObject = new ExtendSubkeyPanelModel();

	/** Extends the expiry */
	private final transient SubkeyExtender extender;

	/** Asks for the passphrase */
	private final transient ExtensionQuestions questions;

	/** Which release key the subkey belongs to */
	private final transient PrimaryKeyRows primaryKeyRows;

	private final transient SubkeyRow subkeyRow = new SubkeyRow(this,
		LambdaModel.of(modelObject::getSubkey, modelObject::setSubkey), "ExtendedSubkey",
		ReleaseKeyMessages.getString("releasekey.extend.tooltip.subkey",
			"the subkey that gets a later expiry; one that has expired already can be chosen too"));
	private final JMTextField txtNewExpiry = new JMTextField(12);
	private final transient NewFileRow newFileRow = new NewFileRow(this,
		LambdaModel.of(modelObject::getExtendedFile, modelObject::setExtendedFile), "ExtendedFile",
		SubkeyExtending.PROPOSED_NAME,
		ReleaseKeyMessages.getString("releasekey.extend.tooltip.new.file",
			"the new file for the public key with the new expiry; a file that is there is never "
				+ "overwritten"));
	private final transient AnswerRows answerRows = new AnswerRows(this, "Extension", 5,
		ReleaseKeyMessages.getString("releasekey.extend.tooltip.details",
			"which expiry was extended, or why none was, and what is to be done next"));

	/** Held as a field, because it is off while the expiry is extended */
	private final JButton btnExtendSubkey = ReleaseKeyForms.button("btnExtendSubkey",
		ReleaseKeyMessages.getString("releasekey.extend.button.extend", "Extend the Expiry"),
		event -> onExtend(),
		ReleaseKeyMessages.getString("releasekey.extend.tooltip.extend",
			"asks for the passphrase of the primary key and writes the public key with the new "
				+ "expiry"));

	/**
	 * Builds the window, which extends the expiry in the hardened process of the application, and
	 * reads the configured home
	 */
	public ExtendSubkeyPanel()
	{
		this(HostKeyMaintenance.current()::extendSubkey, new ExtensionDialogs());
	}

	/**
	 * Builds the window and reads the configured home
	 *
	 * @param extender
	 *            extends the expiry
	 * @param questions
	 *            asks what the window has to know at the click
	 */
	ExtendSubkeyPanel(final SubkeyExtender extender, final ExtensionQuestions questions)
	{
		super(ToolForm.newLayout());
		this.extender = extender;
		this.questions = questions;
		this.primaryKeyRows = new PrimaryKeyRows(this, modelObject, this::onReadSubkeys);
		modelObject.setExpires(today().plusYears(SubkeyMaking.YEARS_VALID).toString());
		describeAndBindComponents();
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
	public ExtendSubkeyPanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeAndBindComponents()
	{
		txtNewExpiry.setName("txtNewExpiry");
		txtNewExpiry
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.extend.tooltip.expires",
				"the day the subkey expires from now on, at 00:00 UTC, as year-month-day"));
		txtNewExpiry
			.setPropertyModel(LambdaModel.of(modelObject::getExpires, modelObject::setExpires));
		newFileRow.followThePrimaryKey(primaryKeyRows, SubkeyExtending::proposedFileFor);
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtNewExpiry);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.extend.intro",
			"Gives a subkey a later expiry, before it expires or afterwards. It stays the same "
				+ "key. The public key with the new expiry goes into a file of its own, which gpg "
				+ "--import and the key servers take; the file of the primary key and every GnuPG "
				+ "home stay as they are. A process of its own works with the keys, protected "
				+ "against other programs as far as the system allows.")),
			ToolForm.INTRO_ROW);
		primaryKeyRows.addToTheWindow();
		subkeyRow.addToTheWindow(
			ReleaseKeyMessages.getString("releasekey.extend.label.subkey", "Subkey:"));
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.extend.label.expires", "New expiry:")));
		add(txtNewExpiry, ToolForm.FIELD);
		newFileRow
			.addToTheWindow(ReleaseKeyMessages.getString("releasekey.extend.tooltip.browse.new",
				"choose where the public key with the new expiry is written"));
		add(ToolForm.buttons(btnExtendSubkey), ToolForm.BUTTON_ROW);
		answerRows.addToTheWindow();
	}

	/** Reads the subkeys of the chosen release key and starts with the only one there is, if any */
	private void onReadSubkeys()
	{
		ExtendableSubkeys subkeys = ExtendableSubkeys.of(
			ReleaseKeySettingsContribution.homeOf(modelObject.getGnuPgHomePath()),
			modelObject.getPrimaryKey());
		modelObject.setSubkeys(subkeys);
		subkeyRow.offer(subkeys.keys(), subkeys.preferred(), subkeys.message());
	}

	private void onExtend()
	{
		ExtensionTask task;
		try
		{
			task = SubkeyExtending.taskFor(modelObject, today());
		}
		catch (IllegalArgumentException refusal)
		{
			show(SubkeyExtending.notExtended(refusal.getMessage()));
			return;
		}
		extend(task);
	}

	private void extend(final ExtensionTask task)
	{
		Optional<char[]> passphrase = questions.passphrase(this, task);
		if (passphrase.isEmpty())
		{
			show(SubkeyExtending.notExtended(ReleaseKeyMessages
				.getString("releasekey.sign.cancelled", "no passphrase was given")));
			return;
		}
		KeyWork.start(btnExtendSubkey,
			ReleaseKeyMessages.getString("releasekey.extend.running",
				"Extending the expiry, this takes a few seconds"),
			() -> SubkeyExtending.extend(task, passphrase.get(), extender),
			SubkeyExtending::notExtended, this::show);
	}

	/** Keeps the report in the model and shows it below the form */
	private void show(final KeyReport report)
	{
		modelObject.setReport(report);
		answerRows.show(report);
	}
}
