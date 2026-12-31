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
package io.github.astrapi69.mystic.crypt.action;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.File;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Optional;
import java.util.logging.Level;

import javax.swing.*;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.key.PrivateKeyExtensions;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.key.PrivateKeyHexDecryptor;
import io.github.astrapi69.mystic.crypt.key.PublicKeyHexEncryptor;
import io.github.astrapi69.mystic.crypt.panel.privatekey.PrivateKeyFiles;
import io.github.astrapi69.mystic.crypt.panel.privatekey.PrivateKeyModelBean;
import io.github.astrapi69.mystic.crypt.panel.privatekey.PrivateKeyNotOpenedException;
import io.github.astrapi69.mystic.crypt.panel.privatekey.PrivateKeyPanel;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.ui.screen.ScreenPlacement;
import io.github.astrapi69.swing.action.OpenFileAction;
import io.github.astrapi69.swing.component.factory.JComponentFactory;
import io.github.astrapi69.swing.dialog.factory.JDialogFactory;
import io.github.astrapi69.swing.enumeration.FrameMode;
import io.github.astrapi69.swing.listener.RequestFocusListener;
import io.github.astrapi69.swing.util.JInternalFrameExtensions;
import lombok.NonNull;
import lombok.extern.java.Log;
import net.miginfocom.swing.MigLayout;

/**
 * The class {@link OpenPrivateKeyAction}.
 */
@Log
public class OpenPrivateKeyAction extends OpenFileAction
{

	/** The Constant serialVersionUID. */
	private static final long serialVersionUID = 1L;

	/**
	 * Instantiates a new {@link OpenPrivateKeyAction} object.
	 *
	 * @param name
	 *            the name
	 * @param parent
	 *            the parent
	 */
	public OpenPrivateKeyAction(final String name, final @NonNull Component parent)
	{
		super(name, parent);
	}

	/** {@inheritDoc} */
	@Override
	protected JFileChooser newJFileChooser()
	{
		return TextAsWritten.inTheNamesOf(super.newJFileChooser());
	}

	/**
	 * Opens the private key view of the file, or says why not. The view gets its place on the
	 * desktop only once the key is read, so a key that does not open leaves the window as it was.
	 */
	@Override
	protected void onApproveOption(final File file, final ActionEvent actionEvent)
	{
		MysticCryptApplicationFrame instance = MysticCryptApplicationFrame.getInstance();
		try
		{
			Optional<PrivateKeyModelBean> key = readPrivateKey(file);
			if (key.isPresent())
			{
				showPrivateKey(key.get(), PrivateKeyFiles.textOf(key.get().getPrivateKey(), file),
					instance);
			}
		}
		catch (PrivateKeyNotOpenedException notOpened)
		{
			log.log(Level.SEVERE, notOpened.getMessage(), notOpened);
			OwnedDialogs.tell(instance, notOpened.getMessage(),
				Messages.getString("private.key.open.failed.title", "Private key not opened"),
				JOptionPane.ERROR_MESSAGE);
		}
	}

	/**
	 * Reads the key pair of the file, and asks for the password when the key needs one
	 *
	 * @return what the view shows, empty when the question for the password was cancelled
	 */
	private Optional<PrivateKeyModelBean> readPrivateKey(final File file)
		throws PrivateKeyNotOpenedException
	{
		PrivateKey privateKey;
		if (PrivateKeyFiles.needsPassword(file))
		{
			Optional<String> password = askForThePassword();
			if (password.isEmpty())
			{
				return Optional.empty();
			}
			privateKey = PrivateKeyFiles.read(file, password.get());
		}
		else
		{
			privateKey = PrivateKeyFiles.read(file);
		}
		PublicKey publicKey = PrivateKeyFiles.publicKeyOf(privateKey, file);
		PrivateKeyModelBean key = PrivateKeyModelBean.builder().privateKeyFile(file)
			.privateKey(privateKey).publicKey(publicKey)
			.keySize(PrivateKeyExtensions.getKeySize(privateKey))
			.keyLength(PrivateKeyExtensions.getKeyLength(privateKey)).build();
		if (KeyPairGeneratorAlgorithm.RSA.getAlgorithm().equals(privateKey.getAlgorithm()))
		{
			key.setDecryptor(new PrivateKeyHexDecryptor(privateKey));
			key.setEncryptor(new PublicKeyHexEncryptor(publicKey));
		}
		return Optional.of(key);
	}

	private static Optional<String> askForThePassword()
	{
		JPasswordField pf = new JPasswordField("", 10);
		pf.setFocusable(true);
		pf.setRequestFocusEnabled(true);
		JPanel panel = new JPanel(new MigLayout(""));
		panel.add(new JLabel(Messages.getString("private.key.open.password.label", "Password:")));
		panel.add(pf, "growy");

		JOptionPane optionPane = new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE,
			JOptionPane.OK_CANCEL_OPTION);

		JDialog dialog = JDialogFactory.newJDialog(MysticCryptApplicationFrame.getInstance(),
			optionPane, Messages.getString("private.key.open.password.title", "Enter Password"));
		dialog.addWindowFocusListener(new RequestFocusListener(pf));
		dialog.pack();
		ScreenPlacement.centerOnScreenOf(dialog, MysticCryptApplicationFrame.getInstance());
		dialog.setVisible(true);

		return Integer.valueOf(JOptionPane.OK_OPTION).equals(optionPane.getValue())
			? Optional.of(new String(pf.getPassword()))
			: Optional.empty();
	}

	private static void showPrivateKey(final PrivateKeyModelBean key, final String privateKeyText,
		final MysticCryptApplicationFrame instance)
	{
		if (!FrameMode.DESKTOP_PANE.equals(instance.getFrameMode()))
		{
			instance.switchToDesktopPane();
		}
		final JInternalFrame internalFrame = JComponentFactory.newInternalFrame(
			Messages.getString("private.key.view.title", "Private key view"), true, true, true,
			true);
		JInternalFrameExtensions.addInternalFrameToMainFrame(
			PrivateKeyPanel.of(key, privateKeyText), internalFrame, instance);
	}

	@Override
	protected void onCancel(final ActionEvent actionEvent)
	{
	}

}
