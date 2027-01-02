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

import static io.github.astrapi69.mystic.crypt.plugin.keygen.ShownDialogs.awaitDialog;
import static io.github.astrapi69.mystic.crypt.plugin.keygen.ShownDialogs.clickButton;
import static io.github.astrapi69.mystic.crypt.plugin.keygen.ShownDialogs.find;
import static io.github.astrapi69.mystic.crypt.plugin.keygen.ShownDialogs.onEventThread;
import static io.github.astrapi69.mystic.crypt.plugin.keygen.ShownDialogs.titled;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Dialog;
import java.awt.Window;
import java.io.File;
import java.nio.file.Path;
import java.util.Locale;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.crypt.data.key.reader.EncryptedPrivateKeyReader;

/**
 * What was typed into the password dialog of "save the private key with a password" is overwritten
 * once the dialog is answered, whatever the answer was
 */
class EnteredPasswordsAreOverwrittenTest
{

	@TempDir
	Path directory;

	private final String password = KeygenTestPanels.throwawayPassword();

	private GenerateKeysPanel panel;

	@BeforeEach
	void generateAKeyPair() throws Exception
	{
		panel = onEventThread(KeygenTestPanels::panelWithAnRsaKeyPair);
	}

	@AfterEach
	void closeEveryDialog() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			for (Window window : Window.getWindows())
			{
				if (window instanceof Dialog && window.isShowing())
				{
					window.dispose();
				}
			}
		});
	}

	/** Opens the dialog and types both passwords; the bean is what the dialog hands over */
	private PasswordBean typed(final Dialog dialog, final String repeated) throws Exception
	{
		return onEventThread(() -> {
			PasswordPanel entered = (PasswordPanel)find(dialog, PasswordPanel.class::isInstance);
			entered.getTxtPassword().setText(password);
			entered.getTxtRepeatPassword().setText(repeated);
			return entered.getModelObject();
		});
	}

	private Dialog openTheDialog() throws Exception
	{
		SwingUtilities.invokeLater(() -> panel.onSavePrivateKeyWithPassword(null));
		return awaitDialog(titled("Enter a password"));
	}

	/** Returns once the event that opened the dialog has run to its end */
	private static void assertOverwritten(final char[]... entered) throws Exception
	{
		onEventThread(() -> null);
		for (char[] characters : entered)
		{
			assertArrayEquals(new char[characters.length], characters);
		}
	}

	@Test
	@DisplayName("after the key was saved, and the file opens with the password that was typed")
	void afterTheKeyWasSaved() throws Exception
	{
		Dialog dialog = openTheDialog();
		PasswordBean bean = typed(dialog, password);
		char[] entered = bean.getPassword();
		char[] repeated = bean.getRepeatPassword();
		assertEquals(password, String.valueOf(entered), "precondition: the dialog holds it");
		clickButton(dialog, "Set password");

		Dialog save = awaitDialog(
			candidate -> find(candidate, JFileChooser.class::isInstance) != null);
		File file = directory.resolve("protected.der").toFile();
		SwingUtilities.invokeAndWait(() -> {
			JFileChooser chooser = (JFileChooser)find(save, JFileChooser.class::isInstance);
			chooser.setSelectedFile(file);
			chooser.approveSelection();
		});

		assertOverwritten(entered, repeated);
		assertEquals(panel.getModelObject().getPrivateKey(), EncryptedPrivateKeyReader
			.readPasswordProtectedPrivateKey(file, password.toCharArray()));
	}

	@Test
	@DisplayName("after the two were not the same")
	void afterTheTwoWereNotTheSame() throws Exception
	{
		Dialog dialog = openTheDialog();
		PasswordBean bean = typed(dialog, KeygenTestPanels.throwawayPassword());
		char[] entered = bean.getPassword();
		char[] repeated = bean.getRepeatPassword();
		clickButton(dialog, "Set password");

		clickButton(
			awaitDialog(
				titled(UIManager.getString("OptionPane.messageDialogTitle", Locale.getDefault()))),
			UIManager.getString("OptionPane.okButtonText", Locale.getDefault()));

		assertOverwritten(entered, repeated);
	}

	@Test
	@DisplayName("after the question was cancelled")
	void afterTheQuestionWasCancelled() throws Exception
	{
		Dialog dialog = openTheDialog();
		PasswordBean bean = typed(dialog, password);
		char[] entered = bean.getPassword();
		char[] repeated = bean.getRepeatPassword();

		clickButton(dialog, "Cancel");

		assertOverwritten(entered, repeated);
	}
}
