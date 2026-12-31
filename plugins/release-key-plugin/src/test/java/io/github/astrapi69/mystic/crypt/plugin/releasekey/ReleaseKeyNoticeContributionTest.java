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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.awt.Component;
import java.awt.Window;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNotice;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * {@link ReleaseKeyNoticeContribution} looks at the release key the settings name, and at no GnuPG
 * home when they name none. The home here does not exist, so whatever reads it has to say so
 */
class ReleaseKeyNoticeContributionTest
{

	private static final String RELEASE_KEY = "0123456789ABCDEF";

	@TempDir
	File configurationDirectory;

	@TempDir
	Path directory;

	private Path missingHome;

	private final RecordingWindow window = new RecordingWindow();

	@BeforeEach
	void useATemporaryConfigurationDirectory()
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		missingHome = directory.resolve("no-home");
	}

	@AfterEach
	void restoreTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	private List<PluginNotice> noticesWith(final String home, final String releaseKey,
		final String days) throws Exception
	{
		ReleaseKeySettingsContribution settings = new ReleaseKeySettingsContribution();
		PluginSettingsStore.save(configurationDirectory, settings.getPluginId(),
			settings.getDefaults(),
			Map.of(ReleaseKeySettingsContribution.KEY_GNUPG_HOME, home,
				ReleaseKeySettingsContribution.KEY_RELEASE_KEY, releaseKey,
				ReleaseKeySettingsContribution.KEY_EXPIRY_WARNING_DAYS, days));
		return new ReleaseKeyNoticeContribution().noticesFor(window);
	}

	@Test
	@DisplayName("without a release key in the settings no home is read and nothing is said")
	void withoutAReleaseKey_nothingIsRead() throws Exception
	{
		assertEquals(List.of(), noticesWith(missingHome.toString(), " ", "60"));
	}

	@Test
	@DisplayName("with zero days no home is read and nothing is said")
	void withZeroDays_nothingIsRead() throws Exception
	{
		assertEquals(List.of(), noticesWith(missingHome.toString(), RELEASE_KEY, "0"));
	}

	@Test
	@DisplayName("a home that cannot be read is said once, and the button opens the window with the "
		+ "state of the key")
	void aHomeThatCannotBeRead_isSaid() throws Exception
	{
		List<PluginNotice> notices = noticesWith(missingHome.toString(), RELEASE_KEY, "60");

		assertEquals(1, notices.size());
		assertEquals(ReleaseKeyStatus.read(missingHome, RELEASE_KEY).message(),
			notices.getFirst().text());
		assertEquals("Show the Key", notices.getFirst().actionName());
		SwingUtilities.invokeAndWait(notices.getFirst().action());
		assertEquals(List.of("Release Key Status"), window.titles);
		assertInstanceOf(ReleaseKeyStatusPanel.class, window.tools.getFirst());
	}

	@Test
	@DisplayName("a key gpg made for a month is named, one it made for two years is not")
	void theKeyInTheHome_isNamedWhenItExpiresSoon() throws Exception
	{
		try (ThrowawayGnuPgHome home = ThrowawayGnuPgHome.create(directory.resolve("home")))
		{
			String fingerprint = home.generate("Release Test <release@example.org>", "ed25519",
				"cert", "2y");
			assertEquals(List.of(), noticesWith(home.directory().toString(), fingerprint, "60"));
			home.addSubkey(fingerprint, "ed25519", "sign", "30d");
			String subkey = home.listKeys().stream().filter(key -> !key.primary())
				.map(ThrowawayGnuPgHome.ListedKey::fingerprint).findFirst().orElseThrow();

			List<PluginNotice> notices = noticesWith(home.directory().toString(), fingerprint,
				"60");

			assertEquals(1, notices.size());
			assertEquals("The release key: the subkey " + KeyRows.grouped(subkey) + " expires on ",
				notices.getFirst().text().replaceFirst("\\d{4}-\\d{2}-\\d{2}$", ""));
		}
	}

	/** A window that keeps what was opened in it */
	private static final class RecordingWindow implements HostWindow
	{

		private final List<String> titles = new ArrayList<>();

		private final List<Component> tools = new ArrayList<>();

		@Override
		public void openTool(final String title, final Component tool)
		{
			titles.add(title);
			tools.add(tool);
		}

		@Override
		public void open(final JInternalFrame toolWindow)
		{
			throw new UnsupportedOperationException(toolWindow.getTitle());
		}

		@Override
		public Window getDialogOwner()
		{
			return null;
		}
	}
}
