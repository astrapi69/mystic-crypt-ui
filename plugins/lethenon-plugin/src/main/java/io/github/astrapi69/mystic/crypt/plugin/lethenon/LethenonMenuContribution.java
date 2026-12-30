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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import java.awt.image.BaseMultiResolutionImage;
import java.util.List;
import java.util.Locale;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JMenu;
import javax.swing.JMenuItem;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;

/**
 * Puts this plugin's tools under a "Lethenon" submenu of the host's "Plugins" menu.
 * <p>
 * {@link #isUsableWithoutAVault()} is deliberately NOT declared, although replaying a chain file
 * touches no vault. Declaring it opens EVERY item of a contribution while locked, and this one also
 * opens a wallet and spends from it. The read-only tools are to opt in through a contribution of
 * their own, together with the harness extension for approved file choosers they need (#301, #450).
 * Until then the verifier is reachable after a sign-in, like every other tool.
 */
@Extension
public class LethenonMenuContribution implements PluginMenuContribution
{

	/**
	 * The key of the menu item that opens the launch checklist "Before you start" (#540), under
	 * "More ..." since #708: it is for the operator of a public launch, not for a wallet's user
	 */
	public static final String FOR_OPERATORS_KEY = "lethenon.menu.item.for.operators";

	/** The key of the submenu that holds the tools that need no wallet (#708, #804 A1) */
	public static final String MORE_KEY = "lethenon.menu.more";

	/** The key of the menu item that opens the wallet window, the way into the plugin (#680) */
	public static final String WALLET_KEY = "lethenon.menu.item.wallet";

	/**
	 * The plugin's icon, shown on its menu: the 16 px image, with the 32 px image as the variant a
	 * scaled screen draws (#1192)
	 */
	private final Icon icon = new ImageIcon(new BaseMultiResolutionImage(
		new ImageIcon(getClass().getResource("icon-16.png")).getImage(),
		new ImageIcon(getClass().getResource("icon-32.png")).getImage()));

	@Override
	public void connect(final HostWindow hostWindow)
	{
		ToolWindows.connect(hostWindow);
	}

	@Override
	public List<JMenuItem> getMenuItems()
	{
		return List.of(
			ToolWindows.entry(LethenonTool.WALLET, Locale.getDefault(), ToolWindows::open), more());
	}

	/**
	 * "More ...": the tools that need no wallet (#708, #804 A1). Send, Mine, Sweep and Show a
	 * Balance start from the wallet window.
	 *
	 * @return the submenu
	 */
	private JMenuItem more()
	{
		JMenu more = new JMenu(LethenonMessages.getString(MORE_KEY, "More ..."));
		LethenonTool.WITHOUT_A_WALLET.forEach(
			tool -> more.add(ToolWindows.entry(tool, Locale.getDefault(), ToolWindows::open)));
		return more;
	}

	@Override
	public Icon getMenuIcon()
	{
		return icon;
	}

	@Override
	public String getMenuName()
	{
		return LethenonMessages.getString("lethenon.menu.name", "Lethenon");
	}
}
