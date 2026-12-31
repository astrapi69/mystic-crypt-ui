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

import java.util.function.Function;

import javax.swing.JPanel;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;

/**
 * The windows of this plugin, in the order its menu offers them: two that only read, the one with
 * the steps in their order, and those the steps are done in
 */
enum ReleaseKeyTool
{

	/** What a GnuPG home holds */
	STATUS(ReleaseKeyMessages.getString("releasekey.menu.status", "Key Status"),
		ReleaseKeyMessages.getString("releasekey.title.status", "Release Key Status"),
		hostWindow -> new ReleaseKeyStatusPanel()),

	/** What an offline medium holds */
	MEDIA(ReleaseKeyMessages.getString("releasekey.menu.media", "Offline Media"),
		ReleaseKeyMessages.getString("releasekey.title.media", "Release Key Offline Media"),
		hostWindow -> new OfflineMediaPanel()),

	/** The steps in their order, each of which opens one of the windows below */
	STEPS(ReleaseKeyMessages.getString("releasekey.menu.steps", "The steps in their order..."),
		ReleaseKeyMessages.getString("releasekey.title.steps", "Release Key Steps"),
		KeyStepsPanel::new),

	/** Signs a file */
	SIGN(ReleaseKeyMessages.getString("releasekey.menu.sign", "Sign a file..."),
		ReleaseKeyMessages.getString("releasekey.title.sign", "Sign a File"),
		hostWindow -> new SignFilePanel()),

	/** Makes the revocation certificate of a release key */
	CERTIFICATE(
		ReleaseKeyMessages.getString("releasekey.menu.certificate",
			"Make a revocation certificate..."),
		ReleaseKeyMessages.getString("releasekey.title.certificate",
			"Make a Revocation Certificate"),
		hostWindow -> new RevocationCertificatePanel()),

	/** Makes a new signing subkey */
	SUBKEY(ReleaseKeyMessages.getString("releasekey.menu.subkey", "New signing subkey..."),
		ReleaseKeyMessages.getString("releasekey.title.subkey", "New Signing Subkey"),
		hostWindow -> new NewSubkeyPanel()),

	/** Gives a subkey a later expiry */
	EXTEND(
		ReleaseKeyMessages.getString("releasekey.menu.extend", "Extend the expiry of a subkey..."),
		ReleaseKeyMessages.getString("releasekey.title.extend", "Extend the Expiry of a Subkey"),
		hostWindow -> new ExtendSubkeyPanel()),

	/** Copies secret keys */
	COPY(ReleaseKeyMessages.getString("releasekey.menu.copy", "Copy secret keys..."),
		ReleaseKeyMessages.getString("releasekey.title.copy", "Copy Secret Keys"),
		hostWindow -> new KeyCopyPanel()),

	/** Hands a file with keys to gpg */
	IMPORT(ReleaseKeyMessages.getString("releasekey.menu.import", "Import a file into GnuPG..."),
		ReleaseKeyMessages.getString("releasekey.title.import", "Import a File into GnuPG"),
		hostWindow -> new GnuPgImportPanel()),

	/** Revokes a subkey another one has taken the place of, or one somebody else may have */
	REVOKE(ReleaseKeyMessages.getString("releasekey.menu.revoke", "Revoke a subkey..."),
		ReleaseKeyMessages.getString("releasekey.title.revoke", "Revoke a Subkey"),
		hostWindow -> new RevokeSubkeyPanel()),

	/** Publishes the public key */
	PUBLISH(ReleaseKeyMessages.getString("releasekey.menu.publish", "Publish the public key..."),
		ReleaseKeyMessages.getString("releasekey.title.publish", "Publish the Public Key"),
		hostWindow -> new PublicKeyPanel());

	private final String menuText;

	private final String title;

	private final Function<HostWindow, JPanel> window;

	ReleaseKeyTool(final String menuText, final String title,
		final Function<HostWindow, JPanel> window)
	{
		this.menuText = menuText;
		this.title = title;
		this.window = window;
	}

	/**
	 * What stands in the menu
	 *
	 * @return the text of the menu item
	 */
	String menuText()
	{
		return menuText;
	}

	/**
	 * What stands above the window
	 *
	 * @return the title of the window
	 */
	String title()
	{
		return title;
	}

	/**
	 * Builds the window, as its menu item does
	 *
	 * @param hostWindow
	 *            where the window can open others
	 * @return what the window shows
	 */
	JPanel window(final HostWindow hostWindow)
	{
		return window.apply(hostWindow);
	}

	/**
	 * Opens the window
	 *
	 * @param hostWindow
	 *            where it is opened
	 */
	void openOn(final HostWindow hostWindow)
	{
		hostWindow.openTool(title, window(hostWindow));
	}
}
