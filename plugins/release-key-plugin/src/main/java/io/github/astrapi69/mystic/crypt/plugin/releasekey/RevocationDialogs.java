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
import java.util.Optional;

import javax.swing.JComponent;

/**
 * Asks what the window that revokes a subkey has to know, in a dialog that says first what cannot
 * be taken back
 */
final class RevocationDialogs implements RevocationQuestions
{

	@Override
	public Optional<char[]> passphrase(final JComponent parent, final RevocationTask task)
	{
		return PassphraseDialog.ask(parent, question(task),
			ReleaseKeyMessages.getString("releasekey.revoke.button.revoke", "Revoke the Subkey"));
	}

	private static List<String> question(final RevocationTask task)
	{
		boolean inOtherHands = task.reason() == RevocationReason.IN_OTHER_HANDS;
		List<String> lines = new ArrayList<>(
			inOtherHands ? whatOtherHandsMean(task) : whatReplacedMeans(task));
		lines.add(ReleaseKeyMessages.getString("releasekey.revoke.passphrase.final",
			"Once the new file is imported or published, it cannot be taken back."));
		if (task.leavesNoneThatSigns())
		{
			lines.add(inOtherHands
				? ReleaseKeyMessages.getString("releasekey.revoke.passphrase.other.hands.last",
					"No other subkey of this key can sign now: make a new one right afterwards.")
				: ReleaseKeyMessages.getString("releasekey.revoke.passphrase.last",
					"No other subkey of this key can sign now: make a new one first."));
		}
		lines
			.add(String.format(
				ReleaseKeyMessages.getString("releasekey.subkey.passphrase.question",
					"Type the passphrase of the primary key %s"),
				KeyRows.grouped(task.primaryKey())));
		return lines;
	}

	private static List<String> whatReplacedMeans(final RevocationTask task)
	{
		return List.of(
			String.format(ReleaseKeyMessages.getString("releasekey.revoke.passphrase.subkey",
				"The subkey %s is revoked as superseded."), KeyRows.grouped(task.subkey())),
			ReleaseKeyMessages.getString("releasekey.revoke.passphrase.meaning",
				"What it signed before still counts, and nothing it signs from now on does."),
			ReleaseKeyMessages.getString("releasekey.revoke.passphrase.leaked",
				"If somebody else may have its secret part, this is the wrong reason: cancel and "
					+ "choose the other one."));
	}

	private static List<String> whatOtherHandsMean(final RevocationTask task)
	{
		return List.of(
			String.format(
				ReleaseKeyMessages.getString("releasekey.revoke.passphrase.other.hands.subkey",
					"The subkey %s is revoked because somebody else has it or may have it."),
				KeyRows.grouped(task.subkey())),
			ReleaseKeyMessages.getString("releasekey.revoke.passphrase.other.hands.meaning",
				"Nothing it ever signed counts any more, the releases you published among them."),
			ReleaseKeyMessages.getString("releasekey.revoke.passphrase.other.hands.replaced",
				"If it was only replaced, this is the wrong reason: cancel and choose the other "
					+ "one."));
	}
}
