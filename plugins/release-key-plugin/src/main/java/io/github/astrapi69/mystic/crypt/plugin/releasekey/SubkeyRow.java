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

import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMComboBox;

/**
 * The row in which a window is told which subkey of the release key it works on, and the line that
 * says how many there are to choose from
 */
final class SubkeyRow
{

	private final JPanel window;

	/** The chosen subkey, null when none is; the list writes into it */
	private final IModel<SigningKey> chosen;

	private final JMComboBox<SigningKey, ComboBoxModel<SigningKey>> cmbSubkey = new JMComboBox<>();

	private final JLabel lblSubkeys = TextAsWritten.label(" ");

	/**
	 * The row of a window, not in it yet
	 *
	 * @param window
	 *            the window
	 * @param chosen
	 *            what of the window's model holds the chosen subkey
	 * @param name
	 *            what the names of the components are made of: cmb... and lbl...s
	 * @param tooltip
	 *            which subkey is chosen here
	 */
	SubkeyRow(final JPanel window, final IModel<SigningKey> chosen, final String name,
		final String tooltip)
	{
		this.window = window;
		this.chosen = chosen;
		cmbSubkey.setName("cmb" + name);
		cmbSubkey.setRenderer(TextAsWritten.on(new KeyChoiceRenderer()));
		cmbSubkey.setToolTipText(tooltip);
		cmbSubkey.setPropertyModel(chosen);
		lblSubkeys.setName("lbl" + name + "s");
	}

	/**
	 * Adds the row to the window
	 *
	 * @param label
	 *            what stands before the list
	 */
	void addToTheWindow(final String label)
	{
		window.add(new JLabel(label));
		window.add(cmbSubkey, ToolForm.FIELD);
		window.add(lblSubkeys, ToolForm.RESULT_LINE);
	}

	/**
	 * Offers the subkeys of another release key, or those of the same one read again
	 *
	 * @param subkeys
	 *            the subkeys to choose from
	 * @param preferred
	 *            the one to start with, null for none
	 * @param message
	 *            how many there are, or why there is none
	 */
	void offer(final List<SigningKey> subkeys, final SigningKey preferred, final String message)
	{
		cmbSubkey.setModel(new DefaultComboBoxModel<>(subkeys.toArray(SigningKey[]::new)));
		cmbSubkey.setSelectedItem(preferred);
		// the combo box writes no key that is none, nor the first one, which its new model starts
		// with
		chosen.setObject(preferred);
		lblSubkeys.setText(message);
	}
}
