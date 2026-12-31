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

import java.awt.Component;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JInternalFrame;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;

/**
 * A main window that writes down what it is asked to open, and shows nothing
 */
final class RecordingHostWindow implements HostWindow
{

	/**
	 * A tool it was asked to open
	 *
	 * @param title
	 *            the title of its window
	 * @param tool
	 *            what the window shows
	 */
	record OpenedTool(String title, Component tool) {
	}

	private final List<OpenedTool> openedTools = new ArrayList<>();

	List<OpenedTool> openedTools()
	{
		return openedTools;
	}

	@Override
	public void openTool(final String title, final Component tool)
	{
		openedTools.add(new OpenedTool(title, tool));
	}

	@Override
	public void open(final JInternalFrame toolWindow)
	{
		throw new AssertionError("this plugin leaves the size and the place to the application");
	}

	@Override
	public Window getDialogOwner()
	{
		throw new AssertionError("no dialog is shown here");
	}
}
