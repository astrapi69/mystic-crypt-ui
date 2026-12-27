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
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import java.awt.image.BaseMultiResolutionImage;
import java.util.List;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JInternalFrame;
import javax.swing.JMenuItem;

import org.pf4j.Extension;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;
import io.github.astrapi69.swing.component.factory.JComponentFactory;
import io.github.astrapi69.swing.enumeration.FrameMode;
import io.github.astrapi69.swing.util.JInternalFrameExtensions;

/**
 * Contributes the checksum verifier to the host's "Plugins" menu. Like the obfuscation plugin, the
 * checksum feature used to be wired straight into the application menu and now ships as an internal
 * pf4j plugin instead. Its tools compute the checksum of a file or of entered text with a chosen
 * algorithm, compute and compare a message authentication code, and check a detached OpenPGP
 * signature over a file (#1257)
 */
@Extension
public class ChecksumMenuContribution implements PluginMenuContribution
{

	/**
	 * Checking a checksum touches no vault - it reads a file the user points at and compares a
	 * digest. That is the case #232 was raised for, so this plugin declares itself usable without
	 * one. Checking a signature reads three files the user points at and touches no vault either
	 * (#1257)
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

	@Override
	public List<JMenuItem> getMenuItems()
	{
		String verifyChecksumText = ChecksumMessages.getString("checksum.menu.verify.checksum",
			"Verify Checksum");
		JMenuItem verifyChecksum = new JMenuItem(verifyChecksumText);
		verifyChecksum
			.addActionListener(event -> openInternalFrame(verifyChecksumText, new ChecksumPanel()));
		String checksumAndMacText = ChecksumMessages.getString("checksum.menu.checksum.and.mac",
			"Checksum and MAC");
		JMenuItem checksumAndMac = new JMenuItem(checksumAndMacText);
		checksumAndMac.addActionListener(
			event -> openInternalFrame(checksumAndMacText, new ChecksumAndMacPanel()));
		String verifySignatureText = ChecksumMessages.getString("checksum.menu.verify.signature",
			"Verify OpenPGP Signature");
		JMenuItem verifySignature = new JMenuItem(verifySignatureText);
		verifySignature.addActionListener(
			event -> openInternalFrame(verifySignatureText, new SignatureCheckPanel()));
		return List.of(verifyChecksum, checksumAndMac, verifySignature);
	}

	private void openInternalFrame(String title, java.awt.Component panel)
	{
		MysticCryptApplicationFrame instance = MysticCryptApplicationFrame.getInstance();
		if (!FrameMode.DESKTOP_PANE.equals(instance.getFrameMode()))
		{
			instance.switchToDesktopPane();
		}
		JInternalFrame internalFrame = JComponentFactory.newInternalFrame(title, true, true, true,
			true);
		JInternalFrameExtensions.addInternalFrameToMainFrame(panel, internalFrame, instance);
	}

	@Override
	public Icon getMenuIcon()
	{
		return icon;
	}

	@Override
	public String getMenuName()
	{
		return ChecksumMessages.getString("checksum.menu.name", "Checksum");
	}

}
