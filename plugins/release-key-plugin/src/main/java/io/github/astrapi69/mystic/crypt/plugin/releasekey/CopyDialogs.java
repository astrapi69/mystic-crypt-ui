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

import java.awt.Font;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;

import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Asks for the passphrases of a copy in one dialog, and again with the reason as long as they
 * cannot be used. A copy for the offline media keeps the passphrase of the keys unless the user
 * wants another one; the copy for a build server always gets its own
 */
final class CopyDialogs implements CopyQuestions
{

	@Override
	public Optional<CopyPassphrases> passphrases(final JComponent parent, final KeyCopyTask task)
	{
		String refusal = "";
		while (true)
		{
			Form form = new Form(task, refusal);
			boolean goOn = form.isAnswered(parent);
			char[] repeated = form.repeated();
			CopyPassphrases typed = form.typed();
			form.empty();
			try
			{
				Optional<String> reason = typed.refusalFor(task.purpose(), repeated);
				if (goOn && reason.isEmpty())
				{
					return Optional.of(typed);
				}
				typed.overwrite();
				if (!goOn)
				{
					return Optional.empty();
				}
				refusal = reason.get();
			}
			finally
			{
				Arrays.fill(repeated, '\0');
			}
		}
	}

	/** The fields of one showing of the dialog */
	private static final class Form
	{

		private final KeyCopyTask task;

		private final String refusal;

		private final JPasswordField txtOpening = field("txtOpeningPassphrase");

		private final JCheckBox chkSame = new JCheckBox(ReleaseKeyMessages.getString(
			"releasekey.copy.passphrase.same", "Protect the copy with the same passphrase"));

		private final JPasswordField txtCopy = field("txtCopyPassphrase");

		private final JPasswordField txtRepeated = field("txtRepeatedPassphrase");

		private Form(final KeyCopyTask task, final String refusal)
		{
			this.task = task;
			this.refusal = refusal;
			chkSame.setName("chkSamePassphrase");
			chkSame.setSelected(task.purpose() == CopyPurpose.OFFLINE_MEDIA);
			chkSame.addActionListener(event -> followTheCheckBox());
			followTheCheckBox();
		}

		private static JPasswordField field(final String name)
		{
			JPasswordField field = new JPasswordField(24);
			field.setName(name);
			return field;
		}

		private void followTheCheckBox()
		{
			txtCopy.setEnabled(!chkSame.isSelected());
			txtRepeated.setEnabled(!chkSame.isSelected());
		}

		/** Shows the dialog and says whether the user went on */
		private boolean isAnswered(final JComponent parent)
		{
			String action = ReleaseKeyMessages.getString("releasekey.copy.passphrase.copy",
				"Copy the Keys");
			String cancel = ReleaseKeyMessages.getString("releasekey.key.passphrase.cancel",
				"Cancel");
			JOptionPane pane = new JOptionPane(lines().toArray(), JOptionPane.QUESTION_MESSAGE,
				JOptionPane.DEFAULT_OPTION, null, new Object[] { action, cancel }, action);
			return action.equals(OwnedDialogs.answer(parent, pane, ReleaseKeyMessages.getString(
				"releasekey.copy.passphrase.title", "Passphrases of the copy"), txtOpening));
		}

		private List<Object> lines()
		{
			List<Object> lines = new ArrayList<>();
			if (!refusal.isEmpty())
			{
				JLabel reason = TextAsWritten.label(refusal);
				reason.setName("lblPassphraseRefusal");
				reason.setFont(reason.getFont().deriveFont(Font.BOLD));
				lines.add(reason);
			}
			lines.add(ReleaseKeyMessages.getString("releasekey.copy.passphrase.question",
				"Type the passphrase that opens the chosen keys:"));
			task.keys().forEach(key -> lines.add(KeyRows.grouped(key.fingerprint())));
			lines.add(txtOpening);
			lines.add(String.format(
				ReleaseKeyMessages.getString("releasekey.copy.passphrase.files",
					"The copy goes into %s."),
				task.copies().stream().map(copy -> PrintableText.neutralize(copy.toString()))
					.collect(Collectors.joining(", "))));
			if (task.purpose() == CopyPurpose.OFFLINE_MEDIA)
			{
				lines.add(chkSame);
			}
			lines.add(ReleaseKeyMessages.getString("releasekey.copy.passphrase.of.the.copy",
				"The passphrase of the copy, twice:"));
			lines.add(txtCopy);
			lines.add(txtRepeated);
			lines.add(ReleaseKeyMessages.getString("releasekey.copy.passphrase.once",
				"They are used for this one step and not kept."));
			return lines;
		}

		private CopyPassphrases typed()
		{
			char[] opening = txtOpening.getPassword();
			return new CopyPassphrases(opening,
				chkSame.isSelected() ? opening.clone() : txtCopy.getPassword());
		}

		private char[] repeated()
		{
			return chkSame.isSelected() ? txtOpening.getPassword() : txtRepeated.getPassword();
		}

		private void empty()
		{
			txtOpening.setText("");
			txtCopy.setText("");
			txtRepeated.setText("");
		}
	}
}
