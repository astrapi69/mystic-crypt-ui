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

import java.util.Locale;
import java.util.Optional;

import javax.swing.JComponent;
import javax.swing.JOptionPane;

import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * Asks under which name a recipient is saved in the address book (#1281)
 */
interface ContactNameQuestion
{

	/**
	 * Asks with a dialog that closes with the window that asks, which is how locking the workspace
	 * takes the question back
	 */
	ContactNameQuestion ASK = (parent, address, network, locale) -> {
		String save = LethenonMessages.getString("lethenon.contact.button.save.now", "Save",
			locale);
		String cancel = LethenonMessages.getString("lethenon.contact.button.cancel", "Cancel",
			locale);
		JMTextField field = new JMTextField(24);
		field.setPropertyModel(BaseModel.of(""));
		field.setName("txtContactName");
		field.setToolTipText(LethenonMessages.getString("lethenon.contact.tooltip.name",
			"the name you will choose this recipient by; no other recipient on this network has it",
			locale));
		JOptionPane pane = new JOptionPane(
			new Object[] {
					LethenonMessages.getString("lethenon.contact.question",
						"Under which name do you want to save this recipient?", locale),
					LethenonMessages.format("lethenon.contact.which", "{0}, {1}", locale,
						LongValues.shortened(address, locale), network.displayName(locale)),
					field,
					LethenonMessages.getString("lethenon.contact.where",
						"It becomes an entry of this vault; rename or delete it there.", locale) },
			JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null,
			new Object[] { save, cancel }, save);
		Object answer = OwnedDialogs.answer(parent, pane,
			LethenonMessages.getString("lethenon.contact.title", "Save the recipient", locale),
			field);
		return save.equals(answer) ? Optional.of(field.getText()) : Optional.empty();
	};

	/**
	 * Asks for the name
	 *
	 * @param parent
	 *            the window
	 * @param address
	 *            the address that is saved
	 * @param network
	 *            the network the address names
	 * @param locale
	 *            the language of the window
	 * @return the name as typed, or empty when the person cancelled or the window was closed
	 */
	Optional<String> ask(JComponent parent, String address, WalletNetwork network, Locale locale);
}
