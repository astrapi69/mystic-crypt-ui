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

import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.PrintableText;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;

/**
 * Asks what the window that publishes a public key has to know, in a dialog that names what
 * everybody will see. Enter cancels, since no key server forgets a key
 */
final class PublishingDialogs implements PublishingQuestions
{

	@Override
	public boolean mayPublish(final JComponent parent, final ChosenPublicKey key,
		final List<KeyServer> servers)
	{
		JButton publish = new JButton(
			ReleaseKeyMessages.getString("releasekey.publish.question.publish", "Publish the Key"));
		JButton cancel = new JButton(
			ReleaseKeyMessages.getString("releasekey.key.passphrase.cancel", "Cancel"));
		JOptionPane pane = TextAsWritten.on(new JOptionPane(null, JOptionPane.WARNING_MESSAGE,
			JOptionPane.DEFAULT_OPTION, null, new Object[] { publish, cancel }, cancel));
		pane.setMessage(question(key, servers).toArray());
		publish.addActionListener(event -> pane.setValue(publish));
		cancel.addActionListener(event -> pane.setValue(cancel));
		return publish.equals(OwnedDialogs.answer(parent, pane,
			ReleaseKeyMessages.getString("releasekey.title.publish", "Publish the Public Key"),
			cancel));
	}

	private static List<String> question(final ChosenPublicKey key, final List<KeyServer> servers)
	{
		List<String> lines = new ArrayList<>();
		lines.add(String.format(ReleaseKeyMessages.getString("releasekey.publish.question.key",
			"The public key %s is sent to:"), KeyRows.grouped(key.fingerprint())));
		servers.forEach(server -> lines.add("    " + server.address()));
		if (!key.userIds().isEmpty())
		{
			lines.add(ReleaseKeyMessages.getString("releasekey.publish.question.user.ids",
				"Everybody can then read these user IDs, with the mail addresses in them:"));
			key.userIds().forEach(userId -> lines.add("    " + PrintableText.neutralize(userId)));
		}
		lines.add(ReleaseKeyMessages.getString("releasekey.publish.question.final",
			"A key server does not forget a key: this cannot be taken back."));
		return lines;
	}
}
