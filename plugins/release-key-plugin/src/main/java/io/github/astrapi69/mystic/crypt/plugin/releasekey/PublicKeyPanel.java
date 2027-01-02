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
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that brings the public key of a release key to others (#642): it writes it into a
 * file, sends it to the key servers, and says whether what they hand out is the key as it is here
 */
public class PublicKeyPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** The label of a text area stands at its top */
	private static final String LABEL_OF_AN_AREA = "aligny top";

	/** Everything this window holds; every component below writes into it */
	private final transient PublicKeyPanelModel modelObject = new PublicKeyPanelModel();

	/** Asks before anything is published */
	private final transient PublishingQuestions questions;

	/** Which release key is published */
	private final transient ReleaseKeyRows releaseKeyRows;

	private final JMTextField txtPublicKeyFile = new JMTextField(40);
	private final JLabel lblPublishingResult = TextAsWritten.label(" ");
	private final JMTextArea txtPublishingDetails = new JMTextArea(8, 40);

	private final JButton btnWritePublicKey = ReleaseKeyForms.button("btnWritePublicKey",
		ReleaseKeyMessages.getString("releasekey.publish.button.write", "Write the File"),
		event -> onWrite(), ReleaseKeyMessages.getString("releasekey.publish.tooltip.write",
			"writes the public key into the new file, as gpg --armor --export does"));

	private final JButton btnComparePublicKey = ReleaseKeyForms.button("btnComparePublicKey",
		ReleaseKeyMessages
			.getString("releasekey.publish.button.compare", "Compare with the Key Servers"),
		event -> onCompare(),
		ReleaseKeyMessages.getString("releasekey.publish.tooltip.compare",
			"asks the key servers for the key and says what differs; nothing is sent but its "
				+ "fingerprint"));

	private final JButton btnPublishPublicKey = ReleaseKeyForms.button("btnPublishPublicKey",
		ReleaseKeyMessages
			.getString("releasekey.publish.button.publish", "Publish on the Key Servers"),
		event -> onPublish(),
		ReleaseKeyMessages.getString("releasekey.publish.tooltip.publish",
			"asks first, then sends the public key to the key servers and compares what they hand "
				+ "out afterwards"));

	/** Off while one of them is at work */
	private final transient List<JButton> buttonsThatWork = List.of(btnWritePublicKey,
		btnComparePublicKey, btnPublishPublicKey);

	/** Builds the window and reads the configured home */
	public PublicKeyPanel()
	{
		this(new PublishingDialogs());
	}

	/**
	 * Builds the window and reads the configured home
	 *
	 * @param questions
	 *            asks before anything is published
	 */
	PublicKeyPanel(final PublishingQuestions questions)
	{
		super(ToolForm.newLayout());
		this.questions = questions;
		this.releaseKeyRows = new ReleaseKeyRows(this, modelObject, () -> {
			// another key changes nothing else in this window
		});
		describeComponents();
		txtPublicKeyFile.setPropertyModel(
			LambdaModel.of(modelObject::getPublicKeyFile, modelObject::setPublicKeyFile));
		layoutComponents();
		releaseKeyRows.read();
	}

	/**
	 * Gets what the window holds
	 *
	 * @return the model the components are bound to
	 */
	public PublicKeyPanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		txtPublicKeyFile.setName("txtPublicKeyFile");
		txtPublicKeyFile
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.publish.tooltip.new.file",
				"the new file for the public key, on an offline medium for one; a file that is "
					+ "there is never overwritten"));
		lblPublishingResult.setName("lblPublishingResult");
		lblPublishingResult.setFont(lblPublishingResult.getFont().deriveFont(Font.BOLD));
		txtPublishingDetails.setName("txtPublishingDetails");
		txtPublishingDetails.setEditable(false);
		txtPublishingDetails.setLineWrap(true);
		txtPublishingDetails.setWrapStyleWord(true);
		txtPublishingDetails
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.publish.tooltip.details",
				"what each key server did and what it hands out, and what is to be done next"));
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtPublicKeyFile);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.publish.intro",
			"Whoever checks a signature has the public key as a key server hands it out. A new "
				+ "subkey, another expiry and a revocation count for them once they are "
				+ "published. The key is read from the GnuPG home, nothing secret is read, and "
				+ "the key servers stand in the settings of this plugin.")),
			ToolForm.INTRO_ROW);
		releaseKeyRows.addToTheWindow();
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.new.file", "New file:")));
		add(txtPublicKeyFile, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowsePublicKeyFile", "...",
			event -> onBrowsePublicKeyFile(),
			ReleaseKeyMessages.getString("releasekey.publish.tooltip.browse.new",
				"choose where the public key is written")));
		add(ToolForm.buttons(btnWritePublicKey, btnComparePublicKey, btnPublishPublicKey),
			ToolForm.BUTTON_ROW);
		add(lblPublishingResult, ToolForm.RESULT_LINE);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.details", "Details:")),
			LABEL_OF_AN_AREA);
		add(ToolForm.scrolled(txtPublishingDetails), ToolForm.KEY_AREA);
	}

	private void onBrowsePublicKeyFile()
	{
		JFileChooser chooser = ReleaseKeyForms.fileChooser(
			modelObject.getPublicKeyFile().isBlank()
				? PublicKeyPublishing.PROPOSED_NAME
				: modelObject.getPublicKeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.chooser.new", "New file"));
		if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			txtPublicKeyFile.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}

	private void onWrite()
	{
		unlessRefused(key -> {
			Path file = PublicKeyPublishing.newFileIn(modelObject);
			start(ReleaseKeyMessages.getString("releasekey.publish.running.write",
				"Writing the public key"), () -> PublicKeyPublishing.write(key, file));
		});
	}

	private void onCompare()
	{
		unlessRefused(key -> {
			List<KeyServer> servers = PublicKeyPublishing.servers();
			start(askingTheServers(), () -> PublicKeyPublishing.compare(key, servers));
		});
	}

	private void onPublish()
	{
		unlessRefused(key -> {
			List<KeyServer> servers = PublicKeyPublishing.servers();
			if (questions.mayPublish(this, key, servers))
			{
				start(askingTheServers(), () -> PublicKeyPublishing.publish(key, servers));
			}
			else
			{
				show(PublicKeyPublishing.nothingDone(ReleaseKeyMessages
					.getString("releasekey.publish.cancelled", "the key was not to be published")));
			}
		});
	}

	private static String askingTheServers()
	{
		return ReleaseKeyMessages.getString("releasekey.publish.running.servers",
			"Asking the key servers, this can take a minute");
	}

	/** What a click does with the chosen key */
	@FunctionalInterface
	private interface KeyClick
	{

		void with(ChosenPublicKey key);
	}

	/** Reads the chosen key and goes on with it, or shows why that is not possible */
	private void unlessRefused(final KeyClick click)
	{
		try
		{
			click.with(PublicKeyPublishing.chosenIn(modelObject));
		}
		catch (IllegalArgumentException | IOException refusal)
		{
			show(PublicKeyPublishing.nothingDone(KeyAnswerText.reasonOf(refusal)));
		}
	}

	private void start(final String goingOn, final KeyWork.KeyStep step)
	{
		KeyWork.start(buttonsThatWork, goingOn, step, PublicKeyPublishing::nothingDone, this::show);
	}

	/** Keeps the report in the model and shows it below the form */
	private void show(final KeyReport report)
	{
		modelObject.setReport(report);
		lblPublishingResult.setText(report.message());
		txtPublishingDetails.setText(report.details());
		txtPublishingDetails.setCaretPosition(0);
	}
}
