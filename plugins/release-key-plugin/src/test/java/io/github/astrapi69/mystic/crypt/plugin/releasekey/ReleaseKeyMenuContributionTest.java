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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.RecordingHostWindow.OpenedTool;

/**
 * What the plugin puts into the host's "Plugins" menu
 */
class ReleaseKeyMenuContributionTest
{

	@Test
	@DisplayName("one submenu, Release Key, with the two views that read, the one with the steps in their order, the window that signs, the one that makes a revocation certificate, the one that makes a subkey, the one that extends its expiry, the one that copies keys, the one that hands a file to gpg, the one that revokes a subkey and the one that publishes the public key")
	void contributesItsElevenWindows()
	{
		ReleaseKeyMenuContribution contribution = new ReleaseKeyMenuContribution();

		List<JMenuItem> items = contribution.getMenuItems();

		assertEquals("Release Key", contribution.getMenuName());
		assertEquals(List.of("Key Status", "Offline Media", "The steps in their order...",
			"Sign a file...", "Make a revocation certificate...", "New signing subkey...",
			"Extend the expiry of a subkey...", "Copy secret keys...",
			"Import a file into GnuPG...", "Revoke a replaced subkey...",
			"Publish the public key..."), items.stream().map(JMenuItem::getText).toList());
		assertNotNull(contribution.getMenuIcon(), "the plugin's menu carries the plugin's icon");
		assertTrue(items.stream().noneMatch(item -> item.getIcon() == contribution.getMenuIcon()),
			"no item repeats the plugin's icon, its menu shows it once");
	}

	@Test
	@DisplayName("each item opens its window on the application's desktop")
	void everyItem_opensItsWindow(@TempDir final File configurationDirectory,
		@TempDir final Path home) throws Exception
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		try
		{
			PluginSettingsStore.save(configurationDirectory,
				ReleaseKeySettingsContribution.PLUGIN_ID,
				new ReleaseKeySettingsContribution().getDefaults(),
				Map.of(ReleaseKeySettingsContribution.KEY_GNUPG_HOME, home.toString()));
			RecordingHostWindow application = new RecordingHostWindow();
			ReleaseKeyMenuContribution contribution = new ReleaseKeyMenuContribution();
			contribution.connect(application);

			SwingUtilities
				.invokeAndWait(() -> contribution.getMenuItems().forEach(JMenuItem::doClick));

			assertEquals(
				List.of("Release Key Status", "Release Key Offline Media", "Release Key Steps",
					"Sign a File", "Make a Revocation Certificate", "New Signing Subkey",
					"Extend the Expiry of a Subkey", "Copy Secret Keys", "Import a File into GnuPG",
					"Revoke a Replaced Subkey", "Publish the Public Key"),
				application.openedTools().stream().map(OpenedTool::title).toList());
			assertEquals(
				List.of(ReleaseKeyStatusPanel.class, OfflineMediaPanel.class, KeyStepsPanel.class,
					SignFilePanel.class, RevocationCertificatePanel.class, NewSubkeyPanel.class,
					ExtendSubkeyPanel.class, KeyCopyPanel.class, GnuPgImportPanel.class,
					RevokeSubkeyPanel.class, PublicKeyPanel.class),
				application.openedTools().stream().map(opened -> opened.tool().getClass())
					.toList());
		}
		finally
		{
			System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
		}
	}

	@Test
	@DisplayName("it is offered only with an open vault, as #642 asks")
	void isNotUsableWithoutAVault()
	{
		assertFalse(new ReleaseKeyMenuContribution().isUsableWithoutAVault());
	}
}
