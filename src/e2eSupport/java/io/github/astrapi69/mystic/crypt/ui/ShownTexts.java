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
package io.github.astrapi69.mystic.crypt.ui;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.text.JTextComponent;

import org.assertj.swing.edt.GuiActionRunner;

/**
 * The texts a window or a part of it holds: its labels, buttons, text fields and the names of table
 * columns
 */
final class ShownTexts
{

	private ShownTexts()
	{
	}

	/**
	 * Which of the given texts are not there
	 *
	 * @param shown
	 *            the window or the part of it
	 * @param texts
	 *            the texts to look for, each the whole text of a component
	 * @return the missing ones, empty when all are there
	 */
	static List<String> missingIn(final Component shown, final String... texts)
	{
		List<String> found = in(shown);
		return List.of(texts).stream().filter(text -> !found.contains(text)).toList();
	}

	/**
	 * Every text there is, also of components that are not visible at the moment
	 *
	 * @param shown
	 *            the window or the part of it
	 * @return the texts, in the order the components were added
	 */
	static List<String> in(final Component shown)
	{
		return GuiActionRunner.execute(() -> textsOf(shown));
	}

	private static List<String> textsOf(final Component component)
	{
		List<String> texts = new ArrayList<>();
		switch (component)
		{
			case JLabel label -> texts.add(label.getText());
			case AbstractButton button -> texts.add(button.getText());
			case JTextComponent text -> texts.add(text.getText());
			case JTable table -> {
				for (int column = 0; column < table.getColumnCount(); column++)
				{
					texts.add(table.getColumnName(column));
				}
			}
			default -> {
				// holds no text of its own
			}
		}
		if (component instanceof Container container)
		{
			for (Component child : container.getComponents())
			{
				texts.addAll(textsOf(child));
			}
		}
		return texts;
	}
}
