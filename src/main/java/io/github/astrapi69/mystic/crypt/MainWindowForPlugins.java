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
package io.github.astrapi69.mystic.crypt;

import java.awt.Component;
import java.awt.Window;

import javax.swing.JInternalFrame;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.swing.component.factory.JComponentFactory;
import io.github.astrapi69.swing.enumeration.FrameMode;
import io.github.astrapi69.swing.util.JInternalFrameExtensions;

/**
 * Shows the windows of the plugins in the main window and keeps the main window itself from them
 *
 * @param mainWindow
 *            the main window
 */
record MainWindowForPlugins(MysticCryptApplicationFrame mainWindow) implements HostWindow {

	@Override
	public void openTool(final String title, final Component tool)
	{
		showTheDesktop();
		JInternalFrameExtensions.addInternalFrameToMainFrame(tool,
			JComponentFactory.newInternalFrame(title, true, true, true, true), mainWindow);
	}

	@Override
	public void open(final JInternalFrame toolWindow)
	{
		showTheDesktop();
		JInternalFrameExtensions.addInternalFrameToMainFrame(toolWindow, mainWindow);
	}

	@Override
	public Window getDialogOwner()
	{
		return mainWindow;
	}

	private void showTheDesktop()
	{
		if (!FrameMode.DESKTOP_PANE.equals(mainWindow.getFrameMode()))
		{
			mainWindow.switchToDesktopPane();
		}
	}

}
