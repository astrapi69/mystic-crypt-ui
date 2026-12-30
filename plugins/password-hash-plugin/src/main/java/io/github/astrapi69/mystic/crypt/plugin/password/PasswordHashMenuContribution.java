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
package io.github.astrapi69.mystic.crypt.plugin.password;

import java.awt.image.BaseMultiResolutionImage;
import java.util.List;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JMenuItem;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;

/**
 * Contributes the "Password Hashing" tool to the host's "Plugins" menu. The menu, its one item and
 * the window carry the same name
 */
@Extension
public class PasswordHashMenuContribution implements PluginMenuContribution
{

	/**
	 * Hashing and verifying a password touches no vault: the input is typed, the result stays in
	 * the window, and nothing reaches the filesystem. It is the second plugin to declare this, and
	 * it brings the harness that the second one owes (#301): what it offers while the workspace is
	 * locked is clicked by {@code PluginsUsableWhileLockedHoldTheLockUiTest}
	 *
	 * @return always true
	 */
	@Override
	public boolean isUsableWithoutAVault()
	{
		return true;
	}

	/**
	 * The plugin's icon, shown on its menu: the 16 px image, with the 32 px image as the variant a
	 * scaled screen draws (#1192)
	 */
	private final Icon icon = new ImageIcon(new BaseMultiResolutionImage(
		new ImageIcon(getClass().getResource("icon-16.png")).getImage(),
		new ImageIcon(getClass().getResource("icon-32.png")).getImage()));

	/** Where this plugin opens its windows */
	private HostWindow hostWindow;

	@Override
	public void connect(final HostWindow hostWindow)
	{
		this.hostWindow = hostWindow;
	}

	@Override
	public List<JMenuItem> getMenuItems()
	{
		JMenuItem passwordHashing = new JMenuItem(getMenuName());
		passwordHashing.addActionListener(
			event -> hostWindow.openTool(getMenuName(), new PasswordHashPanel()));
		return List.of(passwordHashing);
	}

	@Override
	public Icon getMenuIcon()
	{
		return icon;
	}

	@Override
	public String getMenuName()
	{
		return PasswordHashMessages.getString("passwordhash.menu.name", "Password Hashing");
	}

}
