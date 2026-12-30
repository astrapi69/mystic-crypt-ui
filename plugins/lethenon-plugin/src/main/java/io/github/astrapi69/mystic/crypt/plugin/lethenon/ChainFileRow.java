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

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The row of a lethenon window that says which chain file an action works on (#804, the
 * maintainer's decision A2 of 10 December 2026): the chain file the plugin's settings name, shown
 * as text, or, while they name none or a file that is not there, the chain file field and its
 * button. The field stays the one the window's model is bound to, prefilled from the settings, so
 * the action reads the file the text shows. One component for every window that works on a chain,
 * so they cannot drift apart.
 */
final class ChainFileRow
{

	private final Locale locale;

	private final JMTextField txtChainFile;

	private final JMTextField txtChainFromSettings;

	private final JButton btnBrowseChainFile;

	/**
	 * Instantiates a new {@link ChainFileRow}
	 *
	 * @param locale
	 *            the language of the window
	 * @param chainFile
	 *            the window's chain file field, bound to its model
	 * @param browse
	 *            what the file chooser button does
	 */
	ChainFileRow(final Locale locale, final JMTextField chainFile, final Runnable browse)
	{
		this.locale = locale;
		this.txtChainFile = chainFile;
		txtChainFromSettings = AnswerFields.readOnly("txtChainFromSettings", text(
			"lethenon.input.tooltip.chain.from.settings",
			"the chain file the plugin's settings name; to work on another chain, change it there"));
		btnBrowseChainFile = LethenonSwing.button("btnBrowseChainFile", "...",
			event -> browse.run(),
			text("lethenon.input.tooltip.browse.chain.file", "pick the chain file on your disk"));
	}

	/**
	 * The chain file a window takes from the settings without a field
	 *
	 * @param chainFile
	 *            the chain file the settings hold
	 * @return the file, or nothing while the settings name none, or a name that is no file there
	 */
	static Optional<Path> configured(final String chainFile)
	{
		if (chainFile == null || chainFile.isBlank())
		{
			return Optional.empty();
		}
		try
		{
			Path named = Path.of(chainFile.trim());
			return Files.isRegularFile(named) ? Optional.of(named) : Optional.empty();
		}
		catch (InvalidPathException noFileName)
		{
			return Optional.empty();
		}
	}

	/**
	 * Adds the row to a window's form and shows the chain file of the settings, or the field
	 *
	 * @param form
	 *            the form, laid out by {@link ToolForm}
	 */
	void addTo(final JPanel form)
	{
		form.add(new JLabel(text("lethenon.input.label.chain.file", "Chain file:")));
		form.add(txtChainFromSettings, ToolForm.FIELD + ", hidemode 3");
		form.add(txtChainFile, "growx, split 2, hidemode 3");
		form.add(btnBrowseChainFile, "alignx left, width pref!, hidemode 3");
		show(configured(LethenonSettingsContribution.chainFile()));
	}

	private void show(final Optional<Path> configured)
	{
		configured.ifPresent(
			chainFile -> AnswerFields.setText(txtChainFromSettings, chainFile.toString()));
		txtChainFromSettings.setVisible(configured.isPresent());
		txtChainFile.setVisible(configured.isEmpty());
		btnBrowseChainFile.setVisible(configured.isEmpty());
	}

	private String text(final String key, final String defaultValue)
	{
		return LethenonMessages.getString(key, defaultValue, locale);
	}
}
