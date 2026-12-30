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

/** The window a test hands to plugins that open none: a plugin that asks for one fails the test */
final class NoPluginWindow implements HostWindow
{

	@Override
	public void openTool(final String title, final Component tool)
	{
		throw new AssertionError("no plugin of this test opens the tool " + title);
	}

	@Override
	public void open(final JInternalFrame toolWindow)
	{
		throw new AssertionError("no plugin of this test opens the window " + toolWindow);
	}

	@Override
	public Window getDialogOwner()
	{
		throw new AssertionError("no plugin of this test opens a dialog");
	}

}
