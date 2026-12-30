/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.plugin.api;

import java.io.File;

import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.filechooser.FileView;
import javax.swing.plaf.basic.BasicHTML;

import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * Shows a text the way it is written.
 * <p>
 * Swing takes a text that begins with {@code <html>} as markup, in a label, a button, a tooltip,
 * the cell of a table, a tree or a list, and in every line of a message. A name is not markup: the
 * name of a file, of an entry or of a node, an alias, a message of an exception. Whatever shows one
 * of these goes through this class, so it stands on the screen as it stands in the file.
 */
public final class TextAsWritten
{

	/** The switch Swing reads from a component before it takes its text as markup */
	private static final String NO_MARKUP = "html.disable";

	private TextAsWritten()
	{
	}

	/**
	 * Lets the component show its text as written. For an option pane this has to be said before
	 * its message is set
	 *
	 * @param <T>
	 *            the type of the component
	 * @param component
	 *            the component: a label, the renderer of a cell, an option pane
	 * @return the same component
	 */
	public static <T extends JComponent> T on(final T component)
	{
		component.putClientProperty(NO_MARKUP, Boolean.TRUE);
		return component;
	}

	/**
	 * A label that shows every text it is given as written
	 *
	 * @param text
	 *            its first text
	 * @return the label
	 */
	public static JLabel label(final String text)
	{
		JLabel label = on(new JLabel());
		label.setText(text);
		return label;
	}

	/**
	 * Lets a table show the texts of its cells as written, and keeps it so when the look of the
	 * application changes: a look can bring renderers of its own
	 *
	 * @param <T>
	 *            the type of the table
	 * @param table
	 *            the table
	 * @return the same table
	 */
	public static <T extends JTable> T inTheCellsOf(final T table)
	{
		onTheRendererOf(table);
		table.addPropertyChangeListener("UI", event -> onTheRendererOf(table));
		return table;
	}

	private static void onTheRendererOf(final JTable table)
	{
		if (table.getDefaultRenderer(Object.class)instanceof JComponent renderer)
		{
			on(renderer);
		}
	}

	/**
	 * Lets a file dialog show the names of files and folders as written. The dialog draws its rows
	 * with components of its own, so it is given names that no look takes as markup
	 * ({@link #plain(String)}); the file that is chosen is the file
	 *
	 * @param <T>
	 *            the type of the file dialog
	 * @param fileChooser
	 *            the file dialog
	 * @return the same file dialog
	 */
	public static <T extends JFileChooser> T inTheNamesOf(final T fileChooser)
	{
		fileChooser.setFileView(new FileView()
		{
			@Override
			public String getName(final File file)
			{
				String nameOfTheLook = fileChooser.getUI().getFileView(fileChooser).getName(file);
				return nameOfTheLook == null ? null : plain(nameOfTheLook);
			}
		});
		return fileChooser;
	}

	/**
	 * The text for a place that cannot be told how to take it, such as the title of a dialog. A
	 * space goes before a text that begins like markup, and every other text stays as it is
	 *
	 * @param text
	 *            the text, not {@code null}
	 * @return the text, which no component takes as markup
	 */
	public static String plain(final String text)
	{
		return BasicHTML.isHTMLString(text) ? " " + text : text;
	}

	/**
	 * The text for a place inside markup, where it is shown as written. Line breaks and tabs become
	 * a space, which is how markup shows them, and what a text component would act on instead of
	 * showing becomes {@code ?} ({@link PrintableText})
	 *
	 * @param text
	 *            the text, not {@code null}
	 * @return the text with every character of the markup spelled out
	 */
	public static String inMarkup(final String text)
	{
		return PrintableText.neutralize(text.replaceAll("\\R|\\t", " ")).replace("&", "&amp;")
			.replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
			.replace("'", "&#39;");
	}
}
