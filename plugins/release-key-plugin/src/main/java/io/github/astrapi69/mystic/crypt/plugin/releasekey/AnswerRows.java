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

import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMTextArea;

/**
 * The rows below the buttons of a window that works with a key, in which it says how its last
 * attempt ended: a bold line, and the details
 */
final class AnswerRows
{

	private final JPanel window;

	private final JLabel lblResult = TextAsWritten.label(" ");

	private final JMTextArea txtDetails;

	/**
	 * The rows of a window, not in it yet
	 *
	 * @param window
	 *            the window
	 * @param name
	 *            what the names of the components are made of: lbl...Result and txt...Details
	 * @param lines
	 *            how many lines the details show at least
	 * @param tooltip
	 *            what the details are about
	 */
	AnswerRows(final JPanel window, final String name, final int lines, final String tooltip)
	{
		this.window = window;
		lblResult.setName("lbl" + name + "Result");
		lblResult.setFont(lblResult.getFont().deriveFont(Font.BOLD));
		txtDetails = new JMTextArea(lines, 40);
		txtDetails.setName("txt" + name + "Details");
		txtDetails.setEditable(false);
		txtDetails.setLineWrap(true);
		txtDetails.setWrapStyleWord(true);
		txtDetails.setToolTipText(tooltip);
	}

	/** Adds the rows to the window */
	void addToTheWindow()
	{
		window.add(lblResult, ToolForm.RESULT_LINE);
		window.add(
			new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.details", "Details:")),
			"aligny top");
		window.add(ToolForm.scrolled(txtDetails), ToolForm.KEY_AREA);
	}

	/**
	 * Shows a report, from its first line on
	 *
	 * @param report
	 *            how the last attempt ended, or what is going on
	 */
	void show(final KeyReport report)
	{
		lblResult.setText(report.message());
		txtDetails.setText(report.details());
		txtDetails.setCaretPosition(0);
	}
}
