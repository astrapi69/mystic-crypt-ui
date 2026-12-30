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
package io.github.astrapi69.mystic.crypt.plugin.api;

import java.awt.Component;
import java.awt.Window;

import javax.swing.JInternalFrame;

/**
 * The application's main window as a plugin sees it: the place its tools and dialogs are shown at.
 * The host hands it to {@link PluginMenuContribution#connect(HostWindow)}, so a plugin opens its
 * windows without holding the main window, and with it the open vault (#678)
 */
public interface HostWindow
{

	/**
	 * Opens a tool of the plugin in a new window on the application's desktop, sized to what the
	 * tool needs. A main window that shows the vault instead of the desktop switches to it first
	 *
	 * @param title
	 *            the title of the new window
	 * @param tool
	 *            what the new window shows
	 */
	void openTool(String title, Component tool);

	/**
	 * Opens a window the plugin built itself on the application's desktop, with the size and place
	 * the plugin gave it. A main window that shows the vault instead of the desktop switches to it
	 * first. Afterwards {@link JInternalFrame#getDesktopPane()} is the desktop the window lies on
	 *
	 * @param toolWindow
	 *            the window
	 */
	void open(JInternalFrame toolWindow);

	/**
	 * The window a dialog of the plugin belongs to: the dialog stays in front of it and is placed
	 * over it
	 *
	 * @return the owner of the plugin's dialogs
	 */
	Window getDialogOwner();

}
