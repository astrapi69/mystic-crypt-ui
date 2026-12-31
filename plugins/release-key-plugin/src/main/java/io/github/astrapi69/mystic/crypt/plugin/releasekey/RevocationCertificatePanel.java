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

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.RevocationCertificateMaking.CertificateMaker;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that makes the revocation certificate of a release key (#642, step 2 of the
 * release-key steps): the primary key is read from its offline copy, and the certificate is written
 * into a file of its own. No file is proposed beside the primary key, since the two are kept apart.
 * A protected process of the application works with the key; the passphrase is asked for at the
 * click and stays in no field
 */
public class RevocationCertificatePanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** Everything this window holds; every component below writes into it */
	private final transient RevocationCertificatePanelModel modelObject = new RevocationCertificatePanelModel();

	/** Makes the certificate */
	private final transient CertificateMaker maker;

	/** Asks for the passphrase */
	private final transient RevocationCertificateQuestions questions;

	/** Which release key gets the certificate */
	private final transient PrimaryKeyRows primaryKeyRows;

	private final JMTextField txtCertificateFile = new JMTextField(40);
	private final JLabel lblCertificateResult = TextAsWritten.label(" ");
	private final JMTextArea txtCertificateDetails = new JMTextArea(5, 40);

	/** Held as a field, because it is off while the certificate is made */
	private final JButton btnMakeCertificate = ReleaseKeyForms.button("btnMakeCertificate",
		ReleaseKeyMessages.getString("releasekey.certificate.button.make", "Make the Certificate"),
		event -> onMake(), ReleaseKeyMessages.getString("releasekey.certificate.tooltip.make",
			"asks for the passphrase of the primary key and writes the certificate"));

	/**
	 * Builds the window, which makes the certificate in the hardened process of the application,
	 * and reads the configured home
	 */
	public RevocationCertificatePanel()
	{
		this(HostKeyMaintenance.current()::makeRevocationCertificate,
			new RevocationCertificateDialogs());
	}

	/**
	 * Builds the window and reads the configured home
	 *
	 * @param maker
	 *            makes the certificate
	 * @param questions
	 *            asks what the window has to know at the click
	 */
	RevocationCertificatePanel(final CertificateMaker maker,
		final RevocationCertificateQuestions questions)
	{
		super(ToolForm.newLayout());
		this.maker = maker;
		this.questions = questions;
		this.primaryKeyRows = new PrimaryKeyRows(this, modelObject, () -> {
		});
		describeComponents();
		txtCertificateFile.setPropertyModel(
			LambdaModel.of(modelObject::getCertificateFile, modelObject::setCertificateFile));
		layoutComponents();
		primaryKeyRows.read();
	}

	/**
	 * Gets what the window holds
	 *
	 * @return the model the components are bound to
	 */
	public RevocationCertificatePanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		txtCertificateFile.setName("txtCertificateFile");
		txtCertificateFile
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.certificate.tooltip.new.file",
				"the new file for the certificate, best not on a medium that holds the key; a file "
					+ "that is there is never overwritten"));
		lblCertificateResult.setName("lblCertificateResult");
		lblCertificateResult.setFont(lblCertificateResult.getFont().deriveFont(Font.BOLD));
		txtCertificateDetails.setName("txtCertificateDetails");
		txtCertificateDetails.setEditable(false);
		txtCertificateDetails.setLineWrap(true);
		txtCertificateDetails.setWrapStyleWord(true);
		txtCertificateDetails
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.certificate.tooltip.details",
				"what the certificate is for and where it belongs, or why none was made"));
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtCertificateFile);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.certificate.intro",
			"Makes the revocation certificate of the release key, for the day its secret part is "
				+ "lost or somebody else has it. The key is not revoked by this: whoever imports "
				+ "the certificate and publishes the key does that, and it cannot be taken back. "
				+ "The file of the primary key and every GnuPG home stay as they are.")),
			ToolForm.INTRO_ROW);
		primaryKeyRows.addToTheWindow();
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.new.file", "New file:")));
		add(txtCertificateFile, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowseCertificateFile", "...",
			event -> onBrowseCertificateFile(),
			ReleaseKeyMessages.getString("releasekey.certificate.tooltip.browse.new",
				"choose where the certificate is written")));
		add(ToolForm.buttons(btnMakeCertificate), ToolForm.BUTTON_ROW);
		add(lblCertificateResult, ToolForm.RESULT_LINE);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.details", "Details:")),
			"aligny top");
		add(ToolForm.scrolled(txtCertificateDetails), ToolForm.KEY_AREA);
	}

	private void onBrowseCertificateFile()
	{
		JFileChooser chooser = ReleaseKeyForms.fileChooser(
			modelObject.getCertificateFile().isBlank()
				? RevocationCertificateMaking.PROPOSED_NAME
				: modelObject.getCertificateFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.chooser.new", "New file"));
		if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			txtCertificateFile.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}

	private void onMake()
	{
		OpenPgpRevocationCertificateRequest request;
		try
		{
			request = RevocationCertificateMaking.requestFor(modelObject);
		}
		catch (IllegalArgumentException refusal)
		{
			show(RevocationCertificateMaking.notMade(refusal.getMessage()));
			return;
		}
		make(request);
	}

	private void make(final OpenPgpRevocationCertificateRequest request)
	{
		Optional<char[]> passphrase = questions.passphrase(this, request);
		if (passphrase.isEmpty())
		{
			show(RevocationCertificateMaking.notMade(ReleaseKeyMessages
				.getString("releasekey.sign.cancelled", "no passphrase was given")));
			return;
		}
		KeyWork.start(btnMakeCertificate,
			ReleaseKeyMessages.getString("releasekey.certificate.running",
				"Making the certificate, this takes a few seconds"),
			() -> RevocationCertificateMaking.make(request, passphrase.get(), maker),
			RevocationCertificateMaking::notMade, this::show);
	}

	/** Keeps the report in the model and shows it below the form */
	private void show(final KeyReport report)
	{
		modelObject.setReport(report);
		lblCertificateResult.setText(report.message());
		txtCertificateDetails.setText(report.details());
		txtCertificateDetails.setCaretPosition(0);
	}
}
