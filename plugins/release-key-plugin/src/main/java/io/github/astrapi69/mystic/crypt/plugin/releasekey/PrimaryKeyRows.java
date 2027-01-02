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

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The rows in which a window that needs the primary key itself is told which one it works on: those
 * of {@link ReleaseKeyRows}, and the file with the secret part of the primary key
 */
final class PrimaryKeyRows
{

	private final JPanel window;

	/** What the rows hold; every component below writes into it */
	private final PrimaryKeyChoiceModel modelObject;

	private final ReleaseKeyRows releaseKeyRows;

	private final JMTextField txtPrimaryKeyFile = new JMTextField(40);

	/**
	 * The rows of a window, not in it yet, for the configured home
	 *
	 * @param window
	 *            the window
	 * @param modelObject
	 *            what the rows hold
	 * @param whenChosen
	 *            what the window does once a key was chosen or the home was read
	 */
	PrimaryKeyRows(final JPanel window, final PrimaryKeyChoiceModel modelObject,
		final Runnable whenChosen)
	{
		this.window = window;
		this.modelObject = modelObject;
		this.releaseKeyRows = new ReleaseKeyRows(window, modelObject, whenChosen);
		txtPrimaryKeyFile.setName("txtPrimaryKeyFile");
		txtPrimaryKeyFile
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.primary.file",
				"the copy with the secret part of the primary key, on the offline medium; it is "
					+ "read, never changed"));
		txtPrimaryKeyFile.setPropertyModel(
			LambdaModel.of(modelObject::getPrimaryKeyFile, modelObject::setPrimaryKeyFile));
	}

	/** Adds the rows to the window */
	void addToTheWindow()
	{
		releaseKeyRows.addToTheWindow();
		ToolForm.sized(txtPrimaryKeyFile);
		window.add(new JLabel(ReleaseKeyMessages.getString("releasekey.subkey.label.primary.file",
			"File of the primary key:")));
		window.add(txtPrimaryKeyFile, ToolForm.FIELD + ", split 2");
		window.add(ReleaseKeyForms.button("btnBrowsePrimaryKeyFile", "...",
			event -> onBrowsePrimaryKeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.tooltip.browse.primary",
				"choose the copy of the primary key on the offline medium")));
	}

	/**
	 * Proposes a file in another field whenever the file of the primary key changes
	 *
	 * @param proposed
	 *            the proposals of the other field
	 * @param proposal
	 *            what is proposed for a file of the primary key
	 */
	void proposeBesideThePrimaryKey(final ProposedFile proposed,
		final UnaryOperator<String> proposal)
	{
		proposed.follow(txtPrimaryKeyFile, proposal);
	}

	/** Reads the primary keys of the home and starts with the one that is preferred, if any */
	void read()
	{
		releaseKeyRows.read();
	}

	private void onBrowsePrimaryKeyFile()
	{
		JFileChooser chooser = ReleaseKeyForms.fileChooser(modelObject.getPrimaryKeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.chooser.primary",
				"File of the primary key"));
		if (chooser.showOpenDialog(window) == JFileChooser.APPROVE_OPTION)
		{
			txtPrimaryKeyFile.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}
}
