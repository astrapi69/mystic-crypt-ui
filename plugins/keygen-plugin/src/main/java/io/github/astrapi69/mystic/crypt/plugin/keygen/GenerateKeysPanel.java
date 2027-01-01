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

import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.logging.Level;

import javax.swing.*;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.api.key.KeyFileFormat;
import io.github.astrapi69.crypt.api.key.KeyFormat;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.PrivateKeyExtensions;
import io.github.astrapi69.crypt.data.key.PublicKeyExtensions;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.plugin.api.DataClass;
import io.github.astrapi69.mystic.crypt.plugin.api.EnDecryptPanel;
import io.github.astrapi69.mystic.crypt.plugin.api.OverwriteConfirmation;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.model.component.JMComboBox;
import lombok.Getter;
import lombok.extern.java.Log;

@Getter
@Log
public class GenerateKeysPanel extends BasePanel<GenerateKeysModelBean>
{

	private static final long serialVersionUID = 1L;

	/** The curve an EC key is generated on, one of {@link KeygenSupport#CURVES} */
	private JMComboBox<String, ?> cmbCurve;
	private JMComboBox<KeyFormat, ?> cmbKeyFormat;

	/** PEM text or the binary encoding, for every file this window saves */
	private JMComboBox<KeyFileFormat, ?> cmbSaveFormat;

	private CryptographyPanel cryptographyPanel;

	private EnDecryptPanel enDecryptPanel;

	private JMComboBox<KeyPairGeneratorAlgorithm, ?> cmbAlgorithm;

	private JLabel lblAlgorithm;

	public GenerateKeysPanel()
	{
		this(BaseModel.of(GenerateKeysModelBean.builder().build()));
	}

	public GenerateKeysPanel(final IModel<GenerateKeysModelBean> model)
	{
		super(model);
	}

	/**
	 * Callback for the algorithm dropdown: the bound box has already written the chosen algorithm
	 * into the model, so this only offers what that algorithm takes
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onChangeAlgorithm(final ActionEvent actionEvent)
	{
		offerWhatTheAlgorithmTakes();
	}

	/**
	 * Keeps the key size relevant for RSA, since the modern algorithms have fixed parameter sets,
	 * and closes the key format box down to PKCS#8 outside RSA and EC
	 */
	private void offerWhatTheAlgorithmTakes()
	{
		final KeyPairGeneratorAlgorithm algorithm = getModelObject().getAlgorithm();
		if (algorithm != null)
		{
			getCryptographyPanel().getCmbKeySize()
				.setEnabled(KeyPairGeneratorAlgorithm.RSA.equals(algorithm));
			applyKeyFormatAvailability(algorithm);
		}
	}

	/**
	 * PKCS#1 is a real, distinct encoding for RSA, DSA, EC and RSASSA-PSS - measured by writing one
	 * of each. For every other algorithm the writer silently falls back to PKCS#8 no matter what is
	 * chosen, so offering the choice there would be misleading (issue #101).
	 * <p>
	 * The condition below names RSA and EC rather than all four, and that is right for this window
	 * rather than an oversight: {@link KeygenSupport#OFFERED_ALGORITHMS} offers RSA, EC, X25519,
	 * X448, ML-KEM-768 and ML-DSA-65, so DSA and RSASSA-PSS can never be the selected algorithm.
	 * Naming them here would be code no user can reach. If either is ever added to that list, this
	 * condition has to grow with it (issue #218).
	 *
	 * @param algorithm
	 *            the algorithm now selected
	 */
	private void applyKeyFormatAvailability(final KeyPairGeneratorAlgorithm algorithm)
	{
		final boolean pkcs1Available = KeyPairGeneratorAlgorithm.RSA.equals(algorithm)
			|| KeyPairGeneratorAlgorithm.EC.equals(algorithm);
		cmbKeyFormat.setEnabled(pkcs1Available);
		if (!pkcs1Available)
		{
			cmbKeyFormat.setSelectedItem(KeyFormat.PKCS_8);
		}
		cmbKeyFormat.setToolTipText(
			pkcs1Available ? WHAT_THE_KEY_FORMAT_BOX_OFFERS : whyPkcs1IsNotOffered(algorithm));
	}

	/** What the key format box offers, while both encodings are real for the chosen algorithm */
	private static final String WHAT_THE_KEY_FORMAT_BOX_OFFERS = KeygenMessages.getString(
		"keygen.tooltip.key.format",
		"the private key encoding - PKCS#8 works for every algorithm, PKCS#1 is only available for RSA and EC");

	/**
	 * Why the box is closed, in the words the command line uses for the same request: since
	 * mystic-crypt 13.0 {@code keygen --format pkcs1} on such an algorithm refuses with "PKCS#1 was
	 * asked for, but a 'XDH' private key has no traditional form", instead of quietly writing
	 * PKCS#8. A greyed-out box with the general text beside it left the user of the window asking
	 * the question the command line answers (#435)
	 *
	 * @param algorithm
	 *            the algorithm that has no traditional form
	 * @return the reason, naming the algorithm
	 */
	private static String whyPkcs1IsNotOffered(final KeyPairGeneratorAlgorithm algorithm)
	{
		return KeygenMessages.format("keygen.keyformat.unavailable.reason",
			"a {0} private key has no traditional form - PKCS#8 is the only encoding it has",
			algorithm.getAlgorithm());
	}

	/**
	 * What the encrypt and decrypt buttons say while they are out of reach: an RSA pair encrypts
	 * with the public key itself and an EC pair through ECIES, while the key agreement curves
	 * (X25519/X448), the pure KEM (ML-KEM-768) and the signature scheme (ML-DSA-65) have no
	 * encryption operation at all (#195)
	 */
	private static final String ONLY_RSA_OR_EC_CAN_DO_THIS = KeygenMessages.getString(
		"keygen.endecrypt.unavailable.reason",
		"The hex encrypt/decrypt demo needs an RSA or an EC key pair. Choose one of them and press Generate.");

	/**
	 * What the certificate button says while it is out of reach: only RSA and EC keys can sign a
	 * self-signed certificate here - the key-agreement curves (X25519/X448), the pure KEM
	 * (ML-KEM-768) and the post-quantum signature (ML-DSA-65) cannot (#189)
	 */
	private static final String ONLY_RSA_OR_EC_CAN_CERTIFY = KeygenMessages.getString(
		"keygen.certificate.unavailable.reason",
		"Only RSA and EC keys can be used for a self-signed certificate. Choose one of them and press Generate.");

	/**
	 * Callback method that can be overwritten to provide specific action for the on clear.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onClear(final ActionEvent actionEvent)
	{
		cmbAlgorithm.setSelectedItem(KeygenSettingsContribution.algorithm());
		getCryptographyPanel().getCmbKeySize()
			.setSelectedItem(KeygenSettingsContribution.keySize());
		offerWhatTheAlgorithmTakes();
		getEnDecryptPanel().getTxtEncrypted().setText("");
		getEnDecryptPanel().getTxtToEncrypt().setText("");
		forgetTheKeyPair();
	}

	/**
	 * Takes the key pair out of the window and out of its model, so that nothing can be saved,
	 * certified or encrypted with a pair that is no longer on screen
	 */
	private void forgetTheKeyPair()
	{
		// both key areas are bound, so emptying them empties the model's texts as well; what is
		// left is the state no component shows
		getCryptographyPanel().getTxtPrivateKey().setText("");
		getCryptographyPanel().getTxtPublicKey().setText("");
		getModelObject().setDecryptor(null);
		getModelObject().setEncryptor(null);
		getModelObject().setPrivateKey(null);
		getModelObject().setPublicKey(null);
		getCryptographyPanel().setCertificateAvailable(false, ONLY_RSA_OR_EC_CAN_CERTIFY);
		getEnDecryptPanel().setEnDecryptAvailable(false, ONLY_RSA_OR_EC_CAN_DO_THIS);
		offerSavingWhatWasGenerated();
	}

	/**
	 * Lets the save buttons be pressed only while there is a key pair to save: pressed before
	 * Generate, they emptied the chosen file (#882)
	 */
	private void offerSavingWhatWasGenerated()
	{
		getCryptographyPanel().setKeySaveAvailable(getModelObject().getPrivateKey() != null,
			CryptographyPanel.NOTHING_TO_SAVE_YET);
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on decrypt.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onDecrypt(final ActionEvent actionEvent)
	{
		if (getModelObject().getDecryptor() == null)
		{
			showEncryptDecryptUnavailable();
			return;
		}
		try
		{
			final String decryted = getModelObject().getDecryptor()
				.decrypt(getEnDecryptPanel().getModelObject().getRightContent());
			getEnDecryptPanel().getTxtToEncrypt().setText(decryted);
			getEnDecryptPanel().getTxtEncrypted().setText("");
		}
		catch (Exception notDecrypted)
		{
			tellWhatFailed(KeygenMessages.format("keygen.decrypt.failed.message",
				"The text could not be decrypted: {0}\n\nOnly a text that was encrypted with the key pair of this window can be decrypted here.",
				reasonOf(notDecrypted)),
				KeygenMessages.getString("keygen.decrypt.failed.title", "Decryption failed"),
				notDecrypted);
		}
	}

	// callbacks

	/**
	 * Callback method that can be overwritten to provide specific action for the on encrypt.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onEncrypt(final ActionEvent actionEvent)
	{
		if (getModelObject().getEncryptor() == null)
		{
			showEncryptDecryptUnavailable();
			return;
		}
		try
		{
			getEnDecryptPanel().getTxtEncrypted().setText(getModelObject().getEncryptor()
				.encrypt(getEnDecryptPanel().getModelObject().getLeftContent()));
			getEnDecryptPanel().getTxtToEncrypt().setText("");
		}
		catch (Exception notEncrypted)
		{
			tellWhatFailed(
				KeygenMessages.format("keygen.encrypt.failed.message",
					"The text could not be encrypted: {0}", reasonOf(notEncrypted)),
				KeygenMessages.getString("keygen.encrypt.failed.title", "Encryption failed"),
				notEncrypted);
		}
	}

	/**
	 * Tells the user that an operation failed and why. The window used to write the reason into the
	 * log only, so a click that failed looked like a click that was not taken.
	 *
	 * @param message
	 *            what failed, and why
	 * @param title
	 *            the title of the message
	 * @param failure
	 *            what went wrong
	 */
	private void tellWhatFailed(final String message, final String title, final Exception failure)
	{
		log.log(Level.SEVERE, failure.getLocalizedMessage(), failure);
		OwnedDialogs.tell(this, message, title, JOptionPane.ERROR_MESSAGE);
	}

	/**
	 * What a failure has to say: its message, or the name of its type when it has none
	 *
	 * @param failure
	 *            what went wrong
	 * @return the reason, never empty
	 */
	private static String reasonOf(final Exception failure)
	{
		final String message = failure.getMessage();
		return message == null || message.isBlank() ? failure.getClass().getSimpleName() : message;
	}

	/**
	 * Tells the user that the hex encrypt/decrypt demo needs an RSA or an EC key pair, which is the
	 * case when no encryptor/decryptor was built for the generated key pair (the key agreement and
	 * post-quantum algorithms have no encryption primitive).
	 */
	private void showEncryptDecryptUnavailable()
	{
		JOptionPane.showMessageDialog(this, KeygenMessages.getString(
			"keygen.endecrypt.unavailable.message",
			"Encrypt/decrypt is available for RSA and EC keys. Select one of them and generate a key pair to use it."),
			KeygenMessages.getString("keygen.endecrypt.unavailable.title",
				"Not available for this algorithm"),
			JOptionPane.INFORMATION_MESSAGE);
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on generate.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onGenerate(final ActionEvent actionEvent)
	{
		final KeyPairGeneratorAlgorithm algorithm = getModelObject().getAlgorithm();
		getCryptographyPanel().getTxtPrivateKey().setText(
			KeygenMessages.getString("keygen.generating.private.key", "Generating private key..."));
		getCryptographyPanel().getTxtPublicKey().setText(
			KeygenMessages.getString("keygen.generating.public.key", "Generating public key..."));
		try
		{
			showGenerated(newKeyPair(algorithm), algorithm);
		}
		catch (final GeneralSecurityException | IOException | RuntimeException notGenerated)
		{
			// the pair that was generated before is no longer on screen, so it may not be what the
			// save buttons write either
			forgetTheKeyPair();
			tellWhatFailed(
				KeygenMessages.format("keygen.generate.failed.message",
					"The key pair was not generated: {0}", reasonOf(notGenerated)),
				KeygenMessages.getString("keygen.generate.failed.title", "Key generation failed"),
				notGenerated);
		}
	}

	/**
	 * Generates a key pair with the choices of the window
	 *
	 * @param algorithm
	 *            the algorithm to generate with
	 * @return the new key pair
	 * @throws GeneralSecurityException
	 *             if this machine cannot generate such a key pair
	 */
	private KeyPair newKeyPair(final KeyPairGeneratorAlgorithm algorithm)
		throws GeneralSecurityException
	{
		if (KeyPairGeneratorAlgorithm.RSA.equals(algorithm))
		{
			return KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA,
				getModelObject().getKeySize().getKeySize());
		}
		if (KeyPairGeneratorAlgorithm.EC.equals(algorithm))
		{
			// an EC key without a named curve leaves the choice to the provider, and what it
			// chooses is neither written down nor the same everywhere
			final String curve = getModelObject().getCurve();
			try
			{
				return KeygenSupport.newEcKeyPair(curve);
			}
			catch (Exception thisMachineDoesNotKnowThatCurve)
			{
				throw new NoSuchAlgorithmException(
					KeygenMessages.format("keygen.refusal.curve",
						"this machine cannot generate a key on the curve ''{0}''", curve),
					thisMachineDoesNotKnowThatCurve);
			}
		}
		// the modern algorithms (X25519/X448, ML-KEM, ML-DSA) have fixed parameter sets and take no
		// classical key size
		return KeyPairFactory.newKeyPair(algorithm);
	}

	/**
	 * Puts a new key pair into the model and on screen, and offers what it can be used for
	 *
	 * @param keyPair
	 *            the new key pair
	 * @param algorithm
	 *            the algorithm it was generated with
	 * @throws IOException
	 *             if one of the keys cannot be written as PEM text
	 */
	private void showGenerated(final KeyPair keyPair, final KeyPairGeneratorAlgorithm algorithm)
		throws IOException
	{
		getModelObject().setPrivateKey(keyPair.getPrivate());
		getModelObject().setPublicKey(keyPair.getPublic());

		// RSA encrypts with the public key itself, EC goes through ECIES, and the rest cannot
		// encrypt at all - which of the three it is, is decided in one place (#195)
		getModelObject()
			.setEncryptor(KeygenSupport.newHexEncryptor(algorithm, keyPair.getPublic()));
		getModelObject()
			.setDecryptor(KeygenSupport.newHexDecryptor(algorithm, keyPair.getPrivate()));
		final boolean canEnDecrypt = getModelObject().getEncryptor() != null;
		if (!canEnDecrypt)
		{
			getEnDecryptPanel().getTxtToEncrypt().setText("");
			getEnDecryptPanel().getTxtEncrypted().setText("");
		}

		final String privateKeyPem = PrivateKeyExtensions.toPemFormat(keyPair.getPrivate());
		final String publicKeyPem = PublicKeyExtensions.toPemFormat(keyPair.getPublic());
		getCryptographyPanel().getTxtPrivateKey().setText(privateKeyPem);
		getCryptographyPanel().getTxtPublicKey().setText(publicKeyPem);
		// RSA and EC are the only two of the offered algorithms that can sign a certificate at all:
		// X25519/X448 are pure key agreement, ML-KEM-768 is a pure KEM and ML-DSA-65 (post-quantum
		// signature) is not supported by the certificate builder here (#189)
		getCryptographyPanel()
			.setCertificateAvailable(KeyPairGeneratorAlgorithm.RSA.equals(algorithm)
				|| KeyPairGeneratorAlgorithm.EC.equals(algorithm), ONLY_RSA_OR_EC_CAN_CERTIFY);
		getEnDecryptPanel().setEnDecryptAvailable(canEnDecrypt, ONLY_RSA_OR_EC_CAN_DO_THIS);
		offerSavingWhatWasGenerated();
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();

		lblAlgorithm = new JLabel(KeygenMessages.getString("keygen.label.algorithm", "Algorithm"));
		cmbCurve = new JMComboBox<>(KeygenSupport.CURVES.toArray(new String[0]));
		cmbCurve.setName("cmbCurve");
		cmbCurve.setToolTipText(KeygenMessages.getString("keygen.tooltip.curve",
			"the curve an EC key sits on - a certificate or a wallet usually requires one particular one"));
		cmbKeyFormat = new JMComboBox<>(KeygenSupport.keyFormats().toArray(new KeyFormat[0]));
		cmbSaveFormat = new JMComboBox<>(
			new KeyFileFormat[] { KeyFileFormat.PEM, KeyFileFormat.DER });
		cmbSaveFormat.setName("cmbSaveFormat");
		cmbSaveFormat.setToolTipText(KeygenMessages.getString("keygen.tooltip.save.format",
			"the encoding every file this window saves is written in - PEM is text, DER is binary; "
				+ "the one exception is a private key saved with a password, which is always DER"));
		cmbKeyFormat.setName("cmbKeyFormat");
		cmbKeyFormat.setToolTipText(WHAT_THE_KEY_FORMAT_BOX_OFFERS);
		cmbKeyFormat.setRenderer(new javax.swing.DefaultListCellRenderer()
		{
			private static final long serialVersionUID = 1L;

			@Override
			public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list,
				Object value, int index, boolean isSelected, boolean cellHasFocus)
			{
				return super.getListCellRendererComponent(list,
					value == null ? "" : KeygenSupport.displayName((KeyFormat)value), index,
					isSelected, cellHasFocus);
			}
		});
		cmbAlgorithm = new JMComboBox<>(
			KeygenSupport.OFFERED_ALGORITHMS.toArray(new KeyPairGeneratorAlgorithm[0]));
		cmbAlgorithm.setName("cmbAlgorithm");
		cmbAlgorithm.setToolTipText(KeygenMessages.getString("keygen.tooltip.algorithm",
			"the key pair algorithm - picks which downstream features (the hex encrypt/decrypt demo, saving a certificate) are even available"));

		// the tool starts with the algorithm the user configured in the settings dialog and with
		// the first curve and key file format it offers, which is what the boxes showed before;
		// the components take all three from the model when they are bound to it
		getModelObject().setAlgorithm(KeygenSettingsContribution.algorithm());
		getModelObject().setCurve(KeygenSupport.CURVES.get(0));
		getModelObject().setKeyFormat(KeygenSupport.keyFormats().get(0));
		bindComponents();

		// the listener comes after the binding, because it reaches for the key generation panel
		// that is built below
		cmbAlgorithm.addActionListener(actionEvent -> onChangeAlgorithm(actionEvent));

		cryptographyPanel = new CryptographyPanel(getModel())
		{

			private static final long serialVersionUID = 1L;

			@Override
			protected void onClear(final ActionEvent actionEvent)
			{
				GenerateKeysPanel.this.onClear(actionEvent);
			}

			@Override
			protected void onGenerate(final ActionEvent actionEvent)
			{
				GenerateKeysPanel.this.onGenerate(actionEvent);
			}

			@Override
			protected void onSavePrivateKey(final ActionEvent actionEvent)
			{
				GenerateKeysPanel.this.onSavePrivateKey(actionEvent);
			}

			@Override
			protected void onSavePrivateKeyWithPassword(final ActionEvent actionEvent)
			{
				GenerateKeysPanel.this.onSavePrivateKeyWithPassword(actionEvent);
			}

			@Override
			protected void onSavePublicKey(final ActionEvent actionEvent)
			{
				GenerateKeysPanel.this.onSavePublicKey(actionEvent);
			}

			@Override
			protected boolean allowsReplacing(final File file, final DataClass dataClass)
			{
				return GenerateKeysPanel.this.allowsReplacing(file, dataClass);
			}
		};
		enDecryptPanel = new EnDecryptPanel()
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected void onDecrypt(final ActionEvent actionEvent)
			{
				GenerateKeysPanel.this.onDecrypt(actionEvent);
			}

			@Override
			protected void onEncrypt(final ActionEvent actionEvent)
			{
				GenerateKeysPanel.this.onEncrypt(actionEvent);
			}
		};
		// the configured algorithm was set before the listener was there
		offerWhatTheAlgorithmTakes();
	}


	/**
	 * Binds the algorithm, the curve and the key file format box to the model of this panel, so
	 * that what was chosen is readable from the model at any moment instead of out of the boxes
	 */
	private void bindComponents()
	{
		final GenerateKeysModelBean modelObject = getModelObject();
		cmbAlgorithm
			.setPropertyModel(LambdaModel.of(modelObject::getAlgorithm, modelObject::setAlgorithm));
		cmbCurve.setPropertyModel(LambdaModel.of(modelObject::getCurve, modelObject::setCurve));
		cmbKeyFormat
			.setPropertyModel(LambdaModel.of(modelObject::getKeyFormat, modelObject::setKeyFormat));
		cmbSaveFormat.setPropertyModel(
			LambdaModel.of(modelObject::getSaveFormat, modelObject::setSaveFormat));
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeMigLayout();
	}

	/**
	 * Lays this tool window out with the layout every tool window in this application uses: the
	 * algorithm, the curve and the key file format in labelled rows, the key generation panel
	 * taking the height the window has left and the encrypt/decrypt panel under it.
	 */
	protected void onInitializeMigLayout()
	{
		// the three choices in a form at the top, the two working areas below it in a region that
		// always takes the rest of the window: letting the form's own column arithmetic size the
		// nested panels made them shrink to their preferred width the first time the window was
		// laid out again, which is the form moving while it is being used
		JPanel choices = new JPanel(ToolForm.newLayout());
		choices.add(lblAlgorithm);
		choices.add(cmbAlgorithm, ToolForm.FIELD);
		choices.add(new JLabel(KeygenMessages.getString("keygen.label.curve", "Curve (EC):")));
		choices.add(cmbCurve, ToolForm.FIELD);
		choices.add(new JLabel(
			KeygenMessages.getString("keygen.label.key.format", "Private key file format:")));
		choices.add(cmbKeyFormat, ToolForm.FIELD);
		choices.add(new JLabel(KeygenMessages.getString("keygen.label.save.format", "Save as:")));
		choices.add(cmbSaveFormat, ToolForm.FIELD);

		// each area gets the height it needs, and the keys what the window has beyond that: two
		// rows of the same height left empty space under the lower one
		JPanel workingAreas = new JPanel(new java.awt.BorderLayout(0, 8));
		workingAreas.add(cryptographyPanel, java.awt.BorderLayout.CENTER);
		workingAreas.add(enDecryptPanel, java.awt.BorderLayout.SOUTH);

		setLayout(new java.awt.BorderLayout(0, 8));
		add(choices, java.awt.BorderLayout.NORTH);
		add(workingAreas, java.awt.BorderLayout.CENTER);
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
		final JFileChooser fileChooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		final int state = fileChooser.showSaveDialog(this);
		if (state == JFileChooser.APPROVE_OPTION)
		{
			savePrivateKeyTo(KeygenSupport.withEnding(fileChooser.getSelectedFile(),
				KeygenSupport.endingFor(getModelObject().getSaveFormat())));
		}
	}

	/**
	 * Writes the generated private key to the given file, in the key file format the model holds,
	 * after asking when a file is there already, and tells the user when that fails (#882)
	 *
	 * @param file
	 *            the file the private key is written to
	 */
	protected void savePrivateKeyTo(final File file)
	{
		if (!allowsReplacing(file, DataClass.PRIVATE_KEY))
		{
			return;
		}
		try
		{
			KeygenSupport.writePrivateKey(getModelObject().getPrivateKey(), file,
				getModelObject().getKeyFormat(), getModelObject().getSaveFormat());
		}
		catch (final Exception couldNotWriteTheKey)
		{
			tellNotWritten(
				KeygenMessages.format("keygen.private.key.not.written.message",
					"The private key was not written: {0}", reasonOf(couldNotWriteTheKey)),
				KeygenMessages.getString("keygen.private.key.not.written.title",
					"Saving the private key failed"),
				couldNotWriteTheKey);
		}
	}

	/**
	 * Writes the generated private key to the given file, encrypted with the given password, after
	 * asking when a file is there already, and tells the user when that fails
	 *
	 * @param file
	 *            the file the encrypted private key is written to
	 * @param password
	 *            the password that protects it; it is read and not overwritten here
	 */
	protected void savePrivateKeyWithPasswordTo(final File file, final char[] password)
	{
		if (!allowsReplacing(file, DataClass.PRIVATE_KEY))
		{
			return;
		}
		try
		{
			KeygenSupport.writeEncryptedPrivateKey(getModelObject().getPrivateKey(), file,
				password);
		}
		catch (final Exception couldNotWriteTheKey)
		{
			tellNotWritten(
				KeygenMessages.format("keygen.private.key.not.written.message",
					"The private key was not written: {0}", reasonOf(couldNotWriteTheKey)),
				KeygenMessages.getString("keygen.private.key.not.written.title",
					"Saving the private key failed"),
				couldNotWriteTheKey);
		}
	}

	/**
	 * Whether the given file may be written, asking first when something is there already: a
	 * private key is the one thing nobody can make again (#882)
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
	 * Tells the user that a file was not written, and why
	 *
	 * @param whatFailed
	 *            what was not written, and why
	 * @param title
	 *            the title of the message
	 * @param reason
	 *            why not
	 */
	protected void tellNotWritten(final String whatFailed, final String title,
		final Exception reason)
	{
		tellWhatFailed(whatFailed, title, reason);
	}

	/**
	 * Asks for a password, twice, and saves the generated private key with it. What was typed is
	 * overwritten once the question is answered, whatever the answer was
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onSavePrivateKeyWithPassword(final ActionEvent actionEvent)
	{
		final Object[] options = {
				KeygenMessages.getString("keygen.password.dialog.button.set", "Set password"),
				KeygenMessages.getString("keygen.password.dialog.button.cancel", "Cancel") };
		final PasswordPanel panel = new PasswordPanel();

		final int result = JOptionPane.showOptionDialog(this, panel,
			KeygenMessages.getString("keygen.password.dialog.title", "Enter a password"),
			JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, null);
		final char[] password = panel.getModelObject().getPassword();
		final char[] repeatPassword = panel.getModelObject().getRepeatPassword();
		try
		{
			if (result == 0 && 0 < password.length)
			{
				savePrivateKeyWith(password, repeatPassword);
			}
		}
		finally
		{
			Arrays.fill(password, '\0');
			Arrays.fill(repeatPassword, '\0');
		}
	}

	/** Asks where to save the private key, or says that the two passwords are not the same */
	private void savePrivateKeyWith(final char[] password, final char[] repeatPassword)
	{
		if (!Arrays.equals(password, repeatPassword))
		{
			JOptionPane.showMessageDialog(this, KeygenMessages.getString(
				"keygen.password.dialog.mismatch", "Entered passwords are not the same."));
			return;
		}
		final JFileChooser fileChooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		final int state = fileChooser.showSaveDialog(this);
		if (state == JFileChooser.APPROVE_OPTION)
		{
			savePrivateKeyWithPasswordTo(
				KeygenSupport.withEnding(fileChooser.getSelectedFile(), KeygenSupport.DER_ENDING),
				password);
		}
	}

	/**
	 * Writes the generated public key to the given file, in the encoding the window is set to,
	 * after asking when a file is there already, and tells the user when that fails
	 *
	 * @param file
	 *            the file to write to
	 */
	protected void savePublicKeyTo(final File file)
	{
		if (!allowsReplacing(file, DataClass.DERIVED))
		{
			return;
		}
		try
		{
			KeygenSupport.writePublicKey(getModelObject().getPublicKey(), file,
				getModelObject().getSaveFormat());
		}
		catch (final Exception couldNotWriteTheKey)
		{
			tellNotWritten(
				KeygenMessages.format("keygen.public.key.not.written.message",
					"The public key was not written: {0}", reasonOf(couldNotWriteTheKey)),
				KeygenMessages.getString("keygen.public.key.not.written.title",
					"Saving the public key failed"),
				couldNotWriteTheKey);
		}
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
		final JFileChooser fileChooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		final int state = fileChooser.showSaveDialog(this);
		if (state == JFileChooser.APPROVE_OPTION)
		{
			savePublicKeyTo(KeygenSupport.withEnding(fileChooser.getSelectedFile(),
				KeygenSupport.endingFor(getModelObject().getSaveFormat())));
		}
	}
}
