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

import java.awt.event.HierarchyListener;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;

import io.github.astrapi69.mystic.crypt.signing.SigningRequest;
import io.github.astrapi69.mystic.crypt.text.PrintableText;
import io.github.astrapi69.mystic.crypt.write.DataClass;
import io.github.astrapi69.mystic.crypt.write.OverwriteConfirmation;
import io.github.astrapi69.swing.listener.RequestFocusListener;

/**
 * Asks the questions of a signing with dialogs of the application. Locking the workspace closes the
 * window the dialogs belong to, whether or not a dialog is open: without its window no question is
 * asked, and an answer counts for nothing
 */
final class SigningDialogs implements SigningQuestions
{

	/**
	 * {@inheritDoc}
	 * <p>
	 * It is the question the application asks before it replaces any file (#300). A signature can
	 * be made again, so it is a confirmation and not a warning
	 */
	@Override
	public boolean mayReplace(final JComponent parent, final Path signature)
	{
		return OverwriteConfirmation.allowsWriting(parent, signature.toFile(), DataClass.DERIVED)
			&& parent.isDisplayable();
	}

	/**
	 * {@inheritDoc}
	 * <p>
	 * The field asks for the focus when the dialog shows, and it is emptied once the dialog is
	 * gone. The dialog closes with its window
	 */
	@Override
	public Optional<char[]> passphrase(final JComponent parent, final SigningRequest request)
	{
		if (!parent.isDisplayable())
		{
			return Optional.empty();
		}
		String sign = ReleaseKeyMessages.getString("releasekey.sign.passphrase.sign", "Sign");
		String cancel = ReleaseKeyMessages.getString("releasekey.sign.passphrase.cancel", "Cancel");
		JPasswordField field = new JPasswordField(24);
		field.setName("txtAskedPassphrase");
		JOptionPane pane = new JOptionPane(
			new Object[] {
					String.format(
						ReleaseKeyMessages.getString("releasekey.sign.passphrase.question",
							"Type the passphrase of the key %s"),
						KeyRows.grouped(request.fingerprint())),
					String.format(ReleaseKeyMessages.getString("releasekey.sign.passphrase.file",
						"to sign %s."), PrintableText.neutralize(request.file().toString())),
					field,
					ReleaseKeyMessages.getString("releasekey.sign.passphrase.once",
						"It is used for this one signature and not kept.") },
			JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null,
			new Object[] { sign, cancel }, sign);
		JDialog dialog = pane.createDialog(parent,
			ReleaseKeyMessages.getString("releasekey.sign.passphrase.title", "Key passphrase"));
		dialog.addWindowFocusListener(new RequestFocusListener(field));
		HierarchyListener closing = event -> {
			if (!parent.isDisplayable())
			{
				pane.setValue(cancel);
			}
		};
		parent.addHierarchyListener(closing);
		dialog.setVisible(true);
		parent.removeHierarchyListener(closing);
		dialog.dispose();
		char[] typed = field.getPassword();
		field.setText("");
		if (sign.equals(pane.getValue()) && parent.isDisplayable())
		{
			return Optional.of(typed);
		}
		Arrays.fill(typed, '\0');
		return Optional.empty();
	}
}
