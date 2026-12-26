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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.awt.Container;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JMenuBar;
import javax.swing.JTree;
import javax.swing.UIManager;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;

/**
 * Reads the look a window is in (#1004): the look and feel class {@code UIManager} holds and the UI
 * classes that draw a button, the menu bar and the tree, as one line. A window in a mixed look has
 * components from another package.
 */
final class LookReader
{

	private final Robot robot;

	LookReader(final Robot robot)
	{
		this.robot = robot;
	}

	/**
	 * The look of a dialog, read at one of its buttons
	 *
	 * @param button
	 *            the button
	 * @return the look, as one line
	 */
	String ofTheButton(final JButton button)
	{
		return lookOf(button, null, null);
	}

	/**
	 * The look of the main window with an open database, read at its menu bar and its tree
	 *
	 * @return the look, as one line
	 */
	String ofTheMainWindow()
	{
		return lookOf(null, menuBar(), new VaultSteps(robot).tree());
	}

	private JMenuBar menuBar()
	{
		Collection<JMenuBar> found = robot.finder()
			.findAll(new GenericTypeMatcher<JMenuBar>(JMenuBar.class, false)
			{
				@Override
				protected boolean isMatching(final JMenuBar candidate)
				{
					return true;
				}
			});
		if (found.isEmpty())
		{
			throw new IllegalStateException("the main window shows no menu bar");
		}
		return found.iterator().next();
	}

	/** The look and feel and the UI classes of the components given, as one line */
	private static String lookOf(final JButton button, final JMenuBar menuBar, final Container tree)
	{
		return GuiActionRunner.execute(() -> {
			List<String> parts = new ArrayList<>();
			parts.add("look " + UIManager.getLookAndFeel().getClass().getName());
			parts.add("name " + UIManager.getLookAndFeel().getName());
			if (button != null)
			{
				parts.add("button UI " + button.getUI().getClass().getName());
			}
			if (menuBar != null)
			{
				parts.add("menu bar UI " + menuBar.getUI().getClass().getName());
			}
			if (tree instanceof JTree jtree)
			{
				parts.add("tree UI " + jtree.getUI().getClass().getName());
			}
			return String.join(" | ", parts);
		});
	}
}
