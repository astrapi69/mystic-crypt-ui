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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.awt.image.BaseMultiResolutionImage;
import java.util.List;
import java.util.stream.Stream;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JMenuItem;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;

/**
 * Contributes the release key tools to the host's "Plugins" menu, see {@link ReleaseKeyTool}. Stage
 * 1 of #642 is two views that only read: the status of a GnuPG home, and what an offline medium
 * holds. One window signs a file with a key of a GnuPG home (#1447). The others are stage 2 of
 * #642: one leads through the release-key steps in their order, and in the others each step is
 * done: making the revocation certificate of a release key, making a new signing subkey for it,
 * giving a subkey a later expiry, copying secret keys onto the offline media and for a build
 * server, handing a file with keys to gpg, revoking the subkey another one has taken the place of,
 * and publishing the public key all of that ends up in. The plugin keeps the default of
 * {@link #isUsableWithoutAVault()}: it is offered with an open vault only, which is where the
 * primary key will live (docs/decisions/release-key-openpgp-2026-10-29.md).
 */
@Extension
public class ReleaseKeyMenuContribution implements PluginMenuContribution
{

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
		return Stream.of(ReleaseKeyTool.values()).map(this::opening).toList();
	}

	/** The item that opens a window, which is built at the click */
	private JMenuItem opening(final ReleaseKeyTool tool)
	{
		JMenuItem item = new JMenuItem(tool.menuText());
		item.addActionListener(event -> hostWindow.openTool(tool.title(), tool.window(hostWindow)));
		return item;
	}

	/**
	 * Opens the window with the state of the release key
	 *
	 * @param hostWindow
	 *            the window it opens in
	 */
	static void openTheStatus(final HostWindow hostWindow)
	{
		hostWindow.openTool(
			ReleaseKeyMessages.getString("releasekey.title.status", "Release Key Status"),
			new ReleaseKeyStatusPanel());
	}

	@Override
	public Icon getMenuIcon()
	{
		return icon;
	}

	@Override
	public String getMenuName()
	{
		return ReleaseKeyMessages.getString("releasekey.menu", "Release Key");
	}

}
