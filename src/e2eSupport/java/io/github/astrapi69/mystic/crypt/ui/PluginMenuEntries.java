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
package io.github.astrapi69.mystic.crypt.ui;

import java.awt.Component;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.swing.Icon;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;

import org.assertj.swing.edt.GuiActionRunner;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;

/**
 * The entries of the running application's Plugins menu, the way the end-to-end tests compare them
 */
final class PluginMenuEntries
{

	private PluginMenuEntries()
	{
	}

	/**
	 * Every entry under the Plugins menu, as its path of texts, and whether it is enabled
	 *
	 * @return the entries in menu order
	 */
	static Map<String, Boolean> ofTheRunningApplication()
	{
		return GuiActionRunner.execute(() -> {
			Map<String, Boolean> entries = new LinkedHashMap<>();
			for (Component child : pluginsMenuComponents())
			{
				collect(child, "Plugins", entries);
			}
			return entries;
		});
	}

	/**
	 * The menu items a user clicks in each plugin's submenu of the Plugins menu, by the submenu's
	 * text. The items of a submenu inside a plugin's submenu are that plugin's items too
	 *
	 * @return the clickable items by plugin submenu, both in menu order
	 */
	static Map<String, List<JMenuItem>> clickableItemsByPlugin()
	{
		return GuiActionRunner.execute(() -> {
			Map<String, List<JMenuItem>> itemsByPlugin = new LinkedHashMap<>();
			for (Component child : pluginsMenuComponents())
			{
				if (child instanceof JMenu pluginSubmenu)
				{
					List<JMenuItem> items = new ArrayList<>();
					collectClickable(pluginSubmenu, items);
					itemsByPlugin.put(pluginSubmenu.getText(), items);
				}
			}
			return itemsByPlugin;
		});
	}

	/**
	 * The icon each plugin's submenu of the Plugins menu shows, by the submenu's text. A submenu
	 * without an icon is in the answer too, with {@code null}
	 *
	 * @return the icons by plugin submenu, in menu order
	 */
	static Map<String, Icon> iconsOfThePluginSubmenus()
	{
		return GuiActionRunner.execute(() -> {
			Map<String, Icon> iconByPlugin = new LinkedHashMap<>();
			for (Component child : pluginsMenuComponents())
			{
				if (child instanceof JMenu pluginSubmenu)
				{
					iconByPlugin.put(pluginSubmenu.getText(), pluginSubmenu.getIcon());
				}
			}
			return iconByPlugin;
		});
	}

	/**
	 * Whether a plugin brings a menu: one of its classes implements {@code PluginMenuContribution}.
	 * A plugin without one offers only an action on an entry (#1120), which has no submenu here
	 *
	 * @param plugin
	 *            the name of the plugin's directory under {@code plugins/}
	 * @return whether its sources bring a menu
	 */
	static boolean bringsAMenu(final String plugin)
	{
		Pattern implementing = Pattern
			.compile("\\bclass\\s+\\w+\\s+implements\\s+[^{]*\\bPluginMenuContribution\\b");
		try (Stream<Path> sources = Files.walk(Path.of("plugins", plugin, "src/main/java")))
		{
			return sources.filter(path -> path.toString().endsWith(".java")).anyMatch(path -> {
				try
				{
					return implementing.matcher(Files.readString(path)).find();
				}
				catch (IOException exception)
				{
					throw new UncheckedIOException(exception);
				}
			});
		}
		catch (IOException exception)
		{
			throw new UncheckedIOException(exception);
		}
	}

	/**
	 * What the Plugins menu holds, empty when the menu bar has none. Must be called on the event
	 * dispatch thread
	 */
	private static List<Component> pluginsMenuComponents()
	{
		JMenuBar menuBar = MysticCryptApplicationFrame.getInstance().getJMenuBar();
		for (int index = 0; index < menuBar.getMenuCount(); index++)
		{
			JMenu menu = menuBar.getMenu(index);
			if (menu != null && "Plugins".equals(menu.getText()))
			{
				return List.of(menu.getMenuComponents());
			}
		}
		return List.of();
	}

	private static void collectClickable(final JMenu menu, final List<JMenuItem> items)
	{
		for (Component child : menu.getMenuComponents())
		{
			if (child instanceof JMenu submenu)
			{
				collectClickable(submenu, items);
			}
			else if (child instanceof JMenuItem item)
			{
				items.add(item);
			}
		}
	}

	private static void collect(final Component component, final String parentPath,
		final Map<String, Boolean> entries)
	{
		if (!(component instanceof JMenuItem item))
		{
			return;
		}
		String path = parentPath + " > " + item.getText();
		entries.put(path, item.isEnabled());
		if (item instanceof JMenu submenu)
		{
			for (Component child : submenu.getMenuComponents())
			{
				collect(child, path, entries);
			}
		}
	}
}
