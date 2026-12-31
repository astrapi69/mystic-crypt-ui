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

import java.util.List;
import java.util.Optional;

import javax.swing.JComponent;

/**
 * Asks what the window that extends the expiry of a subkey has to know, in a dialog that says first
 * which day takes the place of which
 */
final class ExtensionDialogs implements ExtensionQuestions
{

	@Override
	public Optional<char[]> passphrase(final JComponent parent, final ExtensionTask task)
	{
		return PassphraseDialog.ask(parent, question(task),
			ReleaseKeyMessages.getString("releasekey.extend.button.extend", "Extend the Expiry"));
	}

	private static List<String> question(final ExtensionTask task)
	{
		return List.of(
			String.format(ReleaseKeyMessages.getString("releasekey.extend.passphrase.subkey",
				"The subkey %s"), KeyRows.grouped(task.subkey().fingerprint())),
			String.format(
				ReleaseKeyMessages.getString("releasekey.extend.passphrase.days",
					"expires on %s from now on, no longer on %s. It stays the same key."),
				task.expires(), KeyRows.dayOf(task.subkey().expires())),
			ReleaseKeyMessages.getString("releasekey.extend.passphrase.leaked",
				"If somebody else may have its secret part, do not extend it: cancel and revoke it."),
			String.format(
				ReleaseKeyMessages.getString("releasekey.subkey.passphrase.question",
					"Type the passphrase of the primary key %s"),
				KeyRows.grouped(task.primaryKey())));
	}
}
