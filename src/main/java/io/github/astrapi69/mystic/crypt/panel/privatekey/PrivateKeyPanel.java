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
package io.github.astrapi69.mystic.crypt.panel.privatekey;

import java.awt.event.ActionEvent;
import java.util.logging.Level;

import javax.swing.JOptionPane;

import io.github.astrapi69.crypt.data.key.PublicKeyExtensions;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.panel.keygen.EnDecryptPanel;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.swing.base.BasePanel;
import lombok.Getter;
import lombok.extern.java.Log;
import net.miginfocom.swing.MigLayout;

@Getter
@Log
public class PrivateKeyPanel extends BasePanel<PrivateKeyModelBean>
{

	private static final long serialVersionUID = 1L;

	private EnDecryptPanel enDecryptPanel;

	private PrivateKeyViewPanel privateKeyViewPanel;

	public PrivateKeyPanel()
	{
		this(BaseModel.<PrivateKeyModelBean> of(PrivateKeyModelBean.builder().build()));
	}

	public PrivateKeyPanel(final IModel<PrivateKeyModelBean> model)
	{
		super(model);
	}

	/**
	 * The view of an opened private key
	 *
	 * @param key
	 *            the key pair; without an encryptor and a decryptor no text can be encrypted, and
	 *            the window says why
	 * @param privateKeyText
	 *            the private key as the window shows it
	 * @return the panel, filled
	 */
	public static PrivateKeyPanel of(final PrivateKeyModelBean key, final String privateKeyText)
	{
		PrivateKeyPanel panel = new PrivateKeyPanel(BaseModel.of(key));
		PrivateKeyViewPanel view = panel.getPrivateKeyViewPanel();
		// the library knows the length of an RSA, EC and DSA key; the others are named by their
		// type
		view.getLblKeySizeDisplay()
			.setText(0 < key.getKeyLength()
				? String.valueOf(key.getKeyLength())
				: key.getPrivateKey().getAlgorithm());
		view.getTxtPrivateKey().setText(privateKeyText);
		view.getTxtPublicKey().setText(PublicKeyExtensions.toPemFormat(key.getPublicKey()));
		panel.getEnDecryptPanel().setEnDecryptAvailable(key.getDecryptor() != null,
			Messages.getString("private.key.view.only.rsa",
				"Only an RSA key can encrypt and decrypt a text here."));
		return panel;
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on decrypt.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onDecrypt(final ActionEvent actionEvent)
	{
		try
		{
			final String decryted = getModelObject().getDecryptor()
				.decrypt(getEnDecryptPanel().getModelObject().getRightContent());
			getEnDecryptPanel().getTxtToEncrypt().setText(decryted);
			getEnDecryptPanel().getTxtEncrypted().setText("");
		}
		catch (Exception e)
		{
			tellWhatFailed(Messages.getString("private.key.view.decrypt.failed.message",
				"The text could not be decrypted: %1$s\n\n"
					+ "Only a text that was encrypted with the public key of this window can be "
					+ "decrypted here."),
				Messages.getString("private.key.view.decrypt.failed.title", "Decryption failed"),
				e);
		}
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on encrypt.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onEncrypt(final ActionEvent actionEvent)
	{
		try
		{
			getEnDecryptPanel().getTxtEncrypted().setText(getModelObject().getEncryptor()
				.encrypt(getEnDecryptPanel().getModelObject().getLeftContent()));
			getEnDecryptPanel().getTxtToEncrypt().setText("");
		}
		catch (Exception e)
		{
			tellWhatFailed(
				Messages.getString("private.key.view.encrypt.failed.message",
					"The text could not be encrypted: %1$s"),
				Messages.getString("private.key.view.encrypt.failed.title", "Encryption failed"),
				e);
		}
	}

	private void tellWhatFailed(final String message, final String title, final Exception failure)
	{
		log.log(Level.SEVERE, failure.getLocalizedMessage(), failure);
		OwnedDialogs.tell(this, String.format(message, PrivateKeyFiles.reasonOf(failure)), title,
			JOptionPane.ERROR_MESSAGE);
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();
		privateKeyViewPanel = new PrivateKeyViewPanel();

		enDecryptPanel = new EnDecryptPanel()
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected void onDecrypt(final ActionEvent actionEvent)
			{
				PrivateKeyPanel.this.onDecrypt(actionEvent);
			}

			@Override
			protected void onEncrypt(final ActionEvent actionEvent)
			{
				PrivateKeyPanel.this.onEncrypt(actionEvent);
			}
		};
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeMigLayout();
	}


	/**
	 * Initialize layout.
	 */
	protected void onInitializeMigLayout()
	{
		setLayout(new MigLayout());
		add(privateKeyViewPanel, "wrap");
		add(enDecryptPanel);
	}

}
