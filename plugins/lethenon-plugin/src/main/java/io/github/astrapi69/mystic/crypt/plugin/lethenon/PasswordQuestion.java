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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;

import io.github.astrapi69.swing.listener.RequestFocusListener;

/**
 * Asks for the password of the wallet at the click on an action, for that action only (A2.2 of
 * #804): Send LETH, Mine a Pun, Sweep One-Time Payments, Show a Balance and a mining node have no
 * password field. The window overwrites the answer once the action is done, whether it succeeded or
 * not.
 */
interface PasswordQuestion
{

	/**
	 * Asks with a dialog, in the language the application started in. The field asks for the focus
	 * when the dialog shows, and it is emptied once the dialog is gone
	 */
	PasswordQuestion ASK = new PasswordQuestion()
	{
		@Override
		public Optional<char[]> ask(final JComponent parent, final String purpose)
		{
			Locale locale = Locale.getDefault();
			String open = text("lethenon.password.open", "Open the wallet", locale);
			String cancel = text("lethenon.password.cancel", "Cancel", locale);
			JPasswordField field = new JPasswordField(24);
			field.setName("txtAskedPassword");
			JOptionPane pane = new JOptionPane(
				new Object[] {
						LethenonMessages.format("lethenon.password.question",
							"Type the password of your wallet {0}.", locale, purpose),
						field,
						text("lethenon.password.once",
							"It is used for this once and then overwritten.", locale) },
				JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null,
				new Object[] { open, cancel }, open);
			JDialog dialog = pane.createDialog(parent,
				text("lethenon.password.title", "Wallet password", locale));
			dialog.addWindowFocusListener(new RequestFocusListener(field));
			dialog.setVisible(true);
			dialog.dispose();
			char[] typed = field.getPassword();
			field.setText("");
			return open.equals(pane.getValue()) ? Optional.of(typed) : wiped(typed);
		}

		private Optional<char[]> wiped(final char[] typed)
		{
			Arrays.fill(typed, '\0');
			return Optional.empty();
		}

		private String text(final String key, final String defaultValue, final Locale locale)
		{
			return LethenonMessages.getString(key, defaultValue, locale);
		}
	};

	/**
	 * Asks for the password
	 *
	 * @param parent
	 *            the window
	 * @param purpose
	 *            what the password is asked for, as the window says it, for example "to read its
	 *            balance"
	 * @return a fresh array with the password typed, which the caller overwrites, or empty when the
	 *         person cancelled
	 */
	Optional<char[]> ask(JComponent parent, String purpose);

	/**
	 * The reason a window gives when the person cancelled the question
	 *
	 * @param locale
	 *            the language of the window
	 * @return the reason
	 */
	static String cancelled(final Locale locale)
	{
		return LethenonMessages.getString("lethenon.password.cancelled",
			"you cancelled before the wallet was opened", locale);
	}
}
