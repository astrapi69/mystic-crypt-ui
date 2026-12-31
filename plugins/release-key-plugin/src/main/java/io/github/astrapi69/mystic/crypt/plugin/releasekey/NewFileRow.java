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

import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The row in which a window is told the new file it writes a key into
 */
final class NewFileRow
{

	private final JPanel window;

	/** The new file as proposed, typed or chosen; the field writes into it */
	private final IModel<String> file;

	private final String browseButtonName;

	private final String suggestedName;

	private final JMTextField txtNewFile = new JMTextField(40);

	/**
	 * The row of a window, not in it yet
	 *
	 * @param window
	 *            the window
	 * @param file
	 *            what of the window's model holds the new file
	 * @param name
	 *            what the names of the components are made of: txt... and btnBrowse...
	 * @param suggestedName
	 *            the name the chooser starts with as long as no file is named
	 * @param tooltip
	 *            what the file is for
	 */
	NewFileRow(final JPanel window, final IModel<String> file, final String name,
		final String suggestedName, final String tooltip)
	{
		this.window = window;
		this.file = file;
		this.browseButtonName = "btnBrowse" + name;
		this.suggestedName = suggestedName;
		txtNewFile.setName("txt" + name);
		txtNewFile.setToolTipText(tooltip);
		txtNewFile.setPropertyModel(file);
	}

	/**
	 * Adds the row to the window
	 *
	 * @param tooltip
	 *            what is chosen with the button beside the field
	 */
	void addToTheWindow(final String tooltip)
	{
		ToolForm.sized(txtNewFile);
		window.add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.new.file", "New file:")));
		window.add(txtNewFile, ToolForm.FIELD + ", split 2");
		window.add(
			ReleaseKeyForms.button(browseButtonName, "...", event -> onBrowseNewFile(), tooltip));
	}

	/**
	 * Proposes the file beside the one of the primary key, until the user names another one
	 *
	 * @param primaryKeyRows
	 *            the rows with the file of the primary key
	 * @param proposal
	 *            what is proposed for a file of the primary key
	 */
	void followThePrimaryKey(final PrimaryKeyRows primaryKeyRows,
		final UnaryOperator<String> proposal)
	{
		primaryKeyRows.proposeBesideThePrimaryKey(new ProposedFile(txtNewFile), proposal);
	}

	private void onBrowseNewFile()
	{
		String named = file.getObject();
		JFileChooser chooser = ReleaseKeyForms.fileChooser(named.isBlank() ? suggestedName : named,
			ReleaseKeyMessages.getString("releasekey.subkey.chooser.new", "New file"));
		if (chooser.showSaveDialog(window) == JFileChooser.APPROVE_OPTION)
		{
			txtNewFile.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}
}
