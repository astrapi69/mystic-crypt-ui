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

import java.util.List;

import javax.swing.Icon;
import javax.swing.JMenuItem;

import org.pf4j.ExtensionPoint;

import io.github.astrapi69.swing.menu.enumeration.Anchor;

/**
 * Extension point that lets a plugin contribute one or more {@link JMenuItem}s to the host
 * application's dedicated "Plugins" menu.
 */
public interface PluginMenuContribution extends ExtensionPoint
{

	/**
	 * Hands the plugin the window its tools and dialogs are shown at. The host calls it before
	 * {@link #getMenuItems()}, on the same object, each time it builds the "Plugins" menu.
	 * <p>
	 * The default takes nothing, for a plugin that opens no window
	 *
	 * @param hostWindow
	 *            the application's window
	 */
	default void connect(final HostWindow hostWindow)
	{
	}

	/**
	 * Gets the menu items this plugin wants to add to the "Plugins" menu
	 *
	 * @return the menu items to add, never {@code null}, empty if this plugin contributes nothing
	 */
	List<JMenuItem> getMenuItems();

	/**
	 * Gets the display name of this plugin's own submenu under the "Plugins" menu. When a non-blank
	 * name is returned, the host groups this plugin's items under a submenu with that name; when
	 * {@code null} or blank, the items are added directly to the "Plugins" menu.
	 *
	 * @return the submenu name, or {@code null} to add the items ungrouped
	 */
	default String getMenuName()
	{
		return null;
	}

	/**
	 * Gets the icon of this plugin's own submenu under the "Plugins" menu: the plugin's icon, which
	 * says whose entries the submenu holds. The host shows it on the submenu that
	 * {@link #getMenuName()} names; a plugin whose items are added ungrouped has no submenu to show
	 * it on.
	 * <p>
	 * The items a plugin contributes carry no plugin icon: an icon on an item says what the item
	 * does, not which plugin it belongs to, and the same picture before every entry of a submenu
	 * says nothing the submenu does not say already.
	 * <p>
	 * A default method, so a plugin written before it existed keeps working and has a submenu
	 * without an icon.
	 *
	 * @return the icon of the submenu, or {@code null} for a submenu without one
	 */
	default Icon getMenuIcon()
	{
		return null;
	}

	/**
	 * Whether this plugin's menu entries may be used while no vault is open.
	 * <p>
	 * Opt-in, never a default: a plugin that does not answer this question stays private, like
	 * every other entry nobody listed (#232). Declare it only for a tool that touches no vault at
	 * all - a checksum, a key conversion, a hash. A tool that reads or writes entries has nothing
	 * to do in a state where there are none.
	 * <p>
	 * <b>Returning true means the plugin is reachable while the workspace is LOCKED</b>, not only
	 * before the first sign-in - measured on the enabling path, not assumed. The core lock
	 * invariant ({@code LockInvariantUiTest}) cannot cover it: it fires action objects out of the
	 * host's action package, and a plugin has no such classes and is not on the host's test
	 * classpath.
	 * <p>
	 * So a plugin that declares this is measured by a robot-driven harness instead (#301): it
	 * installs every shipped plugin, locks a vault, clicks every plugin entry that is enabled in
	 * that state and every named button in the windows they open, and asserts that the locked state
	 * holds, the vault stays off screen, the vault file is not written and no entry is shown.
	 * Opting in puts a plugin under it without further wiring. What it does NOT cover yet is a file
	 * chooser that is approved: a chooser is cancelled. A plugin whose tools work on chosen files
	 * extends the harness in the same change that opts it in - declaring this without that leaves a
	 * hole exactly where #232 started: a mechanism deciding on its own what it offers without a
	 * sign-in.
	 *
	 * @return true if this plugin's entries are offered without a vault
	 */
	default boolean isUsableWithoutAVault()
	{
		return false;
	}

	/**
	 * Gets where this plugin's submenu belongs among its siblings.
	 * <p>
	 * The default, {@link Anchor#LAST}, means this plugin does not care: it takes the alphabetical
	 * position every plugin has always had. {@link Anchor#FIRST} always wins over the alphabetical
	 * order; {@link Anchor#BEFORE} and {@link Anchor#AFTER} place this submenu next to the one
	 * named by {@link #getRelativeToMenuId()}.
	 *
	 * @return the anchor, {@link Anchor#LAST} by default
	 */
	default Anchor getAnchor()
	{
		return Anchor.LAST;
	}

	/**
	 * The {@link #getMenuName()} of the plugin this one is anchored to, when {@link #getAnchor()}
	 * is {@link Anchor#BEFORE} or {@link Anchor#AFTER}. Ignored for every other anchor. A name that
	 * does not match any currently contributed plugin is not an error - this plugin's submenu is
	 * simply placed as if it had not named a target.
	 *
	 * @return the target plugin's menu name, or {@code null} when {@link #getAnchor()} does not
	 *         need one
	 */
	default String getRelativeToMenuId()
	{
		return null;
	}

}
