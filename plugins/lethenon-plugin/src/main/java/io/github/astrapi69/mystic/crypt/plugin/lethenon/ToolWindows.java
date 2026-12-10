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

import java.awt.Component;
import java.util.Locale;
import java.util.function.Consumer;

import javax.swing.JInternalFrame;
import javax.swing.JMenuItem;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.swing.component.factory.JComponentFactory;
import io.github.astrapi69.swing.enumeration.FrameMode;
import io.github.astrapi69.swing.util.JInternalFrameExtensions;

/**
 * Opens the windows of the plugin's tools inside the application's main frame, from the menu and
 * from the wallet window alike (#804 A1)
 */
final class ToolWindows
{

	private ToolWindows()
	{
	}

	/**
	 * Opens a new window of the tool, titled like the tool, beside the windows already open
	 *
	 * @param tool
	 *            the tool
	 */
	static void open(final LethenonTool tool)
	{
		MysticCryptApplicationFrame instance = MysticCryptApplicationFrame.getInstance();
		if (!FrameMode.DESKTOP_PANE.equals(instance.getFrameMode()))
		{
			instance.switchToDesktopPane();
		}
		JInternalFrame internalFrame = JComponentFactory
			.newInternalFrame(tool.title(Locale.getDefault()), true, true, true, true);
		Component content = tool.withBadge()
			? NetworkHeader.around(tool.newContent(), LethenonVault.current(), Locale.getDefault())
			: tool.newContent();
		JInternalFrameExtensions.addInternalFrameToMainFrame(content, internalFrame, instance);
	}

	/**
	 * A menu entry that opens the tool on every click
	 *
	 * @param tool
	 *            the tool
	 * @param locale
	 *            the language of the entry
	 * @param opener
	 *            opens the tool's window
	 * @return the entry, titled like the tool
	 */
	static JMenuItem entry(final LethenonTool tool, final Locale locale,
		final Consumer<LethenonTool> opener)
	{
		JMenuItem entry = new JMenuItem(tool.title(locale));
		entry.addActionListener(event -> opener.accept(tool));
		return entry;
	}
}
