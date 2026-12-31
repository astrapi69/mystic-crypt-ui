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

import java.util.function.UnaryOperator;

import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * The file a window proposes in a field. A new proposal takes the place of the last one, and of
 * nothing the user typed or chose
 */
final class ProposedFile
{

	private final JTextField field;

	private String lastProposal = "";

	/**
	 * Proposals for a field
	 *
	 * @param field
	 *            the field, empty as long as nothing is proposed
	 */
	ProposedFile(final JTextField field)
	{
		this.field = field;
	}

	/**
	 * Proposes a file, unless the user named another one
	 *
	 * @param file
	 *            the proposal, or empty for none
	 */
	void propose(final String file)
	{
		if (field.getText().equals(lastProposal))
		{
			lastProposal = file;
			field.setText(file);
		}
	}

	/**
	 * Proposes a file again whenever another field changes
	 *
	 * @param source
	 *            the field that is followed
	 * @param proposal
	 *            what is proposed for the text of that field
	 */
	void follow(final JTextField source, final UnaryOperator<String> proposal)
	{
		source.getDocument().addDocumentListener(new DocumentListener()
		{

			@Override
			public void insertUpdate(final DocumentEvent event)
			{
				propose(proposal.apply(source.getText()));
			}

			@Override
			public void removeUpdate(final DocumentEvent event)
			{
				propose(proposal.apply(source.getText()));
			}

			@Override
			public void changedUpdate(final DocumentEvent event)
			{
				propose(proposal.apply(source.getText()));
			}
		});
	}
}
