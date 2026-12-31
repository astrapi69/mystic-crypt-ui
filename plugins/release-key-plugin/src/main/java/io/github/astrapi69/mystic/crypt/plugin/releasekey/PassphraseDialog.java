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

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;

import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;

/**
 * The dialog that asks for the passphrase of a key, for one use. The field asks for the focus when
 * the dialog shows, and it is emptied once the dialog is gone. The dialog closes with its window
 */
final class PassphraseDialog
{

	private PassphraseDialog()
	{
	}

	/**
	 * Asks for the passphrase
	 *
	 * @param parent
	 *            the window that asks
	 * @param question
	 *            the lines above the field: whose passphrase, and what for
	 * @param action
	 *            what stands on the button that goes on
	 * @return a fresh array with the passphrase typed, or empty when the user cancelled
	 */
	static Optional<char[]> ask(final JComponent parent, final List<String> question,
		final String action)
	{
		String cancel = ReleaseKeyMessages.getString("releasekey.key.passphrase.cancel", "Cancel");
		JPasswordField field = new JPasswordField(24);
		field.setName("txtAskedPassphrase");
		Object[] lines = Stream.concat(question.stream(),
			Stream.of(field, ReleaseKeyMessages.getString("releasekey.key.passphrase.once",
				"It is used for this one step and not kept.")))
			.toArray();
		JOptionPane pane = new JOptionPane(lines, JOptionPane.QUESTION_MESSAGE,
			JOptionPane.DEFAULT_OPTION, null, new Object[] { action, cancel }, action);
		Object answer = OwnedDialogs.answer(parent, pane,
			ReleaseKeyMessages.getString("releasekey.key.passphrase.title", "Key passphrase"),
			field);
		char[] typed = field.getPassword();
		field.setText("");
		if (action.equals(answer))
		{
			return Optional.of(typed);
		}
		Arrays.fill(typed, '\0');
		return Optional.empty();
	}
}
