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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;

/**
 * When a plugin gets the window it opens its tools in: before the host asks it for its menu items,
 * which open them. That the tools of the shipped plugins open is measured in the running
 * application by {@code EveryPluginToolOpensAndClosesUiTest}
 */
@NeedsADisplay
class PluginsAreConnectedWithTheWindowTest
{

	/** Names its item after the window it was connected with */
	private static class NamesItsWindow implements PluginMenuContribution
	{

		private HostWindow hostWindow;

		@Override
		public void connect(final HostWindow hostWindow)
		{
			this.hostWindow = hostWindow;
		}

		@Override
		public List<JMenuItem> getMenuItems()
		{
			return List.of(new JMenuItem(String.valueOf(hostWindow)));
		}

	}

	private static List<String> entriesOf(final HostWindow hostWindow,
		final PluginMenuContribution... contributions)
	{
		JMenu pluginsMenu = new DesktopMenu(new JFrame()).addPluginsMenu(List.of(contributions),
			hostWindow);
		return Arrays.stream(pluginsMenu.getMenuComponents()).map(JMenuItem.class::cast)
			.map(JMenuItem::getText).toList();
	}

	@Test
	@DisplayName("a plugin has the window of the application when it is asked for its menu items")
	void aPluginHasTheWindow_whenItIsAskedForItsMenuItems()
	{
		HostWindow hostWindow = new NoPluginWindow();

		assertEquals(List.of(hostWindow.toString()), entriesOf(hostWindow, new NamesItsWindow()));
	}

	@Test
	@DisplayName("a plugin that fails to take the window costs the others nothing")
	void aPluginThatFailsToTakeTheWindow_costsTheOthersNothing()
	{
		HostWindow hostWindow = new NoPluginWindow();
		PluginMenuContribution failing = new NamesItsWindow()
		{
			@Override
			public void connect(final HostWindow ignored)
			{
				throw new IllegalStateException("made to fail");
			}
		};

		assertEquals(List.of(hostWindow.toString()),
			entriesOf(hostWindow, failing, new NamesItsWindow()));
	}

}
