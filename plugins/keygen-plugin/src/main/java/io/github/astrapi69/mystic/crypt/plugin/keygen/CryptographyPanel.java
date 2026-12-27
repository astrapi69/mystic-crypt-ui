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
package io.github.astrapi69.mystic.crypt.plugin.keygen;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.logging.Level;

import javax.swing.*;

import io.github.astrapi69.crypt.api.key.KeyFileFormat;
import io.github.astrapi69.crypt.api.key.KeySize;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.panel.certificate.NewCertificateInfoPanel;
import io.github.astrapi69.mystic.crypt.ui.form.TextAsWritten;
import io.github.astrapi69.mystic.crypt.ui.form.ToolForm;
import io.github.astrapi69.mystic.crypt.ui.screen.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.ui.screen.ScreenPlacement;
import io.github.astrapi69.mystic.crypt.wizard.model.CertificateInfoModel;
import io.github.astrapi69.mystic.crypt.write.DataClass;
import io.github.astrapi69.mystic.crypt.write.OverwriteConfirmation;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.dialog.factory.JDialogFactory;
import io.github.astrapi69.swing.listener.RequestFocusListener;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMTextArea;
import lombok.Getter;
import lombok.extern.java.Log;

/**
 * The class {@link CryptographyPanel} can generate private and public keys and save them to files.
 */
@Getter
@Log
public class CryptographyPanel extends BasePanel<GenerateKeysModelBean>
{

	/**
	 * The Constant serialVersionUID.
	 */
	private static final long serialVersionUID = 1L;

	/**
	 * The smallest width in pixels a key area keeps when the window is narrower than this panel
	 * wants. It belongs on the scroll pane around the text area, because a text area on its own
	 * reports a minimum width of nearly zero and would collapse instead of shrinking.
	 */
	private static final int MINIMUM_KEY_AREA_WIDTH = 180;

	/**
	 * The smallest height in pixels a key area keeps when the window is shorter than this panel
	 * wants.
	 */
	private static final int MINIMUM_KEY_AREA_HEIGHT = 120;

	/**
	 * The width of a key area in characters. A PEM line is 64 characters wide, so a key area that
	 * asks for this many columns shows a key line unwrapped at the size this panel prefers.
	 */
	private static final int KEY_AREA_COLUMNS = 64;

	/** The number of key lines a key area shows before it scrolls */
	private static final int KEY_AREA_ROWS = 5;

	/**
	 * What the three key save buttons say while there is no key pair: pressed before Generate, they
	 * emptied the file chosen for them (#882)
	 */
	static final String NOTHING_TO_SAVE_YET = KeygenMessages.getString(
		"keygen.save.unavailable.reason",
		"There is no key pair to save yet. Press Generate first.");

	/** What the save buttons say while they can be used, kept to give it back after the reason */
	private String savePrivateKeyTooltip;

	private String savePrivateKeyWithPasswordTooltip;

	private String savePublicKeyTooltip;

	/**
	 * The btn clear.
	 */
	private JButton btnClear;

	/**
	 * The btn generate.
	 */
	private JButton btnGenerate;

	/**
	 * The btn save private key.
	 */
	private JButton btnSavePrivateKey;

	private JButton btnSavePrivKeyWithPw;

	private JButton btnSaveCertificate;
	/**
	 * The btn save public key.
	 */
	private JButton btnSavePublicKey;

	/**
	 * Says why "Save certificate..." is out of reach, visibly - a disabled button that only
	 * explains itself on hover reads as broken until someone thinks to hover it (#189)
	 */
	private JLabel lblCertificateReason;

	/**
	 * The cmb key size.
	 */
	private JMComboBox<KeySize, ?> cmbKeySize;

	/**
	 * The lbl key size.
	 */
	private JLabel lblKeySize;

	/**
	 * The lbl private key.
	 */
	private JLabel lblPrivateKey;

	/**
	 * The lbl public key.
	 */
	private JLabel lblPublicKey;

	/**
	 * The scp private key.
	 */
	private JScrollPane scpPrivateKey;

	/**
	 * The scp public key.
	 */
	private JScrollPane scpPublicKey;

	/**
	 * The txt private key.
	 */
	private JMTextArea txtPrivateKey;

	/**
	 * The txt public key.
	 */
	private JMTextArea txtPublicKey;

	/**
	 * Instantiates a new {@link CryptographyPanel}.
	 */
	public CryptographyPanel()
	{
		this(BaseModel.of(GenerateKeysModelBean.builder().build()));
	}

	public CryptographyPanel(final IModel<GenerateKeysModelBean> model)
	{
		super(model);
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on change key
	 * size.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onChangeKeySize(final ActionEvent actionEvent)
	{
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on clear.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onClear(final ActionEvent actionEvent)
	{
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on generate.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onGenerate(final ActionEvent actionEvent)
	{
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();

		scpPrivateKey = new JScrollPane();
		txtPrivateKey = new JMTextArea();
		cmbKeySize = new JMComboBox<>(KeygenSupport.KEY_SIZES.toArray(new KeySize[0]));
		lblPrivateKey = new JLabel();
		lblKeySize = new JLabel();
		scpPublicKey = new JScrollPane();
		txtPublicKey = new JMTextArea();
		lblPublicKey = new JLabel();
		btnGenerate = new JButton();
		btnClear = new JButton();
		btnSavePrivateKey = new JButton();
		btnSavePublicKey = new JButton();
		btnSavePrivKeyWithPw = new JButton();
		btnSaveCertificate = new JButton();
		lblCertificateReason = new JLabel(" ");

		// the tool starts with the key size the user configured in the settings dialog; the model
		// carries it, and the bound key size box takes it from there
		getModelObject().setKeySize(KeygenSettingsContribution.keySize());
		bindComponents();

		txtPrivateKey.setEditable(false);
		txtPublicKey.setEditable(false);
		// a key area wraps instead of scrolling sideways, so that a window narrower than a PEM
		// line still shows the whole key
		txtPrivateKey.setLineWrap(true);
		txtPrivateKey.setWrapStyleWord(false);
		txtPublicKey.setLineWrap(true);
		txtPublicKey.setWrapStyleWord(false);

		// stable component names for UI tests (AssertJ-Swing lookups by name)
		btnGenerate.setName("btnGenerate");
		cmbKeySize.setName("cmbKeySize");
		txtPrivateKey.setName("txtPrivateKey");
		txtPublicKey.setName("txtPublicKey");

		txtPrivateKey.setFont(new Font("monospaced", Font.PLAIN, 12));
		txtPublicKey.setFont(new Font("monospaced", Font.PLAIN, 12));

		cmbKeySize.addActionListener(actionEvent -> onChangeKeySize(actionEvent));
		btnGenerate.addActionListener(actionEvent -> onGenerate(actionEvent));
		btnClear.addActionListener(actionEvent -> onClear(actionEvent));
		btnSavePrivateKey.addActionListener(actionEvent -> onSavePrivateKey(actionEvent));
		btnSavePrivKeyWithPw
			.addActionListener(actionEvent -> onSavePrivateKeyWithPassword(actionEvent));
		btnSavePublicKey.addActionListener(actionEvent -> onSavePublicKey(actionEvent));
		btnSaveCertificate.addActionListener(actionEvent -> onSaveCertificate(actionEvent));

		txtPrivateKey.setColumns(KEY_AREA_COLUMNS);
		txtPrivateKey.setRows(KEY_AREA_ROWS);
		scpPrivateKey.setViewportView(txtPrivateKey);
		applyMinimumKeyAreaSize(scpPrivateKey);
		txtPrivateKey.getAccessibleContext().setAccessibleDescription("");

		btnGenerate.setText(KeygenMessages.getString("keygen.button.generate", "Generate keys"));

		lblPrivateKey.setText(KeygenMessages.getString("keygen.label.private.key", "Private key"));

		lblKeySize.setText(KeygenMessages.getString("keygen.label.key.size", "Keysize"));

		cmbKeySize.setToolTipText(KeygenMessages.getString("keygen.tooltip.key.size",
			"the RSA key size - disabled for every other algorithm, which already has a fixed size"));
		btnGenerate.setToolTipText(KeygenMessages.getString("keygen.tooltip.generate.button",
			"generates a new key pair with the algorithm and options chosen above"));
		btnClear.setToolTipText(KeygenMessages.getString("keygen.tooltip.clear.button",
			"clears the generated key pair and resets the choices to the configured defaults"));
		btnSavePrivateKey.setToolTipText(KeygenMessages.getString(
			"keygen.tooltip.save.private.key.button",
			"writes the generated private key to a file, in the format and encoding chosen above"));
		btnSavePrivKeyWithPw.setToolTipText(KeygenMessages.getString(
			"keygen.tooltip.save.private.key.with.password.button",
			"writes the generated private key to a file, encrypted with a password you enter next"));
		btnSavePublicKey
			.setToolTipText(KeygenMessages.getString("keygen.tooltip.save.public.key.button",
				"writes the generated public key to a file, in the encoding chosen above"));
		btnSaveCertificate.setToolTipText(KeygenMessages.getString(
			"keygen.tooltip.save.certificate.button",
			"creates and writes a self-signed certificate for the generated key pair - RSA or EC only"));
		lblCertificateReason.setName("lblCertificateReason");

		txtPublicKey.setColumns(KEY_AREA_COLUMNS);
		txtPublicKey.setRows(KEY_AREA_ROWS);
		scpPublicKey.setViewportView(txtPublicKey);
		applyMinimumKeyAreaSize(scpPublicKey);

		lblPublicKey.setText(KeygenMessages.getString("keygen.label.public.key", "Public key"));

		btnClear.setText(KeygenMessages.getString("keygen.button.clear", "Clear keys"));

		btnSavePrivateKey.setText(
			KeygenMessages.getString("keygen.button.save.private.key", "Save private key"));
		btnSavePrivKeyWithPw.setText(KeygenMessages.getString(
			"keygen.button.save.private.key.with.password", "Save private key with password"));

		btnSavePublicKey
			.setText(KeygenMessages.getString("keygen.button.save.public.key", "Save public key"));
		btnSaveCertificate.setText(
			KeygenMessages.getString("keygen.button.save.certificate", "Save certificate..."));
		setCertificateAvailable(false, KeygenMessages.getString(
			"keygen.certificate.unavailable.reason",
			"Only RSA and EC keys can be used for a self-signed certificate. Choose one of them and press Generate."));
		savePrivateKeyTooltip = btnSavePrivateKey.getToolTipText();
		savePrivateKeyWithPasswordTooltip = btnSavePrivKeyWithPw.getToolTipText();
		savePublicKeyTooltip = btnSavePublicKey.getToolTipText();
		setKeySaveAvailable(false, NOTHING_TO_SAVE_YET);
	}

	/**
	 * Says whether the three key save buttons can be used right now, and why not when they cannot:
	 * the reason takes the place of the button's own tooltip, the way the encrypt and decrypt
	 * buttons show theirs (#882)
	 *
	 * @param available
	 *            true if there is a key pair to save
	 * @param reason
	 *            what the buttons say while they are out of reach, ignored when available
	 */
	public void setKeySaveAvailable(final boolean available, final String reason)
	{
		btnSavePrivateKey.setEnabled(available);
		btnSavePrivKeyWithPw.setEnabled(available);
		btnSavePublicKey.setEnabled(available);
		btnSavePrivateKey.setToolTipText(available ? savePrivateKeyTooltip : reason);
		btnSavePrivKeyWithPw.setToolTipText(available ? savePrivateKeyWithPasswordTooltip : reason);
		btnSavePublicKey.setToolTipText(available ? savePublicKeyTooltip : reason);
	}

	/**
	 * Says whether "Save certificate..." can be used at all right now, and why not when it cannot.
	 * <p>
	 * A button that is offered and then answers with a message box has already wasted the click -
	 * only RSA and EC keys can sign a self-signed certificate here, the owner of this panel knows
	 * that and says so, so the button is simply out of reach with the reason on it, visibly and not
	 * only on hover (#189).
	 *
	 * @param available
	 *            true if the button may be used
	 * @param reason
	 *            what to show while the button is out of reach, ignored when available
	 */
	public void setCertificateAvailable(final boolean available, final String reason)
	{
		btnSaveCertificate.setEnabled(available);
		lblCertificateReason.setText(available ? " " : reason);
	}

	/**
	 * Binds the key size box and the two key areas to the model of this panel, so that the chosen
	 * key size and the generated key pair are readable from the model at any moment instead of out
	 * of the components
	 */
	private void bindComponents()
	{
		final GenerateKeysModelBean modelObject = getModelObject();
		cmbKeySize
			.setPropertyModel(LambdaModel.of(modelObject::getKeySize, modelObject::setKeySize));
		txtPrivateKey.setPropertyModel(
			LambdaModel.of(modelObject::getPrivateKeyPem, modelObject::setPrivateKeyPem));
		txtPublicKey.setPropertyModel(
			LambdaModel.of(modelObject::getPublicKeyPem, modelObject::setPublicKeyPem));
	}

	/**
	 * Gives the given scroll pane around a key area an honest minimum size, so that the key stays
	 * readable when the layout has no room for the preferred width.
	 *
	 * @param keyAreaScrollPane
	 *            the scroll pane around the private or the public key area
	 */
	private void applyMinimumKeyAreaSize(final JScrollPane keyAreaScrollPane)
	{
		keyAreaScrollPane
			.setMinimumSize(new Dimension(MINIMUM_KEY_AREA_WIDTH, MINIMUM_KEY_AREA_HEIGHT));
	}

	/**
	 * Asks for the issuer and the subject of the certificate, then writes the certificate of the
	 * generated key pair where the user points.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onSaveCertificate(ActionEvent actionEvent)
	{
		GenerateKeysModelBean modelObject = getModelObject();
		NewCertificateInfoPanel panel = new NewCertificateInfoPanel(BaseModel.of(KeygenSupport
			.newCertificateInfo(modelObject.getPublicKey(), modelObject.getPrivateKey())));

		JOptionPane optionPane = new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE,
			JOptionPane.OK_CANCEL_OPTION);
		JDialog dialog = JDialogFactory.newJDialog(MysticCryptApplicationFrame.getInstance(),
			optionPane,
			KeygenMessages.getString("keygen.certificate.dialog.title", "Create certificate"));
		dialog.addWindowFocusListener(new RequestFocusListener(panel.getTxtIssuer()));
		dialog.pack();
		ScreenPlacement.centerOnScreenOf(dialog, this);
		dialog.setVisible(true);

		if (!Integer.valueOf(JOptionPane.OK_OPTION).equals(optionPane.getValue()))
		{
			return;
		}
		final JFileChooser fileChooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		if (fileChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION)
		{
			return;
		}
		KeyFileFormat saveFormat = getModelObject().getSaveFormat();
		writeCertificateTo(KeygenSupport.withEnding(fileChooser.getSelectedFile(),
			KeygenSupport.endingFor(saveFormat)), panel.getModelObject(), saveFormat);
	}

	/**
	 * Writes the described certificate to the given file and tells the user when that fails.
	 * <p>
	 * A failure here is the user's business: the reason - a name that is not a distinguished name,
	 * a key that cannot sign with the chosen algorithm - is what makes the next attempt work, and a
	 * button that answers with nothing at all is worse than one that answers with a problem.
	 *
	 * @param file
	 *            the file to write the certificate to
	 * @param certificateInfo
	 *            what the certificate is to contain
	 * @param saveFormat
	 *            the encoding to write it in, the one the save format box names (#1050)
	 */
	protected void writeCertificateTo(final File file, final CertificateInfoModel certificateInfo,
		final KeyFileFormat saveFormat)
	{
		if (!allowsReplacing(file, DataClass.DERIVED))
		{
			return;
		}
		try
		{
			KeygenSupport.writeCertificate(certificateInfo, file, saveFormat);
		}
		catch (final Exception couldNotWriteTheCertificate)
		{
			log.log(Level.SEVERE, couldNotWriteTheCertificate.getLocalizedMessage(),
				couldNotWriteTheCertificate);
			OwnedDialogs.tell(this,
				KeygenMessages.format("keygen.certificate.not.written.message",
					"The certificate was not written: {0}",
					String.valueOf(couldNotWriteTheCertificate.getMessage())),
				KeygenMessages.getString("keygen.certificate.not.written.title",
					"Creation of certificate failed"),
				JOptionPane.ERROR_MESSAGE);
		}
	}

	/**
	 * Whether the given file may be written, asking first when something is there already (#882)
	 *
	 * @param file
	 *            the file about to be written
	 * @param dataClass
	 *            what the file is going to hold
	 * @return true when writing may go ahead
	 */
	protected boolean allowsReplacing(final File file, final DataClass dataClass)
	{
		return OverwriteConfirmation.allowsWriting(this, file, dataClass);
	}

	/**
	 * Lays this panel out with the layout every tool window in this application uses: the key size
	 * in a labelled row, the two key areas below each other taking the height the window has left,
	 * and every button in a row under the thing it acts on.
	 */
	protected void onInitializeMigLayout()
	{
		setLayout(ToolForm.newLayout());

		add(lblKeySize);
		add(cmbKeySize, ToolForm.FIELD);
		add(ToolForm.buttons(btnGenerate, btnClear), ToolForm.BUTTON_ROW);

		add(lblPrivateKey, "aligny top");
		add(scpPrivateKey, ToolForm.KEY_AREA);
		add(ToolForm.buttons(btnSavePrivateKey, btnSavePrivKeyWithPw), ToolForm.BUTTON_ROW);

		add(lblPublicKey, "aligny top");
		add(scpPublicKey, ToolForm.KEY_AREA);
		add(ToolForm.buttons(btnSavePublicKey, btnSaveCertificate), ToolForm.BUTTON_ROW);
		// wmin 0: without it the unwrapped reason text becomes a lower bound for the column, the
		// same collapse-to-minimum-width bug ToolForm.KEY_AREA documents for the key text areas
		add(lblCertificateReason, ToolForm.WIDE + ", wmin 0");
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeMigLayout();
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on save private
	 * key.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onSavePrivateKey(final ActionEvent actionEvent)
	{
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on save private
	 * key with password.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onSavePrivateKeyWithPassword(final ActionEvent actionEvent)
	{
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on save public
	 * key.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onSavePublicKey(final ActionEvent actionEvent)
	{
	}

}
