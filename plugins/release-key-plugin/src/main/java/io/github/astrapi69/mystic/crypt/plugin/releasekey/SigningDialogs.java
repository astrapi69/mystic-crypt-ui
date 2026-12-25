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

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;

import io.github.astrapi69.mystic.crypt.signing.SigningRequest;
import io.github.astrapi69.mystic.crypt.text.PrintableText;
import io.github.astrapi69.swing.listener.RequestFocusListener;

/**
 * Asks the questions of a signing with dialogs of the application
 */
final class SigningDialogs implements SigningQuestions
{

	@Override
	public boolean mayReplace(final JComponent parent, final Path signature)
	{
		String replace = ReleaseKeyMessages.getString("releasekey.sign.replace.yes", "Replace");
		String keep = ReleaseKeyMessages.getString("releasekey.sign.replace.no", "Keep it");
		int answer = JOptionPane.showOptionDialog(parent,
			String.format(
				ReleaseKeyMessages.getString("releasekey.sign.replace.question",
					"There is already a signature: %s"),
				PrintableText.neutralize(signature.toString())),
			ReleaseKeyMessages.getString("releasekey.sign.replace.title", "Replace the signature?"),
			JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null,
			new Object[] { replace, keep }, keep);
		return answer == 0;
	}

	/**
	 * {@inheritDoc}
	 * <p>
	 * The field asks for the focus when the dialog shows, and it is emptied once the dialog is gone
	 */
	@Override
	public Optional<char[]> passphrase(final JComponent parent, final SigningRequest request)
	{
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
						"It is used for this one signature and then overwritten.") },
			JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null,
			new Object[] { sign, cancel }, sign);
		JDialog dialog = pane.createDialog(parent,
			ReleaseKeyMessages.getString("releasekey.sign.passphrase.title", "Key passphrase"));
		dialog.addWindowFocusListener(new RequestFocusListener(field));
		dialog.setVisible(true);
		dialog.dispose();
		char[] typed = field.getPassword();
		field.setText("");
		if (sign.equals(pane.getValue()))
		{
			return Optional.of(typed);
		}
		Arrays.fill(typed, '\0');
		return Optional.empty();
	}
}
