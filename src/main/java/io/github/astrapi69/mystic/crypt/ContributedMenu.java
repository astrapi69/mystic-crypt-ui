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

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;

import javax.swing.Icon;
import javax.swing.JMenu;
import javax.swing.JMenuItem;

import io.github.astrapi69.mystic.crypt.menu.PluginMenuOrder;
import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;
import io.github.astrapi69.swing.menu.enumeration.Anchor;
import lombok.extern.java.Log;

/**
 * What a plugin answers when the application asks it for its menu. The plugin is asked for
 * everything at once, before any menu is built, so a plugin that fails is left out as a whole and
 * the menus of the others do not depend on it
 *
 * @param name
 *            the name of the plugin's own submenu, {@code null} or blank for none
 * @param icon
 *            the icon of the submenu, {@code null} for none
 * @param items
 *            the menu items, at least one
 * @param isUsableWithoutAVault
 *            whether the items stay enabled while no vault is open
 * @param orderingEntry
 *            where the submenu wants to stand among its siblings
 */
@Log
record ContributedMenu(String name, Icon icon, List<JMenuItem> items, boolean isUsableWithoutAVault,
	PluginMenuOrder.Entry orderingEntry) {

	/** Alphabetical by name whatever the case, the menus without a name first */
	static final Comparator<ContributedMenu> BY_NAME = Comparator
		.comparing(menu -> menu.name() == null ? "" : menu.name(), String.CASE_INSENSITIVE_ORDER);

	/**
	 * Hands a plugin the window its items open in and asks it for its menu. A plugin built against
	 * another version of the application can miss a class or a method, which the JVM reports with a
	 * {@link LinkageError}, no exception; like an exception it is logged and stays with that plugin
	 *
	 * @param contribution
	 *            the plugin's contribution
	 * @param hostWindow
	 *            the main window as the plugins see it
	 * @return the menu, empty when the plugin has no items or fails
	 */
	static Optional<ContributedMenu> of(final PluginMenuContribution contribution,
		final HostWindow hostWindow)
	{
		try
		{
			contribution.connect(hostWindow);
			List<JMenuItem> items = contribution.getMenuItems();
			if (items == null || items.isEmpty())
			{
				return Optional.empty();
			}
			String name = contribution.getMenuName();
			Anchor anchor = contribution.getAnchor();
			return Optional.of(new ContributedMenu(name, contribution.getMenuIcon(),
				List.copyOf(items), contribution.isUsableWithoutAVault(),
				new PluginMenuOrder.Entry(name, anchor, contribution.getRelativeToMenuId())));
		}
		catch (RuntimeException | LinkageError failed)
		{
			log.log(Level.WARNING, "Plugin extension " + contribution.getClass().getName()
				+ " failed to provide menu items", failed);
			return Optional.empty();
		}
	}

	boolean hasAName()
	{
		return name != null && !name.isBlank();
	}

	JMenu toSubmenu()
	{
		JMenu submenu = new JMenu(name);
		submenu.setName(name);
		submenu.setIcon(icon);
		items.forEach(submenu::add);
		return submenu;
	}
}
