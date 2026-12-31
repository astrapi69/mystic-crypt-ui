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

import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JOptionPane;

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Asks whether gpg may take a file, in a dialog that names every key of it and what it brings.
 * Enter cancels, since this window takes nothing out of a GnuPG home again
 */
final class ImportDialogs implements ImportQuestions
{

	@Override
	public boolean mayImport(final JComponent parent, final ImportProposal proposal)
	{
		JButton take = new JButton(
			ReleaseKeyMessages.getString("releasekey.import.question.import", "Import the File"));
		JButton cancel = new JButton(
			ReleaseKeyMessages.getString("releasekey.key.passphrase.cancel", "Cancel"));
		JOptionPane pane = TextAsWritten.on(new JOptionPane(null,
			warnings(proposal).isEmpty()
				? JOptionPane.QUESTION_MESSAGE
				: JOptionPane.WARNING_MESSAGE,
			JOptionPane.DEFAULT_OPTION, null, new Object[] { take, cancel }, cancel));
		pane.setMessage(question(proposal).toArray());
		take.addActionListener(event -> pane.setValue(take));
		cancel.addActionListener(event -> pane.setValue(cancel));
		return take.equals(OwnedDialogs.answer(parent, pane,
			ReleaseKeyMessages.getString("releasekey.title.import", "Import a File into GnuPG"),
			cancel));
	}

	private static List<String> question(final ImportProposal proposal)
	{
		List<String> lines = new ArrayList<>();
		lines.add(String.format(
			ReleaseKeyMessages.getString("releasekey.import.question.file",
				"gpg takes the file %s"),
			PrintableText.neutralize(proposal.task().file().toString())));
		lines.add(String.format(
			ReleaseKeyMessages.getString("releasekey.import.question.home",
				"into the GnuPG home %s:"),
			PrintableText.neutralize(proposal.task().home().toString())));
		proposal.held().stream().map(KeyRingState::userId).filter(userId -> !userId.isBlank())
			.forEach(userId -> lines.add("    " + PrintableText.neutralize(userId)));
		proposal.changes().forEach(change -> lines.add("    " + KeyChanges.lineOf(change)));
		lines.addAll(warnings(proposal));
		return lines;
	}

	private static List<String> warnings(final ImportProposal proposal)
	{
		List<String> warnings = new ArrayList<>();
		if (proposal.changes().stream().anyMatch(KeyChange::bringsAPrimaryKey))
		{
			warnings.add(ReleaseKeyMessages.getString("releasekey.import.warning.primary",
				"The file holds the secret part of the primary key. If you keep that offline, "
					+ "cancel: it would be on this computer as well."));
		}
		if (proposal.changes().stream().anyMatch(KeyChange::endsAPrimaryKey))
		{
			warnings.add(ReleaseKeyMessages.getString("releasekey.import.warning.revoked",
				"The file revokes the primary key: nothing signed with it counts any more, and "
					+ "this cannot be taken back."));
		}
		return warnings;
	}
}
