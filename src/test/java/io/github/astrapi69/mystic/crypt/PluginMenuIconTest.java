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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;

/**
 * Where the plugin's icon stands in the menu {@link DesktopMenu#addPluginsMenu} builds: on the
 * submenu of the plugin, once, as {@link PluginMenuContribution#getMenuIcon()} names it, and on
 * none of the items in it.
 */
@NeedsADisplay
class PluginMenuIconTest
{

	private static final Icon ICON = new ImageIcon(
		new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));

	/** A contribution as a plugin written before {@code getMenuIcon()} existed looks to the host */
	private static PluginMenuContribution withoutAnIcon(final String menuName)
	{
		return new PluginMenuContribution()
		{
			@Override
			public String getMenuName()
			{
				return menuName;
			}

			@Override
			public List<JMenuItem> getMenuItems()
			{
				return List.of(new JMenuItem("First tool"), new JMenuItem("Second tool"));
			}
		};
	}

	private static PluginMenuContribution withTheIcon(final String menuName)
	{
		return new PluginMenuContribution()
		{
			@Override
			public String getMenuName()
			{
				return menuName;
			}

			@Override
			public List<JMenuItem> getMenuItems()
			{
				return List.of(new JMenuItem("First tool"), new JMenuItem("Second tool"));
			}

			@Override
			public Icon getMenuIcon()
			{
				return ICON;
			}
		};
	}

	private static JMenu pluginsMenuOf(final PluginMenuContribution contribution)
	{
		return new DesktopMenu(new JFrame()).addPluginsMenu(List.of(contribution),
			new NoPluginWindow());
	}

	private static List<JMenuItem> entriesOf(final JMenu menu)
	{
		return Arrays.stream(menu.getMenuComponents()).filter(JMenuItem.class::isInstance)
			.map(JMenuItem.class::cast).toList();
	}

	@Test
	@DisplayName("the icon a plugin names for its menu stands on its submenu, and on none of its items")
	void theIconAPluginNamesForItsMenu_standsOnItsSubmenu_andOnNoneOfItsItems()
	{
		List<JMenuItem> submenus = entriesOf(pluginsMenuOf(withTheIcon("Checksum")));

		assertEquals(List.of("Checksum"), submenus.stream().map(JMenuItem::getText).toList());
		assertSame(ICON, submenus.get(0).getIcon(), "the submenu shows the icon the plugin names");
		List<JMenuItem> items = entriesOf((JMenu)submenus.get(0));
		assertEquals(List.of("First tool", "Second tool"),
			items.stream().map(JMenuItem::getText).toList());
		items.forEach(item -> assertNull(item.getIcon(),
			"'" + item.getText() + "' got an icon it was not built with"));
	}

	@Test
	@DisplayName("a plugin written before the method existed names no icon, and its submenu has none")
	void aPluginThatNamesNoIcon_getsASubmenuWithoutOne()
	{
		PluginMenuContribution older = withoutAnIcon("Older plugin");

		assertNull(older.getMenuIcon(), "the default names no icon");
		List<JMenuItem> submenus = entriesOf(pluginsMenuOf(older));
		assertEquals(List.of("Older plugin"), submenus.stream().map(JMenuItem::getText).toList());
		assertNull(submenus.get(0).getIcon());
	}

	@Test
	@DisplayName("a plugin without a submenu has nowhere to show the icon: its items go in as they are")
	void aPluginWithoutASubmenu_hasItsItemsAddedAsTheyAre()
	{
		List<JMenuItem> entries = entriesOf(pluginsMenuOf(withTheIcon(null)));

		assertEquals(List.of("First tool", "Second tool"),
			entries.stream().map(JMenuItem::getText).toList());
		entries.forEach(item -> assertNull(item.getIcon(),
			"'" + item.getText() + "' got the icon that belongs on a submenu"));
	}
}
