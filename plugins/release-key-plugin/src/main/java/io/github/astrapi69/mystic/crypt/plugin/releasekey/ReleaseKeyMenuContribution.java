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
import java.util.function.Supplier;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JMenuItem;
import javax.swing.JPanel;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;

/**
 * Contributes the release key tools to the host's "Plugins" menu. Stage 1 of #642 is two views that
 * only read: the status of a GnuPG home, and what an offline medium holds. The third window signs a
 * file with a key of a GnuPG home (#1447). The others are stage 2 of #642, in the order of the
 * release-key steps: one makes the revocation certificate of a release key, one makes a new signing
 * subkey for it, one gives a subkey a later expiry, one copies secret keys onto the offline media
 * and for a build server, one hands a file with keys to gpg, one revokes the subkey another one has
 * taken the place of, and one publishes the public key all of that ends up in. The plugin keeps the
 * default of {@link #isUsableWithoutAVault()}: it is offered with an open vault only, which is
 * where the primary key will live (docs/decisions/release-key-openpgp-2026-10-29.md).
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
		return List.of(status,
			opening(ReleaseKeyMessages.getString("releasekey.menu.media", "Offline Media"),
				ReleaseKeyMessages.getString("releasekey.title.media", "Release Key Offline Media"),
				OfflineMediaPanel::new),
			opening(ReleaseKeyMessages.getString("releasekey.menu.sign", "Sign a file..."),
				ReleaseKeyMessages.getString("releasekey.title.sign", "Sign a File"),
				SignFilePanel::new),
			opening(
				ReleaseKeyMessages.getString("releasekey.menu.certificate",
					"Make a revocation certificate..."),
				ReleaseKeyMessages.getString("releasekey.title.certificate",
					"Make a Revocation Certificate"),
				RevocationCertificatePanel::new),
			opening(ReleaseKeyMessages.getString("releasekey.menu.subkey", "New signing subkey..."),
				ReleaseKeyMessages.getString("releasekey.title.subkey", "New Signing Subkey"),
				NewSubkeyPanel::new),
			opening(
				ReleaseKeyMessages.getString("releasekey.menu.extend",
					"Extend the expiry of a subkey..."),
				ReleaseKeyMessages.getString("releasekey.title.extend",
					"Extend the Expiry of a Subkey"),
				ExtendSubkeyPanel::new),
			opening(ReleaseKeyMessages.getString("releasekey.menu.copy", "Copy secret keys..."),
				ReleaseKeyMessages.getString("releasekey.title.copy", "Copy Secret Keys"),
				KeyCopyPanel::new),
			opening(
				ReleaseKeyMessages.getString("releasekey.menu.import",
					"Import a file into GnuPG..."),
				ReleaseKeyMessages.getString("releasekey.title.import", "Import a File into GnuPG"),
				GnuPgImportPanel::new),
			opening(
				ReleaseKeyMessages.getString("releasekey.menu.revoke",
					"Revoke a replaced subkey..."),
				ReleaseKeyMessages.getString("releasekey.title.revoke", "Revoke a Replaced Subkey"),
				RevokeSubkeyPanel::new),
			opening(
				ReleaseKeyMessages.getString("releasekey.menu.publish",
					"Publish the public key..."),
				ReleaseKeyMessages.getString("releasekey.title.publish", "Publish the Public Key"),
				PublicKeyPanel::new));
	}

	/** The item that opens a window, which is built at the click */
	private JMenuItem opening(final String text, final String title, final Supplier<JPanel> window)
	{
		JMenuItem item = new JMenuItem(text);
		item.addActionListener(event -> hostWindow.openTool(title, window.get()));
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
