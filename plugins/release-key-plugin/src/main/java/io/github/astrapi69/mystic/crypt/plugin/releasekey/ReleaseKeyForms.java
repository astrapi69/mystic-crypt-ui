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

import java.awt.Component;
import java.awt.event.ActionListener;
import java.io.File;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JTextField;

import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;

/**
 * The parts the windows of this plugin are built from
 */
final class ReleaseKeyForms
{

	private ReleaseKeyForms()
	{
	}

	/**
	 * A button with the name the tests find it by
	 *
	 * @param name
	 *            the component's name
	 * @param text
	 *            what stands on it
	 * @param listener
	 *            what a click does
	 * @param tooltip
	 *            what it is for
	 * @return the button
	 */
	static JButton button(final String name, final String text, final ActionListener listener,
		final String tooltip)
	{
		JButton button = new JButton(text);
		button.setName(name);
		button.addActionListener(listener);
		button.setToolTipText(tooltip);
		return button;
	}

	/**
	 * A chooser for one file
	 *
	 * @param named
	 *            the file it starts with, blank for none
	 * @param title
	 *            the title of its dialog
	 * @return the chooser
	 */
	static JFileChooser fileChooser(final String named, final String title)
	{
		JFileChooser chooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		chooser.setDialogTitle(title);
		if (!named.isBlank())
		{
			chooser.setSelectedFile(new File(named));
		}
		return chooser;
	}

	/**
	 * Lets the user choose a GnuPG home and writes it into the field, which is bound to the model
	 * of its window; nothing is written when the user cancels
	 *
	 * @param parent
	 *            the window
	 * @param home
	 *            the field with the home as typed so far, where the choice starts
	 */
	static void chooseGnuPgHome(final Component parent, final JTextField home)
	{
		JFileChooser chooser = TextAsWritten.inTheNamesOf(
			new JFileChooser(ReleaseKeySettingsContribution.homeOf(home.getText()).toFile()));
		chooser
			.setDialogTitle(ReleaseKeyMessages.getString("releasekey.chooser.title", "GnuPG home"));
		chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		// ~/.gnupg is a hidden directory, and a chooser that hides it cannot choose it
		chooser.setFileHidingEnabled(false);
		if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION)
		{
			home.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}
}
