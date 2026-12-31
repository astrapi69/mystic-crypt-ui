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
import java.io.IOException;
import java.text.MessageFormat;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.text.PrintableText;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that checks a detached OpenPGP signature over a file (#1257): the file, its signature,
 * the public key of the signer or a KEYS file, and optionally the fingerprint the signer published.
 * The answer names the key that signed, never says it is to be trusted, and compares it with the
 * expected fingerprint when one is given.
 * <p>
 * The check reads files that can be large, so it runs off the event dispatch thread: the button is
 * off and the result line says so until the answer is there. Every component is bound to
 * {@link SignatureCheckPanelModel}; the check is {@link SignatureCheckSupport}'s.
 */
public class SignatureCheckPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	private static final Logger LOGGER = Logger.getLogger(SignatureCheckPanel.class.getName());

	/** A label that belongs to a text area sits at the top of it, not in the middle */
	private static final String LABEL_OF_AN_AREA = "aligny top";

	/** Everything this panel holds; every component below writes into it */
	private final SignatureCheckPanelModel modelObject = new SignatureCheckPanelModel();

	private final JMTextField txtSignedFile = new JMTextField(38);
	private final JMTextField txtSignatureFile = new JMTextField(38);
	private final JMTextField txtKeyFile = new JMTextField(38);
	private final JMTextField txtExpectedFingerprint = new JMTextField(52);
	private final JMTextArea txtSigner = new JMTextArea(7, 52);
	private final JLabel lblSignatureResult = TextAsWritten.label("");

	/** Held as a field, because it is off while a check runs */
	private final JButton btnVerifySignature = ChecksumForms.button("btnVerifySignature",
		ChecksumMessages.getString("checksum.signature.button.verify", "Verify"),
		event -> onVerify(), ChecksumMessages.getString("checksum.signature.tooltip.verify",
			"checks whether one of the given keys made the signature over this file"));

	/**
	 * Builds the window with empty fields
	 */
	public SignatureCheckPanel()
	{
		super(ToolForm.newLayout());
		configureComponents();
		bindComponents();
		layOutComponents();
		showResult(modelObject.getResultMessage());
	}

	private void configureComponents()
	{
		ChecksumForms.configure(txtSignedFile, "txtSignedFile",
			ChecksumMessages.getString("checksum.signature.tooltip.file",
				"the file that was signed, for example a downloaded release"));
		ChecksumForms.configure(txtSignatureFile, "txtSignatureFile", ChecksumMessages.getString(
			"checksum.signature.tooltip.signature",
			"the detached signature of the file, an .asc or a .sig; left empty, the one beside the file is taken"));
		ChecksumForms.configure(txtKeyFile, "txtKeyFile", ChecksumMessages.getString(
			"checksum.signature.tooltip.key",
			"the public key of the signer, or a KEYS file with the keys of several signers; never a secret key"));
		ChecksumForms.configure(txtExpectedFingerprint, "txtExpectedFingerprint",
			ChecksumMessages.getString("checksum.signature.tooltip.fingerprint",
				"the fingerprint the signer published, 40 or 64 hexadecimal digits; when it is given, the answer says whether the key that signed has it"));
		ChecksumForms.configureReadOnly(txtSigner, "txtSigner", ChecksumMessages.getString(
			"checksum.signature.tooltip.signer",
			"the key that made the signature: its fingerprints and user IDs, the time the signature states and what it covers"));
		lblSignatureResult.setName("lblSignatureResult");
		lblSignatureResult.setFont(lblSignatureResult.getFont().deriveFont(Font.BOLD));
		lblSignatureResult.setToolTipText(ChecksumMessages
			.getString("checksum.signature.tooltip.result", "what the last check found"));
	}

	private void bindComponents()
	{
		txtSignedFile.setPropertyModel(
			LambdaModel.of(modelObject::getSignedFile, modelObject::setSignedFile));
		txtSignatureFile.setPropertyModel(
			LambdaModel.of(modelObject::getSignatureFile, modelObject::setSignatureFile));
		txtKeyFile
			.setPropertyModel(LambdaModel.of(modelObject::getKeyFile, modelObject::setKeyFile));
		txtExpectedFingerprint.setPropertyModel(LambdaModel.of(modelObject::getExpectedFingerprint,
			modelObject::setExpectedFingerprint));
		txtSigner.setPropertyModel(LambdaModel.of(modelObject::getSigner, modelObject::setSigner));
	}

	private void layOutComponents()
	{
		add(ToolForm.intro(ChecksumMessages.getString("checksum.signature.intro",
			"Checks a detached OpenPGP signature, as releases are published with one. Valid means the file was signed by one of the given keys. Whether a key belongs to the person it names is not something a signature can say: compare its fingerprint with the one the signer published.")),
			ToolForm.INTRO_ROW);
		add(new JLabel(ChecksumMessages.getString("checksum.signature.label.file", "File:")));
		add(ChecksumForms.fileRow(txtSignedFile, browseButton("btnBrowseSignedFile", txtSignedFile,
			modelObject::getSignedFile, ChecksumMessages.getString(
				"checksum.signature.tooltip.browse.file", "choose the file that was signed"))),
			ToolForm.FIELD);
		add(new JLabel(
			ChecksumMessages.getString("checksum.signature.label.signature", "Signature:")));
		add(ChecksumForms.fileRow(txtSignatureFile,
			browseButton("btnBrowseSignatureFile", txtSignatureFile, modelObject::getSignatureFile,
				ChecksumMessages.getString("checksum.signature.tooltip.browse.signature",
					"choose the signature, an .asc or a .sig"))),
			ToolForm.FIELD);
		add(new JLabel(ChecksumMessages.getString("checksum.signature.label.key", "Public key:")));
		add(ChecksumForms.fileRow(txtKeyFile,
			browseButton("btnBrowseKeyFile", txtKeyFile, modelObject::getKeyFile,
				ChecksumMessages.getString("checksum.signature.tooltip.browse.key",
					"choose the public key of the signer, or a KEYS file"))),
			ToolForm.FIELD);
		add(new JLabel(ChecksumMessages.getString("checksum.signature.label.fingerprint",
			"Expected fingerprint:")));
		add(txtExpectedFingerprint, ToolForm.FIELD);
		add(ToolForm.buttons(btnVerifySignature), ToolForm.BUTTON_ROW);
		add(new JLabel(ChecksumMessages.getString("checksum.signature.label.signer", "Signer:")),
			LABEL_OF_AN_AREA);
		add(ToolForm.scrolled(txtSigner), ToolForm.KEY_AREA);
		add(lblSignatureResult, ToolForm.RESULT_LINE);
	}

	private JButton browseButton(final String name, final JTextField target,
		final java.util.function.Supplier<String> currentPath, final String tooltip)
	{
		return ChecksumForms.button(name,
			ChecksumMessages.getString("checksum.signature.button.browse", "..."),
			event -> ChecksumForms.chooseFile(this, target, currentPath.get(),
				ChecksumMessages.getString("checksum.signature.chooser.select", "Select")),
			tooltip);
	}

	private void onVerify()
	{
		btnVerifySignature.setEnabled(false);
		showResult(
			ChecksumMessages.getString("checksum.signature.checking", "checking the signature"));
		new CheckWorker(modelObject.getSignedFile(), modelObject.getSignatureFile(),
			modelObject.getKeyFile(), modelObject.getExpectedFingerprint()).execute();
	}

	private void showAnswer(final SignatureCheckAnswer answer)
	{
		txtSignatureFile.setText(answer.signature().toString());
		showSigner(answer.details());
		showResult(answer.verdict());
	}

	private void showNotChecked(final Throwable failure)
	{
		if (!(failure instanceof IOException || failure instanceof IllegalArgumentException))
		{
			LOGGER.log(Level.WARNING, "the signature check failed unexpectedly", failure);
		}
		showSigner("");
		showResult(MessageFormat.format(
			ChecksumMessages.getString("checksum.signature.not.checked", "not checked: {0}"),
			PrintableText.neutralize(ChecksumForms.message(failure))));
	}

	private void showSigner(final String signer)
	{
		txtSigner.setText(signer);
		txtSigner.setCaretPosition(0);
	}

	/**
	 * Keeps the message in the model and shows it below the form
	 *
	 * @param resultMessage
	 *            what the panel has to say about the check
	 */
	private void showResult(final String resultMessage)
	{
		modelObject.setResultMessage(resultMessage);
		lblSignatureResult.setText(modelObject.getResultMessage());
	}

	/**
	 * The state of this panel: what is entered, the signer the last check found and what the panel
	 * last said
	 *
	 * @return the model every component of this panel is bound to
	 */
	public SignatureCheckPanelModel getModelObject()
	{
		return modelObject;
	}

	/**
	 * The message shown below the form
	 *
	 * @return the text of the result line
	 */
	public String getResultText()
	{
		return lblSignatureResult.getText();
	}

	/** The check, off the event dispatch thread, with what was entered when Verify was pressed */
	private final class CheckWorker extends SwingWorker<SignatureCheckAnswer, Void>
	{

		private final String signedFile;
		private final String signatureFile;
		private final String keyFile;
		private final String expectedFingerprint;

		private CheckWorker(final String signedFile, final String signatureFile,
			final String keyFile, final String expectedFingerprint)
		{
			this.signedFile = signedFile;
			this.signatureFile = signatureFile;
			this.keyFile = keyFile;
			this.expectedFingerprint = expectedFingerprint;
		}

		@Override
		protected SignatureCheckAnswer doInBackground() throws IOException
		{
			return SignatureCheckSupport.check(signedFile, signatureFile, keyFile,
				expectedFingerprint);
		}

		@Override
		protected void done()
		{
			try
			{
				showAnswer(get());
			}
			catch (ExecutionException failed)
			{
				showNotChecked(failed.getCause());
			}
			catch (InterruptedException interrupted)
			{
				Thread.currentThread().interrupt();
				showNotChecked(interrupted);
			}
			finally
			{
				btnVerifySignature.setEnabled(true);
			}
		}
	}
}
