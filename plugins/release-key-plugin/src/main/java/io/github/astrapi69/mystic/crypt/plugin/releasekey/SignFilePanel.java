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
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigner;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OverwriteDecision;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that signs a file with a key of a GnuPG home (#1447): the file, the key, and the
 * detached armored signature beside the file, as {@code gpg --armor --detach-sign} writes it. The
 * passphrase is asked for at the click, once everything else is known to be there.
 * <p>
 * The signing starts a process of its own and takes seconds, so it runs off the event dispatch
 * thread: the button is off and the result line says so until the answer is there. Every component
 * is bound to {@link SignFilePanelModel}; the signing is {@link FileSigning}'s.
 */
public class SignFilePanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	private static final Logger LOGGER = Logger.getLogger(SignFilePanel.class.getName());

	/** A label that belongs to a text area sits at the top of it, not in the middle */
	private static final String LABEL_OF_AN_AREA = "aligny top";

	/** Everything this window holds; every component below writes into it */
	private final transient SignFilePanelModel modelObject = new SignFilePanelModel();

	/** Makes the signature */
	private final transient OpenPgpSigner signer;

	/** Asks for the passphrase, and before a signature is replaced */
	private final transient SigningQuestions questions;

	private final JMTextField txtFileToSign = new JMTextField(40);
	private final JMTextField txtSignatureTarget = new JMTextField(40);
	private final JMTextField txtSigningHome = new JMTextField(40);
	private final JMComboBox<SigningKey, ComboBoxModel<SigningKey>> cmbSigningKey = new JMComboBox<>();
	private final JLabel lblSigningKeys = TextAsWritten.label(" ");
	private final JLabel lblSigningResult = TextAsWritten.label(" ");
	private final JMTextArea txtSigningDetails = new JMTextArea(5, 40);

	/** Held as a field, because it is off while a signing runs */
	private final JButton btnSign = ReleaseKeyForms.button("btnSign",
		ReleaseKeyMessages.getString("releasekey.sign.button.sign", "Sign"), event -> onSign(),
		ReleaseKeyMessages.getString("releasekey.sign.tooltip.sign",
			"asks for the passphrase of the key, signs the file and checks the signature"));

	/**
	 * Builds the window, which signs in the hardened process of the application, and reads the
	 * configured home
	 */
	public SignFilePanel()
	{
		this(HostSigner.current(), new SigningDialogs());
	}

	/**
	 * Builds the window and reads the configured home
	 *
	 * @param signer
	 *            makes the signature
	 * @param questions
	 *            asks what the window has to know at the click
	 */
	SignFilePanel(final OpenPgpSigner signer, final SigningQuestions questions)
	{
		super(ToolForm.newLayout());
		this.signer = signer;
		this.questions = questions;
		modelObject.setGnuPgHomePath(ReleaseKeySettingsContribution.gnuPgHome().toString());
		describeComponents();
		bindComponents();
		layoutComponents();
		onReadKeys();
	}

	/**
	 * Gets what the window holds
	 *
	 * @return the model the components are bound to
	 */
	public SignFilePanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		txtFileToSign.setName("txtFileToSign");
		txtFileToSign.setToolTipText(ReleaseKeyMessages.getString("releasekey.sign.tooltip.file",
			"the file to sign; it is read, never changed"));
		txtSignatureTarget.setName("txtSignatureTarget");
		txtSignatureTarget.setEditable(false);
		txtSignatureTarget
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.sign.tooltip.signature",
				"where the signature goes: beside the file, with .asc behind its name"));
		txtSigningHome.setName("txtSigningHome");
		txtSigningHome.setToolTipText(ReleaseKeyMessages.getString("releasekey.sign.tooltip.home",
			"the GnuPG home with the key that signs, for example ~/.gnupg; it is read, never "
				+ "changed"));
		cmbSigningKey.setName("cmbSigningKey");
		cmbSigningKey.setRenderer(TextAsWritten.on(new SigningKeyRenderer()));
		cmbSigningKey.setToolTipText(ReleaseKeyMessages.getString("releasekey.sign.tooltip.key",
			"the keys of the home that are marked for signing and have their secret part there"));
		lblSigningKeys.setName("lblSigningKeys");
		lblSigningResult.setName("lblSigningResult");
		lblSigningResult.setFont(lblSigningResult.getFont().deriveFont(Font.BOLD));
		txtSigningDetails.setName("txtSigningDetails");
		txtSigningDetails.setEditable(false);
		txtSigningDetails.setLineWrap(true);
		txtSigningDetails.setWrapStyleWord(true);
		txtSigningDetails
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.sign.tooltip.details",
				"which key signed, or why nothing was signed, and what was not protected"));
	}

	private void bindComponents()
	{
		txtFileToSign.setPropertyModel(LambdaModel.of(modelObject::getFile, modelObject::setFile));
		txtSignatureTarget
			.setPropertyModel(LambdaModel.of(modelObject::getSignature, modelObject::setSignature));
		txtSigningHome.setPropertyModel(
			LambdaModel.of(modelObject::getGnuPgHomePath, modelObject::setGnuPgHomePath));
		cmbSigningKey
			.setPropertyModel(LambdaModel.of(modelObject::getChosenKey, modelObject::setChosenKey));
		txtFileToSign.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(final DocumentEvent event)
			{
				showSignatureTarget();
			}

			@Override
			public void removeUpdate(final DocumentEvent event)
			{
				showSignatureTarget();
			}

			@Override
			public void changedUpdate(final DocumentEvent event)
			{
				showSignatureTarget();
			}
		});
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtFileToSign);
		ToolForm.sized(txtSignatureTarget);
		ToolForm.sized(txtSigningHome);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.sign.intro",
			"Signs a file with a key of a GnuPG home: an armored detached signature beside the "
				+ "file, which gpg --verify checks. A process of its own signs, protected against "
				+ "other programs as far as the system allows; what is not protected is named "
				+ "with the result.")),
			ToolForm.INTRO_ROW);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.file", "File:")));
		add(txtFileToSign, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowseFileToSign", "...", event -> onBrowseFile(),
			ReleaseKeyMessages.getString("releasekey.sign.tooltip.browse.file",
				"choose the file to sign")));
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.sign.label.signature", "Signature:")));
		add(txtSignatureTarget, ToolForm.FIELD);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.label.home", "GnuPG home:")));
		add(txtSigningHome, ToolForm.FIELD + ", split 3");
		add(ReleaseKeyForms.button("btnBrowseSigningHome", "...", event -> onBrowseHome(),
			ReleaseKeyMessages.getString("releasekey.tooltip.browse", "choose the GnuPG home")));
		add(ReleaseKeyForms.button("btnReadSigningKeys",
			ReleaseKeyMessages.getString("releasekey.button.read", "Read"), event -> onReadKeys(),
			ReleaseKeyMessages.getString("releasekey.sign.tooltip.read",
				"reads the signing keys of the GnuPG home again")));
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.key", "Signing key:")));
		add(cmbSigningKey, ToolForm.FIELD);
		add(lblSigningKeys, ToolForm.RESULT_LINE);
		add(ToolForm.buttons(btnSign), ToolForm.BUTTON_ROW);
		add(lblSigningResult, ToolForm.RESULT_LINE);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.details", "Details:")),
			LABEL_OF_AN_AREA);
		add(ToolForm.scrolled(txtSigningDetails), ToolForm.KEY_AREA);
	}

	private void showSignatureTarget()
	{
		String named = txtFileToSign.getText();
		txtSignatureTarget.setText(named.isBlank() ? "" : FileSigning.signatureNameOf(named));
	}

	private void onBrowseFile()
	{
		JFileChooser chooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		chooser.setDialogTitle(
			ReleaseKeyMessages.getString("releasekey.sign.chooser.title", "File to sign"));
		if (!modelObject.getFile().isBlank())
		{
			chooser.setSelectedFile(new File(modelObject.getFile()));
		}
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			txtFileToSign.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}

	private void onBrowseHome()
	{
		String before = modelObject.getGnuPgHomePath();
		ReleaseKeyForms.chooseGnuPgHome(this, txtSigningHome);
		if (!modelObject.getGnuPgHomePath().equals(before))
		{
			onReadKeys();
		}
	}

	/**
	 * Reads the signing keys of the home. A home with exactly one has it chosen; with several,
	 * nobody but the user can say which one signs
	 */
	private void onReadKeys()
	{
		SigningKeys signingKeys = SigningKeys
			.in(ReleaseKeySettingsContribution.homeOf(modelObject.getGnuPgHomePath()));
		modelObject.setSigningKeys(signingKeys);
		List<SigningKey> keys = signingKeys.keys();
		cmbSigningKey.setModel(new DefaultComboBoxModel<>(keys.toArray(SigningKey[]::new)));
		SigningKey onlyOne = keys.size() == 1 ? keys.getFirst() : null;
		cmbSigningKey.setSelectedItem(onlyOne);
		modelObject.setChosenKey(onlyOne);
		lblSigningKeys.setText(signingKeys.message());
	}

	private void onSign()
	{
		OpenPgpSigningRequest request;
		try
		{
			request = FileSigning.requestFor(modelObject.getFile(), modelObject.getGnuPgHomePath(),
				modelObject.getChosenKey());
		}
		catch (IllegalArgumentException refusal)
		{
			show(SigningReport.notSigned(refusal.getMessage()));
			return;
		}
		boolean replaces = isThere(request.signature());
		if (replaces && !questions.mayReplace(this, request.signature()))
		{
			showThatTheSignatureIsKept();
			return;
		}
		Optional<char[]> passphrase = questions.passphrase(this, request);
		if (passphrase.isEmpty())
		{
			show(SigningReport.notSigned(ReleaseKeyMessages.getString("releasekey.sign.cancelled",
				"no passphrase was given")));
			return;
		}
		// one that was made while the passphrase was typed is nothing the user agreed to replace
		if (!replaces && isThere(request.signature())
			&& !questions.mayReplace(this, request.signature()))
		{
			Arrays.fill(passphrase.get(), '\0');
			showThatTheSignatureIsKept();
			return;
		}
		btnSign.setEnabled(false);
		show(new SigningReport(false, ReleaseKeyMessages.getString("releasekey.sign.running",
			"Signing, this takes a few seconds"), ""));
		new SigningWorker(request, passphrase.get()).execute();
	}

	private static boolean isThere(final Path signature)
	{
		return OverwriteDecision.needsAnAnswer(signature.toFile());
	}

	private void showThatTheSignatureIsKept()
	{
		show(SigningReport.notSigned(ReleaseKeyMessages.getString("releasekey.sign.kept",
			"the signature that was there is kept")));
	}

	private void showFailure(final Throwable failure)
	{
		if (!(failure instanceof IOException))
		{
			LOGGER.log(Level.WARNING, "signing a file failed unexpectedly", failure);
		}
		show(SigningReport.notSigned(FileSigning.reasonOf(failure)));
	}

	/** Keeps the report in the model and shows it below the form */
	private void show(final SigningReport report)
	{
		modelObject.setReport(report);
		lblSigningResult.setText(report.message());
		txtSigningDetails.setText(report.details());
		txtSigningDetails.setCaretPosition(0);
	}

	/** Shows a key by the line it is chosen by, and nothing for no key */
	private static final class SigningKeyRenderer extends DefaultListCellRenderer
	{

		private static final long serialVersionUID = 1L;

		@Override
		public Component getListCellRendererComponent(final JList<?> list, final Object value,
			final int index, final boolean selected, final boolean focused)
		{
			String line = value instanceof SigningKey key
				? key.label(LocalDate.now(ZoneOffset.UTC))
				: ReleaseKeyMessages.getString("releasekey.sign.key.choose", "choose a key");
			return super.getListCellRendererComponent(list, line, index, selected, focused);
		}
	}

	/** The signing, off the event dispatch thread, with what was chosen when Sign was pressed */
	private final class SigningWorker extends SwingWorker<SigningReport, Void>
	{

		private final OpenPgpSigningRequest request;
		private final char[] passphrase;

		private SigningWorker(final OpenPgpSigningRequest request, final char[] passphrase)
		{
			this.request = request;
			this.passphrase = passphrase;
		}

		@Override
		protected SigningReport doInBackground() throws IOException
		{
			return FileSigning.sign(request, passphrase, signer);
		}

		@Override
		protected void done()
		{
			try
			{
				show(get());
			}
			catch (ExecutionException failed)
			{
				showFailure(failed.getCause());
			}
			catch (InterruptedException interrupted)
			{
				Thread.currentThread().interrupt();
				showFailure(interrupted);
			}
			finally
			{
				btnSign.setEnabled(true);
			}
		}
	}
}
