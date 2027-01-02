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

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JMenuItem;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;

/**
 * Contributes the release key tools to the host's "Plugins" menu. Stage 1 of #642 is two views that
 * only read: the status of a GnuPG home, and what an offline medium holds. The third window signs a
 * file with a key of a GnuPG home (#1447). The others are stage 2 of #642: one makes a new signing
 * subkey for a release key, one copies secret keys onto the offline media and for a build server,
 * one revokes the subkey another one has taken the place of, and one publishes the public key all
 * of that ends up in. The plugin keeps the default of {@link #isUsableWithoutAVault()}: it is
 * offered with an open vault only, which is where the primary key will live
 * (docs/decisions/release-key-openpgp-2026-10-29.md).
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
		JMenuItem status = new JMenuItem(
			ReleaseKeyMessages.getString("releasekey.menu.status", "Key Status"));
		status.addActionListener(event -> openTheStatus(hostWindow));
		JMenuItem offlineMedia = new JMenuItem(
			ReleaseKeyMessages.getString("releasekey.menu.media", "Offline Media"));
		offlineMedia.addActionListener(event -> hostWindow.openTool(
			ReleaseKeyMessages.getString("releasekey.title.media", "Release Key Offline Media"),
			new OfflineMediaPanel()));
		JMenuItem signFile = new JMenuItem(
			ReleaseKeyMessages.getString("releasekey.menu.sign", "Sign a file..."));
		signFile.addActionListener(event -> hostWindow.openTool(
			ReleaseKeyMessages.getString("releasekey.title.sign", "Sign a File"),
			new SignFilePanel()));
		JMenuItem newSubkey = new JMenuItem(
			ReleaseKeyMessages.getString("releasekey.menu.subkey", "New signing subkey..."));
		newSubkey.addActionListener(event -> hostWindow.openTool(
			ReleaseKeyMessages.getString("releasekey.title.subkey", "New Signing Subkey"),
			new NewSubkeyPanel()));
		JMenuItem copyKeys = new JMenuItem(
			ReleaseKeyMessages.getString("releasekey.menu.copy", "Copy secret keys..."));
		copyKeys.addActionListener(event -> hostWindow.openTool(
			ReleaseKeyMessages.getString("releasekey.title.copy", "Copy Secret Keys"),
			new KeyCopyPanel()));
		JMenuItem revokeSubkey = new JMenuItem(
			ReleaseKeyMessages.getString("releasekey.menu.revoke", "Revoke a replaced subkey..."));
		revokeSubkey.addActionListener(event -> hostWindow.openTool(
			ReleaseKeyMessages.getString("releasekey.title.revoke", "Revoke a Replaced Subkey"),
			new RevokeSubkeyPanel()));
		JMenuItem publishKey = new JMenuItem(
			ReleaseKeyMessages.getString("releasekey.menu.publish", "Publish the public key..."));
		publishKey.addActionListener(event -> hostWindow.openTool(
			ReleaseKeyMessages.getString("releasekey.title.publish", "Publish the Public Key"),
			new PublicKeyPanel()));
		return List.of(status, offlineMedia, signFile, newSubkey, copyKeys, revokeSubkey,
			publishKey);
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
