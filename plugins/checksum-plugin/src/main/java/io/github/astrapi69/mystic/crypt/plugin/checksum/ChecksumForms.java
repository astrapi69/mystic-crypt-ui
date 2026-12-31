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
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import java.awt.Component;
import java.awt.event.ActionListener;
import java.io.File;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import net.miginfocom.swing.MigLayout;

/**
 * The pieces the tool windows of this plugin share: a path field with the button that fills it in,
 * a named button with its tooltip, named fields and areas, the file chooser behind that button and
 * the message of a failure. They were private helpers of {@link ChecksumAndMacPanel} until the
 * signature check became their second user (#1257).
 */
final class ChecksumForms
{

	private ChecksumForms()
	{
	}

	/**
	 * Puts a path field next to the button that fills it in, so the field still takes the width the
	 * form gives its second column while the button keeps only the width it needs
	 *
	 * @param pathField
	 *            the field that holds the path
	 * @param browseButton
	 *            the button that opens the file chooser for that field
	 * @return the row to add to the form
	 */
	static JPanel fileRow(final JTextField pathField, final JButton browseButton)
	{
		JPanel row = new JPanel(new MigLayout("insets 0, gap 6", "[grow,fill][]", "[]"));
		row.setOpaque(false);
		row.add(pathField, "growx");
		row.add(browseButton);
		return row;
	}

	/**
	 * A button with the name it is looked up by, what it does and the tooltip that says so
	 *
	 * @param name
	 *            the name the button is looked up by
	 * @param text
	 *            the text on the button
	 * @param listener
	 *            what the button does
	 * @param tooltip
	 *            what the button is for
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
	 * Names a text area that wraps its lines and says in a tooltip what it holds
	 *
	 * @param textArea
	 *            the area to configure
	 * @param name
	 *            the name the area is looked up by
	 * @param tooltip
	 *            the tooltip explaining the area
	 */
	static void configure(final JTextArea textArea, final String name, final String tooltip)
	{
		textArea.setName(name);
		textArea.setLineWrap(true);
		textArea.setToolTipText(tooltip);
	}

	/**
	 * Configures a text area as {@link #configure(JTextArea, String, String)} does, for an answer
	 * the user reads and does not type
	 *
	 * @param textArea
	 *            the area to configure
	 * @param name
	 *            the name the area is looked up by
	 * @param tooltip
	 *            the tooltip explaining the area
	 */
	static void configureReadOnly(final JTextArea textArea, final String name, final String tooltip)
	{
		configure(textArea, name, tooltip);
		textArea.setEditable(false);
	}

	/**
	 * Names a text field and gives it the width it is never laid out below - a text field reports a
	 * minimum width of nearly zero, which lets a narrow window collapse it to a sliver
	 *
	 * @param textField
	 *            the field to configure, a password field included
	 * @param name
	 *            the name the field is looked up by
	 * @param tooltip
	 *            the tooltip explaining the field
	 */
	static void configure(final JTextField textField, final String name, final String tooltip)
	{
		textField.setName(name);
		textField.setToolTipText(tooltip);
		ToolForm.sized(textField);
	}

	/**
	 * Lets the user pick a file, starting at the path the field's model holds, and writes the
	 * chosen path into the field - which is what carries it back into the model
	 *
	 * @param parent
	 *            the window the chooser belongs to
	 * @param target
	 *            the field the chosen path is written into
	 * @param currentPath
	 *            the path the model holds for that field
	 * @param approveText
	 *            the text of the chooser's button that takes the file
	 */
	static void chooseFile(final Component parent, final JTextField target,
		final String currentPath, final String approveText)
	{
		JFileChooser fileChooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		if (!currentPath.isBlank())
		{
			fileChooser.setSelectedFile(new File(currentPath));
		}
		if (fileChooser.showDialog(parent, approveText) == JFileChooser.APPROVE_OPTION)
		{
			target.setText(fileChooser.getSelectedFile().getAbsolutePath());
		}
	}

	/**
	 * What a failure has to say: its message, or the name of its type when it has none
	 *
	 * @param failure
	 *            what went wrong
	 * @return the text to show after "not ...: "
	 */
	static String message(final Throwable failure)
	{
		return failure.getMessage() != null
			? failure.getMessage()
			: failure.getClass().getSimpleName();
	}
}
